package app.miad.countdown.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.QuranAudioEngine

/**
 * Foreground media playback service for background Quran recitation with
 * native MediaSession + MediaStyle lock-screen & Bluetooth/headset controls,
 * and automatic pause on headphone/Bluetooth disconnect (ACTION_AUDIO_BECOMING_NOISY).
 */
class QuranAudioService : Service() {

    private var mediaSession: MediaSession? = null

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (QuranAudioEngine.state.value.isPlaying) {
                    QuranAudioEngine.togglePlayPause(this@QuranAudioService)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        setupMediaSession()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(
                    noisyReceiver,
                    IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            }
        }
        QuranAudioEngine.registerServiceSync {
            updateMediaSessionState()
            updateNotification()
        }
    }

    private fun setupMediaSession() {
        val session = MediaSession(this, "MiadQuranAudio").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!QuranAudioEngine.state.value.isPlaying) {
                        QuranAudioEngine.togglePlayPause(this@QuranAudioService)
                    }
                }

                override fun onPause() {
                    if (QuranAudioEngine.state.value.isPlaying) {
                        QuranAudioEngine.togglePlayPause(this@QuranAudioService)
                    }
                }

                override fun onSkipToNext() {
                    QuranAudioEngine.nextAyah(this@QuranAudioService)
                }

                override fun onSkipToPrevious() {
                    QuranAudioEngine.prevAyah(this@QuranAudioService)
                }

                override fun onStop() {
                    QuranAudioEngine.stopAndClose(this@QuranAudioService)
                    stopSelf()
                }
            })
            isActive = true
        }
        mediaSession = session
        updateMediaSessionState()
    }

    private fun updateMediaSessionState() {
        val session = mediaSession ?: return
        val st = QuranAudioEngine.state.value
        val isArabic = MiadPreferences.getInstance(this).readConfig().isArabic
        val title = if (isArabic) {
            "سورة ${st.surahNameAr} · آية ${st.ayahNumber}"
        } else {
            "Surah ${st.surahNameEn} · Ayah ${st.ayahNumber}"
        }
        val artist = if (isArabic) st.reciter.nameAr else st.reciter.nameEn

        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, if (isArabic) "القرآن الكريم · ميعاد" else "Holy Quran · Miad")
                .build()
        )

        val pbState = when {
            st.isBuffering -> PlaybackState.STATE_BUFFERING
            st.isPlaying -> PlaybackState.STATE_PLAYING
            st.isActive -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_STOPPED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_STOP
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(pbState, PlaybackState.PLAYBACK_POSITION_UNKNOWN, st.speed)
                .build()
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> QuranAudioEngine.togglePlayPause(this)
            ACTION_NEXT -> QuranAudioEngine.nextAyah(this)
            ACTION_PREV -> QuranAudioEngine.prevAyah(this)
            ACTION_CLOSE -> {
                QuranAudioEngine.stopAndClose(this)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        updateMediaSessionState()
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        QuranAudioEngine.registerServiceSync(null)
        runCatching { unregisterReceiver(noisyReceiver) }
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun updateNotification() {
        val st = QuranAudioEngine.state.value
        if (!st.isActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        mgr.notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val st = QuranAudioEngine.state.value
        val isArabic = MiadPreferences.getInstance(this).readConfig().isArabic

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_QURAN)
            putExtra(MainActivity.EXTRA_OPEN_SURAH, st.surahNumber)
            putExtra(MainActivity.EXTRA_OPEN_AYAH, st.ayahNumber)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPi(action: String, req: Int): PendingIntent {
            val i = Intent(this, QuranAudioService::class.java).apply { this.action = action }
            return PendingIntent.getService(
                this,
                req,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val title = if (isArabic) {
            "سورة ${st.surahNameAr} · آية ${st.ayahNumber}"
        } else {
            "Surah ${st.surahNameEn} · Ayah ${st.ayahNumber}"
        }
        val sub = if (isArabic) st.reciter.nameAr else st.reciter.nameEn

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }

        val playPauseIcon = if (st.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_miad)
            .setColor(Color.parseColor("#E8C680"))
            .setContentTitle(title)
            .setContentText(sub)
            .setContentIntent(contentPi)
            .setOngoing(st.isPlaying || st.isBuffering)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setStyle(mediaStyle)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_previous,
                    if (isArabic) "السابقة" else "Prev",
                    actionPi(ACTION_PREV, 901)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    playPauseIcon,
                    if (st.isPlaying) (if (isArabic) "إيقاف مؤقت" else "Pause") else (if (isArabic) "تشغيل" else "Play"),
                    actionPi(ACTION_TOGGLE, 902)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_next,
                    if (isArabic) "التالية" else "Next",
                    actionPi(ACTION_NEXT, 903)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    if (isArabic) "إغلاق" else "Close",
                    actionPi(ACTION_CLOSE, 904)
                ).build()
            )
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val isArabic = MiadPreferences.getInstance(this).readConfig().isArabic
        val ch = NotificationChannel(
            CHANNEL_ID,
            if (isArabic) "ميعاد · تلاوة القرآن" else "Miad · Quran Recitation",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = if (isArabic) {
                "التحكم في التلاوة الصوتية للقرآن الكريم من شاشة القفل"
            } else {
                "Lock-screen and Bluetooth controls for Quran recitation"
            }
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        mgr.createNotificationChannel(ch)
    }

    companion object {
        private const val CHANNEL_ID = "miad_quran_audio_playback"
        private const val NOTIF_ID = 7901
        const val ACTION_SYNC = "app.miad.countdown.QURAN_AUDIO_SYNC"
        const val ACTION_TOGGLE = "app.miad.countdown.QURAN_AUDIO_TOGGLE"
        const val ACTION_NEXT = "app.miad.countdown.QURAN_AUDIO_NEXT"
        const val ACTION_PREV = "app.miad.countdown.QURAN_AUDIO_PREV"
        const val ACTION_CLOSE = "app.miad.countdown.QURAN_AUDIO_CLOSE"
    }
}
