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
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.miad.countdown.data.AppLanguage
import app.miad.countdown.data.CitySearchResult
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.NumeralStyle
import app.miad.countdown.data.ProgressStyle
import app.miad.countdown.data.SurfaceFinish
import app.miad.countdown.data.TempUnit
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.data.WidgetLayoutStyle
import app.miad.countdown.data.WidgetTheme
import app.miad.countdown.ui.theme.MiadTheme
import app.miad.countdown.widget.MiadAlarmScheduler
import app.miad.countdown.widget.MiadWidgetProvider
import app.miad.countdown.widget.WidgetBitmapRenderer
import app.miad.countdown.widget.WidgetSizeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class StudioTab(
    val icon: ImageVector,
    val labelAr: String,
    val labelEn: String
) {
    THEMES(Icons.Rounded.AutoAwesome, "الثيمات", "Themes"),
    LAYOUT(Icons.Rounded.GridView, "التصميم", "Layout"),
    WEATHER(Icons.Rounded.Cloud, "الطقس", "Weather"),
    DATE(Icons.Rounded.CalendarMonth, "التاريخ", "Date"),
    TEXT(Icons.Rounded.TextFields, "النص", "Text"),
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
fun MiadApp() {
    val context = LocalContext.current
    val prefs = remember { MiadPreferences.getInstance(context) }
    var config by remember { mutableStateOf(prefs.readConfig()) }
    var showStudio by remember { mutableStateOf(false) }

    val layoutDirection = if (config.isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MiadTheme {
            AnimatedContent(
                targetState = showStudio,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "root_view"
            ) { inStudio ->
                if (inStudio) {
                    StudioScreen(
                        config = config,
                        onConfigChange = { config = it },
                        onSaveNow = { updated ->
                            prefs.saveConfig(updated)
                            MiadWidgetProvider.updateAllWidgets(context)
                            MiadAlarmScheduler.scheduleMilestones(context, updated)
                        },
                        onResetDefaults = {
                            config = prefs.resetToDefaults()
                            MiadWidgetProvider.updateAllWidgets(context)
                            MiadAlarmScheduler.scheduleMilestones(context, config)
                        },
                        onOpenFocus = { showStudio = false }
                    )
                } else {
                    FocusScreen(
                        config = config,
                        onOpenStudio = { showStudio = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioScreen(
    config: MiadConfig,
    onConfigChange: (MiadConfig) -> Unit,
    onSaveNow: (MiadConfig) -> Unit,
    onResetDefaults: () -> Unit,
    onOpenFocus: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    var weather by remember { mutableStateOf(weatherRepo.readCachedWeather()) }
    var previewSize by remember { mutableStateOf(WidgetSizeMode.MEDIUM_4X2) }
    var activeTab by remember { mutableStateOf(StudioTab.THEMES) }
    var backdrop by remember { mutableStateOf(WallpaperBackdrop.NIGHT) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var savedPulse by remember { mutableStateOf(true) }

    LaunchedEffect(config.showWeather) {
        if (config.showWeather) {
            weather = weatherRepo.fetchWeatherIfNeeded()
        }
    }

    // Live auto-save (debounced) pushing directly to the Home Screen widget
    LaunchedEffect(config) {
        savedPulse = false
        delay(240L)
        onSaveNow(config)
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
    val snapshot = remember(config, nowMillis) { CountdownCalculator.compute(config, nowMillis) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Single-line Studio Header with Saved Indicator & Focus button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isArabic) "ميعاد" else "Miad",
                    style = MaterialTheme.typography.headlineSmall,
                    color = StudioInk,
                    maxLines = 1
                )
                Text(
                    text = if (savedPulse) {
                        if (isArabic) "تم الحفظ ✓" else "Saved ✓"
                    } else {
                        if (isArabic) "جاري الحفظ..." else "Saving..."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (savedPulse) Color(0xFF6EE7B7) else StudioMuted,
                    maxLines = 1
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(100.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenFocus()
                        }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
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
                        text = if (isArabic) "معاينة" else "Focus",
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
                            requestPinWidget(context, isArabic)
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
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
                        text = if (isArabic) "أضف" else "Add",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = StudioBg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 2. Sticky Live Preview Stage with Wallpaper Backdrop Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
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

                LiveWidgetBitmapPreview(
                    config = config,
                    snapshot = snapshot,
                    weather = weather,
                    sizeMode = previewSize
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Size & Backdrop compact switchers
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
                                .padding(horizontal = 13.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) StudioInk else StudioMuted
                            )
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
                                .padding(horizontal = 10.dp, vertical = 5.dp)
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

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = StudioBorder)

        // 3. Active Studio Tab Content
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
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (tab) {
                        StudioTab.THEMES -> ThemesPanel(config, isArabic, onConfigChange)
                        StudioTab.LAYOUT -> LayoutPanel(config, isArabic, onConfigChange)
                        StudioTab.WEATHER -> WeatherPanel(
                            context = context,
                            config = config,
                            weatherRepo = weatherRepo,
                            weather = weather,
                            isArabic = isArabic,
                            onWeatherUpdated = { fresh ->
                                weather = fresh
                                MiadWidgetProvider.updateAllWidgets(context)
                            },
                            onChange = onConfigChange
                        )
                        StudioTab.DATE -> DatePanel(context, config, isArabic, onConfigChange)
                        StudioTab.TEXT -> TextPanel(config, isArabic, onConfigChange, onResetDefaults)
                        StudioTab.ALERTS -> AlertsPanel(
                            context = context,
                            config = config,
                            isArabic = isArabic,
                            onRequestPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            onChange = onConfigChange
                        )
                    }
                }
            }
        }

        // 4. Compact 5-Tab Navigation Bar
        HorizontalDivider(color = StudioBorder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioBg)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StudioTab.entries.forEach { tab ->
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
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (isArabic) tab.labelAr else tab.labelEn,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.5.sp,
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
    onChange: (MiadConfig) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    SectionLabel(if (isArabic) "عوالم الثيمات الحية (12 ثيم)" else "Living Thematic Worlds (12)")

    // Clean 3-column grid using Rows
    val rows = WidgetTheme.entries.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { theme ->
                    val selected = config.theme == theme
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
                                onChange(config.copy(theme = theme, customAccentArgb = null))
                            }
                            .padding(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(theme.bgTop), Color(theme.bgBottom))
                                    )
                                )
                                .border(1.dp, Color(theme.borderTop), RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.defaultAccent))
                            )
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

    ToggleRow(
        title = if (isArabic) "تفاعل حي مع ضوء النهار والليل" else "Live Daylight & Night Mood",
        checked = config.daylightAdaptive,
        onCheckedChange = { onChange(config.copy(daylightAdaptive = it)) }
    )

    SectionLabel(if (isArabic) "لون التمييز" else "Accent Color")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MiadConfig.ACCENT_PRESETS.forEach { argb ->
            val selected = config.customAccentArgb == argb ||
                (config.customAccentArgb == null && config.theme.defaultAccent == argb)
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
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChange(config.copy(customAccentArgb = argb))
                    },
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
private fun LayoutPanel(
    config: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit
) {
    SectionLabel(if (isArabic) "تخطيط الويدجت (4×2)" else "Widget Layout (4×2)")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
        valueText = "${config.cornerRadiusDp.toInt()}dp",
        value = config.cornerRadiusDp,
        range = 10f..42f,
        onValueChange = { onChange(config.copy(cornerRadiusDp = it)) }
    )

    SliderRow(
        label = if (isArabic) "الشفافية" else "Opacity",
        valueText = "${(config.glassOpacity * 100).toInt()}%",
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
}

@Composable
private fun TextPanel(
    config: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit,
    onResetDefaults: () -> Unit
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
        value = config.customQuote,
        onValueChange = { onChange(config.copy(customQuote = it)) },
        label = { Text(if (isArabic) "جملة يومية مخصصة (اختياري)" else "Custom Daily Line (Optional)") },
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
    ToggleRow(
        title = if (isArabic) "إظهار الجملة اليومية في الويدجت" else "Show Daily Line on Widget",
        checked = config.showDailyQuote,
        onCheckedChange = { onChange(config.copy(showDailyQuote = it)) }
    )
    SectionLabel(if (isArabic) "اللغة" else "Language")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillOption(
            label = "العربية",
            selected = config.language == AppLanguage.ARABIC,
            modifier = Modifier.weight(1f),
            onClick = {
                val newTitle = if (config.title == MiadConfig.DEFAULT_TITLE_EN) MiadConfig.DEFAULT_TITLE_AR else config.title
                val newMsg = if (config.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_EN) MiadConfig.DEFAULT_CELEBRATION_AR else config.celebrationMessage
                onChange(config.copy(language = AppLanguage.ARABIC, title = newTitle, celebrationMessage = newMsg))
            }
        )
        PillOption(
            label = "English",
            selected = config.language == AppLanguage.ENGLISH,
            modifier = Modifier.weight(1f),
            onClick = {
                val newTitle = if (config.title == MiadConfig.DEFAULT_TITLE_AR) MiadConfig.DEFAULT_TITLE_EN else config.title
                val newMsg = if (config.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_AR) MiadConfig.DEFAULT_CELEBRATION_EN else config.celebrationMessage
                onChange(config.copy(language = AppLanguage.ENGLISH, title = newTitle, celebrationMessage = newMsg))
            }
        )
    }
    SectionLabel(if (isArabic) "شكل الأرقام" else "Numerals")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillOption(
            label = if (isArabic) "123" else "Western 123",
            selected = config.numeralStyle == NumeralStyle.WESTERN,
            modifier = Modifier.weight(1f),
            onClick = { onChange(config.copy(numeralStyle = NumeralStyle.WESTERN)) }
        )
        PillOption(
            label = if (isArabic) "١٢٣" else "Arabic ١٢٣",
            selected = config.numeralStyle == NumeralStyle.ARABIC_INDIC,
            modifier = Modifier.weight(1f),
            onClick = { onChange(config.copy(numeralStyle = NumeralStyle.ARABIC_INDIC)) }
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onResetDefaults)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isArabic) "استعادة الإعدادات الافتراضية" else "Reset All to Defaults",
            style = MaterialTheme.typography.labelLarge,
            color = StudioMuted
        )
    }
}

@Composable
private fun AlertsPanel(
    context: Context,
    config: MiadConfig,
    isArabic: Boolean,
    onRequestPermission: () -> Unit,
    onChange: (MiadConfig) -> Unit
) {
    val ensurePermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) onRequestPermission()
        }
    }
    ToggleRow(
        title = if (isArabic) "قبل الموعد بـ 7 أيام" else "7 days before",
        checked = config.alertWeekBefore,
        onCheckedChange = {
            if (it) ensurePermission()
            onChange(config.copy(alertWeekBefore = it))
        }
    )
    HorizontalDivider(color = StudioBorder)
    ToggleRow(
        title = if (isArabic) "قبل الموعد بيوم واحد" else "1 day before",
        checked = config.alertDayBefore,
        onCheckedChange = {
            if (it) ensurePermission()
            onChange(config.copy(alertDayBefore = it))
        }
    )
    HorizontalDivider(color = StudioBorder)
    ToggleRow(
        title = if (isArabic) "عند وصول 1 فبراير" else "On arrival (Feb 1)",
        checked = config.alertOnArrival,
        onCheckedChange = {
            if (it) ensurePermission()
            onChange(config.copy(alertOnArrival = it))
        }
    )
}

