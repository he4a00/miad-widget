package app.miad.countdown.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.RectF
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HadithBook
import app.miad.countdown.data.HadithChapter
import app.miad.countdown.data.HadithItem
import app.miad.countdown.data.HadithRepository
import app.miad.countdown.data.HadithTopic
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.receiver.CompanionAlertReceiver
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.MiadHadithWidgetProvider
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ThemeArtworkRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Unified 5th Sanctuary Tab: seamlessly switches between Adhkar & Hadith
 * with a clean top pill so the bottom dock stays uncrowded at 5 icons.
 */
@Composable
fun AdhkarAndHadithHubScreen(
    config: MiadConfig,
    focusReaderRequestId: Int = 0,
    initialSubTab: Int = 0, // 0 = Adhkar, 1 = Hadith
    openHadithId: Int = 0,
    onOpenAdhkarStudio: () -> Unit,
    onOpenHadithStudio: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val context = LocalContext.current
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val pillBg = if (palette.isLight) Color.White.copy(alpha = 0.78f) else Color(0xCC0D111C)
    val pillBorder = if (palette.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.15f)

    var subTab by remember { mutableIntStateOf(if (openHadithId > 0) 1 else initialSubTab) }

    LaunchedEffect(focusReaderRequestId, openHadithId, initialSubTab) {
        when {
            focusReaderRequestId > 0 -> subTab = 0
            openHadithId > 0 || initialSubTab == 1 -> subTab = 1
        }
    }

    val dayPhase = remember { ThemeArtworkRenderer.currentDayPhase(context = context) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
    ) {
        // Dedicated non-overlapping top switcher strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(100.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    0 to (if (isArabic) "الأذكار" else "Adhkar"),
                    1 to (if (isArabic) "الحديث" else "Hadith")
                ).forEach { (idx, label) ->
                    val selected = subTab == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(100.dp)
                            )
                            .clickable {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    subTab = idx
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) primaryText else secondaryText
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (subTab == 0) {
                AdhkarScreen(
                    config = config,
                    focusReaderRequestId = focusReaderRequestId,
                    embeddedInHub = true,
                    onOpenStudio = onOpenAdhkarStudio
                )
            } else {
                HadithScreen(
                    config = config,
                    openHadithId = openHadithId,
                    embeddedInHub = true,
                    onOpenStudio = onOpenHadithStudio
                )
            }
        }
    }
}

