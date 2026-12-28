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
    var wirdConfig by remember { mutableStateOf(repo.readConfig()) }
    var wirdDoneToday by remember { mutableStateOf(repo.isWirdCompletedToday()) }
    var pagesToday by remember { mutableIntStateOf(repo.readPagesReadToday()) }
    var searchQuery by remember { mutableStateOf("") }
    var ayahSearchHits by remember { mutableStateOf<List<QuranSearchHit>>(emptyList()) }
    var listTab by remember { mutableIntStateOf(0) } // 0 = Surahs, 1 = Juz
    var showWirdDialog by remember { mutableStateOf(false) }

    var activeSurah by remember { mutableStateOf<QuranSurah?>(null) }
    var activeScrollAyah by remember { mutableIntStateOf(1) }

    LaunchedEffect(activeSurah) {
        onReadingModeChanged(activeSurah != null)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onReadingModeChanged(false) }
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { repo.loadSurahs() }
        surahs = loaded
        loading = false
        if (openSurahRequest in 1..114) {
            activeSurah = loaded.firstOrNull { it.number == openSurahRequest }
            activeScrollAyah = openAyahRequest.coerceAtLeast(1)
        }
    }

    LaunchedEffect(openSurahRequest, openAyahRequest, surahs) {
        if (openSurahRequest in 1..114 && surahs.isNotEmpty()) {
            activeSurah = surahs.firstOrNull { it.number == openSurahRequest }
            activeScrollAyah = openAyahRequest.coerceAtLeast(1)
        }
    }

    // Debounced full-Quran offline Ayah search
    LaunchedEffect(searchQuery, surahs) {
        val q = searchQuery.trim()
        if (q.length < 3 || surahs.isEmpty()) {
            ayahSearchHits = emptyList()
            return@LaunchedEffect
        }
        delay(220L)
        ayahSearchHits = withContext(Dispatchers.IO) { repo.searchOffline(q, limit = 30) }
    }

    // Full-screen paginated Mushaf Reader when a Surah is selected
    val opened = activeSurah
    if (opened != null) {
        val initialPage = remember(opened.number, activeScrollAyah) {
            opened.ayahs.firstOrNull { it.numberInSurah == activeScrollAyah }?.page
                ?: opened.ayahs.firstOrNull()?.page
                ?: bookmark.page
        }
        MushafReaderScreen(
            config = config,
            initialPage = initialPage.coerceIn(1, 604),
            bookmark = bookmark,
            wirdConfig = wirdConfig,
            repo = repo,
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
            onBack = { activeSurah = null }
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
                    config.customAccentArgb ?: palette.defaultAccent, khatmaPct, density
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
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
                        text = if (isArabic) "القرآن الكريم والورد" else "Quran & Daily Wird",
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenStudio()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Quran Studio", tint = primaryText, modifier = Modifier.size(17.dp))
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
                                    text = if (isArabic) "آخر توقف · ${bookmark.surahNameAr}" else "Resume · ${bookmark.surahNameEn}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = primaryText
                                )
                                val ayStr = CountdownCalculator.applyNumeralStyle(bookmark.ayahNumber.toString(), config.numeralStyle)
                                Text(
                                    text = if (isArabic) {
                                        "آية $ayStr · صفحة $pageStr من $totalPageStr · باقي ~$estDaysStr يوم للختمة"
                                    } else {
                                        "Ayah $ayStr · Page $pageStr/$totalPageStr · ~$estDaysStr days to Khatma"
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
                                        activeSurah = surahs.firstOrNull { it.number == bookmark.surahNumber }
                                        activeScrollAyah = bookmark.ayahNumber
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isArabic) "متابعة القراءة" else "Resume Reading",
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
            AlertDialog(
                onDismissRequest = { showWirdDialog = false },
                title = { Text(if (isArabic) "إعدادات الورد والتذكير" else "Daily Wird Settings") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val goalStr = CountdownCalculator.applyNumeralStyle(wirdConfig.dailyPagesGoal.toString(), config.numeralStyle)
                        Text(
                            text = if (isArabic) "هدف الورد اليومي: $goalStr صفحات" else "Daily Goal: $goalStr pages",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = wirdConfig.dailyPagesGoal.toFloat(),
                            onValueChange = { v ->
                                val next = wirdConfig.copy(dailyPagesGoal = v.toInt().coerceIn(1, 20))
                                wirdConfig = next
                                repo.saveConfig(next)
                            },
                            valueRange = 1f..20f,
                            steps = 18
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "تذكير هادئ إذا لم أقرأ وردي" else "Gentle daily unread Wird nudge",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = wirdConfig.dailyWirdReminderEnabled,
                                onCheckedChange = { checked ->
                                    val next = wirdConfig.copy(dailyWirdReminderEnabled = checked)
                                    wirdConfig = next
                                    repo.saveConfig(next)
                                    CompanionAlertScheduler.rescheduleAll(context)
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "تذكير سورة الكهف يوم الجمعة" else "Friday Surah Al-Kahf reminder",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = wirdConfig.fridayKahfReminderEnabled,
                                onCheckedChange = { checked ->
                                    val next = wirdConfig.copy(fridayKahfReminderEnabled = checked)
                                    wirdConfig = next
                                    repo.saveConfig(next)
                                    CompanionAlertScheduler.rescheduleAll(context)
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showWirdDialog = false }) {
                        Text(if (isArabic) "تم" else "Done")
                    }
                }
            )
        }
    }
}

