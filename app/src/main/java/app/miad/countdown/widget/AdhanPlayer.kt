package app.miad.countdown.widget

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import app.miad.countdown.R
import app.miad.countdown.data.AdhanSound

/**
 * Plays short bundled offline Adhan (Makkah / Madinah / Calm Chime),
 * always respecting phone Silent/Vibrate mode, active phone calls, and AudioFocus
 * unless explicitly tested by the user.
 */
object AdhanPlayer {
    @Volatile
    private var player: MediaPlayer? = null
    @Volatile
    private var focusRequest: AudioFocusRequest? = null
    @Volatile
    private var focusAudioManager: AudioManager? = null

    fun play(context: Context, sound: AdhanSound, forceTest: Boolean = false) {
        if (sound == AdhanSound.SILENT) {
            stop()
            return
        }
        val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (!forceTest && audioManager != null) {
            if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return
            }
            val mode = audioManager.mode
            if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION || mode == AudioManager.MODE_RINGTONE) {
                return
            }
        }

        val rawRes = when (sound) {
            AdhanSound.MAKKAH -> R.raw.adhan_makkah
            AdhanSound.MADINAH -> R.raw.adhan_madinah
            AdhanSound.CHIME -> R.raw.adhan_chime
            AdhanSound.SILENT -> return
        }

        stop()
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            if (audioManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .build()
                audioManager.requestAudioFocus(req)
                focusRequest = req
                focusAudioManager = audioManager
            }

            val afd = context.applicationContext.resources.openRawResourceFd(rawRes) ?: return
            val mp = MediaPlayer().apply {
                setAudioAttributes(attrs)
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
        } else {
            abandonFocus()
        }
    }

    fun isPlaying(): Boolean = runCatching { player?.isPlaying == true }.getOrDefault(false)

    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest
            val am = focusAudioManager
            focusRequest = null
            focusAudioManager = null
            if (req != null && am != null) {
                runCatching { am.abandonAudioFocusRequest(req) }
            }
        }
    }

    private fun releaseSafely(mp: MediaPlayer) {
        runCatching {
            if (mp.isPlaying) mp.stop()
            mp.reset()
            mp.release()
        }
        if (player === mp) {
            player = null
            abandonFocus()
        }
    }
}
