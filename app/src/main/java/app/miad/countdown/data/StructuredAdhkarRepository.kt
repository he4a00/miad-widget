package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AdhkarPeriod(val labelAr: String, val labelEn: String) {
    MORNING("الصباح", "Morning"),
    EVENING("المساء", "Evening"),
    AFTER_PRAYER("بعد الصلاة", "After Prayer"),
    SLEEP("قبل النوم", "Before Sleep"),
    WAKING_UP("الاستيقاظ", "Waking Up"),
    TRAVEL("السفر", "Travel"),
    DISTRESS("الكرب والهمّ", "Distress")
}

data class StructuredDhikr(
    val id: String,
    val textAr: String,
    val textEn: String,
    val virtueAr: String,
    val virtueEn: String,
    val targetCount: Int,
    val period: AdhkarPeriod? = null // null = both morning and evening
)

data class WeatherSunnahDua(
    val id: String,
    val conditionAr: String,
    val titleAr: String,
    val arabicText: String,
    val sourceAr: String,
    val isBlessedRainMoment: Boolean = false
) {
    fun condition(isArabic: Boolean): String = if (isArabic) conditionAr else when (id) {
        ID_RAIN -> "Rain Now"
        ID_THUNDER -> "Thunderstorm"
        ID_WIND -> "Strong Wind"
        else -> conditionAr
    }

    fun title(isArabic: Boolean): String = if (isArabic) titleAr else when (id) {
        ID_RAIN -> "Du'a During Rainfall"
        ID_THUNDER -> "Du'a Upon Hearing Thunder"
        ID_WIND -> "Du'a During Strong Wind"
        else -> titleAr
    }

    fun source(isArabic: Boolean): String = if (isArabic) sourceAr else when (id) {
        ID_RAIN -> "Sahih al-Bukhari"
        ID_THUNDER -> "Muwatta Malik"
        ID_WIND -> "Sahih Muslim"
        else -> sourceAr
    }

    fun glyph(): String = when (id) {
        ID_RAIN -> "🌧"
        ID_THUNDER -> "⛈"
        ID_WIND -> "💨"
        else -> "☁"
    }

    companion object {
        const val ID_RAIN = "weather_rain"
        const val ID_THUNDER = "weather_thunder"
        const val ID_WIND = "weather_wind"
    }
}

