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
    val isDay: Boolean
) {
    fun hourLabel(language: AppLanguage, numeralStyle: NumeralStyle): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.ENGLISH
        val raw = SimpleDateFormat("HH", locale).format(Date(epochMillis))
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
    fun dayName(index: Int, isArabic: Boolean): String {
        if (index == 0) return if (isArabic) "اليوم" else "Today"
        if (index == 1) return if (isArabic) "غداً" else "Tomorrow"
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        return SimpleDateFormat("EEE", locale).format(Date(dateEpochMillis))
    }
}

data class WeatherSnapshot(
    val temperatureC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val cityName: String,
    val updatedAtMillis: Long
) {
    fun displayTemp(unit: TempUnit, numeralStyle: NumeralStyle): String =
        formatTempValue(temperatureC, unit, numeralStyle)

    fun compactBadge(unit: TempUnit, numeralStyle: NumeralStyle): String =
        "${condition.glyph(isDay)} ${displayTemp(unit, numeralStyle)}"

    fun conditionLabel(isArabic: Boolean): String =
        if (isArabic) condition.labelAr else condition.labelEn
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
    val updatedAtMillis: Long
) {
    fun toSnapshot(): WeatherSnapshot = WeatherSnapshot(
        temperatureC = temperatureC,
        condition = condition,
        isDay = isDay,
        cityName = cityName,
        updatedAtMillis = updatedAtMillis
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
}
