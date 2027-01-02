package app.miad.countdown.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import app.miad.countdown.data.MutashabihatMatch
import app.miad.countdown.data.MutashabihatSibling
import app.miad.countdown.data.QuranStudyCompanionRepository
import app.miad.countdown.data.SurahEssence
import app.miad.countdown.data.TafsirEdition
import app.miad.countdown.data.TafsirEditionRepository
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.AyahRepeatMode
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.MushafDownloadState
import app.miad.countdown.data.MushafFontManager
import app.miad.countdown.data.MushafLayoutLine
import app.miad.countdown.data.NumeralStyle
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.QuranAudioEngine
import app.miad.countdown.data.QuranAudioState
import app.miad.countdown.data.QuranAyah
import app.miad.countdown.data.QuranBookmark
import app.miad.countdown.data.QuranGlossaryRepository
import app.miad.countdown.data.QuranReaderMode
import app.miad.countdown.data.QuranReciter
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.QuranSavedBookmark
import app.miad.countdown.data.QuranWirdConfig
import app.miad.countdown.data.QuranWordMeaning
import app.miad.countdown.data.SleepTimerMode
import app.miad.countdown.widget.MiadQuranWirdWidgetProvider
import app.miad.countdown.widget.PosterCardExporter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

private enum class MushafAutoScrollPace(
    val labelAr: String,
    val labelEn: String,
    val secondsPerPage: Int
) {
    SLOW("بطيء", "Slow", 45),
    MEDIUM("متوسط", "Medium", 30),
    FAST("سريع", "Fast", 18)
}

private val JUZ_NAMES_AR = listOf(
    "", "الجزء الأول", "الجزء الثاني", "الجزء الثالث", "الجزء الرابع", "الجزء الخامس",
    "الجزء السادس", "الجزء السابع", "الجزء الثامن", "الجزء التاسع", "الجزء العاشر",
    "الجزء الحادي عشر", "الجزء الثاني عشر", "الجزء الثالث عشر", "الجزء الرابع عشر", "الجزء الخامس عشر",
    "الجزء السادس عشر", "الجزء السابع عشر", "الجزء الثامن عشر", "الجزء التاسع عشر", "الجزء العشرون",
    "الجزء الحادي والعشرون", "الجزء الثاني والعشرون", "الجزء الثالث والعشرون", "الجزء الرابع والعشرون", "الجزء الخامس والعشرون",
    "الجزء السادس والعشرون", "الجزء السابع والعشرون", "الجزء الثامن والعشرون", "الجزء التاسع والعشرون", "الجزء الثلاثون"
)

private val JUZ_START_PAGES = intArrayOf(
    0, 1, 22, 42, 62, 82, 102, 121, 142, 162, 182,
    201, 222, 242, 262, 282, 302, 322, 342, 362, 382,
    402, 422, 442, 462, 482, 502, 522, 542, 562, 582
)

private fun toArabicIndicDigits(value: Int): String {
    val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return value.toString().map { ch ->
        if (ch in '0'..'9') arabicDigits[ch - '0'] else ch
    }.joinToString("")
}

private data class MushafPalette(
    val bg: Color,
    val ink: Color,
    val muted: Color,
    val gold: Color,
    val headerFill: Color,
    val headerText: Color,
    val highlight: Color,
    val chromeBg: Color,
    val chromeBorder: Color,
    val chromeText: Color,
    val isDark: Boolean
)

private fun resolveMushafPalette(mode: QuranReaderMode): MushafPalette = when (mode) {
    QuranReaderMode.CREAM -> MushafPalette(
        bg = Color(0xFFFAF5EA),
        ink = Color(0xFF1C1814),
        muted = Color(0xFF7D705C),
        gold = Color(0xFFA6813E),
        headerFill = Color(0xFFF2E8D4),
        headerText = Color(0xFF423117),
        highlight = Color(0x38C9963A),
        chromeBg = Color(0xF5F5EDE0),
        chromeBorder = Color(0x268C6B32),
        chromeText = Color(0xFF211B14),
        isDark = false
    )
    QuranReaderMode.SEPIA -> MushafPalette(
        bg = Color(0xFFF0E3C8),
        ink = Color(0xFF241C12),
        muted = Color(0xFF6E5C44),
        gold = Color(0xFF8C662C),
        headerFill = Color(0xFFE5D4B2),
        headerText = Color(0xFF3A2912),
        highlight = Color(0x40AD7928),
        chromeBg = Color(0xF5E8D8B8),
        chromeBorder = Color(0x307A5724),
        chromeText = Color(0xFF261D12),
        isDark = false
    )
    QuranReaderMode.DARK -> MushafPalette(
        bg = Color(0xFF141416),
        ink = Color(0xFFEAE5DC),
        muted = Color(0xFF8E887C),
        gold = Color(0xFFC4A055),
        headerFill = Color(0xFF1F1D18),
        headerText = Color(0xFFD8BA76),
        highlight = Color(0x38D4AF63),
        chromeBg = Color(0xF51B1B1F),
        chromeBorder = Color(0x28FFFFFF),
        chromeText = Color(0xFFF2EEE6),
        isDark = true
    )
    QuranReaderMode.OLED -> MushafPalette(
        bg = Color(0xFF000000),
        ink = Color(0xFFECE8E0),
        muted = Color(0xFF7E7A72),
        gold = Color(0xFFC9A65B),
        headerFill = Color(0xFF12100C),
        headerText = Color(0xFFDFC078),
        highlight = Color(0x3CD9B262),
        chromeBg = Color(0xF50F0F12),
        chromeBorder = Color(0x28FFFFFF),
        chromeText = Color(0xFFF5F2EA),
        isDark = true
    )
}

private val AmiriFontFamily = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_bold, FontWeight.Bold)
)

private data class AyahHitBox(
    val surahNumber: Int,
    val ayahNumber: Int,
    val rect: RectF
)

private data class SurahHeaderHitBox(
    val surahNumber: Int,
    val rect: RectF
)