class StructuredAdhkarRepository private constructor(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun defaultPeriod(nowMillis: Long = System.currentTimeMillis()): AdhkarPeriod {
        val h = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return if (h in 3..14) AdhkarPeriod.MORNING else AdhkarPeriod.EVENING
    }

    fun itemsFor(period: AdhkarPeriod): List<StructuredDhikr> =
        CURATED_LIST.filter {
            if (it.period == null) (period == AdhkarPeriod.MORNING || period == AdhkarPeriod.EVENING)
            else it.period == period
        }

    fun allWeatherSunnahDuas(): List<WeatherSunnahDua> = Companion.allWeatherSunnahDuas()

    fun isActiveRainCode(weatherCode: Int?): Boolean = Companion.isActiveRainCode(weatherCode)

    fun resolveActiveWeatherSunnahDuas(
        weatherCode: Int?,
        windSpeedKmh: Double?
    ): List<WeatherSunnahDua> = Companion.resolveActiveWeatherSunnahDuas(weatherCode, windSpeedKmh)

    fun resolveActiveWeatherSunnahDuas(
        report: FullWeatherReport?,
        nowMillis: Long = System.currentTimeMillis()
    ): List<WeatherSunnahDua> = Companion.resolveActiveWeatherSunnahDuas(report, nowMillis)

    fun readRemaining(period: AdhkarPeriod, itemId: String, targetCount: Int): Int {
        val key = "${todayKey()}_${period.name}_$itemId"
        return prefs.getInt(key, targetCount).coerceIn(0, targetCount)
    }

    fun incrementUndo(period: AdhkarPeriod, item: StructuredDhikr): Int {
        val current = readRemaining(period, item.id, item.targetCount)
        val next = (current + 1).coerceAtMost(item.targetCount)
        val key = "${todayKey()}_${period.name}_${item.id}"
        prefs.edit().putInt(key, next).apply()
        return next
    }

    fun decrement(period: AdhkarPeriod, item: StructuredDhikr): Int {
        val current = readRemaining(period, item.id, item.targetCount)
        if (current <= 0) return 0
        val next = (current - 1).coerceAtLeast(0)
        val key = "${todayKey()}_${period.name}_${item.id}"
        prefs.edit().putInt(key, next).apply()

        // Check if entire period is now completed to record daily streak & heatmap!
        val allItems = itemsFor(period)
        val allDone = allItems.all { readRemaining(period, it.id, it.targetCount) == 0 }
        if (allDone) {
            recordDailyCompletion()
            recordHeatmapBit(if (period == AdhkarPeriod.MORNING) BIT_MORNING else BIT_EVENING)
        }
        return next
    }

    fun recordTasbihActivity() {
        recordHeatmapBit(BIT_TASBIH)
    }

    data class HeatmapDay(
        val daysAgo: Int,
        val level: Int,
        val morningDone: Boolean,
        val eveningDone: Boolean,
        val tasbihDone: Boolean
    )

    fun readLast30DaysDetailed(): List<HeatmapDay> {
        return (29 downTo 0).map { offset ->
            val key = "heatmap_${dayKeyOffset(-offset)}"
            val mask = prefs.getInt(key, 0)
            HeatmapDay(
                daysAgo = offset,
                level = Integer.bitCount(mask).coerceIn(0, 3),
                morningDone = (mask and BIT_MORNING) != 0,
                eveningDone = (mask and BIT_EVENING) != 0,
                tasbihDone = (mask and BIT_TASBIH) != 0
            )
        }
    }

    /**
     * Returns 30 daily intensity levels (0..3) ordered from 29 days ago to today.
     * Level = count of completed daily rituals (Morning Adhkar, Evening Adhkar, Tasbih).
     */
    fun readLast30DaysActivity(): List<Int> = readLast30DaysDetailed().map { it.level }

    private fun recordHeatmapBit(bit: Int) {
        val key = "heatmap_${todayKey()}"
        val current = prefs.getInt(key, 0)
        if ((current and bit) == 0) {
            prefs.edit().putInt(key, current or bit).apply()
        }
        StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.ADHKAR)
    }

    fun resetPeriod(period: AdhkarPeriod) {
        val editor = prefs.edit()
        val prefix = "${todayKey()}_${period.name}_"
        itemsFor(period).forEach { editor.remove(prefix + it.id) }
        editor.apply()
    }

    fun readStreak(): Int {
        val lastDay = prefs.getString(KEY_LAST_STREAK_DAY, null) ?: return 0
        val streak = prefs.getInt(KEY_STREAK_COUNT, 0)
        val today = todayKey()
        val yesterday = dayKeyOffset(-1)
        return if (lastDay == today || lastDay == yesterday) streak else 0
    }

    private fun recordDailyCompletion() {
        val today = todayKey()
        val lastDay = prefs.getString(KEY_LAST_STREAK_DAY, null)
        if (lastDay == today) return
        val yesterday = dayKeyOffset(-1)
        val prevStreak = prefs.getInt(KEY_STREAK_COUNT, 0)
        val newStreak = if (lastDay == yesterday) prevStreak + 1 else 1
        prefs.edit()
            .putString(KEY_LAST_STREAK_DAY, today)
            .putInt(KEY_STREAK_COUNT, newStreak)
            .apply()
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun dayKeyOffset(days: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    companion object {
        private const val PREFS_NAME = "miad_structured_adhkar_prefs"
        private const val KEY_LAST_STREAK_DAY = "last_streak_day"
        private const val KEY_STREAK_COUNT = "streak_count"
        private const val BIT_MORNING = 1
        private const val BIT_EVENING = 2
        private const val BIT_TASBIH = 4

        @Volatile
        private var instance: StructuredAdhkarRepository? = null

        fun getInstance(context: Context): StructuredAdhkarRepository {
            return instance ?: synchronized(this) {
                instance ?: StructuredAdhkarRepository(context.applicationContext).also { instance = it }
            }
        }

        private const val STRONG_WIND_THRESHOLD_KMH = 32.0
        private const val WEATHER_CACHE_MAX_AGE_MILLIS = 6L * 60L * 60_000L

        private val RAIN_WMO_CODES = setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
        private val THUNDERSTORM_WMO_CODES = setOf(95, 96, 99)

        private val WEATHER_DUA_RAIN = WeatherSunnahDua(
            id = WeatherSunnahDua.ID_RAIN,
            conditionAr = "أمطار الآن",
            titleAr = "دعاء نزول المطر",
            arabicText = "اللَّهُمَّ صَيِّبًا نَافِعًا",
            sourceAr = "رواه البخاري",
            isBlessedRainMoment = true
        )

        private val WEATHER_DUA_THUNDER = WeatherSunnahDua(
            id = WeatherSunnahDua.ID_THUNDER,
            conditionAr = "عاصفة رعدية",
            titleAr = "دعاء سماع الرعد",
            arabicText = "سُبْحَانَ الَّذِي يُسَبِّحُ الرَّعْدُ بِحَمْدِهِ وَالْمَلَائِكَةُ مِنْ خِيفَتِهِ",
            sourceAr = "موطأ مالك",
            isBlessedRainMoment = false
        )

        private val WEATHER_DUA_WIND = WeatherSunnahDua(
            id = WeatherSunnahDua.ID_WIND,
            conditionAr = "رياح نشطة",
            titleAr = "دعاء هبوب الريح",
            arabicText = "اللَّهُمَّ إِنِّي أَسْأَلُكَ خَيْرَهَا، وَخَيْرَ مَا فِيهَا، وَخَيْرَ مَا أُرْسِلَتْ بِهِ، وَأَعُوذُ بِكَ مِنْ شَرِّهَا، وَشَرِّ مَا فِيهَا، وَشَرِّ مَا أُرْسِلَتْ بِهِ",
            sourceAr = "رواه مسلم",
            isBlessedRainMoment = false
        )

        private val WEATHER_SUNNAH_DUAS: List<WeatherSunnahDua> = listOf(
            WEATHER_DUA_RAIN,
            WEATHER_DUA_THUNDER,
            WEATHER_DUA_WIND
        )

        fun allWeatherSunnahDuas(): List<WeatherSunnahDua> = WEATHER_SUNNAH_DUAS

        fun isActiveRainCode(weatherCode: Int?): Boolean =
            weatherCode != null && (weatherCode in RAIN_WMO_CODES || weatherCode in THUNDERSTORM_WMO_CODES)

        fun isActiveRainCondition(condition: WeatherCondition?): Boolean =
            condition == WeatherCondition.RAIN || condition == WeatherCondition.STORM

        fun resolveActiveWeatherSunnahDuas(
            weatherCode: Int?,
            windSpeedKmh: Double?
        ): List<WeatherSunnahDua> {
            val active = mutableListOf<WeatherSunnahDua>()
            if (weatherCode != null) {
                when (weatherCode) {
                    in RAIN_WMO_CODES -> active.add(WEATHER_DUA_RAIN)
                    in THUNDERSTORM_WMO_CODES -> {
                        active.add(WEATHER_DUA_THUNDER)
                        active.add(WEATHER_DUA_RAIN)
                    }
                }
            }
            if (windSpeedKmh != null && windSpeedKmh >= STRONG_WIND_THRESHOLD_KMH) {
                active.add(WEATHER_DUA_WIND)
            }
            return active.distinctBy { it.id }
        }

        fun resolveActiveWeatherSunnahDuas(
            report: FullWeatherReport?,
            nowMillis: Long = System.currentTimeMillis()
        ): List<WeatherSunnahDua> {
            if (report == null) return emptyList()
            if (report.updatedAtMillis > 0L && (nowMillis - report.updatedAtMillis) > WEATHER_CACHE_MAX_AGE_MILLIS) {
                return emptyList()
            }
            val wmoProxy = when (report.condition) {
                WeatherCondition.RAIN -> 61
                WeatherCondition.STORM -> 95
                else -> null
            }
            return resolveActiveWeatherSunnahDuas(
                weatherCode = wmoProxy,
                windSpeedKmh = report.windKmh
            )
        }

        private val CURATED_LIST = listOf(
            StructuredDhikr(
                id = "ayat_kursi",
                textAr = "اللَّهُ لَا إِلَهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ ۚ لَّهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ ۗ مَن ذَا الَّذِي يَشْفَعُ عِندَهُ إِلَّا بِإِذْنِهِ ۚ يَعْلَمُ مَا بَيْنَ أَيْدِيهِمْ وَمَا خَلْفَهُمْ ۖ وَلَا يُحِيطُونَ بِشَيْءٍ مِّنْ عِلْمِهِ إِلَّا بِمَا شَاءَ ۚ وَسِعَ كُرْسِيُّهُ السَّمَاوَاتِ وَالْأَرْضَ ۖ وَلَا يَئُودُهُ حِفْظُهُمَا ۚ وَهُوَ الْعَلِيُّ الْعَظِيمُ",
                textEn = "Allah — there is no deity except Him, the Ever-Living, the Sustainer of all existence. Neither drowsiness overtakes Him nor sleep...",
                virtueAr = "آية الكرسي — حِرزٌ وحفظٌ بإذن الله",
                virtueEn = "Ayat al-Kursi — Protection by Allah's leave",
                targetCount = 1
            ),
            StructuredDhikr(
                id = "ikhlas",
                textAr = "قُلْ هُوَ اللَّهُ أَحَدٌ ۝ اللَّهُ الصَّمَدُ ۝ لَمْ يَلِدْ وَلَمْ يُولَدْ ۝ وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ",
                textEn = "Say: He is Allah, the One. Allah, the Eternal Refuge. He neither begets nor is born, nor is there to Him any equivalent.",
                virtueAr = "سورة الإخلاص — تكفي من كل شيء",
                virtueEn = "Surah Al-Ikhlas — 3 times",
                targetCount = 3
            ),
            StructuredDhikr(
                id = "falaq",
                textAr = "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ ۝ مِن شَرِّ مَا خَلَقَ ۝ وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ ۝ وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ ۝ وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ",
                textEn = "Say: I seek refuge in the Lord of daybreak from the evil of that which He created...",
                virtueAr = "سورة الفلق — ثلاث مرات",
                virtueEn = "Surah Al-Falaq — 3 times",
                targetCount = 3
            ),
            StructuredDhikr(
                id = "nas",
                textAr = "قُلْ أَعُوذُ بِرَبِّ النَّاسِ ۝ مَلِكِ النَّاسِ ۝ إِلَٰهِ النَّاسِ ۝ مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ ۝ الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ ۝ مِنَ الْجِنَّةِ وَالنَّاسِ",
                textEn = "Say: I seek refuge in the Lord of mankind, the Sovereign of mankind, the God of mankind...",
                virtueAr = "سورة الناس — ثلاث مرات",
                virtueEn = "Surah An-Nas — 3 times",
                targetCount = 3
            ),
            StructuredDhikr(
                id = "sayyid_istighfar",
                textAr = "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ بِذَنْبِي فَاغْفِرْ لِي فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ",
                textEn = "O Allah, You are my Lord, none has the right to be worshipped except You. You created me and I am Your servant...",
                virtueAr = "سيّد الاستغفار",
                virtueEn = "Master of Seeking Forgiveness",
                targetCount = 1
            ),
            StructuredDhikr(
                id = "asbahna",
                textAr = "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
                textEn = "We have reached the morning and all sovereignty belongs to Allah, and all praise is for Allah.",
                virtueAr = "ذكر الصباح",
                virtueEn = "Morning Remembrance",
                targetCount = 1,
                period = AdhkarPeriod.MORNING
            ),
            StructuredDhikr(
                id = "amsayna",
                textAr = "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
                textEn = "We have reached the evening and all sovereignty belongs to Allah, and all praise is for Allah.",
                virtueAr = "ذكر المساء",
                virtueEn = "Evening Remembrance",
                targetCount = 1,
                period = AdhkarPeriod.EVENING
            ),
            StructuredDhikr(
                id = "raditu",
                textAr = "رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا",
                textEn = "I am pleased with Allah as my Lord, with Islam as my religion, and with Muhammad ﷺ as my Prophet.",
                virtueAr = "كان حقاً على الله أن يرضيه",
                virtueEn = "3 times morning & evening",
                targetCount = 3
            ),
            StructuredDhikr(
                id = "bismillah_la_yadurr",
                textAr = "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ",
                textEn = "In the name of Allah with whose name nothing on earth or in heaven can cause harm, and He is the All-Hearing, All-Knowing.",
                virtueAr = "لم يضرّه شيء بإذن الله",
                virtueEn = "Protection from all harm — 3 times",
                targetCount = 3
            ),
            StructuredDhikr(
                id = "hasbi_allah",
                textAr = "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ",
                textEn = "Sufficient for me is Allah; there is no deity except Him. On Him I have relied, and He is the Lord of the Great Throne.",
                virtueAr = "كفاه الله ما أهمّه — سبع مرات",
                virtueEn = "Sufficiency from worries — 7 times",
                targetCount = 7
            ),
            StructuredDhikr(
                id = "ya_hayyu",
                textAr = "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ أَصْلِحْ لِي شَأْنِي كُلَّهُ وَلَا تَكِلْنِي إِلَى نَفْسِي طَرْفَةَ عَيْنٍ",
                textEn = "O Ever-Living, O Sustainer, in Your mercy I seek relief; rectify all of my affairs and do not leave me to myself even for the blink of an eye.",
                virtueAr = "دعاء إصلاح الشأن كله",
                virtueEn = "Rectification of all affairs",
                targetCount = 1
            ),
            StructuredDhikr(
                id = "la_ilaha_10",
                textAr = "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
                textEn = "None has the right to be worshipped except Allah alone, without partner. To Him belongs all sovereignty and praise, and He is over all things omnipotent.",
                virtueAr = "عشر مرات — حِرزٌ وأجرٌ عظيم",
                virtueEn = "10 times — Great reward & protection",
                targetCount = 10
            ),
            StructuredDhikr(
                id = "subhanallah_100",
                textAr = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
                textEn = "Glory be to Allah and praise be to Him.",
                virtueAr = "مئة مرة — حُطّت خطاياه وإن كانت مثل زبد البحر",
                virtueEn = "100 times — Sins forgiven",
                targetCount = 100
            ),

            // ─── After Prayer (أذكار بعد الصلاة) ─────────────────────────────
            StructuredDhikr(
                id = "ap_istighfar",
                textAr = "أَسْتَغْفِرُ اللَّهَ (ثَلَاثًا) اللَّهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ تَبَارَكْتَ يَا ذَا الْجَلَالِ وَالْإِكْرَامِ",
                textEn = "I seek the forgiveness of Allah (3×). O Allah, You are Peace and from You comes peace. Blessed are You, O Possessor of majesty and honor.",
                virtueAr = "عقب السلام من الفريضة — رواه مسلم",
                virtueEn = "Immediately after concluding prayer — Muslim",
                targetCount = 1,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_la_mania",
                textAr = "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ، اللَّهُمَّ لَا مَانِعَ لِمَا أَعْطَيْتَ، وَلَا مُعْطِيَ لِمَا مَنَعْتَ، وَلَا يَنْفَعُ ذَا الْجَدِّ مِنْكَ الْجَدُّ",
                textEn = "None has the right to be worshipped except Allah alone. O Allah, none can withhold what You give, nor give what You withhold, and the wealth of the wealthy cannot benefit them against You.",
                virtueAr = "دبر كل صلاة مكتوبة — متفق عليه",
                virtueEn = "After every obligatory prayer — Bukhari & Muslim",
                targetCount = 1,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_ainni",
                textAr = "اللَّهُمَّ أَعِنِّي عَلَىٰ ذِكْرِكَ، وَشُكْرِكَ، وَحُسْنِ عِبَادَتِكَ",
                textEn = "O Allah, help me to remember You, to give thanks to You, and to worship You in the best of manners.",
                virtueAr = "وصية النبي ﷺ لمعاذ دبر كل صلاة — رواه أبو داود والنسائي",
                virtueEn = "Prophetic advice to Mu'adh after every prayer — Abu Dawud & Nasa'i",
                targetCount = 1,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_subhan",
                textAr = "سُبْحَانَ اللَّهِ",
                textEn = "Glory be to Allah.",
                virtueAr = "ثلاثاً وثلاثين مرة دبر كل صلاة",
                virtueEn = "33 times after each obligatory prayer",
                targetCount = 33,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_hamd",
                textAr = "الْحَمْدُ لِلَّهِ",
                textEn = "All praise is due to Allah.",
                virtueAr = "ثلاثاً وثلاثين مرة دبر كل صلاة",
                virtueEn = "33 times after each obligatory prayer",
                targetCount = 33,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_akbar",
                textAr = "اللَّهُ أَكْبَرُ",
                textEn = "Allah is the Greatest.",
                virtueAr = "ثلاثاً وثلاثين مرة دبر كل صلاة",
                virtueEn = "33 times after each obligatory prayer",
                targetCount = 33,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_tahlil_100",
                textAr = "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
                textEn = "None has the right to be worshipped except Allah alone, without partner. To Him belongs all sovereignty and praise, and He is over all things omnipotent.",
                virtueAr = "تمام المئة — غُفرت خطاياه وإن كانت مثل زبد البحر",
                virtueEn = "Completing 100 — Sins forgiven",
                targetCount = 1,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_kursi",
                textAr = "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ ۚ لَّهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ ۗ مَن ذَا الَّذِي يَشْفَعُ عِندَهُ إِلَّا بِإِذْنِهِ ۚ يَعْلَمُ مَا بَيْنَ أَيْدِيهِمْ وَمَا خَلْفَهُمْ ۖ وَلَا يُحِيطُونَ بِشَيْءٍ مِّنْ عِلْمِهِ إِلَّا بِمَا شَاءَ ۚ وَسِعَ كُرْسِيُّهُ السَّمَاوَاتِ وَالْأَرْضَ ۖ وَلَا يَئُودُهُ حِفْظُهُمَا ۚ وَهُوَ الْعَلِيُّ الْعَظِيمُ",
                textEn = "Ayat Al-Kursi (Al-Baqarah 2:255).",
                virtueAr = "لم يمنعه من دخول الجنة إلا أن يموت — رواه النسائي",
                virtueEn = "Nothing prevents Paradise except death — Nasa'i",
                targetCount = 1,
                period = AdhkarPeriod.AFTER_PRAYER
            ),
            StructuredDhikr(
                id = "ap_muawwidhat",
                textAr = "قُلْ هُوَ اللَّهُ أَحَدٌ · قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ · قُلْ أَعُوذُ بِرَبِّ النَّاسِ",
                textEn = "Recite Surah Al-Ikhlas, Al-Falaq, and An-Nas.",
                virtueAr = "مرة دبر كل صلاة، وثلاثاً بعد الفجر والمغرب — رواه أبو داود",
                virtueEn = "Once after every prayer, and 3× after Fajr & Maghrib — Abu Dawud",
                targetCount = 1,
                period = AdhkarPeriod.AFTER_PRAYER
            ),

            // ─── Before Sleep (أذكار النوم) ──────────────────────────────────
            StructuredDhikr(
                id = "sl_bismika",
                textAr = "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا",
                textEn = "In Your name, O Allah, I die and I live.",
                virtueAr = "عند أخذ المضجع — رواه البخاري",
                virtueEn = "Upon lying down to sleep — Bukhari",
                targetCount = 1,
                period = AdhkarPeriod.SLEEP
            ),
            StructuredDhikr(
                id = "sl_qini",
                textAr = "اللَّهُمَّ قِنِي عَذَابَكَ يَوْمَ تَبْعَثُ عِبَادَكَ",
                textEn = "O Allah, protect me from Your punishment on the Day You resurrect Your servants.",
                virtueAr = "ثلاث مرات عند وضع اليد اليمنى تحت الخد",
                virtueEn = "3 times with right hand under cheek — Abu Dawud",
                targetCount = 3,
                period = AdhkarPeriod.SLEEP
            ),
            StructuredDhikr(
                id = "sl_fatimah_subhan",
                textAr = "سُبْحَانَ اللَّهِ (٣٣) · الْحَمْدُ لِلَّهِ (٣٣) · اللَّهُ أَكْبَرُ (٣٤)",
                textEn = "SubhanAllah (33×), Alhamdulillah (33×), Allahu Akbar (34×).",
                virtueAr = "خيرٌ لكما من خادم — متفق عليه",
                virtueEn = "Better than a servant — Agreed Upon",
                targetCount = 1,
                period = AdhkarPeriod.SLEEP
            ),
            StructuredDhikr(
                id = "sl_aslamtu",
                textAr = "اللَّهُمَّ أَسْلَمْتُ نَفْسِي إِلَيْكَ، وَفَوَّضْتُ أَمْرِي إِلَيْكَ، وَوَجَّهْتُ وَجْهِي إِلَيْكَ، وَأَلْجَأْتُ ظَهْرِي إِلَيْكَ، رَغْبَةً وَرَهْبَةً إِلَيْكَ، لَا مَلْجَأَ وَلَا مَنْجَا مِنْكَ إِلَّا إِلَيْكَ، آمَنْتُ بِكِتَابِكَ الَّذِي أَنْزَلْتَ وَبِنَبِيِّكَ الَّذِي أَرْسَلْتَ",
                textEn = "O Allah, I submit my soul unto You, entrust my affair unto You, turn my face unto You, and lay my back in reliance upon You, in hope and fear of You. There is no refuge or escape from You except to You. I believe in Your Book which You revealed and Your Prophet whom You sent.",
                virtueAr = "إن مات من ليلته مات على الفطرة — متفق عليه",
                virtueEn = "Last words before sleep — Agreed Upon",
                targetCount = 1,
                period = AdhkarPeriod.SLEEP
            ),

            // ─── Waking Up (أذكار الاستيقاظ) ─────────────────────────────────
            StructuredDhikr(
                id = "wk_alhamdu",
                textAr = "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ",
                textEn = "All praise is for Allah who gave us life after having taken it from us, and unto Him is the resurrection.",
                virtueAr = "عند الاستيقاظ من النوم — رواه البخاري",
                virtueEn = "Upon waking from sleep — Bukhari",
                targetCount = 1,
                period = AdhkarPeriod.WAKING_UP
            ),
            StructuredDhikr(
                id = "wk_afani",
                textAr = "الْحَمْدُ لِلَّهِ الَّذِي عَافَانِي فِي جَسَدِي، وَرَدَّ عَلَيَّ رُوحِي، وَأَذِنَ لِي بِذِكْرِهِ",
                textEn = "All praise is for Allah who restored to me my health, returned my soul, and permitted me to remember Him.",
                virtueAr = "دعاء الاستيقاظ — رواه الترمذي",
                virtueEn = "Morning gratitude upon waking — Tirmidhi",
                targetCount = 1,
                period = AdhkarPeriod.WAKING_UP
            ),

            // ─── Travel (دعاء السفر) ─────────────────────────────────────────
            StructuredDhikr(
                id = "tr_subhan",
                textAr = "اللَّهُ أَكْبَرُ، اللَّهُ أَكْبَرُ، اللَّهُ أَكْبَرُ، سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَٰذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ وَإِنَّا إِلَىٰ رَبِّنَا لَمُنْقَلِبُونَ، اللَّهُمَّ إِنَّا نَسْأَلُكَ فِي سَفَرِنَا هَٰذَا الْبِرَّ وَالتَّقْوَىٰ، وَمِنَ الْعَمَلِ مَا تَرْضَىٰ، اللَّهُمَّ هَوِّنْ عَلَيْنَا سَفَرَنَا هَٰذَا وَاطْوِ عَنَّا بُعْدَهُ، اللَّهُمَّ أَنْتَ الصَّاحِبُ فِي السَّفَرِ وَالْخَلِيفَةُ فِي الْأَهْلِ",
                textEn = "Allah is the Greatest (3×). Glory to Him who has subjected this to us, and we could never have done it by ourselves, and unto our Lord we shall return. O Allah, we ask You in this journey for righteousness, piety, and deeds pleasing to You. Make this journey easy and shorten its distance. You are our Companion in travel and Guardian over our family.",
                virtueAr = "دعاء السفر المأثور — رواه مسلم",
                virtueEn = "Prophetic travel supplication — Muslim",
                targetCount = 1,
                period = AdhkarPeriod.TRAVEL
            ),
            StructuredDhikr(
                id = "tr_astawdi",
                textAr = "أَسْتَوْدِعُكُمُ اللَّهَ الَّذِي لَا تَضِيعُ وَدَائِعُهُ",
                textEn = "I entrust you to Allah, whose trusts are never lost.",
                virtueAr = "دعاء المسافر للمقيم",
                virtueEn = "Traveler's farewell du'a — Ibn Majah",
                targetCount = 1,
                period = AdhkarPeriod.TRAVEL
            ),

            // ─── Distress & Relief (دعاء الكرب والهمّ) ────────────────────────
            StructuredDhikr(
                id = "ds_yunus",
                textAr = "لَا إِلَٰهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ",
                textEn = "There is no deity except You; exalted are You. Indeed, I have been of the wrongdoers.",
                virtueAr = "دعوة ذي النون — لم يدعُ بها مسلم قط إلا استجاب الله له",
                virtueEn = "Du'a of Prophet Yunus (AS) — Tirmidhi",
                targetCount = 3,
                period = AdhkarPeriod.DISTRESS
            ),
            StructuredDhikr(
                id = "ds_karb",
                textAr = "لَا إِلَٰهَ إِلَّا اللَّهُ الْعَظِيمُ الْحَلِيمُ، لَا إِلَٰهَ إِلَّا اللَّهُ رَبُّ الْعَرْشِ الْعَظِيمِ، لَا إِلَٰهَ إِلَّا اللَّهُ رَبُّ السَّمَاوَاتِ وَرَبُّ الْأَرْضِ وَرَبُّ الْعَرْشِ الْكَرِيمِ",
                textEn = "None has the right to be worshipped except Allah the Tremendous, the Forbearing; Lord of the Magnificent Throne; Lord of the heavens, Lord of the earth, and Lord of the Noble Throne.",
                virtueAr = "دعاء الكرب العظيم — متفق عليه",
                virtueEn = "Supplication in severe distress — Agreed Upon",
                targetCount = 1,
                period = AdhkarPeriod.DISTRESS
            ),
            StructuredDhikr(
                id = "ds_rahmatak",
                textAr = "اللَّهُمَّ رَحْمَتَكَ أَرْجُو فَلَا تَكِلْنِي إِلَى نَفْسِي طَرْفَةَ عَيْنٍ، وَأَصْلِحْ لِي شَأْنِي كُلَّهُ، لَا إِلَٰهَ إِلَّا أَنْتَ",
                textEn = "O Allah, it is Your mercy that I hope for, so do not leave me to myself even for the blink of an eye, and rectify all of my affairs. There is no deity except You.",
                virtueAr = "دعاء المكروب — رواه أبو داود",
                virtueEn = "Du'a for relief from anxiety — Abu Dawud",
                targetCount = 3,
                period = AdhkarPeriod.DISTRESS
            )
        )
    }
}
