package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.CountdownSnapshot
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ThemeQuotes
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.data.WidgetLayoutStyle
import kotlin.math.ceil
import kotlin.math.min

enum class WidgetSizeMode {
    COMPACT_2X2,
    MEDIUM_4X2,
    WIDE_4X1;

    companion object {
        fun fromDp(widthDp: Int, heightDp: Int): WidgetSizeMode {
            return when {
                heightDp < 102 && widthDp >= 175 -> WIDE_4X1
                widthDp < 210 -> COMPACT_2X2
                heightDp < 108 -> WIDE_4X1
                else -> MEDIUM_4X2
            }
        }
    }
}

object WidgetBitmapRenderer {

    fun render(
        context: Context,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        widthPx: Int,
        heightPx: Int,
        sizeMode: WidgetSizeMode,
        density: Float = context.resources.displayMetrics.density,
        weather: WeatherSnapshot? = null
    ): Bitmap {
        val w = widthPx.coerceAtLeast(220)
        val h = heightPx.coerceAtLeast(112)
        val d = density.coerceIn(1.4f, 3.2f)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val nowMillis = System.currentTimeMillis()

        val accent = config.customAccentArgb ?: WidgetEditorialCanvas.ACCENT_COUNTDOWN_GOLD
        val cornerRadius = WidgetEditorialCanvas.resolveCornerRadius(config.cornerRadiusDp, w, h, d)
        val useArt = WidgetEditorialCanvas.isArtBackdropEnabled(context)
        val isDay = ThemeArtworkRenderer.isCurrentlyDay(nowMillis, weather, context)
        val artRes = if (useArt) ThemeArtworkRenderer.paintingResFor(config.theme, isDay) else null

        WidgetEditorialCanvas.drawEditorialGlassSurface(
            canvas = canvas,
            width = w,
            height = h,
            cornerRadius = cornerRadius,
            accentColor = accent,
            opacityFraction = config.glassOpacity,
            artDrawableRes = artRes,
            useArtBackdrop = useArt,
            context = context,
            density = d
        )

        when (sizeMode) {
            WidgetSizeMode.COMPACT_2X2 -> drawCompact2x2(
                context, canvas, w.toFloat(), h.toFloat(), d, config, accent, snapshot
            )
            WidgetSizeMode.WIDE_4X1 -> drawWide4x1(
                context, canvas, w.toFloat(), h.toFloat(), d, config, accent, snapshot
            )
            WidgetSizeMode.MEDIUM_4X2 -> when (config.layoutStyle) {
                WidgetLayoutStyle.DAYS_DOT_GRID -> drawDaysDotGrid4x2(
                    context, canvas, w.toFloat(), h.toFloat(), d, config, accent, snapshot
                )
                else -> drawEditorial4x2(
                    context, canvas, w.toFloat(), h.toFloat(), d, config, accent, snapshot, weather, nowMillis
                )
            }
        }

        return bitmap
    }

