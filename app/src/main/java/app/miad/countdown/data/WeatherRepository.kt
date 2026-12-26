package app.miad.countdown.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class WeatherRepository(private val context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readCachedWeather(): WeatherSnapshot? {
        if (!prefs.getBoolean(KEY_HAS_CACHE, false)) return null
        return WeatherSnapshot(
            temperatureC = prefs.getFloat(KEY_TEMP_C, 18f).toDouble(),
            condition = WeatherCondition.fromId(prefs.getString(KEY_CONDITION, WeatherCondition.CLEAR.id)),
            isDay = prefs.getBoolean(KEY_IS_DAY, true),
            cityName = prefs.getString(KEY_CITY_NAME, "") ?: "",
            updatedAtMillis = prefs.getLong(KEY_UPDATED_AT, 0L)
        )
    }

    fun readSavedCityName(): String = prefs.getString(KEY_CITY_NAME, "") ?: ""

    fun hasSavedLocation(): Boolean = prefs.getBoolean(KEY_HAS_LOCATION, false)

    fun saveManualCity(city: CitySearchResult) {
        prefs.edit()
            .putBoolean(KEY_HAS_LOCATION, true)
            .putBoolean(KEY_USE_GPS, false)
            .putString(KEY_CITY_NAME, city.name)
            .putFloat(KEY_LAT, city.latitude.toFloat())
            .putFloat(KEY_LON, city.longitude.toFloat())
            .putLong(KEY_UPDATED_AT, 0L) // Force refresh on next fetch
            .apply()
    }

    fun setUseGps(useGps: Boolean) {
        prefs.edit()
            .putBoolean(KEY_USE_GPS, useGps)
            .putLong(KEY_UPDATED_AT, 0L)
            .apply()
    }

    fun isUsingGps(): Boolean = prefs.getBoolean(KEY_USE_GPS, false)

    fun isCacheStale(maxAgeMillis: Long = CACHE_TTL_MILLIS): Boolean {
        val last = prefs.getLong(KEY_UPDATED_AT, 0L)
        return (System.currentTimeMillis() - last) > maxAgeMillis
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchWeatherIfNeeded(force: Boolean = false): WeatherSnapshot? =
        withContext(Dispatchers.IO) {
            val cached = readCachedWeather()
            if (!force && cached != null && !isCacheStale()) {
                return@withContext cached
            }

            var lat: Double? = null
            var lon: Double? = null
            var cityName = prefs.getString(KEY_CITY_NAME, "") ?: ""

            if (isUsingGps() && hasLocationPermission(context)) {
                val loc = getBestLastKnownLocation(context)
                if (loc != null) {
                    lat = loc.latitude
                    lon = loc.longitude
                    cityName = reverseGeocodeCity(context, lat, lon).ifBlank { cityName.ifBlank { "My Location" } }
                    prefs.edit()
                        .putBoolean(KEY_HAS_LOCATION, true)
                        .putFloat(KEY_LAT, lat.toFloat())
                        .putFloat(KEY_LON, lon.toFloat())
                        .putString(KEY_CITY_NAME, cityName)
                        .apply()
                }
            }

            if (lat == null || lon == null) {
                if (prefs.getBoolean(KEY_HAS_LOCATION, false)) {
                    lat = prefs.getFloat(KEY_LAT, 30.0444f).toDouble()
                    lon = prefs.getFloat(KEY_LON, 31.2357f).toDouble()
                } else {
                    // Default fallback (Cairo, Egypt) until user chooses GPS or searches a city
                    lat = 30.0444
                    lon = 31.2357
                    if (cityName.isBlank()) cityName = "Cairo"
                }
            }

            try {
                val endpoint =
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&timezone=auto"
                val json = httpGet(endpoint) ?: return@withContext cached
                val current = JSONObject(json).getJSONObject("current")
                val temp = current.getDouble("temperature_2m")
                val wmo = current.getInt("weather_code")
                val isDay = current.optInt("is_day", 1) == 1
                val condition = WeatherCondition.fromWmoCode(wmo)
                val now = System.currentTimeMillis()

                val fresh = WeatherSnapshot(
                    temperatureC = temp,
                    condition = condition,
                    isDay = isDay,
                    cityName = cityName,
                    updatedAtMillis = now
                )

                prefs.edit()
                    .putBoolean(KEY_HAS_CACHE, true)
                    .putFloat(KEY_TEMP_C, temp.toFloat())
                    .putString(KEY_CONDITION, condition.id)
                    .putBoolean(KEY_IS_DAY, isDay)
                    .putString(KEY_CITY_NAME, cityName)
                    .putLong(KEY_UPDATED_AT, now)
                    .apply()

                fresh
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

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val geocoder = Geocoder(context, Locale.getDefault())
                var city = ""
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()?.let { addr ->
                    city = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: ""
                }
                city
            } else {
                val geocoder = Geocoder(context, Locale.getDefault())
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()?.let { addr ->
                    addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: ""
                } ?: ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val PREFS_NAME = "miad_weather_prefs"
        private const val KEY_HAS_CACHE = "has_cache"
        private const val KEY_HAS_LOCATION = "has_location"
        private const val KEY_USE_GPS = "use_gps"
        private const val KEY_TEMP_C = "temp_c"
        private const val KEY_CONDITION = "condition"
        private const val KEY_IS_DAY = "is_day"
        private const val KEY_CITY_NAME = "city_name"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val KEY_UPDATED_AT = "updated_at"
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
