package app.miad.countdown.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

class WeatherRepository(private val context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // --- Weather Widget Config ---

    fun readWeatherWidgetConfig(): WeatherWidgetConfig {
        val hasCustomAccent = prefs.getBoolean(KEY_W_HAS_ACCENT, false)
        val customAccent = if (hasCustomAccent) prefs.getInt(KEY_W_ACCENT, 0) else null
        return WeatherWidgetConfig(
            syncWithCountdownTheme = prefs.getBoolean(KEY_W_SYNC_THEME, true),
            customTheme = WidgetTheme.fromId(prefs.getString(KEY_W_THEME, WidgetTheme.MOONLIT_NIGHT.id)),
            customFinish = SurfaceFinish.fromId(prefs.getString(KEY_W_FINISH, SurfaceFinish.FROSTED_GLASS.id)),
            customAccentArgb = customAccent,
            customOpacity = prefs.getFloat(KEY_W_OPACITY, 0.94f).coerceIn(0.45f, 1.0f),
            customCornerRadiusDp = prefs.getFloat(KEY_W_CORNER, 30f).coerceIn(10f, 44f),
            layoutStyle = WeatherLayoutStyle.fromId(
                prefs.getString(KEY_W_LAYOUT, WeatherLayoutStyle.HOURLY_CURVE.id)
            ),
            activeCityId = prefs.getString(KEY_ACTIVE_CITY_ID, DEFAULT_CITY_ID) ?: DEFAULT_CITY_ID,
            alertRain = prefs.getBoolean(KEY_ALERT_RAIN, true),
            alertExtremeTemp = prefs.getBoolean(KEY_ALERT_EXTREME, false),
            alertMorningBrief = prefs.getBoolean(KEY_ALERT_MORNING, false)
        )
    }

    fun saveWeatherWidgetConfig(cfg: WeatherWidgetConfig) {
        prefs.edit()
            .putBoolean(KEY_W_SYNC_THEME, cfg.syncWithCountdownTheme)
            .putString(KEY_W_THEME, cfg.customTheme.id)
            .putString(KEY_W_FINISH, cfg.customFinish.id)
            .putBoolean(KEY_W_HAS_ACCENT, cfg.customAccentArgb != null)
            .putInt(KEY_W_ACCENT, cfg.customAccentArgb ?: cfg.customTheme.defaultAccent)
            .putFloat(KEY_W_OPACITY, cfg.customOpacity.coerceIn(0.45f, 1.0f))
            .putFloat(KEY_W_CORNER, cfg.customCornerRadiusDp.coerceIn(10f, 44f))
            .putString(KEY_W_LAYOUT, cfg.layoutStyle.id)
            .putString(KEY_ACTIVE_CITY_ID, cfg.activeCityId)
            .putBoolean(KEY_ALERT_RAIN, cfg.alertRain)
            .putBoolean(KEY_ALERT_EXTREME, cfg.alertExtremeTemp)
            .putBoolean(KEY_ALERT_MORNING, cfg.alertMorningBrief)
            .apply()
    }

    // --- Saved Cities ---

    fun readSavedCities(): List<SavedCity> {
        val raw = prefs.getString(KEY_CITIES_JSON, null)
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            SavedCity(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                region = o.optString("region", ""),
                                country = o.optString("country", ""),
                                latitude = o.getDouble("lat"),
                                longitude = o.getDouble("lon"),
                                isGps = o.optBoolean("isGps", false)
                            )
                        )
                    }
                }
                if (list.isNotEmpty()) return list
            } catch (_: Exception) {
                // Fall back to default seed
            }
        }
        // Migrate legacy city or seed Cairo default
        val legacyCityName = prefs.getString(KEY_CITY_NAME, "")?.takeIf { it.isNotBlank() } ?: "القاهرة"
        val legacyLat = prefs.getFloat(KEY_LAT, 30.0444f).toDouble()
        val legacyLon = prefs.getFloat(KEY_LON, 31.2357f).toDouble()
        val seed = SavedCity(
            id = DEFAULT_CITY_ID,
            name = legacyCityName,
            region = "",
            country = "Egypt",
            latitude = legacyLat,
            longitude = legacyLon,
            isGps = prefs.getBoolean(KEY_USE_GPS, false)
        )
        saveCities(listOf(seed))
        return listOf(seed)
    }

    private fun saveCities(cities: List<SavedCity>) {
        val arr = JSONArray()
        cities.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("region", c.region)
                    put("country", c.country)
                    put("lat", c.latitude)
                    put("lon", c.longitude)
                    put("isGps", c.isGps)
                }
            )
        }
        prefs.edit().putString(KEY_CITIES_JSON, arr.toString()).apply()
    }

    fun getActiveCity(): SavedCity {
        val cities = readSavedCities()
        val activeId = prefs.getString(KEY_ACTIVE_CITY_ID, null)
        return cities.firstOrNull { it.id == activeId } ?: cities.first()
    }

    fun setActiveCity(cityId: String) {
        prefs.edit().putString(KEY_ACTIVE_CITY_ID, cityId).apply()
    }

    fun addOrSelectCity(city: SavedCity): List<SavedCity> {
        val current = readSavedCities().toMutableList()
        val existingIdx = current.indexOfFirst { it.id == city.id || (city.isGps && it.isGps) }
        if (existingIdx >= 0) {
            current[existingIdx] = city
        } else {
            if (city.isGps) current.add(0, city) else current.add(city)
        }
        saveCities(current)
        setActiveCity(city.id)
        return current
    }

    fun removeCity(cityId: String): List<SavedCity> {
        val current = readSavedCities().toMutableList()
        if (current.size <= 1) return current
        current.removeAll { it.id == cityId }
        saveCities(current)
        if (prefs.getString(KEY_ACTIVE_CITY_ID, null) == cityId) {
            setActiveCity(current.first().id)
        }
        prefs.edit().remove(cacheKeyFor(cityId)).apply()
        return current
    }

    // Legacy compatibility helpers used by Countdown widget & FocusScreen
    fun saveManualCity(city: CitySearchResult) {
        addOrSelectCity(city.toSavedCity())
    }

    fun setUseGps(useGps: Boolean) {
        prefs.edit().putBoolean(KEY_USE_GPS, useGps).apply()
        if (useGps) {
            val existing = readSavedCities().firstOrNull { it.isGps }
            if (existing != null) {
                setActiveCity(existing.id)
            } else {
                addOrSelectCity(
                    SavedCity(
                        id = GPS_CITY_ID,
                        name = "موقعي الحالي",
                        region = "",
                        country = "",
                        latitude = 30.0444,
                        longitude = 31.2357,
                        isGps = true
                    )
                )
            }
        }
    }

    fun readCachedWeather(): WeatherSnapshot? {
        return readCachedReport(getActiveCity().id)?.toSnapshot()
    }

    fun readCachedReport(cityId: String = getActiveCity().id): FullWeatherReport? {
        val raw = prefs.getString(cacheKeyFor(cityId), null) ?: return null
        return try {
            deserializeReport(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    fun isCacheStale(
        cityId: String = getActiveCity().id,
        maxAgeMillis: Long = CACHE_TTL_MILLIS
    ): Boolean {
        val cached = readCachedReport(cityId) ?: return true
        return (System.currentTimeMillis() - cached.updatedAtMillis) > maxAgeMillis
    }

    suspend fun fetchWeatherIfNeeded(force: Boolean = false): WeatherSnapshot? {
        return fetchFullReport(getActiveCity(), force = force)?.toSnapshot()
    }

    fun readCityUtcOffsetSeconds(cityId: String): Int? {
        val key = "city_utc_offset_$cityId"
        return if (prefs.contains(key)) prefs.getInt(key, 0) else null
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchFullReport(
        city: SavedCity = getActiveCity(),
        force: Boolean = false,
        allowIpFallback: Boolean = true
    ): FullWeatherReport? = withContext(Dispatchers.IO) {
        val cached = readCachedReport(city.id)
        if (!force && cached != null && !isCacheStale(city.id)) {
            return@withContext cached
        }

        var targetCity = city
        if (city.isGps) {
            // Only update saved GPS city if real device GPS succeeds; NEVER overwrite with IP fallback when Location is off!
            val isAr = MiadPreferences.getInstance(context).readConfig().isArabic
            when (val res = LocationHelper.detectCurrentLocation(context, isAr, allowIpFallback = false)) {
                is LocationDetectionResult.Success -> {
                    if (!res.usedIpFallback) {
                        targetCity = city.copy(
                            name = res.cityName,
                            region = res.region,
                            country = res.country,
                            latitude = res.latitude,
                            longitude = res.longitude
                        )
                        addOrSelectCity(targetCity)
                    }
                }
                else -> Unit // Preserve last allocated GPS city untouched!
            }
        }

        try {
            val lat = targetCity.latitude
            val lon = targetCity.longitude
            val forecastUrl =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,dew_point_2m,is_day,weather_code,wind_speed_10m,wind_direction_10m,surface_pressure" +
                    "&minutely_15=precipitation" +
                    "&hourly=temperature_2m,precipitation_probability,weather_code,is_day,visibility,uv_index,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max" +
                    "&past_days=1&forecast_days=7&timezone=auto&timeformat=unixtime"
            val aqiUrl =
                "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon" +
                    "&current=us_aqi,dust,pm10,pm2_5,aerosol_optical_depth" +
                    "&hourly=dust,pm10,pm2_5,aerosol_optical_depth" +
                    "&forecast_days=2&timezone=auto&timeformat=unixtime"

            val (forecastRaw, aqiRaw) = kotlinx.coroutines.coroutineScope {
                val fJob = async { httpGet(forecastUrl) }
                val aJob = async {
                    try { httpGet(aqiUrl) } catch (_: Exception) { null }
                }
                fJob.await() to aJob.await()
            }
            if (forecastRaw == null) return@withContext cached

            val root = JSONObject(forecastRaw)
            val cityUtcOffset = if (root.has("utc_offset_seconds")) root.optInt("utc_offset_seconds", 0) else null
            if (cityUtcOffset != null) {
                prefs.edit().putInt("city_utc_offset_${targetCity.id}", cityUtcOffset).apply()
            }
            val current = root.getJSONObject("current")
            val nowMillis = System.currentTimeMillis()
            val tempC = current.getDouble("temperature_2m")
            val feelsC = current.optDouble("apparent_temperature", tempC)
            val humidity = current.optInt("relative_humidity_2m", 50)
            val dewPointC = optDoubleOrNull(current, "dew_point_2m")
            val isDay = current.optInt("is_day", 1) == 1
            val wmo = current.optInt("weather_code", 0)
            val windKmh = current.optDouble("wind_speed_10m", 0.0)
            val windDir = current.optInt("wind_direction_10m", 0)
            val pressureHpa = current.optDouble("surface_pressure", 1013.0)

            // Parse minutely_15 precipitation for the next 2 hours (8 slots from current 15-min window)
            val next2hRainMm = buildList {
                val m15 = root.optJSONObject("minutely_15")
                val mTimes = m15?.optJSONArray("time")
                val mPrecip = m15?.optJSONArray("precipitation")
                if (mTimes != null && mPrecip != null) {
                    val slotCutoff = nowMillis - 15L * 60L * 1000L
                    val count = minOf(mTimes.length(), mPrecip.length())
                    for (i in 0 until count) {
                        val epochMs = mTimes.optLong(i, 0L) * 1000L
                        if (epochMs > slotCutoff && size < 8) {
                            val mm = optArrayDoubleOrNull(mPrecip, i)?.coerceAtLeast(0.0) ?: 0.0
                            add(mm)
                        }
                    }
                }
            }

            // Parse hourly (next 24 hours from current hour; skips yesterday's prepended hours cleanly)
            val hourlyObj = root.getJSONObject("hourly")
            val hTimes = hourlyObj.getJSONArray("time")
            val hTemps = hourlyObj.getJSONArray("temperature_2m")
            val hPrecip = hourlyObj.getJSONArray("precipitation_probability")
            val hCodes = hourlyObj.getJSONArray("weather_code")
            val hIsDay = hourlyObj.getJSONArray("is_day")
            val hVis = hourlyObj.optJSONArray("visibility")
            val hUv = hourlyObj.optJSONArray("uv_index")
            val hWind = hourlyObj.optJSONArray("wind_speed_10m")

            val hourlyPoints = mutableListOf<HourlyForecastPoint>()
            var currentVisKm = 10.0
            var currentUv = 0.0
            val hourCutoff = nowMillis - 30L * 60L * 1000L
            for (i in 0 until hTimes.length()) {
                val epochMs = hTimes.getLong(i) * 1000L
                if (epochMs >= hourCutoff && hourlyPoints.size < 24) {
                    if (hourlyPoints.isEmpty()) {
                        currentVisKm = (hVis?.optDouble(i, 10000.0) ?: 10000.0) / 1000.0
                        currentUv = hUv?.optDouble(i, 0.0) ?: 0.0
                    }
                    hourlyPoints.add(
                        HourlyForecastPoint(
                            epochMillis = epochMs,
                            tempC = hTemps.optDouble(i, tempC),
                            precipProb = hPrecip.optInt(i, 0),
                            condition = WeatherCondition.fromWmoCode(hCodes.optInt(i, 0)),
                            isDay = hIsDay.optInt(i, 1) == 1,
                            windKmh = hWind?.optDouble(i, 0.0) ?: 0.0,
                            uvIndex = hUv?.optDouble(i, 0.0) ?: 0.0
                        )
                    )
                }
            }

            // Parse 7-day forecast: because &past_days=1 prepends yesterday at index 0,
            // slice daily arrays so today is ALWAYS index 0 for existing UI & widgets.
            val dailyObj = root.getJSONObject("daily")
            val dTimes = dailyObj.getJSONArray("time")
            val dCodes = dailyObj.getJSONArray("weather_code")
            val dMax = dailyObj.getJSONArray("temperature_2m_max")
            val dMin = dailyObj.getJSONArray("temperature_2m_min")
            val dSunrise = dailyObj.getJSONArray("sunrise")
            val dSunset = dailyObj.getJSONArray("sunset")
            val dPrecip = dailyObj.getJSONArray("precipitation_probability_max")
            val dUvMax = dailyObj.optJSONArray("uv_index_max")

            val currentSec = current.optLong("time", nowMillis / 1000L)
            val todayDailyIndex = when {
                dTimes.length() >= 2 && (dTimes.length() > 7 || dTimes.optLong(1, Long.MAX_VALUE) <= currentSec) -> 1
                else -> 0
            }
            val yesterdayMaxC = if (todayDailyIndex > 0) {
                optArrayDoubleOrNull(dMax, todayDailyIndex - 1)
            } else null

            val dailyPoints = mutableListOf<DailyForecastPoint>()
            for (i in todayDailyIndex until dTimes.length()) {
                dailyPoints.add(
                    DailyForecastPoint(
                        dateEpochMillis = dTimes.getLong(i) * 1000L,
                        minTempC = dMin.optDouble(i, tempC),
                        maxTempC = dMax.optDouble(i, tempC),
                        precipProb = dPrecip.optInt(i, 0),
                        condition = WeatherCondition.fromWmoCode(dCodes.optInt(i, 0)),
                        sunriseEpochMillis = dSunrise.optLong(i, 0L) * 1000L,
                        sunsetEpochMillis = dSunset.optLong(i, 0L) * 1000L
                    )
                )
            }

            val today = dailyPoints.firstOrNull()
            val yesterdayDeltaC = if (yesterdayMaxC != null && today != null) {
                (today.maxTempC - yesterdayMaxC).roundToInt()
            } else null
            if (currentUv <= 0.0 && isDay && dUvMax != null && dUvMax.length() > todayDailyIndex) {
                currentUv = dUvMax.optDouble(todayDailyIndex, 0.0)
            }

            // Parse Open-Meteo Air Quality (AQI + Dust / PM10 / PM2.5 / AOD + 24h clearing estimate)
            var aqiUs = -1
            var dustUgM3: Double? = null
            var pm10: Double? = null
            var pm25: Double? = null
            var aod: Double? = null
            var dustClearingLabel: String? = null
            try {
                if (!aqiRaw.isNullOrBlank()) {
                    val aqiRoot = JSONObject(aqiRaw)
                    val aqiCur = aqiRoot.optJSONObject("current")
                    if (aqiCur != null) {
                        aqiUs = aqiCur.optInt("us_aqi", -1)
                        dustUgM3 = optDoubleOrNull(aqiCur, "dust")
                        pm10 = optDoubleOrNull(aqiCur, "pm10")
                        pm25 = optDoubleOrNull(aqiCur, "pm2_5")
                        aod = optDoubleOrNull(aqiCur, "aerosol_optical_depth")
                    }
                    val isDustElevated = (dustUgM3 != null && dustUgM3 >= 40.0) ||
                        (pm10 != null && pm10 >= 50.0) ||
                        (aod != null && aod >= 0.6)
                    if (isDustElevated) {
                        val aqiOffsetSec = if (aqiRoot.has("utc_offset_seconds")) {
                            aqiRoot.optInt("utc_offset_seconds", cityUtcOffset ?: 0)
                        } else {
                            cityUtcOffset ?: 0
                        }
                        dustClearingLabel = computeDustClearingLabel(
                            aqiHourly = aqiRoot.optJSONObject("hourly"),
                            nowMillis = nowMillis,
                            utcOffsetSeconds = aqiOffsetSec
                        )
                    }
                }
            } catch (_: Exception) {
                // Keep defaults cleanly if air quality response is partial
            }

            val report = FullWeatherReport(
                cityId = targetCity.id,
                cityName = targetCity.name,
                temperatureC = tempC,
                feelsLikeC = feelsC,
                condition = WeatherCondition.fromWmoCode(wmo),
                isDay = isDay,
                humidity = humidity,
                windKmh = windKmh,
                windDirDeg = windDir,
                uvIndex = currentUv,
                visibilityKm = currentVisKm,
                pressureHpa = pressureHpa,
                aqiUs = aqiUs,
                sunriseEpochMillis = today?.sunriseEpochMillis ?: 0L,
                sunsetEpochMillis = today?.sunsetEpochMillis ?: 0L,
                todayMinC = today?.minTempC ?: tempC,
                todayMaxC = today?.maxTempC ?: tempC,
                hourly = hourlyPoints,
                daily = dailyPoints,
                updatedAtMillis = nowMillis,
                utcOffsetSeconds = cityUtcOffset,
                weatherCode = wmo,
                dustUgM3 = dustUgM3,
                pm10 = pm10,
                pm25 = pm25,
                aod = aod,
                dustClearingLabel = dustClearingLabel,
                yesterdayDeltaC = yesterdayDeltaC,
                dewPointC = dewPointC,
                next2hRainMm = next2hRainMm
            )

            prefs.edit()
                .putString(cacheKeyFor(targetCity.id), serializeReport(report).toString())
                .apply()

            report
        } catch (_: Exception) {
            cached
        }
    }

    suspend fun searchCities(query: String, isArabic: Boolean): List<CitySearchResult> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()
            try {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val lang = if (isArabic) "ar" else "en"
                val url =
                    "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=$lang&format=json"
                val body = httpGet(url) ?: return@withContext emptyList()
                val root = JSONObject(body)
                val results = root.optJSONArray("results") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until results.length()) {
                        val item = results.getJSONObject(i)
                        add(
                            CitySearchResult(
                                name = item.optString("name", ""),
                                region = item.optString("admin1", ""),
                                country = item.optString("country", ""),
                                latitude = item.optDouble("latitude", 0.0),
                                longitude = item.optDouble("longitude", 0.0)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

    fun getLastAlertTimestamp(key: String): Long = prefs.getLong("alert_ts_$key", 0L)

    fun setLastAlertTimestamp(key: String, ts: Long) {
        prefs.edit().putLong("alert_ts_$key", ts).apply()
    }

    private fun serializeReport(r: FullWeatherReport): JSONObject {
        val hArr = JSONArray()
        r.hourly.forEach { p ->
            hArr.put(
                JSONObject().apply {
                    put("t", p.epochMillis)
                    put("c", p.tempC)
                    put("p", p.precipProb)
                    put("w", p.condition.id)
                    put("d", p.isDay)
                    put("ws", p.windKmh)
                    put("uv", p.uvIndex)
                }
            )
        }
        val dArr = JSONArray()
        r.daily.forEach { d ->
            dArr.put(
                JSONObject().apply {
                    put("t", d.dateEpochMillis)
                    put("min", d.minTempC)
                    put("max", d.maxTempC)
                    put("p", d.precipProb)
                    put("w", d.condition.id)
                    put("sr", d.sunriseEpochMillis)
                    put("ss", d.sunsetEpochMillis)
                }
            )
        }
        return JSONObject().apply {
            put("cityId", r.cityId)
            put("cityName", r.cityName)
            put("temp", r.temperatureC)
            put("feels", r.feelsLikeC)
            put("cond", r.condition.id)
            put("isDay", r.isDay)
            put("hum", r.humidity)
            put("wind", r.windKmh)
            put("wdir", r.windDirDeg)
            put("uv", r.uvIndex)
            put("vis", r.visibilityKm)
            put("pres", r.pressureHpa)
            put("aqi", r.aqiUs)
            put("sr", r.sunriseEpochMillis)
            put("ss", r.sunsetEpochMillis)
            put("tmin", r.todayMinC)
            put("tmax", r.todayMaxC)
            put("hourly", hArr)
            put("daily", dArr)
            put("upd", r.updatedAtMillis)
            r.utcOffsetSeconds?.let { put("utcOff", it) }
            put("wmo", r.weatherCode)
            r.dustUgM3?.let { put("dust", it) }
            r.pm10?.let { put("pm10", it) }
            r.pm25?.let { put("pm25", it) }
            r.aod?.let { put("aod", it) }
            r.dustClearingLabel?.let { put("dustClear", it) }
            r.yesterdayDeltaC?.let { put("yDelta", it) }
            r.dewPointC?.let { put("dew", it) }
            if (r.next2hRainMm.isNotEmpty()) {
                val rArr = JSONArray()
                r.next2hRainMm.forEach { rArr.put(it) }
                put("rain2h", rArr)
            }
        }
    }

    private fun deserializeReport(o: JSONObject): FullWeatherReport {
        val hArr = o.optJSONArray("hourly") ?: JSONArray()
        val hourly = buildList {
            for (i in 0 until hArr.length()) {
                val p = hArr.getJSONObject(i)
                add(
                    HourlyForecastPoint(
                        epochMillis = p.getLong("t"),
                        tempC = p.getDouble("c"),
                        precipProb = p.optInt("p", 0),
                        condition = WeatherCondition.fromId(p.optString("w")),
                        isDay = p.optBoolean("d", true),
                        windKmh = p.optDouble("ws", 0.0),
                        uvIndex = p.optDouble("uv", 0.0)
                    )
                )
            }
        }
        val dArr = o.optJSONArray("daily") ?: JSONArray()
        val daily = buildList {
            for (i in 0 until dArr.length()) {
                val d = dArr.getJSONObject(i)
                add(
                    DailyForecastPoint(
                        dateEpochMillis = d.getLong("t"),
                        minTempC = d.getDouble("min"),
                        maxTempC = d.getDouble("max"),
                        precipProb = d.optInt("p", 0),
                        condition = WeatherCondition.fromId(d.optString("w")),
                        sunriseEpochMillis = d.optLong("sr", 0L),
                        sunsetEpochMillis = d.optLong("ss", 0L)
                    )
                )
            }
        }
        val rArr = o.optJSONArray("rain2h")
        val next2hRainMm = if (rArr != null) {
            buildList {
                for (i in 0 until rArr.length()) {
                    val v = optArrayDoubleOrNull(rArr, i)?.coerceAtLeast(0.0) ?: 0.0
                    add(v)
                }
            }
        } else {
            emptyList()
        }
        return FullWeatherReport(
            cityId = o.getString("cityId"),
            cityName = o.getString("cityName"),
            temperatureC = o.getDouble("temp"),
            feelsLikeC = o.optDouble("feels", o.getDouble("temp")),
            condition = WeatherCondition.fromId(o.optString("cond")),
            isDay = o.optBoolean("isDay", true),
            humidity = o.optInt("hum", 50),
            windKmh = o.optDouble("wind", 0.0),
            windDirDeg = o.optInt("wdir", 0),
            uvIndex = o.optDouble("uv", 0.0),
            visibilityKm = o.optDouble("vis", 10.0),
            pressureHpa = o.optDouble("pres", 1013.0),
            aqiUs = o.optInt("aqi", 32),
            sunriseEpochMillis = o.optLong("sr", 0L),
            sunsetEpochMillis = o.optLong("ss", 0L),
            todayMinC = o.optDouble("tmin", o.getDouble("temp")),
            todayMaxC = o.optDouble("tmax", o.getDouble("temp")),
            hourly = hourly,
            daily = daily,
            updatedAtMillis = o.optLong("upd", 0L),
            utcOffsetSeconds = if (o.has("utcOff") && !o.isNull("utcOff")) o.optInt("utcOff") else null,
            weatherCode = o.optInt("wmo", 0),
            dustUgM3 = optDoubleOrNull(o, "dust"),
            pm10 = optDoubleOrNull(o, "pm10"),
            pm25 = optDoubleOrNull(o, "pm25"),
            aod = optDoubleOrNull(o, "aod"),
            dustClearingLabel = if (o.has("dustClear") && !o.isNull("dustClear")) {
                o.optString("dustClear").takeIf { it.isNotBlank() }
            } else null,
            yesterdayDeltaC = if (o.has("yDelta") && !o.isNull("yDelta")) o.optInt("yDelta") else null,
            dewPointC = optDoubleOrNull(o, "dew"),
            next2hRainMm = next2hRainMm
        )
    }

    private fun optDoubleOrNull(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val v = obj.optDouble(key, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    private fun optArrayDoubleOrNull(arr: JSONArray?, index: Int): Double? {
        if (arr == null || index < 0 || index >= arr.length() || arr.isNull(index)) return null
        val v = arr.optDouble(index, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    private fun computeDustClearingLabel(
        aqiHourly: JSONObject?,
        nowMillis: Long,
        utcOffsetSeconds: Int
    ): String? {
        if (aqiHourly == null) return null
        val times = aqiHourly.optJSONArray("time") ?: return null
        val dusts = aqiHourly.optJSONArray("dust")
        val pm10s = aqiHourly.optJSONArray("pm10")
        val aods = aqiHourly.optJSONArray("aerosol_optical_depth")

        val startMs = nowMillis + 30L * 60L * 1000L
        val endMs = nowMillis + 24L * 3600L * 1000L
        var scannedFutureHours = 0

        for (i in 0 until times.length()) {
            val epochMs = times.optLong(i, 0L) * 1000L
            if (epochMs <= startMs || epochMs > endMs) continue
            val d = optArrayDoubleOrNull(dusts, i)
            val p10 = optArrayDoubleOrNull(pm10s, i)
            val a = optArrayDoubleOrNull(aods, i)
            if (d == null && p10 == null && a == null) continue
            scannedFutureHours++

            val dustClear = d == null || d < 40.0
            val pm10Clear = p10 == null || p10 < 50.0
            val aodClear = a == null || a < 0.6
            if (dustClear && pm10Clear && aodClear) {
                val cal = java.util.Calendar.getInstance(
                    java.util.SimpleTimeZone(utcOffsetSeconds * 1000, "CITY")
                ).apply { timeInMillis = epochMs }
                val hour24 = cal.get(java.util.Calendar.HOUR_OF_DAY)
                val hour12 = when {
                    hour24 == 0 -> 12
                    hour24 > 12 -> hour24 - 12
                    else -> hour24
                }
                val suffix = if (hour24 < 12) "ص" else "م"
                val hourAr = CountdownCalculator.applyNumeralStyle(
                    hour12.toString(),
                    NumeralStyle.ARABIC_INDIC
                )
                return "يصفو الجو قرابة $hourAr $suffix"
            }
        }
        return if (scannedFutureHours > 0) "يستمر الغبار خلال الـ ٢٤ ساعة القادمة" else null
    }

    private fun cacheKeyFor(cityId: String): String = "report_cache_$cityId"

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn?.disconnect()
        }
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(context: Context): Location? {
        return try {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                LocationManager.GPS_PROVIDER
            )
            providers.mapNotNull { provider ->
                try {
                    manager.getLastKnownLocation(provider)
                } catch (_: Exception) {
                    null
                }
            }.maxByOrNull { it.time }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeCity(context: Context, lat: Double, lon: Double): String {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()?.let { addr ->
                addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: ""
            } ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val PREFS_NAME = "miad_weather_prefs"
        const val GPS_CITY_ID = "gps_auto"
        const val DEFAULT_CITY_ID = "default_cairo"
        private const val KEY_CITIES_JSON = "saved_cities_json"
        private const val KEY_ACTIVE_CITY_ID = "active_city_id"
        private const val KEY_USE_GPS = "use_gps"
        private const val KEY_CITY_NAME = "city_name"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"

        private const val KEY_W_SYNC_THEME = "w_sync_theme"
        private const val KEY_W_THEME = "w_theme"
        private const val KEY_W_FINISH = "w_finish"
        private const val KEY_W_HAS_ACCENT = "w_has_accent"
        private const val KEY_W_ACCENT = "w_accent"
        private const val KEY_W_OPACITY = "w_opacity"
        private const val KEY_W_CORNER = "w_corner"
        private const val KEY_W_LAYOUT = "w_layout"
        private const val KEY_ALERT_RAIN = "w_alert_rain"
        private const val KEY_ALERT_EXTREME = "w_alert_extreme"
        private const val KEY_ALERT_MORNING = "w_alert_morning"

        private const val CACHE_TTL_MILLIS = 30L * 60L * 1000L

        fun hasLocationPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }

        @Volatile
        private var instance: WeatherRepository? = null

        fun getInstance(context: Context): WeatherRepository {
            return instance ?: synchronized(this) {
                instance ?: WeatherRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