@Composable
fun MushafReaderScreen(
    config: MiadConfig,
    initialPage: Int,
    bookmark: QuranBookmark,
    wirdConfig: QuranWirdConfig,
    repo: QuranRepository,
    initialIsWirdSession: Boolean = false,
    onBookmarkSaved: (QuranBookmark) -> Unit,
    onConfigChange: (QuranWirdConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isArabic = config.isArabic
    val fontManager = remember { MushafFontManager.getInstance(context) }
    val downloadState by fontManager.downloadState.collectAsState()
    LaunchedEffect(Unit) { QuranAudioEngine.init(context) }
    val audioState by QuranAudioEngine.state.collectAsState()

    val bsmlTypeface = remember { ResourcesCompat.getFont(context, R.font.qcf_bsml) }
    val surahNameTypeface = remember { ResourcesCompat.getFont(context, R.font.qcf_sura_names) }

    // Keep Screen On while reading (user-requested Ayah feature)
    DisposableEffect(view, wirdConfig.keepScreenOn) {
        view.keepScreenOn = wirdConfig.keepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    val startPageIdx = (initialPage.coerceIn(1, QuranRepository.TOTAL_PAGES)) - 1
    val pagerState = rememberPagerState(
        initialPage = startPageIdx,
        pageCount = { QuranRepository.TOTAL_PAGES }
    )
    val currentPage = pagerState.currentPage + 1

    var isWirdMode by remember(initialIsWirdSession) { mutableStateOf(initialIsWirdSession) }
    var showControls by remember { mutableStateOf(false) }
    var selectedAyah by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var tafsirAyah by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var essenceSurahNumber by remember { mutableStateOf<Int?>(null) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showJumpIndex by remember { mutableStateOf(false) }
    var showReciterDialog by remember { mutableStateOf(false) }
    var showHifzLoopDialog by remember { mutableStateOf(false) }
    var showReaderStudio by remember { mutableStateOf(false) }
    var hifzHideMode by remember { mutableStateOf(false) }
    var revealedAyahs by remember { mutableStateOf(emptySet<Pair<Int, Int>>()) }
    var savedBookmarks by remember { mutableStateOf(repo.readSavedBookmarks()) }
    var wirdRibbonPage by remember { mutableIntStateOf(repo.readWirdRibbonPage()) }
    var sliderPage by remember(currentPage) { mutableFloatStateOf(currentPage.toFloat()) }

    // Page 604 Khatma celebration state (Wird Mode)
    var khatmaBannerDismissed by remember { mutableStateOf(false) }
    var showKhatmaCelebrateDialog by remember { mutableStateOf(false) }

    // Mushaf Auto-Scroll state (pauses automatically on tap or drag)
    var autoScrollEnabled by remember { mutableStateOf(false) }
    var autoScrollPaused by remember { mutableStateOf(false) }
    var autoScrollPace by remember { mutableStateOf(MushafAutoScrollPace.MEDIUM) }
    var autoScrollProgress by remember { mutableFloatStateOf(0f) }

    val pal = remember(wirdConfig.readerMode) { resolveMushafPalette(wirdConfig.readerMode) }

    val isUserDragging by pagerState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isUserDragging) {
        if (isUserDragging && autoScrollEnabled && !autoScrollPaused) {
            autoScrollPaused = true
        }
    }

    LaunchedEffect(currentPage, autoScrollPace) {
        autoScrollProgress = 0f
        if (currentPage < QuranRepository.TOTAL_PAGES) {
            khatmaBannerDismissed = false
        }
    }

    // Live Auto-Scroll page turner
    LaunchedEffect(
        autoScrollEnabled,
        autoScrollPaused,
        autoScrollPace,
        currentPage,
        audioState.isActive,
        showControls,
        showReaderStudio,
        tafsirAyah,
        essenceSurahNumber,
        selectedAyah,
        showBookmarksSheet,
        showJumpIndex,
        showReciterDialog,
        showHifzLoopDialog,
        showKhatmaCelebrateDialog
    ) {
        val blockedByOverlay = showControls || showReaderStudio || tafsirAyah != null ||
            essenceSurahNumber != null || selectedAyah != null || showBookmarksSheet ||
            showJumpIndex || showReciterDialog || showHifzLoopDialog || showKhatmaCelebrateDialog ||
            audioState.isActive
        if (!autoScrollEnabled || autoScrollPaused || blockedByOverlay) {
            return@LaunchedEffect
        }
        if (currentPage >= QuranRepository.TOTAL_PAGES) {
            autoScrollEnabled = false
            autoScrollPaused = false
            autoScrollProgress = 0f
            return@LaunchedEffect
        }
        val totalMs = autoScrollPace.secondsPerPage * 1000L
        val stepMs = 100L
        var elapsed = (autoScrollProgress * totalMs).toLong().coerceIn(0L, totalMs)
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            autoScrollProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        }
        autoScrollProgress = 0f
        if (currentPage < QuranRepository.TOTAL_PAGES) {
            pagerState.animateScrollToPage(currentPage.coerceAtMost(QuranRepository.TOTAL_PAGES - 1))
        } else {
            autoScrollEnabled = false
        }
    }

    // Auto-turn Mushaf page seamlessly as recitation advances across pages!
    LaunchedEffect(audioState.pageNumber, audioState.isActive) {
        if (audioState.isActive && audioState.pageNumber in 1..QuranRepository.TOTAL_PAGES && audioState.pageNumber != currentPage) {
            pagerState.animateScrollToPage(audioState.pageNumber - 1)
        }
    }

    // Auto-save progress cleanly separated between Daily Wird and Free Reading!
    LaunchedEffect(currentPage, isWirdMode) {
        selectedAyah = null
        revealedAyahs = emptySet()
        fontManager.prefetchAround(currentPage)
        delay(450L)
        if (isWirdMode) {
            val updated = repo.savePageProgress(currentPage)
            onBookmarkSaved(updated)
        } else {
            repo.saveFreeReadPage(currentPage)
        }
    }

    BackHandler {
        when {
            showKhatmaCelebrateDialog -> showKhatmaCelebrateDialog = false
            essenceSurahNumber != null -> essenceSurahNumber = null
            tafsirAyah != null -> tafsirAyah = null
            showReaderStudio -> showReaderStudio = false
            showHifzLoopDialog -> showHifzLoopDialog = false
            showReciterDialog -> showReciterDialog = false
            showBookmarksSheet -> showBookmarksSheet = false
            showJumpIndex -> showJumpIndex = false
            selectedAyah != null -> selectedAyah = null
            hifzHideMode -> {
                hifzHideMode = false
                revealedAyahs = emptySet()
            }
            showControls -> showControls = false
            else -> onBack()
        }
    }

    val currentPageData = remember(currentPage) { repo.getMushafPage(currentPage) }
    val isCurrentPageBookmarked = wirdRibbonPage == currentPage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
    ) {
        // True Arabic Book RTL Pager: dragging left-to-right turns to next page (just like a physical Mushaf & Ayah app!)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { pageIdx ->
                val pageNum = pageIdx + 1
                val pageData = remember(pageNum) { repo.getMushafPage(pageNum) }
                val layoutLines = remember(pageNum) { repo.getMushafLayoutPage(pageNum) }
                val pageHasBookmark = wirdRibbonPage == pageNum
                val recitingHere = if (audioState.isActive && audioState.pageNumber == pageNum) {
                    audioState.surahNumber to audioState.ayahNumber
                } else null

                MushafSinglePageView(
                    pageNumber = pageNum,
                    pageData = pageData,
                    layoutLines = layoutLines,
                    palette = pal,
                    fontManager = fontManager,
                    bsmlTypeface = bsmlTypeface,
                    surahNameTypeface = surahNameTypeface,
                    selectedAyah = if (pageNum == currentPage) selectedAyah else null,
                    recitingAyah = recitingHere,
                    hifzHideMode = hifzHideMode,
                    revealedAyahs = if (pageNum == currentPage) revealedAyahs else emptySet(),
                    hasBookmarkRibbon = pageHasBookmark,
                    isArabic = isArabic,
                    onTapSurahHeader = { sNum ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (autoScrollEnabled && !autoScrollPaused) {
                            autoScrollPaused = true
                        }
                        selectedAyah = null
                        showControls = false
                        essenceSurahNumber = sNum
                    },
                    onTapAyah = { sNum, aNum ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (autoScrollEnabled && !autoScrollPaused) {
                            autoScrollPaused = true
                        }
                        if (hifzHideMode) {
                            val key = sNum to aNum
                            revealedAyahs = if (key in revealedAyahs) revealedAyahs - key else revealedAyahs + key
                            showControls = false
                        } else {
                            selectedAyah = if (selectedAyah == (sNum to aNum)) null else (sNum to aNum)
                            showControls = false
                        }
                    },
                    onTapEmpty = {
                        if (autoScrollEnabled && !autoScrollPaused) {
                            autoScrollPaused = true
                        }
                        if (selectedAyah != null) {
                            selectedAyah = null
                        } else {
                            showControls = !showControls
                        }
                    },
                    onTapRibbon = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showBookmarksSheet = true
                    },
                    onPrevPage = {
                        if (pageNum > 1) {
                            scope.launch { pagerState.animateScrollToPage(pageIdx - 1) }
                        }
                    },
                    onNextPage = {
                        if (pageNum < QuranRepository.TOTAL_PAGES) {
                            scope.launch { pagerState.animateScrollToPage(pageIdx + 1) }
                        }
                    }
                )
            }
        }

        // Gentle Page 604 Khatma Celebration Banner in Wird Mode
        AnimatedVisibility(
            visible = currentPage == QuranRepository.TOTAL_PAGES && isWirdMode && !khatmaBannerDismissed && !showControls && !hifzHideMode,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp, start = 14.dp, end = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .shadow(10.dp, RoundedCornerShape(100.dp))
                    .clip(RoundedCornerShape(100.dp))
                    .background(pal.chromeBg)
                    .border(1.dp, pal.gold.copy(alpha = 0.65f), RoundedCornerShape(100.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showKhatmaCelebrateDialog = true
                    }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isArabic) "أتممت الختمة! 🎉" else "Khatma Complete! 🎉",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = pal.chromeText
                )
                Text(
                    text = if (isArabic) "تسجيل ومشاركة الشهادة" else "Log & Share",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = pal.gold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(pal.gold.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = pal.muted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { khatmaBannerDismissed = true }
                )
            }
        }

        // Compact floating Hifz Memorize banner when active & chrome hidden
        AnimatedVisibility(
            visible = hifzHideMode && !showControls,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp, start = 14.dp, end = 14.dp)
        ) {
            val pageAyahKeys = remember(currentPageData) {
                currentPageData?.items?.map { it.surah.number to it.ayah.numberInSurah }?.toSet().orEmpty()
            }
            val allRevealed = pageAyahKeys.isNotEmpty() && pageAyahKeys.all { it in revealedAyahs }
            Row(
                modifier = Modifier
                    .shadow(10.dp, RoundedCornerShape(100.dp))
                    .clip(RoundedCornerShape(100.dp))
                    .background(pal.chromeBg)
                    .border(1.dp, pal.gold.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = pal.gold, modifier = Modifier.size(14.dp))
                Text(
                    text = if (isArabic) "اختبار الحفظ · اضغط للكشف" else "Memorize · Tap to reveal",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = pal.chromeText
                )
                Text(
                    text = if (allRevealed) (if (isArabic) "إخفاء الكل" else "Hide All")
                    else (if (isArabic) "كشف الكل" else "Reveal All"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = pal.gold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(pal.gold.copy(alpha = 0.14f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            revealedAyahs = if (allRevealed) emptySet() else pageAyahKeys
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Exit Hifz Mode",
                    tint = pal.muted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable {
                            hifzHideMode = false
                            revealedAyahs = emptySet()
                        }
                )
            }
        }

        // Floating Compact Ayah Action Bar (Ayah-app signature quick bar when an ayah is highlighted!)
        val activeSel = selectedAyah
        AnimatedVisibility(
            visible = activeSel != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (activeSel != null) {
                val pair = remember(activeSel) { repo.getAyah(activeSel.first, activeSel.second) }
                val surah = pair?.first
                val ayah = pair?.second
                val isAyahBm = remember(savedBookmarks, activeSel, currentPage) {
                    savedBookmarks.any {
                        it.page == currentPage && it.surahNumber == activeSel.first && it.ayahNumber == activeSel.second
                    }
                }
                if (surah != null && ayah != null) {
                    AyahFloatingActionBar(
                        surahNameAr = surah.nameAr.removePrefix("سُورَةُ ").trim(),
                        ayahNumber = ayah.numberInSurah,
                        isBookmarked = isAyahBm,
                        palette = pal,
                        isArabic = isArabic,
                        onPlay = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            QuranAudioEngine.playAyah(context, surah.number, ayah.numberInSurah)
                            selectedAyah = null
                        },
                        onTafsir = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            tafsirAyah = activeSel
                        },
                        onBookmark = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val added = repo.toggleSavedBookmark(
                                surahNumber = surah.number,
                                ayahNumber = ayah.numberInSurah,
                                page = ayah.page,
                                juz = ayah.juz,
                                surahNameAr = surah.nameAr,
                                surahNameEn = surah.nameEn
                            )
                            savedBookmarks = repo.readSavedBookmarks()
                            Toast.makeText(
                                context,
                                if (added) {
                                    if (isArabic) "تم حفظ الفاصل عند آية ${toArabicIndicDigits(ayah.numberInSurah)} ✓"
                                    else "Bookmark saved at ayah ${ayah.numberInSurah} ✓"
                                } else {
                                    if (isArabic) "تم إزالة الفاصل" else "Bookmark removed"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = "${ayah.text}\n— ${surah.nameAr} (${ayah.numberInSurah})"
                            cm.setPrimaryClip(ClipData.newPlainText("Quran Ayah", clipText))
                            Toast.makeText(
                                context,
                                if (isArabic) "تم نسخ الآية ✓" else "Ayah copied ✓",
                                Toast.LENGTH_SHORT
                            ).show()
                            selectedAyah = null
                        },
                        onShare = {
                            val tafsir = repo.getTafsir(surah.number, ayah.numberInSurah)
                            PosterCardExporter.shareAyahPosterCard(
                                context = context,
                                config = config,
                                ayah = QuranAyah(
                                    id = "${surah.number}_${ayah.numberInSurah}",
                                    textAr = ayah.text,
                                    surahAr = surah.nameAr.removePrefix("سُورَةُ ").trim(),
                                    surahEn = surah.nameEn,
                                    ayahNumber = ayah.numberInSurah,
                                    tafsirAr = tafsir.ifBlank { surah.nameAr },
                                    tafsirEn = "${surah.nameEn} ${surah.number}:${ayah.numberInSurah}"
                                )
                            )
                            selectedAyah = null
                        },
                        onDismiss = { selectedAyah = null }
                    )
                }
            }
        }

        // Floating Quran Audio Recitation Bar at bottom of Mushaf
        AnimatedVisibility(
            visible = audioState.isActive && !showControls && selectedAyah == null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            MushafAudioBar(
                audioState = audioState,
                palette = pal,
                isArabic = isArabic,
                onOpenReciters = { showReciterDialog = true },
                onTogglePlay = { QuranAudioEngine.togglePlayPause(context) },
                onPrev = { QuranAudioEngine.prevAyah(context) },
                onNext = { QuranAudioEngine.nextAyah(context) },
                onCycleRepeat = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    QuranAudioEngine.cycleRepeatMode()
                },
                onCycleSpeed = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    QuranAudioEngine.cycleSpeed(context)
                },
                onCycleSleep = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    QuranAudioEngine.cycleSleepTimer()
                },
                onOpenHifzLoop = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showHifzLoopDialog = true
                },
                onClose = { QuranAudioEngine.stopAndClose(context) }
            )
        }

        // Expandable Top Controls Overlay
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pal.chromeBg)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(pal.gold.copy(alpha = 0.14f))
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = pal.chromeText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentPageData?.primarySurahNameAr ?: "",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = pal.chromeText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(
                                            if (isWirdMode) pal.gold.copy(alpha = 0.24f)
                                            else pal.muted.copy(alpha = 0.14f)
                                        )
                                        .border(
                                            1.dp,
                                            if (isWirdMode) pal.gold else pal.chromeBorder,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val next = !isWirdMode
                                            isWirdMode = next
                                            if (next) {
                                                val updated = repo.savePageProgress(currentPage)
                                                onBookmarkSaved(updated)
                                                Toast.makeText(
                                                    context,
                                                    if (isArabic) "تم التبديل لوضع الورد (ص ${toArabicIndicDigits(currentPage)}) ✓"
                                                    else "Wird Mode active (p.$currentPage) ✓",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    if (isArabic) "قراءة حرة — لن يتغير موضع وردك"
                                                    else "Free Read — Wird position locked",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isWirdMode) {
                                            if (isArabic) "ورد ✓" else "Wird ✓"
                                        } else {
                                            if (isArabic) "قراءة حرة" else "Free"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isWirdMode) pal.gold else pal.muted,
                                        maxLines = 1
                                    )
                                }
                            }
                            val juzLabel = JUZ_NAMES_AR.getOrNull(currentPageData?.juz ?: 1) ?: ""
                            Text(
                                text = if (isArabic) "صفحة ${toArabicIndicDigits(currentPage)} · $juzLabel"
                                else "Page $currentPage · Juz ${currentPageData?.juz ?: 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = pal.muted,
                                maxLines = 1
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Start/Toggle Audio Recitation from current page
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (audioState.isActive) Color(0xFF15803D)
                                    else pal.gold.copy(alpha = 0.13f)
                                )
                                .border(1.dp, pal.chromeBorder, CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (audioState.isActive) {
                                        showControls = false
                                    } else {
                                        val first = currentPageData?.items?.firstOrNull()
                                        if (first != null) {
                                            QuranAudioEngine.playAyah(context, first.surah.number, first.ayah.numberInSurah)
                                            showControls = false
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Headphones,
                                contentDescription = "Recitation",
                                tint = if (audioState.isActive) Color.White else pal.chromeText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        // Quick Jump Index (Surahs / Juz / Page)
                        OverlayIconPill(
                            icon = Icons.Rounded.ViewList,
                            label = if (isArabic) "الفهرس" else "Index",
                            palette = pal,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showJumpIndex = true
                            }
                        )
                        // Multiple Bookmarks sheet
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(pal.gold.copy(alpha = 0.13f))
                                .border(1.dp, pal.chromeBorder, CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showBookmarksSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Bookmarks,
                                contentDescription = "Bookmarks",
                                tint = pal.chromeText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        // Quick toggle crimson bookmark ribbon on current page
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrentPageBookmarked) Color(0xFFC62828)
                                    else pal.gold.copy(alpha = 0.13f)
                                )
                                .border(
                                    1.dp,
                                    if (isCurrentPageBookmarked) Color(0xFFC62828) else pal.chromeBorder,
                                    CircleShape
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val placed = repo.toggleWirdRibbonPage(currentPage)
                                    wirdRibbonPage = repo.readWirdRibbonPage()
                                    Toast.makeText(
                                        context,
                                        if (placed) {
                                            if (isArabic) "تم وضع فاصل الورد في صفحة ${toArabicIndicDigits(currentPage)} ✓"
                                            else "Wird ribbon moved to page $currentPage ✓"
                                        } else {
                                            if (isArabic) "تم إزالة فاصل الورد" else "Removed Wird ribbon"
                                        },
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCurrentPageBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Toggle Bookmark",
                                tint = if (isCurrentPageBookmarked) Color.White else pal.chromeText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = pal.chromeBorder)
            }
        }

        // Streamlined Bottom Controls Overlay (4 Labeled Quick Pills + 1..604 Page Jump Slider)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pal.chromeBg)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = pal.chromeBorder)

                // 4 Crystal-Clear Labeled Action Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Recite / Audio
                    MushafBottomPill(
                        icon = Icons.Rounded.Headphones,
                        label = if (isArabic) "التلاوة" else "Recite",
                        active = audioState.isActive,
                        palette = pal,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (audioState.isActive) {
                                showControls = false
                            } else {
                                val first = currentPageData?.items?.firstOrNull()
                                if (first != null) {
                                    QuranAudioEngine.playAyah(context, first.surah.number, first.ayah.numberInSurah)
                                    showControls = false
                                }
                            }
                        }
                    )
                    // 2. Reader Studio (3-Tab Sheet: Display · Recitation · Hifz)
                    MushafBottomPill(
                        icon = Icons.Rounded.Tune,
                        label = if (isArabic) "الاستوديو" else "Studio",
                        active = showReaderStudio,
                        palette = pal,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showReaderStudio = true
                        }
                    )
                    // 3. Hifz Soft-Veil Toggle
                    MushafBottomPill(
                        icon = if (hifzHideMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        label = if (isArabic) "الحفظ" else "Hifz",
                        active = hifzHideMode,
                        palette = pal,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            hifzHideMode = !hifzHideMode
                            revealedAyahs = emptySet()
                            selectedAyah = null
                            if (hifzHideMode) showControls = false
                        }
                    )
                    // 4. Bookmarks & Wird Ribbon
                    MushafBottomPill(
                        icon = Icons.Rounded.Bookmarks,
                        label = if (isArabic) "العلامات" else "Marks",
                        active = isCurrentPageBookmarked,
                        palette = pal,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showBookmarksSheet = true
                        }
                    )
                }

                // Page Jump Slider (1..604)
                val targetPagePreview = sliderPage.toInt().coerceIn(1, QuranRepository.TOTAL_PAGES)
                val previewMeta = remember(targetPagePreview) { repo.getMushafPage(targetPagePreview) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isArabic) "ص ${toArabicIndicDigits(targetPagePreview)}" else "P.$targetPagePreview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = pal.gold
                    )
                    Slider(
                        value = sliderPage,
                        onValueChange = { sliderPage = it },
                        onValueChangeFinished = {
                            val target = sliderPage.toInt().coerceIn(1, QuranRepository.TOTAL_PAGES)
                            scope.launch { pagerState.scrollToPage(target - 1) }
                        },
                        valueRange = 1f..604f,
                        colors = SliderDefaults.colors(
                            thumbColor = pal.gold,
                            activeTrackColor = pal.gold,
                            inactiveTrackColor = pal.muted.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = previewMeta?.primarySurahNameAr ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = pal.muted,
                        maxLines = 1
                    )
                }
            }
        }

        // Subtle live Auto-Scroll progress indicator at bottom edge of the Mushaf when active
        if (autoScrollEnabled) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = autoScrollPaused && !showControls && selectedAyah == null && !audioState.isActive,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(8.dp, RoundedCornerShape(100.dp))
                            .clip(RoundedCornerShape(100.dp))
                            .background(pal.chromeBg)
                            .border(1.dp, pal.gold.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                autoScrollPaused = false
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "Resume Auto-Scroll",
                            tint = pal.gold,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isArabic) "التمرير التلقائي متوقف · متابعة" else "Auto-Scroll paused · Resume",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.chromeText
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Stop Auto-Scroll",
                            tint = pal.muted,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable {
                                    autoScrollEnabled = false
                                    autoScrollPaused = false
                                    autoScrollProgress = 0f
                                }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(pal.gold.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(autoScrollProgress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(if (autoScrollPaused) pal.muted else pal.gold)
                    )
                }
            }
        }
    }

    // Offline Tafsir Al-Muyassar Dialog
    val activeTafsir = tafsirAyah
    if (activeTafsir != null) {
        val pair = remember(activeTafsir) { repo.getAyah(activeTafsir.first, activeTafsir.second) }
        val surah = pair?.first
        val ayah = pair?.second
        if (surah != null && ayah != null) {
            val tafsirText = remember(surah.number, ayah.numberInSurah) {
                repo.getTafsir(surah.number, ayah.numberInSurah)
            }
            val initialNote = remember(surah.number, ayah.numberInSurah) {
                repo.readAyahNote(surah.number, ayah.numberInSurah)
            }
            MushafTafsirDialog(
                surahNumber = surah.number,
                surahNameAr = surah.nameAr,
                ayahNumber = ayah.numberInSurah,
                ayahText = ayah.text,
                tafsirText = tafsirText,
                initialNote = initialNote,
                palette = pal,
                isArabic = isArabic,
                onSaveNote = { newNote ->
                    repo.saveAyahNote(surah.number, ayah.numberInSurah, newNote)
                    Toast.makeText(
                        context,
                        if (newNote.isBlank()) {
                            if (isArabic) "تم مسح الملاحظة" else "Note cleared"
                        } else {
                            if (isArabic) "تم حفظ ملاحظتك ✓" else "Note saved ✓"
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onCopy = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = "${ayah.text}\n\nالتفسير الميسر:\n$tafsirText\n— ${surah.nameAr} (${ayah.numberInSurah})"
                    cm.setPrimaryClip(ClipData.newPlainText("Quran Tafsir", clip))
                    Toast.makeText(
                        context,
                        if (isArabic) "تم نسخ الآية والتفسير ✓" else "Copied Ayah & Tafsir ✓",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onJumpToSiblingAyah = { targetSurah, targetAyah, targetPage ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    tafsirAyah = null
                    selectedAyah = null
                    showControls = false
                    scope.launch {
                        pagerState.scrollToPage((targetPage - 1).coerceIn(0, QuranRepository.TOTAL_PAGES - 1))
                        delay(150L)
                        selectedAyah = targetSurah to targetAyah
                    }
                },
                onDismiss = { tafsirAyah = null }
            )
        }
    }

    // Surah Essence Study Sheet (مقاصد السورة) opened by tapping the Mushaf Surah Cartouche
    val activeEssenceSurahNum = essenceSurahNumber
    if (activeEssenceSurahNum != null) {
        val surah = remember(activeEssenceSurahNum) { repo.getSurah(activeEssenceSurahNum) }
        val essence = remember(activeEssenceSurahNum) {
            QuranStudyCompanionRepository.getSurahEssence(context, activeEssenceSurahNum)
        }
        if (surah != null && essence != null) {
            MushafSurahEssenceDialog(
                surah = surah,
                essence = essence,
                isArabic = isArabic,
                onShareCard = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val cleanName = surah.nameAr.removePrefix("سُورَةُ ").trim()
                    val outlineBlock = essence.outlineAr.joinToString("\n") { "• $it" }
                    val bodyText = buildString {
                        append(essence.axisAr)
                        if (outlineBlock.isNotBlank()) {
                            append("\n\n")
                            append(outlineBlock)
                        }
                    }
                    essenceSurahNumber = null
                    PosterCardExporter.openEditorialPreview(
                        fileName = "miad_surah_${surah.number}_essence.png",
                        chooserTitle = if (isArabic) "مشاركة مقاصد سورة $cleanName" else "Share Surah ${surah.nameEn} Essence",
                        eyebrow = if (isArabic) {
                            "مقاصد السورة  ·  ${essence.eraAr}  ·  ${toArabicIndicDigits(surah.ayahs.size)} آية"
                        } else {
                            "SURAH ESSENCE  ·  ${surah.nameEn}  ·  ${surah.ayahs.size} Ayahs"
                        },
                        bodyText = bodyText,
                        reference = "سورة $cleanName",
                        footnote = essence.virtueAr.takeIf { it.isNotBlank() },
                        footerBrand = if (isArabic) "مِيعاد · رفيق تدبّر القرآن" else "Miad · Quran Study Companion",
                        isArabic = true,
                        bodyFontSize = 38f
                    )
                },
                onDismiss = { essenceSurahNumber = null }
            )
        }
    }

    // Hifz Ayah-Range Loop & Pause Gap Dialog
    if (showHifzLoopDialog) {
        val targetSurahNum = audioState.surahNumber.coerceIn(1, 114)
        val targetSurah = remember(targetSurahNum) { repo.getSurah(targetSurahNum) }
        val maxAyah = targetSurah?.ayahs?.size?.coerceAtLeast(1) ?: 7
        MushafHifzLoopDialog(
            surahNameAr = targetSurah?.nameAr ?: audioState.surahNameAr,
            surahNameEn = targetSurah?.nameEn ?: audioState.surahNameEn,
            currentAyah = audioState.ayahNumber.coerceIn(1, maxAyah),
            maxAyah = maxAyah,
            audioState = audioState,
            palette = pal,
            isArabic = isArabic,
            onApplyLoop = { startA, endA, repMode, pauseGap ->
                QuranAudioEngine.setHifzLoopRange(
                    context = context,
                    surahNumber = targetSurahNum,
                    startAyah = startA,
                    endAyah = endA,
                    repeatMode = repMode,
                    pauseGapSeconds = pauseGap
                )
                showHifzLoopDialog = false
            },
            onClearLoop = {
                QuranAudioEngine.clearHifzLoop()
                showHifzLoopDialog = false
            },
            onDismiss = { showHifzLoopDialog = false }
        )
    }

    // Single Wird Ribbon + Starred Ayahs Sheet
    if (showBookmarksSheet) {
        MushafBookmarksDialog(
            bookmarks = savedBookmarks,
            currentPage = currentPage,
            isCurrentPageBookmarked = isCurrentPageBookmarked,
            palette = pal,
            isArabic = isArabic,
            onToggleCurrentPage = {
                repo.toggleWirdRibbonPage(currentPage)
                wirdRibbonPage = repo.readWirdRibbonPage()
            },
            onJumpToPage = { page ->
                showBookmarksSheet = false
                showControls = false
                scope.launch { pagerState.scrollToPage((page - 1).coerceIn(0, 603)) }
            },
            onDeleteBookmark = { id ->
                repo.removeSavedBookmark(id)
                savedBookmarks = repo.readSavedBookmarks()
            },
            onDismiss = { showBookmarksSheet = false }
        )
    }

    // Quick Jump Index Dialog (Surahs / Juz / Page)
    if (showJumpIndex) {
        MushafQuickJumpDialog(
            repo = repo,
            currentPage = currentPage,
            palette = pal,
            isArabic = isArabic,
            onJumpToPage = { page ->
                showJumpIndex = false
                showControls = false
                scope.launch { pagerState.scrollToPage((page - 1).coerceIn(0, 603)) }
            },
            onDismiss = { showJumpIndex = false }
        )
    }

    // 5-Reciter Picker & Offline Surah Download Dialog
    if (showReciterDialog) {
        MushafReciterPickerDialog(
            audioState = audioState,
            palette = pal,
            isArabic = isArabic,
            onSelectReciter = { reciter ->
                QuranAudioEngine.selectReciter(context, reciter)
                showReciterDialog = false
            },
            onDownloadCurrentSurah = {
                QuranAudioEngine.downloadSurahOffline(context, audioState.surahNumber)
            },
            onDismiss = { showReciterDialog = false }
        )
    }

    // Unified 3-Tab Mushaf Reader Studio Sheet (Display · Recitation · Hifz)
    if (showReaderStudio) {
        MushafReaderStudioDialog(
            wirdConfig = wirdConfig,
            audioState = audioState,
            downloadState = downloadState,
            hifzHideMode = hifzHideMode,
            autoScrollEnabled = autoScrollEnabled,
            autoScrollPace = autoScrollPace,
            isArabic = isArabic,
            onSelectReaderMode = { mode -> onConfigChange(wirdConfig.copy(readerMode = mode)) },
            onToggleKeepScreenOn = { enabled -> onConfigChange(wirdConfig.copy(keepScreenOn = enabled)) },
            onToggleAutoScroll = { enabled ->
                autoScrollEnabled = enabled
                autoScrollPaused = false
                autoScrollProgress = 0f
                if (enabled) {
                    showReaderStudio = false
                    showControls = false
                }
            },
            onSelectAutoScrollPace = { pace ->
                autoScrollPace = pace
                autoScrollProgress = 0f
                if (autoScrollEnabled) autoScrollPaused = false
            },
            onOfflineAction = {
                when {
                    downloadState.isFullyOffline -> {
                        Toast.makeText(
                            context,
                            if (isArabic) "المصحف الكامل محفوظ أوفلاين (٦٠٤ صفحة) ✓" else "All 604 pages cached offline ✓",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    downloadState.isDownloading -> fontManager.cancelDownloadAll()
                    else -> fontManager.startDownloadAll()
                }
            },
            onPlayCurrentPage = {
                val first = currentPageData?.items?.firstOrNull()
                if (first != null) {
                    QuranAudioEngine.playAyah(context, first.surah.number, first.ayah.numberInSurah)
                    showReaderStudio = false
                    showControls = false
                }
            },
            onSelectReciter = { reciter -> QuranAudioEngine.selectReciter(context, reciter) },
            onCycleSpeed = { QuranAudioEngine.cycleSpeed(context) },
            onCycleSleep = { QuranAudioEngine.cycleSleepTimer() },
            onDownloadSurah = { QuranAudioEngine.downloadSurahOffline(context, audioState.surahNumber) },
            onToggleHifzVeil = { enabled ->
                hifzHideMode = enabled
                revealedAyahs = emptySet()
                selectedAyah = null
            },
            onOpenHifzLoop = {
                showReaderStudio = false
                showHifzLoopDialog = true
            },
            onClearHifzLoop = { QuranAudioEngine.clearHifzLoop() },
            onDismiss = { showReaderStudio = false }
        )
    }

    // Page 604 Khatma Celebration Modal (Wird Mode)
    if (showKhatmaCelebrateDialog) {
        val hijriOffset = remember {
            runCatching { PrayerRepository.getInstance(context).readConfig().hijriOffsetDays }.getOrDefault(0)
        }
        MiadStudioDialog(
            title = if (isArabic) "أتممت الختمة! 🎉" else "Khatma Completed! 🎉",
            subtitle = if (isArabic) "الحمد لله الذي بنعمته تتم الصالحات" else "Alhamdulillah — Praise be to Allah",
            isArabic = isArabic,
            onDismiss = { showKhatmaCelebrateDialog = false },
            footer = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiadStudioPrimaryButton(
                        label = if (isArabic) "تسجيل الختمة ومشاركة الشهادة ✨" else "Log Khatma & Share Certificate ✨",
                        icon = Icons.Rounded.Share,
                        onClick = {
                            val record = repo.recordCompletedKhatma(hijriOffsetDays = hijriOffset)
                            MiadQuranWirdWidgetProvider.updateAllWidgets(context)
                            showKhatmaCelebrateDialog = false
                            khatmaBannerDismissed = true
                            openKhatmaCertificatePreview(record, config, hijriOffset)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiadStudioSecondaryButton(
                            label = if (isArabic) "تسجيل وبدء من الفاتحة" else "Log & Start Page 1",
                            onClick = {
                                repo.recordCompletedKhatma(hijriOffsetDays = hijriOffset)
                                repo.resetWirdToStart()
                                onBookmarkSaved(repo.readBookmark())
                                MiadQuranWirdWidgetProvider.updateAllWidgets(context)
                                showKhatmaCelebrateDialog = false
                                khatmaBannerDismissed = true
                                scope.launch { pagerState.scrollToPage(0) }
                                Toast.makeText(
                                    context,
                                    if (isArabic) "تم تسجيل الختمة وبدء ختمة جديدة ✓" else "Khatma logged & restarted at Page 1 ✓",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.weight(1.25f)
                        )
                        MiadStudioSecondaryButton(
                            label = if (isArabic) "لاحقاً" else "Later",
                            onClick = { showKhatmaCelebrateDialog = false },
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }
        ) {
            Text(
                text = if (isArabic) {
                    "مبارك لك الوصول إلى خاتمة المصحف الشريف في وضع الورد. يمكنك توثيق ختمتك الآن في سجل الختمات ومشاركة شهادتها، أو بدء ختمة جديدة من سورة الفاتحة."
                } else {
                    "Congratulations on reaching the final page of the Mushaf in Wird Mode! Log this Khatma to your archive and share your certificate, or begin a fresh Khatma from Al-Fatihah."
                },
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                color = Color(0xFFD5DCE8)
            )
        }
    }
}

@Composable
private fun MushafBottomPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    palette: MushafPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) palette.gold.copy(alpha = 0.22f) else palette.muted.copy(alpha = 0.09f))
            .border(1.dp, if (active) palette.gold else palette.chromeBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) palette.gold else palette.chromeText,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (active) palette.gold else palette.chromeText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MushafReaderStudioDialog(
    wirdConfig: QuranWirdConfig,
    audioState: QuranAudioState,
    downloadState: MushafDownloadState,
    hifzHideMode: Boolean,
    autoScrollEnabled: Boolean,
    autoScrollPace: MushafAutoScrollPace,
    isArabic: Boolean,
    onSelectReaderMode: (QuranReaderMode) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleAutoScroll: (Boolean) -> Unit,
    onSelectAutoScrollPace: (MushafAutoScrollPace) -> Unit,
    onOfflineAction: () -> Unit,
    onPlayCurrentPage: () -> Unit,
    onSelectReciter: (QuranReciter) -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSleep: () -> Unit,
    onDownloadSurah: () -> Unit,
    onToggleHifzVeil: (Boolean) -> Unit,
    onOpenHifzLoop: () -> Unit,
    onClearHifzLoop: () -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    MiadStudioDialog(
        title = if (isArabic) "استوديو قارئ المصحف" else "Mushaf Reader Studio",
        isArabic = isArabic,
        onDismiss = onDismiss,
        maxWidthFraction = 0.94f,
        footer = {
            MiadStudioPrimaryButton(
                label = if (isArabic) "تم" else "Done",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        MiadSegmentedTabs(
            labels = if (isArabic) listOf("العرض", "التلاوة", "الحفظ") else listOf("Display", "Recitation", "Hifz"),
            selectedIndex = tab,
            onSelect = { tab = it }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 210.dp, max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (tab) {
                0 -> {
                    MiadStudioSectionLabel(if (isArabic) "لون الورق والإضاءة" else "Paper & Night Theme")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuranReaderMode.entries.forEach { mode ->
                            val selected = wirdConfig.readerMode == mode
                            val swatch = when (mode) {
                                QuranReaderMode.CREAM -> Color(0xFFFAF5EA)
                                QuranReaderMode.SEPIA -> Color(0xFFF0E3C8)
                                QuranReaderMode.DARK -> Color(0xFF141416)
                                QuranReaderMode.OLED -> Color(0xFF000000)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) MiadStudioGold.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (selected) MiadStudioGold else Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    .clickable { onSelectReaderMode(mode) }
                                    .padding(vertical = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(1.2.dp, MiadStudioGold.copy(alpha = 0.7f), CircleShape)
                                )
                                Text(
                                    text = if (isArabic) mode.labelAr else mode.labelEn,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                    color = if (selected) MiadStudioGold else Color(0xFFCBD5E1),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    MiadStudioToggleRow(
                        title = if (isArabic) "إبقاء الشاشة مضاءة أثناء القراءة" else "Keep Screen Awake While Reading",
                        checked = wirdConfig.keepScreenOn,
                        onCheckedChange = onToggleKeepScreenOn
                    )

                    MiadStudioToggleRow(
                        title = if (isArabic) "التمرير التلقائي للصفحات" else "Auto-Scroll Pages",
                        subtitle = if (isArabic) {
                            "يقلب الصفحة كل ${toArabicIndicDigits(autoScrollPace.secondsPerPage)} ثانية · يتوقف باللمس أو السحب"
                        } else {
                            "Turns page every ${autoScrollPace.secondsPerPage}s · Pauses on tap/drag"
                        },
                        checked = autoScrollEnabled,
                        onCheckedChange = onToggleAutoScroll
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MushafAutoScrollPace.entries.forEach { pace ->
                            val paceLabel = if (isArabic) {
                                "${pace.labelAr} · ${toArabicIndicDigits(pace.secondsPerPage)}ث"
                            } else {
                                "${pace.labelEn} · ${pace.secondsPerPage}s"
                            }
                            MiadStudioPill(
                                label = paceLabel,
                                selected = autoScrollPace == pace,
                                onClick = { onSelectAutoScrollPace(pace) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    MiadStudioSectionLabel(if (isArabic) "المصحف دون إنترنت (٦٠٤ صفحة)" else "Offline 604-Page Pack")
                    MiadStudioSecondaryButton(
                        label = when {
                            downloadState.isFullyOffline -> if (isArabic) "المصحف الكامل محفوظ أوفلاين ✓" else "All 604 Pages Offline ✓"
                            downloadState.isDownloading -> if (isArabic) "جاري التحميل ${toArabicIndicDigits(downloadState.cachedCount)}/٦٠٤ (إيقاف)" else "Downloading ${downloadState.cachedCount}/604 (Stop)"
                            else -> if (isArabic) "تحميل المصحف أوفلاين (${toArabicIndicDigits(downloadState.cachedCount)}/٦٠٤)" else "Download Offline (${downloadState.cachedCount}/604)"
                        },
                        icon = if (downloadState.isFullyOffline) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                        onClick = onOfflineAction,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (downloadState.isDownloading) {
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(100.dp)),
                            color = MiadStudioGold,
                            trackColor = Color.White.copy(alpha = 0.14f)
                        )
                    }
                }

                1 -> {
                    MiadStudioPrimaryButton(
                        label = if (audioState.isPlaying) {
                            if (isArabic) "التلاوة تعمل الآن · متابعة" else "Recitation Active · Continue"
                        } else {
                            if (isArabic) "بدء التلاوة من هذه الصفحة ▶" else "Start Recitation From This Page ▶"
                        },
                        icon = Icons.Rounded.Headphones,
                        onClick = onPlayCurrentPage,
                        modifier = Modifier.fillMaxWidth()
                    )

                    MiadStudioSectionLabel(if (isArabic) "اختيار القارئ" else "Reciter")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuranReciter.entries.forEach { reciter ->
                            val sel = audioState.reciter == reciter
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) MiadStudioGold.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (sel) MiadStudioGold else Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                    .clickable { onSelectReciter(reciter) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) reciter.nameAr else reciter.nameEn,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                    color = if (sel) MiadStudioGold else MiadStudioInk
                                )
                                if (sel) {
                                    Text(
                                        text = "✓",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MiadStudioGold
                                    )
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiadStudioSecondaryButton(
                            label = if (isArabic) "السرعة: ${audioState.speed}x" else "Speed: ${audioState.speed}x",
                            onClick = onCycleSpeed,
                            modifier = Modifier.weight(1f)
                        )
                        MiadStudioSecondaryButton(
                            label = if (audioState.sleepTimer != SleepTimerMode.OFF) {
                                if (isArabic) "مؤقت: ${audioState.sleepTimer.labelAr}" else "Sleep: ${audioState.sleepTimer.labelEn}"
                            } else {
                                if (isArabic) "مؤقت النوم: إيقاف" else "Sleep Timer: Off"
                            },
                            onClick = onCycleSleep,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    MiadStudioSecondaryButton(
                        label = if (isArabic) "تحميل السورة الحالية أوفلاين" else "Download Current Surah Offline",
                        icon = Icons.Rounded.CloudDownload,
                        onClick = onDownloadSurah,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                else -> {
                    MiadStudioToggleRow(
                        title = if (isArabic) "وضع اختبار الحفظ (إخفاء الآيات)" else "Memorize Mode (Soft Veil)",
                        subtitle = if (isArabic) "يخفي الآيات بنعومة — اضغط على أي آية لكشفها" else "Softly veils verses — tap any ayah to reveal",
                        checked = hifzHideMode,
                        onCheckedChange = onToggleHifzVeil
                    )

                    MiadStudioSectionLabel(if (isArabic) "حلقة تكرار نطاق آيات" else "Ayah-Range Loop")
                    MiadStudioPrimaryButton(
                        label = if (audioState.hasActiveLoop) {
                            if (isArabic) "تعديل حلقة الحفظ (${audioState.loopStartAyah}–${audioState.loopEndAyah})"
                            else "Edit Hifz Loop (${audioState.loopStartAyah}–${audioState.loopEndAyah})"
                        } else {
                            if (isArabic) "إعداد حلقة تكرار ووقفة الترديد" else "Configure Ayah Loop & Pause Gap"
                        },
                        onClick = onOpenHifzLoop,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (audioState.hasActiveLoop) {
                        MiadStudioSecondaryButton(
                            label = if (isArabic) "إيقاف حلقة الحفظ" else "Clear Hifz Loop",
                            onClick = onClearHifzLoop,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MushafSinglePageView(
    pageNumber: Int,
    pageData: app.miad.countdown.data.MushafPage?,
    layoutLines: List<MushafLayoutLine>,
    palette: MushafPalette,
    fontManager: MushafFontManager,
    bsmlTypeface: Typeface?,
    surahNameTypeface: Typeface?,
    selectedAyah: Pair<Int, Int>?,
    recitingAyah: Pair<Int, Int>?,
    hifzHideMode: Boolean,
    revealedAyahs: Set<Pair<Int, Int>>,
    hasBookmarkRibbon: Boolean,
    isArabic: Boolean,
    onTapSurahHeader: (Int) -> Unit,
    onTapAyah: (Int, Int) -> Unit,
    onTapEmpty: () -> Unit,
    onTapRibbon: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit
) {
    var pageTypeface by remember(pageNumber) { mutableStateOf(fontManager.getCachedTypeface(pageNumber)) }
    var loadingFont by remember(pageNumber) { mutableStateOf(pageTypeface == null) }
    var loadFailed by remember(pageNumber) { mutableStateOf(false) }
    var retryTick by remember(pageNumber) { mutableIntStateOf(0) }

    LaunchedEffect(pageNumber, retryTick) {
        if (pageTypeface == null) {
            loadingFont = true
            loadFailed = false
            val loaded = fontManager.getOrFetchTypeface(pageNumber)
            pageTypeface = loaded
            loadingFont = false
            loadFailed = loaded == null
        }
    }

    val hitBoxes = remember(pageNumber) { mutableListOf<AyahHitBox>() }
    val surahHeaderHitBoxes = remember(pageNumber) { mutableListOf<SurahHeaderHitBox>() }
    val juzNameAr = JUZ_NAMES_AR.getOrNull(pageData?.juz ?: 1) ?: "الجزء ${toArabicIndicDigits(pageData?.juz ?: 1)}"
    val surahHeaderLabel = pageData?.primarySurahNameAr ?: ""
    val primarySurahNum = pageData?.items?.firstOrNull()?.surah?.number

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Subtle Ayah-style top page strip: Juz on right (RTL start), tappable Surah Essence pill on left (RTL end)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapEmpty
                    )
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = juzNameAr,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.muted
                )
                Row(
                    modifier = Modifier
                        .padding(end = if (hasBookmarkRibbon) 26.dp else 0.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .clickable(enabled = primarySurahNum != null) {
                            primarySurahNum?.let(onTapSurahHeader)
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = surahHeaderLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.muted
                    )
                    if (primarySurahNum != null) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = if (isArabic) "مقاصد السورة" else "Surah Essence",
                            tint = palette.gold.copy(alpha = 0.72f),
                            modifier = Modifier.size(11.5.dp)
                        )
                    }
                }
            }

            // Main 15-Line King Fahd Madinah Mushaf Page Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val tf = pageTypeface
                if (tf != null && layoutLines.isNotEmpty()) {
                    MushafPageCanvas(
                        pageNumber = pageNumber,
                        layoutLines = layoutLines,
                        pageTypeface = tf,
                        bsmlTypeface = bsmlTypeface,
                        surahNameTypeface = surahNameTypeface,
                        palette = palette,
                        selectedAyah = selectedAyah,
                        recitingAyah = recitingAyah,
                        hifzHideMode = hifzHideMode,
                        revealedAyahs = revealedAyahs,
                        hitBoxesOut = hitBoxes,
                        surahHeaderHitBoxesOut = surahHeaderHitBoxes,
                        onTapSurahHeader = onTapSurahHeader,
                        onTapAyah = onTapAyah,
                        onTapEmpty = onTapEmpty,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (loadingFont) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onTapEmpty
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = palette.gold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (isArabic) "جاري تحميل صفحة ${toArabicIndicDigits(pageNumber)}..."
                                else "Loading Mushaf page $pageNumber...",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.muted
                            )
                        }
                    }
                } else {
                    // Graceful offline fallback when page font hasn't been cached yet
                    OfflineFallbackMushafPage(
                        pageNumber = pageNumber,
                        pageData = pageData,
                        palette = palette,
                        isArabic = isArabic,
                        onRetry = { retryTick++ },
                        onTapEmpty = onTapEmpty
                    )
                }
            }

            // Subtle Ayah-style Bottom Page Number Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // In RTL layout: first button is RIGHT side (previous page), last button is LEFT side (next page)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(enabled = pageNumber > 1, onClick = onPrevPage),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Previous page",
                        tint = palette.muted.copy(alpha = if (pageNumber > 1) 0.65f else 0.18f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(palette.gold.copy(alpha = 0.09f))
                        .border(0.8.dp, palette.gold.copy(alpha = 0.28f), RoundedCornerShape(100.dp))
                        .clickable { onTapEmpty() }
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = toArabicIndicDigits(pageNumber),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.muted
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(enabled = pageNumber < QuranRepository.TOTAL_PAGES, onClick = onNextPage),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ChevronLeft,
                        contentDescription = "Next page",
                        tint = palette.muted.copy(alpha = if (pageNumber < QuranRepository.TOTAL_PAGES) 0.65f else 0.18f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Classic Ayah Crimson Bookmark Ribbon at the top-end corner when bookmarked
        if (hasBookmarkRibbon) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp)
                    .width(22.dp)
                    .height(38.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapRibbon
                    )
            ) {
                val w = size.width
                val h = size.height
                val ribbonPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h)
                    lineTo(w / 2f, h - 8.dp.toPx())
                    lineTo(0f, h)
                    close()
                }
                drawPath(ribbonPath, color = Color(0xFFC62828))
                // Delicate inner gold stitch line
                drawLine(
                    color = Color(0x66F5D28A),
                    start = Offset(3.dp.toPx(), 0f),
                    end = Offset(3.dp.toPx(), h - 4.dp.toPx()),
                    strokeWidth = 0.8.dp.toPx()
                )
                drawLine(
                    color = Color(0x66F5D28A),
                    start = Offset(w - 3.dp.toPx(), 0f),
                    end = Offset(w - 3.dp.toPx(), h - 4.dp.toPx()),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }
    }
}

@Composable
private fun MushafPageCanvas(
    pageNumber: Int,
    layoutLines: List<MushafLayoutLine>,
    pageTypeface: Typeface,
    bsmlTypeface: Typeface?,
    surahNameTypeface: Typeface?,
    palette: MushafPalette,
    selectedAyah: Pair<Int, Int>?,
    recitingAyah: Pair<Int, Int>?,
    hifzHideMode: Boolean,
    revealedAyahs: Set<Pair<Int, Int>>,
    hitBoxesOut: MutableList<AyahHitBox>,
    surahHeaderHitBoxesOut: MutableList<SurahHeaderHitBox>,
    onTapSurahHeader: (Int) -> Unit,
    onTapAyah: (Int, Int) -> Unit,
    onTapEmpty: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inkArgb = palette.ink.toArgb()
    val goldArgb = palette.gold.toArgb()
    val headerFillArgb = palette.headerFill.toArgb()
    val headerTextArgb = palette.headerText.toArgb()
    val highlightArgb = palette.highlight.toArgb()
    val headerRippleArgb = palette.gold.copy(alpha = if (palette.isDark) 0.24f else 0.18f).toArgb()
    val infoBadgeFillArgb = palette.gold.copy(alpha = if (palette.isDark) 0.18f else 0.14f).toArgb()
    val recitingHighlightArgb = if (palette.isDark) Color(0x4022C55E).toArgb() else Color(0x3216A34A).toArgb()
    var pressedHeaderSurah by remember(pageNumber) { mutableStateOf<Int?>(null) }

    // Pre-allocate Paint/TextPaint/Rect objects and memoize widest-line glyph measurement once per page
    val maxLineW100 = remember(layoutLines, pageTypeface) {
        val mp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = pageTypeface
            textSize = 100f
        }
        var widest = 1f
        for (line in layoutLines) {
            if (line is MushafLayoutLine.TextLine) {
                var sum = 0f
                var wc = 0
                for (run in line.runs) {
                    for (g in run.glyphs) {
                        sum += mp.measureText(g)
                        wc++
                    }
                }
                sum += (wc - 1).coerceAtLeast(0) * 3.5f
                if (sum > widest) widest = sum
            }
        }
        widest
    }
    val textPaint = remember(pageTypeface, inkArgb) {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = pageTypeface
            color = inkArgb
            textAlign = Paint.Align.LEFT
        }
    }
    val highlightPaint = remember(highlightArgb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = highlightArgb
            style = Paint.Style.FILL
        }
    }
    val strokeGoldPaint = remember(goldArgb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldArgb
            style = Paint.Style.STROKE
        }
    }
    val thinGoldPaint = remember(goldArgb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldArgb
            alpha = 155
            style = Paint.Style.STROKE
        }
    }
    val headerFillPaint = remember(headerFillArgb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerFillArgb
            style = Paint.Style.FILL
        }
    }
    val headerRipplePaint = remember(headerRippleArgb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerRippleArgb
            style = Paint.Style.FILL
        }
    }
    val infoBadgeFillPaint = remember(infoBadgeFillArgb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = infoBadgeFillArgb
            style = Paint.Style.FILL
        }
    }
    val infoGlyphPaint = remember(goldArgb) {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldArgb
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val bsmlPaint = remember(bsmlTypeface, pageTypeface, inkArgb) {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bsmlTypeface ?: pageTypeface
            color = inkArgb
            textAlign = Paint.Align.LEFT
        }
    }
    val surahPaint = remember(surahNameTypeface, headerTextArgb) {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = surahNameTypeface ?: Typeface.DEFAULT_BOLD
            color = headerTextArgb
            textAlign = Paint.Align.LEFT
        }
    }
    val tmpBounds = remember { Rect() }

    Canvas(
        modifier = modifier.pointerInput(pageNumber, layoutLines) {
            detectTapGestures(
                onPress = { offset ->
                    val headerHit = surahHeaderHitBoxesOut.firstOrNull { box ->
                        offset.x >= box.rect.left - 4f &&
                            offset.x <= box.rect.right + 4f &&
                            offset.y >= box.rect.top - 4f &&
                            offset.y <= box.rect.bottom + 4f
                    }
                    if (headerHit != null) {
                        pressedHeaderSurah = headerHit.surahNumber
                        tryAwaitRelease()
                        pressedHeaderSurah = null
                    }
                },
                onTap = { offset ->
                    val headerHit = surahHeaderHitBoxesOut.firstOrNull { box ->
                        offset.x >= box.rect.left - 4f &&
                            offset.x <= box.rect.right + 4f &&
                            offset.y >= box.rect.top - 4f &&
                            offset.y <= box.rect.bottom + 4f
                    }
                    if (headerHit != null) {
                        onTapSurahHeader(headerHit.surahNumber)
                        return@detectTapGestures
                    }
                    val hit = hitBoxesOut.firstOrNull { box ->
                        offset.x >= box.rect.left - 6f &&
                            offset.x <= box.rect.right + 6f &&
                            offset.y >= box.rect.top - 4f &&
                            offset.y <= box.rect.bottom + 4f
                    }
                    if (hit != null) {
                        onTapAyah(hit.surahNumber, hit.ayahNumber)
                    } else {
                        onTapEmpty()
                    }
                }
            )
        }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        hitBoxesOut.clear()
        surahHeaderHitBoxesOut.clear()
        val isOpening = pageNumber == 1 || pageNumber == 2
        val marginX = (w * if (isOpening) 0.085f else 0.045f).coerceAtLeast(14.dp.toPx())
        val availW = (w - 2f * marginX).coerceAtLeast(100f)
        val topPad = if (isOpening) h * 0.04f else h * 0.012f
        val botPad = if (isOpening) h * 0.04f else h * 0.012f
        val availH = (h - topPad - botPad).coerceAtLeast(100f)

        val numSlots = if (isOpening) 8 else 15
        val slotH = if (isOpening) (availH * 0.68f / numSlots) else (availH / numSlots)
        val startY = if (isOpening) topPad + (availH - slotH * numSlots) / 2f else topPad

        val targetWidthRatio = if (isOpening) 0.86f else 0.985f
        val fontSizePx = min(
            (availW * targetWidthRatio / maxLineW100) * 100f,
            slotH * if (isOpening) 0.64f else 0.67f
        ).coerceAtLeast(14f)

        textPaint.textSize = fontSizePx
        val textFm = textPaint.fontMetrics
        val baselineOffset = -(textFm.ascent + textFm.descent) / 2f

        strokeGoldPaint.strokeWidth = 1.4.dp.toPx()
        thinGoldPaint.strokeWidth = 0.8.dp.toPx()
        bsmlPaint.textSize = min(slotH * 0.62f, availW * 0.088f)
        surahPaint.textSize = min(slotH * 0.62f, availW * 0.086f)

        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas

            // Classic ornate Madinah double-line frame for Pages 1 & 2 (Al-Fatiha & Al-Baqarah opening)
            if (isOpening) {
                val fx1 = marginX - 10.dp.toPx()
                val fy1 = startY - 22.dp.toPx()
                val fx2 = w - marginX + 10.dp.toPx()
                val fy2 = startY + numSlots * slotH + 22.dp.toPx()
                val outerR = 14.dp.toPx()
                val innerInset = 5.dp.toPx()
                nc.drawRoundRect(RectF(fx1, fy1, fx2, fy2), outerR, outerR, strokeGoldPaint)
                nc.drawRoundRect(
                    RectF(fx1 + innerInset, fy1 + innerInset, fx2 - innerInset, fy2 - innerInset),
                    outerR - 3.dp.toPx(),
                    outerR - 3.dp.toPx(),
                    thinGoldPaint
                )
                // Delicate corner diamond dots
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = goldArgb
                    style = Paint.Style.FILL
                }
                val cOff = 12.dp.toPx()
                val r = 2.2.dp.toPx()
                nc.drawCircle(fx1 + cOff, fy1 + cOff, r, dotPaint)
                nc.drawCircle(fx2 - cOff, fy1 + cOff, r, dotPaint)
                nc.drawCircle(fx1 + cOff, fy2 - cOff, r, dotPaint)
                nc.drawCircle(fx2 - cOff, fy2 - cOff, r, dotPaint)
            }

            val recitingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = recitingHighlightArgb
                style = Paint.Style.FILL
            }
            for (line in layoutLines) {
                val slotIdx = (line.lineNumber - 1).coerceIn(0, numSlots - 1)
                val slotTop = startY + slotIdx * slotH
                val slotCenterY = slotTop + slotH * 0.50f

                when (line) {
                    is MushafLayoutLine.SurahHeader -> {
                        val inset = if (isOpening) 14.dp.toPx() else 0f
                        val bx1 = marginX + inset
                        val bx2 = w - marginX - inset
                        val by1 = slotTop + slotH * 0.11f
                        val by2 = slotTop + slotH * 0.89f
                        val br = 9.dp.toPx()
                        val boxRect = RectF(bx1, by1, bx2, by2)
                        surahHeaderHitBoxesOut.add(SurahHeaderHitBox(line.surahNumber, boxRect))

                        nc.drawRoundRect(boxRect, br, br, headerFillPaint)
                        if (pressedHeaderSurah == line.surahNumber) {
                            nc.drawRoundRect(boxRect, br, br, headerRipplePaint)
                        }
                        nc.drawRoundRect(boxRect, br, br, strokeGoldPaint)
                        nc.drawRoundRect(
                            RectF(bx1 + 3.dp.toPx(), by1 + 3.dp.toPx(), bx2 - 3.dp.toPx(), by2 - 3.dp.toPx()),
                            br - 2.dp.toPx(),
                            br - 2.dp.toPx(),
                            thinGoldPaint
                        )

                        // Left & right ornamental rosette diamonds inside the cartouche
                        val medR = ((by2 - by1) * 0.17f).coerceAtLeast(3.dp.toPx())
                        val leftCx = bx1 + 16.dp.toPx()
                        val rightCx = bx2 - 16.dp.toPx()
                        nc.drawCircle(leftCx, slotCenterY, medR, thinGoldPaint)
                        nc.drawCircle(rightCx, slotCenterY, medR, thinGoldPaint)
                        nc.drawCircle(leftCx, slotCenterY, medR * 0.4f, strokeGoldPaint)
                        nc.drawCircle(rightCx, slotCenterY, medR * 0.4f, strokeGoldPaint)

                        // Subtle gold info badge cue signaling tappable Surah Essence card
                        val badgeR = ((by2 - by1) * 0.21f).coerceIn(5.5.dp.toPx(), 7.5.dp.toPx())
                        val badgeCx = bx1 + 33.dp.toPx()
                        nc.drawCircle(badgeCx, slotCenterY, badgeR, infoBadgeFillPaint)
                        nc.drawCircle(badgeCx, slotCenterY, badgeR, thinGoldPaint)
                        infoGlyphPaint.textSize = badgeR * 1.32f
                        val infoFm = infoGlyphPaint.fontMetrics
                        val infoBaseline = slotCenterY - (infoFm.ascent + infoFm.descent) / 2f
                        nc.drawText("i", badgeCx, infoBaseline, infoGlyphPaint)

                        // Dead-center calligraphic Surah name using exact inked bounds
                        val code = line.surahNumber.toString().padStart(3, '0')
                        val surahGlyphStr = "$code surah-icon"
                        surahPaint.getTextBounds(surahGlyphStr, 0, surahGlyphStr.length, tmpBounds)
                        val drawX = (w / 2f) - (tmpBounds.left + tmpBounds.right) / 2f
                        val drawY = slotCenterY - (tmpBounds.top + tmpBounds.bottom) / 2f
                        nc.drawText(surahGlyphStr, drawX, drawY, surahPaint)
                    }

                    is MushafLayoutLine.Basmala -> {
                        val bsmlStr = "#\"!"
                        bsmlPaint.getTextBounds(bsmlStr, 0, bsmlStr.length, tmpBounds)
                        val drawX = (w / 2f) - (tmpBounds.left + tmpBounds.right) / 2f
                        val drawY = slotCenterY - (tmpBounds.top + tmpBounds.bottom) / 2f
                        nc.drawText(bsmlStr, drawX, drawY, bsmlPaint)
                    }

                    is MushafLayoutLine.TextLine -> {
                        val wordItems = mutableListOf<Triple<Int, Int, String>>()
                        for (run in line.runs) {
                            for (g in run.glyphs) {
                                wordItems.add(Triple(run.surahNumber, run.ayahNumber, g))
                            }
                        }
                        if (wordItems.isEmpty()) continue

                        val widths = FloatArray(wordItems.size) { i ->
                            textPaint.measureText(wordItems[i].third)
                        }
                        var sumW = 0f
                        for (ww in widths) sumW += ww

                        val isFullLine = !isOpening && line.widthUnits >= 1220 && wordItems.size > 1
                        val gapPx: Float
                        var cursorX: Float
                        if (isFullLine && sumW < availW) {
                            gapPx = (availW - sumW) / (wordItems.size - 1).toFloat()
                            cursorX = w - marginX
                        } else {
                            gapPx = fontSizePx * 0.055f
                            val totalW = sumW + gapPx * (wordItems.size - 1).coerceAtLeast(0)
                            cursorX = (w / 2f) + (totalW / 2f)
                        }

                        // Pass 1: Compute word rects & draw continuous merged highlight for reciting or selected ayah
                        val activeTarget = selectedAyah ?: recitingAyah
                        val activePaint = if (selectedAyah != null) highlightPaint else recitingPaint
                        val wordLefts = FloatArray(wordItems.size)
                        val lineHighlightTop = slotTop + slotH * 0.06f
                        val lineHighlightBot = slotTop + slotH * 0.94f
                        var hlRight = -1f
                        var hlLeft = Float.MAX_VALUE
                        var hasHl = false

                        for (i in wordItems.indices) {
                            val ww = widths[i]
                            val leftX = cursorX - ww
                            wordLefts[i] = leftX
                            val (sNum, aNum, _) = wordItems[i]
                            val rect = RectF(leftX, lineHighlightTop, cursorX, lineHighlightBot)
                            hitBoxesOut.add(AyahHitBox(sNum, aNum, rect))

                            if (activeTarget != null && activeTarget.first == sNum && activeTarget.second == aNum) {
                                if (!hasHl) {
                                    hlRight = cursorX
                                    hasHl = true
                                }
                                hlLeft = leftX
                            } else if (hasHl) {
                                nc.drawRoundRect(
                                    RectF(hlLeft - 3.dp.toPx(), lineHighlightTop, hlRight + 3.dp.toPx(), lineHighlightBot),
                                    7.dp.toPx(),
                                    7.dp.toPx(),
                                    activePaint
                                )
                                hasHl = false
                            }
                            cursorX = leftX - gapPx
                        }
                        if (hasHl) {
                            nc.drawRoundRect(
                                RectF(hlLeft - 3.dp.toPx(), lineHighlightTop, hlRight + 3.dp.toPx(), lineHighlightBot),
                                7.dp.toPx(),
                                7.dp.toPx(),
                                activePaint
                            )
                        }

                        // Pass 2: Draw crisp KFGQPC QCF V1 glyphs (or soft ghosted veil in Hifz Memorize Mode)
                        val baselineY = slotCenterY + baselineOffset
                        for (i in wordItems.indices) {
                            val (sNum, aNum, glyph) = wordItems[i]
                            val isVeiled = hifzHideMode && (sNum to aNum) !in revealedAyahs
                            if (isVeiled) {
                                val oldAlpha = textPaint.alpha
                                val veilRect = RectF(
                                    wordLefts[i] - 1.dp.toPx(),
                                    slotTop + slotH * 0.14f,
                                    wordLefts[i] + widths[i] + 1.dp.toPx(),
                                    slotTop + slotH * 0.86f
                                )
                                val savedColor = highlightPaint.color
                                highlightPaint.color = palette.muted.copy(alpha = if (palette.isDark) 0.14f else 0.11f).toArgb()
                                nc.drawRoundRect(veilRect, 5.dp.toPx(), 5.dp.toPx(), highlightPaint)
                                highlightPaint.color = savedColor
                                textPaint.alpha = 24
                                nc.drawText(glyph, wordLefts[i], baselineY, textPaint)
                                textPaint.alpha = oldAlpha
                            } else {
                                nc.drawText(glyph, wordLefts[i], baselineY, textPaint)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineFallbackMushafPage(
    pageNumber: Int,
    pageData: app.miad.countdown.data.MushafPage?,
    palette: MushafPalette,
    isArabic: Boolean,
    onRetry: () -> Unit,
    onTapEmpty: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapEmpty
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.gold.copy(alpha = 0.12f))
                .border(1.dp, palette.gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .clickable(onClick = onRetry)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isArabic) "تحتاج للاتصال مرة واحدة لتحميل خط مصحف صفحة ${toArabicIndicDigits(pageNumber)}"
                else "Connect once to cache Madinah Mushaf page $pageNumber",
                style = MaterialTheme.typography.labelSmall,
                color = palette.chromeText,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = palette.gold, modifier = Modifier.size(18.dp))
        }

        val combined = remember(pageData) {
            pageData?.items?.joinToString(" ") { item ->
                "${item.cleanText} ۝${toArabicIndicDigits(item.ayah.numberInSurah)}"
            }.orEmpty()
        }
        Text(
            text = combined,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 20.sp,
                lineHeight = 36.sp,
                textAlign = TextAlign.Center
            ),
            color = palette.ink
        )
    }
}

@Composable
private fun AyahFloatingActionBar(
    surahNameAr: String,
    ayahNumber: Int,
    isBookmarked: Boolean,
    palette: MushafPalette,
    isArabic: Boolean,
    onPlay: () -> Unit,
    onTafsir: () -> Unit,
    onBookmark: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(palette.chromeBg)
            .border(1.dp, palette.gold.copy(alpha = 0.38f), RoundedCornerShape(22.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isArabic) "$surahNameAr · آية ${toArabicIndicDigits(ayahNumber)}"
                else "$surahNameAr · Ayah $ayahNumber",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.gold
            )
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Close",
                tint = palette.muted,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onDismiss)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            QuickAyahButton(
                icon = Icons.Rounded.PlayArrow,
                label = if (isArabic) "استماع" else "Play",
                tint = Color(0xFF22C55E),
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = onPlay
            )
            QuickAyahButton(
                icon = Icons.Rounded.MenuBook,
                label = if (isArabic) "التفسير" else "Tafsir",
                tint = palette.gold,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = onTafsir
            )
            QuickAyahButton(
                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                label = if (isArabic) (if (isBookmarked) "محفوظ" else "فاصل") else "Mark",
                tint = if (isBookmarked) Color(0xFFC62828) else palette.chromeText,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = onBookmark
            )
            QuickAyahButton(
                icon = Icons.Rounded.ContentCopy,
                label = if (isArabic) "نسخ" else "Copy",
                tint = palette.chromeText,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = onCopy
            )
            QuickAyahButton(
                icon = Icons.Rounded.Share,
                label = if (isArabic) "مشاركة" else "Share",
                tint = palette.chromeText,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = onShare
            )
        }
    }
}

@Composable
private fun MushafAudioBar(
    audioState: QuranAudioState,
    palette: MushafPalette,
    isArabic: Boolean,
    onOpenReciters: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSleep: () -> Unit,
    onOpenHifzLoop: () -> Unit,
    onClose: () -> Unit
) {
    val speedLabel = when {
        kotlin.math.abs(audioState.speed - 0.75f) < 0.05f -> "0.75×"
        kotlin.math.abs(audioState.speed - 1.25f) < 0.05f -> "1.25×"
        kotlin.math.abs(audioState.speed - 1.5f) < 0.05f -> "1.5×"
        else -> "1×"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(palette.chromeBg)
            .border(1.dp, palette.gold.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: Reciter pill + Surah/Ayah + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(100.dp))
                    .background(palette.gold.copy(alpha = 0.12f))
                    .clickable(onClick = onOpenReciters)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = palette.gold, modifier = Modifier.size(14.dp))
                Text(
                    text = if (isArabic) "${audioState.reciter.nameAr} · ${audioState.surahNameAr} (${toArabicIndicDigits(audioState.ayahNumber)})"
                    else "${audioState.reciter.nameEn} · ${audioState.surahNameEn} (${audioState.ayahNumber})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.chromeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Close Audio",
                tint = palette.muted,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onClose)
            )
        }

        // Row 2: Transport controls + Repeat / Speed / Sleep Timer chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.gold.copy(alpha = 0.1f))
                        .clickable(onClick = onPrev),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Prev", tint = palette.chromeText, modifier = Modifier.size(19.dp))
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.gold)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    if (audioState.isBuffering) {
                        CircularProgressIndicator(
                            color = Color(0xFF14120E),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color(0xFF14120E),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.gold.copy(alpha = 0.1f))
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.chromeText, modifier = Modifier.size(19.dp))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val loopLabel = if (audioState.hasActiveLoop) {
                    if (isArabic) "${toArabicIndicDigits(audioState.loopStartAyah)}←${toArabicIndicDigits(audioState.loopEndAyah)}"
                    else "${audioState.loopStartAyah}→${audioState.loopEndAyah}"
                } else {
                    if (isArabic) "حلقة" else "Loop"
                }
                AudioMiniChip(
                    icon = Icons.Rounded.Repeat,
                    label = loopLabel,
                    active = audioState.hasActiveLoop || audioState.pauseGapSeconds != 0,
                    palette = palette,
                    onClick = onOpenHifzLoop
                )
                AudioMiniChip(
                    icon = Icons.Rounded.Repeat,
                    label = audioState.repeatMode.labelAr,
                    active = audioState.repeatMode != AyahRepeatMode.ONCE,
                    palette = palette,
                    onClick = onCycleRepeat
                )
                AudioMiniChip(
                    icon = Icons.Rounded.Speed,
                    label = speedLabel,
                    active = kotlin.math.abs(audioState.speed - 1.0f) > 0.05f,
                    palette = palette,
                    onClick = onCycleSpeed
                )
                AudioMiniChip(
                    icon = Icons.Rounded.Bedtime,
                    label = if (isArabic) audioState.sleepTimer.labelAr else audioState.sleepTimer.labelEn,
                    active = audioState.sleepTimer != SleepTimerMode.OFF,
                    palette = palette,
                    onClick = onCycleSleep
                )
            }
        }

        if (!audioState.errorMessage.isNullOrBlank()) {
            val errText = when (audioState.errorMessage) {
                "offline" -> if (isArabic) "لا يوجد اتصال — حمّل السورة من قائمة القرّاء للاستماع بدون إنترنت" else "Offline — download Surah from Reciters for offline audio"
                else -> if (isArabic) "تعذّر تشغيل التلاوة — اضغط ▶ للمحاولة مجدداً" else "Playback failed — tap ▶ to retry"
            }
            Text(
                text = errText,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFF59E0B),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF59E0B).copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun AudioMiniChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    palette: MushafPalette,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (active) palette.gold.copy(alpha = 0.24f) else palette.muted.copy(alpha = 0.1f))
            .border(1.dp, if (active) palette.gold else palette.chromeBorder, RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (active) palette.gold else palette.muted, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) palette.chromeText else palette.muted,
            maxLines = 1
        )
    }
}

