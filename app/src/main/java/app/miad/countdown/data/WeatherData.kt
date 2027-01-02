package app.miad.countdown.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

enum class TempUnit(val id: String, val symbol: String) {
    CELSIUS("c", "°C"),
    FAHRENHEIT("f", "°F");

    companion object {
        fun fromId(id: String?): TempUnit =
            if (id == "f") FAHRENHEIT else CELSIUS
    }
}

enum class WeatherCondition(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    CLEAR("clear", "صافي", "Clear"),
    PARTLY_CLOUDY("partly_cloudy", "غائم جزئياً", "Partly Cloudy"),
    CLOUDY("cloudy", "غائم", "Cloudy"),
    FOG("fog", "ضباب", "Foggy"),
    RAIN("rain", "مطر", "Rain"),
    SNOW("snow", "ثلج", "Snow"),
    STORM("storm", "عاصفة", "Storm");

    fun glyph(isDay: Boolean): String = when (this) {
        CLEAR -> if (isDay) "☀" else "🌙"
        PARTLY_CLOUDY -> if (isDay) "⛅" else "☁"
        CLOUDY -> "☁"
        FOG -> "🌫"
        RAIN -> "🌧"
        SNOW -> "❄"
        STORM -> "⛈"
    }

    fun iconResId(isDay: Boolean): Int = when (this) {
        CLEAR -> if (isDay) app.miad.countdown.R.drawable.ic_weather_sun else app.miad.countdown.R.drawable.ic_weather_moon
        PARTLY_CLOUDY -> if (isDay) app.miad.countdown.R.drawable.ic_weather_partly else app.miad.countdown.R.drawable.ic_weather_cloud
        CLOUDY -> app.miad.countdown.R.drawable.ic_weather_cloud
        FOG -> app.miad.countdown.R.drawable.ic_weather_fog
        RAIN -> app.miad.countdown.R.drawable.ic_weather_rain
        SNOW -> app.miad.countdown.R.drawable.ic_weather_snow
        STORM -> app.miad.countdown.R.drawable.ic_weather_storm
    }

    companion object {
        fun fromId(id: String?): WeatherCondition =
            entries.firstOrNull { it.id == id } ?: CLEAR

        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> STORM
            else -> CLEAR
        }
    }
}

enum class WeatherLayoutStyle(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    HOURLY_CURVE("hourly", "منحنى الساعات", "Hourly Curve"),
    SUN_MOON_ARC("arc", "قوس الشمس", "Sun & Moon"),
    METRIC_BENTO("bento", "المؤشرات", "Metric Bento");

    companion object {
        fun fromId(id: String?): WeatherLayoutStyle =
            entries.firstOrNull { it.id == id } ?: HOURLY_CURVE
    }
}

data class WeatherWidgetConfig(
    val syncWithCountdownTheme: Boolean = true,
    val customTheme: WidgetTheme = WidgetTheme.MOONLIT_NIGHT,
    val customFinish: SurfaceFinish = SurfaceFinish.FROSTED_GLASS,
    val customAccentArgb: Int? = null,
    val customOpacity: Float = 0.94f,
    val customCornerRadiusDp: Float = 30f,
    val layoutStyle: WeatherLayoutStyle = WeatherLayoutStyle.HOURLY_CURVE,
    val activeCityId: String = "gps_auto",
    val alertRain: Boolean = true,
    val alertExtremeTemp: Boolean = false,
    val alertMorningBrief: Boolean = false
) {
    fun effectiveConfig(countdownConfig: MiadConfig): MiadConfig {
        if (syncWithCountdownTheme) return countdownConfig
        return countdownConfig.copy(
            theme = customTheme,
            surfaceFinish = customFinish,
            customAccentArgb = customAccentArgb,
            glassOpacity = customOpacity,
            cornerRadiusDp = customCornerRadiusDp
        )
    }
}

data class SavedCity(
    val id: String,
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val isGps: Boolean = false
) {
    fun subtitle(): String = listOf(region, country).filter { it.isNotBlank() }.joinToString(" · ")
}

