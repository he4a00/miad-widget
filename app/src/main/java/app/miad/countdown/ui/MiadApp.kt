package app.miad.countdown.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.miad.countdown.MainActivity
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.AppLanguage
import app.miad.countdown.data.CitySearchResult
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.DhikrCategory
import app.miad.countdown.data.DhikrRotation
import app.miad.countdown.data.FullWeatherReport
import app.miad.countdown.data.LocationDetectionResult
import app.miad.countdown.data.LocationHelper
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.NumeralStyle
import app.miad.countdown.data.PrayerCalcMethod
import app.miad.countdown.data.PrayerConfig
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.ProgressStyle
import app.miad.countdown.data.SavedCity
import app.miad.countdown.data.SurfaceFinish
import app.miad.countdown.data.TempUnit
import app.miad.countdown.data.WeatherLayoutStyle
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.data.WeatherWidgetConfig
import app.miad.countdown.data.WidgetLayoutStyle
import app.miad.countdown.data.WidgetTheme
import app.miad.countdown.ui.theme.MiadTheme
import app.miad.countdown.widget.AdhkarWidgetRenderer
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.MiadAdhkarWidgetProvider
import app.miad.countdown.widget.MiadAlarmScheduler
import app.miad.countdown.widget.MiadTodayGlanceWidgetProvider
import app.miad.countdown.widget.MiadWeatherWidgetProvider
import app.miad.countdown.widget.MiadWidgetProvider
import app.miad.countdown.widget.ThemeArtworkRenderer
import app.miad.countdown.widget.TodayGlanceWidgetRenderer
import app.miad.countdown.widget.WeatherAlertScheduler
import app.miad.countdown.widget.WeatherWidgetRenderer
import app.miad.countdown.widget.WeatherWidgetSizeMode
import app.miad.countdown.widget.WidgetBitmapRenderer
import app.miad.countdown.widget.WidgetSizeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class AppRoute { COUNTDOWN, WEATHER, PRAYER, QURAN, ADHKAR, STUDIO }

private enum class StudioScope { COUNTDOWN, WEATHER, PRAYER, QURAN, ADHKAR, HADITH }

private enum class StudioTab(
    val icon: ImageVector,
    val labelAr: String,
    val labelEn: String
) {
    THEMES(Icons.Rounded.AutoAwesome, "الثيمات", "Themes"),
    LAYOUT(Icons.Rounded.GridView, "التصميم", "Layout"),
    WEATHER(Icons.Rounded.Cloud, "الطقس", "Weather"),
    PRAYER(Icons.Rounded.Schedule, "المواقيت", "Prayer"),
    DATE(Icons.Rounded.CalendarMonth, "التاريخ", "Date"),
    TEXT(Icons.Rounded.TextFields, "الأذكار", "Adhkar"),
    ALERTS(Icons.Rounded.NotificationsNone, "التنبيهات", "Alerts")
}

private enum class WallpaperBackdrop(val labelAr: String, val labelEn: String) {
    DARK_GRID("داكن", "Dark"),
    LIGHT("فاتح", "Light"),
    NIGHT("ليلي", "Night")
}

private val StudioBg = Color(0xFF09090B)
private val StudioSurface = Color(0xFF121215)
private val StudioBorder = Color(0x16FFFFFF)
private val StudioMuted = Color(0xFF9C9CA6)
private val StudioInk = Color(0xFFFAFAFA)

