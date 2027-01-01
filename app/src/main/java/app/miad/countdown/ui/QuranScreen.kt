package app.miad.countdown.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.RectF
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.CloudDone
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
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
    onReadingModeChanged: (Boolean) -> Unit = {},
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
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
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onReadingModeChanged(false) }
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { repo.loadSurahs() }
        surahs = loaded
        loading = false
        if (openSurahRequest in 1..114) {
            isWirdSession = (openSurahRequest == bookmark.surahNumber)
            activeSurah = loaded.firstOrNull { it.number == openSurahRequest }
            activeScrollAyah = openAyahRequest.coerceAtLeast(1)
        }
    }

    LaunchedEffect(openSurahRequest, openAyahRequest, surahs) {
        if (openSurahRequest in 1..114 && surahs.isNotEmpty()) {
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
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.62f) else Color(0xFF0A0D16).copy(alpha = 0.56f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)

    val filteredSurahs = remember(surahs, searchQuery) {
        val q = QuranRepository.normalizeArabic(searchQuery)
        if (q.isEmpty()) surahs
        else surahs.filter {
            QuranRepository.normalizeArabic(it.nameAr).contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.number.toString() == q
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

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isArabic) "القرآن والورد" else "Quran & Wird",
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showWirdDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = "Wird Settings", tint = primaryText, modifier = Modifier.size(16.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenStudio()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Quran Studio", tint = primaryText, modifier = Modifier.size(16.dp))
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Daily Wird & Khatma Hero Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(cardBg)
                            .border(1.dp, if (wirdDoneToday) accent.copy(alpha = 0.7f) else cardBorder, RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                            Text(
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
                                color = secondaryText
                            )
                            Text(
                                text = if (isArabic) "دعاء ختم القرآن ›" else "Khatm Du'a ›",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .clickable { showKhatmDua = true }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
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
                                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(100.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                        if (wirdDoneToday) Color(0x884ADE80) else cardBorder,
                                        RoundedCornerShape(100.dp)
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(primaryText.copy(alpha = 0.06f))
                                    .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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

                // 1b. Offline Madinah Mushaf 604-page pack download strip
                item {
                    val cachedStr = CountdownCalculator.applyNumeralStyle(downloadState.cachedCount.toString(), config.numeralStyle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(
                                1.dp,
                                if (downloadState.isFullyOffline) Color(0x664ADE80) else cardBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                when {
                                    downloadState.isFullyOffline -> {
                                        Toast.makeText(
                                            context,
                                            if (isArabic) "مصحف المدينة محفوظ كاملاً أوفلاين (٦٠٤ صفحة) ✓"
                                            else "Full 604-page Madinah Mushaf cached offline ✓",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    downloadState.isDownloading -> fontManager.cancelDownloadAll()
                                    else -> fontManager.startDownloadAll()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (downloadState.isFullyOffline) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = if (downloadState.isFullyOffline) Color(0xFF4ADE80) else accent,
                            modifier = Modifier.size(19.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = when {
                                    downloadState.isFullyOffline ->
                                        if (isArabic) "مصحف المدينة متاح أوفلاين بالكامل ✓" else "Full Madinah Mushaf Offline ✓"
                                    downloadState.isDownloading ->
                                        if (isArabic) "جاري تحميل صفحات المصحف ($cachedStr / $totalPageStr) · اضغط للإيقاف"
                                        else "Downloading Mushaf ($cachedStr / $totalPageStr) · Tap to stop"
                                    else ->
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

                // 1c. Saved Bookmarks quick jump chips
                if (savedBookmarks.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            savedBookmarks.take(8).forEach { bm ->
                                val bmPageStr = CountdownCalculator.applyNumeralStyle(bm.page.toString(), config.numeralStyle)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(Color(0x28C62828))
                                        .border(1.dp, Color(0x66EF5350), RoundedCornerShape(100.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            activePageOverride = bm.page
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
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
                                        text = "${bm.surahNameAr.removePrefix("سُورَةُ ").trim()} · ص $bmPageStr",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = primaryText
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Friday Surah Al-Kahf Banner
                if (isFriday) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0x28F59E0B))
                                .border(1.dp, Color(0x77F59E0B), RoundedCornerShape(18.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeSurah = surahs.firstOrNull { it.number == 18 }
                                    activeScrollAyah = 1
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isArabic) "نور الجمعة · سورة الكهف" else "Friday Light · Surah Al-Kahf",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFFDE68A)
                                )
                                Text(
                                    text = if (isArabic) "اضغط لفتح سورة الكهف مباشرة" else "Tap to open Surah Al-Kahf",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primaryText.copy(alpha = 0.8f)
                                )
                            }
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Color(0xFFFDE68A))
                        }
                    }
                }

                // 3. Quick-Access Surah Chips
                item {
                    val quickList = listOf(
                        18 to (if (isArabic) "الكهف" else "Al-Kahf"),
                        67 to (if (isArabic) "الملك" else "Al-Mulk"),
                        36 to (if (isArabic) "يس" else "Ya-Sin"),
                        56 to (if (isArabic) "الواقعة" else "Al-Waqi'ah"),
                        55 to (if (isArabic) "الرحمن" else "Ar-Rahman"),
                        2 to (if (isArabic) "البقرة" else "Al-Baqarah")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickList.forEach { (num, label) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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

                // 4. Offline Search Box (Surah name OR full-text Ayah search)
                item {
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
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = secondaryText,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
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
                    item {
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
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeSurah = surahs.firstOrNull { it.number == hit.surahNumber }
                                    activeScrollAyah = hit.ayahNumber
                                }
                                .padding(14.dp),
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
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(100.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(100.dp))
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
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        listTab = idx
                                    }
                                    .padding(vertical = 7.dp),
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

                if (listTab == 0) {
                    items(filteredSurahs, key = { "s_${it.number}" }) { surah ->
                        val sNum = CountdownCalculator.applyNumeralStyle(surah.number.toString(), config.numeralStyle)
                        val ayCount = CountdownCalculator.applyNumeralStyle(surah.ayahs.size.toString(), config.numeralStyle)
                        val pStart = CountdownCalculator.applyNumeralStyle(surah.startPage.toString(), config.numeralStyle)
                        val revLabel = if (surah.isMeccan) {
                            if (isArabic) "مكية" else "Meccan"
                        } else {
                            if (isArabic) "مدنية" else "Medinan"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, if (bookmark.surahNumber == surah.number) accent.copy(alpha = 0.55f) else cardBorder, RoundedCornerShape(16.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeSurah = surah
                                    activeScrollAyah = if (bookmark.surahNumber == surah.number) bookmark.ayahNumber else 1
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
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
                            if (bookmark.surahNumber == surah.number) {
                                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                } else {
                    items((1..30).toList(), key = { "j_$it" }) { juzNum ->
                        val startMatch = remember(surahs, juzNum) {
                            var found: Pair<QuranSurah, QuranSurahAyah>? = null
                            for (s in surahs) {
                                val ay = s.ayahs.firstOrNull { it.juz == juzNum }
                                if (ay != null) {
                                    found = s to ay
                                    break
                                }
                            }
                            found
                        }
                        if (startMatch != null) {
                            val (s, ay) = startMatch
                            val jStr = CountdownCalculator.applyNumeralStyle(juzNum.toString(), config.numeralStyle)
                            val pStr = CountdownCalculator.applyNumeralStyle(ay.page.toString(), config.numeralStyle)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activeSurah = s
                                        activeScrollAyah = ay.numberInSurah
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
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

        // Persistent Floating Audio Mini-Player when reciting outside MushafReaderScreen
        val miniAudio by app.miad.countdown.data.QuranAudioEngine.state.collectAsState()
        if (miniAudio.isActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 96.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xEE101524))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .clickable {
                        activePageOverride = miniAudio.pageNumber.coerceIn(1, 604)
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .clickable {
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
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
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

