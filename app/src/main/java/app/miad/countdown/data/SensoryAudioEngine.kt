package app.miad.countdown.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-bloat procedural audio engine for optional soft wooden/glass Tasbih clicks
 * and a calm 2.5-second harmonic prayer chime. Both are OFF by default.
 */
object SensoryAudioEngine {

    private const val SAMPLE_RATE = 22050

    fun playTasbihClickIfEnabled(context: Context, isCycleComplete: Boolean = false) {
        if (!PersonalizationRepository.getInstance(context).readConfig().tasbihSoundEnabled) return
        thread(name = "miad-tasbih-audio", isDaemon = true) {
            try {
                val samples = if (isCycleComplete) generateCycleChimePcm() else generateWoodClickPcm()
                playPcm(samples, AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            } catch (_: Exception) { }
        }
    }

    fun playPrayerChimeIfEnabled(context: Context) {
        if (!PersonalizationRepository.getInstance(context).readConfig().prayerChimeEnabled) return
        thread(name = "miad-prayer-chime", isDaemon = true) {
            try {
                val samples = generateCalmPrayerChimePcm()
                playPcm(samples, AudioAttributes.USAGE_NOTIFICATION)
            } catch (_: Exception) { }
        }
    }

    private fun generateWoodClickPcm(): ShortArray {
        val durationSec = 0.032
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 145.0)
            // Warm wooden marimba transient: 680Hz fundamental + 1360Hz harmonic
            val wave = 0.72 * sin(2.0 * PI * 680.0 * t) + 0.28 * sin(2.0 * PI * 1360.0 * t)
            out[i] = (wave * env * 12000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun generateCycleChimePcm(): ShortArray {
        val durationSec = 0.38
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 7.5) * (1.0 - exp(-t * 90.0))
            val wave = 0.55 * sin(2.0 * PI * 523.25 * t) + 0.45 * sin(2.0 * PI * 783.99 * t)
            out[i] = (wave * env * 11000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun generateCalmPrayerChimePcm(): ShortArray {
        val durationSec = 2.4
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        // Warm rising serene triad: D4 (293.66) -> A4 (440.0) -> D5 (587.33)
        val notes = listOf(
            Triple(0.0, 293.66, 0.40),
            Triple(0.32, 440.0, 0.35),
            Triple(0.68, 587.33, 0.35)
        )
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var sum = 0.0
            for ((start, freq, amp) in notes) {
                val dt = t - start
                if (dt >= 0.0) {
                    val env = exp(-dt * 2.1) * (1.0 - exp(-dt * 45.0))
                    sum += amp * env * (sin(2.0 * PI * freq * dt) + 0.25 * sin(2.0 * PI * freq * 2.0 * dt))
                }
            }
            out[i] = (sum * 14000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun playPcm(samples: ShortArray, usage: Int) {
        val bytes = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        val sleepMs = ((samples.size.toDouble() / SAMPLE_RATE) * 1000.0).toLong() + 80L
        Thread.sleep(sleepMs)
        track.stop()
        track.release()
    }
}
