package app.miad.countdown.ui

import android.app.Activity
import android.graphics.RectF
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.CountdownSnapshot
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ThemeQuotes
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.widget.MiadWidgetProvider
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FocusScreen(
    config: MiadConfig,
    onOpenStudio: () -> Unit,
    onOpenMorningAdhkar: () -> Unit = {},
    onOpenSleepAdhkar: () -> Unit = {},
    onOpenWird: () -> Unit = {},
    onOpenSurahMulk: () -> Unit = {},
    onOpenRamadanSanctuary: () -> Unit = {},
    onNowOpenPrayer: () -> Unit = {},
    onNowOpenWird: () -> Unit = {},
    onNowOpenKahf: () -> Unit = {},
    onNowOpenDuaVault: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val coroutineScope = rememberCoroutineScope()
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    val eventsRepo = remember { app.miad.countdown.data.CountdownEventsRepository.getInstance(context) }
    val prayerRepo = remember { app.miad.countdown.data.PrayerRepository.getInstance(context) }
    val ramadanRepo = remember { app.miad.countdown.data.RamadanRepository.getInstance(context) }
    val prayerConfig = remember { prayerRepo.readConfig() }
    var weather by remember { mutableStateOf(weatherRepo.readCachedWeather()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nowActionVersion by remember { mutableIntStateOf(0) }
    var deskMode by remember { mutableStateOf(false) }

    var eventsVersion by remember { mutableIntStateOf(0) }
    val events = remember(config, eventsVersion) { eventsRepo.readEvents(config) }
    var activeEventId by remember(eventsVersion) { mutableStateOf(eventsRepo.readActiveEventId()) }
    val activeEvent = events.firstOrNull { it.id == activeEventId } ?: events.first()
    val effectiveConfig = remember(config, activeEvent) {
        eventsRepo.resolveConfigForEvent(config, activeEvent)
    }

    var showAddEventDialog by remember { mutableStateOf(false) }
    var pendingDeleteEvent by remember { mutableStateOf<app.miad.countdown.data.CountdownEvent?>(null) }
    var showDailyRitualDialog by remember { mutableStateOf(false) }
    var showRamadanDialog by remember { mutableStateOf(false) }

    val isRamadanActive = remember(prayerConfig.hijriOffsetDays, nowMillis / 60_000L, showRamadanDialog) {
        ramadanRepo.isRamadanModeActive(prayerConfig.hijriOffsetDays, nowMillis)
    }
    val prayerSchedule = remember(isRamadanActive, prayerConfig, nowMillis / 60_000L) {
        if (isRamadanActive || showRamadanDialog) {
            app.miad.countdown.data.PrayerEngine.computeForContext(
                context = context,
                nowMillis = nowMillis,
                configOverride = prayerConfig
            )
        } else {
            null
        }
    }

    LaunchedEffect(effectiveConfig.showWeather) {
        if (effectiveConfig.showWeather) {
            weather = weatherRepo.fetchWeatherIfNeeded()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Keep screen awake while Desk Mode is active
    DisposableEffect(deskMode) {
        val window = (context as? Activity)?.window
        if (deskMode) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val snapshot = remember(effectiveConfig, nowMillis) { CountdownCalculator.compute(effectiveConfig, nowMillis) }
    val palette = remember(effectiveConfig.theme) { effectiveConfig.theme.resolvePalette(context) }
    val accent = Color(effectiveConfig.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val dayPhase = remember(nowMillis / 60000L) { ThemeArtworkRenderer.currentDayPhase(nowMillis, context) }
    val hijriLabel = remember(nowMillis / 3600000L, effectiveConfig.isArabic, effectiveConfig.numeralStyle) {
        val (ar, en) = app.miad.countdown.data.PrayerEngine.formatHijriDate(nowMillis)
        CountdownCalculator.applyNumeralStyle(if (effectiveConfig.isArabic) ar else en, effectiveConfig.numeralStyle)
    }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, effectiveConfig.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)
    val pillBg = if (palette.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f)
    val pillBorder = if (palette.isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.14f)

    val transition = rememberInfiniteTransition(label = "living_scene")
    val animPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(topBg, bottomBg)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                val rect = RectF(0f, 0f, size.width, size.height)
                ThemeArtworkRenderer.drawSurfaceFinish(
                    canvas.nativeCanvas, rect, effectiveConfig.surfaceFinish, palette,
                    effectiveConfig.customAccentArgb ?: palette.defaultAccent, density
                )
                ThemeArtworkRenderer.drawLivingMotif(
                    context, canvas.nativeCanvas, rect, effectiveConfig, palette,
                    effectiveConfig.customAccentArgb ?: palette.defaultAccent,
                    snapshot.progress, density, animPhase, nowMillis, weather
                )
            }
            if (snapshot.isCelebrationActive) {
                val spots = listOf(
                    0.12f to 0.18f, 0.28f to 0.12f, 0.72f to 0.15f, 0.88f to 0.24f,
                    0.16f to 0.78f, 0.82f to 0.74f, 0.48f to 0.14f, 0.62f to 0.84f
                )
                spots.forEachIndexed { idx, (px, py) ->
                    val drift = kotlin.math.sin(animPhase * 6.28f + idx).toFloat() * 14f
                    drawCircle(
                        color = accent.copy(alpha = 0.6f),
                        radius = (3f + (idx % 3) * 1.6f) * density,
                        center = Offset(size.width * px, size.height * py + drift)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            var showHijriCalendar by remember { mutableStateOf(false) }
            if (showHijriCalendar) {
                val pOffset = remember { app.miad.countdown.data.PrayerRepository.getInstance(context).readConfig().hijriOffsetDays }
                HijriCalendarDialog(
                    config = effectiveConfig,
                    hijriOffsetDays = pOffset,
                    accent = accent,
                    onDismiss = { showHijriCalendar = false }
                )
            }

            // Calm, uncluttered top bar (Hijri date badge + Desk / Share / Edit)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hijriLabel.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(100.dp))
                            .miadPressable { showHijriCalendar = true }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = hijriLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryText
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (deskMode) accent.copy(alpha = 0.25f) else pillBg)
                            .border(1.dp, if (deskMode) accent else pillBorder, CircleShape)
                            .miadPressable(scaleDown = 0.92f) { deskMode = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrightnessHigh,
                            contentDescription = "OLED StandBy Mode",
                            tint = if (deskMode) accent else primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(1.dp, pillBorder, CircleShape)
                            .miadPressable(scaleDown = 0.92f) {
                                PosterCardExporter.sharePosterCard(context, effectiveConfig)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share Poster",
                            tint = primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(1.dp, pillBorder, CircleShape)
                            .miadPressable(scaleDown = 0.92f) { onOpenStudio() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit Studio",
                            tint = primaryText,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            // Multi-Countdown Event Switcher Strip (with icon, compact days badge & Edit dialog)
            var editingEvent by remember { mutableStateOf<app.miad.countdown.data.CountdownEvent?>(null) }
            val editTarget = editingEvent
            if (editTarget != null) {
                var eTitle by remember(editTarget.id) { mutableStateOf(editTarget.title) }
                var eNote by remember(editTarget.id) { mutableStateOf(editTarget.note) }
                var eIcon by remember(editTarget.id) { mutableStateOf(editTarget.icon) }
                var eTargetMillis by remember(editTarget.id) { mutableLongStateOf(editTarget.targetEpochMillis) }
                var eRecurrence by remember(editTarget.id) { mutableStateOf(editTarget.recurrence) }
                val iconChoices = listOf("", "🌙", "✈️", "🎓", "💍", "💼", "🎯", "🎂", "🏆")
                MiadStudioDialog(
                    title = if (effectiveConfig.isArabic) "تعديل الموعد" else "Edit Event",
                    isArabic = effectiveConfig.isArabic,
                    onDismiss = { editingEvent = null },
                    footer = {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiadStudioSecondaryButton(
                                label = if (effectiveConfig.isArabic) "إلغاء" else "Cancel",
                                onClick = { editingEvent = null },
                                modifier = Modifier.weight(1f)
                            )
                            MiadStudioPrimaryButton(
                                label = if (effectiveConfig.isArabic) "حفظ" else "Save",
                                enabled = eTitle.isNotBlank(),
                                onClick = {
                                    if (eTitle.isNotBlank()) {
                                        eventsRepo.updateEvent(
                                            editTarget.copy(
                                                title = eTitle.trim(),
                                                note = eNote.trim(),
                                                icon = eIcon,
                                                targetEpochMillis = eTargetMillis,
                                                recurrence = eRecurrence
                                            )
                                        )
                                        eventsVersion++
                                        editingEvent = null
                                        MiadWidgetProvider.updateAllWidgets(context)
                                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                    }
                                },
                                modifier = Modifier.weight(1.25f)
                            )
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = eTitle,
                            onValueChange = { eTitle = it },
                            label = { Text(if (effectiveConfig.isArabic) "اسم الموعد" else "Event title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = eNote,
                            onValueChange = { eNote = it },
                            label = { Text(if (effectiveConfig.isArabic) "ملاحظة (اختياري)" else "Note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            iconChoices.forEach { ic ->
                                MiadStudioPill(
                                    label = if (ic.isEmpty()) (if (effectiveConfig.isArabic) "بلا" else "None") else ic,
                                    selected = eIcon == ic,
                                    onClick = { eIcon = ic }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1.3f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        val cal = java.util.Calendar.getInstance().apply { timeInMillis = eTargetMillis }
                                        android.app.DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                cal.set(y, m, d)
                                                eTargetMillis = cal.timeInMillis
                                            },
                                            cal.get(java.util.Calendar.YEAR),
                                            cal.get(java.util.Calendar.MONTH),
                                            cal.get(java.util.Calendar.DAY_OF_MONTH)
                                        ).show()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    CountdownCalculator.formatDate(eTargetMillis, effectiveConfig.language, effectiveConfig.numeralStyle),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MiadStudioInk
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        val cal = java.util.Calendar.getInstance().apply { timeInMillis = eTargetMillis }
                                        android.app.TimePickerDialog(
                                            context,
                                            { _, hh, mm ->
                                                cal.set(java.util.Calendar.HOUR_OF_DAY, hh)
                                                cal.set(java.util.Calendar.MINUTE, mm)
                                                cal.set(java.util.Calendar.SECOND, 0)
                                                eTargetMillis = cal.timeInMillis
                                            },
                                            cal.get(java.util.Calendar.HOUR_OF_DAY),
                                            cal.get(java.util.Calendar.MINUTE),
                                            false
                                        ).show()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                val cal = java.util.Calendar.getInstance().apply { timeInMillis = eTargetMillis }
                                val tLabel = String.format(java.util.Locale.US, "%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
                                Text(
                                    CountdownCalculator.applyNumeralStyle(tLabel, effectiveConfig.numeralStyle),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MiadStudioInk
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            app.miad.countdown.data.EventRecurrence.entries.forEach { rec ->
                                MiadStudioPill(
                                    label = if (effectiveConfig.isArabic) rec.labelAr else rec.labelEn,
                                    selected = eRecurrence == rec,
                                    modifier = Modifier.weight(1f),
                                    onClick = { eRecurrence = rec }
                                )
                            }
                        }
                        if (!editTarget.isPrimary) {
                            MiadStudioPrimaryButton(
                                label = if (effectiveConfig.isArabic) "حذف هذا الموعد" else "Delete This Event",
                                isDestructive = true,
                                onClick = {
                                    editingEvent = null
                                    pendingDeleteEvent = editTarget
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                events.forEach { evt ->
                    val selected = evt.id == activeEvent.id
                    val daysDiff = ((evt.targetEpochMillis - nowMillis) / (24L * 3600L * 1000L))
                    val daysBadge = when {
                        daysDiff == 0L -> if (effectiveConfig.isArabic) "اليوم" else "Today"
                        daysDiff > 0L -> CountdownCalculator.applyNumeralStyle(
                            if (effectiveConfig.isArabic) "${daysDiff}ي" else "${daysDiff}d",
                            effectiveConfig.numeralStyle
                        )
                        else -> CountdownCalculator.applyNumeralStyle(
                            if (effectiveConfig.isArabic) "+${-daysDiff}ي" else "+${-daysDiff}d",
                            effectiveConfig.numeralStyle
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else pillBg)
                            .border(1.dp, if (selected) accent else pillBorder, RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeEventId = evt.id
                                eventsRepo.setActiveEventId(evt.id)
                                MiadWidgetProvider.updateAllWidgets(context)
                                app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val prefix = if (evt.icon.isNotBlank()) "${evt.icon} " else ""
                        Text(
                            text = prefix + CountdownCalculator.applyNumeralStyle(evt.title, effectiveConfig.numeralStyle),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) primaryText else secondaryText,
                            maxLines = 1
                        )
                        Text(
                            text = daysBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) accent else secondaryText.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                        if (selected && !evt.isPrimary) {
                            Text(
                                text = "✎",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                modifier = Modifier
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        editingEvent = evt
                                    }
                                    .padding(horizontal = 3.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(pillBg)
                        .border(1.dp, pillBorder, RoundedCornerShape(100.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAddEventDialog = true
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (effectiveConfig.isArabic) "+ موعد" else "+ Event",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accent
                    )
                }
            }

            // Daily 1-Line Intention (نية / تركيز اليوم — auto-resets at midnight)
            val intentionRepo = remember { app.miad.countdown.data.DailyIntentionRepository.getInstance(context) }
            var todayIntention by remember { mutableStateOf(intentionRepo.readTodayIntention()) }
            var showIntentionDialog by remember { mutableStateOf(false) }

            if (deskMode) {
                NightstandOverlay(
                    config = effectiveConfig,
                    snapshot = snapshot,
                    intentionText = todayIntention,
                    accent = accent,
                    onDismiss = { deskMode = false }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(if (todayIntention.isNotBlank()) accent.copy(alpha = 0.16f) else pillBg)
                        .border(
                            1.dp,
                            if (todayIntention.isNotBlank()) accent.copy(alpha = 0.45f) else pillBorder,
                            RoundedCornerShape(100.dp)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showIntentionDialog = true
                        }
                        .padding(horizontal = 13.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (todayIntention.isNotBlank()) {
                            "✦ $todayIntention"
                        } else {
                            if (effectiveConfig.isArabic) "✦ اكتب نية أو تركيز اليوم..." else "✦ Set today's 1-line intention..."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (todayIntention.isNotBlank()) primaryText else secondaryText,
                        maxLines = 1
                    )
                }
            }

            // Smart Time-Aware Daily Ritual Pill + Luminous Ramadan Iftar/Suhoor Hero Countdown Pill
            val currentHour = remember(nowMillis / 60_000L) {
                java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }.get(java.util.Calendar.HOUR_OF_DAY)
            }
            val ritualPillLabel = when {
                currentHour in 4..11 -> if (effectiveConfig.isArabic) "روتين الصباح ☀️" else "Morning Ritual ☀️"
                currentHour >= 19 || currentHour <= 3 -> if (effectiveConfig.isArabic) "روتين النوم 🌙" else "Night Ritual 🌙"
                else -> if (effectiveConfig.isArabic) "الروتين اليومي ✨" else "Daily Ritual ✨"
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Compact Time-Aware Ritual Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(pillBg)
                            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(100.dp))
                            .miadPressable(scaleDown = 0.95f) {
                                showDailyRitualDialog = true
                            }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = ritualPillLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = primaryText,
                            maxLines = 1
                        )
                    }

                    // Luminous Golden Live Iftar / Suhoor Countdown Pill (Ramadan & Preview Mode)
                    val ramadanSchedule = prayerSchedule
                    if (isRamadanActive && ramadanSchedule != null) {
                        val fajrMs = ramadanSchedule.entryFor(app.miad.countdown.data.PrayerName.FAJR)?.epochMillis ?: nowMillis
                        val maghribMs = ramadanSchedule.entryFor(app.miad.countdown.data.PrayerName.MAGHRIB)?.epochMillis ?: nowMillis
                        val isFastingDaytime = nowMillis in fajrMs until maghribMs
                        val targetMs = if (isFastingDaytime) {
                            maghribMs
                        } else {
                            if (nowMillis < fajrMs) fajrMs else fajrMs + 86_400_000L
                        }
                        val remSec = ((targetMs - nowMillis) / 1000L).coerceAtLeast(0L)
                        val rH = CountdownCalculator.formatDigits(remSec / 3600L, 2, effectiveConfig.numeralStyle)
                        val rM = CountdownCalculator.formatDigits((remSec % 3600L) / 60L, 2, effectiveConfig.numeralStyle)
                        val rS = CountdownCalculator.formatDigits(remSec % 60L, 2, effectiveConfig.numeralStyle)
                        val ramadanLabel = if (isFastingDaytime) {
                            if (effectiveConfig.isArabic) "🌙 الإفطار بعد" else "🌙 Iftar in"
                        } else {
                            if (effectiveConfig.isArabic) "✨ الإمساك بعد" else "✨ Suhoor in"
                        }
                        val ramadanGold = Color(0xFFF5C86B)
                        val ramadanTitleColor = if (palette.isLight) Color(0xFF7A4E00) else ramadanGold
                        val ramadanTimeColor = if (palette.isLight) Color(0xFF4A2E00) else Color(0xFFFDF6E3)

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            ramadanGold.copy(alpha = if (palette.isLight) 0.28f else 0.22f),
                                            Color(0xFFD4B475).copy(alpha = if (palette.isLight) 0.18f else 0.13f)
                                        )
                                    )
                                )
                                .border(1.dp, ramadanGold.copy(alpha = 0.72f), RoundedCornerShape(100.dp))
                                .miadPressable(scaleDown = 0.95f) {
                                    showRamadanDialog = true
                                    onOpenRamadanSanctuary()
                                }
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = ramadanLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ramadanTitleColor,
                                maxLines = 1
                            )
                            androidx.compose.runtime.CompositionLocalProvider(
                                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                            ) {
                                Text(
                                    text = "$rH:$rM:$rS",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = ramadanTimeColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (showDailyRitualDialog) {
                DailyRitualDialog(
                    config = effectiveConfig,
                    accent = accent,
                    todayIntention = todayIntention,
                    onEditIntention = { showIntentionDialog = true },
                    onOpenMorningAdhkar = onOpenMorningAdhkar,
                    onOpenSleepAdhkar = onOpenSleepAdhkar,
                    onOpenWird = onOpenWird,
                    onOpenSurahMulk = onOpenSurahMulk,
                    onDismiss = {
                        showDailyRitualDialog = false
                        nowActionVersion++
                    }
                )
            }

            val activeRamadanSchedule = prayerSchedule
            if (showRamadanDialog && activeRamadanSchedule != null) {
                RamadanCompanionDialog(
                    config = effectiveConfig,
                    schedule = activeRamadanSchedule,
                    nowMillis = nowMillis,
                    accent = accent,
                    onDismiss = { showRamadanDialog = false }
                )
            }

            if (showIntentionDialog) {
                var draftIntention by remember { mutableStateOf(todayIntention) }
                MiadStudioDialog(
                    title = if (effectiveConfig.isArabic) "نية / تركيز اليوم" else "Today's Intention",
                    isArabic = effectiveConfig.isArabic,
                    onDismiss = { showIntentionDialog = false },
                    footer = {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiadStudioSecondaryButton(
                                label = if (todayIntention.isNotBlank()) {
                                    if (effectiveConfig.isArabic) "مسح" else "Clear"
                                } else {
                                    if (effectiveConfig.isArabic) "إلغاء" else "Cancel"
                                },
                                onClick = {
                                    if (todayIntention.isNotBlank()) {
                                        intentionRepo.saveTodayIntention("")
                                        todayIntention = ""
                                    }
                                    showIntentionDialog = false
                                },
                                modifier = Modifier.weight(1f)
                            )
                            MiadStudioPrimaryButton(
                                label = if (effectiveConfig.isArabic) "حفظ" else "Save",
                                onClick = {
                                    intentionRepo.saveTodayIntention(draftIntention)
                                    todayIntention = intentionRepo.readTodayIntention()
                                    showIntentionDialog = false
                                },
                                modifier = Modifier.weight(1.25f)
                            )
                        }
                    }
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = draftIntention,
                        onValueChange = { draftIntention = it.take(72) },
                        label = { Text(if (effectiveConfig.isArabic) "سطر واحد ليومك (يتجدد تلقائياً غداً)" else "One calm focus for today (resets at midnight)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Smart Contextual "Now" Action Capsule (hides completely when all caught up)
            var isLiveIqamaCapsule by remember { mutableStateOf(false) }
            val nowCapsuleBucket = if (isLiveIqamaCapsule) nowMillis / 1_000L else nowMillis / 60_000L
            val nowAction = remember(
                events,
                weather,
                nowCapsuleBucket,
                effectiveConfig.numeralStyle,
                nowActionVersion
            ) {
                resolveNowAction(
                    context = context,
                    events = events,
                    nowMillis = nowMillis,
                    numeralStyle = effectiveConfig.numeralStyle
                )
            }
            isLiveIqamaCapsule = nowAction?.isLiveIqama == true
            var lastDisplayedNowAction by remember { mutableStateOf<NowAction?>(null) }
            if (nowAction != null) {
                lastDisplayedNowAction = nowAction
            }

            AnimatedVisibility(
                visible = nowAction != null,
                enter = fadeIn(tween(240)) + expandVertically(animationSpec = tween(240)),
                exit = fadeOut(tween(180)) + shrinkVertically(animationSpec = tween(180))
            ) {
                val displayed = nowAction ?: lastDisplayedNowAction
                if (displayed != null) {
                    val selectAndShowEventDetails: () -> Unit = {
                        displayed.eventId?.let { id ->
                            activeEventId = id
                            eventsRepo.setActiveEventId(id)
                            MiadWidgetProvider.updateAllWidgets(context)
                            app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                        }
                        coroutineScope.launch { pagerState.animateScrollToPage(2) }
                    }
                    NowActionCapsule(
                        action = displayed,
                        isArabic = effectiveConfig.isArabic,
                        isLight = palette.isLight,
                        accent = accent,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        onPrimaryCta = {
                            when (displayed.kind) {
                                NowActionKind.PRAYER_WINDOW -> {
                                    val prayer = displayed.prayerName
                                    if (prayer != null) {
                                        prayerRepo.setPrayerStatus(
                                            prayer = prayer,
                                            status = app.miad.countdown.data.PrayerLogStatus.ON_TIME,
                                            dayOffset = 0
                                        )
                                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                        nowActionVersion++
                                    } else {
                                        onNowOpenPrayer()
                                    }
                                }
                                NowActionKind.RAINFALL_DUA -> onNowOpenDuaVault()
                                NowActionKind.FRIDAY_KAHF -> onNowOpenKahf()
                                NowActionKind.DAILY_WIRD -> onNowOpenWird()
                                NowActionKind.ARRIVING_EVENT -> selectAndShowEventDetails()
                            }
                        },
                        onCardClick = {
                            when (displayed.kind) {
                                NowActionKind.PRAYER_WINDOW -> onNowOpenPrayer()
                                NowActionKind.RAINFALL_DUA -> onNowOpenDuaVault()
                                NowActionKind.FRIDAY_KAHF -> onNowOpenKahf()
                                NowActionKind.DAILY_WIRD -> onNowOpenWird()
                                NowActionKind.ARRIVING_EVENT -> selectAndShowEventDetails()
                            }
                        },
                        onDismiss = {
                            NowActionDismissalStore.dismiss(context, displayed.id, nowMillis)
                            nowActionVersion++
                        }
                    )
                }
            }

            // 3-page Horizontal Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> LivingScenePage(effectiveConfig, snapshot, weather, primaryText, secondaryText, accent, pillBg, pillBorder, nowMillis, activeEvent.note)
                    1 -> MinimalZenPage(effectiveConfig, snapshot, primaryText, secondaryText, accent)
                    2 -> JourneyTimelinePage(effectiveConfig, snapshot, primaryText, secondaryText, accent, pillBg, pillBorder)
                }
            }

            // Add Countdown Event Dialog (with optional icon, note & 1-tap Islamic Occasions!)
            if (showAddEventDialog) {
                var newTitle by remember { mutableStateOf("") }
                var newIcon by remember { mutableStateOf("") }
                var newNote by remember { mutableStateOf("") }
                var newTargetMillis by remember {
                    mutableLongStateOf(System.currentTimeMillis() + 30L * 24L * 3600_000L)
                }
                var newRecurrence by remember { mutableStateOf(app.miad.countdown.data.EventRecurrence.NONE) }
                val occasions = remember { app.miad.countdown.data.IslamicOccasions.upcomingOccasions() }
                val iconChoices = listOf("", "🌙", "✈️", "🎓", "💍", "🏡", "⭐", "🎯")
                MiadStudioDialog(
                    title = if (effectiveConfig.isArabic) "إضافة موعد جديد" else "Add New Countdown",
                    isArabic = effectiveConfig.isArabic,
                    onDismiss = { showAddEventDialog = false },
                    footer = {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiadStudioSecondaryButton(
                                label = if (effectiveConfig.isArabic) "إلغاء" else "Cancel",
                                onClick = { showAddEventDialog = false },
                                modifier = Modifier.weight(1f)
                            )
                            MiadStudioPrimaryButton(
                                label = if (effectiveConfig.isArabic) "إضافة" else "Add",
                                enabled = newTitle.isNotBlank(),
                                onClick = {
                                    if (newTitle.isNotBlank()) {
                                        val added = eventsRepo.addEvent(
                                            title = newTitle.trim(),
                                            targetEpochMillis = newTargetMillis,
                                            icon = newIcon,
                                            note = newNote.trim(),
                                            recurrence = newRecurrence
                                        )
                                        activeEventId = added.id
                                        eventsVersion++
                                        showAddEventDialog = false
                                        MiadWidgetProvider.updateAllWidgets(context)
                                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                    }
                                },
                                modifier = Modifier.weight(1.25f)
                            )
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text(if (effectiveConfig.isArabic) "اسم الموعد" else "Event Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = newNote,
                            onValueChange = { newNote = it.take(80) },
                            label = { Text(if (effectiveConfig.isArabic) "ملاحظة قصيرة (اختياري)" else "Short Note (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            iconChoices.forEach { ic ->
                                MiadStudioPill(
                                    label = if (ic.isEmpty()) (if (effectiveConfig.isArabic) "بلا" else "None") else ic,
                                    selected = newIcon == ic,
                                    onClick = { newIcon = ic }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .clickable {
                                    val cal = java.util.Calendar.getInstance().apply { timeInMillis = newTargetMillis }
                                    android.app.DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            val picked = java.util.Calendar.getInstance().apply {
                                                set(y, m, d, 0, 0, 0)
                                                set(java.util.Calendar.MILLISECOND, 0)
                                            }.timeInMillis
                                            newTargetMillis = picked
                                        },
                                        cal.get(java.util.Calendar.YEAR),
                                        cal.get(java.util.Calendar.MONTH),
                                        cal.get(java.util.Calendar.DAY_OF_MONTH)
                                    ).show()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(if (effectiveConfig.isArabic) "التاريخ:" else "Date:", color = MiadStudioMuted)
                            Text(
                                CountdownCalculator.formatDate(newTargetMillis, effectiveConfig.language, effectiveConfig.numeralStyle),
                                fontWeight = FontWeight.SemiBold,
                                color = MiadStudioInk
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            app.miad.countdown.data.EventRecurrence.entries.forEach { rec ->
                                MiadStudioPill(
                                    label = if (effectiveConfig.isArabic) rec.labelAr else rec.labelEn,
                                    selected = newRecurrence == rec,
                                    modifier = Modifier.weight(1f),
                                    onClick = { newRecurrence = rec }
                                )
                            }
                        }
                        if (occasions.isNotEmpty()) {
                            MiadStudioSectionLabel(
                                if (effectiveConfig.isArabic) "أو أضف مناسبة إسلامية بضغطة واحدة:" else "Or quick-add an Islamic occasion:"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                occasions.take(4).forEach { occ ->
                                    MiadStudioPill(
                                        label = if (effectiveConfig.isArabic) occ.titleAr else occ.titleEn,
                                        selected = true,
                                        onClick = {
                                            val added = eventsRepo.addEvent(
                                                title = if (effectiveConfig.isArabic) occ.titleAr else occ.titleEn,
                                                targetEpochMillis = occ.targetEpochMillis,
                                                celebrationMessage = if (effectiveConfig.isArabic) occ.celebrationAr else occ.celebrationEn,
                                                explicitId = occ.id,
                                                icon = "🌙"
                                            )
                                            activeEventId = added.id
                                            eventsVersion++
                                            showAddEventDialog = false
                                            MiadWidgetProvider.updateAllWidgets(context)
                                            app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val toDel = pendingDeleteEvent
            if (toDel != null) {
                MiadConfirmDialog(
                    title = if (effectiveConfig.isArabic) "حذف الموعد؟" else "Delete Countdown?",
                    message = toDel.title,
                    confirmLabel = if (effectiveConfig.isArabic) "حذف" else "Delete",
                    cancelLabel = if (effectiveConfig.isArabic) "إلغاء" else "Cancel",
                    isArabic = effectiveConfig.isArabic,
                    isDestructive = true,
                    onConfirm = {
                        eventsRepo.deleteEvent(toDel.id)
                        activeEventId = eventsRepo.readActiveEventId()
                        eventsVersion++
                        pendingDeleteEvent = null
                        MiadWidgetProvider.updateAllWidgets(context)
                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                    },
                    onDismiss = { pendingDeleteEvent = null }
                )
            }

            // Quiet Page Indicator Dots above Floating Glass Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 86.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val selected = pagerState.currentPage == index
                    val dotW by androidx.compose.animation.core.animateDpAsState(
                        targetValue = if (selected) 20.dp else 6.dp,
                        label = "focus_dot"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(dotW)
                            .clip(CircleShape)
                            .background(
                                if (selected) accent else primaryText.copy(alpha = 0.25f)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun LivingScenePage(
    config: MiadConfig,
    snapshot: CountdownSnapshot,
    weather: WeatherSnapshot?,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    pillBg: Color,
    pillBorder: Color,
    nowMillis: Long,
    eventNote: String = ""
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val adhkarRepo = remember { AdhkarRepository.getInstance(context) }
    var shuffleTick by remember { mutableIntStateOf(adhkarRepo.readShuffleOffset()) }

    val isArabic = config.isArabic
    val title = CountdownCalculator.applyNumeralStyle(
        if (snapshot.isCelebrationActive) config.celebrationMessage else config.title,
        config.numeralStyle
    )
    val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
    val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
    val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
    val sStr = CountdownCalculator.formatDigits(snapshot.seconds, 2, config.numeralStyle)
    val dhikr = remember(config, snapshot.isCelebrationActive, nowMillis / 60000L, shuffleTick) {
        ThemeQuotes.getDailyDhikr(context, config, snapshot, nowMillis)
    }
    val dhikrText = CountdownCalculator.applyNumeralStyle(dhikr.text(isArabic), config.numeralStyle)
    val dhikrSource = dhikr.source(isArabic)
    val dateStr = CountdownCalculator.formatDate(config.targetEpochMillis, config.language, config.numeralStyle)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (config.showWeather && weather != null) {
            val cityLabel = if (weather.cityName.isNotBlank()) " · ${weather.cityName}" else ""
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(100.dp))
                    .padding(horizontal = 13.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${weather.compactBadge(config.tempUnit, config.numeralStyle)} · ${weather.conditionLabel(isArabic)}$cityLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryText
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = secondaryText,
            textAlign = TextAlign.Center
        )
        if (eventNote.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = eventNote,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }

        // Sleek Horizontal Mini-Timeline Track for Auto Milestones (RTL-aware)
        Spacer(modifier = Modifier.height(8.dp))
        val milestones = listOf(
            Triple(CountdownCalculator.applyNumeralStyle(if (isArabic) "50%" else "50%", config.numeralStyle), snapshot.progress >= 0.5f, false),
            Triple(CountdownCalculator.applyNumeralStyle(if (isArabic) "30 يوم" else "30d", config.numeralStyle), snapshot.days <= 30, false),
            Triple(CountdownCalculator.applyNumeralStyle(if (isArabic) "7 أيام" else "7d", config.numeralStyle), snapshot.days <= 7, false),
            Triple(CountdownCalculator.applyNumeralStyle(if (isArabic) "يوم" else "1d", config.numeralStyle), snapshot.days <= 1, false),
            Triple(if (isArabic) "الوصول" else "Arrival", snapshot.isCelebrationActive, true)
        )
        val reachedCount = milestones.count { it.second }
        val trackFillFraction = when {
            reachedCount <= 0 -> 0f
            reachedCount >= milestones.size -> 1f
            else -> (reachedCount - 1).toFloat() / (milestones.size - 1).toFloat()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                ) {
                    val pad = 18.dp.toPx()
                    val startX = pad
                    val endX = size.width - pad
                    val cy = size.height / 2f
                    val span = (endX - startX).coerceAtLeast(1f)

                    // Subtle base track line
                    drawLine(
                        color = primaryText.copy(alpha = 0.14f),
                        start = Offset(startX, cy),
                        end = Offset(endX, cy),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Glowing reached progress track (RTL grows right-to-left to match Arabic labels)
                    if (trackFillFraction > 0f) {
                        val fillStart = if (isArabic) endX else startX
                        val fillEnd = if (isArabic) endX - span * trackFillFraction else startX + span * trackFillFraction
                        drawLine(
                            color = accent.copy(alpha = 0.85f),
                            start = Offset(fillStart, cy),
                            end = Offset(fillEnd, cy),
                            strokeWidth = 2.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // 5 crisp milestone dots aligned directly above their RTL/LTR labels
                    milestones.forEachIndexed { idx, (_, reached, _) ->
                        val frac = idx.toFloat() / (milestones.size - 1).toFloat()
                        val dx = if (isArabic) endX - span * frac else startX + span * frac
                        if (reached) {
                            drawCircle(
                                color = accent.copy(alpha = 0.28f),
                                radius = 6.dp.toPx(),
                                center = Offset(dx, cy)
                            )
                            drawCircle(
                                color = accent,
                                radius = 3.2.dp.toPx(),
                                center = Offset(dx, cy)
                            )
                        } else {
                            drawCircle(
                                color = primaryText.copy(alpha = 0.28f),
                                radius = 2.6.dp.toPx(),
                                center = Offset(dx, cy)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                milestones.forEach { (label, reached, _) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (reached) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (reached) accent else secondaryText.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Subtle Next Milestone caption
            val nextMilestoneCaption = when {
                snapshot.isCelebrationActive -> null
                snapshot.isReached -> {
                    val elapsed = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
                    val unit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
                    if (isArabic) "مضى $elapsed $unit منذ الموعد" else "$elapsed $unit since arrival"
                }
                snapshot.days > 30 -> {
                    val diffNum = snapshot.days - 30
                    val diff = CountdownCalculator.formatDigits(diffNum, 1, config.numeralStyle)
                    val unit = CountdownCalculator.dayUnitLabel(diffNum, isArabic)
                    val target30 = CountdownCalculator.applyNumeralStyle("30", config.numeralStyle)
                    if (isArabic) "باقي $diff $unit على محطة $target30 يوم" else "$diff $unit until 30-day milestone"
                }
                snapshot.days > 7 -> {
                    val diffNum = snapshot.days - 7
                    val diff = CountdownCalculator.formatDigits(diffNum, 1, config.numeralStyle)
                    val unit = CountdownCalculator.dayUnitLabel(diffNum, isArabic)
                    val target7 = CountdownCalculator.applyNumeralStyle("7", config.numeralStyle)
                    if (isArabic) "باقي $diff $unit على محطة $target7 أيام" else "$diff $unit until 7-day milestone"
                }
                snapshot.days > 1 -> {
                    val diffNum = snapshot.days - 1
                    val diff = CountdownCalculator.formatDigits(diffNum, 1, config.numeralStyle)
                    val unit = CountdownCalculator.dayUnitLabel(diffNum, isArabic)
                    if (isArabic) "باقي $diff $unit على المحطة الأخيرة" else "$diff $unit until final day"
                }
                else -> if (isArabic) "المحطة الأخيرة قبل الوصول" else "Final stretch before arrival"
            }
            if (nextMilestoneCaption != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = nextMilestoneCaption,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        }

        if (snapshot.isCelebrationActive) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(accent.copy(alpha = 0.24f))
                    .border(1.dp, accent, RoundedCornerShape(100.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        PosterCardExporter.sharePosterCard(context, config)
                    }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = primaryText, modifier = Modifier.size(16.dp))
                Text(
                    text = if (isArabic) "مشاركة بطاقة الوصول 🎉" else "Share Arrival Card 🎉",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = primaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(contentAlignment = Alignment.Center) {
            AmbientBreathingAura(
                color = accent,
                modifier = Modifier.size(180.dp),
                minAlpha = 0.06f,
                maxAlpha = 0.16f
            )
            AnimatedNumberText(
                text = daysStr,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 94.sp,
                    lineHeight = 96.sp,
                    fontWeight = if (config.heroBold) FontWeight.Bold else FontWeight.Medium
                ),
                color = primaryText
            )
        }
        Text(
            text = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = accent
        )
        Spacer(modifier = Modifier.height(10.dp))
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
        ) {
            Text(
                text = "$hStr : $mStr : $sStr",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 25.sp,
                    letterSpacing = 1.5.sp
                ),
                color = primaryText
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = dhikrText,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
            color = primaryText.copy(alpha = 0.92f),
            textAlign = TextAlign.Center
        )
        if (dhikrSource.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = dhikrSource,
                style = MaterialTheme.typography.labelMedium,
                color = accent.copy(alpha = 0.90f),
                textAlign = TextAlign.Center
            )
        }
        if (config.customQuote.isBlank() && !snapshot.isCelebrationActive) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(100.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        adhkarRepo.shuffleNext()
                        shuffleTick = adhkarRepo.readShuffleOffset()
                        MiadWidgetProvider.updateAllWidgets(context)
                        app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                    }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isArabic) "ذكر جديد" else "Next Dhikr",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryText.copy(alpha = 0.88f)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "$dateStr  ·  ${CountdownCalculator.smartProgressLabel(config, snapshot)}",
            style = MaterialTheme.typography.labelMedium,
            color = secondaryText.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun MinimalZenPage(
    config: MiadConfig,
    snapshot: CountdownSnapshot,
    primaryText: Color,
    secondaryText: Color,
    accent: Color
) {
    val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
    val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
    val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
    val sStr = CountdownCalculator.formatDigits(snapshot.seconds, 2, config.numeralStyle)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = daysStr,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 136.sp,
                lineHeight = 136.sp,
                fontWeight = FontWeight.Medium
            ),
            color = primaryText
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(2.dp)
                .background(accent.copy(alpha = 0.7f))
        )
        Spacer(modifier = Modifier.height(18.dp))
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
        ) {
            Text(
                text = "$hStr:$mStr:$sStr",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 24.sp,
                    letterSpacing = 2.sp
                ),
                color = secondaryText
            )
        }
    }
}

@Composable
private fun JourneyTimelinePage(
    config: MiadConfig,
    snapshot: CountdownSnapshot,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color
) {
    val isArabic = config.isArabic
    val dayMillis = 24L * 60L * 60L * 1000L
    val now = System.currentTimeMillis()

    val milestones = if (snapshot.isReached && !snapshot.isCelebrationActive) {
        listOf(
            Triple(
                if (isArabic) "يوم الحدث" else "Event Date",
                config.targetEpochMillis,
                true
            ),
            Triple(
                if (isArabic) "مرور 7 أيام" else "1 Week Since",
                config.targetEpochMillis + 7L * dayMillis,
                now >= config.targetEpochMillis + 7L * dayMillis
            ),
            Triple(
                if (isArabic) "مرور 30 يوماً" else "30 Days Since",
                config.targetEpochMillis + 30L * dayMillis,
                now >= config.targetEpochMillis + 30L * dayMillis
            ),
            Triple(
                if (isArabic) "مرور 100 يوم" else "100 Days Since",
                config.targetEpochMillis + 100L * dayMillis,
                now >= config.targetEpochMillis + 100L * dayMillis
            ),
            Triple(
                if (isArabic) "الذكرى السنوية الأولى" else "1 Year Anniversary",
                config.targetEpochMillis + 365L * dayMillis,
                now >= config.targetEpochMillis + 365L * dayMillis
            )
        )
    } else {
        val safeStart = config.startEpochMillis.coerceAtMost(config.targetEpochMillis - dayMillis)
        val span = (config.targetEpochMillis - safeStart).coerceAtLeast(1L)
        listOf(
            Triple(
                if (isArabic) "بداية الرحلة" else "Journey Start",
                safeStart,
                true
            ),
            Triple(
                if (isArabic) "ربع الطريق (25%)" else "Quarter Way (25%)",
                safeStart + (span * 0.25f).toLong(),
                now >= safeStart + (span * 0.25f).toLong()
            ),
            Triple(
                if (isArabic) "منتصف الطريق (50%)" else "Halfway Point (50%)",
                safeStart + (span * 0.50f).toLong(),
                now >= safeStart + (span * 0.50f).toLong()
            ),
            Triple(
                if (isArabic) "الأسبوع الأخير" else "Final Week",
                config.targetEpochMillis - 7L * dayMillis,
                now >= config.targetEpochMillis - 7L * dayMillis
            ),
            Triple(
                if (isArabic) "آخر 24 ساعة" else "Final 24 Hours",
                config.targetEpochMillis - dayMillis,
                now >= config.targetEpochMillis - dayMillis
            ),
            Triple(
                if (isArabic) "يوم الوصول!" else "Arrival Day!",
                config.targetEpochMillis,
                snapshot.isReached
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isArabic) "رحلتك نحو الموعد" else "Your Journey",
            style = MaterialTheme.typography.headlineSmall,
            color = primaryText
        )
        Text(
            text = CountdownCalculator.smartProgressLabel(config, snapshot),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryText
        )
        Spacer(modifier = Modifier.height(4.dp))

        milestones.forEach { (label, epoch, done) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(
                        1.dp,
                        if (done) accent.copy(alpha = 0.5f) else cardBorder,
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (done) accent else secondaryText.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = CountdownCalculator.applyNumeralStyle(label, config.numeralStyle),
                        style = MaterialTheme.typography.titleMedium,
                        color = primaryText
                    )
                    Text(
                        text = CountdownCalculator.formatDate(epoch, config.language, config.numeralStyle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryText
                    )
                }
            }
        }
    }
}
