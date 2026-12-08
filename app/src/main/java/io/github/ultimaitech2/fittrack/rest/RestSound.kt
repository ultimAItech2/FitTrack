package io.github.ultimaitech2.fittrack.rest

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/** The tone that ends a rest: two short rising sine tones (784 Hz, then 1047 Hz), as in the web version. */
object RestSound {
    private const val RATE = 22_050

    private val samples: ShortArray by lazy {
        val total = (RATE * 0.42).toInt()
        val out = FloatArray(total)
        for ((frequency, delay) in listOf(784.0 to 0.0, 1047.0 to 0.2)) {
            val start = (delay * RATE).toInt()
            val length = (0.2 * RATE).toInt()
            for (i in 0 until length) {
                val t = i.toDouble() / RATE
                // Exponential ramp up to 0.3 in 20 ms, then down to silence at 180 ms.
                val gain = when {
                    t < 0.02 -> 0.0001 * exp(ln(0.3 / 0.0001) * t / 0.02)
                    t < 0.18 -> 0.3 * exp(ln(0.0001 / 0.3) * (t - 0.02) / 0.16)
                    else -> 0.0
                }
                if (start + i < total) out[start + i] += (gain * sin(2 * PI * frequency * t)).toFloat()
            }
        }
        ShortArray(total) { (out[it].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort() }
    }

    fun play() {
        try {
            val data = samples
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(data, 0, data.size)
            track.setNotificationMarkerPosition(data.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack) = t.release()
                override fun onPeriodicNotification(t: AudioTrack) = Unit
            })
            track.play()
        } catch (e: Exception) {
            // Sound is a bonus, never an error.
        }
    }
}