@Composable
fun MiadApp(
    initialDestination: String = MainActivity.DEST_COUNTDOWN,
    focusReaderRequestId: Int = 0,
    openSurahRequest: Int = 0,
    openAyahRequest: Int = 0,
    openQiblaRequest: Int = 0,
    openHadithId: Int = 0
) {
    val context = LocalContext.current
    val prefs = remember { MiadPreferences.getInstance(context) }
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    val prayerRepo = remember { PrayerRepository.getInstance(context) }

    var config by remember { mutableStateOf(prefs.readConfig()) }
    var weatherConfig by remember { mutableStateOf(weatherRepo.readWeatherWidgetConfig()) }
    var prayerConfig by remember { mutableStateOf(prayerRepo.readConfig()) }

    fun destToRoute(dest: String): AppRoute = when (dest) {
        MainActivity.DEST_WEATHER -> AppRoute.WEATHER
        MainActivity.DEST_PRAYER -> AppRoute.PRAYER
        MainActivity.DEST_QURAN -> AppRoute.QURAN
        MainActivity.DEST_ADHKAR, MainActivity.DEST_HADITH -> AppRoute.ADHKAR
        else -> AppRoute.COUNTDOWN
    }

    var route by remember { mutableStateOf(destToRoute(initialDestination)) }
    var studioScope by remember { mutableStateOf(StudioScope.COUNTDOWN) }
    var isReadingQuran by remember { mutableStateOf(false) }
    var adhkarHubSubTab by remember {
        mutableIntStateOf(if (initialDestination == MainActivity.DEST_HADITH || openHadithId > 0) 1 else 0)
    }
    var postPrayerAdhkarRequestId by remember { mutableIntStateOf(0) }
    var openDuaVaultRequestId by remember { mutableIntStateOf(0) }
    var localOpenSurahRequest by remember(openSurahRequest) { mutableIntStateOf(openSurahRequest) }
    var localOpenAyahRequest by remember(openAyahRequest) { mutableIntStateOf(openAyahRequest) }
    var localOpenPageRequest by remember { mutableIntStateOf(0) }
    var openWirdRequestId by remember { mutableIntStateOf(0) }
    var previousRoute by remember { mutableStateOf(route) }

    LaunchedEffect(initialDestination, focusReaderRequestId, openSurahRequest, openAyahRequest, openQiblaRequest, openHadithId) {
        if (openSurahRequest in 1..114) {
            localOpenSurahRequest = openSurahRequest
            localOpenAyahRequest = openAyahRequest
            localOpenPageRequest = 0
        }
        if (initialDestination == MainActivity.DEST_HADITH || openHadithId > 0) {
            adhkarHubSubTab = 1
        } else if (focusReaderRequestId > 0 || initialDestination == MainActivity.DEST_ADHKAR) {
            adhkarHubSubTab = 0
        }
        route = when {
            openQiblaRequest > 0 -> AppRoute.PRAYER
            focusReaderRequestId > 0 || openHadithId > 0 -> AppRoute.ADHKAR
            openSurahRequest in 1..114 -> AppRoute.QURAN
            else -> destToRoute(initialDestination)
        }
    }

    LaunchedEffect(route) {
        if (route != AppRoute.QURAN) {
            isReadingQuran = false
            if (previousRoute == AppRoute.QURAN) {
                localOpenSurahRequest = 0
                localOpenAyahRequest = 0
                localOpenPageRequest = 0
                openWirdRequestId = 0
            }
        }
        if (route != AppRoute.ADHKAR && previousRoute == AppRoute.ADHKAR) {
            openDuaVaultRequestId = 0
        }
        previousRoute = route
    }

    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val layoutDirection = if (config.isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MiadTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        (fadeIn(androidx.compose.animation.core.tween(240)) +
                            androidx.compose.animation.scaleIn(
                                initialScale = 0.985f,
                                animationSpec = androidx.compose.animation.core.tween(240)
                            )) togetherWith
                            fadeOut(androidx.compose.animation.core.tween(180))
                    },
                    label = "root_route",
                    modifier = Modifier.fillMaxSize()
                ) { currentRoute ->
                    when (currentRoute) {
                        AppRoute.COUNTDOWN -> FocusScreen(
                            config = config,
                            onOpenStudio = {
                                studioScope = StudioScope.COUNTDOWN
                                route = AppRoute.STUDIO
                            },
                            onOpenMorningAdhkar = {
                                postPrayerAdhkarRequestId = 0
                                adhkarHubSubTab = 0
                                route = AppRoute.ADHKAR
                            },
                            onOpenSleepAdhkar = {
                                postPrayerAdhkarRequestId = 0
                                adhkarHubSubTab = 0
                                route = AppRoute.ADHKAR
                            },
                            onOpenWird = {
                                localOpenSurahRequest = 0
                                localOpenAyahRequest = 0
                                localOpenPageRequest = 0
                                openWirdRequestId++
                                route = AppRoute.QURAN
                            },
                            onOpenSurahMulk = {
                                localOpenPageRequest = 0
                                localOpenSurahRequest = 67
                                localOpenAyahRequest = 1
                                route = AppRoute.QURAN
                            },
                            onOpenRamadanSanctuary = {},
                            onNowOpenPrayer = {
                                route = AppRoute.PRAYER
                            },
                            onNowOpenWird = {
                                localOpenSurahRequest = 0
                                localOpenAyahRequest = 0
                                localOpenPageRequest = 0
                                openWirdRequestId++
                                route = AppRoute.QURAN
                            },
                            onNowOpenKahf = {
                                localOpenSurahRequest = 18
                                localOpenAyahRequest = 1
                                localOpenPageRequest = 293
                                route = AppRoute.QURAN
                            },
                            onNowOpenDuaVault = {
                                postPrayerAdhkarRequestId = 0
                                adhkarHubSubTab = 0
                                openDuaVaultRequestId++
                                route = AppRoute.ADHKAR
                            }
                        )
                        AppRoute.WEATHER -> WeatherScreen(
                            countdownConfig = config,
                            weatherConfig = weatherConfig,
                            onOpenStudio = {
                                studioScope = StudioScope.WEATHER
                                route = AppRoute.STUDIO
                            }
                        )
                        AppRoute.PRAYER -> PrayerScreen(
                            config = config,
                            prayerConfig = prayerConfig,
                            activeCityId = weatherConfig.activeCityId,
                            openQiblaRequest = openQiblaRequest,
                            onOpenPostPrayerAdhkar = {
                                adhkarHubSubTab = 0
                                postPrayerAdhkarRequestId++
                                route = AppRoute.ADHKAR
                            },
                            onOpenStudio = {
                                studioScope = StudioScope.PRAYER
                                route = AppRoute.STUDIO
                            }
                        )
                        AppRoute.QURAN -> QuranScreen(
                            config = config,
                            openSurahRequest = localOpenSurahRequest,
                            openAyahRequest = localOpenAyahRequest,
                            openPageRequest = localOpenPageRequest,
                            openWirdRequestId = openWirdRequestId,
                            onReadingModeChanged = { isReadingQuran = it },
                            onOpenStudio = {
                                studioScope = StudioScope.QURAN
                                route = AppRoute.STUDIO
                            }
                        )
                        AppRoute.ADHKAR -> AdhkarAndHadithHubScreen(
                            config = config,
                            focusReaderRequestId = focusReaderRequestId,
                            postPrayerAdhkarRequestId = postPrayerAdhkarRequestId,
                            openDuaVaultRequestId = openDuaVaultRequestId,
                            initialSubTab = adhkarHubSubTab,
                            openHadithId = openHadithId,
                            onOpenAdhkarStudio = {
                                adhkarHubSubTab = 0
                                studioScope = StudioScope.ADHKAR
                                route = AppRoute.STUDIO
                            },
                            onOpenHadithStudio = {
                                adhkarHubSubTab = 1
                                studioScope = StudioScope.HADITH
                                route = AppRoute.STUDIO
                            }
                        )
                        AppRoute.STUDIO -> StudioScreen(
                            scope = studioScope,
                            config = config,
                            weatherConfig = weatherConfig,
                            prayerConfig = prayerConfig,
                            onConfigChange = { config = it },
                            onWeatherConfigChange = { weatherConfig = it },
                            onPrayerConfigChange = { prayerConfig = it },
                            onSaveNow = { updated, updatedWeather, updatedPrayer ->
                                prefs.saveConfig(updated)
                                weatherRepo.saveWeatherWidgetConfig(updatedWeather)
                                prayerRepo.saveConfig(updatedPrayer)
                                val appCtx = context.applicationContext
                                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                                    MiadWidgetProvider.updateAllWidgets(appCtx)
                                    MiadAlarmScheduler.scheduleMilestones(appCtx, updated)
                                    MiadWeatherWidgetProvider.updateAllWidgets(appCtx)
                                    MiadAdhkarWidgetProvider.updateAllWidgets(appCtx)
                                    MiadTodayGlanceWidgetProvider.updateAllWidgets(appCtx)
                                    app.miad.countdown.widget.MiadQuranWirdWidgetProvider.updateAllWidgets(appCtx)
                                    app.miad.countdown.widget.MiadHadithWidgetProvider.updateAllWidgets(appCtx)
                                    app.miad.countdown.widget.LivePrayerNotificationHelper.refresh(appCtx)
                                    WeatherAlertScheduler.scheduleMorningBrief(appCtx, false)
                                    CompanionAlertScheduler.rescheduleAll(appCtx)
                                }
                            },
                            onResetDefaults = {
                                config = prefs.resetToDefaults()
                                weatherConfig = WeatherWidgetConfig()
                                prayerConfig = PrayerConfig()
                                weatherRepo.saveWeatherWidgetConfig(weatherConfig)
                                prayerRepo.saveConfig(prayerConfig)
                                val appCtx = context.applicationContext
                                val resetCfg = config
                                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                                    MiadWidgetProvider.updateAllWidgets(appCtx)
                                    MiadAlarmScheduler.scheduleMilestones(appCtx, resetCfg)
                                    MiadWeatherWidgetProvider.updateAllWidgets(appCtx)
                                    MiadAdhkarWidgetProvider.updateAllWidgets(appCtx)
                                    MiadTodayGlanceWidgetProvider.updateAllWidgets(appCtx)
                                    app.miad.countdown.widget.MiadQuranWirdWidgetProvider.updateAllWidgets(appCtx)
                                    app.miad.countdown.widget.MiadHadithWidgetProvider.updateAllWidgets(appCtx)
                                    app.miad.countdown.widget.LivePrayerNotificationHelper.refresh(appCtx)
                                    WeatherAlertScheduler.scheduleMorningBrief(appCtx, false)
                                    CompanionAlertScheduler.rescheduleAll(appCtx)
                                }
                            },
                            onOpenAdhkar = { route = AppRoute.ADHKAR },
                            onCloseStudio = { targetScope ->
                                route = when (targetScope) {
                                    StudioScope.WEATHER -> AppRoute.WEATHER
                                    StudioScope.PRAYER -> AppRoute.PRAYER
                                    StudioScope.QURAN -> AppRoute.QURAN
                                    StudioScope.ADHKAR, StudioScope.HADITH -> AppRoute.ADHKAR
                                    StudioScope.COUNTDOWN -> AppRoute.COUNTDOWN
                                }
                            }
                        )
                    }
                }

                // Unified Floating Glass Bottom Dock across the 5 main sanctuary screens
                if (route != AppRoute.STUDIO && !isReadingQuran) {
                    val activeTab = when (route) {
                        AppRoute.WEATHER -> MainTab.WEATHER
                        AppRoute.PRAYER -> MainTab.PRAYER
                        AppRoute.QURAN -> MainTab.QURAN
                        AppRoute.ADHKAR -> MainTab.ADHKAR
                        else -> MainTab.COUNTDOWN
                    }
                    FloatingGlassDock(
                        activeTab = activeTab,
                        isArabic = config.isArabic,
                        isLightTheme = palette.isLight,
                        accent = accent,
                        onSelect = { tab ->
                            route = when (tab) {
                                MainTab.COUNTDOWN -> AppRoute.COUNTDOWN
                                MainTab.WEATHER -> AppRoute.WEATHER
                                MainTab.PRAYER -> AppRoute.PRAYER
                                MainTab.QURAN -> AppRoute.QURAN
                                MainTab.ADHKAR -> AppRoute.ADHKAR
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // Automatic Post-Update Release Notes & Live Update Available Pop-ups
                var showAutoReleaseNotes by remember { mutableStateOf(false) }
                var pendingUpdatePopup by remember { mutableStateOf<app.miad.countdown.data.AppUpdateInfo?>(null) }

                LaunchedEffect(Unit) {
                    delay(1150L) // Wait cleanly for splash screen fade-out
                    if (app.miad.countdown.data.UpdateChecker.shouldShowReleaseNotes(context)) {
                        showAutoReleaseNotes = true
                    }
                    val remote = app.miad.countdown.data.UpdateChecker.checkForUpdate(context)
                    if (remote != null && app.miad.countdown.data.UpdateChecker.shouldPromptUpdate(context, remote)) {
                        pendingUpdatePopup = remote
                    }
                }

                if (showAutoReleaseNotes) {
                    val verName = remember { app.miad.countdown.data.UpdateChecker.currentVersionName(context) }
                    MiadReleaseNotesDialog(
                        versionName = verName,
                        isArabic = config.isArabic,
                        onDismiss = {
                            app.miad.countdown.data.UpdateChecker.markReleaseNotesSeen(context)
                            showAutoReleaseNotes = false
                        }
                    )
                } else {
                    val updateInfo = pendingUpdatePopup
                    if (updateInfo != null) {
                        MiadUpdateAvailableDialog(
                            info = updateInfo,
                            isArabic = config.isArabic,
                            onDismiss = {
                                app.miad.countdown.data.UpdateChecker.dismissUpdatePrompt(context, updateInfo.latestVersionCode)
                                pendingUpdatePopup = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiadReleaseNotesDialog(
    versionName: String,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    val notes = remember(isArabic) { app.miad.countdown.data.UpdateChecker.currentReleaseNotes(isArabic) }
    MiadStudioDialog(
        title = if (isArabic) "ما الجديد في ميعاد ✨" else "What's New in Miad ✨",
        subtitle = "v$versionName",
        isArabic = isArabic,
        onDismiss = onDismiss,
        footer = {
            MiadStudioPrimaryButton(
                label = if (isArabic) "رائع، ابدأ" else "Awesome, Let's Go",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            notes.forEach { line ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiadUpdateAvailableDialog(
    info: app.miad.countdown.data.AppUpdateInfo,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val remoteNotes = if (isArabic) info.notesAr else info.notesEn

    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(app.miad.countdown.data.ApkDownloadProgress()) }
    var downloadedFile by remember { mutableStateOf<java.io.File?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var needsInstallPerm by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun triggerInstall(file: java.io.File) {
        if (!app.miad.countdown.data.UpdateChecker.canInstallPackages(context)) {
            needsInstallPerm = true
            app.miad.countdown.data.UpdateChecker.openInstallPermissionSettings(context)
        } else {
            needsInstallPerm = false
            val ok = app.miad.countdown.data.UpdateChecker.launchApkInstaller(context, file)
            if (ok) {
                onDismiss()
            } else {
                errorMsg = if (isArabic) "تعذّر فتح المثبّت، جرّب التحميل من المتصفح" else "Could not open installer, try browser"
            }
        }
    }

    fun startInAppDownload() {
        errorMsg = null
        needsInstallPerm = false
        downloading = true
        progress = app.miad.countdown.data.ApkDownloadProgress()
        downloadJob = scope.launch {
            val file = app.miad.countdown.data.UpdateChecker.downloadApk(
                context = context,
                apkUrl = info.apkUrl,
                versionName = info.latestVersionName,
                onProgress = { p -> progress = p }
            )
            downloading = false
            if (file != null) {
                downloadedFile = file
                triggerInstall(file)
            } else {
                errorMsg = if (isArabic) "تعذّر التحميل. تأكد من الإنترنت أو جرّب المتصفح." else "Download failed. Check internet or try browser."
            }
        }
    }

    MiadStudioDialog(
        title = if (isArabic) "تحديث جديد متاح ✨" else "Update Available ✨",
        subtitle = if (isArabic) "الإصدار v${info.latestVersionName}" else "Version v${info.latestVersionName}",
        isArabic = isArabic,
        onDismiss = { if (!downloading) onDismiss() },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiadStudioSecondaryButton(
                    label = if (downloading) {
                        if (isArabic) "إلغاء" else "Cancel"
                    } else {
                        if (isArabic) "لاحقاً" else "Later"
                    },
                    onClick = {
                        if (downloading) {
                            downloadJob?.cancel()
                            downloading = false
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(0.9f)
                )
                if (!downloading) {
                    MiadStudioPrimaryButton(
                        label = if (downloadedFile != null) {
                            if (isArabic) "تثبيت الآن" else "Install Now"
                        } else {
                            if (isArabic) "تحميل وتثبيت" else "Download & Install"
                        },
                        onClick = {
                            val ready = downloadedFile
                            if (ready != null && ready.exists()) {
                                triggerInstall(ready)
                            } else {
                                startInAppDownload()
                            }
                        },
                        modifier = Modifier.weight(1.35f)
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (remoteNotes.isNotBlank()) {
                    remoteNotes
                } else if (isArabic) {
                    "يتوفر إصدار جديد من تطبيق ميعاد يتضمن تحسينات ومزايا جديدة."
                } else {
                    "A new version of Miad is available with improvements and new features."
                },
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = Color(0xFFE2E8F0)
            )

            if (downloading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { progress.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(100.dp)),
                        color = MiadStudioGold,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                    Text(
                        text = if (isArabic) {
                            "جاري التحميل... ${progress.percent}% (${progress.downloadedMb} / ${progress.totalMb} MB)"
                        } else {
                            "Downloading... ${progress.percent}% (${progress.downloadedMb} / ${progress.totalMb} MB)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MiadStudioGold
                    )
                }
            }

            if (needsInstallPerm) {
                Text(
                    text = if (isArabic) {
                        "فعّل خيار «السماح من هذا المصدر» ثم ارجع واضغط «تثبيت الآن»."
                    } else {
                        "Enable 'Allow from this source' in Settings, then return and tap 'Install Now'."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFDE68A)
                )
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MiadStudioDanger
                )
            }

            if (!downloading) {
                Text(
                    text = if (isArabic) "أو افتح رابط التحميل في المتصفح ↗" else "Or open download link in browser ↗",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiadStudioMuted,
                    modifier = Modifier.clickable {
                        try {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(info.apkUrl)
                                )
                            )
                        } catch (_: Exception) {}
                    }
                )
            }
        }
    }
}

@Composable
private fun StudioScreen(
    scope: StudioScope,
    config: MiadConfig,
    weatherConfig: WeatherWidgetConfig,
    prayerConfig: PrayerConfig,
    onConfigChange: (MiadConfig) -> Unit,
    onWeatherConfigChange: (WeatherWidgetConfig) -> Unit,
    onPrayerConfigChange: (PrayerConfig) -> Unit,
    onSaveNow: (MiadConfig, WeatherWidgetConfig, PrayerConfig) -> Unit,
    onResetDefaults: () -> Unit,
    onOpenAdhkar: () -> Unit,
    onCloseStudio: (StudioScope) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val weatherRepo = remember { WeatherRepository.getInstance(context) }

    val scopedTabs = remember(scope) {
        when (scope) {
            StudioScope.COUNTDOWN -> listOf(StudioTab.THEMES, StudioTab.LAYOUT, StudioTab.DATE, StudioTab.ALERTS)
            StudioScope.WEATHER -> listOf(StudioTab.WEATHER, StudioTab.THEMES)
            StudioScope.PRAYER -> listOf(StudioTab.PRAYER, StudioTab.ALERTS, StudioTab.THEMES)
            StudioScope.QURAN -> listOf(StudioTab.THEMES)
            StudioScope.ADHKAR -> listOf(StudioTab.TEXT, StudioTab.ALERTS, StudioTab.THEMES)
            StudioScope.HADITH -> listOf(StudioTab.THEMES)
        }
    }

    var savedCities by remember { mutableStateOf(weatherRepo.readSavedCities()) }
    var fullReport by remember { mutableStateOf(weatherRepo.readCachedReport(weatherRepo.getActiveCity().id)) }
    var previewSize by remember { mutableStateOf(WidgetSizeMode.MEDIUM_4X2) }
    var weatherPreviewSize by remember { mutableStateOf(WeatherWidgetSizeMode.MEDIUM_4X2) }
    var activeTab by remember(scope) { mutableStateOf(scopedTabs.first()) }
    var backdrop by remember { mutableStateOf(WallpaperBackdrop.NIGHT) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var savedPulse by remember { mutableStateOf(true) }
    var dhikrRefreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(weatherConfig.activeCityId) {
        val city = weatherRepo.getActiveCity()
        fullReport = weatherRepo.readCachedReport(city.id) ?: weatherRepo.fetchFullReport(city, force = false)
    }

    // Live auto-save (debounced) pushing directly to all 4 Home Screen widgets
    LaunchedEffect(config, weatherConfig, prayerConfig) {
        savedPulse = false
        delay(240L)
        onSaveNow(config, weatherConfig, prayerConfig)
        savedPulse = true
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                if (config.isArabic) "تم رفض إذن الإشعارات" else "Notification permission denied",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val isArabic = config.isArabic
    val isWeatherMode = scope == StudioScope.WEATHER
    val snapshot = remember(config, nowMillis) { CountdownCalculator.compute(config, nowMillis) }
    var showGlobalSettings by remember { mutableStateOf(false) }
    var confirmResetAll by remember { mutableStateOf(false) }

    val persRepo = remember { app.miad.countdown.data.PersonalizationRepository.getInstance(context) }
    var persConfig by remember { mutableStateOf(persRepo.readConfig()) }

    val refreshAllWidgets = {
        MiadWidgetProvider.updateAllWidgets(context)
        MiadWeatherWidgetProvider.updateAllWidgets(context)
        MiadAdhkarWidgetProvider.updateAllWidgets(context)
        MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
        app.miad.countdown.widget.MiadQuranWirdWidgetProvider.updateAllWidgets(context)
        app.miad.countdown.widget.MiadHadithWidgetProvider.updateAllWidgets(context)
    }

    val backdropPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val ok = persRepo.importBackdropFromUri(uri)
            if (ok) {
                persConfig = persRepo.readConfig()
                refreshAllWidgets()
                Toast.makeText(
                    context,
                    if (isArabic) "تم تعيين صورتك كخلفية للتطبيق والويدجت ✓" else "Custom photo backdrop applied ✓",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    if (isArabic) "تعذّر قراءة الصورة" else "Could not load photo",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    var pendingRestoreSummary by remember { mutableStateOf<app.miad.countdown.data.BackupSummary?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = app.miad.countdown.data.MiadBackupManager.writeBackupToUri(context, uri)
            Toast.makeText(
                context,
                if (ok) {
                    if (isArabic) "تم حفظ النسخة الاحتياطية بنجاح ✓" else "Backup saved successfully ✓"
                } else {
                    if (isArabic) "تعذّر حفظ النسخة الاحتياطية" else "Failed to save backup"
                },
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val summary = app.miad.countdown.data.MiadBackupManager.inspectBackupUri(context, uri)
            if (summary != null) {
                pendingRestoreSummary = summary
            } else {
                Toast.makeText(
                    context,
                    if (isArabic) "ملف النسخة الاحتياطية غير صالح" else "Invalid Miad backup file",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    androidx.activity.compose.BackHandler {
        onCloseStudio(scope)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Single-line Scoped Studio Header (never crowds on 360dp Arabic screens)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = when (scope) {
                        StudioScope.COUNTDOWN -> if (isArabic) "تعديل العدّاد" else "Edit Miad"
                        StudioScope.WEATHER -> if (isArabic) "تعديل الطقس" else "Edit Weather"
                        StudioScope.PRAYER -> if (isArabic) "الصلاة واليوم" else "Prayer & Glance"
                        StudioScope.QURAN -> if (isArabic) "القرآن والورد" else "Quran & Wird"
                        StudioScope.ADHKAR -> if (isArabic) "الأذكار والمسبحة" else "Edit Adhkar"
                        StudioScope.HADITH -> if (isArabic) "حديث اليوم" else "Daily Hadith"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = StudioInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = if (savedPulse) {
                        if (isArabic) "✓" else "Saved"
                    } else {
                        "..."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (savedPulse) Color(0xFF6EE7B7) else StudioMuted,
                    maxLines = 1
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Global Settings Gear (Language, Numerals, Exact Alarm, Reset)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showGlobalSettings = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = if (isArabic) "الإعدادات العامة" else "Global Settings",
                        tint = StudioInk,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(100.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCloseStudio(scope)
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = StudioInk,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isArabic) "عرض" else "Done",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioInk,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(StudioInk)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            when (scope) {
                                StudioScope.WEATHER -> requestPinWeatherWidget(context, isArabic)
                                StudioScope.PRAYER -> requestPinGlanceWidget(context, isArabic)
                                StudioScope.QURAN -> requestPinQuranWidget(context, isArabic)
                                StudioScope.ADHKAR -> requestPinAdhkarWidget(context, isArabic)
                                StudioScope.HADITH -> requestPinHadithWidget(context, isArabic)
                                StudioScope.COUNTDOWN -> requestPinWidget(context, isArabic)
                            }
                        }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = StudioBg,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = when (scope) {
                            StudioScope.WEATHER -> if (isArabic) "أضف" else "Add"
                            StudioScope.PRAYER -> if (isArabic) "أضف" else "Add"
                            StudioScope.QURAN -> if (isArabic) "أضف" else "Add"
                            StudioScope.ADHKAR -> if (isArabic) "أضف" else "Add"
                            StudioScope.HADITH -> if (isArabic) "أضف" else "Add"
                            StudioScope.COUNTDOWN -> if (isArabic) "أضف" else "Add"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = StudioBg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (showGlobalSettings) {
            var settingsTab by remember { mutableStateOf(0) }
            val installedVer = remember { app.miad.countdown.data.UpdateChecker.currentVersionName(context) }
            val updateScope = rememberCoroutineScope()
            var checkingUpdate by remember { mutableStateOf(false) }
            var updateStatus by remember { mutableStateOf<String?>(null) }
            var availableUpdate by remember { mutableStateOf<app.miad.countdown.data.AppUpdateInfo?>(null) }
            var showReleaseNotes by remember { mutableStateOf(false) }

            val quranRepo = remember { app.miad.countdown.data.QuranRepository.getInstance(context) }
            var quranCfg by remember { mutableStateOf(quranRepo.readConfig()) }
            val hadithRepo = remember { app.miad.countdown.data.HadithRepository.getInstance(context) }
            var hadithDaily by remember { mutableStateOf(hadithRepo.isDailyNotificationEnabled()) }
            val ramadanRepo = remember { app.miad.countdown.data.RamadanRepository.getInstance(context) }
            var previewRamadan by remember { mutableStateOf(ramadanRepo.isPreviewEnabled()) }
            var widgetArtBackdrop by remember {
                mutableStateOf(app.miad.countdown.widget.WidgetEditorialCanvas.isArtBackdropEnabled(context))
            }
            var shareStyle by remember { mutableStateOf(app.miad.countdown.widget.PosterCardExporter.readShareStyle(context)) }

            MiadStudioDialog(
                title = if (isArabic) "إعدادات ميعاد" else "Miad Settings",
                subtitle = "v$installedVer",
                isArabic = isArabic,
                onDismiss = { showGlobalSettings = false },
                maxWidthFraction = 0.94f,
                footer = {
                    MiadStudioPrimaryButton(
                        label = if (isArabic) "تم" else "Done",
                        onClick = { showGlobalSettings = false },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            ) {
                MiadSegmentedTabs(
                    labels = if (isArabic) listOf("المظهر", "التنبيهات", "التطبيق") else listOf("Appearance", "Alerts", "App"),
                    selectedIndex = settingsTab,
                    onSelect = { settingsTab = it }
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (settingsTab) {
                        0 -> {
                            MiadStudioSectionLabel(if (isArabic) "اللغة" else "Language")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiadStudioPill(
                                    label = "العربية",
                                    selected = config.language == AppLanguage.ARABIC,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val newTitle = if (config.title == MiadConfig.DEFAULT_TITLE_EN) MiadConfig.DEFAULT_TITLE_AR else config.title
                                        val newMsg = if (config.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_EN) MiadConfig.DEFAULT_CELEBRATION_AR else config.celebrationMessage
                                        onConfigChange(config.copy(language = AppLanguage.ARABIC, title = newTitle, celebrationMessage = newMsg))
                                    }
                                )
                                MiadStudioPill(
                                    label = "English",
                                    selected = config.language == AppLanguage.ENGLISH,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val newTitle = if (config.title == MiadConfig.DEFAULT_TITLE_AR) MiadConfig.DEFAULT_TITLE_EN else config.title
                                        val newMsg = if (config.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_AR) MiadConfig.DEFAULT_CELEBRATION_EN else config.celebrationMessage
                                        onConfigChange(config.copy(language = AppLanguage.ENGLISH, title = newTitle, celebrationMessage = newMsg))
                                    }
                                )
                            }

                            MiadStudioSectionLabel(if (isArabic) "شكل الأرقام" else "Numerals")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiadStudioPill(
                                    label = if (isArabic) "123 غربية" else "Western 123",
                                    selected = config.numeralStyle == NumeralStyle.WESTERN,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onConfigChange(config.copy(numeralStyle = NumeralStyle.WESTERN)) }
                                )
                                MiadStudioPill(
                                    label = if (isArabic) "١٢٣ عربية" else "Arabic ١٢٣",
                                    selected = config.numeralStyle == NumeralStyle.ARABIC_INDIC,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onConfigChange(config.copy(numeralStyle = NumeralStyle.ARABIC_INDIC)) }
                                )
                            }

                            MiadStudioToggleRow(
                                title = if (isArabic) "عوالم فنية مخصصة لكل قسم" else "Per-Category Living Worlds",
                                subtitle = if (isArabic) "خلفية فنية ذكية تتغير حسب القسم والوقت" else "Smart painterly atmosphere per tab & time",
                                checked = config.perCategoryWorlds,
                                onCheckedChange = { onConfigChange(config.copy(perCategoryWorlds = it)) }
                            )

                            MiadStudioToggleRow(
                                title = if (isArabic) "خلفيات فنية مميزة للويدجت" else "Artistic Widget Backdrops",
                                subtitle = if (isArabic) "الإيقاف = زجاج داكن نقي متناسق على الشاشة الرئيسية" else "Off = Pure obsidian frosted glass across widgets",
                                checked = widgetArtBackdrop,
                                onCheckedChange = { enabled ->
                                    widgetArtBackdrop = enabled
                                    app.miad.countdown.widget.WidgetEditorialCanvas.setArtBackdropEnabled(context, enabled)
                                    app.miad.countdown.widget.WidgetEditorialCanvas.refreshAllWidgets(context)
                                }
                            )

                            MiadStudioToggleRow(
                                title = if (isArabic) "معاينة وضع رمضان 🌙" else "Preview Ramadan Mode 🌙",
                                checked = previewRamadan,
                                onCheckedChange = { enabled ->
                                    previewRamadan = enabled
                                    ramadanRepo.setPreviewEnabled(enabled)
                                }
                            )

                            MiadStudioSectionLabel(if (isArabic) "النمط الافتراضي لبطاقات المشاركة" else "Default Share Card Palette")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                app.miad.countdown.widget.ShareCardStyle.entries.forEach { st ->
                                    val sel = shareStyle == st
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(if (sel) MiadStudioGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                            .border(1.dp, if (sel) MiadStudioGold else Color.White.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                                            .clickable {
                                                shareStyle = st
                                                app.miad.countdown.widget.PosterCardExporter.saveShareStyle(context, st)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color(st.bgColor))
                                                .border(1.dp, Color(st.accentColor), CircleShape)
                                        )
                                        Text(
                                            text = if (isArabic) st.labelAr else st.labelEn,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                            color = if (sel) MiadStudioGold else Color(0xFFCBD5E1)
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            MiadStudioSectionLabel(if (isArabic) "الأصوات الهادئة" else "Sensory Audio")
                            MiadStudioToggleRow(
                                title = if (isArabic) "صوت المسبحة الهادئ" else "Soft Wooden Tasbih Click",
                                checked = persConfig.tasbihSoundEnabled,
                                onCheckedChange = { enabled ->
                                    val next = persConfig.copy(tasbihSoundEnabled = enabled)
                                    persConfig = next
                                    persRepo.saveConfig(next)
                                    if (enabled) {
                                        app.miad.countdown.data.SensoryAudioEngine.playTasbihClickIfEnabled(context, false)
                                    }
                                }
                            )
                            MiadStudioToggleRow(
                                title = if (isArabic) "نغمة هادئة لتنبيه الصلاة" else "Calm Prayer Chime",
                                checked = persConfig.prayerChimeEnabled,
                                onCheckedChange = { enabled ->
                                    val next = persConfig.copy(prayerChimeEnabled = enabled)
                                    persConfig = next
                                    persRepo.saveConfig(next)
                                    if (enabled) {
                                        app.miad.countdown.data.SensoryAudioEngine.playPrayerChimeIfEnabled(context)
                                    }
                                }
                            )

                            MiadStudioSectionLabel(if (isArabic) "نظرة سريعة على التذكيرات" else "Quick Reminders Overview")
                            MiadStudioToggleRow(
                                title = if (isArabic) "تذكير ورد القرآن اليومي" else "Daily Quran Wird Nudge",
                                checked = quranCfg.dailyWirdReminderEnabled,
                                onCheckedChange = { checked ->
                                    val next = quranCfg.copy(dailyWirdReminderEnabled = checked)
                                    quranCfg = next
                                    quranRepo.saveConfig(next)
                                    CompanionAlertScheduler.rescheduleAll(context)
                                }
                            )
                            MiadStudioToggleRow(
                                title = if (isArabic) "تذكير سورة الكهف (الجمعة)" else "Friday Surah Al-Kahf",
                                checked = quranCfg.fridayKahfReminderEnabled,
                                onCheckedChange = { checked ->
                                    val next = quranCfg.copy(fridayKahfReminderEnabled = checked)
                                    quranCfg = next
                                    quranRepo.saveConfig(next)
                                    CompanionAlertScheduler.rescheduleAll(context)
                                }
                            )
                            MiadStudioToggleRow(
                                title = if (isArabic) "إشعار حديث اليوم" else "Daily Hadith Notification",
                                checked = hadithDaily,
                                onCheckedChange = { checked ->
                                    hadithDaily = checked
                                    hadithRepo.setDailyNotificationEnabled(checked)
                                    CompanionAlertScheduler.rescheduleAll(context)
                                }
                            )

                            MiadStudioSectionLabel(if (isArabic) "تجربة الإشعارات الفورية" else "Instant Notification Tests")
                            val quickTests = remember(isArabic) {
                                listOf(
                                    CompanionAlertScheduler.KIND_AYAH to (if (isArabic) "آية اليوم" else "Ayah"),
                                    CompanionAlertScheduler.KIND_QURAN_WIRD to (if (isArabic) "الورد" else "Wird"),
                                    CompanionAlertScheduler.KIND_HADITH to (if (isArabic) "الحديث" else "Hadith"),
                                    CompanionAlertScheduler.KIND_PRAYER to (if (isArabic) "الصلاة" else "Prayer"),
                                    CompanionAlertScheduler.KIND_MORNING_BRIEF to (if (isArabic) "الصباح" else "Morning")
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickTests.forEach { (kind, label) ->
                                    MiadStudioPill(
                                        label = "$label ▶",
                                        selected = false,
                                        onClick = {
                                            val sent = app.miad.countdown.receiver.CompanionAlertReceiver.sendTestNotification(context, kind)
                                            Toast.makeText(
                                                context,
                                                if (sent) {
                                                    if (isArabic) "تم إرسال تجربة: $label ✓" else "Sent test: $label ✓"
                                                } else {
                                                    if (isArabic) "اسمح بالإشعارات أولاً" else "Allow notifications first"
                                                },
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    )
                                }
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
                                val canExact = alarmMgr?.canScheduleExactAlarms() ?: true
                                if (!canExact) {
                                    MiadStudioSecondaryButton(
                                        label = if (isArabic) "تفعيل دقة منبّه الصلاة والويدجت ↗" else "Enable Exact Prayer & Widget Alarms ↗",
                                        onClick = {
                                            try {
                                                context.startActivity(
                                                    android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                                )
                                            } catch (_: Exception) { }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        else -> {
                            MiadStudioSectionLabel(if (isArabic) "التحديثات وسجل الإصدار · v$installedVer" else "Updates & Release Notes · v$installedVer")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiadStudioSecondaryButton(
                                    label = updateStatus ?: (if (isArabic) "التحقق من التحديثات ↻" else "Check Updates ↻"),
                                    enabled = !checkingUpdate,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val found = availableUpdate
                                        if (found != null && found.isUpdateAvailable) {
                                            try {
                                                context.startActivity(
                                                    android.content.Intent(
                                                        android.content.Intent.ACTION_VIEW,
                                                        android.net.Uri.parse(found.apkUrl)
                                                    )
                                                )
                                            } catch (_: Exception) { }
                                        } else {
                                            checkingUpdate = true
                                            updateStatus = if (isArabic) "جاري التحقق..." else "Checking..."
                                            updateScope.launch {
                                                val info = app.miad.countdown.data.UpdateChecker.checkForUpdate(context)
                                                checkingUpdate = false
                                                availableUpdate = info
                                                updateStatus = when {
                                                    info == null -> if (isArabic) "تعذّر الاتصال" else "Network error"
                                                    info.isUpdateAvailable -> if (isArabic) "تحديث v${info.latestVersionName} ↗" else "Get v${info.latestVersionName} ↗"
                                                    else -> if (isArabic) "أحدث إصدار ✓" else "Up to date ✓"
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1.3f)
                                )
                                MiadStudioSecondaryButton(
                                    label = if (isArabic) "ما الجديد ✨" else "What's New ✨",
                                    onClick = { showReleaseNotes = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            val remoteNotes = availableUpdate?.let { if (isArabic) it.notesAr else it.notesEn }.orEmpty()
                            if (remoteNotes.isNotBlank() && availableUpdate?.isUpdateAvailable == true) {
                                Text(
                                    text = remoteNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA7F3D0)
                                )
                            }

                            MiadStudioSectionLabel(if (isArabic) "النسخ الاحتياطي والاستعادة (JSON)" else "Backup & Restore (JSON)")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiadStudioSecondaryButton(
                                    label = if (isArabic) "حفظ ملف" else "Save File",
                                    onClick = {
                                        exportBackupLauncher.launch(app.miad.countdown.data.MiadBackupManager.defaultBackupFileName())
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                MiadStudioSecondaryButton(
                                    label = if (isArabic) "مشاركة ↗" else "Share ↗",
                                    onClick = {
                                        val ok = app.miad.countdown.data.MiadBackupManager.shareBackupFile(context)
                                        if (!ok) {
                                            Toast.makeText(
                                                context,
                                                if (isArabic) "تعذّر مشاركة النسخة" else "Could not share backup",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            MiadStudioSecondaryButton(
                                label = if (isArabic) "استعادة من نسخة احتياطية" else "Restore from Backup File",
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(4.dp))
                            MiadStudioPrimaryButton(
                                label = if (isArabic) "استعادة الإعدادات الافتراضية" else "Reset All to Defaults",
                                isDestructive = true,
                                onClick = {
                                    showGlobalSettings = false
                                    confirmResetAll = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (showReleaseNotes) {
                MiadReleaseNotesDialog(
                    versionName = installedVer,
                    isArabic = isArabic,
                    onDismiss = { showReleaseNotes = false }
                )
            }
        }

        val restoreCandidate = pendingRestoreSummary
        if (restoreCandidate != null) {
            val datePart = restoreCandidate.exportedAt.ifBlank { "—" }
            val entriesStr = CountdownCalculator.applyNumeralStyle(restoreCandidate.entryCount.toString(), config.numeralStyle)
            MiadConfirmDialog(
                title = if (isArabic) "تأكيد استعادة النسخة؟" else "Restore Backup?",
                message = if (isArabic) {
                    "سيتم استبدال إعداداتك الحالية وبيانات المصحف والحديث والأذكار بهذه النسخة (تاريخ: $datePart · $entriesStr عنصراً)."
                } else {
                    "This will replace your current settings, Mushaf/Hadith data, Adhkar, and events with this backup (Date: $datePart · $entriesStr entries)."
                },
                confirmLabel = if (isArabic) "استعادة الآن" else "Restore Now",
                cancelLabel = if (isArabic) "إلغاء" else "Cancel",
                isArabic = isArabic,
                onConfirm = {
                    val ok = app.miad.countdown.data.MiadBackupManager.restoreFromJson(context, restoreCandidate.rawJson)
                    pendingRestoreSummary = null
                    showGlobalSettings = false
                    if (ok) {
                        onConfigChange(MiadPreferences.getInstance(context).readConfig())
                        onWeatherConfigChange(weatherRepo.readWeatherWidgetConfig())
                        onPrayerConfigChange(PrayerRepository.getInstance(context).readConfig())
                        Toast.makeText(
                            context,
                            if (isArabic) "تمت الاستعادة بنجاح ✓" else "Backup restored successfully ✓",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        Toast.makeText(
                            context,
                            if (isArabic) "تعذّرت الاستعادة" else "Restore failed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onDismiss = { pendingRestoreSummary = null }
            )
        }

        if (confirmResetAll) {
            MiadConfirmDialog(
                title = if (isArabic) "استعادة الإعدادات؟" else "Reset All Settings?",
                message = if (isArabic) {
                    "سيتم إعادة ضبط جميع الثيمات والتاريخ وإعدادات الطقس والصلاة إلى الوضع الافتراضي."
                } else {
                    "This will reset all themes, date, weather, and prayer settings to defaults."
                },
                confirmLabel = if (isArabic) "إعادة الضبط" else "Reset",
                cancelLabel = if (isArabic) "إلغاء" else "Cancel",
                isArabic = isArabic,
                isDestructive = true,
                onConfirm = {
                    confirmResetAll = false
                    onResetDefaults()
                },
                onDismiss = { confirmResetAll = false }
            )
        }

        // 2. Sticky Live Preview Stage (Scoped to active pillar's widget!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val stageHeight = if (isWeatherMode && weatherPreviewSize == WeatherWidgetSizeMode.LARGE_4X3) 246.dp else 206.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        when (backdrop) {
                            WallpaperBackdrop.DARK_GRID -> Brush.verticalGradient(listOf(Color(0xFF101014), Color(0xFF101014)))
                            WallpaperBackdrop.LIGHT -> Brush.verticalGradient(listOf(Color(0xFFE7ECF5), Color(0xFFD6DFEF)))
                            WallpaperBackdrop.NIGHT -> Brush.verticalGradient(listOf(Color(0xFF0E1B3A), Color(0xFF1D2C4D), Color(0xFF091122)))
                        }
                    )
                    .border(1.dp, StudioBorder, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (backdrop == WallpaperBackdrop.DARK_GRID) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 18.dp.toPx()
                        val dotColor = Color.White.copy(alpha = 0.05f)
                        var y = step
                        while (y < size.height) {
                            var x = step
                            while (x < size.width) {
                                drawCircle(dotColor, 1.dp.toPx(), Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                } else if (backdrop == WallpaperBackdrop.NIGHT) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x66DCE9FF), Color.Transparent),
                                center = Offset(size.width * 0.25f, size.height * 0.20f),
                                radius = size.width * 0.45f
                            ),
                            radius = size.width * 0.45f,
                            center = Offset(size.width * 0.25f, size.height * 0.20f)
                        )
                    }
                }

                when (scope) {
                    StudioScope.WEATHER -> LiveWeatherWidgetBitmapPreview(
                        countdownConfig = config,
                        weatherConfig = weatherConfig,
                        report = fullReport,
                        sizeMode = weatherPreviewSize,
                        persConfig = persConfig
                    )
                    StudioScope.PRAYER -> LiveTodayGlanceBitmapPreview(
                        config = config,
                        report = fullReport,
                        prayerConfig = prayerConfig,
                        dhikrRefreshKey = dhikrRefreshKey,
                        persConfig = persConfig
                    )
                    StudioScope.QURAN -> LiveQuranWirdBitmapPreview(
                        config = config,
                        persConfig = persConfig
                    )
                    StudioScope.ADHKAR -> LiveAdhkarWidgetBitmapPreview(
                        config = config,
                        dhikrRefreshKey = dhikrRefreshKey,
                        persConfig = persConfig
                    )
                    StudioScope.HADITH -> LiveHadithWidgetBitmapPreview(
                        config = config,
                        persConfig = persConfig
                    )
                    StudioScope.COUNTDOWN -> LiveWidgetBitmapPreview(
                        config = config,
                        snapshot = snapshot,
                        weather = fullReport?.toSnapshot(),
                        sizeMode = previewSize,
                        dhikrRefreshKey = dhikrRefreshKey,
                        persConfig = persConfig
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Size & Backdrop Switchers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(100.dp))
                        .padding(3.dp)
                ) {
                    when (scope) {
                        StudioScope.WEATHER -> {
                            listOf(
                                WeatherWidgetSizeMode.MEDIUM_4X2 to "4×2",
                                WeatherWidgetSizeMode.LARGE_4X3 to "4×3",
                                WeatherWidgetSizeMode.COMPACT_2X2 to "2×2",
                                WeatherWidgetSizeMode.WIDE_4X1 to "4×1"
                            ).forEach { (mode, label) ->
                                val selected = mode == weatherPreviewSize
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) Color(0xFF27272E) else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            weatherPreviewSize = mode
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) StudioInk else StudioMuted
                                    )
                                }
                            }
                        }
                        StudioScope.COUNTDOWN -> {
                            listOf(
                                WidgetSizeMode.MEDIUM_4X2 to "4×2",
                                WidgetSizeMode.COMPACT_2X2 to "2×2",
                                WidgetSizeMode.WIDE_4X1 to "4×1"
                            ).forEach { (mode, label) ->
                                val selected = mode == previewSize
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) Color(0xFF27272E) else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            previewSize = mode
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) StudioInk else StudioMuted
                                    )
                                }
                            }
                        }
                        StudioScope.PRAYER -> {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0xFF27272E))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "نظرة اليوم · 4×2" else "Today Glance · 4×2",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioInk
                                )
                            }
                        }
                        StudioScope.QURAN -> {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0xFF27272E))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "ورد القرآن · 4×2" else "Quran Wird · 4×2",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioInk
                                )
                            }
                        }
                        StudioScope.ADHKAR -> {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0xFF27272E))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "أذكار ومسبحة · 4×2" else "Adhkar & Tasbih · 4×2",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioInk
                                )
                            }
                        }
                        StudioScope.HADITH -> {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0xFF27272E))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "حديث اليوم · 4×2" else "Daily Hadith · 4×2",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioInk
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(100.dp))
                        .padding(3.dp)
                ) {
                    WallpaperBackdrop.entries.forEach { wp ->
                        val selected = wp == backdrop
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (selected) Color(0xFF27272E) else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    backdrop = wp
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (isArabic) wp.labelAr else wp.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) StudioInk else StudioMuted
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = StudioBorder)

        // 3. Active Scoped Studio Tab Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "studio_tab"
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (tab) {
                        StudioTab.THEMES -> {
                            val onPickBackdrop = { backdropPickerLauncher.launch("image/*") }
                            val onClearBackdrop = {
                                persRepo.clearBackdrop()
                                persConfig = persRepo.readConfig()
                                refreshAllWidgets()
                            }
                            val onPersChange: (app.miad.countdown.data.PersonalizationConfig) -> Unit = { updatedPers ->
                                persConfig = updatedPers
                                persRepo.saveConfig(updatedPers)
                                refreshAllWidgets()
                            }
                            val editWeatherTheme = scope == StudioScope.WEATHER && !weatherConfig.syncWithCountdownTheme
                            if (editWeatherTheme) {
                                ThemesPanel(
                                    config = config.copy(
                                        theme = weatherConfig.customTheme,
                                        customAccentArgb = weatherConfig.customAccentArgb
                                    ),
                                    isArabic = isArabic,
                                    persConfig = persConfig,
                                    onPickBackdrop = onPickBackdrop,
                                    onClearBackdrop = onClearBackdrop,
                                    onPersChange = onPersChange,
                                    onChange = { updated ->
                                        onWeatherConfigChange(
                                            weatherConfig.copy(
                                                customTheme = updated.theme,
                                                customAccentArgb = updated.customAccentArgb
                                            )
                                        )
                                        onConfigChange(
                                            config.copy(
                                                daylightAdaptive = updated.daylightAdaptive,
                                                artVisibility = updated.artVisibility
                                            )
                                        )
                                    }
                                )
                            } else {
                                ThemesPanel(
                                    config = config,
                                    isArabic = isArabic,
                                    persConfig = persConfig,
                                    onPickBackdrop = onPickBackdrop,
                                    onClearBackdrop = onClearBackdrop,
                                    onPersChange = onPersChange,
                                    onChange = onConfigChange
                                )
                            }
                        }
                        StudioTab.LAYOUT -> LayoutPanel(config, isArabic, onConfigChange)
                        StudioTab.WEATHER -> WeatherStudioPanel(
                            context = context,
                            config = config,
                            weatherConfig = weatherConfig,
                            weatherRepo = weatherRepo,
                            savedCities = savedCities,
                            report = fullReport,
                            isArabic = isArabic,
                            onCitiesChanged = { savedCities = it },
                            onReportUpdated = { fresh ->
                                fullReport = fresh
                                MiadWeatherWidgetProvider.updateAllWidgets(context)
                                MiadWidgetProvider.updateAllWidgets(context)
                                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                            },
                            onConfigChange = onConfigChange,
                            onWeatherConfigChange = onWeatherConfigChange,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        )
                        StudioTab.PRAYER -> PrayerStudioPanel(
                            prayerConfig = prayerConfig,
                            isArabic = isArabic,
                            onChange = onPrayerConfigChange
                        )
                        StudioTab.DATE -> DatePanel(context, config, isArabic, onConfigChange)
                        StudioTab.TEXT -> TextPanel(
                            context = context,
                            config = config,
                            isArabic = isArabic,
                            onChange = onConfigChange,
                            onDhikrChanged = {
                                dhikrRefreshKey++
                                MiadWidgetProvider.updateAllWidgets(context)
                                MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                            },
                            onOpenAdhkar = onOpenAdhkar,
                            onResetDefaults = onResetDefaults
                        )
                        StudioTab.ALERTS -> AlertsPanel(
                            context = context,
                            config = config,
                            prayerConfig = prayerConfig,
                            isArabic = isArabic,
                            onRequestPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onChange = onConfigChange,
                            onPrayerConfigChange = onPrayerConfigChange
                        )
                    }
                }
            }
        }

        // 4. Scoped Contextual Bottom Tab Bar (Only 2–4 relevant tabs!)
        HorizontalDivider(color = StudioBorder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioBg)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            scopedTabs.forEach { tab ->
                val selected = tab == activeTab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeTab = tab
                        }
                        .padding(vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (selected) StudioInk else Color(0xFF666672),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (isArabic) tab.labelAr else tab.labelEn,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) StudioInk else Color(0xFF666672),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemesPanel(
    config: MiadConfig,
    isArabic: Boolean,
    persConfig: app.miad.countdown.data.PersonalizationConfig,
    onPickBackdrop: () -> Unit,
    onClearBackdrop: () -> Unit,
    onPersChange: (app.miad.countdown.data.PersonalizationConfig) -> Unit,
    onChange: (MiadConfig) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    SectionLabel(if (isArabic) "عوالم الثيمات الحية (12 ثيم)" else "Living Thematic Worlds (12)")
    ThemeGrid(
        selectedTheme = config.theme,
        isArabic = isArabic,
        onSelect = { onChange(config.copy(theme = it, customAccentArgb = null)) }
    )

    ToggleRow(
        title = if (isArabic) "تفاعل حي مع ضوء النهار والليل والطقس" else "Live Daylight & Weather Mood",
        checked = config.daylightAdaptive,
        onCheckedChange = { onChange(config.copy(daylightAdaptive = it)) }
    )

    ToggleRow(
        title = if (isArabic) "عوالم فنية مخصصة لكل قسم" else "Per-Category Living Worlds",
        checked = config.perCategoryWorlds,
        onCheckedChange = { onChange(config.copy(perCategoryWorlds = it)) }
    )

    SliderRow(
        label = if (isArabic) "وضوح اللوحة الفنية" else "Art Visibility",
        valueText = "${(config.artVisibility * 100).toInt()}%",
        value = config.artVisibility,
        range = 0.0f..1.0f,
        onValueChange = { onChange(config.copy(artVisibility = it)) }
    )

    // Custom Photo Backdrop (خلفية بصورتك الخاصة)
    SectionLabel(if (isArabic) "خلفية بصورتك الخاصة" else "Custom Photo Backdrop")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF27272E))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPickBackdrop()
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (persConfig.hasCustomBackdrop) {
                        if (isArabic) "تغيير الصورة 🖼" else "Change Photo 🖼"
                    } else {
                        if (isArabic) "اختيار صورة من المعرض 🖼" else "Pick Photo from Gallery 🖼"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = StudioInk
                )
            }
            if (persConfig.hasCustomBackdrop) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x28EF4444))
                        .border(1.dp, Color(0x55EF4444), RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClearBackdrop()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isArabic) "إزالة" else "Remove",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
        }
        if (persConfig.hasCustomBackdrop) {
            ToggleRow(
                title = if (isArabic) "تمويه ناعم للخلفية" else "Soft Atmospheric Blur",
                checked = persConfig.customBackdropSoftBlur,
                onCheckedChange = { onPersChange(persConfig.copy(customBackdropSoftBlur = it)) }
            )
            SliderRow(
                label = if (isArabic) "تعتيم الخلفية لوضوح النص" else "Contrast Scrim",
                valueText = "${(persConfig.customBackdropScrim * 100).toInt()}%",
                value = persConfig.customBackdropScrim,
                range = 0.15f..0.80f,
                onValueChange = { onPersChange(persConfig.copy(customBackdropScrim = it)) }
            )
        }
    }

    SectionLabel(if (isArabic) "لون التمييز" else "Accent Color")
    AccentSwatchRow(
        selectedArgb = config.customAccentArgb ?: config.theme.defaultAccent,
        onSelect = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChange(config.copy(customAccentArgb = it))
        }
    )

    // Shareable Theme Presets (MIAD-STYLE:...)
    val ctx = LocalContext.current
    var showImportStyleDialog by remember { mutableStateOf(false) }
    var styleCodeInput by remember { mutableStateOf("") }

    SectionLabel(if (isArabic) "مشاركة واستيراد ستايل الويدجت" else "Shareable Style Presets")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val code = app.miad.countdown.data.ThemePresetCodec.encode(config)
                    val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Miad Style", code))
                    Toast.makeText(
                        ctx,
                        if (isArabic) "تم نسخ كود الستايل ✓" else "Style code copied ✓",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isArabic) "نسخ كود الستايل 📋" else "Copy Style Code 📋",
                style = MaterialTheme.typography.labelLarge,
                color = StudioInk
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    val clip = clipboard?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    styleCodeInput = if (clip.startsWith("MIAD-STYLE:")) clip else ""
                    showImportStyleDialog = true
                }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isArabic) "استيراد كود ↙" else "Import Code ↙",
                style = MaterialTheme.typography.labelLarge,
                color = StudioInk
            )
        }
    }

    if (showImportStyleDialog) {
        MiadStudioDialog(
            title = if (isArabic) "استيراد ستايل ميعاد" else "Import Miad Style",
            isArabic = isArabic,
            onDismiss = { showImportStyleDialog = false },
            footer = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiadStudioSecondaryButton(
                        label = if (isArabic) "إلغاء" else "Cancel",
                        onClick = { showImportStyleDialog = false },
                        modifier = Modifier.weight(1f)
                    )
                    MiadStudioPrimaryButton(
                        label = if (isArabic) "تطبيق" else "Apply",
                        onClick = {
                            val decoded = app.miad.countdown.data.ThemePresetCodec.decode(styleCodeInput, config)
                            if (decoded != null) {
                                onChange(decoded)
                                showImportStyleDialog = false
                                Toast.makeText(
                                    ctx,
                                    if (isArabic) "تم تطبيق الستايل بنجاح ✓" else "Style applied ✓",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    ctx,
                                    if (isArabic) "كود الستايل غير صالح" else "Invalid style code",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        ) {
            androidx.compose.material3.OutlinedTextField(
                value = styleCodeInput,
                onValueChange = { styleCodeInput = it },
                label = { Text("MIAD-STYLE:...") },
                singleLine = false,
                maxLines = 3,
                colors = studioTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WeatherStudioPanel(
    context: Context,
    config: MiadConfig,
    weatherConfig: WeatherWidgetConfig,
    weatherRepo: WeatherRepository,
    savedCities: List<SavedCity>,
    report: FullWeatherReport?,
    isArabic: Boolean,
    onCitiesChanged: (List<SavedCity>) -> Unit,
    onReportUpdated: (FullWeatherReport?) -> Unit,
    onConfigChange: (MiadConfig) -> Unit,
    onWeatherConfigChange: (WeatherWidgetConfig) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var locationStatus by remember { mutableStateOf<String?>(null) }
    var gpsDisabledPrompt by remember { mutableStateOf(false) }

    // Live debounced search-as-you-type
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(360L)
        searchResults = weatherRepo.searchCities(q, isArabic)
    }

    val runFullLocationDetection = {
        loading = true
        gpsDisabledPrompt = false
        locationStatus = if (isArabic) "جاري التقاط موقعك..." else "Detecting your location..."
        scope.launch {
            when (val res = LocationHelper.detectCurrentLocation(context, isArabic, allowIpFallback = true)) {
                is LocationDetectionResult.Success -> {
                    val gpsCity = SavedCity(
                        id = WeatherRepository.GPS_CITY_ID,
                        name = res.cityName,
                        region = res.region,
                        country = res.country,
                        latitude = res.latitude,
                        longitude = res.longitude,
                        isGps = true
                    )
                    val updated = weatherRepo.addOrSelectCity(gpsCity)
                    onCitiesChanged(updated)
                    onWeatherConfigChange(weatherConfig.copy(activeCityId = gpsCity.id))
                    val fresh = weatherRepo.fetchFullReport(gpsCity, force = true)
                    onReportUpdated(fresh)
                    locationStatus = if (res.usedIpFallback) {
                        if (isArabic) "تم التحديد عبر الشبكة: ${res.cityName} ✓" else "Detected via network: ${res.cityName} ✓"
                    } else {
                        if (isArabic) "تم التحديد عبر GPS: ${res.cityName} ✓" else "Detected via GPS: ${res.cityName} ✓"
                    }
                    gpsDisabledPrompt = !LocationHelper.isLocationEnabled(context)
                }
                is LocationDetectionResult.LocationServicesDisabled -> {
                    gpsDisabledPrompt = true
                    locationStatus = if (isArabic) "خدمة الموقع (GPS) مغلقة على الجهاز" else "Device GPS is turned off"
                }
                is LocationDetectionResult.PermissionDenied -> {
                    locationStatus = if (isArabic) "لم يتم منح إذن الموقع" else "Location permission denied"
                }
                is LocationDetectionResult.Error -> {
                    locationStatus = res.message
                }
            }
            loading = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms.values.any { it }
        if (granted) {
            runFullLocationDetection()
        } else {
            // Still offer network detection or manual quick-pick
            locationStatus = if (isArabic) "يمكنك اختيار مدينتك من القائمة أو البحث أدناه" else "Pick a quick city or search below"
        }
    }

    val ensureNotifPerm = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) onRequestNotificationPermission()
        }
    }

    // 1. Weather Widget Layout Picker
    SectionLabel(if (isArabic) "تخطيط ويدجت الطقس (4×2)" else "Weather Widget Layout (4×2)")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WeatherLayoutStyle.entries.forEach { style ->
            PillOption(
                label = if (isArabic) style.labelAr else style.labelEn,
                selected = weatherConfig.layoutStyle == style,
                modifier = Modifier.weight(1f),
                onClick = { onWeatherConfigChange(weatherConfig.copy(layoutStyle = style)) }
            )
        }
    }

    // 2. Theme Sync vs Independent Weather Theme
    ToggleRow(
        title = if (isArabic) "مزامنة ثيم الطقس مع العدّاد" else "Sync Theme with Countdown",
        checked = weatherConfig.syncWithCountdownTheme,
        onCheckedChange = { onWeatherConfigChange(weatherConfig.copy(syncWithCountdownTheme = it)) }
    )

    if (!weatherConfig.syncWithCountdownTheme) {
        SectionLabel(if (isArabic) "ثيم ويدجت الطقس المستقل" else "Weather Widget Theme")
        ThemeGrid(
            selectedTheme = weatherConfig.customTheme,
            isArabic = isArabic,
            onSelect = { onWeatherConfigChange(weatherConfig.copy(customTheme = it, customAccentArgb = null)) }
        )
        SectionLabel(if (isArabic) "ملمس الخلفية" else "Surface Finish")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SurfaceFinish.entries.forEach { fin ->
                PillOption(
                    label = if (isArabic) fin.labelAr else fin.labelEn,
                    selected = weatherConfig.customFinish == fin,
                    modifier = Modifier.weight(1f),
                    onClick = { onWeatherConfigChange(weatherConfig.copy(customFinish = fin)) }
                )
            }
        }
        SliderRow(
            label = if (isArabic) "الشفافية" else "Opacity",
            valueText = "${(weatherConfig.customOpacity * 100).toInt()}%",
            value = weatherConfig.customOpacity,
            range = 0.45f..1.0f,
            onValueChange = { onWeatherConfigChange(weatherConfig.copy(customOpacity = it)) }
        )
        SliderRow(
            label = if (isArabic) "استدارة الزوايا" else "Corner Radius",
            valueText = "${weatherConfig.customCornerRadiusDp.toInt()}dp",
            value = weatherConfig.customCornerRadiusDp,
            range = 10f..42f,
            onValueChange = { onWeatherConfigChange(weatherConfig.copy(customCornerRadiusDp = it)) }
        )
    }

    HorizontalDivider(color = StudioBorder)

    // 3. Multi-City Manager
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionLabel(if (isArabic) "المدن المحفوظة (اضغط لاختيار الويدجت)" else "Saved Cities (Tap for Widget)")
        if (loading) {
            Text(
                text = if (isArabic) "تحديث..." else "Updating...",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF6EE7B7)
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        savedCities.forEach { city ->
            val isActive = city.id == weatherConfig.activeCityId ||
                (savedCities.none { it.id == weatherConfig.activeCityId } && city == savedCities.first())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) Color(0xFF1C1C23) else StudioSurface)
                    .border(1.dp, if (isActive) StudioInk else StudioBorder, RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        weatherRepo.setActiveCity(city.id)
                        onWeatherConfigChange(weatherConfig.copy(activeCityId = city.id))
                        loading = true
                        scope.launch {
                            val fresh = weatherRepo.fetchFullReport(city, force = false)
                            onReportUpdated(fresh)
                            loading = false
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (city.isGps) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = StudioInk, modifier = Modifier.size(16.dp))
                    }
                    Column {
                        Text(city.name, style = MaterialTheme.typography.bodyLarge, color = StudioInk)
                        val sub = city.subtitle()
                        if (sub.isNotBlank()) {
                            Text(sub, style = MaterialTheme.typography.labelMedium, color = StudioMuted)
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isActive && report != null && report.cityId == city.id) {
                        Text(
                            text = report.displayTemp(config.tempUnit, config.numeralStyle),
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioInk
                        )
                    }
                    if (savedCities.size > 1) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove",
                            tint = StudioMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    val updated = weatherRepo.removeCity(city.id)
                                    onCitiesChanged(updated)
                                    val newActive = weatherRepo.getActiveCity()
                                    onWeatherConfigChange(weatherConfig.copy(activeCityId = newActive.id))
                                    onReportUpdated(weatherRepo.readCachedReport(newActive.id))
                                }
                        )
                    }
                }
            }
        }
    }

    // GPS Auto-detect button (Fine + Coarse + IP fallback)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioInk)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (LocationHelper.hasAnyLocationPermission(context)) {
                    runFullLocationDetection()
                } else {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = StudioBg, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (loading) {
                if (isArabic) "جاري تحديد موقعك..." else "Detecting location..."
            } else {
                if (isArabic) "تحديد موقعي الحالي (GPS)" else "Detect My Location (GPS)"
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = StudioBg
        )
    }

    if (locationStatus != null) {
        Text(
            text = locationStatus ?: "",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF6EE7B7)
        )
    }

    if (gpsDisabledPrompt) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x22F59E0B))
                .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(12.dp))
                .clickable { LocationHelper.openLocationSettings(context) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isArabic) "GPS مغلق — اضغط لتفعيله من الإعدادات" else "GPS is off — tap to open Location Settings",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFCD34D),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (isArabic) "تفعيل" else "Enable",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFFCD34D)
            )
        }
    }

    // Quick-Pick Egypt & Popular Cities
    SectionLabel(if (isArabic) "اختيار سريع للمدن" else "Quick-Pick Cities")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LocationHelper.quickPickCities(isArabic).forEach { qp ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(StudioSurface)
                    .border(1.dp, StudioBorder, RoundedCornerShape(100.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val updated = weatherRepo.addOrSelectCity(qp)
                        onCitiesChanged(updated)
                        onWeatherConfigChange(weatherConfig.copy(activeCityId = qp.id))
                        loading = true
                        scope.launch {
                            val fresh = weatherRepo.fetchFullReport(qp, force = true)
                            onReportUpdated(fresh)
                            loading = false
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = qp.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioInk
                )
            }
        }
    }

    // Search & Add City
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(if (isArabic) "أضف مدينة (مثال: الحسينية، القاهرة)" else "Add city (e.g. Cairo, Tokyo)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
            colors = studioTextFieldColors(),
            shape = RoundedCornerShape(12.dp)
        )
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioInk)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    loading = true
                    scope.launch {
                        searchResults = weatherRepo.searchCities(searchQuery, isArabic)
                        loading = false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = StudioBg, modifier = Modifier.size(20.dp))
        }
    }

    if (searchResults.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            searchResults.forEach { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val saved = res.toSavedCity()
                            val updated = weatherRepo.addOrSelectCity(saved)
                            onCitiesChanged(updated)
                            onWeatherConfigChange(weatherConfig.copy(activeCityId = saved.id))
                            searchResults = emptyList()
                            searchQuery = ""
                            loading = true
                            scope.launch {
                                val fresh = weatherRepo.fetchFullReport(saved, force = true)
                                onReportUpdated(fresh)
                                loading = false
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(res.name, style = MaterialTheme.typography.bodyLarge, color = StudioInk)
                        val sub = res.displaySubtitle()
                        if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelMedium, color = StudioMuted)
                    }
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = StudioInk, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    HorizontalDivider(color = StudioBorder)

    // 4. Units, Countdown Badge & Smart Weather Alerts
    SectionLabel(if (isArabic) "وحدة الحرارة" else "Temperature Unit")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillOption(
            label = "°C",
            selected = config.tempUnit == TempUnit.CELSIUS,
            modifier = Modifier.weight(1f),
            onClick = { onConfigChange(config.copy(tempUnit = TempUnit.CELSIUS)) }
        )
        PillOption(
            label = "°F",
            selected = config.tempUnit == TempUnit.FAHRENHEIT,
            modifier = Modifier.weight(1f),
            onClick = { onConfigChange(config.copy(tempUnit = TempUnit.FAHRENHEIT)) }
        )
    }

    ToggleRow(
        title = if (isArabic) "إظهار شارة الطقس في ويدجت العدّاد أيضاً" else "Also show Weather badge on Countdown",
        checked = config.showWeather,
        onCheckedChange = { onConfigChange(config.copy(showWeather = it)) }
    )

    SectionLabel(if (isArabic) "تنبيهات الطقس الذكية" else "Smart Weather Alerts")
    ToggleRow(
        title = if (isArabic) "تنبيه اقتراب المطر 🌧" else "Rain Incoming Alert 🌧",
        checked = weatherConfig.alertRain,
        onCheckedChange = {
            if (it) ensureNotifPerm()
            onWeatherConfigChange(weatherConfig.copy(alertRain = it))
        }
    )
    ToggleRow(
        title = if (isArabic) "تنبيه موجات الحر أو البرد الشديد" else "Extreme Heat / Cold Alert",
        checked = weatherConfig.alertExtremeTemp,
        onCheckedChange = {
            if (it) ensureNotifPerm()
            onWeatherConfigChange(weatherConfig.copy(alertExtremeTemp = it))
        }
    )
}

