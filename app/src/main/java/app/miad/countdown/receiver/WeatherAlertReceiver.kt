package app.miad.countdown.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.WeatherAdvisor
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.widget.MiadWeatherWidgetProvider
import app.miad.countdown.widget.WeatherAlertScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WeatherAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != WeatherAlertScheduler.ACTION_MORNING_BRIEF &&
            action != WeatherAlertScheduler.ACTION_WEATHER_ALERT_CHECK
        ) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = WeatherRepository.getInstance(appContext)
                val wCfg = repo.readWeatherWidgetConfig()
                val mCfg = MiadPreferences.getInstance(appContext).readConfig()

                if (action == WeatherAlertScheduler.ACTION_WEATHER_ALERT_CHECK) {
                    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                    val inQuietHours = hour >= 23 || hour < 7
                    if (!inQuietHours && (wCfg.alertRain || wCfg.alertExtremeTemp)) {
                        val report = repo.fetchFullReport(repo.getActiveCity(), force = true)
                        if (report != null) {
                            WeatherAlertScheduler.evaluateLiveAlerts(appContext, report)
                        }
                    }
                    WeatherAlertScheduler.schedulePeriodicAlertCheck(appContext)
                    return@launch
                }

                val report = repo.fetchFullReport(repo.getActiveCity(), force = true)
                if (report != null && wCfg.alertMorningBrief) {
                    val temp = report.displayTemp(mCfg.tempUnit, mCfg.numeralStyle)
                    val hl = report.displayHighLow(mCfg.tempUnit, mCfg.numeralStyle, mCfg.isArabic)
                    val title = if (mCfg.isArabic) {
                        "صباح الخير · ${report.cityName} $temp"
                    } else {
                        "Morning Brief · ${report.cityName} $temp"
                    }
                    val body = "${report.conditionLabel(mCfg.isArabic)} ($hl) — ${WeatherAdvisor.outfitAndMoodLine(report, mCfg.isArabic)}"
                    WeatherAlertScheduler.postWeatherNotification(appContext, 7003, title, body, mCfg.isArabic)
                }
                MiadWeatherWidgetProvider.updateAllWidgets(appContext)
                // Re-schedule for tomorrow 7:30 AM
                WeatherAlertScheduler.scheduleMorningBrief(appContext, wCfg.alertMorningBrief)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