@Composable
private fun WeatherPanel(
    context: Context,
    config: MiadConfig,
    weatherRepo: WeatherRepository,
    weather: WeatherSnapshot?,
    isArabic: Boolean,
    onWeatherUpdated: (WeatherSnapshot?) -> Unit,
    onChange: (MiadConfig) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            weatherRepo.setUseGps(true)
            loading = true
            scope.launch {
                val fresh = weatherRepo.fetchWeatherIfNeeded(force = true)
                onWeatherUpdated(fresh)
                loading = false
            }
        } else {
            Toast.makeText(
                context,
                if (isArabic) "يمكنك البحث عن مدينتك يدوياً بالأسفل" else "You can search your city manually below",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    ToggleRow(
        title = if (isArabic) "إظهار الطقس وتأثيرات السماء" else "Show Weather & Sky Effects",
        checked = config.showWeather,
        onCheckedChange = { onChange(config.copy(showWeather = it)) }
    )

    // Current weather summary card
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val city = weather?.cityName?.ifBlank { if (isArabic) "القاهرة" else "Cairo" }
                ?: if (isArabic) "غير محدد" else "Not loaded"
            Text(
                text = city,
                style = MaterialTheme.typography.titleMedium,
                color = StudioInk
            )
            Text(
                text = if (loading) {
                    if (isArabic) "جاري التحديث..." else "Refreshing..."
                } else if (weather != null) {
                    "${weather.compactBadge(config.tempUnit, config.numeralStyle)} · ${weather.conditionLabel(isArabic)}"
                } else {
                    if (isArabic) "اضغط تحديث أو اختر مدينة" else "Tap refresh or pick a city"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = StudioMuted
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFF1E1E24))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    loading = true
                    scope.launch {
                        val fresh = weatherRepo.fetchWeatherIfNeeded(force = true)
                        onWeatherUpdated(fresh)
                        loading = false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Weather", tint = StudioInk, modifier = Modifier.size(18.dp))
        }
    }

    SectionLabel(if (isArabic) "وحدة الحرارة" else "Temperature Unit")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillOption(
            label = "°C",
            selected = config.tempUnit == TempUnit.CELSIUS,
            modifier = Modifier.weight(1f),
            onClick = { onChange(config.copy(tempUnit = TempUnit.CELSIUS)) }
        )
        PillOption(
            label = "°F",
            selected = config.tempUnit == TempUnit.FAHRENHEIT,
            modifier = Modifier.weight(1f),
            onClick = { onChange(config.copy(tempUnit = TempUnit.FAHRENHEIT)) }
        )
    }

    // GPS Auto-detect button
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (WeatherRepository.hasLocationPermission(context)) {
                    weatherRepo.setUseGps(true)
                    loading = true
                    scope.launch {
                        val fresh = weatherRepo.fetchWeatherIfNeeded(force = true)
                        onWeatherUpdated(fresh)
                        loading = false
                    }
                } else {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = StudioInk, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isArabic) "تحديد الموقع تلقائياً (GPS)" else "Use Current Location (GPS)",
            style = MaterialTheme.typography.labelLarge,
            color = StudioInk
        )
    }

    // Manual City Search
    SectionLabel(if (isArabic) "أو ابحث عن مدينتك يدوياً" else "Or search a city manually")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(if (isArabic) "مثال: الحسينية، القاهرة" else "e.g. Cairo, London") },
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
            searchResults.forEach { city ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            weatherRepo.saveManualCity(city)
                            searchResults = emptyList()
                            searchQuery = ""
                            loading = true
                            scope.launch {
                                val fresh = weatherRepo.fetchWeatherIfNeeded(force = true)
                                onWeatherUpdated(fresh)
                                loading = false
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(city.name, style = MaterialTheme.typography.bodyLarge, color = StudioInk)
                        val sub = city.displaySubtitle()
                        if (sub.isNotBlank()) {
                            Text(sub, style = MaterialTheme.typography.labelMedium, color = StudioMuted)
                        }
                    }
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = StudioMuted, modifier = Modifier.size(16.dp))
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
    sizeMode: WidgetSizeMode
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val (widthDp: Dp, heightDp: Dp) = when (sizeMode) {
        WidgetSizeMode.MEDIUM_4X2 -> 312.dp to 154.dp
        WidgetSizeMode.COMPACT_2X2 -> 168.dp to 168.dp
        WidgetSizeMode.WIDE_4X1 -> 312.dp to 70.dp
    }
    val bitmap = remember(config, snapshot, weather, sizeMode, density) {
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
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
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
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = StudioMuted
    )
}

@Composable
private fun DateActionRow(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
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
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = StudioInk
            )
        }
        Icon(icon, contentDescription = null, tint = StudioMuted, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun PillOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF232329) else StudioSurface)
            .border(
                width = 1.dp,
                color = if (selected) StudioInk else StudioBorder,
                shape = RoundedCornerShape(12.dp)
            )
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
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = StudioInk,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioBg,
                checkedTrackColor = StudioInk,
                uncheckedThumbColor = StudioMuted,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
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
            if (isArabic) "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← ميعاد"
            else "Long-press your Home screen and choose Widgets → Miad",
            Toast.LENGTH_LONG
        ).show()
    }
}