@Composable
private fun LayoutPanel(
    config: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit
) {
    SectionLabel(if (isArabic) "تخطيط ويدجت العدّاد (4×2)" else "Countdown Layout (4×2)")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetLayoutStyle.entries.forEach { style ->
            PillOption(
                label = if (isArabic) style.labelAr else style.labelEn,
                selected = config.layoutStyle == style,
                modifier = Modifier.weight(1f),
                onClick = { onChange(config.copy(layoutStyle = style)) }
            )
        }
    }

    SectionLabel(if (isArabic) "ملمس الخلفية" else "Surface Finish")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SurfaceFinish.entries.forEach { finish ->
            PillOption(
                label = if (isArabic) finish.labelAr else finish.labelEn,
                selected = config.surfaceFinish == finish,
                modifier = Modifier.weight(1f),
                onClick = { onChange(config.copy(surfaceFinish = finish)) }
            )
        }
    }

    SectionLabel(if (isArabic) "شكل شريط التقدم" else "Progress Style")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProgressStyle.entries.forEach { style ->
            PillOption(
                label = if (isArabic) style.labelAr else style.labelEn,
                selected = config.progressStyle == style,
                modifier = Modifier.weight(1f),
                onClick = { onChange(config.copy(progressStyle = style)) }
            )
        }
    }

    SliderRow(
        label = if (isArabic) "استدارة الزوايا" else "Corner Radius",
        valueText = CountdownCalculator.applyNumeralStyle("${config.cornerRadiusDp.toInt()}dp", config.numeralStyle),
        value = config.cornerRadiusDp,
        range = 10f..42f,
        onValueChange = { onChange(config.copy(cornerRadiusDp = it)) }
    )
    SliderRow(
        label = if (isArabic) "الشفافية" else "Opacity",
        valueText = CountdownCalculator.applyNumeralStyle("${(config.glassOpacity * 100).toInt()}%", config.numeralStyle),
        value = config.glassOpacity,
        range = 0.45f..1.0f,
        onValueChange = { onChange(config.copy(glassOpacity = it)) }
    )
    ToggleRow(
        title = if (isArabic) "أرقام عريضة (Bold)" else "Bold Hero Numbers",
        checked = config.heroBold,
        onCheckedChange = { onChange(config.copy(heroBold = it)) }
    )
    ToggleRow(
        title = if (isArabic) "وضع الحد الأدنى (إخفاء العنوان)" else "Minimal Mode (Hide Title)",
        checked = config.minimalMode,
        onCheckedChange = { onChange(config.copy(minimalMode = it)) }
    )
}

