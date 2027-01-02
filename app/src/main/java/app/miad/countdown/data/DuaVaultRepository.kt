package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.SimpleTimeZone
import java.util.UUID

enum class BlessedMomentTag(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    GENERAL("general", "عام", "General"),
    FRIDAY_HOUR("friday_hour", "ساعة الإجابة (الجمعة)", "Friday Hour"),
    LAST_THIRD("last_third", "الثلث الأخير", "Last Third"),
    PRE_IFTAR("pre_iftar", "قبل الإفطار", "Pre-Iftar"),
    RAIN("rain", "وقت نزول المطر", "During Rain"),
    SUJOOD("sujood", "في السجود", "In Sujood");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    fun chipLabel(isArabic: Boolean): String = when (this) {
        RAIN -> if (isArabic) "وقت المطر" else "During Rain"
        else -> label(isArabic)
    }

    companion object {
        fun fromId(id: String?): BlessedMomentTag =
            entries.firstOrNull {
                it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true)
            } ?: GENERAL
    }
}

data class PersonalDua(
    val id: String,
    val text: String,
    val tag: BlessedMomentTag,
    val isAnswered: Boolean = false,
    val answeredNote: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val answeredAtMillis: Long = 0L
)

/**
 * Offline Personal Du'a Vault (خزنة الدعاء) repository:
 * - Persists private user Du'as and answered gratitude entries in SharedPreferences JSON.
 * - Stores optional Biometric Lock preference.
 * - Detects active blessed times (Friday Hour before Maghrib, Ramadan Pre-Iftar, Last Third of Night).
 */
