package app.miad.countdown.ui

import android.app.Activity
import android.graphics.RectF
import android.view.WindowManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

@Composable
fun FocusScreen(
    config: MiadConfig,
    onSwitchToWeather: () -> Unit,
    onSwitchToAdhkar: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    var weather by remember { mutableStateOf(weatherRepo.readCachedWeather()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var deskMode by remember { mutableStateOf(false) }

    LaunchedEffect(config.showWeather) {
        if (config.showWeather) {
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

    val snapshot = remember(config, nowMillis) { CountdownCalculator.compute(config, nowMillis) }
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val dayPhase = remember(nowMillis / 60000L) { ThemeArtworkRenderer.currentDayPhase(nowMillis) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase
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
        // Living animated background scene across full screen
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
                    snapshot.progress, density, animPhase, nowMillis, weather
                )
            }
            // Subtle celebratory confetti dots on arrival day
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
            // Top subtle action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchToWeather()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = primaryText,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (config.isArabic) "الطقس" else "Weather",
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryText
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchToAdhkar()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (config.isArabic) "أذكار" else "Adhkar",
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryText
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (deskMode) accent.copy(alpha = 0.25f) else pillBg)
                            .border(1.dp, if (deskMode) accent else pillBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                deskMode = !deskMode
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrightnessHigh,
                            contentDescription = "Desk Mode",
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
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                PosterCardExporter.sharePosterCard(context, config)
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
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenStudio()
                            },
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

            // 3-page Horizontal Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> LivingScenePage(config, snapshot, weather, primaryText, secondaryText, accent, pillBg, pillBorder, nowMillis)
                    1 -> MinimalZenPage(config, snapshot, primaryText, secondaryText, accent)
                    2 -> JourneyTimelinePage(config, snapshot, primaryText, secondaryText, accent, pillBg, pillBorder)
                }
            }

            // Quiet Page Indicator Dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(if (selected) 20.dp else 6.dp)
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
    nowMillis: Long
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
            .padding(horizontal = 28.dp),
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
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${weather.compactBadge(config.tempUnit, config.numeralStyle)} · ${weather.conditionLabel(isArabic)}$cityLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryText
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = secondaryText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = daysStr,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 112.sp,
                lineHeight = 114.sp,
                fontWeight = if (config.heroBold) FontWeight.Bold else FontWeight.Medium
            ),
            color = primaryText
        )
        Text(
            text = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
            color = accent
        )
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "$hStr : $mStr : $sStr",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 28.sp,
                letterSpacing = 1.5.sp
            ),
            color = primaryText
        )
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = dhikrText,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
            color = primaryText.copy(alpha = 0.92f),
            textAlign = TextAlign.Center
        )
        if (dhikrSource.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = dhikrSource,
                style = MaterialTheme.typography.labelMedium,
                color = accent.copy(alpha = 0.90f),
                textAlign = TextAlign.Center
            )
        }
        if (config.customQuote.isBlank() && !snapshot.isCelebrationActive) {
            Spacer(modifier = Modifier.height(12.dp))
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
    val span = (config.targetEpochMillis - config.startEpochMillis).coerceAtLeast(1L)
    val dayMillis = 24L * 60L * 60L * 1000L
    val now = System.currentTimeMillis()

    val milestones = listOf(
        Triple(
            if (isArabic) "بداية الرحلة" else "Journey Start",
            config.startEpochMillis,
            true
        ),
        Triple(
            if (isArabic) "ربع الطريق (25%)" else "Quarter Way (25%)",
            config.startEpochMillis + (span * 0.25f).toLong(),
            now >= config.startEpochMillis + (span * 0.25f).toLong()
        ),
        Triple(
            if (isArabic) "منتصف الطريق (50%)" else "Halfway Point (50%)",
            config.startEpochMillis + (span * 0.50f).toLong(),
            now >= config.startEpochMillis + (span * 0.50f).toLong()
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
