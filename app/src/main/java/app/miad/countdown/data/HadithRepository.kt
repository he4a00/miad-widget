package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Calendar

enum class HadithBook(val code: Int, val labelAr: String, val labelEn: String) {
    NAWAWI_40(0, "الأربعون النووية", "40 Nawawi"),
    RIYAD_SALIHIN(1, "رياض الصالحين", "Riyad as-Salihin");

    companion object {
        fun fromCode(code: Int): HadithBook =
            if (code == 0) NAWAWI_40 else RIYAD_SALIHIN
    }
}

enum class HadithTopic(
    val labelAr: String,
    val labelEn: String,
    val keywordsAr: List<String>
) {
    ALL("الكل", "All", emptyList()),
    SERENITY("السكينة والقلب", "Heart & Peace", listOf("القلب", "النية", "النيات", "طمأنينة", "السكينة", "الإخلاص", "الخشوع", "التوكل")),
    MANNERS("الأخلاق", "Manners", listOf("الحياء", "الخلق", "الأخلاق", "الصدق", "الرحمة", "الرفق", "الغيبة", "التواضع", "الغضب", "العفو")),
    PROVISION("الرزق والبركة", "Provision", listOf("الرزق", "الصدقة", "المال", "البركة", "الإنفاق", "الغنى", "الفقر", "القناعة")),
    PATIENCE("الصبر والابتلاء", "Patience", listOf("الصبر", "البلاء", "المصيبة", "الشدة", "الفرج", "الكرب", "الهم", "الحزن")),
    DHIKR("الذكر والدعاء", "Dhikr & Dua", listOf("الذكر", "الدعاء", "الاستغفار", "سبحان", "الحمد", "التسبيح", "الصلاة على النبي", "يدعو")),
    FAMILY("البر والأسرة", "Family", listOf("الوالدين", "الرحم", "الجار", "الزوج", "الأهل", "الأولاد", "صلة"))
}

data class HadithChapter(
    val id: Int,
    val titleAr: String,
    val titleEn: String
)

data class HadithItem(
    val id: Int,
    val book: HadithBook,
    val numberInBook: Int,
    val chapterId: Int,
    val textAr: String,
    val narratorEn: String,
    val textEn: String
) {
    fun reference(isArabic: Boolean, chapterName: String? = null): String {
        return if (isArabic) {
            val base = "${book.labelAr} · حديث $numberInBook"
            if (!chapterName.isNullOrBlank() && book == HadithBook.RIYAD_SALIHIN) "$base · $chapterName" else base
        } else {
            val base = "${book.labelEn} #$numberInBook"
            if (!chapterName.isNullOrBlank() && book == HadithBook.RIYAD_SALIHIN) "$base · $chapterName" else base
        }
    }

    fun shortPreviewAr(maxChars: Int = 135): String {
        val clean = textAr.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= maxChars) clean else clean.take(maxChars).trimEnd() + "…"
    }

    fun shortPreviewEn(maxChars: Int = 135): String {
        val clean = textEn.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= maxChars) clean else clean.take(maxChars).trimEnd() + "…"
    }
}

/**
 * 100% offline Hadith library repository (42 Nawawi + 1,896 Riyad as-Salihin = 1,938 hadiths)
 * bundled in assets/hadith_library.json.
 */
class HadithRepository private constructor(private val appContext: Context) {

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedHadiths: List<HadithItem>? = null

    @Volatile
    private var cachedChapters: List<HadithChapter>? = null

    @Volatile
    private var cachedChapterMap: Map<Int, HadithChapter>? = null

    fun loadAll(): List<HadithItem> {
        cachedHadiths?.let { return it }
        synchronized(this) {
            cachedHadiths?.let { return it }
            try {
                val raw = appContext.assets.open("hadith_library.json").use { ins ->
                    BufferedReader(InputStreamReader(ins, Charsets.UTF_8)).readText()
                }
                val root = JSONObject(raw)
                val chArr = root.getJSONArray("chapters")
                val chapters = buildList(chArr.length()) {
                    for (i in 0 until chArr.length()) {
                        val o = chArr.getJSONObject(i)
                        add(
                            HadithChapter(
                                id = o.getInt("i"),
                                titleAr = o.optString("ar", ""),
                                titleEn = o.optString("en", "")
                            )
                        )
                    }
                }
                val hArr = root.getJSONArray("hadiths")
                val hadiths = buildList(hArr.length()) {
                    for (i in 0 until hArr.length()) {
                        val o = hArr.getJSONObject(i)
                        add(
                            HadithItem(
                                id = o.getInt("id"),
                                book = HadithBook.fromCode(o.optInt("b", 1)),
                                numberInBook = o.optInt("n", i + 1),
                                chapterId = o.optInt("c", 0),
                                textAr = o.optString("ar", ""),
                                narratorEn = o.optString("nar", ""),
                                textEn = o.optString("en", "")
                            )
                        )
                    }
                }
                cachedChapters = chapters
                cachedChapterMap = chapters.associateBy { it.id }
                cachedHadiths = hadiths
                return hadiths
            } catch (_: Exception) {
                return emptyList()
            }
        }
    }

    fun loadChapters(): List<HadithChapter> {
        if (cachedChapters == null) loadAll()
        return cachedChapters.orEmpty()
    }

    fun chapterFor(chapterId: Int): HadithChapter? {
        if (cachedChapterMap == null) loadAll()
        return cachedChapterMap?.get(chapterId)
    }

    fun getById(id: Int): HadithItem? = loadAll().firstOrNull { it.id == id }

    fun nawawi40(): List<HadithItem> = loadAll().filter { it.book == HadithBook.NAWAWI_40 }

    fun riyadForChapter(chapterId: Int): List<HadithItem> =
        loadAll().filter { it.book == HadithBook.RIYAD_SALIHIN && it.chapterId == chapterId }

