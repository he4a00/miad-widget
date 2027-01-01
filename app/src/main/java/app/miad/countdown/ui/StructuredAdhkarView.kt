package app.miad.countdown.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.AdhkarPeriod
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.StructuredAdhkarRepository

@Composable
fun StructuredAdhkarView(
    config: MiadConfig,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    autoOpenFocusReader: Boolean = false,
    requestedPeriod: AdhkarPeriod? = null,
    periodRequestId: Int = 0
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val repo = remember { StructuredAdhkarRepository.getInstance(context) }
    val isArabic = config.isArabic

    var period by remember { mutableStateOf(if (periodRequestId > 0 && requestedPeriod != null) requestedPeriod else repo.defaultPeriod()) }
    var stateVersion by remember { mutableIntStateOf(0) }
    var focusReaderOpen by remember(autoOpenFocusReader) { mutableStateOf(autoOpenFocusReader) }

    androidx.compose.runtime.LaunchedEffect(periodRequestId, requestedPeriod) {
        if (periodRequestId > 0 && requestedPeriod != null) {
            period = requestedPeriod
            // If coming straight from logging a new prayer and After Prayer pack was already completed earlier today, reset it fresh!
            if (requestedPeriod == AdhkarPeriod.AFTER_PRAYER) {
                val packItems = repo.itemsFor(AdhkarPeriod.AFTER_PRAYER)
                val allFinished = packItems.all { repo.readRemaining(AdhkarPeriod.AFTER_PRAYER, it.id, it.targetCount) == 0 }
                if (allFinished) {
                    repo.resetPeriod(AdhkarPeriod.AFTER_PRAYER)
                    stateVersion++
                }
            }
        }
    }

    val items = remember(period) { repo.itemsFor(period) }
    val remainingMap = remember(period, stateVersion) {
        items.associate { it.id to repo.readRemaining(period, it.id, it.targetCount) }
    }
    val completedCount = remainingMap.values.count { it == 0 }
    val totalCount = items.size.coerceAtLeast(1)
    val progress = completedCount.toFloat() / totalCount.toFloat()
    val animatedSweep by animateFloatAsState(targetValue = 360f * progress, label = "adhkar_ring")
    val streak = remember(stateVersion) { repo.readStreak() }
    val allDone = completedCount == totalCount

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Scrollable Hisn Al-Muslim Period Switcher (7 Packs) + Safe Reset
        var confirmReset by remember { mutableStateOf(false) }
        if (confirmReset) {
            MiadConfirmDialog(
                title = if (isArabic) "إعادة ضبط العدّادات؟" else "Reset Counters?",
                message = if (isArabic) "سيتم تصفير تقدّم «${period.labelAr}» لليوم فقط."
                else "This will reset today's progress for ${period.labelEn}.",
                confirmLabel = if (isArabic) "إعادة ضبط" else "Reset",
                cancelLabel = if (isArabic) "إلغاء" else "Cancel",
                isArabic = isArabic,
                isDestructive = true,
                onConfirm = {
                    confirmReset = false
                    repo.resetPeriod(period)
                    stateVersion++
                },
                onDismiss = { confirmReset = false }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdhkarPeriod.entries.forEach { p ->
                    val selected = p == period
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else cardBg)
                            .border(1.dp, if (selected) accent.copy(alpha = 0.55f) else cardBorder, RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                period = p
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (isArabic) p.labelAr else p.labelEn,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) primaryText else secondaryText,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(cardBg)
                    .border(1.dp, cardBorder, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        confirmReset = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = secondaryText, modifier = Modifier.size(16.dp))
            }
        }

        // 2. Completion Ring + Daily Streak + Focus Reader CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, if (allDone) accent else cardBorder, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (allDone) {
                        if (isArabic) "تقبّل الله · أتممت الأذكار ✓" else "All Adhkar Completed ✓"
                    } else {
                        if (isArabic) "تقدّمك اليوم" else "Today's Progress"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (allDone) accent else primaryText
                )
                val streakText = if (streak > 0) {
                    val sNum = CountdownCalculator.applyNumeralStyle(streak.toString(), config.numeralStyle)
                    if (isArabic) "سلسلة $sNum أيام متواصلة 🔥" else "$sNum-day streak 🔥"
                } else {
                    if (isArabic) "اضغط على كل بطاقة للعدّ" else "Tap each card to count down"
                }
                Text(
                    text = streakText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            focusReaderOpen = true
                        }
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (isArabic) "وضع التركيز" else "Focus Reader",
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryText
                    )
                }
            }

            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = cardBorder,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                val doneStr = CountdownCalculator.applyNumeralStyle("$completedCount/$totalCount", config.numeralStyle)
                Text(
                    text = doneStr,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = primaryText
                )
            }
        }

        // 3. Tap-to-Count Checklist Cards
        items.forEach { item ->
            val rem = remainingMap[item.id] ?: item.targetCount
            val isDone = rem == 0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (isDone) 0.52f else 1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(1.dp, if (isDone) accent.copy(alpha = 0.45f) else cardBorder, RoundedCornerShape(20.dp))
                    .clickable(enabled = !isDone) {
                        val after = repo.decrement(period, item)
                        stateVersion++
                        app.miad.countdown.data.SensoryAudioEngine.playTasbihClickIfEnabled(context, after == 0)
                        if (after == 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isArabic) item.textAr else item.textEn,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = primaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) item.virtueAr else item.virtueEn,
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    if (isDone) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    } else {
                        val remStr = CountdownCalculator.applyNumeralStyle(rem.toString(), config.numeralStyle)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(100.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = remStr,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }
            }
        }
    }

    // 4. Full-Screen Swipeable Distraction-Free Focus Reader (وضع التركيز)
    if (focusReaderOpen && items.isNotEmpty()) {
        val initialIdx = remember(period) {
            items.indexOfFirst { (remainingMap[it.id] ?: it.targetCount) > 0 }.coerceAtLeast(0)
        }
        val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { items.size })
        val coroutineScope = rememberCoroutineScope()
        var fontSizeSp by remember { mutableIntStateOf(22) }

        val currentItem = items.getOrNull(pagerState.currentPage)
        val allCompleted = completedCount >= totalCount

        fun countCurrent() {
            val item = items.getOrNull(pagerState.currentPage) ?: return
            val curRem = remainingMap[item.id] ?: item.targetCount
            if (curRem <= 0) return
            val after = repo.decrement(period, item)
            stateVersion++
            app.miad.countdown.data.SensoryAudioEngine.playTasbihClickIfEnabled(context, after == 0)
            if (after == 0) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                // Auto-advance to next pending dhikr smoothly
                val nextPending = ((pagerState.currentPage + 1) until items.size).firstOrNull { idx ->
                    val it = items[idx]
                    (repo.readRemaining(period, it.id, it.targetCount)) > 0
                } ?: items.indices.firstOrNull { idx ->
                    val it = items[idx]
                    (repo.readRemaining(period, it.id, it.targetCount)) > 0
                }
                if (nextPending != null && nextPending != pagerState.currentPage) {
                    coroutineScope.launch {
                        kotlinx.coroutines.delay(180L)
                        pagerState.animateScrollToPage(nextPending)
                    }
                }
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        Dialog(
            onDismissRequest = { focusReaderOpen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            // Hardware Volume Up & Volume Down = +1 while Focus Reader is open!
            VolumeKeyCounterEffect(enabled = !allCompleted) {
                countCurrent()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF6080B12))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 36.dp)
            ) {
                // Top Bar: Progress + A-/A+ Font Controls + Close
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = CountdownCalculator.applyNumeralStyle(
                                "${pagerState.currentPage + 1} / ${items.size}",
                                config.numeralStyle
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Text(
                            text = if (isArabic) "اسحب للتنقل · أزرار الصوت للعدّ" else "Swipe to navigate · Volume keys = +1",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.52f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // A- font size
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(100.dp))
                                .clickable { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(16) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("A−", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                        // A+ font size
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(100.dp))
                                .clickable { fontSizeSp = (fontSizeSp + 2).coerceAtMost(32) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("A+", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { focusReaderOpen = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                if (allCompleted) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(60.dp))
                        Text(
                            text = if (isArabic) "تقبّل الله · أتممت ${period.labelAr}" else "Completed ${period.labelEn}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 60.dp, bottom = 68.dp)
                    ) { pageIndex ->
                        val item = items[pageIndex]
                        val rem = remainingMap[item.id] ?: item.targetCount
                        val isDone = rem == 0

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    enabled = !isDone,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { countCurrent() },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Text(
                                    text = if (isArabic) item.textAr else item.textEn,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.75f).sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (isDone) Color.White.copy(alpha = 0.55f) else Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (isArabic) item.virtueAr else item.virtueEn,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent.copy(alpha = 0.90f),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(86.dp)
                                        .clip(CircleShape)
                                        .background(if (isDone) accent.copy(alpha = 0.30f) else accent.copy(alpha = 0.20f))
                                        .border(2.dp, accent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isDone) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = accent, modifier = Modifier.size(38.dp))
                                    } else {
                                        Text(
                                            text = CountdownCalculator.applyNumeralStyle(rem.toString(), config.numeralStyle),
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                                Text(
                                    text = if (isDone) {
                                        if (isArabic) "أتممت هذا الذكر ✓ · اسحب للتالي" else "Completed ✓ · Swipe for next"
                                    } else {
                                        if (isArabic) "اضغط في أي مكان للعدّ" else "Tap anywhere to count"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }
                }

                // Bottom Bar: Undo (-1) for current item + Completed progress pill
                if (!allCompleted && currentItem != null) {
                    val curRem = remainingMap[currentItem.id] ?: currentItem.targetCount
                    val canUndo = curRem < currentItem.targetCount
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(100.dp))
                                .clickable(enabled = canUndo) {
                                    repo.incrementUndo(period, currentItem)
                                    stateVersion++
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isArabic) "تراجع (-١)" else "Undo (-1)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (canUndo) Color.White else Color.White.copy(alpha = 0.3f)
                            )
                        }

                        Text(
                            text = if (isArabic) "المكتمل: ${CountdownCalculator.applyNumeralStyle("$completedCount/$totalCount", config.numeralStyle)}"
                            else "Done: $completedCount/$totalCount",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                    }
                }
            }
        }
    }
}