data class CitySearchResult(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    fun displaySubtitle(): String =
        listOf(region, country).filter { it.isNotBlank() }.joinToString(" · ")

    fun toSavedCity(): SavedCity = SavedCity(
        id = "city_${latitude.toString().take(7)}_${longitude.toString().take(7)}",
        name = name,
        region = region,
        country = country,
        latitude = latitude,
        longitude = longitude,
        isGps = false
    )
}

data class HourlyForecastPoint(
    val epochMillis: Long,
    val tempC: Double,
    val precipProb: Int,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val windKmh: Double = 0.0,
    val uvIndex: Double = 0.0
) {
    fun hourLabel(language: AppLanguage, numeralStyle: NumeralStyle, utcOffsetSeconds: Int? = null): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.ENGLISH
        val fmt = SimpleDateFormat("HH", locale).apply {
            if (utcOffsetSeconds != null) {
                timeZone = java.util.SimpleTimeZone(utcOffsetSeconds * 1000, "CITY")
            }
        }
        val raw = fmt.format(Date(epochMillis))
        return CountdownCalculator.applyNumeralStyle(raw, numeralStyle)
    }
}

data class DailyForecastPoint(
    val dateEpochMillis: Long,
    val minTempC: Double,
    val maxTempC: Double,
    val precipProb: Int,
    val condition: WeatherCondition,
    val sunriseEpochMillis: Long,
    val sunsetEpochMillis: Long
) {
    fun dayName(index: Int, isArabic: Boolean, utcOffsetSeconds: Int? = null): String {
        if (index == 0) return if (isArabic) "اليوم" else "Today"
        if (index == 1) return if (isArabic) "غداً" else "Tomorrow"
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val fmt = SimpleDateFormat("EEE", locale).apply {
            if (utcOffsetSeconds != null) {
                timeZone = java.util.SimpleTimeZone(utcOffsetSeconds * 1000, "CITY")
            }
        }
        return fmt.format(Date(dateEpochMillis))
    }
}

data class WeatherSnapshot(
    val temperatureC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val cityName: String,
    val updatedAtMillis: Long,
    val dustUgM3: Double? = null,
    val pm10: Double? = null,
    val pm25: Double? = null,
    val aod: Double? = null,
    val dustClearingLabel: String? = null,
    val yesterdayDeltaC: Int? = null,
    val dewPointC: Double? = null,
    val next2hRainMm: List<Double> = emptyList(),
    val windKmh: Double = 0.0,
    val weatherCode: Int = 0
) {
    val isDustAlert: Boolean
        get() = (dustUgM3 != null && dustUgM3 >= 40.0) ||
            (pm10 != null && pm10 >= 50.0) ||
            (aod != null && aod >= 0.6)

    val isRainingNow: Boolean
        get() = condition == WeatherCondition.RAIN ||
            condition == WeatherCondition.STORM ||
            weatherCode in RAIN_WMO_CODES ||
            (next2hRainMm.firstOrNull() ?: 0.0) >= 0.1

    val isThunderNow: Boolean
        get() = condition == WeatherCondition.STORM ||
            weatherCode in THUNDER_WMO_CODES

    val isStrongWindNow: Boolean
        get() = windKmh >= 30.0

    fun displayTemp(unit: TempUnit, numeralStyle: NumeralStyle): String =
        formatTempValue(temperatureC, unit, numeralStyle)

    fun compactBadge(unit: TempUnit, numeralStyle: NumeralStyle): String =
        "${condition.glyph(isDay)} ${displayTemp(unit, numeralStyle)}"

    fun conditionLabel(isArabic: Boolean): String =
        if (isArabic) condition.labelAr else condition.labelEn

    companion object {
        private val RAIN_WMO_CODES = setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)
        private val THUNDER_WMO_CODES = setOf(95, 96, 99)
    }
}

