package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class DhikrCategory(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    MIXED("mixed", "متنوع (الكل)", "All Mixed"),
    PROPHETS("prophets", "أدعية الأنبياء", "Prophets' Du'aa"),
    MORNING_EVENING("morning_evening", "الصباح والمساء", "Morning & Evening"),
    COMPREHENSIVE("comprehensive", "جوامع الدعاء", "Comprehensive"),
    TASBIH("tasbih", "التسبيح والاستغفار", "Tasbih & Istighfar"),
    CUSTOM("custom", "أذكاري الخاصة", "My Adhkar");

    companion object {
        fun fromId(id: String?): DhikrCategory =
            entries.firstOrNull { it.id == id } ?: MIXED
    }
}

enum class DhikrRotation(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    DAILY("daily", "كل يوم", "Daily"),
    HOURLY("hourly", "كل ساعة", "Hourly");

    companion object {
        fun fromId(id: String?): DhikrRotation =
            if (id == "hourly") HOURLY else DAILY
    }
}

data class DhikrItem(
    val id: String,
    val textAr: String,
    val sourceAr: String,
    val textEn: String,
    val sourceEn: String,
    val category: DhikrCategory,
    val timeOfDay: String = "any", // "morning", "evening", "any"
    val isCustom: Boolean = false
) {
    fun text(isArabic: Boolean): String = if (isArabic) textAr else textEn.ifBlank { textAr }
    fun source(isArabic: Boolean): String = if (isArabic) sourceAr else sourceEn.ifBlank { sourceAr }
}

