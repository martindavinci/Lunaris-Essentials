package io.github.martindavinci.lunaris.readaloud.engine

import java.io.File

/** A voice of the device. [locale] is a language tag such as "it-IT"; [quality] as Android rates it. */
data class VoiceInfo(val name: String, val locale: String, val network: Boolean, val quality: Int) {
    val language: String get() = locale.substringBefore('-').lowercase()
}

interface TtsListener {
    fun onStart(id: String)
    fun onDone(id: String)
    fun onError(id: String, code: Int)
}

/**
 * The few things the app asks of a speech engine. [TtsHost] does them with Android's TextToSpeech; the
 * tests use a fake that can misbehave. [start]'s callback may come again later: the engine was restarted.
 * Requests run in the order made; a refused one comes back as [TtsListener.onError].
 */
interface TtsPort {
    fun start(onInit: (Boolean) -> Unit, listener: TtsListener)
    fun voices(): List<VoiceInfo>
    fun setVoice(name: String)
    fun setRate(rate: Float)
    fun speak(text: String, id: String)
    fun synthesize(text: String, id: String, file: File)
    fun stop()
    fun shutdown()

    companion object {
        /** The values of TextToSpeech.ERROR_NETWORK and ERROR_NETWORK_TIMEOUT. */
        const val ERROR_NETWORK = -6
        const val ERROR_NETWORK_TIMEOUT = -7

        /** The value of TextToSpeech.ERROR: the request was refused or failed. */
        const val ERROR = -1
    }
}