@Composable
private fun MushafReciterPickerDialog(
    audioState: QuranAudioState,
    palette: MushafPalette,
    isArabic: Boolean,
    onSelectReciter: (QuranReciter) -> Unit,
    onDownloadCurrentSurah: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDownloadingThis = audioState.downloadingSurah == audioState.surahNumber
    val isCached = remember(audioState.reciter, audioState.surahNumber, audioState.downloadingSurah) {
        QuranAudioEngine.isSurahCachedOffline(context, audioState.reciter, audioState.surahNumber)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.chromeBg)
                .border(1.dp, palette.gold.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "اختر القارئ" else "Choose Reciter",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.chromeText
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = palette.muted,
                    modifier = Modifier.size(22.dp).clickable(onClick = onDismiss)
                )
            }

            QuranReciter.entries.forEach { reciter ->
                val selected = audioState.reciter == reciter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) palette.gold.copy(alpha = 0.18f) else palette.bg)
                        .border(1.dp, if (selected) palette.gold else palette.chromeBorder, RoundedCornerShape(14.dp))
                        .clickable { onSelectReciter(reciter) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) reciter.nameAr else reciter.nameEn,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = palette.ink
                    )
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.gold, modifier = Modifier.size(18.dp))
                    }
                }
            }

            HorizontalDivider(color = palette.chromeBorder)

            // 1-Tap Offline Surah Audio Download
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.gold.copy(alpha = 0.13f))
                    .border(1.dp, palette.gold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onDownloadCurrentSurah)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isCached) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    tint = if (isCached) Color(0xFF22C55E) else palette.gold,
                    modifier = Modifier.size(19.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isCached ->
                                if (isArabic) "سورة ${audioState.surahNameAr} محفوظة أوفلاين ✓"
                                else "Surah ${audioState.surahNameEn} cached offline ✓"
                            isDownloadingThis ->
                                if (isArabic) "جاري تحميل سورة ${audioState.surahNameAr} (${audioState.downloadSurahDone}/${audioState.downloadSurahTotal}) · إيقاف"
                                else "Downloading ${audioState.surahNameEn} (${audioState.downloadSurahDone}/${audioState.downloadSurahTotal}) · Stop"
                            else ->
                                if (isArabic) "تحميل سورة ${audioState.surahNameAr} أوفلاين"
                                else "Download Surah ${audioState.surahNameEn} Offline"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.chromeText
                    )
                    if (isDownloadingThis && audioState.downloadSurahTotal > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { audioState.downloadSurahDone.toFloat() / audioState.downloadSurahTotal.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(4.dp)),
                            color = palette.gold,
                            trackColor = palette.muted.copy(alpha = 0.2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAyahButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    palette: MushafPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.gold.copy(alpha = 0.09f))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.chromeText,
            maxLines = 1
        )
    }
}

