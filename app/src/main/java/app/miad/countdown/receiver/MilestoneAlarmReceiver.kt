package app.miad.countdown.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.widget.MiadAlarmScheduler
import app.miad.countdown.widget.MiadWidgetProvider

class MilestoneAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val config = MiadPreferences.getInstance(context).readConfig()
        val milestone = intent.getStringExtra(MiadAlarmScheduler.EXTRA_MILESTONE_TYPE) ?: return

        val (title, body, notifId) = when (milestone) {
            MiadAlarmScheduler.MILESTONE_WEEK -> Triple(
                if (config.isArabic) "أسبوع واحد متبقي! ⏳" else "1 Week Left! ⏳",
                if (config.isArabic) "باقي 7 أيام على: ${config.title}" else "7 days until: ${config.title}",
                4001
            )
            MiadAlarmScheduler.MILESTONE_DAY -> Triple(
                if (config.isArabic) "غداً هو الموعد! ✨" else "Tomorrow is the day! ✨",
                if (config.isArabic) "باقي 24 ساعة فقط على: ${config.title}" else "Only 24 hours left until: ${config.title}",
                4002
            )
            MiadAlarmScheduler.MILESTONE_ARRIVAL -> Triple(
                config.celebrationMessage,
                if (config.isArabic) "حان الآن موعد: ${config.title}" else "It's time for: ${config.title}",
                4003
            )
            else -> return
        }

        // Refresh widgets immediately on milestone arrival
        MiadWidgetProvider.updateAllWidgets(context)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "miad_milestones"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                if (config.isArabic) "تنبيهات العدّاد" else "Countdown Milestones",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
        val notification = app.miad.countdown.widget.NotificationStyleHelper
            .applyIbmPlexStyle(context, builder, title, body, config.isArabic)
            .build()

        try {
            manager.notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission may not be granted on Android 13+; silently ignore.
        }
    }
}
