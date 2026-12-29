package app.miad.countdown.ui

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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
    val isArabic = config.isArabic
    val repo = remember { HealthRepository.getInstance(context) }
    val statsRepo = remember { StreakStatsRepository.getInstance(context) }

    var healthCfg by remember { mutableStateOf(repo.readConfig()) }
    var daily by remember { mutableStateOf(repo.readDailyState()) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var sleepCalcMode by remember { mutableIntStateOf(0) } // 0 = Sleep now, 1 = Target wake
    var showSettingsDialog by remember { mutableStateOf(false) }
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

    // Register hardware step counter listener when permitted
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

    // Refresh clock every 30s for sleep-cycle & caffeine countdown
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
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.06f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)
    val waterBlue = Color(0xFF38BDF8)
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
    val animatedWaterProgress by animateFloatAsState(
        targetValue = daily.waterProgress,
        animationSpec = tween(durationMillis = 480),
        label = "water_ring"
    )
    val animatedStepProgress by animateFloatAsState(
        targetValue = daily.stepsProgress,
        animationSpec = tween(durationMillis = 480),
        label = "steps_bar"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ─── Header ──────────────────────────────────────────────────────────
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
                    text = if (isArabic) "إيقاعك اليومي · ماء ونوم وحركة" else "Daily Rhythm · Hydration, Sleep & Steps",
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
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSettingsDialog = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = if (isArabic) "إعدادات صحتي" else "Health Settings",
                        tint = primaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // ─── Smart Weather / Ramadan Context Pill (only when active) ─────────
        if (daily.isRamadanActive || daily.heatBoostMl > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (daily.isRamadanActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(warmAmber.copy(alpha = 0.14f))
                            .border(1.dp, warmAmber.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🌙", fontSize = 14.sp)
                        Text(
                            text = if (isArabic) {
                                "وضع رمضان نشط · تنبيهات الماء تتحول تلقائياً بين المغرب والفجر"
                            } else {
                                "Ramadan Mode active · Water reminders shift to Maghrib → Fajr"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (palette.isLight) Color(0xFF92400E) else warmAmber
                        )
                    }
                }
                if (daily.heatBoostMl > 0 && daily.weatherTempC != null) {
                    val tempStr = fmtNum(daily.weatherTempC!!.toInt().toString())
                    val boostStr = fmtNum(daily.heatBoostMl.toString())
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(waterBlue.copy(alpha = 0.12f))
                            .border(1.dp, waterBlue.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("☀️", fontSize = 14.sp)
                        Text(
                            text = if (isArabic) {
                                "طقس دافئ ($tempStr°) · أضفنا +$boostStr مل لهدف الماء اليوم"
                            } else {
                                "Warm weather ($tempStr°C) · Added +$boostStr ml to today's water goal"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (palette.isLight) Color(0xFF0369A1) else Color(0xFF7DD3FC)
                        )
                    }
                }
            }
        }

        // ─── Card 1: Hydration Tracker ───────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                .padding(16.dp),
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(waterBlue.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = waterBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isArabic) "الترطيب وشرب الماء" else "Hydration",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        val glasses = daily.waterMl / 250
                        val goalGlasses = (daily.effectiveWaterGoalMl + 249) / 250
                        Text(
                            text = if (isArabic) {
                                "${fmtNum(glasses.toString())} من ${fmtNum(goalGlasses.toString())} أكواب"
                            } else {
                                "${fmtNum(glasses.toString())} of ${fmtNum(goalGlasses.toString())} glasses"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText
                        )
                    }
                }

                if (daily.waterGoalMet) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(stepEmerald.copy(alpha = 0.20f))
                            .border(1.dp, stepEmerald.copy(alpha = 0.50f), RoundedCornerShape(100.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isArabic) "تم الهدف ✓" else "Goal Met ✓",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = stepEmerald
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Circular water ring
                Box(
                    modifier = Modifier.size(106.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 10.dp.toPx()
                        val inset = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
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
                                listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFF7DD3FC))
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedWaterProgress,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = fmtNum(daily.waterMl.toString()),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = primaryText
                        )
                        Text(
                            text = "/ ${fmtNum(daily.effectiveWaterGoalMl.toString())} ${if (isArabic) "مل" else "ml"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = secondaryText
                        )
                    }
                }

                // Quick action buttons
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HealthQuickPill(
                            label = if (isArabic) "+٢٥٠ مل" else "+250 ml",
                            tint = waterBlue,
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                daily = repo.addWater(250)
                                MiadHealthWidgetProvider.updateAllWidgets(context)
                            }
                        )
                        HealthQuickPill(
                            label = if (isArabic) "+٥٠٠ مل" else "+500 ml",
                            tint = waterBlue,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                daily = repo.addWater(500)
                                MiadHealthWidgetProvider.updateAllWidgets(context)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HealthQuickPill(
                            label = if (isArabic) "−٢٥٠ مل" else "−250 ml",
                            tint = secondaryText,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                daily = repo.addWater(-250)
                                MiadHealthWidgetProvider.updateAllWidgets(context)
                            }
                        )
                        val pctStr = fmtNum("${(daily.waterProgress * 100).toInt()}%")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = if (palette.isLight) 0.45f else 0.05f))
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = pctStr,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = waterBlue
                            )
                        }
                    }
                }
            }
        }

        // ─── Card 2: Daily Movement & Hardware Steps ─────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(stepEmerald.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsWalk,
                            contentDescription = null,
                            tint = stepEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isArabic) "الحركة والخطوات" else "Movement & Steps",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        Text(
                            text = if (isArabic) {
                                "نشاط اليوم: ${fmtNum(daily.activeMinutes.toString())} د / ${fmtNum(daily.activeMinutesGoal.toString())} د"
                            } else {
                                "Active today: ${fmtNum(daily.activeMinutes.toString())}m / ${fmtNum(daily.activeMinutesGoal.toString())}m"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText
                        )
                    }
                }

                Text(
                    text = "${fmtNum(daily.steps.toString())} / ${fmtNum(daily.stepGoal.toString())}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = stepEmerald
                )
            }

            // Linear progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(stepEmerald.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedStepProgress.coerceAtLeast(0.02f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFF10B981), Color(0xFF34D399)))
                        )
                )
            }

            if (hasStepSensor && !hasActivityPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(stepEmerald.copy(alpha = 0.14f))
                        .border(1.dp, stepEmerald.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isArabic) "تفعيل عداد الخطوات التلقائي (بدون استهلاك بطارية)" else "Enable auto step counter (zero battery drain)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = stepEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (isArabic) "تفعيل" else "Allow",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryText
                    )
                }
            }

            // Manual quick walk / workout log
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 30, 45).forEach { mins ->
                    val label = if (isArabic) "+${fmtNum(mins.toString())} د مشي" else "+${mins}m walk"
                    HealthQuickPill(
                        label = label,
                        tint = stepEmerald,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            daily = repo.addActiveMinutes(mins)
                            MiadHealthWidgetProvider.updateAllWidgets(context)
                        }
                    )
                }
            }
        }

        // ─── Card 3: Sleep Cycles & Caffeine Cutoff ──────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(sleepIndigo.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = sleepIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isArabic) "دورات النوم والكافيين" else "Sleep Cycles & Caffeine",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        val bedtimeStr = HealthRepository.formatTime12(
                            healthCfg.targetBedtimeHour, healthCfg.targetBedtimeMinute, isArabic, config.numeralStyle
                        )
                        Text(
                            text = if (isArabic) "موعد النوم المستهدف: $bedtimeStr" else "Target bedtime: $bedtimeStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText
                        )
                    }
                }
            }

            // Caffeine Cutoff live banner
            val cutoffTimeStr = HealthRepository.formatTime12(
                caffeineStatus.cutoffHour24, caffeineStatus.cutoffMinute, isArabic, config.numeralStyle
            )
            val caffeineTint = if (caffeineStatus.isPastCutoff) sleepIndigo else warmAmber
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(caffeineTint.copy(alpha = 0.13f))
                    .border(1.dp, caffeineTint.copy(alpha = 0.34f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalCafe,
                    contentDescription = null,
                    tint = caffeineTint,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (caffeineStatus.isPastCutoff) {
                            if (isArabic) "انتهى وقت الكافيين اليوم ($cutoffTimeStr)" else "Caffeine cutoff passed ($cutoffTimeStr)"
                        } else {
                            val h = caffeineStatus.minutesUntilCutoff / 60
                            val m = caffeineStatus.minutesUntilCutoff % 60
                            if (isArabic) {
                                "آخر كوب قهوة قبل $cutoffTimeStr · باقي ${fmtNum(h.toString())} س ${fmtNum(m.toString())} د"
                            } else {
                                "Last coffee before $cutoffTimeStr · ${h}h ${m}m left"
                            }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = primaryText
                    )
                    Text(
                        text = if (isArabic) {
                            "قبل النوم بـ ${fmtNum(healthCfg.caffeineCutoffHours.toString())} ساعات لنوم أعمق"
                        } else {
                            "${healthCfg.caffeineCutoffHours}h before bedtime for deeper sleep"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = secondaryText
                    )
                }
            }

            // 90-Minute Sleep Cycle Calculator Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(100.dp))
                    .background(Color.White.copy(alpha = if (palette.isLight) 0.55f else 0.05f))
                    .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val wakeTimeStr = HealthRepository.formatTime12(
                    healthCfg.targetWakeHour, healthCfg.targetWakeMinute, isArabic, config.numeralStyle
                )
                listOf(
                    0 to (if (isArabic) "لو نمت الآن" else "If I sleep now"),
                    1 to (if (isArabic) "للاستيقاظ $wakeTimeStr" else "Wake at $wakeTimeStr")
                ).forEach { (idx, label) ->
                    val sel = sleepCalcMode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (sel) sleepIndigo.copy(alpha = 0.24f) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                sleepCalcMode = idx
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (sel) primaryText else secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val cycleOptions = remember(sleepCalcMode, nowMillis, healthCfg) {
                if (sleepCalcMode == 0) {
                    repo.computeWakeTimesIfSleepNow(nowMillis)
                } else {
                    repo.computeBedtimesForWake(healthCfg.targetWakeHour, healthCfg.targetWakeMinute)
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
                        if (isArabic) "${fmtNum(hrs.toString())} س ${fmtNum(remMin.toString())} د" else "${hrs}h ${remMin}m"
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (opt.isIdeal) sleepIndigo.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = if (palette.isLight) 0.45f else 0.04f)
                            )
                            .border(
                                1.dp,
                                if (opt.isIdeal) sleepIndigo.copy(alpha = 0.48f) else cardBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        Text(
                            text = durLabel + if (opt.isIdeal) " ★" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = if (opt.isIdeal) sleepIndigo else secondaryText
                        )
                    }
                }
            }

            // Quick nightly sleep duration log
            HorizontalDivider(color = cardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isArabic) "سجّل نومك الليلة الماضية:" else "Log last night's sleep:",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText
                )
                if (daily.lastSleepMinutes > 0) {
                    val h = daily.lastSleepMinutes / 60
                    val m = daily.lastSleepMinutes % 60
                    val txt = if (m == 0) "${fmtNum(h.toString())}h" else "${fmtNum(h.toString())}h ${fmtNum(m.toString())}m"
                    Text(
                        text = if (isArabic) "آخر تسجيل: $txt" else "Last: $txt",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = sleepIndigo
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(360 to "6h", 420 to "7h", 450 to "7.5h", 480 to "8h", 540 to "9h").forEach { (mins, lbl) ->
                    val selected = daily.lastSleepMinutes == mins && daily.lastSleepDateKey == daily.dateKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) sleepIndigo.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f))
                            .border(
                                1.dp,
                                if (selected) sleepIndigo.copy(alpha = 0.65f) else cardBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                daily = repo.logSleepDuration(mins)
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = fmtNum(lbl),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) primaryText else secondaryText
                        )
                    }
                }
            }
        }

        // Bottom clearance for FloatingGlassDock
        Spacer(modifier = Modifier.height(84.dp).navigationBarsPadding())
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
private fun HealthQuickPill(
    label: String,
    tint: Color,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = if (primary) 0.24f else 0.12f))
            .border(1.dp, tint.copy(alpha = if (primary) 0.58f else 0.30f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
                .heightIn(max = 680.dp)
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
                    text = if (isArabic) "أهداف وتنبيهات صحتي" else "Health Goals & Alerts",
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Water Goal stepper
                HealthStepperRow(
                    title = if (isArabic) "هدف الماء اليومي" else "Daily Water Goal",
                    valueText = "${fmtNum(draft.baseWaterGoalMl.toString())} ${if (isArabic) "مل" else "ml"}",
                    onDec = { draft = draft.copy(baseWaterGoalMl = (draft.baseWaterGoalMl - 250).coerceAtLeast(1500)) },
                    onInc = { draft = draft.copy(baseWaterGoalMl = (draft.baseWaterGoalMl + 250).coerceAtMost(4500)) }
                )

                // Step Goal stepper
                HealthStepperRow(
                    title = if (isArabic) "هدف الخطوات اليومي" else "Daily Step Goal",
                    valueText = fmtNum(draft.stepGoal.toString()),
                    onDec = { draft = draft.copy(stepGoal = (draft.stepGoal - 1000).coerceAtLeast(2000)) },
                    onInc = { draft = draft.copy(stepGoal = (draft.stepGoal + 1000).coerceAtMost(15000)) }
                )

                // Bedtime stepper (30 min steps)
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

                // Wake time stepper (30 min steps)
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

                // Caffeine cutoff hours
                HealthStepperRow(
                    title = if (isArabic) "إيقاف الكافيين قبل النوم بـ" else "Caffeine Cutoff Before Bed",
                    valueText = "${fmtNum(draft.caffeineCutoffHours.toString())} ${if (isArabic) "ساعات" else "hrs"}",
                    onDec = { draft = draft.copy(caffeineCutoffHours = (draft.caffeineCutoffHours - 1).coerceAtLeast(4)) },
                    onInc = { draft = draft.copy(caffeineCutoffHours = (draft.caffeineCutoffHours + 1).coerceAtMost(12)) }
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                // Hydration Reminder toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "تذكير شرب الماء الذكي 💧" else "Smart Hydration Reminders 💧",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8F1E3)
                        )
                        Text(
                            text = if (isArabic) {
                                "يتوقف تلقائياً عند بلوغ الهدف ويحترم ساعات صيام رمضان"
                            } else {
                                "Auto-pauses when goal is met & shifts to night in Ramadan"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Switch(
                        checked = draft.hydrationRemindersEnabled,
                        onCheckedChange = { draft = draft.copy(hydrationRemindersEnabled = it) }
                    )
                }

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
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isArabic) "كل ${fmtNum(hrs.toString())} ساعات" else "Every ${hrs}h",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFF8F1E3)
                                )
                            }
                        }
                    }
                }

                // Bedtime Wind-Down toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "تذكير الاستعداد للنوم 🌙" else "Bedtime Wind-Down Alert 🌙",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8F1E3)
                        )
                        Text(
                            text = if (isArabic) "قبل موعد نومك المستهدف بـ ٣٠ دقيقة" else "30 minutes before target bedtime",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Switch(
                        checked = draft.bedtimeReminderEnabled,
                        onCheckedChange = { draft = draft.copy(bedtimeReminderEnabled = it) }
                    )
                }

                // 1-Tap Test buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF38BDF8).copy(alpha = 0.15f))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.40f), RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                CompanionAlertReceiver.sendTestNotification(context, CompanionAlertScheduler.KIND_HYDRATION)
                                Toast.makeText(context, if (isArabic) "تم إرسال تجربة إشعار الماء 💧" else "Sent Hydration test alert 💧", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "تجربة الماء ▶" else "Test Water ▶",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF7DD3FC)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFA78BFA).copy(alpha = 0.15f))
                            .border(1.dp, Color(0xFFA78BFA).copy(alpha = 0.40f), RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                CompanionAlertReceiver.sendTestNotification(context, CompanionAlertScheduler.KIND_BEDTIME)
                                Toast.makeText(context, if (isArabic) "تم إرسال تجربة إشعار النوم 🌙" else "Sent Bedtime test alert 🌙", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "تجربة النوم ▶" else "Test Bedtime ▶",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFC4B5FD)
                        )
                    }
                }
            }

            // Save button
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
