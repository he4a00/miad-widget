package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.TextPaint
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HadithRepository
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor

object HadithWidgetRenderer {

    fun render(
        context: Context,
        config: MiadConfig,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        formFactor: WidgetFormFactor = WidgetEditorialCanvas.inferFormFactorFromPx(widthPx, heightPx, density)
    ): Bitmap {
        val w = widthPx.coerceAtLeast(220)
        val h = heightPx.coerceAtLeast(112)
        val d = density.coerceIn(1.4f, 3.2f)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val amberAccent = config.customAccentArgb ?: WidgetEditorialCanvas.ACCENT_HADITH_AMBER
        val cornerRadius = WidgetEditorialCanvas.resolveCornerRadius(config.cornerRadiusDp, w, h, d)
        val useArt = WidgetEditorialCanvas.isArtBackdropEnabled(context)

        WidgetEditorialCanvas.drawEditorialGlassSurface(
            canvas = canvas,
            width = w,
            height = h,
            cornerRadius = cornerRadius,
            accentColor = amberAccent,
            opacityFraction = config.glassOpacity,
            artDrawableRes = if (useArt) R.drawable.art_hadith_hub else null,
            useArtBackdrop = useArt,
            context = context,
            density = d
        )

        val repo = HadithRepository.getInstance(context)
        val hadith = repo.dailyHadith()
        val isAr = config.isArabic

        val rawBody = if (hadith != null) {
            if (isAr) hadith.shortPreviewAr(190) else hadith.shortPreviewEn(190)
        } else {
            if (isAr) "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى"
            else "Actions are judged by intentions."
        }
        val bodyStr = CountdownCalculator.applyNumeralStyle(rawBody, config.numeralStyle)

        val refStr = if (hadith != null) {
            val ch = repo.chapterFor(hadith.chapterId)
            val chTitle = if (isAr) ch?.titleAr else ch?.titleEn
            CountdownCalculator.applyNumeralStyle(hadith.reference(isAr, chTitle), config.numeralStyle)
        } else {
            CountdownCalculator.applyNumeralStyle(
                if (isAr) "الأربعون النووية · حديث 1" else "40 Nawawi #1",
                config.numeralStyle
            )
        }

        when (formFactor) {
            WidgetFormFactor.COMPACT_4X1 -> drawCompact4x1(
                context, canvas, w.toFloat(), h.toFloat(), d, isAr, amberAccent, bodyStr, refStr
            )
            WidgetFormFactor.SQUARE_2X2 -> drawSquare2x2(
                context, canvas, w.toFloat(), h.toFloat(), d, isAr, amberAccent, bodyStr, refStr
            )
            WidgetFormFactor.EXPANDED_4X2 -> drawExpanded4x2(
                context, canvas, w.toFloat(), h.toFloat(), d, isAr, amberAccent, bodyStr, refStr
            )
        }

        return bitmap
    }

    private fun drawCompact4x1(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        isAr: Boolean,
        amberAccent: Int,
        bodyStr: String,
        refStr: String
    ) {
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 12f * d
        val btnSize = (h * 0.44f).coerceIn(24f * d, 30f * d)
        val btnLeft = padH
        val btnRect = RectF(btnLeft, (h - btnSize) * 0.5f, btnLeft + btnSize, (h + btnSize) * 0.5f)
        val btnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (btnSize * 0.50f).coerceIn(11f * d, 13.5f * d)
            color = amberAccent
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = btnRect,
            label = "↻",
            textPaint = btnPaint,
            accentColor = amberAccent,
            isHighlighted = true,
            density = d
        )

