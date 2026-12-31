package app.miad.countdown.widget

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.FullWeatherReport
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.WeatherAdvisor
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.receiver.WeatherAlertReceiver
import java.util.Calendar

object WeatherAlertScheduler {
    private const val REFRESH_REQUEST_CODE = 6001
    private const val MORNING_BRIEF_CODE = 6002
    private const val PERIODIC_ALERT_CODE = 6003
    const val ACTION_MORNING_BRIEF = "app.miad.countdown.ACTION_MORNING_BRIEF"
    const val ACTION_WEATHER_ALERT_CHECK = "app.miad.countdown.ACTION_WEATHER_ALERT_CHECK"
    private const val THIRTY_MINUTES_MS = 30L * 60L * 1000L
    private const val THREE_HOURS_MS = 3L * 60L * 60L * 1000L
    private const val ALERT_COOLDOWN_MS = 6L * 60L * 60L * 1000L

    /**
     * Widget-independent 3-hour periodic weather alert check (respects 11 PM – 7 AM quiet hours).
     */
    fun schedulePeriodicAlertCheck(context: Context) {
        val repo = WeatherRepository.getInstance(context)
        val wCfg = repo.readWeatherWidgetConfig()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WeatherAlertReceiver::class.java).apply {
            action = ACTION_WEATHER_ALERT_CHECK
        }
        val pi = PendingIntent.getBroadcast(
            context,
            PERIODIC_ALERT_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!wCfg.alertRain && !wCfg.alertExtremeTemp) {
            alarmManager.cancel(pi)
            return
        }
        val triggerAt = System.currentTimeMillis() + THREE_HOURS_MS
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC, triggerAt, pi)
        }
    }

    fun hasActiveWeatherWidgets(context: Context): Boolean {
        val mgr = android.appwidget.AppWidgetManager.getInstance(context)
        val weatherIds = mgr.getAppWidgetIds(android.content.ComponentName(context, MiadWeatherWidgetProvider::class.java))
        val glanceIds = mgr.getAppWidgetIds(android.content.ComponentName(context, MiadTodayGlanceWidgetProvider::class.java))
        return weatherIds.isNotEmpty() || glanceIds.isNotEmpty()
    }

    fun scheduleWeatherRefresh(context: Context) {
        if (!hasActiveWeatherWidgets(context)) {
            cancelWeatherRefresh(context)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MiadWeatherWidgetProvider::class.java).apply {
            action = MiadWeatherWidgetProvider.ACTION_WEATHER_TICK
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REFRESH_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + THIRTY_MINUTES_MS
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC, triggerAt, pi)
        }
    }

    fun cancelWeatherRefresh(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MiadWeatherWidgetProvider::class.java).apply {
            action = MiadWeatherWidgetProvider.ACTION_WEATHER_TICK
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REFRESH_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    /**
     * Legacy morning brief alarm is now unified into CompanionAlertScheduler to prevent duplicate 7:30 AM notifications.
     * Calling this always cancels any lingering legacy alarm cleanly.
     */
    fun scheduleMorningBrief(context: Context, @Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WeatherAlertReceiver::class.java).apply {
            action = ACTION_MORNING_BRIEF
        }
        val pi = PendingIntent.getBroadcast(
            context,
            MORNING_BRIEF_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    fun evaluateLiveAlerts(context: Context, report: FullWeatherReport) {
        val repo = WeatherRepository.getInstance(context)
        val wCfg = repo.readWeatherWidgetConfig()
        val mCfg = MiadPreferences.getInstance(context).readConfig()
        val now = System.currentTimeMillis()

        // 1. Rain Incoming Alert
        if (wCfg.alertRain) {
            val maxRain = report.hourly.take(4).maxOfOrNull { it.precipProb } ?: 0
            val rainingSoon = report.condition == WeatherCondition.RAIN ||
                report.condition == WeatherCondition.STORM ||
                maxRain >= 65
            if (rainingSoon && (now - repo.getLastAlertTimestamp("rain")) > ALERT_COOLDOWN_MS) {
                repo.setLastAlertTimestamp("rain", now)
                val title = if (mCfg.isArabic) "احتمال أمطار قريباً 🌧" else "Rain Incoming 🌧"
                val body = if (mCfg.isArabic) {
                    "${report.cityName}: احتمال المطر $maxRain% خلال الساعات القادمة."
                } else {
                    "${report.cityName}: $maxRain% rain chance in the next few hours."
                }
                postWeatherNotification(context, 7001, title, body, mCfg.isArabic)
            }
        }

        // 2. Extreme Temperature Alert
        if (wCfg.alertExtremeTemp) {
            val extreme = report.temperatureC >= 38.0 || report.temperatureC <= 5.0
            if (extreme && (now - repo.getLastAlertTimestamp("extreme")) > ALERT_COOLDOWN_MS) {
                repo.setLastAlertTimestamp("extreme", now)
                val tempStr = report.displayTemp(mCfg.tempUnit, mCfg.numeralStyle)
                val title = if (report.temperatureC >= 38.0) {
                    if (mCfg.isArabic) "تنبيه حرارة مرتفعة ☀" else "High Heat Alert ☀"
                } else {
                    if (mCfg.isArabic) "تنبيه برودة شديدة ❄" else "Cold Wave Alert ❄"
                }
                val body = "${report.cityName} ($tempStr) — ${WeatherAdvisor.outfitAndMoodLine(report, mCfg.isArabic)}"
                postWeatherNotification(context, 7002, title, body, mCfg.isArabic)
            }
        }

        // 3. Weather-Reactive Smart Tomorrow Shift Alert (signal-only: max 1/day, quiet hours 22:00-07:00 respected)
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val inQuietHours = currentHour < 7 || currentHour >= 22
        val smartCooldownMs = 22L * 60L * 60L * 1000L
        if ((wCfg.alertRain || wCfg.alertExtremeTemp) && !inQuietHours &&
            (now - repo.getLastAlertTimestamp("smart_shift")) > smartCooldownMs
        ) {
            val today = report.daily.getOrNull(0)
            val tomorrow = report.daily.getOrNull(1)
            if (today != null && tomorrow != null) {
                val tempDelta = tomorrow.maxTempC - today.maxTempC
                val absDelta = kotlin.math.abs(tempDelta)
                val reason = when {
                    tomorrow.precipProb >= 50 || tomorrow.condition == WeatherCondition.STORM -> {
                        val pStr = app.miad.countdown.data.CountdownCalculator.applyNumeralStyle("${tomorrow.precipProb}%", mCfg.numeralStyle)
                        if (mCfg.isArabic) "احتمال أمطار غداً ($pStr) — جهّز مظلتك 🌧" else "Rain expected tomorrow ($pStr) — pack an umbrella 🌧"
                    }
                    report.windKmh >= 32.0 -> {
                        if (mCfg.isArabic) "رياح نشطة وأتربة محتملة — انتبه أثناء الخروج 💨" else "Strong winds expected — stay prepared outdoors 💨"
                    }
                    absDelta >= 5.0 -> {
                        val dStr = app.miad.countdown.data.CountdownCalculator.applyNumeralStyle("${absDelta.toInt()}°", mCfg.numeralStyle)
                        if (tempDelta < 0) {
                            if (mCfg.isArabic) "انخفاض ملحوظ $dStr غداً — خذ ملابس أثقل 🧥" else "Sharp $dStr drop tomorrow — bring an extra layer 🧥"
                        } else {
                            if (mCfg.isArabic) "ارتفاع ملحوظ $dStr غداً — جو أدفأ من اليوم ☀" else "Notable $dStr rise tomorrow — warmer day ahead ☀"
                        }
                    }
                    else -> null
                }
                if (reason != null) {
                    repo.setLastAlertTimestamp("smart_shift", now)
                    val title = if (mCfg.isArabic) "تغيّر ملحوظ في طقس الغد · ${report.cityName}" else "Weather Shift Tomorrow · ${report.cityName}"
                    postWeatherNotification(context, 7004, title, reason, mCfg.isArabic)
                }
            }
        }
    }

    fun postWeatherNotification(
        context: Context,
        notifId: Int,
        title: String,
        body: String,
        isArabic: Boolean
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        NotificationStyleHelper.ensureAllHighPriorityChannels(context, isArabic)
        val channelId = NotificationStyleHelper.CHANNEL_WEATHER

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_WEATHER)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_miad)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        val notification = NotificationStyleHelper
            .applyIbmPlexStyle(context, builder, title, body, isArabic)
            .build()

        try {
            manager.notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission may not be granted on Android 13+.
        }
    }
}
