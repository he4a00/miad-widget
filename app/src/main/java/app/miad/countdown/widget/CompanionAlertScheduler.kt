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
    const val KIND_PRE_PRAYER = "pre_prayer_reminder"
    const val KIND_AYAH = "daily_ayah"
    const val KIND_QURAN_WIRD = "quran_wird"
    const val KIND_FRIDAY_KAHF = "friday_kahf"
    const val KIND_FASTING = "sunnah_fasting"
    const val KIND_HADITH = "daily_hadith"
    const val KIND_STREAK_SAVER = "streak_saver"
    const val KIND_RAMADAN_SUHOOR = "ramadan_suhoor"
    const val KIND_FRIDAY_ISTIJABA = "friday_istijaba"
    const val KIND_LAST_THIRD = "last_third"
    const val ACTION_STOP_ADHAN = "app.miad.countdown.ACTION_STOP_ADHAN"

    private const val ALERT_PREFS = "miad_companion_alerts_prefs"
    private const val KEY_RAMADAN_SUHOOR = "ramadan_suhoor_enabled"
    private const val KEY_FRIDAY_ISTIJABA = "friday_istijaba_enabled"
    private const val KEY_LAST_THIRD = "last_third_enabled"

    private const val REQ_MORNING = 7101
    private const val REQ_EVENING = 7102
    private const val REQ_PRAYER_BASE = 7200
    private const val REQ_PRE_PRAYER_BASE = 7250
    private const val REQ_AYAH_BASE = 7300
    private const val REQ_QURAN_WIRD = 7401
    private const val REQ_FRIDAY_KAHF = 7402
    private const val REQ_FASTING = 7410
    private const val REQ_HADITH = 7420
    private const val REQ_STREAK_SAVER = 7430
    private const val REQ_RAMADAN_SUHOOR = 7440
    private const val REQ_FRIDAY_ISTIJABA = 7441
    private const val REQ_LAST_THIRD = 7442

    fun isRamadanSuhoorEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_RAMADAN_SUHOOR, true)

    fun setRamadanSuhoorEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_RAMADAN_SUHOOR, enabled)
            .apply()
    }

    fun isFridayIstijabaEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_FRIDAY_ISTIJABA, false)

    fun setFridayIstijabaEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_FRIDAY_ISTIJABA, enabled)
            .apply()
    }

    fun isLastThirdEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_LAST_THIRD, false)

    fun setLastThirdEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LAST_THIRD, enabled)
            .apply()
    }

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

        // 3. Prayer Adhan + Optional Pre-Prayer Reminders (per-prayer toggles)
        val obligatory = PrayerName.entries.filter { it.isObligatory }
        val preOffsetMs = prayerConfig.prePrayerMinutes.coerceIn(0, 30) * 60_000L
        obligatory.forEachIndexed { idx, prayer ->
            val reqCode = REQ_PRAYER_BASE + idx
            val preReqCode = REQ_PRE_PRAYER_BASE + idx
            if (prayerConfig.isPrayerReminderEnabled(prayer)) {
                val todayTime = schedule.entryFor(prayer)?.epochMillis
                val tomorrowTime = tomorrowSchedule.entryFor(prayer)?.epochMillis
                val triggerAt = if (todayTime != null && todayTime > now + 30_000L) todayTime else tomorrowTime
                if (triggerAt != null) {
                    scheduleOneShot(context, reqCode, triggerAt, KIND_PRAYER, prayer.name)
                }
                if (preOffsetMs > 0L) {
                    val todayPre = todayTime?.minus(preOffsetMs)
                    val tomorrowPre = tomorrowTime?.minus(preOffsetMs)
                    val preTrigger = if (todayPre != null && todayPre > now + 30_000L) todayPre else tomorrowPre
                    if (preTrigger != null) {
                        scheduleOneShot(context, preReqCode, preTrigger, KIND_PRE_PRAYER, prayer.name)
                    }
                } else {
                    cancelAlarm(context, preReqCode)
                }
            } else {
                cancelAlarm(context, reqCode)
                cancelAlarm(context, preReqCode)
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

        // 5. Adaptive Daily Quran Wird Nudge (matches last reading finish time; fallback 9:00 PM) & Friday Al-Kahf (10:00 AM)
        val qRepo = app.miad.countdown.data.QuranRepository.getInstance(context)
        val qCfg = qRepo.readConfig()
        if (qCfg.dailyWirdReminderEnabled) {
            val (wirdHour, wirdMinute) = qRepo.readAdaptiveWirdTime()
            val doneToday = qRepo.isWirdCompletedToday()
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, wirdHour)
                set(Calendar.MINUTE, wirdMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (doneToday || timeInMillis <= now + 30_000L) {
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

        // 6. Sunnah Fasting Evening Reminder (8:30 PM — notifies only when tomorrow is Mon/Thu/White Days)
        if (prayerConfig.fastingRemindersEnabled) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 20)
                set(Calendar.MINUTE, 30)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            scheduleOneShot(context, REQ_FASTING, cal.timeInMillis, KIND_FASTING, null)
        } else {
            cancelAlarm(context, REQ_FASTING)
        }

        // 7. Daily Hadith Reminder (1:00 PM — optional, enabled in HadithScreen)
        if (app.miad.countdown.data.HadithRepository.getInstance(context).isDailyNotificationEnabled()) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 13)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            scheduleOneShot(context, REQ_HADITH, cal.timeInMillis, KIND_HADITH, null)
        } else {
            cancelAlarm(context, REQ_HADITH)
        }

        // 8. Gentle Late-Evening Streak-Saver Nudge (10:30 PM — opt-in, fires only if streak >= 2 & unlogged today)
        if (app.miad.countdown.data.StreakStatsRepository.getInstance(context).isStreakSaverEnabled()) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 22)
                set(Calendar.MINUTE, 30)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            scheduleOneShot(context, REQ_STREAK_SAVER, cal.timeInMillis, KIND_STREAK_SAVER, null)
        } else {
            cancelAlarm(context, REQ_STREAK_SAVER)
        }

        // 9. Ramadan Suhoor Alert (45 minutes before Fajr when Ramadan Mode is active)
        val ramadanActive = app.miad.countdown.data.RamadanRepository.getInstance(context)
            .isRamadanModeActive(prayerConfig.hijriOffsetDays, now)
        if (ramadanActive && isRamadanSuhoorEnabled(context)) {
            val suhoorOffsetMs = 45L * 60_000L
            val todaySuhoor = schedule.entryFor(PrayerName.FAJR)?.epochMillis?.minus(suhoorOffsetMs)
            val tomorrowSuhoor = tomorrowSchedule.entryFor(PrayerName.FAJR)?.epochMillis?.minus(suhoorOffsetMs)
            val triggerAt = if (todaySuhoor != null && todaySuhoor > now + 30_000L) todaySuhoor else tomorrowSuhoor
            if (triggerAt != null) {
                scheduleOneShot(context, REQ_RAMADAN_SUHOOR, triggerAt, KIND_RAMADAN_SUHOOR, null)
            } else {
                cancelAlarm(context, REQ_RAMADAN_SUHOOR)
            }
        } else {
            cancelAlarm(context, REQ_RAMADAN_SUHOOR)
        }

        // 10. Friday Sa'at al-Istijaba Alert (Fridays 60 minutes before Maghrib)
        if (isFridayIstijabaEnabled(context)) {
            var fridayTarget: Long? = null
            val probe = Calendar.getInstance().apply { timeInMillis = now }
            for (dayOffset in 0..7) {
                if (dayOffset > 0) {
                    probe.add(Calendar.DAY_OF_YEAR, 1)
                    probe.set(Calendar.HOUR_OF_DAY, 12)
                    probe.set(Calendar.MINUTE, 0)
                    probe.set(Calendar.SECOND, 0)
                    probe.set(Calendar.MILLISECOND, 0)
                }
                if (probe.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) {
                    val friSchedule = if (dayOffset == 0) {
                        schedule
                    } else {
                        PrayerEngine.computeForContext(context, probe.timeInMillis)
                    }
                    val friMaghrib = friSchedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
                    val candidate = friMaghrib?.minus(60L * 60_000L)
                    if (candidate != null && candidate > now + 30_000L) {
                        fridayTarget = candidate
                        break
                    }
                }
            }
            if (fridayTarget != null) {
                scheduleOneShot(context, REQ_FRIDAY_ISTIJABA, fridayTarget, KIND_FRIDAY_ISTIJABA, null)
            } else {
                cancelAlarm(context, REQ_FRIDAY_ISTIJABA)
            }
        } else {
            cancelAlarm(context, REQ_FRIDAY_ISTIJABA)
        }

        // 11. Nightly Last Third of Night Alert (computed Last Third start from Maghrib to next Fajr)
        if (isLastThirdEnabled(context)) {
            var lastThirdTrigger: Long? = null
            val yesterdayMillis = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, -1)
            }.timeInMillis
            val yesterdaySchedule = PrayerEngine.computeForContext(context, yesterdayMillis)
            val yMaghrib = yesterdaySchedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
            val todayFajr = schedule.entryFor(PrayerName.FAJR)?.epochMillis
            if (yMaghrib != null && todayFajr != null && todayFajr > yMaghrib) {
                val earlyMorningLastThird = yMaghrib + ((todayFajr - yMaghrib) * 2L) / 3L
                if (earlyMorningLastThird > now + 30_000L) {
                    lastThirdTrigger = earlyMorningLastThird
                }
            }
            if (lastThirdTrigger == null) {
                val todayMaghrib = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
                val tomorrowFajr = tomorrowSchedule.entryFor(PrayerName.FAJR)?.epochMillis
                if (todayMaghrib != null && tomorrowFajr != null && tomorrowFajr > todayMaghrib) {
                    val tonightLastThird = todayMaghrib + ((tomorrowFajr - todayMaghrib) * 2L) / 3L
                    if (tonightLastThird > now + 30_000L) {
                        lastThirdTrigger = tonightLastThird
                    }
                }
            }
            if (lastThirdTrigger != null) {
                scheduleOneShot(context, REQ_LAST_THIRD, lastThirdTrigger, KIND_LAST_THIRD, null)
            } else {
                cancelAlarm(context, REQ_LAST_THIRD)
            }
        } else {
            cancelAlarm(context, REQ_LAST_THIRD)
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
