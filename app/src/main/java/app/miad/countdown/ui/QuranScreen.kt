package app.miad.countdown.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.RectF
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HijriCalendarHelper
import app.miad.countdown.data.KhatmaRecord
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.QuranAyah
import app.miad.countdown.data.QuranReaderMode
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.QuranSearchHit
import app.miad.countdown.data.QuranSurah
import app.miad.countdown.data.QuranSurahAyah
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.MiadQuranWirdWidgetProvider
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun QuranScreen(
    config: MiadConfig,
    openSurahRequest: Int = 0,
    openAyahRequest: Int = 0,
    openPageRequest: Int = 0,
    openWirdRequestId: Int = 0,
    onReadingModeChanged: (Boolean) -> Unit = {},
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val repo = remember { QuranRepository.getInstance(context) }
    val isArabic = config.isArabic

    var surahs by remember { mutableStateOf<List<QuranSurah>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var bookmark by remember { mutableStateOf(repo.readBookmark()) }
    var freeReadBookmark by remember { mutableStateOf(repo.readFreeReadBookmark()) }
    var wirdConfig by remember { mutableStateOf(repo.readConfig()) }
    var wirdDoneToday by remember { mutableStateOf(repo.isWirdCompletedToday()) }
    var pagesToday by remember { mutableIntStateOf(repo.readPagesReadToday()) }
    var searchQuery by remember { mutableStateOf("") }
    var ayahSearchHits by remember { mutableStateOf<List<QuranSearchHit>>(emptyList()) }
    var listTab by remember { mutableIntStateOf(0) } // 0 = Surahs, 1 = Juz
    var showWirdDialog by remember { mutableStateOf(false) }
    var khatmaArchive by remember { mutableStateOf(repo.readKhatmaArchive()) }
    var showKhatmaArchive by remember { mutableStateOf(false) }
    var newlyLoggedKhatma by remember { mutableStateOf<KhatmaRecord?>(null) }

    val fontManager = remember { app.miad.countdown.data.MushafFontManager.getInstance(context) }
    val downloadState by fontManager.downloadState.collectAsState()
    var savedBookmarks by remember { mutableStateOf(repo.readSavedBookmarks()) }

    var activeSurah by remember { mutableStateOf<QuranSurah?>(null) }
    var activeScrollAyah by remember { mutableIntStateOf(1) }
    var activePageOverride by remember { mutableStateOf<Int?>(null) }
    var isWirdSession by remember { mutableStateOf(false) }

    val isInReader = activeSurah != null || activePageOverride != null

    LaunchedEffect(isInReader) {
        onReadingModeChanged(isInReader)
        if (!isInReader) {
            savedBookmarks = repo.readSavedBookmarks()
            bookmark = repo.readBookmark()
            freeReadBookmark = repo.readFreeReadBookmark()
            pagesToday = repo.readPagesReadToday()
            wirdDoneToday = repo.isWirdCompletedToday()
            khatmaArchive = repo.readKhatmaArchive()
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onReadingModeChanged(false) }
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { repo.loadSurahs() }
        surahs = loaded
        loading = false
        if (openWirdRequestId > 0) {
            isWirdSession = true
            activeSurah = null
            activePageOverride = repo.readBookmark().page.coerceIn(1, 604)
        } else if (openPageRequest in 1..604) {
            isWirdSession = false
            activeSurah = null
            activePageOverride = openPageRequest
        } else if (openSurahRequest in 1..114) {
            isWirdSession = (openSurahRequest == bookmark.surahNumber)
            activeSurah = loaded.firstOrNull { it.number == openSurahRequest }
            activeScrollAyah = openAyahRequest.coerceAtLeast(1)
        }
    }

    LaunchedEffect(openWirdRequestId) {
        if (openWirdRequestId > 0) {
            isWirdSession = true
            activeSurah = null
            activePageOverride = repo.readBookmark().page.coerceIn(1, 604)
        }
    }

    LaunchedEffect(openPageRequest) {
        if (openPageRequest in 1..604) {
            isWirdSession = false
            activeSurah = null
            activePageOverride = openPageRequest
        }
    }

    LaunchedEffect(openSurahRequest, openAyahRequest, surahs) {
        if (openPageRequest !in 1..604 && openSurahRequest in 1..114 && surahs.isNotEmpty()) {
            isWirdSession = (openSurahRequest == bookmark.surahNumber)
            activeSurah = surahs.firstOrNull { it.number == openSurahRequest }
            activeScrollAyah = openAyahRequest.coerceAtLeast(1)
        }
    }

    // Debounced full-Quran offline Ayah search
    LaunchedEffect(searchQuery, surahs) {
        val q = searchQuery.trim()
        if (q.length < 2 || surahs.isEmpty()) {
            ayahSearchHits = emptyList()
            return@LaunchedEffect
        }
        delay(220L)
        ayahSearchHits = withContext(Dispatchers.IO) { repo.searchOffline(q, limit = 30) }
    }

    // Full-screen paginated King Fahd Madinah Mushaf Reader
    val opened = activeSurah
    val pageOverride = activePageOverride
    if (opened != null || pageOverride != null) {
        val initialPage = remember(opened?.number, activeScrollAyah, pageOverride) {
            pageOverride
                ?: opened?.ayahs?.firstOrNull { it.numberInSurah == activeScrollAyah }?.page
                ?: opened?.ayahs?.firstOrNull()?.page
                ?: bookmark.page
        }
        MushafReaderScreen(
            config = config,
            initialPage = initialPage.coerceIn(1, 604),
            bookmark = bookmark,
            wirdConfig = wirdConfig,
            repo = repo,
            initialIsWirdSession = isWirdSession,
            onBookmarkSaved = { bm ->
                bookmark = bm
                pagesToday = repo.readPagesReadToday()
                wirdDoneToday = repo.isWirdCompletedToday()
                MiadQuranWirdWidgetProvider.updateAllWidgets(context)
            },
            onConfigChange = { updated ->
                wirdConfig = updated
                repo.saveConfig(updated)
            },
            onBack = {
                activeSurah = null
                activePageOverride = null
                isWirdSession = false
            }
        )
        return
    }

    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.62f) else Color(0xFF0E131F).copy(alpha = 0.54f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)
    val defaultSpecular = remember(palette.isLight) { quranSpecularBorder(palette.isLight) }
    val accentSpecular = remember(palette.isLight, accent) { quranSpecularBorder(palette.isLight, accent) }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 120
        }
    }

    val filteredSurahs = remember(surahs, searchQuery) {
        val q = QuranRepository.normalizeArabic(searchQuery)
        if (q.isEmpty()) surahs
        else surahs.filter {
            QuranRepository.normalizeArabic(it.nameAr).contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.number.toString() == q
        }
    }

    val juzEntries = remember(surahs) {
        if (surahs.isEmpty()) emptyList()
        else (1..30).mapNotNull { juzNum ->
            var found: Pair<QuranSurah, QuranSurahAyah>? = null
            for (s in surahs) {
                val ay = s.ayahs.firstOrNull { it.juz == juzNum }
                if (ay != null) {
                    found = s to ay
                    break
                }
            }
            found?.let { Triple(juzNum, it.first, it.second) }
        }
    }

    val isFriday = remember { repo.isFriday() }
    val khatmaPct = (bookmark.page.toFloat() / 604f).coerceIn(0f, 1f)
    val khatmaPctStr = CountdownCalculator.applyNumeralStyle("${(khatmaPct * 100).toInt()}%", config.numeralStyle)
    val pageStr = CountdownCalculator.applyNumeralStyle(bookmark.page.toString(), config.numeralStyle)
    val totalPageStr = CountdownCalculator.applyNumeralStyle("604", config.numeralStyle)
    val estDaysStr = CountdownCalculator.applyNumeralStyle(repo.estimatedDaysRemaining().toString(), config.numeralStyle)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(palette.bgTop), Color(palette.bgBottom))))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                val rect = RectF(0f, 0f, size.width, size.height)
                ThemeArtworkRenderer.drawSurfaceFinish(
                    canvas.nativeCanvas, rect, config.surfaceFinish, palette,
                    config.customAccentArgb ?: palette.defaultAccent, density
                )
                ThemeArtworkRenderer.drawLivingMotif(
                    context, canvas.nativeCanvas, rect, config, palette,
                    config.customAccentArgb ?: palette.defaultAccent, khatmaPct, density,
                    categoryWorld = ThemeArtworkRenderer.CategoryWorld.QURAN
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            var showQuranStats by remember { mutableStateOf(false) }
            val quranStreak = remember(wirdDoneToday, pagesToday, showQuranStats) {
                app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                    .computeSnapshot(app.miad.countdown.data.HabitTrack.QURAN).currentStreak
            }
            if (showQuranStats) {
                StreakStatsSheetDialog(
                    track = app.miad.countdown.data.HabitTrack.QURAN,
                    config = config,
                    accent = accent,
                    onDismiss = { showQuranStats = false }
                )
            }

            // Scroll-reactive frosted top header
            MiadScrollAwareHeader(
                isScrolled = isScrolled,
                isLight = palette.isLight
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val headerLabel = if (isScrolled) {
                        if (isArabic) "القرآن والورد · $khatmaPctStr" else "Quran & Wird · $khatmaPctStr"
                    } else {
                        if (isArabic) "القرآن والورد" else "Quran & Wird"
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(cardBg)
                            .border(1.dp, defaultSpecular, RoundedCornerShape(100.dp))
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Text(
                            text = headerLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StreakBadgePill(
                            streakCount = quranStreak,
                            config = config,
                            accent = accent,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            primaryText = primaryText,
                            onClick = { showQuranStats = true }
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(cardBg)
                                .border(1.dp, defaultSpecular, CircleShape)
                                .miadPressable(scaleDown = 0.92f) {
                                    showWirdDialog = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = "Wird Settings", tint = primaryText, modifier = Modifier.size(17.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(cardBg)
                                .border(1.dp, defaultSpecular, CircleShape)
                                .miadPressable(scaleDown = 0.92f) {
                                    onOpenStudio()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Quran Studio", tint = primaryText, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
                return@Column
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Daily Wird & Khatma Hero Card
                item(key = "wird_hero") {
                    MiadGlassCard(
                        isLight = palette.isLight,
                        cornerRadius = 22.dp,
                        accentBorder = if (wirdDoneToday) accent else null,
                        contentPaddingHorizontal = 16.dp,
                        contentPaddingVertical = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (isArabic) "موضع الورد · ${bookmark.surahNameAr}" else "Wird Position · ${bookmark.surahNameEn}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = primaryText
                                    )
                                    val ayStr = CountdownCalculator.applyNumeralStyle(bookmark.ayahNumber.toString(), config.numeralStyle)
                                    val wirdStartP = bookmark.page.coerceIn(1, QuranRepository.TOTAL_PAGES)
                                    val wirdEndP = (wirdStartP + wirdConfig.dailyPagesGoal - 1).coerceAtMost(QuranRepository.TOTAL_PAGES)
                                    val wirdRangeStr = CountdownCalculator.applyNumeralStyle("$wirdStartP–$wirdEndP", config.numeralStyle)
                                    Text(
                                        text = if (isArabic) {
                                            "آية $ayStr · ورد اليوم: ص $wirdRangeStr · باقي ~$estDaysStr يوم للختمة"
                                        } else {
                                            "Ayah $ayStr · Today: p.$wirdRangeStr · ~$estDaysStr days to Khatma"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondaryText
                                    )
                                }
                                AnimatedNumberText(
                                    text = khatmaPctStr,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent
                                )
                            }

                            // Sleek Khatma progress bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(primaryText.copy(alpha = 0.14f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(khatmaPct.coerceAtLeast(0.02f))
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(accent)
                                )
                            }

                            var showKhatmDua by remember { mutableStateOf(false) }
                            if (showKhatmDua) {
                                MiadStudioDialog(
                                    title = if (isArabic) "دعاء ختم القرآن الكريم" else "Du'a for Completing the Quran",
                                    isArabic = isArabic,
                                    onDismiss = { showKhatmDua = false },
                                    footer = {
                                        MiadStudioPrimaryButton(
                                            label = if (isArabic) "آمين" else "Ameen",
                                            onClick = { showKhatmDua = false },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 320.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "اللَّهُمَّ ارْحَمْنِي بِالْقُرْآنِ وَاجْعَلْهُ لِي إِمَامًا وَنُورًا وَهُدًى وَرَحْمَةً، اللَّهُمَّ ذَكِّرْنِي مِنْهُ مَا نَسِيتُ وَعَلِّمْنِي مِنْهُ مَا جَهِلْتُ وَارْزُقْنِي تِلَاوَتَهُ آنَاءَ اللَّيْلِ وَأَطْرَافَ النَّهَارِ وَاجْعَلْهُ لِي حُجَّةً يَا رَبَّ الْعَالَمِينَ.",
                                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 30.sp),
                                            color = MiadStudioInk
                                        )
                                        Text(
                                            text = "اللَّهُمَّ أَصْلِحْ لِي دِينِي الَّذِي هُوَ عِصْمَةُ أَمْرِي، وَأَصْلِحْ لِي دُنْيَايَ الَّتِي فِيهَا مَعَاشِي، وَأَصْلِحْ لِي آخِرَتِي الَّتِي فِيهَا مَعَادِي، وَاجْعَلِ الْحَيَاةَ زِيَادَةً لِي فِي كُلِّ خَيْرٍ، وَاجْعَلِ الْمَوْتَ رَاحَةً لِي مِنْ كُلِّ شَرٍّ.",
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 28.sp),
                                            color = Color(0xFFCBD5E1)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "صفحة $pageStr من $totalPageStr" else "Page $pageStr / $totalPageStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val archiveCountStr = CountdownCalculator.applyNumeralStyle(
                                        khatmaArchive.size.toString(),
                                        config.numeralStyle
                                    )
                                    Text(
                                        text = if (isArabic) "سجل الختمات ($archiveCountStr)" else "Archive ($archiveCountStr)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = accent,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(accent.copy(alpha = 0.14f))
                                            .border(0.8.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(100.dp))
                                            .miadPressable(scaleDown = 0.95f) { showKhatmaArchive = true }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = if (isArabic) "دعاء ختم القرآن ›" else "Khatm Du'a ›",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = accent,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .miadPressable(scaleDown = 0.95f) { showKhatmDua = true }
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(accent.copy(alpha = 0.24f))
                                        .border(1.dp, accentSpecular, RoundedCornerShape(100.dp))
                                        .miadPressable(scaleDown = 0.96f) {
                                            isWirdSession = true
                                            activeSurah = surahs.firstOrNull { it.number == bookmark.surahNumber }
                                            activeScrollAyah = bookmark.ayahNumber
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isArabic) "متابعة الورد" else "Resume Wird",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = primaryText
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (wirdDoneToday) Color(0x284ADE80) else cardBg)
                                        .border(
                                            1.dp,
                                            if (wirdDoneToday) {
                                                quranSpecularBorder(palette.isLight, Color(0xFF4ADE80))
                                            } else {
                                                defaultSpecular
                                            },
                                            RoundedCornerShape(100.dp)
                                        )
                                        .miadPressable(
                                            scaleDown = 0.96f,
                                            hapticType = HapticFeedbackType.LongPress
                                        ) {
                                            wirdDoneToday = repo.toggleWirdCompletedToday()
                                            MiadQuranWirdWidgetProvider.updateAllWidgets(context)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (wirdDoneToday) {
                                            if (isArabic) "تم الورد ✓" else "Done ✓"
                                        } else {
                                            if (isArabic) "أتممت وردي" else "Mark Done"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (wirdDoneToday) Color(0xFF4ADE80) else primaryText
                                    )
                                }
                            }

                            // Separate Last Free Read resume strip (never mixes with Daily Wird!)
                            val freeBm = freeReadBookmark
                            if (freeBm != null && freeBm.page != bookmark.page) {
                                val freePageStr = CountdownCalculator.applyNumeralStyle(freeBm.page.toString(), config.numeralStyle)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(primaryText.copy(alpha = 0.06f))
                                        .border(1.dp, defaultSpecular, RoundedCornerShape(14.dp))
                                        .miadPressable(scaleDown = 0.98f) {
                                            isWirdSession = false
                                            activePageOverride = freeBm.page
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isArabic) {
                                            "قراءة حرة · ${freeBm.surahNameAr} · ص $freePageStr"
                                        } else {
                                            "Free Read · ${freeBm.surahNameEn} · p.$freePageStr"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (isArabic) "متابعة ›" else "Resume ›",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Merged Compact Horizontal Quick-Bar (Friday Al-Kahf + Saved Bookmarks + Quick Surahs)
                item(key = "quick_bar") {
                    val quickList = listOf(
                        18 to (if (isArabic) "الكهف" else "Al-Kahf"),
                        67 to (if (isArabic) "الملك" else "Al-Mulk"),
                        36 to (if (isArabic) "يس" else "Ya-Sin"),
                        56 to (if (isArabic) "الواقعة" else "Al-Waqi'ah"),
                        55 to (if (isArabic) "الرحمن" else "Ar-Rahman"),
                        2 to (if (isArabic) "البقرة" else "Al-Baqarah")
                    )
                    val fridayTint = if (palette.isLight) Color(0xFFB45309) else Color(0xFFFDE68A)
                    val fridayBorder = remember(palette.isLight) {
                        quranSpecularBorder(palette.isLight, Color(0xFFF59E0B))
                    }
                    val bookmarkBorder = remember(palette.isLight) {
                        quranSpecularBorder(palette.isLight, Color(0xFFEF5350))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isFriday) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0x28F59E0B))
                                    .border(1.dp, fridayBorder, RoundedCornerShape(100.dp))
                                    .miadPressable(scaleDown = 0.94f) {
                                        isWirdSession = false
                                        activeSurah = surahs.firstOrNull { it.number == 18 }
                                        activeScrollAyah = 1
                                    }
                                    .padding(horizontal = 13.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = fridayTint,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isArabic) "نور الجمعة · الكهف" else "Friday · Al-Kahf",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = fridayTint
                                )
                            }
                        }

                        savedBookmarks.take(8).forEach { bm ->
                            val bmPageStr = CountdownCalculator.applyNumeralStyle(bm.page.toString(), config.numeralStyle)
                            val bmLabel = if (isArabic) {
                                "${bm.surahNameAr.removePrefix("سُورَةُ ").trim()} · ص $bmPageStr"
                            } else {
                                "${bm.surahNameEn} · p.$bmPageStr"
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0x24C62828))
                                    .border(1.dp, bookmarkBorder, RoundedCornerShape(100.dp))
                                    .miadPressable(scaleDown = 0.94f) {
                                        isWirdSession = false
                                        activePageOverride = bm.page
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = Color(0xFFEF5350),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = bmLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = primaryText
                                )
                            }
                        }

                        quickList.filterNot { isFriday && it.first == 18 }.forEach { (num, label) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(cardBg)
                                    .border(1.dp, defaultSpecular, RoundedCornerShape(100.dp))
                                    .miadPressable(scaleDown = 0.94f) {
                                        isWirdSession = false
                                        activeSurah = surahs.firstOrNull { it.number == num }
                                        activeScrollAyah = 1
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primaryText
                                )
                            }
                        }
                    }
                }

                // 3. Offline Madinah Mushaf 604-page pack download strip (hidden once fully cached)
                if (!downloadState.isFullyOffline) {
                    item(key = "offline_download") {
                        val cachedStr = CountdownCalculator.applyNumeralStyle(downloadState.cachedCount.toString(), config.numeralStyle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(cardBg)
                                .border(
                                    1.dp,
                                    if (downloadState.isDownloading) accentSpecular else defaultSpecular,
                                    RoundedCornerShape(22.dp)
                                )
                                .miadPressable(scaleDown = 0.98f) {
                                    if (downloadState.isDownloading) {
                                        fontManager.cancelDownloadAll()
                                    } else {
                                        fontManager.startDownloadAll()
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (downloadState.isDownloading) {
                                        if (isArabic) "جاري تحميل صفحات المصحف ($cachedStr / $totalPageStr) · اضغط للإيقاف"
                                        else "Downloading Mushaf ($cachedStr / $totalPageStr) · Tap to stop"
                                    } else {
                                        if (isArabic) "تحميل المصحف كاملاً للأوفلاين ($cachedStr / $totalPageStr)"
                                        else "Download Full 604-Page Mushaf ($cachedStr / $totalPageStr)"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (downloadState.isDownloading) {
                                    LinearProgressIndicator(
                                        progress = { downloadState.progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(100.dp)),
                                        color = accent,
                                        trackColor = primaryText.copy(alpha = 0.14f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Offline Search Box (Surah name OR full-text Ayah search)
                item(key = "search_box") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (isArabic) "ابحث باسم السورة أو بأي آية (بدون إنترنت)..." else "Search Surah or any Ayah (offline)...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryText
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .miadPressable(scaleDown = 0.90f) { searchQuery = "" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = secondaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = cardBorder,
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            focusedContainerColor = cardBg,
                            unfocusedContainerColor = cardBg
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Show offline Ayah search hits when searching
                if (ayahSearchHits.isNotEmpty()) {
                    item(key = "ayah_hits_header") {
                        Text(
                            text = if (isArabic) "نتائج في الآيات" else "Matching Ayahs",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                    items(ayahSearchHits, key = { "hit_${it.surahNumber}_${it.ayahNumber}" }) { hit ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(cardBg)
                                .border(1.dp, defaultSpecular, RoundedCornerShape(22.dp))
                                .miadPressable(scaleDown = 0.98f) {
                                    isWirdSession = false
                                    activeSurah = surahs.firstOrNull { it.number == hit.surahNumber }
                                    activeScrollAyah = hit.ayahNumber
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = hit.text,
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
                                color = primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val ayStr = CountdownCalculator.applyNumeralStyle(hit.ayahNumber.toString(), config.numeralStyle)
                            Text(
                                text = if (isArabic) "${hit.surahNameAr} · آية $ayStr" else "${hit.surahNameEn} · Ayah $ayStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }

                // 5. Segmented Switch: Surahs | Juz
                item(key = "tab_switch") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(100.dp))
                            .background(cardBg)
                            .border(1.dp, defaultSpecular, RoundedCornerShape(100.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            0 to (if (isArabic) "السور (١١٤)" else "Surahs (114)"),
                            1 to (if (isArabic) "الأجزاء (٣٠)" else "Juz (30)")
                        ).forEach { (idx, label) ->
                            val selected = listTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
                                    .then(
                                        if (selected) {
                                            Modifier.border(1.dp, accentSpecular, RoundedCornerShape(100.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .miadPressable(scaleDown = 0.97f) {
                                        listTab = idx
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) primaryText else secondaryText
                                )
                            }
                        }
                    }
                }

                // 6. Animated Surahs | Juz Directory
                item(key = "surah_juz_content") {
                    AnimatedContent(
                        targetState = listTab,
                        transitionSpec = {
                            (fadeIn(tween(220)) togetherWith fadeOut(tween(220)))
                                .using(SizeTransform(clip = false) { _, _ -> snap() })
                        },
                        label = "quran_surah_juz_tabs"
                    ) { tab ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (tab == 0) {
                                filteredSurahs.forEach { surah ->
                                    key(surah.number) {
                                        val sNum = CountdownCalculator.applyNumeralStyle(surah.number.toString(), config.numeralStyle)
                                        val ayCount = CountdownCalculator.applyNumeralStyle(surah.ayahs.size.toString(), config.numeralStyle)
                                        val pStart = CountdownCalculator.applyNumeralStyle(surah.startPage.toString(), config.numeralStyle)
                                        val revLabel = if (surah.isMeccan) {
                                            if (isArabic) "مكية" else "Meccan"
                                        } else {
                                            if (isArabic) "مدنية" else "Medinan"
                                        }
                                        val isCurrentWirdSurah = bookmark.surahNumber == surah.number
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(cardBg)
                                                .border(
                                                    1.dp,
                                                    if (isCurrentWirdSurah) accentSpecular else defaultSpecular,
                                                    RoundedCornerShape(22.dp)
                                                )
                                                .miadPressable(scaleDown = 0.98f) {
                                                    isWirdSession = false
                                                    activeSurah = surah
                                                    activeScrollAyah = if (isCurrentWirdSurah) bookmark.ayahNumber else 1
                                                }
                                                .padding(horizontal = 16.dp, vertical = 13.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = sNum,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = accent
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isArabic) surah.nameAr else surah.nameEn,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = primaryText
                                                )
                                                Text(
                                                    text = if (isArabic) "$revLabel · $ayCount آية · ص $pStart" else "$revLabel · $ayCount ayahs · p.$pStart",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = secondaryText
                                                )
                                            }
                                            if (isCurrentWirdSurah) {
                                                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            } else {
                                juzEntries.forEach { (juzNum, s, ay) ->
                                    key(juzNum) {
                                        val jStr = CountdownCalculator.applyNumeralStyle(juzNum.toString(), config.numeralStyle)
                                        val pStr = CountdownCalculator.applyNumeralStyle(ay.page.toString(), config.numeralStyle)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(cardBg)
                                                .border(1.dp, defaultSpecular, RoundedCornerShape(22.dp))
                                                .miadPressable(scaleDown = 0.98f) {
                                                    isWirdSession = false
                                                    activeSurah = s
                                                    activeScrollAyah = ay.numberInSurah
                                                }
                                                .padding(horizontal = 18.dp, vertical = 15.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isArabic) "الجزء $jStr" else "Juz $jStr",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = primaryText
                                            )
                                            Text(
                                                text = if (isArabic) "${s.nameAr} · ص $pStr" else "${s.nameEn} · p.$pStr",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent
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

        // Daily Wird & Reminder Settings Dialog
        if (showWirdDialog) {
            MiadStudioDialog(
                title = if (isArabic) "إعدادات الورد والتذكير" else "Daily Wird Settings",
                isArabic = isArabic,
                onDismiss = { showWirdDialog = false },
                footer = {
                    MiadStudioPrimaryButton(
                        label = if (isArabic) "تم" else "Done",
                        onClick = { showWirdDialog = false },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            ) {
                val goalStr = CountdownCalculator.applyNumeralStyle(wirdConfig.dailyPagesGoal.toString(), config.numeralStyle)
                MiadStudioSectionLabel(
                    if (isArabic) "هدف الورد اليومي: $goalStr صفحات" else "Daily Goal: $goalStr pages"
                )
                MiadGoldSlider(
                    value = wirdConfig.dailyPagesGoal.toFloat(),
                    onValueChange = { v ->
                        val next = wirdConfig.copy(dailyPagesGoal = v.toInt().coerceIn(1, 20))
                        wirdConfig = next
                        repo.saveConfig(next)
                    },
                    valueRange = 1f..20f,
                    steps = 18
                )
                MiadStudioToggleRow(
                    title = if (isArabic) "تذكير هادئ إذا لم أقرأ وردي" else "Gentle daily unread Wird nudge",
                    subtitle = repo.formatAdaptiveWirdTimeLabel(isArabic, config.numeralStyle),
                    checked = wirdConfig.dailyWirdReminderEnabled,
                    onCheckedChange = { checked ->
                        val next = wirdConfig.copy(dailyWirdReminderEnabled = checked)
                        wirdConfig = next
                        repo.saveConfig(next)
                        CompanionAlertScheduler.rescheduleAll(context)
                    }
                )
                MiadStudioToggleRow(
                    title = if (isArabic) "تذكير سورة الكهف يوم الجمعة" else "Friday Surah Al-Kahf reminder",
                    checked = wirdConfig.fridayKahfReminderEnabled,
                    onCheckedChange = { checked ->
                        val next = wirdConfig.copy(fridayKahfReminderEnabled = checked)
                        wirdConfig = next
                        repo.saveConfig(next)
                        CompanionAlertScheduler.rescheduleAll(context)
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiadStudioSecondaryButton(
                        label = if (isArabic) "تجربة الورد ▶" else "Test Wird ▶",
                        onClick = {
                            val ok = app.miad.countdown.receiver.CompanionAlertReceiver.sendTestNotification(
                                context,
                                CompanionAlertScheduler.KIND_QURAN_WIRD
                            )
                            Toast.makeText(
                                context,
                                if (ok) {
                                    if (isArabic) "تم إرسال إشعار تجريبي للورد ✓" else "Test Wird alert sent ✓"
                                } else {
                                    if (isArabic) "فعّل إذن الإشعارات أولاً" else "Enable notification permission first"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MiadStudioSecondaryButton(
                        label = if (isArabic) "تجربة الكهف ▶" else "Test Kahf ▶",
                        onClick = {
                            val ok = app.miad.countdown.receiver.CompanionAlertReceiver.sendTestNotification(
                                context,
                                CompanionAlertScheduler.KIND_FRIDAY_KAHF
                            )
                            Toast.makeText(
                                context,
                                if (ok) {
                                    if (isArabic) "تم إرسال إشعار تجريبي لسورة الكهف ✓" else "Test Al-Kahf alert sent ✓"
                                } else {
                                    if (isArabic) "فعّل إذن الإشعارات أولاً" else "Enable notification permission first"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Khatma Archive & Certificates Dialog (Obsidian + Gold MiadStudioDialog)
        if (showKhatmaArchive) {
            val hijriOffset = remember {
                runCatching { PrayerRepository.getInstance(context).readConfig().hijriOffsetDays }.getOrDefault(0)
            }
            val startHijri = remember(showKhatmaArchive, bookmark.page) { repo.readCurrentKhatmaStartHijriAr() }
            val archiveCountStr = CountdownCalculator.applyNumeralStyle(
                khatmaArchive.size.toString(),
                config.numeralStyle
            )
            MiadStudioDialog(
                title = if (isArabic) "سجل الختمات" else "Khatma Archive",
                subtitle = if (khatmaArchive.isNotEmpty()) {
                    if (isArabic) "أتممت $archiveCountStr ختمة بحمد الله" else "$archiveCountStr completed Khatmas"
                } else {
                    if (isArabic) "وثّق ختماتك للقرآن الكريم وشارك شهادتك" else "Track your completed Khatmas & share certificates"
                },
                isArabic = isArabic,
                onDismiss = { showKhatmaArchive = false },
                footer = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiadStudioPrimaryButton(
                            label = if (isArabic) "أتممت ختمة جديدة ✨" else "Complete New Khatma ✨",
                            onClick = {
                                val logged = repo.recordCompletedKhatma(hijriOffsetDays = hijriOffset)
                                khatmaArchive = repo.readKhatmaArchive()
                                wirdDoneToday = repo.isWirdCompletedToday()
                                MiadQuranWirdWidgetProvider.updateAllWidgets(context)
                                showKhatmaArchive = false
                                newlyLoggedKhatma = logged
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (khatmaArchive.isNotEmpty()) {
                            val latest = khatmaArchive.first()
                            MiadStudioSecondaryButton(
                                label = if (isArabic) "مشاركة شهادة آخر ختمة" else "Share Latest Certificate",
                                icon = Icons.Rounded.Share,
                                onClick = {
                                    showKhatmaArchive = false
                                    openKhatmaCertificatePreview(latest, config, hijriOffset)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            ) {
                if (!startHijri.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MiadStudioGold.copy(alpha = 0.12f))
                            .border(1.dp, MiadStudioGold.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabic) "الختمة الحالية بدأت في $startHijri" else "Current Khatma started $startHijri",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MiadStudioGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = khatmaPctStr,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MiadStudioInk
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (khatmaArchive.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MiadStudioCard)
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 16.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "✨",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = if (isArabic) "لم تُسجَّل ختمة بعد" else "No completed Khatmas yet",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MiadStudioInk
                            )
                            Text(
                                text = if (isArabic) {
                                    "واصل وردك اليومي وعند إتمام المصحف سجّل ختمتك واحفظ شهادتها."
                                } else {
                                    "Keep up your daily Wird and log your Khatma upon completion to save a shareable certificate."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MiadStudioMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        khatmaArchive.forEach { rec ->
                            val numStr = CountdownCalculator.applyNumeralStyle(
                                rec.number.toString(),
                                config.numeralStyle
                            )
                            val dateLine = if (isArabic) {
                                if (rec.startedHijriAr.isNotBlank() && rec.startedHijriAr != rec.finishedHijriAr) {
                                    "من ${rec.startedHijriAr} إلى ${rec.finishedHijriAr}"
                                } else {
                                    rec.finishedHijriAr
                                }
                            } else {
                                val finishedEn = if (rec.finishedEpochMillis > 0L) {
                                    HijriCalendarHelper.formatHijriEn(rec.finishedEpochMillis, hijriOffset)
                                } else {
                                    rec.finishedHijriAr
                                }
                                "Completed $finishedEn"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MiadStudioCard)
                                    .border(1.dp, MiadStudioGold.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MiadStudioGold.copy(alpha = 0.18f))
                                            .border(1.dp, MiadStudioGold.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = numStr,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MiadStudioGold
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (isArabic) "الختمة رقم $numStr" else "Khatma #$numStr",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MiadStudioInk
                                        )
                                        Text(
                                            text = dateLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MiadStudioMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MiadStudioGold.copy(alpha = 0.16f))
                                        .border(1.dp, MiadStudioGold.copy(alpha = 0.42f), CircleShape)
                                        .clickable {
                                            showKhatmaArchive = false
                                            openKhatmaCertificatePreview(rec, config, hijriOffset)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Share,
                                        contentDescription = if (isArabic) "مشاركة الشهادة" else "Share Certificate",
                                        tint = MiadStudioGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Celebration & Restart Dialog immediately after logging a new Khatma
        val celebrated = newlyLoggedKhatma
        if (celebrated != null) {
            val hijriOffset = remember {
                runCatching { PrayerRepository.getInstance(context).readConfig().hijriOffsetDays }.getOrDefault(0)
            }
            val numStr = CountdownCalculator.applyNumeralStyle(celebrated.number.toString(), config.numeralStyle)
            MiadStudioDialog(
                title = if (isArabic) "تقبّل الله ختمتك! ✨" else "Khatma Logged! ✨",
                subtitle = if (isArabic) "تم تسجيل الختمة رقم $numStr في سجلك (${celebrated.finishedHijriAr})"
                else "Khatma #$numStr saved to your archive",
                isArabic = isArabic,
                onDismiss = { newlyLoggedKhatma = null },
                footer = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiadStudioPrimaryButton(
                            label = if (isArabic) "مشاركة شهادة الختمة" else "Share Khatma Certificate",
                            icon = Icons.Rounded.Share,
                            onClick = {
                                newlyLoggedKhatma = null
                                openKhatmaCertificatePreview(celebrated, config, hijriOffset)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiadStudioSecondaryButton(
                                label = if (isArabic) "بدء ختمة من الفاتحة" else "Restart Page 1",
                                onClick = {
                                    repo.resetWirdToStart()
                                    bookmark = repo.readBookmark()
                                    MiadQuranWirdWidgetProvider.updateAllWidgets(context)
                                    newlyLoggedKhatma = null
                                    Toast.makeText(
                                        context,
                                        if (isArabic) "تم تصفير الورد لبداية الفاتحة — تقبّل الله ✓"
                                        else "Wird reset to Al-Fatihah (Page 1) ✓",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.weight(1.2f)
                            )
                            MiadStudioSecondaryButton(
                                label = if (isArabic) "لاحقاً" else "Later",
                                onClick = { newlyLoggedKhatma = null },
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }
                }
            ) {
                Text(
                    text = if (isArabic) {
                        "الحمد لله الذي بنعمته تتم الصالحات. هل ترغب في بدء ختمة جديدة من سورة الفاتحة ومشاركة شهادة ختمتك؟"
                    } else {
                        "Alhamdulillah! Would you like to share your Khatma certificate and reset your Wird bookmark to Al-Fatihah for a fresh Khatma?"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                    color = Color(0xFFD5DCE8)
                )
            }
        }

        // Persistent Floating Audio Mini-Player when reciting outside MushafReaderScreen
        val miniAudio by app.miad.countdown.data.QuranAudioEngine.state.collectAsState()
        if (miniAudio.isActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 96.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xEE101524))
                    .border(1.dp, accentSpecular, RoundedCornerShape(22.dp))
                    .miadPressable(scaleDown = 0.98f) {
                        activePageOverride = miniAudio.pageNumber.coerceIn(1, 604)
                    }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "سورة ${miniAudio.surahNameAr} · آية ${CountdownCalculator.applyNumeralStyle(miniAudio.ayahNumber.toString(), config.numeralStyle)}"
                        else "Surah ${miniAudio.surahNameEn} · Ayah ${miniAudio.ayahNumber}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF8F1E3),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isArabic) miniAudio.reciter.nameAr else miniAudio.reciter.nameEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .miadPressable(scaleDown = 0.92f) {
                                app.miad.countdown.data.QuranAudioEngine.togglePlayPause(context)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (miniAudio.isPlaying) "❚❚" else "▶",
                            color = Color(0xFF0E1117),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .miadPressable(scaleDown = 0.92f) {
                                app.miad.countdown.data.QuranAudioEngine.stopAndClose(context)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

internal fun openKhatmaCertificatePreview(
    record: KhatmaRecord,
    config: MiadConfig,
    hijriOffsetDays: Int = 0
) {
    val isAr = config.isArabic
    val numStr = CountdownCalculator.applyNumeralStyle(record.number.toString(), config.numeralStyle)
    val bodyText = if (isAr) {
        "الحمد لله الذي بنعمته تتم الصالحات\nأتممت بفضل الله الختمة رقم $numStr للقرآن الكريم"
    } else {
        "Alhamdulillah — By the grace of Allah,\nCompleted Khatma #$numStr of the Noble Quran"
    }
    val reference = if (isAr) {
        if (record.startedHijriAr.isNotBlank() && record.startedHijriAr != record.finishedHijriAr) {
            "من ${record.startedHijriAr}  ·  إلى ${record.finishedHijriAr}"
        } else {
            "بتاريخ ${record.finishedHijriAr}"
        }
    } else {
        val finishedEn = if (record.finishedEpochMillis > 0L) {
            HijriCalendarHelper.formatHijriEn(record.finishedEpochMillis, hijriOffsetDays)
        } else {
            record.finishedHijriAr
        }
        "Completed on $finishedEn"
    }
    val footnote = if (isAr) {
        "«اللَّهُمَّ ارْحَمْنِي بِالْقُرْآنِ وَاجْعَلْهُ لِي إِمَامًا وَنُورًا وَهُدًى وَرَحْمَةً»"
    } else {
        "“O Allah, have mercy on me through the Quran and make it my guide, light, and mercy.”"
    }
    PosterCardExporter.openEditorialPreview(
        fileName = "miad_khatma_certificate_${record.number}.png",
        chooserTitle = if (isAr) "مشاركة شهادة ختم القرآن" else "Share Khatma Certificate",
        eyebrow = if (isAr) "شَهَادَةُ خَتْمِ الْقُرْآنِ الْكَرِيمِ ✨" else "QURAN KHATMA CERTIFICATE ✨",
        bodyText = bodyText,
        reference = reference,
        footnote = footnote,
        footerBrand = if (isAr) "ميعاد · سجل الختمات" else "MIAD · KHATMA ARCHIVE",
        isArabic = isAr,
        bodyFontSize = 48f
    )
}

private fun quranSpecularBorder(isLight: Boolean, accentColor: Color? = null): Brush {
    val topEdge = accentColor?.copy(alpha = 0.58f)
        ?: if (isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)
    val bottomEdge = accentColor?.copy(alpha = 0.20f)
        ?: if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.06f)
    return Brush.verticalGradient(listOf(topEdge, bottomEdge))
}
