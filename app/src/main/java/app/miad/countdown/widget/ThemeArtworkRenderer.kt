package app.miad.countdown.widget

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ResolvedThemePalette
import app.miad.countdown.data.SurfaceFinish
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.data.WidgetTheme
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object ThemeArtworkRenderer {

    enum class DayPhase { DAWN, DAY, SUNSET, NIGHT }

    fun currentDayPhase(nowMillis: Long = System.currentTimeMillis()): DayPhase {
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..7 -> DayPhase.DAWN
            in 8..16 -> DayPhase.DAY
            in 17..19 -> DayPhase.SUNSET
            else -> DayPhase.NIGHT
        }
    }

    /**
     * Adjusts top sky tint subtly for dawn / day / sunset / night when daylightAdaptive is enabled.
     */
    fun applyDaylightTint(
        baseColor: Int,
        isLight: Boolean,
        enabled: Boolean,
        phase: DayPhase
    ): Int {
        if (!enabled) return baseColor
        val tint = when (phase) {
            DayPhase.DAWN -> Color.parseColor("#FFB07C")
            DayPhase.DAY -> Color.parseColor("#7FC8FF")
            DayPhase.SUNSET -> Color.parseColor("#FF7A59")
            DayPhase.NIGHT -> Color.parseColor("#1D2E5E")
        }
        val strength = if (isLight) 0.10f else 0.16f
        return blend(baseColor, tint, strength)
    }

    fun drawSurfaceFinish(
        canvas: Canvas,
        rect: RectF,
        finish: SurfaceFinish,
        palette: ResolvedThemePalette,
        accent: Int,
        d: Float
    ) {
        when (finish) {
            SurfaceFinish.MATTE -> Unit
            SurfaceFinish.FROSTED_GLASS -> {
                val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, rect.width() * 0.55f, rect.height() * 0.72f,
                        Color.argb(if (palette.isLight) 70 else 28, 255, 255, 255),
                        Color.argb(0, 255, 255, 255),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, sheen)
            }
            SurfaceFinish.SOFT_GLOW -> {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    val cx = rect.width() * 0.25f
                    val cy = rect.height() * 0.20f
                    val r = rect.width().coerceAtLeast(rect.height()) * 0.78f
                    shader = RadialGradient(
                        cx, cy, r,
                        intArrayOf(
                            withAlpha(accent, if (palette.isLight) 42 else 62),
                            withAlpha(accent, 0)
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, glow)
            }
            SurfaceFinish.DOT_GRID -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(palette.primaryText, if (palette.isLight) 20 else 24)
                }
                val step = 16f * d
                var y = step
                while (y < rect.height()) {
                    var x = step
                    while (x < rect.width()) {
                        canvas.drawCircle(x, y, 0.9f * d, dotPaint)
                        x += step
                    }
                    y += step
                }
            }
        }
    }

    /**
     * Draws subtle, gallery-grade living vector artwork tied to both countdown progress (0..1)
     * and the current time of day.
     */
    fun drawLivingMotif(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        progress: Float,
        d: Float,
        animPhase: Float = 0f,
        nowMillis: Long = System.currentTimeMillis(),
        weather: WeatherSnapshot? = null
    ) {
        val p = progress.coerceIn(0f, 1f)
        val dayPhase = currentDayPhase(nowMillis)
        when (config.theme) {
            WidgetTheme.MOONLIT_NIGHT -> drawMoonlitArtwork(canvas, rect, accent, palette, p, d, animPhase)
            WidgetTheme.NATURE -> drawNatureArtwork(canvas, rect, accent, p, d, animPhase)
            WidgetTheme.TACTICAL -> drawTacticalArtwork(canvas, rect, accent, p, d, animPhase)
            WidgetTheme.JAPANESE_ZEN -> drawZenArtwork(canvas, rect, accent, palette, p, d, animPhase)
            WidgetTheme.DESERT_DUNES -> drawDesertArtwork(canvas, rect, accent, p, d, dayPhase)
            WidgetTheme.DEEP_OCEAN -> drawOceanArtwork(canvas, rect, accent, p, d, animPhase)
            else -> Unit
        }
        if (config.showWeather && weather != null) {
            drawWeatherAtmosphere(canvas, rect, weather, palette, d, animPhase)
        }
    }

    private fun drawWeatherAtmosphere(
        canvas: Canvas,
        rect: RectF,
        weather: WeatherSnapshot,
        palette: ResolvedThemePalette,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        when (weather.condition) {
            WeatherCondition.RAIN, WeatherCondition.STORM -> {
                val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(
                        if (palette.isLight) Color.parseColor("#3B5B82") else Color.parseColor("#BFD8FF"),
                        if (weather.condition == WeatherCondition.STORM) 85 else 62
                    )
                    strokeWidth = 1.15f * d
                    strokeCap = Paint.Cap.ROUND
                }
                val count = if (weather.condition == WeatherCondition.STORM) 22 else 14
                for (i in 0 until count) {
                    val baseX = ((i * 0.173f) % 1f) * w
                    val fallOffset = ((animPhase * 1.8f + i * 0.21f) % 1f)
                    val y1 = fallOffset * (h + 24f * d) - 12f * d
                    val x1 = baseX - fallOffset * 14f * d
                    canvas.drawLine(x1, y1, x1 - 4f * d, y1 + 12f * d, dropPaint)
                }
            }
            WeatherCondition.SNOW -> {
                val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(palette.primaryText, 110)
                }
                for (i in 0 until 16) {
                    val fall = ((animPhase + i * 0.137f) % 1f)
                    val x = ((i * 0.193f) % 1f) * w + sin(fall * 2f * PI + i).toFloat() * 6f * d
                    val y = fall * h
                    canvas.drawCircle(x, y, (1.1f + (i % 3) * 0.5f) * d, flakePaint)
                }
            }
            WeatherCondition.PARTLY_CLOUDY, WeatherCondition.CLOUDY -> {
                val cloudAlpha = if (weather.condition == WeatherCondition.CLOUDY) 28 else 18
                val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(if (palette.isLight) Color.WHITE else Color.parseColor("#DCE8FF"), cloudAlpha)
                }
                val drift = sin(animPhase * 2f * PI).toFloat() * 10f * d
                canvas.drawOval(RectF(w * 0.08f + drift, h * 0.10f, w * 0.44f + drift, h * 0.28f), cloudPaint)
                canvas.drawOval(RectF(w * 0.52f - drift, h * 0.14f, w * 0.90f - drift, h * 0.34f), cloudPaint)
            }
            WeatherCondition.FOG -> {
                val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0..2) {
                    val y = h * (0.34f + i * 0.22f)
                    fogPaint.shader = LinearGradient(
                        0f, y - 16f * d, 0f, y + 16f * d,
                        intArrayOf(
                            withAlpha(palette.primaryText, 0),
                            withAlpha(palette.primaryText, 18),
                            withAlpha(palette.primaryText, 0)
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, y - 16f * d, w, y + 16f * d, fogPaint)
                }
            }
            WeatherCondition.CLEAR -> Unit
        }
    }

    private fun drawMoonlitArtwork(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        palette: ResolvedThemePalette,
        progress: Float,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        // Starfield that softly brightens with animPhase
        val stars = listOf(
            0.14f to 0.24f, 0.28f to 0.16f, 0.44f to 0.28f, 0.62f to 0.14f,
            0.78f to 0.24f, 0.22f to 0.56f, 0.54f to 0.48f, 0.86f to 0.58f
        )
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        stars.forEachIndexed { idx, (px, py) ->
            val twinkle = 0.55f + 0.45f * sin(animPhase * 2f * PI + idx * 1.3).toFloat()
            starPaint.color = withAlpha(palette.motifColor, (twinkle * 115).toInt())
            canvas.drawCircle(w * px, h * py, (0.9f + (idx % 2) * 0.55f) * d, starPaint)
        }

        // Evolving crescent -> full moon tucked softly in top-center-left
        val moonCx = w * (0.20f + progress * 0.60f)
        val moonCy = h * (0.32f - sin(progress * PI).toFloat() * 0.12f)
        val moonR = (16f * d).coerceAtMost(h * 0.14f)

        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                moonCx, moonCy, moonR * 3.2f,
                intArrayOf(withAlpha(accent, 44), withAlpha(accent, 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(moonCx, moonCy, moonR * 3.2f, halo)

        val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(palette.motifColor, 58)
        }
        canvas.drawCircle(moonCx, moonCy, moonR, moonPaint)

        // Bite out crescent shadow when progress < 0.95
        if (progress < 0.95f) {
            val biteOffset = moonR * (0.55f + (1f - progress) * 0.65f)
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(palette.bgTop, 200)
            }
            canvas.drawCircle(moonCx + biteOffset * 0.5f, moonCy - moonR * 0.12f, moonR * 0.88f, shadowPaint)
        }
    }

    private fun drawNatureArtwork(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        progress: Float,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        // Rising calm sun glow behind the hills
        val sunY = h * (0.95f - progress * 0.55f)
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, sunY, h * 0.62f,
                intArrayOf(withAlpha(accent, 52), withAlpha(accent, 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, sunPaint)

        // Layered organic rolling hills
        val drift = sin(animPhase * 2f * PI).toFloat() * 4f * d
        val hill1 = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.72f)
            cubicTo(w * 0.28f + drift, h * 0.56f, w * 0.62f, h * 0.82f, w, h * 0.66f)
            lineTo(w, h)
            close()
        }
        canvas.drawPath(hill1, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, 22)
        })

        val hill2 = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.82f)
            cubicTo(w * 0.36f, h * 0.90f, w * 0.66f - drift, h * 0.68f, w, h * 0.80f)
            lineTo(w, h)
            close()
        }
        canvas.drawPath(hill2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, 34)
        })
    }

    private fun drawTacticalArtwork(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        progress: Float,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        // Crisp tactical corner reticle brackets
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, 95)
            style = Paint.Style.STROKE
            strokeWidth = 1.25f * d
        }
        val m = 12f * d
        val len = 10f * d
        // Top-left
        canvas.drawLine(m, m, m + len, m, stroke)
        canvas.drawLine(m, m, m, m + len, stroke)
        // Top-right
        canvas.drawLine(w - m, m, w - m - len, m, stroke)
        canvas.drawLine(w - m, m, w - m, m + len, stroke)
        // Bottom-left
        canvas.drawLine(m, h - m, m + len, h - m, stroke)
        canvas.drawLine(m, h - m, m, h - m - len, stroke)
        // Bottom-right
        canvas.drawLine(w - m, h - m, w - m - len, h - m, stroke)
        canvas.drawLine(w - m, h - m, w - m, h - m - len, stroke)

        // Subtle radar rings anchored in bottom-center
        val rx = w * 0.5f
        val ry = h * 0.92f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f * d
            color = withAlpha(accent, 28)
        }
        canvas.drawCircle(rx, ry, h * 0.36f, ringPaint)
        canvas.drawCircle(rx, ry, h * 0.62f, ringPaint)
        canvas.drawCircle(rx, ry, h * 0.88f, ringPaint)

        // Rotating sweep arm
        val angle = (-150.0 + progress * 120.0 + animPhase * 360.0) * PI / 180.0
        val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, 42)
            strokeWidth = 1.4f * d
        }
        canvas.drawLine(
            rx,
            ry,
            rx + cos(angle).toFloat() * h * 0.88f,
            ry + sin(angle).toFloat() * h * 0.88f,
            sweepPaint
        )
    }

    private fun drawZenArtwork(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        palette: ResolvedThemePalette,
        progress: Float,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        // Rising minimalist sun disc ascending with countdown progress
        val sunR = (minOf(w, h) * 0.25f).coerceAtLeast(24f * d)
        val sunCx = w * 0.5f
        val sunCy = h * (0.72f - progress * 0.32f) + sin(animPhase * 2f * PI).toFloat() * 2f * d
        canvas.drawCircle(sunCx, sunCy, sunR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, if (palette.isLight) 40 else 50)
        })

        // Delicate ink horizon lines
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(palette.primaryText, 24)
            strokeWidth = 1f * d
        }
        canvas.drawLine(w * 0.14f, h * 0.72f, w * 0.86f, h * 0.72f, ink)
        canvas.drawLine(w * 0.28f, h * 0.78f, w * 0.72f, h * 0.78f, ink)
    }

    private fun drawDesertArtwork(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        progress: Float,
        d: Float,
        dayPhase: DayPhase
    ) {
        val w = rect.width()
        val h = rect.height()
        // Sun arcing gently across desert sky
        val sunX = w * (0.18f + progress * 0.64f)
        val sunY = h * (0.48f - sin(progress * PI).toFloat() * 0.24f)
        val sunAlpha = if (dayPhase == DayPhase.NIGHT) 38 else 64
        canvas.drawCircle(sunX, sunY, 20f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, sunAlpha)
        })

        // Sweeping dune silhouettes
        val dune1 = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.74f)
            quadTo(w * 0.32f, h * 0.56f, w * 0.65f, h * 0.76f)
            quadTo(w * 0.85f, h * 0.86f, w, h * 0.70f)
            lineTo(w, h)
            close()
        }
        canvas.drawPath(dune1, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, 26)
        })

        val dune2 = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.86f)
            quadTo(w * 0.45f, h * 0.68f, w, h * 0.84f)
            lineTo(w, h)
            close()
        }
        canvas.drawPath(dune2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, 40)
        })
    }

    private fun drawOceanArtwork(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        progress: Float,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        // Tide slowly rises as Feb 1 approaches!
        val tideBase = h * (0.82f - progress * 0.28f)
        val phaseShift = animPhase * 2f * PI.toFloat()

        for (layer in 0..1) {
            val path = Path()
            val amp = (5f + layer * 2.5f) * d
            val yOffset = layer * 10f * d
            path.moveTo(0f, h)
            path.lineTo(0f, tideBase + yOffset)
            val steps = 20
            for (i in 0..steps) {
                val x = (w / steps) * i
                val wave = sin((i.toFloat() / steps) * 2f * PI + phaseShift + layer * 1.4f).toFloat() * amp
                path.lineTo(x, tideBase + yOffset + wave)
            }
            path.lineTo(w, h)
            path.close()
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(accent, if (layer == 0) 24 else 38)
            })
        }
    }

    fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    fun blend(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
