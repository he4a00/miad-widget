package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream

enum class QuranReaderMode(val labelAr: String, val labelEn: String) {
    CREAM("ورق مصحف", "Paper"),
    SEPIA("سيبيا", "Sepia"),
    DARK("ليلي", "Dark"),
    OLED("OLED", "OLED")
}

data class MushafWordRun(
    val surahNumber: Int,
    val ayahNumber: Int,
    val firstWordIndex: Int,
    val glyphs: List<String>
)

sealed class MushafLayoutLine {
    abstract val lineNumber: Int

    data class SurahHeader(
        override val lineNumber: Int,
        val surahNumber: Int
    ) : MushafLayoutLine()

    data class Basmala(
        override val lineNumber: Int,
        val surahNumber: Int
    ) : MushafLayoutLine()

    data class TextLine(
        override val lineNumber: Int,
        val widthUnits: Int,
        val runs: List<MushafWordRun>
    ) : MushafLayoutLine()
}

data class QuranSavedBookmark(
    val id: String,
    val surahNumber: Int,
    val ayahNumber: Int,
    val page: Int,
    val juz: Int,
    val surahNameAr: String,
    val surahNameEn: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class QuranSurahAyah(
    val numberInSurah: Int,
    val text: String,
    val page: Int,
    val juz: Int
)

data class QuranSurah(
    val number: Int,
    val nameAr: String,
    val nameEn: String,
    val isMeccan: Boolean,
    val ayahs: List<QuranSurahAyah>
) {
    val startPage: Int get() = ayahs.firstOrNull()?.page ?: 1
    val startJuz: Int get() = ayahs.firstOrNull()?.juz ?: 1
}

data class MushafPageItem(
    val surah: QuranSurah,
    val ayah: QuranSurahAyah,
    val cleanText: String,
    val showSurahHeader: Boolean
)

data class MushafPage(
    val pageNumber: Int,
    val juz: Int,
    val primarySurahNameAr: String,
    val primarySurahNameEn: String,
    val items: List<MushafPageItem>
)

data class QuranBookmark(
    val surahNumber: Int = 1,
    val ayahNumber: Int = 1,
    val page: Int = 1,
    val juz: Int = 1,
    val surahNameAr: String = "سُورَةُ ٱلْفَاتِحَةِ",
    val surahNameEn: String = "Al-Faatiha"
)

data class QuranWirdConfig(
    val dailyPagesGoal: Int = 4,
    val khatmaDaysGoal: Int = 30,
    val fontSizeSp: Float = 22f,
    val readerMode: QuranReaderMode = QuranReaderMode.CREAM,
    val dailyWirdReminderEnabled: Boolean = false,
    val fridayKahfReminderEnabled: Boolean = false,
    val keepScreenOn: Boolean = true
)

data class QuranSearchHit(
    val surahNumber: Int,
    val surahNameAr: String,
    val surahNameEn: String,
    val ayahNumber: Int,
    val text: String,
    val page: Int
)

data class KhatmaRecord(
    val id: String,
    val number: Int,
    val startedHijriAr: String,
    val finishedHijriAr: String,
    val finishedEpochMillis: Long
)

/**
 * 100% offline full 114-surah Uthmani Quran + full Tafsir Al-Muyassar repository,
 * loaded from compact gzipped assets (quran_uthmani.json.gz & tafsir_muyassar.json.gz).
 */
class QuranRepository private constructor(private val context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedSurahs: List<QuranSurah>? = null

    @Volatile
    private var cachedTafsir: List<List<String>>? = null

    private fun readJsonAsset(baseName: String): String {
        return try {
            context.assets.open("$baseName.json").use { ins ->
                BufferedReader(InputStreamReader(ins, Charsets.UTF_8)).readText()
            }
        } catch (_: Exception) {
            context.assets.open("$baseName.json.gz").use { ins ->
                GZIPInputStream(ins).use { gz ->
                    BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).readText()
                }
            }
        }
    }

    fun loadSurahs(): List<QuranSurah> {
        cachedSurahs?.let { return it }
        synchronized(this) {
            cachedSurahs?.let { return it }
            val loaded = try {
                val raw = readJsonAsset("quran_uthmani")
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val ayArr = o.getJSONArray("a")
                        val ayList = buildList(ayArr.length()) {
                            for (j in 0 until ayArr.length()) {
                                val a = ayArr.getJSONArray(j)
                                add(
                                    QuranSurahAyah(
                                        numberInSurah = a.getInt(0),
                                        text = a.getString(1),
                                        page = a.getInt(2),
                                        juz = a.getInt(3)
                                    )
                                )
                            }
                        }
                        add(
                            QuranSurah(
                                number = o.getInt("n"),
                                nameAr = o.getString("ar"),
                                nameEn = o.getString("en"),
                                isMeccan = o.getInt("rev") == 1,
                                ayahs = ayList
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
            cachedSurahs = loaded
            return loaded
        }
    }

    fun getSurah(number: Int): QuranSurah? =
        loadSurahs().firstOrNull { it.number == number }

    @Volatile
    private var cachedMushafPages: Map<Int, MushafPage>? = null

    fun getMushafPage(pageNumber: Int): MushafPage? {
        val pages = cachedMushafPages ?: synchronized(this) {
            cachedMushafPages ?: buildMushafPagesIndex().also { cachedMushafPages = it }
        }
        return pages[pageNumber.coerceIn(1, TOTAL_PAGES)]
    }

    private fun buildMushafPagesIndex(): Map<Int, MushafPage> {
        val grouped = LinkedHashMap<Int, MutableList<MushafPageItem>>(TOTAL_PAGES)
        for (surah in loadSurahs()) {
            for (ayah in surah.ayahs) {
                val clean = stripBismillahPrefix(surah.number, ayah.numberInSurah, ayah.text)
                val list = grouped.getOrPut(ayah.page) { mutableListOf() }
                list.add(
                    MushafPageItem(
                        surah = surah,
                        ayah = ayah,
                        cleanText = clean,
                        showSurahHeader = ayah.numberInSurah == 1
                    )
                )
            }
        }
        return grouped.mapValues { (pageNum, items) ->
            val first = items.first()
            MushafPage(
                pageNumber = pageNum,
                juz = first.ayah.juz,
                primarySurahNameAr = first.surah.nameAr.removePrefix("سُورَةُ ").trim(),
                primarySurahNameEn = first.surah.nameEn,
                items = items
            )
        }
    }

    private fun stripBismillahPrefix(surahNumber: Int, ayahNumber: Int, rawText: String): String {
        if (ayahNumber != 1 || surahNumber == 1 || surahNumber == 9) return rawText
        val trimmed = rawText.trimStart()
        // Uthmani bismillah prefix ends with "ٱلرَّحِيمِ " or "الرَّحِيمِ "
        val markers = listOf(
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ ",
            "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ ",
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ "
        )
        for (m in markers) {
            if (trimmed.startsWith(m)) {
                return trimmed.removePrefix(m).trimStart()
            }
        }
        // Fallback: if first 4 space-separated tokens match normalized bismillah
        val parts = trimmed.split(" ", limit = 5)
        if (parts.size >= 5) {
            val headNorm = normalizeArabic(parts.take(4).joinToString(" "))
            if (headNorm.startsWith("بسم الله الرحمن الرحيم")) {
                return parts[4].trimStart()
            }
        }
        return rawText
    }

    fun getTafsir(surahNumber: Int, ayahNumber: Int): String {
        val list = cachedTafsir ?: synchronized(this) {
            cachedTafsir ?: try {
                val raw = readJsonAsset("tafsir_muyassar")
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val inner = arr.getJSONArray(i)
                        add(List(inner.length()) { j -> inner.getString(j) })
                    }
                }.also { cachedTafsir = it }
            } catch (_: Exception) {
                emptyList()
            }
        }
        return list.getOrNull(surahNumber - 1)?.getOrNull(ayahNumber - 1).orEmpty()
    }

    fun searchOffline(query: String, limit: Int = 40): List<QuranSearchHit> {
        val normalizedQuery = normalizeArabic(query)
        if (normalizedQuery.length < 2) return emptyList()
        val hits = mutableListOf<QuranSearchHit>()
        for (surah in loadSurahs()) {
            for (ayah in surah.ayahs) {
                if (normalizeArabic(ayah.text).contains(normalizedQuery)) {
                    hits.add(
                        QuranSearchHit(
                            surahNumber = surah.number,
                            surahNameAr = surah.nameAr,
                            surahNameEn = surah.nameEn,
                            ayahNumber = ayah.numberInSurah,
                            text = ayah.text,
                            page = ayah.page
                        )
                    )
                    if (hits.size >= limit) return hits
                }
            }
        }
        return hits
    }

    fun readBookmark(): QuranBookmark {
        return QuranBookmark(
            surahNumber = prefs.getInt(KEY_BM_SURAH, 1).coerceIn(1, 114),
            ayahNumber = prefs.getInt(KEY_BM_AYAH, 1).coerceAtLeast(1),
            page = prefs.getInt(KEY_BM_PAGE, 1).coerceIn(1, 604),
            juz = prefs.getInt(KEY_BM_JUZ, 1).coerceIn(1, 30),
            surahNameAr = prefs.getString(KEY_BM_NAME_AR, "سُورَةُ ٱلْفَاتِحَةِ") ?: "سُورَةُ ٱلْفَاتِحَةِ",
            surahNameEn = prefs.getString(KEY_BM_NAME_EN, "Al-Faatiha") ?: "Al-Faatiha"
        )
    }

    @Volatile
    private var cachedLayoutPages: List<List<MushafLayoutLine>>? = null

    fun getMushafLayoutPage(pageNumber: Int): List<MushafLayoutLine> {
        val all = cachedLayoutPages ?: synchronized(this) {
            cachedLayoutPages ?: loadMushafLayoutPages().also { cachedLayoutPages = it }
        }
        return all.getOrNull(pageNumber.coerceIn(1, TOTAL_PAGES) - 1).orEmpty()
    }

    private fun loadMushafLayoutPages(): List<List<MushafLayoutLine>> {
        return try {
            val raw = readJsonAsset("mushaf_lines")
            val root = JSONArray(raw)
            buildList(root.length()) {
                for (p in 0 until root.length()) {
                    val pageArr = root.getJSONArray(p)
                    val lines = buildList<MushafLayoutLine>(pageArr.length()) {
                        for (i in 0 until pageArr.length()) {
                            val lineArr = pageArr.getJSONArray(i)
                            val lineNo = lineArr.getInt(0)
                            val second = lineArr.get(1)
                            when (second) {
                                "h" -> add(MushafLayoutLine.SurahHeader(lineNo, lineArr.getInt(2)))
                                "b" -> add(MushafLayoutLine.Basmala(lineNo, lineArr.getInt(2)))
                                is Number -> {
                                    val widthUnits = second.toInt()
                                    val runs = buildList<MushafWordRun>(lineArr.length() - 2) {
                                        for (r in 2 until lineArr.length()) {
                                            val runArr = lineArr.getJSONArray(r)
                                            val sNum = runArr.getInt(0)
                                            val aNum = runArr.getInt(1)
                                            val firstWord = runArr.getInt(2)
                                            val glyphs = buildList<String>(runArr.length() - 3) {
                                                for (g in 3 until runArr.length()) {
                                                    add(runArr.getString(g))
                                                }
                                            }
                                            add(MushafWordRun(sNum, aNum, firstWord, glyphs))
                                        }
                                    }
                                    add(MushafLayoutLine.TextLine(lineNo, widthUnits, runs))
                                }
                            }
                        }
                    }
                    add(lines)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getAyah(surahNumber: Int, ayahNumber: Int): Pair<QuranSurah, QuranSurahAyah>? {
        val surah = getSurah(surahNumber) ?: return null
        val ayah = surah.ayahs.firstOrNull { it.numberInSurah == ayahNumber } ?: return null
        return surah to ayah
    }

    fun saveBookmark(surah: QuranSurah, ayah: QuranSurahAyah) {
        val prevPage = prefs.getInt(KEY_BM_PAGE, 1)
        ensureKhatmaStartRecorded()
        prefs.edit()
            .putInt(KEY_BM_SURAH, surah.number)
            .putInt(KEY_BM_AYAH, ayah.numberInSurah)
            .putInt(KEY_BM_PAGE, ayah.page)
            .putInt(KEY_BM_JUZ, ayah.juz)
            .putString(KEY_BM_NAME_AR, surah.nameAr)
            .putString(KEY_BM_NAME_EN, surah.nameEn)
            .apply()

        if (ayah.page == prevPage + 1) {
            addPagesReadToday(1)
        }
        recordLastReadTimeNow()
    }

    fun savePageProgress(pageNumber: Int): QuranBookmark {
        val p = pageNumber.coerceIn(1, TOTAL_PAGES)
        ensureKhatmaStartRecorded()
        val pageData = getMushafPage(p)
        val first = pageData?.items?.firstOrNull()
        if (first != null) {
            saveBookmark(first.surah, first.ayah)
        } else {
            prefs.edit().putInt(KEY_BM_PAGE, p).apply()
        }
        return readBookmark()
    }

    /**
     * Separate tracker for non-Wird reading (e.g. Friday Surah Al-Kahf, Surah Al-Mulk, or browsing).
     * Never overwrites the user's Daily Wird / Khatma bookmark or Khatma percentage.
     */
    fun readFreeReadBookmark(): QuranBookmark? {
        val page = prefs.getInt(KEY_FREE_PAGE, 0)
        if (page !in 1..TOTAL_PAGES) return null
        return QuranBookmark(
            surahNumber = prefs.getInt(KEY_FREE_SURAH, 1).coerceIn(1, 114),
            ayahNumber = prefs.getInt(KEY_FREE_AYAH, 1).coerceAtLeast(1),
            page = page,
            juz = prefs.getInt(KEY_FREE_JUZ, 1).coerceIn(1, 30),
            surahNameAr = prefs.getString(KEY_FREE_NAME_AR, "الفاتحة") ?: "الفاتحة",
            surahNameEn = prefs.getString(KEY_FREE_NAME_EN, "Al-Faatiha") ?: "Al-Faatiha"
        )
    }

    fun saveFreeReadPage(pageNumber: Int): QuranBookmark? {
        val p = pageNumber.coerceIn(1, TOTAL_PAGES)
        val pageData = getMushafPage(p)
        val first = pageData?.items?.firstOrNull()
        if (first != null) {
            prefs.edit()
                .putInt(KEY_FREE_SURAH, first.surah.number)
                .putInt(KEY_FREE_AYAH, first.ayah.numberInSurah)
                .putInt(KEY_FREE_PAGE, first.ayah.page)
                .putInt(KEY_FREE_JUZ, first.ayah.juz)
                .putString(KEY_FREE_NAME_AR, first.surah.nameAr)
                .putString(KEY_FREE_NAME_EN, first.surah.nameEn)
                .apply()
        } else {
            prefs.edit().putInt(KEY_FREE_PAGE, p).apply()
        }
        return readFreeReadBookmark()
    }

    fun readSavedBookmarks(): List<QuranSavedBookmark> {
        val raw = prefs.getString(KEY_SAVED_BOOKMARKS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        QuranSavedBookmark(
                            id = o.optString("id", "${o.optInt("p")}:${o.optInt("s")}:${o.optInt("a")}"),
                            surahNumber = o.optInt("s", 1).coerceIn(1, 114),
                            ayahNumber = o.optInt("a", 1).coerceAtLeast(1),
                            page = o.optInt("p", 1).coerceIn(1, TOTAL_PAGES),
                            juz = o.optInt("j", 1).coerceIn(1, 30),
                            surahNameAr = o.optString("ar", ""),
                            surahNameEn = o.optString("en", ""),
                            createdAtMillis = o.optLong("t", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.createdAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeSavedBookmarks(list: List<QuranSavedBookmark>) {
        val arr = JSONArray()
        list.take(50).forEach { bm ->
            arr.put(
                JSONObject().apply {
                    put("id", bm.id)
                    put("s", bm.surahNumber)
                    put("a", bm.ayahNumber)
                    put("p", bm.page)
                    put("j", bm.juz)
                    put("ar", bm.surahNameAr)
                    put("en", bm.surahNameEn)
                    put("t", bm.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_SAVED_BOOKMARKS, arr.toString()).apply()
    }

    fun toggleSavedBookmark(
        surahNumber: Int,
        ayahNumber: Int,
        page: Int,
        juz: Int,
        surahNameAr: String,
        surahNameEn: String
    ): Boolean {
        val current = readSavedBookmarks().toMutableList()
        val id = "$page:$surahNumber:$ayahNumber"
        val existingIdx = current.indexOfFirst { it.id == id }
        return if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            writeSavedBookmarks(current)
            false
        } else {
            current.add(
                0,
                QuranSavedBookmark(
                    id = id,
                    surahNumber = surahNumber,
                    ayahNumber = ayahNumber,
                    page = page.coerceIn(1, TOTAL_PAGES),
                    juz = juz.coerceIn(1, 30),
                    surahNameAr = surahNameAr,
                    surahNameEn = surahNameEn,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            writeSavedBookmarks(current)
            true
        }
    }

    fun readWirdRibbonPage(): Int = prefs.getInt(KEY_WIRD_RIBBON_PAGE, 0).coerceIn(0, TOTAL_PAGES)

    fun setWirdRibbonPage(pageNumber: Int) {
        val p = pageNumber.coerceIn(0, TOTAL_PAGES)
        prefs.edit().putInt(KEY_WIRD_RIBBON_PAGE, p).apply()
    }

    /**
     * Single moving crimson Wird ribbon (فاصل الورد):
     * placing it on a new page automatically moves it off the previous page.
     */
    fun toggleWirdRibbonPage(pageNumber: Int): Boolean {
        val p = pageNumber.coerceIn(1, TOTAL_PAGES)
        return if (readWirdRibbonPage() == p) {
            setWirdRibbonPage(0)
            false
        } else {
            setWirdRibbonPage(p)
            true
        }
    }

    fun readAllAyahNotes(): Map<String, String> {
        val raw = prefs.getString(KEY_AYAH_NOTES, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "").trim()
                if (v.isNotEmpty()) map[k] = v
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun readAyahNote(surahNumber: Int, ayahNumber: Int): String =
        readAllAyahNotes()["$surahNumber:$ayahNumber"].orEmpty()

    fun saveAyahNote(surahNumber: Int, ayahNumber: Int, note: String) {
        val map = readAllAyahNotes().toMutableMap()
        val key = "$surahNumber:$ayahNumber"
        val trimmed = note.trim()
        if (trimmed.isEmpty()) map.remove(key) else map[key] = trimmed
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_AYAH_NOTES, obj.toString()).apply()
    }

    fun togglePageBookmark(pageNumber: Int): Boolean = toggleWirdRibbonPage(pageNumber)

    fun removeSavedBookmark(id: String) {
        val current = readSavedBookmarks().filterNot { it.id == id }
        writeSavedBookmarks(current)
    }

    fun readPagesReadToday(): Int {
        val day = prefs.getString(KEY_PAGES_DAY, null)
        return if (day == todayKey()) prefs.getInt(KEY_PAGES_TODAY, 0) else 0
    }

    fun addPagesReadToday(delta: Int) {
        if (delta <= 0) return
        val next = (readPagesReadToday() + delta).coerceAtMost(604)
        prefs.edit()
            .putString(KEY_PAGES_DAY, todayKey())
            .putInt(KEY_PAGES_TODAY, next)
            .apply()
        StreakStatsRepository.getInstance(context).addQuranPagesAllTime(delta)
        val cfg = readConfig()
        if (next >= cfg.dailyPagesGoal) {
            markWirdCompletedToday()
        }
    }

    fun isWirdCompletedToday(): Boolean =
        prefs.getString(KEY_WIRD_DONE_DAY, null) == todayKey()

    fun markWirdCompletedToday() {
        val today = todayKey()
        val already = prefs.getString(KEY_WIRD_DONE_DAY, null) == today
        prefs.edit().putString(KEY_WIRD_DONE_DAY, today).apply()
        StreakStatsRepository.getInstance(context).recordActivity(HabitTrack.QURAN)
        recordLastReadTimeNow()
        if (!already) {
            // Sync with Adhkar 30-day consistency heatmap cleanly
            StructuredAdhkarRepository.getInstance(context).recordTasbihActivity()
        }
    }

    fun recordLastReadTimeNow() {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        prefs.edit()
            .putInt(KEY_WIRD_LAST_HOUR, hour)
            .putInt(KEY_WIRD_LAST_MINUTE, minute)
            .apply()
        if (readConfig().dailyWirdReminderEnabled) {
            app.miad.countdown.widget.CompanionAlertScheduler.rescheduleAll(context)
        }
    }

    fun hasAdaptiveWirdTime(): Boolean = prefs.contains(KEY_WIRD_LAST_HOUR)

    fun readAdaptiveWirdTime(): Pair<Int, Int> {
        val hour = prefs.getInt(KEY_WIRD_LAST_HOUR, 21).coerceIn(0, 23)
        val minute = prefs.getInt(KEY_WIRD_LAST_MINUTE, 0).coerceIn(0, 59)
        return hour to minute
    }

    fun formatAdaptiveWirdTimeLabel(isArabic: Boolean, numeralStyle: NumeralStyle): String {
        val (h, m) = readAdaptiveWirdTime()
        val isPm = h >= 12
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        val raw = String.format(Locale.US, "%d:%02d", h12, m)
        val timeStr = CountdownCalculator.applyNumeralStyle(raw, numeralStyle)
        val suffix = if (isArabic) (if (isPm) "م" else "ص") else (if (isPm) "PM" else "AM")
        return if (hasAdaptiveWirdTime()) {
            if (isArabic) "غداً الساعة $timeStr $suffix (نفس وقت آخر قراءة)"
            else "Tomorrow at $timeStr $suffix (matched to last read)"
        } else {
            if (isArabic) "الساعة $timeStr $suffix (يتضبط تلقائياً حسب وقت قراءتك)"
            else "At $timeStr $suffix (adapts automatically to your reading time)"
        }
    }

    fun toggleWirdCompletedToday(): Boolean {
        return if (isWirdCompletedToday()) {
            prefs.edit().remove(KEY_WIRD_DONE_DAY).apply()
            false
        } else {
            markWirdCompletedToday()
            true
        }
    }

    fun khatmaProgress(): Float {
        val page = readBookmark().page
        return (page.toFloat() / 604f).coerceIn(0f, 1f)
    }

    fun estimatedDaysRemaining(): Int {
        val cfg = readConfig()
        val remPages = (604 - readBookmark().page).coerceAtLeast(0)
        val daily = cfg.dailyPagesGoal.coerceAtLeast(1)
        return ((remPages + daily - 1) / daily)
    }

    fun isFriday(): Boolean =
        Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY

    fun readConfig(): QuranWirdConfig {
        val modeName = prefs.getString(KEY_READER_MODE, QuranReaderMode.CREAM.name)
        val mode = when (modeName) {
            "THEME" -> QuranReaderMode.DARK
            else -> QuranReaderMode.entries.firstOrNull { it.name == modeName } ?: QuranReaderMode.CREAM
        }
        return QuranWirdConfig(
            dailyPagesGoal = prefs.getInt(KEY_DAILY_PAGES, 4).coerceIn(1, 40),
            khatmaDaysGoal = prefs.getInt(KEY_KHATMA_DAYS, 30).coerceIn(7, 365),
            fontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 22f).coerceIn(16f, 34f),
            readerMode = mode,
            dailyWirdReminderEnabled = prefs.getBoolean(KEY_WIRD_REMINDER, false),
            fridayKahfReminderEnabled = prefs.getBoolean(KEY_FRIDAY_KAHF_REMINDER, false),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
        )
    }

    fun saveConfig(config: QuranWirdConfig) {
        prefs.edit()
            .putInt(KEY_DAILY_PAGES, config.dailyPagesGoal.coerceIn(1, 40))
            .putInt(KEY_KHATMA_DAYS, config.khatmaDaysGoal.coerceIn(7, 365))
            .putFloat(KEY_FONT_SIZE, config.fontSizeSp.coerceIn(16f, 34f))
            .putString(KEY_READER_MODE, config.readerMode.name)
            .putBoolean(KEY_WIRD_REMINDER, config.dailyWirdReminderEnabled)
            .putBoolean(KEY_FRIDAY_KAHF_REMINDER, config.fridayKahfReminderEnabled)
            .putBoolean(KEY_KEEP_SCREEN_ON, config.keepScreenOn)
            .apply()
    }

    private fun currentHijriOffsetSafe(): Int =
        runCatching { PrayerRepository.getInstance(context).readConfig().hijriOffsetDays }.getOrDefault(0)

    private fun ensureKhatmaStartRecorded(hijriOffsetDays: Int = currentHijriOffsetSafe()) {
        if (prefs.getString(KEY_KHATMA_START_HIJRI_AR, null).isNullOrBlank()) {
            val todayAr = HijriCalendarHelper.formatHijriAr(System.currentTimeMillis(), hijriOffsetDays)
            prefs.edit().putString(KEY_KHATMA_START_HIJRI_AR, todayAr).apply()
        }
    }

    fun readCurrentKhatmaStartHijriAr(): String? =
        prefs.getString(KEY_KHATMA_START_HIJRI_AR, null)?.takeIf { it.isNotBlank() }

    fun readKhatmaArchive(): List<KhatmaRecord> {
        val raw = prefs.getString(KEY_KHATMA_ARCHIVE, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val num = o.optInt("num", i + 1).coerceAtLeast(1)
                    val finishedMillis = o.optLong("finished_ms", 0L)
                    val finishedAr = o.optString("finished_ar", "")
                    val startedAr = o.optString("started_ar", finishedAr)
                    add(
                        KhatmaRecord(
                            id = o.optString("id", "khatma_${finishedMillis}_$num"),
                            number = num,
                            startedHijriAr = startedAr,
                            finishedHijriAr = finishedAr,
                            finishedEpochMillis = finishedMillis
                        )
                    )
                }
            }.sortedByDescending { it.number }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeKhatmaArchive(records: List<KhatmaRecord>) {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("num", r.number)
                    put("started_ar", r.startedHijriAr)
                    put("finished_ar", r.finishedHijriAr)
                    put("finished_ms", r.finishedEpochMillis)
                }
            )
        }
        prefs.edit().putString(KEY_KHATMA_ARCHIVE, arr.toString()).apply()
    }

    fun recordCompletedKhatma(hijriOffsetDays: Int = 0): KhatmaRecord {
        val now = System.currentTimeMillis()
        val finishedHijriAr = HijriCalendarHelper.formatHijriAr(now, hijriOffsetDays)
        val startedHijriAr = prefs.getString(KEY_KHATMA_START_HIJRI_AR, null)
            ?.takeIf { it.isNotBlank() }
            ?: finishedHijriAr
        val current = readKhatmaArchive().toMutableList()
        val nextNum = (current.maxOfOrNull { it.number } ?: 0) + 1
        val record = KhatmaRecord(
            id = "khatma_${now}_$nextNum",
            number = nextNum,
            startedHijriAr = startedHijriAr,
            finishedHijriAr = finishedHijriAr,
            finishedEpochMillis = now
        )
        current.add(0, record)
        writeKhatmaArchive(current)
        prefs.edit().remove(KEY_KHATMA_START_HIJRI_AR).apply()
        markWirdCompletedToday()
        return record
    }

    fun resetWirdToStart() {
        val startHijri = HijriCalendarHelper.formatHijriAr(System.currentTimeMillis(), currentHijriOffsetSafe())
        prefs.edit()
            .putInt(KEY_BM_SURAH, 1)
            .putInt(KEY_BM_AYAH, 1)
            .putInt(KEY_BM_PAGE, 1)
            .putInt(KEY_BM_JUZ, 1)
            .putString(KEY_BM_NAME_AR, "سُورَةُ ٱلْفَاتِحَةِ")
            .putString(KEY_BM_NAME_EN, "Al-Faatiha")
            .putString(KEY_KHATMA_START_HIJRI_AR, startHijri)
            .apply()
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        const val TOTAL_PAGES = 604
        private const val PREFS_NAME = "miad_quran_wird_prefs"
        private const val KEY_BM_SURAH = "bm_surah"
        private const val KEY_BM_AYAH = "bm_ayah"
        private const val KEY_BM_PAGE = "bm_page"
        private const val KEY_BM_JUZ = "bm_juz"
        private const val KEY_BM_NAME_AR = "bm_name_ar"
        private const val KEY_BM_NAME_EN = "bm_name_en"
        private const val KEY_FREE_SURAH = "free_surah"
        private const val KEY_FREE_AYAH = "free_ayah"
        private const val KEY_FREE_PAGE = "free_page"
        private const val KEY_FREE_JUZ = "free_juz"
        private const val KEY_FREE_NAME_AR = "free_name_ar"
        private const val KEY_FREE_NAME_EN = "free_name_en"
        private const val KEY_SAVED_BOOKMARKS = "saved_bookmarks_json"
        private const val KEY_PAGES_DAY = "pages_day"
        private const val KEY_PAGES_TODAY = "pages_today"
        private const val KEY_WIRD_DONE_DAY = "wird_done_day"
        private const val KEY_WIRD_LAST_HOUR = "wird_last_read_hour"
        private const val KEY_WIRD_LAST_MINUTE = "wird_last_read_minute"
        private const val KEY_WIRD_RIBBON_PAGE = "wird_ribbon_page"
        private const val KEY_AYAH_NOTES = "ayah_notes_json"
        private const val KEY_KHATMA_START_HIJRI_AR = "khatma_start_hijri_ar"
        private const val KEY_KHATMA_ARCHIVE = "khatma_archive_json"
        private const val KEY_DAILY_PAGES = "daily_pages_goal"
        private const val KEY_KHATMA_DAYS = "khatma_days_goal"
        private const val KEY_FONT_SIZE = "reader_font_size"
        private const val KEY_READER_MODE = "reader_mode"
        private const val KEY_WIRD_REMINDER = "daily_wird_reminder"
        private const val KEY_FRIDAY_KAHF_REMINDER = "friday_kahf_reminder"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"

        @Volatile
        private var instance: QuranRepository? = null

        fun getInstance(context: Context): QuranRepository {
            return instance ?: synchronized(this) {
                instance ?: QuranRepository(context.applicationContext).also { instance = it }
            }
        }

        private val DIACRITICS_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

        fun normalizeArabic(input: String): String {
            return input
                .replace(DIACRITICS_REGEX, "")
                .replace("ٱ", "ا")
                .replace("أ", "ا")
                .replace("إ", "ا")
                .replace("آ", "ا")
                .replace("ى", "ي")
                .replace("ة", "ه")
                .trim()
                .lowercase(Locale.US)
        }
    }
}