@Composable
private fun OverlayIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    palette: MushafPalette,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(palette.gold.copy(alpha = 0.14f))
            .border(1.dp, palette.chromeBorder, RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = palette.chromeText, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.chromeText,
            maxLines = 1
        )
    }
}

@Composable
private fun MushafHifzLoopDialog(
    surahNameAr: String,
    surahNameEn: String,
    currentAyah: Int,
    maxAyah: Int,
    audioState: QuranAudioState,
    palette: MushafPalette,
    isArabic: Boolean,
    onApplyLoop: (startAyah: Int, endAyah: Int, repeatMode: AyahRepeatMode, pauseGapSeconds: Int) -> Unit,
    onClearLoop: () -> Unit,
    onDismiss: () -> Unit
) {
    var startAyah by remember {
        mutableIntStateOf(
            if (audioState.hasActiveLoop && audioState.loopSurahNumber == audioState.surahNumber)
                audioState.loopStartAyah.coerceIn(1, maxAyah)
            else currentAyah.coerceIn(1, maxAyah)
        )
    }
    var endAyah by remember {
        mutableIntStateOf(
            if (audioState.hasActiveLoop && audioState.loopSurahNumber == audioState.surahNumber)
                audioState.loopEndAyah.coerceIn(startAyah, maxAyah)
            else (currentAyah + 4).coerceAtMost(maxAyah).coerceAtLeast(startAyah)
        )
    }
    var repeatMode by remember { mutableStateOf(audioState.repeatMode) }
    var pauseGap by remember { mutableIntStateOf(audioState.pauseGapSeconds) }

    val gapOptions = listOf(
        0 to (if (isArabic) "بدون" else "Off"),
        2 to (if (isArabic) "٢ث" else "2s"),
        4 to (if (isArabic) "٤ث" else "4s"),
        -1 to (if (isArabic) "تلقائي" else "Auto")
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.chromeBg)
                .border(1.dp, palette.gold.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isArabic) "حلقة الحفظ والتكرار" else "Hifz Ayah-Range Loop",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.gold
                    )
                    Text(
                        text = if (isArabic) "$surahNameAr (${toArabicIndicDigits(maxAyah)} آية)" else "$surahNameEn ($maxAyah ayahs)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = palette.muted,
                    modifier = Modifier.size(22.dp).clickable(onClick = onDismiss)
                )
            }

            // From Ayah -> To Ayah Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HifzAyahStepper(
                    label = if (isArabic) "من آية" else "From Ayah",
                    value = startAyah,
                    palette = palette,
                    isArabic = isArabic,
                    onDec = {
                        if (startAyah > 1) startAyah--
                    },
                    onInc = {
                        if (startAyah < maxAyah) {
                            startAyah++
                            if (endAyah < startAyah) endAyah = startAyah
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                HifzAyahStepper(
                    label = if (isArabic) "إلى آية" else "To Ayah",
                    value = endAyah,
                    palette = palette,
                    isArabic = isArabic,
                    onDec = {
                        if (endAyah > startAyah) endAyah--
                    },
                    onInc = {
                        if (endAyah < maxAyah) endAyah++
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Per-Ayah Repeat
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isArabic) "تكرار كل آية" else "Repeat Each Ayah",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.muted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AyahRepeatMode.entries.forEach { mode ->
                        val selected = repeatMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) palette.gold.copy(alpha = 0.22f) else palette.bg)
                                .border(1.dp, if (selected) palette.gold else palette.chromeBorder, RoundedCornerShape(10.dp))
                                .clickable { repeatMode = mode }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.labelAr,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) palette.gold else palette.chromeText
                            )
                        }
                    }
                }
            }

            // Pause Gap after each ayah (for reciting along)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isArabic) "وقفة للترديد بعد كل آية" else "Recitation Pause Gap",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.muted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    gapOptions.forEach { (sec, lbl) ->
                        val selected = pauseGap == sec
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) palette.gold.copy(alpha = 0.22f) else palette.bg)
                                .border(1.dp, if (selected) palette.gold else palette.chromeBorder, RoundedCornerShape(10.dp))
                                .clickable { pauseGap = sec }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) palette.gold else palette.chromeText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (audioState.hasActiveLoop || audioState.pauseGapSeconds != 0) {
                    Box(
                        modifier = Modifier
                            .weight(0.85f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.muted.copy(alpha = 0.12f))
                            .border(1.dp, palette.chromeBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onClearLoop)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "إلغاء الحلقة" else "Clear",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.chromeText
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.gold)
                        .clickable { onApplyLoop(startAyah, endAyah, repeatMode, pauseGap) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isArabic) "بدء الحلقة (${toArabicIndicDigits(startAyah)}←${toArabicIndicDigits(endAyah)})"
                        else "Start Loop ($startAyah→$endAyah)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF14120E)
                    )
                }
            }
        }
    }
}

