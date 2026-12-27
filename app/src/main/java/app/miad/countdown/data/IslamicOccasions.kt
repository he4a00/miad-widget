package app.miad.countdown.data

import android.icu.util.IslamicCalendar
import java.util.Calendar

data class IslamicOccasion(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val celebrationAr: String,
    val celebrationEn: String,
    val targetEpochMillis: Long,
    val daysRemaining: Long
)

data class RamadanStatus(
    val isRamadan: Boolean,
    val hijriDay: Int,
    val isFastingNow: Boolean,
    val labelAr: String,
    val labelEn: String,
    val targetEpochMillis: Long
)

object IslamicOccasions {

    private data class HijriSpec(
        val id: String,
        val monthZeroBased: Int, // 0=Muharram ... 8=Ramadan, 9=Shawwal, 11=Dhu al-Hijjah
        val day: Int,
        val titleAr: String,
        val titleEn: String,
        val celAr: String,
        val celEn: String
    )

    private val SPECS = listOf(
        HijriSpec("occ_ramadan", 8, 1, "رمضان المبارك", "Ramadan", "رمضان كريم ومبارك!", "Ramadan Mubarak!"),
        HijriSpec("occ_eid_fitr", 9, 1, "عيد الفطر المبارك", "Eid al-Fitr", "عيد فطر سعيد!", "Eid Mubarak!"),
        HijriSpec("occ_arafah", 11, 9, "يوم عرفة", "Day of Arafah", "يوم عرفة المبارك — تقبّل الله", "Blessed Day of Arafah"),
        HijriSpec("occ_eid_adha", 11, 10, "عيد الأضحى المبارك", "Eid al-Adha", "عيد أضحى مبارك!", "Eid al-Adha Mubarak!"),
        HijriSpec("occ_hijri_new_year", 0, 1, "رأس السنة الهجرية", "Islamic New Year", "عام هجري سعيد ومبارك!", "Happy Hijri New Year!")
    )

    fun upcomingOccasions(nowMillis: Long = System.currentTimeMillis()): List<IslamicOccasion> {
        return try {
            val currentCal = IslamicCalendar().apply {
                calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                timeInMillis = nowMillis
            }
            val currentHijriYear = currentCal.get(IslamicCalendar.YEAR)
            val dayMs = 24L * 60L * 60L * 1000L

            SPECS.map { spec ->
                var targetCal = IslamicCalendar().apply {
                    calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                    set(IslamicCalendar.YEAR, currentHijriYear)
                    set(IslamicCalendar.MONTH, spec.monthZeroBased)
                    set(IslamicCalendar.DAY_OF_MONTH, spec.day)
                    set(IslamicCalendar.HOUR_OF_DAY, 0)
                    set(IslamicCalendar.MINUTE, 0)
                    set(IslamicCalendar.SECOND, 0)
                    set(IslamicCalendar.MILLISECOND, 0)
                }
                if (targetCal.timeInMillis <= nowMillis) {
                    targetCal = IslamicCalendar().apply {
                        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                        set(IslamicCalendar.YEAR, currentHijriYear + 1)
                        set(IslamicCalendar.MONTH, spec.monthZeroBased)
                        set(IslamicCalendar.DAY_OF_MONTH, spec.day)
                        set(IslamicCalendar.HOUR_OF_DAY, 0)
                        set(IslamicCalendar.MINUTE, 0)
                        set(IslamicCalendar.SECOND, 0)
                        set(IslamicCalendar.MILLISECOND, 0)
                    }
                }
                val diffDays = ((targetCal.timeInMillis - nowMillis) / dayMs).coerceAtLeast(0L)
                IslamicOccasion(
                    id = spec.id,
                    titleAr = spec.titleAr,
                    titleEn = spec.titleEn,
                    celebrationAr = spec.celAr,
                    celebrationEn = spec.celEn,
                    targetEpochMillis = targetCal.timeInMillis,
                    daysRemaining = diffDays
                )
            }.sortedBy { it.targetEpochMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun nextOccasion(nowMillis: Long = System.currentTimeMillis()): IslamicOccasion? =
        upcomingOccasions(nowMillis).firstOrNull()

    /**
     * Automatic Ramadan Mode: when Hijri month is Ramadan (month == 8),
     * computes live Iftar (Maghrib) vs Suhoor/Imsak (Fajr) status.
     */
    fun ramadanStatus(
        schedule: PrayerSchedule,
        nowMillis: Long = System.currentTimeMillis()
    ): RamadanStatus? {
        return try {
            val ic = IslamicCalendar().apply {
                calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                timeInMillis = nowMillis
            }
            if (ic.get(IslamicCalendar.MONTH) != 8) return null
            val hijriDay = ic.get(IslamicCalendar.DAY_OF_MONTH)
            val fajr = schedule.entryFor(PrayerName.FAJR)?.epochMillis ?: return null
            val maghrib = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis ?: return null

            if (nowMillis in fajr until maghrib) {
                RamadanStatus(
                    isRamadan = true,
                    hijriDay = hijriDay,
                    isFastingNow = true,
                    labelAr = "باقي على الإفطار",
                    labelEn = "Until Iftar",
                    targetEpochMillis = maghrib
                )
            } else {
                val nextFajr = if (nowMillis < fajr) {
                    fajr
                } else {
                    val tomorrowCal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                    PrayerEngine.compute(
                        cityName = schedule.cityName,
                        latitude = schedule.latitude,
                        longitude = schedule.longitude,
                        nowMillis = tomorrowCal.timeInMillis,
                        utcOffsetSecondsOverride = schedule.utcOffsetSeconds
                    ).entryFor(PrayerName.FAJR)?.epochMillis ?: (fajr + 24L * 3600_000L)
                }
                RamadanStatus(
                    isRamadan = true,
                    hijriDay = hijriDay,
                    isFastingNow = false,
                    labelAr = "باقي على الإمساك (الفجر)",
                    labelEn = "Until Suhoor / Fajr",
                    targetEpochMillis = nextFajr
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
