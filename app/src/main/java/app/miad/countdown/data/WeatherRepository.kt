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
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m,wind_direction_10m,surface_pressure" +
                    "&hourly=temperature_2m,precipitation_probability,weather_code,is_day,visibility,uv_index,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max" +
                    "&forecast_days=7&timezone=auto&timeformat=unixtime"
            val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=us_aqi"

            val (forecastRaw, aqiRaw) = kotlinx.coroutines.coroutineScope {
                val fJob = async { httpGet(forecastUrl) }
                val aJob = async {
                    try { httpGet(aqiUrl) } catch (_: Exception) { null }
                }
                fJob.await() to aJob.await()
            }
            if (forecastRaw == null) return@withContext cached

            val root = JSONObject(forecastRaw)
            if (root.has("utc_offset_seconds")) {
                prefs.edit().putInt("city_utc_offset_${targetCity.id}", root.optInt("utc_offset_seconds", 0)).apply()
            }
            val current = root.getJSONObject("current")
            val nowMillis = System.currentTimeMillis()
            val tempC = current.getDouble("temperature_2m")
            val feelsC = current.optDouble("apparent_temperature", tempC)
            val humidity = current.optInt("relative_humidity_2m", 50)
            val isDay = current.optInt("is_day", 1) == 1
            val wmo = current.optInt("weather_code", 0)
            val windKmh = current.optDouble("wind_speed_10m", 0.0)
            val windDir = current.optInt("wind_direction_10m", 0)
            val pressureHpa = current.optDouble("surface_pressure", 1013.0)

            // Parse hourly (next 24 hours from current hour)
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
                            tempC = hTemps.getDouble(i),
                            precipProb = hPrecip.optInt(i, 0),
                            condition = WeatherCondition.fromWmoCode(hCodes.optInt(i, 0)),
                            isDay = hIsDay.optInt(i, 1) == 1,
                            windKmh = hWind?.optDouble(i, 0.0) ?: 0.0,
                            uvIndex = hUv?.optDouble(i, 0.0) ?: 0.0
                        )
                    )
                }
            }

            // Parse 7-day forecast
            val dailyObj = root.getJSONObject("daily")
            val dTimes = dailyObj.getJSONArray("time")
            val dCodes = dailyObj.getJSONArray("weather_code")
            val dMax = dailyObj.getJSONArray("temperature_2m_max")
            val dMin = dailyObj.getJSONArray("temperature_2m_min")
            val dSunrise = dailyObj.getJSONArray("sunrise")
            val dSunset = dailyObj.getJSONArray("sunset")
            val dPrecip = dailyObj.getJSONArray("precipitation_probability_max")
            val dUvMax = dailyObj.optJSONArray("uv_index_max")

            val dailyPoints = mutableListOf<DailyForecastPoint>()
            for (i in 0 until dTimes.length()) {
                dailyPoints.add(
                    DailyForecastPoint(
                        dateEpochMillis = dTimes.getLong(i) * 1000L,
                        minTempC = dMin.getDouble(i),
                        maxTempC = dMax.getDouble(i),
                        precipProb = dPrecip.optInt(i, 0),
                        condition = WeatherCondition.fromWmoCode(dCodes.optInt(i, 0)),
                        sunriseEpochMillis = dSunrise.optLong(i, 0L) * 1000L,
                        sunsetEpochMillis = dSunset.optLong(i, 0L) * 1000L
                    )
                )
            }

            val today = dailyPoints.firstOrNull()
            if (currentUv <= 0.0 && isDay && dUvMax != null && dUvMax.length() > 0) {
                currentUv = dUvMax.optDouble(0, 0.0)
            }

            val aqiUs = try {
                if (!aqiRaw.isNullOrBlank()) {
                    JSONObject(aqiRaw).optJSONObject("current")?.optInt("us_aqi", -1) ?: -1
                } else -1
            } catch (_: Exception) {
                -1
            }
            val cityUtcOffset = if (root.has("utc_offset_seconds")) root.optInt("utc_offset_seconds", 0) else null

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
                utcOffsetSeconds = cityUtcOffset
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
            updatedAtMillis = o.optLong("upd", 0L)
        )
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
