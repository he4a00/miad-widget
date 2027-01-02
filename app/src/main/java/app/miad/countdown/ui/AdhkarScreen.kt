package app.miad.countdown.ui

import android.graphics.RectF
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.BlessedMomentTag
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.DhikrCategory
import app.miad.countdown.data.DhikrItem
import app.miad.countdown.data.DuaVaultRepository
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.StructuredAdhkarRepository
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.data.WeatherSunnahDua
import app.miad.countdown.widget.MiadWidgetProvider
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ThemeArtworkRenderer

@Composable
fun AdhkarScreen(
    config: MiadConfig,
    focusReaderRequestId: Int = 0,
    postPrayerAdhkarRequestId: Int = 0,
    openDuaVaultRequestId: Int = 0,
    embeddedInHub: Boolean = false,
    externalOpenAlerts: Boolean = false,
    onExternalAlertsHandled: () -> Unit = {},
    onAyahNotifCountChanged: (Int) -> Unit = {},
    onActivityUpdated: () -> Unit = {},
    onScrollStateChanged: (Boolean) -> Unit = {},
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val repo = remember { AdhkarRepository.getInstance(context) }
    val ayahRepo = remember { app.miad.countdown.data.QuranAyahRepository.getInstance(context) }
    val structuredRepo = remember { StructuredAdhkarRepository.getInstance(context) }
    val duaVaultRepo = remember { DuaVaultRepository.getInstance(context) }
    val weatherRepo = remember { WeatherRepository.getInstance(context) }

    var selectedCategory by remember { mutableStateOf(repo.readCategory()) }
    var shuffleTick by remember { mutableIntStateOf(repo.readShuffleOffset()) }
    var tasbihCount by remember { mutableIntStateOf(repo.readTasbihCount()) }
    var customListVersion by remember { mutableIntStateOf(0) }
    var newDhikrText by remember { mutableStateOf("") }
    var newDhikrSource by remember { mutableStateOf("") }
    var ayahTick by remember { mutableIntStateOf(0) }
    var ayahNotifCount by remember { mutableIntStateOf(ayahRepo.readDailyNotificationCount()) }
    var showAyahAlertDialog by remember { mutableStateOf(false) }
    var confirmResetTasbih by remember { mutableStateOf(false) }
    var tasbihFocusOpen by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<DhikrItem?>(null) }
    var heatmapVersion by remember { mutableIntStateOf(0) }
    var selectedHeatmapIdx by remember { mutableStateOf<Int?>(null) }
    var headerScrolled by remember { mutableStateOf(false) }
    var duaVaultVersion by remember { mutableIntStateOf(0) }
    var showDuaVaultDialog by remember { mutableStateOf(false) }
    var duaVaultInitialTag by remember { mutableStateOf<BlessedMomentTag?>(null) }
    var showWeatherSunnahDialog by remember { mutableStateOf(false) }

    LaunchedEffect(externalOpenAlerts) {
        if (externalOpenAlerts) {
            showAyahAlertDialog = true
            onExternalAlertsHandled()
        }
    }

    val currentDhikr = remember(selectedCategory, shuffleTick, customListVersion) {
        repo.currentDhikr()
    }
    val listItems = remember(selectedCategory, customListVersion) {
        repo.itemsForCategory(selectedCategory)
    }
    val currentAyah = remember(ayahTick) { ayahRepo.currentAyah() }
    val personalDuas = remember(duaVaultVersion) { duaVaultRepo.readAll() }
    val vaultBiometricLocked = remember(duaVaultVersion) { duaVaultRepo.isBiometricLockEnabled() }
    val activeBlessedMoment = remember(duaVaultVersion) { duaVaultRepo.detectActiveBlessedMoment(context) }
    val cachedWeatherReport = remember(duaVaultVersion) {
        runCatching { weatherRepo.readCachedReport() }.getOrNull()
    }
    val activeWeatherDuas = remember(cachedWeatherReport) {
        StructuredAdhkarRepository.resolveActiveWeatherSunnahDuas(cachedWeatherReport)
    }

    val isArabic = config.isArabic
    fun openDuaVault(initialTag: BlessedMomentTag? = null) {
        authenticateDuaVaultIfNeeded(context, isArabic) {
            duaVaultInitialTag = initialTag
            showDuaVaultDialog = true
        }
    }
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
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.62f) else Color(0xFF0E131F).copy(alpha = 0.54f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.15f)
    val specularTop = if (palette.isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)
    val specularBottom = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.06f)

    // 0 = Today & Tasbih, 1 = Daily & Prayer, 2 = Library
    var adhkarTab by remember { mutableIntStateOf(0) }
    var localAfterPrayerReq by remember { mutableIntStateOf(0) }
    val effectiveAfterPrayerReq = postPrayerAdhkarRequestId + localAfterPrayerReq

    LaunchedEffect(openDuaVaultRequestId) {
        if (openDuaVaultRequestId > 0) {
            adhkarTab = 0
            val rainTag = if (duaVaultRepo.isActiveRainBlessedMoment(context)) {
                BlessedMomentTag.RAIN
            } else {
                duaVaultRepo.detectActiveBlessedMoment(context)
            }
            openDuaVault(rainTag)
        }
    }

    LaunchedEffect(focusReaderRequestId, effectiveAfterPrayerReq) {
        if (focusReaderRequestId > 0 || effectiveAfterPrayerReq > 0) {
            adhkarTab = 1
        }
    }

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (embeddedInHub) Modifier
                else Modifier.background(Brush.verticalGradient(listOf(topBg, bottomBg)))
            )
    ) {
        if (!embeddedInHub) {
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
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            if (!embeddedInHub) {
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

                MiadScrollAwareHeader(
                    isScrolled = headerScrolled,
                    isLight = palette.isLight
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(cardBg)
                                .border(
                                    1.dp,
                                    Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                    RoundedCornerShape(100.dp)
                                )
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
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                        CircleShape
                                    )
                                    .miadPressable { showAyahAlertDialog = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Notifications,
                                    contentDescription = if (isArabic) "إشعارات آية اليوم" else "Ayah Alerts",
                                    tint = if (ayahNotifCount > 0) accent else primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                        CircleShape
                                    )
                                    .miadPressable { onOpenStudio() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = if (isArabic) "تخصيص" else "Edit",
                                    tint = primaryText,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3-Tab Focused Segmented Switcher: اليوم والمسبحة | أذكار اليوم والصلاة | المكتبة
            val tabItems = remember(isArabic) {
                listOf(
                    Triple(0, if (isArabic) "اليوم والمسبحة" else "Today & Tasbih", if (isArabic) 1.06f else 1.12f),
                    Triple(1, if (isArabic) "أذكار اليوم والصلاة" else "Daily & Prayer", if (isArabic) 1.24f else 1.10f),
                    Triple(2, if (isArabic) "المكتبة" else "Library", if (isArabic) 0.70f else 0.78f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(cardBg)
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(specularTop, specularBottom)),
                        RoundedCornerShape(100.dp)
                    )
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabItems.forEach { (idx, label, weight) ->
                    val selected = adhkarTab == idx
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(100.dp)
                            )
                            .miadPressable { adhkarTab = idx }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) primaryText else secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = adhkarTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "adhkar_tab_transition"
            ) { activeTab ->
                val scrollState = rememberScrollState()
                val isTabScrolled by remember { derivedStateOf { scrollState.value > 12 } }
                LaunchedEffect(isTabScrolled) {
                    headerScrolled = isTabScrolled
                    onScrollStateChanged(isTabScrolled)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = 8.dp,
                            bottom = app.miad.countdown.ui.theme.MiadDesignTokens.DockBottomClearance
                        ),
                    verticalArrangement = Arrangement.spacedBy(app.miad.countdown.ui.theme.MiadDesignTokens.SectionSpacing)
                ) {
                    when (activeTab) {
                        0 -> {
                            // Luminous golden Blessed-Time Surfacing Banner (Friday Hour / Pre-Iftar / Last Third / Rain fallback)
                            val showStandaloneBlessedBanner = activeBlessedMoment != null &&
                                personalDuas.isNotEmpty() &&
                                !(activeBlessedMoment == BlessedMomentTag.RAIN && activeWeatherDuas.isNotEmpty())
                            if (showStandaloneBlessedBanner && activeBlessedMoment != null) {
                                val matchingUnanswered = if (activeBlessedMoment == BlessedMomentTag.RAIN) {
                                    personalDuas.count {
                                        !it.isAnswered && (it.tag == BlessedMomentTag.RAIN || it.tag == BlessedMomentTag.GENERAL)
                                    }
                                } else {
                                    personalDuas.count { !it.isAnswered && it.tag == activeBlessedMoment }
                                }
                                val unansweredTotal = personalDuas.count { !it.isAnswered }
                                val displayCount = when {
                                    matchingUnanswered > 0 -> matchingUnanswered
                                    unansweredTotal > 0 -> unansweredTotal
                                    else -> personalDuas.size
                                }
                                val countStr = CountdownCalculator.applyNumeralStyle(
                                    displayCount.toString(),
                                    config.numeralStyle
                                )
                                val bannerHeadline = when (activeBlessedMoment) {
                                    BlessedMomentTag.FRIDAY_HOUR -> if (isArabic) {
                                        "✨ ساعة إجابة الآن · لديك $countStr أدعية محفوظة ←"
                                    } else {
                                        "✨ Friday Hour of Istijaba · $countStr saved Du'as →"
                                    }
                                    BlessedMomentTag.PRE_IFTAR -> if (isArabic) {
                                        "✨ وقت الدعاء قبل الإفطار · لديك $countStr أدعية محفوظة ←"
                                    } else {
                                        "✨ Pre-Iftar Blessed Hour · $countStr saved Du'as →"
                                    }
                                    BlessedMomentTag.LAST_THIRD -> if (isArabic) {
                                        "✨ الثلث الأخير الآن · لديك $countStr أدعية محفوظة ←"
                                    } else {
                                        "✨ Last Third of Night · $countStr saved Du'as →"
                                    }
                                    BlessedMomentTag.RAIN -> if (isArabic) {
                                        "🌧 وقت نزول المطر الآن · لديك $countStr أدعية محفوظة ←"
                                    } else {
                                        "🌧 Rainfall Blessed Moment · $countStr saved Du'as →"
                                    }
                                    else -> if (isArabic) {
                                        "✨ وقت مبارك للدعاء · لديك $countStr أدعية محفوظة ←"
                                    } else {
                                        "✨ Blessed Time for Du'a · $countStr saved Du'as →"
                                    }
                                }
                                val gold = MiadStudioGold
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .miadPressable { openDuaVault(activeBlessedMoment) }
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    gold.copy(alpha = if (palette.isLight) 0.28f else 0.24f),
                                                    gold.copy(alpha = if (palette.isLight) 0.14f else 0.10f)
                                                )
                                            )
                                        )
                                        .border(
                                            1.2.dp,
                                            Brush.verticalGradient(
                                                listOf(gold.copy(alpha = 0.82f), gold.copy(alpha = 0.30f))
                                            ),
                                            RoundedCornerShape(22.dp)
                                        )
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = bannerHeadline,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (palette.isLight) Color(0xFF4A3510) else Color(0xFFFDF3DC)
                                        )
                                        Text(
                                            text = if (isArabic) {
                                                "افتح خزنة الدعاء · ${activeBlessedMoment.labelAr}"
                                            } else {
                                                "Open Du'a Vault · ${activeBlessedMoment.labelEn}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (palette.isLight) Color(0xFF705320) else gold
                                        )
                                    }
                                    if (vaultBiometricLocked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (palette.isLight) Color(0xFF705320) else gold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Serene frosted Weather Sunnah Du'a Card (shown ONLY during active rain/thunder/strong wind)
                            if (activeWeatherDuas.isNotEmpty()) {
                                WeatherSunnahDuaCard(
                                    duas = activeWeatherDuas,
                                    cityName = cachedWeatherReport?.cityName?.takeIf { it.isNotBlank() },
                                    isLight = palette.isLight,
                                    isArabic = isArabic,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    accent = accent,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    vaultBiometricLocked = vaultBiometricLocked,
                                    onOpenDuaVault = { openDuaVault(BlessedMomentTag.RAIN) },
                                    onShareDua = { dua ->
                                        shareWeatherSunnahCard(dua = dua, isArabic = isArabic)
                                    }
                                )
                            }

                            // Quick 1-tap shortcut to Post-Prayer Adhkar pack
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .miadPressable {
                                        localAfterPrayerReq++
                                        adhkarTab = 1
                                    }
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(
                                            listOf(accent.copy(alpha = 0.58f), accent.copy(alpha = 0.22f))
                                        ),
                                        RoundedCornerShape(22.dp)
                                    )
                                    .padding(horizontal = 18.dp, vertical = 13.dp),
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

                            // 1. Featured Daily Dhikr Card (synced live with Countdown Widget)
                            MiadGlassCard(
                                isLight = palette.isLight,
                                cornerRadius = 22.dp,
                                contentPaddingHorizontal = 20.dp,
                                contentPaddingVertical = 20.dp
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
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
                                                PosterCardExporter.shareDhikrPosterCard(context, config, currentDhikr)
                                            }
                                        )
                                    }
                                }
                            }

                            // 2. Offline Daily Quran Ayah + Tafsir (clean card; alerts live in 🔔 dialog)
                            MiadGlassCard(
                                isLight = palette.isLight,
                                cornerRadius = 22.dp,
                                contentPaddingHorizontal = 20.dp,
                                contentPaddingVertical = 18.dp
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Spacer(modifier = Modifier.size(40.dp))
                                        Text(
                                            text = if (isArabic) "آيَةُ الْيَوْمِ وَتَدَبُّرُهَا" else "AYAH OF THE DAY & TAFSIR",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = secondaryText,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (ayahNotifCount > 0) accent.copy(alpha = 0.18f)
                                                    else cardBg
                                                )
                                                .border(
                                                    1.dp,
                                                    if (ayahNotifCount > 0) accent.copy(alpha = 0.50f) else cardBorder,
                                                    CircleShape
                                                )
                                                .miadPressable { showAyahAlertDialog = true },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Notifications,
                                                contentDescription = if (isArabic) "إشعارات آية اليوم" else "Ayah Notification Alerts",
                                                tint = if (ayahNotifCount > 0) accent else primaryText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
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
                                                PosterCardExporter.shareAyahPosterCard(context, config, currentAyah)
                                            }
                                        )
                                    }
                                }
                            }

                            // 3. Calm Digital Tasbih Counter (with AnimatedNumberText & AmbientBreathingAura)
                            val targetSweep = if (tasbihCount > 0 && tasbihCount % 33 == 0) 360f else 360f * ((tasbihCount % 33) / 33f)
                            val animatedSweep by animateFloatAsState(
                                targetValue = targetSweep,
                                label = "tasbih_sweep"
                            )
                            val is100thPrompt = tasbihCount % 100 == 99
                            val isCycleComplete = tasbihCount > 0 && !is100thPrompt && (tasbihCount % 100 == 0 || tasbihCount % 33 == 0)
                            val tasbihTopEdge = if (isCycleComplete || is100thPrompt) accent.copy(alpha = 0.65f) else specularTop
                            val tasbihBottomEdge = if (isCycleComplete || is100thPrompt) accent.copy(alpha = 0.25f) else specularBottom

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .miadPressable(
                                        scaleDown = 0.985f,
                                        hapticType = null
                                    ) {
                                        val nextCount = tasbihCount + 1
                                        tasbihCount = nextCount
                                        repo.saveTasbihCount(nextCount)
                                        structuredRepo.recordTasbihActivity()
                                        heatmapVersion++
                                        onActivityUpdated()
                                        val cycleDone = nextCount % 33 == 0 || nextCount % 100 == 0
                                        app.miad.countdown.data.SensoryAudioEngine.playTasbihClickIfEnabled(context, cycleDone)
                                        if (cycleDone) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                    }
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(listOf(tasbihTopEdge, tasbihBottomEdge)),
                                        RoundedCornerShape(22.dp)
                                    )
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
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .heightIn(min = 38.dp)
                                                .clip(RoundedCornerShape(100.dp))
                                                .background(cardBg)
                                                .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                                                .miadPressable {
                                                    if (tasbihCount > 33) {
                                                        confirmResetTasbih = true
                                                    } else {
                                                        tasbihCount = 0
                                                        repo.saveTasbihCount(0)
                                                        app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = secondaryText, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = if (isArabic) "تصفير" else "Reset",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = secondaryText
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .heightIn(min = 38.dp)
                                                .clip(RoundedCornerShape(100.dp))
                                                .background(accent.copy(alpha = 0.16f))
                                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                                                .miadPressable { tasbihFocusOpen = true }
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Rounded.OpenInFull, contentDescription = "Focus Tasbih", tint = accent, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = if (isArabic) "تركيز" else "Focus",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = accent
                                            )
                                        }
                                    }
                                }

                                // Animated circular 33-cycle progress ring with AmbientBreathingAura & AnimatedNumberText
                                Box(
                                    modifier = Modifier.size(88.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AmbientBreathingAura(
                                        color = accent,
                                        modifier = Modifier.size(88.dp),
                                        minAlpha = if (isCycleComplete || is100thPrompt) 0.16f else 0.08f,
                                        maxAlpha = if (isCycleComplete || is100thPrompt) 0.34f else 0.22f
                                    )
                                    Canvas(modifier = Modifier.size(76.dp)) {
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
                                    AnimatedNumberText(
                                        text = CountdownCalculator.applyNumeralStyle(tasbihCount.toString(), config.numeralStyle),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 23.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = primaryText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            // 4. Modern Dark-Glass 30-Day Consistency Heatmap (سجل الاستمرارية)
                            val heatmapDays = remember(heatmapVersion) { structuredRepo.readLast30DaysDetailed() }
                            val activeDaysCount = heatmapDays.count { it.level > 0 }
                            val activeDaysStr = CountdownCalculator.applyNumeralStyle(activeDaysCount.toString(), config.numeralStyle)
                            val thirtyStr = CountdownCalculator.applyNumeralStyle("30", config.numeralStyle)
                            val emptyCellBg = if (palette.isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.055f)
                            val emptyCellBorder = if (palette.isLight) Color.Black.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.09f)

                            MiadGlassCard(
                                isLight = palette.isLight,
                                cornerRadius = 22.dp,
                                contentPaddingHorizontal = 18.dp,
                                contentPaddingVertical = 18.dp
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isArabic) "سجل الاستمرارية · آخر $thirtyStr يوماً" else "30-Day Consistency",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = primaryText,
                                            modifier = Modifier.weight(1f)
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
                                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = if (isArabic) "$activeDaysStr / $thirtyStr" else "$activeDaysStr/$thirtyStr",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = accent
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .heightIn(min = 36.dp)
                                                    .clip(RoundedCornerShape(100.dp))
                                                    .background(cardBg)
                                                    .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                                                    .miadPressable {
                                                        PosterCardExporter.shareMonthlyReflectionCard(
                                                            context = context,
                                                            config = config,
                                                            activeDays30 = activeDaysCount,
                                                            streakDays = structuredRepo.readStreak(),
                                                            tasbihTotal = tasbihCount
                                                        )
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.Share, contentDescription = null, tint = primaryText, modifier = Modifier.size(13.dp))
                                                Text(
                                                    text = if (isArabic) "ملخّص" else "Card",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
                                                            .miadPressable(scaleDown = 0.92f) {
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
                            }
                        }

                        1 -> {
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
                        }

                        else -> {
                            // Tab 2: Library — Pinned Specular Personal Du'a Vault Hero Card
                            val gold = MiadStudioGold
                            val totalDuasCount = personalDuas.size
                            val answeredDuasCount = personalDuas.count { it.isAnswered }
                            val totalStr = CountdownCalculator.applyNumeralStyle(totalDuasCount.toString(), config.numeralStyle)
                            val answeredStr = CountdownCalculator.applyNumeralStyle(answeredDuasCount.toString(), config.numeralStyle)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .miadPressable { openDuaVault(null) }
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            if (palette.isLight) {
                                                listOf(
                                                    Color.White.copy(alpha = 0.78f),
                                                    gold.copy(alpha = 0.16f)
                                                )
                                            } else {
                                                listOf(
                                                    Color(0xFF131927).copy(alpha = 0.86f),
                                                    gold.copy(alpha = 0.16f)
                                                )
                                            }
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(gold.copy(alpha = 0.74f), gold.copy(alpha = 0.22f))
                                        ),
                                        shape = RoundedCornerShape(22.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 15.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(gold.copy(alpha = 0.18f))
                                        .border(1.dp, gold.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (vaultBiometricLocked) Icons.Rounded.Lock else Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (palette.isLight) Color(0xFF8A6728) else gold,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isArabic) "خزنة الدعاء" else "My Du'a Vault",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = primaryText
                                        )
                                        if (vaultBiometricLocked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = if (isArabic) "مقفلة بالبصمة" else "Biometric Locked",
                                                tint = if (palette.isLight) Color(0xFF8A6728) else gold,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (totalDuasCount == 0) {
                                            if (isArabic) "احفظ أدعيتك الخاصة وتابع ما استُجيب منها"
                                            else "Save private Du'as & track answered blessings"
                                        } else {
                                            if (isArabic) "$totalStr دعاء محفوظ · $answeredStr استُجيب ✓"
                                            else "$totalStr saved · $answeredStr answered ✓"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = secondaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(gold.copy(alpha = if (palette.isLight) 0.24f else 0.20f))
                                        .border(1.dp, gold.copy(alpha = 0.52f), RoundedCornerShape(100.dp))
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "افتح ←" else "Open →",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (palette.isLight) Color(0xFF6B4D18) else gold
                                    )
                                }
                            }

                            // Calm Weather Sunnah Du'as Library Entry Card (browsable anytime without cluttering Tab 0)
                            val weatherSunnahCountStr = CountdownCalculator.applyNumeralStyle(
                                StructuredAdhkarRepository.allWeatherSunnahDuas().size.toString(),
                                config.numeralStyle
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .miadPressable { showWeatherSunnahDialog = true }
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(cardBg)
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                        shape = RoundedCornerShape(22.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.16f))
                                        .border(1.dp, accent.copy(alpha = 0.42f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cloud,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "سنن المطر والرياح والرعد" else "Weather Sunnah Du'as",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = primaryText
                                    )
                                    Text(
                                        text = if (isArabic) {
                                            "$weatherSunnahCountStr أدعية نبوية مأثورة عند تغيّر الأحوال الجوية"
                                        } else {
                                            "$weatherSunnahCountStr authentic Prophetic du'as for rain, thunder & wind"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = secondaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(100.dp))
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "تصفّح ←" else "Browse →",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                            }

                            // Category Filter Pills + Add Custom Dhikr + Curated & Personal List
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
                                            .heightIn(min = 38.dp)
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(if (selected) accent.copy(alpha = 0.25f) else cardBg)
                                            .border(1.dp, if (selected) accent else cardBorder, RoundedCornerShape(100.dp))
                                            .miadPressable {
                                                selectedCategory = cat
                                                repo.saveCategory(cat)
                                                MiadWidgetProvider.updateAllWidgets(context)
                                                app.miad.countdown.widget.MiadAdhkarWidgetProvider.updateAllWidgets(context)
                                                app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isArabic) cat.labelAr else cat.labelEn,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) primaryText else secondaryText
                                        )
                                    }
                                }
                            }

                            // Add Personal Dhikr / Du'aa Form
                            MiadGlassCard(
                                isLight = palette.isLight,
                                cornerRadius = 22.dp,
                                contentPaddingHorizontal = 16.dp,
                                contentPaddingVertical = 16.dp
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                        shape = RoundedCornerShape(14.dp)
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
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(accent)
                                                .miadPressable {
                                                    if (newDhikrText.isNotBlank()) {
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
                            }

                            // Curated & Personal Adhkar List
                            if (listItems.isEmpty() && selectedCategory == DhikrCategory.CUSTOM) {
                                MiadGlassCard(
                                    isLight = palette.isLight,
                                    cornerRadius = 22.dp,
                                    contentPaddingHorizontal = 22.dp,
                                    contentPaddingVertical = 22.dp
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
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
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listItems.forEach { item ->
                                        DhikrListRow(
                                            item = item,
                                            isLight = palette.isLight,
                                            isArabic = isArabic,
                                            primaryText = primaryText,
                                            secondaryText = secondaryText,
                                            accent = accent,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder,
                                            onShare = {
                                                PosterCardExporter.shareDhikrPosterCard(context, config, item)
                                            },
                                            onDelete = if (item.isCustom) {
                                                { pendingDeleteItem = item }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    // Ayah Notification Frequency Alert Dialog (MiadStudioDialog)
    if (showAyahAlertDialog) {
        val scheduleSubtitle = app.miad.countdown.widget.CompanionAlertScheduler.formatAyahScheduleLabel(
            ayahNotifCount, isArabic, config.numeralStyle
        )
        MiadStudioDialog(
            title = if (isArabic) "إشعارات آية اليوم" else "Daily Ayah Alerts",
            subtitle = scheduleSubtitle,
            isArabic = isArabic,
            accent = accent,
            onDismiss = { showAyahAlertDialog = false },
            footer = {
                MiadStudioPrimaryButton(
                    label = if (isArabic) "تم" else "Done",
                    onClick = { showAyahAlertDialog = false },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            MiadStudioSectionLabel(
                text = if (isArabic) "عدد الإشعارات العشوائية يومياً" else "Daily Random Ayah Frequency"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0, 1, 2, 3, 5).forEach { freq ->
                    val label = if (freq == 0) {
                        if (isArabic) "إيقاف" else "Off"
                    } else {
                        val fStr = CountdownCalculator.applyNumeralStyle(freq.toString(), config.numeralStyle)
                        if (isArabic) "$fStr×" else "${fStr}x"
                    }
                    MiadStudioPill(
                        label = label,
                        selected = ayahNotifCount == freq,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            ayahNotifCount = freq
                            ayahRepo.saveDailyNotificationCount(freq)
                            onAyahNotifCountChanged(freq)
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
                    )
                }
            }

            MiadStudioSecondaryButton(
                label = if (isArabic) "تجربة إشعار الآية ▶" else "Test Ayah Notification ▶",
                accent = accent,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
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
            )
        }
    }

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
                onActivityUpdated()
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

    if (showDuaVaultDialog) {
        DuaVaultDialog(
            config = config,
            accent = accent,
            initialTagFilter = duaVaultInitialTag,
            onVaultChanged = { duaVaultVersion++ },
            onDismiss = { showDuaVaultDialog = false }
        )
    }

    if (showWeatherSunnahDialog) {
        WeatherSunnahLibraryDialog(
            isArabic = isArabic,
            accent = accent,
            activeIds = activeWeatherDuas.map { it.id }.toSet(),
            onOpenDuaVault = {
                showWeatherSunnahDialog = false
                openDuaVault(BlessedMomentTag.RAIN)
            },
            onShareDua = { dua ->
                shareWeatherSunnahCard(dua = dua, isArabic = isArabic)
            },
            onDismiss = { showWeatherSunnahDialog = false }
        )
    }
}

private fun shareWeatherSunnahCard(
    dua: WeatherSunnahDua,
    isArabic: Boolean
) {
    PosterCardExporter.openEditorialPreview(
        fileName = "miad_sunnah_${dua.id}.png",
        chooserTitle = if (isArabic) "مشاركة بطاقة سنة نبوية" else "Share Sunnah Du'a Card",
        eyebrow = if (isArabic) {
            "${dua.titleAr} · سنة نبوية"
        } else {
            "${dua.title(false).uppercase()} · SUNNAH"
        },
        bodyText = dua.arabicText,
        reference = dua.source(isArabic),
        footnote = if (dua.isBlessedRainMoment) {
            if (isArabic) "وقت نزول المطر من أوقات إجابة الدعاء"
            else "Rainfall is a blessed moment for accepted Du'a"
        } else {
            null
        },
        footerBrand = if (isArabic) "ميعاد · سنن الأحوال الجوية" else "Miad · Weather Sunnah",
        isArabic = isArabic,
        bodyFontSize = 52f
    )
}

@Composable
private fun WeatherSunnahDuaCard(
    duas: List<WeatherSunnahDua>,
    cityName: String?,
    isLight: Boolean,
    isArabic: Boolean,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    vaultBiometricLocked: Boolean,
    onOpenDuaVault: () -> Unit,
    onShareDua: (WeatherSunnahDua) -> Unit
) {
    var selectedIdx by remember(duas) { mutableIntStateOf(0) }
    val activeDua = duas.getOrNull(selectedIdx) ?: duas.firstOrNull() ?: return
    val gold = MiadStudioGold
    val hasRainMoment = activeDua.isBlessedRainMoment || duas.any { it.isBlessedRainMoment }
    val badgeAccent = if (activeDua.isBlessedRainMoment) gold else accent
    val topEdge = if (hasRainMoment) gold.copy(alpha = 0.68f) else accent.copy(alpha = 0.56f)
    val bottomEdge = if (hasRainMoment) gold.copy(alpha = 0.18f) else accent.copy(alpha = 0.16f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    if (isLight) {
                        listOf(
                            Color.White.copy(alpha = 0.80f),
                            badgeAccent.copy(alpha = 0.10f)
                        )
                    } else {
                        listOf(
                            Color(0xFF111827).copy(alpha = 0.82f),
                            Color(0xFF0E131F).copy(alpha = 0.66f)
                        )
                    }
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(topEdge, bottomEdge)),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active weather badge row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(badgeAccent.copy(alpha = if (isLight) 0.20f else 0.16f))
                    .border(0.9.dp, badgeAccent.copy(alpha = 0.50f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 11.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isArabic) {
                        "${activeDua.glyph()} ${activeDua.conditionAr} · سنة نبوية"
                    } else {
                        "${activeDua.glyph()} ${activeDua.condition(false)} · Sunnah"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isLight && activeDua.isBlessedRainMoment) Color(0xFF6B4D18) else badgeAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!cityName.isNullOrBlank()) {
                Text(
                    text = cityName,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Switcher pills when multiple weather Sunnah du'as apply simultaneously (e.g. storm + rain / wind)
        if (duas.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                duas.forEachIndexed { idx, dua ->
                    val selected = idx == selectedIdx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (selected) badgeAccent.copy(alpha = 0.22f) else cardBg)
                            .border(
                                width = 0.9.dp,
                                color = if (selected) badgeAccent.copy(alpha = 0.60f) else cardBorder,
                                shape = RoundedCornerShape(100.dp)
                            )
                            .miadPressable { selectedIdx = idx }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${dua.glyph()} ${dua.title(isArabic)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) primaryText else secondaryText,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Title + Authentic Arabic Du'a Text + Source Attribution
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = activeDua.title(isArabic),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = secondaryText,
                textAlign = TextAlign.Center
            )
            Text(
                text = activeDua.arabicText,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 20.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = primaryText,
                textAlign = TextAlign.Center
            )
            Text(
                text = activeDua.source(isArabic),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isLight && activeDua.isBlessedRainMoment) Color(0xFF7A591E) else badgeAccent,
                textAlign = TextAlign.Center
            )
        }

        // Action pills: 1-tap gold Rain Blessed Moment pill + Quick Share Card
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasRainMoment) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    gold.copy(alpha = if (isLight) 0.30f else 0.24f),
                                    gold.copy(alpha = if (isLight) 0.18f else 0.14f)
                                )
                            )
                        )
                        .border(1.dp, gold.copy(alpha = 0.68f), RoundedCornerShape(100.dp))
                        .miadPressable(onClick = onOpenDuaVault)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (vaultBiometricLocked) Icons.Rounded.Lock else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (isLight) Color(0xFF6B4D18) else gold,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.size(7.dp))
                    Text(
                        text = if (isArabic) {
                            "وقت إجابة · افتح خزنة الدعاء"
                        } else {
                            "Blessed Moment · Open Du'a Vault"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isLight) Color(0xFF4A3510) else Color(0xFFFDF3DC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            NavPill(
                icon = Icons.Rounded.Share,
                label = if (isArabic) "مشاركة بطاقة" else "Share Card",
                bg = cardBg,
                border = cardBorder,
                tint = primaryText,
                onClick = { onShareDua(activeDua) }
            )
        }
    }
}

@Composable
private fun WeatherSunnahLibraryDialog(
    isArabic: Boolean,
    accent: Color,
    activeIds: Set<String>,
    onOpenDuaVault: () -> Unit,
    onShareDua: (WeatherSunnahDua) -> Unit,
    onDismiss: () -> Unit
) {
    val gold = MiadStudioGold
    val allDuas = remember { StructuredAdhkarRepository.allWeatherSunnahDuas() }

    MiadStudioDialog(
        title = if (isArabic) "سنن المطر والرياح والرعد" else "Weather Sunnah Du'as",
        subtitle = if (isArabic) {
            "أدعية نبوية صحيحة عند نزول المطر وسماع الرعد وهبوب الريح"
        } else {
            "Authentic Prophetic supplications for rain, thunder & strong wind"
        },
        isArabic = isArabic,
        accent = gold,
        maxWidthFraction = 0.94f,
        onDismiss = onDismiss,
        footer = {
            MiadStudioPrimaryButton(
                label = if (isArabic) "تم" else "Done",
                accent = gold,
                modifier = Modifier.fillMaxWidth(),
                onClick = onDismiss
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            allDuas.forEach { dua ->
                val isLiveNow = dua.id in activeIds
                val itemAccent = if (dua.isBlessedRainMoment) gold else accent
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MiadStudioCard)
                        .border(
                            width = 1.dp,
                            color = if (isLiveNow) itemAccent.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${dua.glyph()} ${dua.title(isArabic)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = itemAccent,
                            modifier = Modifier.weight(1f)
                        )
                        if (isLiveNow) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(itemAccent.copy(alpha = 0.18f))
                                    .border(0.8.dp, itemAccent.copy(alpha = 0.50f), RoundedCornerShape(100.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "الآن" else "Now",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = itemAccent
                                )
                            }
                        }
                    }

                    Text(
                        text = dua.arabicText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 17.sp,
                            lineHeight = 31.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MiadStudioInk
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dua.source(isArabic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MiadStudioMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (dua.isBlessedRainMoment) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(gold.copy(alpha = 0.16f))
                                        .border(0.9.dp, gold.copy(alpha = 0.50f), RoundedCornerShape(100.dp))
                                        .miadPressable(onClick = onOpenDuaVault)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = gold,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isArabic) "خزنة الدعاء" else "Du'a Vault",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = gold
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(itemAccent.copy(alpha = 0.14f))
                                    .border(1.dp, itemAccent.copy(alpha = 0.38f), CircleShape)
                                    .miadPressable { onShareDua(dua) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = if (isArabic) "مشاركة بطاقة" else "Share Card",
                                    tint = itemAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DhikrListRow(
    item: DhikrItem,
    isLight: Boolean,
    isArabic: Boolean,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    onShare: () -> Unit,
    onDelete: (() -> Unit)?
) {
    MiadGlassCard(
        isLight = isLight,
        cornerRadius = 22.dp,
        contentPaddingHorizontal = 18.dp,
        contentPaddingVertical = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .miadPressable(onClick = onShare),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = if (isArabic) "مشاركة" else "Share",
                            tint = primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (onDelete != null) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MiadStudioDanger.copy(alpha = 0.14f))
                                .border(1.dp, MiadStudioDanger.copy(alpha = 0.35f), CircleShape)
                                .miadPressable(onClick = onDelete),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isArabic) "حذف" else "Delete",
                                tint = MiadStudioDanger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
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
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(100.dp))
            .miadPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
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
    val animatedSweep by animateFloatAsState(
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
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .miadPressable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            // Center: Phrase + Giant Calm Progress Ring with AmbientBreathingAura & AnimatedNumberText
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
                    modifier = Modifier.size(248.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AmbientBreathingAura(
                        color = accent,
                        modifier = Modifier.size(248.dp),
                        minAlpha = 0.10f,
                        maxAlpha = 0.26f
                    )
                    Canvas(modifier = Modifier.size(224.dp)) {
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
                        AnimatedNumberText(
                            text = CountdownCalculator.applyNumeralStyle(count.toString(), config.numeralStyle),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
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
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (active) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(100.dp))
                                .miadPressable { targetGoal = preset }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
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
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                                .miadPressable { selectedPhraseIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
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
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(100.dp))
                            .miadPressable(enabled = count > 0, onClick = onUndo)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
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
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(100.dp))
                            .miadPressable(onClick = onReset)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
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
