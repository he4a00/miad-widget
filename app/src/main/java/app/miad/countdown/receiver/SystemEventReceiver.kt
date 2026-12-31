package app.miad.countdown.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.MiadAdhkarWidgetProvider
import app.miad.countdown.widget.MiadAlarmScheduler
import app.miad.countdown.widget.MiadTodayGlanceWidgetProvider
import app.miad.countdown.widget.MiadWeatherWidgetProvider
import app.miad.countdown.widget.MiadWidgetProvider
import app.miad.countdown.widget.WeatherAlertScheduler

class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val config = MiadPreferences.getInstance(context).readConfig()
        val weatherConfig = WeatherRepository.getInstance(context).readWeatherWidgetConfig()

        MiadWidgetProvider.updateAllWidgets(context)
        MiadAlarmScheduler.scheduleNextMinuteTick(context)
        MiadAlarmScheduler.scheduleMilestones(context, config)

        MiadWeatherWidgetProvider.updateAllWidgets(context)
        MiadAdhkarWidgetProvider.updateAllWidgets(context)
        MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
        WeatherAlertScheduler.scheduleWeatherRefresh(context)
        WeatherAlertScheduler.scheduleMorningBrief(context, weatherConfig.alertMorningBrief)
        WeatherAlertScheduler.schedulePeriodicAlertCheck(context)
        CompanionAlertScheduler.rescheduleAll(context)
    }
}
