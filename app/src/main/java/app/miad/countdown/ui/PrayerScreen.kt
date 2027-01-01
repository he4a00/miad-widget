package app.miad.countdown.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerConfig
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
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
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    val prayerRepo = remember { app.miad.countdown.data.PrayerRepository.getInstance(context) }
    val activeCity = remember(activeCityId) { weatherRepo.getActiveCity() }
    val cityUtcOffset = remember(activeCity.id) { weatherRepo.readCityUtcOffsetSeconds(activeCity.id) }
    val cachedWeather = remember(activeCity.id) { weatherRepo.readCachedReport(activeCity.id) }
    var selectedDayOffset by remember { mutableStateOf(0) } // 0 = Today, -1 = Yesterday, ..., -6
    var prayerStatuses by remember(selectedDayOffset) { mutableStateOf(prayerRepo.readPrayerStatuses(selectedDayOffset)) }
    var statusSheetPrayer by remember { mutableStateOf<PrayerName?>(null) }
    var showPostPrayerBanner by remember { mutableStateOf(false) }
    val checkedPrayers = remember(prayerStatuses) { prayerStatuses.filterValues { it.isCompleted }.keys }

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

    val isArabic = config.isArabic
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val dayPhase = remember(nowMillis / 60_000L) { ThemeArtworkRenderer.currentDayPhase(nowMillis, context) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)
    val cardBg = if (palette.isLight) Color.Black.copy(alpha = 0.06f) else Color(0x52090D18)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.14f)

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
            val prayerStreak = remember(checkedPrayers, showPrayerStats) {
                app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                    .computeSnapshot(app.miad.countdown.data.HabitTrack.PRAYER).currentStreak
            }
            if (showPrayerStats) {
                StreakStatsSheetDialog(
                    track = app.miad.countdown.data.HabitTrack.PRAYER,
                    config = config,
                    accent = accent,
                    onDismiss = { showPrayerStats = false }
                )
            }

            // Minimal top bar: City pill + Streak + Qibla + Edit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    Text(
                        text = schedule.cityName,
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryText
                    )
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
                            .clip(RoundedCornerShape(100.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showQiblaSheet = true
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Explore,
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
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenStudio()
                            },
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
                    .verticalScroll(rememberScrollState())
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
                            .clip(RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showHijriCalendar = true
                            }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x22F5C86B))
                                .border(1.dp, Color(0x55F5C86B), RoundedCornerShape(16.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showRamadanSheet = true
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    Text(
                        text = nextTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = secondaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))

                    // Guaranteed LTR orientation so HH : MM : SS ALWAYS reads Hours : Minutes : Seconds!
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "$remH : $remM : $remS",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 48.sp,
                                lineHeight = 52.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = primaryText
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(100.dp))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = PrayerEngine.formatTime12h(
                                schedule.nextPrayer.epochMillis, isArabic, config.numeralStyle, schedule.utcOffsetSeconds
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (isArabic) "بداية الضحى ☀" else "Duha Starts ☀",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                            Text(
                                text = duhaText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (isArabic) "الثلث الأخير 🌙" else "Last Third 🌙",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                .clip(RoundedCornerShape(100.dp))
                                .background(accent.copy(alpha = 0.20f))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                                .clickable(enabled = !occasionAdded) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(
                                        0.8.dp,
                                        if (selected) accent.copy(alpha = 0.70f) else cardBorder,
                                        RoundedCornerShape(100.dp)
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedDayOffset = offset
                                        prayerStatuses = prayerRepo.readPrayerStatuses(offset)
                                        showPostPrayerBanner = false
                                    }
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
                            val st = prayerStatuses[p] ?: app.miad.countdown.data.PrayerLogStatus.UNLOGGED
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
                            val isFutureToday = selectedDayOffset == 0 && entry.epochMillis > nowMillis
                            val passed = selectedDayOffset < 0 || (entry.epochMillis <= nowMillis && !isNextToday)
                            val status = if (entry.name.isObligatory) {
                                prayerStatuses[entry.name] ?: app.miad.countdown.data.PrayerLogStatus.UNLOGGED
                            } else app.miad.countdown.data.PrayerLogStatus.UNLOGGED
                            val isLogged = status != app.miad.countdown.data.PrayerLogStatus.UNLOGGED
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

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        when {
                                            isNextToday -> accent.copy(alpha = 0.20f)
                                            status == app.miad.countdown.data.PrayerLogStatus.MISSED -> Color(0x18F87171)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isNextToday) 1.dp else 0.dp,
                                        color = if (isNextToday) accent.copy(alpha = 0.60f) else Color.Transparent,
                                        shape = RoundedCornerShape(13.dp)
                                    )
                                    .then(
                                        if (entry.name.isObligatory && !isFutureToday) {
                                            Modifier.clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                statusSheetPrayer = entry.name
                                            }
                                        } else Modifier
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
                                                        isFutureToday -> secondaryText.copy(alpha = 0.20f)
                                                        isNextToday -> accent.copy(alpha = 0.75f)
                                                        else -> secondaryText.copy(alpha = 0.45f)
                                                    },
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when (status) {
                                                app.miad.countdown.data.PrayerLogStatus.ON_TIME,
                                                app.miad.countdown.data.PrayerLogStatus.CONGREGATION,
                                                app.miad.countdown.data.PrayerLogStatus.LATE -> {
                                                    Text(
                                                        text = "✓",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 11.sp
                                                        ),
                                                        color = Color(0xFF07120C)
                                                    )
                                                }
                                                app.miad.countdown.data.PrayerLogStatus.MISSED -> {
                                                    Text(
                                                        text = "!",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp
                                                        ),
                                                        color = Color(0xFF1F0707)
                                                    )
                                                }
                                                else -> Unit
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
                                            fontWeight = if (isNextToday) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = when {
                                            status.isCompleted -> primaryText.copy(alpha = 0.85f)
                                            isNextToday -> primaryText
                                            isFutureToday -> secondaryText.copy(alpha = 0.65f)
                                            passed -> primaryText.copy(alpha = 0.90f)
                                            else -> primaryText
                                        }
                                    )

                                    if (entry.name.isObligatory && isLogged) {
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
                                                fontWeight = if (isNextToday) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isNextToday) accent else secondaryText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 1-Tap Post-Prayer Adhkar Nudge after logging a prayer
                    if (showPostPrayerBanner) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x2222C55E))
                                .border(0.8.dp, Color(0x664ADE80), RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showPostPrayerBanner = false
                                    onOpenPostPrayerAdhkar()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "تقبّل الله 🤍 · اقرأ أذكار بعد الصلاة ←" else "Accepted 🤍 · Open Post-Prayer Adhkar →",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF4ADE80)
                            )
                            Text(
                                text = "✕",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText,
                                modifier = Modifier.clickable { showPostPrayerBanner = false }
                            )
                        }
                    }
                }

                // Compact Prayer Status Picker Dialog
                val activeSheetPrayer = statusSheetPrayer
                if (activeSheetPrayer != null) {
                    val curStatus = prayerStatuses[activeSheetPrayer] ?: app.miad.countdown.data.PrayerLogStatus.UNLOGGED
                    PrayerStatusPickerDialog(
                        prayer = activeSheetPrayer,
                        currentStatus = curStatus,
                        dayLabel = dayLabels.firstOrNull { it.first == selectedDayOffset }?.second ?: "",
                        isArabic = isArabic,
                        accent = accent,
                        onSelectStatus = { newStatus ->
                            haptic.performHapticFeedback(
                                if (newStatus.isCompleted) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                            )
                            prayerRepo.setPrayerStatus(activeSheetPrayer, newStatus, selectedDayOffset)
                            prayerStatuses = prayerRepo.readPrayerStatuses(selectedDayOffset)
                            statusSheetPrayer = null
                            if (selectedDayOffset == 0 && newStatus.isCompleted) {
                                showPostPrayerBanner = true
                            }
                            app.miad.countdown.widget.MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                        },
                        onDismiss = { statusSheetPrayer = null }
                    )
                }

                // 3. Calm 1-Tap Qibla Launcher Card (opens declination-corrected QiblaCompassDialog)
                val qiblaDegStr = CountdownCalculator.applyNumeralStyle(
                    "${schedule.qiblaDegrees.roundToInt()}°",
                    config.numeralStyle
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showQiblaSheet = true
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        Column {
                            Text(
                                text = if (isArabic) "بوصلة القبلة الدقيقة" else "Qibla Compass",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = primaryText
                            )
                            Text(
                                text = if (isArabic) "اتجاه الكعبة $qiblaDegStr من الشمال · اضغط للفتح" else "Kaaba bearing $qiblaDegStr from North · Tap to open",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText
                            )
                        }
                    }
                    Text(
                        text = qiblaDegStr,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent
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
    status: app.miad.countdown.data.PrayerLogStatus,
    fallback: Color
): Color = when (status) {
    app.miad.countdown.data.PrayerLogStatus.ON_TIME -> Color(0xFF4ADE80)
    app.miad.countdown.data.PrayerLogStatus.CONGREGATION -> Color(0xFFF5C86B)
    app.miad.countdown.data.PrayerLogStatus.LATE -> Color(0xFFFB923C)
    app.miad.countdown.data.PrayerLogStatus.MISSED -> Color(0xFFF87171)
    app.miad.countdown.data.PrayerLogStatus.UNLOGGED -> fallback
}

