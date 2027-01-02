package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import kotlin.math.ceil

enum class RamadanFastStatus(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    NONE("none", "غير مسجل", "Unlogged"),
    FASTED("fasted", "صائم ✓", "Fasted ✓"),
    EXCUSED("excused", "عذر", "Excused"),
    QADA("qada", "قضاء", "Qada");

    fun next(): RamadanFastStatus = when (this) {
        NONE -> FASTED
        FASTED -> EXCUSED
        EXCUSED -> QADA
        QADA -> NONE
    }

    companion object {
        fun fromId(id: String?): RamadanFastStatus =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class DynamicKhatmaPlan(
    val currentPage: Int,
    val ramadanDay: Int,
    val remainingPages: Int,
    val remainingDays: Int,
    val pagesPerDay: Int,
    val pagesPerPrayer: Float
)

/**
 * Offline Ramadan 1448 Sanctuary repository:
 * - Auto-activates during Ramadan (respecting user's Hijri offset) OR via Preview toggle in Global Settings.
 * - Tracks 30-Juz Ramadan Khatma checklist, dynamic 30-day Khatma planner, 30-day fasting tracker,
 *   daily Taraweeh raka'at (8 / 11 / 20), daily charity check-in, Last 10 Nights checklist,
 *   and 30 curated authentic Quranic & Prophetic daily du'as.
 */
class RamadanRepository private constructor(private val appContext: Context) {

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPreviewEnabled(): Boolean = prefs.getBoolean(KEY_PREVIEW_RAMADAN, false)

    fun setPreviewEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREVIEW_RAMADAN, enabled).apply()
    }

    fun isRamadanModeActive(hijriOffsetDays: Int = 0, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return isPreviewEnabled() || HijriCalendarHelper.isRamadan(nowMillis, hijriOffsetDays)
    }

    fun currentRamadanDay(hijriOffsetDays: Int = 0, nowMillis: Long = System.currentTimeMillis()): Int {
        val (_, month0, day) = HijriCalendarHelper.currentHijriYearMonthDay(nowMillis, hijriOffsetDays)
        return if (month0 == 8) day.coerceIn(1, 30) else 1
    }

    // ─── 30-Juz Khatma Checklist ─────────────────────────────────────────────

    fun readCompletedJuz(): Set<Int> {
        val raw = prefs.getStringSet(KEY_JUZ_DONE, emptySet()).orEmpty()
        return raw.mapNotNull { it.toIntOrNull() }.filter { it in 1..30 }.toSet()
    }

    fun toggleJuzCompleted(juz: Int): Boolean {
        if (juz !in 1..30) return false
        val cur = readCompletedJuz().toMutableSet()
        val nowDone = if (cur.contains(juz)) {
            cur.remove(juz)
            false
        } else {
            cur.add(juz)
            true
        }
        prefs.edit().putStringSet(KEY_JUZ_DONE, cur.map { it.toString() }.toSet()).apply()
        if (nowDone) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.QURAN)
        }
        return nowDone
    }

    fun toggleJuz(juz: Int): Boolean = toggleJuzCompleted(juz)

    // ─── Last 10 Nights Checklist (21..30) ───────────────────────────────────

    fun readCompletedLast10Nights(): Set<Int> {
        val raw = prefs.getStringSet(KEY_LAST10_DONE, emptySet()).orEmpty()
        return raw.mapNotNull { it.toIntOrNull() }.filter { it in 21..30 }.toSet()
    }

    fun readLastTenNights(): Set<Int> = readCompletedLast10Nights()

    fun toggleLast10Night(night: Int): Boolean {
        if (night !in 21..30) return false
        val cur = readCompletedLast10Nights().toMutableSet()
        val nowDone = if (cur.contains(night)) {
            cur.remove(night)
            false
        } else {
            cur.add(night)
            true
        }
        prefs.edit().putStringSet(KEY_LAST10_DONE, cur.map { it.toString() }.toSet()).apply()
        if (nowDone) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.ADHKAR)
        }
        return nowDone
    }

    fun toggleLastTenNight(night: Int): Boolean = toggleLast10Night(night)

    // ─── Daily Taraweeh & Raka'at Log (0 -> 8 -> 11 -> 20 -> 0) ──────────────

    fun isTaraweehDoneToday(): Boolean =
        prefs.getString(KEY_TARAWEEH_DAY, null) == todayKey()

    fun toggleTaraweehToday(): Boolean {
        val today = todayKey()
        return if (isTaraweehDoneToday()) {
            prefs.edit()
                .remove(KEY_TARAWEEH_DAY)
                .putString(KEY_TARAWEEH_RAKAAT_DAY, today)
                .putInt(KEY_TARAWEEH_RAKAAT_COUNT, 0)
                .apply()
            false
        } else {
            prefs.edit()
                .putString(KEY_TARAWEEH_DAY, today)
                .putString(KEY_TARAWEEH_RAKAAT_DAY, today)
                .putInt(KEY_TARAWEEH_RAKAAT_COUNT, 8)
                .apply()
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.PRAYER)
            true
        }
    }

    fun readTaraweehRakaatToday(): Int {
        val today = todayKey()
        if (prefs.getString(KEY_TARAWEEH_RAKAAT_DAY, null) == today) {
            val saved = prefs.getInt(KEY_TARAWEEH_RAKAAT_COUNT, 0)
            if (saved in listOf(0, 8, 11, 20)) return saved
        }
        return if (isTaraweehDoneToday()) 8 else 0
    }

    fun cycleTaraweehRakaatToday(): Int {
        val today = todayKey()
        val prev = readTaraweehRakaatToday()
        val next = when (prev) {
            0 -> 8
            8 -> 11
            11 -> 20
            else -> 0
        }
        val editor = prefs.edit()
            .putString(KEY_TARAWEEH_RAKAAT_DAY, today)
            .putInt(KEY_TARAWEEH_RAKAAT_COUNT, next)
        if (next > 0) {
            editor.putString(KEY_TARAWEEH_DAY, today)
        } else {
            editor.remove(KEY_TARAWEEH_DAY)
        }
        editor.apply()
        if (prev == 0 && next > 0) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.PRAYER)
        }
        return next
    }

    // ─── Daily Charity (Sadaqah) Log ─────────────────────────────────────────

    fun isCharityDoneToday(): Boolean =
        prefs.getString(KEY_CHARITY_DAY, null) == todayKey()

    fun toggleCharityToday(): Boolean {
        val today = todayKey()
        return if (isCharityDoneToday()) {
            prefs.edit().remove(KEY_CHARITY_DAY).apply()
            false
        } else {
            prefs.edit().putString(KEY_CHARITY_DAY, today).apply()
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.ADHKAR)
            true
        }
    }

    // ─── 30-Day Fasting Tracker ──────────────────────────────────────────────

    fun readDayFastStatus(day: Int): RamadanFastStatus {
        if (day !in 1..30) return RamadanFastStatus.NONE
        val raw = prefs.getString("$KEY_FAST_DAY_PREFIX$day", null)
        return RamadanFastStatus.fromId(raw)
    }

    fun cycleDayFastStatus(day: Int): RamadanFastStatus {
        if (day !in 1..30) return RamadanFastStatus.NONE
        val prev = readDayFastStatus(day)
        val next = prev.next()
        prefs.edit().putString("$KEY_FAST_DAY_PREFIX$day", next.id).apply()
        if (prev == RamadanFastStatus.NONE && next == RamadanFastStatus.FASTED) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.PRAYER)
        }
        return next
    }

    fun readAllDayFastStatuses(): Map<Int, RamadanFastStatus> =
        (1..30).associateWith { readDayFastStatus(it) }

    fun fastedDaysCount(): Int =
        (1..30).count { readDayFastStatus(it) == RamadanFastStatus.FASTED }

    fun excusedDaysCount(): Int =
        (1..30).count { readDayFastStatus(it) == RamadanFastStatus.EXCUSED }

    fun qadaDaysCount(): Int =
        (1..30).count { readDayFastStatus(it) == RamadanFastStatus.QADA }

    // ─── Dynamic 30-Day Khatma Planner ───────────────────────────────────────

    fun computeDynamicKhatmaPlan(currentPage: Int, ramadanDay: Int): DynamicKhatmaPlan {
        val clampedPage = currentPage.coerceIn(0, TOTAL_MUSHAF_PAGES)
        val clampedDay = ramadanDay.coerceIn(1, 30)
        val remainingPages = (TOTAL_MUSHAF_PAGES - clampedPage).coerceAtLeast(0)
        val remainingDays = (30 - clampedDay + 1).coerceAtLeast(1)
        val pagesPerDay = if (remainingPages == 0) {
            0
        } else {
            ceil(remainingPages.toDouble() / remainingDays.toDouble()).toInt()
        }
        val pagesPerPrayer = if (remainingPages == 0) 0f else pagesPerDay.toFloat() / 5f
        return DynamicKhatmaPlan(
            currentPage = clampedPage,
            ramadanDay = clampedDay,
            remainingPages = remainingPages,
            remainingDays = remainingDays,
            pagesPerDay = pagesPerDay,
            pagesPerPrayer = pagesPerPrayer
        )
    }

    // ─── 30 Curated Authentic Quranic & Prophetic Ramadan Daily Du'as ────────

    fun dailyRamadanDua(ramadanDay: Int): Pair<String, String> {
        val idx = ((ramadanDay - 1) % RAMADAN_DAILY_DUAS.size + RAMADAN_DAILY_DUAS.size) % RAMADAN_DAILY_DUAS.size
        return RAMADAN_DAILY_DUAS[idx]
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        const val PREFS_NAME = "miad_ramadan_prefs"
        private const val TOTAL_MUSHAF_PAGES = 604
        private const val KEY_PREVIEW_RAMADAN = "preview_ramadan_mode"
        private const val KEY_JUZ_DONE = "ramadan_juz_done"
        private const val KEY_LAST10_DONE = "ramadan_last10_done"
        private const val KEY_TARAWEEH_DAY = "ramadan_taraweeh_day"
        private const val KEY_TARAWEEH_RAKAAT_DAY = "ramadan_taraweeh_rakaat_day"
        private const val KEY_TARAWEEH_RAKAAT_COUNT = "ramadan_taraweeh_rakaat_count"
        private const val KEY_CHARITY_DAY = "ramadan_charity_day"
        private const val KEY_FAST_DAY_PREFIX = "ramadan_fast_day_"

        private val RAMADAN_DAILY_DUAS: List<Pair<String, String>> = listOf(
            "اللَّهُمَّ أَهِلَّهُ عَلَيْنَا بِالْيُمْنِ وَالْإِيمَانِ، وَالسَّلَامَةِ وَالْإِسْلَامِ، وَالتَّوْفِيقِ لِمَا تُحِبُّ وَتَرْضَى" to
                "O Allah, bring this crescent upon us with blessing and faith, safety and Islam, and guidance to what You love and are pleased with.",
            "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ" to
                "Our Lord, grant us good in this world and good in the Hereafter, and protect us from the punishment of the Fire.",
            "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ، وَشُكْرِكَ، وَحُسْنِ عِبَادَتِكَ" to
                "O Allah, help me to remember You, to give thanks to You, and to worship You in the best of ways.",
            "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِن لَّدُنكَ رَحْمَةً إِنَّكَ أَنتَ الْوَهَّابُ" to
                "Our Lord, let not our hearts deviate after You have guided us, and grant us mercy from Yourself. Indeed, You are the Bestower.",
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَى وَالتُّقَى وَالْعَفَافَ وَالْغِنَى" to
                "O Allah, I ask You for guidance, piety, chastity, and contentment.",
            "رَبِّ اشْرَحْ لِي صَدْرِي، وَيَسِّرْ لِي أَمْرِي، وَاحْلُلْ عُقْدَةً مِّن لِّسَانِي" to
                "My Lord, expand for me my chest, ease for me my task, and untie the knot from my tongue.",
            "اللَّهُمَّ إِنِّي ظَلَمْتُ نَفْسِي ظُلْمًا كَثِيرًا، وَلَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ، فَاغْفِرْ لِي مَغْفِرَةً مِنْ عِنْدِكَ وَارْحَمْنِي" to
                "O Allah, I have greatly wronged myself and none forgives sins except You; so forgive me with forgiveness from You and have mercy on me.",
            "رَبَّنَا تَقَبَّلْ مِنَّا إِنَّكَ أَنتَ السَّمِيعُ الْعَلِيمُ، وَتُبْ عَلَيْنَا إِنَّكَ أَنتَ التَّوَّابُ الرَّحِيمُ" to
                "Our Lord, accept from us; indeed You are the All-Hearing, the All-Knowing, and accept our repentance; indeed You are the Accepting of repentance, the Merciful.",
            "اللَّهُمَّ يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ" to
                "O Turner of the hearts, keep my heart steadfast upon Your religion.",
            "رَبِّ اغْفِرْ لِي وَلِوَالِدَيَّ وَلِمَن دَخَلَ بَيْتِيَ مُؤْمِنًا وَلِلْمُؤْمِنِينَ وَالْمُؤْمِنَاتِ" to
                "My Lord, forgive me and my parents and whoever enters my house a believer, and the believing men and believing women.",
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْمًا نَافِعًا، وَرِزْقًا طَيِّبًا، وَعَمَلًا مُتَقَبَّلًا" to
                "O Allah, I ask You for beneficial knowledge, pure provision, and deeds that are accepted.",
            "رَبَّنَا هَبْ لَنَا مِنْ أَزْوَاجِنَا وَذُرِّيَّاتِنَا قُرَّةَ أَعْيُنٍ وَاجْعَلْنَا لِلْمُتَّقِينَ إِمَامًا" to
                "Our Lord, grant us from among our spouses and offspring comfort to our eyes and make us a leader for the righteous.",
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْعَفْوَ وَالْعَافِيَةَ فِي الدُّنْيَا وَالْآخِرَةِ" to
                "O Allah, I ask You for pardon and well-being in this world and the Hereafter.",
            "رَبِّ أَوْزِعْنِي أَنْ أَشْكُرَ نِعْمَتَكَ الَّتِي أَنْعَمْتَ عَلَيَّ وَعَلَىٰ وَالِدَيَّ وَأَنْ أَعْمَلَ صَالِحًا تَرْضَاهُ" to
                "My Lord, enable me to be grateful for Your favor which You have bestowed upon me and my parents, and to do righteousness that pleases You.",
            "اللَّهُمَّ اجْعَلِ الْقُرْآنَ رَبِيعَ قَلْبِي، وَنُورَ صَدْرِي، وَجَلَاءَ حُزْنِي، وَذَهَابَ هَمِّي" to
                "O Allah, make the Quran the spring of my heart, the light of my chest, the remover of my grief, and the departure of my anxiety.",
            "رَبَّنَا ظَلَمْنَا أَنفُسَنَا وَإِن لَّمْ تَغْفِرْ لَنَا وَتَرْحَمْنَا لَنَكُونَنَّ مِنَ الْخَاسِرِينَ" to
                "Our Lord, we have wronged ourselves, and if You do not forgive us and have mercy upon us, we will surely be among the losers.",
            "اللَّهُمَّ آتِ نَفْسِي تَقْوَاهَا، وَزَكِّهَا أَنْتَ خَيْرُ مَنْ زَكَّاهَا، أَنْتَ وَلِيُّهَا وَمَوْلَاهَا" to
                "O Allah, grant my soul its piety and purify it, for You are the best of those who purify it; You are its Guardian and Master.",
            "رَبِّ إِنِّي لِمَا أَنزَلْتَ إِلَيَّ مِنْ خَيْرٍ فَقِيرٌ" to
                "My Lord, indeed I am in need of whatever good You send down to me.",
            "اللَّهُمَّ أَصْلِحْ لِي دِينِي الَّذِي هُوَ عِصْمَةُ أَمْرِي، وَأَصْلِحْ لِي دُنْيَايَ الَّتِي فِيهَا مَعَاشِي، وَأَصْلِحْ لِي آخِرَتِي الَّتِي فِيهَا مَعَادِي" to
                "O Allah, set right for me my religion which is the safeguard of my affairs, my worldly life wherein is my livelihood, and my Hereafter to which is my return.",
            "لَا إِلَٰهَ إِلَّا أَنتَ سُبْحَانَكَ إِنِّي كُنتُ مِنَ الظَّالِمِينَ" to
                "There is no deity except You; exalted are You. Indeed, I have been of the wrongdoers.",
            "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي" to
                "O Allah, indeed You are Pardoning and You love to pardon, so pardon me.",
            "رَبَّنَا اغْفِرْ لَنَا ذُنُوبَنَا وَإِسْرَافَنَا فِي أَمْرِنَا وَثَبِّتْ أَقْدَامَنَا" to
                "Our Lord, forgive us our sins and our excesses in our affairs, and plant our feet firmly.",
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ حُبَّكَ، وَحُبَّ مَنْ يُحِبُّكَ، وَالْعَمَلَ الَّذِي يُبَلِّغُنِي حُبَّكَ" to
                "O Allah, I ask You for Your love, the love of those who love You, and the deeds that will bring me to Your love.",
            "رَبَّنَا آتِنَا مِن لَّدُنكَ رَحْمَةً وَهَيِّئْ لَنَا مِنْ أَمْرِنَا رَشَدًا" to
                "Our Lord, grant us from Yourself mercy and prepare for us from our affair right guidance.",
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْجَنَّةَ وَمَا قَرَّبَ إِلَيْهَا مِنْ قَوْلٍ أَوْ عَمَلٍ، وَأَعُوذُ بِكَ مِنَ النَّارِ وَمَا قَرَّبَ إِلَيْهَا مِنْ قَوْلٍ أَوْ عَمَلٍ" to
                "O Allah, I ask You for Paradise and every word or deed that brings closer to it, and seek refuge in You from the Fire and every word or deed that brings closer to it.",
            "رَبَّنَا لَا تُؤَاخِذْنَا إِن نَّسِينَا أَوْ أَخْطَأْنَا، وَاعْفُ عَنَّا وَاغْفِرْ لَنَا وَارْحَمْنَا" to
                "Our Lord, do not impose blame upon us if we forget or err; pardon us, forgive us, and have mercy upon us.",
            "اللَّهُمَّ إِنَّكَ عَفُوٌّ كَرِيمٌ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي، وَارْزُقْنِي قِيَامَ لَيْلَةِ الْقَدْرِ إِيمَانًا وَاحْتِسَابًا" to
                "O Allah, You are Most Pardoning and Generous, You love to pardon so pardon me, and bless me to stand on Laylat al-Qadr with faith and seeking reward.",
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ خَيْرِ مَا سَأَلَكَ مِنْهُ نَبِيُّكَ مُحَمَّدٌ ﷺ، وَأَعُوذُ بِكَ مِنْ شَرِّ مَا اسْتَعَاذَ مِنْهُ نَبِيُّكَ مُحَمَّدٌ ﷺ" to
                "O Allah, I ask You for the best of what Your Prophet Muhammad ﷺ asked You for, and seek refuge in You from the evil of what Your Prophet Muhammad ﷺ sought refuge from.",
            "اللَّهُمَّ اخْتِمْ لَنَا شَهْرَ رَمَضَانَ بِرِضْوَانِكَ، وَالْعِتْقِ مِنْ نِيرَانِكَ، وَتَقَبَّلْ مِنَّا الصِّيَامَ وَالْقِيَامَ" to
                "O Allah, seal the month of Ramadan for us with Your pleasure and freedom from the Fire, and accept from us our fasting and night prayers.",
            "رَبَّنَا تَقَبَّلْ مِنَّا صِيَامَنَا وَقِيَامَنَا وَصَالِحَ أَعْمَالِنَا، وَاجْعَلْنَا مِنَ الْمَقْبُولِينَ الْفَائِزِينَ" to
                "Our Lord, accept our fasting, our night prayers, and our righteous deeds, and count us among those accepted and triumphant."
        )

        @Volatile
        private var instance: RamadanRepository? = null

        fun getInstance(context: Context): RamadanRepository {
            return instance ?: synchronized(this) {
                instance ?: RamadanRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
