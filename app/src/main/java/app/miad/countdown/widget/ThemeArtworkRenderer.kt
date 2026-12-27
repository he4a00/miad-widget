package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.DrawableRes
import app.miad.countdown.R
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ResolvedThemePalette
import app.miad.countdown.data.SurfaceFinish
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.data.WidgetTheme
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.sin

object ThemeArtworkRenderer {

    enum class DayPhase { DAWN, DAY, SUNSET, NIGHT }

    private val bitmapCache = ConcurrentHashMap<Int, Bitmap>()

    fun currentDayPhase(
        nowMillis: Long = System.currentTimeMillis(),
        context: Context? = null
    ): DayPhase {
        if (context != null) {
            try {
                val schedule = app.miad.countdown.data.PrayerEngine.computeForContext(context, nowMillis)
                val fajr = schedule.entryFor(app.miad.countdown.data.PrayerName.FAJR)?.epochMillis
                val sunrise = schedule.entryFor(app.miad.countdown.data.PrayerName.SUNRISE)?.epochMillis
                val maghrib = schedule.entryFor(app.miad.countdown.data.PrayerName.MAGHRIB)?.epochMillis
                val isha = schedule.entryFor(app.miad.countdown.data.PrayerName.ISHA)?.epochMillis
                if (fajr != null && sunrise != null && maghrib != null && isha != null) {
                    return when {
                        nowMillis in fajr until (sunrise + 45L * 60_000L) -> DayPhase.DAWN
                        nowMillis in (sunrise + 45L * 60_000L) until (maghrib - 45L * 60_000L) -> DayPhase.DAY
                        nowMillis in (maghrib - 45L * 60_000L) until isha -> DayPhase.SUNSET
                        else -> DayPhase.NIGHT
                    }
                }
            } catch (_: Exception) {
                // Fall back to clock hours
            }
        }
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..7 -> DayPhase.DAWN
            in 8..16 -> DayPhase.DAY
            in 17..19 -> DayPhase.SUNSET
            else -> DayPhase.NIGHT
        }
    }

    fun isCurrentlyDay(
        nowMillis: Long = System.currentTimeMillis(),
        weather: WeatherSnapshot? = null,
        context: Context? = null
    ): Boolean {
        if (weather != null) return weather.isDay
        if (context != null) {
            val phase = currentDayPhase(nowMillis, context)
            return phase == DayPhase.DAWN || phase == DayPhase.DAY
        }
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return hour in 6..18
    }

    /**
     * Maps the 6 Living Thematic Worlds to their bespoke Nano Banana Day & Night paintings.
     */
    @DrawableRes
    fun paintingResFor(theme: WidgetTheme, isDay: Boolean): Int? = when (theme) {
        WidgetTheme.MOONLIT_NIGHT -> if (isDay) R.drawable.art_moonlit_day else R.drawable.art_moonlit_night
        WidgetTheme.NATURE -> if (isDay) R.drawable.art_nature_day else R.drawable.art_nature_night
        WidgetTheme.TACTICAL -> if (isDay) R.drawable.art_tactical_day else R.drawable.art_tactical_night
        WidgetTheme.JAPANESE_ZEN -> if (isDay) R.drawable.art_zen_day else R.drawable.art_zen_night
        WidgetTheme.DESERT_DUNES -> if (isDay) R.drawable.art_desert_day else R.drawable.art_desert_night
        WidgetTheme.DEEP_OCEAN -> if (isDay) R.drawable.art_ocean_day else R.drawable.art_ocean_night
        else -> null
    }

    fun loadCachedBitmap(context: Context, @DrawableRes resId: Int): Bitmap? {
        bitmapCache[resId]?.let { if (!it.isRecycled) return it }
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(context.resources, resId, opts)
            if (decoded != null) {
                bitmapCache[resId] = decoded
            }
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun drawWeatherIcon(
        context: Context,
        canvas: Canvas,
        condition: WeatherCondition,
        isDay: Boolean,
        dest: RectF
    ) {
        val bmp = loadCachedBitmap(context, condition.iconResId(isDay)) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bmp, null, dest, paint)
    }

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
                        Color.argb(if (palette.isLight) 66 else 26, 255, 255, 255),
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
                            withAlpha(accent, if (palette.isLight) 40 else 58),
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
     * Renders bespoke Nano Banana Day/Night scenic paintings with a smart auto-scrim
     * for razor-sharp typography, plus gentle animated atmospheric weather particles.
     */
    fun drawLivingMotif(
        context: Context,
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
        val isDayNow = if (config.daylightAdaptive) {
            isCurrentlyDay(nowMillis, weather)
        } else {
            palette.isLight
        }

        // 1. Custom User Photo Backdrop (takes priority over theme painting when set)
        val persRepo = app.miad.countdown.data.PersonalizationRepository.getInstance(context)
        val persConfig = persRepo.readConfig()
        val customBmp = if (persConfig.hasCustomBackdrop) {
            persRepo.loadCustomBackdropBitmap(persConfig.customBackdropSoftBlur)
        } else null

        if (customBmp != null) {
            val artAlpha = (config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
            drawCenterCrop(canvas, customBmp, rect, artAlpha)
            val scrimBase = if (palette.isLight) Color.parseColor("#F5F1E8") else Color.parseColor("#080A12")
            val scrimAlpha = (persConfig.customBackdropScrim.coerceIn(0.10f, 0.85f) * 255).toInt()
            canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(scrimBase, scrimAlpha) })
        } else {
            // 1b. Draw the bespoke Nano Banana cinematic painting (center-cropped cleanly)
            val artRes = paintingResFor(config.theme, isDayNow)
            if (artRes != null && config.artVisibility > 0.02f) {
                val bmp = loadCachedBitmap(context, artRes)
                if (bmp != null) {
                    val artAlpha = (config.artVisibility.coerceIn(0f, 1f) * config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
                    drawCenterCrop(canvas, bmp, rect, artAlpha)

                    // 2. Smart cinematic auto-scrim so typography stays crisp & effortless to read
                    val scrimColor = if (palette.isLight && isDayNow) {
                        Color.parseColor("#F5F1E8")
                    } else {
                        Color.parseColor("#0A0D16")
                    }
                    val scrimTopAlpha = if (palette.isLight && isDayNow) 140 else 155
                    val scrimMidAlpha = if (palette.isLight && isDayNow) 105 else 118
                    val scrimBotAlpha = if (palette.isLight && isDayNow) 150 else 172

                    canvas.drawRect(
                        rect,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = LinearGradient(
                                0f, rect.top, 0f, rect.bottom,
                                intArrayOf(
                                    withAlpha(scrimColor, scrimTopAlpha),
                                    withAlpha(scrimColor, scrimMidAlpha),
                                    withAlpha(scrimColor, scrimBotAlpha)
                                ),
                                floatArrayOf(0f, 0.5f, 1f),
                                Shader.TileMode.CLAMP
                            )
                        }
                    )
                }
            }
        }

        // 3. Subtle living ambient sparkles/fireflies for atmospheric depth
        if (animPhase > 0f && (!isDayNow || config.theme == WidgetTheme.NATURE)) {
            drawAmbientParticles(canvas, rect, accent, palette, d, animPhase)
        }

        // 4. Real weather atmosphere particles (rain, storm, snow, clouds, fog)
        if (config.showWeather && weather != null) {
            drawWeatherAtmosphere(canvas, rect, weather, palette, d, animPhase)
        }
    }

    /**
     * Signature v7.0 Gallery / Magazine Split surface for Home Screen widgets:
     * - Clean matte base across the card
     * - Nano Banana Day/Night painting occupies ~52% on one side completely unobstructed
     * - Silky multi-stop horizontal gradient dissolve melts the painting seamlessly into
     *   the pure matte editorial typography panel (zero text colliding with busy art!)
     */
    fun drawGallerySplitSurface(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        artOnLeft: Boolean,
        d: Float,
        weather: WeatherSnapshot? = null,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val alphaInt = (config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
        val phase = currentDayPhase(nowMillis)
        val topColor = applyDaylightTint(palette.bgTop, palette.isLight, config.daylightAdaptive, phase)
        val matteBase = palette.bgBottom

        // 1. Clean matte editorial base
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, rect.height(),
                    withAlpha(topColor, alphaInt),
                    withAlpha(matteBase, alphaInt),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2. Custom User Photo Backdrop (spans full widget cleanly with blur + contrast scrim)
        val persRepo = app.miad.countdown.data.PersonalizationRepository.getInstance(context)
        val persConfig = persRepo.readConfig()
        val customBmp = if (persConfig.hasCustomBackdrop) {
            persRepo.loadCustomBackdropBitmap(persConfig.customBackdropSoftBlur)
        } else null

        if (customBmp != null) {
            drawCenterCrop(canvas, customBmp, rect, alphaInt)
            val scrimBase = if (palette.isLight) Color.parseColor("#F5F1E8") else Color.parseColor("#080A12")
            val scrimAlpha = (persConfig.customBackdropScrim.coerceIn(0.10f, 0.85f) * alphaInt).toInt()
            canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(scrimBase, scrimAlpha) })
        } else {
            // 2b. Unobstructed Nano Banana Painting on one side
            val isDayNow = if (config.daylightAdaptive) isCurrentlyDay(nowMillis, weather) else palette.isLight
            val artRes = paintingResFor(config.theme, isDayNow)

            if (artRes != null && config.artVisibility > 0.02f) {
                val bmp = loadCachedBitmap(context, artRes)
                if (bmp != null) {
                    val artAlpha = (config.artVisibility.coerceIn(0f, 1f) * (alphaInt / 255f) * 255).toInt()
                    val artWidth = rect.width() * 0.56f
                    val artRect = if (artOnLeft) {
                        RectF(rect.left, rect.top, rect.left + artWidth, rect.bottom)
                    } else {
                        RectF(rect.right - artWidth, rect.top, rect.right, rect.bottom)
                    }
                    drawCenterCrop(canvas, bmp, artRect, artAlpha)

                    // 3. Soft-edge horizontal gradient dissolve into matte typography panel
                    val solidMatte = withAlpha(matteBase, alphaInt)
                    val clearMatte = withAlpha(matteBase, 0)
                    val midMatte = withAlpha(matteBase, (alphaInt * 0.68f).toInt())
                    val dissolveShader = if (artOnLeft) {
                        LinearGradient(
                            rect.left + rect.width() * 0.24f, 0f,
                            rect.left + rect.width() * 0.57f, 0f,
                            intArrayOf(clearMatte, midMatte, solidMatte),
                            floatArrayOf(0f, 0.58f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    } else {
                        LinearGradient(
                            rect.right - rect.width() * 0.24f, 0f,
                            rect.right - rect.width() * 0.57f, 0f,
                            intArrayOf(clearMatte, midMatte, solidMatte),
                            floatArrayOf(0f, 0.58f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = dissolveShader })
                }
            } else {
                // Subtle atmospheric aura on the art side for non-painting matte themes
                val cx = if (artOnLeft) rect.width() * 0.16f else rect.width() * 0.84f
                canvas.drawRect(
                    rect,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            cx, rect.centerY(), rect.width() * 0.45f,
                            intArrayOf(withAlpha(accent, if (palette.isLight) 32 else 40), withAlpha(accent, 0)),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                )
            }
        }

        // 4. Optional subtle finish sheen (excluding noisy dots over art)
        if (config.surfaceFinish == SurfaceFinish.FROSTED_GLASS) {
            drawSurfaceFinish(canvas, rect, SurfaceFinish.FROSTED_GLASS, palette, accent, d)
        }
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dest: RectF, alpha: Int) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val dw = dest.width()
        val dh = dest.height()
        val srcRatio = bw / bh
        val dstRatio = dw / dh

        val src = if (srcRatio > dstRatio) {
            val scaledW = bh * dstRatio
            val left = ((bw - scaledW) / 2f).toInt()
            Rect(left, 0, (left + scaledW).toInt(), bmp.height)
        } else {
            val scaledH = bw / dstRatio
            val top = ((bh - scaledH) / 2f).toInt()
            Rect(0, top, bmp.width, (top + scaledH).toInt())
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
        }
        canvas.drawBitmap(bmp, src, dest, paint)
    }

    private fun drawAmbientParticles(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        palette: ResolvedThemePalette,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val pts = listOf(
            0.14f to 0.22f, 0.32f to 0.16f, 0.68f to 0.24f,
            0.84f to 0.32f, 0.22f to 0.72f, 0.76f to 0.68f,
            0.48f to 0.14f, 0.56f to 0.78f
        )
        pts.forEachIndexed { idx, (px, py) ->
            val pulse = 0.35f + 0.65f * sin(animPhase * 2f * PI + idx * 1.1).toFloat()
            val driftY = sin(animPhase * 2f * PI + idx * 0.7).toFloat() * 6f * d
            paint.color = withAlpha(
                if (idx % 2 == 0) accent else palette.primaryText,
                (pulse * 125).toInt()
            )
            canvas.drawCircle(w * px, h * py + driftY, (1.1f + (idx % 2) * 0.7f) * d, paint)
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
                        if (palette.isLight) Color.parseColor("#3B5B82") else Color.parseColor("#CFE2FF"),
                        if (weather.condition == WeatherCondition.STORM) 95 else 68
                    )
                    strokeWidth = 1.15f * d
                    strokeCap = Paint.Cap.ROUND
                }
                val count = if (weather.condition == WeatherCondition.STORM) 22 else 14
                for (i in 0 until count) {
                    val baseX = ((i * 0.173f) % 1f) * w
                    val fallOffset = ((animPhase * 2.1f + i * 0.21f) % 1f)
                    val y1 = fallOffset * (h + 24f * d) - 12f * d
                    val x1 = baseX - fallOffset * 16f * d
                    canvas.drawLine(x1, y1, x1 - 4f * d, y1 + 12f * d, dropPaint)
                }
            }
            WeatherCondition.SNOW -> {
                val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(Color.WHITE, 140)
                }
                for (i in 0 until 16) {
                    val fall = ((animPhase + i * 0.137f) % 1f)
                    val x = ((i * 0.193f) % 1f) * w + sin(fall * 2f * PI + i).toFloat() * 7f * d
                    val y = fall * h
                    canvas.drawCircle(x, y, (1.1f + (i % 3) * 0.5f) * d, flakePaint)
                }
            }
            WeatherCondition.FOG -> {
                val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0..1) {
                    val y = h * (0.42f + i * 0.28f)
                    fogPaint.shader = LinearGradient(
                        0f, y - 16f * d, 0f, y + 16f * d,
                        intArrayOf(
                            withAlpha(Color.WHITE, 0),
                            withAlpha(Color.WHITE, 20),
                            withAlpha(Color.WHITE, 0)
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, y - 16f * d, w, y + 16f * d, fogPaint)
                }
            }
            // Never draw flat cloud ovals over the Nano Banana paintings!
            WeatherCondition.PARTLY_CLOUDY, WeatherCondition.CLOUDY, WeatherCondition.CLEAR -> Unit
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
