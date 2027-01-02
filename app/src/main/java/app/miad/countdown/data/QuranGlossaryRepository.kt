package app.miad.countdown.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class QuranWordMeaning(
    val wordAr: String,
    val meaningAr: String,
    val meaningEn: String
)

/**
 * Word-by-word & Gharib al-Quran (غريب القرآن) study repository.
 * Combines an instant zero-latency curated offline dictionary (~210 common & rare Quranic words)
 * with disk-cached Quran.com v4 word-by-word meanings fetched on Dispatchers.IO (4s timeout).
 */
class QuranGlossaryRepository private constructor(private val context: Context) {

    private fun cacheFile(surah: Int, ayah: Int): File {
        val dir = File(context.applicationContext.filesDir, "glossary_cache").apply { mkdirs() }
        return File(dir, "${surah}_${ayah}.json")
    }

    /**
     * Instant zero-latency lookup against the offline curated Gharib al-Quran dictionary.
     */
    fun lookupOfflineInstant(ayahTextAr: String): List<QuranWordMeaning> {
        if (ayahTextAr.isBlank()) return emptyList()
        val seenKeys = LinkedHashSet<String>()
        val results = mutableListOf<QuranWordMeaning>()
        val tokens = ayahTextAr.trim().split(WHITESPACE_REGEX)
        for (rawToken in tokens) {
            val displayWord = rawToken.trim().replace(STOP_MARKS_REGEX, "").trim()
            if (displayWord.isEmpty()) continue
            val match = findOfflineEntry(displayWord)
            if (match != null && seenKeys.add(match.first)) {
                results.add(
                    QuranWordMeaning(
                        wordAr = displayWord,
                        meaningAr = match.second.first,
                        meaningEn = match.second.second
                    )
                )
            }
        }
        return results
    }

    /**
     * Returns full word-by-word meanings for an ayah:
     * 1. Reads disk cache if available (enriched with Arabic Gharib meanings).
     * 2. Otherwise fetches Quran.com v4 API on Dispatchers.IO with a 4s timeout and caches to disk.
     * 3. Falls back seamlessly to the curated offline Gharib al-Quran glossary when offline.
     */
    suspend fun lookupWordsForAyah(
        surah: Int,
        ayah: Int,
        ayahTextAr: String
    ): List<QuranWordMeaning> = withContext(Dispatchers.IO) {
        readDiskCache(surah, ayah)?.takeIf { it.isNotEmpty() }?.let { cached ->
            return@withContext enrichWithOfflineArabic(cached)
        }

        val remote = fetchFromQuranComV4(surah, ayah)
        if (!remote.isNullOrEmpty()) {
            val enriched = enrichWithOfflineArabic(remote)
            writeDiskCache(surah, ayah, enriched)
            return@withContext enriched
        }

        lookupOfflineInstant(ayahTextAr)
    }

    private fun enrichWithOfflineArabic(words: List<QuranWordMeaning>): List<QuranWordMeaning> {
        return words.map { item ->
            if (item.meaningAr.isNotBlank()) {
                item
            } else {
                val match = findOfflineEntry(item.wordAr)
                if (match != null) {
                    item.copy(
                        meaningAr = match.second.first,
                        meaningEn = item.meaningEn.ifBlank { match.second.second }
                    )
                } else {
                    item
                }
            }
        }
    }

