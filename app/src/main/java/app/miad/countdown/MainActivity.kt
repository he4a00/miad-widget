package app.miad.countdown

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.ui.MiadApp
import app.miad.countdown.widget.MiadAlarmScheduler
import app.miad.countdown.widget.MiadWidgetProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Ensure widget ticks and milestones stay active whenever the app opens
        val config = MiadPreferences.getInstance(this).readConfig()
        MiadWidgetProvider.updateAllWidgets(this)
        MiadAlarmScheduler.scheduleMilestones(this, config)

        setContent {
            MiadApp()
        }
    }
}
