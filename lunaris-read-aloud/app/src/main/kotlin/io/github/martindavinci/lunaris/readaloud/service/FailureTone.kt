package io.github.martindavinci.lunaris.readaloud.service

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Three short beeps when the voice stops for good with the screen off. Made here, not read from a file,
 * and played on the media stream like the reading: no system setting is touched.
 */
class FailureTone {
    fun play() {
        thread(name = THREAD_NAME, isDaemon = true) {
            val samples = beeps()
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            try {
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(samples.size * MILLIS / SAMPLE_RATE + TAIL_MS)
            } finally {
                track.release()
            }
        }
    }

    private fun beeps(): ShortArray {
        val beep = SAMPLE_RATE * BEEP_MS / MILLIS.toInt()
        val gap = SAMPLE_RATE * GAP_MS / MILLIS.toInt()
        val fade = SAMPLE_RATE * FADE_MS / MILLIS.toInt()
        val out = ShortArray(BEEPS * (beep + gap))
        repeat(BEEPS) { b ->
            for (i in 0 until beep) {
                val envelope = min(1.0, min(i, beep - i).toDouble() / fade)
                val value = sin(2 * PI * FREQUENCY * i / SAMPLE_RATE) * envelope * VOLUME * Short.MAX_VALUE
                out[b * (beep + gap) + i] = value.toInt().toShort()
            }
        }
        return out
    }

    private companion object {
        const val THREAD_NAME = "failure-tone"
        const val SAMPLE_RATE = 22_050
        const val FREQUENCY = 880.0
        const val VOLUME = 0.5
        const val BEEPS = 3
        const val BEEP_MS = 180
        const val GAP_MS = 120
        const val FADE_MS = 10
        const val TAIL_MS = 100L
        const val MILLIS = 1000L
    }
}