@Composable
private fun DatePanel(
    context: Context,
    config: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit
) {
    OutlinedTextField(
        value = config.title,
        onValueChange = { onChange(config.copy(title = it)) },
        label = { Text(if (isArabic) "عنوان العدّاد" else "Countdown Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )
    OutlinedTextField(
        value = config.celebrationMessage,
        onValueChange = { onChange(config.copy(celebrationMessage = it)) },
        label = { Text(if (isArabic) "رسالة يوم الوصول" else "Arrival Message") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )
    DateActionRow(
        label = if (isArabic) "الموعد المستهدف" else "Target Date & Time",
        value = CountdownCalculator.formatDateTime(config.targetEpochMillis, config.language, config.numeralStyle),
        icon = Icons.Rounded.Schedule,
        onClick = {
            showDateTimePicker(context, config.targetEpochMillis) { picked ->
                onChange(config.copy(targetEpochMillis = picked))
            }
        }
    )
    DateActionRow(
        label = if (isArabic) "بداية الرحلة" else "Journey Start Date",
        value = CountdownCalculator.formatDate(config.startEpochMillis, config.language, config.numeralStyle),
        icon = Icons.Rounded.CalendarMonth,
        onClick = {
            showDateOnlyPicker(context, config.startEpochMillis) { picked ->
                onChange(config.copy(startEpochMillis = picked))
            }
        }
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .clickable {
                onChange(
                    config.copy(
                        targetEpochMillis = MiadConfig.defaultFebFirst2027Millis(),
                        title = if (isArabic) MiadConfig.DEFAULT_TITLE_AR else MiadConfig.DEFAULT_TITLE_EN
                    )
                )
            }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = StudioMuted, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isArabic) "إعادة ضبط إلى 1 فبراير 2027" else "Reset to Feb 1, 2027",
            style = MaterialTheme.typography.labelLarge,
            color = StudioInk
        )
    }

    // 1-Tap Islamic Occasions Presets (Hijri Umm al-Qura auto-calculated)
    val islamicPresets = remember {
        val offset = PrayerRepository.getInstance(context).readConfig().hijriOffsetDays
        app.miad.countdown.data.HijriCalendarHelper.upcomingIslamicPresets(offsetDays = offset)
    }
    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "مناسبات إسلامية (ضغطة واحدة)" else "Islamic Occasions (1-Tap)")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        islamicPresets.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { preset ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioSurface)
                            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                onChange(
                                    config.copy(
                                        title = if (isArabic) preset.titleAr else preset.titleEn,
                                        targetEpochMillis = preset.targetEpochMillis,
                                        startEpochMillis = System.currentTimeMillis()
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    if (isArabic) "تم ضبط العدّاد على ${preset.titleAr} ✓" else "Countdown set to ${preset.titleEn} ✓",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${preset.emoji} ${if (isArabic) preset.titleAr else preset.titleEn}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = StudioInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (isArabic) preset.hijriLabelAr else preset.hijriLabelEn} · ${
                                CountdownCalculator.formatDate(preset.targetEpochMillis, config.language, config.numeralStyle)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Per-widget event assignment when user has multiple countdowns & placed widgets
    val eventsRepo = remember { app.miad.countdown.data.CountdownEventsRepository.getInstance(context) }
    val allEvents = remember(config) { eventsRepo.readEvents(config) }
    val widgetIds = remember {
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, MiadWidgetProvider::class.java))
            .toList()
    }
    if (allEvents.size > 1 && widgetIds.isNotEmpty()) {
        var bindingTick by remember { mutableIntStateOf(0) }
        HorizontalDivider(color = StudioBorder)
        SectionLabel(if (isArabic) "تخصيص موعد لكل ويدجت على الشاشة" else "Assign Event per Home-Screen Widget")
        widgetIds.forEachIndexed { idx, wId ->
            val currentPinned = remember(bindingTick, wId) { eventsRepo.readWidgetEventId(wId) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isArabic) "ويدجت العدّاد #${idx + 1}" else "Countdown Widget #${idx + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val followSelected = currentPinned == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (followSelected) Color(0xFF27272E) else StudioSurface)
                            .border(1.dp, if (followSelected) StudioInk else StudioBorder, RoundedCornerShape(100.dp))
                            .clickable {
                                eventsRepo.setWidgetEventId(wId, null)
                                bindingTick++
                                MiadWidgetProvider.updateAllWidgets(context)
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isArabic) "الموعد النشط" else "Follow Active",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (followSelected) StudioInk else StudioMuted
                        )
                    }
                    allEvents.forEach { evt ->
                        val selected = currentPinned == evt.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (selected) Color(0xFF27272E) else StudioSurface)
                                .border(1.dp, if (selected) StudioInk else StudioBorder, RoundedCornerShape(100.dp))
                                .clickable {
                                    eventsRepo.setWidgetEventId(wId, evt.id)
                                    bindingTick++
                                    MiadWidgetProvider.updateAllWidgets(context)
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = evt.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) StudioInk else StudioMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextPanel(
    context: Context,
    config: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit,
    onDhikrChanged: () -> Unit,
    onOpenAdhkar: () -> Unit,
    onResetDefaults: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val adhkarRepo = remember { AdhkarRepository.getInstance(context) }
    var selectedCategory by remember { mutableStateOf(adhkarRepo.readCategory()) }
    var selectedRotation by remember { mutableStateOf(adhkarRepo.readRotation()) }

    OutlinedTextField(
        value = config.title,
        onValueChange = { onChange(config.copy(title = it)) },
        label = { Text(if (isArabic) "عنوان العدّاد" else "Countdown Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )
    OutlinedTextField(
        value = config.celebrationMessage,
        onValueChange = { onChange(config.copy(celebrationMessage = it)) },
        label = { Text(if (isArabic) "رسالة يوم الوصول" else "Arrival Message") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )

    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "الأذكار وأدعية الأنبياء" else "Adhkar & Prophets' Du'aa")
    ToggleRow(
        title = if (isArabic) "إظهار الذكر اليومي في الويدجت" else "Show Daily Dhikr on Widget",
        checked = config.showDailyQuote,
        onCheckedChange = { onChange(config.copy(showDailyQuote = it)) }
    )

    // Category selector
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DhikrCategory.entries.forEach { cat ->
            val selected = cat == selectedCategory
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (selected) Color(0xFF27272E) else StudioSurface)
                    .border(
                        width = if (selected) 1.2.dp else 1.dp,
                        color = if (selected) StudioInk else StudioBorder,
                        shape = RoundedCornerShape(100.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedCategory = cat
                        adhkarRepo.saveCategory(cat)
                        onDhikrChanged()
                    }
                    .padding(horizontal = 13.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isArabic) cat.labelAr else cat.labelEn,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) StudioInk else StudioMuted,
                    maxLines = 1
                )
            }
        }
    }

    // Rotation frequency
    SectionLabel(if (isArabic) "تحديث الذكر تلقائياً" else "Auto Rotation")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DhikrRotation.entries.forEach { rot ->
            PillOption(
                label = if (isArabic) rot.labelAr else rot.labelEn,
                selected = selectedRotation == rot,
                modifier = Modifier.weight(1f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedRotation = rot
                    adhkarRepo.saveRotation(rot)
                    onDhikrChanged()
                }
            )
        }
    }

    // Instant Shuffle + Open Adhkar Sanctuary
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    adhkarRepo.shuffleNext()
                    onDhikrChanged()
                }
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = StudioInk, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isArabic) "ذكر جديد" else "Shuffle",
                style = MaterialTheme.typography.labelLarge,
                color = StudioInk
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenAdhkar()
                }
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StudioInk, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isArabic) "الأذكار والمسبحة" else "Adhkar & Tasbih",
                style = MaterialTheme.typography.labelLarge,
                color = StudioInk
            )
        }
    }

    OutlinedTextField(
        value = config.customQuote,
        onValueChange = { onChange(config.copy(customQuote = it)) },
        label = {
            Text(
                if (isArabic) "نص ثابت مخصص (اتركه فارغاً لتدوير الأذكار)"
                else "Fixed Custom Line (Leave empty for rotating Adhkar)"
            )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )
    Text(
        text = if (isArabic) "يمكنك تعديل اللغة والأرقام والنسخ الاحتياطي من الإعدادات العامة (⚙)." else "Language, numerals, backup & reset live in Global Settings.",
        style = MaterialTheme.typography.labelSmall,
        color = StudioMuted
    )
}

