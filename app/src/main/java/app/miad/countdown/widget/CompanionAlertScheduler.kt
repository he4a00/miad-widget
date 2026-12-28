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
    const val KIND_AYAH = "daily_ayah"
    const val KIND_QURAN_WIRD = "quran_wird"
    const val KIND_FRIDAY_KAHF = "friday_kahf"

    private const val REQ_MORNING = 7101
    private const val REQ_EVENING = 7102
    private const val REQ_PRAYER_BASE = 7200
    private const val REQ_AYAH_BASE = 7300
    private const val REQ_QURAN_WIRD = 7401
    private const val REQ_FRIDAY_KAHF = 7402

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

        // 4. Configurable Offline Daily Quran Ayah Notifications (0, 1, 2, 3, or 5 times/day)
        val ayahFreq = app.miad.countdown.data.QuranAyahRepository.getInstance(context).readDailyNotificationCount()
        val slots = ayahSlotsFor(ayahFreq)
        for (idx in 0 until 5) {
            val reqCode = REQ_AYAH_BASE + idx
            if (idx < slots.size) {
                val (hour, minute) = slots[idx]
                val cal = Calendar.getInstance().apply {
                    timeInMillis = now
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= now + 30_000L) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                scheduleOneShot(context, reqCode, cal.timeInMillis, KIND_AYAH, null)
            } else {
                cancelAlarm(context, reqCode)
            }
        }

        // 5. Gentle Daily Quran Wird Nudge (9:00 PM) & Friday Surah Al-Kahf Reminder (10:00 AM)
        val qCfg = app.miad.countdown.data.QuranRepository.getInstance(context).readConfig()
        if (qCfg.dailyWirdReminderEnabled) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 21)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            scheduleOneShot(context, REQ_QURAN_WIRD, cal.timeInMillis, KIND_QURAN_WIRD, null)
        } else {
            cancelAlarm(context, REQ_QURAN_WIRD)
        }

        if (qCfg.fridayKahfReminderEnabled) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                while (get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY || timeInMillis <= now + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            scheduleOneShot(context, REQ_FRIDAY_KAHF, cal.timeInMillis, KIND_FRIDAY_KAHF, null)
        } else {
            cancelAlarm(context, REQ_FRIDAY_KAHF)
        }
    }

    fun ayahSlotsFor(freq: Int): List<Pair<Int, Int>> = when (freq) {
        1 -> listOf(11 to 0)
        2 -> listOf(10 to 0, 18 to 30)
        3 -> listOf(9 to 30, 14 to 30, 20 to 30)
        5 -> listOf(8 to 30, 11 to 30, 14 to 30, 17 to 30, 21 to 0)
        else -> emptyList()
    }

    fun formatAyahScheduleLabel(
        freq: Int,
        isArabic: Boolean,
        numeralStyle: app.miad.countdown.data.NumeralStyle
    ): String {
        val slots = ayahSlotsFor(freq)
        if (slots.isEmpty()) return if (isArabic) "الإشعارات متوقفة" else "Notifications off"
        val formatted = slots.joinToString(" · ") { (h, m) ->
            val isPm = h >= 12
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            val raw = if (m == 0) "$h12:00" else String.format(java.util.Locale.US, "%d:%02d", h12, m)
            val suffix = if (isArabic) (if (isPm) "م" else "ص") else (if (isPm) "PM" else "AM")
            "${app.miad.countdown.data.CountdownCalculator.applyNumeralStyle(raw, numeralStyle)} $suffix"
        }
        return if (isArabic) "المواعيد: $formatted" else "Times: $formatted"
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
