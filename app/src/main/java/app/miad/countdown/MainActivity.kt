package app.miad.countdown

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.ui.MiadApp
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.MiadAdhkarWidgetProvider
import app.miad.countdown.widget.MiadAlarmScheduler
import app.miad.countdown.widget.MiadTodayGlanceWidgetProvider
import app.miad.countdown.widget.MiadWeatherWidgetProvider
import app.miad.countdown.widget.MiadWidgetProvider
import app.miad.countdown.widget.WeatherAlertScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var startDestination by mutableStateOf(DEST_COUNTDOWN)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        startDestination = resolveDestination(intent)

        // Offload widget rendering & alarm scheduling off main thread for instant cold start
        val appCtx = applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            val config = MiadPreferences.getInstance(appCtx).readConfig()
            MiadWidgetProvider.updateAllWidgets(appCtx)
            MiadAlarmScheduler.scheduleMilestones(appCtx, config)
            MiadWeatherWidgetProvider.updateAllWidgets(appCtx)
            MiadAdhkarWidgetProvider.updateAllWidgets(appCtx)
            MiadTodayGlanceWidgetProvider.updateAllWidgets(appCtx)
            WeatherAlertScheduler.scheduleWeatherRefresh(appCtx)
            WeatherAlertScheduler.scheduleMorningBrief(appCtx, false)
            CompanionAlertScheduler.rescheduleAll(appCtx)
        }

        setContent {
            MiadApp(initialDestination = startDestination)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startDestination = resolveDestination(intent)
    }

    private fun resolveDestination(intent: Intent?): String {
        return intent?.getStringExtra(EXTRA_START_DESTINATION) ?: DEST_COUNTDOWN
    }

    companion object {
        const val EXTRA_START_DESTINATION = "start_destination"
        const val DEST_COUNTDOWN = "countdown"
        const val DEST_WEATHER = "weather"
        const val DEST_PRAYER = "prayer"
        const val DEST_ADHKAR = "adhkar"
    }
}
