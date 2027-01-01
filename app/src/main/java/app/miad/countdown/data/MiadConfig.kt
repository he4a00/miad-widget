package app.miad.countdown.data

import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.core.content.ContextCompat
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
    val motifColor: Int,
    val isLight: Boolean,
    val categoryAr: String,
    val categoryEn: String
) {
    OBSIDIAN(
        id = "obsidian",
        labelAr = "أوبسيديان",
        labelEn = "Obsidian",
        bgTop = Color.parseColor("#16161B"),
        bgBottom = Color.parseColor("#0E0E11"),
        borderTop = Color.parseColor("#33FFFFFF"),
        borderBottom = Color.parseColor("#14FFFFFF"),
        primaryText = Color.parseColor("#FAFAFA"),
        secondaryText = Color.parseColor("#A5A5B2"),
        defaultAccent = Color.parseColor("#FFFFFF"),
        trackColor = Color.parseColor("#2EFFFFFF"),
        motifColor = Color.parseColor("#FFFFFF"),
        isLight = false,
        categoryAr = "كلاسيكي",
        categoryEn = "Classic"
    ),
    AMOLED(
        id = "amoled",
        labelAr = "أموليد",
        labelEn = "AMOLED",
        bgTop = Color.parseColor("#030304"),
        bgBottom = Color.parseColor("#000000"),
        borderTop = Color.parseColor("#29FFFFFF"),
        borderBottom = Color.parseColor("#12FFFFFF"),
        primaryText = Color.parseColor("#FFFFFF"),
        secondaryText = Color.parseColor("#9A9AA6"),
        defaultAccent = Color.parseColor("#E4E4E7"),
        trackColor = Color.parseColor("#29FFFFFF"),
        motifColor = Color.parseColor("#FFFFFF"),
        isLight = false,
        categoryAr = "كلاسيكي",
        categoryEn = "Classic"
    ),
    MOONLIT_NIGHT(
        id = "moonlit_night",
        labelAr = "ليل قمري",
        labelEn = "Moonlit",
        bgTop = Color.parseColor("#101A33"),
        bgBottom = Color.parseColor("#0A1022"),
        borderTop = Color.parseColor("#44A8C4FF"),
        borderBottom = Color.parseColor("#18A8C4FF"),
        primaryText = Color.parseColor("#F5F8FF"),
        secondaryText = Color.parseColor("#A7B8DC"),
        defaultAccent = Color.parseColor("#B9CEFF"),
        trackColor = Color.parseColor("#33A8C4FF"),
        motifColor = Color.parseColor("#DCE7FF"),
        isLight = false,
        categoryAr = "حي",
        categoryEn = "Living"
    ),
    NATURE(
        id = "nature",
        labelAr = "الطبيعة",
        labelEn = "Nature",
        bgTop = Color.parseColor("#11261E"),
        bgBottom = Color.parseColor("#0A1913"),
        borderTop = Color.parseColor("#448EDAB6"),
        borderBottom = Color.parseColor("#188EDAB6"),
        primaryText = Color.parseColor("#F0FBF6"),
        secondaryText = Color.parseColor("#9DC9B4"),
        defaultAccent = Color.parseColor("#6EE7B7"),
        trackColor = Color.parseColor("#338EDAB6"),
        motifColor = Color.parseColor("#6EE7B7"),
        isLight = false,
        categoryAr = "حي",
        categoryEn = "Living"
    ),
    TACTICAL(
        id = "tactical",
        labelAr = "عسكري",
        labelEn = "Tactical",
        bgTop = Color.parseColor("#1E2219"),
        bgBottom = Color.parseColor("#131610"),
        borderTop = Color.parseColor("#4AC6C48D"),
        borderBottom = Color.parseColor("#1FC6C48D"),
        primaryText = Color.parseColor("#F2F1E4"),
        secondaryText = Color.parseColor("#B2B18C"),
        defaultAccent = Color.parseColor("#D4C56A"),
        trackColor = Color.parseColor("#33C6C48D"),
        motifColor = Color.parseColor("#D4C56A"),
        isLight = false,
        categoryAr = "حي",
        categoryEn = "Living"
    ),
    JAPANESE_ZEN(
        id = "japanese_zen",
        labelAr = "ياباني",
        labelEn = "Zen",
        bgTop = Color.parseColor("#F4EFE6"),
        bgBottom = Color.parseColor("#EAE1D3"),
        borderTop = Color.parseColor("#B0FFFFFF"),
        borderBottom = Color.parseColor("#242B241E"),
        primaryText = Color.parseColor("#1F1B18"),
        secondaryText = Color.parseColor("#6F655B"),
        defaultAccent = Color.parseColor("#C84630"),
        trackColor = Color.parseColor("#241F1B18"),
        motifColor = Color.parseColor("#C84630"),
        isLight = true,
        categoryAr = "حي",
        categoryEn = "Living"
    ),
    DESERT_DUNES(
        id = "desert_dunes",
        labelAr = "الصحراء",
        labelEn = "Desert",
        bgTop = Color.parseColor("#2E1D15"),
        bgBottom = Color.parseColor("#1D120D"),
        borderTop = Color.parseColor("#4AF4B98A"),
        borderBottom = Color.parseColor("#1AF4B98A"),
        primaryText = Color.parseColor("#FFF4EB"),
        secondaryText = Color.parseColor("#D5B096"),
        defaultAccent = Color.parseColor("#E89E68"),
        trackColor = Color.parseColor("#33F4B98A"),
        motifColor = Color.parseColor("#E89E68"),
        isLight = false,
        categoryAr = "حي",
        categoryEn = "Living"
    ),
    DEEP_OCEAN(
        id = "deep_ocean",
        labelAr = "المحيط",
        labelEn = "Ocean",
        bgTop = Color.parseColor("#0A2430"),
        bgBottom = Color.parseColor("#061720"),
        borderTop = Color.parseColor("#4470D6EE"),
        borderBottom = Color.parseColor("#1870D6EE"),
        primaryText = Color.parseColor("#ECF9FF"),
        secondaryText = Color.parseColor("#90C2D6"),
        defaultAccent = Color.parseColor("#56CCF2"),
        trackColor = Color.parseColor("#3370D6EE"),
        motifColor = Color.parseColor("#56CCF2"),
        isLight = false,
        categoryAr = "حي",
        categoryEn = "Living"
    ),
    PORCELAIN(
        id = "porcelain",
        labelAr = "بورسلين",
        labelEn = "Porcelain",
        bgTop = Color.parseColor("#F8F7F4"),
        bgBottom = Color.parseColor("#EFECE5"),
        borderTop = Color.parseColor("#CCFFFFFF"),
        borderBottom = Color.parseColor("#20141413"),
        primaryText = Color.parseColor("#141413"),
        secondaryText = Color.parseColor("#6D6960"),
        defaultAccent = Color.parseColor("#18181B"),
        trackColor = Color.parseColor("#24141413"),
        motifColor = Color.parseColor("#18181B"),
        isLight = true,
        categoryAr = "فاتح",
        categoryEn = "Light"
    ),
    WARM_SAND(
        id = "warm_sand",
        labelAr = "رمال دافئة",
        labelEn = "Sand",
        bgTop = Color.parseColor("#EFE9DF"),
        bgBottom = Color.parseColor("#E3DACD"),
        borderTop = Color.parseColor("#AAFFFFFF"),
        borderBottom = Color.parseColor("#242A2118"),
        primaryText = Color.parseColor("#2A2118"),
        secondaryText = Color.parseColor("#776757"),
        defaultAccent = Color.parseColor("#A05B37"),
        trackColor = Color.parseColor("#262A2118"),
        motifColor = Color.parseColor("#A05B37"),
        isLight = true,
        categoryAr = "فاتح",
        categoryEn = "Light"
    ),
    MATCHA_CREAM(
        id = "matcha_cream",
        labelAr = "ماتشا",
        labelEn = "Matcha",
        bgTop = Color.parseColor("#EDF1E8"),
        bgBottom = Color.parseColor("#E1E8D9"),
        borderTop = Color.parseColor("#AAFFFFFF"),
        borderBottom = Color.parseColor("#24263620"),
        primaryText = Color.parseColor("#202C1B"),
        secondaryText = Color.parseColor("#5B6E52"),
        defaultAccent = Color.parseColor("#4E7A3E"),
        trackColor = Color.parseColor("#24263620"),
        motifColor = Color.parseColor("#4E7A3E"),
        isLight = true,
        categoryAr = "فاتح",
        categoryEn = "Light"
    ),
    RAMADAN_GOLD(
        id = "ramadan_gold",
        labelAr = "رمضان الذهبي",
        labelEn = "Ramadan Gold",
        bgTop = Color.parseColor("#0A1526"),
        bgBottom = Color.parseColor("#060D1A"),
        borderTop = Color.parseColor("#55F5C86B"),
        borderBottom = Color.parseColor("#1CF5C86B"),
        primaryText = Color.parseColor("#FDF6E3"),
        secondaryText = Color.parseColor("#D4C198"),
        defaultAccent = Color.parseColor("#F5C86B"),
        trackColor = Color.parseColor("#33F5C86B"),
        motifColor = Color.parseColor("#F5C86B"),
        isLight = false,
        categoryAr = "موسمي",
        categoryEn = "Seasonal"
    ),
    DYNAMIC_WALLPAPER(
        id = "dynamic",
        labelAr = "ألوان الخلفية",
        labelEn = "Material You",
        bgTop = Color.parseColor("#161922"),
        bgBottom = Color.parseColor("#0F1118"),
        borderTop = Color.parseColor("#38FFFFFF"),
        borderBottom = Color.parseColor("#16FFFFFF"),
        primaryText = Color.parseColor("#F5F7FF"),
        secondaryText = Color.parseColor("#AEB6CC"),
        defaultAccent = Color.parseColor("#9BC0FF"),
        trackColor = Color.parseColor("#2EFFFFFF"),
        motifColor = Color.parseColor("#9BC0FF"),
        isLight = false,
        categoryAr = "ذكي",
        categoryEn = "Smart"
    );

    fun resolvePalette(context: Context): ResolvedThemePalette {
        if (this == DYNAMIC_WALLPAPER) {
            val isSystemNight = (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                return try {
                    if (isSystemNight) {
                        val accent = ContextCompat.getColor(context, android.R.color.system_accent1_200)
                        val bgTop = ContextCompat.getColor(context, android.R.color.system_neutral1_900)
                        val bgBottom = ContextCompat.getColor(context, android.R.color.system_neutral1_1000)
                        val primary = ContextCompat.getColor(context, android.R.color.system_neutral1_50)
                        val secondary = ContextCompat.getColor(context, android.R.color.system_neutral2_300)
                        ResolvedThemePalette(
                            bgTop = bgTop,
                            bgBottom = bgBottom,
                            borderTop = Color.argb(64, Color.red(accent), Color.green(accent), Color.blue(accent)),
                            borderBottom = Color.argb(24, 255, 255, 255),
                            primaryText = primary,
                            secondaryText = secondary,
                            defaultAccent = accent,
                            trackColor = Color.argb(46, 255, 255, 255),
                            motifColor = accent,
                            isLight = false
                        )
                    } else {
                        val accent = ContextCompat.getColor(context, android.R.color.system_accent1_600)
                        val bgTop = ContextCompat.getColor(context, android.R.color.system_neutral1_10)
                        val bgBottom = ContextCompat.getColor(context, android.R.color.system_neutral1_100)
                        val primary = ContextCompat.getColor(context, android.R.color.system_neutral1_900)
                        val secondary = ContextCompat.getColor(context, android.R.color.system_neutral2_600)
                        ResolvedThemePalette(
                            bgTop = bgTop,
                            bgBottom = bgBottom,
                            borderTop = Color.argb(160, 255, 255, 255),
                            borderBottom = Color.argb(38, Color.red(accent), Color.green(accent), Color.blue(accent)),
                            primaryText = primary,
                            secondaryText = secondary,
                            defaultAccent = accent,
                            trackColor = Color.argb(36, Color.red(primary), Color.green(primary), Color.blue(primary)),
                            motifColor = accent,
                            isLight = true
                        )
                    }
                } catch (_: Exception) {
                    if (isSystemNight) defaultPalette() else PORCELAIN.defaultPalette()
                }
            }
            return if (isSystemNight) defaultPalette() else PORCELAIN.defaultPalette()
        }
        return defaultPalette()
    }

    private fun defaultPalette() = ResolvedThemePalette(
        bgTop = bgTop,
        bgBottom = bgBottom,
        borderTop = borderTop,
        borderBottom = borderBottom,
        primaryText = primaryText,
        secondaryText = secondaryText,
        defaultAccent = defaultAccent,
        trackColor = trackColor,
        motifColor = motifColor,
        isLight = isLight
    )

    companion object {
        fun fromId(id: String?): WidgetTheme {
            return when (id) {
                "obsidian", "dark_frost" -> OBSIDIAN
                "amoled" -> AMOLED
                "moonlit_night" -> MOONLIT_NIGHT
                "nature", "emerald_mist" -> NATURE
                "tactical" -> TACTICAL
                "japanese_zen" -> JAPANESE_ZEN
                "desert_dunes", "sunset_glow" -> DESERT_DUNES
                "deep_ocean" -> DEEP_OCEAN
                "porcelain", "light_frost" -> PORCELAIN
                "warm_sand" -> WARM_SAND
                "matcha_cream" -> MATCHA_CREAM
                "ramadan_gold" -> RAMADAN_GOLD
                "dynamic" -> DYNAMIC_WALLPAPER
                else -> MOONLIT_NIGHT
            }
        }
    }
}

