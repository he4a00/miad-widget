package app.miad.countdown.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.MushafPage
import app.miad.countdown.data.MushafPageItem
import app.miad.countdown.data.NumeralStyle
import app.miad.countdown.data.QuranAyah
import app.miad.countdown.data.QuranBookmark
import app.miad.countdown.data.QuranReaderMode
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.QuranWirdConfig
import app.miad.countdown.widget.PosterCardExporter
import kotlinx.coroutines.launch

private val AmiriQuranFont = FontFamily(
    Font(R.font.amiri_quran_regular, FontWeight.Normal)
)

private val JUZ_NAMES_AR = listOf(
    "", "الجزء الأول", "الجزء الثاني", "الجزء الثالث", "الجزء الرابع", "الجزء الخامس",
    "الجزء السادس", "الجزء السابع", "الجزء الثامن", "الجزء التاسع", "الجزء العاشر",
    "الجزء الحادي عشر", "الجزء الثاني عشر", "الجزء الثالث عشر", "الجزء الرابع عشر", "الجزء الخامس عشر",
    "الجزء السادس عشر", "الجزء السابع عشر", "الجزء الثامن عشر", "الجزء التاسع عشر", "الجزء العشرون",
    "الجزء الحادي والعشرون", "الجزء الثاني والعشرون", "الجزء الثالث والعشرون", "الجزء الرابع والعشرون", "الجزء الخامس والعشرون",
    "الجزء السادس والعشرون", "الجزء السابع والعشرون", "الجزء الثامن والعشرون", "الجزء التاسع والعشرون", "الجزء الثلاثون"
)

private fun toArabicIndicDigits(value: Int): String {
    val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return value.toString().map { ch ->
        if (ch in '0'..'9') arabicDigits[ch - '0'] else ch
    }.joinToString("")
}

