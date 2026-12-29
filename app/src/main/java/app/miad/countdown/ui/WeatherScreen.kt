package app.miad.countdown.ui

import android.graphics.RectF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.FullWeatherReport
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.RadarMapResult
import app.miad.countdown.data.RadarRepository
import app.miad.countdown.data.SavedCity
import app.miad.countdown.data.WeatherAdvisor
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.data.WeatherWidgetConfig
import app.miad.countdown.data.formatTempValue
import app.miad.countdown.widget.MiadWeatherWidgetProvider
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WeatherScreen(
    countdownConfig: MiadConfig,
    weatherConfig: WeatherWidgetConfig,
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val repo = remember { WeatherRepository.getInstance(context) }

    val cities = remember(weatherConfig.activeCityId) { repo.readSavedCities() }
    val activeCityIdx = remember(cities, weatherConfig.activeCityId) {
        cities.indexOfFirst { it.id == weatherConfig.activeCityId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = activeCityIdx, pageCount = { cities.size.coerceAtLeast(1) })
    val reports = remember { mutableStateMapOf<String, FullWeatherReport>() }
    var refreshing by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }

    LaunchedEffect(activeCityIdx) {
        if (pagerState.currentPage != activeCityIdx && activeCityIdx < cities.size) {
            pagerState.scrollToPage(activeCityIdx)
        }
    }

    // Seed cached reports & fetch fresh data for active page
    LaunchedEffect(cities) {
        cities.forEach { c ->
            repo.readCachedReport(c.id)?.let { reports[c.id] = it }
        }
    }

    val currentCity = cities.getOrNull(pagerState.currentPage) ?: cities.first()
    LaunchedEffect(currentCity.id) {
        refreshing = true
        loadFailed = false
        val fresh = repo.fetchFullReport(currentCity, force = false)
        if (fresh != null) {
            reports[currentCity.id] = fresh
            MiadWeatherWidgetProvider.updateAllWidgets(context)
        } else if (reports[currentCity.id] == null) {
            loadFailed = true
        }
        refreshing = false
    }

    val currentReport = reports[currentCity.id]
    val effective = weatherConfig.effectiveConfig(countdownConfig)
    val palette = remember(effective.theme) { effective.theme.resolvePalette(context) }
    val accent = Color(effective.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val dayPhase = remember { ThemeArtworkRenderer.currentDayPhase(context = context) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, effective.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)
    val cardBg = if (palette.isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.075f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.13f)
    val isArabic = effective.isArabic

    val transition = rememberInfiniteTransition(label = "weather_sky")
    val animPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(topBg, bottomBg)))
    ) {
        // Full-screen living weather sky animation
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                val rect = RectF(0f, 0f, size.width, size.height)
                ThemeArtworkRenderer.drawSurfaceFinish(
                    canvas.nativeCanvas, rect, effective.surfaceFinish, palette,
                    effective.customAccentArgb ?: palette.defaultAccent, density
                )
                ThemeArtworkRenderer.drawLivingMotif(
                    context, canvas.nativeCanvas, rect, effective.copy(showWeather = true), palette,
                    effective.customAccentArgb ?: palette.defaultAccent,
                    currentReport?.sunProgress() ?: 0.5f, density, animPhase,
                    weather = currentReport?.toSnapshot()
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Calm top bar: Active city badge + Refresh + Share + Edit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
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
                        text = currentCity.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryText
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TopIconPill(
                        icon = Icons.Rounded.Refresh,
                        bg = cardBg,
                        border = cardBorder,
                        tint = if (refreshing) accent else primaryText,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                refreshing = true
                                val fresh = repo.fetchFullReport(currentCity, force = true)
                                if (fresh != null) {
                                    reports[currentCity.id] = fresh
                                    MiadWeatherWidgetProvider.updateAllWidgets(context)
                                }
                                refreshing = false
                            }
                        }
                    )
                    if (currentReport != null) {
                        TopIconPill(
                            icon = Icons.Rounded.Share,
                            bg = cardBg,
                            border = cardBorder,
                            tint = primaryText,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                PosterCardExporter.shareWeatherPosterCard(
                                    context, countdownConfig, weatherConfig, currentReport
                                )
                            }
                        )
                    }
                    TopIconPill(
                        icon = Icons.Rounded.Edit,
                        bg = cardBg,
                        border = cardBorder,
                        tint = primaryText,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenStudio()
                        }
                    )
                }
            }

            // Multi-city dots if user saved more than 1 city
            if (cities.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    cities.forEachIndexed { idx, _ ->
                        val selected = pagerState.currentPage == idx
                        val dotWidth by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (selected) 18.dp else 5.dp,
                            label = "city_dot"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(5.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(if (selected) accent else primaryText.copy(alpha = 0.25f))
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIdx ->
                val city = cities.getOrNull(pageIdx) ?: return@HorizontalPager
                val report = reports[city.id]
                CityWeatherPage(
                    city = city,
                    report = report,
                    loadFailed = loadFailed && city.id == currentCity.id,
                    onRetry = {
                        scope.launch {
                            refreshing = true
                            loadFailed = false
                            val fresh = repo.fetchFullReport(city, force = true)
                            if (fresh != null) {
                                reports[city.id] = fresh
                                MiadWeatherWidgetProvider.updateAllWidgets(context)
                            } else {
                                loadFailed = true
                            }
                            refreshing = false
                        }
                    },
                    config = effective,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accent = accent,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                )
            }
        }
    }
}