@Composable
private fun PrayerStudioPanel(
    prayerConfig: PrayerConfig,
    isArabic: Boolean,
    onChange: (PrayerConfig) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    SectionLabel(if (isArabic) "طريقة حساب المواقيت" else "Calculation Method")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrayerCalcMethod.entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { method ->
                    PillOption(
                        label = if (isArabic) method.labelAr else method.labelEn,
                        selected = prayerConfig.method == method,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChange(prayerConfig.copy(method = method))
                        }
                    )
                }
            }
        }
    }
    HorizontalDivider(color = StudioBorder)
    ToggleRow(
        title = if (isArabic) "مذهب العصر الحنفي" else "Hanafi Asr Method",
        checked = prayerConfig.hanafiAsr,
        onCheckedChange = { onChange(prayerConfig.copy(hanafiAsr = it)) }
    )
    HorizontalDivider(color = StudioBorder)
    val hijriPreview = remember(prayerConfig.hijriOffsetDays, isArabic) {
        if (isArabic) {
            app.miad.countdown.data.HijriCalendarHelper.formatHijriAr(System.currentTimeMillis(), prayerConfig.hijriOffsetDays)
        } else {
            app.miad.countdown.data.HijriCalendarHelper.formatHijriEn(System.currentTimeMillis(), prayerConfig.hijriOffsetDays)
        }
    }
    SectionLabel(if (isArabic) "تعديل التاريخ الهجري ($hijriPreview)" else "Hijri Date Offset ($hijriPreview)")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(-2, -1, 0, 1, 2).forEach { offset ->
            val label = when {
                offset > 0 -> "+$offset"
                else -> "$offset"
            }
            PillOption(
                label = label,
                selected = prayerConfig.hijriOffsetDays == offset,
                modifier = Modifier.weight(1f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange(prayerConfig.copy(hijriOffsetDays = offset))
                }
            )
        }
    }
    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "قاعدة خطوط العرض العالية" else "High-Latitude Rule")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        app.miad.countdown.data.HighLatRule.entries.forEach { rule ->
            PillOption(
                label = if (isArabic) rule.labelAr else rule.labelEn,
                selected = prayerConfig.highLatRule == rule,
                modifier = Modifier.weight(1f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange(prayerConfig.copy(highLatRule = rule))
                }
            )
        }
    }
    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "تعديل الدقائق يدوياً (±٣٠ د)" else "Manual Minute Offsets (±30m)")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        app.miad.countdown.data.PrayerName.entries.filter { it.isObligatory }.forEach { prayer ->
            val off = prayerConfig.offsetMinutesFor(prayer)
            val offLabel = when {
                off > 0 -> "+$off"
                else -> "$off"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurface)
                    .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) prayer.labelAr else prayer.labelEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioInk
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onChange(prayerConfig.withOffset(prayer, -1))
                            },
                        contentAlignment = Alignment.Center
                    ) { Text("−", color = StudioInk, fontWeight = FontWeight.Bold) }
                    Text(
                        text = if (isArabic) "$offLabel د" else "${offLabel}m",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (off != 0) Color(0xFFE8C680) else StudioMuted
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onChange(prayerConfig.withOffset(prayer, +1))
                            },
                        contentAlignment = Alignment.Center
                    ) { Text("+", color = StudioInk, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun AlertsPanel(
    context: Context,
    config: MiadConfig,
    prayerConfig: PrayerConfig,
    isArabic: Boolean,
    onRequestPermission: () -> Unit,
    onChange: (MiadConfig) -> Unit,
    onPrayerConfigChange: (PrayerConfig) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val ensurePermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) onRequestPermission()
        }
    }

    SectionLabel(if (isArabic) "تجربة كل الإشعارات فوراً" else "Test Any Notification Instantly")
    val testItems = remember(isArabic) {
        listOf(
            CompanionAlertScheduler.KIND_MORNING_BRIEF to (if (isArabic) "ملخص الصباح" else "Morning"),
            CompanionAlertScheduler.KIND_EVENING_BRIEF to (if (isArabic) "ملخص المساء" else "Evening"),
            CompanionAlertScheduler.KIND_PRAYER to (if (isArabic) "الأذان والصلاة" else "Prayer"),
            CompanionAlertScheduler.KIND_PRE_PRAYER to (if (isArabic) "قبل الصلاة" else "Pre-Prayer"),
            CompanionAlertScheduler.KIND_FASTING to (if (isArabic) "صيام السنّة" else "Fasting"),
            CompanionAlertScheduler.KIND_AYAH to (if (isArabic) "آية اليوم" else "Daily Ayah"),
            CompanionAlertScheduler.KIND_QURAN_WIRD to (if (isArabic) "ورد القرآن" else "Quran Wird"),
            CompanionAlertScheduler.KIND_FRIDAY_KAHF to (if (isArabic) "سورة الكهف" else "Al-Kahf"),
            CompanionAlertScheduler.KIND_HADITH to (if (isArabic) "حديث اليوم" else "Hadith"),
            CompanionAlertScheduler.KIND_STREAK_SAVER to (if (isArabic) "حماية السلسلة 🔥" else "Streak Saver 🔥"),
            app.miad.countdown.receiver.CompanionAlertReceiver.KIND_COUNTDOWN_TEST to (if (isArabic) "موعد العدّاد" else "Milestone")
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        testItems.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (kind, label) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioSurface)
                            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ensurePermission()
                                val sent = app.miad.countdown.receiver.CompanionAlertReceiver.sendTestNotification(context, kind)
                                Toast.makeText(
                                    context,
                                    if (sent) {
                                        if (isArabic) "تم إرسال تجربة: $label" else "Sent test: $label"
                                    } else {
                                        if (isArabic) "اسمح بالإشعارات أولاً لتجربة $label" else "Allow notifications first"
                                    },
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "🔔 $label" else "🔔 $label",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = StudioInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "ملخصات ميعاد الذكية" else "Smart Daily Briefs")
    ToggleRow(
        title = if (isArabic) "ملخص الصباح (7:30 ص · العدّاد والطقس والذكر)" else "Morning Brief (7:30 AM · Days, Weather & Dhikr)",
        checked = prayerConfig.morningBriefEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            onPrayerConfigChange(prayerConfig.copy(morningBriefEnabled = it))
        }
    )
    ToggleRow(
        title = if (isArabic) "ملخص المساء (عند المغرب · أذكار المساء)" else "Evening Brief (At Maghrib · Evening Adhkar)",
        checked = prayerConfig.eveningBriefEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            onPrayerConfigChange(prayerConfig.copy(eveningBriefEnabled = it))
        }
    )
    ToggleRow(
        title = if (isArabic) "تذكير صيام السنّة (الإثنين والخميس والأيام البيض)" else "Sunnah Fasting Reminder (Mon/Thu & White Days)",
        checked = prayerConfig.fastingRemindersEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            onPrayerConfigChange(prayerConfig.copy(fastingRemindersEnabled = it))
        }
    )
    ToggleRow(
        title = if (isArabic) "إشعار صامت مستمر للصلاة القادمة (شاشة القفل)" else "Silent Ongoing Next-Prayer Glance (Lock Screen)",
        checked = prayerConfig.livePrayerNotificationEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            onPrayerConfigChange(prayerConfig.copy(livePrayerNotificationEnabled = it))
        }
    )
    val streakStatsRepo = remember { app.miad.countdown.data.StreakStatsRepository.getInstance(context) }
    var streakSaverEnabled by remember { mutableStateOf(streakStatsRepo.isStreakSaverEnabled()) }
    ToggleRow(
        title = if (isArabic) "تذكير حماية السلسلة (١٠:٣٠ م · فقط إذا لم تنجز اليوم)" else "Streak-Saver Nudge (10:30 PM · Only if unlogged)",
        checked = streakSaverEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            streakSaverEnabled = it
            streakStatsRepo.setStreakSaverEnabled(it)
            CompanionAlertScheduler.rescheduleAll(context)
        }
    )

    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "تنبيهات القرآن والحديث والآية اليومية" else "Quran, Hadith & Daily Ayah Alerts")
    val qRepo = remember { app.miad.countdown.data.QuranRepository.getInstance(context) }
    var qCfg by remember { mutableStateOf(qRepo.readConfig()) }
    ToggleRow(
        title = if (isArabic) "تذكير ورد القرآن اليومي (تلقائي حسب وقت قراءتك)" else "Daily Quran Wird Reminder (Adaptive time)",
        checked = qCfg.dailyWirdReminderEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            qCfg = qCfg.copy(dailyWirdReminderEnabled = it)
            qRepo.saveConfig(qCfg)
            CompanionAlertScheduler.rescheduleAll(context)
        }
    )
    ToggleRow(
        title = if (isArabic) "تذكير سورة الكهف يوم الجمعة (١٠:٠٠ ص)" else "Friday Surah Al-Kahf Reminder (10:00 AM)",
        checked = qCfg.fridayKahfReminderEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            qCfg = qCfg.copy(fridayKahfReminderEnabled = it)
            qRepo.saveConfig(qCfg)
            CompanionAlertScheduler.rescheduleAll(context)
        }
    )
    val hRepo = remember { app.miad.countdown.data.HadithRepository.getInstance(context) }
    var hadithNotifOn by remember { mutableStateOf(hRepo.isDailyNotificationEnabled()) }
    ToggleRow(
        title = if (isArabic) "إشعار حديث اليوم (١:٠٠ ظهراً)" else "Daily Hadith Alert (1:00 PM)",
        checked = hadithNotifOn,
        onCheckedChange = {
            if (it) ensurePermission()
            hadithNotifOn = it
            hRepo.setDailyNotificationEnabled(it)
            CompanionAlertScheduler.rescheduleAll(context)
        }
    )
    val ayahRepo = remember { app.miad.countdown.data.QuranAyahRepository.getInstance(context) }
    var ayahFreq by remember { mutableIntStateOf(ayahRepo.readDailyNotificationCount()) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (isArabic) "تكرار إشعار آية اليوم" else "Daily Ayah Frequency",
            style = MaterialTheme.typography.labelMedium,
            color = StudioInk.copy(alpha = 0.80f)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 1, 2, 3, 5).forEach { freq ->
                val selected = ayahFreq == freq
                val label = if (freq == 0) (if (isArabic) "إيقاف" else "Off")
                else CountdownCalculator.applyNumeralStyle("${freq}×", config.numeralStyle)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Color(0xFFE8C680).copy(alpha = 0.22f) else StudioSurface)
                        .border(1.dp, if (selected) Color(0xFFE8C680) else StudioBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (freq > 0) ensurePermission()
                            ayahFreq = freq
                            ayahRepo.saveDailyNotificationCount(freq)
                            CompanionAlertScheduler.rescheduleAll(context)
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) StudioInk else StudioInk.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }

    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "الأذان وتنبيهات مواقيت الصلاة" else "Adhan & Prayer Reminders")
    ToggleRow(
        title = if (isArabic) "تفعيل الأذان وتنبيه وقت الصلاة" else "Enable Adhan & Prayer Alerts",
        checked = prayerConfig.remindersEnabled,
        onCheckedChange = {
            if (it) ensurePermission()
            onPrayerConfigChange(prayerConfig.copy(remindersEnabled = it))
        }
    )
    if (prayerConfig.remindersEnabled) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                PrayerName.FAJR to prayerConfig.remindFajr,
                PrayerName.DHUHR to prayerConfig.remindDhuhr,
                PrayerName.ASR to prayerConfig.remindAsr,
                PrayerName.MAGHRIB to prayerConfig.remindMaghrib,
                PrayerName.ISHA to prayerConfig.remindIsha
            ).forEach { (prayer, enabled) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(if (enabled) Color(0xFF27272E) else StudioSurface)
                        .border(
                            width = if (enabled) 1.2.dp else 1.dp,
                            color = if (enabled) StudioInk else StudioBorder,
                            shape = RoundedCornerShape(100.dp)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val updated = when (prayer) {
                                PrayerName.FAJR -> prayerConfig.copy(remindFajr = !enabled)
                                PrayerName.DHUHR -> prayerConfig.copy(remindDhuhr = !enabled)
                                PrayerName.ASR -> prayerConfig.copy(remindAsr = !enabled)
                                PrayerName.MAGHRIB -> prayerConfig.copy(remindMaghrib = !enabled)
                                PrayerName.ISHA -> prayerConfig.copy(remindIsha = !enabled)
                                PrayerName.SUNRISE -> prayerConfig
                            }
                            onPrayerConfigChange(updated)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (isArabic) prayer.labelAr else prayer.labelEn,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (enabled) StudioInk else StudioMuted
                    )
                }
            }
        }

        // Bundled Offline Adhan Sound Selector + Test/Stop button
        var testingAdhan by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isArabic) "صوت الأذان (يحترم وضع الصامت)" else "Adhan Sound (Respects Silent Mode)",
                style = MaterialTheme.typography.labelMedium,
                color = StudioMuted
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (testingAdhan) Color(0x33EF4444) else Color(0x28E8C680))
                    .border(
                        1.dp,
                        if (testingAdhan) Color(0x88EF4444) else Color(0x66E8C680),
                        RoundedCornerShape(100.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (testingAdhan || app.miad.countdown.widget.AdhanPlayer.isPlaying()) {
                            app.miad.countdown.widget.AdhanPlayer.stop()
                            testingAdhan = false
                        } else {
                            app.miad.countdown.widget.AdhanPlayer.play(context, prayerConfig.adhanSound, forceTest = true)
                            testingAdhan = prayerConfig.adhanSound != app.miad.countdown.data.AdhanSound.SILENT
                        }
                    }
                    .padding(horizontal = 11.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (testingAdhan) {
                        if (isArabic) "إيقاف ⏹" else "Stop ⏹"
                    } else {
                        if (isArabic) "تجربة الصوت ▶" else "Test ▶"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (testingAdhan) Color(0xFFFCA5A5) else Color(0xFFE8C680)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            app.miad.countdown.data.AdhanSound.entries.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { sound ->
                        PillOption(
                            label = if (isArabic) sound.labelAr else sound.labelEn,
                            selected = prayerConfig.adhanSound == sound,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrayerConfigChange(prayerConfig.copy(adhanSound = sound))
                            }
                        )
                    }
                }
            }
        }

        // Pre-Prayer Reminder selector (0 / 5 / 10 / 15 min)
        Text(
            text = if (isArabic) "تذكير قبل الصلاة" else "Pre-Prayer Reminder",
            style = MaterialTheme.typography.labelMedium,
            color = StudioMuted
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 5, 10, 15).forEach { mins ->
                val label = when (mins) {
                    0 -> if (isArabic) "إيقاف" else "Off"
                    else -> if (isArabic) "$mins د" else "${mins}m"
                }
                PillOption(
                    label = label,
                    selected = prayerConfig.prePrayerMinutes == mins,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrayerConfigChange(prayerConfig.copy(prePrayerMinutes = mins))
                    }
                )
            }
        }
    }

    val targetDateLabel = CountdownCalculator.formatDate(config.targetEpochMillis, config.language, config.numeralStyle)
    HorizontalDivider(color = StudioBorder)
    SectionLabel(if (isArabic) "تنبيهات الموعد ($targetDateLabel)" else "Countdown Milestones ($targetDateLabel)")
    var customDayInput by remember { mutableStateOf("") }
    val presetDays = listOf(60, 30, 14, 7, 3, 1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presetDays.forEach { d ->
            val enabled = when (d) {
                7 -> config.alertWeekBefore
                1 -> config.alertDayBefore
                else -> config.customMilestoneDays.contains(d)
            }
            val dStr = CountdownCalculator.applyNumeralStyle(d.toString(), config.numeralStyle)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (enabled) Color(0xFF27272E) else StudioSurface)
                    .border(
                        width = if (enabled) 1.2.dp else 1.dp,
                        color = if (enabled) StudioInk else StudioBorder,
                        shape = RoundedCornerShape(100.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!enabled) ensurePermission()
                        when (d) {
                            7 -> onChange(config.copy(alertWeekBefore = !enabled))
                            1 -> onChange(config.copy(alertDayBefore = !enabled))
                            else -> {
                                val next = config.customMilestoneDays.toMutableSet()
                                if (enabled) next.remove(d) else next.add(d)
                                onChange(config.copy(customMilestoneDays = next))
                            }
                        }
                    }
                    .padding(horizontal = 13.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isArabic) "قبل $dStr يوم" else "${dStr}d before",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium),
                    color = if (enabled) StudioInk else StudioMuted
                )
            }
        }
    }

    // Extra user-added custom days (outside presets)
    val extraCustomDays = config.customMilestoneDays.filter { it !in presetDays }.sortedDescending()
    if (extraCustomDays.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            extraCustomDays.forEach { d ->
                val dStr = CountdownCalculator.applyNumeralStyle(d.toString(), config.numeralStyle)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(Color(0x28E8C680))
                        .border(1.dp, Color(0x66E8C680), RoundedCornerShape(100.dp))
                        .clickable {
                            val next = config.customMilestoneDays.toMutableSet().apply { remove(d) }
                            onChange(config.copy(customMilestoneDays = next))
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isArabic) "قبل $dStr يوم ✕" else "${dStr}d ✕",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFE8C680)
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = customDayInput,
            onValueChange = { raw -> customDayInput = raw.filter { it.isDigit() }.take(3) },
            placeholder = {
                Text(
                    text = if (isArabic) "رقم أيام مخصص (مثلاً 45)" else "Custom days (e.g. 45)",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioMuted
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = StudioInk,
                unfocusedBorderColor = StudioBorder,
                focusedTextColor = StudioInk,
                unfocusedTextColor = StudioInk,
                cursorColor = StudioInk
            ),
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(StudioInk)
                .clickable {
                    val d = customDayInput.toIntOrNull()
                    if (d != null && d in 1..365) {
                        ensurePermission()
                        when (d) {
                            7 -> onChange(config.copy(alertWeekBefore = true))
                            1 -> onChange(config.copy(alertDayBefore = true))
                            else -> onChange(config.copy(customMilestoneDays = config.customMilestoneDays + d))
                        }
                        customDayInput = ""
                    }
                }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isArabic) "+ إضافة" else "+ Add",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = StudioBg
            )
        }
    }

    ToggleRow(
        title = if (isArabic) "عند وصول الموعد ($targetDateLabel)" else "On arrival ($targetDateLabel)",
        checked = config.alertOnArrival,
        onCheckedChange = {
            if (it) ensurePermission()
            onChange(config.copy(alertOnArrival = it))
        }
    )
}