@Composable
fun MushafReaderScreen(
    config: MiadConfig,
    initialPage: Int,
    bookmark: QuranBookmark,
    wirdConfig: QuranWirdConfig,
    repo: QuranRepository,
    onBookmarkSaved: (QuranBookmark) -> Unit,
    onConfigChange: (QuranWirdConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isArabic = config.isArabic
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }

    val startIdx = (initialPage - 1).coerceIn(0, QuranRepository.TOTAL_PAGES - 1)
    val pagerState = rememberPagerState(
        initialPage = startIdx,
        pageCount = { QuranRepository.TOTAL_PAGES }
    )

    var showControls by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<MushafPageItem?>(null) }

    LaunchedEffect(initialPage) {
        val target = (initialPage - 1).coerceIn(0, QuranRepository.TOTAL_PAGES - 1)
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

    BackHandler {
        if (showControls) showControls = false else onBack()
    }

    // Authentic calm Mushaf surface colors
    val bgColor = when (wirdConfig.readerMode) {
        QuranReaderMode.OLED -> Color(0xFF0A0A0A)
        QuranReaderMode.SEPIA -> Color(0xFFF5ECD7)
        QuranReaderMode.THEME -> Color(0xFF141518)
    }
    val inkColor = when (wirdConfig.readerMode) {
        QuranReaderMode.OLED -> Color(0xFFF0EDE6)
        QuranReaderMode.SEPIA -> Color(0xFF281E14)
        QuranReaderMode.THEME -> Color(0xFFECE9E2)
    }
    val mutedColor = inkColor.copy(alpha = 0.56f)
    val ornamentColor = when (wirdConfig.readerMode) {
        QuranReaderMode.SEPIA -> Color(0xFF8C5828)
        else -> Color(0xFFD8BA7E)
    }
    val accent = when (wirdConfig.readerMode) {
        QuranReaderMode.SEPIA -> Color(0xFF9A5B2F)
        else -> Color(config.customAccentArgb ?: palette.defaultAccent)
    }

    val currentPageNumber = pagerState.currentPage + 1
    val currentPageData = remember(currentPageNumber) { repo.getMushafPage(currentPageNumber) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Main 604-Page Horizontal Mushaf Pager (smooth RTL swiping!)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { pageIdx ->
            val pageNum = pageIdx + 1
            val pageData = remember(pageNum) { repo.getMushafPage(pageNum) }
            if (pageData != null) {
                MushafSinglePage(
                    pageData = pageData,
                    bookmark = bookmark,
                    fontSizeSp = wirdConfig.fontSizeSp,
                    inkColor = inkColor,
                    mutedColor = mutedColor,
                    ornamentColor = ornamentColor,
                    accent = accent,
                    isArabic = isArabic,
                    numeralStyle = config.numeralStyle,
                    onTapChrome = { showControls = !showControls },
                    onTapAyah = { item ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedItem = item
                    }
                )
            }
        }

        // 2. Subtle Bottom Mushaf Footer Pill (matches Image 2!)
        if (!showControls && currentPageData != null) {
            val pageStr = if (isArabic) toArabicIndicDigits(currentPageNumber) else currentPageNumber.toString()
            val juzStr = if (isArabic) toArabicIndicDigits(currentPageData.juz) else currentPageData.juz.toString()
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(enabled = currentPageNumber > 1) {
                            scope.launch { pagerState.animateScrollToPage((currentPageNumber - 2).coerceAtLeast(0)) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Previous Page",
                        tint = mutedColor.copy(alpha = if (currentPageNumber > 1) 0.7f else 0.2f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(inkColor.copy(alpha = 0.06f))
                        .border(0.75.dp, inkColor.copy(alpha = 0.16f), RoundedCornerShape(100.dp))
                        .clickable { showControls = true }
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = pageStr,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = inkColor.copy(alpha = 0.88f)
                    )
                    Text(
                        text = "|",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor.copy(alpha = 0.45f)
                    )
                    Text(
                        text = if (isArabic) "الجزء $juzStr" else "Juz $juzStr",
                        style = MaterialTheme.typography.labelMedium,
                        color = mutedColor
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(enabled = currentPageNumber < QuranRepository.TOTAL_PAGES) {
                            scope.launch { pagerState.animateScrollToPage((currentPageNumber).coerceAtMost(QuranRepository.TOTAL_PAGES - 1)) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ChevronLeft,
                        contentDescription = "Next Page",
                        tint = mutedColor.copy(alpha = if (currentPageNumber < QuranRepository.TOTAL_PAGES) 0.7f else 0.2f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 3. Expandable Minimal Reader Controls Overlay (tap top or footer pill)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgColor.copy(alpha = 0.96f))
                    .border(width = 0.75.dp, color = inkColor.copy(alpha = 0.12f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(inkColor.copy(alpha = 0.08f))
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = inkColor, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = currentPageData?.let {
                            if (isArabic) "${it.primarySurahNameAr} · ص ${toArabicIndicDigits(currentPageNumber)}"
                            else "${it.primarySurahNameEn} · p.$currentPageNumber"
                        } ?: "",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = inkColor
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(inkColor.copy(alpha = 0.08f))
                            .clickable { showControls = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = inkColor, modifier = Modifier.size(18.dp))
                    }
                }

                // Font Size A- / A+
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isArabic) "حجم الخط" else "Font Size", style = MaterialTheme.typography.labelLarge, color = inkColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(inkColor.copy(alpha = 0.1f))
                                .clickable { onConfigChange(wirdConfig.copy(fontSizeSp = (wirdConfig.fontSizeSp - 1.5f).coerceAtLeast(17f))) }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("A−", color = inkColor, style = MaterialTheme.typography.labelLarge) }
                        Text(
                            CountdownCalculator.applyNumeralStyle("${wirdConfig.fontSizeSp.toInt()}", config.numeralStyle),
                            color = ornamentColor,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(inkColor.copy(alpha = 0.1f))
                                .clickable { onConfigChange(wirdConfig.copy(fontSizeSp = (wirdConfig.fontSizeSp + 1.5f).coerceAtMost(32f))) }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("A+", color = inkColor, style = MaterialTheme.typography.labelLarge) }
                    }
                }

                // Reader Modes: Theme / Sepia / OLED
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuranReaderMode.entries.forEach { mode ->
                        val sel = wirdConfig.readerMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (sel) ornamentColor.copy(alpha = 0.22f) else inkColor.copy(alpha = 0.06f))
                                .border(1.dp, if (sel) ornamentColor else Color.Transparent, RoundedCornerShape(100.dp))
                                .clickable { onConfigChange(wirdConfig.copy(readerMode = mode)) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) mode.labelAr else mode.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sel) ornamentColor else inkColor
                            )
                        }
                    }
                }

                // Quick Page Jump Slider (1..604)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val pLabel = if (isArabic) toArabicIndicDigits(currentPageNumber) else currentPageNumber.toString()
                    val tLabel = if (isArabic) toArabicIndicDigits(604) else "604"
                    Text(
                        text = if (isArabic) "انتقال سريع للصفحة: $pLabel / $tLabel" else "Jump to Page: $pLabel / $tLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor
                    )
                    Slider(
                        value = currentPageNumber.toFloat(),
                        onValueChange = { v ->
                            scope.launch { pagerState.scrollToPage((v.toInt() - 1).coerceIn(0, QuranRepository.TOTAL_PAGES - 1)) }
                        },
                        valueRange = 1f..604f,
                        colors = SliderDefaults.colors(thumbColor = ornamentColor, activeTrackColor = ornamentColor)
                    )
                }

                // Quick Save Current Page Bookmark Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(100.dp))
                        .background(ornamentColor.copy(alpha = 0.18f))
                        .border(1.dp, ornamentColor.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                        .clickable {
                            val firstItem = currentPageData?.items?.firstOrNull()
                            if (firstItem != null) {
                                repo.saveBookmark(firstItem.surah, firstItem.ayah)
                                onBookmarkSaved(repo.readBookmark())
                                Toast.makeText(
                                    context,
                                    if (isArabic) "تم حفظ علامة الصفحة ✓" else "Page bookmarked ✓",
                                    Toast.LENGTH_SHORT
                                ).show()
                                showControls = false
                            }
                        }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = ornamentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isArabic) "حفظ علامة التوقف على هذه الصفحة" else "Bookmark This Page",
                        style = MaterialTheme.typography.labelLarge,
                        color = inkColor
                    )
                }
            }
        }
    }

    // Tap-an-Ayah Action Sheet (Tafsir Al-Muyassar, Bookmark, Copy, Share Poster Card)
    val tapped = selectedItem
    if (tapped != null) {
        val tafsirText = remember(tapped.surah.number, tapped.ayah.numberInSurah) {
            repo.getTafsir(tapped.surah.number, tapped.ayah.numberInSurah)
        }
        val numStr = CountdownCalculator.applyNumeralStyle(tapped.ayah.numberInSurah.toString(), config.numeralStyle)
        Dialog(
            onDismissRequest = { selectedItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF101420))
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(24.dp))
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "${tapped.surah.nameAr} · آية $numStr" else "${tapped.surah.nameEn} · Ayah $numStr",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color(0xAAFFFFFF),
                        modifier = Modifier.clickable { selectedItem = null }
                    )
                }

                Text(
                    text = tapped.cleanText,
                    style = TextStyle(
                        fontFamily = AmiriQuranFont,
                        fontSize = 22.sp,
                        lineHeight = 38.sp,
                        color = Color(0xFFF7EFE0),
                        textDirection = TextDirection.Rtl
                    ),
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )

                if (tafsirText.isNotBlank()) {
                    HorizontalDivider(color = Color(0x18FFFFFF))
                    Text(
                        text = if (isArabic) "التفسير الميسّر" else "Tafsir Al-Muyassar",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                    Text(
                        text = tafsirText,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                        color = Color(0xFFD1D5DB)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MushafActionChip(
                        icon = Icons.Rounded.Bookmark,
                        label = if (isArabic) "حفظ التوقف" else "Bookmark",
                        modifier = Modifier.weight(1f),
                        accent = accent
                    ) {
                        repo.saveBookmark(tapped.surah, tapped.ayah)
                        onBookmarkSaved(repo.readBookmark())
                        Toast.makeText(
                            context,
                            if (isArabic) "تم حفظ علامة التوقف ✓" else "Bookmark saved ✓",
                            Toast.LENGTH_SHORT
                        ).show()
                        selectedItem = null
                    }
                    MushafActionChip(
                        icon = Icons.Rounded.ContentCopy,
                        label = if (isArabic) "نسخ" else "Copy",
                        modifier = Modifier.weight(0.8f),
                        accent = accent
                    ) {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("Ayah", "${tapped.cleanText} (${tapped.surah.nameAr}: ${tapped.ayah.numberInSurah})"))
                        Toast.makeText(context, if (isArabic) "تم نسخ الآية ✓" else "Copied ✓", Toast.LENGTH_SHORT).show()
                        selectedItem = null
                    }
                    MushafActionChip(
                        icon = Icons.Rounded.Share,
                        label = if (isArabic) "بطاقة" else "Card",
                        modifier = Modifier.weight(0.8f),
                        accent = accent
                    ) {
                        PosterCardExporter.shareAyahPosterCard(
                            context,
                            config,
                            QuranAyah(
                                id = "q_${tapped.surah.number}_${tapped.ayah.numberInSurah}",
                                textAr = tapped.cleanText,
                                surahAr = tapped.surah.nameAr,
                                surahEn = tapped.surah.nameEn,
                                ayahNumber = tapped.ayah.numberInSurah,
                                tafsirAr = tafsirText,
                                tafsirEn = tafsirText
                            )
                        )
                        selectedItem = null
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun MushafSinglePage(
    pageData: MushafPage,
    bookmark: QuranBookmark,
    fontSizeSp: Float,
    inkColor: Color,
    mutedColor: Color,
    ornamentColor: Color,
    accent: Color,
    isArabic: Boolean,
    numeralStyle: NumeralStyle,
    onTapChrome: () -> Unit,
    onTapAyah: (MushafPageItem) -> Unit
) {
    // Group consecutive ayahs by Surah so each new Surah renders its own delicate header + Bismillah
    val blocks = remember(pageData.pageNumber) {
        val result = mutableListOf<List<MushafPageItem>>()
        var current = mutableListOf<MushafPageItem>()
        for (item in pageData.items) {
            if (current.isNotEmpty() && current.last().surah.number != item.surah.number) {
                result.add(current)
                current = mutableListOf()
            }
            current.add(item)
        }
        if (current.isNotEmpty()) result.add(current)
        result
    }

    val juzLabel = JUZ_NAMES_AR.getOrNull(pageData.juz).orEmpty().ifBlank { "الجزء ${toArabicIndicDigits(pageData.juz)}" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = 46.dp)
    ) {
        // Minimal Mushaf Top Strip: Juz on Right, Surah Name on Left (tap to open Controls!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onTapChrome() }
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = juzLabel,
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor
            )
            Text(
                text = pageData.primarySurahNameAr,
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor
            )
        }

        // Flowing continuous Mushaf text
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            blocks.forEach { surahItems ->
                val first = surahItems.first()
                if (first.showSurahHeader) {
                    // Delicate ornamental Surah Header Frame
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ornamentColor.copy(alpha = 0.08f))
                            .border(0.8.dp, ornamentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = first.surah.nameAr,
                            style = TextStyle(
                                fontFamily = AmiriQuranFont,
                                fontSize = (fontSizeSp * 0.96f).sp,
                                color = ornamentColor,
                                textDirection = TextDirection.Rtl
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                    if (first.surah.number != 1 && first.surah.number != 9) {
                        Text(
                            text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                            style = TextStyle(
                                fontFamily = AmiriQuranFont,
                                fontSize = (fontSizeSp * 1.02f).sp,
                                color = inkColor,
                                textDirection = TextDirection.Rtl
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp)
                        )
                    }
                }

                // Build continuous justified paragraph with individually tappable ayahs
                val itemByKey = remember(surahItems) {
                    surahItems.associateBy { "${it.surah.number}:${it.ayah.numberInSurah}" }
                }
                val annotated = remember(surahItems, bookmark, inkColor, ornamentColor, accent, fontSizeSp) {
                    buildAnnotatedString {
                        surahItems.forEachIndexed { idx, item ->
                            val key = "${item.surah.number}:${item.ayah.numberInSurah}"
                            val isBm = bookmark.surahNumber == item.surah.number && bookmark.ayahNumber == item.ayah.numberInSurah
                            val start = length
                            pushStringAnnotation(tag = "ayah", annotation = key)
                            append(item.cleanText)
                            append("\u00A0")
                            val markerStart = length
                            val markerDigits = toArabicIndicDigits(item.ayah.numberInSurah)
                            append("\u06DD$markerDigits")
                            val markerEnd = length
                            pop()
                            if (isBm) {
                                addStyle(
                                    SpanStyle(background = accent.copy(alpha = 0.22f)),
                                    start = start,
                                    end = markerEnd
                                )
                            }
                            addStyle(
                                SpanStyle(
                                    color = if (isBm) accent else ornamentColor,
                                    fontSize = (fontSizeSp * 0.80f).sp
                                ),
                                start = markerStart,
                                end = markerEnd
                            )
                            if (idx != surahItems.lastIndex) {
                                append("  ")
                            }
                        }
                    }
                }

                ClickableText(
                    text = annotated,
                    style = TextStyle(
                        fontFamily = AmiriQuranFont,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.92f).sp,
                        color = inkColor,
                        textAlign = TextAlign.Justify,
                        textDirection = TextDirection.Rtl
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { offset ->
                        val match = annotated.getStringAnnotations(tag = "ayah", start = offset, end = offset)
                            .firstOrNull()?.item
                        val found = match?.let { itemByKey[it] }
                        if (found != null) {
                            onTapAyah(found)
                        } else {
                            onTapChrome()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MushafActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(accent.copy(alpha = 0.2f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}
