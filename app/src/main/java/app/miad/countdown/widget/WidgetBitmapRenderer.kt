package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
import app.miad.countdown.data.CountdownSnapshot
import app.miad.countdown.data.MiadConfig
import kotlin.math.min
import kotlin.math.roundToInt

enum class WidgetSizeMode {
    COMPACT_2X2,
    MEDIUM_4X2,
    WIDE_4X1;

    companion object {
        fun fromDp(widthDp: Int, heightDp: Int): WidgetSizeMode {
            return when {
                heightDp < 88 -> WIDE_4X1
                widthDp < 230 -> COMPACT_2X2
                else -> MEDIUM_4X2
            }
        }
    }
}

object WidgetBitmapRenderer {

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
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        widthPx: Int,
        heightPx: Int,
        sizeMode: WidgetSizeMode,
        density: Float = context.resources.displayMetrics.density
    ): Bitmap {
        ensureFonts(context)
        val w = widthPx.coerceAtLeast(240)
        val h = heightPx.coerceAtLeast(110)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val d = density.coerceIn(1.5f, 3.5f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val cornerRadius = (26f * d).coerceAtMost(min(w, h) * 0.30f)

        drawSurface(canvas, rect, cornerRadius, config, snapshot, d)

        when (sizeMode) {
            WidgetSizeMode.MEDIUM_4X2 -> drawMediumEditorial(canvas, rect, config, snapshot, d)
            WidgetSizeMode.COMPACT_2X2 -> drawCompactEditorial(canvas, rect, config, snapshot, d)
            WidgetSizeMode.WIDE_4X1 -> drawWideEditorial(canvas, rect, config, snapshot, d)
        }

        return bitmap
    }

    private fun drawSurface(
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val theme = config.theme
        val alphaInt = (config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Clean editorial vertical gradient
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, rect.height(),
                withAlpha(theme.bgTop, alphaInt),
                withAlpha(theme.bgBottom, alphaInt),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, basePaint)

        // Subtle frosted glass sheen only on Frost theme
        if (theme.isGlass) {
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, rect.width() * 0.55f, rect.height() * 0.7f,
                    Color.argb(30, 255, 255, 255),
                    Color.argb(0, 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, sheenPaint)
        }

        // Restrained celebratory sparkles when target date is reached
        if (snapshot.isCelebrationActive) {
            drawSubtleCelebration(canvas, rect, config.effectiveAccent, d)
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
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            shader = LinearGradient(
                0f, 0f, 0f, rect.height(),
                theme.borderTop,
                theme.borderBottom,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(borderRect, cornerRadius, cornerRadius, borderPaint)
    }

    private fun drawSubtleCelebration(canvas: Canvas, rect: RectF, accent: Int, d: Float) {
        val colors = listOf(
            accent,
            Color.parseColor("#E0A96D"),
            Color.parseColor("#9BC0FF"),
            Color.parseColor("#6EE7B7")
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val spots = listOf(
            0.06f to 0.14f, 0.11f to 0.24f, 0.89f to 0.16f, 0.94f to 0.29f,
            0.07f to 0.76f, 0.92f to 0.73f, 0.24f to 0.10f, 0.74f to 0.11f
        )
        spots.forEachIndexed { idx, (px, py) ->
            paint.color = withAlpha(colors[idx % colors.size], 185)
            val x = rect.width() * px
            val y = rect.height() * py
            canvas.drawCircle(x, y, (1.6f + (idx % 2) * 1.1f) * d, paint)
        }
    }

    /**
     * 4×2 Editorial Hero Layout:
     * - True RTL mirroring for Arabic vs LTR for English
     * - One unmistakable focal hero number (Days)
     * - Quiet stacked Hours & Minutes on the opposite side with hairline divider
     * - Creative dotted/tick editorial timeline along the bottom
     */
    private fun drawMediumEditorial(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val theme = config.theme
        val accent = config.effectiveAccent
        val isArabic = config.isArabic
        val padH = 20f * d
        val padTop = 16f * d
        val padBottom = 16f * d

        // 1. Header row: Title (start edge) + Subtle state/date dot (end edge)
        val titleText = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12.5f * d
            color = theme.secondaryText
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val stateLabel = when {
            snapshot.isCelebrationActive -> if (isArabic) "اليوم" else "TODAY"
            snapshot.isReached -> if (isArabic) "عدّى منذ" else "ELAPSED"
            else -> CountdownCalculator.formatDate(
                config.targetEpochMillis,
                config.language,
                config.numeralStyle
            )
        }
        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11f * d
            color = withAlpha(theme.secondaryText, 195)
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val headerY = padTop + 11f * d
        val stateWidth = datePaint.measureText(stateLabel) + 14f * d
        val maxTitleW = (rect.width() - padH * 2f - stateWidth).coerceAtLeast(80f * d)
        val ellipsizedTitle = TextUtils.ellipsize(
            titleText,
            titlePaint,
            maxTitleW,
            TextUtils.TruncateAt.END
        ).toString()

        if (isArabic) {
            canvas.drawText(ellipsizedTitle, rect.width() - padH, headerY, titlePaint)
            canvas.drawText(stateLabel, padH, headerY, datePaint)
        } else {
            canvas.drawText(ellipsizedTitle, padH, headerY, titlePaint)
            canvas.drawText(stateLabel, rect.width() - padH, headerY, datePaint)
        }

        // 2. Hero Middle Area
        val timelineReserve = if (config.showProgressBar) 30f * d else 8f * d
        val centerTop = headerY + 12f * d
        val centerBottom = rect.height() - padBottom - timelineReserve
        val centerY = (centerTop + centerBottom) / 2f

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, minWidth = 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val hoursStr = CountdownCalculator.formatDigits(snapshot.hours, minWidth = 2, config.numeralStyle)
        val hourUnit = CountdownCalculator.hourUnitLabel(snapshot.hours, isArabic)
        val minsStr = CountdownCalculator.formatDigits(snapshot.minutes, minWidth = 2, config.numeralStyle)
        val minUnit = CountdownCalculator.minuteUnitLabel(snapshot.minutes, isArabic)

        val heroSize = ((centerBottom - centerTop) * 0.90f).coerceIn(42f * d, 62f * d)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedBold
            textSize = heroSize
            color = theme.primaryText
            letterSpacing = -0.04f
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val heroUnitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 13.5f * d
            color = accent
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        val heroBaseline = centerY - (heroPaint.fontMetrics.ascent + heroPaint.fontMetrics.descent) / 2f - 2f * d
        val heroW = heroPaint.measureText(daysStr)

        if (isArabic) {
            val heroX = rect.width() - padH
            canvas.drawText(daysStr, heroX, heroBaseline, heroPaint)
            canvas.drawText(dayUnit, heroX - heroW - 8f * d, heroBaseline, heroUnitPaint)
        } else {
            val heroX = padH
            canvas.drawText(daysStr, heroX, heroBaseline, heroPaint)
            canvas.drawText(dayUnit, heroX + heroW + 8f * d, heroBaseline, heroUnitPaint)
        }

        // Secondary Hours & Minutes cleanly stacked on the opposite side
        val subNumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 20f * d
            color = theme.primaryText
            letterSpacing = -0.02f
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val subUnitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedRegular
            textSize = 11f * d
            color = theme.secondaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }

        val rowGap = 15f * d
        val dividerH = 38f * d
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(theme.secondaryText, 48)
            strokeWidth = 1f * d
        }

        if (isArabic) {
            val subX = padH
            val dividerX = padH + 74f * d
            canvas.drawLine(dividerX, centerY - dividerH / 2f, dividerX, centerY + dividerH / 2f, dividerPaint)

            // Hours top row
            val hW = subNumPaint.measureText(hoursStr)
            canvas.drawText(hoursStr, subX, centerY - rowGap * 0.25f, subNumPaint)
            canvas.drawText(hourUnit, subX + hW + 6f * d, centerY - rowGap * 0.25f, subUnitPaint)

            // Minutes bottom row
            val mW = subNumPaint.measureText(minsStr)
            canvas.drawText(minsStr, subX, centerY + rowGap * 1.35f, subNumPaint)
            canvas.drawText(minUnit, subX + mW + 6f * d, centerY + rowGap * 1.35f, subUnitPaint)
        } else {
            val subX = rect.width() - padH
            val dividerX = rect.width() - padH - 74f * d
            canvas.drawLine(dividerX, centerY - dividerH / 2f, dividerX, centerY + dividerH / 2f, dividerPaint)

            val hW = subNumPaint.measureText(hoursStr)
            canvas.drawText(hoursStr, subX, centerY - rowGap * 0.25f, subNumPaint)
            canvas.drawText(hourUnit, subX - hW - 6f * d, centerY - rowGap * 0.25f, subUnitPaint)

            val mW = subNumPaint.measureText(minsStr)
            canvas.drawText(minsStr, subX, centerY + rowGap * 1.35f, subNumPaint)
            canvas.drawText(minUnit, subX - mW - 6f * d, centerY + rowGap * 1.35f, subUnitPaint)
        }

        // 3. Creative Editorial Tick Timeline along bottom
        if (config.showProgressBar) {
            val timelineY = rect.height() - padBottom - 4f * d
            val pctStr = CountdownCalculator.applyNumeralStyle(
                "${snapshot.percentInt}%",
                config.numeralStyle
            )
            val pctPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 10f * d
                color = theme.secondaryText
                textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            val pctW = pctPaint.measureText(pctStr) + 12f * d
            if (isArabic) {
                canvas.drawText(pctStr, padH, timelineY + 3.5f * d, pctPaint)
                drawTickTimeline(
                    canvas = canvas,
                    left = padH + pctW,
                    right = rect.width() - padH,
                    centerY = timelineY,
                    progress = snapshot.progress,
                    rtl = true,
                    accent = accent,
                    trackColor = theme.trackColor,
                    tickCount = 26,
                    d = d
                )
            } else {
                canvas.drawText(pctStr, rect.width() - padH, timelineY + 3.5f * d, pctPaint)
                drawTickTimeline(
                    canvas = canvas,
                    left = padH,
                    right = rect.width() - padH - pctW,
                    centerY = timelineY,
                    progress = snapshot.progress,
                    rtl = false,
                    accent = accent,
                    trackColor = theme.trackColor,
                    tickCount = 26,
                    d = d
                )
            }
        }
    }

    /**
     * 2×2 Editorial Compact Layout:
     * - No cramped ring, no pill background
     * - Large hero Days dominating center-left/right
     * - Clean H:M caption underneath + hairline tick timeline
     */
    private fun drawCompactEditorial(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val theme = config.theme
        val accent = config.effectiveAccent
        val isArabic = config.isArabic
        val padH = 18f * d
        val padV = 16f * d
        val align = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isArabic) rect.width() - padH else padH

        // Top quiet title
        val titleText = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = theme.secondaryText
            textAlign = align
        }
        val ellipsized = TextUtils.ellipsize(
            titleText,
            titlePaint,
            rect.width() - padH * 2f,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsized, anchorX, padV + 10f * d, titlePaint)

        // Hero Days number
        val daysStr = CountdownCalculator.formatDigits(snapshot.days, minWidth = 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedBold
            textSize = (rect.height() * 0.34f).coerceIn(40f * d, 56f * d)
            color = theme.primaryText
            letterSpacing = -0.04f
            textAlign = align
        }
        val heroY = rect.height() * 0.54f
        canvas.drawText(daysStr, anchorX, heroY, heroPaint)

        // Quiet H:M line beneath hero number
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val subText = if (isArabic) {
            "$dayUnit  ·  $hStr س $mStr د"
        } else {
            "$dayUnit  ·  ${hStr}h ${mStr}m"
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = withAlpha(theme.secondaryText, 230)
            textAlign = align
        }
        canvas.drawText(subText, anchorX, heroY + 22f * d, subPaint)

        // Delicate tick timeline along bottom
        if (config.showProgressBar) {
            drawTickTimeline(
                canvas = canvas,
                left = padH,
                right = rect.width() - padH,
                centerY = rect.height() - padV - 2f * d,
                progress = snapshot.progress,
                rtl = isArabic,
                accent = accent,
                trackColor = theme.trackColor,
                tickCount = 16,
                d = d
            )
        }
    }

    /**
     * 4×1 Slim Editorial Strip:
     * - Single clean horizontal row, zero clutter
     * - Hairline tick timeline along the bottom edge
     */
    private fun drawWideEditorial(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val theme = config.theme
        val accent = config.effectiveAccent
        val isArabic = config.isArabic
        val padH = 18f * d
        val rowY = rect.centerY() + (if (config.showProgressBar) -2f * d else 2f * d)

        val dStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val unitText = if (isArabic) {
            "$dStr ي   $hStr س   $mStr د"
        } else {
            "${dStr}d   ${hStr}h   ${mStr}m"
        }

        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedBold
            textSize = 18f * d
            color = theme.primaryText
            letterSpacing = -0.02f
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12.5f * d
            color = theme.secondaryText
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val maxTitleW = (rect.width() - padH * 2f - numPaint.measureText(unitText) - 18f * d)
            .coerceAtLeast(60f * d)
        val title = TextUtils.ellipsize(
            if (snapshot.isCelebrationActive) config.celebrationMessage else config.title,
            titlePaint,
            maxTitleW,
            TextUtils.TruncateAt.END
        ).toString()

        val textBaseline = rowY - (numPaint.fontMetrics.ascent + numPaint.fontMetrics.descent) / 2f
        if (isArabic) {
            canvas.drawText(title, rect.width() - padH, textBaseline, titlePaint)
            canvas.drawText(unitText, padH, textBaseline, numPaint)
        } else {
            canvas.drawText(title, padH, textBaseline, titlePaint)
            canvas.drawText(unitText, rect.width() - padH, textBaseline, numPaint)
        }

        if (config.showProgressBar) {
            drawTickTimeline(
                canvas = canvas,
                left = padH,
                right = rect.width() - padH,
                centerY = rect.height() - 10f * d,
                progress = snapshot.progress,
                rtl = isArabic,
                accent = accent,
                trackColor = theme.trackColor,
                tickCount = 30,
                d = d
            )
        }
    }

    /**
     * Draws a crisp, editorial dotted/tick progress timeline with an elevated active marker.
     */
    private fun drawTickTimeline(
        canvas: Canvas,
        left: Float,
        right: Float,
        centerY: Float,
        progress: Float,
        rtl: Boolean,
        accent: Int,
        trackColor: Int,
        tickCount: Int,
        d: Float
    ) {
        val totalW = (right - left).coerceAtLeast(20f)
        val clamped = progress.coerceIn(0f, 1f)
        val activeCount = (clamped * tickCount).roundToInt().coerceIn(if (clamped > 0f) 1 else 0, tickCount)
        val step = if (tickCount > 1) totalW / (tickCount - 1) else totalW
        val tickW = (2.1f * d).coerceAtMost(step * 0.45f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until tickCount) {
            val logicalIndex = if (rtl) (tickCount - 1 - i) else i
            val cx = left + i * step
            val isActive = logicalIndex < activeCount
            val isTip = logicalIndex == (activeCount - 1).coerceAtLeast(0) && clamped > 0f

            val tickH = when {
                isTip -> 10f * d
                isActive -> 6f * d
                else -> 4.2f * d
            }
            paint.color = when {
                isTip -> accent
                isActive -> withAlpha(accent, 210)
                else -> trackColor
            }
            val halfW = if (isTip) tickW * 0.7f else tickW * 0.5f
            val r = RectF(cx - halfW, centerY - tickH / 2f, cx + halfW, centerY + tickH / 2f)
            canvas.drawRoundRect(r, halfW, halfW, paint)
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }
}
