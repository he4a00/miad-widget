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
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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

@Composable
fun MiadApp() {
    val context = LocalContext.current
    val prefs = remember { MiadPreferences.getInstance(context) }
    var draft by remember { mutableStateOf(prefs.readConfig()) }
    var previewSize by remember { mutableStateOf(WidgetSizeMode.MEDIUM_4X2) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Tick every second inside the app so live preview & progress feel alive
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

    val accentColor by animateColorAsState(
        targetValue = Color(draft.effectiveAccent),
        label = "accent"
    )
    val isArabic = draft.isArabic
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val snapshot = remember(draft, nowMillis) { CountdownCalculator.compute(draft, nowMillis) }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MiadTheme(accentColor = accentColor) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A0F1F),
                                Color(0xFF0D142B),
                                Color(0xFF080C18)
                            )
                        )
                    )
            ) {
                // Soft ambient background orbs for the app canvas
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.08f),
                            radius = size.width * 0.72f
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * 0.15f, size.height * 0.08f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(draft.theme.orbTwo).copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.36f),
                            radius = size.width * 0.65f
                        ),
                        radius = size.width * 0.65f,
                        center = Offset(size.width * 0.88f, size.height * 0.36f)
                    )
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        SaveBottomBar(
                            isArabic = isArabic,
                            accentColor = accentColor,
                            onSave = {
                                prefs.saveConfig(draft)
                                MiadWidgetProvider.updateAllWidgets(context)
                                MiadAlarmScheduler.scheduleMilestones(context, draft)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (isArabic) {
                                            "تم حفظ الإعدادات وتحديث الويدجت ✨"
                                        } else {
                                            "Saved & updated widget ✨"
                                        }
                                    )
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .statusBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Top Brand Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isArabic) "ميعاد" else "Miad",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color(0xFFF6F8FF)
                                )
                                Text(
                                    text = if (isArabic) {
                                        "خصّص ويدجت الشاشة الرئيسية وشاهدها مباشرة"
                                    } else {
                                        "Customize your glassmorphic home widget live"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFAAB8D6)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = accentColor.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        1.dp,
                                        accentColor.copy(alpha = 0.45f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        requestPinWidget(context, isArabic)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddToHomeScreen,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isArabic) "أضف للشاشة" else "Add Widget",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = accentColor
                                    )
                                }
                            }
                        }

                        // Live Widget Preview Card
                        GlassSectionCard(
                            title = if (isArabic) "معاينة حية للويدجت" else "Live Widget Preview",
                            icon = null,
                            accentColor = accentColor
                        ) {
                            SizeModeSelector(
                                selected = previewSize,
                                isArabic = isArabic,
                                accentColor = accentColor,
                                onSelect = { previewSize = it }
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            // Simulated wallpaper backdrop so Glassmorphism transparency shines
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                Color(0xFF1F2A56),
                                                Color(0xFF3E2B6B),
                                                Color(0xFF154E63)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 16.dp, vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                LiveWidgetBitmapPreview(
                                    config = draft,
                                    snapshot = snapshot,
                                    sizeMode = previewSize
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            val secText = CountdownCalculator.formatDigits(
                                snapshot.seconds,
                                2,
                                draft.numeralStyle
                            )
                            Text(
                                text = if (isArabic) {
                                    "تتحدث الويدجت كل دقيقة بدقة • الثواني الآن: $secText"
                                } else {
                                    "Widget updates every minute • Seconds now: $secText"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = Color(0xFFAAB8D6)
                            )
                        }

                        // Section 1: Title & Celebration Message
                        GlassSectionCard(
                            title = if (isArabic) "العنوان والرسالة" else "Title & Message",
                            icon = Icons.Rounded.TextFields,
                            accentColor = accentColor
                        ) {
                            OutlinedTextField(
                                value = draft.title,
                                onValueChange = { draft = draft.copy(title = it) },
                                label = {
                                    Text(if (isArabic) "عنوان العدّاد" else "Countdown Title")
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = miadTextFieldColors(accentColor),
                                shape = RoundedCornerShape(14.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = draft.celebrationMessage,
                                onValueChange = { draft = draft.copy(celebrationMessage = it) },
                                label = {
                                    Text(
                                        if (isArabic) {
                                            "رسالة الاحتفال عند الوصول"
                                        } else {
                                            "Celebration Message on Arrival"
                                        }
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = miadTextFieldColors(accentColor),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }

                        // Section 2: Dates
                        GlassSectionCard(
                            title = if (isArabic) "التاريخ والوقت" else "Date & Time",
                            icon = Icons.Rounded.CalendarMonth,
                            accentColor = accentColor
                        ) {
                            DateActionRow(
                                label = if (isArabic) "الموعد المستهدف" else "Target Date & Time",
                                value = CountdownCalculator.formatDateTime(
                                    draft.targetEpochMillis,
                                    draft.language,
                                    draft.numeralStyle
                                ),
                                icon = Icons.Rounded.Schedule,
                                accentColor = accentColor,
                                onClick = {
                                    showDateTimePicker(context, draft.targetEpochMillis) { picked ->
                                        draft = draft.copy(targetEpochMillis = picked)
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            DateActionRow(
                                label = if (isArabic) "بداية شريط التقدم" else "Progress Start Date",
                                value = CountdownCalculator.formatDate(
                                    draft.startEpochMillis,
                                    draft.language,
                                    draft.numeralStyle
                                ),
                                icon = Icons.Rounded.CalendarMonth,
                                accentColor = accentColor,
                                onClick = {
                                    showDateOnlyPicker(context, draft.startEpochMillis) { picked ->
                                        draft = draft.copy(startEpochMillis = picked)
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .clickable {
                                        draft = draft.copy(
                                            targetEpochMillis = MiadConfig.defaultFebFirst2027Millis(),
                                            title = if (isArabic) {
                                                MiadConfig.DEFAULT_TITLE_AR
                                            } else {
                                                MiadConfig.DEFAULT_TITLE_EN
                                            }
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isArabic) {
                                        "إعادة ضبط إلى 1 فبراير 2027"
                                    } else {
                                        "Reset to Feb 1, 2027"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                    color = accentColor
                                )
                            }
                        }

                        // Section 3: Glass Themes & Colors
                        GlassSectionCard(
                            title = if (isArabic) "الثيمات والألوان الزجاجية" else "Themes & Glass Style",
                            icon = Icons.Rounded.Palette,
                            accentColor = accentColor
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                WidgetTheme.entries.forEach { theme ->
                                    ThemeSwatchCard(
                                        theme = theme,
                                        selected = draft.theme == theme,
                                        isArabic = isArabic,
                                        onClick = {
                                            draft = draft.copy(
                                                theme = theme,
                                                customAccentArgb = null
                                            )
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (isArabic) "لون التمييز (Accent)" else "Accent Color",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFC4CEE6)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MiadConfig.ACCENT_PRESETS.forEach { argb ->
                                    val isSelected = draft.effectiveAccent == argb
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.2f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                draft = draft.copy(customAccentArgb = argb)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color(0xFF0A0F1F),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            val pctOpacity = (draft.glassOpacity * 100).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isArabic) "شفافية الزجاج" else "Glass Opacity",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFC4CEE6)
                                )
                                Text(
                                    text = CountdownCalculator.applyNumeralStyle(
                                        "$pctOpacity%",
                                        draft.numeralStyle
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor
                                )
                            }
                            Slider(
                                value = draft.glassOpacity,
                                onValueChange = { draft = draft.copy(glassOpacity = it) },
                                valueRange = 0.35f..0.95f,
                                colors = SliderDefaults.colors(
                                    thumbColor = accentColor,
                                    activeTrackColor = accentColor,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                                )
                            )

                            ToggleRow(
                                title = if (isArabic) "إظهار شريط/حلقة التقدم" else "Show Progress Indicator",
                                checked = draft.showProgressBar,
                                accentColor = accentColor,
                                onCheckedChange = { draft = draft.copy(showProgressBar = it) }
                            )
                        }

                        // Section 4: Language & Numerals
                        GlassSectionCard(
                            title = if (isArabic) "اللغة وشكل الأرقام" else "Language & Numerals",
                            icon = Icons.Rounded.Translate,
                            accentColor = accentColor
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PillOption(
                                    label = "العربية",
                                    selected = draft.language == AppLanguage.ARABIC,
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val newTitle = if (draft.title == MiadConfig.DEFAULT_TITLE_EN) {
                                            MiadConfig.DEFAULT_TITLE_AR
                                        } else {
                                            draft.title
                                        }
                                        val newMsg = if (draft.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_EN) {
                                            MiadConfig.DEFAULT_CELEBRATION_AR
                                        } else {
                                            draft.celebrationMessage
                                        }
                                        draft = draft.copy(
                                            language = AppLanguage.ARABIC,
                                            title = newTitle,
                                            celebrationMessage = newMsg
                                        )
                                    }
                                )
                                PillOption(
                                    label = "English",
                                    selected = draft.language == AppLanguage.ENGLISH,
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val newTitle = if (draft.title == MiadConfig.DEFAULT_TITLE_AR) {
                                            MiadConfig.DEFAULT_TITLE_EN
                                        } else {
                                            draft.title
                                        }
                                        val newMsg = if (draft.celebrationMessage == MiadConfig.DEFAULT_CELEBRATION_AR) {
                                            MiadConfig.DEFAULT_CELEBRATION_EN
                                        } else {
                                            draft.celebrationMessage
                                        }
                                        draft = draft.copy(
                                            language = AppLanguage.ENGLISH,
                                            title = newTitle,
                                            celebrationMessage = newMsg
                                        )
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PillOption(
                                    label = if (isArabic) "أرقام 123" else "Western 123",
                                    selected = draft.numeralStyle == NumeralStyle.WESTERN,
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f),
                                    onClick = { draft = draft.copy(numeralStyle = NumeralStyle.WESTERN) }
                                )
                                PillOption(
                                    label = if (isArabic) "أرقام ١٢٣" else "Arabic ١٢٣",
                                    selected = draft.numeralStyle == NumeralStyle.ARABIC_INDIC,
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        draft = draft.copy(numeralStyle = NumeralStyle.ARABIC_INDIC)
                                    }
                                )
                            }
                        }

                        // Section 5: Optional Milestone Alerts
                        GlassSectionCard(
                            title = if (isArabic) "تنبيهات اختيارية" else "Optional Alerts",
                            icon = Icons.Rounded.NotificationsActive,
                            accentColor = accentColor
                        ) {
                            val ensureNotifPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS
                                        )
                                    }
                                }
                            }
                            ToggleRow(
                                title = if (isArabic) "تنبيه قبل الموعد بـ 7 أيام" else "Alert 7 days before",
                                checked = draft.alertWeekBefore,
                                accentColor = accentColor,
                                onCheckedChange = {
                                    if (it) ensureNotifPermission()
                                    draft = draft.copy(alertWeekBefore = it)
                                }
                            )
                            ToggleRow(
                                title = if (isArabic) "تنبيه قبل الموعد بيوم واحد" else "Alert 1 day before",
                                checked = draft.alertDayBefore,
                                accentColor = accentColor,
                                onCheckedChange = {
                                    if (it) ensureNotifPermission()
                                    draft = draft.copy(alertDayBefore = it)
                                }
                            )
                            ToggleRow(
                                title = if (isArabic) "تنبيه عند وصول 1 فبراير" else "Alert on arrival",
                                checked = draft.alertOnArrival,
                                accentColor = accentColor,
                                onCheckedChange = {
                                    if (it) ensureNotifPermission()
                                    draft = draft.copy(alertOnArrival = it)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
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
        WidgetSizeMode.MEDIUM_4X2 -> 312.dp to 166.dp
        WidgetSizeMode.COMPACT_2X2 -> 170.dp to 170.dp
        WidgetSizeMode.WIDE_4X1 -> 312.dp to 74.dp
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
            .clip(RoundedCornerShape(24.dp))
    )
}

@Composable
private fun SizeModeSelector(
    selected: WidgetSizeMode,
    isArabic: Boolean,
    accentColor: Color,
    onSelect: (WidgetSizeMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val items = listOf(
            WidgetSizeMode.MEDIUM_4X2 to if (isArabic) "4×2 متوسط" else "4×2 Medium",
            WidgetSizeMode.COMPACT_2X2 to if (isArabic) "2×2 صغير" else "2×2 Small",
            WidgetSizeMode.WIDE_4X1 to if (isArabic) "4×1 عريض" else "4×1 Wide"
        )
        items.forEach { (mode, label) ->
            val isSel = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSel) accentColor.copy(alpha = 0.24f) else Color.Transparent)
                    .border(
                        width = if (isSel) 1.dp else 0.dp,
                        color = if (isSel) accentColor.copy(alpha = 0.55f) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelect(mode) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = if (isSel) Color.White else Color(0xFFAAB8D6),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun GlassSectionCard(
    title: String,
    icon: ImageVector?,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF131B33).copy(alpha = 0.78f))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.18f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFF4F7FF)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun ThemeSwatchCard(
    theme: WidgetTheme,
    selected: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = if (selected) 0.12f else 0.04f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Color(theme.defaultAccent) else Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(theme.bgTop),
                            Color(theme.orbOne).copy(alpha = 0.72f),
                            Color(theme.orbTwo).copy(alpha = 0.6f)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (theme.isLight) Color(0xFF111A36) else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isArabic) theme.labelAr else theme.labelEn,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = if (selected) Color.White else Color(0xFFB1BDD9),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DateActionRow(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFAAB8D6)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFF6F8FF)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PillOption(
    label: String,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f)
            )
            .border(
                width = 1.dp,
                color = if (selected) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else Color(0xFFB1BDD9)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = Color(0xFFE6ECFA),
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A0F1F),
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color(0xFFB1BDD9),
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}

@Composable
private fun SaveBottomBar(
    isArabic: Boolean,
    accentColor: Color,
    onSave: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xE6080C18))
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Button(
            onClick = onSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color(0xFF090D1A)
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isArabic) "حفظ وتحديث الويدجت" else "Save & Update Widget",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun miadTextFieldColors(accentColor: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accentColor,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    focusedLabelColor = accentColor,
    unfocusedLabelColor = Color(0xFFAAB8D6),
    focusedTextColor = Color(0xFFF6F8FF),
    unfocusedTextColor = Color(0xFFF6F8FF),
    cursorColor = accentColor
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