data class FullWeatherReport(
    val cityId: String,
    val cityName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val humidity: Int,
    val windKmh: Double,
    val windDirDeg: Int,
    val uvIndex: Double,
    val visibilityKm: Double,
    val pressureHpa: Double,
    val aqiUs: Int,
    val sunriseEpochMillis: Long,
    val sunsetEpochMillis: Long,
    val todayMinC: Double,
    val todayMaxC: Double,
    val hourly: List<HourlyForecastPoint>,
    val daily: List<DailyForecastPoint>,
    val updatedAtMillis: Long,
    val utcOffsetSeconds: Int? = null,
    val weatherCode: Int = 0,
    val dustUgM3: Double? = null,
    val pm10: Double? = null,
    val pm25: Double? = null,
    val aod: Double? = null,
    val dustClearingLabel: String? = null,
    val yesterdayDeltaC: Int? = null,
    val dewPointC: Double? = null,
    val next2hRainMm: List<Double> = emptyList()
) {
    val isDustAlert: Boolean
        get() = toSnapshot().isDustAlert

    val isRainingNow: Boolean
        get() = toSnapshot().isRainingNow

    val isThunderNow: Boolean
        get() = toSnapshot().isThunderNow

    val isStrongWindNow: Boolean
        get() = toSnapshot().isStrongWindNow

    fun toSnapshot(): WeatherSnapshot = WeatherSnapshot(
        temperatureC = temperatureC,
        condition = condition,
        isDay = isDay,
        cityName = cityName,
        updatedAtMillis = updatedAtMillis,
        dustUgM3 = dustUgM3,
        pm10 = pm10,
        pm25 = pm25,
        aod = aod,
        dustClearingLabel = dustClearingLabel,
        yesterdayDeltaC = yesterdayDeltaC,
        dewPointC = dewPointC,
        next2hRainMm = next2hRainMm,
        windKmh = windKmh,
        weatherCode = weatherCode
    )

    fun displayTemp(unit: TempUnit, numeralStyle: NumeralStyle): String =
        formatTempValue(temperatureC, unit, numeralStyle)

    fun displayFeelsLike(unit: TempUnit, numeralStyle: NumeralStyle): String =
        formatTempValue(feelsLikeC, unit, numeralStyle)

    fun displayHighLow(unit: TempUnit, numeralStyle: NumeralStyle, isArabic: Boolean): String {
        val hi = formatTempValue(todayMaxC, unit, numeralStyle)
        val lo = formatTempValue(todayMinC, unit, numeralStyle)
        return if (isArabic) "ع $hi  ·  ص $lo" else "H $hi  ·  L $lo"
    }

    fun conditionLabel(isArabic: Boolean): String =
        if (isArabic) condition.labelAr else condition.labelEn

    fun sunProgress(nowMillis: Long = System.currentTimeMillis()): Float {
        if (sunriseEpochMillis <= 0L || sunsetEpochMillis <= sunriseEpochMillis) {
            return if (isDay) 0.5f else 0.5f
        }
        return if (isDay) {
            ((nowMillis - sunriseEpochMillis).toFloat() /
                (sunsetEpochMillis - sunriseEpochMillis).toFloat()).coerceIn(0f, 1f)
        } else {
            val daySpan = sunsetEpochMillis - sunriseEpochMillis
            val nightSpan = (24L * 3600L * 1000L - daySpan).coerceAtLeast(3600L * 1000L)
            val sinceSunset = if (nowMillis >= sunsetEpochMillis) {
                nowMillis - sunsetEpochMillis
            } else {
                nightSpan - (sunriseEpochMillis - nowMillis).coerceAtLeast(0L)
            }
            (sinceSunset.toFloat() / nightSpan.toFloat()).coerceIn(0f, 1f)
        }
    }
}

fun formatTempValue(tempC: Double, unit: TempUnit, numeralStyle: NumeralStyle): String {
    val value = if (unit == TempUnit.FAHRENHEIT) {
        (tempC * 9.0 / 5.0 + 32.0).roundToInt()
    } else {
        tempC.roundToInt()
    }
    return "${CountdownCalculator.applyNumeralStyle(value.toString(), numeralStyle)}°"
}

object WeatherAdvisor {

