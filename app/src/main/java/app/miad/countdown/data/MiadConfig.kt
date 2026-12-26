package app.miad.countdown.data

import android.graphics.Color
import java.util.Calendar

enum class WidgetTheme(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val bgTop: Int,
    val bgBottom: Int,
    val borderTop: Int,
    val borderBottom: Int,
    val primaryText: Int,
    val secondaryText: Int,
    val defaultAccent: Int,
    val trackColor: Int,
    val isLight: Boolean,
    val isGlass: Boolean
) {
    OBSIDIAN(
        id = "obsidian",
        labelAr = "أوبسيديان",
        labelEn = "Obsidian",
        bgTop = Color.parseColor("#141417"),
        bgBottom = Color.parseColor("#0E0E10"),
        borderTop = Color.parseColor("#2EFFFFFF"),
        borderBottom = Color.parseColor("#12FFFFFF"),
        primaryText = Color.parseColor("#FAFAFA"),
        secondaryText = Color.parseColor("#9C9CA6"),
        defaultAccent = Color.parseColor("#FFFFFF"),
        trackColor = Color.parseColor("#29FFFFFF"),
        isLight = false,
        isGlass = false
    ),
    PORCELAIN(
        id = "porcelain",
        labelAr = "بورسلين",
        labelEn = "Porcelain",
        bgTop = Color.parseColor("#F8F7F4"),
        bgBottom = Color.parseColor("#F0EEE8"),
        borderTop = Color.parseColor("#FFFFFFFF"),
        borderBottom = Color.parseColor("#1A141413"),
        primaryText = Color.parseColor("#141413"),
        secondaryText = Color.parseColor("#716E66"),
        defaultAccent = Color.parseColor("#18181B"),
        trackColor = Color.parseColor("#24141413"),
        isLight = true,
        isGlass = false
    ),
    FROST(
        id = "frost",
        labelAr = "زجاج هادئ",
        labelEn = "Frost",
        bgTop = Color.parseColor("#202632"),
        bgBottom = Color.parseColor("#151A24"),
        borderTop = Color.parseColor("#52FFFFFF"),
        borderBottom = Color.parseColor("#1AFFFFFF"),
        primaryText = Color.parseColor("#F8FAFC"),
        secondaryText = Color.parseColor("#A3B1C6"),
        defaultAccent = Color.parseColor("#9BC0FF"),
        trackColor = Color.parseColor("#2EFFFFFF"),
        isLight = false,
        isGlass = true
    ),
    WARM_SAND(
        id = "warm_sand",
        labelAr = "رمال دافئة",
        labelEn = "Warm Sand",
        bgTop = Color.parseColor("#EFE9DF"),
        bgBottom = Color.parseColor("#E3DACD"),
        borderTop = Color.parseColor("#99FFFFFF"),
        borderBottom = Color.parseColor("#222A2118"),
        primaryText = Color.parseColor("#2A2118"),
        secondaryText = Color.parseColor("#776757"),
        defaultAccent = Color.parseColor("#A05B37"),
        trackColor = Color.parseColor("#262A2118"),
        isLight = true,
        isGlass = false
    );

    companion object {
        fun fromId(id: String?): WidgetTheme {
            return when (id) {
                "obsidian", "dark_frost" -> OBSIDIAN
                "porcelain", "light_frost" -> PORCELAIN
                "frost" -> FROST
                "warm_sand", "sunset_glow" -> WARM_SAND
                else -> OBSIDIAN
            }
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
    val theme: WidgetTheme = WidgetTheme.OBSIDIAN,
    val customAccentArgb: Int? = null,
    val glassOpacity: Float = 0.90f,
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
        const val DEFAULT_CELEBRATION_AR = "وصلنا إلى الموعد!"
        const val DEFAULT_CELEBRATION_EN = "The day is here!"

        // Curated editorial accent palette
        val ACCENT_PRESETS: List<Int> = listOf(
            Color.parseColor("#FFFFFF"), // Pure White
            Color.parseColor("#9BC0FF"), // Soft Sky
            Color.parseColor("#6EE7B7"), // Calm Sage
            Color.parseColor("#E0A96D"), // Muted Gold
            Color.parseColor("#D97A5B"), // Terracotta
            Color.parseColor("#C4B5FD"), // Soft Lavender
            Color.parseColor("#F87171"), // Editorial Coral
            Color.parseColor("#18181B")  // Deep Ink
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
            return if (now.get(Calendar.YEAR) <= 2027) {
                target.timeInMillis
            } else {
                target.apply { set(Calendar.YEAR, now.get(Calendar.YEAR) + 1) }.timeInMillis
            }
        }
    }
}
