package app.miad.countdown.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.tan

data class RadarMapResult(
    val bitmap: Bitmap,
    val radarTimestampMillis: Long,
    val hasPrecipitationOverlay: Boolean
)

/**
 * Fetches a real live precipitation radar map centered on (lat, lon) by compositing
 * dark CartoDB basemap tiles with free zero-key RainViewer radar overlay tiles.
 */
object RadarRepository {

    suspend fun fetchRadarMap(
        latitude: Double,
        longitude: Double,
        accentColor: Int
    ): RadarMapResult? = withContext(Dispatchers.IO) {
        try {
            val zoom = 7
            val n = 1 shl zoom
            val latRad = latitude * PI / 180.0
            val exactX = ((longitude + 180.0) / 360.0) * n
            val exactY = (1.0 - asinh(tan(latRad)) / PI) / 2.0 * n
            val centerTileX = floor(exactX).toInt()
            val centerTileY = floor(exactY).toInt()

            // Query RainViewer for the latest live observed radar frame (`radar.past` only;
            // RainViewer discontinued free-tier `nowcast` frames on Jan 1, 2026 — imminent 2h rain
            // is handled via Open-Meteo `minutely_15=precipitation` in WeatherRepository).
            var radarHost = ""
            var radarPath = ""
            var radarTimeSec = System.currentTimeMillis() / 1000L
            try {
                val metaRaw = httpGetText("https://api.rainviewer.com/public/weather-maps.json")
                if (!metaRaw.isNullOrBlank()) {
                    val root = JSONObject(metaRaw)
                    radarHost = root.optString("host", "https://tilecache.rainviewer.com")
                    val past = root.optJSONObject("radar")?.optJSONArray("past")
                    if (past != null && past.length() > 0) {
                        val latest = past.optJSONObject(past.length() - 1)
                        if (latest != null) {
                            radarPath = latest.optString("path", "")
                            radarTimeSec = latest.optLong("time", radarTimeSec)
                        }
                    }
                }
            } catch (_: Exception) {
                // Basemap still renders cleanly even if radar API is momentarily unreachable
            }

            // Composite a 3×2 tile grid (768×512)
            val tileSize = 256
            val outW = tileSize * 3
            val outH = tileSize * 2
            val composed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(composed)
            canvas.drawColor(Color.parseColor("#0D111A"))

            val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 185 }
            var anyRadarTile = false

            data class TileSlot(val dx: Int, val dy: Int, val tx: Int, val ty: Int)
            val slots = buildList {
                for (dy in 0..1) {
                    for (dx in -1..1) {
                        val tx = ((centerTileX + dx) % n + n) % n
                        val ty = (centerTileY + dy).coerceIn(0, n - 1)
                        add(TileSlot(dx, dy, tx, ty))
                    }
                }
            }

            val fetched = coroutineScope {
                slots.map { slot ->
                    async(Dispatchers.IO) {
                        val baseUrl = "https://a.basemaps.cartocdn.com/dark_all/$zoom/${slot.tx}/${slot.ty}.png"
                        val baseBmp = httpGetBitmap(baseUrl)
                        val rBmp = if (radarHost.isNotBlank() && radarPath.isNotBlank()) {
                            val radarUrl = "$radarHost$radarPath/256/$zoom/${slot.tx}/${slot.ty}/2/1_1.png"
                            httpGetBitmap(radarUrl)
                        } else null
                        Triple(slot, baseBmp, rBmp)
                    }
                }.awaitAll()
            }

            fetched.forEach { (slot, baseBmp, rBmp) ->
                val destX = (slot.dx + 1) * tileSize.toFloat()
                val destY = slot.dy * tileSize.toFloat()
                if (baseBmp != null) {
                    canvas.drawBitmap(baseBmp, destX, destY, null)
                    baseBmp.recycle()
                }
                if (rBmp != null) {
                    canvas.drawBitmap(rBmp, destX, destY, radarPaint)
                    rBmp.recycle()
                    anyRadarTile = true
                }
            }

            // Draw glowing city marker at exact (lat, lon) pixel offset
            val pinX = ((exactX - (centerTileX - 1)) * tileSize).toFloat().coerceIn(24f, outW - 24f)
            val pinY = ((exactY - centerTileY) * tileSize).toFloat().coerceIn(24f, outH - 24f)

            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(80, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawCircle(pinX, pinY, 22f, haloPaint)
            canvas.drawCircle(pinX, pinY, 8f, dotPaint)
            canvas.drawCircle(pinX, pinY, 8f, ringPaint)

            RadarMapResult(
                bitmap = composed,
                radarTimestampMillis = radarTimeSec * 1000L,
                hasPrecipitationOverlay = anyRadarTile
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Quiet UI caption explaining that the live radar displays observed precipitation history
     * while imminent 2-hour rain is provided by Open-Meteo `minutely_15=precipitation`.
     */
    fun radarSourceCaption(isArabic: Boolean): String =
        if (isArabic) "رصد فعلي للساعات الماضية · توقعات الساعتين عبر Open-Meteo"
        else "Observed radar history · Next-2h rain forecast via Open-Meteo"

    /**
     * Fetches up to [maxFrames] RainViewer observed (`radar.past`) precipitation frames in parallel,
     * composited over a single shared CartoDB dark basemap for fast animated playback.
     *
     * Note: RainViewer discontinued free-tier `nowcast` frames on Jan 1, 2026. We intentionally
     * do not depend on `radar.nowcast`; imminent 2-hour rain timing is handled by Open-Meteo
     * `minutely_15=precipitation` (`WeatherSnapshot.next2hRainMm`).
     */
    suspend fun fetchAnimatedRadarFrames(
        latitude: Double,
        longitude: Double,
        accentColor: Int,
        maxFrames: Int = 6
    ): List<RadarMapResult> = withContext(Dispatchers.IO) {
        try {
            val zoom = 7
            val n = 1 shl zoom
            val latRad = latitude * PI / 180.0
            val exactX = ((longitude + 180.0) / 360.0) * n
            val exactY = (1.0 - asinh(tan(latRad)) / PI) / 2.0 * n
            val centerTileX = floor(exactX).toInt()
            val centerTileY = floor(exactY).toInt()

            data class FrameMeta(val path: String, val timeSec: Long)
            var radarHost = "https://tilecache.rainviewer.com"
            val frameMetas = mutableListOf<FrameMeta>()
            try {
                val metaRaw = httpGetText("https://api.rainviewer.com/public/weather-maps.json")
                if (!metaRaw.isNullOrBlank()) {
                    val root = JSONObject(metaRaw)
                    radarHost = root.optString("host", radarHost)
                    // Use observed `radar.past` frames only (free `nowcast` discontinued Jan 1, 2026;
                    // Open-Meteo `minutely_15` provides imminent next-2h precipitation).
                    val past = root.optJSONObject("radar")?.optJSONArray("past")
                    val pastList = mutableListOf<FrameMeta>()
                    if (past != null) {
                        for (i in 0 until past.length()) {
                            val obj = past.optJSONObject(i) ?: continue
                            val p = obj.optString("path", "")
                            val t = obj.optLong("time", 0L)
                            if (p.isNotBlank() && t > 0L) pastList.add(FrameMeta(p, t))
                        }
                    }
                    frameMetas.addAll(pastList.takeLast(maxFrames.coerceAtLeast(1)))
                }
            } catch (_: Exception) {
                // Fallback to basemap-only single frame below
            }

            val tileSize = 256
            val outW = tileSize * 3
            val outH = tileSize * 2

            data class TileSlot(val dx: Int, val dy: Int, val tx: Int, val ty: Int)
            val slots = buildList {
                for (dy in 0..1) {
                    for (dx in -1..1) {
                        val tx = ((centerTileX + dx) % n + n) % n
                        val ty = (centerTileY + dy).coerceIn(0, n - 1)
                        add(TileSlot(dx, dy, tx, ty))
                    }
                }
            }

            // 1. Fetch & composite shared basemap once in parallel
            val basemap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val baseCanvas = Canvas(basemap)
            baseCanvas.drawColor(Color.parseColor("#0D111A"))
            val baseTiles = coroutineScope {
                slots.map { slot ->
                    async(Dispatchers.IO) {
                        val baseUrl = "https://a.basemaps.cartocdn.com/dark_all/$zoom/${slot.tx}/${slot.ty}.png"
                        slot to httpGetBitmap(baseUrl)
                    }
                }.awaitAll()
            }
            baseTiles.forEach { (slot, bmp) ->
                if (bmp != null) {
                    baseCanvas.drawBitmap(bmp, (slot.dx + 1) * tileSize.toFloat(), slot.dy * tileSize.toFloat(), null)
                    bmp.recycle()
                }
            }

            val pinX = ((exactX - (centerTileX - 1)) * tileSize).toFloat().coerceIn(24f, outW - 24f)
            val pinY = ((exactY - centerTileY) * tileSize).toFloat().coerceIn(24f, outH - 24f)
            fun drawPin(c: Canvas) {
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(80, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                }
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                c.drawCircle(pinX, pinY, 22f, haloPaint)
                c.drawCircle(pinX, pinY, 8f, dotPaint)
                c.drawCircle(pinX, pinY, 8f, ringPaint)
            }

            if (frameMetas.isEmpty()) {
                drawPin(baseCanvas)
                return@withContext listOf(
                    RadarMapResult(
                        bitmap = basemap,
                        radarTimestampMillis = System.currentTimeMillis(),
                        hasPrecipitationOverlay = false
                    )
                )
            }

            // 2. Fetch all radar frames in parallel and composite over basemap copy
            val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 185 }
            val results = coroutineScope {
                frameMetas.map { meta ->
                    async(Dispatchers.IO) {
                        val tiles = slots.map { slot ->
                            async(Dispatchers.IO) {
                                val radarUrl = "$radarHost${meta.path}/256/$zoom/${slot.tx}/${slot.ty}/2/1_1.png"
                                slot to httpGetBitmap(radarUrl)
                            }
                        }.awaitAll()

                        val frameBmp = basemap.copy(Bitmap.Config.ARGB_8888, true)
                        val c = Canvas(frameBmp)
                        var hasOverlay = false
                        tiles.forEach { (slot, rBmp) ->
                            if (rBmp != null) {
                                c.drawBitmap(rBmp, (slot.dx + 1) * tileSize.toFloat(), slot.dy * tileSize.toFloat(), radarPaint)
                                rBmp.recycle()
                                hasOverlay = true
                            }
                        }
                        drawPin(c)
                        RadarMapResult(
                            bitmap = frameBmp,
                            radarTimestampMillis = meta.timeSec * 1000L,
                            hasPrecipitationOverlay = hasOverlay
                        )
                    }
                }.awaitAll()
            }
            basemap.recycle()
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun httpGetText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "MiadAndroidApp/6.0")
            }
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpGetBitmap(urlStr: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "MiadAndroidApp/6.0")
            }
            if (conn.responseCode in 200..299) BitmapFactory.decodeStream(conn.inputStream) else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
