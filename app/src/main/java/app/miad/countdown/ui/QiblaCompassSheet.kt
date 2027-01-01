package app.miad.countdown.ui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Great-circle Qibla bearing from (lat, lon) to Kaaba (21.4225° N, 39.8262° E).
 * Returns degrees clockwise from True North in [0, 360).
 */
fun computeQiblaBearing(latDeg: Double, lonDeg: Double): Float {
    val kaabaLat = Math.toRadians(21.422487)
    val kaabaLon = Math.toRadians(39.826206)
    val lat = Math.toRadians(latDeg)
    val lon = Math.toRadians(lonDeg)
    val dLon = kaabaLon - lon
    val y = sin(dLon) * cos(kaabaLat)
    val x = cos(lat) * sin(kaabaLat) - sin(lat) * cos(kaabaLat) * cos(dLon)
    val deg = Math.toDegrees(atan2(y, x))
    return ((deg + 360.0) % 360.0).toFloat()
}

@Composable
fun QiblaCompassDialog(
    cityName: String,
    latitude: Double,
    longitude: Double,
    config: MiadConfig,
    accent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic

    val qiblaBearing = remember(latitude, longitude) {
        computeQiblaBearing(latitude, longitude)
    }
    val declination = remember(latitude, longitude) {
        try {
            GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                0f,
                System.currentTimeMillis()
            ).declination
        } catch (_: Exception) {
            0f
        }
    }

    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var sensorAvailable by remember { mutableStateOf(true) }
    var lowAccuracy by remember { mutableStateOf(false) }
    var wasAligned by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            sensorAvailable = false
            onDispose { }
        } else {
            val rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (rotSensor == null && (accelSensor == null || magSensor == null)) {
                sensorAvailable = false
            }

            val rotationMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            val gravity = FloatArray(3)
            val geomagnetic = FloatArray(3)
            var hasGravity = false
            var hasMag = false
            var smoothedAzimuth = 0f
            var initialized = false

            fun updateAzimuth(rawMagDeg: Float) {
                val trueNorthDeg = (rawMagDeg + declination + 360f) % 360f
                if (!initialized) {
                    smoothedAzimuth = trueNorthDeg
                    initialized = true
                } else {
                    var delta = trueNorthDeg - smoothedAzimuth
                    if (delta > 180f) delta -= 360f
                    if (delta < -180f) delta += 360f
                    smoothedAzimuth = (smoothedAzimuth + delta * 0.18f + 360f) % 360f
                }
                azimuthDeg = smoothedAzimuth
            }

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            val deg = (Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f
                            updateAzimuth(deg)
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            System.arraycopy(event.values, 0, gravity, 0, 3)
                            hasGravity = true
                            if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                                SensorManager.getOrientation(rotationMatrix, orientation)
                                val deg = (Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f
                                updateAzimuth(deg)
                            }
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                            hasMag = true
                            if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                                SensorManager.getOrientation(rotationMatrix, orientation)
                                val deg = (Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f
                                updateAzimuth(deg)
                            }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                        lowAccuracy = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
                    }
                }
            }

            if (rotSensor != null) {
                sensorManager.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
            } else if (accelSensor != null && magSensor != null) {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }

            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    // Shortest signed angle difference from current phone heading to Qibla
    val relativeAngle = remember(azimuthDeg, qiblaBearing) {
        var diff = qiblaBearing - azimuthDeg
        while (diff > 180f) diff -= 360f
        while (diff < -180f) diff += 360f
        diff
    }
    val isAligned = sensorAvailable && abs(relativeAngle) <= 4.5f

    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasAligned = isAligned
    }

    var unwrappedDialTarget by remember { mutableFloatStateOf(-azimuthDeg) }
    var unwrappedNeedleTarget by remember { mutableFloatStateOf(relativeAngle) }
    LaunchedEffect(azimuthDeg, relativeAngle) {
        val desiredDial = -azimuthDeg
        var dDial = (desiredDial - unwrappedDialTarget) % 360f
        if (dDial > 180f) dDial -= 360f
        if (dDial < -180f) dDial += 360f
        unwrappedDialTarget += dDial

        var dNeedle = (relativeAngle - unwrappedNeedleTarget) % 360f
        if (dNeedle > 180f) dNeedle -= 360f
        if (dNeedle < -180f) dNeedle += 360f
        unwrappedNeedleTarget += dNeedle
    }

    val animatedDialRotation by animateFloatAsState(
        targetValue = unwrappedDialTarget,
        animationSpec = tween(durationMillis = 120),
        label = "qibla_dial"
    )
    val animatedNeedleRotation by animateFloatAsState(
        targetValue = unwrappedNeedleTarget,
        animationSpec = tween(durationMillis = 120),
        label = "qibla_needle"
    )

    val qiblaDegText = CountdownCalculator.applyNumeralStyle("${qiblaBearing.roundToInt()}°", config.numeralStyle)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF0E1320))
                .border(1.dp, if (isAligned) accent else Color(0x28FFFFFF), RoundedCornerShape(28.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    Column {
                        val distKm = remember(latitude, longitude) {
                            CountdownCalculator.applyNumeralStyle(
                                app.miad.countdown.data.PrayerEngine.distanceToKaabaKm(latitude, longitude).roundToInt().toString(),
                                config.numeralStyle
                            )
                        }
                        Text(
                            text = if (isArabic) "اتجاه القبلة" else "Qibla Compass",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF7EFE0)
                        )
                        Text(
                            text = if (isArabic) "$cityName · $qiblaDegText · $distKm كم عن الكعبة"
                            else "$cityName · $qiblaDegText · $distKm km to Makkah",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFA1A7B8)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFF7EFE0), modifier = Modifier.size(18.dp))
                }
            }

            // Live Minimalist Compass Dial
            Box(
                modifier = Modifier.size(240.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(240.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.minDimension / 2f - 10.dp.toPx()

                    // Outer alignment glow ring
                    drawCircle(
                        color = if (isAligned) accent.copy(alpha = 0.22f) else Color(0x14FFFFFF),
                        radius = radius + 6.dp.toPx(),
                        style = Stroke(width = if (isAligned) 3.dp.toPx() else 1.5.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFF151C2E),
                        radius = radius
                    )

                    // Rotating degree ticks
                    rotate(degrees = animatedDialRotation, pivot = Offset(cx, cy)) {
                        for (deg in 0 until 360 step 15) {
                            val rad = Math.toRadians(deg.toDouble() - 90.0)
                            val isCardinal = deg % 90 == 0
                            val innerR = radius - (if (isCardinal) 14.dp.toPx() else 7.dp.toPx())
                            val outerR = radius - 3.dp.toPx()
                            drawLine(
                                color = if (deg == 0) Color(0xFFF87171) else Color(0x55FFFFFF),
                                start = Offset(cx + (innerR * cos(rad)).toFloat(), cy + (innerR * sin(rad)).toFloat()),
                                end = Offset(cx + (outerR * cos(rad)).toFloat(), cy + (outerR * sin(rad)).toFloat()),
                                strokeWidth = if (isCardinal) 2.5.dp.toPx() else 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Qibla pointer needle (points directly toward Makkah relative to phone top)
                    rotate(degrees = animatedNeedleRotation, pivot = Offset(cx, cy)) {
                        val needleColor = if (isAligned) Color(0xFF4ADE80) else accent
                        val tipY = cy - radius + 22.dp.toPx()
                        val path = Path().apply {
                            moveTo(cx, tipY)
                            lineTo(cx - 11.dp.toPx(), cy + 8.dp.toPx())
                            lineTo(cx, cy - 2.dp.toPx())
                            lineTo(cx + 11.dp.toPx(), cy + 8.dp.toPx())
                            close()
                        }
                        drawPath(path = path, color = needleColor)
                        // Subtle Kaaba golden square indicator at needle tip
                        drawCircle(
                            color = needleColor,
                            radius = 5.dp.toPx(),
                            center = Offset(cx, tipY - 8.dp.toPx())
                        )
                    }

                    // Center pivot
                    drawCircle(color = Color(0xFFF7EFE0), radius = 5.dp.toPx(), center = Offset(cx, cy))
                }
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = app.miad.countdown.R.drawable.ic_qibla_kaaba),
                    contentDescription = "Kaaba",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                )
            }

            // Status / Alignment readout
            val statusText = when {
                !sensorAvailable -> if (isArabic) {
                    "جهازك لا يحتوي على مستشعر بوصلة — زاوية القبلة $qiblaDegText"
                } else {
                    "No compass sensor detected — Qibla bearing is $qiblaDegText"
                }
                isAligned -> if (isArabic) "أنت متجه نحو القبلة تماماً ✓" else "Aligned with Qibla ✓"
                relativeAngle > 0 -> if (isArabic) "أدِر الهاتف قليلاً لليمين ↻" else "Turn slightly right ↻"
                else -> if (isArabic) "أدِر الهاتف قليلاً لليسار ↺" else "Turn slightly left ↺"
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = if (isAligned) Color(0xFF4ADE80) else Color(0xFFF7EFE0),
                textAlign = TextAlign.Center
            )

            if (lowAccuracy && sensorAvailable) {
                Text(
                    text = if (isArabic) "لمعايرة البوصلة: حرّك الهاتف على شكل رقم 8" else "Tip: move phone in a figure-8 to calibrate",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFFBBF24),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
