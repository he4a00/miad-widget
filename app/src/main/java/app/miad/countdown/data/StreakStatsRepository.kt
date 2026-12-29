package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HabitTrack(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    QURAN("quran", "ورد القرآن", "Quran Wird"),
    PRAYER("prayer", "الصلوات الخمس", "5 Daily Prayers"),
    ADHKAR("adhkar", "الأذكار والمسبحة", "Adhkar & Tasbih"),
    HADITH("hadith", "الحديث والسنّة", "Hadith & Sunnah"),
    HEALTH("health", "صحتي والترطيب", "Health & Hydration"),
    OVERALL("overall", "سلسلة ميعاد الشاملة", "Miad Companion Streak")
}

data class DayActivityCell(
    val dateKey: String,
    val completed: Boolean,
    val isGraceUsed: Boolean = false,
    val isToday: Boolean = false
)

data class TrackStreakSnapshot(
    val track: HabitTrack,
    val currentStreak: Int,
    val bestStreak: Int,
    val totalDays: Int,
    val completedToday: Boolean,
    val graceUsedInLast7Days: Boolean,
    val last30Days: List<DayActivityCell>,
    val consistency30Pct: Int
)

/**
 * Unified offline Streaks & Statistics engine for Miad across Quran, Prayer (5/5),
 * Adhkar & Tasbih, Hadith, and Overall Companion Streak.
 *
 * Compassion Rule: each track gets 1 automatic Grace Day (يوم راحة) per 7-day window
 * so a single missed day never breaks a long streak, while Best Streak is always preserved.
 */
class StreakStatsRepository private constructor(private val appContext: Context) {

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun recordActivity(track: HabitTrack, dateKey: String = todayKey()) {
        if (track == HabitTrack.OVERALL) return
        val key = daysKey(track)
        val existing = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        if (existing.add(dateKey)) {
            prefs.edit().putStringSet(key, existing).apply()
        }
        // Always update persisted best streaks
        val snap = computeSnapshot(track)
        persistBestIfHigher(track, snap.currentStreak)
        val overallSnap = computeSnapshot(HabitTrack.OVERALL)
        persistBestIfHigher(HabitTrack.OVERALL, overallSnap.currentStreak)
    }

    fun addQuranPagesAllTime(delta: Int) {
        if (delta <= 0) return
        val cur = prefs.getInt(KEY_TOTAL_QURAN_PAGES, 0)
        prefs.edit().putInt(KEY_TOTAL_QURAN_PAGES, cur + delta).apply()
        recordActivity(HabitTrack.QURAN)
    }

    fun readQuranPagesAllTime(): Int = prefs.getInt(KEY_TOTAL_QURAN_PAGES, 0)

    fun incrementTasbihAllTime(delta: Int = 1) {
        if (delta <= 0) return
        val cur = prefs.getInt(KEY_TOTAL_TASBIH, 0)
        prefs.edit().putInt(KEY_TOTAL_TASBIH, cur + delta).apply()
        recordActivity(HabitTrack.ADHKAR)
    }

    fun readTasbihAllTime(): Int = prefs.getInt(KEY_TOTAL_TASBIH, 0)

    fun recordPrayerCheckInDelta(delta: Int, fullFiveToday: Boolean) {
        if (delta != 0) {
            val cur = (prefs.getInt(KEY_TOTAL_PRAYERS_LOGGED, 0) + delta).coerceAtLeast(0)
            prefs.edit().putInt(KEY_TOTAL_PRAYERS_LOGGED, cur).apply()
        }
        if (fullFiveToday) {
            recordActivity(HabitTrack.PRAYER)
        }
    }

    fun readTotalPrayersLogged(): Int = prefs.getInt(KEY_TOTAL_PRAYERS_LOGGED, 0)

    fun isStreakSaverEnabled(): Boolean = prefs.getBoolean(KEY_STREAK_SAVER_ENABLED, false)

