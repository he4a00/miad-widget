package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import android.icu.util.IslamicCalendar
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

enum class PrayerLogStatus(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val isCompleted: Boolean,
    val preservesStreak: Boolean = isCompleted
) {
    UNLOGGED("none", "غير مسجّلة", "Unlogged", false, false),
    ON_TIME("on_time", "في وقتها", "On Time", true, true),
    CONGREGATION("congregation", "جماعة", "Congregation", true, true),
    LATE("late", "متأخرة", "Late", true, true),
    MISSED("missed", "فاتتني", "Missed", false, false),
    EXCUSED("excused", "معذور", "Excused", false, true);

    companion object {
        fun fromId(id: String?): PrayerLogStatus =
            entries.firstOrNull { it.id == id } ?: UNLOGGED
    }
}

enum class PrayerCalcMethod(
    val labelAr: String,
    val labelEn: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutesAfterMaghrib: Int = 0,
    val ramadanIshaMinutes: Int = 0
) {
    EGYPT("الهيئة المصرية", "Egyptian Authority", 19.5, 17.5),
    UMM_AL_QURA("أم القرى (مكة)", "Umm al-Qura", 18.5, 0.0, 90, 120),
    MWL("رابطة العالم الإسلامي", "Muslim World League", 18.0, 17.0),
    ISNA("أمريكا الشمالية", "ISNA", 15.0, 15.0),
    KARACHI("كراتشي (باكستان)", "Karachi", 18.0, 18.0),
    DIYANET("تركيا (ديانت)", "Diyanet (Turkey)", 18.0, 17.0),
    DUBAI("دبي (الإمارات)", "Dubai (UAE)", 18.2, 18.2),
    KUWAIT("الكويت", "Kuwait", 18.0, 17.5),
    QATAR("قطر", "Qatar", 18.0, 0.0, 90, 90),
    SINGAPORE("سنغافورة", "Singapore", 20.0, 18.0);

    companion object {
        fun fromName(name: String?): PrayerCalcMethod =
            entries.firstOrNull { it.name == name } ?: EGYPT
    }
}

enum class HighLatRule(val labelAr: String, val labelEn: String) {
    ANGLE_BASED("زاوية نسبية", "Angle-Based"),
    ONE_SEVENTH("سُبع الليل", "One-Seventh"),
    MIDDLE_OF_NIGHT("منتصف الليل", "Mid-Night");

    companion object {
        fun fromName(name: String?): HighLatRule =
            entries.firstOrNull { it.name == name } ?: ANGLE_BASED
    }
}

enum class PrayerName(
    val labelAr: String,
    val labelEn: String,
    val sunnahDhikrAr: String,
    val sunnahDhikrEn: String,
    val isObligatory: Boolean = true
) {
    FAJR(
        "الفجر", "Fajr",
        "اللَّهُمَّ بَارِكْ لِأُمَّتِي فِي بُكُورِهَا",
        "O Allah, bless my Ummah in its early mornings."
    ),
    SUNRISE(
        "الشروق", "Sunrise",
        "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ",
        "We have reached the morning and all sovereignty belongs to Allah.",
        isObligatory = false
    ),
    DHUHR(
        "الظهر", "Dhuhr",
        "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي",
        "My Lord, expand my chest and ease my task for me."
    ),
    ASR(
        "العصر", "Asr",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
        "Glory and praise be to Allah, Glory be to Allah the Supreme."
    ),
    MAGHRIB(
        "المغرب", "Maghrib",
        "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ وَالْحَمْدُ لِلَّهِ",
        "We have reached the evening and all sovereignty belongs to Allah."
    ),
    ISHA(
        "العشاء", "Isha",
        "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا",
        "In Your name, O Allah, I die and I live."
    )
}

enum class AdhanSound(val labelAr: String, val labelEn: String) {
    MAKKAH("أذان مكة", "Makkah Adhan"),
    MADINAH("أذان المدينة", "Madinah Adhan"),
    CHIME("نغمة هادئة", "Calm Chime"),
    SILENT("صامت", "Silent");

    companion object {
        fun fromName(name: String?): AdhanSound =
            entries.firstOrNull { it.name == name } ?: MAKKAH
    }
}

