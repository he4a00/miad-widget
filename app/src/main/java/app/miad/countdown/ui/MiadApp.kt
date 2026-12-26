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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.miad.countdown.data.AppLanguage
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.NumeralStyle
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
    STYLE(Icons.Rounded.Palette, "المظهر", "Style"),
    DATE(Icons.Rounded.CalendarMonth, "التاريخ", "Date"),
    TEXT(Icons.Rounded.TextFields, "النص", "Text"),
    ALERTS(Icons.Rounded.NotificationsNone, "التنبيهات", "Alerts")
}

private val StudioBg = Color(0xFF09090B)
private val StudioSurface = Color(0xFF121215)
private val StudioBorder = Color(0x14FFFFFF)
private val StudioMuted = Color(0xFF9C9CA6)
private val StudioInk = Color(0xFFFAFAFA)

@Composable
fun MiadApp() {
    val context = LocalContext.current
    val prefs = remember { MiadPreferences.getInstance(context) }
    var draft by remember { mutableStateOf(prefs.readConfig()) }
    var previewSize by remember { mutableStateOf(WidgetSizeMode.MEDIUM_4X2) }
    var activeTab by remember { mutableStateOf(StudioTab.STYLE) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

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
                if (draft.isArabic) "تم رفض إذن الإشعارات" else "Notification permission denied",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val isArabic = draft.isArabic
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val snapshot = remember(draft, nowMillis) { CountdownCalculator.compute(draft, nowMillis) }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MiadTheme {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioBg)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // 1. Clean Single-Line Studio Header (zero overlap, zero wrapping)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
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
                            val secText = CountdownCalculator.formatDigits(
                                snapshot.seconds,
                                2,
                                draft.numeralStyle
                            )
                            Text(
                                text = "• $secText",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioMuted,
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(StudioSurface)
                                .border(1.dp, StudioBorder, RoundedCornerShape(100.dp))
                                .clickable { requestPinWidget(context, isArabic) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = StudioInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isArabic) "إضافة" else "Add",
                                style = MaterialTheme.typography.labelLarge,
                                color = StudioInk,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // 2. Sticky Live Preview Stage
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(214.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF101014))
                                .border(1.dp, StudioBorder, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            // Subtle architectural dot grid behind the preview widget
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 20.dp.toPx()
                                val dotColor = Color.White.copy(alpha = 0.045f)
                                var y = step
                                while (y < size.height) {
                                    var x = step
                                    while (x < size.width) {
                                        drawCircle(
                                            color = dotColor,
                                            radius = 1.dp.toPx(),
                                            center = Offset(x, y)
                                        )
                                        x += step
                                    }
                                    y += step
                                }
                            }

                            LiveWidgetBitmapPreview(
                                config = draft,
                                snapshot = snapshot,
                                sizeMode = previewSize
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Minimal Size Mode Segmented Bar
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(StudioSurface)
                                .border(1.dp, StudioBorder, RoundedCornerShape(100.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val items = listOf(
                                WidgetSizeMode.MEDIUM_4X2 to "4×2",
                                WidgetSizeMode.COMPACT_2X2 to "2×2",
                                WidgetSizeMode.WIDE_4X1 to "4×1"
                            )
                            items.forEach { (mode, label) ->
                                val selected = mode == previewSize
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(
                                            if (selected) Color(0xFF27272C) else Color.Transparent
                                        )
                                        .clickable { previewSize = mode }
                                        .padding(horizontal = 18.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) StudioInk else StudioMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = StudioBorder)

                    // 3. Focused Active Tab Panel (scrollable if needed on small screens)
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
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                when (tab) {
                                    StudioTab.STYLE -> StylePanel(
                                        draft = draft,
                                        isArabic = isArabic,
                                        onChange = { draft = it }
                                    )
                                    StudioTab.DATE -> DatePanel(
                                        context = context,
                                        draft = draft,
                                        isArabic = isArabic,
                                        onChange = { draft = it }
                                    )
                                    StudioTab.TEXT -> TextPanel(
                                        draft = draft,
                                        isArabic = isArabic,
                                        onChange = { draft = it }
                                    )
                                    StudioTab.ALERTS -> AlertsPanel(
                                        context = context,
                                        draft = draft,
                                        isArabic = isArabic,
                                        onRequestPermission = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermissionLauncher.launch(
                                                    Manifest.permission.POST_NOTIFICATIONS
                                                )
                                            }
                                        },
                                        onChange = { draft = it }
                                    )
                                }
                            }
                        }
                    }

                    // 4. Primary Save Action Button (crisp high contrast)
                    Button(
                        onClick = {
                            prefs.saveConfig(draft)
                            MiadWidgetProvider.updateAllWidgets(context)
                            MiadAlarmScheduler.scheduleMilestones(context, draft)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (isArabic) "تم الحفظ وتحديث الويدجت" else "Saved & updated widget"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioInk,
                            contentColor = StudioBg
                        )
                    ) {
                        Text(
                            text = if (isArabic) "حفظ وتطبيق" else "Save & Apply",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    // 5. Compact Studio Bottom Tab Bar
                    HorizontalDivider(color = StudioBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StudioBg)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTab = tab }
                                    .padding(vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (selected) StudioInk else Color(0xFF686873),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (isArabic) tab.labelAr else tab.labelEn,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 11.sp
                                    ),
                                    color = if (selected) StudioInk else Color(0xFF686873),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 128.dp)
                )
            }
        }
    }
}

