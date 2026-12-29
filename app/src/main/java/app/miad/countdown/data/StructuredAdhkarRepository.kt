package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AdhkarPeriod(val labelAr: String, val labelEn: String) {
    MORNING("أذكار الصباح", "Morning Adhkar"),
    EVENING("أذكار المساء", "Evening Adhkar")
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

class StructuredAdhkarRepository private constructor(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun defaultPeriod(nowMillis: Long = System.currentTimeMillis()): AdhkarPeriod {
        val h = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return if (h in 3..14) AdhkarPeriod.MORNING else AdhkarPeriod.EVENING
    }

    fun itemsFor(period: AdhkarPeriod): List<StructuredDhikr> =
        CURATED_LIST.filter { it.period == null || it.period == period }

    fun readRemaining(period: AdhkarPeriod, itemId: String, targetCount: Int): Int {
        val key = "${todayKey()}_${period.name}_$itemId"
        return prefs.getInt(key, targetCount).coerceIn(0, targetCount)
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
            )
        )
    }
}
