package io.github.martindavinci.lunaris.readaloud.engine

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Android's TextToSpeech behind [TtsPort]. Calls into the engine run on a thread of their own, because a
 * stuck engine can block them: [shutdown] abandons that thread and the next [start] makes a new one. The
 * audio goes out as speech on the media stream, which is all this app ever changes of the engine: the
 * system TTS settings are never touched.
 */
class TtsHost(private val context: Context) : TtsPort {
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var worker: ExecutorService? = null
    @Volatile private var listener: TtsListener? = null

    override fun start(onInit: (Boolean) -> Unit, listener: TtsListener) {
        val thread = Executors.newSingleThreadExecutor { Thread(it, THREAD_NAME).apply { isDaemon = true } }
        worker = thread
        this.listener = listener
        lateinit var created: TextToSpeech
        created = TextToSpeech(context.applicationContext) { status ->
            val ok = status == TextToSpeech.SUCCESS
            if (ok && tts === created) {
                created.setAudioAttributes(SPEECH)
                created.setOnUtteranceProgressListener(Progress(listener) { tts === created })
            }
            onInit(ok)
        }
        tts = created
    }

    override fun voices(): List<VoiceInfo> = tts?.voices.orEmpty()
        .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }
        .map { VoiceInfo(it.name, it.locale.toLanguageTag(), it.isNetworkConnectionRequired, it.quality) }

    override fun setVoice(name: String) = run { engine ->
        engine.voices.orEmpty().firstOrNull { it.name == name }?.let(engine::setVoice)
    }

    override fun setRate(rate: Float) = run { it.setSpeechRate(rate) }

    override fun speak(text: String, id: String) = request(id) { it.speak(text, TextToSpeech.QUEUE_ADD, Bundle(), id) }

    override fun synthesize(text: String, id: String, file: File) =
        request(id) { it.synthesizeToFile(text, Bundle(), file, id) }

    override fun stop() = run { it.stop() }

    override fun shutdown() {
        val engine = tts ?: return
        tts = null
        worker?.let { thread ->
            thread.execute { engine.shutdown() }
            thread.shutdown()
        }
        worker = null
    }

    private fun run(work: (TextToSpeech) -> Unit) {
        val engine = tts ?: return
        worker?.execute { work(engine) }
    }

    private fun request(id: String, send: (TextToSpeech) -> Int) {
        val engine = tts
        val to = listener
        if (engine == null || to == null) {
            to?.onError(id, TtsPort.ERROR)
            return
        }
        worker?.execute { if (send(engine) != TextToSpeech.SUCCESS && tts === engine) to.onError(id, TtsPort.ERROR) }
    }

    /** Callbacks of an engine that was thrown away are dropped. */
    private class Progress(private val to: TtsListener, private val current: () -> Boolean) : UtteranceProgressListener() {
        override fun onStart(id: String) {
            if (current()) to.onStart(id)
        }

        override fun onDone(id: String) {
            if (current()) to.onDone(id)
        }

        override fun onError(id: String, errorCode: Int) {
            if (current()) to.onError(id, errorCode)
        }

        @Deprecated("Required by the base class")
        override fun onError(id: String) {
            if (current()) to.onError(id, TextToSpeech.ERROR)
        }

        override fun onStop(id: String, interrupted: Boolean) = Unit
    }

    private companion object {
        const val THREAD_NAME = "speech-engine"
        val SPEECH: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }
}
