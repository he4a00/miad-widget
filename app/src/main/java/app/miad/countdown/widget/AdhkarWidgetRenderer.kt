package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.TextPaint
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor
import kotlin.math.min

object AdhkarWidgetRenderer {

    fun render(
        context: Context,
        config: MiadConfig,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        formFactor: WidgetFormFactor = WidgetEditorialCanvas.inferFormFactorFromPx(widthPx, heightPx, density)
    ): Bitmap {
        val safeW = widthPx.coerceAtLeast(220)
        val safeH = heightPx.coerceAtLeast(112)
        val d = density.coerceIn(1.4f, 3.2f)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val nowMillis = System.currentTimeMillis()

        val indigoAccent = config.customAccentArgb ?: WidgetEditorialCanvas.ACCENT_ADHKAR_INDIGO
        val goldRing = WidgetEditorialCanvas.ACCENT_GLANCE_GOLD
        val cornerRadius = WidgetEditorialCanvas.resolveCornerRadius(config.cornerRadiusDp, safeW, safeH, d)
        val useArt = WidgetEditorialCanvas.isArtBackdropEnabled(context)
        val phase = ThemeArtworkRenderer.currentDayPhase(nowMillis, context)
        val isDay = ThemeArtworkRenderer.isCurrentlyDay(nowMillis, null, context)
        val artRes = if (useArt) {
            ThemeArtworkRenderer.categoryPaintingResFor(
                context = context,
                world = ThemeArtworkRenderer.CategoryWorld.ADHKAR,
                condition = null,
                phase = phase,
                isDay = isDay,
                nowMillis = nowMillis
            )
        } else null

        WidgetEditorialCanvas.drawEditorialGlassSurface(
            canvas = canvas,
            width = safeW,
            height = safeH,
            cornerRadius = cornerRadius,
            accentColor = indigoAccent,
            opacityFraction = config.glassOpacity,
            artDrawableRes = artRes,
            useArtBackdrop = useArt,
            context = context,
            density = d
        )

        val repo = AdhkarRepository.getInstance(context)
        val dhikr = repo.currentDhikr(nowMillis)
        val isArabic = config.isArabic
        val dhikrText = CountdownCalculator.applyNumeralStyle(dhikr.text(isArabic), config.numeralStyle)
        val dhikrSource = dhikr.source(isArabic)
        val categoryLabel = if (isArabic) repo.readCategory().labelAr else repo.readCategory().labelEn
        val tasbihTotal = repo.readTasbihCount()
        val cycleCount = if (tasbihTotal == 0) 0 else ((tasbihTotal - 1) % 33) + 1
        val cycleProgress = cycleCount / 33f

        when (formFactor) {
            WidgetFormFactor.COMPACT_4X1 -> drawCompact4x1(
                context = context,
                canvas = canvas,
                w = safeW.toFloat(),
                h = safeH.toFloat(),
                d = d,
                config = config,
                goldRing = goldRing,
                indigoAccent = indigoAccent,
                dhikrText = dhikrText,
                cycleCount = cycleCount,
                cycleProgress = cycleProgress
            )
            WidgetFormFactor.SQUARE_2X2 -> drawSquare2x2(
                context = context,
                canvas = canvas,
                w = safeW.toFloat(),
                h = safeH.toFloat(),
                d = d,
                config = config,
                goldRing = goldRing,
                indigoAccent = indigoAccent,
                dhikrText = dhikrText,
                tasbihTotal = tasbihTotal,
                cycleCount = cycleCount,
                cycleProgress = cycleProgress
            )
            WidgetFormFactor.EXPANDED_4X2 -> drawExpanded4x2(
                context = context,
                canvas = canvas,
                w = safeW.toFloat(),
                h = safeH.toFloat(),
                d = d,
                config = config,
                goldRing = goldRing,
                indigoAccent = indigoAccent,
                categoryLabel = categoryLabel,
                dhikrText = dhikrText,
                dhikrSource = dhikrSource,
                tasbihTotal = tasbihTotal,
                cycleCount = cycleCount,
                cycleProgress = cycleProgress
            )
        }

        return bmp
    }