@Composable
private fun QuranSurahReaderScreen(
    config: MiadConfig,
    surah: QuranSurah,
    initialAyah: Int,
    bookmark: app.miad.countdown.data.QuranBookmark,
    wirdConfig: app.miad.countdown.data.QuranWirdConfig,
    repo: QuranRepository,
    onBookmarkSaved: (app.miad.countdown.data.QuranBookmark) -> Unit,
    onConfigChange: (app.miad.countdown.data.QuranWirdConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }

    var showReaderSettings by remember { mutableStateOf(false) }
    var selectedAyah by remember { mutableStateOf<QuranSurahAyah?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(surah.number, initialAyah) {
        val targetIndex = (initialAyah - 1).coerceIn(0, (surah.ayahs.size - 1).coerceAtLeast(0))
        if (targetIndex > 0) {
            listState.scrollToItem(targetIndex + 1)
        }
    }

    BackHandler { onBack() }

    val bgColor = when (wirdConfig.readerMode) {
        QuranReaderMode.OLED -> Color.Black
        QuranReaderMode.SEPIA -> Color(0xFFF4ECDA)
        QuranReaderMode.THEME -> Color(palette.bgBottom)
    }
    val inkColor = when (wirdConfig.readerMode) {
        QuranReaderMode.OLED -> Color(0xFFF5F3EC)
        QuranReaderMode.SEPIA -> Color(0xFF2B2118)
        QuranReaderMode.THEME -> Color(palette.primaryText)
    }
    val mutedColor = inkColor.copy(alpha = 0.62f)
    val accent = when (wirdConfig.readerMode) {
        QuranReaderMode.SEPIA -> Color(0xFF9A5B2F)
        else -> Color(config.customAccentArgb ?: palette.defaultAccent)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Reader Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(inkColor.copy(alpha = 0.08f))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = inkColor, modifier = Modifier.size(20.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isArabic) surah.nameAr else surah.nameEn,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = inkColor
                )
                val countStr = CountdownCalculator.applyNumeralStyle(surah.ayahs.size.toString(), config.numeralStyle)
                val rev = if (surah.isMeccan) (if (isArabic) "مكية" else "Meccan") else (if (isArabic) "مدنية" else "Medinan")
                Text(
                    text = if (isArabic) "$rev · $countStr آية" else "$rev · $countStr ayahs",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(inkColor.copy(alpha = 0.08f))
                    .clickable { showReaderSettings = !showReaderSettings },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "Reader Settings", tint = inkColor, modifier = Modifier.size(18.dp))
            }
        }

        // Expandable Reading Comfort Bar (A- / A+ & Theme / Sepia / OLED)
        if (showReaderSettings) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(inkColor.copy(alpha = 0.06f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                                .clickable { onConfigChange(wirdConfig.copy(fontSizeSp = (wirdConfig.fontSizeSp - 2f).coerceAtLeast(16f))) }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("A−", color = inkColor, style = MaterialTheme.typography.labelLarge) }
                        Text(
                            CountdownCalculator.applyNumeralStyle("${wirdConfig.fontSizeSp.toInt()}", config.numeralStyle),
                            color = accent,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(inkColor.copy(alpha = 0.1f))
                                .clickable { onConfigChange(wirdConfig.copy(fontSizeSp = (wirdConfig.fontSizeSp + 2f).coerceAtMost(34f))) }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("A+", color = inkColor, style = MaterialTheme.typography.labelLarge) }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuranReaderMode.entries.forEach { mode ->
                        val sel = wirdConfig.readerMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (sel) accent.copy(alpha = 0.24f) else inkColor.copy(alpha = 0.06f))
                                .border(1.dp, if (sel) accent else Color.Transparent, RoundedCornerShape(100.dp))
                                .clickable { onConfigChange(wirdConfig.copy(readerMode = mode)) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) mode.labelAr else mode.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sel) accent else inkColor
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = inkColor.copy(alpha = 0.08f))

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Bismillah Header (except Surah 9 At-Tawbah and Surah 1 Al-Fatiha which already includes it as Ayah 1)
            if (surah.number != 9 && surah.number != 1) {
                item {
                    Text(
                        text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = (wirdConfig.fontSizeSp + 2f).sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    )
                }
            }

            items(surah.ayahs, key = { "ay_${surah.number}_${it.numberInSurah}" }) { ayah ->
                val isBookmarked = bookmark.surahNumber == surah.number && bookmark.ayahNumber == ayah.numberInSurah
                val numStr = CountdownCalculator.applyNumeralStyle(ayah.numberInSurah.toString(), config.numeralStyle)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isBookmarked) accent.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedAyah = ayah
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${ayah.text}  ﴿$numStr﴾",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = wirdConfig.fontSizeSp.sp,
                            lineHeight = (wirdConfig.fontSizeSp * 1.72f).sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = inkColor,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isBookmarked) {
                        Text(
                            text = if (isArabic) "★ علامة آخر توقف" else "★ Bookmarked stop point",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    HorizontalDivider(color = inkColor.copy(alpha = 0.06f))
                }
            }
        }
    }

    // Tap-an-Ayah Action Sheet Dialog (Tafsir Al-Muyassar, Bookmark, Copy, Share Poster Card)
    val tapped = selectedAyah
    if (tapped != null) {
        val tafsirText = remember(surah.number, tapped.numberInSurah) {
            repo.getTafsir(surah.number, tapped.numberInSurah)
        }
        val numStr = CountdownCalculator.applyNumeralStyle(tapped.numberInSurah.toString(), config.numeralStyle)
        Dialog(
            onDismissRequest = { selectedAyah = null },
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
                        text = if (isArabic) "${surah.nameAr} · آية $numStr" else "${surah.nameEn} · Ayah $numStr",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color(0xAAFFFFFF),
                        modifier = Modifier.clickable { selectedAyah = null }
                    )
                }

                Text(
                    text = "﴿ ${tapped.text} ﴾",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 33.sp),
                    color = Color(0xFFF7EFE0)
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
                    ActionChip(
                        icon = Icons.Rounded.Bookmark,
                        label = if (isArabic) "حفظ التوقف" else "Bookmark",
                        modifier = Modifier.weight(1f),
                        accent = accent
                    ) {
                        repo.saveBookmark(surah, tapped)
                        onBookmarkSaved(repo.readBookmark())
                        Toast.makeText(
                            context,
                            if (isArabic) "تم حفظ علامة التوقف ✓" else "Bookmark saved ✓",
                            Toast.LENGTH_SHORT
                        ).show()
                        selectedAyah = null
                    }
                    ActionChip(
                        icon = Icons.Rounded.ContentCopy,
                        label = if (isArabic) "نسخ" else "Copy",
                        modifier = Modifier.weight(0.8f),
                        accent = accent
                    ) {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("Ayah", "${tapped.text} (${surah.nameAr}: ${tapped.numberInSurah})"))
                        Toast.makeText(context, if (isArabic) "تم نسخ الآية ✓" else "Copied ✓", Toast.LENGTH_SHORT).show()
                        selectedAyah = null
                    }
                    ActionChip(
                        icon = Icons.Rounded.Share,
                        label = if (isArabic) "بطاقة" else "Card",
                        modifier = Modifier.weight(0.8f),
                        accent = accent
                    ) {
                        PosterCardExporter.shareAyahPosterCard(
                            context,
                            config,
                            QuranAyah(
                                id = "q_${surah.number}_${tapped.numberInSurah}",
                                textAr = tapped.text,
                                surahAr = surah.nameAr,
                                surahEn = surah.nameEn,
                                ayahNumber = tapped.numberInSurah,
                                tafsirAr = tafsirText,
                                tafsirEn = tafsirText
                            )
                        )
                        selectedAyah = null
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(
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
