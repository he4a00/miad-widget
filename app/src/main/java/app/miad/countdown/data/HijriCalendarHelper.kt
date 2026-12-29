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

    fun isRamadan(epochMillis: Long = System.currentTimeMillis(), offsetDays: Int = 0): Boolean {
        val cal = islamicCal(epochMillis, offsetDays)
        return cal.get(IslamicCalendar.MONTH) == 8
    }

    fun currentHijriYearMonthDay(epochMillis: Long = System.currentTimeMillis(), offsetDays: Int = 0): Triple<Int, Int, Int> {
        val cal = islamicCal(epochMillis, offsetDays)
        return Triple(
            cal.get(IslamicCalendar.YEAR),
            cal.get(IslamicCalendar.MONTH).coerceIn(0, 11),
            cal.get(IslamicCalendar.DAY_OF_MONTH)
        )
    }

    fun monthName(month0: Int, isArabic: Boolean): String {
        val idx = month0.coerceIn(0, 11)
        return if (isArabic) MONTHS_AR[idx] else MONTHS_EN[idx]
    }

    fun occasionFor(month0: Int, day: Int, isArabic: Boolean): String? = when {
        month0 == 0 && day == 1 -> if (isArabic) "رأس السنة الهجرية" else "Islamic New Year"
        month0 == 0 && day == 10 -> if (isArabic) "يوم عاشوراء" else "Day of Ashura"
        month0 == 6 && day == 27 -> if (isArabic) "ليلة الإسراء والمعراج" else "Isra & Mi'raj"
        month0 == 7 && day == 15 -> if (isArabic) "ليلة النصف من شعبان" else "Mid-Sha'ban"
        month0 == 8 && day == 1 -> if (isArabic) "أول أيام شهر رمضان 🌙" else "1st of Ramadan 🌙"
        month0 == 8 && day in listOf(21, 23, 25, 27, 29) -> if (isArabic) "ليلة وترية · العشر الأواخر ✨" else "Odd Night · Last 10 Nights ✨"
        month0 == 9 && day == 1 -> if (isArabic) "عيد الفطر المبارك ✨" else "Eid al-Fitr ✨"
        month0 == 11 && day == 9 -> if (isArabic) "يوم عرفة 🕋" else "Day of Arafah 🕋"
        month0 == 11 && day == 10 -> if (isArabic) "عيد الأضحى المبارك 🐑" else "Eid al-Adha 🐑"
        else -> null
    }

    data class HijriDayCell(
        val hijriYear: Int,
        val hijriMonth0: Int,
        val hijriDay: Int,
        val gregYear: Int,
        val gregMonth0: Int,
        val gregDay: Int,
        val epochMillis: Long,
        val dayOfWeek: Int, // Calendar.SUNDAY..SATURDAY
        val isToday: Boolean,
        val isWhiteDay: Boolean,
        val isSunnahMonThu: Boolean,
        val occasionAr: String?,
        val occasionEn: String?
    )

    data class HijriMonthGrid(
        val hijriYear: Int,
        val hijriMonth0: Int,
        val leadingEmptySlots: Int, // 0 = Saturday start (Arabic standard) .. 6 = Friday
        val days: List<HijriDayCell>
    )

    fun shiftHijriMonth(year: Int, month0: Int, deltaMonths: Int): Pair<Int, Int> {
        val total = year * 12 + month0 + deltaMonths
        val nextY = total / 12
        val nextM = ((total % 12) + 12) % 12
        return nextY to nextM
    }

    fun buildHijriMonthGrid(
        hijriYear: Int,
        hijriMonth0: Int,
        offsetDays: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): HijriMonthGrid {
        val todayTriple = currentHijriYearMonthDay(nowMillis, offsetDays)
        val firstCal = IslamicCalendar().apply {
            calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            set(IslamicCalendar.YEAR, hijriYear)
            set(IslamicCalendar.MONTH, hijriMonth0)
            set(IslamicCalendar.DAY_OF_MONTH, 1)
            set(IslamicCalendar.HOUR_OF_DAY, 12)
            set(IslamicCalendar.MINUTE, 0)
            set(IslamicCalendar.SECOND, 0)
            set(IslamicCalendar.MILLISECOND, 0)
        }
        val daysInMonth = firstCal.getActualMaximum(IslamicCalendar.DAY_OF_MONTH).coerceIn(29, 30)
        val shiftMs = offsetDays.coerceIn(-2, 2) * 86_400_000L

        val cells = ArrayList<HijriDayCell>(daysInMonth)
        var firstDow = Calendar.SATURDAY

        for (d in 1..daysInMonth) {
            val hc = (firstCal.clone() as IslamicCalendar).apply {
                set(IslamicCalendar.DAY_OF_MONTH, d)
            }
            val gregEpoch = hc.timeInMillis - shiftMs
            val greg = Calendar.getInstance().apply { timeInMillis = gregEpoch }
            val dow = greg.get(Calendar.DAY_OF_WEEK)
            if (d == 1) firstDow = dow
            val isEidOrRamadan = (hijriMonth0 == 8) || (hijriMonth0 == 9 && d == 1) || (hijriMonth0 == 11 && d in 10..13)
            cells.add(
                HijriDayCell(
                    hijriYear = hijriYear,
                    hijriMonth0 = hijriMonth0,
                    hijriDay = d,
                    gregYear = greg.get(Calendar.YEAR),
                    gregMonth0 = greg.get(Calendar.MONTH),
                    gregDay = greg.get(Calendar.DAY_OF_MONTH),
                    epochMillis = gregEpoch,
                    dayOfWeek = dow,
                    isToday = todayTriple.first == hijriYear && todayTriple.second == hijriMonth0 && todayTriple.third == d,
                    isWhiteDay = !isEidOrRamadan && d in 13..15,
                    isSunnahMonThu = !isEidOrRamadan && (dow == Calendar.MONDAY || dow == Calendar.THURSDAY),
                    occasionAr = occasionFor(hijriMonth0, d, true),
                    occasionEn = occasionFor(hijriMonth0, d, false)
                )
            )
        }

        // Saturday = 0, Sunday = 1, ..., Friday = 6
        val leadingEmpty = when (firstDow) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            else -> 6
        }
        return HijriMonthGrid(hijriYear, hijriMonth0, leadingEmpty, cells)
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
