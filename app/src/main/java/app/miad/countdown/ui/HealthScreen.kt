package app.miad.countdown.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.RectF
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HabitTrack
import app.miad.countdown.data.HealthConfig
import app.miad.countdown.data.HealthDailyState
import app.miad.countdown.data.HealthRepository
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.StreakStatsRepository
import app.miad.countdown.receiver.CompanionAlertReceiver
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.MiadHealthWidgetProvider
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.delay

@Composable
fun HealthScreen(
    config: MiadConfig
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val isArabic = config.isArabic
    val repo = remember { HealthRepository.getInstance(context) }
    val statsRepo = remember { StreakStatsRepository.getInstance(context) }

    var healthCfg by remember { mutableStateOf(repo.readConfig()) }
    var daily by remember { mutableStateOf(repo.readDailyState()) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showSleepPlanner by remember { mutableStateOf(false) }
    var showStreakSheet by remember { mutableStateOf(false) }

    val hasStepSensor = remember { repo.hasHardwareStepSensor() }
    var hasActivityPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val activityPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasActivityPermission = granted
    }

    DisposableEffect(hasActivityPermission, hasStepSensor) {
        val unregister = if (hasActivityPermission && hasStepSensor) {
            repo.registerStepListener { updated ->
                daily = updated
                MiadHealthWidgetProvider.updateAllWidgets(context)
            }
        } else {
            {}
        }
        onDispose { unregister() }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
            daily = repo.readDailyState()
        }
    }

    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.055f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.11f)
    val waterBlue = Color(0xFF38BDF8)
    val waterDeep = Color(0xFF0284C7)
    val stepEmerald = Color(0xFF34D399)
    val sleepIndigo = Color(0xFFA78BFA)
    val warmAmber = Color(0xFFF5C86B)

    val dayPhase = remember { ThemeArtworkRenderer.currentDayPhase(context = context) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)

    val fmtNum: (String) -> String = { CountdownCalculator.applyNumeralStyle(it, config.numeralStyle) }
    val healthStreak = remember(daily.waterMl, daily.steps, daily.activeMinutes) {
        statsRepo.computeSnapshot(HabitTrack.HEALTH).currentStreak
    }
    val caffeineStatus = remember(nowMillis, healthCfg) {
        repo.computeCaffeineCutoffStatus(nowMillis)
    }
    val idealWakeOption = remember(nowMillis) {
        repo.computeWakeTimesIfSleepNow(nowMillis).firstOrNull { it.cycles == 5 }
    }
    val animatedWaterProgress by animateFloatAsState(
        targetValue = daily.waterProgress,
        animationSpec = tween(durationMillis = 520),
        label = "water_ring"
    )
    val animatedStepProgress by animateFloatAsState(
        targetValue = daily.stepsProgress,
        animationSpec = tween(durationMillis = 520),
        label = "steps_bar"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
    ) {
        // Atmospheric Miad surface finish + subtle ambient aura behind hero
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        waterBlue.copy(alpha = if (palette.isLight) 0.14f else 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.16f),
                    radius = size.width * 0.78f
                )
            )
            drawIntoCanvas { canvas ->
                val rect = RectF(0f, 0f, size.width, size.height)
                ThemeArtworkRenderer.drawSurfaceFinish(
                    canvas.nativeCanvas,
                    rect,
                    config.surfaceFinish,
                    palette,
                    config.customAccentArgb ?: palette.defaultAccent,
                    density
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ─── Header ──────────────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "صحتي" else "My Health",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryText
                    )
                    Text(
                        text = if (isArabic) "إيقاع يومك · ماء وحركة ونوم" else "Daily Rhythm · Water, Steps & Sleep",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StreakBadgePill(
                        streakCount = healthStreak,
                        config = config,
                        accent = waterBlue,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        primaryText = primaryText,
                        onClick = { showStreakSheet = true }
                    )
                    // Visible Smart Alerts & Goals pill
                    val alertCount = healthCfg.activeAlertCount
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(
                                if (alertCount > 0) accent.copy(alpha = 0.18f) else cardBg
                            )
                            .border(
                                1.dp,
                                if (alertCount > 0) accent.copy(alpha = 0.48f) else cardBorder,
                                RoundedCornerShape(100.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSettingsDialog = true
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = if (isArabic) "تنبيهات وأهداف صحتي" else "Health Alerts & Goals",
                            tint = if (alertCount > 0) accent else secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (alertCount > 0) fmtNum(alertCount.toString()) else (if (isArabic) "إعداد" else "Set"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                    }
                }
            }

            // ─── Contextual Weather / Ramadan Pill (only when active) ────────
            if (daily.isRamadanActive || (daily.heatBoostMl > 0 && daily.weatherTempC != null)) {
                val bannerText = when {
                    daily.isRamadanActive -> if (isArabic) {
                        "🌙 وضع رمضان · تنبيهات الماء بين المغرب والفجر"
                    } else {
                        "🌙 Ramadan Mode · Water alerts run Maghrib → Fajr"
                    }
                    else -> {
                        val t = fmtNum(daily.weatherTempC!!.toInt().toString())
                        val b = fmtNum(daily.heatBoostMl.toString())
                        if (isArabic) "☀️ طقس دافئ ($t°) · أضفنا +$b مل لهدف اليوم"
                        else "☀️ Warm day ($t°C) · +$b ml added to today's goal"
                    }
                }
                val bannerTint = if (daily.isRamadanActive) warmAmber else waterBlue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bannerTint.copy(alpha = 0.13f))
                        .border(1.dp, bannerTint.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (palette.isLight) Color(0xFF0F172A) else bannerTint
                    )
                }
            }

            // ─── HERO CARD: Hydration Gauge ──────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (palette.isLight) {
                                listOf(Color(0xE8F0F9FF), Color(0xD8FFFFFF))
                            } else {
                                listOf(Color(0x2A38BDF8), Color(0x100EA5E9), Color(0x0AFFFFFF))
                            }
                        )
                    )
                    .border(
                        1.2.dp,
                        waterBlue.copy(alpha = if (palette.isLight) 0.32f else 0.36f),
                        RoundedCornerShape(28.dp)
                    )
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = waterBlue,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = if (isArabic) "الترطيب والماء" else "Hydration",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                    }
                    val glasses = daily.waterMl / 250
                    val goalGlasses = (daily.effectiveWaterGoalMl + 249) / 250
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(
                                if (daily.waterGoalMet) stepEmerald.copy(alpha = 0.22f)
                                else waterBlue.copy(alpha = 0.16f)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (daily.waterGoalMet) {
                                if (isArabic) "تم الهدف ✓" else "Goal Met ✓"
                            } else if (isArabic) {
                                "${fmtNum(glasses.toString())} / ${fmtNum(goalGlasses.toString())} أكواب"
                            } else {
                                "${fmtNum(glasses.toString())} / ${fmtNum(goalGlasses.toString())} cups"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (daily.waterGoalMet) stepEmerald else waterBlue
                        )
                    }
                }

                // Radiant 142dp Hero Ring
                Box(
                    modifier = Modifier.size(142.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 12.dp.toPx()
                        val inset = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(waterBlue.copy(alpha = 0.16f), Color.Transparent)
                            ),
                            radius = size.minDimension * 0.44f
                        )
                        drawArc(
                            color = waterBlue.copy(alpha = 0.16f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(waterDeep, waterBlue, Color(0xFF7DD3FC), waterDeep)
                            ),
                            startAngle = -90f,
                            sweepAngle = (360f * animatedWaterProgress).coerceAtLeast(if (daily.waterMl > 0) 10f else 0f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = fmtNum(daily.waterMl.toString()),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp
                            ),
                            color = primaryText
                        )
                        Text(
                            text = if (isArabic) {
                                "من ${fmtNum(daily.effectiveWaterGoalMl.toString())} مل"
                            } else {
                                "of ${fmtNum(daily.effectiveWaterGoalMl.toString())} ml"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText
                        )
                        val pctStr = fmtNum("${(daily.waterProgress * 100).toInt()}%")
                        Text(
                            text = pctStr,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = waterBlue
                        )
                    }
                }

                // Clean, unambiguous action row: Primary "+250ml" CTA + "+500" + subtle "-" icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.45f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(listOf(waterDeep, waterBlue))
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                daily = repo.addWater(250)
                                MiadHealthWidgetProvider.updateAllWidgets(context)
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "+ كوب ماء (٢٥٠ مل)" else "+ Glass (250 ml)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.75f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(waterBlue.copy(alpha = 0.15f))
                            .border(1.dp, waterBlue.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                daily = repo.addWater(500)
                                MiadHealthWidgetProvider.updateAllWidgets(context)
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "+٥٠٠" else "+500",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = waterBlue
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = if (palette.isLight) 0.65f else 0.07f))
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                daily = repo.addWater(-250)
                                MiadHealthWidgetProvider.updateAllWidgets(context)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = if (isArabic) "إنقاص كوب" else "Remove 250ml",
                            tint = secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // ─── CARD 2: Movement & Steps (Compact & Scannable) ──────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (palette.isLight) {
                                listOf(Color(0xE8ECFDF5), Color(0xD8FFFFFF))
                            } else {
                                listOf(Color(0x1C34D399), Color(0x09FFFFFF))
                            }
                        )
                    )
                    .border(1.dp, stepEmerald.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(stepEmerald.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                                contentDescription = null,
                                tint = stepEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isArabic) "الحركة والخطوات" else "Movement",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = fmtNum(daily.steps.toString()),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp
                                    ),
                                    color = primaryText
                                )
                                Text(
                                    text = "/ ${fmtNum(daily.stepGoal.toString())}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secondaryText,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(stepEmerald.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isArabic) {
                                "${fmtNum(daily.activeMinutes.toString())} د نشاط"
                            } else {
                                "${fmtNum(daily.activeMinutes.toString())}m active"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = stepEmerald
                        )
                    }
                }

                // Glowing progress capsule
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(stepEmerald.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedStepProgress.coerceAtLeast(0.03f))
                            .height(9.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF059669), stepEmerald))
                            )
                    )
                }

                if (hasStepSensor && !hasActivityPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(stepEmerald.copy(alpha = 0.16f))
                            .border(1.dp, stepEmerald.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isArabic) "تفعيل عدّاد الخطوات التلقائي" else "Enable automatic step counter",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = stepEmerald
                        )
                        Text(
                            text = if (isArabic) "تفعيل" else "Allow",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                    }
                }

                // Compact quick-add active minutes row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 45).forEach { mins ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .background(stepEmerald.copy(alpha = 0.12f))
                                .border(1.dp, stepEmerald.copy(alpha = 0.30f), RoundedCornerShape(13.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    daily = repo.addActiveMinutes(mins)
                                    MiadHealthWidgetProvider.updateAllWidgets(context)
                                }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "+${fmtNum(mins.toString())} د" else "+${mins}m",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = stepEmerald
                            )
                        }
                    }
                }
            }

            // ─── CARD 3: Calm Sleep & Caffeine Summary (De-cluttered!) ───────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (palette.isLight) {
                                listOf(Color(0xE8F5F3FF), Color(0xD8FFFFFF))
                            } else {
                                listOf(Color(0x1EA78BFA), Color(0x09FFFFFF))
                            }
                        )
                    )
                    .border(1.dp, sleepIndigo.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = sleepIndigo,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = if (isArabic) "النوم والكافيين" else "Sleep & Caffeine",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                    }
                    val bedStr = HealthRepository.formatTime12(
                        healthCfg.targetBedtimeHour, healthCfg.targetBedtimeMinute, isArabic, config.numeralStyle
                    )
                    Text(
                        text = if (isArabic) "النوم $bedStr" else "Bed $bedStr",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = sleepIndigo
                    )
                }

                // Clean 2-column glance tiles: Caffeine Cutoff | Ideal Wake (5 cycles)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val cutoffTimeStr = HealthRepository.formatTime12(
                        caffeineStatus.cutoffHour24, caffeineStatus.cutoffMinute, isArabic, config.numeralStyle
                    )
                    val caffeineTint = if (caffeineStatus.isPastCutoff) sleepIndigo else warmAmber
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(caffeineTint.copy(alpha = 0.13f))
                            .border(1.dp, caffeineTint.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalCafe,
                                contentDescription = null,
                                tint = caffeineTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isArabic) "آخر قهوة" else "Caffeine Cutoff",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText
                            )
                        }
                        Text(
                            text = cutoffTimeStr,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        Text(
                            text = if (caffeineStatus.isPastCutoff) {
                                if (isArabic) "انتهى وقتها اليوم" else "Passed for today"
                            } else {
                                val h = caffeineStatus.minutesUntilCutoff / 60
                                val m = caffeineStatus.minutesUntilCutoff % 60
                                if (isArabic) "باقي ${fmtNum(h.toString())} س ${fmtNum(m.toString())} د"
                                else "${h}h ${m}m left"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = caffeineTint
                        )
                    }

                    val idealTimeStr = idealWakeOption?.let {
                        HealthRepository.formatTime12(it.hour24, it.minute, isArabic, config.numeralStyle)
                    } ?: "--"
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(sleepIndigo.copy(alpha = 0.13f))
                            .border(1.dp, sleepIndigo.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSleepPlanner = true
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isArabic) "لو نمت الآن (٧.٥ س ★)" else "Sleep now (7.5h ★)",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = idealTimeStr,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        Text(
                            text = if (daily.lastSleepMinutes > 0) {
                                val lh = daily.lastSleepMinutes / 60
                                val lm = daily.lastSleepMinutes % 60
                                val lbl = if (lm == 0) "${fmtNum(lh.toString())} ${if (isArabic) "س" else "h"}"
                                else "${fmtNum(lh.toString())}.${fmtNum((lm * 10 / 60).toString())} ${if (isArabic) "س" else "h"}"
                                if (isArabic) "آخر نوم: $lbl" else "Last: $lbl"
                            } else {
                                if (isArabic) "٥ دورات نوم مثالية" else "5 ideal sleep cycles"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = sleepIndigo
                        )
                    }
                }

                // Single clean entry point to full Sleep Cycle Calculator & Sleep Log
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = if (palette.isLight) 0.55f else 0.06f))
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSleepPlanner = true
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isArabic) "حاسبة دورات النوم وتسجيل نومك" else "Sleep Cycle Calculator & Log",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = primaryText
                    )
                    Icon(
                        imageVector = if (isArabic) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = sleepIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(84.dp).navigationBarsPadding())
        }
    }

    if (showSleepPlanner) {
        SleepPlannerDialog(
            config = config,
            healthCfg = healthCfg,
            daily = daily,
            nowMillis = nowMillis,
            repo = repo,
            onLogSleep = { mins ->
                daily = repo.logSleepDuration(mins)
            },
            onDismiss = { showSleepPlanner = false }
        )
    }

    if (showSettingsDialog) {
        HealthSettingsDialog(
            config = config,
            initialHealthConfig = healthCfg,
            accent = accent,
            onSave = { updated ->
                repo.saveConfig(updated)
                healthCfg = updated
                daily = repo.readDailyState()
                CompanionAlertScheduler.rescheduleAll(context)
                MiadHealthWidgetProvider.updateAllWidgets(context)
                showSettingsDialog = false
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showStreakSheet) {
        StreakStatsSheetDialog(
            track = HabitTrack.HEALTH,
            config = config,
            accent = waterBlue,
            onDismiss = { showStreakSheet = false }
        )
    }
}

@Composable
private fun SleepPlannerDialog(
    config: MiadConfig,
    healthCfg: HealthConfig,
    daily: HealthDailyState,
    nowMillis: Long,
    repo: HealthRepository,
    onLogSleep: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val sleepIndigo = Color(0xFFA78BFA)
    val fmtNum: (String) -> String = { CountdownCalculator.applyNumeralStyle(it, config.numeralStyle) }
    var calcMode by remember { mutableIntStateOf(0) }

    val wakeTimeStr = HealthRepository.formatTime12(
        healthCfg.targetWakeHour, healthCfg.targetWakeMinute, isArabic, config.numeralStyle
    )
    val cycleOptions = remember(calcMode, nowMillis, healthCfg) {
        if (calcMode == 0) repo.computeWakeTimesIfSleepNow(nowMillis)
        else repo.computeBedtimesForWake(healthCfg.targetWakeHour, healthCfg.targetWakeMinute)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF0E1320))
                .border(1.dp, sleepIndigo.copy(alpha = 0.30f), RoundedCornerShape(26.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isArabic) "حاسبة دورات النوم 🌙" else "Sleep Cycle Planner 🌙",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFF8F1E3)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            // 2-mode switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(100.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to (if (isArabic) "لو نمت الآن" else "If I sleep now"),
                    1 to (if (isArabic) "للاستيقاظ $wakeTimeStr" else "Wake at $wakeTimeStr")
                ).forEach { (idx, label) ->
                    val sel = calcMode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (sel) sleepIndigo.copy(alpha = 0.28f) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                calcMode = idx
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (sel) Color.White else Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cycleOptions.forEach { opt ->
                    val timeLabel = HealthRepository.formatTime12(opt.hour24, opt.minute, isArabic, config.numeralStyle)
                    val hrs = opt.durationMinutes / 60
                    val remMin = opt.durationMinutes % 60
                    val durLabel = if (remMin == 0) {
                        if (isArabic) "${fmtNum(hrs.toString())} س" else "${hrs}h"
                    } else {
                        if (isArabic) "${fmtNum(hrs.toString())}.٥ س" else "${hrs}.5h"
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (opt.isIdeal) sleepIndigo.copy(alpha = 0.18f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .border(
                                1.dp,
                                if (opt.isIdeal) sleepIndigo.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF8F1E3)
                        )
                        Text(
                            text = durLabel + if (opt.isIdeal) " ★" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (opt.isIdeal) sleepIndigo else Color(0xFF94A3B8)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            Text(
                text = if (isArabic) "كم ساعة نمت الليلة الماضية؟" else "How long did you sleep last night?",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFE2E8F0)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val sleepPresets = listOf(
                    360 to (if (isArabic) "٦ س" else "6h"),
                    420 to (if (isArabic) "٧ س" else "7h"),
                    450 to (if (isArabic) "٧.٥ س" else "7.5h"),
                    480 to (if (isArabic) "٨ س" else "8h"),
                    540 to (if (isArabic) "٩ س" else "9h")
                )
                sleepPresets.forEach { (mins, lbl) ->
                    val selected = daily.lastSleepMinutes == mins && daily.lastSleepDateKey == daily.dateKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) sleepIndigo.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                            .border(
                                1.dp,
                                if (selected) sleepIndigo else Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLogSleep(mins)
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) Color.White else Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthSettingsDialog(
    config: MiadConfig,
    initialHealthConfig: HealthConfig,
    accent: Color,
    onSave: (HealthConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val fmtNum: (String) -> String = { CountdownCalculator.applyNumeralStyle(it, config.numeralStyle) }

    var draft by remember { mutableStateOf(initialHealthConfig) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .heightIn(max = 700.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF0E1320))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(26.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isArabic) "تنبيهات وأهداف صحتي 🔔" else "Health Alerts & Goals 🔔",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFF8F1E3)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ─── Smart Health Reminders (4 timely alerts with instant Test) ───
                Text(
                    text = if (isArabic) "التنبيهات الذكية" else "Smart Reminders",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )

                HealthAlertToggleRow(
                    title = if (isArabic) "تذكير شرب الماء 💧" else "Hydration Reminder 💧",
                    subtitle = if (isArabic) "يتوقف عند بلوغ الهدف ويحترم رمضان" else "Pauses at goal & respects Ramadan",
                    checked = draft.hydrationRemindersEnabled,
                    onCheckedChange = { draft = draft.copy(hydrationRemindersEnabled = it) },
                    testLabel = if (isArabic) "تجربة" else "Test",
                    onTest = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        CompanionAlertReceiver.sendTestNotification(context, CompanionAlertScheduler.KIND_HYDRATION)
                        Toast.makeText(context, if (isArabic) "تم إرسال تجربة إشعار الماء 💧" else "Sent Water alert 💧", Toast.LENGTH_SHORT).show()
                    }
                )

                if (draft.hydrationRemindersEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(2, 3).forEach { hrs ->
                            val sel = draft.hydrationIntervalHours == hrs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) Color(0xFF38BDF8).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (sel) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    .clickable { draft = draft.copy(hydrationIntervalHours = hrs) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isArabic) "كل ${fmtNum(hrs.toString())} ساعات" else "Every ${hrs}h",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFF8F1E3)
                                )
                            }
                        }
                    }
                }

                HealthAlertToggleRow(
                    title = if (isArabic) "تنبيه آخر كوب قهوة ☕" else "Caffeine Cutoff Alert ☕",
                    subtitle = if (isArabic) "قبل انتهاء وقت الكافيين بـ ٣٠ دقيقة" else "30 min before daily caffeine cutoff",
                    checked = draft.caffeineReminderEnabled,
                    onCheckedChange = { draft = draft.copy(caffeineReminderEnabled = it) },
                    testLabel = if (isArabic) "تجربة" else "Test",
                    onTest = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        CompanionAlertReceiver.sendTestNotification(context, CompanionAlertScheduler.KIND_CAFFEINE)
                        Toast.makeText(context, if (isArabic) "تم إرسال تجربة إشعار الكافيين ☕" else "Sent Caffeine alert ☕", Toast.LENGTH_SHORT).show()
                    }
                )

                HealthAlertToggleRow(
                    title = if (isArabic) "دفعة الحركة المسائية 🚶" else "Afternoon Movement Nudge 🚶",
                    subtitle = if (isArabic) "٥:٠٠ م فقط إذا كانت خطواتك أقل من نصف الهدف" else "5:00 PM only if under 50% step goal",
                    checked = draft.movementReminderEnabled,
                    onCheckedChange = { draft = draft.copy(movementReminderEnabled = it) },
                    testLabel = if (isArabic) "تجربة" else "Test",
                    onTest = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        CompanionAlertReceiver.sendTestNotification(context, CompanionAlertScheduler.KIND_MOVEMENT)
                        Toast.makeText(context, if (isArabic) "تم إرسال تجربة إشعار الحركة 🚶" else "Sent Movement alert 🚶", Toast.LENGTH_SHORT).show()
                    }
                )

                HealthAlertToggleRow(
                    title = if (isArabic) "تذكير الاستعداد للنوم 🌙" else "Bedtime Wind-Down 🌙",
                    subtitle = if (isArabic) "قبل موعد نومك المستهدف بـ ٣٠ دقيقة" else "30 min before target bedtime",
                    checked = draft.bedtimeReminderEnabled,
                    onCheckedChange = { draft = draft.copy(bedtimeReminderEnabled = it) },
                    testLabel = if (isArabic) "تجربة" else "Test",
                    onTest = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        CompanionAlertReceiver.sendTestNotification(context, CompanionAlertScheduler.KIND_BEDTIME)
                        Toast.makeText(context, if (isArabic) "تم إرسال تجربة إشعار النوم 🌙" else "Sent Bedtime alert 🌙", Toast.LENGTH_SHORT).show()
                    }
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                Text(
                    text = if (isArabic) "أهدافك اليومية" else "Daily Goals",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )

                HealthStepperRow(
                    title = if (isArabic) "هدف الماء اليومي" else "Daily Water Goal",
                    valueText = "${fmtNum(draft.baseWaterGoalMl.toString())} ${if (isArabic) "مل" else "ml"}",
                    onDec = { draft = draft.copy(baseWaterGoalMl = (draft.baseWaterGoalMl - 250).coerceAtLeast(1500)) },
                    onInc = { draft = draft.copy(baseWaterGoalMl = (draft.baseWaterGoalMl + 250).coerceAtMost(4500)) }
                )

                HealthStepperRow(
                    title = if (isArabic) "هدف الخطوات اليومي" else "Daily Step Goal",
                    valueText = fmtNum(draft.stepGoal.toString()),
                    onDec = { draft = draft.copy(stepGoal = (draft.stepGoal - 1000).coerceAtLeast(2000)) },
                    onInc = { draft = draft.copy(stepGoal = (draft.stepGoal + 1000).coerceAtMost(15000)) }
                )

                HealthStepperRow(
                    title = if (isArabic) "موعد النوم المستهدف" else "Target Bedtime",
                    valueText = HealthRepository.formatTime12(draft.targetBedtimeHour, draft.targetBedtimeMinute, isArabic, config.numeralStyle),
                    onDec = {
                        val total = (draft.targetBedtimeHour * 60 + draft.targetBedtimeMinute - 30 + 1440) % 1440
                        draft = draft.copy(targetBedtimeHour = total / 60, targetBedtimeMinute = total % 60)
                    },
                    onInc = {
                        val total = (draft.targetBedtimeHour * 60 + draft.targetBedtimeMinute + 30) % 1440
                        draft = draft.copy(targetBedtimeHour = total / 60, targetBedtimeMinute = total % 60)
                    }
                )

                HealthStepperRow(
                    title = if (isArabic) "موعد الاستيقاظ المستهدف" else "Target Wake Time",
                    valueText = HealthRepository.formatTime12(draft.targetWakeHour, draft.targetWakeMinute, isArabic, config.numeralStyle),
                    onDec = {
                        val total = (draft.targetWakeHour * 60 + draft.targetWakeMinute - 30 + 1440) % 1440
                        draft = draft.copy(targetWakeHour = total / 60, targetWakeMinute = total % 60)
                    },
                    onInc = {
                        val total = (draft.targetWakeHour * 60 + draft.targetWakeMinute + 30) % 1440
                        draft = draft.copy(targetWakeHour = total / 60, targetWakeMinute = total % 60)
                    }
                )

                HealthStepperRow(
                    title = if (isArabic) "إيقاف الكافيين قبل النوم بـ" else "Caffeine Cutoff Before Bed",
                    valueText = "${fmtNum(draft.caffeineCutoffHours.toString())} ${if (isArabic) "ساعات" else "hrs"}",
                    onDec = { draft = draft.copy(caffeineCutoffHours = (draft.caffeineCutoffHours - 1).coerceAtLeast(4)) },
                    onInc = { draft = draft.copy(caffeineCutoffHours = (draft.caffeineCutoffHours + 1).coerceAtMost(12)) }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.25f))
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSave(draft)
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isArabic) "حفظ الإعدادات" else "Save Settings",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFF8F1E3)
                )
            }
        }
    }
}

@Composable
private fun HealthAlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testLabel: String,
    onTest: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFF8F1E3)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = Color(0xFF94A3B8)
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .clickable(onClick = onTest)
                .padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Text(
                text = testLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF7DD3FC)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun HealthStepperRow(
    title: String,
    valueText: String,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFE2E8F0),
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onDec),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "-", tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFFF8F1E3)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onInc),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "+", tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
    }
}
