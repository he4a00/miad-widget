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

        val legacyShowProgress = prefs.getBoolean(KEY_SHOW_PROGRESS, true)
        val defaultProgressId = if (legacyShowProgress) {
            ProgressStyle.TICK_TIMELINE.id
        } else {
            ProgressStyle.HIDDEN.id
        }

        return MiadConfig(
            title = prefs.getString(KEY_TITLE, defaultTitle) ?: defaultTitle,
            celebrationMessage = prefs.getString(KEY_CELEBRATION, defaultCelebration)
                ?: defaultCelebration,
            customQuote = prefs.getString(KEY_CUSTOM_QUOTE, "") ?: "",
            targetEpochMillis = targetMillis,
            startEpochMillis = startMillis,
            theme = WidgetTheme.fromId(prefs.getString(KEY_THEME, WidgetTheme.MOONLIT_NIGHT.id)),
            layoutStyle = WidgetLayoutStyle.fromId(
                prefs.getString(KEY_LAYOUT_STYLE, WidgetLayoutStyle.BALANCED_HERO.id)
            ),
            surfaceFinish = SurfaceFinish.fromId(
                prefs.getString(KEY_SURFACE_FINISH, SurfaceFinish.FROSTED_GLASS.id)
            ),
            progressStyle = ProgressStyle.fromId(
                prefs.getString(KEY_PROGRESS_STYLE, defaultProgressId)
            ),
            customAccentArgb = customAccent,
            glassOpacity = prefs.getFloat(KEY_OPACITY, 0.94f).coerceIn(0.45f, 1.0f),
            artVisibility = prefs.getFloat(KEY_ART_VISIBILITY, 0.85f).coerceIn(0.0f, 1.0f),
            cornerRadiusDp = prefs.getFloat(KEY_CORNER_RADIUS, 30f).coerceIn(10f, 44f),
            heroBold = prefs.getBoolean(KEY_HERO_BOLD, true),
            minimalMode = prefs.getBoolean(KEY_MINIMAL_MODE, false),
            daylightAdaptive = prefs.getBoolean(KEY_DAYLIGHT_ADAPTIVE, true),
            perCategoryWorlds = prefs.getBoolean(KEY_PER_CATEGORY_WORLDS, true),
            showDailyQuote = prefs.getBoolean(KEY_SHOW_DAILY_QUOTE, true),
            showWeather = prefs.getBoolean(KEY_SHOW_WEATHER, false),
            tempUnit = TempUnit.fromId(prefs.getString(KEY_TEMP_UNIT, TempUnit.CELSIUS.id)),
            language = lang,
            numeralStyle = NumeralStyle.fromId(
                prefs.getString(KEY_NUMERAL_STYLE, NumeralStyle.WESTERN.id)
            ),
            alertWeekBefore = prefs.getBoolean(KEY_ALERT_WEEK, false),
            alertDayBefore = prefs.getBoolean(KEY_ALERT_DAY, false),
            alertOnArrival = prefs.getBoolean(KEY_ALERT_ARRIVAL, true),
            customMilestoneDays = prefs.getString(KEY_CUSTOM_MILESTONES, "")
                .orEmpty()
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..365 }
                .toSet()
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
            .putString(KEY_CUSTOM_QUOTE, config.customQuote.trim())
            .putLong(KEY_TARGET_MILLIS, config.targetEpochMillis)
            .putLong(KEY_START_MILLIS, config.startEpochMillis)
            .putString(KEY_THEME, config.theme.id)
            .putString(KEY_LAYOUT_STYLE, config.layoutStyle.id)
            .putString(KEY_SURFACE_FINISH, config.surfaceFinish.id)
            .putString(KEY_PROGRESS_STYLE, config.progressStyle.id)
            .putBoolean(KEY_HAS_CUSTOM_ACCENT, config.customAccentArgb != null)
            .putInt(KEY_CUSTOM_ACCENT, config.customAccentArgb ?: config.theme.defaultAccent)
            .putFloat(KEY_OPACITY, config.glassOpacity.coerceIn(0.45f, 1.0f))
            .putFloat(KEY_ART_VISIBILITY, config.artVisibility.coerceIn(0.0f, 1.0f))
            .putFloat(KEY_CORNER_RADIUS, config.cornerRadiusDp.coerceIn(10f, 44f))
            .putBoolean(KEY_HERO_BOLD, config.heroBold)
            .putBoolean(KEY_MINIMAL_MODE, config.minimalMode)
            .putBoolean(KEY_DAYLIGHT_ADAPTIVE, config.daylightAdaptive)
            .putBoolean(KEY_PER_CATEGORY_WORLDS, config.perCategoryWorlds)
            .putBoolean(KEY_SHOW_DAILY_QUOTE, config.showDailyQuote)
            .putBoolean(KEY_SHOW_WEATHER, config.showWeather)
            .putString(KEY_TEMP_UNIT, config.tempUnit.id)
            .putString(KEY_LANGUAGE, config.language.code)
            .putString(KEY_NUMERAL_STYLE, config.numeralStyle.id)
            .putBoolean(KEY_SHOW_PROGRESS, config.showProgressBar)
            .putBoolean(KEY_ALERT_WEEK, config.alertWeekBefore)
            .putBoolean(KEY_ALERT_DAY, config.alertDayBefore)
            .putBoolean(KEY_ALERT_ARRIVAL, config.alertOnArrival)
            .putString(KEY_CUSTOM_MILESTONES, config.customMilestoneDays.sorted().joinToString(","))
            .apply()
        _configFlow.value = readConfig()
    }

    fun resetToDefaults(): MiadConfig {
        val fresh = MiadConfig(startEpochMillis = System.currentTimeMillis())
        saveConfig(fresh)
        return fresh
    }

    companion object {
        private const val PREFS_NAME = "miad_countdown_prefs"
        private const val KEY_TITLE = "title"
        private const val KEY_CELEBRATION = "celebration_message"
        private const val KEY_CUSTOM_QUOTE = "custom_quote"
        private const val KEY_TARGET_MILLIS = "target_epoch_millis"
        private const val KEY_START_MILLIS = "start_epoch_millis"
        private const val KEY_THEME = "theme_id"
        private const val KEY_LAYOUT_STYLE = "layout_style"
        private const val KEY_SURFACE_FINISH = "surface_finish"
        private const val KEY_PROGRESS_STYLE = "progress_style"
        private const val KEY_HAS_CUSTOM_ACCENT = "has_custom_accent"
        private const val KEY_CUSTOM_ACCENT = "custom_accent_argb"
        private const val KEY_OPACITY = "glass_opacity"
        private const val KEY_ART_VISIBILITY = "art_visibility"
        private const val KEY_CORNER_RADIUS = "corner_radius_dp"
        private const val KEY_HERO_BOLD = "hero_bold"
        private const val KEY_MINIMAL_MODE = "minimal_mode"
        private const val KEY_DAYLIGHT_ADAPTIVE = "daylight_adaptive"
        private const val KEY_PER_CATEGORY_WORLDS = "per_category_worlds"
        private const val KEY_SHOW_DAILY_QUOTE = "show_daily_quote"
        private const val KEY_SHOW_WEATHER = "show_weather"
        private const val KEY_TEMP_UNIT = "temp_unit"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_NUMERAL_STYLE = "numeral_style"
        private const val KEY_SHOW_PROGRESS = "show_progress_bar"
        private const val KEY_ALERT_WEEK = "alert_week_before"
        private const val KEY_ALERT_DAY = "alert_day_before"
        private const val KEY_ALERT_ARRIVAL = "alert_on_arrival"
        private const val KEY_CUSTOM_MILESTONES = "custom_milestone_days"

        @Volatile
        private var instance: MiadPreferences? = null

        fun getInstance(context: Context): MiadPreferences {
            return instance ?: synchronized(this) {
                instance ?: MiadPreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}