data class PrayerConfig(
    val method: PrayerCalcMethod = PrayerCalcMethod.EGYPT,
    val hanafiAsr: Boolean = false,
    val remindersEnabled: Boolean = false,
    val remindFajr: Boolean = true,
    val remindDhuhr: Boolean = true,
    val remindAsr: Boolean = true,
    val remindMaghrib: Boolean = true,
    val remindIsha: Boolean = true,
    val morningBriefEnabled: Boolean = true,
    val eveningBriefEnabled: Boolean = true,
    val adhanSound: AdhanSound = AdhanSound.MAKKAH,
    val prePrayerMinutes: Int = 10,
    val hijriOffsetDays: Int = 0,
    val fastingRemindersEnabled: Boolean = false,
    val livePrayerNotificationEnabled: Boolean = false,
    val highLatRule: HighLatRule = HighLatRule.ANGLE_BASED,
    val use24HourFormat: Boolean = false,
    val offsetFajr: Int = 0,
    val offsetSunrise: Int = 0,
    val offsetDhuhr: Int = 0,
    val offsetAsr: Int = 0,
    val offsetMaghrib: Int = 0,
    val offsetIsha: Int = 0
) {
    fun offsetMinutesFor(prayer: PrayerName): Int = when (prayer) {
        PrayerName.FAJR -> offsetFajr
        PrayerName.SUNRISE -> offsetSunrise
        PrayerName.DHUHR -> offsetDhuhr
        PrayerName.ASR -> offsetAsr
        PrayerName.MAGHRIB -> offsetMaghrib
        PrayerName.ISHA -> offsetIsha
    }

    fun withOffset(prayer: PrayerName, deltaMinutes: Int): PrayerConfig {
        val next = (offsetMinutesFor(prayer) + deltaMinutes).coerceIn(-30, 30)
        return when (prayer) {
            PrayerName.FAJR -> copy(offsetFajr = next)
            PrayerName.SUNRISE -> copy(offsetSunrise = next)
            PrayerName.DHUHR -> copy(offsetDhuhr = next)
            PrayerName.ASR -> copy(offsetAsr = next)
            PrayerName.MAGHRIB -> copy(offsetMaghrib = next)
            PrayerName.ISHA -> copy(offsetIsha = next)
        }
    }

    fun isPrayerReminderEnabled(prayer: PrayerName): Boolean {
        if (!remindersEnabled || !prayer.isObligatory) return false
        return when (prayer) {
            PrayerName.FAJR -> remindFajr
            PrayerName.DHUHR -> remindDhuhr
            PrayerName.ASR -> remindAsr
            PrayerName.MAGHRIB -> remindMaghrib
            PrayerName.ISHA -> remindIsha
            PrayerName.SUNRISE -> false
        }
    }
}

data class PrayerEntry(
    val name: PrayerName,
    val epochMillis: Long
)

