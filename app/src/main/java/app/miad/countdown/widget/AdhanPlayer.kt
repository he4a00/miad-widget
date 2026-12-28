package app.miad.countdown.widget

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import app.miad.countdown.R
import app.miad.countdown.data.AdhanSound

/**
 * Plays short bundled offline Adhan (Makkah / Madinah / Calm Chime),
 * always respecting phone Silent/Vibrate mode unless explicitly tested by the user.
 */
object AdhanPlayer {
    @Volatile
    private var player: MediaPlayer? = null

    fun play(context: Context, sound: AdhanSound, forceTest: Boolean = false) {
        if (sound == AdhanSound.SILENT) {
            stop()
            return
        }
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (!forceTest && audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            // Respect Silent / Vibrate mode so we never embarrass the user in a meeting or mosque
            return
        }

        val rawRes = when (sound) {
            AdhanSound.MAKKAH -> R.raw.adhan_makkah
            AdhanSound.MADINAH -> R.raw.adhan_madinah
            AdhanSound.CHIME -> R.raw.adhan_chime
            AdhanSound.SILENT -> return
        }

        stop()
        runCatching {
            val afd = context.applicationContext.resources.openRawResourceFd(rawRes) ?: return
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener { releaseSafely(it) }
                setOnErrorListener { m, _, _ ->
                    releaseSafely(m)
                    true
                }
                prepare()
                start()
            }
            player = mp
        }
    }

    fun stop() {
        val current = player
        player = null
        if (current != null) {
            releaseSafely(current)
        }
    }

    fun isPlaying(): Boolean = runCatching { player?.isPlaying == true }.getOrDefault(false)

    private fun releaseSafely(mp: MediaPlayer) {
        runCatching {
            if (mp.isPlaying) mp.stop()
            mp.reset()
            mp.release()
        }
        if (player === mp) player = null
    }
}
