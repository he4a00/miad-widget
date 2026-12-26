package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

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
        val h = heightPx.coerceAtLeast(120)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val d = density.coerceIn(1.5f, 3.5f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val cornerRadius = (24f * d).coerceAtMost(min(w, h) * 0.28f)

        drawGlassBackground(canvas, rect, cornerRadius, config, snapshot, d)

        when (sizeMode) {
            WidgetSizeMode.MEDIUM_4X2 -> drawMediumLayout(canvas, rect, config, snapshot, d)
            WidgetSizeMode.COMPACT_2X2 -> drawCompactLayout(canvas, rect, config, snapshot, d)
            WidgetSizeMode.WIDE_4X1 -> drawWideLayout(canvas, rect, config, snapshot, d)
        }

        // Draw subtle refresh icon in top-right (end) corner matching RemoteViews button
        drawRefreshIcon(canvas, w - 22f * d, 22f * d, 11f * d, config, d)

        return bitmap
    }

    private fun drawGlassBackground(
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val theme = config.theme
        val accent = config.effectiveAccent
        val alphaInt = (config.glassOpacity.coerceIn(0.35f, 0.96f) * 255).toInt()

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Base vertical gradient
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, rect.width(), rect.height(),
                withAlpha(theme.bgTop, alphaInt),
                withAlpha(theme.bgBottom, (alphaInt * 1.06f).toInt().coerceAtMost(255)),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, basePaint)

        // Ambient glowing orbs behind glass
        val orbOnePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val cx = rect.width() * 0.16f
            val cy = rect.height() * 0.15f
            val r = rect.width().coerceAtLeast(rect.height()) * 0.58f
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(
                    withAlpha(accent, if (theme.isLight) 95 else 115),
                    withAlpha(theme.orbOne, 0)
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, orbOnePaint)

        val orbTwoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val cx = rect.width() * 0.88f
            val cy = rect.height() * 0.88f
            val r = rect.width().coerceAtLeast(rect.height()) * 0.52f
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(
                    withAlpha(theme.orbTwo, if (theme.isLight) 85 else 92),
                    withAlpha(theme.orbTwo, 0)
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, orbTwoPaint)

        // Frosted diagonal sheen overlay
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, rect.width() * 0.5f, rect.height() * 0.65f,
                Color.argb(if (theme.isLight) 88 else 36, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, sheenPaint)

        // Celebratory confetti sparkles when target reached
        if (snapshot.isCelebrationActive) {
            drawConfetti(canvas, rect, accent, d)
        }

        canvas.restore()

        // Inner crisp glass border
        val strokeWidth = 1.35f * d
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
                theme.glassBorderTop,
                theme.glassBorderBottom,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(borderRect, cornerRadius, cornerRadius, borderPaint)
    }

    private fun drawConfetti(canvas: Canvas, rect: RectF, accent: Int, d: Float) {
        val colors = listOf(
            accent,
            Color.parseColor("#FFD166"),
            Color.parseColor("#FF6B9E"),
            Color.parseColor("#4ADE80"),
            Color.parseColor("#38BDF8")
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val positions = listOf(
            0.06f to 0.14f, 0.12f to 0.28f, 0.08f to 0.78f, 0.18f to 0.88f,
            0.84f to 0.16f, 0.92f to 0.30f, 0.90f to 0.74f, 0.78f to 0.90f,
            0.46f to 0.10f, 0.56f to 0.14f, 0.32f to 0.12f, 0.68f to 0.88f
        )
        positions.forEachIndexed { idx, (px, py) ->
            paint.color = withAlpha(colors[idx % colors.size], 205)
            val x = rect.width() * px
            val y = rect.height() * py
            if (idx % 2 == 0) {
                canvas.drawCircle(x, y, (2.2f + (idx % 3) * 0.7f) * d, paint)
            } else {
                canvas.save()
                canvas.rotate((idx * 37f) % 180f, x, y)
                canvas.drawRoundRect(
                    x - 4f * d, y - 1.4f * d, x + 4f * d, y + 1.4f * d,
                    1f * d, 1f * d, paint
                )
                canvas.restore()
            }
        }
    }

    private fun drawMediumLayout(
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
        val padV = 14f * d
        val contentW = rect.width() - padH * 2f

        // Status pill text
        val statusText = when {
            snapshot.isCelebrationActive -> if (isArabic) "🎉 وصلنا للموعد!" else "🎉 Reached!"
            snapshot.isReached -> if (isArabic) "عدّى منذ" else "ELAPSED"
            else -> if (isArabic) "الوقت المتبقي" else "REMAINING"
        }

        // Top row: status pill + title (leaving room for refresh icon on top-right)
        val headerRightReserve = 34f * d
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, if (theme.isLight) 42 else 64)
        }
        val pillTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 10.5f * d
            color = if (theme.isLight) darkenColor(accent, 0.2f) else accent
        }
        val pillTextW = pillTextPaint.measureText(statusText)
        val pillH = 20f * d
        val pillW = pillTextW + 16f * d
        val pillRect = RectF(padH, padV, padH + pillW, padV + pillH)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint)
        drawCenteredText(
            canvas,
            statusText,
            pillRect.centerX(),
            pillRect.centerY(),
            pillTextPaint
        )

        val titleText = if (snapshot.isCelebrationActive) {
            config.celebrationMessage
        } else {
            config.title
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 14f * d
            color = theme.primaryText
        }
        val availableTitleW = (rect.width() - padH * 2f - headerRightReserve).coerceAtLeast(60f * d)
        val ellipsizedTitle = TextUtils.ellipsize(
            titleText,
            titlePaint,
            availableTitleW,
            TextUtils.TruncateAt.END
        ).toString()

        val titleY = padV + pillH + 17f * d
        canvas.drawText(ellipsizedTitle, padH, titleY, titlePaint)

        // Middle 3 frosted glass unit tiles: Days | Hours | Minutes
        val tilesTop = titleY + 12f * d
        val bottomReserve = if (config.showProgressBar) 34f * d else 16f * d
        val tilesBottom = (rect.height() - bottomReserve).coerceAtLeast(tilesTop + 44f * d)
        val tileGap = 10f * d
        val tileW = (contentW - tileGap * 2f) / 3f

        val units = listOf(
            Triple(
                CountdownCalculator.formatDigits(snapshot.days, minWidth = 1, config.numeralStyle),
                CountdownCalculator.dayUnitLabel(snapshot.days, isArabic),
                true
            ),
            Triple(
                CountdownCalculator.formatDigits(snapshot.hours, minWidth = 2, config.numeralStyle),
                CountdownCalculator.hourUnitLabel(snapshot.hours, isArabic),
                false
            ),
            Triple(
                CountdownCalculator.formatDigits(snapshot.minutes, minWidth = 2, config.numeralStyle),
                CountdownCalculator.minuteUnitLabel(snapshot.minutes, isArabic),
                false
            )
        )

        val orderedUnits = if (isArabic) units else units

        orderedUnits.forEachIndexed { index, (numberStr, unitLabel, isPrimary) ->
            val left = padH + index * (tileW + tileGap)
            val tileRect = RectF(left, tilesTop, left + tileW, tilesBottom)
            val tileRadius = 16f * d

            val tileFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isPrimary) {
                    withAlpha(accent, if (theme.isLight) 40 else 52)
                } else {
                    theme.chipFill
                }
            }
            canvas.drawRoundRect(tileRect, tileRadius, tileRadius, tileFill)

            val tileStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f * d
                color = if (isPrimary) {
                    withAlpha(accent, 140)
                } else {
                    withAlpha(Color.WHITE, if (theme.isLight) 160 else 45)
                }
            }
            canvas.drawRoundRect(tileRect, tileRadius, tileRadius, tileStroke)

            val numberSize = (tileRect.height() * 0.44f).coerceIn(20f * d, 36f * d)
            val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedBold
                textSize = numberSize
                color = theme.primaryText
                textAlign = Paint.Align.CENTER
            }
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 10.5f * d
                color = if (isPrimary && !theme.isLight) {
                    blendColor(theme.primaryText, accent, 0.35f)
                } else {
                    theme.secondaryText
                }
                textAlign = Paint.Align.CENTER
            }

            val numY = tileRect.centerY() - 2f * d
            drawBaselineAdjustedCenteredText(canvas, numberStr, tileRect.centerX(), numY, numPaint)
            drawBaselineAdjustedCenteredText(
                canvas,
                unitLabel,
                tileRect.centerX(),
                tileRect.bottom - 13f * d,
                labelPaint
            )
        }

        // Bottom progress bar + target date + percent
        if (config.showProgressBar) {
            val barY = rect.height() - 16f * d
            val barH = 5.5f * d
            val barRect = RectF(padH, barY - barH / 2f, rect.width() - padH, barY + barH / 2f)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.trackColor
            }
            canvas.drawRoundRect(barRect, barH / 2f, barH / 2f, trackPaint)

            val fillW = (barRect.width() * snapshot.progress.coerceIn(0.03f, 1f))
            val fillRect = RectF(barRect.left, barRect.top, barRect.left + fillW, barRect.bottom)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    fillRect.left, 0f, fillRect.right, 0f,
                    accent,
                    theme.orbTwo,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(fillRect, barH / 2f, barH / 2f, fillPaint)

            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 9.5f * d
                color = theme.secondaryText
            }
            val dateStr = CountdownCalculator.formatDate(
                config.targetEpochMillis,
                config.language,
                config.numeralStyle
            )
            val pctStr = CountdownCalculator.applyNumeralStyle(
                "${snapshot.percentInt}%",
                config.numeralStyle
            )
            val pctPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedSemiBold
                textSize = 9.5f * d
                color = accent
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(dateStr, padH, barY - 8f * d, metaPaint)
            canvas.drawText(pctStr, rect.width() - padH, barY - 8f * d, pctPaint)
        }
    }

    private fun drawCompactLayout(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val theme = config.theme
        val accent = config.effectiveAccent
        val isArabic = config.isArabic
        val cx = rect.centerX()

        // Progress ring centered in upper area
        val ringRadius = (min(rect.width(), rect.height()) * 0.28f).coerceIn(28f * d, 52f * d)
        val ringCy = rect.height() * 0.42f
        val ringStroke = 5.5f * d
        val ringRect = RectF(
            cx - ringRadius,
            ringCy - ringRadius,
            cx + ringRadius,
            ringCy + ringRadius
        )

        if (config.showProgressBar) {
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = ringStroke
                color = theme.trackColor
            }
            canvas.drawCircle(cx, ringCy, ringRadius, trackPaint)

            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = ringStroke
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(
                    ringRect.left, ringRect.top, ringRect.right, ringRect.bottom,
                    accent, theme.orbTwo, Shader.TileMode.CLAMP
                )
            }
            val sweep = 360f * snapshot.progress.coerceIn(0.02f, 1f)
            canvas.drawArc(ringRect, -90f, sweep, false, arcPaint)
        }

        // Big days inside the ring
        val daysStr = CountdownCalculator.formatDigits(snapshot.days, minWidth = 1, config.numeralStyle)
        val daysPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedBold
            textSize = (ringRadius * 0.72f).coerceIn(20f * d, 34f * d)
            color = theme.primaryText
            textAlign = Paint.Align.CENTER
        }
        val dayLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 9.5f * d
            color = theme.secondaryText
            textAlign = Paint.Align.CENTER
        }
        drawBaselineAdjustedCenteredText(canvas, daysStr, cx, ringCy - 3f * d, daysPaint)
        drawBaselineAdjustedCenteredText(
            canvas,
            CountdownCalculator.dayUnitLabel(snapshot.days, isArabic),
            cx,
            ringCy + 14f * d,
            dayLabelPaint
        )

        // Hours & Minutes pill below ring
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val hmText = if (isArabic) "$hStr س • $mStr د" else "${hStr}h • ${mStr}m"
        val hmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 11.5f * d
            color = theme.primaryText
            textAlign = Paint.Align.CENTER
        }
        val pillY = ringCy + ringRadius + 16f * d
        val pillW = hmPaint.measureText(hmText) + 22f * d
        val pillH = 22f * d
        val pillRect = RectF(cx - pillW / 2f, pillY - pillH / 2f, cx + pillW / 2f, pillY + pillH / 2f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.chipFill }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint)
        drawCenteredText(canvas, hmText, cx, pillRect.centerY(), hmPaint)

        // Bottom caption title
        val titleText = if (snapshot.isCelebrationActive) {
            config.celebrationMessage
        } else {
            config.title
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 10f * d
            color = theme.secondaryText
            textAlign = Paint.Align.CENTER
        }
        val ellipsized = TextUtils.ellipsize(
            titleText,
            titlePaint,
            rect.width() - 24f * d,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsized, cx, rect.bottom - 10f * d, titlePaint)
    }

    private fun drawWideLayout(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val theme = config.theme
        val accent = config.effectiveAccent
        val isArabic = config.isArabic
        val padH = 16f * d

        // Left side: status + title (leaving space on right for countdown & refresh)
        val statusText = when {
            snapshot.isCelebrationActive -> if (isArabic) "🎉 وصلنا!" else "🎉 Reached!"
            snapshot.isReached -> if (isArabic) "عدّى منذ" else "ELAPSED"
            else -> if (isArabic) "باقي على" else "COUNTDOWN"
        }
        val statusPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 9.5f * d
            color = accent
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 12.5f * d
            color = theme.primaryText
        }
        val leftMaxW = rect.width() * 0.42f
        val title = TextUtils.ellipsize(
            if (snapshot.isCelebrationActive) config.celebrationMessage else config.title,
            titlePaint,
            leftMaxW,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(statusText, padH, rect.centerY() - 8f * d, statusPaint)
        canvas.drawText(title, padH, rect.centerY() + 10f * d, titlePaint)

        // Right-center: inline D : H : M pills
        val dStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val unitText = if (isArabic) {
            "$dStr ي  ·  $hStr س  ·  $mStr د"
        } else {
            "${dStr}d  ·  ${hStr}h  ·  ${mStr}m"
        }
        val unitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedBold
            textSize = 16.5f * d
            color = theme.primaryText
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(unitText, rect.width() - 40f * d, rect.centerY() + 5f * d, unitPaint)

        // Slim bottom progress bar
        if (config.showProgressBar) {
            val barH = 3.5f * d
            val barY = rect.bottom - 9f * d
            val barRect = RectF(padH, barY - barH / 2f, rect.width() - padH, barY + barH / 2f)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.trackColor }
            canvas.drawRoundRect(barRect, barH / 2f, barH / 2f, trackPaint)
            val fillW = barRect.width() * snapshot.progress.coerceIn(0.03f, 1f)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    barRect.left, 0f, barRect.left + fillW, 0f,
                    accent, theme.orbTwo, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(
                RectF(barRect.left, barRect.top, barRect.left + fillW, barRect.bottom),
                barH / 2f, barH / 2f, fillPaint
            )
        }
    }

    private fun drawRefreshIcon(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        config: MiadConfig,
        d: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.theme.chipFill
        }
        canvas.drawCircle(cx, cy, radius, bgPaint)

        val iconRadius = radius * 0.48f
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * d
            strokeCap = Paint.Cap.ROUND
            color = config.theme.secondaryText
        }
        val oval = RectF(cx - iconRadius, cy - iconRadius, cx + iconRadius, cy + iconRadius)
        canvas.drawArc(oval, -40f, 290f, false, strokePaint)

        // Small arrowhead
        val endRad = Math.toRadians(-40.0)
        val ax = (cx + iconRadius * cos(endRad)).toFloat()
        val ay = (cy + iconRadius * sin(endRad)).toFloat()
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.theme.secondaryText
            style = Paint.Style.FILL
        }
        val path = Path().apply {
            moveTo(ax + 2.5f * d, ay + 1.5f * d)
            lineTo(ax - 2.2f * d, ay + 2.2f * d)
            lineTo(ax + 0.5f * d, ay - 2.5f * d)
            close()
        }
        canvas.drawPath(path, arrowPaint)
    }

    private fun drawCenteredText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        paint: Paint
    ) {
        val savedAlign = paint.textAlign
        paint.textAlign = Paint.Align.CENTER
        val metrics = paint.fontMetrics
        val baseline = cy - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, cx, baseline, paint)
        paint.textAlign = savedAlign
    }

    private fun drawBaselineAdjustedCenteredText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        paint: Paint
    ) {
        val metrics = paint.fontMetrics
        val baseline = cy - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, cx, baseline, paint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - factor)).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
