package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Calm 1-Line Daily Intention ("نية / تركيز اليوم"):
 * Automatically resets at midnight so it stays fresh and never turns into a stressful backlog.
 */
class DailyIntentionRepository private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readTodayIntention(): String {
        val savedDay = prefs.getString(KEY_DAY, null)
        if (savedDay != todayKey()) return ""
        return prefs.getString(KEY_TEXT, "")?.trim() ?: ""
    }

    fun saveTodayIntention(text: String) {
        prefs.edit()
            .putString(KEY_DAY, todayKey())
            .putString(KEY_TEXT, text.trim().take(72))
            .apply()
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        private const val PREFS_NAME = "miad_daily_intention_prefs"
        private const val KEY_DAY = "intention_day"
        private const val KEY_TEXT = "intention_text"

        @Volatile
        private var instance: DailyIntentionRepository? = null

        fun getInstance(context: Context): DailyIntentionRepository {
            return instance ?: synchronized(this) {
                instance ?: DailyIntentionRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
