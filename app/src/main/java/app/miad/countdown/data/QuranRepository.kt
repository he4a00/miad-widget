package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream

enum class QuranReaderMode(val labelAr: String, val labelEn: String) {
    THEME("الثيم", "Theme"),
    SEPIA("ورق دافئ", "Sepia"),
    OLED("داكن OLED", "OLED")
}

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
    val readerMode: QuranReaderMode = QuranReaderMode.THEME,
    val dailyWirdReminderEnabled: Boolean = false,
    val fridayKahfReminderEnabled: Boolean = false
)

data class QuranSearchHit(
    val surahNumber: Int,
    val surahNameAr: String,
    val surahNameEn: String,
    val ayahNumber: Int,
    val text: String,
    val page: Int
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

    fun saveBookmark(surah: QuranSurah, ayah: QuranSurahAyah) {
        val prevPage = prefs.getInt(KEY_BM_PAGE, 1)
        prefs.edit()
            .putInt(KEY_BM_SURAH, surah.number)
            .putInt(KEY_BM_AYAH, ayah.numberInSurah)
            .putInt(KEY_BM_PAGE, ayah.page)
            .putInt(KEY_BM_JUZ, ayah.juz)
            .putString(KEY_BM_NAME_AR, surah.nameAr)
            .putString(KEY_BM_NAME_EN, surah.nameEn)
            .apply()

        if (ayah.page > prevPage) {
            addPagesReadToday(ayah.page - prevPage)
        }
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
        if (!already) {
            // Sync with Adhkar 30-day consistency heatmap cleanly
            StructuredAdhkarRepository.getInstance(context).recordTasbihActivity()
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
        val modeName = prefs.getString(KEY_READER_MODE, QuranReaderMode.THEME.name)
        val mode = QuranReaderMode.entries.firstOrNull { it.name == modeName } ?: QuranReaderMode.THEME
        return QuranWirdConfig(
            dailyPagesGoal = prefs.getInt(KEY_DAILY_PAGES, 4).coerceIn(1, 40),
            khatmaDaysGoal = prefs.getInt(KEY_KHATMA_DAYS, 30).coerceIn(7, 365),
            fontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 22f).coerceIn(16f, 34f),
            readerMode = mode,
            dailyWirdReminderEnabled = prefs.getBoolean(KEY_WIRD_REMINDER, false),
            fridayKahfReminderEnabled = prefs.getBoolean(KEY_FRIDAY_KAHF_REMINDER, false)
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
        private const val KEY_PAGES_DAY = "pages_day"
        private const val KEY_PAGES_TODAY = "pages_today"
        private const val KEY_WIRD_DONE_DAY = "wird_done_day"
        private const val KEY_DAILY_PAGES = "daily_pages_goal"
        private const val KEY_KHATMA_DAYS = "khatma_days_goal"
        private const val KEY_FONT_SIZE = "reader_font_size"
        private const val KEY_READER_MODE = "reader_mode"
        private const val KEY_WIRD_REMINDER = "daily_wird_reminder"
        private const val KEY_FRIDAY_KAHF_REMINDER = "friday_kahf_reminder"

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