    /**
     * Picks a concise, inspiring Hadith for Today (favors crisp Nawawi & medium-length Riyad hadiths
     * so widgets, notifications, and daily hero cards always read cleanly).
     */
    fun dailyHadith(nowMillis: Long = System.currentTimeMillis()): HadithItem {
        val all = loadAll()
        if (all.isEmpty()) {
            return HadithItem(
                id = 1,
                book = HadithBook.NAWAWI_40,
                numberInBook = 1,
                chapterId = 0,
                textAr = "«إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى» (متفق عليه).",
                narratorEn = "Umar ibn al-Khattab (RA) reported:",
                textEn = "Actions are judged by intentions, and every person will have what they intended."
            )
        }
        val pool = all.filter { it.book == HadithBook.NAWAWI_40 || it.textAr.length in 70..340 }
            .ifEmpty { all }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daySeed = cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR)
        val shuffleOffset = prefs.getInt(KEY_SHUFFLE_OFFSET, 0)
        val idx = ((daySeed + shuffleOffset) % pool.size + pool.size) % pool.size
        return pool[idx]
    }

    fun shuffleDailyHadith(): HadithItem {
        val cur = prefs.getInt(KEY_SHUFFLE_OFFSET, 0)
        prefs.edit().putInt(KEY_SHUFFLE_OFFSET, cur + 1).apply()
        return dailyHadith()
    }

    fun searchOffline(query: String, limit: Int = 50): List<HadithItem> {
        val qAr = QuranRepository.normalizeArabic(query)
        val qEn = query.trim().lowercase()
        if (qAr.length < 2 && qEn.length < 2) return emptyList()
        val hits = mutableListOf<HadithItem>()
        for (h in loadAll()) {
            val matchAr = qAr.length >= 2 && QuranRepository.normalizeArabic(h.textAr).contains(qAr)
            val matchEn = qEn.length >= 2 && (h.textEn.lowercase().contains(qEn) || h.narratorEn.lowercase().contains(qEn))
            if (matchAr || matchEn) {
                hits.add(h)
                if (hits.size >= limit) break
            }
        }
        return hits
    }

    fun filterByTopic(topic: HadithTopic, limit: Int = 80): List<HadithItem> {
        val all = loadAll()
        if (topic == HadithTopic.ALL) return all
        val normKeys = topic.keywordsAr.map { QuranRepository.normalizeArabic(it) }
        val matched = mutableListOf<HadithItem>()
        for (h in all) {
            val normText = QuranRepository.normalizeArabic(h.textAr)
            if (normKeys.any { k -> normText.contains(k) }) {
                matched.add(h)
                if (matched.size >= limit) break
            }
        }
        return matched
    }

    fun readFavoriteIds(): Set<Int> {
        val raw = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        return raw.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun isFavorite(hadithId: Int): Boolean = readFavoriteIds().contains(hadithId)

    fun toggleFavorite(hadithId: Int): Boolean {
        val current = readFavoriteIds().toMutableSet()
        val added = if (current.contains(hadithId)) {
            current.remove(hadithId)
            false
        } else {
            current.add(hadithId)
            true
        }
        prefs.edit().putStringSet(KEY_FAVORITES, current.map { it.toString() }.toSet()).apply()
        return added
    }

    fun readCompletedIds(): Set<Int> {
        val raw = prefs.getStringSet(KEY_READ_IDS, emptySet()).orEmpty()
        return raw.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun toggleRead(hadithId: Int): Boolean {
        val current = readCompletedIds().toMutableSet()
        val nowRead = if (current.contains(hadithId)) {
            current.remove(hadithId)
            false
        } else {
            current.add(hadithId)
            true
        }
        prefs.edit().putStringSet(KEY_READ_IDS, current.map { it.toString() }.toSet()).apply()
        if (nowRead) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.HADITH)
        }
        return nowRead
    }

    fun readAllNotes(): Map<Int, String> {
        val raw = prefs.getString(KEY_NOTES_JSON, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = LinkedHashMap<Int, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val id = k.toIntOrNull() ?: continue
                val v = obj.optString(k, "").trim()
                if (v.isNotEmpty()) map[id] = v
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun readNote(hadithId: Int): String = readAllNotes()[hadithId].orEmpty()

    fun saveNote(hadithId: Int, note: String) {
        val map = readAllNotes().toMutableMap()
        val trimmed = note.trim()
        if (trimmed.isEmpty()) map.remove(hadithId) else map[hadithId] = trimmed
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k.toString(), v) }
        prefs.edit().putString(KEY_NOTES_JSON, obj.toString()).apply()
    }

    fun readFontSizeSp(): Float = prefs.getFloat(KEY_FONT_SIZE, 19f).coerceIn(15f, 28f)

    fun saveFontSizeSp(sp: Float) {
        prefs.edit().putFloat(KEY_FONT_SIZE, sp.coerceIn(15f, 28f)).apply()
    }

    fun isDailyNotificationEnabled(): Boolean = prefs.getBoolean(KEY_DAILY_NOTIF, false)

    fun setDailyNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_NOTIF, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "miad_hadith_prefs"
        private const val KEY_FAVORITES = "favorite_ids"
        private const val KEY_READ_IDS = "completed_read_ids"
        private const val KEY_NOTES_JSON = "hadith_notes_json"
        private const val KEY_SHUFFLE_OFFSET = "daily_shuffle_offset"
        private const val KEY_FONT_SIZE = "reader_font_size_sp"
        private const val KEY_DAILY_NOTIF = "daily_hadith_notif"

        @Volatile
        private var instance: HadithRepository? = null

        fun getInstance(context: Context): HadithRepository {
            return instance ?: synchronized(this) {
                instance ?: HadithRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