@Composable
private fun ThemeGrid(
    selectedTheme: WidgetTheme,
    isArabic: Boolean,
    onSelect: (WidgetTheme) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val rows = WidgetTheme.entries.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { theme ->
                    val selected = selectedTheme == theme
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0xFF1C1C22) else StudioSurface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) StudioInk else StudioBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(theme)
                            }
                            .padding(8.dp)
                    ) {
                        val thumbRes = ThemeArtworkRenderer.paintingResFor(theme, isDay = false)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Brush.verticalGradient(listOf(Color(theme.bgTop), Color(theme.bgBottom))))
                                .border(1.dp, Color(theme.borderTop), RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumbRes != null) {
                                Image(
                                    painter = painterResource(id = thumbRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(Color(theme.defaultAccent))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isArabic) theme.labelAr else theme.labelEn,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = if (selected) StudioInk else StudioMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AccentSwatchRow(
    selectedArgb: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MiadConfig.ACCENT_PRESETS.forEach { argb ->
            val selected = selectedArgb == argb
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) Color(0xFF9E9EA8) else StudioBorder,
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    val dark = argb == android.graphics.Color.parseColor("#18181B")
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (dark) Color.White else Color(0xFF09090B),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWidgetBitmapPreview(
    config: MiadConfig,
    snapshot: app.miad.countdown.data.CountdownSnapshot,
    weather: WeatherSnapshot?,
    sizeMode: WidgetSizeMode,
    dhikrRefreshKey: Int = 0,
    persConfig: app.miad.countdown.data.PersonalizationConfig = app.miad.countdown.data.PersonalizationConfig()
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val (widthDp: Dp, heightDp: Dp) = when (sizeMode) {
        WidgetSizeMode.MEDIUM_4X2 -> 312.dp to 154.dp
        WidgetSizeMode.COMPACT_2X2 -> 168.dp to 168.dp
        WidgetSizeMode.WIDE_4X1 -> 312.dp to 70.dp
    }
    val bitmap = remember(config, snapshot, weather, sizeMode, density, dhikrRefreshKey, persConfig) {
        WidgetBitmapRenderer.render(
            context = context,
            config = config,
            snapshot = snapshot,
            widthPx = (widthDp.value * density).toInt(),
            heightPx = (heightDp.value * density).toInt(),
            sizeMode = sizeMode,
            density = density,
            weather = weather
        )
    }

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
    )
}

@Composable
private fun LiveWeatherWidgetBitmapPreview(
    countdownConfig: MiadConfig,
    weatherConfig: WeatherWidgetConfig,
    report: FullWeatherReport?,
    sizeMode: WeatherWidgetSizeMode,
    persConfig: app.miad.countdown.data.PersonalizationConfig = app.miad.countdown.data.PersonalizationConfig()
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val (widthDp: Dp, heightDp: Dp) = when (sizeMode) {
        WeatherWidgetSizeMode.MEDIUM_4X2 -> 312.dp to 154.dp
        WeatherWidgetSizeMode.LARGE_4X3 -> 304.dp to 224.dp
        WeatherWidgetSizeMode.COMPACT_2X2 -> 168.dp to 168.dp
        WeatherWidgetSizeMode.WIDE_4X1 -> 312.dp to 98.dp
    }
    val bitmap = remember(countdownConfig, weatherConfig, report, sizeMode, density, persConfig) {
        WeatherWidgetRenderer.render(
            context = context,
            countdownConfig = countdownConfig,
            weatherConfig = weatherConfig,
            report = report,
            widthPx = (widthDp.value * density).toInt(),
            heightPx = (heightDp.value * density).toInt(),
            sizeMode = sizeMode,
            density = density
        )
    }

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
    )
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SectionLabel(label)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = StudioMuted)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = StudioInk,
                activeTrackColor = StudioInk,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelMedium, color = StudioMuted)
}

