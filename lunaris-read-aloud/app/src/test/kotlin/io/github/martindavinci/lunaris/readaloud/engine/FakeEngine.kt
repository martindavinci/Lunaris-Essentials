package io.github.martindavinci.lunaris.readaloud.engine

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A speech engine that misbehaves on request: [initResult] null never initialises, [finish] false keeps
 * every utterance open (a lost callback), [failNetwork] fails network voices, [refuse] rejects requests,
 * [mute] takes requests and never answers them.
 */
class FakeEngine(private val installed: List<VoiceInfo>) : TtsPort {
    data class Request(val id: String, val text: String, val voice: String?, val rate: Float, val file: File? = null)

    var initResult: Boolean? = true
    var finish = true
    var failNetwork = false
    var refuse = false
    var mute = false
    var dataBytes = SAMPLE_RATE * 2 // one second of 16-bit mono
    var appliedVoice: String? = null
    var appliedRate = 1f
    val requests = mutableListOf<Request>()
    var stops = 0
    var shutdowns = 0
    private var onInit: ((Boolean) -> Unit)? = null
    private var listener: TtsListener? = null
    private val queue = ArrayDeque<Request>()
    private var sounding: Request? = null

    override fun start(onInit: (Boolean) -> Unit, listener: TtsListener) {
        this.onInit = onInit
        this.listener = listener
        initResult?.let(onInit)
    }

    fun init(result: Boolean = true) = onInit!!.invoke(result)

    override fun voices() = installed

    override fun setVoice(name: String) {
        if (installed.any { it.name == name }) appliedVoice = name
    }

    override fun setRate(rate: Float) {
        appliedRate = rate
    }

    /** Like a real engine: one utterance sounds at a time, the next starts when it ends. */
    override fun speak(text: String, id: String) {
        val request = Request(id, text, appliedVoice, appliedRate)
        requests += request
        if (mute) return
        queue.addLast(request)
        while (sounding == null && queue.isNotEmpty()) {
            val next = queue.removeFirst()
            sounding = next
            answer(next.id) { listener!!.onStart(next.id) }
            if (finish || failNetwork || refuse) sounding = null
        }
    }

    override fun synthesize(text: String, id: String, file: File) {
        requests += Request(id, text, appliedVoice, appliedRate, file)
        answer(id) { file.writeBytes(wav(dataBytes)) }
    }

    override fun stop() {
        stops++
        queue.clear()
        sounding = null
    }

    override fun shutdown() {
        shutdowns++
        queue.clear()
        sounding = null
    }

    fun done(id: String) = listener!!.onDone(id)

    private fun answer(id: String, work: () -> Unit) {
        val network = installed.firstOrNull { it.name == appliedVoice }?.network == true
        when {
            refuse -> listener!!.onError(id, TtsPort.ERROR)
            failNetwork && network -> listener!!.onError(id, TtsPort.ERROR_NETWORK)
            finish -> {
                work()
                listener!!.onDone(id)
            }
            else -> work()
        }
    }

    companion object {
        const val SAMPLE_RATE = 24_000

        /** A canonical 44-byte WAV header for 16-bit mono, then [data] bytes of silence. */
        fun wav(data: Int): ByteArray = ByteBuffer.allocate(WavLength.HEADER + data).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
            put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2)
            putShort(2).putShort(16)
            put("data".toByteArray()).putInt(data)
        }.array()
    }
}

object Voices {
    val itLocal = VoiceInfo("it-it-x-itb-local", "it-IT", network = false, quality = 400)
    val itBetter = VoiceInfo("it-it-x-itc-local", "it-IT", network = false, quality = 500)
    val itNetwork = VoiceInfo("it-it-x-itd-network", "it-IT", network = true, quality = 500)
    val enLocal = VoiceInfo("en-us-x-sfg-local", "en-US", network = false, quality = 400)
    val all = listOf(itNetwork, enLocal, itLocal, itBetter)
}
