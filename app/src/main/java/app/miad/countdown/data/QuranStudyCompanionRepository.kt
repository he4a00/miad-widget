package app.miad.countdown.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

data class SurahEssence(
    val surahNumber: Int,
    val eraAr: String,
    val axisAr: String,
    val outlineAr: List<String>,
    val virtueAr: String
)

data class MutashabihatSibling(
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahNameAr: String,
    val surahNameEn: String,
    val text: String,
    val page: Int
)

data class MutashabihatMatch(
    val noteAr: String,
    val siblings: List<MutashabihatSibling>
)

private data class MutashabihatGroupRaw(
    val noteAr: String,
    val verses: List<Pair<Int, Int>>
)

/**
 * 100% offline Quran Study Companion repository:
 * - Surah Essence (مقاصد السور) for all 114 Surahs loaded lazily from assets/surah_essence.json
 * - Curated Mutashabihat (المتشابهات اللفظية) loaded lazily from assets/quran_mutashabihat.json
 * - Word-level Uthmani Arabic LCS diff helper preserving full diacritics for display
 */
object QuranStudyCompanionRepository {

    private const val ASSET_SURAH_ESSENCE = "surah_essence.json"
    private const val ASSET_MUTASHABIHAT = "quran_mutashabihat.json"

    @Volatile
    private var cachedEssences: Map<Int, SurahEssence>? = null

