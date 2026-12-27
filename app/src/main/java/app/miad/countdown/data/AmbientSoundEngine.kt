package app.miad.countdown.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class AmbientSoundscape(val labelAr: String, val labelEn: String) {
    OFF("صامت", "Silent"),
    SOFT_RAIN("مطر هادئ", "Soft Rain"),
    NIGHT_WIND("نسيم الليل", "Night Wind"),
    BROWN_NOISE("هدوء دافئ", "Brown Noise")
}

/**
 * Zero-bloat procedural PCM ambient soundscape synthesizer for OLED StandBy / Nightstand Mode.
 * Pure real-time DSP math — adds 0 KB of audio assets to the APK.
 */
object AmbientSoundEngine {
    private const val SAMPLE_RATE = 22050
    private val running = AtomicBoolean(false)
    @Volatile
    private var currentMode: AmbientSoundscape = AmbientSoundscape.OFF
    private var workerThread: Thread? = null

    fun setMode(mode: AmbientSoundscape) {
        if (mode == AmbientSoundscape.OFF) {
            stop()
            return
        }
        currentMode = mode
        if (running.compareAndSet(false, true)) {
            workerThread = Thread { streamLoop() }.apply {
                name = "miad-ambient-dsp"
                isDaemon = true
                start()
            }
        }
    }

    fun stop() {
        currentMode = AmbientSoundscape.OFF
        running.set(false)
        workerThread?.interrupt()
        workerThread = null
    }

    private fun streamLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            running.set(false)
            return
        }

        val chunk = ShortArray(1024)
        var brown = 0.0
        var lp1 = 0.0
        var lp2 = 0.0
        var phase = 0.0

        try {
            track.play()
            while (running.get() && currentMode != AmbientSoundscape.OFF) {
                val mode = currentMode
                for (i in chunk.indices) {
                    val white = Random.nextDouble(-1.0, 1.0)
                    val sample = when (mode) {
                        AmbientSoundscape.SOFT_RAIN -> {
                            // Pink-ish filtered rain texture with gentle droplet shimmer
                            lp1 = lp1 * 0.84 + white * 0.16
                            lp2 = lp2 * 0.96 + lp1 * 0.04
                            val shimmer = if (Random.nextInt(1800) == 0) white * 0.22 else 0.0
                            (lp1 * 0.55 + lp2 * 0.65 + shimmer) * 0.34
                        }
                        AmbientSoundscape.NIGHT_WIND -> {
                            // Slow-breathing low-pass nocturnal breeze
                            phase += (2.0 * PI * 0.11) / SAMPLE_RATE
                            val swell = 0.55 + 0.45 * sin(phase)
                            brown = (brown + white * 0.035).coerceIn(-1.0, 1.0) * 0.992
                            lp1 = lp1 * 0.94 + brown * 0.06
                            lp1 * swell * 0.52
                        }
                        AmbientSoundscape.BROWN_NOISE -> {
                            // Warm, deep brown noise blanket
                            brown = (brown + white * 0.045).coerceIn(-1.0, 1.0) * 0.994
                            brown * 0.38
                        }
                        AmbientSoundscape.OFF -> 0.0
                    }
                    chunk[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                }
                track.write(chunk, 0, chunk.size)
            }
        } catch (_: Exception) {
            // Interrupted or audio focus released
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) { }
            running.set(false)
        }
    }
}