    private fun readDiskCache(surah: Int, ayah: Int): List<QuranWordMeaning>? {
        val f = cacheFile(surah, ayah)
        if (!f.exists() || f.length() < 4L) return null
        return runCatching {
            val arr = JSONArray(f.readText())
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val w = o.optString("w", "").trim()
                    if (w.isNotEmpty()) {
                        add(
                            QuranWordMeaning(
                                wordAr = w,
                                meaningAr = o.optString("ar", ""),
                                meaningEn = o.optString("en", "")
                            )
                        )
                    }
                }
            }
        }.getOrNull()
    }

    private fun writeDiskCache(surah: Int, ayah: Int, words: List<QuranWordMeaning>) {
        runCatching {
            val arr = JSONArray()
            words.forEach { w ->
                arr.put(
                    JSONObject().apply {
                        put("w", w.wordAr)
                        put("ar", w.meaningAr)
                        put("en", w.meaningEn)
                    }
                )
            }
            cacheFile(surah, ayah).writeText(arr.toString())
        }
    }

    private fun fetchFromQuranComV4(surah: Int, ayah: Int): List<QuranWordMeaning>? {
        val urlStr = "https://api.quran.com/api/v4/verses/by_key/$surah:$ayah?words=true&word_fields=text_uthmani,translation"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "MiadQuran/39.0")
                instanceFollowRedirects = true
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val verse = JSONObject(body).optJSONObject("verse") ?: return null
            val wordsArr = verse.optJSONArray("words") ?: return null
            buildList(wordsArr.length()) {
                for (i in 0 until wordsArr.length()) {
                    val wObj = wordsArr.getJSONObject(i)
                    val charType = wObj.optString("char_type_name", "word")
                    if (charType != "word") continue
                    val wordAr = wObj.optString("text_uthmani", "").trim()
                    if (wordAr.isEmpty()) continue
                    val meaningEn = wObj.optJSONObject("translation")?.optString("text", "").orEmpty().trim()
                    val offlineMatch = findOfflineEntry(wordAr)
                    add(
                        QuranWordMeaning(
                            wordAr = wordAr,
                            meaningAr = offlineMatch?.second?.first.orEmpty(),
                            meaningEn = meaningEn.ifBlank { offlineMatch?.second?.second.orEmpty() }
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun findOfflineEntry(rawWord: String): Pair<String, Pair<String, String>>? {
        val norm = QuranRepository.normalizeArabic(rawWord.replace(STOP_MARKS_REGEX, ""))
        if (norm.length < 2) return null

        OFFLINE_GLOSSARY[norm]?.let { return norm to it }

        // Strip common Arabic proclitics (prefixes) longest-first
        for (prefix in ARABIC_PREFIXES) {
            if (norm.startsWith(prefix) && norm.length - prefix.length >= 3) {
                val stripped = norm.removePrefix(prefix)
                OFFLINE_GLOSSARY[stripped]?.let { return stripped to it }
                // Try prefix + common pronoun suffix combination
                matchSuffix(stripped)?.let { return it }
            }
        }

        // Try common suffixes directly
        matchSuffix(norm)?.let { return it }

        return null
    }

    private fun matchSuffix(word: String): Pair<String, Pair<String, String>>? {
        for (suffix in ARABIC_SUFFIXES) {
            if (word.endsWith(suffix) && word.length - suffix.length >= 3) {
                val stem = word.removeSuffix(suffix)
                OFFLINE_GLOSSARY[stem]?.let { return stem to it }
            }
        }
        return null
    }

    companion object {
        private const val TIMEOUT_MS = 4_000
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val STOP_MARKS_REGEX = Regex("[\\u06D6-\\u06ED\\u06DD\\u06DE\\u06E9\\uFD3E\\uFD3F،؛؟.,:()\\[\\]]")

        private val ARABIC_PREFIXES = listOf(
            "وبال", "فبال", "ولل", "فلل", "وال", "فال", "بال", "كال", "لال",
            "ال", "لل", "وب", "فب", "ول", "فل", "و", "ف", "ب", "ل", "ك", "س"
        )

        private val ARABIC_SUFFIXES = listOf(
            "هما", "كم", "هم", "هن", "نا", "ها", "ون", "ين", "ان", "ات", "ه", "ك"
        )

        @Volatile
        private var instance: QuranGlossaryRepository? = null

        fun getInstance(context: Context): QuranGlossaryRepository {
            return instance ?: synchronized(this) {
                instance ?: QuranGlossaryRepository(context.applicationContext).also { instance = it }
            }
        }

        /**
         * Curated offline dictionary of ~210 common & rare Quranic words (غريب القرآن),
         * normalized via QuranRepository.normalizeArabic for instant zero-latency matching.
         */
        private val OFFLINE_GLOSSARY: Map<String, Pair<String, String>> by lazy {
            RAW_ENTRIES.associate { (word, meaningAr, meaningEn) ->
                QuranRepository.normalizeArabic(word) to (meaningAr to meaningEn)
            }
        }

        private val RAW_ENTRIES: List<Triple<String, String, String>> = listOf(
            // Al-Fatihah & Core Opening Terms
            Triple("الحمد", "الثناء على الله بصفات الكمال محبة وتعظيماً", "All praise and gratitude"),
            Triple("العالمين", "كل ما سوى الله من الخلائق والأمم", "All the worlds and creation"),
            Triple("الرحمن", "ذو الرحمة الواسعة الشاملة لجميع الخلق", "The Most Gracious"),
            Triple("الرحيم", "ذو الرحمة الواصلة الخاصة بالمؤمنين", "The Most Merciful"),
            Triple("الصراط", "الطريق الواضح الواسع الذي لا اعوجاج فيه", "The clear, straight path"),
            Triple("المستقيم", "القويم المعتدل الموصل إلى رضا الله", "The upright, straight"),
            Triple("المغضوب", "من عرف الحق وعانده فاستحق غضب الله", "Those who earned wrath"),
            Triple("الضالين", "التائهون عن طريق الحق بجهل وغفلة", "Those who went astray"),
            Triple("ريب", "شك وارتياب وتردد", "Doubt or uncertainty"),
            Triple("المتقين", "الذين يجعلون بينهم وبين عذاب الله وقاية بطاعته", "The God-conscious / righteous"),
            Triple("الغيب", "كل ما غاب عن الحواس وأخبر به الوحي", "The Unseen"),
            Triple("المفلحون", "الفائزون بالمطلوب والناجون من المرهوب", "The successful / prosperous"),
            Triple("يوقنون", "يصدقون تصديقاً جازماً لا شك فيه", "They have firm certainty"),

            // Al-Baqarah & Major Pillars
            Triple("غشاوة", "غطاء وستار يحجب عن رؤية الحق", "A veil or covering"),
            Triple("طغيانهم", "تجاوزهم الحد في الكفر والعصيان", "Their transgression"),
            Triple("يعمهون", "يترددون في الضلالة حائرين عميان البصيرة", "Wandering blindly in confusion"),
            Triple("صيب", "مطر شديد ينزل من السحاب", "A heavy rainstorm"),
            Triple("سفهاء", "ضعاف العقول والتدبير وسريعو الطيش", "Foolish / weak in judgment"),
            Triple("أندادا", "أمثالا ونظراء يُعبدون من دون الله", "Rivals or equals"),
            Triple("ميثاق", "العهد المؤكد الموثق الذي لا يجوز نقضه", "Solemn covenant"),
            Triple("خاشعين", "خاضعين متواضعين لله بقلوبهم وجوارحهم", "Humble and submissive"),
            Triple("المن", "طعام حلو كالعسل أنزله الله على بني إسرائيل", "Manna (heavenly sweet food)"),
            Triple("السلوى", "طائر شبيه بالسمانى رزقهم الله به في التيه", "Quails"),
            Triple("فاقع", "شديد الصفرة صافٍ يسر الناظرين", "Bright, intense yellow"),
            Triple("شية", "علامة أو لون يخالف سائر اللون", "Blemish or spot of another color"),
            Triple("هزوا", "سخرية واستهزاء", "Mockery or ridicule"),
            Triple("أماني", "أكاذيب وأباطيل يشتهونها بغير علم", "Wishful fancies / false hopes"),
            Triple("بهتان", "الكذب الشنيع الذي يُبهت منه السامع", "Gross slander / falsehood"),
            Triple("الطاغوت", "كل ما عُبد أو أُطيع من دون الله متجاوزاً الحد", "False deities / tyranny"),
            Triple("العروة", "الممسك الوثيق الذي يُتعلق به", "The firm handhold"),
            Triple("الوثقى", "المحكمة القوية التي لا تنقطع", "Most trustworthy / unbreakable"),
            Triple("انفصام", "انقطاع وانكسار", "Breaking apart / snapping"),
            Triple("القيوم", "القائم بنفسه المقيم لكل ما سواه بتدبيره", "The Sustainer of all existence"),
            Triple("سنة", "النعاس الخفيف الذي يسبق النوم", "Drowsiness / slumber"),
            Triple("الكرسي", "موضع قدمي الرب جل جلاله وعظمته وسعته", "The Footstool / Seat of Sovereignty"),
            Triple("يؤوده", "يثقله ويشق عليه ويتعبه", "Tires or burdens Him"),
            Triple("يمحق", "ينقص ويمحو البركة ويذهب بها", "Destroys / deprives of blessing"),
            Triple("وسعها", "طاقتها وقدرتها دون مشقة فادحة", "Its capacity / ability"),
            Triple("إصرا", "عبئاً ثقيلاً وتكليفاً شاقاً", "A heavy burden"),

            // Surah Al-Kahf
            Triple("عوجا", "ميلاً أو انحرافاً أو تناقضاً", "Crookedness or deviation"),
            Triple("قيما", "مستقيماً معتدلاً قيّماً بمصالح الخلق", "Straight and upright"),
            Triple("باخع", "مهلك نفسك وقاتلها شدةً من الحزن", "Consuming yourself with grief"),
            Triple("صعيدا", "تراباً وأرضاً مستوية لا نبات فيها", "Barren dust / level ground"),
            Triple("جرزا", "أرضاً يابسة جرداء لا عشب فيها", "Barren and lifeless"),
            Triple("الرقيم", "اللوح المكتوب فيه أسماء أصحاب الكهف وقصتهم", "The Inscription / Tablet"),
            Triple("مرفقا", "ما يُرتفق ويُنتفع به من التيسير والراحة", "Ease and provision"),
            Triple("تزاور", "تميل وتنحرف عنهم فلا تصيبهم بحرها", "Inclines away"),
            Triple("تقرضهم", "تتجاوزهم وتتركهم عن جهة الشمال", "Passes them by"),
            Triple("فجوة", "متسع وفناء فسيح داخل الكهف", "An open spacious area"),
            Triple("الوصيد", "فناء الكهف وبابه وعتبته", "The threshold / entrance"),
            Triple("شططا", "قولاً بعيداً عن الحق مفرطاً في الباطل", "An outrageous untruth"),
            Triple("سرادقها", "سورها وحائطها المحيط بها من النار", "Its enclosing walls / pavilion"),
            Triple("المهل", "المعدن المذاب أو عكر الزيت شديد الحرارة", "Molten metal / scalding oil"),
            Triple("أرائك", "الأسرّة المزيّنة بالستور الفاخرة", "Adorned couches / thrones"),
            Triple("سندس", "الحرير الرقيق الناعم", "Fine green silk"),
            Triple("إستبرق", "الحرير الغليظ المنسوج بالذهب", "Thick silk brocade"),
            Triple("أكنة", "أغطية كثيفة تمنع الفهم والانتفاع", "Coverings / veils"),
            Triple("وقرا", "ثقلاً وصمماً يمنع سماع الحق", "Deafness / heaviness"),
            Triple("مجمع", "ملتقى وموضع اجتماع البحرين", "The junction / meeting place"),
            Triple("حقبا", "دهراً طويلاً وزماناً ممتداً", "Ages / long stretches of time"),
            Triple("سربا", "طريقاً ومسلكاً مفتوحاً في البحر", "A tunnel / free path"),
            Triple("نصب", "تعب وإعياء شديد", "Fatigue and weariness"),
            Triple("إمرا", "أمراً عظيماً منكراً عجيباً", "A grievous, strange thing"),
            Triple("نكرا", "منكراً شنيعاً لا يُعرف مثله", "A dreadful, reprehensible thing"),
            Triple("الصدفين", "جانبي الجبلين المتقابلين", "Two steep mountain sides"),
            Triple("زبر", "قطع الحديد الضخمة العظيمة", "Massive blocks of iron"),
            Triple("قطرا", "نحاساً مذاباً حاراً", "Molten copper"),
            Triple("دكا", "مهدوماً مستوياً بالأرض", "Leveled to the ground"),
            Triple("الفردوس", "أعلى الجنة وأوسطها وأفضلها", "The highest garden of Paradise"),
            Triple("نزلا", "ضيافة ومنزلاً مُعدّاً للضيف الكريم", "A welcoming lodging"),
            Triple("مدادا", "حبراً يُكتب به", "Ink"),

            // Surah Ya-Sin
            Triple("أغلالا", "قيوداً من حديد تجمع الأيدي إلى الأعناق", "Shackles / iron collars"),
            Triple("الأذقان", "مجتمع اللحيين أسفل الوجه", "Chins"),
            Triple("مقمحون", "رافعو رؤوسهم غاضّو أبصارهم قهراً", "Heads forced up, unable to look down"),
            Triple("سدا", "حاجزاً عظيماً يمنع الرؤية والمرور", "A great barrier"),
            Triple("العرجون", "عِذق النخلة حين ييبس ويدق وينحني كالهلال", "An old curved palm stalk"),
            Triple("الأجداث", "القبور التي يُبعث منها الناس", "The graves"),
            Triple("ينسلون", "يخرجون مسرعين متتابعين", "Rushing forth swiftly"),
            Triple("فاكهون", "متنعمون فرحون مسرورون في الجنة", "Rejoicing in delight"),
            Triple("جبلا", "خلقاً كثيراً وأمماً عظيمة", "A great multitude"),
            Triple("ننكسه", "نرده إلى حالة الضعف الأولى بعد القوة", "We reverse him in creation"),
            Triple("خصيم", "مجادل شديد الخصومة والإنكار", "An open adversary"),

            // Surah Ar-Rahman & Al-Waqi'ah
            Triple("حسبان", "حساب دقيق متقن لا يختل", "Precise calculation"),
            Triple("أكمام", "أوعية الثمر وأغلفة الطلع", "Sheaths / husks"),
            Triple("العصف", "أوراق الزرع وتبنه بعد الحصاد", "Chaff / dry leaves"),
            Triple("صلصال", "طين يابس يُسمع له صوت كالفخار", "Dry sounding clay"),
            Triple("مارج", "لهب صافٍ خالص لا دخان فيه", "Smokeless flame of fire"),
            Triple("برزخ", "حاجز وقدرة فاصلة تمنع اختلاطهما", "A barrier between them"),
            Triple("الأعلام", "الجبال الشامخة المرتفعة", "Towering mountains"),
            Triple("أقطار", "نواحي وأطراف السماوات والأرض", "Regions / zones"),
            Triple("شواظ", "لهب خالص شديد الحر", "A fierce flame of fire"),
            Triple("نحاس", "دخان لا لهب فيه أو نحاس مذاب", "Molten brass / dense smoke"),
            Triple("دهان", "الزيت المذاب أو الجلد الأحمر المصبوغ", "Crimson molten oil / red hide"),
            Triple("أفنان", "أغصان نضرة مورقة ذات ألوان وثمار", "Spreading, lush branches"),
            Triple("مدهامتان", "شديدتا الخضرة حتى تميل إلى السواد من الري", "Dark green in lushness"),
            Triple("نضاختان", "فوّارتان بالماء العذب لا تنقطعان", "Gushing abundantly"),
            Triple("رفرف", "وسائد وبُسط خضر ناعمة فاخرة", "Green cushions / fine carpets"),
            Triple("عبقري", "البساط الفاخر المنقوش البديع الصنع", "Rich, exquisitely woven rugs"),
            Triple("بسا", "فُتتت الجبال حتى صارت كالدقيق المبلول", "Crumbled to fine dust"),
            Triple("هباء", "غباراً دقيقاً متطايراً يُرى في شعاع الشمس", "Scattered dust motes"),
            Triple("منبثا", "متفرقاً منتشراً لا أثر له", "Dispersed / scattered"),
            Triple("أكواب", "أوانٍ للشرب لا عُرى لها", "Goblets without handles"),
            Triple("أباريق", "أوانٍ لها خراطيم وعُرى", "Pitchers / ewers"),
            Triple("معين", "خمر جارية صافية لا تنقطع", "A flowing spring"),
            Triple("يصدعون", "لا يصيبهم صداع ولا ألم رأس", "Suffer headache"),
            Triple("مكنون", "مصون محفوظ في أصدافه لم تمسه يد", "Well-guarded / hidden"),
            Triple("سدر", "شجر النبق الطيب الظل والثمر", "Lote trees"),
            Triple("مخضود", "مقطوع الشوك لا أذى فيه", "Thornless"),
            Triple("طلح", "شجر الموز أو شجر ظليل طيب الرائحة", "Banana / acacia trees"),
            Triple("منضود", "متراكب الثمر بعضه فوق بعض", "Layered with fruit"),
            Triple("عربا", "متحببات إلى أزواجهن حسنات التبعل", "Devoted and loving"),
            Triple("أترابا", "متساويات في السن والشباب", "Of equal youthful age"),
            Triple("سموم", "ريح شديدة الحرارة تنفذ في المسام", "Scorching wind"),
            Triple("حميم", "ماء بالغ النهاية في الشدة والحرارة", "Scalding boiling water"),
            Triple("يحموم", "دخان أسود شديد السواد والحرارة", "Dense black smoke"),
            Triple("الهيم", "الإبل العطاش التي لا تروى من شرب الماء", "Thirsty camels"),

            // Surah Al-Mulk
            Triple("تبارك", "تعالى وكثرت بركاته وعظم خيره ودام", "Blessed and Exalted is He"),
            Triple("تفاوت", "خلل واضطراب وعدم تناسب", "Inconsistency or flaw"),
            Triple("فطور", "شقوق وصدوع وفتوق", "Cracks or rifts"),
            Triple("خاسئا", "ذليلاً صاغراً منقطعاً عن إدراك عيب", "Humbled and defeated"),
            Triple("حسير", "كليلاً متعباً منقطع القوة", "Fatigued and exhausted"),
            Triple("شهيقا", "صوتاً منكراً فظيعاً كصوت الحمار", "A terrible inhaling roar"),
            Triple("تفور", "تغلي غلياناً شديداً كالقدر", "Boiling furiously"),
            Triple("تمور", "تضطرب وتتحرك وتذهب وتجيء بكم", "Heaves and shakes violently"),
            Triple("مناكبها", "طرقها وفجاجها ونواحيها السهلة", "Its slopes and paths"),
            Triple("ذلولا", "مذللة مسهلة ممهدة للعيش والسير", "Subservient and manageable"),
            Triple("عتو", "تكبر وعناد واستكبار عن الحق", "Arrogant defiance"),
            Triple("نفور", "تباعد وشرود عن الحق والهدى", "Aversion / fleeing from truth"),
            Triple("غورا", "غائراً ذاهباً في أعماق الأرض لا يُنال", "Sunken deep underground"),

            // Juz 'Amma (Surahs 78–114) — Classic Gharib al-Quran
            Triple("المهاد", "الفراش الممهد للراحة والاستقرار", "A resting bed / expanse"),
            Triple("أوتادا", "جبالاً راسية تثبت الأرض كأوتاد الخيمة", "Pegs / stakes"),
            Triple("سباتا", "راحة وسكوناً وقطعاً للحركة والعمل", "Deep rest"),
            Triple("وهاجا", "متقداً شديد النور والحرارة", "Blazing, radiant lamp"),
            Triple("المعصرات", "السحب الممتلئة بالماء المشرفة على الإمطار", "Rain-laden clouds"),
            Triple("ثجاجا", "منصباً متتابعاً غزيراً", "Pouring abundantly"),
            Triple("ألفافا", "بساطين ملتفة الأشجار كثيفة الظل", "Luxuriant, dense gardens"),
            Triple("أحقابا", "دهوراً متعاقبة لا نهاية لها", "Endless ages"),
            Triple("غساقا", "صديد أهل النار البارد المنتن", "Foul, purulent discharge"),
            Triple("دهاقا", "مملوءة صافية متتابعة", "Full to the brim"),
            Triple("لغوا", "كلاماً باطلاً لا فائدة فيه ولا إثم", "Idle or vain talk"),
            Triple("النازعات", "الملائكة تنزع أرواح الكفار بشدة", "Angels who wrench out souls"),
            Triple("غرقا", "نزعاً شديداً من أعماق البدن", "Deeply and violently"),
            Triple("الساهرة", "وجه الأرض البيضاء المستوية للحشر", "The open surface of earth"),
            Triple("الطامة", "القيامة التي تطم وتعلو على كل شدة", "The Overwhelming Calamity"),
            Triple("عبس", "قطب وجهه وكلح جبينه", "He frowned"),
            Triple("تصدى", "تتعرض له وتقبل عليه باهتمام", "You give full attention"),
            Triple("أبا", "عشب ومرعى ترعاه الدواب والأنعام", "Herbage / pasture"),
            Triple("الصاخة", "النفخة التي تصخ الأسماع لشدتها", "The Deafening Blast"),
            Triple("مسفرة", "مشرقة مضيئة مستنيرة فرحاً", "Bright and radiant"),
            Triple("غبرة", "غبار وكدرة تعلو الوجوه", "Dust and gloom"),
            Triple("قترة", "سواد وظلمة وكآبة", "Darkness and distress"),
            Triple("كورت", "لُفّت وذهب ضوؤها", "Folded up / darkened"),
            Triple("العشار", "النوق الحوامل التي بلغت شهرها العاشر", "Ten-month pregnant she-camels"),
            Triple("الموءودة", "البنت المدفونة حية في الجاهلية", "The infant girl buried alive"),
            Triple("الخنس", "الكواكب التي تختفي بالنهار", "Receding stars"),
            Triple("الكنس", "الكواكب تستتر في مجاريها كالظباء في كناسها", "Stars that hide in their courses"),
            Triple("عسعس", "أقبل بظلامه أو أدبر وتولى", "Deepens / departs"),
            Triple("المطففين", "المنقصون للمكيال والميزان بخساً للناس", "Those who give less in measure"),
            Triple("سجين", "كتاب جامع لأعمال الفجار في أسفل سافلين", "Sijjin (register of the wicked)"),
            Triple("ران", "غطى وطبع على قلوبهم من كثرة الذنوب", "Covered with rust / stain"),
            Triple("عليين", "كتاب الأبرار المرفوع في أعلى عليين", "Illiyyun (exalted register)"),
            Triple("رحيق", "خمر صافية خالصة طيبة لا غش فيها", "Pure, choice nectar"),
            Triple("تسنيم", "عين شريفة عالية في الجنة تنصب من علٍ", "Tasnim (loftiest spring)"),
            Triple("كادح", "ساعٍ بجهد ومشقة في أعمالك", "Laboring strenuously"),
            Triple("أخدود", "شق وحفرة عظيمة مستطيلة في الأرض", "A deep trench"),
            Triple("الطارق", "النجم الذي يظهر ليلاً ويُرى بوضوح", "The Nightcomer / piercing star"),
            Triple("الثاقب", "المضيء المتوقد الذي يثقب الظلام بنوره", "Piercingly bright"),
            Triple("الترائب", "عظام الصدر موضع القلادة", "The ribs / chest bones"),
            Triple("غثاء", "هشيماً يابساً متكسراً بعد خضرته", "Dry, withered stubble"),
            Triple("أحوى", "أسود أو داكن اللون بعد اليبس", "Dark and blackened"),
            Triple("الغاشية", "القيامة التي تغشى الناس بأهوالها", "The Overwhelming Event"),
            Triple("ناصبة", "متعبة منهكة من شدة العذاب والعمل", "Exhausted and toiling"),
            Triple("آنية", "شديدة الحرارة قد انتهى غليانها", "Intensely boiling"),
            Triple("ضريع", "شوك يابس مر منتن لا يُسمن ولا يغني", "Bitter thorny plant"),
            Triple("النمارق", "الوسائد المصفوفة للاتكاء والراحة", "Cushions lined up"),
            Triple("الزرابي", "البُسط الفاخرة المنقوشة المبثوثة", "Plush spread carpets"),
            Triple("الشفع", "الزوج والاثنان (ويوم النحر)", "The Even"),
            Triple("الوتر", "الفرد والواحد (ويوم عرفة)", "The Odd"),
            Triple("أوتاد", "ملوك ذوو جنود وأبنية عظيمة راسخة", "Mighty stakes / strong dominion"),
            Triple("سوط", "نوعاً شديداً مؤلماً من العذاب", "A scourge of punishment"),
            Triple("المرصاد", "موضع المراقبة لا يفوته أحد", "Ever watchful"),
            Triple("العقبة", "الطريق الشاق الصعب من أعمال البر", "The steep uphill path"),
            Triple("متربة", "شدة الفقر حتى لصق بالتراب", "Extreme poverty / dust"),
            Triple("طحاها", "بسطها ومدها ووسعها للخلق", "Spread it out"),
            Triple("دمدم", "أطبق عليهم العذاب وأهلكهم بشدة", "Destroyed them utterly"),
            Triple("سجى", "سكن واستقر واشتد ظلامه", "Grows still and dark"),
            Triple("قلى", "أبغض وكره وهجر", "Forsaken or detested"),
            Triple("عائلا", "فقيراً محتاجاً فأغناك الله", "Poor / in need"),
            Triple("وزرك", "ثقلك وعبؤك الشاق", "Your heavy burden"),
            Triple("أنقض", "أثقل ظهرك حتى سُمع له صوت", "Weighed heavily upon"),
            Triple("فرغت", "أتممت عبادتك أو أشغالك", "When you have finished"),
            Triple("فانصب", "فاجتهد واتعب في العبادة والدعاء", "Strive hard in devotion"),
            Triple("ممنون", "مقطوع أو منقوص (غير ممنون: غير مقطوع)", "Cut off / interrupted"),
            Triple("العلق", "الدم المتجمد الغليظ في أطوار الخلق", "A clinging clot"),
            Triple("الناصية", "مقدم الرأس وشعره", "The forelock"),
            Triple("الزبانية", "ملائكة العذاب الشداد الغلاظ", "Angels of Hell"),
            Triple("ضبحا", "صوت أنفاس الخيل عند شدة العدو", "Panting fiercely"),
            Triple("قدحا", "إخراج الشرر بوقع الحوافر على الصخر", "Striking sparks of fire"),
            Triple("كنود", "كفور جحود لنعم ربه يعد المصائب وينسى النعم", "Deeply ungrateful"),
            Triple("القارعة", "القيامة التي تقرع القلوب بهولها", "The Striking Calamity"),
            Triple("العهن", "الصوف المصبوغ ألواناً شتى", "Colored wool"),
            Triple("المنفوش", "المتفرق المتطاير كالندف", "Fluffed / carded"),
            Triple("هاوية", "نار جهنم التي يهوي فيها أهلها", "The bottomless Pit"),
            Triple("حامية", "شديدة الحرارة متأججة اللهب", "Blazing intensely hot"),
            Triple("التكاثر", "التفاخر بكثرة الأموال والأولاد", "Rivalry in worldly increase"),
            Triple("همزة", "الذي يغتاب الناس ويطعن فيهم", "Backbiter / slanderer"),
            Triple("لمزة", "الذي يعيب الناس بالإشارة والغمز", "Mocker / fault-finder"),
            Triple("الحطمة", "النار التي تحطم وتكسر كل ما يُلقى فيها", "The Crusher (Hellfire)"),
            Triple("مؤصدة", "مغلقة مطبقة عليهم لا مخرج منها", "Sealed shut over them"),
            Triple("أبابيل", "جماعات متتابعة متفرقة من الطير", "Flocks in succession"),
            Triple("سجيل", "طين متحجر مشوي بالنار", "Baked hard clay"),
            Triple("إيلاف", "اعتياد وألفة وأمن في رحلتي الشتاء والصيف", "Accustomed security / familiarity"),
            Triple("الماعون", "ما يتعاوره الناس من الأشياء اليسيرة والزكاة", "Small acts of kindness / aid"),
            Triple("الكوثر", "الخير الكثير ونهر عظيم في الجنة", "Abundant goodness / Kawthar"),
            Triple("شانئك", "مبغضك وكارهك وعدوك", "Your enemy / hater"),
            Triple("الأبتر", "المقطوع الذكر والخير والأثر", "Cut off from all good"),
            Triple("تبت", "خسرت وهلكت وخاب سعيها", "May they perish / be ruined"),
            Triple("مسد", "حبل مفتول خشن من الليف أو الحديد", "Twisted palm-fiber rope"),
            Triple("الصمد", "السيد الكامل الذي تقصده الخلائق في حوائجها", "The Eternal, Self-Sufficient"),
            Triple("كفوا", "نظيراً ومثيلاً ومكافئاً", "Equivalent or equal"),
            Triple("الفلق", "الصبح الذي ينفلق عنه ظلام الليل", "The Daybreak"),
            Triple("غاسق", "الليل إذا أقبل بظلامه الشديد", "Darkness of night"),
            Triple("وقب", "دخل واشتد ظلامه وأطبق", "Settles / overspreads"),
            Triple("النفاثات", "الساحرات اللاتي ينفخن في العقد", "Those who blow on knots"),
            Triple("الوسواس", "الشيطان الذي يلقي الخواطر السيئة خفية", "The sneaky whisperer"),
            Triple("الخناس", "الذي يتراجع ويختفي عند ذكر الله", "Who retreats at remembrance"),

            // Frequent High-Value Spiritual & Quranic Terms Across the Mushaf
            Triple("الفرقان", "ما يفرق الله به بين الحق والباطل", "The Criterion"),
            Triple("المثاني", "الآيات التي تُثنّى وتُكرر في الصلاة والتلاوة", "The Oft-Repeated verses"),
            Triple("السكينة", "الطمأنينة والوقار الذي ينزله الله في القلوب", "Tranquility and calm"),
            Triple("منيب", "راجع إلى الله بالتوبة والإخلاص", "Turning constantly in repentance"),
            Triple("أواب", "كثير الرجوع إلى الله بالاستغفار والتسبيح", "Ever-returning to Allah"),
            Triple("قانتين", "مطيعين خاشعين دائمين على العبادة", "Devoutly obedient"),
            Triple("حليم", "الذي لا يعاجل بالعقوبة مع قدرته", "Forbearing and gentle"),
            Triple("القسط", "العدل والإنصاف التام", "Justice and equity"),
            Triple("إفك", "أقبح الكذب والافتراء المقلوب عن الحق", "Fabricated lie / slander"),
            Triple("نكال", "عقوبة شديدة تردع وتعتبر بها الأجيال", "Deterrent punishment"),
            Triple("وبال", "سوء العاقبة وثقل التبعة", "Evil consequence"),
            Triple("أثاما", "عقوبة شاقة أو وادٍ في جهنم", "Severe penalty of sin"),
            Triple("ويل", "كلمة وعيد وهلاك وشدة عذاب", "Woe and destruction"),
            Triple("طوبى", "فرح وقرة عين وشجرة عظيمة في الجنة", "Blessedness and joy"),
            Triple("سلسبيل", "شراب سهل سائغ لذيذ الانحدار في الحلق", "Salsabil (smooth, pleasant spring)"),
            Triple("الزقوم", "شجرة خبيثة مرة تنبت في أصل الجحيم", "Zaqqum (bitter tree of Hell)"),
            Triple("غسلين", "غسالة وصديد يسيل من أهل النار", "Foul washings of Hell"),
            Triple("رجس", "قذر معنوي أو عذاب وإثم", "Impurity / abomination"),
            Triple("بطر", "الأشر والغرور وجحود النعمة", "Arrogant exultation"),
            Triple("مختال", "المتكبر المتبختر في مشيه وهيئته", "Self-deluded, boastful"),
            Triple("مقيل", "موضع القيلولة والراحة وقت الظهيرة", "Resting place at midday"),
            Triple("قنوان", "عذوق النخل المتدلية بالرطب", "Clusters of dates"),
            Triple("ينعه", "نضجه وطيب ثمره وحلول قطافه", "Its ripening"),
            Triple("صنوان", "نخلتان أو أكثر أصلهما واحد", "Growing from a single root"),
            Triple("المهيمن", "الرقيب الشاهد الحافظ لكل شيء", "The Guardian / Overseer"),
            Triple("القدوس", "المنزه عن كل نقص وعيب", "The Most Holy / Pure"),
            Triple("البارئ", "الموجد للخلق على غير مثال سابق بلا عيب", "The Originator"),
            Triple("بديع", "المبدع للخلق من العدم بغير مثال سبق", "The Wonderful Originator"),
            Triple("حسيب", "الكافي والمحاسب لعباده على أعمالهم", "The Sufficient Reckoner"),
            Triple("وكيل", "الكفيل بأمور عباده المتوكلين عليه", "The Disposer of Affairs"),
            Triple("تبتيل", "الانقطاع إلى الله بصفاء القلب والإخلاص", "Wholehearted devotion"),
            Triple("رهبا", "خوفاً وخشية من عقاب الله", "In reverent awe"),
            Triple("رغبا", "طمعاً ورجاءً في رحمة الله وثوابه", "In earnest hope"),
            Triple("أفواجا", "جماعات متتابعة كثيرة", "In multitudes / crowds"),
            Triple("نضرة", "بهجة وحسناً وإشراقاً في الوجوه", "Radiance and joy"),
            Triple("مسك", "أطيب الطيب وأزكاه رائحة", "Pure musk")
        )
    }
}
