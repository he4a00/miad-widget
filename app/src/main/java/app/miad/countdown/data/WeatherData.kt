package app.miad.countdown.data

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

    companion object {
        fun fromId(id: String?): WeatherCondition =
            entries.firstOrNull { it.id == id } ?: CLEAR

        /**
         * Maps Open-Meteo WMO weather codes to clean visual categories.
         */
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

data class WeatherSnapshot(
    val temperatureC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val cityName: String,
    val updatedAtMillis: Long
) {
    fun displayTemp(unit: TempUnit, numeralStyle: NumeralStyle): String {
        val value = if (unit == TempUnit.FAHRENHEIT) {
            (temperatureC * 9.0 / 5.0 + 32.0).roundToInt()
        } else {
            temperatureC.roundToInt()
        }
        return "${CountdownCalculator.applyNumeralStyle(value.toString(), numeralStyle)}°"
    }

    fun compactBadge(unit: TempUnit, numeralStyle: NumeralStyle): String {
        return "${condition.glyph(isDay)} ${displayTemp(unit, numeralStyle)}"
    }

    fun conditionLabel(isArabic: Boolean): String =
        if (isArabic) condition.labelAr else condition.labelEn
}

data class CitySearchResult(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    fun displaySubtitle(): String {
        return listOf(region, country).filter { it.isNotBlank() }.joinToString(" · ")
    }
}
