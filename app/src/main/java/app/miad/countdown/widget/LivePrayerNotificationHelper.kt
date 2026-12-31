package app.miad.countdown.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerRepository

/**
 * Optional silent persistent notification showing Next Prayer + remaining time
 * in the status bar & lock screen (off by default; zero sound/vibration).
 */
object LivePrayerNotificationHelper {

    private const val CHANNEL_ID = "miad_live_prayer_glance"
    private const val NOTIF_ID = 7850

    fun refresh(context: Context) {
        val prayerCfg = PrayerRepository.getInstance(context).readConfig()
        val mgr = NotificationManagerCompat.from(context)
        if (!prayerCfg.livePrayerNotificationEnabled) {
            runCatching { mgr.cancel(NOTIF_ID) }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val config = MiadPreferences.getInstance(context).readConfig()
        val isArabic = config.isArabic
        ensureChannel(context, isArabic)
        val now = System.currentTimeMillis()
        val schedule = PrayerEngine.computeForContext(context, now)
        val next = schedule.nextPrayer
        val timeLabel = PrayerEngine.formatTime12h(next.epochMillis, isArabic, config.numeralStyle, schedule.utcOffsetSeconds)

        val title = if (isArabic) {
            "الصلاة القادمة: ${next.name.labelAr} · $timeLabel"
        } else {
            "Next Prayer: ${next.name.labelEn} · $timeLabel"
        }
        val body = if (isArabic) {
            "${schedule.cityName} · ${schedule.hijriDateAr}"
        } else {
            "${schedule.cityName} · ${schedule.hijriDateEn}"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_PRAYER)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_miad)
            .setColor(Color.parseColor("#E8C680"))
            .setContentTitle(title)
            .setContentText(body)
            .setWhen(next.epochMillis)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        runCatching { mgr.notify(NOTIF_ID, notification) }
    }

    private fun ensureChannel(context: Context, isArabic: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(
            CHANNEL_ID,
            if (isArabic) "ميعاد · الصلاة القادمة المباشرة" else "Miad · Live Next Prayer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = if (isArabic) {
                "إشعار صامت يعرض الصلاة القادمة والوقت المتبقي على شاشة القفل"
            } else {
                "Silent ongoing notification showing the next prayer countdown"
            }
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        mgr.createNotificationChannel(ch)
    }
}