@Composable
private fun StylePanel(
    draft: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit
) {
    SectionLabel(if (isArabic) "الثيم" else "Theme")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        WidgetTheme.entries.forEach { theme ->
            val selected = draft.theme == theme
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(82.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Color(0xFF1C1C21) else StudioSurface)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) StudioInk else StudioBorder,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        onChange(draft.copy(theme = theme, customAccentArgb = null))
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
                                colors = listOf(Color(theme.bgTop), Color(theme.bgBottom))
                            )
                        )
                        .border(1.dp, Color(theme.borderTop), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "36",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(theme.primaryText)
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
    }

    SectionLabel(if (isArabic) "اللون المميّز" else "Accent Color")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiadConfig.ACCENT_PRESETS.forEach { argb ->
            val selected = draft.effectiveAccent == argb
            val swatchColor = Color(argb)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) Color(0xFF8A8A96) else StudioBorder,
                        shape = CircleShape
                    )
                    .clickable { onChange(draft.copy(customAccentArgb = argb)) },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    val isDarkSwatch = argb == android.graphics.Color.parseColor("#18181B")
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (isDarkSwatch) Color.White else Color(0xFF09090B),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    val pctOpacity = (draft.glassOpacity * 100).toInt()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionLabel(if (isArabic) "الشفافية" else "Opacity")
        Text(
            text = CountdownCalculator.applyNumeralStyle("$pctOpacity%", draft.numeralStyle),
            style = MaterialTheme.typography.labelMedium,
            color = StudioMuted
        )
    }
    Slider(
        value = draft.glassOpacity,
        onValueChange = { onChange(draft.copy(glassOpacity = it)) },
        valueRange = 0.45f..1.0f,
        colors = SliderDefaults.colors(
            thumbColor = StudioInk,
            activeTrackColor = StudioInk,
            inactiveTrackColor = Color.White.copy(alpha = 0.14f)
        )
    )

    ToggleRow(
        title = if (isArabic) "إظهار شريط الخط الزمني" else "Show Timeline Progress",
        checked = draft.showProgressBar,
        onCheckedChange = { onChange(draft.copy(showProgressBar = it)) }
    )
}