@Composable
private fun PrayerStatusPickerDialog(
    prayer: PrayerName,
    currentStatus: app.miad.countdown.data.PrayerLogStatus,
    dayLabel: String,
    isArabic: Boolean,
    accent: Color,
    onSelectStatus: (app.miad.countdown.data.PrayerLogStatus) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        Triple(
            app.miad.countdown.data.PrayerLogStatus.ON_TIME,
            if (isArabic) "في وقتها" else "On Time",
            if (isArabic) "أُدّيت في وقتها المحدد" else "Prayed within its prescribed window"
        ),
        Triple(
            app.miad.countdown.data.PrayerLogStatus.CONGREGATION,
            if (isArabic) "في جماعة" else "In Congregation",
            if (isArabic) "في المسجد أو جماعة (٢٧ درجة)" else "Prayed in Jama'ah (27× reward)"
        ),
        Triple(
            app.miad.countdown.data.PrayerLogStatus.LATE,
            if (isArabic) "متأخرة / قضاءً" else "Late / Made Up",
            if (isArabic) "أُدّيت بعد خروج وقتها" else "Prayed after its window ended"
        ),
        Triple(
            app.miad.countdown.data.PrayerLogStatus.MISSED,
            if (isArabic) "فاتتني" else "Missed",
            if (isArabic) "تُضاف تلقائياً إلى سجل القضاء (+١)" else "Automatically adds +1 to your Qada tracker"
        )
    )

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF101522))
                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isArabic) "تسجيل صلاة ${prayer.labelAr}" else "Log ${prayer.labelEn} Prayer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF8F1E3)
                    )
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color(0xFFF8F1E3), style = MaterialTheme.typography.labelMedium)
                }
            }

            options.forEach { (status, title, subtitle) ->
                val selected = currentStatus == status
                val stColor = prayerStatusColor(status, accent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) stColor.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
                        .border(
                            width = if (selected) 1.3.dp else 0.8.dp,
                            color = if (selected) stColor else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectStatus(status) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            color = if (selected) stColor else Color(0xFFF8F1E3)
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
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

            if (currentStatus != app.miad.countdown.data.PrayerLogStatus.UNLOGGED) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .clickable { onSelectStatus(app.miad.countdown.data.PrayerLogStatus.UNLOGGED) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isArabic) "إزالة التسجيل" else "Clear Status",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}
