package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HealthConfig(
    val baseWaterGoalMl: Int = 2500,
    val stepGoal: Int = 6000,
    val activeMinutesGoal: Int = 30,
    val targetBedtimeHour: Int = 23,
    val targetBedtimeMinute: Int = 0,
    val targetWakeHour: Int = 7,
    val targetWakeMinute: Int = 0,
    val caffeineCutoffHours: Int = 8,
    val hydrationRemindersEnabled: Boolean = true,
    val hydrationIntervalHours: Int = 2,
    val caffeineReminderEnabled: Boolean = true,
    val movementReminderEnabled: Boolean = true,
    val bedtimeReminderEnabled: Boolean = true
) {
    val activeAlertCount: Int
        get() = listOf(
            hydrationRemindersEnabled,
            caffeineReminderEnabled,
            movementReminderEnabled,
            bedtimeReminderEnabled
        ).count { it }
}

data class HealthDailyState(
    val dateKey: String,
    val waterMl: Int,
    val effectiveWaterGoalMl: Int,
    val heatBoostMl: Int,
    val weatherTempC: Double?,
    val isRamadanActive: Boolean,
    val steps: Int,
    val stepGoal: Int,
    val activeMinutes: Int,
    val activeMinutesGoal: Int,
    val lastSleepMinutes: Int,
    val lastSleepDateKey: String
) {
    val waterProgress: Float
        get() = (waterMl.toFloat() / effectiveWaterGoalMl.coerceAtLeast(500)).coerceIn(0f, 1f)
    val waterGoalMet: Boolean
        get() = waterMl >= effectiveWaterGoalMl
    val stepsProgress: Float
        get() = (steps.toFloat() / stepGoal.coerceAtLeast(1000)).coerceIn(0f, 1f)
    val movementGoalMet: Boolean
        get() = steps >= stepGoal || activeMinutes >= activeMinutesGoal
}

data class SleepCycleOption(
    val cycles: Int,
    val durationMinutes: Int,
    val hour24: Int,
    val minute: Int,
    val isIdeal: Boolean
)

data class CaffeineCutoffStatus(
    val cutoffHour24: Int,
    val cutoffMinute: Int,
    val isPastCutoff: Boolean,
    val minutesUntilCutoff: Int
)

/**
 * Offline Health & Daily Rhythm ("صحتي") engine:
 * - Hydration tracker with automatic hot-weather boost & Ramadan Maghrib->Fajr awareness
 * - 90-minute Sleep Cycle calculator, nightly sleep duration log, and Caffeine Cutoff countdown
 * - Battery-free hardware TYPE_STEP_COUNTER baseline tracker + quick manual walk/workout log
 */
class HealthRepository private constructor(private val appContext: Context) {

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readConfig(): HealthConfig = HealthConfig(
        baseWaterGoalMl = prefs.getInt(KEY_WATER_GOAL, 2500).coerceIn(1200, 5000),
        stepGoal = prefs.getInt(KEY_STEP_GOAL, 6000).coerceIn(2000, 20000),
        activeMinutesGoal = prefs.getInt(KEY_ACTIVE_MIN_GOAL, 30).coerceIn(10, 180),
        targetBedtimeHour = prefs.getInt(KEY_BEDTIME_HOUR, 23).coerceIn(0, 23),
        targetBedtimeMinute = prefs.getInt(KEY_BEDTIME_MIN, 0).coerceIn(0, 59),
        targetWakeHour = prefs.getInt(KEY_WAKE_HOUR, 7).coerceIn(0, 23),
        targetWakeMinute = prefs.getInt(KEY_WAKE_MIN, 0).coerceIn(0, 59),
        caffeineCutoffHours = prefs.getInt(KEY_CAFFEINE_HOURS, 8).coerceIn(4, 12),
        hydrationRemindersEnabled = prefs.getBoolean(KEY_HYDRATION_REMINDERS, true),
        hydrationIntervalHours = prefs.getInt(KEY_HYDRATION_INTERVAL, 2).coerceIn(1, 4),
        caffeineReminderEnabled = prefs.getBoolean(KEY_CAFFEINE_REMINDER, true),
        movementReminderEnabled = prefs.getBoolean(KEY_MOVEMENT_REMINDER, true),
        bedtimeReminderEnabled = prefs.getBoolean(KEY_BEDTIME_REMINDER, true)
    )

