package app.miad.countdown.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

data class CountdownSnapshot(
    val isReached: Boolean,
    val isCelebrationActive: Boolean,
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
    val progress: Float,
    val percentInt: Int,
    val totalDays: Int,
    val elapsedDays: Int,
    val currentDayNumber: Int
)

object CountdownCalculator {
    private const val MILLIS_PER_SECOND = 1000L
    private const val MILLIS_PER_MINUTE = 60L * MILLIS_PER_SECOND
    private const val MILLIS_PER_HOUR = 60L * MILLIS_PER_MINUTE
    private const val MILLIS_PER_DAY = 24L * MILLIS_PER_HOUR
    private const val CELEBRATION_WINDOW_MILLIS = 24L * MILLIS_PER_HOUR

    fun compute(
        config: MiadConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): CountdownSnapshot {
        val diff = config.targetEpochMillis - nowMillis
        val isReached = diff <= 0L
        val elapsed = abs(diff)
        val isCelebrationActive = isReached && elapsed <= CELEBRATION_WINDOW_MILLIS

        val days = elapsed / MILLIS_PER_DAY
        val remAfterDays = elapsed % MILLIS_PER_DAY
        val hours = remAfterDays / MILLIS_PER_HOUR
        val remAfterHours = remAfterDays % MILLIS_PER_HOUR
        val minutes = remAfterHours / MILLIS_PER_MINUTE
        val seconds = (remAfterHours % MILLIS_PER_MINUTE) / MILLIS_PER_SECOND

        val totalDuration = (config.targetEpochMillis - config.startEpochMillis).coerceAtLeast(MILLIS_PER_DAY)
        val totalDays = ceil(totalDuration.toDouble() / MILLIS_PER_DAY.toDouble()).toInt().coerceAtLeast(1)
        val elapsedMillis = (nowMillis - config.startEpochMillis).coerceAtLeast(0L)
        val elapsedDays = (elapsedMillis / MILLIS_PER_DAY).toInt().coerceIn(0, totalDays)
        val currentDayNumber = (elapsedDays + 1).coerceIn(1, totalDays)

        val progress = if (isReached) {
            1f
        } else {
            (elapsedMillis.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
        }
        val percentInt = (progress * 100f).toInt().coerceIn(0, 100)

        return CountdownSnapshot(
            isReached = isReached,
            isCelebrationActive = isCelebrationActive,
            days = days,
            hours = hours,
            minutes = minutes,
            seconds = seconds,
            progress = progress,
            percentInt = percentInt,
            totalDays = totalDays,
            elapsedDays = elapsedDays,
            currentDayNumber = currentDayNumber
        )
    }

    /**
     * Replaces tiny cryptic "0%" on day 1 with meaningful copy like "اليوم 1 من 37" / "Day 1 of 37".
     */
    fun smartProgressLabel(config: MiadConfig, snapshot: CountdownSnapshot): String {
        val style = config.numeralStyle
        if (snapshot.isReached) {
            return if (config.isArabic) "اكتملت الرحلة" else "Complete"
        }
        return if (snapshot.percentInt < 2) {
            val cur = applyNumeralStyle(snapshot.currentDayNumber.toString(), style)
            val tot = applyNumeralStyle(snapshot.totalDays.toString(), style)
            if (config.isArabic) "يوم $cur من $tot" else "Day $cur of $tot"
        } else {
            val pct = applyNumeralStyle("${snapshot.percentInt}%", style)
            if (config.isArabic) "$pct مكتمل" else "$pct done"
        }
    }

    fun formatDigits(
        value: Long,
        minWidth: Int = 2,
        numeralStyle: NumeralStyle = NumeralStyle.WESTERN
    ): String {
        val raw = if (minWidth > 1) value.toString().padStart(minWidth, '0') else value.toString()
        return applyNumeralStyle(raw, numeralStyle)
    }

    fun applyNumeralStyle(input: String, style: NumeralStyle): String {
        if (style == NumeralStyle.ARABIC_INDIC) {
            val sb = StringBuilder(input.length)
            for (ch in input) {
                if (ch in '0'..'9') {
                    sb.append(('٠'.code + (ch - '0')).toChar())
                } else {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }
        return toWesternDigits(input)
    }

    fun formatDate(
        epochMillis: Long,
        language: AppLanguage,
        numeralStyle: NumeralStyle
    ): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.ENGLISH
        val pattern = if (language == AppLanguage.ARABIC) "d MMMM yyyy" else "MMM d, yyyy"
        val formatted = SimpleDateFormat(pattern, locale).format(Date(epochMillis))
        return applyNumeralStyle(formatted, numeralStyle)
    }

    fun formatDateShort(
        epochMillis: Long,
        language: AppLanguage,
        numeralStyle: NumeralStyle
    ): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.ENGLISH
        val pattern = if (language == AppLanguage.ARABIC) "d MMMM" else "MMM d"
        val formatted = SimpleDateFormat(pattern, locale).format(Date(epochMillis))
        return applyNumeralStyle(formatted, numeralStyle)
    }

    fun formatDateTime(
        epochMillis: Long,
        language: AppLanguage,
        numeralStyle: NumeralStyle
    ): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.ENGLISH
        val pattern = if (language == AppLanguage.ARABIC) "d MMMM yyyy • HH:mm" else "MMM d, yyyy • HH:mm"
        val formatted = SimpleDateFormat(pattern, locale).format(Date(epochMillis))
        return applyNumeralStyle(formatted, numeralStyle)
    }

    private fun toWesternDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun dayUnitLabel(days: Long, isArabic: Boolean): String {
        if (!isArabic) return if (days == 1L) "DAY" else "DAYS"
        return when {
            days == 1L -> "يوم"
            days == 2L -> "يومين"
            days in 3L..10L -> "أيام"
            else -> "يوم"
        }
    }

    fun hourUnitLabel(hours: Long, isArabic: Boolean): String {
        if (!isArabic) return if (hours == 1L) "HR" else "HRS"
        return when {
            hours == 1L -> "ساعة"
            hours == 2L -> "ساعتين"
            hours in 3L..10L -> "ساعات"
            else -> "ساعة"
        }
    }

    fun minuteUnitLabel(minutes: Long, isArabic: Boolean): String {
        if (!isArabic) return if (minutes == 1L) "MIN" else "MINS"
        return when {
            minutes == 1L -> "دقيقة"
            minutes == 2L -> "دقيقتين"
            minutes in 3L..10L -> "دقائق"
            else -> "دقيقة"
        }
    }

    fun secondUnitLabel(isArabic: Boolean): String = if (isArabic) "ثانية" else "SEC"
}