@Composable
private fun CityWeatherPage(
    city: SavedCity,
    report: FullWeatherReport?,
    loadFailed: Boolean,
    onRetry: () -> Unit,
    config: MiadConfig,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color
) {
    val isArabic = config.isArabic
    if (report == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Text(
                    text = if (loadFailed) {
                        if (isArabic) "تعذّر تحميل طقس ${city.name}. تحقق من الاتصال." else "Couldn't load weather for ${city.name}."
                    } else {
                        if (isArabic) "جاري تحميل طقس ${city.name}..." else "Loading ${city.name} weather..."
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = secondaryText,
                    textAlign = TextAlign.Center
                )
                if (loadFailed) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = primaryText, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isArabic) "إعادة المحاولة" else "Retry",
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryText
                        )
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Temperature Block with bespoke 3D Weather Icon
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (city.isGps) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = report.cityName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = primaryText
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Image(
                painter = painterResource(id = report.condition.iconResId(report.isDay)),
                contentDescription = report.conditionLabel(isArabic),
                modifier = Modifier.size(72.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                text = report.displayTemp(config.tempUnit, config.numeralStyle),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 92.sp,
                    lineHeight = 94.sp,
                    fontWeight = if (config.heroBold) FontWeight.Bold else FontWeight.Medium
                ),
                color = primaryText
            )
            Text(
                text = report.conditionLabel(isArabic),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic)}  ·  " +
                    (if (isArabic) "المحسوسة " else "Feels ") + report.displayFeelsLike(config.tempUnit, config.numeralStyle),
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryText
            )
        }

        // 1.5 Quiet Practical Weather Signal (ONLY appears when evening drop >=5C, wind >=30km/h, rain >=40%, or heat >=35C)
        val practicalSignal = remember(report, isArabic, config.tempUnit, config.numeralStyle) {
            WeatherAdvisor.practicalSignalLine(report, isArabic, config.tempUnit, config.numeralStyle)
        }
        if (practicalSignal != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x28F59E0B))
                    .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = practicalSignal,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = primaryText
                )
            }
        }

        // 2. Smart Outfit & Mood Advice Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = WeatherAdvisor.outfitAndMoodLine(report, isArabic),
                style = MaterialTheme.typography.bodyLarge,
                color = primaryText,
                modifier = Modifier.weight(1f)
            )
        }

        // 2.25 Smart "Best Window Today" (أفضل وقت للخروج — 100% offline from hourly forecast)
        val bestWindowText = remember(report, isArabic, config.tempUnit, config.numeralStyle) {
            val candidates = report.hourly.take(16)
            val best = candidates.minByOrNull { h ->
                val tempPenalty = kotlin.math.abs(h.tempC - 22.0) * 2.2
                val rainPenalty = h.precipProb * 1.4
                val nightPenalty = if (!h.isDay) 12.0 else 0.0
                tempPenalty + rainPenalty + nightPenalty
            }
            if (best != null) {
                val startTime = best.hourLabel(config.language, config.numeralStyle)
                val tempStr = app.miad.countdown.data.formatTempValue(best.tempC, config.tempUnit, config.numeralStyle)
                val rainStr = app.miad.countdown.data.CountdownCalculator.applyNumeralStyle("${best.precipProb}%", config.numeralStyle)
                if (isArabic) {
                    "أفضل وقت للخروج اليوم: حوالي $startTime ($tempStr · احتمال مطر $rainStr)"
                } else {
                    "Best window outdoors: around $startTime ($tempStr · $rainStr rain)"
                }
            } else null
        }
        if (bestWindowText != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                Text(
                    text = bestWindowText,
                    style = MaterialTheme.typography.labelLarge,
                    color = primaryText,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2.5 Unique Signature Card: Sky Moments & Miad Target Date Weather Outlook
        SkyMomentsAndOutlookCard(
            countdownConfig = config,
            report = report,
            primaryText = primaryText,
            secondaryText = secondaryText,
            accent = accent,
            cardBg = cardBg,
            cardBorder = cardBorder
        )

        // 3. 24-Hour Temperature Curve + Scrollable Hourly Strip
        if (report.hourly.isNotEmpty()) {
            WeatherCard(cardBg, cardBorder) {
                Text(
                    text = if (isArabic) "التوقعات خلال 24 ساعة" else "24-Hour Forecast",
                    style = MaterialTheme.typography.labelLarge,
                    color = secondaryText
                )
                Spacer(modifier = Modifier.height(12.dp))
                HourlyCurveCanvas(
                    report = report,
                    accent = accent,
                    track = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    report.hourly.take(18).forEachIndexed { idx, pt ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (idx == 0) (if (isArabic) "الآن" else "Now")
                                else pt.hourLabel(config.language, config.numeralStyle),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (idx == 0) accent else secondaryText
                            )
                            Image(
                                painter = painterResource(id = pt.condition.iconResId(pt.isDay)),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                contentScale = ContentScale.Fit
                            )
                            Text(
                                text = formatTempValue(pt.tempC, config.tempUnit, config.numeralStyle),
                                style = MaterialTheme.typography.labelLarge,
                                color = primaryText
                            )
                            if (pt.precipProb >= 15) {
                                Text(
                                    text = CountdownCalculator.applyNumeralStyle("${pt.precipProb}%", config.numeralStyle),
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                    color = Color(0xFF60A5FA)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. 7-Day Forecast with Gradient Range Bars
        if (report.daily.isNotEmpty()) {
            val weekMin = report.daily.minOf { it.minTempC }
            val weekMax = report.daily.maxOf { it.maxTempC }.coerceAtLeast(weekMin + 1.0)
            WeatherCard(cardBg, cardBorder) {
                Text(
                    text = if (isArabic) "توقعات 7 أيام" else "7-Day Forecast",
                    style = MaterialTheme.typography.labelLarge,
                    color = secondaryText
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    report.daily.forEachIndexed { idx, day ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = day.dayName(idx, isArabic),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = primaryText,
                                maxLines = 1,
                                modifier = Modifier.width(70.dp)
                            )
                            Image(
                                painter = painterResource(id = day.condition.iconResId(true)),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                contentScale = ContentScale.Fit
                            )
                            Text(
                                text = formatTempValue(day.minTempC, config.tempUnit, config.numeralStyle),
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText,
                                maxLines = 1,
                                modifier = Modifier.width(38.dp),
                                textAlign = TextAlign.End
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(cardBorder)
                            ) {
                                val startFrac = ((day.minTempC - weekMin) / (weekMax - weekMin)).toFloat().coerceIn(0f, 0.9f)
                                val endFrac = ((day.maxTempC - weekMin) / (weekMax - weekMin)).toFloat().coerceIn(startFrac + 0.1f, 1f)
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    // Mirror bar in RTL so min aligns toward the right (min label) and max toward the left (max label)
                                    val x1 = if (isArabic) size.width * (1f - endFrac) else size.width * startFrac
                                    val x2 = if (isArabic) size.width * (1f - startFrac) else size.width * endFrac
                                    val grad = if (isArabic) {
                                        listOf(accent, accent.copy(alpha = 0.55f))
                                    } else {
                                        listOf(accent.copy(alpha = 0.55f), accent)
                                    }
                                    drawLine(
                                        brush = Brush.horizontalGradient(grad),
                                        start = Offset(x1, size.height / 2f),
                                        end = Offset(x2, size.height / 2f),
                                        strokeWidth = size.height,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                            Text(
                                text = formatTempValue(day.maxTempC, config.tempUnit, config.numeralStyle),
                                style = MaterialTheme.typography.labelLarge,
                                color = primaryText,
                                maxLines = 1,
                                modifier = Modifier.width(38.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4.5 Live RainViewer Precipitation Radar Map Card
        LiveRadarCard(
            city = city,
            isArabic = isArabic,
            numeralStyle = config.numeralStyle,
            accent = accent,
            primaryText = primaryText,
            secondaryText = secondaryText,
            cardBg = cardBg,
            cardBorder = cardBorder
        )

        // 5. Live Sun & Moon Trajectory Arc Card
        WeatherCard(cardBg, cardBorder) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "الشمس والقمر" else "Sun & Moon",
                    style = MaterialTheme.typography.labelLarge,
                    color = secondaryText
                )
                Text(
                    text = WeatherAdvisor.moonPhaseLabel(System.currentTimeMillis(), isArabic),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            SunArcCanvas(
                progress = report.sunProgress(),
                accent = accent,
                track = cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = (if (isArabic) "الشروق " else "Sunrise ") +
                        WeatherAdvisor.formatClockTime(report.sunriseEpochMillis, config.numeralStyle),
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText
                )
                Text(
                    text = (if (isArabic) "الغروب " else "Sunset ") +
                        WeatherAdvisor.formatClockTime(report.sunsetEpochMillis, config.numeralStyle),
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText
                )
            }
        }

        // 6. Unified 2×3 Glass Bento Metrics Card (calmer hierarchy, zero box clutter)
        val num = { s: String -> CountdownCalculator.applyNumeralStyle(s, config.numeralStyle) }
        WeatherCard(cardBg, cardBorder) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BentoMetricCell(
                        icon = Icons.Rounded.WaterDrop,
                        label = if (isArabic) "الرطوبة" else "Humidity",
                        value = num("${report.humidity}%"),
                        sub = if (report.humidity > 70) (if (isArabic) "رطب" else "Humid") else (if (isArabic) "مريح" else "Comfortable"),
                        primary = primaryText, secondary = secondaryText, accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                    BentoMetricCell(
                        icon = Icons.Rounded.Air,
                        label = if (isArabic) "الرياح" else "Wind",
                        value = num("${report.windKmh.roundToInt()}") + if (isArabic) " كم/س" else " km/h",
                        sub = WeatherAdvisor.windCompass(report.windDirDeg, isArabic),
                        primary = primaryText, secondary = secondaryText, accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BentoMetricCell(
                        icon = Icons.Rounded.WbSunny,
                        label = if (isArabic) "الأشعة فوق البنفسجية" else "UV Index",
                        value = num(String.format(java.util.Locale.US, "%.1f", report.uvIndex)),
                        sub = WeatherAdvisor.uvLabel(report.uvIndex, isArabic),
                        primary = primaryText, secondary = secondaryText, accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                    BentoMetricCell(
                        icon = Icons.Rounded.Thermostat,
                        label = if (isArabic) "جودة الهواء" else "Air Quality",
                        value = num("${report.aqiUs}"),
                        sub = WeatherAdvisor.aqiLabel(report.aqiUs, isArabic),
                        primary = primaryText, secondary = secondaryText, accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BentoMetricCell(
                        icon = Icons.Rounded.Visibility,
                        label = if (isArabic) "الرؤية" else "Visibility",
                        value = num("${report.visibilityKm.roundToInt()}") + if (isArabic) " كم" else " km",
                        sub = if (report.visibilityKm >= 8.0) (if (isArabic) "واضحة" else "Clear") else (if (isArabic) "محدودة" else "Hazy"),
                        primary = primaryText, secondary = secondaryText, accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                    BentoMetricCell(
                        icon = Icons.Rounded.Compress,
                        label = if (isArabic) "الضغط الجوي" else "Pressure",
                        value = num("${report.pressureHpa.roundToInt()}"),
                        sub = if (isArabic) "هكتوباسكال" else "hPa",
                        primary = primaryText, secondary = secondaryText, accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(app.miad.countdown.ui.theme.MiadDesignTokens.DockBottomClearance))
    }
}

@Composable
private fun BentoMetricCell(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    primary: Color,
    secondary: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = secondary, maxLines = 1)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
            color = primary,
            maxLines = 1
        )
        Text(text = sub, style = MaterialTheme.typography.labelMedium, color = secondary, maxLines = 1)
    }
}

@Composable
private fun WeatherCard(
    bg: Color,
    border: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    cardBg: Color,
    cardBorder: Color,
    primary: Color,
    secondary: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = secondary)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
            color = primary
        )
        Text(text = sub, style = MaterialTheme.typography.labelMedium, color = secondary)
    }
}

@Composable
private fun HourlyCurveCanvas(
    report: FullWeatherReport,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier
) {
    val pts = report.hourly.take(12)
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val curvePath = remember { Path() }
    Canvas(modifier = modifier) {
        if (pts.size < 2) return@Canvas
        val minT = pts.minOf { it.tempC }
        val maxT = pts.maxOf { it.tempC }.coerceAtLeast(minT + 1.5)
        val step = size.width / (pts.size - 1)
        val padV = 6.dp.toPx()
        val usableH = (size.height - padV * 2f).coerceAtLeast(10f)

        val coords = pts.mapIndexed { idx, p ->
            val x = if (isRtl) size.width - idx * step else idx * step
            val norm = ((p.tempC - minT) / (maxT - minT)).toFloat().coerceIn(0f, 1f)
            val y = size.height - padV - norm * usableH
            Offset(x, y)
        }

        curvePath.reset()
        curvePath.moveTo(coords[0].x, coords[0].y)
        for (i in 0 until coords.lastIndex) {
            val c = (coords[i].x + coords[i + 1].x) / 2f
            curvePath.cubicTo(c, coords[i].y, c, coords[i + 1].y, coords[i + 1].x, coords[i + 1].y)
        }
        drawPath(curvePath, color = accent, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
        coords.forEach { pt ->
            drawCircle(color = accent, radius = 3.dp.toPx(), center = pt)
        }
        drawLine(
            color = track,
            start = Offset(0f, size.height - 1.dp.toPx()),
            end = Offset(size.width, size.height - 1.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
    }
}

@Composable
private fun SunArcCanvas(
    progress: Float,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val horizonY = size.height - 10.dp.toPx()
        val padH = 24.dp.toPx()
        val arcW = (size.width - padH * 2f).coerceAtLeast(40f)
        val arcH = (horizonY - 12.dp.toPx()).coerceAtLeast(24f)

        drawLine(
            color = track,
            start = Offset(0f, horizonY),
            end = Offset(size.width, horizonY),
            strokeWidth = 1.dp.toPx()
        )
        drawArc(
            color = track,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(padH, horizonY - arcH),
            size = androidx.compose.ui.geometry.Size(arcW, arcH * 2f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = accent,
            startAngle = 180f,
            sweepAngle = 180f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(padH, horizonY - arcH),
            size = androidx.compose.ui.geometry.Size(arcW, arcH * 2f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        val rad = PI * (1.0 - progress.coerceIn(0f, 1f))
        val cx = padH + arcW / 2f + (arcW / 2f) * cos(rad).toFloat()
        val cy = horizonY - arcH * sin(rad).toFloat()
        drawCircle(color = accent.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
private fun TopIconPill(
    icon: ImageVector,
    bg: Color,
    border: Color,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LiveRadarCard(
    city: SavedCity,
    isArabic: Boolean,
    numeralStyle: app.miad.countdown.data.NumeralStyle,
    accent: Color,
    primaryText: Color,
    secondaryText: Color,
    cardBg: Color,
    cardBorder: Color
) {
    var radar by remember(city.id) { mutableStateOf<RadarMapResult?>(null) }
    var loading by remember(city.id) { mutableStateOf(true) }

    LaunchedEffect(city.id, city.latitude, city.longitude) {
        loading = true
        radar = RadarRepository.fetchRadarMap(city.latitude, city.longitude, accent.toArgb())
        loading = false
    }

    WeatherCard(cardBg, cardBorder) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Radar, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                Text(
                    text = if (isArabic) "رادار الأمطار المباشر" else "Live Precipitation Radar",
                    style = MaterialTheme.typography.labelLarge,
                    color = secondaryText
                )
            }
            val ts = radar?.radarTimestampMillis?.let { WeatherAdvisor.formatClockTime(it, numeralStyle) }
            if (ts != null) {
                Text(
                    text = ts,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0D111A))
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            val res = radar
            if (res != null) {
                Image(
                    bitmap = res.bitmap.asImageBitmap(),
                    contentDescription = "Weather Radar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = if (loading) {
                        if (isArabic) "جاري تحميل خريطة الرادار..." else "Loading live radar..."
                    } else {
                        if (isArabic) "تعذر تحميل الرادار حالياً" else "Radar unavailable right now"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = primaryText.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun SkyMomentsAndOutlookCard(
    countdownConfig: MiadConfig,
    report: FullWeatherReport,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color
) {
    val isArabic = countdownConfig.isArabic
    val (skyLabel, skyDur) = WeatherAdvisor.nextSkyEventCountdown(
        report, isArabic, countdownConfig.numeralStyle
    )
    val stargazing = WeatherAdvisor.stargazingLabel(report, isArabic, countdownConfig.numeralStyle)
    val (outlookTitle, outlookDetail) = WeatherAdvisor.targetDateOutlook(countdownConfig, report)

    WeatherCard(cardBg, cardBorder) {
        Text(
            text = if (isArabic) "لحظات السماء وميعاد" else "Sky Moments & Miad",
            style = MaterialTheme.typography.labelLarge,
            color = secondaryText
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = skyLabel, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = skyDur,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accent
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isArabic) "صفاء السماء للنجوم" else "Stargazing Clarity",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stargazing,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = primaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(cardBorder)
        )
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = outlookTitle,
            style = MaterialTheme.typography.labelMedium,
            color = accent
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = outlookDetail,
            style = MaterialTheme.typography.bodyMedium,
            color = primaryText
        )
    }
}
