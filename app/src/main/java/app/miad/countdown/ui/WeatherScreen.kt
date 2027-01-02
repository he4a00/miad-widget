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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.miad.countdown.data.WeatherSnapshot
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

    var citiesVersion by remember { mutableStateOf(0) }
    var showCitySwitcher by remember { mutableStateOf(false) }
    val cities = remember(weatherConfig.activeCityId, citiesVersion) { repo.readSavedCities() }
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
        repo.setActiveCity(currentCity.id)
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
                    weather = currentReport?.toSnapshot(),
                    preferWeatherArtwork = true
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            var headerScrolled by remember { mutableStateOf(false) }

            // Scroll-reactive frosted top bar (Apple Weather style: shows City · Temp on scroll)
            MiadScrollAwareHeader(
                isScrolled = headerScrolled,
                isLight = palette.isLight
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val collapsedTemp = if (headerScrolled && currentReport != null) {
                        " · ${currentReport.displayTemp(effective.tempUnit, effective.numeralStyle)}"
                    } else ""
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                            .miadPressable { showCitySwitcher = true }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Text(
                            text = "${currentCity.name}$collapsedTemp",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = primaryText
                        )
                        Text(
                            text = "▾",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TopIconPill(
                            icon = Icons.Rounded.Refresh,
                            bg = cardBg,
                            border = cardBorder,
                            tint = if (refreshing) accent else primaryText,
                            onClick = {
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
                            onClick = { onOpenStudio() }
                        )
                    }
                }
            }

            if (showCitySwitcher) {
                var searchQuery by remember { mutableStateOf("") }
                var searchResults by remember { mutableStateOf<List<app.miad.countdown.data.CitySearchResult>>(emptyList()) }
                var searching by remember { mutableStateOf(false) }

                val quickPresets = remember(isArabic) {
                    listOf(
                        SavedCity("cairo", if (isArabic) "القاهرة" else "Cairo", "", if (isArabic) "مصر" else "Egypt", 30.0444, 31.2357, isGps = false),
                        SavedCity("alexandria", if (isArabic) "الإسكندرية" else "Alexandria", "", if (isArabic) "مصر" else "Egypt", 31.2001, 29.9187, isGps = false),
                        SavedCity("makkah", if (isArabic) "مكة المكرمة" else "Makkah", "", if (isArabic) "السعودية" else "Saudi Arabia", 21.4225, 39.8262, isGps = false),
                        SavedCity("madinah", if (isArabic) "المدينة المنورة" else "Madinah", "", if (isArabic) "السعودية" else "Saudi Arabia", 24.5247, 39.5692, isGps = false),
                        SavedCity("riyadh", if (isArabic) "الرياض" else "Riyadh", "", if (isArabic) "السعودية" else "Saudi Arabia", 24.7136, 46.6753, isGps = false),
                        SavedCity("dubai", if (isArabic) "دبي" else "Dubai", "", if (isArabic) "الإمارات" else "UAE", 25.2048, 55.2708, isGps = false)
                    )
                }

                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { showCitySwitcher = false },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    val sheetBg = if (palette.isLight) Color(0xFFF8FAFC) else Color(0xFF0E1320)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .heightIn(max = 620.dp)
                            .clip(app.miad.countdown.ui.theme.MiadDesignTokens.HeroShape)
                            .background(sheetBg)
                            .border(1.dp, cardBorder, app.miad.countdown.ui.theme.MiadDesignTokens.HeroShape)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isArabic) "مدن الطقس المحفوظة" else "Saved Weather Cities",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryText
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .clickable { showCitySwitcher = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", color = primaryText, style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        // Saved cities list
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            cities.forEachIndexed { idx, c ->
                                val isCur = idx == pagerState.currentPage
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isCur) accent.copy(alpha = 0.18f) else cardBg)
                                        .border(1.dp, if (isCur) accent else cardBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            repo.setActiveCity(c.id)
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                            MiadWeatherWidgetProvider.updateAllWidgets(context)
                                            showCitySwitcher = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = (if (c.isGps) "📍 " else "") + c.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = primaryText
                                    )
                                    if (cities.size > 1 && !c.isGps) {
                                        Text(
                                            text = if (isArabic) "حذف" else "Remove",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFF87171),
                                            modifier = Modifier.clickable {
                                                repo.removeCity(c.id)
                                                citiesVersion++
                                                MiadWeatherWidgetProvider.updateAllWidgets(context)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Quick search input
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(if (isArabic) "ابحث عن مدينة لإضافتها..." else "Search city to pin...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.22f))
                                    .border(1.dp, accent, RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (searchQuery.trim().length >= 2) {
                                            scope.launch {
                                                searching = true
                                                searchResults = repo.searchCities(searchQuery.trim(), isArabic)
                                                searching = false
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = if (searching) "..." else (if (isArabic) "بحث" else "Go"),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = primaryText
                                )
                            }
                        }

                        if (searchResults.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                searchResults.take(4).forEach { res ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(cardBg)
                                            .clickable {
                                                val saved = res.toSavedCity()
                                                val updated = repo.addOrSelectCity(saved)
                                                citiesVersion++
                                                val newIdx = updated.indexOfFirst { it.id == saved.id }.coerceAtLeast(0)
                                                scope.launch { pagerState.animateScrollToPage(newIdx) }
                                                MiadWeatherWidgetProvider.updateAllWidgets(context)
                                                showCitySwitcher = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val label = listOf(res.name, res.displaySubtitle()).filter { it.isNotBlank() }.joinToString(" · ")
                                        Text(label, style = MaterialTheme.typography.labelMedium, color = primaryText)
                                        Text("+", style = MaterialTheme.typography.labelLarge, color = accent)
                                    }
                                }
                            }
                        } else {
                            // 1-tap quick-pin presets
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickPresets.forEach { preset ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(cardBg)
                                            .border(0.8.dp, cardBorder, RoundedCornerShape(100.dp))
                                            .clickable {
                                                val updated = repo.addOrSelectCity(preset)
                                                citiesVersion++
                                                val newIdx = updated.indexOfFirst { it.id == preset.id }.coerceAtLeast(0)
                                                scope.launch { pagerState.animateScrollToPage(newIdx) }
                                                MiadWeatherWidgetProvider.updateAllWidgets(context)
                                                showCitySwitcher = false
                                            }
                                            .padding(horizontal = 11.dp, vertical = 6.dp)
                                    ) {
                                        Text("+ ${preset.name}", style = MaterialTheme.typography.labelSmall, color = primaryText)
                                    }
                                }
                            }
                        }
                    }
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
                    isRefreshing = refreshing && city.id == currentCity.id,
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
                    isLight = palette.isLight,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accent = accent,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    onScrolledChanged = { scrolled ->
                        if (pageIdx == pagerState.currentPage) {
                            headerScrolled = scrolled
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CityWeatherPage(
    city: SavedCity,
    report: FullWeatherReport?,
    isRefreshing: Boolean,
    loadFailed: Boolean,
    onRetry: () -> Unit,
    config: MiadConfig,
    isLight: Boolean,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    onScrolledChanged: (Boolean) -> Unit = {}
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
                            .miadPressable(onClick = onRetry)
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

    val scrollState = rememberScrollState()
    LaunchedEffect(scrollState.value > 180) {
        onScrolledChanged(scrollState.value > 180)
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRetry,
        modifier = Modifier.fillMaxSize()
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Temperature Block with bespoke 3D Weather Icon + Ambient Breathing Aura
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
            Box(contentAlignment = Alignment.Center) {
                AmbientBreathingAura(
                    color = accent,
                    modifier = Modifier.size(168.dp),
                    minAlpha = 0.05f,
                    maxAlpha = 0.14f
                )
                AnimatedNumberText(
                    text = report.displayTemp(config.tempUnit, config.numeralStyle),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 92.sp,
                        lineHeight = 94.sp,
                        fontWeight = if (config.heroBold) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = primaryText
                )
            }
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
            val yesterdayDeltaText = remember(report.yesterdayDeltaC, config.tempUnit, config.numeralStyle, isArabic) {
                WeatherAdvisor.yesterdayDeltaLabel(
                    deltaC = report.yesterdayDeltaC,
                    unit = config.tempUnit,
                    numeralStyle = config.numeralStyle,
                    isArabic = isArabic
                )
            }
            if (yesterdayDeltaText != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = yesterdayDeltaText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = secondaryText.copy(alpha = 0.90f)
                )
            }
        }

        val snapshot = remember(report) { report.toSnapshot() }

        // 1.25 Calm warm sand-tinted Dust / Khamsin Respiratory Shield (ONLY when elevated)
        if (snapshot.isDustAlert) {
            DustKhamsinShieldCard(
                snapshot = snapshot,
                isArabic = isArabic,
                isLight = isLight,
                numeralStyle = config.numeralStyle,
                primaryText = primaryText,
                secondaryText = secondaryText
            )
        }

        // 1.5 Unified Calm Daily Tip Card (merges Practical Signal, Outfit Advice & Best Window into 1 card)
        val practicalSignal = remember(report, isArabic, config.tempUnit, config.numeralStyle) {
            WeatherAdvisor.practicalSignalLine(report, isArabic, config.tempUnit, config.numeralStyle)
        }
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
                    "أفضل وقت للخروج: $startTime ($tempStr · مطر $rainStr)"
                } else {
                    "Best window outdoors: $startTime ($tempStr · $rainStr rain)"
                }
            } else null
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(app.miad.countdown.ui.theme.MiadDesignTokens.CardShape)
                .background(cardBg)
                .border(app.miad.countdown.ui.theme.MiadDesignTokens.CardBorderWidth, cardBorder, app.miad.countdown.ui.theme.MiadDesignTokens.CardShape)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (practicalSignal != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x28F59E0B))
                        .border(0.8.dp, Color(0x66F59E0B), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = practicalSignal,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = primaryText
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = WeatherAdvisor.outfitAndMoodLine(report, isArabic),
                    style = MaterialTheme.typography.bodyMedium,
                    color = primaryText,
                    modifier = Modifier.weight(1f)
                )
            }
            if (bestWindowText != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = accent.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
                    Text(
                        text = bestWindowText,
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2.5 Compact Next-2h Rain Timeline (8×15-min bars in soft sky-blue glass; ONLY when rain > 0.05 mm)
        if (snapshot.next2hRainMm.any { it > 0.05 }) {
            Next2hRainTimelineCard(
                rainSlotsMm = snapshot.next2hRainMm,
                isArabic = isArabic,
                isLight = isLight,
                numeralStyle = config.numeralStyle,
                primaryText = primaryText,
                secondaryText = secondaryText
            )
        }

        // 3. 24-Hour Interactive Metric Curve + Scrollable Hourly Strip (Temp · Rain · Wind · UV)
        if (report.hourly.isNotEmpty()) {
            var hourlyMetric by remember { mutableIntStateOf(0) } // 0=Temp, 1=Rain, 2=Wind, 3=UV
            val metricPills = remember(isArabic) {
                listOf(
                    0 to (if (isArabic) "الحرارة" else "Temp"),
                    1 to (if (isArabic) "المطر" else "Rain"),
                    2 to (if (isArabic) "الرياح" else "Wind"),
                    3 to (if (isArabic) "الأشعة" else "UV")
                )
            }
            val activeMetricColor = when (hourlyMetric) {
                1 -> Color(0xFF60A5FA)
                2 -> Color(0xFF34D399)
                3 -> Color(0xFFFBBF24)
                else -> accent
            }
            WeatherCard(cardBg, cardBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "التوقعات خلال 24 ساعة" else "24-Hour Forecast",
                        style = MaterialTheme.typography.labelLarge,
                        color = secondaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        metricPills.forEach { (id, lbl) ->
                            val active = hourlyMetric == id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (active) activeMetricColor.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(
                                        0.8.dp,
                                        if (active) activeMetricColor.copy(alpha = 0.7f) else cardBorder,
                                        RoundedCornerShape(100.dp)
                                    )
                                    .clickable { hourlyMetric = id }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (active) primaryText else secondaryText
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HourlyCurveCanvas(
                    report = report,
                    accent = activeMetricColor,
                    track = cardBorder,
                    metricMode = hourlyMetric,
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
                                color = if (idx == 0) activeMetricColor else secondaryText
                            )
                            Image(
                                painter = painterResource(id = pt.condition.iconResId(pt.isDay)),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                contentScale = ContentScale.Fit
                            )
                            val primaryValue = when (hourlyMetric) {
                                1 -> CountdownCalculator.applyNumeralStyle("${pt.precipProb}%", config.numeralStyle)
                                2 -> CountdownCalculator.applyNumeralStyle("${pt.windKmh.roundToInt()}", config.numeralStyle) +
                                    if (isArabic) " ك" else "k"
                                3 -> CountdownCalculator.applyNumeralStyle(
                                    String.format(java.util.Locale.US, "%.0f", pt.uvIndex),
                                    config.numeralStyle
                                )
                                else -> formatTempValue(pt.tempC, config.tempUnit, config.numeralStyle)
                            }
                            Text(
                                text = primaryValue,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (hourlyMetric == 0) primaryText else activeMetricColor
                            )
                            if (hourlyMetric == 0 && pt.precipProb >= 15) {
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

        // 4. 7-Day Forecast with Rain % Pills & Tappable Day Breakdown
        if (report.daily.isNotEmpty()) {
            val weekMin = report.daily.minOf { it.minTempC }
            val weekMax = report.daily.maxOf { it.maxTempC }.coerceAtLeast(weekMin + 1.0)
            var selectedForecastDay by remember { mutableStateOf<Pair<Int, app.miad.countdown.data.DailyForecastPoint>?>(null) }

            val selPair = selectedForecastDay
            if (selPair != null) {
                val (dIdx, dPt) = selPair
                val hiStr = formatTempValue(dPt.maxTempC, config.tempUnit, config.numeralStyle)
                val loStr = formatTempValue(dPt.minTempC, config.tempUnit, config.numeralStyle)
                val rainPctStr = CountdownCalculator.applyNumeralStyle("${dPt.precipProb}%", config.numeralStyle)
                MiadStudioDialog(
                    title = "${dPt.dayName(dIdx, isArabic, report.utcOffsetSeconds)} · ${report.cityName}",
                    subtitle = "${dPt.condition.glyph(true)}  ${if (isArabic) dPt.condition.labelAr else dPt.condition.labelEn}",
                    isArabic = isArabic,
                    onDismiss = { selectedForecastDay = null },
                    footer = {
                        MiadStudioPrimaryButton(
                            label = if (isArabic) "إغلاق" else "Close",
                            onClick = { selectedForecastDay = null },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isArabic) "العظمى $hiStr  ·  الصغرى $loStr" else "High $hiStr  ·  Low $loStr",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MiadStudioInk
                        )
                        Text(
                            text = if (isArabic) "احتمال الأمطار: $rainPctStr" else "Rain probability: $rainPctStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF60A5FA)
                        )
                        if (dPt.sunriseEpochMillis > 0L && dPt.sunsetEpochMillis > 0L) {
                            Text(
                                text = (if (isArabic) "الشروق " else "Sunrise ") +
                                    WeatherAdvisor.formatClockTime(dPt.sunriseEpochMillis, config.numeralStyle) +
                                    "  ·  " +
                                    (if (isArabic) "الغروب " else "Sunset ") +
                                    WeatherAdvisor.formatClockTime(dPt.sunsetEpochMillis, config.numeralStyle),
                                style = MaterialTheme.typography.labelMedium,
                                color = MiadStudioMuted
                            )
                        }
                    }
                }
            }

            WeatherCard(cardBg, cardBorder) {
                val minsAgo = ((System.currentTimeMillis() - report.updatedAtMillis) / 60_000L).coerceAtLeast(0L)
                val freshLabel = when {
                    minsAgo < 1L -> if (isArabic) "محدّث الآن" else "Just updated"
                    minsAgo < 60L -> {
                        val mStr = CountdownCalculator.applyNumeralStyle(minsAgo.toString(), config.numeralStyle)
                        if (isArabic) "منذ $mStr د" else "${mStr}m ago"
                    }
                    else -> {
                        val hStr = CountdownCalculator.applyNumeralStyle((minsAgo / 60L).toString(), config.numeralStyle)
                        if (isArabic) "منذ $hStr س" else "${hStr}h ago"
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "توقعات 7 أيام · اضغط لأي يوم" else "7-Day Forecast · Tap any day",
                        style = MaterialTheme.typography.labelLarge,
                        color = secondaryText
                    )
                    Text(
                        text = freshLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText.copy(alpha = 0.72f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    report.daily.forEachIndexed { idx, day ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedForecastDay = idx to day }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = day.dayName(idx, isArabic, report.utcOffsetSeconds),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = primaryText,
                                maxLines = 1,
                                modifier = Modifier.width(66.dp)
                            )
                            Image(
                                painter = painterResource(id = day.condition.iconResId(true)),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                contentScale = ContentScale.Fit
                            )
                            if (day.precipProb >= 20) {
                                Text(
                                    text = CountdownCalculator.applyNumeralStyle("${day.precipProb}%", config.numeralStyle),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFF60A5FA),
                                    modifier = Modifier.width(28.dp)
                                )
                            } else {
                                Spacer(modifier = Modifier.width(28.dp))
                            }
                            Text(
                                text = formatTempValue(day.minTempC, config.tempUnit, config.numeralStyle),
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText,
                                maxLines = 1,
                                modifier = Modifier.width(34.dp),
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
                                modifier = Modifier.width(34.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Compact Sun / UV / AQI / Humidity Glance Strip + 1-Tap Radar & Full Details Sheet
        val num = { s: String -> CountdownCalculator.applyNumeralStyle(s, config.numeralStyle) }
        var showDetailsSheet by remember { mutableStateOf(false) }

        WeatherCard(cardBg, cardBorder) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(if (isArabic) "الرطوبة" else "Humidity", style = MaterialTheme.typography.labelSmall, color = secondaryText)
                    Text(num("${report.humidity}%"), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = primaryText)
                    val dewC = snapshot.dewPointC
                    if (dewC != null) {
                        val dewStr = formatTempValue(dewC, config.tempUnit, config.numeralStyle)
                        Text(
                            text = if (isArabic) "نقطة الندى $dewStr" else "Dew $dewStr",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = secondaryText.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(if (isArabic) "الأشعة" else "UV", style = MaterialTheme.typography.labelSmall, color = secondaryText)
                    Text(num(String.format(java.util.Locale.US, "%.1f", report.uvIndex)), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = primaryText)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(if (isArabic) "الهواء" else "AQI", style = MaterialTheme.typography.labelSmall, color = secondaryText)
                    Text(if (report.aqiUs > 0) num("${report.aqiUs}") else "--", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = primaryText)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(if (isArabic) "الرياح" else "Wind", style = MaterialTheme.typography.labelSmall, color = secondaryText)
                    Text(num("${report.windKmh.roundToInt()}"), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = primaryText)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.9.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                    .clickable { showDetailsSheet = true }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isArabic) "الرادار الحي والشمس والتفاصيل الكاملة" else "Live Radar, Sun Arc & Full Metrics",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = primaryText
                )
                Text(
                    text = if (isArabic) "عرض ‹" else "Open ›",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
        }

        if (showDetailsSheet) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showDetailsSheet = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                val isLightSheet = config.theme.resolvePalette(androidx.compose.ui.platform.LocalContext.current).isLight
                val sheetBg = if (isLightSheet) Color(0xFFF8FAFC) else Color(0xFF0E1320)
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .heightIn(max = 720.dp)
                        .clip(app.miad.countdown.ui.theme.MiadDesignTokens.HeroShape)
                        .background(sheetBg)
                        .border(1.dp, cardBorder, app.miad.countdown.ui.theme.MiadDesignTokens.HeroShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isArabic) "الرادار والتفاصيل الكاملة" else "Radar & Full Weather Details",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(cardBg)
                                .clickable { showDetailsSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✕", color = primaryText, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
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

                        SkyMomentsAndOutlookCard(
                            countdownConfig = config,
                            report = report,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            cardBg = cardBg,
                            cardBorder = cardBorder
                        )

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

                        WeatherCard(cardBg, cardBorder) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    BentoMetricCell(
                                        icon = Icons.Rounded.WaterDrop,
                                        label = if (isArabic) "الرطوبة" else "Humidity",
                                        value = num("${report.humidity}%"),
                                        sub = snapshot.dewPointC?.let { dewC ->
                                            val dewStr = formatTempValue(dewC, config.tempUnit, config.numeralStyle)
                                            if (isArabic) "نقطة الندى $dewStr" else "Dew point $dewStr"
                                        } ?: if (report.humidity > 70) {
                                            if (isArabic) "رطب" else "Humid"
                                        } else {
                                            if (isArabic) "مريح" else "Comfortable"
                                        },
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
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(app.miad.countdown.ui.theme.MiadDesignTokens.DockBottomClearance))
    }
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
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(border.copy(alpha = (border.alpha * 1.6f).coerceAtMost(0.45f)), border.copy(alpha = border.alpha * 0.45f))),
                shape = shape
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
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
    metricMode: Int = 0,
    modifier: Modifier = Modifier
) {
    val pts = report.hourly.take(12)
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val curvePath = remember { Path() }
    Canvas(modifier = modifier) {
        if (pts.size < 2) return@Canvas
        val values = pts.map { p ->
            when (metricMode) {
                1 -> p.precipProb.toDouble()
                2 -> p.windKmh
                3 -> p.uvIndex
                else -> p.tempC
            }
        }
        val minV = if (metricMode == 0) values.min() else 0.0
        val maxV = when (metricMode) {
            1 -> values.max().coerceAtLeast(100.0)
            3 -> values.max().coerceAtLeast(8.0)
            else -> values.max().coerceAtLeast(minV + 1.5)
        }
        val step = size.width / (pts.size - 1)
        val padV = 6.dp.toPx()
        val usableH = (size.height - padV * 2f).coerceAtLeast(10f)

        val coords = values.mapIndexed { idx, v ->
            val x = if (isRtl) size.width - idx * step else idx * step
            val norm = ((v - minV) / (maxV - minV)).toFloat().coerceIn(0f, 1f)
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
    isDay: Boolean = true,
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
        if (isDay) {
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
        } else {
            val moonX = padH + arcW * progress.coerceIn(0f, 1f)
            val moonColor = Color(0xFF93C5FD)
            drawCircle(color = moonColor.copy(alpha = 0.24f), radius = 9.dp.toPx(), center = Offset(moonX, horizonY))
            drawCircle(color = moonColor, radius = 4.dp.toPx(), center = Offset(moonX, horizonY))
        }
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
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .miadPressable(scaleDown = 0.92f, onClick = onClick),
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
    var frames by remember(city.id) { mutableStateOf<List<RadarMapResult>>(emptyList()) }
    var loading by remember(city.id) { mutableStateOf(true) }
    var frameIdx by remember(city.id) { mutableIntStateOf(0) }
    var isPlaying by remember(city.id) { mutableStateOf(false) }

    LaunchedEffect(city.id, city.latitude, city.longitude) {
        loading = true
        val fetched = RadarRepository.fetchAnimatedRadarFrames(city.latitude, city.longitude, accent.toArgb(), maxFrames = 6)
        frames = fetched
        frameIdx = (fetched.size - 1).coerceAtLeast(0)
        loading = false
    }

    LaunchedEffect(isPlaying, frames.size) {
        if (isPlaying && frames.size > 1) {
            while (isPlaying) {
                kotlinx.coroutines.delay(650L)
                frameIdx = (frameIdx + 1) % frames.size
            }
        }
    }

    val activeFrame = frames.getOrNull(frameIdx.coerceIn(0, (frames.size - 1).coerceAtLeast(0)))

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
            val ts = activeFrame?.radarTimestampMillis?.let { WeatherAdvisor.formatClockTime(it, numeralStyle) }
            if (ts != null) {
                Text(
                    text = ts,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
            if (activeFrame != null) {
                Image(
                    bitmap = activeFrame.bitmap.asImageBitmap(),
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

        if (frames.size > 1) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.20f))
                        .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                        .clickable { isPlaying = !isPlaying },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Slider(
                    value = frameIdx.toFloat(),
                    onValueChange = {
                        isPlaying = false
                        frameIdx = it.roundToInt().coerceIn(0, frames.lastIndex)
                    },
                    valueRange = 0f..frames.lastIndex.toFloat(),
                    steps = (frames.size - 2).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = cardBorder
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = CountdownCalculator.applyNumeralStyle("${frameIdx + 1}/${frames.size}", numeralStyle),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = RadarRepository.radarSourceCaption(isArabic),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = secondaryText.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun DustKhamsinShieldCard(
    snapshot: WeatherSnapshot,
    isArabic: Boolean,
    isLight: Boolean,
    numeralStyle: app.miad.countdown.data.NumeralStyle,
    primaryText: Color,
    secondaryText: Color
) {
    val num = { s: String -> CountdownCalculator.applyNumeralStyle(s, numeralStyle) }
    val sandAccent = Color(0xFFD9A663)
    val sandWash = if (isLight) Color(0x1EC98E3E) else Color(0x22D9A663)
    val pillBg = if (isLight) Color(0x1AC98E3E) else Color(0x24D9A663)
    val pillBorder = sandAccent.copy(alpha = if (isLight) 0.42f else 0.36f)
    val dustVal = snapshot.dustUgM3?.let { "${num(it.roundToInt().toString())} μg/m³" } ?: "--"
    val pm10Val = snapshot.pm10?.let { "${num(it.roundToInt().toString())} μg/m³" } ?: "--"
    val aodVal = snapshot.aod?.let { num(String.format(java.util.Locale.US, "%.2f", it)) }

    MiadGlassCard(
        isLight = isLight,
        cornerRadius = app.miad.countdown.ui.theme.MiadDesignTokens.CardRadius,
        accentBorder = sandAccent,
        contentPaddingHorizontal = 0.dp,
        contentPaddingVertical = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(sandWash)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        tint = sandAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isArabic) "درع الغبار والخماسين" else "Dust & Khamsin Shield",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryText
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(pillBg)
                        .border(0.8.dp, pillBorder, RoundedCornerShape(100.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = WeatherAdvisor.dustSeverityLabel(snapshot, isArabic),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isLight) Color(0xFF925E18) else sandAccent
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(app.miad.countdown.ui.theme.MiadDesignTokens.TileShape)
                        .background(pillBg)
                        .border(0.8.dp, pillBorder.copy(alpha = 0.65f), app.miad.countdown.ui.theme.MiadDesignTokens.TileShape)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isArabic) "الغبار" else "Dust",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText
                    )
                    Text(
                        text = dustVal,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryText,
                        maxLines = 1
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(app.miad.countdown.ui.theme.MiadDesignTokens.TileShape)
                        .background(pillBg)
                        .border(0.8.dp, pillBorder.copy(alpha = 0.65f), app.miad.countdown.ui.theme.MiadDesignTokens.TileShape)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "PM10",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText
                    )
                    Text(
                        text = pm10Val,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryText,
                        maxLines = 1
                    )
                }
                if (aodVal != null) {
                    Column(
                        modifier = Modifier
                            .weight(0.8f)
                            .clip(app.miad.countdown.ui.theme.MiadDesignTokens.TileShape)
                            .background(pillBg)
                            .border(0.8.dp, pillBorder.copy(alpha = 0.65f), app.miad.countdown.ui.theme.MiadDesignTokens.TileShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "AOD",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText
                        )
                        Text(
                            text = aodVal,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = primaryText,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = WeatherAdvisor.dustRespiratoryTip(snapshot, isArabic),
                style = MaterialTheme.typography.bodySmall,
                color = primaryText.copy(alpha = 0.92f)
            )

            val clearing = snapshot.dustClearingLabel
            if (!clearing.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillBg)
                        .border(0.8.dp, pillBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = sandAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isArabic) "متى يصفو الجو؟  ·  $clearing" else "Clearing · $clearing",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = primaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun Next2hRainTimelineCard(
    rainSlotsMm: List<Double>,
    isArabic: Boolean,
    isLight: Boolean,
    numeralStyle: app.miad.countdown.data.NumeralStyle,
    primaryText: Color,
    secondaryText: Color
) {
    val num = { s: String -> CountdownCalculator.applyNumeralStyle(s, numeralStyle) }
    val rainBlue = Color(0xFF60A5FA)
    val rainWash = if (isLight) Color(0x183B82F6) else Color(0x1E60A5FA)
    val slots = remember(rainSlotsMm) {
        List(8) { idx -> rainSlotsMm.getOrElse(idx) { 0.0 }.coerceAtLeast(0.0) }
    }
    val maxMm = remember(slots) { slots.max().coerceAtLeast(1.0) }
    val maxBarHeight = 40.dp

    MiadGlassCard(
        isLight = isLight,
        cornerRadius = app.miad.countdown.ui.theme.MiadDesignTokens.CardRadius,
        accentBorder = rainBlue,
        contentPaddingHorizontal = 0.dp,
        contentPaddingVertical = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(rainWash)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = rainBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isArabic) "أمطار الساعتين القادمتين" else "Next 2h Rain",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = primaryText
                    )
                }
                Text(
                    text = WeatherAdvisor.next2hRainSummary(slots, isArabic, numeralStyle),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isLight) Color(0xFF1D4ED8) else Color(0xFF93C5FD)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(maxBarHeight),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                slots.forEach { mm ->
                    val frac = if (mm > 0.05) (mm / maxMm).toFloat().coerceIn(0.18f, 1f) else 0f
                    val barBrush = Brush.verticalGradient(
                        colors = if (mm >= 1.5) {
                            listOf(Color(0xFF93C5FD), Color(0xFF3B82F6))
                        } else {
                            listOf(Color(0xFFBAE6FD), Color(0xFF60A5FA))
                        }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(maxBarHeight)
                            .clip(RoundedCornerShape(6.dp))
                            .background(rainBlue.copy(alpha = if (isLight) 0.14f else 0.12f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(maxBarHeight * frac)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(barBrush)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val markers = if (isArabic) {
                    listOf("الآن", "+${num("30")} د", "+${num("1")} س", "+${num("2")} س")
                } else {
                    listOf("Now", "+${num("30")}m", "+${num("1")}h", "+${num("2")}h")
                }
                markers.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = secondaryText
                    )
                }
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
