package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.FullWeatherReport
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ResolvedThemePalette
import app.miad.countdown.data.WeatherAdvisor
import app.miad.countdown.data.WeatherLayoutStyle
import app.miad.countdown.data.WeatherWidgetConfig
import app.miad.countdown.data.formatTempValue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class WeatherWidgetSizeMode {
    COMPACT_2X2,
    WIDE_4X1,
    MEDIUM_4X2,
    LARGE_4X3;

    companion object {
        fun fromDp(widthDp: Int, heightDp: Int): WeatherWidgetSizeMode = when {
            heightDp < 88 -> WIDE_4X1
            widthDp < 230 -> COMPACT_2X2
            heightDp >= 210 -> LARGE_4X3
            else -> MEDIUM_4X2
        }
    }
}

object WeatherWidgetRenderer {

    private var cachedRegular: Typeface? = null
    private var cachedMedium: Typeface? = null
    private var cachedSemiBold: Typeface? = null
    private var cachedBold: Typeface? = null

    private fun ensureFonts(context: Context) {
        if (cachedRegular == null) {
            cachedRegular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular)
                ?: Typeface.DEFAULT
        }
        if (cachedMedium == null) {
            cachedMedium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium)
                ?: cachedRegular
        }
        if (cachedSemiBold == null) {
            cachedSemiBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold)
                ?: Typeface.DEFAULT_BOLD
        }
        if (cachedBold == null) {
            cachedBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold)
                ?: Typeface.DEFAULT_BOLD
        }
    }

    fun render(
        context: Context,
        countdownConfig: MiadConfig,
        weatherConfig: WeatherWidgetConfig,
        report: FullWeatherReport?,
        widthPx: Int,
        heightPx: Int,
        sizeMode: WeatherWidgetSizeMode,
        density: Float = context.resources.displayMetrics.density
    ): Bitmap {
        ensureFonts(context)
        val w = widthPx.coerceAtLeast(240)
        val h = heightPx.coerceAtLeast(110)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val effective = weatherConfig.effectiveConfig(countdownConfig)
        val d = density.coerceIn(1.5f, 3.5f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val cornerRadius = (effective.cornerRadiusDp * d).coerceAtMost(min(w, h) * 0.44f)
        val palette = effective.theme.resolvePalette(context)
        val accent = effective.customAccentArgb ?: palette.defaultAccent
        val alphaInt = (effective.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
        val phase = ThemeArtworkRenderer.currentDayPhase()

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, effective.daylightAdaptive, phase
        )
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, rect.height(),
                    ThemeArtworkRenderer.withAlpha(topColor, alphaInt),
                    ThemeArtworkRenderer.withAlpha(palette.bgBottom, alphaInt),
                    Shader.TileMode.CLAMP
                )
            }
        )

        ThemeArtworkRenderer.drawSurfaceFinish(
            canvas, rect, effective.surfaceFinish, palette, accent, d
        )
        ThemeArtworkRenderer.drawLivingMotif(
            context,
            canvas,
            rect,
            effective.copy(showWeather = true),
            palette,
            accent,
            progress = report?.sunProgress() ?: 0.5f,
            d = d,
            weather = report?.toSnapshot()
        )
        canvas.restore()

        // Crisp 1dp hairline border
        val strokeWidth = 1.05f * d
        val borderRect = RectF(
            rect.left + strokeWidth / 2f,
            rect.top + strokeWidth / 2f,
            rect.right - strokeWidth / 2f,
            rect.bottom - strokeWidth / 2f
        )
        canvas.drawRoundRect(
            borderRect,
            cornerRadius,
            cornerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                shader = LinearGradient(
                    0f, 0f, 0f, rect.height(),
                    palette.borderTop,
                    palette.borderBottom,
                    Shader.TileMode.CLAMP
                )
            }
        )

        if (report == null) {
            drawPlaceholder(canvas, rect, effective, palette, d)
            return bitmap
        }

        when (sizeMode) {
            WeatherWidgetSizeMode.MEDIUM_4X2 -> when (weatherConfig.layoutStyle) {
                WeatherLayoutStyle.HOURLY_CURVE -> drawHourlyCurve4x2(
                    context, canvas, rect, effective, palette, accent, report, d
                )
                WeatherLayoutStyle.SUN_MOON_ARC -> drawSunMoonArc4x2(
                    context, canvas, rect, effective, palette, accent, report, d
                )
                WeatherLayoutStyle.METRIC_BENTO -> drawMetricBento4x2(
                    context, canvas, rect, effective, palette, accent, report, d
                )
            }
            WeatherWidgetSizeMode.LARGE_4X3 -> drawLarge4x3(
                context, canvas, rect, effective, palette, accent, report, d
            )
            WeatherWidgetSizeMode.COMPACT_2X2 -> drawCompact2x2(
                context, canvas, rect, effective, palette, accent, report, d
            )
            WeatherWidgetSizeMode.WIDE_4X1 -> drawWide4x1(
                context, canvas, rect, effective, palette, accent, report, d
            )
        }

        return bitmap
    }

    private fun drawPlaceholder(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        d: Float
    ) {
        val text = if (config.isArabic) "اضغط لتحميل الطقس" else "Tap to load weather"
        canvas.drawText(
            text,
            rect.centerX(),
            rect.centerY() + 5f * d,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 14f * d
                color = palette.secondaryText
                textAlign = Paint.Align.CENTER
            }
        )
    }

    /**
     * 4×2 Layout 1 (Default): Oversized temp + city + H/L + smooth 6-hour sparkline curve.
     */
    private fun drawHourlyCurve4x2(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        report: FullWeatherReport,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 20f * d
        val padTop = 15f * d
        val padBottom = 14f * d
        val iconSize = 36f * d

        // Top row: 3D Weather Icon + Big temp on start edge, city + condition + H/L on end edge
        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = 40f * d
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 14f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = palette.secondaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }

        val tempY = padTop + 34f * d
        val cityY = padTop + 15f * d
        val metaY = cityY + 18f * d
        val condLine = "${report.conditionLabel(isArabic)} · ${report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic)}"

        if (isArabic) {
            val iconRect = RectF(rect.width() - padH - iconSize, padTop + 2f * d, rect.width() - padH, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.left - 8f * d, tempY, tempPaint)
            canvas.drawText(report.cityName, padH, cityY, cityPaint)
            canvas.drawText(condLine, padH, metaY, metaPaint)
        } else {
            val iconRect = RectF(padH, padTop + 2f * d, padH + iconSize, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.right + 8f * d, tempY, tempPaint)
            canvas.drawText(report.cityName, rect.width() - padH, cityY, cityPaint)
            canvas.drawText(condLine, rect.width() - padH, metaY, metaPaint)
        }

        // Bottom half: Smooth 6-hour sparkline curve
        val chartTop = padTop + 56f * d
        val chartBottom = rect.height() - padBottom
        drawHourlySparkline(
            canvas = canvas,
            left = padH,
            right = rect.width() - padH,
            top = chartTop,
            bottom = chartBottom,
            config = config,
            palette = palette,
            accent = accent,
            report = report,
            pointCount = 6,
            d = d
        )
    }

    /**
     * 4×2 Layout 2: Live Sun/Moon Trajectory Arc + Moon Phase + Sunrise/Sunset times.
     */
    private fun drawSunMoonArc4x2(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        report: FullWeatherReport,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 20f * d
        val padTop = 16f * d
        val iconSize = 34f * d

        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = 38f * d
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 13.5f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val moonPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = accent
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }

        val moonLabel = WeatherAdvisor.moonPhaseLabel(System.currentTimeMillis(), isArabic)
        if (isArabic) {
            val iconRect = RectF(rect.width() - padH - iconSize, padTop + 2f * d, rect.width() - padH, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.left - 8f * d, padTop + 33f * d, tempPaint)
            canvas.drawText("${report.cityName} · ${report.conditionLabel(true)}", padH, padTop + 15f * d, cityPaint)
            canvas.drawText(moonLabel, padH, padTop + 33f * d, moonPaint)
        } else {
            val iconRect = RectF(padH, padTop + 2f * d, padH + iconSize, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.right + 8f * d, padTop + 33f * d, tempPaint)
            canvas.drawText("${report.cityName} · ${report.conditionLabel(false)}", rect.width() - padH, padTop + 15f * d, cityPaint)
            canvas.drawText(moonLabel, rect.width() - padH, padTop + 33f * d, moonPaint)
        }

        // Semicircular Sun/Moon Arc across bottom half
        val horizonY = rect.height() - 28f * d
        val arcLeft = padH + 22f * d
        val arcRight = rect.width() - padH - 22f * d
        val arcW = (arcRight - arcLeft).coerceAtLeast(80f * d)
        val arcH = (horizonY - (padTop + 52f * d)).coerceAtLeast(24f * d)

        // Horizon baseline
        canvas.drawLine(
            padH, horizonY, rect.width() - padH, horizonY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 64)
                strokeWidth = 1f * d
            }
        )

        // Dashed full trajectory
        val arcRect = RectF(arcLeft, horizonY - arcH, arcRight, horizonY + arcH)
        canvas.drawArc(
            arcRect, 180f, 180f, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * d
                color = palette.trackColor
                pathEffect = DashPathEffect(floatArrayOf(4f * d, 4f * d), 0f)
            }
        )

        // Active elapsed arc
        val progress = report.sunProgress()
        canvas.drawArc(
            arcRect, 180f, 180f * progress, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.4f * d
                strokeCap = Paint.Cap.ROUND
                color = accent
            }
        )

        // Glowing orb at current sun/moon position
        val angleRad = PI * (1.0 - progress)
        val orbX = arcRect.centerX() + (arcW / 2f) * cos(angleRad).toFloat()
        val orbY = horizonY - arcH * sin(angleRad).toFloat()
        canvas.drawCircle(orbX, orbY, 9f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ThemeArtworkRenderer.withAlpha(accent, 75)
        })
        canvas.drawCircle(orbX, orbY, 4.5f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
        })

        // Sunrise / Sunset labels
        val sr = WeatherAdvisor.formatClockTime(report.sunriseEpochMillis, config.numeralStyle)
        val ss = WeatherAdvisor.formatClockTime(report.sunsetEpochMillis, config.numeralStyle)
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11f * d
            color = palette.secondaryText
        }
        timePaint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isArabic) "☀ $sr" else "☀ $sr", padH, rect.height() - 10f * d, timePaint)
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(if (isArabic) "☾ $ss" else "☾ $ss", rect.width() - padH, rect.height() - 10f * d, timePaint)
    }

    /**
     * 4×2 Layout 3: Hero Temp + 4 crisp editorial metrics (Feels Like, Humidity, Wind, AQI).
     */
    private fun drawMetricBento4x2(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        report: FullWeatherReport,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 20f * d
        val padTop = 16f * d
        val padBottom = 16f * d
        val iconSize = 36f * d

        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = 40f * d
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 14f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12f * d
            color = accent
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }

        if (isArabic) {
            val iconRect = RectF(rect.width() - padH - iconSize, padTop + 2f * d, rect.width() - padH, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.left - 8f * d, padTop + 34f * d, tempPaint)
            canvas.drawText(report.cityName, padH, padTop + 16f * d, cityPaint)
            canvas.drawText(report.conditionLabel(true), padH, padTop + 34f * d, condPaint)
        } else {
            val iconRect = RectF(padH, padTop + 2f * d, padH + iconSize, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.right + 8f * d, padTop + 34f * d, tempPaint)
            canvas.drawText(report.cityName, rect.width() - padH, padTop + 16f * d, cityPaint)
            canvas.drawText(report.conditionLabel(false), rect.width() - padH, padTop + 34f * d, condPaint)
        }

        val sepY = padTop + 52f * d
        canvas.drawLine(
            padH, sepY, rect.width() - padH, sepY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 55)
                strokeWidth = 1f * d
            }
        )

        drawFourMetricStrip(
            canvas, padH, rect.width() - padH, sepY + 12f * d, rect.height() - padBottom,
            config, palette, report, d
        )
    }

    private fun drawLarge4x3(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        report: FullWeatherReport,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 20f * d
        val padTop = 16f * d
        val padBottom = 14f * d
        val iconSize = 36f * d

        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = 40f * d
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 14f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = palette.secondaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val condLine = "${report.conditionLabel(isArabic)} · ${report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic)}"

        if (isArabic) {
            val iconRect = RectF(rect.width() - padH - iconSize, padTop + 2f * d, rect.width() - padH, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.left - 8f * d, padTop + 34f * d, tempPaint)
            canvas.drawText(report.cityName, padH, padTop + 15f * d, cityPaint)
            canvas.drawText(condLine, padH, padTop + 33f * d, condPaint)
        } else {
            val iconRect = RectF(padH, padTop + 2f * d, padH + iconSize, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.right + 8f * d, padTop + 34f * d, tempPaint)
            canvas.drawText(report.cityName, rect.width() - padH, padTop + 15f * d, cityPaint)
            canvas.drawText(condLine, rect.width() - padH, padTop + 33f * d, condPaint)
        }

        val sparkTop = padTop + 50f * d
        val sparkBottom = sparkTop + 58f * d
        drawHourlySparkline(
            canvas, padH, rect.width() - padH, sparkTop, sparkBottom,
            config, palette, accent, report, 6, d
        )

        val dailyDays = report.daily.take(4)
        val daysTop = sparkBottom + 12f * d
        val metricsTop = rect.height() - padBottom - 40f * d
        if (dailyDays.isNotEmpty() && metricsTop - daysTop > 40f * d) {
            val rowH = (metricsTop - daysTop - 8f * d) / dailyDays.size
            val weekMin = dailyDays.minOf { it.minTempC }
            val weekMax = dailyDays.maxOf { it.maxTempC }.coerceAtLeast(weekMin + 1.0)
            val dayPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 11.5f * d
                color = palette.primaryText
                textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val loHiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 11f * d
                color = palette.secondaryText
                textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            val smallIcon = 16f * d
            dailyDays.forEachIndexed { i, day ->
                val cy = daysTop + rowH * i + rowH / 2f
                val name = day.dayName(i, isArabic)
                val loStr = formatTempValue(day.minTempC, config.tempUnit, config.numeralStyle)
                val hiStr = formatTempValue(day.maxTempC, config.tempUnit, config.numeralStyle)
                if (isArabic) {
                    val ir = RectF(rect.width() - padH - smallIcon, cy - smallIcon / 2f, rect.width() - padH, cy + smallIcon / 2f)
                    ThemeArtworkRenderer.drawWeatherIcon(context, canvas, day.condition, true, ir)
                    canvas.drawText(name, ir.left - 6f * d, cy + 4f * d, dayPaint)
                    canvas.drawText("$hiStr / $loStr", padH, cy + 4f * d, loHiPaint)
                } else {
                    val ir = RectF(padH, cy - smallIcon / 2f, padH + smallIcon, cy + smallIcon / 2f)
                    ThemeArtworkRenderer.drawWeatherIcon(context, canvas, day.condition, true, ir)
                    canvas.drawText(name, ir.right + 6f * d, cy + 4f * d, dayPaint)
                    canvas.drawText("$loStr / $hiStr", rect.width() - padH, cy + 4f * d, loHiPaint)
                }
                val barLeft = rect.width() * 0.36f
                val barRight = rect.width() * 0.64f
                val barH = 3.5f * d
                canvas.drawRoundRect(
                    RectF(barLeft, cy - barH / 2f, barRight, cy + barH / 2f),
                    barH / 2f, barH / 2f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.trackColor }
                )
                val fStart = ((day.minTempC - weekMin) / (weekMax - weekMin)).toFloat().coerceIn(0f, 1f)
                val fEnd = ((day.maxTempC - weekMin) / (weekMax - weekMin)).toFloat().coerceIn(fStart + 0.1f, 1f)
                val bw = barRight - barLeft
                canvas.drawRoundRect(
                    RectF(barLeft + bw * fStart, cy - barH / 2f, barLeft + bw * fEnd, cy + barH / 2f),
                    barH / 2f, barH / 2f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
                )
            }
        }

        canvas.drawLine(
            padH, metricsTop - 4f * d, rect.width() - padH, metricsTop - 4f * d,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 48)
                strokeWidth = 1f * d
            }
        )
        drawFourMetricStrip(
            canvas, padH, rect.width() - padH, metricsTop + 2f * d, rect.height() - padBottom,
            config, palette, report, d
        )
    }

    private fun drawCompact2x2(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        report: FullWeatherReport,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 18f * d
        val padV = 15f * d
        val align = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isArabic) rect.width() - padH else padH

        // Top row: city + 3D icon in opposite corner
        val iconSize = 30f * d
        val iconRect = if (isArabic) {
            RectF(padH, padV - 2f * d, padH + iconSize, padV - 2f * d + iconSize)
        } else {
            RectF(rect.width() - padH - iconSize, padV - 2f * d, rect.width() - padH, padV - 2f * d + iconSize)
        }
        ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)

        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 12.5f * d
            color = palette.secondaryText
            textAlign = align
        }
        val cityEllipsized = TextUtils.ellipsize(report.cityName, cityPaint, rect.width() - padH * 2f - iconSize - 8f * d, TextUtils.TruncateAt.END).toString()
        canvas.drawText(cityEllipsized, anchorX, padV + 13f * d, cityPaint)

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = (rect.height() * 0.34f).coerceIn(40f * d, 54f * d)
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = align
        }
        val tempY = rect.height() * 0.57f
        canvas.drawText(report.displayTemp(config.tempUnit, config.numeralStyle), anchorX, tempY, tempPaint)

        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 12.5f * d
            color = accent
            textAlign = align
        }
        canvas.drawText(report.conditionLabel(isArabic), anchorX, tempY + 21f * d, condPaint)

        val hlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11f * d
            color = palette.secondaryText
            textAlign = align
        }
        canvas.drawText(
            report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic),
            anchorX,
            rect.height() - padV,
            hlPaint
        )
    }

    private fun drawWide4x1(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        report: FullWeatherReport,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 20f * d
        val iconSize = 32f * d
        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 26f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 13f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = accent
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val baseline = rect.centerY() - (tempPaint.fontMetrics.ascent + tempPaint.fontMetrics.descent) / 2f
        val condLine = "${report.conditionLabel(isArabic)} · ${report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic)}"

        if (isArabic) {
            val iconRect = RectF(rect.width() - padH - iconSize, rect.centerY() - iconSize / 2f, rect.width() - padH, rect.centerY() + iconSize / 2f)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.left - 8f * d, baseline, tempPaint)
            canvas.drawText(report.cityName, padH, rect.centerY() - 4f * d, cityPaint)
            canvas.drawText(condLine, padH, rect.centerY() + 13f * d, condPaint)
        } else {
            val iconRect = RectF(padH, rect.centerY() - iconSize / 2f, padH + iconSize, rect.centerY() + iconSize / 2f)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.right + 8f * d, baseline, tempPaint)
            canvas.drawText(report.cityName, rect.width() - padH, rect.centerY() - 4f * d, cityPaint)
            canvas.drawText(condLine, rect.width() - padH, rect.centerY() + 13f * d, condPaint)
        }
    }

    private fun drawHourlySparkline(
        canvas: Canvas,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        report: FullWeatherReport,
        pointCount: Int,
        d: Float
    ) {
        val points = report.hourly.take(pointCount)
        if (points.size < 2) return
        val isArabic = config.isArabic
        val ordered = if (isArabic) points.reversed() else points

        val minT = ordered.minOf { it.tempC }
        val maxT = ordered.maxOf { it.tempC }.coerceAtLeast(minT + 1.5)
        val curveTop = top + 16f * d
        val curveBottom = bottom - 18f * d
        val curveH = (curveBottom - curveTop).coerceAtLeast(14f * d)
        val innerPad = 14f * d
        val usableW = (right - left - innerPad * 2f).coerceAtLeast(40f * d)
        val stepX = usableW / (ordered.size - 1)

        val coords = ordered.mapIndexed { idx, pt ->
            val x = left + innerPad + idx * stepX
            val norm = ((pt.tempC - minT) / (maxT - minT)).toFloat().coerceIn(0f, 1f)
            val y = curveBottom - norm * curveH
            Triple(x, y, pt)
        }

        // Smooth cubic Bezier path
        val linePath = Path().apply {
            moveTo(coords[0].first, coords[0].second)
            for (i in 0 until coords.lastIndex) {
                val (x1, y1, _) = coords[i]
                val (x2, y2, _) = coords[i + 1]
                val cx = (x1 + x2) / 2f
                cubicTo(cx, y1, cx, y2, x2, y2)
            }
        }

        // Soft vertical area fill underneath curve
        val fillPath = Path(linePath).apply {
            lineTo(coords.last().first, curveBottom + 6f * d)
            lineTo(coords.first().first, curveBottom + 6f * d)
            close()
        }
        canvas.drawPath(
            fillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, curveTop, 0f, curveBottom + 6f * d,
                    ThemeArtworkRenderer.withAlpha(accent, 52),
                    ThemeArtworkRenderer.withAlpha(accent, 0),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Stroke curve
        canvas.drawPath(
            linePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.1f * d
                strokeCap = Paint.Cap.ROUND
                color = accent
            }
        )

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 10.5f * d
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        val hourPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedRegular
            textSize = 9.5f * d
            color = palette.secondaryText
            textAlign = Paint.Align.CENTER
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }

        coords.forEach { (x, y, pt) ->
            canvas.drawCircle(x, y, 2.8f * d, dotPaint)
            canvas.drawText(
                formatTempValue(pt.tempC, config.tempUnit, config.numeralStyle),
                x, y - 6f * d, tempPaint
            )
            val hourTxt = if (pt.precipProb >= 30) {
                "${pt.hourLabel(config.language, config.numeralStyle)}·💧"
            } else {
                pt.hourLabel(config.language, config.numeralStyle)
            }
            canvas.drawText(hourTxt, x, bottom - 2f * d, hourPaint)
        }
    }

    private fun drawFourMetricStrip(
        canvas: Canvas,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        report: FullWeatherReport,
        d: Float
    ) {
        val isArabic = config.isArabic
        val metrics = listOf(
            (if (isArabic) "المحسوسة" else "FEELS") to report.displayFeelsLike(config.tempUnit, config.numeralStyle),
            (if (isArabic) "الرطوبة" else "HUMID") to CountdownCalculator.applyNumeralStyle("${report.humidity}%", config.numeralStyle),
            (if (isArabic) "الرياح" else "WIND") to CountdownCalculator.applyNumeralStyle("${report.windKmh.roundToInt()}", config.numeralStyle) + if (isArabic) " كم" else " km",
            (if (isArabic) "الهواء" else "AQI") to CountdownCalculator.applyNumeralStyle("${report.aqiUs}", config.numeralStyle)
        )
        val ordered = if (isArabic) metrics.reversed() else metrics
        val colW = (right - left) / ordered.size
        val midY = (top + bottom) / 2f

        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 14f * d
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        val lblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 10f * d
            color = palette.secondaryText
            textAlign = Paint.Align.CENTER
        }
        ordered.forEachIndexed { idx, (label, value) ->
            val cx = left + colW * idx + colW / 2f
            canvas.drawText(value, cx, midY - 1f * d, valPaint)
            canvas.drawText(label, cx, midY + 13f * d, lblPaint)
        }
    }
}