    fun outfitAndMoodLine(report: FullWeatherReport, isArabic: Boolean): String {
        val t = report.feelsLikeC
        val maxRainNext6h = report.hourly.take(6).maxOfOrNull { it.precipProb } ?: 0
        return when {
            report.condition == WeatherCondition.STORM ->
                if (isArabic) "عاصفة قريبة — الأفضل البقاء في مكان آمن اليوم."
                else "Stormy skies — best to stay sheltered today."
            report.condition == WeatherCondition.RAIN || maxRainNext6h >= 55 ->
                if (isArabic) "احتمال أمطار قريباً — خذ معك شمسية أو جاكيت مقاوم للمطر."
                else "Rain likely soon — grab an umbrella or light rain jacket."
            t <= 10.0 ->
                if (isArabic) "الجو بارد — ارتدِ معطفاً دافئاً ووشاحاً عند الخروج."
                else "Chilly outside — layer up with a warm coat."
            t <= 17.0 ->
                if (isArabic) "نسيم لطيف مائل للبرودة — جاكيت خفيف سيكون مثالياً."
                else "Crisp air — a light jacket or sweater is ideal."
            t <= 26.0 ->
                if (isArabic) "طقس معتدل وجميل — مثالي للخروج والتمشية."
                else "Comfortable & pleasant — great weather to be outdoors."
            t <= 33.0 ->
                if (isArabic) "جو دافئ ومشمس — ملابس قطنية خفيفة وشرب الماء."
                else "Warm day — wear light breathable layers and stay hydrated."
            else ->
                if (isArabic) "حرارة مرتفعة — تجنب الشمس المباشرة وأكثر من السوائل."
                else "Very hot — seek shade and keep water close."
        }
    }

    /**
     * Quiet practical 1-line weather signal that ONLY appears when a real threshold triggers:
     * - Evening temp drop ≥ 5°C after sunset/Maghrib
     * - Strong wind ≥ 30 km/h
     * - Rain chance ≥ 40%
     * - Extreme heat ≥ 35°C
     * Returns null on calm/ordinary days so the Weather screen stays uncluttered.
     */
    fun practicalSignalLine(
        report: FullWeatherReport,
        isArabic: Boolean,
        tempUnit: TempUnit,
        numeralStyle: NumeralStyle
    ): String? {
        val next18h = report.hourly.take(18)
        val maxRain = next18h.maxOfOrNull { it.precipProb } ?: 0
        val maxTemp = next18h.maxOfOrNull { it.tempC } ?: report.temperatureC
        val minEveningTemp = next18h.filter { !it.isDay }.minOfOrNull { it.tempC }
        val dayPeakTemp = next18h.filter { it.isDay }.maxOfOrNull { it.tempC } ?: report.temperatureC

        return when {
            report.condition == WeatherCondition.STORM || maxRain >= 40 -> {
                val pct = CountdownCalculator.applyNumeralStyle("$maxRain%", numeralStyle)
                if (isArabic) "🌧 فرصة أمطار اليوم ($pct) — يُفضّل حمل مظلة عند الخروج"
                else "🌧 Rain chance today ($pct) — bring an umbrella"
            }
            report.windKmh >= 30.0 -> {
                val spd = CountdownCalculator.applyNumeralStyle(report.windKmh.toInt().toString(), numeralStyle)
                if (isArabic) "💨 رياح نشطة اليوم ($spd كم/س) — انتبه للغبار"
                else "💨 Strong winds today ($spd km/h) — expect gusty air"
            }
            maxTemp >= 35.0 -> {
                val hi = formatTempValue(maxTemp, tempUnit, numeralStyle)
                if (isArabic) "☀️ حرارة مرتفعة اليوم ($hi) — تجنّب الشمس المباشرة وقت الظهيرة"
                else "☀️ High heat today ($hi) — avoid direct midday sun"
            }
            minEveningTemp != null && (dayPeakTemp - minEveningTemp) >= 5.0 -> {
                val lo = formatTempValue(minEveningTemp, tempUnit, numeralStyle)
                if (isArabic) "🧥 برودة ملحوظة بعد المغرب ($lo) — خُد جاكيت خفيف معاك"
                else "🧥 Sharp drop after sunset ($lo) — pack a light jacket"
            }
            else -> null
        }
    }

