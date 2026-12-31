package app.miad.countdown

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import app.miad.countdown.widget.NotificationStyleHelper
import app.miad.countdown.widget.WeatherAlertScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var startDestination by mutableStateOf(DEST_COUNTDOWN)
    private var focusReaderRequestId by mutableStateOf(0)
    private var openSurahRequest by mutableStateOf(0)
    private var openAyahRequest by mutableStateOf(0)
    private var openQiblaRequest by mutableStateOf(0)
    private var openHadithId by mutableStateOf(0)

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (app.miad.countdown.ui.VolumeKeyDispatcher.handleKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyLaunchIntent(intent)

        // Offload widget rendering & alarm scheduling off main thread for instant cold start
        val appCtx = applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            val config = MiadPreferences.getInstance(appCtx).readConfig()
            NotificationStyleHelper.ensureAllHighPriorityChannels(appCtx, config.isArabic)
            app.miad.countdown.widget.LivePrayerNotificationHelper.refresh(appCtx)
            MiadWidgetProvider.updateAllWidgets(appCtx)
            MiadAlarmScheduler.scheduleMilestones(appCtx, config)
            MiadWeatherWidgetProvider.updateAllWidgets(appCtx)
            MiadAdhkarWidgetProvider.updateAllWidgets(appCtx)
            MiadTodayGlanceWidgetProvider.updateAllWidgets(appCtx)
            app.miad.countdown.widget.MiadQuranWirdWidgetProvider.updateAllWidgets(appCtx)
            app.miad.countdown.widget.MiadHadithWidgetProvider.updateAllWidgets(appCtx)
            WeatherAlertScheduler.scheduleWeatherRefresh(appCtx)
            WeatherAlertScheduler.scheduleMorningBrief(appCtx, false)
            WeatherAlertScheduler.schedulePeriodicAlertCheck(appCtx)
            CompanionAlertScheduler.rescheduleAll(appCtx)
        }

        setContent {
            var showSplash by androidx.compose.runtime.remember { mutableStateOf(true) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(760L)
                showSplash = false
            }
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.fillMaxSize()
            ) {
                MiadApp(
                    initialDestination = startDestination,
                    focusReaderRequestId = focusReaderRequestId,
                    openSurahRequest = openSurahRequest,
                    openAyahRequest = openAyahRequest,
                    openQiblaRequest = openQiblaRequest,
                    openHadithId = openHadithId
                )
                app.miad.countdown.ui.ShareCardPreviewHost()
                androidx.compose.animation.AnimatedVisibility(
                    visible = showSplash,
                    exit = androidx.compose.animation.fadeOut(
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 400)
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
            androidx.compose.ui.text.font.Font(R.font.ibm_plex_sans_arabic_bold, androidx.compose.ui.text.font.FontWeight.Bold),
            androidx.compose.ui.text.font.Font(R.font.ibm_plex_sans_arabic_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold),
            androidx.compose.ui.text.font.Font(R.font.ibm_plex_sans_arabic_regular, androidx.compose.ui.text.font.FontWeight.Normal)
        )
        var appeared by androidx.compose.runtime.remember { mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(Unit) { appeared = true }
        val scale by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (appeared) 1f else 0.92f,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 520),
            label = "splash_scale"
        )
        val alpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (appeared) 1f else 0f,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 420),
            label = "splash_alpha"
        )

        androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.Color(0xFF070B16),
                            androidx.compose.ui.graphics.Color(0xFF0A1020),
                            androidx.compose.ui.graphics.Color(0xFF060912)
                        )
                    )
                ),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            // Soft radial golden halo behind the emblem
            androidx.compose.foundation.Canvas(
                modifier = androidx.compose.ui.Modifier.size(310.dp)
            ) {
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            androidx.compose.ui.graphics.Color(0x38E8C680),
                            androidx.compose.ui.graphics.Color(0x12E8C680),
                            androidx.compose.ui.graphics.Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension / 2f
                    )
                )
            }

            androidx.compose.foundation.layout.Column(
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                modifier = androidx.compose.ui.Modifier
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        alpha = alpha
                    )
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .size(128.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(32.dp))
                        .border(
                            width = 1.dp,
                            color = androidx.compose.ui.graphics.Color(0x44E8C680),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
                        )
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_launcher_art),
                        contentDescription = "Miad",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = androidx.compose.ui.Modifier.fillMaxSize()
                    )
                }

                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.size(4.dp))

                androidx.compose.material3.Text(
                    text = if (isArabic) "ميعاد" else "Miad",
                    fontFamily = font,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = androidx.compose.ui.unit.TextUnit(28f, androidx.compose.ui.unit.TextUnitType.Sp),
                    color = androidx.compose.ui.graphics.Color(0xFFF8F1E3)
                )
                androidx.compose.material3.Text(
                    text = if (isArabic) "رفيق يومك" else "Your Daily Companion",
                    fontFamily = font,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                    fontSize = androidx.compose.ui.unit.TextUnit(13.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                    color = androidx.compose.ui.graphics.Color(0xB8E8C680)
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyLaunchIntent(intent)
    }

    private fun applyLaunchIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_SHORTCUT_MUSHAF -> {
                val bm = app.miad.countdown.data.QuranRepository.getInstance(applicationContext).readBookmark()
                startDestination = DEST_QURAN
                openSurahRequest = bm.surahNumber
                openAyahRequest = bm.ayahNumber
                return
            }
            ACTION_SHORTCUT_ADHKAR -> {
                startDestination = DEST_ADHKAR
                focusReaderRequestId++
                return
            }
            ACTION_SHORTCUT_QIBLA -> {
                startDestination = DEST_PRAYER
                openQiblaRequest++
                return
            }
        }
        startDestination = resolveDestination(intent)
        if (intent?.getBooleanExtra(EXTRA_OPEN_FOCUS_READER, false) == true) {
            focusReaderRequestId++
        }
        openSurahRequest = intent?.getIntExtra(EXTRA_OPEN_SURAH, 0) ?: 0
        openAyahRequest = intent?.getIntExtra(EXTRA_OPEN_AYAH, 0) ?: 0
        openHadithId = intent?.getIntExtra(EXTRA_OPEN_HADITH_ID, 0) ?: 0
    }

    private fun resolveDestination(intent: Intent?): String {
        if (intent?.action == android.service.quicksettings.TileService.ACTION_QS_TILE_PREFERENCES) {
            return DEST_PRAYER
        }
        return intent?.getStringExtra(EXTRA_START_DESTINATION) ?: DEST_COUNTDOWN
    }

    companion object {
        const val ACTION_SHORTCUT_MUSHAF = "app.miad.countdown.ACTION_SHORTCUT_MUSHAF"
        const val ACTION_SHORTCUT_ADHKAR = "app.miad.countdown.ACTION_SHORTCUT_ADHKAR"
        const val ACTION_SHORTCUT_QIBLA = "app.miad.countdown.ACTION_SHORTCUT_QIBLA"
        const val EXTRA_START_DESTINATION = "start_destination"
        const val EXTRA_OPEN_FOCUS_READER = "open_focus_reader"
        const val EXTRA_OPEN_SURAH = "open_surah"
        const val EXTRA_OPEN_AYAH = "open_ayah"
        const val EXTRA_OPEN_HADITH_ID = "open_hadith_id"
        const val DEST_COUNTDOWN = "countdown"
        const val DEST_WEATHER = "weather"
        const val DEST_PRAYER = "prayer"
        const val DEST_QURAN = "quran"
        const val DEST_ADHKAR = "adhkar"
        const val DEST_HADITH = "hadith"
    }
}
