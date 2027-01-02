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
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.RamadanRepository

/**
 * Optional silent persistent notification showing Next Prayer + remaining time
 * in the status bar & lock screen (off by default; zero sound/vibration).
 * During Ramadan Mode, also appends a crisp Iftar / Suhoor countdown tag.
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
        val activeIqama = PrayerEngine.resolveActiveIqama(context, schedule, now)
        val next = schedule.nextPrayer

        val title: String
        val targetWhenMillis: Long
        val accentColor: Int
        if (activeIqama != null) {
            val iqamaTimeLabel = PrayerEngine.formatTime12h(
                activeIqama.iqamaTimeMillis,
                isArabic,
                config.numeralStyle,
                schedule.utcOffsetSeconds
            )
            title = if (isArabic) {
                "إقامة صلاة ${activeIqama.prayerNameAr} · $iqamaTimeLabel"
            } else {
                "Iqama: ${activeIqama.prayerNameEn} · $iqamaTimeLabel"
            }
            targetWhenMillis = activeIqama.iqamaTimeMillis
            accentColor = Color.parseColor("#34D399")
        } else {
            val timeLabel = PrayerEngine.formatTime12h(
                next.epochMillis,
                isArabic,
                config.numeralStyle,
                schedule.utcOffsetSeconds
            )
            title = if (isArabic) {
                "الصلاة القادمة: ${next.name.labelAr} · $timeLabel"
            } else {
                "Next Prayer: ${next.name.labelEn} · $timeLabel"
            }
            targetWhenMillis = next.epochMillis
            accentColor = Color.parseColor("#E8C680")
        }

        val ramadanTag = if (RamadanRepository.getInstance(context).isRamadanModeActive(prayerCfg.hijriOffsetDays, now)) {
            val fajrMs = schedule.entryFor(PrayerName.FAJR)?.epochMillis
            val maghribMs = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
            if (fajrMs != null && maghribMs != null) {
                val isFastingDaytime = now in fajrMs until maghribMs
                if (isFastingDaytime) {
                    val remMs = (maghribMs - now).coerceAtLeast(0L)
                    val remStr = PrayerEngine.formatRemainingCompact(remMs, isArabic, config.numeralStyle)
                    if (isArabic) "🌙 الإفطار بعد $remStr" else "🌙 Iftar in $remStr"
                } else {
                    val targetFajrMs = if (now < fajrMs) {
                        fajrMs
                    } else {
                        PrayerEngine.computeForContext(context, now + 86_400_000L)
                            .entryFor(PrayerName.FAJR)?.epochMillis ?: (fajrMs + 86_400_000L)
                    }
                    val remMs = (targetFajrMs - now).coerceAtLeast(0L)
                    val remStr = PrayerEngine.formatRemainingCompact(remMs, isArabic, config.numeralStyle)
                    if (isArabic) "🌙 الإمساك بعد $remStr" else "🌙 Suhoor in $remStr"
                }
            } else null
        } else null

        val baseBody = if (isArabic) {
            "${schedule.cityName} · ${schedule.hijriDateAr}"
        } else {
            "${schedule.cityName} · ${schedule.hijriDateEn}"
        }
        val body = if (ramadanTag != null) "$ramadanTag · $baseBody" else baseBody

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
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(body)
            .setWhen(targetWhenMillis)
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