    fun saveConfig(cfg: HealthConfig) {
        prefs.edit()
            .putInt(KEY_WATER_GOAL, cfg.baseWaterGoalMl.coerceIn(1200, 5000))
            .putInt(KEY_STEP_GOAL, cfg.stepGoal.coerceIn(2000, 20000))
            .putInt(KEY_ACTIVE_MIN_GOAL, cfg.activeMinutesGoal.coerceIn(10, 180))
            .putInt(KEY_BEDTIME_HOUR, cfg.targetBedtimeHour.coerceIn(0, 23))
            .putInt(KEY_BEDTIME_MIN, cfg.targetBedtimeMinute.coerceIn(0, 59))
            .putInt(KEY_WAKE_HOUR, cfg.targetWakeHour.coerceIn(0, 23))
            .putInt(KEY_WAKE_MIN, cfg.targetWakeMinute.coerceIn(0, 59))
            .putInt(KEY_CAFFEINE_HOURS, cfg.caffeineCutoffHours.coerceIn(4, 12))
            .putBoolean(KEY_HYDRATION_REMINDERS, cfg.hydrationRemindersEnabled)
            .putInt(KEY_HYDRATION_INTERVAL, cfg.hydrationIntervalHours.coerceIn(1, 4))
            .putBoolean(KEY_CAFFEINE_REMINDER, cfg.caffeineReminderEnabled)
            .putBoolean(KEY_MOVEMENT_REMINDER, cfg.movementReminderEnabled)
            .putBoolean(KEY_BEDTIME_REMINDER, cfg.bedtimeReminderEnabled)
            .apply()
    }

    private fun ensureTodayReset() {
        val today = todayKey()
        val storedDate = prefs.getString(KEY_TODAY_DATE, "")
        if (storedDate != today) {
            prefs.edit()
                .putString(KEY_TODAY_DATE, today)
                .putInt(KEY_TODAY_WATER_ML, 0)
                .putInt(KEY_TODAY_STEPS, 0)
                .putInt(KEY_TODAY_ACTIVE_MIN, 0)
                .putInt(KEY_SENSOR_BASELINE, -1)
                .apply()
        }
    }

    fun computeHeatBoost(): Pair<Int, Double?> {
        val weatherRepo = WeatherRepository.getInstance(appContext)
        val cached = weatherRepo.readCachedReport(weatherRepo.getActiveCity().id)
        val tempC = cached?.temperatureC
        val boost = when {
            tempC == null -> 0
            tempC >= 32.0 -> 500
            tempC >= 27.0 -> 250
            else -> 0
        }
        return boost to tempC
    }

    fun isRamadanNow(): Boolean {
        val prayerCfg = PrayerRepository.getInstance(appContext).readConfig()
        return RamadanRepository.getInstance(appContext).isRamadanModeActive(
            hijriOffsetDays = prayerCfg.hijriOffsetDays
        )
    }