    /**
     * Matches a prayer timestamp to the closest hourly forecast point (within 3 hours)
     * and returns a tiny inline weather badge like "٩° 🌙" or "٢١° ☀️".
     */
    fun weatherBadgeForEpoch(
        report: FullWeatherReport?,
        epochMillis: Long,
        tempUnit: TempUnit,
        numeralStyle: NumeralStyle
    ): String? {
        if (report == null || report.hourly.isEmpty()) return null
        val closest = report.hourly.minByOrNull { kotlin.math.abs(it.epochMillis - epochMillis) } ?: return null
        if (kotlin.math.abs(closest.epochMillis - epochMillis) > 3L * 3_600_000L) return null
        val tempStr = formatTempValue(closest.tempC, tempUnit, numeralStyle)
        val icon = when (closest.condition) {
            WeatherCondition.CLEAR -> if (closest.isDay) "☀️" else "🌙"
            WeatherCondition.PARTLY_CLOUDY -> if (closest.isDay) "⛅" else "☁️"
            WeatherCondition.CLOUDY -> "☁️"
            WeatherCondition.FOG -> "🌫"
            WeatherCondition.RAIN -> "🌧"
            WeatherCondition.STORM -> "⛈"
            WeatherCondition.SNOW -> "❄️"
        }
        return "$tempStr $icon"
    }

    fun aqiLabel(aqi: Int, isArabic: Boolean): String = when {
        aqi <= 0 -> if (isArabic) "جيد" else "Good"
        aqi <= 50 -> if (isArabic) "جيد" else "Good"
        aqi <= 100 -> if (isArabic) "متوسط" else "Moderate"
        aqi <= 150 -> if (isArabic) "حساس" else "Sensitive"
        else -> if (isArabic) "سيئ" else "Poor"
    }

    fun uvLabel(uv: Double, isArabic: Boolean): String = when {
        uv < 3.0 -> if (isArabic) "منخفض" else "Low"
        uv < 6.0 -> if (isArabic) "متوسط" else "Moderate"
        uv < 8.0 -> if (isArabic) "مرتفع" else "High"
        else -> if (isArabic) "شديد" else "Extreme"
    }

