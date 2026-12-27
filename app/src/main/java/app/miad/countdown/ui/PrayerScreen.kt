package app.miad.countdown.ui

import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerConfig
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PrayerScreen(
    config: MiadConfig,
    prayerConfig: PrayerConfig,
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    val activeCity = remember { weatherRepo.getActiveCity() }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val schedule = remember(activeCity.id, prayerConfig, nowMillis / 60_000L) {
        PrayerEngine.compute(
            cityName = activeCity.name,
            latitude = activeCity.latitude,
            longitude = activeCity.longitude,
            config = prayerConfig,
            nowMillis = nowMillis
        )
    }

    // Live Qibla compass via Rotation Vector (fallback to Accel + Mag)
    var deviceAzimuth by remember { mutableFloatStateOf(0f) }
    var hasCompassSensor by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (sm == null || (rotSensor == null && (accelSensor == null || magSensor == null))) {
            hasCompassSensor = false
            onDispose { }
        } else {
            val rotMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            var lastAccel: FloatArray? = null
            var lastMag: FloatArray? = null
            var smoothAz = 0f

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val rawDeg: Float? = when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                            SensorManager.getOrientation(rotMatrix, orientation)
                            ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            lastAccel = event.values.clone()
                            val m = lastMag
                            if (m != null && SensorManager.getRotationMatrix(rotMatrix, null, event.values, m)) {
                                SensorManager.getOrientation(rotMatrix, orientation)
                                ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                            } else null
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            lastMag = event.values.clone()
                            val a = lastAccel
                            if (a != null && SensorManager.getRotationMatrix(rotMatrix, null, a, event.values)) {
                                SensorManager.getOrientation(rotMatrix, orientation)
                                ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                            } else null
                        }
                        else -> null
                    }
                    if (rawDeg != null) {
                        // Shortest-angle low-pass smoothing
                        var delta = rawDeg - smoothAz
                        while (delta > 180f) delta -= 360f
                        while (delta < -180f) delta += 360f
                        smoothAz = (smoothAz + delta * 0.18f + 360f) % 360f
                        deviceAzimuth = smoothAz
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (rotSensor != null) {
                sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose { sm.unregisterListener(listener) }
        }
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
    val cardBg = if (palette.isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.075f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.14f)

    val remMillis = schedule.remainingMillis(nowMillis)
    val remTotalSec = (remMillis / 1000L).coerceAtLeast(0L)
    val remH = CountdownCalculator.formatDigits(remTotalSec / 3600L, 2, config.numeralStyle)
    val remM = CountdownCalculator.formatDigits((remTotalSec % 3600L) / 60L, 2, config.numeralStyle)
    val remS = CountdownCalculator.formatDigits(remTotalSec % 60L, 2, config.numeralStyle)

    val qiblaRelativeAngle = ((schedule.qiblaDegrees.toFloat() - deviceAzimuth) + 360f) % 360f
    val qiblaDelta = if (qiblaRelativeAngle > 180f) abs(qiblaRelativeAngle - 360f) else qiblaRelativeAngle
    val isAlignedToQibla = hasCompassSensor && qiblaDelta <= 8f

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
                    schedule.progressBetweenPrayers(nowMillis), density, 0f, nowMillis
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Minimal contextual top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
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

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Hero Next Prayer Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = CountdownCalculator.applyNumeralStyle(
                            if (isArabic) schedule.hijriDateAr else schedule.hijriDateEn,
                            config.numeralStyle
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isArabic) {
                            "الصلاة القادمة · ${schedule.nextPrayer.name.labelAr}"
                        } else {
                            "Next Prayer · ${schedule.nextPrayer.name.labelEn}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = secondaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$remH : $remM : $remS",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = primaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = PrayerEngine.formatTime12h(schedule.nextPrayer.epochMillis, isArabic, config.numeralStyle),
                        style = MaterialTheme.typography.titleMedium,
                        color = accent
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    // Smooth progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(primaryText.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(schedule.progressBetweenPrayers(nowMillis).coerceIn(0.02f, 1f))
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }

                // 2. All 6 Daily Prayer Times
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
                        Text(
                            text = if (isArabic) "مواقيت اليوم" else "Today's Prayer Times",
                            style = MaterialTheme.typography.titleMedium,
                            color = primaryText
                        )
                        Text(
                            text = if (isArabic) prayerConfig.method.labelAr else prayerConfig.method.labelEn,
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryText
                        )
                    }

                    schedule.entries.forEach { entry ->
                        val isNext = entry.name == schedule.nextPrayer.name
                        val passed = entry.epochMillis < nowMillis && !isNext
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isNext) accent.copy(alpha = 0.18f) else Color.Transparent)
                                .border(
                                    width = if (isNext) 1.dp else 0.dp,
                                    color = if (isNext) accent.copy(alpha = 0.55f) else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) entry.name.labelAr else entry.name.labelEn,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = when {
                                    isNext -> primaryText
                                    passed -> secondaryText.copy(alpha = 0.65f)
                                    else -> primaryText
                                }
                            )
                            Text(
                                text = PrayerEngine.formatTime12h(entry.epochMillis, isArabic, config.numeralStyle),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isNext) accent else secondaryText
                            )
                        }
                    }
                }

                // 3. Live Qibla Compass Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(
                            1.dp,
                            if (isAlignedToQibla) accent else cardBorder,
                            RoundedCornerShape(22.dp)
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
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
                            Icon(Icons.Rounded.Explore, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isArabic) "اتجاه القبلة" else "Qibla Compass",
                                style = MaterialTheme.typography.titleMedium,
                                color = primaryText
                            )
                        }
                        val degStr = CountdownCalculator.applyNumeralStyle(
                            "${schedule.qiblaDegrees.roundToInt()}°",
                            config.numeralStyle
                        )
                        Text(
                            text = degStr,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier.size(148.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val radius = size.minDimension / 2f - 6.dp.toPx()

                            // Outer compass ring
                            drawCircle(
                                color = if (isAlignedToQibla) accent else primaryText.copy(alpha = 0.22f),
                                radius = radius,
                                style = Stroke(width = if (isAlignedToQibla) 3.dp.toPx() else 1.5.dp.toPx())
                            )

                            // Cardinal tick marks rotated by -deviceAzimuth
                            rotate(-deviceAzimuth, pivot = Offset(cx, cy)) {
                                for (i in 0 until 12) {
                                    val angle = i * 30f
                                    rotate(angle, pivot = Offset(cx, cy)) {
                                        val isCardinal = i % 3 == 0
                                        val tickLen = if (isCardinal) 10.dp.toPx() else 5.dp.toPx()
                                        drawLine(
                                            color = if (i == 0) accent else primaryText.copy(alpha = 0.35f),
                                            start = Offset(cx, cy - radius + 2.dp.toPx()),
                                            end = Offset(cx, cy - radius + 2.dp.toPx() + tickLen),
                                            strokeWidth = if (isCardinal) 2.2.dp.toPx() else 1.2.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                            }

                            // Qibla pointer needle
                            rotate(qiblaRelativeAngle, pivot = Offset(cx, cy)) {
                                val needlePath = Path().apply {
                                    moveTo(cx, cy - radius + 16.dp.toPx())
                                    lineTo(cx - 10.dp.toPx(), cy + 8.dp.toPx())
                                    lineTo(cx, cy + 2.dp.toPx())
                                    lineTo(cx + 10.dp.toPx(), cy + 8.dp.toPx())
                                    close()
                                }
                                drawPath(needlePath, color = accent)
                            }

                            // Center dot
                            drawCircle(color = primaryText, radius = 4.dp.toPx(), center = Offset(cx, cy))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when {
                            !hasCompassSensor -> if (isArabic) "بوصلة الجهاز غير متوفرة — اتجاه القبلة ${schedule.qiblaDegrees.roundToInt()}° من الشمال" else "Compass sensor unavailable — Qibla is ${schedule.qiblaDegrees.roundToInt()}° from North"
                            isAlignedToQibla -> if (isArabic) "أنت الآن باتجاه القبلة ✓" else "Aligned with Qibla ✓"
                            else -> if (isArabic) "أدر الهاتف حتى يشير السهم للأعلى نحو الكعبة" else "Rotate phone until the pointer aligns straight up"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isAlignedToQibla) accent else secondaryText,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(96.dp))
            }
        }
    }
}
