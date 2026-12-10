package tools.lunaris.texteditor.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject

/**
 * [SpeechEngine] backed by on-device [TextToSpeech]. Init is async: a [speak] issued before the
 * engine is ready is queued and flushed once init completes; if there is no usable engine/voice,
 * [onUnavailable] fires. Long segments are chunked via [SpeechChunker] so none exceed the engine
 * input limit. Only this instance is configured — global/system TTS settings are never touched.
 */
class DocumentSpeaker @Inject constructor(
    @ApplicationContext context: Context,
) : SpeechEngine {

    override var onSegmentDone: ((String) -> Unit)? = null
    override var onUnavailable: (() -> Unit)? = null
    override var onReady: (() -> Unit)? = null

    // TTS reports progress on its own binder thread; the reader's state lives on the main thread.
    private val main = Handler(Looper.getMainLooper())
    private var requestedVoiceId: String? = null        // chosen before the engine was ready

    private var settled = false
    private var usable = false
    private var pending: Pair<String, String>? = null   // text to segmentId, requested before init
    private var currentSegmentId: String? = null        // segment whose chunks are playing
    private var lastChunkId: String? = null             // last chunk of the current segment

    private val tts = TextToSpeech(context) { status ->
        main.post { onInit(status) }
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                main.post {
                    if (utteranceId != null && utteranceId == lastChunkId) {
                        currentSegmentId?.let { onSegmentDone?.invoke(it) }
                    }
                }
            }
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onError(utteranceId: String?) = onError(utteranceId, TextToSpeech.ERROR)
            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TAG, "onError code=$errorCode")
                // A failed chunk of the segment being read would leave reading stuck in silence.
                main.post { if (utteranceId != null && utteranceId.substringBefore('#') == currentSegmentId) fail() }
            }
        })
    }

    private fun onInit(status: Int) {
        settled = true
        usable = status == TextToSpeech.SUCCESS && selectDefaultVoice()
        if (usable) applyVoice(requestedVoiceId)
        val queued = pending
        pending = null
        when {
            usable && queued != null -> enqueue(queued.first, queued.second)
            !usable && queued != null -> onUnavailable?.invoke()
        }
        if (usable) onReady?.invoke()
    }

    private fun fail() {
        currentSegmentId = null
        lastChunkId = null
        tts.stop()
        onUnavailable?.invoke()
    }

    override fun speak(text: String, utteranceId: String) {
        when {
            !settled -> pending = text to utteranceId
            usable -> enqueue(text, utteranceId)
            else -> onUnavailable?.invoke()
        }
    }

    override fun stop() {
        pending = null
        currentSegmentId = null
        lastChunkId = null
        tts.stop()
    }

    override fun setRate(rate: Float) { tts.setSpeechRate(rate) }

    override fun setVoice(voiceId: String?) {
        requestedVoiceId = voiceId
        if (usable) applyVoice(voiceId)
    }

    private fun applyVoice(voiceId: String?) {
        val voice = voiceId?.let { id -> tts.voices?.firstOrNull { it.name == id } }
        if (voice != null) tts.voice = voice
    }

    override fun voices(): List<VoiceInfo> =
        tts.voices.orEmpty()
            .filter { it.locale != null }
            .map { VoiceInfo(it.name, it.locale, it.isNetworkConnectionRequired) }

    override fun shutdown() {
        pending = null
        onSegmentDone = null
        onUnavailable = null
        onReady = null
        main.removeCallbacksAndMessages(null)
        tts.stop()
        tts.shutdown()
    }

    /** Picks the device-locale voice, falling back to English; false if neither has voice data. */
    private fun selectDefaultVoice(): Boolean {
        val primary = tts.setLanguage(Locale.getDefault())
        if (primary != TextToSpeech.LANG_MISSING_DATA && primary != TextToSpeech.LANG_NOT_SUPPORTED) return true
        val fallback = tts.setLanguage(Locale.ENGLISH)
        return fallback != TextToSpeech.LANG_MISSING_DATA && fallback != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private fun enqueue(text: String, segmentId: String) {
        val limit = (TextToSpeech.getMaxSpeechInputLength() - 1).coerceAtLeast(1)
        val chunks = SpeechChunker.chunk(text, limit)
        currentSegmentId = segmentId
        lastChunkId = "$segmentId#${chunks.lastIndex}"
        chunks.forEachIndexed { i, part ->
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val r = tts.speak(part, mode, null, "$segmentId#$i")
            if (r != TextToSpeech.SUCCESS) {
                // The engine is gone (killed or updated): say so instead of waiting forever.
                Log.w(TAG, "chunk $i speak() returned $r")
                fail()
                return
            }
        }
    }

    private companion object {
        const val TAG = "LunarisTTS"
    }
}