    fun windCompass(deg: Int, isArabic: Boolean): String {
        val dirsAr = listOf("ش", "ش.ش", "شرق", "ج.ش", "جنوب", "ج.غ", "غرب", "ش.غ")
        val dirsEn = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((deg % 360 + 360) % 360 + 22.5) / 45.0).toInt() % 8
        return if (isArabic) dirsAr[idx] else dirsEn[idx]
    }

    /**
     * Computes accurate astronomical lunar phase from synodic month (29.53058867 days).
     */
    fun moonPhaseLabel(nowMillis: Long, isArabic: Boolean): String {
        val knownNewMoonMillis = 947182440000L // Jan 6, 2000 18:14 UTC
        val synodicMillis = 29.53058867 * 24.0 * 3600.0 * 1000.0
        val cycles = (nowMillis - knownNewMoonMillis) / synodicMillis
        val phase = cycles - floor(cycles) // 0..1
        return when {
            phase < 0.06 || phase >= 0.94 -> if (isArabic) "🌑 محاق" else "🌑 New Moon"
            phase < 0.22 -> if (isArabic) "🌒 هلال متزايد" else "🌒 Waxing Crescent"
            phase < 0.28 -> if (isArabic) "🌓 تربيع أول" else "🌓 First Quarter"
            phase < 0.46 -> if (isArabic) "🌔 أحدب متزايد" else "🌔 Waxing Gibbous"
            phase < 0.54 -> if (isArabic) "🌕 بدر مكتمل" else "🌕 Full Moon"
            phase < 0.72 -> if (isArabic) "🌖 أحدب متناقص" else "🌖 Waning Gibbous"
            phase < 0.78 -> if (isArabic) "🌗 تربيع أخير" else "🌗 Last Quarter"
            else -> if (isArabic) "🌘 هلال متناقص" else "🌘 Waning Crescent"
        }
    }

    fun formatClockTime(epochMillis: Long, numeralStyle: NumeralStyle): String {
        if (epochMillis <= 0L) return "--:--"
        val raw = SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(epochMillis))
        return CountdownCalculator.applyNumeralStyle(raw, numeralStyle)
    }

    /**
     * Computes live countdown to the next poetic sky event: Sunrise, Golden Hour, or Sunset.
     */
    fun nextSkyEventCountdown(
        report: FullWeatherReport,
        isArabic: Boolean,
        numeralStyle: NumeralStyle,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<String, String> {
        val oneHourMs = 3600_000L
        val dayMs = 24L * oneHourMs
        val sunrise = report.sunriseEpochMillis
        val sunset = report.sunsetEpochMillis
        val goldenHour = if (sunset > oneHourMs) sunset - oneHourMs else 0L

        val (label, targetMs) = when {
            sunrise > nowMillis -> (if (isArabic) "الشروق بعد" else "Sunrise in") to sunrise
            goldenHour > nowMillis -> (if (isArabic) "الساعة الذهبية بعد" else "Golden Hour in") to goldenHour
            sunset > nowMillis -> (if (isArabic) "الغروب بعد" else "Sunset in") to sunset
            sunrise > 0L -> (if (isArabic) "الشروق بعد" else "Sunrise in") to (sunrise + dayMs)
            else -> return (if (isArabic) "السماء" else "Sky") to (if (isArabic) "هادئة" else "Calm")
        }

        val diffMin = ((targetMs - nowMillis) / 60_000L).coerceAtLeast(1L)
        val hrs = diffMin / 60L
        val mins = diffMin % 60L
        val hStr = CountdownCalculator.applyNumeralStyle(hrs.toString(), numeralStyle)
        val mStr = CountdownCalculator.applyNumeralStyle(mins.toString(), numeralStyle)
        val duration = when {
            hrs > 0L && mins > 0L -> if (isArabic) "$hStr س $mStr د" else "${hStr}h ${mStr}m"
            hrs > 0L -> if (isArabic) "$hStr ساعة" else "${hStr}h"
            else -> if (isArabic) "$mStr دقيقة" else "${mStr}m"
        }
        return label to duration
    }

    /**
     * Computes a Stargazing / Sky Clarity score (0..100) from sky condition & visibility.
     */
    fun stargazingLabel(report: FullWeatherReport, isArabic: Boolean, numeralStyle: NumeralStyle): String {
        val base = when (report.condition) {
            WeatherCondition.CLEAR -> 94
            WeatherCondition.PARTLY_CLOUDY -> 72
            WeatherCondition.CLOUDY -> 38
            WeatherCondition.FOG -> 24
            else -> 12
        }
        val visBonus = if (report.visibilityKm >= 10.0) 4 else -8
        val score = (base + visBonus).coerceIn(10, 98)
        val scoreStr = CountdownCalculator.applyNumeralStyle("$score%", numeralStyle)
        val word = when {
            score >= 80 -> if (isArabic) "ممتازة" else "Excellent"
            score >= 60 -> if (isArabic) "جيدة" else "Good"
            else -> if (isArabic) "غائمة" else "Cloudy"
        }
        return "$word ($scoreStr)"
    }

    /**
     * Weather-Countdown Synergy: checks if the target date (e.g. Feb 1) falls inside
     * the live 7-day forecast, or gives a calm seasonal winter/month outlook + countdown bridge!
     */
    fun targetDateOutlook(
        countdownConfig: MiadConfig,
        report: FullWeatherReport,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<String, String> {
        val isArabic = countdownConfig.isArabic
        val targetDateStr = CountdownCalculator.formatDateShort(
            countdownConfig.targetEpochMillis,
            countdownConfig.language,
            countdownConfig.numeralStyle
        )
        val title = if (isArabic) "توقعات يوم $targetDateStr" else "$targetDateStr Outlook"

        // Check if target date matches one of the 7-day live forecast entries
        val dayMs = 24L * 3600_000L
        val matched = report.daily.firstOrNull {
            kotlin.math.abs(it.dateEpochMillis - countdownConfig.targetEpochMillis) < dayMs
        }
        if (matched != null) {
            val hi = formatTempValue(matched.maxTempC, countdownConfig.tempUnit, countdownConfig.numeralStyle)
            val lo = formatTempValue(matched.minTempC, countdownConfig.tempUnit, countdownConfig.numeralStyle)
            val detail = if (isArabic) {
                "${matched.condition.labelAr} · ع $hi / ص $lo (توقعات مباشرة)"
            } else {
                "${matched.condition.labelEn} · H $hi / L $lo (Live forecast)"
            }
            return title to detail
        }

        val snapshot = CountdownCalculator.compute(countdownConfig, nowMillis)
        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, countdownConfig.numeralStyle)
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = countdownConfig.targetEpochMillis }
        val month = cal.get(java.util.Calendar.MONTH)
        val seasonal = when (month) {
            java.util.Calendar.DECEMBER, java.util.Calendar.JANUARY, java.util.Calendar.FEBRUARY ->
                if (isArabic) "أجواء شتوية لطيفة وهادئة متوقعة — باقي $daysStr يوم على التوقعات المباشرة."
                else "Crisp winter skies expected — $daysStr days away from arrival."
            java.util.Calendar.MARCH, java.util.Calendar.APRIL, java.util.Calendar.MAY ->
                if (isArabic) "أجواء ربيعية معتدلة متوقعة — باقي $daysStr يوم."
                else "Mild spring weather ahead — $daysStr days to go."
            java.util.Calendar.JUNE, java.util.Calendar.JULY, java.util.Calendar.AUGUST ->
                if (isArabic) "أجواء صيفية دافئة ومشمسة متوقعة — باقي $daysStr يوم."
                else "Warm sunny summer ahead — $daysStr days to go."
            else ->
                if (isArabic) "أجواء خريفية معتدلة متوقعة — باقي $daysStr يوم."
                else "Calm autumn skies expected — $daysStr days to go."
        }
        return title to seasonal
    }

    /**
     * Returns ONE crisp editorial yesterday-vs-today delta line ONLY when |deltaC| >= 2.
     */
    fun yesterdayDeltaLabel(
        deltaC: Int?,
        unit: TempUnit,
        numeralStyle: NumeralStyle,
        isArabic: Boolean
    ): String? {
        if (deltaC == null || kotlin.math.abs(deltaC) < 2) return null
        val mag = if (unit == TempUnit.FAHRENHEIT) {
            (kotlin.math.abs(deltaC) * 9.0 / 5.0).roundToInt()
        } else {
            kotlin.math.abs(deltaC)
        }
        val deg = "${CountdownCalculator.applyNumeralStyle(mag.toString(), numeralStyle)}°"
        return if (deltaC < 0) {
            if (isArabic) "أبرد $deg من أمس" else "$deg cooler than yesterday"
        } else {
            if (isArabic) "أدفأ $deg من أمس" else "$deg warmer than yesterday"
        }
    }

    fun isSevereDust(snapshot: WeatherSnapshot): Boolean =
        (snapshot.dustUgM3 != null && snapshot.dustUgM3 >= 100.0) ||
            (snapshot.pm10 != null && snapshot.pm10 >= 150.0) ||
            (snapshot.aod != null && snapshot.aod >= 1.0)

    fun dustSeverityLabel(snapshot: WeatherSnapshot, isArabic: Boolean): String =
        if (isSevereDust(snapshot)) {
            if (isArabic) "غبار كثيف" else "Heavy Dust"
        } else {
            if (isArabic) "غبار ملحوظ" else "Elevated Dust"
        }

    fun dustRespiratoryTip(snapshot: WeatherSnapshot, isArabic: Boolean): String =
        if (isSevereDust(snapshot)) {
            if (isArabic) "أغلق النوافذ وقلّل الخروج، وارتدِ كمامة لمرضى الحساسية والربو."
            else "Keep windows closed, limit outdoor exposure, and wear a mask if sensitive."
        } else {
            if (isArabic) "أجواء مغبّرة — يُفضّل ارتداء كمامة عند الخروج وحماية العينين."
            else "Dusty air — consider a mask outdoors, especially for asthma or allergies."
        }

    fun next2hRainSummary(
        next2hRainMm: List<Double>,
        isArabic: Boolean,
        numeralStyle: NumeralStyle
    ): String {
        val peak = next2hRainMm.maxOrNull() ?: 0.0
        val peakFormatted = CountdownCalculator.applyNumeralStyle(
            String.format(Locale.US, "%.1f", peak),
            numeralStyle
        )
        return when {
            peak >= 2.0 -> if (isArabic) "أمطار غزيرة · $peakFormatted مم" else "Heavy · $peakFormatted mm"
            peak >= 0.5 -> if (isArabic) "أمطار متوسطة · $peakFormatted مم" else "Moderate · $peakFormatted mm"
            else -> if (isArabic) "رذاذ خفيف · $peakFormatted مم" else "Light · $peakFormatted mm"
        }
    }
}