    /**
     * COMPACT 4×1 Ribbon:
     * - Left 25%: Sleek thin-gold Tasbih progress ring with BOLD legible counter (0 / 33).
     * - Next 13%: Subtle frosted "↻" next-dhikr button.
     * - Right 62%: Centered crisp Amiri Bold dhikr text (auto-fitting cleanly, zero clipped "المجموع ·").
     */
    private fun drawCompact4x1(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        goldRing: Int,
        indigoAccent: Int,
        dhikrText: String,
        cycleCount: Int,
        cycleProgress: Float
    ) {
        val isAr = config.isArabic
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 12f * d

        // ── LEFT 25%: Sleek thin-gold Tasbih ring with BOLD counter ──
        val ringZoneRight = w * 0.25f
        val ringCx = (padH + ringZoneRight) * 0.5f
        val ringCy = h * 0.5f
        val ringR = min((ringZoneRight - padH) * 0.44f, (h - 14f * d) * 0.46f).coerceIn(17f * d, 27f * d)

        WidgetEditorialCanvas.drawProgressRing(
            canvas = canvas,
            cx = ringCx,
            cy = ringCy,
            radius = ringR,
            strokeWidth = 2.6f * d,
            progress = cycleProgress,
            activeColor = goldRing
        )

        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (ringR * 0.72f).coerceIn(13f * d, 18f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        val countStr = CountdownCalculator.applyNumeralStyle(cycleCount.toString(), config.numeralStyle)
        canvas.drawText(
            countStr,
            ringCx,
            WidgetEditorialCanvas.verticalCenterBaseline(ringCy - ringR * 0.14f, countPaint),
            countPaint
        )

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (ringR * 0.34f).coerceIn(7.5f * d, 9.2f * d)
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        val denomStr = CountdownCalculator.applyNumeralStyle("/ 33", config.numeralStyle)
        canvas.drawText(denomStr, ringCx, ringCy + ringR * 0.52f, subPaint)

        // ── MIDDLE-LEFT (25%..38%): Subtle frosted circular "↻" button ──
        val nextCx = w * 0.315f
        val btnSize = (h * 0.38f).coerceIn(22f * d, 27f * d)
        val nextRect = RectF(
            nextCx - btnSize * 0.5f,
            h * 0.5f - btnSize * 0.5f,
            nextCx + btnSize * 0.5f,
            h * 0.5f + btnSize * 0.5f
        )
        val nextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (btnSize * 0.52f).coerceIn(11f * d, 13.5f * d)
            color = WidgetEditorialCanvas.INK_SECONDARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = nextRect,
            label = "↻",
            textPaint = nextPaint,
            accentColor = indigoAccent,
            density = d
        )

        // ── RIGHT 62%: Centered crisp Amiri Bold dhikr (auto-fitting cleanly) ──
        val textLeft = w * 0.39f
        val textMaxW = (w - padH - textLeft).coerceAtLeast(60f * d)
        val textMaxH = (h - 14f * d).coerceAtLeast(28f * d)

        val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = (h * 0.27f).coerceIn(14f * d, 18.5f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        val layout = WidgetEditorialCanvas.buildFittedMultilineLayout(
            text = dhikrText,
            maxWidthPx = textMaxW,
            maxHeightPx = textMaxH,
            basePaint = dhikrPaint,
            minTextSizePx = 11f * d,
            maxLines = 2,
            isRtl = isAr,
            alignment = if (isAr) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMultiplier = 1.08f
        )
        val drawTop = (h - layout.height) * 0.5f
        canvas.save()
        canvas.translate(textLeft, drawTop)
        layout.draw(canvas)
        canvas.restore()
    }

    /**
     * SQUARE 2×2 Tasbih Centerpiece:
     * - Top: Short Amiri dhikr headline (1-2 lines centered).
     * - Center: Bold thin-gold Tasbih ring with large counter & /33.
     * - Bottom: Frosted "↻" next button (left) + crisp total badge (right).
     */
    private fun drawSquare2x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        goldRing: Int,
        indigoAccent: Int,
        dhikrText: String,
        tasbihTotal: Int,
        cycleCount: Int,
        cycleProgress: Float
    ) {
        val isAr = config.isArabic
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val pad = 11f * d
        val availW = (w - pad * 2f).coerceAtLeast(60f * d)

        // Top: Concise Amiri dhikr headline
        val topAreaH = h * 0.24f
        val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = 13.5f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        val layout = WidgetEditorialCanvas.buildFittedMultilineLayout(
            text = dhikrText,
            maxWidthPx = availW,
            maxHeightPx = topAreaH,
            basePaint = dhikrPaint,
            minTextSizePx = 10f * d,
            maxLines = 2,
            isRtl = isAr,
            alignment = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMultiplier = 1.05f
        )
        val topStartY = pad * 0.85f + ((topAreaH - layout.height).coerceAtLeast(0f) * 0.5f)
        canvas.save()
        canvas.translate(pad, topStartY)
        layout.draw(canvas)
        canvas.restore()

        // Center: Prominent thin-gold Tasbih ring
        val ringCx = w * 0.5f
        val ringCy = h * 0.53f
        val ringR = min(availW * 0.27f, h * 0.21f).coerceIn(22f * d, 34f * d)

        WidgetEditorialCanvas.drawProgressRing(
            canvas = canvas,
            cx = ringCx,
            cy = ringCy,
            radius = ringR,
            strokeWidth = 3.1f * d,
            progress = cycleProgress,
            activeColor = goldRing
        )

        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (ringR * 0.72f).coerceIn(15f * d, 22f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        val countStr = CountdownCalculator.applyNumeralStyle(cycleCount.toString(), config.numeralStyle)
        canvas.drawText(
            countStr,
            ringCx,
            WidgetEditorialCanvas.verticalCenterBaseline(ringCy - ringR * 0.12f, countPaint),
            countPaint
        )

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (ringR * 0.32f).coerceIn(8f * d, 10f * d)
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        val denomStr = CountdownCalculator.applyNumeralStyle("/ 33", config.numeralStyle)
        canvas.drawText(denomStr, ringCx, ringCy + ringR * 0.50f, subPaint)

        // Bottom Row: Frosted "↻" pill (left 38%) + Total badge (right 62%)
        val pillH = 21f * d
        val pillTop = h - pad - pillH
        val nextW = (w * 0.34f - pad).coerceIn(30f * d, 44f * d)
        val nextRect = RectF(pad, pillTop, pad + nextW, h - pad)
        val nextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11.5f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = nextRect,
            label = "↻",
            textPaint = nextPaint,
            accentColor = indigoAccent,
            density = d
        )

        val totalLabel = CountdownCalculator.applyNumeralStyle(
            if (isAr) "المجموع: $tasbihTotal" else "Total: $tasbihTotal",
            config.numeralStyle
        )
        val totalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.8f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = totalLabel,
            x = w - pad,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(nextRect.centerY(), totalPaint),
            maxWidthPx = (w - pad - nextRect.right - 6f * d).coerceAtLeast(36f * d),
            paint = totalPaint,
            minTextSizePx = 8f * d
        )
    }

    /**
     * EXPANDED 4×2 Editorial Adhkar Card:
     * - Top: Clean indigo-pearl eyebrow ("أذكار ميعاد · <الفئة>").
     * - Left 34%: Generous thin-gold Tasbih ring + aligned bottom "+١ تسبيح" frosted pill.
     * - Right 66%: Generous Amiri Bold dhikr + source line + aligned bottom pills ("المجموع: X", "↻ ذكر").
     */
    private fun drawExpanded4x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        goldRing: Int,
        indigoAccent: Int,
        categoryLabel: String,
        dhikrText: String,
        dhikrSource: String,
        tasbihTotal: Int,
        cycleCount: Int,
        cycleProgress: Float
    ) {
        val isAr = config.isArabic
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 15f * d
        val padTop = 11f * d
        val padBottom = 10f * d

        // 1. Clean Top Eyebrow (full width, never collides with anything!)
        val topCy = padTop + 7f * d
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.5f * d
            color = indigoAccent
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val eyebrow = if (isAr) "أذكار ميعاد · $categoryLabel" else "Miad Adhkar · $categoryLabel"
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = eyebrow,
            x = if (isAr) w - padH else padH,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, headerPaint),
            maxWidthPx = w - padH * 2f,
            paint = headerPaint,
            minTextSizePx = 9f * d
        )

        // Shared bottom pill row geometry
        val pillH = 23f * d
        val pillBottom = h - padBottom
        val pillTop = pillBottom - pillH
        val splitX = w * 0.34f

        // 2. Left 34%: Sleek Thin-Gold Tasbih Ring + "+١ تسبيح" pill
        val leftZoneW = (splitX - padH - 4f * d).coerceAtLeast(56f * d)
        val ringCx = padH + leftZoneW * 0.5f
        val ringTop = topCy + 11f * d
        val ringBottom = pillTop - 7f * d
        val ringCy = (ringTop + ringBottom) * 0.5f
        val ringR = min(leftZoneW * 0.41f, (ringBottom - ringTop) * 0.46f).coerceIn(19f * d, 30f * d)

        WidgetEditorialCanvas.drawProgressRing(
            canvas = canvas,
            cx = ringCx,
            cy = ringCy,
            radius = ringR,
            strokeWidth = 3.0f * d,
            progress = cycleProgress,
            activeColor = goldRing
        )

        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (ringR * 0.72f).coerceIn(14f * d, 20f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        val countStr = CountdownCalculator.applyNumeralStyle(cycleCount.toString(), config.numeralStyle)
        canvas.drawText(
            countStr,
            ringCx,
            WidgetEditorialCanvas.verticalCenterBaseline(ringCy - ringR * 0.13f, countPaint),
            countPaint
        )

        val denomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (ringR * 0.32f).coerceIn(7.8f * d, 9.6f * d)
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        val denomStr = CountdownCalculator.applyNumeralStyle("/ 33", config.numeralStyle)
        canvas.drawText(denomStr, ringCx, ringCy + ringR * 0.52f, denomPaint)

        // "+١ تسبيح" frosted pill directly beneath ring
        val oneStr = CountdownCalculator.applyNumeralStyle("+1", config.numeralStyle)
        val tasbihPillRect = RectF(padH, pillTop, splitX - 4f * d, pillBottom)
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.2f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = tasbihPillRect,
            label = if (isAr) "$oneStr تسبيح" else "$oneStr Tasbih",
            textPaint = pillPaint,
            accentColor = goldRing,
            isHighlighted = true,
            density = d
        )

        // 3. Right 66%: Generous Amiri Bold dhikr + Source line + Aligned bottom pills ("المجموع: X", "↻ ذكر")
        val rightLeft = splitX + 8f * d
        val rightEdge = w - padH
        val rightW = (rightEdge - rightLeft).coerceAtLeast(90f * d)

        val hasSource = dhikrSource.isNotBlank()
        val sourceAreaH = if (hasSource) 15f * d else 0f
        val textAreaTop = topCy + 10f * d
        val textAreaBottom = pillTop - 6f * d - sourceAreaH
        val textAreaH = (textAreaBottom - textAreaTop).coerceAtLeast(30f * d)

        val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = 16.5f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        val layout = WidgetEditorialCanvas.buildFittedMultilineLayout(
            text = dhikrText,
            maxWidthPx = rightW,
            maxHeightPx = textAreaH,
            basePaint = dhikrPaint,
            minTextSizePx = 12f * d,
            maxLines = 3,
            isRtl = isAr,
            alignment = if (isAr) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMultiplier = 1.08f
        )
        val drawTop = textAreaTop + ((textAreaH - layout.height).coerceAtLeast(0f) * 0.45f)
        canvas.save()
        canvas.translate(rightLeft, drawTop)
        layout.draw(canvas)
        canvas.restore()

        if (hasSource) {
            val srcPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfMedium
                textSize = 9.5f * d
                color = WidgetEditorialCanvas.INK_SECONDARY
                textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val srcCy = textAreaBottom + sourceAreaH * 0.45f
            WidgetEditorialCanvas.drawFittedSingleLine(
                canvas = canvas,
                text = dhikrSource,
                x = if (isAr) rightEdge else rightLeft,
                baselineY = WidgetEditorialCanvas.verticalCenterBaseline(srcCy, srcPaint),
                maxWidthPx = rightW,
                paint = srcPaint,
                minTextSizePx = 8.2f * d
            )
        }

        // Aligned bottom pills on Right 66%: "↻ ذكر" (left) + "المجموع: X" (right)
        val gap = 7f * d
        val shuffleW = (rightW * 0.44f).coerceIn(54f * d, 86f * d)
        val shuffleRect = RectF(rightLeft, pillTop, rightLeft + shuffleW, pillBottom)
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = shuffleRect,
            label = if (isAr) "↻ ذكر" else "↻ Next",
            textPaint = pillPaint,
            accentColor = indigoAccent,
            density = d
        )

        val totalRect = RectF(shuffleRect.right + gap, pillTop, rightEdge, pillBottom)
        val totalLabel = CountdownCalculator.applyNumeralStyle(
            if (isAr) "المجموع: $tasbihTotal" else "Total: $tasbihTotal",
            config.numeralStyle
        )
        val totalPillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.8f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = totalRect,
            label = totalLabel,
            textPaint = totalPillPaint,
            accentColor = indigoAccent,
            density = d
        )
    }
}