        val textLeft = (w * 0.18f).coerceAtLeast(btnRect.right + 10f * d)
        val textMaxW = (w - padH - textLeft).coerceAtLeast(70f * d)

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = (h * 0.235f).coerceIn(12.5f * d, 16f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        val maxBodyH = h * 0.60f
        val layout = WidgetEditorialCanvas.buildFittedMultilineLayout(
            text = bodyStr,
            maxWidthPx = textMaxW,
            maxHeightPx = maxBodyH,
            basePaint = bodyPaint,
            minTextSizePx = 10.5f * d,
            maxLines = 2,
            isRtl = isAr,
            alignment = if (isAr) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMultiplier = 1.05f
        )

        val totalBlockH = layout.height + 13f * d
        val startY = ((h - totalBlockH) * 0.5f).coerceAtLeast(6f * d)
        canvas.save()
        canvas.translate(textLeft, startY)
        layout.draw(canvas)
        canvas.restore()

        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.2f * d
            color = amberAccent
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = refStr,
            x = if (isAr) w - padH else textLeft,
            baselineY = (startY + layout.height + 11f * d).coerceAtMost(h - 6f * d),
            maxWidthPx = textMaxW,
            paint = refPaint,
            minTextSizePx = 7.8f * d
        )
    }

    private fun drawSquare2x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        isAr: Boolean,
        amberAccent: Int,
        bodyStr: String,
        refStr: String
    ) {
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val pad = 11f * d
        val pillH = 21f * d
        val pillW = 30f * d
        val pillRect = RectF(pad, pad, pad + pillW, pad + pillH)
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11.5f * d
            color = amberAccent
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = pillRect,
            label = "↻",
            textPaint = pillPaint,
            accentColor = amberAccent,
            isHighlighted = true,
            density = d
        )

        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10f * d
            color = amberAccent
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = if (isAr) "حديث اليوم" else "HADITH",
            x = w - pad,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(pillRect.centerY(), eyebrowPaint),
            maxWidthPx = (w - pad - pillRect.right - 6f * d).coerceAtLeast(40f * d),
            paint = eyebrowPaint,
            minTextSizePx = 8.5f * d
        )

        val bodyTop = pillRect.bottom + 8f * d
        val footerY = h - pad - 4f * d
        val availH = (footerY - 14f * d - bodyTop).coerceAtLeast(40f * d)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = 14f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        val layout = WidgetEditorialCanvas.buildFittedMultilineLayout(
            text = bodyStr,
            maxWidthPx = (w - pad * 2f).coerceAtLeast(60f * d),
            maxHeightPx = availH,
            basePaint = bodyPaint,
            minTextSizePx = 10.5f * d,
            maxLines = 4,
            isRtl = isAr,
            alignment = if (isAr) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMultiplier = 1.08f
        )
        canvas.save()
        canvas.translate(pad, bodyTop + ((availH - layout.height).coerceAtLeast(0f) * 0.45f))
        layout.draw(canvas)
        canvas.restore()

        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = refStr,
            x = if (isAr) w - pad else pad,
            baselineY = footerY,
            maxWidthPx = (w - pad * 2f).coerceAtLeast(60f * d),
            paint = refPaint,
            minTextSizePx = 7.8f * d
        )
    }

    private fun drawExpanded4x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        isAr: Boolean,
        amberAccent: Int,
        bodyStr: String,
        refStr: String
    ) {
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 16f * d
        val padTop = 11f * d
        val padBottom = 11f * d

        // Top-left frosted "↻ حديث" pill (matches hadith_shuffle_zone_left)
        val pillH = 22f * d
        val pillW = (w * 0.28f).coerceIn(58f * d, 84f * d)
        val pillRect = RectF(padH, padTop, padH + pillW, padTop + pillH)
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.2f * d
            color = amberAccent
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = pillRect,
            label = if (isAr) "↻ حديث" else "↻ Next",
            textPaint = pillPaint,
            accentColor = amberAccent,
            isHighlighted = true,
            density = d
        )

        // Top-right warm amber eyebrow
        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.8f * d
            color = amberAccent
            textAlign = Paint.Align.RIGHT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = if (isAr) "حديث اليوم · السنّة" else "HADITH OF THE DAY",
            x = w - padH,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(pillRect.centerY(), eyebrowPaint),
            maxWidthPx = (w - padH - pillRect.right - 10f * d).coerceAtLeast(60f * d),
            paint = eyebrowPaint,
            minTextSizePx = 9f * d
        )

        // Footer rule + source badge
        val footerH = 18f * d
        val divY = h - padBottom - footerH
        WidgetEditorialCanvas.drawHairlineDivider(canvas, padH, w - padH, divY, d)

        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = refStr,
            x = if (isAr) w - padH else padH,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(divY + footerH * 0.58f, refPaint),
            maxWidthPx = (w - padH * 2f).coerceAtLeast(80f * d),
            paint = refPaint,
            minTextSizePx = 8.5f * d
        )

        // Middle Amiri Bold Hadith matn (generous breathing room, crisp diacritics)
        val bodyTop = pillRect.bottom + 8f * d
        val bodyMaxH = (divY - 8f * d - bodyTop).coerceAtLeast(36f * d)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = (if (isAr) 16.5f else 14.5f) * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        val layout = WidgetEditorialCanvas.buildFittedMultilineLayout(
            text = bodyStr,
            maxWidthPx = (w - padH * 2f).coerceAtLeast(80f * d),
            maxHeightPx = bodyMaxH,
            basePaint = bodyPaint,
            minTextSizePx = 11.5f * d,
            maxLines = 4,
            isRtl = isAr,
            alignment = if (isAr) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMultiplier = 1.12f
        )
        val drawTop = bodyTop + ((bodyMaxH - layout.height).coerceAtLeast(0f) * 0.45f)
        canvas.save()
        canvas.translate(padH, drawTop)
        layout.draw(canvas)
        canvas.restore()
    }
}
