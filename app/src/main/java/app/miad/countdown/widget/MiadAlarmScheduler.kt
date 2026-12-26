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
    const val MILESTONE_WEEK = "week"
    const val MILESTONE_DAY = "day"
    const val MILESTONE_ARRIVAL = "arrival"

    fun scheduleNextMinuteTick(context: Context) {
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

        val nextMinute = Calendar.getInstance().apply {
            add(Calendar.MINUTE, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 150)
        }.timeInMillis

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, nextMinute, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC, nextMinute, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC, nextMinute, pendingIntent)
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
    }

    private fun updateMilestoneAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        milestoneType: String,
        triggerAt: Long,
        enabled: Boolean
    ) {
        val intent = Intent(context, MilestoneAlarmReceiver::class.java).apply {
            putExtra(EXTRA_MILESTONE_TYPE, milestoneType)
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
