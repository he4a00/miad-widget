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
            heightDp < 126 -> WIDE_4X1
            widthDp < 220 -> COMPACT_2X2
            heightDp >= 215 -> LARGE_4X3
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
        val h = heightPx.coerceAtLeast(100)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val effective = weatherConfig.effectiveConfig(countdownConfig)
        val d = density.coerceIn(1.5f, 3.5f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val cornerRadius = (effective.cornerRadiusDp * d).coerceAtMost(min(w, h) * 0.44f)
        val palette = effective.theme.resolvePalette(context)
        val accent = effective.customAccentArgb ?: palette.defaultAccent

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Keep 4×2 as Gallery Split; use lush full-bleed painting for 4×1 (with sparkline + tomorrow), 4×3, and 2×2
        val useSplit = sizeMode == WeatherWidgetSizeMode.MEDIUM_4X2
        if (useSplit) {
            ThemeArtworkRenderer.drawGallerySplitSurface(
                context = context,
                canvas = canvas,
                rect = rect,
                config = effective,
                palette = palette,
                accent = accent,
                artOnLeft = true,
                d = d,
                weather = report?.toSnapshot(),
                preferWeatherArtwork = true
            )
        } else {
            val alphaInt = (effective.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
            val topColor = ThemeArtworkRenderer.applyDaylightTint(
                palette.bgTop, palette.isLight, effective.daylightAdaptive,
                ThemeArtworkRenderer.currentDayPhase(context = context),
                weather = report?.condition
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
            ThemeArtworkRenderer.drawLivingMotif(
                context, canvas, rect, effective.copy(showWeather = true), palette, accent,
                report?.sunProgress() ?: 0.5f, d,
                weather = report?.toSnapshot(),
                preferWeatherArtwork = true
            )
        }
        canvas.restore()

        // Crisp 1dp hairline border
        val strokeWidth = 1f * d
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
            drawRefreshPill(context, canvas, rect, palette, d)
            return bitmap
        }

        when (sizeMode) {
            WeatherWidgetSizeMode.WIDE_4X1 -> drawGalleryWide4x1(
                context, canvas, rect, effective, palette, accent, report, d
            )
            WeatherWidgetSizeMode.MEDIUM_4X2 -> when (weatherConfig.layoutStyle) {
                WeatherLayoutStyle.HOURLY_CURVE -> drawGalleryWeather4x2(
                    context, canvas, rect, effective, palette, accent, report, d
                )
                WeatherLayoutStyle.SUN_MOON_ARC -> drawGallerySunArc4x2(
                    context, canvas, rect, effective, palette, accent, report, d
                )
                WeatherLayoutStyle.METRIC_BENTO -> drawGalleryMetrics4x2(
                    context, canvas, rect, effective, palette, accent, report, d
                )
            }
            WeatherWidgetSizeMode.LARGE_4X3 -> drawLarge4x3(
                context, canvas, rect, effective, palette, accent, report, d
            )
            WeatherWidgetSizeMode.COMPACT_2X2 -> drawCompact2x2(
                context, canvas, rect, effective, palette, accent, report, d
            )
        }

        drawRefreshPill(context, canvas, rect, palette, d)

        return bitmap
    }

    /**
     * Crisp subtle frosted ↻ refresh pill aligned with weather_widget_refresh_zone (top|end 40dp×40dp).
     */
    private fun drawRefreshPill(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        palette: ResolvedThemePalette,
        d: Float
    ) {
        val isRtlSys = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val pillSize = 19f * d
        val margin = 6f * d
        val pillLeft = if (isRtlSys) margin else rect.width() - margin - pillSize
        val pillTop = margin
        val pillRect = RectF(pillLeft, pillTop, pillLeft + pillSize, pillTop + pillSize)
        val radius = pillSize / 2f

        if (!palette.isLight) {
            canvas.drawRoundRect(
                pillRect, radius, radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 8, 12, 22) }
            )
        }
        canvas.drawRoundRect(
            pillRect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (palette.isLight) Color.argb(176, 255, 255, 255) else Color.argb(42, 255, 255, 255)
            }
        )
        canvas.drawRoundRect(
            pillRect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.85f * d
                color = if (palette.isLight) Color.argb(56, 0, 0, 0) else Color.argb(106, 255, 255, 255)
            }
        )

        val cuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 11f * d
            color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 225)
            textAlign = Paint.Align.CENTER
        }
        val baseY = pillRect.centerY() - (cuePaint.fontMetrics.ascent + cuePaint.fontMetrics.descent) / 2f
        canvas.drawText("↻", pillRect.centerX(), baseY, cuePaint)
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
     * Signature v7.0 Gallery Split Weather (4×2 Default):
     * - LEFT 44%: Pure unobstructed Nano Banana painting (zero clutter!)
     * - RIGHT 56%: Calm matte editorial typography — strictly 3 clean elements:
     *   1. City name + crisp 3D Weather Icon
     *   2. Oversized Temperature
     *   3. One clean editorial line (Condition · H/L + subtle Sky Event countdown)
     */
    private fun drawGalleryWeather4x2(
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
        val isRtlSys = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val padRight = 22f * d
        val padV = 18f * d
        val panelLeft = rect.width() * 0.40f
        val panelW = (rect.width() - padRight - panelLeft).coerceAtLeast(110f * d)
        val anchorX = rect.width() - padRight
        val iconSize = 36f * d

        // Element 1: City name (quiet editorial header; offset clear of top-end refresh pill in LTR)
        val cityAnchorX = if (!isRtlSys) rect.width() - 30f * d else anchorX
        val cityPanelW = (cityAnchorX - panelLeft).coerceAtLeast(80f * d)
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 13f * d
            color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 235)
            textAlign = Paint.Align.RIGHT
        }
        val cityEllipsized = TextUtils.ellipsize(report.cityName, cityPaint, cityPanelW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(cityEllipsized, cityAnchorX, padV + 11f * d, cityPaint)

        // Element 2: Oversized Temperature + bespoke 3D Weather Icon right beside it
        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempSize = (rect.height() * 0.36f).coerceIn(40f * d, 56f * d)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = tempSize
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = Paint.Align.RIGHT
        }
        val heroY = rect.height() * 0.58f
        val iconRect = RectF(anchorX - iconSize, heroY - iconSize + 4f * d, anchorX, heroY + 4f * d)
        ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
        canvas.drawText(tempStr, iconRect.left - 8f * d, heroY, tempPaint)

        // Element 3: One calm editorial line (Condition + High/Low)
        val line1 = "${report.conditionLabel(isArabic)}  ·  ${report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic)}"
        val linePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12f * d
            color = accent
            textAlign = Paint.Align.RIGHT
        }
        val ellipsizedLine = TextUtils.ellipsize(line1, linePaint, panelW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedLine, anchorX, rect.height() - padV - 2f * d, linePaint)
    }

    /**
     * v9.0 Clean Full-Bleed 4×1 (1×4) Weather Widget:
     * - No Tomorrow block -> generous horizontal breathing room
     * - Top-Right (Arabic): 3D Icon + Big Temp | Top-Left: City + well-spaced Condition/H-L (17dp line gap!)
     * - Bottom Band: Glowing 6-hour temperature sparkline curve with guaranteed zero text overlap
     */
    private fun drawGalleryWide4x1(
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
        val isRtlSys = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val padH = 18f * d
        val topLeftInset = if (isRtlSys) 30f * d else padH
        val topRightInset = if (!isRtlSys) 30f * d else padH
        val padTop = 10f * d
        val padBottom = 8f * d
        val h = rect.height()
        val compact = h < 92f * d

        val iconSize = if (compact) 25f * d else 29f * d
        val tempSize = if (compact) 24f * d else 28f * d

        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = tempSize
            color = palette.primaryText
            letterSpacing = -0.03f
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = if (compact) 12.5f * d else 13.5f * d
            color = palette.primaryText
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = if (compact) 10.2f * d else 11f * d
            color = palette.secondaryText
        }

        val topCenterY = padTop + iconSize / 2f
        val tempBaseline = topCenterY - (tempPaint.fontMetrics.ascent + tempPaint.fontMetrics.descent) / 2f
        val todayLine = "${report.conditionLabel(isArabic)}  ·  ${report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic)}"

        // Generous vertical line spacing between City and Condition so Arabic never sticks together!
        val cityY = padTop + (if (compact) 11f * d else 12.5f * d)
        val subY = cityY + (if (compact) 15.5f * d else 17.5f * d)

        if (isArabic) {
            // Right edge: 3D Icon + Big Temp (inset clear of refresh pill when LTR)
            val iconRight = rect.width() - topRightInset
            val iconRect = RectF(iconRight - iconSize, padTop, iconRight, padTop + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)

            tempPaint.textAlign = Paint.Align.RIGHT
            val tempRight = iconRect.left - 8f * d
            canvas.drawText(tempStr, tempRight, tempBaseline, tempPaint)
            val tempW = tempPaint.measureText(tempStr)

            // Left edge: City (clear of refresh pill when RTL) + Condition/H-L
            val maxCityW = (tempRight - tempW - topLeftInset - 14f * d).coerceAtLeast(64f * d)
            val maxSubW = (tempRight - tempW - padH - 14f * d).coerceAtLeast(80f * d)
            cityPaint.textAlign = Paint.Align.LEFT
            subPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(
                TextUtils.ellipsize(report.cityName, cityPaint, maxCityW, TextUtils.TruncateAt.END).toString(),
                topLeftInset, cityY, cityPaint
            )
            canvas.drawText(
                TextUtils.ellipsize(todayLine, subPaint, maxSubW, TextUtils.TruncateAt.END).toString(),
                padH, subY, subPaint
            )
        } else {
            // Left edge: 3D Icon + Big Temp (inset clear of refresh pill when RTL)
            val iconRect = RectF(topLeftInset, padTop, topLeftInset + iconSize, padTop + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)

            tempPaint.textAlign = Paint.Align.LEFT
            val tempLeft = iconRect.right + 8f * d
            canvas.drawText(tempStr, tempLeft, tempBaseline, tempPaint)
            val tempW = tempPaint.measureText(tempStr)

            // Right edge: City (clear of refresh pill when LTR) + Condition/H-L
            val maxCityW = (rect.width() - topRightInset - (tempLeft + tempW) - 14f * d).coerceAtLeast(64f * d)
            val maxSubW = (rect.width() - padH - (tempLeft + tempW) - 14f * d).coerceAtLeast(80f * d)
            cityPaint.textAlign = Paint.Align.RIGHT
            subPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                TextUtils.ellipsize(report.cityName, cityPaint, maxCityW, TextUtils.TruncateAt.END).toString(),
                rect.width() - topRightInset, cityY, cityPaint
            )
            canvas.drawText(
                TextUtils.ellipsize(todayLine, subPaint, maxSubW, TextUtils.TruncateAt.END).toString(),
                rect.width() - padH, subY, subPaint
            )
        }

        // Bottom Band: Glowing 6-hour temperature sparkline curve positioned cleanly below subY
        val sparkTop = maxOf(padTop + iconSize, subY) + (if (compact) 5f * d else 7f * d)
        val sparkBottom = rect.height() - padBottom
        if (sparkBottom - sparkTop >= 24f * d) {
            drawHourlySparkline(
                canvas = canvas,
                left = padH,
                right = rect.width() - padH,
                top = sparkTop,
                bottom = sparkBottom,
                config = config,
                palette = palette,
                accent = accent,
                report = report,
                pointCount = 6,
                d = d
            )
        }
    }

    /**
     * 4×2 Sun & Moon Gallery Split: Painting Left + Temp & Live Sun/Moon Arc Right.
     */
    private fun drawGallerySunArc4x2(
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
        val isRtlSys = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val padRight = 20f * d
        val padV = 16f * d
        val panelLeft = rect.width() * 0.42f
        val anchorX = rect.width() - padRight
        val topIconRight = if (!isRtlSys) rect.width() - 30f * d else anchorX
        val iconSize = 28f * d

        // Top: Temp + 3D Icon + City
        val iconRect = RectF(topIconRight - iconSize, padV, topIconRight, padV + iconSize)
        ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 28f * d
            color = palette.primaryText
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(report.displayTemp(config.tempUnit, config.numeralStyle), iconRect.left - 6f * d, padV + 24f * d, tempPaint)

        val (skyLabel, skyDur) = WeatherAdvisor.nextSkyEventCountdown(report, isArabic, config.numeralStyle)
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = accent
            textAlign = Paint.Align.RIGHT
        }
        val skyMaxW = (anchorX - panelLeft).coerceAtLeast(80f * d)
        val ellipSky = TextUtils.ellipsize("$skyLabel $skyDur", subPaint, skyMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipSky, anchorX, padV + 44f * d, subPaint)

        // Clean compact Sun/Moon Arc in bottom half of right panel
        val horizonY = rect.height() - 24f * d
        val arcLeft = panelLeft + 10f * d
        val arcRight = anchorX
        val arcW = (arcRight - arcLeft).coerceAtLeast(60f * d)
        val arcH = (horizonY - (padV + 56f * d)).coerceAtLeast(22f * d)
        val arcRect = RectF(arcLeft, horizonY - arcH, arcRight, horizonY + arcH)

        canvas.drawLine(arcLeft, horizonY, arcRight, horizonY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 55)
            strokeWidth = 1f * d
        })
        canvas.drawArc(arcRect, 180f, 180f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * d
            color = palette.trackColor
            pathEffect = DashPathEffect(floatArrayOf(4f * d, 4f * d), 0f)
        })
        val progress = report.sunProgress()
        canvas.drawArc(arcRect, 180f, 180f * progress, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * d
            strokeCap = Paint.Cap.ROUND
            color = accent
        })
        val rad = PI * (1.0 - progress)
        val orbX = arcRect.centerX() + (arcW / 2f) * cos(rad).toFloat()
        val orbY = horizonY - arcH * sin(rad).toFloat()
        canvas.drawCircle(orbX, orbY, 4.2f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        val sr = WeatherAdvisor.formatClockTime(report.sunriseEpochMillis, config.numeralStyle)
        val ss = WeatherAdvisor.formatClockTime(report.sunsetEpochMillis, config.numeralStyle)
        val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedRegular
            textSize = 10f * d
            color = palette.secondaryText
        }
        tPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(sr, arcLeft, rect.height() - 9f * d, tPaint)
        tPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(ss, arcRight, rect.height() - 9f * d, tPaint)
    }

    /**
     * 4×2 Metric Bento Gallery Split: Painting Left + Temp & 3 Clean Metrics Right.
     */
    private fun drawGalleryMetrics4x2(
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
        val isRtlSys = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val padRight = 20f * d
        val padV = 16f * d
        val panelLeft = rect.width() * 0.42f
        val anchorX = rect.width() - padRight
        val topIconRight = if (!isRtlSys) rect.width() - 30f * d else anchorX
        val iconSize = 32f * d

        val iconRect = RectF(topIconRight - iconSize, padV, topIconRight, padV + iconSize)
        ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 34f * d
            color = palette.primaryText
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(report.displayTemp(config.tempUnit, config.numeralStyle), iconRect.left - 8f * d, padV + 28f * d, tempPaint)

        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = palette.secondaryText
            textAlign = Paint.Align.RIGHT
        }
        val maxCityW = (anchorX - panelLeft).coerceAtLeast(80f * d)
        val ellipCity = TextUtils.ellipsize("${report.cityName} · ${report.conditionLabel(isArabic)}", cityPaint, maxCityW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipCity, anchorX, padV + 48f * d, cityPaint)

        // 3 clean metrics on bottom of right panel
        val metrics = listOf(
            (if (isArabic) "الرطوبة" else "HUMID") to CountdownCalculator.applyNumeralStyle("${report.humidity}%", config.numeralStyle),
            (if (isArabic) "الرياح" else "WIND") to CountdownCalculator.applyNumeralStyle("${report.windKmh.roundToInt()}", config.numeralStyle),
            "AQI" to CountdownCalculator.applyNumeralStyle("${report.aqiUs}", config.numeralStyle)
        )
        val colW = (anchorX - panelLeft) / metrics.size
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 14f * d
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        val lblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedRegular
            textSize = 10f * d
            color = palette.secondaryText
            textAlign = Paint.Align.CENTER
        }
        val baseValY = rect.height() - padV - 14f * d
        metrics.forEachIndexed { idx, (lbl, v) ->
            val cx = panelLeft + colW * idx + colW / 2f
            canvas.drawText(v, cx, baseValY, valPaint)
            canvas.drawText(lbl, cx, baseValY + 13f * d, lblPaint)
        }
    }

    /**
     * 4×3 Large Expanded Weather Widget (generous height — zero squishing!).
     */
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
        val isRtlSys = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val padH = 20f * d
        val topLeftInset = if (isRtlSys) 30f * d else padH
        val topRightInset = if (!isRtlSys) 30f * d else padH
        val padTop = 16f * d
        val padBottom = 14f * d
        val iconSize = 38f * d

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
            val iconRight = rect.width() - topRightInset
            val iconRect = RectF(iconRight - iconSize, padTop + 2f * d, iconRight, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.left - 8f * d, padTop + 34f * d, tempPaint)
            val tempLeft = iconRect.left - 8f * d - tempPaint.measureText(tempStr)
            val maxCityW = (tempLeft - topLeftInset - 10f * d).coerceAtLeast(60f * d)
            val maxCondW = (tempLeft - padH - 10f * d).coerceAtLeast(70f * d)
            canvas.drawText(TextUtils.ellipsize(report.cityName, cityPaint, maxCityW, TextUtils.TruncateAt.END).toString(), topLeftInset, padTop + 15f * d, cityPaint)
            canvas.drawText(TextUtils.ellipsize(condLine, condPaint, maxCondW, TextUtils.TruncateAt.END).toString(), padH, padTop + 33f * d, condPaint)
        } else {
            val iconRect = RectF(topLeftInset, padTop + 2f * d, topLeftInset + iconSize, padTop + 2f * d + iconSize)
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)
            canvas.drawText(tempStr, iconRect.right + 8f * d, padTop + 34f * d, tempPaint)
            val tempRight = iconRect.right + 8f * d + tempPaint.measureText(tempStr)
            val maxCityW = (rect.width() - topRightInset - tempRight - 10f * d).coerceAtLeast(60f * d)
            val maxCondW = (rect.width() - padH - tempRight - 10f * d).coerceAtLeast(70f * d)
            canvas.drawText(TextUtils.ellipsize(report.cityName, cityPaint, maxCityW, TextUtils.TruncateAt.END).toString(), rect.width() - topRightInset, padTop + 15f * d, cityPaint)
            canvas.drawText(TextUtils.ellipsize(condLine, condPaint, maxCondW, TextUtils.TruncateAt.END).toString(), rect.width() - padH, padTop + 33f * d, condPaint)
        }

        // Airy 6-hour sparkline
        val sparkTop = padTop + 52f * d
        val sparkBottom = sparkTop + 56f * d
        drawHourlySparkline(canvas, padH, rect.width() - padH, sparkTop, sparkBottom, config, palette, accent, report, 6, d)

        // 4-Day Mini Forecast
        val dailyDays = report.daily.take(4)
        val daysTop = sparkBottom + 14f * d
        val daysBottom = rect.height() - padBottom
        if (dailyDays.isNotEmpty() && daysBottom - daysTop > 48f * d) {
            val rowH = (daysBottom - daysTop) / dailyDays.size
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
                val barLeft = rect.width() * 0.37f
                val barRight = rect.width() * 0.63f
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
        val isRtlSys = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val padH = 18f * d
        val topLeftInset = if (isRtlSys) 28f * d else padH
        val topRightInset = if (!isRtlSys) 28f * d else padH
        val padV = 15f * d
        val align = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isArabic) rect.width() - padH else padH

        val iconSize = 26f * d
        val iconRect = if (isArabic) {
            RectF(topLeftInset, padV - 1f * d, topLeftInset + iconSize, padV - 1f * d + iconSize)
        } else {
            RectF(rect.width() - topRightInset - iconSize, padV - 1f * d, rect.width() - topRightInset, padV - 1f * d + iconSize)
        }
        ThemeArtworkRenderer.drawWeatherIcon(context, canvas, report.condition, report.isDay, iconRect)

        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 12.5f * d
            color = palette.secondaryText
            textAlign = align
        }
        val cityAnchorX = if (isArabic) rect.width() - topRightInset else topLeftInset
        val cityMaxW = (rect.width() - topLeftInset - topRightInset - iconSize - 8f * d).coerceAtLeast(48f * d)
        val cityEllipsized = TextUtils.ellipsize(report.cityName, cityPaint, cityMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(cityEllipsized, cityAnchorX, padV + 13f * d, cityPaint)

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = (rect.height() * 0.34f).coerceIn(40f * d, 54f * d)
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = align
        }
        val tempY = rect.height() * 0.57f
        canvas.drawText(report.displayTemp(config.tempUnit, config.numeralStyle), anchorX, tempY, tempPaint)

        canvas.drawText(
            report.conditionLabel(isArabic),
            anchorX,
            tempY + 21f * d,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedSemiBold
                textSize = 12.5f * d
                color = accent
                textAlign = align
            }
        )
        canvas.drawText(
            report.displayHighLow(config.tempUnit, config.numeralStyle, isArabic),
            anchorX,
            rect.height() - padV,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 11f * d
                color = palette.secondaryText
                textAlign = align
            }
        )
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
        val ordered = if (config.isArabic) points.reversed() else points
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

        val linePath = Path().apply {
            moveTo(coords[0].first, coords[0].second)
            for (i in 0 until coords.lastIndex) {
                val (x1, y1, _) = coords[i]
                val (x2, y2, _) = coords[i + 1]
                val cx = (x1 + x2) / 2f
                cubicTo(cx, y1, cx, y2, x2, y2)
            }
        }
        val fillPath = Path(linePath).apply {
            lineTo(coords.last().first, curveBottom + 5f * d)
            lineTo(coords.first().first, curveBottom + 5f * d)
            close()
        }
        canvas.drawPath(
            fillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, curveTop, 0f, curveBottom + 5f * d,
                    ThemeArtworkRenderer.withAlpha(accent, 54),
                    ThemeArtworkRenderer.withAlpha(accent, 0),
                    Shader.TileMode.CLAMP
                )
            }
        )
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
            textSize = 9.8f * d
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        val hourPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedRegular
            textSize = 9f * d
            color = palette.secondaryText
            textAlign = Paint.Align.CENTER
        }
        val dotHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ThemeArtworkRenderer.withAlpha(accent, 65) }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }

        coords.forEach { (x, y, pt) ->
            canvas.drawCircle(x, y, 4.6f * d, dotHalo)
            canvas.drawCircle(x, y, 2.4f * d, dotPaint)
            canvas.drawText(formatTempValue(pt.tempC, config.tempUnit, config.numeralStyle), x, y - 5.5f * d, tempPaint)
            val hourTxt = if (pt.precipProb >= 30) {
                "${pt.hourLabel(config.language, config.numeralStyle)}·💧"
            } else {
                pt.hourLabel(config.language, config.numeralStyle)
            }
            canvas.drawText(hourTxt, x, bottom - 1.5f * d, hourPaint)
        }
    }
}
