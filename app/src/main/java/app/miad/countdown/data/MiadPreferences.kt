package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MiadPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<MiadConfig> = _configFlow.asStateFlow()

    fun readConfig(): MiadConfig {
        val now = System.currentTimeMillis()
        // Persist initial install start date once so the progress bar tracks steadily from day 1.
        val storedStart = prefs.getLong(KEY_START_MILLIS, -1L)
        val startMillis = if (storedStart > 0L) {
            storedStart
        } else {
            prefs.edit().putLong(KEY_START_MILLIS, now).apply()
            now
        }

        val targetMillis = prefs.getLong(KEY_TARGET_MILLIS, MiadConfig.defaultFebFirst2027Millis())
        val lang = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ARABIC.code))
        val defaultTitle = if (lang == AppLanguage.ARABIC) {
            MiadConfig.DEFAULT_TITLE_AR
        } else {
            MiadConfig.DEFAULT_TITLE_EN
        }
        val defaultCelebration = if (lang == AppLanguage.ARABIC) {
            MiadConfig.DEFAULT_CELEBRATION_AR
        } else {
            MiadConfig.DEFAULT_CELEBRATION_EN
        }

        val hasCustomAccent = prefs.getBoolean(KEY_HAS_CUSTOM_ACCENT, false)
        val customAccent = if (hasCustomAccent) prefs.getInt(KEY_CUSTOM_ACCENT, 0) else null

        return MiadConfig(
            title = prefs.getString(KEY_TITLE, defaultTitle) ?: defaultTitle,
            celebrationMessage = prefs.getString(KEY_CELEBRATION, defaultCelebration)
                ?: defaultCelebration,
            targetEpochMillis = targetMillis,
            startEpochMillis = startMillis,
            theme = WidgetTheme.fromId(prefs.getString(KEY_THEME, WidgetTheme.DARK_FROST.id)),
            customAccentArgb = customAccent,
            glassOpacity = prefs.getFloat(KEY_OPACITY, 0.78f).coerceIn(0.35f, 0.96f),
            language = lang,
            numeralStyle = NumeralStyle.fromId(
                prefs.getString(KEY_NUMERAL_STYLE, NumeralStyle.WESTERN.id)
            ),
            showProgressBar = prefs.getBoolean(KEY_SHOW_PROGRESS, true),
            alertWeekBefore = prefs.getBoolean(KEY_ALERT_WEEK, false),
            alertDayBefore = prefs.getBoolean(KEY_ALERT_DAY, false),
            alertOnArrival = prefs.getBoolean(KEY_ALERT_ARRIVAL, true)
        )
    }

    fun saveConfig(config: MiadConfig) {
        prefs.edit()
            .putString(KEY_TITLE, config.title.trim().ifEmpty {
                if (config.isArabic) MiadConfig.DEFAULT_TITLE_AR else MiadConfig.DEFAULT_TITLE_EN
            })
            .putString(KEY_CELEBRATION, config.celebrationMessage.trim().ifEmpty {
                if (config.isArabic) MiadConfig.DEFAULT_CELEBRATION_AR else MiadConfig.DEFAULT_CELEBRATION_EN
            })
            .putLong(KEY_TARGET_MILLIS, config.targetEpochMillis)
            .putLong(KEY_START_MILLIS, config.startEpochMillis)
            .putString(KEY_THEME, config.theme.id)
            .putBoolean(KEY_HAS_CUSTOM_ACCENT, config.customAccentArgb != null)
            .putInt(KEY_CUSTOM_ACCENT, config.customAccentArgb ?: config.theme.defaultAccent)
            .putFloat(KEY_OPACITY, config.glassOpacity.coerceIn(0.35f, 0.96f))
            .putString(KEY_LANGUAGE, config.language.code)
            .putString(KEY_NUMERAL_STYLE, config.numeralStyle.id)
            .putBoolean(KEY_SHOW_PROGRESS, config.showProgressBar)
            .putBoolean(KEY_ALERT_WEEK, config.alertWeekBefore)
            .putBoolean(KEY_ALERT_DAY, config.alertDayBefore)
            .putBoolean(KEY_ALERT_ARRIVAL, config.alertOnArrival)
            .apply()
        _configFlow.value = readConfig()
    }

    companion object {
        private const val PREFS_NAME = "miad_countdown_prefs"
        private const val KEY_TITLE = "title"
        private const val KEY_CELEBRATION = "celebration_message"
        private const val KEY_TARGET_MILLIS = "target_epoch_millis"
        private const val KEY_START_MILLIS = "start_epoch_millis"
        private const val KEY_THEME = "theme_id"
        private const val KEY_HAS_CUSTOM_ACCENT = "has_custom_accent"
        private const val KEY_CUSTOM_ACCENT = "custom_accent_argb"
        private const val KEY_OPACITY = "glass_opacity"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_NUMERAL_STYLE = "numeral_style"
        private const val KEY_SHOW_PROGRESS = "show_progress_bar"
        private const val KEY_ALERT_WEEK = "alert_week_before"
        private const val KEY_ALERT_DAY = "alert_day_before"
        private const val KEY_ALERT_ARRIVAL = "alert_on_arrival"

        @Volatile
        private var instance: MiadPreferences? = null

        fun getInstance(context: Context): MiadPreferences {
            return instance ?: synchronized(this) {
                instance ?: MiadPreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}
