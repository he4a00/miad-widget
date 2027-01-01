package app.miad.countdown.ui

import android.graphics.RectF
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import app.miad.countdown.data.DhikrCategory
import app.miad.countdown.data.DhikrItem
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.widget.MiadWidgetProvider
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ThemeArtworkRenderer

@Composable
fun AdhkarScreen(
    config: MiadConfig,
    focusReaderRequestId: Int = 0,
    postPrayerAdhkarRequestId: Int = 0,
    embeddedInHub: Boolean = false,
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val repo = remember { AdhkarRepository.getInstance(context) }

    var selectedCategory by remember { mutableStateOf(repo.readCategory()) }
    var shuffleTick by remember { mutableIntStateOf(repo.readShuffleOffset()) }
    var tasbihCount by remember { mutableIntStateOf(repo.readTasbihCount()) }
    var customListVersion by remember { mutableIntStateOf(0) }
    var newDhikrText by remember { mutableStateOf("") }
    var newDhikrSource by remember { mutableStateOf("") }

    val currentDhikr = remember(selectedCategory, shuffleTick, customListVersion) {
        repo.currentDhikr()
    }
    val listItems = remember(selectedCategory, customListVersion) {
        repo.itemsForCategory(selectedCategory)
    }

    val isArabic = config.isArabic
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val dayPhase = remember { ThemeArtworkRenderer.currentDayPhase(context = context) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)
    val cardBg = if (palette.isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.075f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.13f)

    var adhkarTab by remember { mutableIntStateOf(0) } // 0 = Daily & Tasbih, 1 = Morning & Evening Checklist

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                val rect = RectF(0f, 0f, size.width, size.height)
                ThemeArtworkRenderer.drawSurfaceFinish(
                    canvas.nativeCanvas, rect, config.surfaceFinish, palette,
                    config.customAccentArgb ?: palette.defaultAccent, density
                )
                ThemeArtworkRenderer.drawLivingMotif(
                    context, canvas.nativeCanvas, rect, config, palette,
                    config.customAccentArgb ?: palette.defaultAccent,
                    0.5f, density,
                    categoryWorld = ThemeArtworkRenderer.CategoryWorld.ADHKAR
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (embeddedInHub) Modifier else Modifier.statusBarsPadding())
                .navigationBarsPadding()
        ) {
            var showAdhkarStats by remember { mutableStateOf(false) }
            val adhkarStreak = remember(tasbihCount, showAdhkarStats) {
                app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                    .computeSnapshot(app.miad.countdown.data.HabitTrack.ADHKAR).currentStreak
            }
            if (showAdhkarStats) {
                StreakStatsSheetDialog(
                    track = app.miad.countdown.data.HabitTrack.ADHKAR,
                    config = config,
                    accent = accent,
                    onDismiss = { showAdhkarStats = false }
                )
            }

            // Calm top bar: Title badge + Streak + Edit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = if (embeddedInHub) 6.dp else 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "أذكار ومسبحة ميعاد" else "Miad Adhkar & Tasbih",
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StreakBadgePill(
                        streakCount = adhkarStreak,
                        config = config,
                        accent = accent,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        primaryText = primaryText,
                        onClick = { showAdhkarStats = true }
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenStudio()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = primaryText, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // 2-Mode Segmented Pill: الذكر والمسبحة | أذكار الصباح والمساء
            var localAfterPrayerReq by remember { mutableIntStateOf(0) }
            val effectiveAfterPrayerReq = postPrayerAdhkarRequestId + localAfterPrayerReq

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = app.miad.countdown.ui.theme.MiadDesignTokens.ScreenPaddingH, vertical = 4.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to (if (isArabic) "الذكر والمسبحة" else "Dhikr & Tasbih"),
                    1 to (if (isArabic) "أذكار اليوم والصلاة" else "Daily & Prayer")
                ).forEach { (idx, label) ->
                    val selected = adhkarTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                adhkarTab = idx
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) primaryText else secondaryText,
                            maxLines = 1
                        )
                    }
                }
            }

            androidx.compose.runtime.LaunchedEffect(focusReaderRequestId, effectiveAfterPrayerReq) {
                if (focusReaderRequestId > 0 || effectiveAfterPrayerReq > 0) {
                    adhkarTab = 1
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = app.miad.countdown.ui.theme.MiadDesignTokens.ScreenPaddingH,
                        end = app.miad.countdown.ui.theme.MiadDesignTokens.ScreenPaddingH,
                        top = 8.dp,
                        bottom = app.miad.countdown.ui.theme.MiadDesignTokens.DockBottomClearance
                    ),
                verticalArrangement = Arrangement.spacedBy(app.miad.countdown.ui.theme.MiadDesignTokens.SectionSpacing)
            ) {
                if (adhkarTab == 1) {
                    StructuredAdhkarView(
                        config = config,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        autoOpenFocusReader = focusReaderRequestId > 0,
                        requestedPeriod = if (effectiveAfterPrayerReq > 0) app.miad.countdown.data.AdhkarPeriod.AFTER_PRAYER else null,
                        periodRequestId = effectiveAfterPrayerReq
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    return@Column
                }
                // Quick 1-tap shortcut to Post-Prayer Adhkar pack
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            localAfterPrayerReq++
                            adhkarTab = 1
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "أذكار ما بعد الصلاة 🕌" else "Post-Prayer Adhkar 🕌",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = primaryText
                    )
                    Text(
                        text = if (isArabic) "ابدأ الآن ←" else "Open →",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                }

                // 1. Featured Daily Dhikr Card (synced live with Countdown Widget!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isArabic) "ذِكْرُ الْيَوْمِ عَلَى الْوِيدْجِتْ" else "TODAY'S DHIKR ON WIDGET",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = currentDhikr.text(isArabic),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 21.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = primaryText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = currentDhikr.source(isArabic),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NavPill(
                            icon = Icons.Rounded.Shuffle,
                            label = if (isArabic) "ذكر جديد" else "Shuffle",
                            bg = accent.copy(alpha = 0.22f),
                            border = accent.copy(alpha = 0.55f),
                            tint = primaryText,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                shuffleTick = repo.shuffleNext()
                                MiadWidgetProvider.updateAllWidgets(context)
                                app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                            }
                        )
                        NavPill(
                            icon = Icons.Rounded.Share,
                            label = if (isArabic) "مشاركة بطاقة" else "Share Card",
                            bg = cardBg,
                            border = cardBorder,
                            tint = primaryText,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                PosterCardExporter.shareDhikrPosterCard(context, config, currentDhikr)
                            }
                        )
                    }
                }

                // 1b. Offline Daily Quran Ayah + Tafsir & Adjustable Notification Frequency (آية اليوم)
                val ayahRepo = remember { app.miad.countdown.data.QuranAyahRepository.getInstance(context) }
                var ayahTick by remember { mutableIntStateOf(0) }
                val currentAyah = remember(ayahTick) { ayahRepo.currentAyah() }
                var ayahNotifCount by remember { mutableIntStateOf(ayahRepo.readDailyNotificationCount()) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isArabic) "آيَةُ الْيَوْمِ وَتَدَبُّرُهَا" else "AYAH OF THE DAY & TAFSIR",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "﴿ ${currentAyah.textAr} ﴾",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 20.sp,
                            lineHeight = 35.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = primaryText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = currentAyah.reference(isArabic),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = currentAyah.tafsir(isArabic),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = secondaryText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NavPill(
                            icon = Icons.Rounded.Shuffle,
                            label = if (isArabic) "آية أخرى" else "Another Ayah",
                            bg = accent.copy(alpha = 0.22f),
                            border = accent.copy(alpha = 0.55f),
                            tint = primaryText,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ayahRepo.shuffleNext()
                                ayahTick++
                            }
                        )
                        NavPill(
                            icon = Icons.Rounded.Share,
                            label = if (isArabic) "مشاركة آية" else "Share Ayah",
                            bg = cardBg,
                            border = cardBorder,
                            tint = primaryText,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                PosterCardExporter.shareAyahPosterCard(context, config, currentAyah)
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        if (granted) {
                            app.miad.countdown.widget.CompanionAlertScheduler.rescheduleAll(context)
                            android.widget.Toast.makeText(
                                context,
                                if (isArabic) "تم تفعيل إشعارات آية اليوم ✓" else "Daily Ayah notifications enabled ✓",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                if (isArabic) "اسمح بالإشعارات من إعدادات التطبيق" else "Please allow notifications in App Settings",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabic) "إشعارات آية عشوائية يومياً" else "Daily Random Ayah Notifications",
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryText
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(100.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val hasPerm = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
                                        androidx.core.content.ContextCompat.checkSelfPermission(
                                            context,
                                            android.Manifest.permission.POST_NOTIFICATIONS
                                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (!hasPerm && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val sent = app.miad.countdown.receiver.CompanionAlertReceiver.sendTestAyahNotification(context)
                                        android.widget.Toast.makeText(
                                            context,
                                            if (sent) {
                                                if (isArabic) "تم إرسال إشعار تجريبي ✓" else "Test notification sent ✓"
                                            } else {
                                                if (isArabic) "الإشعارات معطّلة من إعدادات الهاتف" else "Notifications blocked in Settings"
                                            },
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isArabic) "تجربة الآن" else "Test Now",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accent
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 1, 2, 3, 5).forEach { freq ->
                            val selected = ayahNotifCount == freq
                            val label = if (freq == 0) {
                                if (isArabic) "إيقاف" else "Off"
                            } else {
                                val fStr = CountdownCalculator.applyNumeralStyle(freq.toString(), config.numeralStyle)
                                if (isArabic) "$fStr×" else "${fStr}x"
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (selected) accent else cardBorder,
                                        RoundedCornerShape(100.dp)
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        ayahNotifCount = freq
                                        ayahRepo.saveDailyNotificationCount(freq)
                                        if (freq > 0 && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                                context,
                                                android.Manifest.permission.POST_NOTIFICATIONS
                                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                            if (!granted) {
                                                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                        app.miad.countdown.widget.CompanionAlertScheduler.rescheduleAll(context)
                                    }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) primaryText else secondaryText
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = app.miad.countdown.widget.CompanionAlertScheduler.formatAyahScheduleLabel(
                            ayahNotifCount, isArabic, config.numeralStyle
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }

                // 2. Calm Digital Tasbih Counter (المسبحة الهادئة)
                var confirmResetTasbih by remember { mutableStateOf(false) }
                var tasbihFocusOpen by remember { mutableStateOf(false) }
                var pendingDeleteItem by remember { mutableStateOf<DhikrItem?>(null) }
                val structuredRepo = remember { app.miad.countdown.data.StructuredAdhkarRepository.getInstance(context) }
                var heatmapVersion by remember { mutableIntStateOf(0) }

                val targetSweep = if (tasbihCount > 0 && tasbihCount % 33 == 0) 360f else 360f * ((tasbihCount % 33) / 33f)
                val animatedSweep by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = targetSweep,
                    label = "tasbih_sweep"
                )
                val is100thPrompt = tasbihCount % 100 == 99
                val isCycleComplete = tasbihCount > 0 && !is100thPrompt && (tasbihCount % 100 == 0 || tasbihCount % 33 == 0)

                if (tasbihFocusOpen) {
                    TasbihFocusDialog(
                        count = tasbihCount,
                        config = config,
                        accent = accent,
                        onIncrement = { targetGoal ->
                            val nextCount = tasbihCount + 1
                            tasbihCount = nextCount
                            repo.saveTasbihCount(nextCount)
                            structuredRepo.recordTasbihActivity()
                            heatmapVersion++
                            val cycleDone = if (targetGoal > 0) (nextCount % targetGoal == 0) else (nextCount % 33 == 0 || nextCount % 100 == 0)
                            app.miad.countdown.data.SensoryAudioEngine.playTasbihClickIfEnabled(context, cycleDone)
                            if (cycleDone) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                        },
                        onUndo = {
                            if (tasbihCount > 0) {
                                val nextCount = (tasbihCount - 1).coerceAtLeast(0)
                                tasbihCount = nextCount
                                repo.saveTasbihCount(nextCount)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                            }
                        },
                        onReset = {
                            if (tasbihCount > 33) {
                                confirmResetTasbih = true
                            } else {
                                tasbihCount = 0
                                repo.saveTasbihCount(0)
                                app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                            }
                        },
                        onDismiss = { tasbihFocusOpen = false }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, if (isCycleComplete || is100thPrompt) accent else cardBorder, RoundedCornerShape(22.dp))
                        .clickable {
                            val nextCount = tasbihCount + 1
                            tasbihCount = nextCount
                            repo.saveTasbihCount(nextCount)
                            structuredRepo.recordTasbihActivity()
                            heatmapVersion++
                            val cycleDone = nextCount % 33 == 0 || nextCount % 100 == 0
                            app.miad.countdown.data.SensoryAudioEngine.playTasbihClickIfEnabled(context, cycleDone)
                            if (cycleDone) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                        }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val tasbihPhase = when (tasbihCount % 100) {
                            in 0..32 -> if (isArabic) "سُبْحَانَ اللَّهِ" else "SubhanAllah"
                            in 33..65 -> if (isArabic) "الْحَمْدُ لِلَّهِ" else "Alhamdulillah"
                            in 66..98 -> if (isArabic) "اللَّهُ أَكْبَرُ" else "Allahu Akbar"
                            else -> if (isArabic) "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ" else "La ilaha illallah (100th)"
                        }
                        Text(
                            text = when {
                                is100thPrompt -> tasbihPhase
                                tasbihCount > 0 && tasbihCount % 100 == 0 ->
                                    if (isArabic) "تقبّل الله · أتممت المئة ✓" else "100 Complete ✓"
                                isCycleComplete ->
                                    if (isArabic) "تقبّل الله · اكتملت الدورة ✓" else "Cycle Complete ✓"
                                else -> tasbihPhase
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (isArabic) "المسبحة الهادئة · اضغط في أي مكان للتسبيح" else "Calm Tasbih · Tap anywhere to count",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (tasbihCount > 33) {
                                            confirmResetTasbih = true
                                        } else {
                                            tasbihCount = 0
                                            repo.saveTasbihCount(0)
                                            app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = secondaryText, modifier = Modifier.size(13.dp))
                                Text(
                                    text = if (isArabic) "تصفير" else "Reset",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secondaryText
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        tasbihFocusOpen = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.OpenInFull, contentDescription = "Focus Tasbih", tint = accent, modifier = Modifier.size(13.dp))
                                Text(
                                    text = if (isArabic) "تركيز" else "Focus",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent
                                )
                            }
                        }
                    }

                    // Animated circular 33-cycle progress ring
                    Box(
                        modifier = Modifier.size(78.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = cardBorder,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = accent,
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = CountdownCalculator.applyNumeralStyle(tasbihCount.toString(), config.numeralStyle),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = primaryText
                        )
                    }
                }

                // 2b. Modern Dark-Glass 30-Day Consistency Heatmap (سجل الاستمرارية)
                val heatmapDays = remember(heatmapVersion) { structuredRepo.readLast30DaysDetailed() }
                val activeDaysCount = heatmapDays.count { it.level > 0 }
                val activeDaysStr = CountdownCalculator.applyNumeralStyle(activeDaysCount.toString(), config.numeralStyle)
                val thirtyStr = CountdownCalculator.applyNumeralStyle("30", config.numeralStyle)
                var selectedHeatmapIdx by remember { mutableStateOf<Int?>(null) }

                val emptyCellBg = if (palette.isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.055f)
                val emptyCellBorder = if (palette.isLight) Color.Black.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.09f)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabic) "سجل الاستمرارية · آخر $thirtyStr يوماً" else "30-Day Consistency",
                            style = MaterialTheme.typography.titleSmall,
                            color = primaryText
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(100.dp))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "$activeDaysStr / $thirtyStr" else "$activeDaysStr/$thirtyStr",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        PosterCardExporter.shareMonthlyReflectionCard(
                                            context = context,
                                            config = config,
                                            activeDays30 = activeDaysCount,
                                            streakDays = structuredRepo.readStreak(),
                                            tasbihTotal = tasbihCount
                                        )
                                    }
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = primaryText, modifier = Modifier.size(12.dp))
                                Text(
                                    text = if (isArabic) "ملخّص" else "Card",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primaryText
                                )
                            }
                        }
                    }

                    // 3 rows x 10 columns recessed dark-glass intensity squares
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        for (rowIdx in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                for (colIdx in 0 until 10) {
                                    val idx = rowIdx * 10 + colIdx
                                    val day = heatmapDays.getOrNull(idx)
                                    val level = day?.level ?: 0
                                    val isToday = idx == 29
                                    val isSelected = selectedHeatmapIdx == idx
                                    val cellColor = when (level) {
                                        0 -> emptyCellBg
                                        1 -> accent.copy(alpha = 0.34f)
                                        2 -> accent.copy(alpha = 0.68f)
                                        else -> accent
                                    }
                                    val cellBorder = when {
                                        isSelected -> primaryText
                                        isToday -> accent.copy(alpha = 0.85f)
                                        level > 0 -> accent.copy(alpha = 0.45f)
                                        else -> emptyCellBorder
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(22.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(cellColor)
                                            .border(
                                                width = if (isSelected || isToday) 1.4.dp else 0.75.dp,
                                                color = cellBorder,
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedHeatmapIdx = if (isSelected) null else idx
                                            }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom row: Tap-a-day tooltip OR compact intensity legend
                    val pickedDay = selectedHeatmapIdx?.let { heatmapDays.getOrNull(it) }
                    if (pickedDay != null) {
                        val dayLabel = when (pickedDay.daysAgo) {
                            0 -> if (isArabic) "اليوم" else "Today"
                            1 -> if (isArabic) "أمس" else "Yesterday"
                            else -> {
                                val n = CountdownCalculator.applyNumeralStyle(pickedDay.daysAgo.toString(), config.numeralStyle)
                                if (isArabic) "منذ $n أيام" else "$n days ago"
                            }
                        }
                        val tags = buildList {
                            if (pickedDay.morningDone) add(if (isArabic) "الصباح ✓" else "Morning ✓")
                            if (pickedDay.eveningDone) add(if (isArabic) "المساء ✓" else "Evening ✓")
                            if (pickedDay.tasbihDone) add(if (isArabic) "تسبيح ✓" else "Tasbih ✓")
                        }
                        val detail = if (tags.isEmpty()) {
                            if (isArabic) "لا يوجد نشاط مسجّل" else "No activity recorded"
                        } else {
                            tags.joinToString(" · ")
                        }
                        Text(
                            text = "$dayLabel — $detail",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "اضغط على أي يوم للتفاصيل" else "Tap any day for details",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "أقل" else "Less",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryText
                                )
                                listOf(emptyCellBg, accent.copy(alpha = 0.34f), accent.copy(alpha = 0.68f), accent).forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(c)
                                            .border(0.5.dp, emptyCellBorder, RoundedCornerShape(3.dp))
                                    )
                                }
                                Text(
                                    text = if (isArabic) "أكثر" else "More",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryText
                                )
                            }
                        }
                    }
                }

                // 3. Category Filter Pills (syncs all 3 Dhikr widgets!)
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
                                .background(if (selected) accent.copy(alpha = 0.25f) else cardBg)
                                .border(1.dp, if (selected) accent else cardBorder, RoundedCornerShape(100.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedCategory = cat
                                    repo.saveCategory(cat)
                                    MiadWidgetProvider.updateAllWidgets(context)
                                    app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                    app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isArabic) cat.labelAr else cat.labelEn,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) primaryText else secondaryText
                            )
                        }
                    }
                }

                // 4. Add Personal Dhikr / Du'aa Form
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isArabic) "أضف ذكراً أو دعاءً خاصاً بك (يندمج مع التدوير)" else "Add your own Du'aa / Dhikr",
                        style = MaterialTheme.typography.labelLarge,
                        color = secondaryText
                    )
                    OutlinedTextField(
                        value = newDhikrText,
                        onValueChange = { newDhikrText = it },
                        label = { Text(if (isArabic) "اكتب الذكر أو الدعاء..." else "Write Du'aa or Dhikr...") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = cardBorder,
                            focusedLabelColor = accent,
                            unfocusedLabelColor = secondaryText,
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            cursorColor = accent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newDhikrSource,
                            onValueChange = { newDhikrSource = it },
                            label = { Text(if (isArabic) "المصدر (اختياري)" else "Source (optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = cardBorder,
                                focusedLabelColor = accent,
                                unfocusedLabelColor = secondaryText,
                                focusedTextColor = primaryText,
                                unfocusedTextColor = primaryText,
                                cursorColor = accent
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent)
                                .clickable {
                                    if (newDhikrText.isNotBlank()) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        repo.addCustomDhikr(newDhikrText, newDhikrSource)
                                        newDhikrText = ""
                                        newDhikrSource = ""
                                        customListVersion += 1
                                        MiadWidgetProvider.updateAllWidgets(context)
                                        app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add", tint = Color(0xFF09090B), modifier = Modifier.size(22.dp))
                        }
                    }
                }

                // 5. Curated & Personal Adhkar List (with helpful empty state for Personal)
                if (listItems.isEmpty() && selectedCategory == DhikrCategory.CUSTOM) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isArabic) "لا توجد أذكار خاصة بعد" else "No personal Adhkar yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = primaryText
                        )
                        Text(
                            text = if (isArabic) "اكتب دعاءك أو ذكرك المفضل في الحقل أعلاه ليظهر هنا وعلى الويدجت" else "Write your favorite Du'aa above to see it here and on your widgets",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        listItems.forEach { item ->
                            DhikrListRow(
                                item = item,
                                isArabic = isArabic,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                onShare = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    PosterCardExporter.shareDhikrPosterCard(context, config, item)
                                },
                                onDelete = if (item.isCustom) {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pendingDeleteItem = item
                                    }
                                } else null
                            )
                        }
                    }
                }

                if (confirmResetTasbih) {
                    MiadConfirmDialog(
                        title = if (isArabic) "تصفير المسبحة؟" else "Reset Tasbih?",
                        message = if (isArabic) "سيتم تصفير العداد الحالي ($tasbihCount)."
                        else "This will reset your current count ($tasbihCount) to zero.",
                        confirmLabel = if (isArabic) "تصفير" else "Reset",
                        cancelLabel = if (isArabic) "إلغاء" else "Cancel",
                        isArabic = isArabic,
                        isDestructive = true,
                        onConfirm = {
                            confirmResetTasbih = false
                            tasbihCount = 0
                            repo.saveTasbihCount(0)
                            app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                        },
                        onDismiss = { confirmResetTasbih = false }
                    )
                }

                val toDelete = pendingDeleteItem
                if (toDelete != null) {
                    MiadConfirmDialog(
                        title = if (isArabic) "حذف الذكر؟" else "Delete Dhikr?",
                        message = toDelete.text(isArabic),
                        confirmLabel = if (isArabic) "حذف" else "Delete",
                        cancelLabel = if (isArabic) "إلغاء" else "Cancel",
                        isArabic = isArabic,
                        isDestructive = true,
                        onConfirm = {
                            pendingDeleteItem = null
                            repo.removeCustomDhikr(toDelete.id)
                            customListVersion += 1
                            MiadWidgetProvider.updateAllWidgets(context)
                            app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                            app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                        },
                        onDismiss = { pendingDeleteItem = null }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun DhikrListRow(
    item: DhikrItem,
    isArabic: Boolean,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    onShare: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = item.text(isArabic),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Medium
            ),
            color = primaryText
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.source(isArabic),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share",
                    tint = secondaryText,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onShare)
                )
                if (onDelete != null) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Delete",
                        tint = secondaryText,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onDelete)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    bg: Color,
    border: Color,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

