package app.miad.countdown.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.CountdownEventsRepository
import app.miad.countdown.data.HijriCalendarHelper
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.PrayerSchedule
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.RamadanFastStatus
import app.miad.countdown.data.RamadanRepository
import app.miad.countdown.widget.PosterCardExporter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Redesigned Editorial Hijri + Gregorian Monthly Calendar Sheet:
 * - Borderless, spacious grid (no heavy keypad boxes)
 * - Clear Hijri (bold top) vs Gregorian (subtle bottom) hierarchy + unified numerals
 * - Readable Arabic weekday labels (سبت · أحد · اثن · ثلا · أرب · خمي · جمع)
 * - Clean visual markers: ★ Gold Occasions, Sky-Blue Miad Events, subtle Emerald bar for White Days (13–15)
 */
@Composable
fun HijriCalendarDialog(
    config: MiadConfig,
    hijriOffsetDays: Int,
    accent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val todayTriple = remember(hijriOffsetDays) {
        HijriCalendarHelper.currentHijriYearMonthDay(System.currentTimeMillis(), hijriOffsetDays)
    }

    var viewYear by remember { mutableIntStateOf(todayTriple.first) }
    var viewMonth0 by remember { mutableIntStateOf(todayTriple.second) }

    val grid = remember(viewYear, viewMonth0, hijriOffsetDays) {
        HijriCalendarHelper.buildHijriMonthGrid(viewYear, viewMonth0, hijriOffsetDays)
    }

    // Map personal Miad countdown events by yyyy-MM-dd
    val miadEventMap = remember(config.targetEpochMillis) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val events = CountdownEventsRepository.getInstance(context).readEvents(config)
        val map = LinkedHashMap<String, MutableList<String>>()
        events.forEach { ev ->
            val key = fmt.format(Date(ev.targetEpochMillis))
            map.getOrPut(key) { mutableListOf() }.add(ev.title)
        }
        map
    }

    var selectedDay by remember(viewYear, viewMonth0) {
        mutableStateOf(grid.days.firstOrNull { it.isToday } ?: grid.days.firstOrNull())
    }

    fun fmtNum(n: Int): String = CountdownCalculator.applyNumeralStyle(n.toString(), config.numeralStyle)

    fun dayKey(cell: HijriCalendarHelper.HijriDayCell): String =
        String.format(Locale.US, "%04d-%02d-%02d", cell.gregYear, cell.gregMonth0 + 1, cell.gregDay)

    val dayHeaders = if (isArabic) {
        listOf("سبت", "أحد", "اثن", "ثلا", "أرب", "خمي", "جمع")
    } else {
        listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")
    }

    val goldColor = Color(0xFFF5C86B)
    val skyColor = Color(0xFF38BDF8)
    val emeraldColor = Color(0xFF34D399)

    val gregSpan = remember(grid, isArabic, config.numeralStyle) {
        val f = grid.days.firstOrNull()
        val l = grid.days.lastOrNull()
        if (f != null && l != null) {
            val fmt = SimpleDateFormat("MMMM yyyy", if (isArabic) Locale.forLanguageTag("ar") else Locale.US)
            val a = CountdownCalculator.applyNumeralStyle(fmt.format(Date(f.epochMillis)), config.numeralStyle)
            val b = CountdownCalculator.applyNumeralStyle(fmt.format(Date(l.epochMillis)), config.numeralStyle)
            if (a == b) a else "$a – $b"
        } else ""
    }

    val gregFullFmt = remember(isArabic) {
        SimpleDateFormat(if (isArabic) "EEEE، d MMMM yyyy" else "EEEE, d MMMM yyyy", if (isArabic) Locale.forLanguageTag("ar") else Locale.US)
    }
    var showMonthTimetable by remember { mutableStateOf(false) }
    val prayerRepo = remember { PrayerRepository.getInstance(context) }
    val prayerCfg = remember { prayerRepo.readConfig() }
    val activeCity = remember { app.miad.countdown.data.WeatherRepository.getInstance(context).getActiveCity() }
    val cityUtcOff = remember(activeCity.id) { app.miad.countdown.data.WeatherRepository.getInstance(context).readCityUtcOffsetSeconds(activeCity.id) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 720.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color(0xFF131927), Color(0xFF0B0F19))
                    )
                )
                .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ─── Top Utility Row (Mode Toggle + Today jump + Close) ──────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(false to (if (isArabic) "التقويم" else "Calendar"), true to (if (isArabic) "جدول المواقيت" else "Timetable")).forEach { (isTbl, lbl) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (showMonthTimetable == isTbl) accent.copy(alpha = 0.24f) else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showMonthTimetable = isTbl
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (showMonthTimetable == isTbl) accent else Color(0xFF94A3B8)
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (viewYear != todayTriple.first || viewMonth0 != todayTriple.second) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(accent.copy(alpha = 0.18f))
                                .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewYear = todayTriple.first
                                    viewMonth0 = todayTriple.second
                                }
                                .padding(horizontal = 11.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isArabic) "اليوم" else "Today",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.07f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = if (isArabic) "إغلاق" else "Close",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // ─── Centered Hero Month Navigator ───────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val (ny, nm) = HijriCalendarHelper.shiftHijriMonth(viewYear, viewMonth0, -1)
                            viewYear = ny
                            viewMonth0 = nm
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isArabic) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                        contentDescription = if (isArabic) "الشهر السابق" else "Previous Month",
                        tint = Color(0xFFF8F1E3),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${HijriCalendarHelper.monthName(viewMonth0, isArabic)} ${fmtNum(viewYear)} ${if (isArabic) "هـ" else "AH"}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = Color(0xFFF8F1E3)
                    )
                    Text(
                        text = gregSpan,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7DD3FC).copy(alpha = 0.85f)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val (ny, nm) = HijriCalendarHelper.shiftHijriMonth(viewYear, viewMonth0, 1)
                            viewYear = ny
                            viewMonth0 = nm
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isArabic) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                        contentDescription = if (isArabic) "الشهر التالي" else "Next Month",
                        tint = Color(0xFFF8F1E3),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // ─── Subtle Key: Large White = Hijri · Small Blue = Gregorian ────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "الرقم الكبير: هجري" else "Top: Hijri",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFE2E8F0)
                )
                Text(
                    text = "  ·  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF475569)
                )
                Text(
                    text = if (isArabic) "الرقم السفلي: ميلادي" else "Bottom: Gregorian",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(0xFF7DD3FC).copy(alpha = 0.85f)
                )
            }

            // ─── Readable Weekday Headers ────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                dayHeaders.forEachIndexed { idx, h ->
                    val isFriday = idx == 6
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (isFriday) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isFriday) accent else Color(0xFF64748B),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ─── Clean Borderless Editorial Calendar Grid ────────────────
                val totalCells = grid.leadingEmptySlots + grid.days.size
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (c in 0 until 7) {
                                val idx = r * 7 + c - grid.leadingEmptySlots
                                val cell = grid.days.getOrNull(idx)
                                if (cell == null) {
                                    Box(modifier = Modifier.weight(1f).height(48.dp))
                                } else {
                                    val isSelected = selectedDay?.hijriDay == cell.hijriDay
                                    val hasMiadEvent = miadEventMap.containsKey(dayKey(cell))
                                    val hasOccasion = cell.occasionAr != null
                                    val isWhiteDay = cell.isWhiteDay

                                    val cellBg = when {
                                        isSelected -> accent
                                        hasOccasion -> goldColor.copy(alpha = 0.16f)
                                        hasMiadEvent -> skyColor.copy(alpha = 0.16f)
                                        cell.isToday -> accent.copy(alpha = 0.14f)
                                        else -> Color.Transparent
                                    }
                                    val cellBorder = when {
                                        isSelected -> accent
                                        cell.isToday -> accent.copy(alpha = 0.72f)
                                        hasOccasion -> goldColor.copy(alpha = 0.50f)
                                        hasMiadEvent -> skyColor.copy(alpha = 0.50f)
                                        else -> Color.Transparent
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cellBg)
                                            .then(
                                                if (cellBorder != Color.Transparent) {
                                                    Modifier.border(
                                                        width = if (cell.isToday || isSelected) 1.3.dp else 0.8.dp,
                                                        color = cellBorder,
                                                        shape = RoundedCornerShape(14.dp)
                                                    )
                                                } else Modifier
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedDay = cell
                                            }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = fmtNum(cell.hijriDay),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 14.5.sp,
                                                fontWeight = if (isSelected || cell.isToday || hasOccasion || hasMiadEvent) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = when {
                                                isSelected -> Color(0xFF0A0F1A)
                                                hasOccasion -> Color(0xFFFDE68A)
                                                hasMiadEvent -> Color(0xFFBAE6FD)
                                                cell.isToday -> accent
                                                else -> Color(0xFFF1F5F9)
                                            }
                                        )
                                        Text(
                                            text = fmtNum(cell.gregDay),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = when {
                                                isSelected -> Color(0xFF0A0F1A).copy(alpha = 0.72f)
                                                else -> Color(0xFF7DD3FC).copy(alpha = 0.62f)
                                            }
                                        )
                                        // Clean, minimal indicator row (no green-dot spam across 11 days)
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasOccasion) {
                                                Box(
                                                    Modifier
                                                        .size(5.5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) Color(0xFF0A0F1A) else goldColor)
                                                )
                                            }
                                            if (hasMiadEvent) {
                                                Box(
                                                    Modifier
                                                        .size(5.5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) Color(0xFF0A0F1A) else skyColor)
                                                )
                                            }
                                            if (isWhiteDay && !hasOccasion && !hasMiadEvent) {
                                                Box(
                                                    Modifier
                                                        .size(width = 12.dp, height = 2.5.dp)
                                                        .clip(RoundedCornerShape(100.dp))
                                                        .background(if (isSelected) Color(0xFF0A0F1A).copy(alpha = 0.7f) else emeraldColor)
                                                )
                                            }
                                            if (!hasOccasion && !hasMiadEvent && !isWhiteDay) {
                                                Box(Modifier.size(3.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact Legend Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(goldColor, if (isArabic) "مناسبة" else "Occasion")
                    LegendDot(emeraldColor, if (isArabic) "الأيام البيض" else "White Days")
                    LegendDot(skyColor, if (isArabic) "موعد ميعاد" else "Miad Event")
                }

                // ─── Unified Selected Day + Monthly Highlights Card ──────────
                val sel = selectedDay
                val monthHighlights = remember(grid, miadEventMap, isArabic) {
                    buildList<Triple<HijriCalendarHelper.HijriDayCell, String, Color>> {
                        grid.days.forEach { dCell ->
                            val occ = if (isArabic) dCell.occasionAr else dCell.occasionEn
                            if (!occ.isNullOrBlank()) {
                                add(Triple(dCell, "★ $occ", goldColor))
                            }
                            miadEventMap[dayKey(dCell)].orEmpty().forEach { evTitle ->
                                add(Triple(dCell, "⏳ $evTitle", skyColor))
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.055f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (sel != null) {
                        val gregStr = CountdownCalculator.applyNumeralStyle(
                            gregFullFmt.format(Date(sel.epochMillis)),
                            config.numeralStyle
                        )
                        val hijriStr = "${fmtNum(sel.hijriDay)} ${HijriCalendarHelper.monthName(sel.hijriMonth0, isArabic)} ${fmtNum(sel.hijriYear)} ${if (isArabic) "هـ" else "AH"}"
                        val evTitles = miadEventMap[dayKey(sel)].orEmpty()
                        val occasion = if (isArabic) sel.occasionAr else sel.occasionEn

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = hijriStr,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent
                                )
                                Text(
                                    text = gregStr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            if (sel.isToday) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(accent.copy(alpha = 0.18f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "اليوم" else "Today",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                            }
                        }

                        // Selected day's 5 prayer times strip
                        val dayPrayers = remember(sel.epochMillis, activeCity.id, prayerCfg) {
                            PrayerEngine.computeEntriesForDate(
                                epochMillis = sel.epochMillis,
                                latitude = activeCity.latitude,
                                longitude = activeCity.longitude,
                                config = prayerCfg,
                                utcOffsetSecondsOverride = cityUtcOff
                            ).filter { it.name.isObligatory }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            dayPrayers.forEach { entry ->
                                val tStr = PrayerEngine.formatTime12h(
                                    entry.epochMillis, isArabic, config.numeralStyle, cityUtcOff
                                ).replace(" ص", "").replace(" م", "").replace(" AM", "").replace(" PM", "")
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (isArabic) entry.name.labelAr else entry.name.labelEn.take(3),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = tStr,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFF8F1E3)
                                    )
                                }
                            }
                        }

                        if (!occasion.isNullOrBlank()) {
                            Text(
                                text = "★ $occasion",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = goldColor
                            )
                        }
                        if (sel.isWhiteDay || sel.isSunnahMonThu) {
                            val fastLabel = buildList {
                                if (sel.isWhiteDay) add(if (isArabic) "الأيام البيض" else "White Day")
                                if (sel.isSunnahMonThu) add(if (isArabic) "صيام سنّة (اثنين/خميس)" else "Mon/Thu Sunnah Fast")
                            }.joinToString(" · ")
                            Text(
                                text = "🌙 $fastLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = emeraldColor
                            )
                        }
                        evTitles.forEach { ev ->
                            Text(
                                text = "⏳ ${if (isArabic) "موعدك:" else "Miad:"} $ev",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = skyColor
                            )
                        }
                    }

                    if (showMonthTimetable) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Text(
                            text = if (isArabic) "جدول مواقيت الشهر · ${activeCity.name}" else "Monthly Prayer Timetable · ${activeCity.name}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            grid.days.forEach { dCell ->
                                val entries = remember(dCell.epochMillis, activeCity.id, prayerCfg) {
                                    PrayerEngine.computeEntriesForDate(
                                        epochMillis = dCell.epochMillis,
                                        latitude = activeCity.latitude,
                                        longitude = activeCity.longitude,
                                        config = prayerCfg,
                                        utcOffsetSecondsOverride = cityUtcOff
                                    ).filter { it.name.isObligatory }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (dCell.isToday) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.03f))
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = fmtNum(dCell.hijriDay),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (dCell.isToday) accent else Color(0xFFF8F1E3),
                                        modifier = Modifier.width(24.dp)
                                    )
                                    entries.forEach { e ->
                                        val compact = PrayerEngine.formatTime12h(
                                            e.epochMillis, isArabic, config.numeralStyle, cityUtcOff
                                        ).replace(" ص", "").replace(" م", "").replace(" AM", "").replace(" PM", "")
                                        Text(
                                            text = compact,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = Color(0xFFCBD5E1)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (monthHighlights.isNotEmpty()) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Text(
                            text = if (isArabic) "مناسبات ومواعيد هذا الشهر" else "Highlights This Month",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF94A3B8)
                        )
                        monthHighlights.forEach { (dCell, label, badgeColor) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(badgeColor.copy(alpha = 0.13f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedDay = dCell
                                    }
                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = badgeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${fmtNum(dCell.hijriDay)} ${HijriCalendarHelper.monthName(dCell.hijriMonth0, isArabic)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
    }
}

/**
 * Ramadan 1448 Sanctuary Sheet (Obsidian + Gold):
 * - Tab 0 (Today / اليوم): Live Iftar/Suhoor countdown hero, Ramadan Daily Du'a card,
 *   Taraweeh Raka'at pill (8 / 11 / 20), Daily Charity (صدقة اليوم) toggle, and Share Ramadan Progress Card.
 * - Tab 1 (Khatma / الختمة): Dynamic 30-Day Khatma Planner synced with Mushaf bookmark + 30-Juz toggle grid.
 * - Tab 2 (Fasting / الصيام): Interactive 30-day Fasting grid (Fasted / Excused / Qada / Unlogged) + Last 10 Nights.
 */
@Composable
fun RamadanCompanionDialog(
    config: MiadConfig,
    schedule: PrayerSchedule,
    nowMillis: Long,
    accent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val repo = remember { RamadanRepository.getInstance(context) }
    val prayerCfg = remember { PrayerRepository.getInstance(context).readConfig() }
    val quranBookmark = remember { QuranRepository.getInstance(context).readBookmark() }

    val ramadanDay = remember(prayerCfg.hijriOffsetDays, nowMillis / 60_000L) {
        repo.currentRamadanDay(prayerCfg.hijriOffsetDays, nowMillis)
    }
    val isActualRamadan = remember(prayerCfg.hijriOffsetDays, nowMillis / 60_000L) {
        HijriCalendarHelper.isRamadan(nowMillis, prayerCfg.hijriOffsetDays)
    }

    var activeTab by remember { mutableIntStateOf(0) }
    var doneJuz by remember { mutableStateOf(repo.readCompletedJuz()) }
    var doneLast10 by remember { mutableStateOf(repo.readCompletedLast10Nights()) }
    var taraweehRakaat by remember { mutableIntStateOf(repo.readTaraweehRakaatToday()) }
    var charityDone by remember { mutableStateOf(repo.isCharityDoneToday()) }
    var fastStatuses by remember { mutableStateOf(repo.readAllDayFastStatuses()) }

    fun fmt(n: Int): String = CountdownCalculator.applyNumeralStyle(n.toString(), config.numeralStyle)

    fun fmtPagesPerPrayer(value: Float): String {
        val rounded = kotlin.math.round(value * 10f) / 10f
        val raw = if (rounded == rounded.toInt().toFloat()) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
        return CountdownCalculator.applyNumeralStyle(raw, config.numeralStyle)
    }

    val gold = Color(0xFFF5C86B)
    val emerald = Color(0xFF4ADE80)
    val sky = Color(0xFF38BDF8)

    val fajrMs = schedule.entryFor(PrayerName.FAJR)?.epochMillis ?: nowMillis
    val maghribMs = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis ?: nowMillis
    val isFastingDaytime = nowMillis in fajrMs until maghribMs
    val targetLabel = if (isFastingDaytime) {
        if (isArabic) "المتبقي على الإفطار (المغرب)" else "Time Until Iftar (Maghrib)"
    } else {
        if (isArabic) "المتبقي على الإمساك (الفجر)" else "Time Until Suhoor Ends (Fajr)"
    }
    val targetMs = if (isFastingDaytime) {
        maghribMs
    } else {
        if (nowMillis < fajrMs) fajrMs else fajrMs + 86_400_000L
    }
    val remSec = ((targetMs - nowMillis) / 1000L).coerceAtLeast(0L)
    val rH = CountdownCalculator.formatDigits(remSec / 3600L, 2, config.numeralStyle)
    val rM = CountdownCalculator.formatDigits((remSec % 3600L) / 60L, 2, config.numeralStyle)
    val rS = CountdownCalculator.formatDigits(remSec % 60L, 2, config.numeralStyle)

    val fajrLabel = remember(fajrMs, isArabic, config.numeralStyle, schedule.utcOffsetSeconds) {
        PrayerEngine.formatTime12h(fajrMs, isArabic, config.numeralStyle, schedule.utcOffsetSeconds)
    }
    val maghribLabel = remember(maghribMs, isArabic, config.numeralStyle, schedule.utcOffsetSeconds) {
        PrayerEngine.formatTime12h(maghribMs, isArabic, config.numeralStyle, schedule.utcOffsetSeconds)
    }

    val dailyDua = remember(ramadanDay) { repo.dailyRamadanDua(ramadanDay) }
    val khatmaPlan = remember(quranBookmark.page, ramadanDay) {
        repo.computeDynamicKhatmaPlan(currentPage = quranBookmark.page, ramadanDay = ramadanDay)
    }

    val fastedCount = fastStatuses.values.count { it == RamadanFastStatus.FASTED }
    val excusedCount = fastStatuses.values.count { it == RamadanFastStatus.EXCUSED }
    val qadaCount = fastStatuses.values.count { it == RamadanFastStatus.QADA }

    val dialogSubtitle = if (repo.isPreviewEnabled() && !isActualRamadan) {
        if (isArabic) "رمضان ١٤٤٨ هـ · وضع المعاينة مفعّل" else "Ramadan 1448 AH · Preview Mode Active"
    } else {
        if (isArabic) "اليوم ${fmt(ramadanDay)} من رمضان · تقبّل الله طاعتكم"
        else "Ramadan Day ${fmt(ramadanDay)} · May Allah accept your fasting"
    }

    MiadStudioDialog(
        title = if (isArabic) "رفيق رمضان المبارك 🌙" else "Ramadan Sanctuary 🌙",
        subtitle = dialogSubtitle,
        isArabic = isArabic,
        accent = gold,
        maxWidthFraction = 0.94f,
        onDismiss = onDismiss
    ) {
        MiadSegmentedTabs(
            labels = if (isArabic) listOf("اليوم", "الختمة", "الصيام") else listOf("Today", "Khatma", "Fasting"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            accent = gold
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 470.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    // ─── Live Iftar / Suhoor Countdown Hero ──────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x2BF5C86B), Color(0x10F5C86B))
                                )
                            )
                            .border(1.dp, Color(0x66F5C86B), RoundedCornerShape(20.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = targetLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = gold
                        )
                        Text(
                            text = "$rH:$rM:$rS",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp
                            ),
                            color = Color(0xFFFDF6E3)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Text(
                                text = if (isArabic) "الإمساك · $fajrLabel" else "Suhoor · $fajrLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = if (isArabic) "الإفطار · $maghribLabel" else "Iftar · $maghribLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = gold
                            )
                        }
                    }

                    // ─── Ramadan Daily Du'a Card ─────────────────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.045f))
                            .border(1.dp, gold.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isArabic) {
                                "دعاء اليوم ${fmt(ramadanDay)} من رمضان ✨"
                            } else {
                                "Ramadan Day ${fmt(ramadanDay)} Du'a ✨"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = gold
                        )
                        Text(
                            text = dailyDua.first,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 25.sp
                            ),
                            color = Color(0xFFFDF6E3),
                            textAlign = if (isArabic) TextAlign.Start else TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!isArabic) {
                            Text(
                                text = dailyDua.second,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    // ─── Today's Taraweeh Raka'at Pill (8 / 11 / 20 ركعة) ───
                    val taraweehDone = taraweehRakaat > 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (taraweehDone) Color(0x1E4ADE80) else Color.White.copy(alpha = 0.045f))
                            .border(
                                1.dp,
                                if (taraweehDone) Color(0x664ADE80) else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                taraweehRakaat = repo.cycleTaraweehRakaatToday()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isArabic) "صلاة التراويح والقيام" else "Today's Taraweeh & Qiyam",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFFDF6E3)
                            )
                            Text(
                                text = if (isArabic) "اضغط للتبديل · ٨ / ١١ / ٢٠ ركعة" else "Tap to cycle · 8 / 11 / 20 raka'at",
                                style = MaterialTheme.typography.labelSmall,
                                color = MiadStudioMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (taraweehDone) emerald.copy(alpha = 0.22f) else gold.copy(alpha = 0.14f))
                                .border(
                                    1.dp,
                                    if (taraweehDone) emerald else gold.copy(alpha = 0.55f),
                                    RoundedCornerShape(100.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (taraweehDone) {
                                    if (isArabic) "${fmt(taraweehRakaat)} ركعة ✓" else "${fmt(taraweehRakaat)} Raka'at ✓"
                                } else {
                                    if (isArabic) "٨ / ١١ / ٢٠" else "8 / 11 / 20"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (taraweehDone) emerald else gold
                            )
                        }
                    }

                    // ─── Daily Charity (صدقة اليوم) Toggle ───────────────────
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (charityDone) Color(0x1EF5C86B) else Color.White.copy(alpha = 0.045f))
                            .border(
                                1.dp,
                                if (charityDone) Color(0x66F5C86B) else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                charityDone = repo.toggleCharityToday()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isArabic) "صدقة اليوم" else "Daily Charity (Sadaqah)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFFDF6E3)
                            )
                            Text(
                                text = if (isArabic) "ولو بشقّ تمرة أو كلمة طيبة" else "Even a small act of kindness",
                                style = MaterialTheme.typography.labelSmall,
                                color = MiadStudioMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (charityDone) gold.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.07f))
                                .border(
                                    1.dp,
                                    if (charityDone) gold else Color.White.copy(alpha = 0.16f),
                                    RoundedCornerShape(100.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (charityDone) {
                                    if (isArabic) "تمت ✓" else "Done ✓"
                                } else {
                                    if (isArabic) "تسجيل" else "Log"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (charityDone) gold else Color(0xFFCBD5E1)
                            )
                        }
                    }

                    // ─── Share Ramadan Progress Card Button ──────────────────
                    MiadStudioPrimaryButton(
                        label = if (isArabic) "مشاركة بطاقة تقدم رمضان" else "Share Ramadan Progress Card",
                        icon = Icons.Rounded.Share,
                        accent = gold,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val body = if (isArabic) dailyDua.first else dailyDua.second
                            val progressRef = if (isArabic) {
                                "الصيام: ${fmt(fastedCount)}/${fmt(30)} يوم  ·  الختمة: ${fmt(doneJuz.size)}/${fmt(30)} جزء"
                            } else {
                                "Fasted: ${fmt(fastedCount)}/${fmt(30)} days  ·  Khatma: ${fmt(doneJuz.size)}/${fmt(30)} Juz"
                            }
                            val foot = if (isArabic) {
                                val tarNote = if (taraweehRakaat > 0) " · التراويح: ${fmt(taraweehRakaat)} ركعة" else ""
                                "رمضان ١٤٤٨ هـ · اليوم ${fmt(ramadanDay)}$tarNote 🌙"
                            } else {
                                val tarNote = if (taraweehRakaat > 0) " · Taraweeh: ${fmt(taraweehRakaat)} raka'at" else ""
                                "Ramadan 1448 AH · Day ${fmt(ramadanDay)}$tarNote 🌙"
                            }
                            PosterCardExporter.openEditorialPreview(
                                fileName = "miad_ramadan_card.png",
                                chooserTitle = if (isArabic) "مشاركة بطاقة رمضان" else "Share Ramadan Card",
                                eyebrow = if (isArabic) "رمضان ١٤٤٨ هـ · اليوم ${fmt(ramadanDay)}" else "RAMADAN 1448 AH · DAY ${fmt(ramadanDay)}",
                                bodyText = body,
                                reference = progressRef,
                                footnote = foot,
                                footerBrand = if (isArabic) "ميعاد · رفيق رمضان" else "Miad · Ramadan Sanctuary",
                                isArabic = isArabic
                            )
                        }
                    )
                }

                1 -> {
                    // ─── Dynamic 30-Day Khatma Planner Card ──────────────────
                    val pageFraction = (khatmaPlan.currentPage.toFloat() / 604f).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x22F5C86B), Color(0x0CF5C86B))
                                )
                            )
                            .border(1.dp, gold.copy(alpha = 0.40f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "خطة الختمة الذكية 📖" else "Dynamic 30-Day Khatma Plan 📖",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFDF6E3)
                            )
                            Text(
                                text = if (isArabic) "ص ${fmt(khatmaPlan.currentPage)} / ${fmt(604)}" else "p.${fmt(khatmaPlan.currentPage)} / ${fmt(604)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = gold
                            )
                        }

                        // Progress bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pageFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (khatmaPlan.remainingPages == 0) emerald else gold)
                            )
                        }

                        if (khatmaPlan.remainingPages == 0) {
                            Text(
                                text = if (isArabic) {
                                    "ما شاء الله! أتممت المصحف كاملاً · تقبّل الله ختمتك ✨"
                                } else {
                                    "Masha'Allah! You reached the end of the Mushaf ✨"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = emerald
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KhatmaStatTile(
                                    label = if (isArabic) "المتبقي" else "Remaining",
                                    value = fmt(khatmaPlan.remainingPages),
                                    unit = if (isArabic) "صفحة" else "pages",
                                    valueColor = Color(0xFFFDF6E3),
                                    modifier = Modifier.weight(1f)
                                )
                                KhatmaStatTile(
                                    label = if (isArabic) "يومياً" else "Per Day",
                                    value = fmt(khatmaPlan.pagesPerDay),
                                    unit = if (isArabic) "صفحة/يوم" else "p/day",
                                    valueColor = gold,
                                    modifier = Modifier.weight(1f)
                                )
                                KhatmaStatTile(
                                    label = if (isArabic) "بعد كل صلاة" else "Per Prayer",
                                    value = fmtPagesPerPrayer(khatmaPlan.pagesPerPrayer),
                                    unit = if (isArabic) "صفحة/صلاة" else "p/prayer",
                                    valueColor = emerald,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = if (isArabic) {
                                    "متبقي ${fmt(khatmaPlan.remainingDays)} يوماً على نهاية رمضان · محسوب تلقائياً من علامة المصحف"
                                } else {
                                    "${fmt(khatmaPlan.remainingDays)} days remaining · Auto-synced with your Mushaf bookmark"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MiadStudioMuted
                            )
                        }
                    }

                    // ─── 30-Juz Ramadan Khatma Checklist ─────────────────────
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
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isArabic) "ختمة رمضان (٣٠ جزءاً)" else "Ramadan Khatma (30 Juz)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFDF6E3)
                            )
                            Text(
                                text = "${fmt(doneJuz.size)} / ${fmt(30)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = gold
                            )
                        }
                        (1..30).toList().chunked(6).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { juz ->
                                    val done = doneJuz.contains(juz)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (done) emerald.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                                            .border(
                                                1.dp,
                                                if (done) emerald else Color.White.copy(alpha = 0.10f),
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                repo.toggleJuzCompleted(juz)
                                                doneJuz = repo.readCompletedJuz()
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = fmt(juz),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (done) emerald else Color(0xFFE2E8F0)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    // ─── Interactive 30-Day Fasting Grid ─────────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "سجل الصيام (٣٠ يوماً)" else "30-Day Fasting Tracker",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFDF6E3)
                            )
                            Text(
                                text = "${fmt(fastedCount)} / ${fmt(30)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = emerald
                            )
                        }

                        // Summary Counts Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FastingSummaryChip(
                                label = if (isArabic) "صائم ✓ ${fmt(fastedCount)}" else "Fasted ${fmt(fastedCount)}",
                                color = emerald,
                                modifier = Modifier.weight(1f)
                            )
                            FastingSummaryChip(
                                label = if (isArabic) "عذر ${fmt(excusedCount)}" else "Excused ${fmt(excusedCount)}",
                                color = gold,
                                modifier = Modifier.weight(1f)
                            )
                            FastingSummaryChip(
                                label = if (isArabic) "قضاء ${fmt(qadaCount)}" else "Qada ${fmt(qadaCount)}",
                                color = sky,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        (1..30).toList().chunked(6).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { day ->
                                    val status = fastStatuses[day] ?: RamadanFastStatus.NONE
                                    val tileColor = when (status) {
                                        RamadanFastStatus.FASTED -> emerald
                                        RamadanFastStatus.EXCUSED -> gold
                                        RamadanFastStatus.QADA -> sky
                                        RamadanFastStatus.NONE -> Color(0xFFE2E8F0)
                                    }
                                    val tileBg = when (status) {
                                        RamadanFastStatus.FASTED -> emerald.copy(alpha = 0.22f)
                                        RamadanFastStatus.EXCUSED -> gold.copy(alpha = 0.20f)
                                        RamadanFastStatus.QADA -> sky.copy(alpha = 0.20f)
                                        RamadanFastStatus.NONE -> Color.White.copy(alpha = 0.05f)
                                    }
                                    val tileBorder = when (status) {
                                        RamadanFastStatus.NONE -> if (day == ramadanDay) gold.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f)
                                        else -> tileColor.copy(alpha = 0.85f)
                                    }
                                    val miniLabel = when (status) {
                                        RamadanFastStatus.FASTED -> "✓"
                                        RamadanFastStatus.EXCUSED -> if (isArabic) "عذر" else "Exc"
                                        RamadanFastStatus.QADA -> if (isArabic) "قضاء" else "Qda"
                                        RamadanFastStatus.NONE -> "·"
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(tileBg)
                                            .border(1.dp, tileBorder, RoundedCornerShape(10.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val nextStatus = repo.cycleDayFastStatus(day)
                                                fastStatuses = fastStatuses.toMutableMap().apply {
                                                    put(day, nextStatus)
                                                }
                                            }
                                            .padding(vertical = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = fmt(day),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = tileColor
                                        )
                                        Text(
                                            text = miniLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = tileColor.copy(alpha = 0.90f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (isArabic) {
                                "اضغط على أي يوم للتبديل: صائم ✓ ← عذر ← قضاء ← غير مسجل"
                            } else {
                                "Tap any day to cycle: Fasted ✓ → Excused → Qada → Unlogged"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MiadStudioMuted
                        )
                    }

                    // ─── Last 10 Nights Tracker (Highlighting Odd Nights 21, 23, 25, 27, 29) ───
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
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isArabic) "العشر الأواخر وليلة القدر ✨" else "Last 10 Nights ✨",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFDF6E3)
                            )
                            Text(
                                text = "${fmt(doneLast10.size)} / ${fmt(10)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = gold
                            )
                        }
                        (21..30).toList().chunked(5).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { night ->
                                    val done = doneLast10.contains(night)
                                    val isOdd = night % 2 == 1
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    done -> Color(0x33F5C86B)
                                                    isOdd -> Color(0x16F5C86B)
                                                    else -> Color.White.copy(alpha = 0.05f)
                                                }
                                            )
                                            .border(
                                                1.dp,
                                                when {
                                                    done -> gold
                                                    isOdd -> Color(0x55F5C86B)
                                                    else -> Color.White.copy(alpha = 0.10f)
                                                },
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                repo.toggleLast10Night(night)
                                                doneLast10 = repo.readCompletedLast10Nights()
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isOdd) "★${fmt(night)}" else fmt(night),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (done || isOdd) gold else Color(0xFFE2E8F0)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KhatmaStatTile(
    label: String,
    value: String,
    unit: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.055f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MiadStudioMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = Color(0xFFCBD5E1),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FastingSummaryChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(vertical = 5.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
