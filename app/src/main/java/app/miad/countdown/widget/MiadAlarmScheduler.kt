package app.miad.countdown.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.receiver.MilestoneAlarmReceiver
import java.util.Calendar

object MiadAlarmScheduler {
    const val ACTION_TICK = "app.miad.countdown.ACTION_TICK"
    private const val TICK_REQUEST_CODE = 1001
    private const val MILESTONE_WEEK_CODE = 2001
    private const val MILESTONE_DAY_CODE = 2002
    private const val MILESTONE_ARRIVAL_CODE = 2003

    const val EXTRA_MILESTONE_TYPE = "milestone_type"
    const val EXTRA_MILESTONE_DAYS = "milestone_days"
    const val MILESTONE_WEEK = "week"
    const val MILESTONE_DAY = "day"
    const val MILESTONE_ARRIVAL = "arrival"
    const val MILESTONE_CUSTOM_DAYS = "custom_days"
    private const val MILESTONE_CUSTOM_BASE_CODE = 2100
    private const val MAX_CUSTOM_SLOTS = 12

    fun hasActiveMinuteWidgets(context: Context): Boolean {
        val mgr = android.appwidget.AppWidgetManager.getInstance(context)
        val countdownIds = mgr.getAppWidgetIds(android.content.ComponentName(context, MiadWidgetProvider::class.java))
        val glanceIds = mgr.getAppWidgetIds(android.content.ComponentName(context, MiadTodayGlanceWidgetProvider::class.java))
        return countdownIds.isNotEmpty() || glanceIds.isNotEmpty()
    }

    fun scheduleNextMinuteTick(context: Context) {
        if (!hasActiveMinuteWidgets(context)) {
            cancelMinuteTicks(context)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MiadWidgetProvider::class.java).apply {
            action = ACTION_TICK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            TICK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val isScreenOn = powerManager?.isInteractive ?: true

        val nextTickMillis = if (isScreenOn) {
            Calendar.getInstance().apply {
                add(Calendar.MINUTE, 1)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 100)
            }.timeInMillis
        } else {
            // Battery discipline: when screen is off, defer wakeups to 15-minute intervals
            System.currentTimeMillis() + 15L * 60_000L
        }

        try {
            if (!isScreenOn) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, nextTickMillis, pendingIntent)
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTickMillis, pendingIntent)
            } else {
                alarmManager.setWindow(AlarmManager.RTC_WAKEUP, nextTickMillis, 5_000L, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setWindow(AlarmManager.RTC, nextTickMillis, 10_000L, pendingIntent)
        }
    }

    fun cancelMinuteTicks(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MiadWidgetProvider::class.java).apply {
            action = ACTION_TICK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            TICK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleMilestones(context: Context, config: MiadConfig) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val weekMillis = 7L * 24L * 60L * 60L * 1000L
        val dayMillis = 24L * 60L * 60L * 1000L

        updateMilestoneAlarm(
            context = context,
            alarmManager = alarmManager,
            requestCode = MILESTONE_WEEK_CODE,
            milestoneType = MILESTONE_WEEK,
            triggerAt = config.targetEpochMillis - weekMillis,
            enabled = config.alertWeekBefore && (config.targetEpochMillis - weekMillis) > now
        )
        updateMilestoneAlarm(
            context = context,
            alarmManager = alarmManager,
            requestCode = MILESTONE_DAY_CODE,
            milestoneType = MILESTONE_DAY,
            triggerAt = config.targetEpochMillis - dayMillis,
            enabled = config.alertDayBefore && (config.targetEpochMillis - dayMillis) > now
        )
        updateMilestoneAlarm(
            context = context,
            alarmManager = alarmManager,
            requestCode = MILESTONE_ARRIVAL_CODE,
            milestoneType = MILESTONE_ARRIVAL,
            triggerAt = config.targetEpochMillis,
            enabled = config.alertOnArrival && config.targetEpochMillis > now
        )

        val customSorted = config.customMilestoneDays
            .filter { it in 1..365 && it != 7 && it != 1 }
            .sorted()
            .take(MAX_CUSTOM_SLOTS)
        for (slot in 0 until MAX_CUSTOM_SLOTS) {
            val days = customSorted.getOrNull(slot)
            val triggerAt = if (days != null) config.targetEpochMillis - days * dayMillis else 0L
            updateMilestoneAlarm(
                context = context,
                alarmManager = alarmManager,
                requestCode = MILESTONE_CUSTOM_BASE_CODE + slot,
                milestoneType = MILESTONE_CUSTOM_DAYS,
                triggerAt = triggerAt,
                enabled = days != null && triggerAt > now,
                customDays = days ?: 0
            )
        }
    }

    private fun updateMilestoneAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        milestoneType: String,
        triggerAt: Long,
        enabled: Boolean,
        customDays: Int = 0
    ) {
        val intent = Intent(context, MilestoneAlarmReceiver::class.java).apply {
            putExtra(EXTRA_MILESTONE_TYPE, milestoneType)
            if (customDays > 0) putExtra(EXTRA_MILESTONE_DAYS, customDays)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        if (!enabled) return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }
}
