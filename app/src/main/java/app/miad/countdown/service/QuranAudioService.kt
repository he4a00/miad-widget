package app.miad.countdown.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.QuranAudioEngine

/**
 * Foreground media playback service for background Quran recitation with
 * lock-screen & notification shade transport controls (Prev / Play-Pause / Next / Close).
 */
class QuranAudioService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        QuranAudioEngine.registerServiceSync {
            updateNotification()
        }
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

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_miad)
            .setColor(Color.parseColor("#E8C680"))
            .setContentTitle(title)
            .setContentText(sub)
            .setContentIntent(contentPi)
            .setOngoing(st.isPlaying || st.isBuffering)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(0, if (isArabic) "السابقة" else "Prev", actionPi(ACTION_PREV, 901))
            .addAction(
                0,
                if (st.isPlaying) (if (isArabic) "إيقاف مؤقت" else "Pause") else (if (isArabic) "تشغيل" else "Play"),
                actionPi(ACTION_TOGGLE, 902)
            )
            .addAction(0, if (isArabic) "التالية" else "Next", actionPi(ACTION_NEXT, 903))
            .addAction(0, if (isArabic) "إغلاق" else "Close", actionPi(ACTION_CLOSE, 904))
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "ميعاد · تلاوة القرآن",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "التحكم في التلاوة الصوتية للقرآن الكريم من شاشة القفل"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(ch)
        }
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