    @Volatile
    private var cachedMutashabihatIndex: Map<String, List<MutashabihatGroupRaw>>? = null

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val UTHMANI_STRIP_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u06D6-\\u06ED\\u0640\\uFEFF]")
    private val NON_LETTER_REGEX = Regex("[^\\u0621-\\u063A\\u0641-\\u064A]")

    fun getSurahEssence(context: Context, surahNumber: Int): SurahEssence? {
        if (surahNumber !in 1..114) return null
        val map = cachedEssences ?: synchronized(this) {
            cachedEssences ?: loadSurahEssences(context.applicationContext).also { cachedEssences = it }
        }
        return map[surahNumber]
    }

    fun getMutashabihatForAyah(
        context: Context,
        surahNumber: Int,
        ayahNumber: Int
    ): List<MutashabihatMatch> {
        val index = cachedMutashabihatIndex ?: synchronized(this) {
            cachedMutashabihatIndex ?: loadMutashabihatIndex(context.applicationContext).also {
                cachedMutashabihatIndex = it
            }
        }
        val key = "$surahNumber:$ayahNumber"
        val rawGroups = index[key].orEmpty()
        if (rawGroups.isEmpty()) return emptyList()

        val quranRepo = QuranRepository.getInstance(context.applicationContext)
        return rawGroups.mapNotNull { group ->
            val siblings = group.verses.mapNotNull { (sNum, aNum) ->
                if (sNum == surahNumber && aNum == ayahNumber) return@mapNotNull null
                val resolved = quranRepo.getAyah(sNum, aNum) ?: return@mapNotNull null
                val (surah, ayah) = resolved
                MutashabihatSibling(
                    surahNumber = surah.number,
                    ayahNumber = ayah.numberInSurah,
                    surahNameAr = surah.nameAr.removePrefix("سُورَةُ ").trim(),
                    surahNameEn = surah.nameEn,
                    text = stripBismillahPrefix(surah.number, ayah.numberInSurah, ayah.text),
                    page = ayah.page
                )
            }
            if (siblings.isEmpty()) null else MutashabihatMatch(noteAr = group.noteAr, siblings = siblings)
        }
    }

    /**
     * Strips leading Bismillah on ayah 1 (except Al-Fatihah and At-Tawbah) so diffing and display
     * focus purely on the verse body itself.
     */
    fun stripBismillahPrefix(surahNumber: Int, ayahNumber: Int, rawText: String): String {
        val cleaned = rawText.trimStart('\uFEFF', ' ')
        if (ayahNumber != 1 || surahNumber == 1 || surahNumber == 9) return cleaned
        val parts = cleaned.split(WHITESPACE_REGEX, limit = 5)
        if (parts.size >= 5) {
            val headNorm = parts.take(4).joinToString(" ") { normalizeWordForDiff(it) }
            if (headNorm == "بسم الله الرحمن الرحيم") {
                return parts[4].trimStart()
            }
        }
        return cleaned
    }

    /**
     * Computes word-level LCS diff spans between [baseText] and [siblingText].
     * Strips Uthmani diacritics and orthographic variants solely for comparison while preserving
     * full original Uthmani text for display.
     *
     * @return List of (displayWord, isDifferent) pairs for every token in [siblingText].
     * Standalone Quranic pause/ornament marks (e.g. ۗ, ۖ, ۞) are preserved with isDifferent = false.
     */
    fun computeWordDiffSpans(baseText: String, siblingText: String): List<Pair<String, Boolean>> {
        val siblingTokens = siblingText.trimStart('\uFEFF').trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (siblingTokens.isEmpty()) return emptyList()

        val baseNorms = baseText.trimStart('\uFEFF').trim()
            .split(WHITESPACE_REGEX)
            .map { normalizeWordForDiff(it) }
            .filter { it.isNotEmpty() }

        val sibContentIndices = ArrayList<Int>(siblingTokens.size)
        val sibNorms = ArrayList<String>(siblingTokens.size)
        for (i in siblingTokens.indices) {
            val norm = normalizeWordForDiff(siblingTokens[i])
            if (norm.isNotEmpty()) {
                sibContentIndices.add(i)
                sibNorms.add(norm)
            }
        }

        if (baseNorms.isEmpty() || sibNorms.isEmpty()) {
            return siblingTokens.map { it to false }
        }

        // Standard DP Longest Common Subsequence (LCS) to align matching word spine & detect swaps/edits
        val n = baseNorms.size
        val m = sibNorms.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (baseNorms[i] == sibNorms[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val matchedSibContent = BooleanArray(m)
        var i = 0
        var j = 0
        while (i < n && j < m) {
            if (baseNorms[i] == sibNorms[j]) {
                matchedSibContent[j] = true
                i++
                j++
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                i++
            } else {
                j++
            }
        }

        val isTokenDifferent = BooleanArray(siblingTokens.size)
        for (k in sibContentIndices.indices) {
            if (!matchedSibContent[k]) {
                isTokenDifferent[sibContentIndices[k]] = true
            }
        }

        return siblingTokens.mapIndexed { idx, token ->
            token to isTokenDifferent[idx]
        }
    }

    private fun normalizeWordForDiff(rawWord: String): String {
        if (rawWord.isBlank()) return ""
        val sb = StringBuilder(rawWord.length)
        var prevBase = '\u0000'
        for (ch in rawWord) {
            when (ch) {
                '\u0670' -> { // Dagger Alef: treat as Alef unless sitting on Alif Maqsura or Waw (e.g. علىٰ / الصلوٰة)
                    if (prevBase != 'ى' && prevBase != 'و' && prevBase != 'ي') {
                        sb.append('ا')
                        prevBase = 'ا'
                    }
                }
                '\u06E6' -> { // Uthmani small yaa (e.g. إِبْرَٰهِۦمَ)
                    sb.append('ي')
                    prevBase = 'ي'
                }
                else -> {
                    sb.append(ch)
                    if (ch in '\u0621'..'\u064A' || ch == 'ٱ') {
                        prevBase = ch
                    }
                }
            }
        }
        val stripped = UTHMANI_STRIP_REGEX.replace(sb.toString(), "")
            .replace("ٱ", "ا")
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ى", "ي")
            .replace("ة", "ه")
            .replace("ؤ", "و")
            .replace("ئ", "ي")
            .lowercase(Locale.US)
        return NON_LETTER_REGEX.replace(stripped, "")
    }

    private fun loadSurahEssences(context: Context): Map<Int, SurahEssence> {
        return try {
            val raw = context.assets.open(ASSET_SURAH_ESSENCE).use { ins ->
                BufferedReader(InputStreamReader(ins, Charsets.UTF_8)).readText()
            }
            val arr = JSONArray(raw)
            val map = HashMap<Int, SurahEssence>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val sNum = o.optInt("s", 0)
                if (sNum !in 1..114) continue
                val outlineArr = o.optJSONArray("outline")
                val bullets = if (outlineArr != null) {
                    List(outlineArr.length()) { idx -> outlineArr.optString(idx, "").trim() }
                        .filter { it.isNotEmpty() }
                } else {
                    emptyList()
                }
                map[sNum] = SurahEssence(
                    surahNumber = sNum,
                    eraAr = o.optString("era", "").trim(),
                    axisAr = o.optString("axis", "").trim(),
                    outlineAr = bullets,
                    virtueAr = o.optString("virtue", "").trim()
                )
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun loadMutashabihatIndex(context: Context): Map<String, List<MutashabihatGroupRaw>> {
        return try {
            val raw = context.assets.open(ASSET_MUTASHABIHAT).use { ins ->
                BufferedReader(InputStreamReader(ins, Charsets.UTF_8)).readText()
            }
            val root = JSONObject(raw)
            val groupsArr = root.optJSONArray("groups") ?: return emptyMap()
            val index = HashMap<String, MutableList<MutashabihatGroupRaw>>(groupsArr.length() * 3)
            for (i in 0 until groupsArr.length()) {
                val g = groupsArr.getJSONObject(i)
                val note = g.optString("note", "").trim()
                val versesArr = g.optJSONArray("verses") ?: continue
                val parsedVerses = ArrayList<Pair<Int, Int>>(versesArr.length())
                for (j in 0 until versesArr.length()) {
                    val vKey = versesArr.optString(j, "").trim()
                    val sep = vKey.indexOf(':')
                    if (sep <= 0 || sep >= vKey.length - 1) continue
                    val sNum = vKey.substring(0, sep).toIntOrNull() ?: continue
                    val aNum = vKey.substring(sep + 1).toIntOrNull() ?: continue
                    if (sNum in 1..114 && aNum >= 1) {
                        parsedVerses.add(sNum to aNum)
                    }
                }
                if (parsedVerses.size < 2) continue
                val groupRaw = MutashabihatGroupRaw(noteAr = note, verses = parsedVerses)
                for ((sNum, aNum) in parsedVerses) {
                    val key = "$sNum:$aNum"
                    index.getOrPut(key) { mutableListOf() }.add(groupRaw)
                }
            }
            index
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
