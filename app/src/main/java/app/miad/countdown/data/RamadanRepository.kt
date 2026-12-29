package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Offline Ramadan Companion repository:
 * - Auto-activates during Ramadan (respecting user's Hijri offset) OR via Preview toggle in Global Settings.
 * - Tracks 30-Juz Ramadan Khatma checklist, daily Taraweeh/Qiyam check-in, and Last 10 Nights checklist.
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

    fun readCompletedLast10Nights(): Set<Int> {
        val raw = prefs.getStringSet(KEY_LAST10_DONE, emptySet()).orEmpty()
        return raw.mapNotNull { it.toIntOrNull() }.filter { it in 21..30 }.toSet()
    }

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

    fun isTaraweehDoneToday(): Boolean =
        prefs.getString(KEY_TARAWEEH_DAY, null) == todayKey()

    fun toggleTaraweehToday(): Boolean {
        val today = todayKey()
        return if (isTaraweehDoneToday()) {
            prefs.edit().remove(KEY_TARAWEEH_DAY).apply()
            false
        } else {
            prefs.edit().putString(KEY_TARAWEEH_DAY, today).apply()
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.PRAYER)
            true
        }
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        const val PREFS_NAME = "miad_ramadan_prefs"
        private const val KEY_PREVIEW_RAMADAN = "preview_ramadan_mode"
        private const val KEY_JUZ_DONE = "ramadan_juz_done"
        private const val KEY_LAST10_DONE = "ramadan_last10_done"
        private const val KEY_TARAWEEH_DAY = "ramadan_taraweeh_day"

        @Volatile
        private var instance: RamadanRepository? = null

        fun getInstance(context: Context): RamadanRepository {
            return instance ?: synchronized(this) {
                instance ?: RamadanRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