@Composable
fun HadithScreen(
    config: MiadConfig,
    openHadithId: Int = 0,
    embeddedInHub: Boolean = false,
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val repo = remember { HadithRepository.getInstance(context) }
    val isArabic = config.isArabic

    var loading by remember { mutableStateOf(true) }
    var allHadiths by remember { mutableStateOf<List<HadithItem>>(emptyList()) }
    var nawawiList by remember { mutableStateOf<List<HadithItem>>(emptyList()) }
    var chapters by remember { mutableStateOf<List<HadithChapter>>(emptyList()) }
    var dailyHadith by remember { mutableStateOf<HadithItem?>(null) }
    var favoriteIds by remember { mutableStateOf(repo.readFavoriteIds()) }
    var readIds by remember { mutableStateOf(repo.readCompletedIds()) }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Nawawi 40, 1 = Riyad Chapters, 2 = Favorites
    var activeChapter by remember { mutableStateOf<HadithChapter?>(null) }
    var selectedTopic by remember { mutableStateOf(HadithTopic.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<HadithItem>>(emptyList()) }
    var readerHadith by remember { mutableStateOf<HadithItem?>(null) }
    var fontSizeSp by remember { mutableFloatStateOf(repo.readFontSizeSp()) }
    var showNotifDialog by remember { mutableStateOf(false) }
    var dailyNotifEnabled by remember { mutableStateOf(repo.isDailyNotificationEnabled()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val loaded = repo.loadAll()
            val ch = repo.loadChapters()
            val daily = repo.dailyHadith()
            withContext(Dispatchers.Main) {
                allHadiths = loaded
                nawawiList = loaded.filter { it.book == HadithBook.NAWAWI_40 }
                chapters = ch
                dailyHadith = daily
                loading = false
                if (openHadithId > 0) {
                    readerHadith = loaded.firstOrNull { it.id == openHadithId }
                }
            }
        }
    }

    LaunchedEffect(openHadithId, allHadiths) {
        if (openHadithId > 0 && allHadiths.isNotEmpty()) {
            readerHadith = allHadiths.firstOrNull { it.id == openHadithId }
        }
    }

    LaunchedEffect(searchQuery, allHadiths) {
        val q = searchQuery.trim()
        if (q.length < 2 || allHadiths.isEmpty()) {
            searchHits = emptyList()
            return@LaunchedEffect
        }
        delay(200L)
        searchHits = withContext(Dispatchers.IO) { repo.searchOffline(q, limit = 60) }
    }

    val topicItems = remember(selectedTopic, allHadiths) {
        if (selectedTopic == HadithTopic.ALL) emptyList() else repo.filterByTopic(selectedTopic, limit = 80)
    }

    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.64f) else Color(0xFF0A0D16).copy(alpha = 0.58f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)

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
                    config.customAccentArgb ?: palette.defaultAccent, 0.5f, density,
                    categoryWorld = ThemeArtworkRenderer.CategoryWorld.HADITH
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (embeddedInHub) Modifier else Modifier.statusBarsPadding())
                .navigationBarsPadding()
        ) {
            var showHadithStats by remember { mutableStateOf(false) }
            val hadithStreak = remember(readIds, readerHadith, showHadithStats) {
                app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                    .computeSnapshot(app.miad.countdown.data.HabitTrack.HADITH).currentStreak
            }
            LaunchedEffect(readerHadith?.id) {
                if (readerHadith != null) {
                    app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                        .recordActivity(app.miad.countdown.data.HabitTrack.HADITH)
                }
            }
            if (showHadithStats) {
                StreakStatsSheetDialog(
                    track = app.miad.countdown.data.HabitTrack.HADITH,
                    config = config,
                    accent = accent,
                    onDismiss = { showHadithStats = false }
                )
            }

            // Clean top bar: Bell (Daily Hadith Alert) + Streak + Edit (Hadith Studio)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = if (embeddedInHub) 6.dp else 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showNotifDialog = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Notifications,
                        contentDescription = "Hadith Alerts",
                        tint = if (dailyNotifEnabled) accent else primaryText,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StreakBadgePill(
                        streakCount = hadithStreak,
                        config = config,
                        accent = accent,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        primaryText = primaryText,
                        onClick = { showHadithStats = true }
                    )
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
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Hadith Studio",
                            tint = primaryText,
                            modifier = Modifier.size(16.dp)
                        )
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
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Hadith of the Day Hero Card
                val hero = dailyHadith
                if (hero != null && activeChapter == null) {
                    item {
                        val isFav = favoriteIds.contains(hero.id)
                        val chName = repo.chapterFor(hero.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(cardBg)
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                                .clickable { readerHadith = hero }
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = if (isArabic) "حديث اليوم" else "Hadith of the Day",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.14f))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                dailyHadith = repo.shuffleDailyHadith()
                                                MiadHadithWidgetProvider.updateAllWidgets(context)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Shuffle", tint = primaryText, modifier = Modifier.size(15.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.14f))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                repo.toggleFavorite(hero.id)
                                                favoriteIds = repo.readFavoriteIds()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = "Favorite",
                                            tint = if (isFav) accent else primaryText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.14f))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                PosterCardExporter.shareHadithPosterCard(context, config, hero, chName)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = primaryText, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }

                            Text(
                                text = if (isArabic) hero.shortPreviewAr(190) else hero.shortPreviewEn(190),
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 27.sp),
                                color = primaryText
                            )

                            Text(
                                text = hero.reference(isArabic, chName),
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText
                            )
                        }
                    }
                }

                // 2. Search Bar (across all 1,938 hadiths offline)
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (isArabic) "ابحث في ١,٩٣٨ حديثاً (الأربعون النووية ورياض الصالحين)..."
                                else "Search 1,938 offline hadiths...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryText
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = secondaryText,
                                    modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = cardBorder,
                            focusedContainerColor = cardBg,
                            unfocusedContainerColor = cardBg,
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 3. Quiet Topic Filter Chips
                if (searchQuery.length < 2 && activeChapter == null) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HadithTopic.entries.forEach { topic ->
                                val selected = selectedTopic == topic
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) accent.copy(alpha = 0.24f) else cardBg)
                                        .border(
                                            1.dp,
                                            if (selected) accent else cardBorder,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedTopic = topic
                                        }
                                        .padding(horizontal = 13.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) topic.labelAr else topic.labelEn,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) primaryText else secondaryText
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. 3-Section Switcher (40 Nawawi · Riyad Chapters · Favorites) when not searching/filtering by topic
                if (searchQuery.length < 2 && selectedTopic == HadithTopic.ALL && activeChapter == null) {
                    item {
                        val nwRead = remember(nawawiList, readIds) { nawawiList.count { readIds.contains(it.id) } }
                        val nwCount = if (nwRead > 0) {
                            "${CountdownCalculator.applyNumeralStyle(nwRead.toString(), config.numeralStyle)}/${CountdownCalculator.applyNumeralStyle(nawawiList.size.toString(), config.numeralStyle)}"
                        } else {
                            CountdownCalculator.applyNumeralStyle(nawawiList.size.toString(), config.numeralStyle)
                        }
                        val chCount = CountdownCalculator.applyNumeralStyle(chapters.size.toString(), config.numeralStyle)
                        val favCount = CountdownCalculator.applyNumeralStyle(favoriteIds.size.toString(), config.numeralStyle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to (if (isArabic) "النووية ($nwCount)" else "Nawawi ($nwCount)"),
                                1 to (if (isArabic) "رياض الصالحين ($chCount)" else "Riyad ($chCount)"),
                                2 to (if (isArabic) "المفضلة ($favCount)" else "Saved ($favCount)")
                            ).forEach { (idx, label) ->
                                val sel = activeTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) accent.copy(alpha = 0.24f) else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            activeTab = idx
                                        }
                                        .padding(vertical = 8.dp),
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
                    }
                }

                // 5. Dynamic List Content
                when {
                    searchQuery.length >= 2 -> {
                        if (searchHits.isEmpty()) {
                            item {
                                Text(
                                    text = if (isArabic) "لا توجد نتائج مطابقة للبحث." else "No matching hadiths found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = secondaryText,
                                    modifier = Modifier.padding(vertical = 24.dp)
                                )
                            }
                        } else {
                            items(searchHits, key = { "s_${it.id}" }) { h ->
                                HadithListCard(
                                    hadith = h,
                                    chapterName = repo.chapterFor(h.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn },
                                    isFav = favoriteIds.contains(h.id),
                                    isArabic = isArabic,
                                    numeralStyle = config.numeralStyle,
                                    accent = accent,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    onClick = { readerHadith = h }
                                )
                            }
                        }
                    }

                    selectedTopic != HadithTopic.ALL -> {
                        items(topicItems, key = { "t_${it.id}" }) { h ->
                            HadithListCard(
                                hadith = h,
                                chapterName = repo.chapterFor(h.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn },
                                isFav = favoriteIds.contains(h.id),
                                isArabic = isArabic,
                                numeralStyle = config.numeralStyle,
                                accent = accent,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                onClick = { readerHadith = h }
                            )
                        }
                    }

                    activeChapter != null -> {
                        val ch = activeChapter!!
                        val chItems = repo.riyadForChapter(ch.id)
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .clickable { activeChapter = null }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = primaryText, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = if (isArabic) ch.titleAr else ch.titleEn,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = primaryText
                                    )
                                    val cntStr = CountdownCalculator.applyNumeralStyle(chItems.size.toString(), config.numeralStyle)
                                    Text(
                                        text = if (isArabic) "$cntStr حديثاً · اضغط للعودة للأبواب" else "$cntStr hadiths · Tap to go back",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondaryText
                                    )
                                }
                            }
                        }
                        items(chItems, key = { "c_${it.id}" }) { h ->
                            HadithListCard(
                                hadith = h,
                                chapterName = if (isArabic) ch.titleAr else ch.titleEn,
                                isFav = favoriteIds.contains(h.id),
                                isArabic = isArabic,
                                numeralStyle = config.numeralStyle,
                                accent = accent,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                onClick = { readerHadith = h }
                            )
                        }
                    }

                    activeTab == 0 -> {
                        items(nawawiList, key = { "n_${it.id}" }) { h ->
                            HadithListCard(
                                hadith = h,
                                chapterName = null,
                                isFav = favoriteIds.contains(h.id),
                                isArabic = isArabic,
                                numeralStyle = config.numeralStyle,
                                accent = accent,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                onClick = { readerHadith = h }
                            )
                        }
                    }

                    activeTab == 1 -> {
                        items(chapters, key = { "ch_${it.id}" }) { ch ->
                            val chHadiths = remember(ch.id, allHadiths) {
                                allHadiths.filter { it.book == HadithBook.RIYAD_SALIHIN && it.chapterId == ch.id }
                            }
                            val count = chHadiths.size
                            val readCount = remember(chHadiths, readIds) { chHadiths.count { readIds.contains(it.id) } }
                            val numStr = CountdownCalculator.applyNumeralStyle(ch.id.toString(), config.numeralStyle)
                            val cntStr = CountdownCalculator.applyNumeralStyle(count.toString(), config.numeralStyle)
                            val readStr = CountdownCalculator.applyNumeralStyle(readCount.toString(), config.numeralStyle)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activeChapter = ch
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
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
                                        text = numStr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isArabic) ch.titleAr else ch.titleEn,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = primaryText
                                    )
                                    Text(
                                        text = if (readCount > 0) {
                                            if (isArabic) "قرأت $readStr من $cntStr حديثاً" else "Read $readStr / $cntStr hadiths"
                                        } else {
                                            if (isArabic) "$cntStr حديثاً" else "$cntStr hadiths"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (readCount > 0) Color(0xFF4ADE80) else secondaryText
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        val favList = allHadiths.filter { favoriteIds.contains(it.id) }
                        if (favList.isEmpty()) {
                            item {
                                Text(
                                    text = if (isArabic) "لا توجد أحاديث محفوظة في المفضلة بعد.\nاضغط على أيقونة الحفظ داخل أي حديث لإضافته هنا."
                                    else "No saved hadiths yet.\nTap the bookmark icon on any hadith to save it here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = secondaryText,
                                    modifier = Modifier.padding(vertical = 24.dp)
                                )
                            }
                        } else {
                            items(favList, key = { "f_${it.id}" }) { h ->
                                HadithListCard(
                                    hadith = h,
                                    chapterName = repo.chapterFor(h.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn },
                                    isFav = true,
                                    isRead = readIds.contains(h.id),
                                    isArabic = isArabic,
                                    numeralStyle = config.numeralStyle,
                                    accent = accent,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    onClick = { readerHadith = h }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Focused Hadith Reader Dialog
    val reading = readerHadith
    if (reading != null) {
        val chName = repo.chapterFor(reading.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn }
        val initialNote = remember(reading.id) { repo.readNote(reading.id) }
        val bookList = remember(reading.book, allHadiths) { allHadiths.filter { it.book == reading.book } }
        val curIdx = remember(reading.id, bookList) { bookList.indexOfFirst { it.id == reading.id } }
        val prevHadith = if (curIdx > 0) bookList[curIdx - 1] else null
        val nextHadith = if (curIdx in 0 until bookList.lastIndex) bookList[curIdx + 1] else null
        HadithReaderDialog(
            hadith = reading,
            chapterName = chName,
            isFav = favoriteIds.contains(reading.id),
            isRead = readIds.contains(reading.id),
            initialNote = initialNote,
            fontSizeSp = fontSizeSp,
            isArabic = isArabic,
            accent = accent,
            onPrev = prevHadith?.let { prev -> { readerHadith = prev } },
            onNext = nextHadith?.let { next -> { readerHadith = next } },
            onFontSizeChange = { next ->
                fontSizeSp = next.coerceIn(15f, 28f)
                repo.saveFontSizeSp(fontSizeSp)
            },
            onToggleFav = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                repo.toggleFavorite(reading.id)
                favoriteIds = repo.readFavoriteIds()
            },
            onToggleRead = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                repo.toggleRead(reading.id)
                readIds = repo.readCompletedIds()
            },
            onSaveNote = { newNote ->
                repo.saveNote(reading.id, newNote)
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
                val body = if (isArabic) reading.textAr else reading.textEn.ifBlank { reading.textAr }
                val clip = "$body\n— ${reading.reference(isArabic, chName)}"
                cm.setPrimaryClip(ClipData.newPlainText("Hadith", clip))
                Toast.makeText(
                    context,
                    if (isArabic) "تم نسخ الحديث ✓" else "Hadith copied ✓",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onShare = {
                PosterCardExporter.shareHadithPosterCard(context, config, reading, chName)
            },
            onDismiss = { readerHadith = null }
        )
    }

    // Daily Hadith Notification Settings Dialog
    if (showNotifDialog) {
        AlertDialog(
            onDismissRequest = { showNotifDialog = false },
            containerColor = Color(0xFF121622),
            titleContentColor = Color(0xFFF8F1E3),
            textContentColor = Color(0xFFD6DCE5),
            title = {
                Text(if (isArabic) "إشعار حديث اليوم" else "Daily Hadith Alert")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "تذكير يومي بحديث نبوي" else "Daily Hadith Notification",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFF8F1E3)
                            )
                            Text(
                                text = if (isArabic) "يومياً الساعة 1:00 ظهراً" else "Daily at 1:00 PM",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        val notifPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                            androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                        ) { _ ->
                            CompanionAlertScheduler.rescheduleAll(context)
                        }
                        Switch(
                            checked = dailyNotifEnabled,
                            onCheckedChange = { enabled ->
                                dailyNotifEnabled = enabled
                                repo.setDailyNotificationEnabled(enabled)
                                if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                        context,
                                        android.Manifest.permission.POST_NOTIFICATIONS
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                                CompanionAlertScheduler.rescheduleAll(context)
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .clickable {
                                val sent = CompanionAlertReceiver.sendTestHadithNotification(context)
                                Toast.makeText(
                                    context,
                                    if (sent) {
                                        if (isArabic) "تم إرسال إشعار حديث تجريبي ✓" else "Test Hadith notification sent ✓"
                                    } else {
                                        if (isArabic) "يرجى السماح بإذن الإشعارات أولاً" else "Please grant notification permission first"
                                    },
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "تجربة الإشعار الآن ▶" else "Test Notification Now ▶",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8F1E3)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifDialog = false }) {
                    Text(if (isArabic) "تم" else "Done", color = accent)
                }
            }
        )
    }
}

@Composable
private fun HadithListCard(
    hadith: HadithItem,
    chapterName: String?,
    isFav: Boolean,
    isRead: Boolean = false,
    isArabic: Boolean,
    numeralStyle: app.miad.countdown.data.NumeralStyle,
    accent: Color,
    primaryText: Color,
    secondaryText: Color,
    cardBg: Color,
    cardBorder: Color,
    onClick: () -> Unit
) {
    val numStr = CountdownCalculator.applyNumeralStyle(hadith.numberInBook.toString(), numeralStyle)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(1.dp, if (isFav) accent.copy(alpha = 0.45f) else cardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isArabic) "${hadith.book.labelAr} · #$numStr" else "${hadith.book.labelEn} #$numStr",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isRead) {
                    Text(
                        text = "✓",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF4ADE80)
                    )
                }
                if (isFav) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                }
            }
        }
        Text(
            text = if (isArabic) hadith.shortPreviewAr(150) else hadith.shortPreviewEn(150),
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
            color = primaryText
        )
        if (!chapterName.isNullOrBlank()) {
            Text(
                text = chapterName,
                style = MaterialTheme.typography.labelSmall,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HadithReaderDialog(
    hadith: HadithItem,
    chapterName: String?,
    isFav: Boolean,
    isRead: Boolean,
    initialNote: String,
    fontSizeSp: Float,
    isArabic: Boolean,
    accent: Color,
    onPrev: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onFontSizeChange: (Float) -> Unit,
    onToggleFav: () -> Unit,
    onToggleRead: () -> Unit,
    onSaveNote: (String) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    var showEnglish by remember(isArabic) { mutableStateOf(!isArabic) }
    var noteDraft by remember(hadith.id, initialNote) { mutableStateOf(initialNote) }
    var showNoteBox by remember(hadith.id, initialNote) { mutableStateOf(initialNote.isNotBlank()) }
    val gradingBadge = remember(hadith.id, isArabic) {
        val t = hadith.textAr
        when {
            t.contains("متفق عليه") || t.contains("مُتَّفَقٌ عَلَيْهِ") ->
                if (isArabic) "متفق عليه ✓" else "Agreed Upon (Bukhari & Muslim) ✓"
            t.contains("البخاري") && t.contains("مسلم") ->
                if (isArabic) "البخاري ومسلم ✓" else "Bukhari & Muslim ✓"
            t.contains("البخاري") ->
                if (isArabic) "صحيح البخاري ✓" else "Sahih al-Bukhari ✓"
            t.contains("مسلم") ->
                if (isArabic) "صحيح مسلم ✓" else "Sahih Muslim ✓"
            t.contains("حديث حسن") || t.contains("حَسَنٌ") ->
                if (isArabic) "حديث حسن" else "Hasan"
            else -> null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 660.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF10141F))
                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = hadith.reference(isArabic, chapterName),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (gradingBadge != null) {
                        Text(
                            text = gradingBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF34D399)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable { onFontSizeChange(fontSizeSp - 2f) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("A−", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF8F1E3))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable { onFontSizeChange(fontSizeSp + 2f) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("A+", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF8F1E3))
                    }
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(22.dp).clickable(onClick = onDismiss)
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = hadith.textAr,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.72f).sp
                    ),
                    color = Color(0xFFF8F1E3)
                )

                if (showEnglish && hadith.textEn.isNotBlank()) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    if (hadith.narratorEn.isNotBlank()) {
                        Text(
                            text = hadith.narratorEn,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                    }
                    Text(
                        text = hadith.textEn,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                        color = Color(0xFFCBD5E1)
                    )
                }

                // Quiet Read Progress Toggle + Collapsible Personal Note
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (isRead) Color(0x2A4ADE80) else Color.White.copy(alpha = 0.06f))
                            .border(
                                1.dp,
                                if (isRead) Color(0x884ADE80) else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(100.dp)
                            )
                            .clickable(onClick = onToggleRead)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isRead) {
                                if (isArabic) "تمت القراءة ✓" else "Read ✓"
                            } else {
                                if (isArabic) "تحديد كمقروء" else "Mark Read"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isRead) Color(0xFF4ADE80) else Color(0xFFE2E8F0)
                        )
                    }

                    if (!showNoteBox) {
                        Text(
                            text = if (isArabic) "+ ملاحظة شخصية" else "+ Personal note",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .clickable { showNoteBox = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }

                if (showNoteBox) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            placeholder = {
                                Text(
                                    text = if (isArabic) "اكتب فائدة أو ملاحظة شخصية من الحديث..." else "Write a short reflection...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8)
                                )
                            },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                                focusedTextColor = Color(0xFFF8F1E3),
                                unfocusedTextColor = Color(0xFFF8F1E3),
                                cursorColor = accent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = if (isArabic) "حفظ الملاحظة ✓" else "Save Note ✓",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .clickable { onSaveNote(noteDraft) }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hadith.textEn.isNotBlank()) {
                    HadithActionPill(
                        icon = Icons.Rounded.Translate,
                        label = if (showEnglish) "EN ✓" else "EN",
                        tint = if (showEnglish) accent else Color(0xFFE2E8F0),
                        modifier = Modifier.weight(1f),
                        onClick = { showEnglish = !showEnglish }
                    )
                }
                HadithActionPill(
                    icon = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isArabic) (if (isFav) "محفوظ" else "حفظ") else (if (isFav) "Saved" else "Save"),
                    tint = if (isFav) accent else Color(0xFFE2E8F0),
                    modifier = Modifier.weight(1f),
                    onClick = onToggleFav
                )
                HadithActionPill(
                    icon = Icons.Rounded.ContentCopy,
                    label = if (isArabic) "نسخ" else "Copy",
                    tint = Color(0xFFE2E8F0),
                    modifier = Modifier.weight(1f),
                    onClick = onCopy
                )
                HadithActionPill(
                    icon = Icons.Rounded.Share,
                    label = if (isArabic) "مشاركة" else "Share",
                    tint = Color(0xFFE2E8F0),
                    modifier = Modifier.weight(1f),
                    onClick = onShare
                )
            }

            if (onPrev != null || onNext != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = if (onPrev != null) 0.08f else 0.03f))
                            .clickable(enabled = onPrev != null) { onPrev?.invoke() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isArabic) "‹ السابق" else "‹ Prev",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (onPrev != null) Color(0xFFF8F1E3) else Color(0xFF475569)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = if (onNext != null) 0.08f else 0.03f))
                            .clickable(enabled = onNext != null) { onNext?.invoke() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isArabic) "التالي ›" else "Next ›",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (onNext != null) accent else Color(0xFF475569)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HadithActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1
        )
    }
}