@Composable
private fun DateActionRow(label: String, value: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = StudioMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = StudioInk)
        }
        Icon(icon, contentDescription = null, tint = StudioMuted, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun PillOption(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF232329) else StudioSurface)
            .border(1.dp, if (selected) StudioInk else StudioBorder, RoundedCornerShape(12.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 9.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) StudioInk else StudioMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = StudioInk, modifier = Modifier.weight(1f))
        MiadGoldSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun studioTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = StudioInk,
    unfocusedBorderColor = StudioBorder,
    focusedLabelColor = StudioInk,
    unfocusedLabelColor = StudioMuted,
    focusedTextColor = StudioInk,
    unfocusedTextColor = StudioInk,
    cursorColor = StudioInk
)

private fun showDateTimePicker(context: Context, initialMillis: Long, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val picked = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    onPicked(picked)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true
            ).show()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun showDateOnlyPicker(context: Context, initialMillis: Long, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val picked = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            onPicked(picked)
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun requestPinWidget(context: Context, isArabic: Boolean) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, MiadWidgetProvider::class.java)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(
            context,
            if (isArabic) "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← عدّاد ميعاد"
            else "Long-press your Home screen and choose Widgets → Miad",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun requestPinWeatherWidget(context: Context, isArabic: Boolean) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, MiadWeatherWidgetProvider::class.java)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(
            context,
            if (isArabic) "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← طقس ميعاد"
            else "Long-press your Home screen and choose Widgets → Miad Weather",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun requestPinAdhkarWidget(context: Context, isArabic: Boolean) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, MiadAdhkarWidgetProvider::class.java)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(
            context,
            if (isArabic) "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← أذكار ومسبحة ميعاد"
            else "Long-press your Home screen and choose Widgets → Miad Adhkar",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun requestPinGlanceWidget(context: Context, isArabic: Boolean) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, MiadTodayGlanceWidgetProvider::class.java)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(
            context,
            if (isArabic) "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← ميعاد · نظرة اليوم"
            else "Long-press your Home screen and choose Widgets → Miad Today Glance",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun requestPinQuranWidget(context: Context, isArabic: Boolean) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, app.miad.countdown.widget.MiadQuranWirdWidgetProvider::class.java)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(
            context,
            if (isArabic) "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← ورد القرآن اليومي"
            else "Long-press your Home screen and choose Widgets → Daily Quran Wird",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun requestPinHadithWidget(context: Context, isArabic: Boolean) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, app.miad.countdown.widget.MiadHadithWidgetProvider::class.java)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(
            context,
            if (isArabic) "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← حديث اليوم · السنّة"
            else "Long-press your Home screen and choose Widgets → Daily Hadith",
            Toast.LENGTH_LONG
        ).show()
    }
}