class AdhkarRepository(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readCategory(): DhikrCategory =
        DhikrCategory.fromId(prefs.getString(KEY_CATEGORY, DhikrCategory.MIXED.id))

    fun saveCategory(cat: DhikrCategory) {
        prefs.edit().putString(KEY_CATEGORY, cat.id).apply()
    }

    fun readRotation(): DhikrRotation =
        DhikrRotation.fromId(prefs.getString(KEY_ROTATION, DhikrRotation.DAILY.id))

    fun saveRotation(rot: DhikrRotation) {
        prefs.edit().putString(KEY_ROTATION, rot.id).apply()
    }

    fun shuffleNext(): Int {
        val next = prefs.getInt(KEY_SHUFFLE_OFFSET, 0) + 1
        prefs.edit().putInt(KEY_SHUFFLE_OFFSET, next).apply()
        return next
    }

    fun readShuffleOffset(): Int = prefs.getInt(KEY_SHUFFLE_OFFSET, 0)

    fun readTasbihCount(): Int = prefs.getInt(KEY_TASBIH_COUNT, 0)

    fun saveTasbihCount(count: Int) {
        val prev = readTasbihCount()
        val next = count.coerceAtLeast(0)
        prefs.edit().putInt(KEY_TASBIH_COUNT, next).apply()
        if (next > prev) {
            StreakStatsRepository.getInstance(appContext).incrementTasbihAllTime(next - prev)
        }
    }

    fun readCustomAdhkar(): List<DhikrItem> {
        val raw = prefs.getString(KEY_CUSTOM_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val rawSrc = o.optString("source", "").trim()
                    val cleanSrc = if (rawSrc == "ذِكْرٌ خَاصٌّ" || rawSrc == "Personal Du'aa") "" else rawSrc
                    add(
                        DhikrItem(
                            id = o.getString("id"),
                            textAr = o.getString("text"),
                            sourceAr = cleanSrc.ifBlank { "ذِكْرٌ خَاصٌّ" },
                            textEn = o.getString("text"),
                            sourceEn = cleanSrc.ifBlank { "Personal Du'aa" },
                            category = DhikrCategory.CUSTOM,
                            isCustom = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addCustomDhikr(text: String, source: String = ""): List<DhikrItem> {
        val clean = text.trim()
        if (clean.isEmpty()) return readCustomAdhkar()
        val cleanSrc = source.trim()
        val list = readCustomAdhkar().toMutableList()
        val item = DhikrItem(
            id = "custom_${System.currentTimeMillis()}",
            textAr = clean,
            sourceAr = cleanSrc.ifBlank { "ذِكْرٌ خَاصٌّ" },
            textEn = clean,
            sourceEn = cleanSrc.ifBlank { "Personal Du'aa" },
            category = DhikrCategory.CUSTOM,
            isCustom = true
        )
        list.add(0, item)
        saveCustomList(list)
        return list
    }

    fun removeCustomDhikr(id: String): List<DhikrItem> {
        val list = readCustomAdhkar().filterNot { it.id == id }
        saveCustomList(list)
        return list
    }

    private fun saveCustomList(list: List<DhikrItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            val storedSource = if (item.sourceAr == "ذِكْرٌ خَاصٌّ") "" else item.sourceAr
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.textAr)
                    put("source", storedSource)
                }
            )
        }
        prefs.edit().putString(KEY_CUSTOM_JSON, arr.toString()).apply()
    }

    fun itemsForCategory(
        category: DhikrCategory,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DhikrItem> {
        val custom = readCustomAdhkar()
        val isMorning = isMorningHour(nowMillis)
        return when (category) {
            DhikrCategory.MIXED -> {
                val timeFiltered = BUILT_IN_ADHKAR.filter {
                    it.timeOfDay == "any" || (if (isMorning) it.timeOfDay == "morning" else it.timeOfDay == "evening")
                }
                custom + timeFiltered
            }
            DhikrCategory.PROPHETS -> BUILT_IN_ADHKAR.filter { it.category == DhikrCategory.PROPHETS }
            DhikrCategory.MORNING_EVENING -> BUILT_IN_ADHKAR.filter {
                it.category == DhikrCategory.MORNING_EVENING &&
                    (it.timeOfDay == "any" || (if (isMorning) it.timeOfDay == "morning" else it.timeOfDay == "evening"))
            }
            DhikrCategory.COMPREHENSIVE -> BUILT_IN_ADHKAR.filter { it.category == DhikrCategory.COMPREHENSIVE }
            DhikrCategory.TASBIH -> BUILT_IN_ADHKAR.filter { it.category == DhikrCategory.TASBIH }
            DhikrCategory.CUSTOM -> custom
        }
    }

    fun currentDhikr(nowMillis: Long = System.currentTimeMillis()): DhikrItem {
        val pool = itemsForCategory(readCategory(), nowMillis).ifEmpty { BUILT_IN_ADHKAR }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val timeSeed = when (readRotation()) {
            DhikrRotation.DAILY -> cal.get(Calendar.YEAR) * 400 + cal.get(Calendar.DAY_OF_YEAR)
            DhikrRotation.HOURLY -> cal.get(Calendar.DAY_OF_YEAR) * 24 + cal.get(Calendar.HOUR_OF_DAY)
        }
        val offset = readShuffleOffset()
        // Step by +1 per shuffle offset so every tap is guaranteed to advance even when pool.size is a multiple of 17
        val baseIndex = ((timeSeed * 31) and 0x7FFFFFFF) % pool.size
        val idx = (baseIndex + (offset and 0x7FFFFFFF)) % pool.size
        return pool[idx]
    }

    private fun isMorningHour(nowMillis: Long): Boolean {
        val h = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return h in 4..14
    }

    companion object {
        private const val PREFS_NAME = "miad_adhkar_prefs"
        private const val KEY_CATEGORY = "dhikr_category"
        private const val KEY_ROTATION = "dhikr_rotation"
        private const val KEY_SHUFFLE_OFFSET = "dhikr_shuffle_offset"
        private const val KEY_CUSTOM_JSON = "custom_adhkar_json"
        private const val KEY_TASBIH_COUNT = "tasbih_count"

        @Volatile
        private var instance: AdhkarRepository? = null

        fun getInstance(context: Context): AdhkarRepository {
            return instance ?: synchronized(this) {
                instance ?: AdhkarRepository(context.applicationContext).also { instance = it }
            }
        }

        val BUILT_IN_ADHKAR: List<DhikrItem> = listOf(
            // === أدعية الأنبياء ===
            DhikrItem(
                "p_yunus",
                "لَّا إِلَٰهَ إِلَّا أَنتَ سُبْحَانَكَ إِنِّي كُنتُ مِنَ الظَّالِمِينَ",
                "دُعَاءُ نَبِيِّ اللَّهِ يُونُسَ عليه السلام",
                "There is no deity except You; exalted are You. Indeed, I have been of the wrongdoers.",
                "Du'aa of Prophet Yunus (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_musa_khayr",
                "رَبِّ إِنِّي لِمَا أَنزَلْتَ إِلَيَّ مِنْ خَيْرٍ فَقِيرٌ",
                "دُعَاءُ نَبِيِّ اللَّهِ مُوسَى عليه السلام",
                "My Lord, indeed I am, for whatever good You would send down to me, in need.",
                "Du'aa of Prophet Musa (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_musa_sadr",
                "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي",
                "دُعَاءُ نَبِيِّ اللَّهِ مُوسَى عليه السلام",
                "My Lord, expand for me my breast and ease for me my task.",
                "Du'aa of Prophet Musa (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_ayyub",
                "أَنِّي مَسَّنِيَ الضُّرُّ وَأَنتَ أَرْحَمُ الرَّاحِمِينَ",
                "دُعَاءُ نَبِيِّ اللَّهِ أَيُّوبَ عليه السلام",
                "Indeed, adversity has touched me, and You are the Most Merciful of the merciful.",
                "Du'aa of Prophet Ayyub (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_zakariyya",
                "رَبِّ لَا تَذَرْنِي فَرْدًا وَأَنتَ خَيْرُ الْوَارِثِينَ",
                "دُعَاءُ نَبِيِّ اللَّهِ زَكَرِيَّا عليه السلام",
                "My Lord, do not leave me alone, while You are the best of inheritors.",
                "Du'aa of Prophet Zakariyya (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_ibrahim_salah",
                "رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِن ذُرِّيَّتِي رَبَّنَا وَتَقَبَّلْ دُعَاءِ",
                "دُعَاءُ نَبِيِّ اللَّهِ إِبْرَاهِيمَ عليه السلام",
                "My Lord, make me an establisher of prayer, and from my descendants. Our Lord, accept my supplication.",
                "Du'aa of Prophet Ibrahim (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_ibrahim_hukm",
                "رَبِّ هَبْ لِي حُكْمًا وَأَلْحِقْنِي بِالصَّالِحِينَ",
                "دُعَاءُ نَبِيِّ اللَّهِ إِبْرَاهِيمَ عليه السلام",
                "My Lord, grant me wisdom and join me with the righteous.",
                "Du'aa of Prophet Ibrahim (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_sulaiman",
                "رَبِّ أَوْزِعْنِي أَنْ أَشْكُرَ نِعْمَتَكَ الَّتِي أَنْعَمْتَ عَلَيَّ",
                "دُعَاءُ نَبِيِّ اللَّهِ سُلَيْمَانَ عليه السلام",
                "My Lord, enable me to be grateful for Your favor which You have bestowed upon me.",
                "Du'aa of Prophet Sulaiman (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_adam",
                "رَبَّنَا ظَلَمْنَا أَنفُسَنَا وَإِن لَّمْ تَغْفِرْ لَنَا وَتَرْحَمْنَا لَنَكُونَنَّ مِنَ الْخَاسِرِينَ",
                "دُعَاءُ نَبِيِّ اللَّهِ آدَمَ عليه السلام",
                "Our Lord, we have wronged ourselves, and if You do not forgive us and have mercy upon us, we will surely be among the losers.",
                "Du'aa of Prophet Adam (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_yusuf",
                "تَوَفَّنِي مُسْلِمًا وَأَلْحِقْنِي بِالصَّالِحِينَ",
                "دُعَاءُ نَبِيِّ اللَّهِ يُوسُفَ عليه السلام",
                "Cause me to die a Muslim and join me with the righteous.",
                "Du'aa of Prophet Yusuf (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_nuh",
                "رَبِّ اغْفِرْ لِي وَلِوَالِدَيَّ وَلِمَن دَخَلَ بَيْتِيَ مُؤْمِنًا",
                "دُعَاءُ نَبِيِّ اللَّهِ نُوحٍ عليه السلام",
                "My Lord, forgive me and my parents and whoever enters my house a believer.",
                "Du'aa of Prophet Nuh (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_muhammad_ilm",
                "رَّبِّ زِدْنِي عِلْمًا",
                "دُعَاءُ النَّبِيِّ مُحَمَّدٍ ﷺ",
                "My Lord, increase me in knowledge.",
                "Du'aa of Prophet Muhammad ﷺ",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_muhammad_qalb",
                "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَىٰ دِينِكَ",
                "مِنْ أَكْثَرِ دُعَاءِ النَّبِيِّ ﷺ",
                "O Turner of hearts, keep my heart firm upon Your religion.",
                "Du'aa of Prophet Muhammad ﷺ",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_muhammad_hasana",
                "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
                "مِنْ جَوَامِعِ دُعَاءِ النَّبِيِّ ﷺ",
                "Our Lord, give us in this world good and in the Hereafter good and protect us from the punishment of the Fire.",
                "Prophet Muhammad ﷺ",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_shuayb",
                "عَلَى اللَّهِ تَوَكَّلْنَا رَبَّنَا افْتَحْ بَيْنَنَا وَبَيْنَ قَوْمِنَا بِالْحَقِّ",
                "دُعَاءُ نَبِيِّ اللَّهِ شُعَيْبٍ عليه السلام",
                "Upon Allah we have relied. Our Lord, decide between us and our people in truth.",
                "Du'aa of Prophet Shu'ayb (AS)",
                DhikrCategory.PROPHETS
            ),
            DhikrItem(
                "p_ibrahim_tawakkul",
                "رَّبَّنَا عَلَيْكَ تَوَكَّلْنَا وَإِلَيْكَ أَنَبْنَا وَإِلَيْكَ الْمَصِيرُ",
                "دُعَاءُ إِبْرَاهِيمَ وَالَّذِينَ مَعَهُ",
                "Our Lord, upon You we have relied, and to You we have returned, and to You is the destination.",
                "Prophet Ibrahim (AS)",
                DhikrCategory.PROPHETS
            ),

            // === أذكار الصباح والمساء (تتبدل تلقائياً حسب الوقت) ===
            DhikrItem(
                "me_m1",
                "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ",
                "أَذْكَارُ الصَّبَاحِ",
                "We have reached the morning and at this very time all sovereignty belongs to Allah.",
                "Morning Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "morning"
            ),
            DhikrItem(
                "me_m2",
                "اللَّهُمَّ بِكَ أَصْبَحْنَا وَبِكَ أَمْسَيْنَا وَبِكَ نَحْيَا وَبِكَ نَمُوتُ وَإِلَيْكَ النُّشُورُ",
                "أَذْكَارُ الصَّبَاحِ",
                "O Allah, by You we enter the morning and by You we enter the evening, by You we live and die.",
                "Morning Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "morning"
            ),
            DhikrItem(
                "me_m3",
                "اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْمًا نَافِعًا، وَرِزْقًا طَيِّبًا، وَعَمَلًا مُتَقَبَّلًا",
                "أَذْكَارُ الصَّبَاحِ",
                "O Allah, I ask You for beneficial knowledge, pure provision, and accepted deeds.",
                "Morning Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "morning"
            ),
            DhikrItem(
                "me_m4",
                "اللَّهُمَّ عَافِنِي فِي بَدَنِي، اللَّهُمَّ عَافِنِي فِي سَمْعِي، اللَّهُمَّ عَافِنِي فِي بَصَرِي",
                "أَذْكَارُ الصَّبَاحِ",
                "O Allah, grant me health in my body, my hearing, and my sight.",
                "Morning Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "morning"
            ),
            DhikrItem(
                "me_e1",
                "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ",
                "أَذْكَارُ الْمَسَاءِ",
                "We have reached the evening and at this very time all sovereignty belongs to Allah.",
                "Evening Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "evening"
            ),
            DhikrItem(
                "me_e2",
                "اللَّهُمَّ بِكَ أَمْسَيْنَا وَبِكَ أَصْبَحْنَا وَبِكَ نَحْيَا وَبِكَ نَمُوتُ وَإِلَيْكَ الْمَصِيرُ",
                "أَذْكَارُ الْمَسَاءِ",
                "O Allah, by You we enter the evening and by You we enter the morning, and to You is the return.",
                "Evening Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "evening"
            ),
            DhikrItem(
                "me_e3",
                "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ",
                "أَذْكَارُ الْمَسَاءِ",
                "I seek refuge in the perfect words of Allah from the evil of what He has created.",
                "Evening Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "evening"
            ),
            DhikrItem(
                "me_e4",
                "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ",
                "أَذْكَارُ الصَّبَاحِ وَالْمَسَاءِ",
                "In the Name of Allah with Whose Name nothing in earth or heaven can cause harm.",
                "Morning & Evening Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "any"
            ),
            DhikrItem(
                "me_both1",
                "حَسْبِيَ اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ",
                "أَذْكَارُ الصَّبَاحِ وَالْمَسَاءِ",
                "Allah is sufficient for me; there is no deity except Him. On Him I rely.",
                "Morning & Evening Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "any"
            ),
            DhikrItem(
                "me_both2",
                "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ، أَصْلِحْ لِي شَأْنِي كُلَّهُ وَلَا تَكِلْنِي إِلَىٰ نَفْسِي طَرْفَةَ عَيْنٍ",
                "أَذْكَارُ الصَّبَاحِ وَالْمَسَاءِ",
                "O Ever-Living, O Sustainer, in Your mercy I seek relief; rectify all my affairs.",
                "Morning & Evening Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "any"
            ),
            DhikrItem(
                "me_both3",
                "رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا",
                "أَذْكَارُ الصَّبَاحِ وَالْمَسَاءِ",
                "I am pleased with Allah as my Lord, Islam as my religion, and Muhammad ﷺ as my Prophet.",
                "Morning & Evening Adhkar",
                DhikrCategory.MORNING_EVENING,
                timeOfDay = "any"
            ),

            // === جوامع الدعاء ===
            DhikrItem(
                "c_1",
                "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِن لَّدُنكَ رَحْمَةً",
                "سُورَةُ آلِ عِمْرَانَ",
                "Our Lord, let not our hearts deviate after You have guided us and grant us mercy from Yourself.",
                "Surah Ali 'Imran",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_2",
                "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَىٰ وَالتُّقَىٰ وَالْعَفَافَ وَالْغِنَىٰ",
                "صَحِيحُ مُسْلِمٍ",
                "O Allah, I ask You for guidance, piety, chastity, and self-sufficiency.",
                "Sahih Muslim",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_3",
                "اللَّهُمَّ أَعِنِّي عَلَىٰ ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ",
                "سُنَنُ أَبِي دَاوُدَ",
                "O Allah, help me to remember You, thank You, and worship You well.",
                "Sunan Abi Dawud",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_4",
                "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
                "جَامِعُ التِّرْمِذِيِّ",
                "O Allah, You are Pardoning and love to pardon, so pardon me.",
                "Jami' at-Tirmidhi",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_5",
                "اللَّهُمَّ يَسِّرْ لِيَ الْخَيْرَ حَيْثُ كَانَ ثُمَّ أَرْضِنِي بِهِ",
                "مِنْ جَوَامِعِ الدُّعَاءِ",
                "O Allah, facilitate good for me wherever it may be, then make me content with it.",
                "Comprehensive Du'aa",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_6",
                "رَبَّنَا هَبْ لَنَا مِنْ أَزْوَاجِنَا وَذُرِّيَّاتِنَا قُرَّةَ أَعْيُنٍ",
                "سُورَةُ الْفُرْقَانِ",
                "Our Lord, grant us from among our wives and offspring comfort to our eyes.",
                "Surah Al-Furqan",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_7",
                "رَبِّ أَدْخِلْنِي مُدْخَلَ صِدْقٍ وَأَخْرِجْنِي مُخْرَجَ صِدْقٍ وَاجْعَل لِّي مِن لَّدُنكَ سُلْطَانًا نَّصِيرًا",
                "سُورَةُ الْإِسْرَاءِ",
                "My Lord, cause me to enter a sound entrance and exit a sound exit, and grant me supporting authority.",
                "Surah Al-Isra",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_8",
                "اللَّهُمَّ لَا سَهْلَ إِلَّا مَا جَعَلْتَهُ سَهْلًا، وَأَنتَ تَجْعَلُ الْحَزْنَ إِذَا شِئْتَ سَهْلًا",
                "صَحِيحُ ابْنِ حِبَّانَ",
                "O Allah, there is no ease except in that which You have made easy.",
                "Sahih Ibn Hibban",
                DhikrCategory.COMPREHENSIVE
            ),
            DhikrItem(
                "c_9",
                "اللَّهُمَّ اكْفِنِي بِحَلَالِكَ عَنْ حَرَامِكَ، وَأَغْنِنِي بِفَضْلِكَ عَمَّنْ سِوَاكَ",
                "جَامِعُ التِّرْمِذِيِّ",
                "O Allah, suffice me with Your lawful against Your prohibited, and enrich me by Your bounty.",
                "Jami' at-Tirmidhi",
                DhikrCategory.COMPREHENSIVE
            ),

            // === التسبيح والاستغفار ===
            DhikrItem(
                "t_1",
                "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
                "كَلِمَتَانِ حَبِيبَتَانِ إِلَىٰ الرَّحْمَٰنِ",
                "Glory be to Allah and praise Him; glory be to Allah the Supreme.",
                "Beloved Words to the Most Merciful",
                DhikrCategory.TASBIH
            ),
            DhikrItem(
                "t_2",
                "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ الْعَلِيِّ الْعَظِيمِ",
                "كَنْزٌ مِنْ كُنُوزِ الْجَنَّةِ",
                "There is no power nor strength except through Allah, the Most High, the Supreme.",
                "A Treasure of Paradise",
                DhikrCategory.TASBIH
            ),
            DhikrItem(
                "t_3",
                "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ الَّذِي لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ وَأَتُوبُ إِلَيْهِ",
                "الِاسْتِغْفَارُ",
                "I seek forgiveness from Allah the Supreme, the Ever-Living, the Sustainer, and repent to Him.",
                "Istighfar",
                DhikrCategory.TASBIH
            ),
            DhikrItem(
                "t_4",
                "سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَٰهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ",
                "الْبَاقِيَاتُ الصَّالِحَاتُ",
                "Glory be to Allah, praise be to Allah, there is no deity except Allah, and Allah is the Greatest.",
                "The Enduring Good Deeds",
                DhikrCategory.TASBIH
            ),
            DhikrItem(
                "t_5",
                "اللَّهُمَّ صَلِّ وَسَلِّمْ وَبَارِكْ عَلَىٰ نَبِيِّنَا مُحَمَّدٍ ﷺ",
                "الصَّلَاةُ عَلَىٰ النَّبِيِّ ﷺ",
                "O Allah, send peace, blessings, and grace upon our Prophet Muhammad ﷺ.",
                "Salawat upon Prophet Muhammad ﷺ",
                DhikrCategory.TASBIH
            ),
            DhikrItem(
                "t_6",
                "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
                "خَيْرُ الذِّكْرِ",
                "None has the right to be worshipped but Allah alone; to Him belongs dominion and praise.",
                "Best of Remembrance",
                DhikrCategory.TASBIH
            ),
            DhikrItem(
                "t_7",
                "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ عَدَدَ خَلْقِهِ، وَرِضَا نَفْسِهِ، وَزِنَةَ عَرْشِهِ، وَمِدَادَ كَلِمَاتِهِ",
                "صَحِيحُ مُسْلِمٍ",
                "Glory and praise be to Allah as many times as His creation, His pleasure, the weight of His Throne.",
                "Sahih Muslim",
                DhikrCategory.TASBIH
            )
        )
    }
}
