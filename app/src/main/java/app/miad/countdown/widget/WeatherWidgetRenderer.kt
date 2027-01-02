package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.FullWeatherReport
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.WeatherWidgetConfig
import app.miad.countdown.data.formatTempValue
import kotlin.math.roundToInt

enum class WeatherWidgetSizeMode {
    COMPACT_2X2,
    WIDE_4X1,
    MEDIUM_4X2,
    LARGE_4X3;

    companion object {
        fun fromDp(widthDp: Int, heightDp: Int): WeatherWidgetSizeMode = when {
            heightDp < 105 && widthDp >= 175 -> WIDE_4X1
            widthDp < 210 -> COMPACT_2X2
            heightDp >= 210 -> LARGE_4X3
            else -> MEDIUM_4X2
        }
    }
}

object WeatherWidgetRenderer {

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
        val w = widthPx.coerceAtLeast(220)
        val h = heightPx.coerceAtLeast(112)
        val d = density.coerceIn(1.4f, 3.2f)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val nowMillis = System.currentTimeMillis()

        val effective = weatherConfig.effectiveConfig(countdownConfig)
        val skyAccent = effective.customAccentArgb ?: WidgetEditorialCanvas.ACCENT_WEATHER_SKY
        val cornerRadius = WidgetEditorialCanvas.resolveCornerRadius(effective.cornerRadiusDp, w, h, d)
        val useArt = WidgetEditorialCanvas.isArtBackdropEnabled(context)
        val phase = ThemeArtworkRenderer.currentDayPhase(nowMillis, context)
        val isDay = report?.isDay ?: ThemeArtworkRenderer.isCurrentlyDay(nowMillis, report?.toSnapshot(), context)
        val artRes = if (useArt) {
            ThemeArtworkRenderer.weatherPaintingResFor(report?.condition, phase, isDay)
        } else null

        WidgetEditorialCanvas.drawEditorialGlassSurface(
            canvas = canvas,
            width = w,
            height = h,
            cornerRadius = cornerRadius,
            accentColor = skyAccent,
            opacityFraction = effective.glassOpacity,
            artDrawableRes = artRes,
            useArtBackdrop = useArt,
            context = context,
            density = d
        )

        if (report == null) {
            drawPlaceholder(context, canvas, w.toFloat(), h.toFloat(), d, effective, skyAccent)
            drawRefreshPill(context, canvas, d, skyAccent)
            return bitmap
        }

        when (sizeMode) {
            WeatherWidgetSizeMode.COMPACT_2X2 -> drawSquare2x2(
                context, canvas, w.toFloat(), h.toFloat(), d, effective, skyAccent, report
            )
            WeatherWidgetSizeMode.WIDE_4X1 -> drawCompact4x1(
                context, canvas, w.toFloat(), h.toFloat(), d, effective, skyAccent, report
            )
            WeatherWidgetSizeMode.MEDIUM_4X2 -> drawExpanded4x2(
                context, canvas, w.toFloat(), h.toFloat(), d, effective, skyAccent, report, nowMillis
            )
            WeatherWidgetSizeMode.LARGE_4X3 -> drawLarge4x3(
                context, canvas, w.toFloat(), h.toFloat(), d, effective, skyAccent, report, nowMillis
            )
        }

