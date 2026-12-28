package app.miad.countdown.data

import android.icu.util.IslamicCalendar
import java.util.Calendar
import java.util.Date

data class IslamicOccasionPreset(
    val id: String,
    val emoji: String,
    val titleAr: String,
    val titleEn: String,
    val targetEpochMillis: Long,
    val hijriLabelAr: String,
    val hijriLabelEn: String
)

object HijriCalendarHelper {

    private val MONTHS_AR = arrayOf(
        "محرّم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوّال", "ذو القعدة", "ذو الحجة"
    )

    private val MONTHS_EN = arrayOf(
        "Muharram", "Safar", "Rabi' I", "Rabi' II",
        "Jumada I", "Jumada II", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )

    private fun islamicCal(epochMillis: Long, offsetDays: Int): IslamicCalendar {
        val shifted = epochMillis + offsetDays.coerceIn(-2, 2) * 86_400_000L
        return IslamicCalendar(Date(shifted)).apply {
            calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        }
    }

    fun formatHijriAr(epochMillis: Long, offsetDays: Int = 0): String {
        val cal = islamicCal(epochMillis, offsetDays)
        val day = cal.get(IslamicCalendar.DAY_OF_MONTH)
        val monthIdx = cal.get(IslamicCalendar.MONTH).coerceIn(0, 11)
        val year = cal.get(IslamicCalendar.YEAR)
        return "$day ${MONTHS_AR[monthIdx]} $year هـ"
    }

    fun formatHijriEn(epochMillis: Long, offsetDays: Int = 0): String {
        val cal = islamicCal(epochMillis, offsetDays)
        val day = cal.get(IslamicCalendar.DAY_OF_MONTH)
        val monthIdx = cal.get(IslamicCalendar.MONTH).coerceIn(0, 11)
        val year = cal.get(IslamicCalendar.YEAR)
        return "$day ${MONTHS_EN[monthIdx]} $year AH"
    }

    /**
     * Checks whether TOMORROW is a recommended Sunnah fasting day (Monday, Thursday, or White Days 13/14/15).
     * Returns a gentle localized reason string, or null if tomorrow is not a fasting day.
     */
    fun tomorrowFastingReason(nowMillis: Long, offsetDays: Int, isArabic: Boolean): Pair<String, String>? {
        val tomorrowMillis = nowMillis + 86_400_000L
        val greg = Calendar.getInstance().apply { timeInMillis = tomorrowMillis }
        val dow = greg.get(Calendar.DAY_OF_WEEK)
        val hCal = islamicCal(tomorrowMillis, offsetDays)
        val hDay = hCal.get(IslamicCalendar.DAY_OF_MONTH)
        val hMonthIdx = hCal.get(IslamicCalendar.MONTH).coerceIn(0, 11)

        // Skip Ramadan (obligatory fasting) and Eid days (1 Shawwal, 10-13 Dhu al-Hijjah)
        if (hMonthIdx == 8) return null // Ramadan
        if (hMonthIdx == 9 && hDay == 1) return null // Eid al-Fitr
        if (hMonthIdx == 11 && hDay in 10..13) return null // Eid al-Adha & Tashreeq

        val isMon = dow == Calendar.MONDAY
        val isThu = dow == Calendar.THURSDAY
        val isWhiteDay = hDay in 13..15

        if (!isMon && !isThu && !isWhiteDay) return null

        val reasonsAr = mutableListOf<String>()
        val reasonsEn = mutableListOf<String>()
        if (isMon) {
            reasonsAr += "الاثنين"
            reasonsEn += "Monday"
        }
        if (isThu) {
            reasonsAr += "الخميس"
            reasonsEn += "Thursday"
        }
        if (isWhiteDay) {
            reasonsAr += "الأيام البيض ($hDay ${MONTHS_AR[hMonthIdx]})"
            reasonsEn += "White Days ($hDay ${MONTHS_EN[hMonthIdx]})"
        }

        val title = if (isArabic) "تذكير صيام الغد 🌙" else "Tomorrow's Sunnah Fast 🌙"
        val body = if (isArabic) {
            "غداً ${reasonsAr.joinToString(" و")} — تُرفع الأعمال وتُضاعف الأجور. تقبّل الله منك."
        } else {
            "Tomorrow is ${reasonsEn.joinToString(" & ")} — a blessed Sunnah fasting day."
        }
        return title to body
    }

    /**
     * Computes exact upcoming Gregorian target timestamps for major Islamic occasions
     * (Ramadan, Eid al-Fitr, Day of Arafah, Eid al-Adha) using Umm al-Qura calendar.
     */
    fun upcomingIslamicPresets(nowMillis: Long = System.currentTimeMillis(), offsetDays: Int = 0): List<IslamicOccasionPreset> {
        val currentHijriYear = islamicCal(nowMillis, offsetDays).get(IslamicCalendar.YEAR)

        fun findNextOccurrence(targetMonth0: Int, targetDay: Int): Long {
            for (yr in currentHijriYear..(currentHijriYear + 2)) {
                val hc = IslamicCalendar().apply {
                    calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                    set(IslamicCalendar.YEAR, yr)
                    set(IslamicCalendar.MONTH, targetMonth0)
                    set(IslamicCalendar.DAY_OF_MONTH, targetDay)
                    set(IslamicCalendar.HOUR_OF_DAY, 0)
                    set(IslamicCalendar.MINUTE, 0)
                    set(IslamicCalendar.SECOND, 0)
                    set(IslamicCalendar.MILLISECOND, 0)
                }
                val adjustedMillis = hc.timeInMillis - offsetDays.coerceIn(-2, 2) * 86_400_000L
                if (adjustedMillis > nowMillis + 3_600_000L) {
                    return adjustedMillis
                }
            }
            return nowMillis + 30L * 86_400_000L
        }

        return listOf(
            IslamicOccasionPreset(
                id = "ramadan",
                emoji = "🌙",
                titleAr = "شهر رمضان المبارك",
                titleEn = "Ramadan",
                targetEpochMillis = findNextOccurrence(8, 1),
                hijriLabelAr = "١ رمضان",
                hijriLabelEn = "1 Ramadan"
            ),
            IslamicOccasionPreset(
                id = "eid_fitr",
                emoji = "✨",
                titleAr = "عيد الفطر المبارك",
                titleEn = "Eid al-Fitr",
                targetEpochMillis = findNextOccurrence(9, 1),
                hijriLabelAr = "١ شوّال",
                hijriLabelEn = "1 Shawwal"
            ),
            IslamicOccasionPreset(
                id = "arafah",
                emoji = "🕋",
                titleAr = "يوم عرفة",
                titleEn = "Day of Arafah",
                targetEpochMillis = findNextOccurrence(11, 9),
                hijriLabelAr = "٩ ذو الحجة",
                hijriLabelEn = "9 Dhu al-Hijjah"
            ),
            IslamicOccasionPreset(
                id = "eid_adha",
                emoji = "🐑",
                titleAr = "عيد الأضحى المبارك",
                titleEn = "Eid al-Adha",
                targetEpochMillis = findNextOccurrence(11, 10),
                hijriLabelAr = "١٠ ذو الحجة",
                hijriLabelEn = "10 Dhu al-Hijjah"
            )
        )
    }
}