@Composable
private fun DatePanel(
    context: Context,
    draft: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit
) {
    DateActionRow(
        label = if (isArabic) "الموعد المستهدف" else "Target Date & Time",
        value = CountdownCalculator.formatDateTime(
            draft.targetEpochMillis,
            draft.language,
            draft.numeralStyle
        ),
        icon = Icons.Rounded.Schedule,
        onClick = {
            showDateTimePicker(context, draft.targetEpochMillis) { picked ->
                onChange(draft.copy(targetEpochMillis = picked))
            }
        }
    )
    DateActionRow(
        label = if (isArabic) "بداية حساب التقدم" else "Progress Start Date",
        value = CountdownCalculator.formatDate(
            draft.startEpochMillis,
            draft.language,
            draft.numeralStyle
        ),
        icon = Icons.Rounded.CalendarMonth,
        onClick = {
            showDateOnlyPicker(context, draft.startEpochMillis) { picked ->
                onChange(draft.copy(startEpochMillis = picked))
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
                    draft.copy(
                        targetEpochMillis = MiadConfig.defaultFebFirst2027Millis(),
                        title = if (isArabic) MiadConfig.DEFAULT_TITLE_AR else MiadConfig.DEFAULT_TITLE_EN
                    )
                )
            }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = StudioMuted,
            modifier = Modifier.size(16.dp)
        )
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
    draft: MiadConfig,
    isArabic: Boolean,
    onChange: (MiadConfig) -> Unit
) {
    OutlinedTextField(
        value = draft.title,
        onValueChange = { onChange(draft.copy(title = it)) },
        label = { Text(if (isArabic) "عنوان العدّاد" else "Countdown Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )
    OutlinedTextField(
        value = draft.celebrationMessage,
        onValueChange = { onChange(draft.copy(celebrationMessage = it)) },
        label = { Text(if (isArabic) "رسالة يوم الوصول" else "Arrival Message") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )
    SectionLabel(if (isArabic) "اللغة" else "Language")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PillOption(
            label = "العربية",
            selected = draft.language == AppLanguage.ARABIC,
            modifier = Modifier.weight(1f),
            onClick = {
                val newTitle = if (draft.title == MiadConfig.DEFAULT_TITLE_EN) {
                    MiadConfig.DEFAULT_TITLE_AR
                } else draft.title
                val newMsg = if (draft.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_EN) {
                    MiadConfig.DEFAULT_CELEBRATION_AR
                } else draft.celebrationMessage
                onChange(
                    draft.copy(
                        language = AppLanguage.ARABIC,
                        title = newTitle,
                        celebrationMessage = newMsg
                    )
                )
            }
        )
        PillOption(
            label = "English",
            selected = draft.language == AppLanguage.ENGLISH,
            modifier = Modifier.weight(1f),
            onClick = {
                val newTitle = if (draft.title == MiadConfig.DEFAULT_TITLE_AR) {
                    MiadConfig.DEFAULT_TITLE_EN
                } else draft.title
                val newMsg = if (draft.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_AR) {
                    MiadConfig.DEFAULT_CELEBRATION_EN
                } else draft.celebrationMessage
                onChange(
                    draft.copy(
                        language = AppLanguage.ENGLISH,
                        title = newTitle,
                        celebrationMessage = newMsg
                    )
                )
            }
        )
    }

    SectionLabel(if (isArabic) "شكل الأرقام" else "Numerals")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PillOption(
            label = if (isArabic) "123" else "Western 123",
            selected = draft.numeralStyle == NumeralStyle.WESTERN,
            modifier = Modifier.weight(1f),
            onClick = { onChange(draft.copy(numeralStyle = NumeralStyle.WESTERN)) }
        )
        PillOption(
            label = if (isArabic) "١٢٣" else "Arabic ١٢٣",
            selected = draft.numeralStyle == NumeralStyle.ARABIC_INDIC,
            modifier = Modifier.weight(1f),
            onClick = { onChange(draft.copy(numeralStyle = NumeralStyle.ARABIC_INDIC)) }
        )
    }
}

@Composable
private fun AlertsPanel(
    context: Context,
    draft: MiadConfig,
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
        checked = draft.alertWeekBefore,
        onCheckedChange = {
            if (it) ensurePermission()
            onChange(draft.copy(alertWeekBefore = it))
        }
    )
    HorizontalDivider(color = StudioBorder)
    ToggleRow(
        title = if (isArabic) "قبل الموعد بيوم واحد" else "1 day before",
        checked = draft.alertDayBefore,
        onCheckedChange = {
            if (it) ensurePermission()
            onChange(draft.copy(alertDayBefore = it))
        }
    )
    HorizontalDivider(color = StudioBorder)
    ToggleRow(
        title = if (isArabic) "عند وصول 1 فبراير" else "On arrival (Feb 1)",
        checked = draft.alertOnArrival,
        onCheckedChange = {
            if (it) ensurePermission()
            onChange(draft.copy(alertOnArrival = it))
        }
    )
}

@Composable
private fun LiveWidgetBitmapPreview(
    config: MiadConfig,
    snapshot: app.miad.countdown.data.CountdownSnapshot,
    sizeMode: WidgetSizeMode
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val (widthDp: Dp, heightDp: Dp) = when (sizeMode) {
        WidgetSizeMode.MEDIUM_4X2 -> 304.dp to 156.dp
        WidgetSizeMode.COMPACT_2X2 -> 166.dp to 166.dp
        WidgetSizeMode.WIDE_4X1 -> 304.dp to 68.dp
    }
    val bitmap = remember(config, snapshot, sizeMode, density) {
        WidgetBitmapRenderer.render(
            context = context,
            config = config,
            snapshot = snapshot,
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
            .clip(RoundedCornerShape(26.dp))
    )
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
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = StudioMuted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = StudioInk
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StudioMuted,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun PillOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF232329) else StudioSurface)
            .border(
                width = 1.dp,
                color = if (selected) StudioInk else StudioBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) StudioInk else StudioMuted,
            maxLines = 1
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

private fun showDateTimePicker(
    context: Context,
    initialMillis: Long,
    onPicked: (Long) -> Unit
) {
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

private fun showDateOnlyPicker(
    context: Context,
    initialMillis: Long,
    onPicked: (Long) -> Unit
) {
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
            if (isArabic) {
                "اضغط مطولاً على الشاشة الرئيسية واختر Widgets ← ميعاد"
            } else {
                "Long-press your Home screen and choose Widgets → Miad"
            },
            Toast.LENGTH_LONG
        ).show()
    }
}