data class ResolvedThemePalette(
    val bgTop: Int,
    val bgBottom: Int,
    val borderTop: Int,
    val borderBottom: Int,
    val primaryText: Int,
    val secondaryText: Int,
    val defaultAccent: Int,
    val trackColor: Int,
    val motifColor: Int,
    val isLight: Boolean
)

enum class WidgetLayoutStyle(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    BALANCED_HERO("hero", "رئيسي متوازن", "Hero"),
    INLINE_TRIO("trio", "ثلاثي", "Trio"),
    DAYS_DOT_GRID("dots", "شبكة الأيام", "Dot Grid");

    companion object {
        fun fromId(id: String?): WidgetLayoutStyle =
            entries.firstOrNull { it.id == id } ?: BALANCED_HERO
    }
}

enum class SurfaceFinish(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    MATTE("matte", "مطفي", "Matte"),
    FROSTED_GLASS("frost", "زجاجي", "Glass"),
    SOFT_GLOW("glow", "توهج", "Glow"),
    DOT_GRID("dots", "نقطي", "Grid");

    companion object {
        fun fromId(id: String?): SurfaceFinish =
            entries.firstOrNull { it.id == id } ?: FROSTED_GLASS
    }
}

enum class ProgressStyle(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    TICK_TIMELINE("ticks", "شرائط", "Ticks"),
    SOLID_HAIRLINE("line", "خط رفيع", "Hairline"),
    HIDDEN("hidden", "مخفي", "Hidden");

    companion object {
        fun fromId(id: String?): ProgressStyle =
            entries.firstOrNull { it.id == id } ?: TICK_TIMELINE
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
    val customQuote: String = "",
    val targetEpochMillis: Long = defaultFebFirst2027Millis(),
    val startEpochMillis: Long = System.currentTimeMillis(),
    val theme: WidgetTheme = WidgetTheme.MOONLIT_NIGHT,
    val layoutStyle: WidgetLayoutStyle = WidgetLayoutStyle.BALANCED_HERO,
    val surfaceFinish: SurfaceFinish = SurfaceFinish.FROSTED_GLASS,
    val progressStyle: ProgressStyle = ProgressStyle.TICK_TIMELINE,
    val customAccentArgb: Int? = null,
    val glassOpacity: Float = 0.94f,
    val artVisibility: Float = 0.85f,
    val cornerRadiusDp: Float = 30f,
    val heroBold: Boolean = true,
    val minimalMode: Boolean = false,
    val daylightAdaptive: Boolean = true,
    val perCategoryWorlds: Boolean = true,
    val showDailyQuote: Boolean = true,
    val showWeather: Boolean = false,
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val language: AppLanguage = AppLanguage.ARABIC,
    val numeralStyle: NumeralStyle = NumeralStyle.WESTERN,
    val alertWeekBefore: Boolean = false,
    val alertDayBefore: Boolean = false,
    val alertOnArrival: Boolean = true,
    val customMilestoneDays: Set<Int> = emptySet()
) {
    val isArabic: Boolean
        get() = language == AppLanguage.ARABIC

    val showProgressBar: Boolean
        get() = progressStyle != ProgressStyle.HIDDEN

    fun effectiveAccent(context: Context): Int {
        return customAccentArgb ?: theme.resolvePalette(context).defaultAccent
    }

    val effectiveAccentStatic: Int
        get() = customAccentArgb ?: theme.defaultAccent

    companion object {
        const val DEFAULT_TITLE_AR = "العد التنازلي لـ 1 فبراير"
        const val DEFAULT_TITLE_EN = "Countdown to Feb 1"
        const val DEFAULT_CELEBRATION_AR = "وصلنا إلى الموعد!"
        const val DEFAULT_CELEBRATION_EN = "The day is here!"

        val ACCENT_PRESETS: List<Int> = listOf(
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#B9CEFF"),
            Color.parseColor("#6EE7B7"),
            Color.parseColor("#D4C56A"),
            Color.parseColor("#E89E68"),
            Color.parseColor("#C84630"),
            Color.parseColor("#56CCF2"),
            Color.parseColor("#C4B5FD"),
            Color.parseColor("#4E7A3E"),
            Color.parseColor("#18181B")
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