@Composable
private fun LiveHadithWidgetBitmapPreview(
    config: MiadConfig,
    persConfig: app.miad.countdown.data.PersonalizationConfig = app.miad.countdown.data.PersonalizationConfig()
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val widthDp = 312.dp
    val heightDp = 154.dp
    val bitmap = remember(config, density, persConfig) {
        app.miad.countdown.widget.HadithWidgetRenderer.render(
            context = context,
            config = config,
            widthPx = (widthDp.value * density).toInt(),
            heightPx = (heightDp.value * density).toInt(),
            density = density
        )
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
    )
}

@Composable
private fun LiveQuranWirdBitmapPreview(
    config: MiadConfig,
    persConfig: app.miad.countdown.data.PersonalizationConfig = app.miad.countdown.data.PersonalizationConfig()
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val widthDp = 312.dp
    val heightDp = 154.dp
    val bitmap = remember(config, density, persConfig) {
        app.miad.countdown.widget.QuranWirdWidgetRenderer.render(
            context = context,
            config = config,
            widthPx = (widthDp.value * density).toInt(),
            heightPx = (heightDp.value * density).toInt(),
            density = density
        )
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
    )
}

@Composable
private fun LiveAdhkarWidgetBitmapPreview(
    config: MiadConfig,
    dhikrRefreshKey: Int,
    persConfig: app.miad.countdown.data.PersonalizationConfig = app.miad.countdown.data.PersonalizationConfig()
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val widthDp = 312.dp
    val heightDp = 154.dp
    val bitmap = remember(config, density, dhikrRefreshKey, persConfig) {
        AdhkarWidgetRenderer.render(
            context = context,
            config = config,
            widthPx = (widthDp.value * density).toInt(),
            heightPx = (heightDp.value * density).toInt(),
            density = density
        )
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
    )
}

@Composable
private fun LiveTodayGlanceBitmapPreview(
    config: MiadConfig,
    report: FullWeatherReport?,
    prayerConfig: PrayerConfig,
    dhikrRefreshKey: Int,
    persConfig: app.miad.countdown.data.PersonalizationConfig = app.miad.countdown.data.PersonalizationConfig()
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val widthDp = 312.dp
    val heightDp = 154.dp
    val bitmap = remember(config, report, prayerConfig, density, dhikrRefreshKey, persConfig) {
        TodayGlanceWidgetRenderer.render(
            context = context,
            config = config,
            report = report,
            widthPx = (widthDp.value * density).toInt(),
            heightPx = (heightDp.value * density).toInt(),
            density = density,
            prayerConfigOverride = prayerConfig
        )
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
    )
}

