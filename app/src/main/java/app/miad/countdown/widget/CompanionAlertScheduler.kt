package app.miad.countdown.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.receiver.CompanionAlertReceiver
import java.util.Calendar

object CompanionAlertScheduler {

    const val EXTRA_ALERT_KIND = "alert_kind"
    const val EXTRA_PRAYER_NAME = "prayer_name"

    const val KIND_MORNING_BRIEF = "morning_brief"
    const val KIND_EVENING_BRIEF = "evening_brief"
    const val KIND_PRAYER = "prayer_reminder"

    private const val REQ_MORNING = 7101
    private const val REQ_EVENING = 7102
    private const val REQ_PRAYER_BASE = 7200

    fun rescheduleAll(context: Context) {
        val prayerConfig = PrayerRepository.getInstance(context).readConfig()
        val now = System.currentTimeMillis()
        val schedule = PrayerEngine.computeForContext(context, now)

        // 1. Morning Companion Brief at 7:30 AM
        if (prayerConfig.morningBriefEnabled) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 7)
                set(Calendar.MINUTE, 30)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            scheduleOneShot(context, REQ_MORNING, cal.timeInMillis, KIND_MORNING_BRIEF, null)
        } else {
            cancelAlarm(context, REQ_MORNING)
        }

        val tomorrowMillis = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        val tomorrowSchedule = PrayerEngine.computeForContext(context, tomorrowMillis)

        // 2. Evening Companion Brief synced to city's Maghrib time
        if (prayerConfig.eveningBriefEnabled) {
            val todayMaghrib = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
            val targetMillis = if (todayMaghrib != null && todayMaghrib > now + 30_000L) {
                todayMaghrib
            } else {
                tomorrowSchedule.entryFor(PrayerName.MAGHRIB)?.epochMillis ?: tomorrowMillis
            }
            scheduleOneShot(context, REQ_EVENING, targetMillis, KIND_EVENING_BRIEF, null)
        } else {
            cancelAlarm(context, REQ_EVENING)
        }

        // 3. Optional Prayer Reminders (off by default, per-prayer chips)
        val obligatory = PrayerName.entries.filter { it.isObligatory }
        obligatory.forEachIndexed { idx, prayer ->
            val reqCode = REQ_PRAYER_BASE + idx
            if (prayerConfig.isPrayerReminderEnabled(prayer)) {
                val todayTime = schedule.entryFor(prayer)?.epochMillis
                val triggerAt = if (todayTime != null && todayTime > now + 30_000L) {
                    todayTime
                } else {
                    tomorrowSchedule.entryFor(prayer)?.epochMillis
                }
                if (triggerAt != null) {
                    scheduleOneShot(context, reqCode, triggerAt, KIND_PRAYER, prayer.name)
                }
            } else {
                cancelAlarm(context, reqCode)
            }
        }
    }

    private fun scheduleOneShot(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        kind: String,
        prayerName: String?
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CompanionAlertReceiver::class.java).apply {
            putExtra(EXTRA_ALERT_KIND, kind)
            if (prayerName != null) putExtra(EXTRA_PRAYER_NAME, prayerName)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancelAlarm(context: Context, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CompanionAlertReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }
}
