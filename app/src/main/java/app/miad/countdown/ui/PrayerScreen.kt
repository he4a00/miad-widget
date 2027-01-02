package app.miad.countdown.ui

import android.graphics.RectF
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerConfig
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerLogStatus
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.widget.LivePrayerNotificationHelper
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PrayerScreen(
    config: MiadConfig,
    prayerConfig: PrayerConfig,
    activeCityId: String,
    openQiblaRequest: Int = 0,
    onOpenPostPrayerAdhkar: () -> Unit = {},
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scrollState.value > 180 } }
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    val prayerRepo = remember { app.miad.countdown.data.PrayerRepository.getInstance(context) }
    val activeCity = remember(activeCityId) { weatherRepo.getActiveCity() }
    val cityUtcOffset = remember(activeCity.id) { weatherRepo.readCityUtcOffsetSeconds(activeCity.id) }
    val cachedWeather = remember(activeCity.id) { weatherRepo.readCachedReport(activeCity.id) }
    var selectedDayOffset by remember { mutableStateOf(0) } // 0 = Today, -1 = Yesterday, ..., -6
    var prayerStatuses by remember(selectedDayOffset) { mutableStateOf(prayerRepo.readPrayerStatuses(selectedDayOffset)) }
    var statusSheetPrayer by remember { mutableStateOf<PrayerName?>(null) }
    var showPostPrayerBanner by remember { mutableStateOf(false) }
    var showQadaDialog by remember { mutableStateOf(false) }
    var showIqamaSettingsDialog by remember { mutableStateOf(false) }
    var iqamaVersion by remember { mutableIntStateOf(0) }
    var qadaVersion by remember { mutableIntStateOf(0) }
    val checkedPrayers = remember(prayerStatuses) { prayerStatuses.filterValues { it.isCompleted }.keys }
    val excusedCount = remember(prayerStatuses) { prayerStatuses.values.count { it == PrayerLogStatus.EXCUSED } }
    val isDayShielded = remember(prayerStatuses) { prayerStatuses.values.all { it.preservesStreak } }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val schedule = remember(activeCity.id, activeCity.latitude, activeCity.longitude, cityUtcOffset, prayerConfig, nowMillis / 60_000L) {
        PrayerEngine.compute(
            cityName = activeCity.name,
            latitude = activeCity.latitude,
            longitude = activeCity.longitude,
            config = prayerConfig,
            nowMillis = nowMillis,
            utcOffsetSecondsOverride = cityUtcOffset
        )
    }
    val activeIqama = remember(schedule, nowMillis / 1000L, iqamaVersion) {
        PrayerEngine.resolveActiveIqama(context, schedule, nowMillis)
    }
    val iqamaEnabled = remember(iqamaVersion) { PrayerEngine.isIqamaCountdownEnabled(context) }

    val isArabic = config.isArabic
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val iqamaEmerald = if (palette.isLight) Color(0xFF059669) else Color(0xFF34D399)
    val heroAccent by animateColorAsState(
        targetValue = if (activeIqama != null) iqamaEmerald else accent,
        animationSpec = tween(420),
        label = "prayer_hero_accent"
    )
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val dayPhase = remember(nowMillis / 60_000L) { ThemeArtworkRenderer.currentDayPhase(nowMillis, context) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.58f) else Color(0xFF0E131F).copy(alpha = 0.52f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.15f)
    val specularBorder = Brush.verticalGradient(
        listOf(
            if (palette.isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.24f),
            if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.06f)
        )
    )

    val remMillis = schedule.remainingMillis(nowMillis)
    val remTotalSec = (remMillis / 1000L).coerceAtLeast(0L)
    val remH = CountdownCalculator.formatDigits(remTotalSec / 3600L, 2, config.numeralStyle)
    val remM = CountdownCalculator.formatDigits((remTotalSec % 3600L) / 60L, 2, config.numeralStyle)
    val remS = CountdownCalculator.formatDigits(remTotalSec % 60L, 2, config.numeralStyle)

    val fajrMs = schedule.entryFor(PrayerName.FAJR)?.epochMillis ?: nowMillis
    val ishaMs = schedule.entryFor(PrayerName.ISHA)?.epochMillis ?: (nowMillis + 1L)
    val dayArcProgress = ((nowMillis - fajrMs).toFloat() / (ishaMs - fajrMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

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
                    context, canvas.nativeCanvas, rect, config.copy(showWeather = false), palette,
                    config.customAccentArgb ?: palette.defaultAccent,
                    schedule.progressBetweenPrayers(nowMillis), density, 0f, nowMillis,
                    categoryWorld = ThemeArtworkRenderer.CategoryWorld.PRAYER
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            var showQiblaSheet by remember { mutableStateOf(openQiblaRequest > 0) }
            LaunchedEffect(openQiblaRequest) {
                if (openQiblaRequest > 0) showQiblaSheet = true
            }
            if (showQiblaSheet) {
                QiblaCompassDialog(
                    cityName = schedule.cityName,
                    latitude = activeCity.latitude,
                    longitude = activeCity.longitude,
                    config = config,
                    accent = accent,
                    onDismiss = { showQiblaSheet = false }
                )
            }

            var showPrayerStats by remember { mutableStateOf(false) }
            val prayerStreak = remember(prayerStatuses, showPrayerStats) {
                app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                    .computeSnapshot(app.miad.countdown.data.HabitTrack.PRAYER).currentStreak
            }
            if (showPrayerStats) {
                StreakStatsSheetDialog(
                    track = app.miad.countdown.data.HabitTrack.PRAYER,
                    config = config,
                    accent = accent,
                    onDismiss = {
                        showPrayerStats = false
                        qadaVersion++
                    }
                )
            }
            if (showQadaDialog) {
                QadaPayoffStudioDialog(
                    prayerRepo = prayerRepo,
                    config = config,
                    accent = accent,
                    onQadaChanged = { qadaVersion++ },
                    onDismiss = { showQadaDialog = false }
                )
            }
            if (showIqamaSettingsDialog) {
                IqamaSettingsStudioDialog(
                    config = config,
                    accent = accent,
                    iqamaEmerald = iqamaEmerald,
                    onChanged = {
                        iqamaVersion++
                        LivePrayerNotificationHelper.refresh(context)
                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                    },
                    onDismiss = { showIqamaSettingsDialog = false }
                )
            }

            // Scroll-reactive sticky top bar: City pill -> collapsed Next Prayer / Active Iqama summary on scroll
            MiadScrollAwareHeader(
                isScrolled = isScrolled,
                isLight = palette.isLight
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val startPillShape = RoundedCornerShape(100.dp)
                    val startPillBorder = if (isScrolled) {
                        Brush.verticalGradient(listOf(heroAccent.copy(alpha = 0.55f), heroAccent.copy(alpha = 0.18f)))
                    } else {
                        specularBorder
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 8.dp)
                            .then(
                                if (isScrolled) {
                                    Modifier.miadPressable(scaleDown = 0.95f) {
                                        scope.launch { scrollState.animateScrollTo(0) }
                                    }
                                } else Modifier
                            )
                            .clip(startPillShape)
                            .background(if (isScrolled) heroAccent.copy(alpha = 0.14f) else cardBg)
                            .border(1.dp, startPillBorder, startPillShape)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        AnimatedContent(
                            targetState = isScrolled,
                            transitionSpec = {
                                fadeIn(tween(200)).togetherWith(fadeOut(tween(160)))
                            },
                            label = "prayer_header_badge"
                        ) { scrolled ->
                            if (scrolled) {
                                val iqamaNow = activeIqama
                                val badgeLabel = if (iqamaNow != null) {
                                    if (isArabic) "إقامة ${iqamaNow.prayerNameAr}" else "Iqama ${iqamaNow.prayerNameEn}"
                                } else {
                                    if (isArabic) schedule.nextPrayer.name.labelAr else schedule.nextPrayer.name.labelEn
                                }
                                val badgeTimer = if (iqamaNow != null) {
                                    PrayerEngine.formatIqamaCountdown(iqamaNow.remainingMillis, config.numeralStyle)
                                } else {
                                    "$remH:$remM:$remS"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (iqamaNow != null) Icons.Rounded.Schedule else prayerIconFor(schedule.nextPrayer.name),
                                        contentDescription = null,
                                        tint = heroAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = "·",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = secondaryText
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = badgeTimer,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = heroAccent,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = schedule.cityName,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StreakBadgePill(
                            streakCount = prayerStreak,
                            config = config,
                            accent = accent,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            primaryText = primaryText,
                            onClick = { showPrayerStats = true }
                        )
                        Row(
                            modifier = Modifier
                                .miadPressable(scaleDown = 0.92f) { showQiblaSheet = true }
                                .clip(RoundedCornerShape(100.dp))
                                .background(cardBg)
                                .border(1.dp, specularBorder, RoundedCornerShape(100.dp))
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = "Qibla",
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isArabic) "القبلة" else "Qibla",
                                style = MaterialTheme.typography.labelLarge,
                                color = primaryText
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .miadPressable(scaleDown = 0.92f) { onOpenStudio() }
                                .clip(CircleShape)
                                .background(cardBg)
                                .border(1.dp, specularBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Prayer Settings",
                                tint = primaryText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            var showHijriCalendar by remember { mutableStateOf(false) }
            var showRamadanSheet by remember { mutableStateOf(false) }
            val ramadanRepo = remember { app.miad.countdown.data.RamadanRepository.getInstance(context) }
            val ramadanActive = remember(prayerConfig.hijriOffsetDays, nowMillis / 60_000L, showRamadanSheet) {
                ramadanRepo.isRamadanModeActive(prayerConfig.hijriOffsetDays, nowMillis)
            }
            if (showHijriCalendar) {
                HijriCalendarDialog(
                    config = config,
                    hijriOffsetDays = prayerConfig.hijriOffsetDays,
                    accent = accent,
                    onDismiss = { showHijriCalendar = false }
                )
            }
            if (showRamadanSheet) {
                RamadanCompanionDialog(
                    config = config,
                    schedule = schedule,
                    nowMillis = nowMillis,
                    accent = accent,
                    onDismiss = { showRamadanSheet = false }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Editorial Open Hero directly over the living sky painting (airy, zero heavy box!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = CountdownCalculator.applyNumeralStyle(
                            if (isArabic) "${schedule.hijriDateAr} ▾" else "${schedule.hijriDateEn} ▾",
                            config.numeralStyle
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        modifier = Modifier
                            .miadPressable(scaleDown = 0.95f) { showHijriCalendar = true }
                            .clip(RoundedCornerShape(100.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )

                    if (ramadanActive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val fajrMsCard = schedule.entryFor(PrayerName.FAJR)?.epochMillis ?: nowMillis
                        val maghribMsCard = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis ?: nowMillis
                        val isDayFast = nowMillis in fajrMsCard until maghribMsCard
                        val rTargetMs = if (isDayFast) maghribMsCard else if (nowMillis < fajrMsCard) fajrMsCard else fajrMsCard + 86_400_000L
                        val rSec = ((rTargetMs - nowMillis) / 1000L).coerceAtLeast(0L)
                        val rH = CountdownCalculator.formatDigits(rSec / 3600L, 2, config.numeralStyle)
                        val rM = CountdownCalculator.formatDigits((rSec % 3600L) / 60L, 2, config.numeralStyle)
                        val juzDone = ramadanRepo.readCompletedJuz().size
                        val juzStr = CountdownCalculator.applyNumeralStyle("$juzDone/30", config.numeralStyle)
                        MiadGlassCard(
                            isLight = palette.isLight,
                            cornerRadius = 22.dp,
                            accentBorder = Color(0xFFF5C86B),
                            contentPaddingHorizontal = 16.dp,
                            contentPaddingVertical = 12.dp,
                            modifier = Modifier.miadPressable(scaleDown = 0.97f) { showRamadanSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (isDayFast) {
                                            if (isArabic) "🌙 الإفطار بعد $rH:$rM" else "🌙 Iftar in $rH:$rM"
                                        } else {
                                            if (isArabic) "🌙 الإمساك بعد $rH:$rM" else "🌙 Suhoor ends in $rH:$rM"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFF5C86B)
                                    )
                                    Text(
                                        text = if (isArabic) "ختمة رمضان: $juzStr جزء · اضغط للفتح" else "Ramadan Khatma: $juzStr Juz · Tap to open",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondaryText
                                    )
                                }
                                Text(
                                    text = if (isArabic) "رفيق رمضان ›" else "Open ›",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFF5C86B)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Sleek Living Sun/Prayer Arc floating over the sky
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .height(50.dp)
                    ) {
                        val padX = 12.dp.toPx()
                        val arcW = (size.width - padX * 2f).coerceAtLeast(40f)
                        val horizonY = size.height - 8.dp.toPx()
                        val arcRadiusY = (horizonY - 6.dp.toPx()).coerceAtLeast(18f)
                        val arcTopLeft = Offset(padX, horizonY - arcRadiusY)
                        val arcSize = Size(arcW, arcRadiusY * 2f)

                        drawLine(
                            color = primaryText.copy(alpha = 0.14f),
                            start = Offset(padX, horizonY),
                            end = Offset(size.width - padX, horizonY),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawArc(
                            color = primaryText.copy(alpha = 0.18f),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accent,
                            startAngle = 180f,
                            sweepAngle = 180f * dayArcProgress,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        val span = (ishaMs - fajrMs).coerceAtLeast(1L).toFloat()
                        schedule.entries.forEach { entry ->
                            val frac = ((entry.epochMillis - fajrMs) / span).coerceIn(0f, 1f)
                            val rad = PI * (1.0 - frac)
                            val nx = padX + arcW / 2f + (arcW / 2f) * cos(rad).toFloat()
                            val ny = horizonY - arcRadiusY * sin(rad).toFloat()
                            drawCircle(
                                color = if (entry.epochMillis <= nowMillis) accent else primaryText.copy(alpha = 0.30f),
                                radius = 2.3.dp.toPx(),
                                center = Offset(nx, ny)
                            )
                        }
                        val orbRad = PI * (1.0 - dayArcProgress)
                        val orbX = padX + arcW / 2f + (arcW / 2f) * cos(orbRad).toFloat()
                        val orbY = horizonY - arcRadiusY * sin(orbRad).toFloat()
                        drawCircle(color = accent.copy(alpha = 0.28f), radius = 8.dp.toPx(), center = Offset(orbX, orbY))
                        drawCircle(color = accent, radius = 4.dp.toPx(), center = Offset(orbX, orbY))
                    }

                    val nextTitle = if (schedule.isNextPrayerTomorrow) {
                        if (isArabic) "غداً · صلاة ${schedule.nextPrayer.name.labelAr}" else "Tomorrow · ${schedule.nextPrayer.name.labelEn}"
                    } else {
                        if (isArabic) "الصلاة القادمة · ${schedule.nextPrayer.name.labelAr}" else "Next Prayer · ${schedule.nextPrayer.name.labelEn}"
                    }
                    val heroTimerStyle = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 48.sp,
                        lineHeight = 52.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    )
                    val nextTimeLabel = PrayerEngine.formatTime12h(
                        schedule.nextPrayer.epochMillis, isArabic, config.numeralStyle, schedule.utcOffsetSeconds
                    )

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        AmbientBreathingAura(
                            color = heroAccent,
                            modifier = Modifier.size(156.dp),
                            minAlpha = 0.07f,
                            maxAlpha = 0.18f
                        )
                        AnimatedContent(
                            targetState = activeIqama != null,
                            transitionSpec = {
                                fadeIn(tween(300)).togetherWith(fadeOut(tween(220)))
                            },
                            label = "prayer_hero_iqama_morph"
                        ) { inIqamaWindow ->
                            val iqamaNow = activeIqama
                            if (inIqamaWindow && iqamaNow != null) {
                                val iqamaTotalSec = (iqamaNow.remainingMillis / 1000L).coerceAtLeast(0L)
                                val iqamaM = CountdownCalculator.formatDigits(iqamaTotalSec / 60L, 2, config.numeralStyle)
                                val iqamaS = CountdownCalculator.formatDigits(iqamaTotalSec % 60L, 2, config.numeralStyle)
                                val iqamaClockLabel = PrayerEngine.formatTime12h(
                                    iqamaNow.iqamaTimeMillis, isArabic, config.numeralStyle, schedule.utcOffsetSeconds
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (isArabic) {
                                            "إقامة صلاة ${iqamaNow.prayerNameAr}"
                                        } else {
                                            "Iqama · ${iqamaNow.prayerNameEn}"
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = iqamaEmerald
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Guaranteed LTR orientation so MM : SS reads Minutes : Seconds
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            AnimatedNumberText(
                                                text = iqamaM,
                                                style = heroTimerStyle,
                                                color = primaryText
                                            )
                                            Text(
                                                text = " : ",
                                                style = heroTimerStyle,
                                                color = iqamaEmerald.copy(alpha = 0.72f)
                                            )
                                            AnimatedNumberText(
                                                text = iqamaS,
                                                style = heroTimerStyle,
                                                color = primaryText
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(5.dp))
                                    Row(
                                        modifier = Modifier
                                            .miadPressable(scaleDown = 0.95f) { showIqamaSettingsDialog = true }
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(iqamaEmerald.copy(alpha = 0.16f))
                                            .border(
                                                width = 1.dp,
                                                brush = Brush.verticalGradient(
                                                    listOf(iqamaEmerald.copy(alpha = 0.62f), iqamaEmerald.copy(alpha = 0.24f))
                                                ),
                                                shape = RoundedCornerShape(100.dp)
                                            )
                                            .padding(horizontal = 14.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(iqamaEmerald)
                                        )
                                        AnimatedNumberText(
                                            text = if (isArabic) {
                                                "الإقامة خلال $iqamaM:$iqamaS"
                                            } else {
                                                "Iqama in $iqamaM:$iqamaS"
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = iqamaEmerald
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isArabic) {
                                            "موعد الإقامة $iqamaClockLabel · التالي: ${schedule.nextPrayer.name.labelAr}"
                                        } else {
                                            "Iqama at $iqamaClockLabel · Next: ${schedule.nextPrayer.name.labelEn}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondaryText
                                    )
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = nextTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = secondaryText
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Guaranteed LTR orientation so HH : MM : SS ALWAYS reads Hours : Minutes : Seconds!
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            AnimatedNumberText(
                                                text = remH,
                                                style = heroTimerStyle,
                                                color = primaryText
                                            )
                                            Text(
                                                text = " : ",
                                                style = heroTimerStyle,
                                                color = primaryText.copy(alpha = 0.55f)
                                            )
                                            AnimatedNumberText(
                                                text = remM,
                                                style = heroTimerStyle,
                                                color = primaryText
                                            )
                                            Text(
                                                text = " : ",
                                                style = heroTimerStyle,
                                                color = primaryText.copy(alpha = 0.55f)
                                            )
                                            AnimatedNumberText(
                                                text = remS,
                                                style = heroTimerStyle,
                                                color = primaryText
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(accent.copy(alpha = 0.16f))
                                            .border(
                                                width = 1.dp,
                                                brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.52f), accent.copy(alpha = 0.22f))),
                                                shape = RoundedCornerShape(100.dp)
                                            )
                                            .padding(horizontal = 14.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AnimatedNumberText(
                                            text = nextTimeLabel,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 1.25 Daily Spiritual Windows: Duha Start & Last Third of the Night (الضحى والثلث الأخير)
                val sunriseMs = schedule.entryFor(PrayerName.SUNRISE)?.epochMillis
                val maghribMs = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
                val fajrTodayMs = schedule.entryFor(PrayerName.FAJR)?.epochMillis
                if (sunriseMs != null && maghribMs != null && fajrTodayMs != null) {
                    val duhaStartMs = sunriseMs + 15L * 60_000L
                    val nextFajrMs = fajrTodayMs + 24L * 3600_000L
                    val nightSpan = (nextFajrMs - maghribMs).coerceAtLeast(1L)
                    val lastThirdMs = maghribMs + (nightSpan * 2L) / 3L

                    val duhaText = PrayerEngine.formatTime12h(duhaStartMs, isArabic, config.numeralStyle, schedule.utcOffsetSeconds)
                    val lastThirdText = PrayerEngine.formatTime12h(lastThirdMs, isArabic, config.numeralStyle, schedule.utcOffsetSeconds)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiadGlassCard(
                            isLight = palette.isLight,
                            modifier = Modifier.weight(1f),
                            cornerRadius = 22.dp,
                            contentPaddingHorizontal = 14.dp,
                            contentPaddingVertical = 13.dp
                        ) {
                            Text(
                                text = if (isArabic) "بداية الضحى ☀" else "Duha Starts ☀",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = duhaText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                        MiadGlassCard(
                            isLight = palette.isLight,
                            modifier = Modifier.weight(1f),
                            cornerRadius = 22.dp,
                            contentPaddingHorizontal = 14.dp,
                            contentPaddingVertical = 13.dp
                        ) {
                            Text(
                                text = if (isArabic) "الثلث الأخير 🌙" else "Last Third 🌙",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = lastThirdText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }

                // 1.5 Serene Next Islamic Occasion Banner with 1-Tap Add to Countdowns
                val nextOcc = remember(nowMillis / 3600_000L) {
                    app.miad.countdown.data.IslamicOccasions.nextOccasion(nowMillis)
                }
                var occasionAdded by remember(nextOcc?.id) { mutableStateOf(false) }
                if (nextOcc != null) {
                    val occDays = CountdownCalculator.applyNumeralStyle(nextOcc.daysRemaining.toString(), config.numeralStyle)
                    MiadGlassCard(
                        isLight = palette.isLight,
                        cornerRadius = 22.dp,
                        contentPaddingHorizontal = 16.dp,
                        contentPaddingVertical = 13.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isArabic) "المناسبة القادمة · ${nextOcc.titleAr}" else "Upcoming · ${nextOcc.titleEn}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = primaryText
                                )
                                Text(
                                    text = if (isArabic) "باقي $occDays يوماً" else "$occDays days remaining",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .miadPressable(enabled = !occasionAdded, scaleDown = 0.94f) {
                                        app.miad.countdown.data.CountdownEventsRepository.getInstance(context).addEvent(
                                            title = if (isArabic) nextOcc.titleAr else nextOcc.titleEn,
                                            targetEpochMillis = nextOcc.targetEpochMillis,
                                            celebrationMessage = if (isArabic) nextOcc.celebrationAr else nextOcc.celebrationEn,
                                            explicitId = nextOcc.id
                                        )
                                        occasionAdded = true
                                        app.miad.countdown.widget.MiadWidgetProvider.updateAllWidgets(context)
                                        app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                                    }
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(accent.copy(alpha = 0.20f))
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (occasionAdded) {
                                        if (isArabic) "تمت الإضافة ✓" else "Added ✓"
                                    } else {
                                        if (isArabic) "+ أضف للعدّادات" else "+ Add Countdown"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = primaryText
                                )
                            }
                        }
                    }
                }

                // 2. Translucent Glass 6-Prayer Schedule Card with 7-Day Switcher & 4-State Logging
                val obligatoryOrder = remember {
                    listOf(PrayerName.FAJR, PrayerName.DHUHR, PrayerName.ASR, PrayerName.MAGHRIB, PrayerName.ISHA)
                }
                val dayLabels = remember(isArabic, nowMillis / 3600_000L) {
                    val fmt = java.text.SimpleDateFormat("EEE", if (isArabic) java.util.Locale("ar") else java.util.Locale.ENGLISH)
                    (0 downTo -6).map { offset ->
                        val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, offset) }
                        val lbl = when (offset) {
                            0 -> if (isArabic) "اليوم" else "Today"
                            -1 -> if (isArabic) "أمس" else "Yesterday"
                            else -> fmt.format(cal.time)
                        }
                        offset to lbl
                    }
                }

                MiadGlassCard(
                    isLight = palette.isLight,
                    cornerRadius = 22.dp,
                    contentPaddingHorizontal = 16.dp,
                    contentPaddingVertical = 15.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (selectedDayOffset == 0) {
                                        if (isArabic) "مواقيت اليوم" else "Today's Prayers"
                                    } else {
                                        val dayLbl = dayLabels.firstOrNull { it.first == selectedDayOffset }?.second ?: ""
                                        if (isArabic) "صلوات $dayLbl" else "$dayLbl's Prayers"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = primaryText
                                )
                                val doneCount = checkedPrayers.size
                                val doneStr = CountdownCalculator.applyNumeralStyle(doneCount.toString(), config.numeralStyle)
                                val totalStr = CountdownCalculator.applyNumeralStyle("5", config.numeralStyle)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(
                                            if (doneCount == 5) Color(0x2E4ADE80)
                                            else accent.copy(alpha = 0.14f)
                                        )
                                        .border(
                                            0.8.dp,
                                            if (doneCount == 5) Color(0x884ADE80) else accent.copy(alpha = 0.35f),
                                            RoundedCornerShape(100.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "$doneStr/$totalStr",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (doneCount == 5) Color(0xFF4ADE80) else accent
                                    )
                                }
                                if (excusedCount > 0) {
                                    val excusedSky = Color(0xFF7DD3FC)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(excusedSky.copy(alpha = 0.16f))
                                            .border(0.8.dp, excusedSky.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (isDayShielded) {
                                                if (isArabic) "🛡 محمي" else "🛡 Shielded"
                                            } else {
                                                if (isArabic) "معذور" else "Excused"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = excusedSky
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (isArabic) prayerConfig.method.labelAr else prayerConfig.method.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                        }

                        // 7-Day Quick Switcher (Today, Yesterday, last 7 days)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayLabels.forEach { (offset, lbl) ->
                                val selected = selectedDayOffset == offset
                                Box(
                                    modifier = Modifier
                                        .miadPressable(scaleDown = 0.94f) {
                                            selectedDayOffset = offset
                                            prayerStatuses = prayerRepo.readPrayerStatuses(offset)
                                            showPostPrayerBanner = false
                                        }
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
                                        .border(
                                            0.8.dp,
                                            if (selected) accent.copy(alpha = 0.70f) else cardBorder,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) primaryText else secondaryText
                                    )
                                }
                            }
                        }

                        // 5-Segment Daily Prayer Quality Progress Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            obligatoryOrder.forEach { p ->
                                val st = prayerStatuses[p] ?: PrayerLogStatus.UNLOGGED
                                val segColor = prayerStatusColor(st, cardBorder)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(segColor)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            schedule.entries.forEach { entry ->
                                if (selectedDayOffset != 0 && !entry.name.isObligatory) return@forEach
                                val isNextToday = selectedDayOffset == 0 && !schedule.isNextPrayerTomorrow && entry.name == schedule.nextPrayer.name
                                val isRowActiveIqama = selectedDayOffset == 0 && activeIqama != null &&
                                    entry.name.name.equals(activeIqama.prayerId, ignoreCase = true)
                                val isFutureToday = selectedDayOffset == 0 && entry.epochMillis > nowMillis
                                val passed = selectedDayOffset < 0 || (entry.epochMillis <= nowMillis && !isNextToday)
                                val status = if (entry.name.isObligatory) {
                                    prayerStatuses[entry.name] ?: PrayerLogStatus.UNLOGGED
                                } else PrayerLogStatus.UNLOGGED
                                val isLogged = status != PrayerLogStatus.UNLOGGED
                                val stColor = prayerStatusColor(status, secondaryText)
                                val weatherBadge = if (selectedDayOffset == 0) {
                                    remember(cachedWeather, entry.epochMillis, config.tempUnit, config.numeralStyle) {
                                        app.miad.countdown.data.WeatherAdvisor.weatherBadgeForEpoch(
                                            report = cachedWeather,
                                            epochMillis = entry.epochMillis,
                                            tempUnit = config.tempUnit,
                                            numeralStyle = config.numeralStyle
                                        )
                                    }
                                } else null
                                val rowShape = RoundedCornerShape(14.dp)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (entry.name.isObligatory && !isFutureToday) {
                                                Modifier.miadPressable(scaleDown = 0.975f) {
                                                    statusSheetPrayer = entry.name
                                                }
                                            } else Modifier
                                        )
                                        .clip(rowShape)
                                        .background(
                                            when {
                                                isRowActiveIqama -> iqamaEmerald.copy(alpha = 0.16f)
                                                isNextToday -> accent.copy(alpha = 0.18f)
                                                status == PrayerLogStatus.MISSED -> Color(0x18F87171)
                                                status == PrayerLogStatus.EXCUSED -> Color(0x167DD3FC)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .then(
                                            when {
                                                isRowActiveIqama -> Modifier.border(
                                                    width = 1.dp,
                                                    brush = Brush.verticalGradient(
                                                        listOf(iqamaEmerald.copy(alpha = 0.68f), iqamaEmerald.copy(alpha = 0.22f))
                                                    ),
                                                    shape = rowShape
                                                )
                                                isNextToday -> Modifier.border(
                                                    width = 1.dp,
                                                    brush = Brush.verticalGradient(
                                                        listOf(accent.copy(alpha = 0.68f), accent.copy(alpha = 0.22f))
                                                    ),
                                                    shape = rowShape
                                                )
                                                else -> Modifier
                                            }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (entry.name.isObligatory) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isLogged) stColor else Color.Transparent)
                                                    .border(
                                                        width = 1.4.dp,
                                                        color = when {
                                                            isLogged -> stColor
                                                            isRowActiveIqama -> iqamaEmerald.copy(alpha = 0.80f)
                                                            isFutureToday -> secondaryText.copy(alpha = 0.20f)
                                                            isNextToday -> accent.copy(alpha = 0.75f)
                                                            else -> secondaryText.copy(alpha = 0.45f)
                                                        },
                                                        shape = CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                when (status) {
                                                    PrayerLogStatus.ON_TIME,
                                                    PrayerLogStatus.CONGREGATION,
                                                    PrayerLogStatus.LATE -> {
                                                        Text(
                                                            text = "✓",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.sp
                                                            ),
                                                            color = Color(0xFF07120C)
                                                        )
                                                    }
                                                    PrayerLogStatus.EXCUSED -> {
                                                        Text(
                                                            text = "☾",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.sp
                                                            ),
                                                            color = Color(0xFF071620)
                                                        )
                                                    }
                                                    PrayerLogStatus.MISSED -> {
                                                        Text(
                                                            text = "!",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 12.sp
                                                            ),
                                                            color = Color(0xFF1F0707)
                                                        )
                                                    }
                                                    PrayerLogStatus.UNLOGGED -> Unit
                                                }
                                            }
                                        } else {
                                            Icon(
                                                imageVector = prayerIconFor(entry.name),
                                                contentDescription = null,
                                                tint = secondaryText.copy(alpha = 0.65f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Text(
                                            text = if (isArabic) entry.name.labelAr else entry.name.labelEn,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (isNextToday || isRowActiveIqama) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = when {
                                                status.isCompleted -> primaryText.copy(alpha = 0.85f)
                                                status == PrayerLogStatus.EXCUSED -> primaryText.copy(alpha = 0.86f)
                                                isRowActiveIqama || isNextToday -> primaryText
                                                isFutureToday -> secondaryText.copy(alpha = 0.65f)
                                                passed -> primaryText.copy(alpha = 0.90f)
                                                else -> primaryText
                                            }
                                        )

                                        if (isRowActiveIqama && activeIqama != null) {
                                            val rowIqamaStr = PrayerEngine.formatIqamaCountdown(
                                                activeIqama.remainingMillis,
                                                config.numeralStyle
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(100.dp))
                                                    .background(iqamaEmerald.copy(alpha = 0.20f))
                                                    .border(0.7.dp, iqamaEmerald.copy(alpha = 0.60f), RoundedCornerShape(100.dp))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (isArabic) "الإقامة $rowIqamaStr" else "Iqama $rowIqamaStr",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = iqamaEmerald
                                                )
                                            }
                                        } else if (entry.name.isObligatory && isLogged) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(100.dp))
                                                    .background(stColor.copy(alpha = 0.18f))
                                                    .border(0.7.dp, stColor.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (isArabic) status.labelAr else status.labelEn,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = stColor
                                                )
                                            }
                                        } else if (entry.name.isObligatory && !isFutureToday) {
                                            Text(
                                                text = if (isArabic) "تسجيل" else "Log",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = secondaryText.copy(alpha = 0.55f)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (weatherBadge != null) {
                                            Text(
                                                text = weatherBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = secondaryText.copy(alpha = 0.80f)
                                            )
                                        }
                                        if (selectedDayOffset == 0) {
                                            Text(
                                                text = PrayerEngine.formatTime12h(
                                                    entry.epochMillis, isArabic, config.numeralStyle, schedule.utcOffsetSeconds
                                                ),
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontWeight = if (isNextToday || isRowActiveIqama) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = when {
                                                    isRowActiveIqama -> iqamaEmerald
                                                    isNextToday -> accent
                                                    else -> secondaryText
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 1-Tap Post-Prayer Adhkar Nudge after logging a prayer
                        AnimatedVisibility(
                            visible = showPostPrayerBanner,
                            enter = fadeIn(tween(220)),
                            exit = fadeOut(tween(180))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .miadPressable(scaleDown = 0.97f) {
                                        showPostPrayerBanner = false
                                        onOpenPostPrayerAdhkar()
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x2222C55E))
                                    .border(0.8.dp, Color(0x664ADE80), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "تقبّل الله 🤍 · اقرأ أذكار بعد الصلاة ←" else "Accepted 🤍 · Open Post-Prayer Adhkar →",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFF4ADE80),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "✕",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secondaryText,
                                    modifier = Modifier
                                        .miadPressable(scaleDown = 0.90f) { showPostPrayerBanner = false }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Calm Prayer Companion Controls: Qada Payoff Plan & Iqama Times
                val qadaCounts = remember(prayerStatuses, qadaVersion, showQadaDialog, showPrayerStats) {
                    prayerRepo.readQadaCounts()
                }
                val totalPendingQada = remember(qadaCounts) { qadaCounts.values.sum() }
                val qadaCountStr = CountdownCalculator.applyNumeralStyle(totalPendingQada.toString(), config.numeralStyle)
                val quickPayoffDays = remember(totalPendingQada) {
                    PrayerEngine.estimateQadaPayoffDays(totalPendingQada, 2)
                }
                val quickPayoffDaysStr = CountdownCalculator.applyNumeralStyle(quickPayoffDays.toString(), config.numeralStyle)
                val fajrIqamaMin = remember(iqamaVersion) {
                    CountdownCalculator.applyNumeralStyle(
                        PrayerEngine.readIqamaOffsetMinutes(context, PrayerName.FAJR.name).toString(),
                        config.numeralStyle
                    )
                }
                val maghribIqamaMin = remember(iqamaVersion) {
                    CountdownCalculator.applyNumeralStyle(
                        PrayerEngine.readIqamaOffsetMinutes(context, PrayerName.MAGHRIB.name).toString(),
                        config.numeralStyle
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiadGlassCard(
                        isLight = palette.isLight,
                        modifier = Modifier
                            .weight(1f)
                            .miadPressable(scaleDown = 0.97f) { showQadaDialog = true },
                        cornerRadius = 22.dp,
                        contentPaddingHorizontal = 14.dp,
                        contentPaddingVertical = 13.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isArabic) "خطة القضاء" else "Qada Plan",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (totalPendingQada > 0) {
                                if (isArabic) "$qadaCountStr فائتة" else "$qadaCountStr pending"
                            } else {
                                if (isArabic) "لا فوائت ✓" else "All clear ✓"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (totalPendingQada > 0) accent else Color(0xFF4ADE80),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (totalPendingQada > 0) {
                                if (isArabic) "تنتهي خلال $quickPayoffDaysStr يوماً" else "~$quickPayoffDaysStr days (+2/day)"
                            } else {
                                if (isArabic) "اضغط للإدارة والتخطيط" else "Tap to manage plan"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    MiadGlassCard(
                        isLight = palette.isLight,
                        modifier = Modifier
                            .weight(1f)
                            .miadPressable(scaleDown = 0.97f) { showIqamaSettingsDialog = true },
                        cornerRadius = 22.dp,
                        accentBorder = if (activeIqama != null) iqamaEmerald else null,
                        contentPaddingHorizontal = 14.dp,
                        contentPaddingVertical = 13.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (iqamaEnabled) iqamaEmerald else secondaryText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isArabic) "أوقات الإقامة" else "Iqama Times",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (iqamaEnabled) {
                                if (isArabic) "مفعّل · بعد الأذان" else "Active"
                            } else {
                                if (isArabic) "متوقف" else "Off"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (iqamaEnabled) iqamaEmerald else secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isArabic) {
                                "الفجر $fajrIqamaMin د · المغرب $maghribIqamaMin د"
                            } else {
                                "Fajr ${fajrIqamaMin}m · Maghrib ${maghribIqamaMin}m"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Compact Prayer Status Picker Dialog (MiadStudioDialog with EXCUSED streak shield)
                val activeSheetPrayer = statusSheetPrayer
                if (activeSheetPrayer != null) {
                    val curStatus = prayerStatuses[activeSheetPrayer] ?: PrayerLogStatus.UNLOGGED
                    PrayerStatusPickerDialog(
                        prayer = activeSheetPrayer,
                        currentStatus = curStatus,
                        dayLabel = dayLabels.firstOrNull { it.first == selectedDayOffset }?.second ?: "",
                        isArabic = isArabic,
                        accent = accent,
                        onSelectStatus = { newStatus ->
                            prayerRepo.setPrayerStatus(activeSheetPrayer, newStatus, selectedDayOffset)
                            prayerStatuses = prayerRepo.readPrayerStatuses(selectedDayOffset)
                            qadaVersion++
                            statusSheetPrayer = null
                            if (selectedDayOffset == 0 && newStatus.isCompleted) {
                                showPostPrayerBanner = true
                            }
                            app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                        },
                        onMarkDayExcused = {
                            prayerRepo.markDayExcused(selectedDayOffset, onlyRemaining = true)
                            prayerStatuses = prayerRepo.readPrayerStatuses(selectedDayOffset)
                            qadaVersion++
                            statusSheetPrayer = null
                            showPostPrayerBanner = false
                            app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                        },
                        onDismiss = { statusSheetPrayer = null }
                    )
                }

                Spacer(modifier = Modifier.height(104.dp))
            }
        }
    }
}

private fun prayerIconFor(name: PrayerName): ImageVector = when (name) {
    PrayerName.FAJR -> Icons.Rounded.NightsStay
    PrayerName.SUNRISE -> Icons.Rounded.WbTwilight
    PrayerName.DHUHR -> Icons.Rounded.WbSunny
    PrayerName.ASR -> Icons.Rounded.WbSunny
    PrayerName.MAGHRIB -> Icons.Rounded.WbTwilight
    PrayerName.ISHA -> Icons.Rounded.Brightness3
}

private fun prayerStatusColor(
    status: PrayerLogStatus,
    fallback: Color
): Color = when (status) {
    PrayerLogStatus.ON_TIME -> Color(0xFF4ADE80)
    PrayerLogStatus.CONGREGATION -> Color(0xFFF5C86B)
    PrayerLogStatus.LATE -> Color(0xFFFB923C)
    PrayerLogStatus.EXCUSED -> Color(0xFF7DD3FC)
    PrayerLogStatus.MISSED -> Color(0xFFF87171)
    PrayerLogStatus.UNLOGGED -> fallback
}

@Composable
private fun PrayerStatusPickerDialog(
    prayer: PrayerName,
    currentStatus: PrayerLogStatus,
    dayLabel: String,
    isArabic: Boolean,
    accent: Color,
    onSelectStatus: (PrayerLogStatus) -> Unit,
    onMarkDayExcused: () -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        Triple(
            PrayerLogStatus.ON_TIME,
            if (isArabic) "في وقتها" else "On Time",
            if (isArabic) "أُدّيت في وقتها المحدد" else "Prayed within its prescribed window"
        ),
        Triple(
            PrayerLogStatus.CONGREGATION,
            if (isArabic) "في جماعة" else "In Congregation",
            if (isArabic) "في المسجد أو جماعة (٢٧ درجة)" else "Prayed in Jama'ah (27× reward)"
        ),
        Triple(
            PrayerLogStatus.LATE,
            if (isArabic) "متأخرة / قضاءً" else "Late / Made Up",
            if (isArabic) "أُدّيت بعد خروج وقتها" else "Prayed after its window ended"
        ),
        Triple(
            PrayerLogStatus.EXCUSED,
            if (isArabic) "معذور" else "Excused",
            if (isArabic) "يحمي سلسلتك في أيام العذر دون تضخيم إحصاءات الأداء" else "Shields your streak on excused days without inflating prayed stats"
        ),
        Triple(
            PrayerLogStatus.MISSED,
            if (isArabic) "فاتتني" else "Missed",
            if (isArabic) "تُضاف تلقائياً إلى سجل القضاء (+١)" else "Automatically adds +1 to your Qada tracker"
        )
    )

    MiadStudioDialog(
        title = if (isArabic) "تسجيل صلاة ${prayer.labelAr}" else "Log ${prayer.labelEn} Prayer",
        subtitle = dayLabel,
        isArabic = isArabic,
        accent = accent,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (status, title, subtitle) ->
                val selected = currentStatus == status
                val stColor = prayerStatusColor(status, accent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .miadPressable(
                            scaleDown = 0.97f,
                            hapticType = if (status.isCompleted) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                        ) { onSelectStatus(status) }
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) stColor.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
                        .border(
                            width = if (selected) 1.3.dp else 0.8.dp,
                            color = if (selected) stColor else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(stColor)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) stColor else MiadStudioInk
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MiadStudioMuted
                        )
                    }
                    if (selected) {
                        Text(
                            text = "✓",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = stColor
                        )
                    }
                }
            }

            MiadStudioSecondaryButton(
                label = if (isArabic) "🛡 تعيين باقي اليوم كـ معذور (درع السلسلة)" else "🛡 Shield Remaining Day as Excused",
                onClick = onMarkDayExcused,
                accent = Color(0xFF7DD3FC),
                modifier = Modifier.fillMaxWidth()
            )

            if (currentStatus != PrayerLogStatus.UNLOGGED) {
                MiadStudioSecondaryButton(
                    label = if (isArabic) "إزالة التسجيل" else "Clear Status",
                    onClick = { onSelectStatus(PrayerLogStatus.UNLOGGED) },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun QadaPayoffStudioDialog(
    prayerRepo: app.miad.countdown.data.PrayerRepository,
    config: MiadConfig,
    accent: Color,
    onQadaChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val isArabic = config.isArabic
    var qadaMap by remember { mutableStateOf(prayerRepo.readQadaCounts()) }
    var extraPerDay by remember { mutableIntStateOf(2) }
    val totalQada = qadaMap.values.sum()
    val paceOptions = remember { listOf(1, 2, 3, 5) }

    fun fmt(value: Int): String = CountdownCalculator.applyNumeralStyle(value.toString(), config.numeralStyle)

    MiadStudioDialog(
        title = if (isArabic) "سجل القضاء وخطة الفوائت" else "Qada Tracker & Payoff Plan",
        subtitle = if (isArabic) {
            "إجمالي الصلوات المتبقية: ${fmt(totalQada)}"
        } else {
            "Total pending Qada prayers: ${fmt(totalQada)}"
        },
        isArabic = isArabic,
        accent = accent,
        onDismiss = onDismiss,
        footer = {
            MiadStudioPrimaryButton(
                label = if (isArabic) "تم" else "Done",
                onClick = onDismiss,
                accent = accent,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Per-prayer Qada stepper list
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                PrayerName.entries.filter { it.isObligatory }.forEach { prayer ->
                    val count = qadaMap[prayer] ?: 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = prayerIconFor(prayer),
                                contentDescription = null,
                                tint = accent.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isArabic) prayer.labelAr else prayer.labelEn,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MiadStudioInk
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .miadPressable(enabled = count > 0, scaleDown = 0.90f) {
                                        prayerRepo.adjustQadaCount(prayer, -1)
                                        qadaMap = prayerRepo.readQadaCounts()
                                        onQadaChanged()
                                    }
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (count > 0) 0.10f else 0.04f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "−",
                                    color = if (count > 0) MiadStudioInk else MiadStudioMuted.copy(alpha = 0.45f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            AnimatedNumberText(
                                text = fmt(count),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (count > 0) accent else MiadStudioMuted
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .miadPressable(scaleDown = 0.90f) {
                                        prayerRepo.adjustQadaCount(prayer, +1)
                                        qadaMap = prayerRepo.readQadaCounts()
                                        onQadaChanged()
                                    }
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", color = MiadStudioInk, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Calm Qada Payoff Pace Estimator Card (خطة قضاء الفوائت)
            val payoffDays = PrayerEngine.estimateQadaPayoffDays(totalQada, extraPerDay)
            val monthsRounded = ((payoffDays / 30.0) * 10.0).roundToInt() / 10.0
            val monthsFormattedRaw = if (monthsRounded % 1.0 == 0.0) {
                monthsRounded.toInt().toString()
            } else {
                String.format(java.util.Locale.US, "%.1f", monthsRounded)
            }
            val daysStr = fmt(payoffDays)
            val monthsStr = CountdownCalculator.applyNumeralStyle(monthsFormattedRaw, config.numeralStyle)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent.copy(alpha = 0.09f))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.48f), accent.copy(alpha = 0.14f))),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isArabic) "خطة قضاء الفوائت" else "Qada Payoff Plan",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MiadStudioInk
                    )
                    Text(
                        text = if (isArabic) {
                            "اختر عدد الصلوات الإضافية يومياً لمعرفة مدة الإنجاز"
                        } else {
                            "Choose extra Qada prayers per day to estimate completion"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MiadStudioMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    paceOptions.forEach { pace ->
                        val paceStr = fmt(pace)
                        MiadStudioPill(
                            label = if (isArabic) "$paceStr يومياً" else "+$paceStr/day",
                            selected = extraPerDay == pace,
                            onClick = { extraPerDay = pace },
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFF0B0F18).copy(alpha = 0.72f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(13.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (totalQada > 0) {
                        AnimatedNumberText(
                            text = if (isArabic) {
                                "تنتهي خلال $daysStr يوماً · قرابة $monthsStr شهراً"
                            } else {
                                "Finishes in $daysStr days · approx. $monthsStr months"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = accent,
                            maxLines = 2
                        )
                    } else {
                        Text(
                            text = if (isArabic) {
                                "لا توجد صلوات فائتة متبقية · الحمد لله"
                            } else {
                                "No pending Qada prayers · Alhamdulillah"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF4ADE80)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IqamaSettingsStudioDialog(
    config: MiadConfig,
    accent: Color,
    iqamaEmerald: Color,
    onChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = config.isArabic
    val obligatoryPrayers = remember { PrayerName.entries.filter { it.isObligatory } }
    var enabled by remember { mutableStateOf(PrayerEngine.isIqamaCountdownEnabled(context)) }
    var offsets by remember {
        mutableStateOf(
            obligatoryPrayers.associateWith { p ->
                PrayerEngine.readIqamaOffsetMinutes(context, p.name)
            }
        )
    }

    fun fmtMin(minutes: Int): String {
        val num = CountdownCalculator.applyNumeralStyle(minutes.toString(), config.numeralStyle)
        return if (isArabic) "$num د" else "${num}m"
    }

    MiadStudioDialog(
        title = if (isArabic) "أوقات الإقامة" else "Iqama Countdown Times",
        subtitle = if (isArabic) {
            "العد التنازلي المباشر بين الأذان والإقامة"
        } else {
            "Live post-Adhan countdown before Iqama"
        },
        isArabic = isArabic,
        accent = if (enabled) iqamaEmerald else accent,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiadStudioSecondaryButton(
                    label = if (isArabic) "افتراضي مصر" else "Egypt Defaults",
                    onClick = {
                        obligatoryPrayers.forEach { p ->
                            PrayerEngine.saveIqamaOffsetMinutes(
                                context,
                                p.name,
                                PrayerEngine.defaultIqamaOffsetMinutes(p.name)
                            )
                        }
                        offsets = obligatoryPrayers.associateWith { p ->
                            PrayerEngine.readIqamaOffsetMinutes(context, p.name)
                        }
                        onChanged()
                    },
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                MiadStudioPrimaryButton(
                    label = if (isArabic) "تم" else "Done",
                    onClick = onDismiss,
                    accent = if (enabled) iqamaEmerald else accent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiadStudioToggleRow(
                title = if (isArabic) "تفعيل عدّاد الإقامة بعد الأذان" else "Enable Post-Adhan Iqama Countdown",
                subtitle = if (isArabic) {
                    "يظهر تلقائياً في شاشة الصلاة والإشعار المباشر"
                } else {
                    "Morphs the Prayer Hero & Live Notification during Iqama window"
                },
                checked = enabled,
                onCheckedChange = { next ->
                    enabled = next
                    PrayerEngine.setIqamaCountdownEnabled(context, next)
                    onChanged()
                },
                accent = iqamaEmerald
            )

            MiadStudioSectionLabel(
                text = if (isArabic) "دقائق الانتظار لكل صلاة (٥ – ٤٥ د)" else "Minutes per prayer (5 – 45 min)"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                obligatoryPrayers.forEach { prayer ->
                    val mins = offsets[prayer] ?: PrayerEngine.defaultIqamaOffsetMinutes(prayer.name)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = prayerIconFor(prayer),
                                contentDescription = null,
                                tint = if (enabled) iqamaEmerald else MiadStudioMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isArabic) prayer.labelAr else prayer.labelEn,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (enabled) MiadStudioInk else MiadStudioMuted
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val canDec = enabled && mins > 5
                            val canInc = enabled && mins < 45
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .miadPressable(enabled = canDec, scaleDown = 0.90f) {
                                        val next = (mins - 1).coerceIn(5, 45)
                                        PrayerEngine.saveIqamaOffsetMinutes(context, prayer.name, next)
                                        offsets = offsets + (prayer to next)
                                        onChanged()
                                    }
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (canDec) 0.10f else 0.04f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "−",
                                    color = if (canDec) MiadStudioInk else MiadStudioMuted.copy(alpha = 0.40f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            AnimatedNumberText(
                                text = fmtMin(mins),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (enabled) iqamaEmerald else MiadStudioMuted
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .miadPressable(enabled = canInc, scaleDown = 0.90f) {
                                        val next = (mins + 1).coerceIn(5, 45)
                                        PrayerEngine.saveIqamaOffsetMinutes(context, prayer.name, next)
                                        offsets = offsets + (prayer to next)
                                        onChanged()
                                    }
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (canInc) 0.10f else 0.04f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+",
                                    color = if (canInc) MiadStudioInk else MiadStudioMuted.copy(alpha = 0.40f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