    fun setStreakSaverEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STREAK_SAVER_ENABLED, enabled).apply()
    }

    fun readActiveDays(track: HabitTrack): Set<String> {
        return if (track == HabitTrack.OVERALL) {
            val union = HashSet<String>()
            union.addAll(prefs.getStringSet(daysKey(HabitTrack.QURAN), emptySet()).orEmpty())
            union.addAll(prefs.getStringSet(daysKey(HabitTrack.PRAYER), emptySet()).orEmpty())
            union.addAll(prefs.getStringSet(daysKey(HabitTrack.ADHKAR), emptySet()).orEmpty())
            union.addAll(prefs.getStringSet(daysKey(HabitTrack.HADITH), emptySet()).orEmpty())
            union.addAll(prefs.getStringSet(daysKey(HabitTrack.HEALTH), emptySet()).orEmpty())
            union
        } else {
            prefs.getStringSet(daysKey(track), emptySet()).orEmpty()
        }
    }

    fun computeSnapshot(track: HabitTrack, nowMillis: Long = System.currentTimeMillis()): TrackStreakSnapshot {
        val days = readActiveDays(track)
        val today = formatDateKey(nowMillis)
        val completedToday = days.contains(today)

        // Walk backward from today (or yesterday if not completed today yet) with 1 automatic Grace Day per 7 days
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        if (!completedToday) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        var streak = 0
        val graceDates = HashSet<String>()
        var daysSinceLastGrace = 7 // allow 1st grace immediately if needed
        var steps = 0

        while (steps < 3650) {
            val dk = formatDateKey(cal.timeInMillis)
            if (days.contains(dk)) {
                streak++
                daysSinceLastGrace++
                cal.add(Calendar.DAY_OF_YEAR, -1)
                steps++
            } else {
                // Check if we can bridge a single missed day with our weekly Grace Day
                val prevCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                val prevDk = formatDateKey(prevCal.timeInMillis)
                if (streak > 0 && daysSinceLastGrace >= 7 && days.contains(prevDk)) {
                    graceDates.add(dk)
                    daysSinceLastGrace = 0
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                    steps++
                } else {
                    break
                }
            }
        }

        val storedBest = prefs.getInt(bestKey(track), 0)
        val best = maxOf(storedBest, streak)
        if (best > storedBest) {
            prefs.edit().putInt(bestKey(track), best).apply()
        }

        // Build last 30 days grid (oldest -> newest)
        val last30 = ArrayList<DayActivityCell>(30)
        var doneIn30 = 0
        var graceIn7 = false
        for (offset in 29 downTo 0) {
            val c = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val dk = formatDateKey(c.timeInMillis)
            val done = days.contains(dk)
            val grace = graceDates.contains(dk)
            if (done) doneIn30++
            if (grace && offset < 7) graceIn7 = true
            last30.add(
                DayActivityCell(
                    dateKey = dk,
                    completed = done,
                    isGraceUsed = grace,
                    isToday = offset == 0
                )
            )
        }

        val pct30 = ((doneIn30 * 100f) / 30f).toInt().coerceIn(0, 100)

        return TrackStreakSnapshot(
            track = track,
            currentStreak = streak,
            bestStreak = best,
            totalDays = days.size,
            completedToday = completedToday,
            graceUsedInLast7Days = graceIn7,
            last30Days = last30,
            consistency30Pct = pct30
        )
    }

    private fun persistBestIfHigher(track: HabitTrack, current: Int) {
        val stored = prefs.getInt(bestKey(track), 0)
        if (current > stored) {
            prefs.edit().putInt(bestKey(track), current).apply()
        }
    }

    private fun daysKey(track: HabitTrack) = "days_${track.id}"
    private fun bestKey(track: HabitTrack) = "best_${track.id}"

    private fun todayKey(): String = formatDateKey(System.currentTimeMillis())

    private fun formatDateKey(epochMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))

    companion object {
        const val PREFS_NAME = "miad_streaks_stats_prefs"
        private const val KEY_TOTAL_QURAN_PAGES = "total_quran_pages"
        private const val KEY_TOTAL_TASBIH = "total_tasbih_all_time"
        private const val KEY_TOTAL_PRAYERS_LOGGED = "total_prayers_logged"
        private const val KEY_STREAK_SAVER_ENABLED = "streak_saver_notif_enabled"

        @Volatile
        private var instance: StreakStatsRepository? = null

        fun getInstance(context: Context): StreakStatsRepository {
            return instance ?: synchronized(this) {
                instance ?: StreakStatsRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
