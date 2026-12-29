package app.miad.countdown.ui

import android.app.Activity
import android.view.WindowManager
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.AmbientSoundEngine
import app.miad.countdown.data.AmbientSoundscape
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.CountdownSnapshot
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerEngine
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen true-black OLED StandBy / Nightstand Mode:
 * - Subtle burn-in pixel drift
 * - Large IBM Plex Sans Arabic clock + live Next Prayer + active Countdown + Today's Intention
 * - Zero-bloat procedural ambient audio (Soft Rain, Night Wind, Warm Brown Noise)
 */
@Composable
fun NightstandOverlay(
    config: MiadConfig,
    snapshot: CountdownSnapshot,
    intentionText: String,
    accent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var activeSound by remember { mutableStateOf(AmbientSoundscape.OFF) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Keep screen awake while in OLED StandBy & stop procedural audio on exit
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            AmbientSoundEngine.stop()
        }
    }

    // Gentle OLED burn-in protection drift (±6px slow cycle)
    val driftPhase = (nowMillis / 15_000L).toDouble() * 0.5
    val driftX = (sin(driftPhase) * 6.0).roundToInt()
    val driftY = (cos(driftPhase * 0.7) * 6.0).roundToInt()

    val clockFmt = remember { SimpleDateFormat("hh:mm", Locale.US) }
    val clockCal = remember { java.util.Calendar.getInstance() }
    val clockStr = remember(nowMillis / 1000L, config.numeralStyle) {
        val raw = clockFmt.format(Date(nowMillis))
        CountdownCalculator.applyNumeralStyle(raw, config.numeralStyle)
    }
    val amPmStr = remember(nowMillis / 60_000L, isArabic) {
        clockCal.timeInMillis = nowMillis
        val isPm = clockCal.get(java.util.Calendar.AM_PM) == java.util.Calendar.PM
        if (isArabic) (if (isPm) "م" else "ص") else (if (isPm) "PM" else "AM")
    }

    val schedule = remember(nowMillis / 60_000L) {
        PrayerEngine.computeForContext(context, nowMillis)
    }
    val nextPrayer = schedule.nextPrayer
    val remMin = ((nextPrayer.epochMillis - nowMillis).coerceAtLeast(0L) / 60_000L).toInt()
    val pHrs = remMin / 60
    val pMins = remMin % 60
    val nextPrayerLine = if (isArabic) {
        val hStr = CountdownCalculator.applyNumeralStyle(pHrs.toString(), config.numeralStyle)
        val mStr = CountdownCalculator.applyNumeralStyle(pMins.toString(), config.numeralStyle)
        val dur = if (pHrs > 0) "${hStr}س ${mStr}د" else "${mStr}د"
        "الصلاة القادمة: ${nextPrayer.name.labelAr} · باقي $dur"
    } else {
        val dur = if (pHrs > 0) "${pHrs}h ${pMins}m" else "${pMins}m"
        "Next: ${nextPrayer.name.labelEn} · in $dur"
    }

    val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
    val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
    val countdownLine = "${config.title} · $daysStr $dayUnit"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            // Top-end quiet close button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0x18FFFFFF))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0x99FFFFFF), modifier = Modifier.size(18.dp))
            }

            // Center OLED StandBy Hero (with gentle burn-in drift)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(driftX, driftY) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = clockStr,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 84.sp,
                                lineHeight = 86.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-2).sp
                            ),
                            color = Color(0xE8F7EFE0)
                        )
                        Text(
                            text = amPmStr,
                            style = MaterialTheme.typography.titleLarge,
                            color = accent.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 14.dp)
                        )
                    }
                }

                // Next Prayer Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(Color(0x14FFFFFF))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = nextPrayerLine,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                }

                Text(
                    text = countdownLine,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xAAFFFFFF),
                    textAlign = TextAlign.Center
                )

                if (intentionText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "✦ $intentionText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0x88E8C680),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Bottom Minimal Procedural Ambient Audio Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (activeSound != AmbientSoundscape.OFF) accent else Color(0x66FFFFFF),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isArabic) "أصوات السكون المحيطة" else "Ambient Soundscapes",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0x88FFFFFF)
                    )
                }
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmbientSoundscape.entries.forEach { sound ->
                        val selected = activeSound == sound
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (selected) accent.copy(alpha = 0.24f) else Color(0x14FFFFFF))
                                .border(
                                    1.dp,
                                    if (selected) accent else Color(0x22FFFFFF),
                                    RoundedCornerShape(100.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeSound = sound
                                    AmbientSoundEngine.setMode(sound)
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isArabic) sound.labelAr else sound.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.White else Color(0xAAFFFFFF)
                            )
                        }
                    }
                }
            }
        }
    }
}
