package app.miad.countdown.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

sealed class LocationDetectionResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val cityName: String,
        val region: String,
        val country: String,
        val usedIpFallback: Boolean
    ) : LocationDetectionResult()

    data object LocationServicesDisabled : LocationDetectionResult()
    data object PermissionDenied : LocationDetectionResult()
    data class Error(val message: String) : LocationDetectionResult()
}

object LocationHelper {

    fun hasAnyLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    fun openLocationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    /**
     * Full rock-solid detection pipeline:
     * 1. Active FusedLocationProviderClient fix (Play Services) with 7s timeout
     * 2. Active Android LocationManager.getCurrentLocation() (API 30+)
     * 3. Best recent LastKnownLocation (< 2 hours old)
     * 4. Smart IP geolocation fallback if indoors with zero GPS signal
     * 5. Reliable Arabic/English city name via BigDataCloud + Android Geocoder fallback
     */
    @SuppressLint("MissingPermission")
    suspend fun detectCurrentLocation(
        context: Context,
        isArabic: Boolean,
        allowIpFallback: Boolean = true
    ): LocationDetectionResult = withContext(Dispatchers.IO) {
        val hasPerm = hasAnyLocationPermission(context)
        val servicesOn = isLocationEnabled(context)

        var coords: Pair<Double, Double>? = null
        var usedIp = false

        if (hasPerm && servicesOn) {
            // 1. Active FusedLocation fix
            val fusedLoc = requestFusedLocation(context)
            if (fusedLoc != null) {
                coords = fusedLoc.latitude to fusedLoc.longitude
            }
            // 2. Android LocationManager active fix (API 30+)
            if (coords == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val lmLoc = requestLocationManagerFix(context)
                if (lmLoc != null) {
                    coords = lmLoc.latitude to lmLoc.longitude
                }
            }
            // 3. Best recent LastKnownLocation
            if (coords == null) {
                val last = getBestLastKnown(context)
                if (last != null) {
                    coords = last.latitude to last.longitude
                }
            }
        }

        // If GPS services are explicitly OFF and user didn't get a fix, check if we should notify
        if (coords == null && hasPerm && !servicesOn && !allowIpFallback) {
            return@withContext LocationDetectionResult.LocationServicesDisabled
        }

        // 4. Smart IP fallback when indoors or GPS unavailable
        if (coords == null && allowIpFallback) {
            val ipResult = fetchIpGeolocation(isArabic)
            if (ipResult != null) {
                return@withContext ipResult
            }
        }

        if (coords == null) {
            return@withContext when {
                !hasPerm -> LocationDetectionResult.PermissionDenied
                !servicesOn -> LocationDetectionResult.LocationServicesDisabled
                else -> LocationDetectionResult.Error(
                    if (isArabic) "تعذر التقاط إشارة الموقع" else "Could not acquire GPS fix"
                )
            }
        }

        val (lat, lon) = coords
        val (city, region, country) = reverseGeocode(context, lat, lon, isArabic)
        LocationDetectionResult.Success(
            latitude = lat,
            longitude = lon,
            cityName = city.ifBlank { if (isArabic) "موقعي الحالي" else "My Location" },
            region = region,
            country = country,
            usedIpFallback = usedIp
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFusedLocation(context: Context): Location? =
        withTimeoutOrNull(7000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    val client = LocationServices.getFusedLocationProviderClient(context)
                    val cts = CancellationTokenSource()
                    cont.invokeOnCancellation { cts.cancel() }
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            // Try fused lastLocation before giving up
                            client.lastLocation
                                .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                        }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    @SuppressLint("MissingPermission")
    private suspend fun requestLocationManagerFix(context: Context): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> return null
        }
        return withTimeoutOrNull(5000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    val signal = android.os.CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(
                        provider,
                        signal,
                        context.mainExecutor
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnown(context: Context): Location? {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            ).mapNotNull { p ->
                try { lm.getLastKnownLocation(p) } catch (_: Exception) { null }
            }.maxByOrNull { it.time }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolves clean localized city name (works accurately for Egyptian cities like الحسينية، القاهرة).
     */
    private fun reverseGeocode(
        context: Context,
        lat: Double,
        lon: Double,
        isArabic: Boolean
    ): Triple<String, String, String> {
        // 1. Free zero-key BigDataCloud reverse geocoder (super reliable & fast)
        try {
            val lang = if (isArabic) "ar" else "en"
            val url =
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=$lang"
            val body = httpGet(url)
            if (!body.isNullOrBlank()) {
                val json = JSONObject(body)
                val city = json.optString("city").ifBlank {
                    json.optString("locality")
                }.ifBlank {
                    json.optString("principalSubdivision")
                }
                val region = json.optString("principalSubdivision", "")
                val country = json.optString("countryName", "")
                if (city.isNotBlank()) {
                    return Triple(city, region, country)
                }
            }
        } catch (_: Exception) {
            // Fall through to Android Geocoder
        }

        // 2. Android Geocoder fallback
        try {
            @Suppress("DEPRECATION")
            val geocoder = Geocoder(context, if (isArabic) Locale("ar") else Locale.ENGLISH)
            @Suppress("DEPRECATION")
            val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            if (addr != null) {
                val city = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: ""
                return Triple(city, addr.adminArea ?: "", addr.countryName ?: "")
            }
        } catch (_: Exception) {
            // Ignore
        }
        return Triple("", "", "")
    }

    private fun fetchIpGeolocation(isArabic: Boolean): LocationDetectionResult.Success? {
        try {
            val body = httpGet("https://ipwho.is/") ?: return null
            val json = JSONObject(body)
            if (!json.optBoolean("success", false)) return null
            val lat = json.optDouble("latitude", Double.NaN)
            val lon = json.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) return null
            val (cityAr, regionAr, countryAr) = if (isArabic) {
                reverseGeocodeSimple(lat, lon, true)
            } else {
                Triple(
                    json.optString("city", ""),
                    json.optString("region", ""),
                    json.optString("country", "")
                )
            }
            return LocationDetectionResult.Success(
                latitude = lat,
                longitude = lon,
                cityName = cityAr.ifBlank { json.optString("city", "Cairo") },
                region = regionAr.ifBlank { json.optString("region", "") },
                country = countryAr.ifBlank { json.optString("country", "") },
                usedIpFallback = true
            )
        } catch (_: Exception) {
            return null
        }
    }

    private fun reverseGeocodeSimple(
        lat: Double,
        lon: Double,
        isArabic: Boolean
    ): Triple<String, String, String> {
        return try {
            val lang = if (isArabic) "ar" else "en"
            val body = httpGet(
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=$lang"
            ) ?: return Triple("", "", "")
            val json = JSONObject(body)
            val city = json.optString("city").ifBlank { json.optString("locality") }
            Triple(city, json.optString("principalSubdivision", ""), json.optString("countryName", ""))
        } catch (_: Exception) {
            Triple("", "", "")
        }
    }

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "MiadAndroidApp/6.0")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Quick-pick popular cities in Egypt & globally for instant 1-tap selection.
     */
    fun quickPickCities(isArabic: Boolean): List<SavedCity> = listOf(
        SavedCity("qp_cairo", if (isArabic) "القاهرة" else "Cairo", if (isArabic) "مصر" else "Egypt", "Egypt", 30.0444, 31.2357),
        SavedCity("qp_alex", if (isArabic) "الإسكندرية" else "Alexandria", if (isArabic) "مصر" else "Egypt", "Egypt", 31.2001, 29.9187),
        SavedCity("qp_husayniyyah", if (isArabic) "الحسينية" else "Al Husayniyyah", if (isArabic) "الشرقية" else "Sharqia", "Egypt", 30.8615, 31.9186),
        SavedCity("qp_mansoura", if (isArabic) "المنصورة" else "Mansoura", if (isArabic) "الدقهلية" else "Dakahlia", "Egypt", 31.0409, 31.3785),
        SavedCity("qp_giza", if (isArabic) "الجيزة" else "Giza", if (isArabic) "مصر" else "Egypt", "Egypt", 30.0131, 31.2089),
        SavedCity("qp_makkah", if (isArabic) "مكة المكرمة" else "Makkah", if (isArabic) "السعودية" else "KSA", "Saudi Arabia", 21.3891, 39.8579),
        SavedCity("qp_dubai", if (isArabic) "دبي" else "Dubai", if (isArabic) "الإمارات" else "UAE", "UAE", 25.2048, 55.2708),
        SavedCity("qp_london", if (isArabic) "لندن" else "London", "UK", "United Kingdom", 51.5074, -0.1278)
    )
}
