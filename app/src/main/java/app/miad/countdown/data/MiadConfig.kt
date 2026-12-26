package app.miad.countdown.data

import android.graphics.Color
import java.util.Calendar

enum class WidgetTheme(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val bgTop: Int,
    val bgBottom: Int,
    val orbOne: Int,
    val orbTwo: Int,
    val glassFillBase: Int,
    val glassBorderTop: Int,
    val glassBorderBottom: Int,
    val primaryText: Int,
    val secondaryText: Int,
    val defaultAccent: Int,
    val chipFill: Int,
    val trackColor: Int,
    val isLight: Boolean
) {
    DARK_FROST(
        id = "dark_frost",
        labelAr = "ليلي فلكي",
        labelEn = "Dark Frost",
        bgTop = Color.parseColor("#0D1530"),
        bgBottom = Color.parseColor("#0A0F21"),
        orbOne = Color.parseColor("#6D5BFF"),
        orbTwo = Color.parseColor("#2EC5FF"),
        glassFillBase = Color.parseColor("#182240"),
        glassBorderTop = Color.parseColor("#66FFFFFF"),
        glassBorderBottom = Color.parseColor("#1AFFFFFF"),
        primaryText = Color.parseColor("#F7F9FF"),
        secondaryText = Color.parseColor("#B6C2E2"),
        defaultAccent = Color.parseColor("#7C9BFF"),
        chipFill = Color.parseColor("#28FFFFFF"),
        trackColor = Color.parseColor("#33FFFFFF"),
        isLight = false
    ),
    LIGHT_FROST(
        id = "light_frost",
        labelAr = "ثلجي فاتح",
        labelEn = "Light Frost",
        bgTop = Color.parseColor("#EBF1FF"),
        bgBottom = Color.parseColor("#DFE8FF"),
        orbOne = Color.parseColor("#8FA8FF"),
        orbTwo = Color.parseColor("#72E4DF"),
        glassFillBase = Color.parseColor("#F5F8FF"),
        glassBorderTop = Color.parseColor("#CCFFFFFF"),
        glassBorderBottom = Color.parseColor("#55A8B8E0"),
        primaryText = Color.parseColor("#111A36"),
        secondaryText = Color.parseColor("#47567D"),
        defaultAccent = Color.parseColor("#4C6BFF"),
        chipFill = Color.parseColor("#55FFFFFF"),
        trackColor = Color.parseColor("#29111A36"),
        isLight = true
    ),
    SUNSET_GLOW(
        id = "sunset_glow",
        labelAr = "غروب دافئ",
        labelEn = "Sunset Glow",
        bgTop = Color.parseColor("#29142B"),
        bgBottom = Color.parseColor("#1A0F24"),
        orbOne = Color.parseColor("#FF6B6B"),
        orbTwo = Color.parseColor("#FFB86C"),
        glassFillBase = Color.parseColor("#331B36"),
        glassBorderTop = Color.parseColor("#66FFD8C2"),
        glassBorderBottom = Color.parseColor("#1AFFA686"),
        primaryText = Color.parseColor("#FFF7F2"),
        secondaryText = Color.parseColor("#E8C4C4"),
        defaultAccent = Color.parseColor("#FF8F6B"),
        chipFill = Color.parseColor("#2AFFE6D9"),
        trackColor = Color.parseColor("#33FFE6D9"),
        isLight = false
    ),
    EMERALD_MIST(
        id = "emerald_mist",
        labelAr = "زمردي",
        labelEn = "Emerald Mist",
        bgTop = Color.parseColor("#0B2427"),
        bgBottom = Color.parseColor("#07181B"),
        orbOne = Color.parseColor("#1ED1A5"),
        orbTwo = Color.parseColor("#38BDF8"),
        glassFillBase = Color.parseColor("#113136"),
        glassBorderTop = Color.parseColor("#66B8FFEE"),
        glassBorderBottom = Color.parseColor("#1A9BF6E4"),
        primaryText = Color.parseColor("#F1FFFC"),
        secondaryText = Color.parseColor("#A9DBD3"),
        defaultAccent = Color.parseColor("#3BE3B9"),
        chipFill = Color.parseColor("#24B8FFEE"),
        trackColor = Color.parseColor("#33B8FFEE"),
        isLight = false
    );

    companion object {
        fun fromId(id: String?): WidgetTheme {
            return entries.firstOrNull { it.id == id } ?: DARK_FROST
        }
    }
}

enum class AppLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code == "en") ENGLISH else ARABIC
    }
}

enum class NumeralStyle(val id: String) {
    WESTERN("western"),
    ARABIC_INDIC("arabic_indic");

    companion object {
        fun fromId(id: String?): NumeralStyle =
            if (id == "arabic_indic") ARABIC_INDIC else WESTERN
    }
}

data class MiadConfig(
    val title: String = DEFAULT_TITLE_AR,
    val celebrationMessage: String = DEFAULT_CELEBRATION_AR,
    val targetEpochMillis: Long = defaultFebFirst2027Millis(),
    val startEpochMillis: Long = System.currentTimeMillis(),
    val theme: WidgetTheme = WidgetTheme.DARK_FROST,
    val customAccentArgb: Int? = null,
    val glassOpacity: Float = 0.78f,
    val language: AppLanguage = AppLanguage.ARABIC,
    val numeralStyle: NumeralStyle = NumeralStyle.WESTERN,
    val showProgressBar: Boolean = true,
    val alertWeekBefore: Boolean = false,
    val alertDayBefore: Boolean = false,
    val alertOnArrival: Boolean = true
) {
    val effectiveAccent: Int
        get() = customAccentArgb ?: theme.defaultAccent

    val isArabic: Boolean
        get() = language == AppLanguage.ARABIC

    companion object {
        const val DEFAULT_TITLE_AR = "العد التنازلي لـ 1 فبراير"
        const val DEFAULT_TITLE_EN = "Countdown to Feb 1"
        const val DEFAULT_CELEBRATION_AR = "وصلنا إلى الموعد! 🎉"
        const val DEFAULT_CELEBRATION_EN = "The day is here! 🎉"

        val ACCENT_PRESETS: List<Int> = listOf(
            Color.parseColor("#7C9BFF"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#3BE3B9"),
            Color.parseColor("#FF8F6B"),
            Color.parseColor("#F472B6"),
            Color.parseColor("#A78BFA"),
            Color.parseColor("#FBBF24"),
            Color.parseColor("#4C6BFF")
        )

        fun defaultFebFirst2027Millis(): Long {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.YEAR, 2027)
                set(Calendar.MONTH, Calendar.FEBRUARY)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            // Keep Feb 1, 2027 as default even if opened slightly after,
            // so the user immediately sees count-up or countdown as requested.
            return if (now.get(Calendar.YEAR) <= 2027) {
                target.timeInMillis
            } else {
                target.apply { set(Calendar.YEAR, now.get(Calendar.YEAR) + 1) }.timeInMillis
            }
        }
    }
}
