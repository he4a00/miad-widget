package app.miad.countdown.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.RectF
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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

private sealed interface HadithSectionState {
    data object Search : HadithSectionState
    data class Topic(val topic: HadithTopic) : HadithSectionState
    data class Chapter(val chapter: HadithChapter) : HadithSectionState
    data class Tab(val index: Int) : HadithSectionState
}

/**
 * Unified 5th Sanctuary Tab: seamlessly merges the Adhkar | Hadith switcher with
 * Streak, Alerts, and Studio actions into ONE scroll-aware frosted top bar.
 */
@Composable
fun AdhkarAndHadithHubScreen(
    config: MiadConfig,
    focusReaderRequestId: Int = 0,
    postPrayerAdhkarRequestId: Int = 0,
    openDuaVaultRequestId: Int = 0,
    initialSubTab: Int = 0, // 0 = Adhkar, 1 = Hadith
    openHadithId: Int = 0,
    onOpenAdhkarStudio: () -> Unit,
    onOpenHadithStudio: () -> Unit
) {
    val isArabic = config.isArabic
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val pillBg = if (palette.isLight) Color.White.copy(alpha = 0.68f) else Color(0xFF0E131F).copy(alpha = 0.62f)
    val pillBorder = if (palette.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.15f)
    val specularTop = if (palette.isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)
    val specularBottom = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.06f)

    var subTab by remember {
        mutableIntStateOf(
            if (postPrayerAdhkarRequestId > 0 || openDuaVaultRequestId > 0) 0
            else if (openHadithId > 0) 1
            else initialSubTab
        )
    }

    LaunchedEffect(focusReaderRequestId, postPrayerAdhkarRequestId, openDuaVaultRequestId, openHadithId, initialSubTab) {
        when {
            postPrayerAdhkarRequestId > 0 -> subTab = 0
            openDuaVaultRequestId > 0 -> subTab = 0
            focusReaderRequestId > 0 -> subTab = 0
            openHadithId > 0 || initialSubTab == 1 -> subTab = 1
        }
    }

    val ayahRepo = remember { app.miad.countdown.data.QuranAyahRepository.getInstance(context) }
    val hadithRepo = remember { HadithRepository.getInstance(context) }
    var ayahAlertsActive by remember { mutableStateOf(ayahRepo.readDailyNotificationCount() > 0) }
    var hadithAlertsActive by remember { mutableStateOf(hadithRepo.isDailyNotificationEnabled()) }
    var openAyahAlerts by remember { mutableStateOf(false) }
    var openHadithAlerts by remember { mutableStateOf(false) }
    var showStreakSheet by remember { mutableStateOf(false) }
    var activityTick by remember { mutableIntStateOf(0) }
    var adhkarScrolled by remember { mutableStateOf(false) }
    var hadithScrolled by remember { mutableStateOf(false) }

    val isHeaderScrolled = if (subTab == 0) adhkarScrolled else hadithScrolled
    val alertsActive = if (subTab == 0) ayahAlertsActive else hadithAlertsActive
    val currentTrack = if (subTab == 0) {
        app.miad.countdown.data.HabitTrack.ADHKAR
    } else {
        app.miad.countdown.data.HabitTrack.HADITH
    }
    val currentStreak = remember(subTab, activityTick, showStreakSheet) {
        app.miad.countdown.data.StreakStatsRepository.getInstance(context)
            .computeSnapshot(currentTrack).currentStreak
    }

    val dayPhase = remember { ThemeArtworkRenderer.currentDayPhase(context = context) }
    val topBg = Color(
        ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase
        )
    )
    val bottomBg = Color(palette.bgBottom)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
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
                    config.customAccentArgb ?: palette.defaultAccent,
                    0.5f, density,
                    categoryWorld = if (subTab == 0) {
                        ThemeArtworkRenderer.CategoryWorld.ADHKAR
                    } else {
                        ThemeArtworkRenderer.CategoryWorld.HADITH
                    }
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Unified scroll-aware top bar: Adhkar | Hadith switcher + Streak + Alerts + Edit
            MiadScrollAwareHeader(
                isScrolled = isHeaderScrolled,
                isLight = palette.isLight
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(pillBg)
                            .border(
                                1.dp,
                                Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                RoundedCornerShape(100.dp)
                            )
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
                                    .miadPressable {
                                        if (!selected) {
                                            subTab = idx
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) primaryText else secondaryText,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StreakBadgePill(
                            streakCount = currentStreak,
                            config = config,
                            accent = accent,
                            cardBg = pillBg,
                            cardBorder = pillBorder,
                            primaryText = primaryText,
                            onClick = { showStreakSheet = true }
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .border(
                                    1.dp,
                                    Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                    CircleShape
                                )
                                .miadPressable {
                                    if (subTab == 0) {
                                        openAyahAlerts = true
                                    } else {
                                        openHadithAlerts = true
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = if (subTab == 0) {
                                    if (isArabic) "إشعارات آية اليوم" else "Ayah Alerts"
                                } else {
                                    if (isArabic) "إشعار حديث اليوم" else "Hadith Alerts"
                                },
                                tint = if (alertsActive) accent else primaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .border(
                                    1.dp,
                                    Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                    CircleShape
                                )
                                .miadPressable {
                                    if (subTab == 0) onOpenAdhkarStudio() else onOpenHadithStudio()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = if (subTab == 0) {
                                    if (isArabic) "تخصيص الأذكار" else "Adhkar Studio"
                                } else {
                                    if (isArabic) "تخصيص الحديث" else "Hadith Studio"
                                },
                                tint = primaryText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = subTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "hub_subtab_transition"
            ) { activeSubTab ->
                if (activeSubTab == 0) {
                    AdhkarScreen(
                        config = config,
                        focusReaderRequestId = focusReaderRequestId,
                        postPrayerAdhkarRequestId = postPrayerAdhkarRequestId,
                        openDuaVaultRequestId = openDuaVaultRequestId,
                        embeddedInHub = true,
                        externalOpenAlerts = openAyahAlerts,
                        onExternalAlertsHandled = { openAyahAlerts = false },
                        onAyahNotifCountChanged = { freq -> ayahAlertsActive = freq > 0 },
                        onActivityUpdated = { activityTick++ },
                        onScrollStateChanged = { scrolled -> adhkarScrolled = scrolled },
                        onOpenStudio = onOpenAdhkarStudio
                    )
                } else {
                    HadithScreen(
                        config = config,
                        openHadithId = openHadithId,
                        embeddedInHub = true,
                        externalOpenAlerts = openHadithAlerts,
                        onExternalAlertsHandled = { openHadithAlerts = false },
                        onHadithNotifChanged = { enabled -> hadithAlertsActive = enabled },
                        onActivityUpdated = { activityTick++ },
                        onScrollStateChanged = { scrolled -> hadithScrolled = scrolled },
                        onOpenStudio = onOpenHadithStudio
                    )
                }
            }
        }
    }

    if (showStreakSheet) {
        StreakStatsSheetDialog(
            track = currentTrack,
            config = config,
            accent = accent,
            onDismiss = { showStreakSheet = false }
        )
    }
}

@Composable
fun HadithScreen(
    config: MiadConfig,
    openHadithId: Int = 0,
    embeddedInHub: Boolean = false,
    externalOpenAlerts: Boolean = false,
    onExternalAlertsHandled: () -> Unit = {},
    onHadithNotifChanged: (Boolean) -> Unit = {},
    onActivityUpdated: () -> Unit = {},
    onScrollStateChanged: (Boolean) -> Unit = {},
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
    var headerScrolled by remember { mutableStateOf(false) }

    LaunchedEffect(externalOpenAlerts) {
        if (externalOpenAlerts) {
            showNotifDialog = true
            onExternalAlertsHandled()
        }
    }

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

    LaunchedEffect(readerHadith?.id) {
        if (readerHadith != null) {
            app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                .recordActivity(app.miad.countdown.data.HabitTrack.HADITH)
            onActivityUpdated()
        }
    }

    val palette = remember(config.theme) { config.theme.resolvePalette(context) }
    val accent = Color(config.customAccentArgb ?: palette.defaultAccent)
    val primaryText = Color(palette.primaryText)
    val secondaryText = Color(palette.secondaryText)
    val cardBg = if (palette.isLight) Color.White.copy(alpha = 0.62f) else Color(0xFF0E131F).copy(alpha = 0.54f)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.15f)
    val specularTop = if (palette.isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)
    val specularBottom = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.06f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (embeddedInHub) Modifier
                else Modifier.background(Brush.verticalGradient(listOf(Color(palette.bgTop), Color(palette.bgBottom))))
            )
    ) {
        if (!embeddedInHub) {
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
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            if (!embeddedInHub) {
                var showHadithStats by remember { mutableStateOf(false) }
                val hadithStreak = remember(readIds, readerHadith, showHadithStats) {
                    app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                        .computeSnapshot(app.miad.countdown.data.HabitTrack.HADITH).currentStreak
                }
                if (showHadithStats) {
                    StreakStatsSheetDialog(
                        track = app.miad.countdown.data.HabitTrack.HADITH,
                        config = config,
                        accent = accent,
                        onDismiss = { showHadithStats = false }
                    )
                }

                MiadScrollAwareHeader(
                    isScrolled = headerScrolled,
                    isLight = palette.isLight
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(cardBg)
                                .border(
                                    1.dp,
                                    Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                    CircleShape
                                )
                                .miadPressable { showNotifDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Notifications,
                                contentDescription = "Hadith Alerts",
                                tint = if (dailyNotifEnabled) accent else primaryText,
                                modifier = Modifier.size(18.dp)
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
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                        CircleShape
                                    )
                                    .miadPressable { onOpenStudio() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Hadith Studio",
                                    tint = primaryText,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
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

            // Search Bar (pinned above AnimatedContent so typing never loses focus)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = if (isArabic) "ابحث في ١,٩٣٨ حديثاً (الأربعون النووية ورياض الصالحين)..."
                        else "Search 1,938 offline hadiths...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .miadPressable { searchQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = if (isArabic) "مسح" else "Clear",
                                tint = secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = cardBorder,
                    focusedContainerColor = cardBg,
                    unfocusedContainerColor = cardBg,
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            )

            // 3-Section Switcher (40 Nawawi · Riyad Chapters · Favorites) pinned when browsing sections
            if (searchQuery.length < 2 && selectedTopic == HadithTopic.ALL && activeChapter == null) {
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
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(cardBg)
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(specularTop, specularBottom)),
                            RoundedCornerShape(100.dp)
                        )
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
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (sel) accent.copy(alpha = 0.24f) else Color.Transparent)
                                .border(
                                    width = if (sel) 1.dp else 0.dp,
                                    color = if (sel) accent.copy(alpha = 0.55f) else Color.Transparent,
                                    shape = RoundedCornerShape(100.dp)
                                )
                                .miadPressable { activeTab = idx }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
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

            val currentSection: HadithSectionState = when {
                searchQuery.length >= 2 -> HadithSectionState.Search
                selectedTopic != HadithTopic.ALL -> HadithSectionState.Topic(selectedTopic)
                activeChapter != null -> HadithSectionState.Chapter(activeChapter!!)
                else -> HadithSectionState.Tab(activeTab)
            }

            AnimatedContent(
                targetState = currentSection,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "hadith_section_transition"
            ) { section ->
                val listState = rememberLazyListState()
                val isSectionScrolled by remember {
                    derivedStateOf {
                        listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12
                    }
                }
                LaunchedEffect(isSectionScrolled) {
                    headerScrolled = isSectionScrolled
                    onScrollStateChanged(isSectionScrolled)
                }

                val topicItems = remember(section, allHadiths) {
                    if (section is HadithSectionState.Topic) {
                        repo.filterByTopic(section.topic, limit = 80)
                    } else emptyList()
                }
                val chapterItems = remember(section, allHadiths) {
                    if (section is HadithSectionState.Chapter) {
                        repo.riyadForChapter(section.chapter.id)
                    } else emptyList()
                }
                val favList = remember(section, allHadiths, favoriteIds) {
                    if (section is HadithSectionState.Tab && section.index == 2) {
                        allHadiths.filter { favoriteIds.contains(it.id) }
                    } else emptyList()
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (section) {
                        HadithSectionState.Search -> {
                            if (searchHits.isEmpty()) {
                                item {
                                    MiadGlassCard(
                                        isLight = palette.isLight,
                                        cornerRadius = 22.dp
                                    ) {
                                        Text(
                                            text = if (isArabic) "لا توجد نتائج مطابقة للبحث." else "No matching hadiths found.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = secondaryText
                                        )
                                    }
                                }
                            } else {
                                items(searchHits, key = { "s_${it.id}" }) { h ->
                                    HadithListCard(
                                        hadith = h,
                                        chapterName = repo.chapterFor(h.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn },
                                        isFav = favoriteIds.contains(h.id),
                                        isRead = readIds.contains(h.id),
                                        isLight = palette.isLight,
                                        isArabic = isArabic,
                                        numeralStyle = config.numeralStyle,
                                        accent = accent,
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        onClick = { readerHadith = h }
                                    )
                                }
                            }
                        }

                        is HadithSectionState.Topic -> {
                            item {
                                HadithTopicStrip(
                                    selectedTopic = selectedTopic,
                                    isArabic = isArabic,
                                    accent = accent,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    onSelect = { selectedTopic = it }
                                )
                            }
                            items(topicItems, key = { "t_${it.id}" }) { h ->
                                HadithListCard(
                                    hadith = h,
                                    chapterName = repo.chapterFor(h.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn },
                                    isFav = favoriteIds.contains(h.id),
                                    isRead = readIds.contains(h.id),
                                    isLight = palette.isLight,
                                    isArabic = isArabic,
                                    numeralStyle = config.numeralStyle,
                                    accent = accent,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    onClick = { readerHadith = h }
                                )
                            }
                        }

                        is HadithSectionState.Chapter -> {
                            val ch = section.chapter
                            val chItems = chapterItems
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .miadPressable { activeChapter = null }
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(accent.copy(alpha = 0.16f))
                                        .border(
                                            1.dp,
                                            Brush.verticalGradient(
                                                listOf(accent.copy(alpha = 0.58f), accent.copy(alpha = 0.22f))
                                            ),
                                            RoundedCornerShape(22.dp)
                                        )
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = if (isArabic) "رجوع" else "Back",
                                            tint = primaryText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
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
                                    isRead = readIds.contains(h.id),
                                    isLight = palette.isLight,
                                    isArabic = isArabic,
                                    numeralStyle = config.numeralStyle,
                                    accent = accent,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    onClick = { readerHadith = h }
                                )
                            }
                        }

                        is HadithSectionState.Tab -> {
                            when (section.index) {
                                0 -> {
                                    // Hadith of the Day Hero Card
                                    val hero = dailyHadith
                                    if (hero != null) {
                                        item(key = "hero_hadith") {
                                            val isFav = favoriteIds.contains(hero.id)
                                            val chName = repo.chapterFor(hero.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn }
                                            MiadGlassCard(
                                                isLight = palette.isLight,
                                                cornerRadius = 22.dp,
                                                accentBorder = accent,
                                                contentPaddingHorizontal = 18.dp,
                                                contentPaddingVertical = 16.dp,
                                                modifier = Modifier.miadPressable { readerHadith = hero }
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(40.dp)
                                                                    .clip(CircleShape)
                                                                    .background(accent.copy(alpha = 0.14f))
                                                                    .border(1.dp, accent.copy(alpha = 0.28f), CircleShape)
                                                                    .miadPressable {
                                                                        dailyHadith = repo.shuffleDailyHadith()
                                                                        MiadHadithWidgetProvider.updateAllWidgets(context)
                                                                    },
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(Icons.Rounded.Refresh, contentDescription = "Shuffle", tint = primaryText, modifier = Modifier.size(18.dp))
                                                            }
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(40.dp)
                                                                    .clip(CircleShape)
                                                                    .background(accent.copy(alpha = 0.14f))
                                                                    .border(1.dp, accent.copy(alpha = 0.28f), CircleShape)
                                                                    .miadPressable {
                                                                        repo.toggleFavorite(hero.id)
                                                                        favoriteIds = repo.readFavoriteIds()
                                                                    },
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                                    contentDescription = "Favorite",
                                                                    tint = if (isFav) accent else primaryText,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(40.dp)
                                                                    .clip(CircleShape)
                                                                    .background(accent.copy(alpha = 0.14f))
                                                                    .border(1.dp, accent.copy(alpha = 0.28f), CircleShape)
                                                                    .miadPressable {
                                                                        PosterCardExporter.shareHadithPosterCard(context, config, hero, chName)
                                                                    },
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = primaryText, modifier = Modifier.size(18.dp))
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
                                    }

                                    item(key = "topics_nawawi") {
                                        HadithTopicStrip(
                                            selectedTopic = selectedTopic,
                                            isArabic = isArabic,
                                            accent = accent,
                                            primaryText = primaryText,
                                            secondaryText = secondaryText,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder,
                                            onSelect = { selectedTopic = it }
                                        )
                                    }

                                    items(nawawiList, key = { "n_${it.id}" }) { h ->
                                        HadithListCard(
                                            hadith = h,
                                            chapterName = null,
                                            isFav = favoriteIds.contains(h.id),
                                            isRead = readIds.contains(h.id),
                                            isLight = palette.isLight,
                                            isArabic = isArabic,
                                            numeralStyle = config.numeralStyle,
                                            accent = accent,
                                            primaryText = primaryText,
                                            secondaryText = secondaryText,
                                            onClick = { readerHadith = h }
                                        )
                                    }
                                }

                                1 -> {
                                    item(key = "topics_riyad") {
                                        HadithTopicStrip(
                                            selectedTopic = selectedTopic,
                                            isArabic = isArabic,
                                            accent = accent,
                                            primaryText = primaryText,
                                            secondaryText = secondaryText,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder,
                                            onSelect = { selectedTopic = it }
                                        )
                                    }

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
                                                .miadPressable { activeChapter = ch }
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(cardBg)
                                                .border(
                                                    1.dp,
                                                    Brush.verticalGradient(listOf(specularTop, specularBottom)),
                                                    RoundedCornerShape(22.dp)
                                                )
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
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
                                    if (favList.isEmpty()) {
                                        item {
                                            MiadGlassCard(
                                                isLight = palette.isLight,
                                                cornerRadius = 22.dp,
                                                contentPaddingHorizontal = 20.dp,
                                                contentPaddingVertical = 22.dp
                                            ) {
                                                Text(
                                                    text = if (isArabic) "لا توجد أحاديث محفوظة في المفضلة بعد.\nاضغط على أيقونة الحفظ داخل أي حديث لإضافته هنا."
                                                    else "No saved hadiths yet.\nTap the bookmark icon on any hadith to save it here.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = secondaryText
                                                )
                                            }
                                        }
                                    } else {
                                        items(favList, key = { "f_${it.id}" }) { h ->
                                            HadithListCard(
                                                hadith = h,
                                                chapterName = repo.chapterFor(h.chapterId)?.let { if (isArabic) it.titleAr else it.titleEn },
                                                isFav = true,
                                                isRead = readIds.contains(h.id),
                                                isLight = palette.isLight,
                                                isArabic = isArabic,
                                                numeralStyle = config.numeralStyle,
                                                accent = accent,
                                                primaryText = primaryText,
                                                secondaryText = secondaryText,
                                                onClick = { readerHadith = h }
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
                onActivityUpdated()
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
        val notifPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { _ ->
            CompanionAlertScheduler.rescheduleAll(context)
        }
        MiadStudioDialog(
            title = if (isArabic) "إشعار حديث اليوم" else "Daily Hadith Alert",
            isArabic = isArabic,
            accent = accent,
            onDismiss = { showNotifDialog = false },
            footer = {
                MiadStudioPrimaryButton(
                    label = if (isArabic) "تم" else "Done",
                    onClick = { showNotifDialog = false },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            MiadStudioToggleRow(
                title = if (isArabic) "تذكير يومي بحديث نبوي" else "Daily Hadith Notification",
                subtitle = if (isArabic) "يومياً الساعة 1:00 ظهراً" else "Daily at 1:00 PM",
                checked = dailyNotifEnabled,
                accent = accent,
                onCheckedChange = { enabled ->
                    dailyNotifEnabled = enabled
                    repo.setDailyNotificationEnabled(enabled)
                    onHadithNotifChanged(enabled)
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
            MiadStudioSecondaryButton(
                label = if (isArabic) "تجربة الإشعار الآن ▶" else "Test Notification Now ▶",
                accent = accent,
                onClick = {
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
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun HadithTopicStrip(
    selectedTopic: HadithTopic,
    isArabic: Boolean,
    accent: Color,
    primaryText: Color,
    secondaryText: Color,
    cardBg: Color,
    cardBorder: Color,
    onSelect: (HadithTopic) -> Unit
) {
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
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (selected) accent.copy(alpha = 0.24f) else cardBg)
                    .border(
                        1.dp,
                        if (selected) accent else cardBorder,
                        RoundedCornerShape(100.dp)
                    )
                    .miadPressable { onSelect(topic) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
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

@Composable
private fun HadithListCard(
    hadith: HadithItem,
    chapterName: String?,
    isFav: Boolean,
    isRead: Boolean = false,
    isLight: Boolean,
    isArabic: Boolean,
    numeralStyle: app.miad.countdown.data.NumeralStyle,
    accent: Color,
    primaryText: Color,
    secondaryText: Color,
    onClick: () -> Unit
) {
    val numStr = CountdownCalculator.applyNumeralStyle(hadith.numberInBook.toString(), numeralStyle)
    MiadGlassCard(
        isLight = isLight,
        cornerRadius = 22.dp,
        accentBorder = if (isFav) accent else null,
        contentPaddingHorizontal = 16.dp,
        contentPaddingVertical = 14.dp,
        modifier = Modifier.miadPressable(onClick = onClick)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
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
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF10141F))
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.18f))
                    ),
                    RoundedCornerShape(22.dp)
                )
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
                            .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .miadPressable { onFontSizeChange(fontSizeSp - 2f) }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("A−", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF8F1E3))
                    }
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .miadPressable { onFontSizeChange(fontSizeSp + 2f) }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("A+", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF8F1E3))
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .miadPressable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = if (isArabic) "إغلاق" else "Close",
                            tint = Color(0xFFF8F1E3),
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (isRead) Color(0x2A4ADE80) else Color.White.copy(alpha = 0.06f))
                            .border(
                                1.dp,
                                if (isRead) Color(0x884ADE80) else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(100.dp)
                            )
                            .miadPressable(onClick = onToggleRead)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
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
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .miadPressable { showNoteBox = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "+ ملاحظة شخصية" else "+ Personal note",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accent
                            )
                        }
                    }
                }

                if (showNoteBox) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(100.dp))
                                    .miadPressable { onSaveNote(noteDraft) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isArabic) "حفظ الملاحظة ✓" else "Save Note ✓",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent
                                )
                            }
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
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = if (onPrev != null) 0.08f else 0.03f))
                            .border(1.dp, Color.White.copy(alpha = if (onPrev != null) 0.14f else 0.05f), RoundedCornerShape(100.dp))
                            .miadPressable(enabled = onPrev != null) { onPrev?.invoke() }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "‹ السابق" else "‹ Prev",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (onPrev != null) Color(0xFFF8F1E3) else Color(0xFF475569)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = if (onNext != null) 0.08f else 0.03f))
                            .border(1.dp, Color.White.copy(alpha = if (onNext != null) 0.14f else 0.05f), RoundedCornerShape(100.dp))
                            .miadPressable(enabled = onNext != null) { onNext?.invoke() }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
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
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .miadPressable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1
        )
    }
}