        drawRefreshPill(context, canvas, d, skyAccent)
        return bitmap
    }

    /**
     * Physical top-left frosted "↻" refresh button matching `weather_widget_refresh_zone` (top|left).
     */
    private fun drawRefreshPill(
        context: Context,
        canvas: Canvas,
        d: Float,
        accent: Int
    ) {
        val margin = 9f * d
        val size = 21f * d
        val rect = RectF(margin, margin, margin + size, margin + size)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = WidgetEditorialCanvas.plexSemiBold(context)
            textSize = 11.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = rect,
            label = "↻",
            textPaint = paint,
            accentColor = accent,
            density = d
        )
    }

    private fun drawPlaceholder(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int
    ) {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = WidgetEditorialCanvas.plexSemiBold(context)
            textSize = 13f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = WidgetEditorialCanvas.plexMedium(context)
            textSize = 10f * d
            color = accent
            textAlign = Paint.Align.CENTER
        }
        val msg = if (config.isArabic) "طقس ميعاد" else "Miad Weather"
        val sub = if (config.isArabic) "اضغط ↻ للتحديث" else "Tap ↻ to update"
        canvas.drawText(msg, w * 0.5f, h * 0.46f, titlePaint)
        canvas.drawText(sub, w * 0.5f, h * 0.62f, subPaint)
    }

    /**
     * DEFAULT SQUARE 2×2 Editorial Weather Tile:
     * - Top: Refresh pill (left) + City name (right).
     * - Center: Bespoke `ic_weather_*` artwork + Bold Hero Temperature.
     * - Bottom: Condition label + High/Low strip.
     */
    private fun drawSquare2x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        skyAccent: Int,
        report: FullWeatherReport
    ) {
        val isAr = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        // Top: Refresh pill (left) + optional tiny Dust micro-badge + City name (right)
        val pad = 12f * d
        val topCy = 19.5f * d
        val dustBadgeRight = if (report.isDustAlert) {
            drawMicroBadge(
                context = context,
                canvas = canvas,
                left = 34f * d,
                centerY = topCy,
                label = if (isAr) "غبار" else "Dust",
                bgColor = Color.argb(56, 217, 160, 91),
                strokeColor = Color.argb(165, 245, 198, 122),
                textColor = Color.rgb(253, 230, 184),
                d = d
            ) + 4f * d
        } else {
            36f * d
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11.2f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = report.cityName,
            x = w - pad,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, cityPaint),
            maxWidthPx = (w - pad - dustBadgeRight).coerceAtLeast(38f * d),
            paint = cityPaint,
            minTextSizePx = 8.8f * d
        )

        // Center: Bespoke Weather Artwork + Bold Hero Temp
        val centerCy = h * 0.50f
        val iconSize = (h * 0.27f).coerceIn(32f * d, 46f * d)
        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (h * 0.255f).coerceIn(26f * d, 38f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.LEFT
        }
        val tempW = tempPaint.measureText(tempStr)
        val gap = 7f * d
        val pairW = iconSize + gap + tempW
        val pairStart = ((w - pairW) * 0.5f).coerceAtLeast(pad)

        val iconRect = RectF(pairStart, centerCy - iconSize * 0.5f, pairStart + iconSize, centerCy + iconSize * 0.5f)
        WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, report.condition, report.isDay, iconRect)

        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = tempStr,
            x = iconRect.right + gap,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(centerCy, tempPaint),
            maxWidthPx = (w - pad - iconRect.right - gap).coerceAtLeast(42f * d),
            paint = tempPaint,
            minTextSizePx = 20f * d
        )

        // Bottom: Condition + High / Low
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10.5f * d
            color = if (report.isDustAlert) Color.rgb(245, 206, 138) else skyAccent
            textAlign = Paint.Align.CENTER
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = report.conditionLabel(isAr),
            x = w * 0.5f,
            baselineY = h * 0.74f,
            maxWidthPx = w - pad * 2f,
            paint = condPaint,
            minTextSizePx = 8.5f * d
        )

        val hlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = report.displayHighLow(config.tempUnit, config.numeralStyle, isAr),
            x = w * 0.5f,
            baselineY = h - pad - 1f * d,
            maxWidthPx = w - pad * 2f,
            paint = hlPaint,
            minTextSizePx = 8.2f * d
        )
    }

    /**
     * COMPACT 4×1 Weather Ribbon:
     * - Left: Refresh pill + optional Dust / Yesterday Delta micro-badge.
     * - Right: Bespoke weather artwork + Bold Temp + City + Condition.
     */
    private fun drawCompact4x1(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        skyAccent: Int,
        report: FullWeatherReport
    ) {
        val isAr = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 14f * d

        // Right cluster: Bespoke icon + bold temp + city/condition stack
        val iconSize = (h * 0.52f).coerceIn(26f * d, 36f * d)
        val iconRight = w - padH
        val iconRect = RectF(iconRight - iconSize, (h - iconSize) * 0.5f, iconRight, (h + iconSize) * 0.5f)
        WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, report.condition, report.isDay, iconRect)

        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (h * 0.42f).coerceIn(21f * d, 30f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.RIGHT
        }
        val tempRight = iconRect.left - 8f * d
        val tempW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, tempStr, tempRight,
            WidgetEditorialCanvas.verticalCenterBaseline(h * 0.50f, tempPaint),
            w * 0.24f, tempPaint, 16f * d
        )

        val infoRight = tempRight - tempW - 10f * d
        val badgeRight = drawStatusBadgeIfAny(
            context = context,
            canvas = canvas,
            left = 36f * d,
            centerY = h * 0.34f,
            maxRight = infoRight - 58f * d,
            config = config,
            report = report,
            d = d
        )
        val infoLeft = (badgeRight?.plus(6f * d) ?: (38f * d)).coerceAtMost(infoRight - 48f * d)
        val infoMaxW = (infoRight - infoLeft).coerceAtLeast(48f * d)

        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (h * 0.22f).coerceIn(11.5f * d, 14.5f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, report.cityName, infoRight,
            WidgetEditorialCanvas.verticalCenterBaseline(h * 0.34f, cityPaint),
            infoMaxW, cityPaint, 9.5f * d
        )

        val subLine = "${report.conditionLabel(isAr)} · ${report.displayHighLow(config.tempUnit, config.numeralStyle, isAr)}"
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (h * 0.165f).coerceIn(9f * d, 10.8f * d)
            color = skyAccent
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, subLine, infoRight,
            WidgetEditorialCanvas.verticalCenterBaseline(h * 0.68f, subPaint),
            (infoRight - 38f * d).coerceAtLeast(60f * d), subPaint, 8f * d
        )
    }

    /**
     * EXPANDED 4×2 Weather Dashboard:
     * - Top half: Bespoke icon + Bold Hero Temp + City + Condition + High/Low + Dust/Delta pill.
     * - Hairline divider.
     * - Bottom half: Clean 5-Hour Forecast Strip with mini bespoke `ic_weather_*` icons!
     */
    private fun drawExpanded4x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        skyAccent: Int,
        report: FullWeatherReport,
        nowMillis: Long
    ) {
        val isAr = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 15f * d
        val divY = h * 0.54f
        val topMidY = divY * 0.52f

        // Top-right: Bespoke weather icon + bold temp
        val iconSize = (divY * 0.56f).coerceIn(30f * d, 42f * d)
        val iconRect = RectF(w - padH - iconSize, topMidY - iconSize * 0.5f, w - padH, topMidY + iconSize * 0.5f)
        WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, report.condition, report.isDay, iconRect)

        val tempStr = report.displayTemp(config.tempUnit, config.numeralStyle)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (divY * 0.44f).coerceIn(24f * d, 34f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.RIGHT
        }
        val tempRight = iconRect.left - 8f * d
        val tempW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, tempStr, tempRight,
            WidgetEditorialCanvas.verticalCenterBaseline(topMidY, tempPaint),
            w * 0.28f, tempPaint, 18f * d
        )

        // Middle-left (to the right of ↻ pill): City + Condition + High/Low + optional Dust/Delta pill
        val metaLeft = 38f * d
        val metaRight = tempRight - tempW - 10f * d
        val metaMaxW = (metaRight - metaLeft).coerceAtLeast(60f * d)

        // Optional Dust or Yesterday Delta pill neatly anchored below the refresh pill on the left
        drawStatusBadgeIfAny(
            context = context,
            canvas = canvas,
            left = 9f * d,
            centerY = (divY - 14f * d).coerceAtLeast(38f * d),
            maxRight = metaRight - 42f * d,
            config = config,
            report = report,
            d = d
        )

        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 13f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, report.cityName, metaRight,
            WidgetEditorialCanvas.verticalCenterBaseline(topMidY - 12f * d, cityPaint),
            metaMaxW, cityPaint, 10f * d
        )
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10.5f * d
            color = skyAccent
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, report.conditionLabel(isAr), metaRight,
            WidgetEditorialCanvas.verticalCenterBaseline(topMidY + 3f * d, condPaint),
            metaMaxW, condPaint, 8.5f * d
        )
        val hlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, report.displayHighLow(config.tempUnit, config.numeralStyle, isAr), metaRight,
            WidgetEditorialCanvas.verticalCenterBaseline(topMidY + 17f * d, hlPaint),
            metaMaxW, hlPaint, 8f * d
        )

        WidgetEditorialCanvas.drawHairlineDivider(canvas, padH, w - padH, divY, d)

        // Bottom 5-hour forecast strip
        drawHourlyStrip(
            context = context,
            canvas = canvas,
            left = padH,
            right = w - padH,
            top = divY + 4f * d,
            bottom = h - 7f * d,
            d = d,
            config = config,
            report = report,
            nowMillis = nowMillis,
            maxSlots = 5
        )
    }

    /**
     * Draws a warm sand-tinted "غبار" micro-badge during active dust/Khamsin alerts,
     * or a subtle cooler/warmer yesterday-delta pill when `|yesterdayDeltaC| >= 2` and space permits.
     * Returns the pill's right edge in px, or `null` if nothing was drawn.
     */
    private fun drawStatusBadgeIfAny(
        context: Context,
        canvas: Canvas,
        left: Float,
        centerY: Float,
        maxRight: Float,
        config: MiadConfig,
        report: FullWeatherReport,
        d: Float
    ): Float? {
        val isAr = config.isArabic
        if (report.isDustAlert) {
            val label = if (isAr) "غبار" else "Dust"
            val estW = measureMicroBadgeWidth(context, label, d)
            if (left + estW > maxRight) return null
            return drawMicroBadge(
                context = context,
                canvas = canvas,
                left = left,
                centerY = centerY,
                label = label,
                bgColor = Color.argb(56, 217, 160, 91),
                strokeColor = Color.argb(165, 245, 198, 122),
                textColor = Color.rgb(253, 230, 184),
                d = d
            )
        }
        val delta = report.yesterdayDeltaC ?: return null
        val absDelta = kotlin.math.abs(delta)
        if (absDelta < 2) return null
        val deltaNum = CountdownCalculator.applyNumeralStyle(absDelta.toString(), config.numeralStyle)
        val label = if (delta < 0) {
            if (isAr) "أبرد $deltaNum°" else "${deltaNum}° cooler"
        } else {
            if (isAr) "أدفأ $deltaNum°" else "${deltaNum}° warmer"
        }
        val estW = measureMicroBadgeWidth(context, label, d)
        if (left + estW > maxRight) return null
        return if (delta < 0) {
            drawMicroBadge(
                context = context,
                canvas = canvas,
                left = left,
                centerY = centerY,
                label = label,
                bgColor = Color.argb(48, 96, 165, 250),
                strokeColor = Color.argb(145, 147, 197, 253),
                textColor = Color.rgb(219, 234, 254),
                d = d
            )
        } else {
            drawMicroBadge(
                context = context,
                canvas = canvas,
                left = left,
                centerY = centerY,
                label = label,
                bgColor = Color.argb(48, 251, 146, 60),
                strokeColor = Color.argb(145, 253, 186, 116),
                textColor = Color.rgb(255, 237, 213),
                d = d
            )
        }
    }

    private fun measureMicroBadgeWidth(context: Context, label: String, d: Float): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = WidgetEditorialCanvas.plexSemiBold(context)
            textSize = 8.4f * d
        }
        return paint.measureText(label) + 12f * d
    }

    private fun drawMicroBadge(
        context: Context,
        canvas: Canvas,
        left: Float,
        centerY: Float,
        label: String,
        bgColor: Int,
        strokeColor: Int,
        textColor: Int,
        d: Float
    ): Float {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = WidgetEditorialCanvas.plexSemiBold(context)
            textSize = 8.4f * d
            color = textColor
            textAlign = Paint.Align.CENTER
        }
        val textW = textPaint.measureText(label)
        val pillW = textW + 11f * d
        val pillH = 15.5f * d
        val rect = RectF(left, centerY - pillH * 0.5f, left + pillW, centerY + pillH * 0.5f)
        val radius = pillH * 0.5f
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = bgColor
            }
        )
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.85f * d
                color = strokeColor
            }
        )
        canvas.drawText(
            label,
            rect.centerX(),
            WidgetEditorialCanvas.verticalCenterBaseline(centerY, textPaint),
            textPaint
        )
        return rect.right
    }

    /**
     * LARGE 4×3 Weather Card: Hero + 5-Hour Strip + 3-Day Summary + Humidity/Wind metrics.
     */
    private fun drawLarge4x3(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        skyAccent: Int,
        report: FullWeatherReport,
        nowMillis: Long
    ) {
        val isAr = config.isArabic
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 16f * d
        val heroH = h * 0.36f
        val hourlyH = h * 0.30f

        // Reuse Expanded 4x2 top + hourly strip inside upper 66%
        drawExpanded4x2(context, canvas, w, heroH + hourlyH, d, config, skyAccent, report, nowMillis)

        val div2Y = heroH + hourlyH + 2f * d
        WidgetEditorialCanvas.drawHairlineDivider(canvas, padH, w - padH, div2Y, d)

        // Bottom 32%: 3-day mini forecast + quiet humidity/wind footer
        val days = report.daily.take(3)
        val rowTop = div2Y + 8f * d
        val footerH = 18f * d
        val rowsAreaH = (h - 10f * d - footerH - rowTop).coerceAtLeast(36f * d)
        val rowH = rowsAreaH / days.size.coerceAtLeast(1)

        val dayPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.5f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val rangePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }

        days.forEachIndexed { idx, day ->
            val cy = rowTop + rowH * (idx + 0.5f)
            val label = day.dayName(idx, isAr, report.utcOffsetSeconds)
            val hi = formatTempValue(day.maxTempC, config.tempUnit, config.numeralStyle)
            val lo = formatTempValue(day.minTempC, config.tempUnit, config.numeralStyle)
            val iconS = 15f * d
            val ir = RectF(w * 0.5f - iconS * 0.5f, cy - iconS * 0.5f, w * 0.5f + iconS * 0.5f, cy + iconS * 0.5f)
            WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, day.condition, true, ir)

            canvas.drawText(label, if (isAr) w - padH else padH, WidgetEditorialCanvas.verticalCenterBaseline(cy, dayPaint), dayPaint)
            canvas.drawText("$hi / $lo", if (isAr) padH else w - padH, WidgetEditorialCanvas.verticalCenterBaseline(cy, rangePaint), rangePaint)
        }

        val humStr = CountdownCalculator.applyNumeralStyle("${report.humidity}%", config.numeralStyle)
        val windStr = CountdownCalculator.applyNumeralStyle("${report.windKmh.roundToInt()}", config.numeralStyle)
        val feelsStr = report.displayFeelsLike(config.tempUnit, config.numeralStyle)
        val metrics = if (isAr) {
            "الإحساس $feelsStr  ·  الرطوبة $humStr  ·  الرياح $windStr كم/س"
        } else {
            "Feels $feelsStr  ·  Humidity $humStr  ·  Wind $windStr km/h"
        }
        val metricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.5f * d
            color = skyAccent
            textAlign = Paint.Align.CENTER
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, metrics, w * 0.5f, h - 9f * d, w - padH * 2f, metricPaint, 8f * d
        )
    }

    private fun drawHourlyStrip(
        context: Context,
        canvas: Canvas,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        d: Float,
        config: MiadConfig,
        report: FullWeatherReport,
        nowMillis: Long,
        maxSlots: Int
    ) {
        val upcoming = report.hourly.filter { it.epochMillis >= nowMillis - 30 * 60_000L }.take(maxSlots)
            .ifEmpty { report.hourly.take(maxSlots) }
        if (upcoming.isEmpty()) return

        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val bandH = (bottom - top).coerceAtLeast(36f * d)
        val slotW = (right - left) / upcoming.size
        val iconSize = (bandH * 0.34f).coerceIn(14f * d, 20f * d)

        val hourPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.2f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.8f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }

        val ordered = if (config.isArabic) upcoming.reversed() else upcoming
        ordered.forEachIndexed { idx, pt ->
            val cx = left + slotW * (idx + 0.5f)
            val hrLabel = pt.hourLabel(config.language, config.numeralStyle, report.utcOffsetSeconds)
            val tLabel = formatTempValue(pt.tempC, config.tempUnit, config.numeralStyle)

            canvas.drawText(hrLabel, cx, top + bandH * 0.22f, hourPaint)

            val iconCy = top + bandH * 0.52f
            val ir = RectF(cx - iconSize * 0.5f, iconCy - iconSize * 0.5f, cx + iconSize * 0.5f, iconCy + iconSize * 0.5f)
            WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, pt.condition, pt.isDay, ir)

            canvas.drawText(tLabel, cx, top + bandH * 0.90f, tempPaint)
        }
    }
}