data class PrayerSchedule(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val entries: List<PrayerEntry>,
    val nextPrayer: PrayerEntry,
    val previousPrayerMillis: Long,
    val isNextPrayerTomorrow: Boolean,
    val utcOffsetSeconds: Int,
    val qiblaDegrees: Double,
    val hijriDateAr: String,
    val hijriDateEn: String
) {
    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (nextPrayer.epochMillis - nowMillis).coerceAtLeast(0L)

    fun progressBetweenPrayers(nowMillis: Long = System.currentTimeMillis()): Float {
        val span = (nextPrayer.epochMillis - previousPrayerMillis).coerceAtLeast(1L)
        return ((nowMillis - previousPrayerMillis).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun entryFor(name: PrayerName): PrayerEntry? = entries.firstOrNull { it.name == name }
}

data class ActiveIqamaWindow(
    val prayerId: String,
    val prayerNameAr: String,
    val adhanTimeMillis: Long,
    val iqamaTimeMillis: Long,
    val remainingMillis: Long,
    val offsetMinutes: Int
) {
    val prayerName: PrayerName?
        get() = PrayerName.entries.firstOrNull { it.name.equals(prayerId, ignoreCase = true) }

    val prayerNameEn: String
        get() = prayerName?.labelEn ?: prayerNameAr
}

class PrayerRepository private constructor(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readConfig(): PrayerConfig = PrayerConfig(
        method = PrayerCalcMethod.fromName(prefs.getString(KEY_METHOD, null)),
        hanafiAsr = prefs.getBoolean(KEY_HANAFI_ASR, false),
        remindersEnabled = prefs.getBoolean(KEY_REMINDERS_ENABLED, false),
        remindFajr = prefs.getBoolean(KEY_REMIND_FAJR, true),
        remindDhuhr = prefs.getBoolean(KEY_REMIND_DHUHR, true),
        remindAsr = prefs.getBoolean(KEY_REMIND_ASR, true),
        remindMaghrib = prefs.getBoolean(KEY_REMIND_MAGHRIB, true),
        remindIsha = prefs.getBoolean(KEY_REMIND_ISHA, true),
        morningBriefEnabled = prefs.getBoolean(KEY_MORNING_BRIEF, true),
        eveningBriefEnabled = prefs.getBoolean(KEY_EVENING_BRIEF, true),
        adhanSound = AdhanSound.fromName(prefs.getString(KEY_ADHAN_SOUND, null)),
        prePrayerMinutes = prefs.getInt(KEY_PRE_PRAYER_MIN, 10).coerceIn(0, 30),
        hijriOffsetDays = prefs.getInt(KEY_HIJRI_OFFSET, 0).coerceIn(-2, 2),
        fastingRemindersEnabled = prefs.getBoolean(KEY_FASTING_REMINDERS, false),
        livePrayerNotificationEnabled = prefs.getBoolean(KEY_LIVE_PRAYER_NOTIF, false),
        highLatRule = HighLatRule.fromName(prefs.getString(KEY_HIGH_LAT_RULE, null)),
        use24HourFormat = prefs.getBoolean(KEY_USE_24H, false),
        offsetFajr = prefs.getInt(KEY_OFFSET_FAJR, 0).coerceIn(-30, 30),
        offsetSunrise = prefs.getInt(KEY_OFFSET_SUNRISE, 0).coerceIn(-30, 30),
        offsetDhuhr = prefs.getInt(KEY_OFFSET_DHUHR, 0).coerceIn(-30, 30),
        offsetAsr = prefs.getInt(KEY_OFFSET_ASR, 0).coerceIn(-30, 30),
        offsetMaghrib = prefs.getInt(KEY_OFFSET_MAGHRIB, 0).coerceIn(-30, 30),
        offsetIsha = prefs.getInt(KEY_OFFSET_ISHA, 0).coerceIn(-30, 30)
    )

    fun saveConfig(config: PrayerConfig) {
        prefs.edit()
            .putString(KEY_METHOD, config.method.name)
            .putBoolean(KEY_HANAFI_ASR, config.hanafiAsr)
            .putBoolean(KEY_REMINDERS_ENABLED, config.remindersEnabled)
            .putBoolean(KEY_REMIND_FAJR, config.remindFajr)
            .putBoolean(KEY_REMIND_DHUHR, config.remindDhuhr)
            .putBoolean(KEY_REMIND_ASR, config.remindAsr)
            .putBoolean(KEY_REMIND_MAGHRIB, config.remindMaghrib)
            .putBoolean(KEY_REMIND_ISHA, config.remindIsha)
            .putBoolean(KEY_MORNING_BRIEF, config.morningBriefEnabled)
            .putBoolean(KEY_EVENING_BRIEF, config.eveningBriefEnabled)
            .putString(KEY_ADHAN_SOUND, config.adhanSound.name)
            .putInt(KEY_PRE_PRAYER_MIN, config.prePrayerMinutes.coerceIn(0, 30))
            .putInt(KEY_HIJRI_OFFSET, config.hijriOffsetDays.coerceIn(-2, 2))
            .putBoolean(KEY_FASTING_REMINDERS, config.fastingRemindersEnabled)
            .putBoolean(KEY_LIVE_PRAYER_NOTIF, config.livePrayerNotificationEnabled)
            .putString(KEY_HIGH_LAT_RULE, config.highLatRule.name)
            .putBoolean(KEY_USE_24H, config.use24HourFormat)
            .putInt(KEY_OFFSET_FAJR, config.offsetFajr.coerceIn(-30, 30))
            .putInt(KEY_OFFSET_SUNRISE, config.offsetSunrise.coerceIn(-30, 30))
            .putInt(KEY_OFFSET_DHUHR, config.offsetDhuhr.coerceIn(-30, 30))
            .putInt(KEY_OFFSET_ASR, config.offsetAsr.coerceIn(-30, 30))
            .putInt(KEY_OFFSET_MAGHRIB, config.offsetMaghrib.coerceIn(-30, 30))
            .putInt(KEY_OFFSET_ISHA, config.offsetIsha.coerceIn(-30, 30))
            .apply()
    }

    fun readQadaCounts(): Map<PrayerName, Int> =
        PrayerName.entries.filter { it.isObligatory }.associateWith { p ->
            prefs.getInt("${KEY_QADA_PREFIX}${p.name}", 0).coerceAtLeast(0)
        }

    fun adjustQadaCount(prayer: PrayerName, delta: Int): Int {
        if (!prayer.isObligatory) return 0
        val key = "${KEY_QADA_PREFIX}${prayer.name}"
        val next = (prefs.getInt(key, 0) + delta).coerceIn(0, 99999)
        prefs.edit().putInt(key, next).apply()
        return next
    }

    private fun dateKeyForOffset(dayOffset: Int = 0): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
    }

    private fun todayDateKey(): String = dateKeyForOffset(0)

    fun readPrayerStatuses(dayOffset: Int = 0): Map<PrayerName, PrayerLogStatus> {
        val dateKey = dateKeyForOffset(dayOffset)
        val mask = prefs.getInt("${KEY_PRAYER_CHECK_PREFIX}$dateKey", 0)
        return PrayerName.entries.filter { it.isObligatory }.associateWith { p ->
            val raw = prefs.getString("${KEY_PRAYER_STATUS_PREFIX}${dateKey}_${p.name}", null)
            if (raw != null) {
                PrayerLogStatus.fromId(raw)
            } else if ((mask and (1 shl p.ordinal)) != 0) {
                PrayerLogStatus.ON_TIME
            } else {
                PrayerLogStatus.UNLOGGED
            }
        }
    }

    fun setPrayerStatus(prayer: PrayerName, status: PrayerLogStatus, dayOffset: Int = 0) {
        if (!prayer.isObligatory) return
        val dateKey = dateKeyForOffset(dayOffset)
        val prev = readPrayerStatuses(dayOffset)[prayer] ?: PrayerLogStatus.UNLOGGED
        if (prev == status) return

        val statusKey = "${KEY_PRAYER_STATUS_PREFIX}${dateKey}_${prayer.name}"
        val maskKey = "${KEY_PRAYER_CHECK_PREFIX}$dateKey"
        val mask = prefs.getInt(maskKey, 0)
        val bit = 1 shl prayer.ordinal
        val nextMask = if (status.isCompleted) (mask or bit) else (mask and bit.inv())

        prefs.edit()
            .putString(statusKey, status.id)
            .putInt(maskKey, nextMask)
            .apply()

        // Auto-sync Missed <-> Qada Tracker
        if (prev != PrayerLogStatus.MISSED && status == PrayerLogStatus.MISSED) {
            adjustQadaCount(prayer, +1)
        } else if (prev == PrayerLogStatus.MISSED && status != PrayerLogStatus.MISSED) {
            adjustQadaCount(prayer, -1)
        }

        val updatedStatuses = readPrayerStatuses(dayOffset)
        val streakPreservedDay = updatedStatuses.values.all { it.preservesStreak }
        val statsRepo = StreakStatsRepository.getInstance(appContext)
        var recordedTodayActivity = false

        // Feed completed prayer count delta (EXCUSED never inflates "prayed" counts)
        if (prev.isCompleted != status.isCompleted) {
            if (dayOffset == 0) {
                statsRepo.recordPrayerCheckInDelta(
                    delta = if (status.isCompleted) 1 else -1,
                    fullFiveToday = streakPreservedDay
                )
                if (streakPreservedDay) recordedTodayActivity = true
            }
            if (status.isCompleted) {
                StructuredAdhkarRepository.getInstance(appContext).recordTasbihActivity()
            }
        }

        // Shield prayer streak when the day is fully covered by completed + excused prayers
        if (streakPreservedDay && !recordedTodayActivity) {
            statsRepo.recordActivity(HabitTrack.PRAYER, dateKey)
        }
    }

    fun readCheckedPrayersToday(): Set<PrayerName> =
        readPrayerStatuses(0).filterValues { it.isCompleted }.keys

    fun readExcusedPrayers(dayOffset: Int = 0): Set<PrayerName> =
        readPrayerStatuses(dayOffset).filterValues { it == PrayerLogStatus.EXCUSED }.keys

    fun readStreakPreservingPrayers(dayOffset: Int = 0): Set<PrayerName> =
        readPrayerStatuses(dayOffset).filterValues { it.preservesStreak }.keys

    fun isDayExcused(dayOffset: Int = 0): Boolean =
        readPrayerStatuses(dayOffset).values.any { it == PrayerLogStatus.EXCUSED }

    fun isDayStreakPreserved(dayOffset: Int = 0): Boolean =
        readPrayerStatuses(dayOffset).values.all { it.preservesStreak }

    fun markDayExcused(dayOffset: Int = 0, onlyRemaining: Boolean = true) {
        val current = readPrayerStatuses(dayOffset)
        PrayerName.entries.filter { it.isObligatory }.forEach { prayer ->
            val st = current[prayer] ?: PrayerLogStatus.UNLOGGED
            if (!onlyRemaining || !st.isCompleted) {
                setPrayerStatus(prayer, PrayerLogStatus.EXCUSED, dayOffset)
            }
        }
    }

    fun togglePrayerCheckedToday(prayer: PrayerName): Boolean {
        if (!prayer.isObligatory) return false
        val prev = readPrayerStatuses(0)[prayer] ?: PrayerLogStatus.UNLOGGED
        val next = if (prev.isCompleted) PrayerLogStatus.UNLOGGED else PrayerLogStatus.ON_TIME
        setPrayerStatus(prayer, next, 0)
        return next.isCompleted
    }

    companion object {
        internal const val PREFS_NAME = "miad_prayer_prefs"
        private const val KEY_METHOD = "calc_method"
        private const val KEY_HANAFI_ASR = "hanafi_asr"
        private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
        private const val KEY_REMIND_FAJR = "remind_fajr"
        private const val KEY_REMIND_DHUHR = "remind_dhuhr"
        private const val KEY_REMIND_ASR = "remind_asr"
        private const val KEY_REMIND_MAGHRIB = "remind_maghrib"
        private const val KEY_REMIND_ISHA = "remind_isha"
        private const val KEY_MORNING_BRIEF = "morning_brief_enabled"
        private const val KEY_EVENING_BRIEF = "evening_brief_enabled"
        private const val KEY_ADHAN_SOUND = "adhan_sound"
        private const val KEY_PRE_PRAYER_MIN = "pre_prayer_minutes"
        private const val KEY_HIJRI_OFFSET = "hijri_offset_days"
        private const val KEY_FASTING_REMINDERS = "fasting_reminders_enabled"
        private const val KEY_LIVE_PRAYER_NOTIF = "live_prayer_notif_enabled"
        private const val KEY_HIGH_LAT_RULE = "high_lat_rule"
        private const val KEY_USE_24H = "use_24h_format"
        private const val KEY_OFFSET_FAJR = "offset_fajr"
        private const val KEY_OFFSET_SUNRISE = "offset_sunrise"
        private const val KEY_OFFSET_DHUHR = "offset_dhuhr"
        private const val KEY_OFFSET_ASR = "offset_asr"
        private const val KEY_OFFSET_MAGHRIB = "offset_maghrib"
        private const val KEY_OFFSET_ISHA = "offset_isha"
        private const val KEY_QADA_PREFIX = "qada_count_"
        private const val KEY_PRAYER_CHECK_PREFIX = "prayed_mask_"
        private const val KEY_PRAYER_STATUS_PREFIX = "prayer_status_"

        @Volatile
        private var instance: PrayerRepository? = null

        fun getInstance(context: Context): PrayerRepository {
            return instance ?: synchronized(this) {
                instance ?: PrayerRepository(context).also { instance = it }
            }
        }
    }
}

object PrayerEngine {

    private const val KAABA_LAT = 21.422487
    private const val KAABA_LON = 39.826206
    private const val KEY_IQAMA_ENABLED = "iqama_countdown_enabled"
    private const val KEY_IQAMA_OFFSET_PREFIX = "iqama_offset_"
    private const val IQAMA_MIN_MINUTES = 5
    private const val IQAMA_MAX_MINUTES = 45

    private val HIJRI_MONTHS_AR = arrayOf(
        "محرّم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوّال", "ذو القعدة", "ذو الحجة"
    )

    private val HIJRI_MONTHS_EN = arrayOf(
        "Muharram", "Safar", "Rabi' I", "Rabi' II",
        "Jumada I", "Jumada II", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )

    private fun iqamaPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PrayerRepository.PREFS_NAME, Context.MODE_PRIVATE)

    private fun normalizePrayerId(prayerId: String): String =
        prayerId.trim().lowercase(java.util.Locale.US)

    fun defaultIqamaOffsetMinutes(prayerId: String): Int = when (normalizePrayerId(prayerId)) {
        "fajr" -> 20
        "dhuhr" -> 15
        "asr" -> 15
        "maghrib" -> 10
        "isha" -> 15
        else -> 15
    }

    fun isIqamaCountdownEnabled(context: Context): Boolean =
        iqamaPrefs(context).getBoolean(KEY_IQAMA_ENABLED, true)

    fun setIqamaCountdownEnabled(context: Context, enabled: Boolean) {
        iqamaPrefs(context).edit().putBoolean(KEY_IQAMA_ENABLED, enabled).apply()
    }

    fun readIqamaOffsetMinutes(context: Context, prayerId: String): Int {
        val norm = normalizePrayerId(prayerId)
        val fallback = defaultIqamaOffsetMinutes(norm)
        return iqamaPrefs(context)
            .getInt("${KEY_IQAMA_OFFSET_PREFIX}$norm", fallback)
            .coerceIn(IQAMA_MIN_MINUTES, IQAMA_MAX_MINUTES)
    }

    fun saveIqamaOffsetMinutes(context: Context, prayerId: String, minutes: Int) {
        val norm = normalizePrayerId(prayerId)
        val clamped = minutes.coerceIn(IQAMA_MIN_MINUTES, IQAMA_MAX_MINUTES)
        iqamaPrefs(context).edit().putInt("${KEY_IQAMA_OFFSET_PREFIX}$norm", clamped).apply()
    }

    fun resolveActiveIqama(
        context: Context,
        schedule: PrayerSchedule,
        nowMillis: Long = System.currentTimeMillis()
    ): ActiveIqamaWindow? {
        if (!isIqamaCountdownEnabled(context)) return null
        for (entry in schedule.entries) {
            if (!entry.name.isObligatory) continue
            val prayerId = entry.name.name.lowercase(java.util.Locale.US)
            val offsetMinutes = readIqamaOffsetMinutes(context, prayerId)
            val adhanTimeMillis = entry.epochMillis
            val iqamaTimeMillis = adhanTimeMillis + offsetMinutes * 60_000L
            if (nowMillis in adhanTimeMillis until iqamaTimeMillis) {
                return ActiveIqamaWindow(
                    prayerId = prayerId,
                    prayerNameAr = entry.name.labelAr,
                    adhanTimeMillis = adhanTimeMillis,
                    iqamaTimeMillis = iqamaTimeMillis,
                    remainingMillis = (iqamaTimeMillis - nowMillis).coerceAtLeast(0L),
                    offsetMinutes = offsetMinutes
                )
            }
        }
        return null
    }

    fun formatIqamaCountdown(remainingMillis: Long, numeralStyle: NumeralStyle): String {
        val totalSec = (remainingMillis / 1000L).coerceAtLeast(0L)
        val mins = CountdownCalculator.formatDigits(totalSec / 60L, 2, numeralStyle)
        val secs = CountdownCalculator.formatDigits(totalSec % 60L, 2, numeralStyle)
        return "$mins:$secs"
    }

    fun estimateQadaPayoffDays(totalPendingQada: Int, extraPerDay: Int): Int {
        if (totalPendingQada <= 0 || extraPerDay <= 0) return 0
        return (totalPendingQada + extraPerDay - 1) / extraPerDay
    }

    fun computeForContext(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        configOverride: PrayerConfig? = null
    ): PrayerSchedule {
        val weatherRepo = WeatherRepository.getInstance(context)
        val city = weatherRepo.getActiveCity()
        val config = configOverride ?: PrayerRepository.getInstance(context).readConfig()
        val cityUtcOffset = weatherRepo.readCityUtcOffsetSeconds(city.id)
        return compute(
            cityName = city.name,
            latitude = city.latitude,
            longitude = city.longitude,
            config = config,
            nowMillis = nowMillis,
            utcOffsetSecondsOverride = cityUtcOffset
        )
    }

    fun compute(
        cityName: String,
        latitude: Double,
        longitude: Double,
        config: PrayerConfig = PrayerConfig(),
        nowMillis: Long = System.currentTimeMillis(),
        utcOffsetSecondsOverride: Int? = null
    ): PrayerSchedule {
        val tz = if (utcOffsetSecondsOverride != null) {
            java.util.SimpleTimeZone(utcOffsetSecondsOverride * 1000, "CITY")
        } else {
            TimeZone.getDefault()
        }
        val effectiveOffsetSec = tz.getOffset(nowMillis) / 1000
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val todayEntries = computeDayEntries(cal, latitude, longitude, config, tz)

        val upcoming = todayEntries.firstOrNull { it.epochMillis > nowMillis }
        val isTomorrow: Boolean
        val (nextPrayer, prevMillis) = if (upcoming != null) {
            isTomorrow = false
            val idx = todayEntries.indexOf(upcoming)
            val prev = if (idx > 0) {
                todayEntries[idx - 1].epochMillis
            } else {
                val yesterday = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                computeDayEntries(yesterday, latitude, longitude, config, tz).last().epochMillis
            }
            upcoming to prev
        } else {
            isTomorrow = true
            val tomorrow = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val tomorrowFajr = computeDayEntries(tomorrow, latitude, longitude, config, tz).first()
            tomorrowFajr to todayEntries.last().epochMillis
        }

        val hijriAr = HijriCalendarHelper.formatHijriAr(nowMillis, config.hijriOffsetDays)
        val hijriEn = HijriCalendarHelper.formatHijriEn(nowMillis, config.hijriOffsetDays)
        return PrayerSchedule(
            cityName = cityName,
            latitude = latitude,
            longitude = longitude,
            entries = todayEntries,
            nextPrayer = nextPrayer,
            previousPrayerMillis = prevMillis,
            isNextPrayerTomorrow = isTomorrow,
            utcOffsetSeconds = effectiveOffsetSec,
            qiblaDegrees = computeQiblaBearing(latitude, longitude),
            hijriDateAr = hijriAr,
            hijriDateEn = hijriEn
        )
    }

    fun computeQiblaBearing(latitude: Double, longitude: Double): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(KAABA_LAT)
        val dLon = Math.toRadians(KAABA_LON - longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun formatHijriDate(nowMillis: Long = System.currentTimeMillis()): Pair<String, String> {
        return try {
            val ic = IslamicCalendar().apply {
                calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                timeInMillis = nowMillis
            }
            val day = ic.get(IslamicCalendar.DAY_OF_MONTH)
            val month = ic.get(IslamicCalendar.MONTH).coerceIn(0, 11)
            val year = ic.get(IslamicCalendar.YEAR)
            val ar = "$day ${HIJRI_MONTHS_AR[month]} $year هـ"
            val en = "$day ${HIJRI_MONTHS_EN[month]} $year AH"
            ar to en
        } catch (_: Exception) {
            "" to ""
        }
    }

    fun formatTime12h(
        epochMillis: Long,
        isArabic: Boolean,
        numeralStyle: NumeralStyle,
        utcOffsetSeconds: Int? = null
    ): String {
        val tz = if (utcOffsetSeconds != null) {
            java.util.SimpleTimeZone(utcOffsetSeconds * 1000, "CITY")
        } else {
            TimeZone.getDefault()
        }
        val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMillis }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val suffix = if (h24 < 12) {
            if (isArabic) "ص" else "AM"
        } else {
            if (isArabic) "م" else "PM"
        }
        val raw = String.format("%d:%02d %s", h12, min, suffix)
        return CountdownCalculator.applyNumeralStyle(raw, numeralStyle)
    }

    fun formatRemainingCompact(
        remainingMillis: Long,
        isArabic: Boolean,
        numeralStyle: NumeralStyle
    ): String {
        val totalMin = (remainingMillis / 60_000L).coerceAtLeast(0L)
        val hours = totalMin / 60L
        val mins = totalMin % 60L
        val raw = when {
            hours > 0 && mins > 0 -> if (isArabic) "${hours}س ${mins}د" else "${hours}h ${mins}m"
            hours > 0 -> if (isArabic) "${hours}س" else "${hours}h"
            else -> if (isArabic) "${mins}د" else "${mins}m"
        }
        return CountdownCalculator.applyNumeralStyle(raw, numeralStyle)
    }

    private fun computeDayEntries(
        dateCal: Calendar,
        lat: Double,
        lon: Double,
        config: PrayerConfig,
        tz: TimeZone
    ): List<PrayerEntry> {
        val year = dateCal.get(Calendar.YEAR)
        val month = dateCal.get(Calendar.MONTH) + 1
        val day = dateCal.get(Calendar.DAY_OF_MONTH)
        val tzHours = tz.getOffset(dateCal.timeInMillis) / 3_600_000.0

        val jd = julianDate(year, month, day) - lon / (15.0 * 24.0)

        fun midDay(dayFrac: Double): Double {
            val (_, eqt) = sunPosition(jd + dayFrac)
            return fixHour(12.0 - eqt)
        }

        fun sunAngleTime(angleBelowHorizon: Double, dayFrac: Double, ccw: Boolean): Double {
            val (decl, _) = sunPosition(jd + dayFrac)
            val noon = midDay(dayFrac)
            val ha = hourAngle(angleBelowHorizon, lat, decl)
            return noon + if (ccw) -ha else ha
        }

        fun asrTime(factor: Double, dayFrac: Double): Double {
            val (decl, _) = sunPosition(jd + dayFrac)
            // Sun is ABOVE horizon for Asr, so pass negative angleBelowHorizon
            val altitudeDeg = Math.toDegrees(atan(1.0 / (factor + tan(Math.toRadians(abs(lat - decl))))))
            return sunAngleTime(-altitudeDeg, dayFrac, ccw = false)
        }

        var tFajr = 5.0 / 24.0
        var tSunrise = 6.0 / 24.0
        var tDhuhr = 12.0 / 24.0
        var tAsr = 15.0 / 24.0
        var tMaghrib = 18.0 / 24.0
        var tIsha = 19.0 / 24.0
        val asrFactor = if (config.hanafiAsr) 2.0 else 1.0

        val isRamadan = HijriCalendarHelper.isRamadan(dateCal.timeInMillis, config.hijriOffsetDays)
        val ishaOffsetMins = if (isRamadan && config.method.ramadanIshaMinutes > 0) {
            config.method.ramadanIshaMinutes
        } else {
            config.method.ishaMinutesAfterMaghrib
        }

        repeat(2) {
            val fRaw = sunAngleTime(config.method.fajrAngle, tFajr, ccw = true)
            val sr = sunAngleTime(0.833, tSunrise, ccw = true)
            val dh = midDay(tDhuhr)
            val asr = asrTime(asrFactor, tAsr)
            val mg = sunAngleTime(0.833, tMaghrib, ccw = false)
            val ishRaw = if (ishaOffsetMins > 0) {
                mg + ishaOffsetMins / 60.0
            } else {
                sunAngleTime(config.method.ishaAngle, tIsha, ccw = false)
            }

            // High-latitude safety: when Fajr/Isha sun angle never dips below horizon, apply chosen rule
            val nightHours = fixHour(sr - mg)
            val fajrPortion = when (config.highLatRule) {
                HighLatRule.ANGLE_BASED -> (config.method.fajrAngle / 60.0) * nightHours
                HighLatRule.ONE_SEVENTH -> nightHours / 7.0
                HighLatRule.MIDDLE_OF_NIGHT -> nightHours / 2.0
            }
            val ishaPortion = when (config.highLatRule) {
                HighLatRule.ANGLE_BASED -> ((if (config.method.ishaAngle > 0.0) config.method.ishaAngle else 15.0) / 60.0) * nightHours
                HighLatRule.ONE_SEVENTH -> nightHours / 7.0
                HighLatRule.MIDDLE_OF_NIGHT -> nightHours / 2.0
            }
            val f = if (fRaw.isNaN() || fixHour(sr - fRaw) > fajrPortion && abs(lat) >= 48.0) {
                sr - fajrPortion
            } else fRaw
            val ish = if (ishaOffsetMins <= 0 && (ishRaw.isNaN() || fixHour(ishRaw - mg) > ishaPortion && abs(lat) >= 48.0)) {
                mg + ishaPortion
            } else ishRaw

            tFajr = f / 24.0
            tSunrise = sr / 24.0
            tDhuhr = dh / 24.0
            tAsr = asr / 24.0
            tMaghrib = mg / 24.0
            tIsha = ish / 24.0
        }

        val startOfDay = (dateCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun toMillis(dayFrac: Double, offsetMinutes: Int): Long {
            val localHours = fixHour(dayFrac * 24.0 + tzHours - lon / 15.0)
            val totalMinutes = (localHours * 60.0).roundToInt() + offsetMinutes
            return startOfDay + totalMinutes * 60_000L
        }

        return listOf(
            PrayerEntry(PrayerName.FAJR, toMillis(tFajr, config.offsetFajr)),
            PrayerEntry(PrayerName.SUNRISE, toMillis(tSunrise, config.offsetSunrise)),
            PrayerEntry(PrayerName.DHUHR, toMillis(tDhuhr, config.offsetDhuhr)),
            PrayerEntry(PrayerName.ASR, toMillis(tAsr, config.offsetAsr)),
            PrayerEntry(PrayerName.MAGHRIB, toMillis(tMaghrib, config.offsetMaghrib)),
            PrayerEntry(PrayerName.ISHA, toMillis(tIsha, config.offsetIsha))
        )
    }

    fun computeEntriesForDate(
        epochMillis: Long,
        latitude: Double,
        longitude: Double,
        config: PrayerConfig,
        utcOffsetSecondsOverride: Int? = null
    ): List<PrayerEntry> {
        val tzOffsetMillis = utcOffsetSecondsOverride?.times(1000) ?: TimeZone.getDefault().getOffset(epochMillis)
        val tz = java.util.SimpleTimeZone(tzOffsetMillis, "CITY")
        val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMillis }
        return computeDayEntries(cal, latitude, longitude, config, tz)
    }

    fun distanceToKaabaKm(lat: Double, lon: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(KAABA_LAT - lat)
        val dLon = Math.toRadians(KAABA_LON - lon)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(KAABA_LAT)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2.0 * atan2(kotlin.math.sqrt(a), kotlin.math.sqrt((1.0 - a).coerceAtLeast(0.0)))
        return r * c
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(Math.toRadians(g)) + 0.020 * sin(Math.toRadians(2.0 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = Math.toDegrees(atan2(cos(Math.toRadians(e)) * sin(Math.toRadians(l)), cos(Math.toRadians(l)))) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = Math.toDegrees(kotlin.math.asin(sin(Math.toRadians(e)) * sin(Math.toRadians(l))))
        return decl to eqt
    }

    private fun hourAngle(angleBelowHorizon: Double, lat: Double, decl: Double): Double {
        val num = -sin(Math.toRadians(angleBelowHorizon)) - sin(Math.toRadians(lat)) * sin(Math.toRadians(decl))
        val den = cos(Math.toRadians(lat)) * cos(Math.toRadians(decl))
        val ratio = num / den
        if (ratio < -1.0 || ratio > 1.0) return Double.NaN
        return Math.toDegrees(acos(ratio)) / 15.0
    }

    private fun fixAngle(a: Double): Double {
        val r = a - 360.0 * floor(a / 360.0)
        return if (r < 0) r + 360.0 else r
    }

    private fun fixHour(h: Double): Double {
        val r = h - 24.0 * floor(h / 24.0)
        return if (r < 0) r + 24.0 else r
    }
}
