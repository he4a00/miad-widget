package app.miad.countdown.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HadithBook
import app.miad.countdown.data.HadithRepository
import app.miad.countdown.data.HabitTrack
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.StreakStatsRepository
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.PosterCardExporter

/**
 * Compact, uncrowded 🔥 streak pill for each section header.
 */
@Composable
fun StreakBadgePill(
    streakCount: Int,
    config: MiadConfig,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val countStr = CountdownCalculator.applyNumeralStyle(streakCount.toString(), config.numeralStyle)
    val active = streakCount > 0
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (active) accent.copy(alpha = 0.20f) else cardBg)
            .border(
                1.dp,
                if (active) accent.copy(alpha = 0.52f) else cardBorder,
                RoundedCornerShape(100.dp)
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "🔥",
            fontSize = 12.sp
        )
        Text(
            text = countStr,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (active) primaryText else primaryText.copy(alpha = 0.72f)
        )
    }
}

/**
 * Rich per-section Statistics & Streaks Sheet:
 * Hero streak (Current · Best · Grace Day status), 30-day activity grid,
 * 2x2 section metrics, Overall Companion Streak strip, opt-in Streak-Saver toggle,
 * and 1-tap Share Progress Card (IBM Plex Sans Arabic PNG).
 */
@Composable
fun StreakStatsSheetDialog(
    track: HabitTrack,
    config: MiadConfig,
    accent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val statsRepo = remember { StreakStatsRepository.getInstance(context) }

    var activeTrack by remember(track) { mutableStateOf(track) }
    val snap = remember(activeTrack) { statsRepo.computeSnapshot(activeTrack) }
    val overallSnap = remember { statsRepo.computeSnapshot(HabitTrack.OVERALL) }
    val quranSnap = remember { statsRepo.computeSnapshot(HabitTrack.QURAN) }
    val prayerSnap = remember { statsRepo.computeSnapshot(HabitTrack.PRAYER) }
    val adhkarSnap = remember { statsRepo.computeSnapshot(HabitTrack.ADHKAR) }
    val hadithSnap = remember { statsRepo.computeSnapshot(HabitTrack.HADITH) }

    var streakSaverOn by remember { mutableStateOf(statsRepo.isStreakSaverEnabled()) }

    fun fmt(n: Int): String = CountdownCalculator.applyNumeralStyle(n.toString(), config.numeralStyle)

    // Section-specific 2x2 metrics
    val metrics: List<Pair<String, String>> = remember(activeTrack, snap, isArabic) {
        when (activeTrack) {
            HabitTrack.QURAN -> {
                val qRepo = QuranRepository.getInstance(context)
                val pagesAll = maxOf(statsRepo.readQuranPagesAllTime(), qRepo.readPagesReadToday())
                val pct = (qRepo.khatmaProgress() * 100f).toInt()
                val daysLeft = qRepo.estimatedDaysRemaining()
                listOf(
                    (if (isArabic) "أيام القراءة" else "Days Read") to fmt(snap.totalDays),
                    (if (isArabic) "إجمالي الصفحات" else "Pages Read") to fmt(pagesAll),
                    (if (isArabic) "تقدّم الختمة" else "Khatma Progress") to "${fmt(pct)}%",
                    (if (isArabic) "باقي للختمة" else "Est. Days Left") to (if (isArabic) "~${fmt(daysLeft)} يوم" else "~${fmt(daysLeft)}d")
                )
            }
            HabitTrack.PRAYER -> {
                val totalPrayers = statsRepo.readTotalPrayersLogged()
                listOf(
                    (if (isArabic) "أيام ٥/٥ كاملة" else "Full 5/5 Days") to fmt(snap.totalDays),
                    (if (isArabic) "إجمالي الصلوات" else "Prayers Logged") to fmt(totalPrayers),
                    (if (isArabic) "الالتزام (٣٠ يوم)" else "30-Day Consistency") to "${fmt(snap.consistency30Pct)}%",
                    (if (isArabic) "أطول سلسلة" else "Best Streak") to (if (isArabic) "${fmt(snap.bestStreak)} يوم" else "${fmt(snap.bestStreak)}d")
                )
            }
            HabitTrack.ADHKAR -> {
                val totalTasbih = statsRepo.readTasbihAllTime()
                listOf(
                    (if (isArabic) "أيام الأذكار" else "Active Days") to fmt(snap.totalDays),
                    (if (isArabic) "إجمالي التسبيحات" else "All-Time Tasbih") to fmt(totalTasbih),
                    (if (isArabic) "الالتزام (٣٠ يوم)" else "30-Day Consistency") to "${fmt(snap.consistency30Pct)}%",
                    (if (isArabic) "أطول سلسلة" else "Best Streak") to (if (isArabic) "${fmt(snap.bestStreak)} يوم" else "${fmt(snap.bestStreak)}d")
                )
            }
            HabitTrack.HADITH -> {
                val hRepo = HadithRepository.getInstance(context)
                val readIds = hRepo.readCompletedIds()
                val all = hRepo.loadAll()
                val nwTotal = all.count { it.book == HadithBook.NAWAWI_40 }.coerceAtLeast(42)
                val nwRead = all.count { it.book == HadithBook.NAWAWI_40 && readIds.contains(it.id) }
                val nwPct = ((nwRead * 100f) / nwTotal).toInt().coerceIn(0, 100)
                listOf(
                    (if (isArabic) "أيام القراءة" else "Days Active") to fmt(snap.totalDays),
                    (if (isArabic) "أحاديث مقروءة" else "Hadiths Read") to "${fmt(readIds.size)} / ${fmt(all.size.coerceAtLeast(1938))}",
                    (if (isArabic) "الأربعون النووية" else "40 Nawawi") to "${fmt(nwRead)}/${fmt(nwTotal)} (${fmt(nwPct)}%)",
                    (if (isArabic) "الالتزام (٣٠ يوم)" else "30-Day Consistency") to "${fmt(snap.consistency30Pct)}%"
                )
            }
            HabitTrack.OVERALL -> {
                listOf(
                    (if (isArabic) "أيام النشاط" else "Active Days") to fmt(snap.totalDays),
                    (if (isArabic) "أطول سلسلة" else "Best Streak") to (if (isArabic) "${fmt(snap.bestStreak)} يوم" else "${fmt(snap.bestStreak)}d"),
                    (if (isArabic) "الالتزام (٣٠ يوم)" else "30-Day Consistency") to "${fmt(snap.consistency30Pct)}%",
                    (if (isArabic) "سلسلة اليوم" else "Today") to (if (snap.completedToday) (if (isArabic) "مكتمل ✓" else "Done ✓") else (if (isArabic) "بانتظارك" else "Pending"))
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF10141F))
                .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(26.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "إحصائيات ${track.labelAr}" else "${track.labelEn} Stats",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF8F1E3)
                    )
                    Text(
                        text = if (snap.completedToday) {
                            if (isArabic) "سلسلة اليوم محفوظة ✓" else "Today's streak secured ✓"
                        } else {
                            if (isArabic) "أنجز وردك اليوم للحفاظ على سلسلتك" else "Log today to keep your streak growing"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (snap.completedToday) Color(0xFF4ADE80) else Color(0xFF94A3B8)
                    )
                }
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(22.dp).clickable(onClick = onDismiss)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Streak Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isArabic) "السلسلة الحالية" else "Current Streak",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "🔥 ${fmt(snap.currentStreak)}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFF8F1E3)
                            )
                            Text(
                                text = if (isArabic) "يوم" else if (snap.currentStreak == 1) "day" else "days",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isArabic) "أفضل سلسلة: ${fmt(snap.bestStreak)}" else "Best: ${fmt(snap.bestStreak)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8F1E3)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(
                                    if (snap.graceUsedInLast7Days) Color(0x28FBBF24) else Color(0x244ADE80)
                                )
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (snap.graceUsedInLast7Days) {
                                    if (isArabic) "يوم الراحة مستخدم" else "Grace day used"
                                } else {
                                    if (isArabic) "يوم راحة متاح 🛡" else "1 Grace day ready 🛡"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (snap.graceUsedInLast7Days) Color(0xFFFBBF24) else Color(0xFF4ADE80)
                            )
                        }
                    }
                }

                // 30-Day Mini Activity Grid (3 rows x 10 days)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabic) "آخر ٣٠ يوماً" else "Last 30 Days",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8F1E3)
                        )
                        Text(
                            text = "${fmt(snap.consistency30Pct)}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                    snap.last30Days.chunked(10).forEach { rowCells ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowCells.forEach { cell ->
                                val bg = when {
                                    cell.completed -> accent
                                    cell.isGraceUsed -> Color(0x88FBBF24)
                                    else -> Color.White.copy(alpha = 0.09f)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(bg)
                                        .then(
                                            if (cell.isToday) Modifier.border(1.3.dp, Color.White, RoundedCornerShape(6.dp))
                                            else Modifier
                                        )
                                )
                            }
                        }
                    }
                    // Compact 30-day legend
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            accent to (if (isArabic) "مكتمل" else "Done"),
                            Color(0x99FBBF24) to (if (isArabic) "يوم سماح" else "Grace Day"),
                            Color.White.copy(alpha = 0.14f) to (if (isArabic) "لم يُنجز" else "Missed")
                        ).forEach { (col, lbl) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(col))
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            }
                        }
                    }
                }

                // 2x2 Section Metrics Grid
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    metrics.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (label, value) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.04f))
                                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFF8F1E3),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Interactive Overall Companion Streak & 4-Pillar Switcher
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (activeTrack == HabitTrack.OVERALL) accent.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeTrack = HabitTrack.OVERALL
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabic) "سلسلة ميعاد الشاملة" else "Overall Companion Streak",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (activeTrack == HabitTrack.OVERALL) accent else Color(0xFFF8F1E3)
                        )
                        Text(
                            text = "🔥 ${fmt(overallSnap.currentStreak)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple(HabitTrack.QURAN, if (isArabic) "القرآن" else "Quran", quranSnap.currentStreak),
                            Triple(HabitTrack.PRAYER, if (isArabic) "الصلاة" else "Prayer", prayerSnap.currentStreak),
                            Triple(HabitTrack.ADHKAR, if (isArabic) "الأذكار" else "Adhkar", adhkarSnap.currentStreak),
                            Triple(HabitTrack.HADITH, if (isArabic) "الحديث" else "Hadith", hadithSnap.currentStreak)
                        ).forEach { (pillarTrack, lbl, cnt) ->
                            val sel = activeTrack == pillarTrack
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (sel) accent.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activeTrack = pillarTrack
                                    }
                                    .padding(vertical = 7.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "🔥${fmt(cnt)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (sel) accent else if (cnt > 0) Color(0xFFF8F1E3) else Color(0xFF64748B)
                                )
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) Color(0xFFF8F1E3) else Color(0xFF94A3B8),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Calm Qada (Missed Prayer) Tracker on Prayer Stats
                if (activeTrack == HabitTrack.PRAYER) {
                    val pRepo = remember { app.miad.countdown.data.PrayerRepository.getInstance(context) }
                    var qadaMap by remember { mutableStateOf(pRepo.readQadaCounts()) }
                    val totalQada = qadaMap.values.sum()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "سجل قضاء الصلوات" else "Qada (Missed Prayers)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFF8F1E3)
                            )
                            Text(
                                text = if (isArabic) "المتبقي: ${fmt(totalQada)}" else "Remaining: ${fmt(totalQada)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                        app.miad.countdown.data.PrayerName.entries.filter { it.isObligatory }.forEach { prayer ->
                            val cnt = qadaMap[prayer] ?: 0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) prayer.labelAr else prayer.labelEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                pRepo.adjustQadaCount(prayer, -1)
                                                qadaMap = pRepo.readQadaCounts()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) { Text("−", color = Color(0xFFF8F1E3), fontWeight = FontWeight.Bold) }
                                    Text(
                                        text = fmt(cnt),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (cnt > 0) accent else Color(0xFF64748B)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                pRepo.adjustQadaCount(prayer, +1)
                                                qadaMap = pRepo.readQadaCounts()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) { Text("+", color = Color(0xFFF8F1E3), fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }

                // Opt-in Late-Evening Streak-Saver Nudge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "تذكير حماية السلسلة (١٠:٣٠ م)" else "Streak-Saver Nudge (10:30 PM)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8F1E3)
                        )
                        Text(
                            text = if (isArabic) "يظهر فقط إذا لم تنجز أي ورد اليوم وسلسلتك ≥ ٢ يوم"
                            else "Only fires if streak ≥ 2 days & nothing logged today",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    MiadGoldSwitch(
                        checked = streakSaverOn,
                        onCheckedChange = { checked ->
                            streakSaverOn = checked
                            statsRepo.setStreakSaverEnabled(checked)
                            CompanionAlertScheduler.rescheduleAll(context)
                        }
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

            // 1-Tap Share Progress Card PNG
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.22f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        PosterCardExporter.shareStreakPosterCard(
                            context = context,
                            config = config,
                            snapshot = snap,
                            metrics = metrics
                        )
                    }
                    .padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (isArabic) "مشاركة بطاقة الإنجاز" else "Share Progress Card",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFF8F1E3)
                )
            }
        }
    }
}
