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
    var checkedPrayers by remember { mutableStateOf(prayerRepo.readCheckedPrayersToday()) }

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

                // 2. Translucent Glass 6-Prayer Schedule Card (fits cleanly on screen!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isArabic) "مواقيت اليوم" else "Today's Prayer Times",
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

                    schedule.entries.forEach { entry ->
                        val isNextToday = !schedule.isNextPrayerTomorrow && entry.name == schedule.nextPrayer.name
                        val passed = entry.epochMillis < nowMillis && !isNextToday
                        val isChecked = entry.name.isObligatory && checkedPrayers.contains(entry.name)
                        val weatherBadge = remember(cachedWeather, entry.epochMillis, config.tempUnit, config.numeralStyle) {
                            app.miad.countdown.data.WeatherAdvisor.weatherBadgeForEpoch(
                                report = cachedWeather,
                                epochMillis = entry.epochMillis,
                                tempUnit = config.tempUnit,
                                numeralStyle = config.numeralStyle
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(if (isNextToday) accent.copy(alpha = 0.20f) else Color.Transparent)
                                .border(
                                    width = if (isNextToday) 1.dp else 0.dp,
                                    color = if (isNextToday) accent.copy(alpha = 0.60f) else Color.Transparent,
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .then(
                                    if (entry.name.isObligatory) {
                                        Modifier.clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            prayerRepo.togglePrayerCheckedToday(entry.name)
                                            checkedPrayers = prayerRepo.readCheckedPrayersToday()
                                        }
                                    } else Modifier
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                if (entry.name.isObligatory) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isChecked) Color(0xFF22C55E)
                                                else Color.Transparent
                                            )
                                            .border(
                                                width = 1.2.dp,
                                                color = when {
                                                    isChecked -> Color(0xFF22C55E)
                                                    isNextToday -> accent.copy(alpha = 0.7f)
                                                    else -> secondaryText.copy(alpha = 0.35f)
                                                },
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isChecked) {
                                            Text(
                                                text = "✓",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                ),
                                                color = Color(0xFF07120C)
                                            )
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
                                val emblemRes = when (entry.name) {
                                    PrayerName.FAJR -> app.miad.countdown.R.drawable.ic_prayer_fajr
                                    PrayerName.DHUHR -> app.miad.countdown.R.drawable.ic_prayer_dhuhr
                                    PrayerName.ASR -> app.miad.countdown.R.drawable.ic_prayer_asr
                                    PrayerName.MAGHRIB -> app.miad.countdown.R.drawable.ic_prayer_maghrib
                                    PrayerName.ISHA -> app.miad.countdown.R.drawable.ic_prayer_isha
                                    else -> null
                                }
                                if (emblemRes != null) {
                                    androidx.compose.foundation.Image(
                                        painter = androidx.compose.ui.res.painterResource(id = emblemRes),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                    )
                                }
                                Text(
                                    text = if (isArabic) entry.name.labelAr else entry.name.labelEn,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isNextToday) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = when {
                                        isChecked -> primaryText.copy(alpha = 0.72f)
                                        isNextToday -> primaryText
                                        passed -> secondaryText.copy(alpha = 0.60f)
                                        else -> primaryText
                                    }
                                )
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