@Composable
private fun TasbihFocusDialog(
    count: Int,
    config: MiadConfig,
    accent: Color,
    onIncrement: (targetGoal: Int) -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val isArabic = config.isArabic
    val presets = listOf(33, 99, 100, 0) // 0 = infinite
    var targetGoal by remember { mutableIntStateOf(33) }
    val phrases = remember(isArabic) {
        listOf(
            if (isArabic) "سُبْحَانَ اللَّهِ" else "SubhanAllah",
            if (isArabic) "الْحَمْدُ لِلَّهِ" else "Alhamdulillah",
            if (isArabic) "اللَّهُ أَكْبَرُ" else "Allahu Akbar",
            if (isArabic) "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ" else "Astaghfirullah",
            if (isArabic) "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ" else "Salawat",
            if (isArabic) "لَا إِلَٰهَ إِلَّا اللَّهُ" else "La ilaha illallah"
        )
    }
    var selectedPhraseIdx by remember { mutableIntStateOf(0) }

    val progressSweep = if (targetGoal <= 0) {
        360f * ((count % 33) / 33f)
    } else {
        if (count > 0 && count % targetGoal == 0) 360f else 360f * ((count % targetGoal).toFloat() / targetGoal.toFloat())
    }
    val animatedSweep by androidx.compose.animation.core.animateFloatAsState(
        targetValue = progressSweep,
        label = "tasbih_focus_sweep"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        // Hardware Volume Up & Volume Down = +1 while Focus Tasbih is open!
        VolumeKeyCounterEffect(enabled = true) {
            onIncrement(targetGoal)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF7080B12))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onIncrement(targetGoal)
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 36.dp)
        ) {
            // Top bar: Title + Volume hint + Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isArabic) "المسبحة الهادئة" else "Calm Tasbih Focus",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = if (isArabic) "اضغط في أي مكان أو استخدم أزرار الصوت (+١)"
                        else "Tap anywhere or press Volume Up/Down (+1)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            // Center: Phrase + Giant Calm Progress Ring
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Text(
                    text = phrases[selectedPhraseIdx],
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier.size(224.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.10f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = CountdownCalculator.applyNumeralStyle(count.toString(), config.numeralStyle),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                        if (targetGoal > 0) {
                            val inCycle = if (count > 0 && count % targetGoal == 0) targetGoal else (count % targetGoal)
                            val cycleText = CountdownCalculator.applyNumeralStyle("$inCycle / $targetGoal", config.numeralStyle)
                            Text(
                                text = cycleText,
                                style = MaterialTheme.typography.labelLarge,
                                color = accent.copy(alpha = 0.85f)
                            )
                        } else {
                            Text(
                                text = "∞",
                                style = MaterialTheme.typography.titleMedium,
                                color = accent.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                // Target Goal Presets (33 / 99 / 100 / ∞)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    presets.forEach { preset ->
                        val active = targetGoal == preset
                        val label = if (preset == 0) "∞" else CountdownCalculator.applyNumeralStyle(preset.toString(), config.numeralStyle)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (active) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(100.dp))
                                .clickable { targetGoal = preset }
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (active) accent else Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            // Bottom Controls: Quick Phrase Picker + Undo (-1) & Reset
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    phrases.forEachIndexed { idx, phrase ->
                        val active = idx == selectedPhraseIdx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                                .clickable { selectedPhraseIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = phrase,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) Color.White else Color.White.copy(alpha = 0.68f),
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(100.dp))
                            .clickable(enabled = count > 0, onClick = onUndo)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (count > 0) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isArabic) "تراجع (-١)" else "Undo (-1)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (count > 0) Color.White else Color.White.copy(alpha = 0.3f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(100.dp))
                            .clickable(onClick = onReset)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isArabic) "تصفير" else "Reset",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}