@Composable
private fun HifzAyahStepper(
    label: String,
    value: Int,
    palette: MushafPalette,
    isArabic: Boolean,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bg)
            .border(1.dp, palette.chromeBorder, RoundedCornerShape(14.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.muted)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(palette.gold.copy(alpha = 0.14f))
                    .clickable(onClick = onDec),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = palette.gold, modifier = Modifier.size(16.dp))
            }
            Text(
                text = if (isArabic) toArabicIndicDigits(value) else value.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.chromeText
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(palette.gold.copy(alpha = 0.14f))
                    .clickable(onClick = onInc),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = palette.gold, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private enum class MushafTafsirTab {
    TAFSIR,
    WORDS,
    MUTASHABIHAT
}

@Composable
private fun MushafTafsirDialog(
    surahNumber: Int,
    surahNameAr: String,
    ayahNumber: Int,
    ayahText: String,
    tafsirText: String,
    initialNote: String,
    palette: MushafPalette,
    isArabic: Boolean,
    onSaveNote: (String) -> Unit,
    onCopy: () -> Unit,
    onJumpToSiblingAyah: (surahNumber: Int, ayahNumber: Int, page: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val glossaryRepo = remember { QuranGlossaryRepository.getInstance(context) }
    var noteDraft by remember(initialNote) { mutableStateOf(initialNote) }
    var showNoteBox by remember(initialNote) { mutableStateOf(initialNote.isNotBlank()) }
    var selectedEdition by remember(surahNumber, ayahNumber) { mutableStateOf(TafsirEdition.MUYASSAR) }
    var activeTab by remember(surahNumber, ayahNumber) { mutableStateOf(MushafTafsirTab.TAFSIR) }
    var displayedTafsir by remember(surahNumber, ayahNumber, tafsirText) { mutableStateOf(tafsirText) }
    var isLoadingEdition by remember { mutableStateOf(false) }
    var editionError by remember { mutableStateOf(false) }
    var wordMeanings by remember(surahNumber, ayahNumber, ayahText) {
        mutableStateOf(glossaryRepo.lookupOfflineInstant(ayahText))
    }
    var isLoadingWords by remember(surahNumber, ayahNumber) { mutableStateOf(false) }

    val cleanBaseText = remember(surahNumber, ayahNumber, ayahText) {
        QuranStudyCompanionRepository.stripBismillahPrefix(surahNumber, ayahNumber, ayahText)
    }
    val mutashabihatMatches = remember(surahNumber, ayahNumber) {
        QuranStudyCompanionRepository.getMutashabihatForAyah(context, surahNumber, ayahNumber)
    }
    val totalMutashabihatSiblings = remember(mutashabihatMatches) {
        mutashabihatMatches.sumOf { it.siblings.size }
    }

    LaunchedEffect(selectedEdition, activeTab, surahNumber, ayahNumber) {
        if (activeTab != MushafTafsirTab.TAFSIR) return@LaunchedEffect
        editionError = false
        if (selectedEdition == TafsirEdition.MUYASSAR) {
            displayedTafsir = tafsirText
            isLoadingEdition = false
        } else {
            val cached = TafsirEditionRepository.getCached(context, selectedEdition, surahNumber, ayahNumber)
            if (cached != null) {
                displayedTafsir = cached
                isLoadingEdition = false
            } else {
                isLoadingEdition = true
                val fetched = TafsirEditionRepository.fetchEdition(context, selectedEdition, surahNumber, ayahNumber)
                isLoadingEdition = false
                if (fetched != null) {
                    displayedTafsir = fetched
                } else {
                    displayedTafsir = ""
                    editionError = true
                }
            }
        }
    }

    LaunchedEffect(activeTab, surahNumber, ayahNumber) {
        if (activeTab != MushafTafsirTab.WORDS) return@LaunchedEffect
        isLoadingWords = true
        val fetched = glossaryRepo.lookupWordsForAyah(surahNumber, ayahNumber, ayahText)
        if (fetched.isNotEmpty()) {
            wordMeanings = fetched
        }
        isLoadingWords = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.chromeBg)
                .border(1.dp, palette.gold.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (activeTab) {
                            MushafTafsirTab.TAFSIR -> if (isArabic) selectedEdition.subtitleAr else selectedEdition.subtitleEn
                            MushafTafsirTab.WORDS -> if (isArabic) "غريب القرآن ومعاني الكلمات" else "Word-by-Word & Quran Glossary"
                            MushafTafsirTab.MUTASHABIHAT -> if (isArabic) "المتشابهات اللفظية ومواضعها" else "Mutashabihat · Look-Alike Verses"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$surahNameAr · آية ${toArabicIndicDigits(ayahNumber)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.gold.copy(alpha = 0.14f))
                            .clickable(onClick = onCopy),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = palette.chromeText, modifier = Modifier.size(16.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.muted.copy(alpha = 0.15f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.chromeText, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // 3-Tab Segmented Control: التفسير | غريب الكلمات | المتشابهات
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.muted.copy(alpha = 0.12f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabItems = listOf(
                    MushafTafsirTab.TAFSIR to (if (isArabic) "التفسير" else "Tafsir"),
                    MushafTafsirTab.WORDS to (if (isArabic) "غريب الكلمات" else "Glossary"),
                    MushafTafsirTab.MUTASHABIHAT to (
                        if (isArabic) {
                            if (totalMutashabihatSiblings > 0) "المتشابهات (${toArabicIndicDigits(totalMutashabihatSiblings)})"
                            else "المتشابهات"
                        } else {
                            if (totalMutashabihatSiblings > 0) "Similar ($totalMutashabihatSiblings)"
                            else "Similar"
                        }
                    )
                )
                tabItems.forEach { (tabItem, label) ->
                    val selected = activeTab == tabItem
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) palette.gold.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (selected) palette.gold.copy(alpha = 0.65f) else Color.Transparent,
                                shape = RoundedCornerShape(11.dp)
                            )
                            .clickable { activeTab = tabItem }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) palette.gold else palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Edition selector pills when on Tafsir tab (الميسّر | السعدي | Sahih EN)
            if (activeTab == MushafTafsirTab.TAFSIR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TafsirEdition.entries.forEach { ed ->
                        val active = selectedEdition == ed
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (active) palette.gold.copy(alpha = 0.20f) else palette.bg)
                                .border(1.dp, if (active) palette.gold else palette.chromeBorder, RoundedCornerShape(100.dp))
                                .clickable { selectedEdition = ed }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) ed.labelAr else ed.labelEn,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) palette.gold else palette.muted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.bg)
                        .border(1.dp, palette.chromeBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = cleanBaseText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 19.sp,
                            lineHeight = 34.sp
                        ),
                        color = palette.ink
                    )
                }

                when (activeTab) {
                    MushafTafsirTab.MUTASHABIHAT -> {
                        if (mutashabihatMatches.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.bg)
                                    .border(1.dp, palette.chromeBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 18.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CompareArrows,
                                    contentDescription = null,
                                    tint = palette.gold.copy(alpha = 0.65f),
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = if (isArabic) "لا توجد متشابهات مشهورة لهذه الآية"
                                    else "No well-known Mutashabihat for this ayah",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 22.sp
                                    ),
                                    color = palette.chromeText,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (isArabic) "تظهر هنا الآيات المتشابهة لفظياً مع إبراز مواضع الفروق الدقيقة لتثبيت الحفظ."
                                    else "Look-alike verses with word-level differences appear here to aid Hifz.",
                                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp),
                                    color = palette.muted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            val amberInk = if (palette.isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                            val amberTint = if (palette.isDark) Color(0x38F59E0B) else Color(0x28F59E0B)
                            val amberBorder = if (palette.isDark) Color(0x66F59E0B) else Color(0x55D97706)

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                mutashabihatMatches.forEach { match: MutashabihatMatch ->
                                    // Concise Arabic difference tip banner
                                    if (match.noteAr.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(amberTint)
                                                .border(1.dp, amberBorder, RoundedCornerShape(14.dp))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = amberInk,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(15.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = if (isArabic) "ضابط التفريق" else "Key Difference",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = amberInk
                                                )
                                                Text(
                                                    text = match.noteAr,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontSize = 13.sp,
                                                        lineHeight = 21.sp
                                                    ),
                                                    color = palette.chromeText
                                                )
                                            }
                                        }
                                    }

                                    // Sibling verse cards with warm amber word-level diff & 1-tap Jump
                                    match.siblings.forEach { sibling: MutashabihatSibling ->
                                        val diffSpans = remember(cleanBaseText, sibling.text) {
                                            QuranStudyCompanionRepository.computeWordDiffSpans(cleanBaseText, sibling.text)
                                        }
                                        val highlightedVerse = remember(diffSpans, amberInk, amberTint) {
                                            buildAnnotatedString {
                                                diffSpans.forEachIndexed { idx, (word, isDiff) ->
                                                    if (idx > 0) append(" ")
                                                    if (isDiff) {
                                                        withStyle(
                                                            SpanStyle(
                                                                color = amberInk,
                                                                background = amberTint,
                                                                fontWeight = FontWeight.Bold,
                                                                textDecoration = TextDecoration.Underline
                                                            )
                                                        ) {
                                                            append(word)
                                                        }
                                                    } else {
                                                        append(word)
                                                    }
                                                }
                                            }
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(palette.bg)
                                                .border(1.dp, palette.chromeBorder, RoundedCornerShape(16.dp))
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(
                                                        text = if (isArabic) {
                                                            "${sibling.surahNameAr} · آية ${toArabicIndicDigits(sibling.ayahNumber)}"
                                                        } else {
                                                            "${sibling.surahNameEn} · ${sibling.surahNumber}:${sibling.ayahNumber}"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = palette.gold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(100.dp))
                                                            .background(palette.gold.copy(alpha = 0.14f))
                                                            .padding(horizontal = 9.dp, vertical = 3.dp)
                                                    )
                                                    Text(
                                                        text = if (isArabic) "ص ${toArabicIndicDigits(sibling.page)}" else "p.${sibling.page}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.muted,
                                                        maxLines = 1
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(100.dp))
                                                        .background(palette.gold.copy(alpha = 0.18f))
                                                        .border(1.dp, palette.gold.copy(alpha = 0.50f), RoundedCornerShape(100.dp))
                                                        .clickable {
                                                            onJumpToSiblingAyah(
                                                                sibling.surahNumber,
                                                                sibling.ayahNumber,
                                                                sibling.page
                                                            )
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(
                                                        text = if (isArabic) "انتقل للآية" else "Go to Ayah",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = palette.gold,
                                                        maxLines = 1
                                                    )
                                                    Icon(
                                                        imageVector = if (isArabic) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                                                        contentDescription = null,
                                                        tint = palette.gold,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }

                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                                Text(
                                                    text = highlightedVerse,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontFamily = AmiriFontFamily,
                                                        fontSize = 18.sp,
                                                        lineHeight = 33.sp
                                                    ),
                                                    color = palette.ink,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MushafTafsirTab.WORDS -> {
                        if (isLoadingWords && wordMeanings.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = palette.gold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "جاري جلب معاني الكلمات..." else "Loading word-by-word meanings...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                            }
                        } else if (wordMeanings.isEmpty()) {
                            Text(
                                text = if (isArabic) {
                                    "لا توجد كلمات غريبة مسجّلة أوفلاين لهذه الآية — اتصل بالإنترنت مرة واحدة لحفظ الشرح كلمة بكلمة."
                                } else {
                                    "No offline glossary entries for this ayah — connect once to cache full word-by-word meanings."
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 24.sp),
                                color = palette.muted,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isLoadingWords) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = palette.gold,
                                            strokeWidth = 1.8.dp,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (isArabic) "تحديث معاني باقي الكلمات..." else "Loading full word-by-word...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.muted
                                        )
                                    }
                                }
                                wordMeanings.forEach { item: QuranWordMeaning ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.bg)
                                            .border(1.dp, palette.chromeBorder, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.wordAr,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = palette.gold
                                            )
                                            if (item.meaningAr.isNotBlank() && item.meaningEn.isNotBlank()) {
                                                Text(
                                                    text = if (isArabic) "غريب القرآن" else "Glossary",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.gold.copy(alpha = 0.85f),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(100.dp))
                                                        .background(palette.gold.copy(alpha = 0.12f))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (item.meaningAr.isNotBlank()) {
                                            Text(
                                                text = item.meaningAr,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = 14.sp,
                                                    lineHeight = 22.sp
                                                ),
                                                color = palette.chromeText
                                            )
                                        }
                                        if (item.meaningEn.isNotBlank()) {
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = item.meaningEn,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontSize = if (item.meaningAr.isBlank() || !isArabic) 14.sp else 12.5.sp,
                                                        lineHeight = 20.sp
                                                    ),
                                                    color = if (item.meaningAr.isBlank() || !isArabic) palette.chromeText else palette.muted,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MushafTafsirTab.TAFSIR -> {
                        if (isLoadingEdition) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = palette.gold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "جاري التحميل والحفظ أوفلاين..." else "Loading & caching offline...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                            }
                        } else {
                            val dir = if (selectedEdition.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                                Text(
                                    text = when {
                                        editionError -> if (isArabic) "يتطلب اتصالاً بالإنترنت مرة واحدة لتحميل هذا التفسير (الميسّر يعمل أوفلاين دائماً)."
                                        else "Connect once to cache this edition (Al-Muyassar is always offline)."
                                        displayedTafsir.isBlank() -> if (isArabic) "التفسير غير متوفر لهذه الآية." else "Tafsir unavailable."
                                        else -> displayedTafsir
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.sp,
                                        lineHeight = 27.sp
                                    ),
                                    color = if (editionError) palette.muted else palette.chromeText,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Quiet Personal Reflection Note (ملاحظة / تدبّر)
                if (!showNoteBox) {
                    Text(
                        text = if (isArabic) "+ أضف ملاحظة أو تدبّر شخصي" else "+ Add personal reflection note",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.gold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showNoteBox = true }
                            .padding(vertical = 4.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isArabic) "ملاحظتك الشخصية" else "Personal Note",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.gold
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            placeholder = {
                                Text(
                                    text = if (isArabic) "اكتب خاطرة أو فائدة من الآية..." else "Write a short reflection...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.muted
                                )
                            },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.gold,
                                unfocusedBorderColor = palette.chromeBorder,
                                focusedTextColor = palette.chromeText,
                                unfocusedTextColor = palette.chromeText,
                                cursorColor = palette.gold
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = if (isArabic) "حفظ الملاحظة ✓" else "Save Note ✓",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.gold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(palette.gold.copy(alpha = 0.14f))
                                    .clickable { onSaveNote(noteDraft) }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MushafSurahEssenceDialog(
    surah: app.miad.countdown.data.QuranSurah,
    essence: SurahEssence,
    isArabic: Boolean,
    onShareCard: () -> Unit,
    onDismiss: () -> Unit
) {
    val cleanSurahName = remember(surah.nameAr) {
        surah.nameAr.removePrefix("سُورَةُ ").trim()
    }
    val eraLabel = if (isArabic) {
        essence.eraAr.ifBlank { if (surah.isMeccan) "مكية" else "مدنية" }
    } else {
        val enEra = if (surah.isMeccan) "Meccan" else "Medinan"
        "${essence.eraAr.ifBlank { if (surah.isMeccan) "مكية" else "مدنية" }} · $enEra"
    }
    val ayahCountLabel = if (isArabic) {
        "${toArabicIndicDigits(surah.ayahs.size)} آية"
    } else {
        "${surah.ayahs.size} Ayahs"
    }
    val orderLabel = if (isArabic) {
        "سورة ${toArabicIndicDigits(surah.number)}"
    } else {
        "Surah #${surah.number}"
    }

    MiadStudioDialog(
        title = if (isArabic) "مقاصد السورة" else "Surah Essence",
        subtitle = if (isArabic) "نظرة تدبّرية موجزة" else "Quiet Thematic Companion",
        isArabic = isArabic,
        onDismiss = onDismiss,
        maxWidthFraction = 0.94f,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiadStudioPrimaryButton(
                    label = if (isArabic) "مشاركة بطاقة السورة" else "Share Surah Card",
                    icon = Icons.Rounded.Share,
                    onClick = onShareCard,
                    modifier = Modifier.weight(1.35f)
                )
                MiadStudioSecondaryButton(
                    label = if (isArabic) "إغلاق" else "Close",
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.65f)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Serene Obsidian-Gold Surah Hero Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MiadStudioCard)
                    .border(1.dp, MiadStudioGold.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "سورة $cleanSurahName",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 27.sp,
                        lineHeight = 36.sp
                    ),
                    color = MiadStudioInk,
                    textAlign = TextAlign.Center
                )
                if (!isArabic) {
                    Text(
                        text = surah.nameEn,
                        style = MaterialTheme.typography.labelMedium,
                        color = MiadStudioMuted
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SurahEssenceMetaPill(label = eraLabel, highlighted = true)
                    SurahEssenceMetaPill(label = ayahCountLabel, highlighted = false)
                    SurahEssenceMetaPill(label = orderLabel, highlighted = false)
                }
            }

            // Central Theme (المحور الرئيسي)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MiadStudioSectionLabel(
                    text = if (isArabic) "المحور الرئيسي" else "Central Theme · المحور الرئيسي"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(MiadStudioGold.copy(alpha = 0.09f))
                        .border(1.dp, MiadStudioGold.copy(alpha = 0.28f), RoundedCornerShape(15.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(
                            text = essence.axisAr,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = AmiriFontFamily,
                                fontSize = 18.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MiadStudioInk,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Structured Outline Bullets (أبرز محاور السورة)
            if (essence.outlineAr.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiadStudioSectionLabel(
                        text = if (isArabic) "أبرز محاور السورة" else "Key Sections · محاور السورة"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(MiadStudioCard)
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(15.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            essence.outlineAr.forEachIndexed { idx, bullet ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MiadStudioGold.copy(alpha = 0.16f))
                                            .border(0.8.dp, MiadStudioGold.copy(alpha = 0.48f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = toArabicIndicDigits(idx + 1),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp
                                            ),
                                            color = MiadStudioGold
                                        )
                                    }
                                    Text(
                                        text = bullet,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            lineHeight = 22.sp
                                        ),
                                        color = Color(0xFFE2E8F0),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Authentic Virtue Note (if present)
            if (essence.virtueAr.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiadStudioSectionLabel(
                        text = if (isArabic) "في فضل السورة" else "Authentic Virtue · في فضلها"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0x1FD4B475))
                            .border(1.dp, MiadStudioGold.copy(alpha = 0.34f), RoundedCornerShape(15.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MiadStudioGold,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(15.dp)
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = essence.virtueAr,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 21.sp
                                ),
                                color = MiadStudioInk.copy(alpha = 0.92f),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahEssenceMetaPill(
    label: String,
    highlighted: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (highlighted) MiadStudioGold.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (highlighted) MiadStudioGold.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(100.dp)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (highlighted) MiadStudioGold else Color(0xFFCBD5E1),
            maxLines = 1
        )
    }
}

@Composable
private fun MushafBookmarksDialog(
    bookmarks: List<QuranSavedBookmark>,
    currentPage: Int,
    isCurrentPageBookmarked: Boolean,
    palette: MushafPalette,
    isArabic: Boolean,
    onToggleCurrentPage: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.chromeBg)
                .border(1.dp, palette.gold.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "الفواصل المرجعية" else "Saved Bookmarks",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.chromeText
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = palette.muted,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            var bmTab by remember { mutableIntStateOf(0) } // 0 = Bookmarks, 1 = Notes
            val ctxBm = LocalContext.current
            val notesEntries = remember(bmTab) {
                val r = QuranRepository.getInstance(ctxBm)
                r.readAllAyahNotes().entries.mapNotNull { (k, noteText) ->
                    val parts = k.split(":")
                    val s = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                    val a = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
                    val resolved = r.getAyah(s, a) ?: return@mapNotNull null
                    Triple(resolved.first, resolved.second, noteText)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.muted.copy(alpha = 0.12f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    if (isArabic) "الفواصل (${toArabicIndicDigits(bookmarks.size)})" else "Bookmarks (${bookmarks.size})",
                    if (isArabic) "تدبّراتي (${toArabicIndicDigits(notesEntries.size)})" else "My Notes (${notesEntries.size})"
                ).forEachIndexed { idx, lbl ->
                    val sel = bmTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) palette.gold.copy(alpha = 0.24f) else Color.Transparent)
                            .clickable { bmTab = idx }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                            color = if (sel) palette.chromeText else palette.muted
                        )
                    }
                }
            }

            if (bmTab == 1) {
                if (notesEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "لا توجد تدبّرات محفوظة بعد.\nافتح تفسير أي آية لإضافة ملاحظتك الشخصية."
                            else "No personal notes yet.\nOpen Tafsir on any ayah to save a reflection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(notesEntries, key = { "${it.first.number}:${it.second.numberInSurah}" }) { (surah, ayah, noteText) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.bg)
                                    .border(1.dp, palette.chromeBorder, RoundedCornerShape(14.dp))
                                    .clickable { onJumpToPage(ayah.page) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "${surah.nameAr} · آية ${toArabicIndicDigits(ayah.numberInSurah)} · ص ${toArabicIndicDigits(ayah.page)}"
                                    else "${surah.nameEn} · Ayah ${ayah.numberInSurah} · p.${ayah.page}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.gold
                                )
                                Text(
                                    text = noteText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.ink,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                // Quick toggle for moving crimson Wird ribbon
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isCurrentPageBookmarked) Color(0xFFC62828).copy(alpha = 0.14f)
                            else palette.gold.copy(alpha = 0.14f)
                        )
                        .border(
                            1.dp,
                            if (isCurrentPageBookmarked) Color(0xFFC62828).copy(alpha = 0.45f) else palette.gold.copy(alpha = 0.4f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = onToggleCurrentPage)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isCurrentPageBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = if (isCurrentPageBookmarked) Color(0xFFC62828) else palette.gold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isCurrentPageBookmarked) {
                            if (isArabic) "إزالة فاصل الورد من صفحة ${toArabicIndicDigits(currentPage)}"
                            else "Remove Wird ribbon from page $currentPage"
                        } else {
                            if (isArabic) "نقل فاصل الورد إلى صفحة ${toArabicIndicDigits(currentPage)}"
                            else "Move Wird ribbon to page $currentPage"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.chromeText
                    )
                }

                if (bookmarks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "لا توجد فواصل آيات محفوظة بعد.\nاضغط على أي آية لحفظها في المفضلة."
                            else "No saved ayah bookmarks yet.\nTap any ayah to bookmark it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.bg)
                                    .border(1.dp, palette.chromeBorder, RoundedCornerShape(14.dp))
                                    .clickable { onJumpToPage(bm.page) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.Bookmark,
                                        contentDescription = null,
                                        tint = Color(0xFFC62828),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (isArabic) {
                                                "${bm.surahNameAr.removePrefix("سُورَةُ ").trim()} · آية ${toArabicIndicDigits(bm.ayahNumber)}"
                                            } else {
                                                "${bm.surahNameEn} · Ayah ${bm.ayahNumber}"
                                            },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.ink
                                        )
                                        Text(
                                            text = if (isArabic) "صفحة ${toArabicIndicDigits(bm.page)} · ${JUZ_NAMES_AR.getOrNull(bm.juz) ?: ""}"
                                            else "Page ${bm.page} · Juz ${bm.juz}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.muted
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = palette.muted,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onDeleteBookmark(bm.id) }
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
private fun MushafQuickJumpDialog(
    repo: QuranRepository,
    currentPage: Int,
    palette: MushafPalette,
    isArabic: Boolean,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Surahs, 1 = Juz
    val surahs = remember { repo.loadSurahs() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.chromeBg)
                .border(1.dp, palette.gold.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "فهرس المصحف والبحث" else "Mushaf Index & Search",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.chromeText
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = palette.muted,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            // Direct Page Jump (1..604) or In-Reader Offline Search
            val ctx = LocalContext.current
            val qRepo = remember { QuranRepository.getInstance(ctx) }
            var jumpQuery by remember { mutableStateOf("") }
            val parsedPage = remember(jumpQuery) {
                val digits = jumpQuery.trim().map { ch ->
                    when (ch) {
                        in '٠'..'٩' -> ('0' + (ch - '٠'))
                        else -> ch
                    }
                }.joinToString("").toIntOrNull()
                digits?.takeIf { it in 1..604 }
            }
            val searchResults = remember(jumpQuery, surahs) {
                val q = jumpQuery.trim()
                if (q.length < 2 || parsedPage != null) emptyList()
                else qRepo.searchOffline(q, limit = 25)
            }
            androidx.compose.material3.OutlinedTextField(
                value = jumpQuery,
                onValueChange = { jumpQuery = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = if (isArabic) "رقم صفحة (١-٦٠٤) أو ابحث في الآيات..." else "Page (1-604) or search ayahs...",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted
                    )
                },
                trailingIcon = {
                    if (parsedPage != null) {
                        Text(
                            text = if (isArabic) "انتقال ←" else "Go →",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.gold,
                            modifier = Modifier
                                .clickable { onJumpToPage(parsedPage) }
                                .padding(horizontal = 10.dp)
                        )
                    } else if (jumpQuery.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = palette.muted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { jumpQuery = "" }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (jumpQuery.trim().length >= 2 && parsedPage == null) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (searchResults.isEmpty()) {
                        item {
                            Text(
                                text = if (isArabic) "لا توجد نتائج مطابقة." else "No matching ayahs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                                modifier = Modifier.padding(vertical = 20.dp)
                            )
                        }
                    } else {
                        items(searchResults, key = { "${it.surahNumber}:${it.ayahNumber}" }) { hit ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.bg)
                                    .border(1.dp, palette.chromeBorder, RoundedCornerShape(12.dp))
                                    .clickable { onJumpToPage(hit.page) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = hit.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isArabic) "${hit.surahNameAr} · آية ${toArabicIndicDigits(hit.ayahNumber)} · ص ${toArabicIndicDigits(hit.page)}"
                                    else "${hit.surahNameEn} · Ayah ${hit.ayahNumber} · p.${hit.page}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.gold
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.muted.copy(alpha = 0.12f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        if (isArabic) "السور" else "Surahs",
                        if (isArabic) "الأجزاء" else "Juz",
                        if (isArabic) "الأحزاب" else "Hizb"
                    ).forEachIndexed { idx, label ->
                        val selected = tab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) palette.gold.copy(alpha = 0.24f) else Color.Transparent)
                                .clickable { tab = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) palette.chromeText else palette.muted
                            )
                        }
                    }
                }

                when (tab) {
                    0 -> LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(surahs, key = { it.number }) { s ->
                            val isCurrent = currentPage in s.startPage..(s.ayahs.lastOrNull()?.page ?: s.startPage)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) palette.gold.copy(alpha = 0.16f) else palette.bg)
                                    .border(1.dp, if (isCurrent) palette.gold else palette.chromeBorder, RoundedCornerShape(12.dp))
                                    .clickable { onJumpToPage(s.startPage) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) toArabicIndicDigits(s.number) else s.number.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.gold
                                    )
                                    Text(
                                        text = if (isArabic) s.nameAr else s.nameEn,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.ink
                                    )
                                }
                                Text(
                                    text = if (isArabic) "ص ${toArabicIndicDigits(s.startPage)}" else "p.${s.startPage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                            }
                        }
                    }
                    1 -> LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items((1..30).toList()) { juz ->
                            val page = JUZ_START_PAGES[juz]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.bg)
                                    .border(1.dp, palette.chromeBorder, RoundedCornerShape(12.dp))
                                    .clickable { onJumpToPage(page) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) JUZ_NAMES_AR[juz] else "Juz $juz",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.ink
                                )
                                Text(
                                    text = if (isArabic) "صفحة ${toArabicIndicDigits(page)}" else "Page $page",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.gold
                                )
                            }
                        }
                    }
                    else -> LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items((1..60).toList()) { hizb ->
                            val juz = ((hizb - 1) / 2) + 1
                            val juzStart = JUZ_START_PAGES[juz]
                            val nextJuzStart = if (juz < 30) JUZ_START_PAGES[juz + 1] else 605
                            val page = if (hizb % 2 == 1) juzStart else ((juzStart + nextJuzStart) / 2)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.bg)
                                    .border(1.dp, palette.chromeBorder, RoundedCornerShape(12.dp))
                                    .clickable { onJumpToPage(page) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "الحزب ${toArabicIndicDigits(hizb)} · الجزء ${toArabicIndicDigits(juz)}" else "Hizb $hizb · Juz $juz",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.ink
                                )
                                Text(
                                    text = if (isArabic) "صفحة ${toArabicIndicDigits(page)}" else "Page $page",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.gold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