class DuaVaultRepository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readAll(): List<PersonalDua> {
        val raw = prefs.getString(KEY_DUAS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    val text = o.optString("text", "").trim()
                    if (id.isEmpty() || text.isEmpty()) continue
                    add(
                        PersonalDua(
                            id = id,
                            text = text,
                            tag = BlessedMomentTag.fromId(o.optString("tag", BlessedMomentTag.GENERAL.id)),
                            isAnswered = o.optBoolean("isAnswered", false),
                            answeredNote = o.optString("answeredNote", ""),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            answeredAtMillis = o.optLong("answeredAtMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addDua(text: String, tag: BlessedMomentTag = BlessedMomentTag.GENERAL): List<PersonalDua> {
        val clean = text.trim()
        if (clean.isEmpty()) return readAll()
        val list = readAll().toMutableList()
        val dua = PersonalDua(
            id = "dua_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            text = clean,
            tag = tag,
            isAnswered = false,
            answeredNote = "",
            createdAtMillis = System.currentTimeMillis(),
            answeredAtMillis = 0L
        )
        list.add(0, dua)
        saveAll(list)
        return list
    }

    fun updateDua(id: String, text: String, tag: BlessedMomentTag): List<PersonalDua> {
        val clean = text.trim()
        if (clean.isEmpty()) return readAll()
        val list = readAll().map { item ->
            if (item.id == id) {
                item.copy(text = clean, tag = tag)
            } else {
                item
            }
        }
        saveAll(list)
        return list
    }

    fun deleteDua(id: String): List<PersonalDua> {
        val list = readAll().filterNot { it.id == id }
        saveAll(list)
        return list
    }

    fun markAnswered(id: String, answered: Boolean, note: String = ""): List<PersonalDua> {
        val now = System.currentTimeMillis()
        val list = readAll().map { item ->
            if (item.id == id) {
                if (answered) {
                    item.copy(
                        isAnswered = true,
                        answeredNote = note.trim().ifEmpty { item.answeredNote },
                        answeredAtMillis = if (item.answeredAtMillis > 0L) item.answeredAtMillis else now
                    )
                } else {
                    item.copy(
                        isAnswered = false,
                        answeredNote = "",
                        answeredAtMillis = 0L
                    )
                }
            } else {
                item
            }
        }
        saveAll(list)
        return list
    }

    fun isBiometricLockEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false)

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply()
    }

    /**
     * Returns personal du'as suited for the given blessed moment:
     * exact matches for [tag] first, followed by [BlessedMomentTag.GENERAL] du'as.
     * Ensures active rainfall surfaces Rain-tagged and general personal du'as together.
     */
    fun duasForBlessedMoment(
        tag: BlessedMomentTag,
        includeAnswered: Boolean = false
    ): List<PersonalDua> {
        val pool = readAll().let { list ->
            if (includeAnswered) list else list.filter { !it.isAnswered }
        }
        val exact = pool.filter { it.tag == tag }
        if (tag == BlessedMomentTag.GENERAL) return exact
        val general = pool.filter { it.tag == BlessedMomentTag.GENERAL }
        return exact + general
    }

    /**
     * Checks cached local weather safely to see if active rainfall / thunderstorm is occurring now.
     */
    fun isActiveRainBlessedMoment(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return runCatching {
            val report = WeatherRepository.getInstance(context).readCachedReport() ?: return@runCatching false
            if (report.updatedAtMillis > 0L && (nowMillis - report.updatedAtMillis) > RAIN_CACHE_MAX_AGE_MILLIS) {
                return@runCatching false
            }
            StructuredAdhkarRepository.isActiveRainCondition(report.condition)
        }.getOrDefault(false)
    }

    /**
     * Detects whether the user is currently in a blessed time of acceptance (أوقات الإجابة):
     * - FRIDAY_HOUR: Fridays within 75 minutes before Maghrib.
     * - PRE_IFTAR: Ramadan mode active and within 60 minutes before Maghrib.
     * - LAST_THIRD: Computed Last Third of Night (between Maghrib and Fajr) before Fajr.
     * - RAIN: Active rainfall / storm in cached local weather.
     */
    fun detectActiveBlessedMoment(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): BlessedMomentTag? {
        val prayerWindowTag = runCatching {
            val prayerConfig = PrayerRepository.getInstance(context).readConfig()
            val schedule = PrayerEngine.computeForContext(context, nowMillis, prayerConfig)
            val tz = SimpleTimeZone(schedule.utcOffsetSeconds * 1000, "CITY")
            val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }

            val todayMaghrib = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
            val todayFajr = schedule.entryFor(PrayerName.FAJR)?.epochMillis

            // 1. Friday Hour of Istijaba: Fridays within 75 minutes before Maghrib
            val isFriday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
            if (isFriday && todayMaghrib != null) {
                val windowStart = todayMaghrib - FRIDAY_HOUR_WINDOW_MILLIS
                if (nowMillis in windowStart..todayMaghrib) {
                    return@runCatching BlessedMomentTag.FRIDAY_HOUR
                }
            }

            // 2. Ramadan Pre-Iftar: within 60 minutes before Maghrib when Ramadan mode is active
            val isRamadan = RamadanRepository.getInstance(context)
                .isRamadanModeActive(prayerConfig.hijriOffsetDays, nowMillis)
            if (isRamadan && todayMaghrib != null) {
                val windowStart = todayMaghrib - PRE_IFTAR_WINDOW_MILLIS
                if (nowMillis in windowStart..todayMaghrib) {
                    return@runCatching BlessedMomentTag.PRE_IFTAR
                }
            }

            // 3. Last Third of Night before Fajr
            if (todayFajr != null && nowMillis < todayFajr) {
                val yesterdayEntries = PrayerEngine.computeEntriesForDate(
                    epochMillis = nowMillis - ONE_DAY_MILLIS,
                    latitude = schedule.latitude,
                    longitude = schedule.longitude,
                    config = prayerConfig,
                    utcOffsetSecondsOverride = schedule.utcOffsetSeconds
                )
                val yesterdayMaghrib = yesterdayEntries.firstOrNull { it.name == PrayerName.MAGHRIB }?.epochMillis
                if (yesterdayMaghrib != null && todayFajr > yesterdayMaghrib) {
                    val nightDuration = todayFajr - yesterdayMaghrib
                    val lastThirdStart = todayFajr - (nightDuration / 3L)
                    if (nowMillis in lastThirdStart until todayFajr) {
                        return@runCatching BlessedMomentTag.LAST_THIRD
                    }
                }
            } else if (todayMaghrib != null && nowMillis >= todayMaghrib) {
                val tomorrowEntries = PrayerEngine.computeEntriesForDate(
                    epochMillis = nowMillis + ONE_DAY_MILLIS,
                    latitude = schedule.latitude,
                    longitude = schedule.longitude,
                    config = prayerConfig,
                    utcOffsetSecondsOverride = schedule.utcOffsetSeconds
                )
                val tomorrowFajr = tomorrowEntries.firstOrNull { it.name == PrayerName.FAJR }?.epochMillis
                if (tomorrowFajr != null && tomorrowFajr > todayMaghrib) {
                    val nightDuration = tomorrowFajr - todayMaghrib
                    val lastThirdStart = tomorrowFajr - (nightDuration / 3L)
                    if (nowMillis in lastThirdStart until tomorrowFajr) {
                        return@runCatching BlessedMomentTag.LAST_THIRD
                    }
                }
            }

            null
        }.getOrNull()

        if (prayerWindowTag != null) return prayerWindowTag

        // 4. Active Rainfall Blessed Moment (وقت نزول المطر)
        if (isActiveRainBlessedMoment(context, nowMillis)) {
            return BlessedMomentTag.RAIN
        }

        return null
    }

    private fun saveAll(list: List<PersonalDua>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("tag", item.tag.id)
                    put("isAnswered", item.isAnswered)
                    put("answeredNote", item.answeredNote)
                    put("createdAtMillis", item.createdAtMillis)
                    put("answeredAtMillis", item.answeredAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_DUAS_JSON, arr.toString()).apply()
    }

    companion object {
        const val PREFS_NAME = "miad_dua_vault_prefs"
        private const val KEY_DUAS_JSON = "personal_duas_json"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        private const val FRIDAY_HOUR_WINDOW_MILLIS = 75L * 60_000L
        private const val PRE_IFTAR_WINDOW_MILLIS = 60L * 60_000L
        private const val RAIN_CACHE_MAX_AGE_MILLIS = 6L * 60L * 60_000L
        private const val ONE_DAY_MILLIS = 24L * 60L * 60_000L

        @Volatile
        private var instance: DuaVaultRepository? = null

        fun getInstance(context: Context): DuaVaultRepository {
            return instance ?: synchronized(this) {
                instance ?: DuaVaultRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