    /**
     * DEFAULT 2×2 Editorial Hero Tile:
     * - Top: Clean event title.
     * - Center: Sleek champagne-gold progress ring framing oversized Hero Days + unit.
     * - Bottom: Crisp Hours · Minutes subline + target date.
     */
    private fun drawCompact2x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        snapshot: CountdownSnapshot
    ) {
        val isAr = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val pad = 12f * d
        val availW = (w - pad * 2f).coerceAtLeast(60f * d)

        // Top event title
        val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
        val title = CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        val topCy = pad + 7f * d
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = title,
            x = w * 0.5f,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, titlePaint),
            maxWidthPx = availW,
            paint = titlePaint,
            minTextSizePx = 8.5f * d
        )

        // Center Hero Progress Ring + Days
        val ringCx = w * 0.5f
        val ringCy = h * 0.51f
        val ringR = min(availW * 0.36f, h * 0.285f).coerceIn(24f * d, 42f * d)

        WidgetEditorialCanvas.drawProgressRing(
            canvas = canvas,
            cx = ringCx,
            cy = ringCy,
            radius = ringR,
            strokeWidth = 3.0f * d,
            progress = snapshot.progress.coerceAtLeast(0.03f),
            activeColor = accent
        )

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isAr)
        val daysPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) tfBold else tfMedium
            textSize = (ringR * 0.84f).coerceIn(18f * d, 30f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = daysStr,
            x = ringCx,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(ringCy - ringR * 0.14f, daysPaint),
            maxWidthPx = ringR * 1.58f,
            paint = daysPaint,
            minTextSizePx = 14f * d
        )

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (ringR * 0.29f).coerceIn(8.5f * d, 11f * d)
            color = accent
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(dayUnit, ringCx, ringCy + ringR * 0.52f, unitPaint)

        // Bottom crisp Hours · Minutes
        val hrsStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val minsStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val hmLabel = if (isAr) "$hrsStr س · $minsStr د" else "${hrsStr}h · ${minsStr}m"
        val hmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = hmLabel,
            x = w * 0.5f,
            baselineY = h - pad - 2f * d,
            maxWidthPx = availW,
            paint = hmPaint,
            minTextSizePx = 8.2f * d
        )
    }

    /**
     * COMPACT 4×1 Countdown Ribbon:
     * - Start side: Event title + target date + ultra-slim gold progress bar.
     * - End side: Bold Hero Days + compact Hours · Minutes subline.
     */
    private fun drawWide4x1(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        snapshot: CountdownSnapshot
    ) {
        val isAr = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 15f * d
        val splitX = if (isAr) w * 0.36f else w * 0.64f

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isAr)
        val hrsStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val minsStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val hmLabel = if (isAr) "$hrsStr س · $minsStr د" else "${hrsStr}h · ${minsStr}m"

        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) tfBold else tfMedium
            textSize = (h * 0.34f).coerceIn(17f * d, 24f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val hmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (h * 0.165f).coerceIn(9f * d, 11f * d)
            color = accent
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }

        val heroAnchorX = if (isAr) padH else w - padH
        val heroMaxW = (w * 0.35f - padH).coerceAtLeast(64f * d)
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = "$daysStr $dayUnit",
            x = heroAnchorX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(h * 0.38f, heroPaint),
            maxWidthPx = heroMaxW,
            paint = heroPaint,
            minTextSizePx = 13f * d
        )
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = hmLabel,
            x = heroAnchorX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(h * 0.72f, hmPaint),
            maxWidthPx = heroMaxW,
            paint = hmPaint,
            minTextSizePx = 8f * d
        )

        // Subtle vertical divider
        canvas.drawLine(
            splitX, h * 0.20f, splitX, h * 0.80f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(28, 255, 255, 255)
                strokeWidth = 0.85f * d
            }
        )

        // Title + target date + slim progress bar on main side
        val mainLeft = if (isAr) splitX + 10f * d else padH
        val mainRight = if (isAr) w - padH else splitX - 10f * d
        val mainW = (mainRight - mainLeft).coerceAtLeast(70f * d)
        val mainAnchorX = if (isAr) mainRight else mainLeft

        val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
        val title = CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (h * 0.23f).coerceIn(12f * d, 15f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = title,
            x = mainAnchorX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(h * 0.34f, titlePaint),
            maxWidthPx = mainW,
            paint = titlePaint,
            minTextSizePx = 10f * d
        )

        val dateStr = CountdownCalculator.formatDate(config.targetEpochMillis, config.language, config.numeralStyle)
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = dateStr,
            x = mainAnchorX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(h * 0.57f, subPaint),
            maxWidthPx = mainW,
            paint = subPaint,
            minTextSizePx = 8f * d
        )

        val barH = 3.4f * d
        val barTop = h * 0.76f
        WidgetEditorialCanvas.drawProgressBar(
            canvas = canvas,
            rect = RectF(mainLeft, barTop, mainRight, barTop + barH),
            progress = snapshot.progress.coerceAtLeast(0.02f),
            isRtl = isAr,
            activeColor = accent,
            secondaryActiveColor = WidgetEditorialCanvas.blend(accent, Color.WHITE, 0.30f)
        )
    }

    /**
     * EXPANDED 4×2 Editorial Hero Card:
     * - Top: Event title + Target Date (or optional Weather with bespoke bitmap icon).
     * - Middle: Oversized Hero Days + vertical hairline + Hours & Minutes stack.
     * - Progress: Slim champagne-gold progress bar + smart progress label.
     * - Optional bottom Amiri dhikr line with "↻" shuffle cue.
     */
    private fun drawEditorial4x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        snapshot: CountdownSnapshot,
        weather: WeatherSnapshot?,
        nowMillis: Long
    ) {
        val isAr = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)
        val tfAmiri = WidgetEditorialCanvas.amiriRegular(context)

        val padH = 17f * d
        val padTop = 12f * d
        val padBottom = 10f * d
        val availW = (w - padH * 2f).coerceAtLeast(100f * d)

        // 1. Header Row
        val headerCy = padTop + 8f * d
        val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
        val titleText = CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
        val showWeather = config.showWeather && weather != null
        val metaText = when {
            showWeather && weather != null -> weather.displayTemp(config.tempUnit, config.numeralStyle)
            snapshot.isReached -> if (isAr) "منذ الوصول" else "ELAPSED"
            else -> CountdownCalculator.formatDate(config.targetEpochMillis, config.language, config.numeralStyle)
        }

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 12f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        var metaUsedW = 0f
        if (showWeather && weather != null) {
            val iconSize = 16f * d
            if (isAr) {
                val ir = RectF(padH, headerCy - iconSize * 0.5f, padH + iconSize, headerCy + iconSize * 0.5f)
                WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, weather.condition, weather.isDay, ir)
                val tw = WidgetEditorialCanvas.drawFittedSingleLine(
                    canvas, metaText, ir.right + 4f * d,
                    WidgetEditorialCanvas.verticalCenterBaseline(headerCy, metaPaint), 54f * d, metaPaint, 9f * d
                )
                metaUsedW = iconSize + 4f * d + tw + 10f * d
            } else {
                val ir = RectF(w - padH - iconSize, headerCy - iconSize * 0.5f, w - padH, headerCy + iconSize * 0.5f)
                WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, weather.condition, weather.isDay, ir)
                val tw = WidgetEditorialCanvas.drawFittedSingleLine(
                    canvas, metaText, ir.left - 4f * d,
                    WidgetEditorialCanvas.verticalCenterBaseline(headerCy, metaPaint), 54f * d, metaPaint, 9f * d
                )
                metaUsedW = iconSize + 4f * d + tw + 10f * d
            }
        } else {
            val tw = WidgetEditorialCanvas.drawFittedSingleLine(
                canvas, metaText, if (isAr) padH else w - padH,
                WidgetEditorialCanvas.verticalCenterBaseline(headerCy, metaPaint), availW * 0.42f, metaPaint, 8.8f * d
            )
            metaUsedW = tw + 10f * d
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, titleText, if (isAr) w - padH else padH,
            WidgetEditorialCanvas.verticalCenterBaseline(headerCy, titlePaint),
            (availW - metaUsedW).coerceAtLeast(60f * d), titlePaint, 9.5f * d
        )

        // Reserve bottom space for optional Dhikr + progress bar
        val showDhikr = config.showDailyQuote && !config.minimalMode
        val dhikrBandH = if (showDhikr) 22f * d else 0f
        val progressBandH = if (config.showProgressBar) 16f * d else 0f
        val contentTop = headerCy + 12f * d
        val contentBottom = h - padBottom - dhikrBandH - progressBandH
        val midCy = (contentTop + contentBottom) * 0.5f

        // 2. Middle Hero: Days on start side + hairline divider + Hours & Minutes on opposite side
        val divX = if (isAr) w * 0.42f else w * 0.58f
        canvas.drawLine(
            divX, contentTop + 6f * d, divX, contentBottom - 6f * d,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(30, 255, 255, 255)
                strokeWidth = 0.9f * d
            }
        )

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isAr)
        val daysPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) tfBold else tfMedium
            textSize = ((contentBottom - contentTop) * 0.62f).coerceIn(28f * d, 42f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val unitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 12f * d
            color = accent
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        val heroMaxW = (if (isAr) w - padH - divX - 12f * d else divX - padH - 12f * d).coerceAtLeast(60f * d)
        val daysBaseline = WidgetEditorialCanvas.verticalCenterBaseline(midCy - 3f * d, daysPaint)
        val drawnDaysW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, daysStr, if (isAr) w - padH else padH, daysBaseline, heroMaxW * 0.72f, daysPaint, 20f * d
        )
        val unitX = if (isAr) w - padH - drawnDaysW - 7f * d else padH + drawnDaysW + 7f * d
        canvas.drawText(dayUnit, unitX, daysBaseline - 2f * d, unitPaint)

        // Hours & Minutes Stack
        val hrsStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val minsStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val hrsLabel = if (isAr) "$hrsStr ساعة" else "$hrsStr hrs"
        val minsLabel = if (isAr) "$minsStr دقيقة" else "$minsStr min"
        val hmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 14.5f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val hmSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 11.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val hmX = if (isAr) padH else w - padH
        val hmMaxW = (if (isAr) divX - padH - 10f * d else w - padH - divX - 10f * d).coerceAtLeast(56f * d)
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, hrsLabel, hmX,
            WidgetEditorialCanvas.verticalCenterBaseline(midCy - 9f * d, hmPaint), hmMaxW, hmPaint, 11f * d
        )
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, minsLabel, hmX,
            WidgetEditorialCanvas.verticalCenterBaseline(midCy + 10f * d, hmSubPaint), hmMaxW, hmSubPaint, 9.5f * d
        )

        // 3. Slim Progress Bar + smart progress label
        if (config.showProgressBar) {
            val barH = 3.5f * d
            val progY = contentBottom + 5f * d
            val smartLabel = CountdownCalculator.smartProgressLabel(config, snapshot)
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfMedium
                textSize = 9.2f * d
                color = WidgetEditorialCanvas.INK_SECONDARY
                textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            val labelW = labelPaint.measureText(smartLabel).coerceAtMost(availW * 0.38f)
            val barLeft = if (isAr) padH + labelW + 10f * d else padH
            val barRight = if (isAr) w - padH else w - padH - labelW - 10f * d
            WidgetEditorialCanvas.drawProgressBar(
                canvas = canvas,
                rect = RectF(barLeft, progY, barRight, progY + barH),
                progress = snapshot.progress.coerceAtLeast(0.02f),
                isRtl = isAr,
                activeColor = accent,
                secondaryActiveColor = WidgetEditorialCanvas.blend(accent, Color.WHITE, 0.32f)
            )
            WidgetEditorialCanvas.drawFittedSingleLine(
                canvas, smartLabel, if (isAr) padH else w - padH,
                WidgetEditorialCanvas.verticalCenterBaseline(progY + barH * 0.5f, labelPaint),
                labelW + 4f * d, labelPaint, 7.8f * d
            )
        }

        // 4. Optional quiet Amiri Dhikr footer
        if (showDhikr) {
            val divY = h - padBottom - dhikrBandH + 2f * d
            WidgetEditorialCanvas.drawHairlineDivider(canvas, padH, w - padH, divY, d)
            val dhikrLine = CountdownCalculator.applyNumeralStyle(
                ThemeQuotes.getDailyLine(context, config, snapshot, nowMillis),
                config.numeralStyle
            )
            val dhikrCy = (divY + h - padBottom * 0.5f) * 0.5f
            val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfAmiri
                textSize = 12f * d
                color = WidgetEditorialCanvas.INK_PRIMARY
                textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            WidgetEditorialCanvas.drawFittedSingleLine(
                canvas, dhikrLine, if (isAr) w - padH else padH,
                WidgetEditorialCanvas.verticalCenterBaseline(dhikrCy, dhikrPaint),
                availW - 18f * d, dhikrPaint, 9.5f * d
            )
            val cuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfMedium
                textSize = 11f * d
                color = WidgetEditorialCanvas.withAlpha(accent, 195)
                textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            canvas.drawText(
                "↻",
                if (isAr) padH else w - padH,
                WidgetEditorialCanvas.verticalCenterBaseline(dhikrCy, cuePaint),
                cuePaint
            )
        }
    }

    /**
     * Sleek Obsidian-Gold Editorial Days Dot Grid (4×2) when user selects DAYS_DOT_GRID style.
     */
    private fun drawDaysDotGrid4x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        snapshot: CountdownSnapshot
    ) {
        val isAr = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 16f * d
        val padV = 12f * d
        val topCy = padV + 8f * d

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isAr)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = 15f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 12f * d
            color = accent
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val daysW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, "$daysStr $dayUnit", if (isAr) padH else w - padH,
            WidgetEditorialCanvas.verticalCenterBaseline(topCy, heroPaint), w * 0.40f, heroPaint, 11f * d
        )
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas, CountdownCalculator.applyNumeralStyle(config.title, config.numeralStyle),
            if (isAr) w - padH else padH,
            WidgetEditorialCanvas.verticalCenterBaseline(topCy, titlePaint),
            (w - padH * 2f - daysW - 10f * d).coerceAtLeast(60f * d), titlePaint, 9.5f * d
        )

        val totalDots = snapshot.totalDays.coerceIn(7, 120)
        val elapsed = snapshot.elapsedDays.coerceIn(0, totalDots)
        val cols = when {
            totalDots <= 20 -> 10
            totalDots <= 45 -> 15
            else -> 20
        }
        val rows = ceil(totalDots.toFloat() / cols).toInt().coerceAtLeast(1)

        val gridTop = topCy + 14f * d
        val gridBottom = h - padV - 14f * d
        val gridW = w - padH * 2f
        val gridH = (gridBottom - gridTop).coerceAtLeast(36f * d)
        val cellW = gridW / cols
        val cellH = gridH / rows
        val dotR = (min(cellW, cellH) * 0.28f).coerceIn(1.8f * d, 4.2f * d)

        val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) }

        for (i in 0 until totalDots) {
            val r = i / cols
            val c = i % cols
            val colDraw = if (isAr) (cols - 1 - c) else c
            val cx = padH + cellW * (colDraw + 0.5f)
            val cy = gridTop + cellH * (r + 0.5f)
            canvas.drawCircle(cx, cy, dotR, if (i < elapsed) filledPaint else emptyPaint)
        }

        val footPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.2f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(CountdownCalculator.smartProgressLabel(config, snapshot), w * 0.5f, h - padV + 1f * d, footPaint)
    }
}
