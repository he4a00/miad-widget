package app.miad.countdown

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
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
    private var focusReaderRequestId by mutableStateOf(0)
    private var openSurahRequest by mutableStateOf(0)
    private var openAyahRequest by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        startDestination = resolveDestination(intent)
        if (intent?.getBooleanExtra(EXTRA_OPEN_FOCUS_READER, false) == true) {
            focusReaderRequestId++
        }
        openSurahRequest = intent?.getIntExtra(EXTRA_OPEN_SURAH, 0) ?: 0
        openAyahRequest = intent?.getIntExtra(EXTRA_OPEN_AYAH, 0) ?: 0

        // Offload widget rendering & alarm scheduling off main thread for instant cold start
        val appCtx = applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            val config = MiadPreferences.getInstance(appCtx).readConfig()
            MiadWidgetProvider.updateAllWidgets(appCtx)
            MiadAlarmScheduler.scheduleMilestones(appCtx, config)
            MiadWeatherWidgetProvider.updateAllWidgets(appCtx)
            MiadAdhkarWidgetProvider.updateAllWidgets(appCtx)
            MiadTodayGlanceWidgetProvider.updateAllWidgets(appCtx)
            app.miad.countdown.widget.MiadQuranWirdWidgetProvider.updateAllWidgets(appCtx)
            WeatherAlertScheduler.scheduleWeatherRefresh(appCtx)
            WeatherAlertScheduler.scheduleMorningBrief(appCtx, false)
            CompanionAlertScheduler.rescheduleAll(appCtx)
        }

        setContent {
            var showSplash by androidx.compose.runtime.remember { mutableStateOf(true) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(520L)
                showSplash = false
            }
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.fillMaxSize()
            ) {
                MiadApp(
                    initialDestination = startDestination,
                    focusReaderRequestId = focusReaderRequestId,
                    openSurahRequest = openSurahRequest,
                    openAyahRequest = openAyahRequest
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = showSplash,
                    exit = androidx.compose.animation.fadeOut(
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 360)
                    )
                ) {
                    MiadSplashOverlay()
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun MiadSplashOverlay() {
        val isArabic = androidx.compose.runtime.remember {
            MiadPreferences.getInstance(applicationContext).readConfig().isArabic
        }
        val font = androidx.compose.ui.text.font.FontFamily(
            androidx.compose.ui.text.font.Font(R.font.ibm_plex_sans_arabic_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold),
            androidx.compose.ui.text.font.Font(R.font.ibm_plex_sans_arabic_regular, androidx.compose.ui.text.font.FontWeight.Normal)
        )
        androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color(0xFF0B101D)),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Miad",
                    modifier = androidx.compose.ui.Modifier.size(112.dp)
                )
                androidx.compose.material3.Text(
                    text = if (isArabic) "ميعاد" else "Miad",
                    fontFamily = font,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    fontSize = androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp),
                    color = androidx.compose.ui.graphics.Color(0xFFF7EFE0)
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startDestination = resolveDestination(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_FOCUS_READER, false)) {
            focusReaderRequestId++
        }
        openSurahRequest = intent.getIntExtra(EXTRA_OPEN_SURAH, 0)
        openAyahRequest = intent.getIntExtra(EXTRA_OPEN_AYAH, 0)
    }

    private fun resolveDestination(intent: Intent?): String {
        if (intent?.action == android.service.quicksettings.TileService.ACTION_QS_TILE_PREFERENCES) {
            return DEST_PRAYER
        }
        return intent?.getStringExtra(EXTRA_START_DESTINATION) ?: DEST_COUNTDOWN
    }

    companion object {
        const val EXTRA_START_DESTINATION = "start_destination"
        const val EXTRA_OPEN_FOCUS_READER = "open_focus_reader"
        const val EXTRA_OPEN_SURAH = "open_surah"
        const val EXTRA_OPEN_AYAH = "open_ayah"
        const val DEST_COUNTDOWN = "countdown"
        const val DEST_WEATHER = "weather"
        const val DEST_PRAYER = "prayer"
        const val DEST_QURAN = "quran"
        const val DEST_ADHKAR = "adhkar"
    }
}