    fun readDailyState(): HealthDailyState {
        ensureTodayReset()
        val cfg = readConfig()
        val (boost, tempC) = computeHeatBoost()
        val ramadan = isRamadanNow()
        val effectiveGoal = cfg.baseWaterGoalMl + boost
        return HealthDailyState(
            dateKey = todayKey(),
            waterMl = prefs.getInt(KEY_TODAY_WATER_ML, 0),
            effectiveWaterGoalMl = effectiveGoal,
            heatBoostMl = boost,
            weatherTempC = tempC,
            isRamadanActive = ramadan,
            steps = prefs.getInt(KEY_TODAY_STEPS, 0),
            stepGoal = cfg.stepGoal,
            activeMinutes = prefs.getInt(KEY_TODAY_ACTIVE_MIN, 0),
            activeMinutesGoal = cfg.activeMinutesGoal,
            lastSleepMinutes = prefs.getInt(KEY_LAST_SLEEP_MIN, 0),
            lastSleepDateKey = prefs.getString(KEY_LAST_SLEEP_DATE, "").orEmpty()
        )
    }

    fun addWater(deltaMl: Int): HealthDailyState {
        ensureTodayReset()
        val prev = prefs.getInt(KEY_TODAY_WATER_ML, 0)
        val next = (prev + deltaMl).coerceIn(0, 12000)
        val allTime = (prefs.getLong(KEY_ALL_TIME_WATER_ML, 0L) + (next - prev)).coerceAtLeast(0L)
        prefs.edit()
            .putInt(KEY_TODAY_WATER_ML, next)
            .putLong(KEY_ALL_TIME_WATER_ML, allTime)
            .apply()

        val state = readDailyState()
        if (state.waterGoalMet) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.HEALTH)
        }
        return state
    }

    fun addActiveMinutes(deltaMinutes: Int): HealthDailyState {
        ensureTodayReset()
        val prev = prefs.getInt(KEY_TODAY_ACTIVE_MIN, 0)
        val next = (prev + deltaMinutes).coerceIn(0, 600)
        val allTime = (prefs.getInt(KEY_ALL_TIME_ACTIVE_MIN, 0) + (next - prev)).coerceAtLeast(0)
        prefs.edit()
            .putInt(KEY_TODAY_ACTIVE_MIN, next)
            .putInt(KEY_ALL_TIME_ACTIVE_MIN, allTime)
            .apply()

        val state = readDailyState()
        if (state.movementGoalMet) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.HEALTH)
        }
        return state
    }

    fun logSleepDuration(minutes: Int): HealthDailyState {
        val clamped = minutes.coerceIn(60, 960)
        prefs.edit()
            .putInt(KEY_LAST_SLEEP_MIN, clamped)
            .putString(KEY_LAST_SLEEP_DATE, todayKey())
            .apply()
        return readDailyState()
    }

    /**
     * Records a raw cumulative hardware step-counter reading (Sensor.TYPE_STEP_COUNTER),
     * safely handling daily resets and device reboots.
     */
    fun recordHardwareStepSensorTotal(cumulativeStepsSinceBoot: Int): HealthDailyState {
        ensureTodayReset()
        if (cumulativeStepsSinceBoot < 0) return readDailyState()
        val baseline = prefs.getInt(KEY_SENSOR_BASELINE, -1)
        val prevTodaySteps = prefs.getInt(KEY_TODAY_STEPS, 0)

        val newTodaySteps = if (baseline < 0 || cumulativeStepsSinceBoot < baseline) {
            // First reading today or device rebooted — anchor baseline preserving prior steps today
            val adjustedBaseline = (cumulativeStepsSinceBoot - prevTodaySteps).coerceAtLeast(0)
            prefs.edit().putInt(KEY_SENSOR_BASELINE, adjustedBaseline).apply()
            (cumulativeStepsSinceBoot - adjustedBaseline).coerceAtLeast(prevTodaySteps)
        } else {
            (cumulativeStepsSinceBoot - baseline).coerceAtLeast(0)
        }

        if (newTodaySteps != prevTodaySteps) {
            val delta = (newTodaySteps - prevTodaySteps).coerceAtLeast(0)
            val allTime = prefs.getLong(KEY_ALL_TIME_STEPS, 0L) + delta
            prefs.edit()
                .putInt(KEY_TODAY_STEPS, newTodaySteps)
                .putLong(KEY_ALL_TIME_STEPS, allTime)
                .apply()
        }

        val state = readDailyState()
        if (state.movementGoalMet) {
            StreakStatsRepository.getInstance(appContext).recordActivity(HabitTrack.HEALTH)
        }
        return state
    }

    fun hasHardwareStepSensor(): Boolean {
        val sm = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    /**
     * Registers a lightweight TYPE_STEP_COUNTER listener and returns an unregister callback.
     */
    fun registerStepListener(onStepsUpdated: (HealthDailyState) -> Unit): () -> Unit {
        val sm = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return {}
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return {}
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val total = event?.values?.firstOrNull()?.toInt() ?: return
                val updated = recordHardwareStepSensorTotal(total)
                onStepsUpdated(updated)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        runCatching { sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) }
        return { runCatching { sm.unregisterListener(listener) } }
    }

    fun readAllTimeWaterLiters(): Double = prefs.getLong(KEY_ALL_TIME_WATER_ML, 0L) / 1000.0
    fun readAllTimeActiveMinutes(): Int = prefs.getInt(KEY_ALL_TIME_ACTIVE_MIN, 0)
    fun readAllTimeSteps(): Long = prefs.getLong(KEY_ALL_TIME_STEPS, 0L)

    fun computeWakeTimesIfSleepNow(nowMillis: Long = System.currentTimeMillis()): List<SleepCycleOption> {
        val fallAsleepMin = 15
        return listOf(4, 5, 6).map { cycles ->
            val durationMin = cycles * 90
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.MINUTE, fallAsleepMin + durationMin)
            }
            SleepCycleOption(
                cycles = cycles,
                durationMinutes = durationMin,
                hour24 = cal.get(Calendar.HOUR_OF_DAY),
                minute = cal.get(Calendar.MINUTE),
                isIdeal = cycles >= 5
            )
        }
    }

    fun computeBedtimesForWake(wakeHour: Int, wakeMinute: Int): List<SleepCycleOption> {
        val fallAsleepMin = 15
        return listOf(6, 5, 4).map { cycles ->
            val durationMin = cycles * 90
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, wakeHour)
                set(Calendar.MINUTE, wakeMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MINUTE, -(durationMin + fallAsleepMin))
            }
            SleepCycleOption(
                cycles = cycles,
                durationMinutes = durationMin,
                hour24 = cal.get(Calendar.HOUR_OF_DAY),
                minute = cal.get(Calendar.MINUTE),
                isIdeal = cycles >= 5
            )
        }
    }

    fun computeCaffeineCutoffStatus(nowMillis: Long = System.currentTimeMillis()): CaffeineCutoffStatus {
        val cfg = readConfig()
        val cutoffCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, cfg.targetBedtimeHour)
            set(Calendar.MINUTE, cfg.targetBedtimeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.HOUR_OF_DAY, -cfg.caffeineCutoffHours)
        }
        val diffMin = ((cutoffCal.timeInMillis - nowMillis) / 60_000L).toInt()
        return CaffeineCutoffStatus(
            cutoffHour24 = cutoffCal.get(Calendar.HOUR_OF_DAY),
            cutoffMinute = cutoffCal.get(Calendar.MINUTE),
            isPastCutoff = diffMin <= 0,
            minutesUntilCutoff = diffMin.coerceAtLeast(0)
        )
    }

    /**
     * Computes the next valid hydration reminder timestamp:
     * - Outside Ramadan: every [hydrationIntervalHours] between 08:30 and 22:00
     * - During Ramadan: shifts strictly to Maghrib (Iftar) -> 20 min before Fajr (Suhoor)
     */
    fun nextHydrationTriggerMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cfg = readConfig()
        val intervalMs = cfg.hydrationIntervalHours.coerceIn(1, 4) * 3_600_000L
        var candidate = nowMillis + intervalMs

        if (isRamadanNow()) {
            val todaySchedule = PrayerEngine.computeForContext(appContext, nowMillis)
            val todayFajr = todaySchedule.entryFor(PrayerName.FAJR)?.epochMillis
            val todayMaghrib = todaySchedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
            val suhoorEnd = todayFajr?.minus(20 * 60_000L)

            // If we are in fasting daytime (after Suhoor and before Maghrib), jump to Maghrib + 30 min
            if (suhoorEnd != null && todayMaghrib != null && candidate in suhoorEnd..todayMaghrib) {
                return todayMaghrib + 30 * 60_000L
            }
            return candidate
        }

        val cal = Calendar.getInstance().apply { timeInMillis = candidate }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (hour >= 22) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, 8)
            cal.set(Calendar.MINUTE, 30)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            candidate = cal.timeInMillis
        } else if (hour < 8) {
            cal.set(Calendar.HOUR_OF_DAY, 8)
            cal.set(Calendar.MINUTE, 30)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            candidate = cal.timeInMillis
        }
        return candidate
    }

    fun isFastDaytimeNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isRamadanNow()) return false
        val schedule = PrayerEngine.computeForContext(appContext, nowMillis)
        val fajr = schedule.entryFor(PrayerName.FAJR)?.epochMillis ?: return false
        val maghrib = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis ?: return false
        return nowMillis in fajr..maghrib
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis()))

    companion object {
        const val PREFS_NAME = "miad_health_prefs"

        private const val KEY_WATER_GOAL = "water_goal_ml"
        private const val KEY_STEP_GOAL = "step_goal"
        private const val KEY_ACTIVE_MIN_GOAL = "active_min_goal"
        private const val KEY_BEDTIME_HOUR = "bedtime_hour"
        private const val KEY_BEDTIME_MIN = "bedtime_min"
        private const val KEY_WAKE_HOUR = "wake_hour"
        private const val KEY_WAKE_MIN = "wake_min"
        private const val KEY_CAFFEINE_HOURS = "caffeine_cutoff_hours"
        private const val KEY_HYDRATION_REMINDERS = "hydration_reminders_enabled"
        private const val KEY_HYDRATION_INTERVAL = "hydration_interval_hours"
        private const val KEY_CAFFEINE_REMINDER = "caffeine_reminder_enabled"
        private const val KEY_MOVEMENT_REMINDER = "movement_reminder_enabled"
        private const val KEY_BEDTIME_REMINDER = "bedtime_reminder_enabled"

        private const val KEY_TODAY_DATE = "today_date"
        private const val KEY_TODAY_WATER_ML = "today_water_ml"
        private const val KEY_TODAY_STEPS = "today_steps"
        private const val KEY_TODAY_ACTIVE_MIN = "today_active_min"
        private const val KEY_SENSOR_BASELINE = "sensor_step_baseline"
        private const val KEY_LAST_SLEEP_MIN = "last_sleep_min"
        private const val KEY_LAST_SLEEP_DATE = "last_sleep_date"

        private const val KEY_ALL_TIME_WATER_ML = "all_time_water_ml"
        private const val KEY_ALL_TIME_ACTIVE_MIN = "all_time_active_min"
        private const val KEY_ALL_TIME_STEPS = "all_time_steps"

        fun formatTime12(
            hour24: Int,
            minute: Int,
            isArabic: Boolean,
            numeralStyle: NumeralStyle
        ): String {
            val isPm = hour24 >= 12
            val h12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            val raw = String.format(Locale.US, "%d:%02d", h12, minute)
            val styled = CountdownCalculator.applyNumeralStyle(raw, numeralStyle)
            val suffix = if (isArabic) (if (isPm) "م" else "ص") else (if (isPm) "PM" else "AM")
            return "$styled $suffix"
        }

        @Volatile
        private var instance: HealthRepository? = null

        fun getInstance(context: Context): HealthRepository {
            return instance ?: synchronized(this) {
                instance ?: HealthRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
