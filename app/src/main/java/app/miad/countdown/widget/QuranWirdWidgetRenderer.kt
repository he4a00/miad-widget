package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HabitTrack
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.StreakStatsRepository
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor
import kotlin.math.min

object QuranWirdWidgetRenderer {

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

        val accent = config.customAccentArgb ?: WidgetEditorialCanvas.ACCENT_QURAN_EMERALD
        val goldAccent = WidgetEditorialCanvas.ACCENT_GLANCE_GOLD
        val cornerRadius = WidgetEditorialCanvas.resolveCornerRadius(config.cornerRadiusDp, w, h, d)
        val useArt = WidgetEditorialCanvas.isArtBackdropEnabled(context)

        WidgetEditorialCanvas.drawEditorialGlassSurface(
            canvas = canvas,
            width = w,
            height = h,
            cornerRadius = cornerRadius,
            accentColor = accent,
            opacityFraction = config.glassOpacity,
            artDrawableRes = if (useArt) R.drawable.art_quran_hub else null,
            useArtBackdrop = useArt,
            context = context,
            density = d
        )

        val qRepo = QuranRepository.getInstance(context)
        val bm = qRepo.readBookmark()
        val wCfg = qRepo.readConfig()
        val pagesToday = qRepo.readPagesReadToday()
        val doneToday = qRepo.isWirdCompletedToday()
        val pct = qRepo.khatmaProgress().coerceIn(0f, 1f)
        val estDays = qRepo.estimatedDaysRemaining()
        val quranStreak = StreakStatsRepository.getInstance(context)
            .computeSnapshot(HabitTrack.QURAN).currentStreak

        when (formFactor) {
            WidgetFormFactor.COMPACT_4X1 -> drawCompact4x1(
                context = context,
                canvas = canvas,
                w = w.toFloat(),
                h = h.toFloat(),
                d = d,
                config = config,
                accent = accent,
                goldAccent = goldAccent,
                surahName = if (config.isArabic) bm.surahNameAr else bm.surahNameEn,
                page = bm.page,
                pagesToday = pagesToday,
                dailyGoal = wCfg.dailyPagesGoal,
                doneToday = doneToday,
                pct = pct
            )
            WidgetFormFactor.SQUARE_2X2 -> drawSquare2x2(
                context = context,
                canvas = canvas,
                w = w.toFloat(),
                h = h.toFloat(),
                d = d,
                config = config,
                accent = accent,
                goldAccent = goldAccent,
                surahName = if (config.isArabic) bm.surahNameAr else bm.surahNameEn,
                page = bm.page,
                doneToday = doneToday,
                pct = pct,
                streak = quranStreak
            )
            WidgetFormFactor.EXPANDED_4X2 -> drawExpanded4x2(
                context = context,
                canvas = canvas,
                w = w.toFloat(),
                h = h.toFloat(),
                d = d,
                config = config,
                accent = accent,
                goldAccent = goldAccent,
                surahName = if (config.isArabic) bm.surahNameAr else bm.surahNameEn,
                ayahNumber = bm.ayahNumber,
                page = bm.page,
                pagesToday = pagesToday,
                dailyGoal = wCfg.dailyPagesGoal,
                doneToday = doneToday,
                pct = pct,
                estDays = estDays,
                streak = quranStreak
            )
        }

        return bitmap
    }

    /**
     * COMPACT 4×1 Ribbon:
     * - Physical Right (60%): Amiri Bold Surah title + "ص ٢٥ / ٦٠٤" + slim gold/emerald progress bar.
     * - Physical Left (40%): Two sleek obsidian-gold frosted pills: "+١" (0..20%) & "✓" (20..40%).
     */
    private fun drawCompact4x1(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        goldAccent: Int,
        surahName: String,
        page: Int,
        pagesToday: Int,
        dailyGoal: Int,
        doneToday: Boolean,
        pct: Float
    ) {
        val isAr = config.isArabic
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 12f * d
        val pillZoneW = w * 0.40f
        val pillGap = 6f * d
        val pillH = (h * 0.46f).coerceIn(24f * d, 32f * d)
        val pillTop = (h - pillH) * 0.5f
        val eachPillW = ((pillZoneW - padH - pillGap - 4f * d) * 0.5f).coerceAtLeast(32f * d)

        val plusRect = RectF(padH, pillTop, padH + eachPillW, pillTop + pillH)
        val doneRect = RectF(plusRect.right + pillGap, pillTop, plusRect.right + pillGap + eachPillW, pillTop + pillH)

        val oneStr = CountdownCalculator.applyNumeralStyle("1", config.numeralStyle)
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (pillH * 0.45f).coerceIn(11f * d, 13.5f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
        }

        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = plusRect,
            label = "+$oneStr",
            textPaint = pillPaint,
            accentColor = goldAccent,
            isCompleted = false,
            isHighlighted = false,
            density = d
        )
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = doneRect,
            label = "✓",
            textPaint = pillPaint,
            accentColor = accent,
            isCompleted = doneToday,
            isHighlighted = !doneToday,
            density = d
        )

        // Right 60%: Amiri Surah Title + Page meta + Slim emerald-gold progress bar
        val rightStart = pillZoneW + 6f * d
        val rightEnd = w - padH
        val rightW = (rightEnd - rightStart).coerceAtLeast(70f * d)

        val pageLabel = CountdownCalculator.applyNumeralStyle(
            if (isAr) "ص $page / 604" else "p.$page / 604",
            config.numeralStyle
        )
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (h * 0.165f).coerceIn(9f * d, 10.8f * d)
            color = if (doneToday) WidgetEditorialCanvas.EMERALD_DONE_TEXT else WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val titleCy = h * 0.37f
        val metaW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = pageLabel,
            x = if (isAr) rightStart else rightEnd,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(titleCy, metaPaint),
            maxWidthPx = rightW * 0.44f,
            paint = metaPaint,
            minTextSizePx = 8f * d
        )

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = (h * 0.31f).coerceIn(15.5f * d, 21f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val titleMaxW = (rightW - metaW - 8f * d).coerceAtLeast(48f * d)
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = surahName,
            x = if (isAr) rightEnd else rightStart,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(titleCy, titlePaint),
            maxWidthPx = titleMaxW,
            paint = titlePaint,
            minTextSizePx = 12f * d
        )

        // Slim progress bar cleanly positioned below title
        val barH = 3.6f * d
        val barTop = h * 0.72f
        val barRect = RectF(rightStart, barTop, rightEnd, barTop + barH)
        WidgetEditorialCanvas.drawProgressBar(
            canvas = canvas,
            rect = barRect,
            progress = pct.coerceAtLeast(0.02f),
            isRtl = isAr,
            activeColor = accent,
            secondaryActiveColor = goldAccent
        )
    }

    /**
     * SQUARE 2×2 Hero Tile:
     * - Top: Eyebrow + vector streak mark.
     * - Center: Thin gold/emerald progress ring with current page + Amiri Surah title.
     * - Bottom: Sleek obsidian-frosted "+١" & "✓" pills.
     */
    private fun drawSquare2x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        goldAccent: Int,
        surahName: String,
        page: Int,
        doneToday: Boolean,
        pct: Float,
        streak: Int
    ) {
        val isAr = config.isArabic
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val pad = 11f * d
        val availW = (w - pad * 2f).coerceAtLeast(60f * d)

        // Top eyebrow + optional streak vector mark
        val topCy = pad + 7f * d
        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 9.5f * d
            color = accent
            textAlign = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = if (isAr) "ورد القرآن" else "QURAN WIRD",
            x = if (isAr) w - pad else pad,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, eyebrowPaint),
            maxWidthPx = availW * 0.65f,
            paint = eyebrowPaint,
            minTextSizePx = 8f * d
        )
        if (streak >= 1) {
            val sStr = CountdownCalculator.applyNumeralStyle(streak.toString(), config.numeralStyle)
            val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfSemiBold
                textSize = 9.5f * d
                color = goldAccent
                textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            if (isAr) {
                WidgetEditorialCanvas.drawStreakMark(canvas, pad + 4.5f * d, topCy, 9f * d, goldAccent)
                canvas.drawText(sStr, pad + 11f * d, WidgetEditorialCanvas.verticalCenterBaseline(topCy, sPaint), sPaint)
            } else {
                WidgetEditorialCanvas.drawStreakMark(canvas, w - pad - 4.5f * d, topCy, 9f * d, goldAccent)
                canvas.drawText(sStr, w - pad - 11f * d, WidgetEditorialCanvas.verticalCenterBaseline(topCy, sPaint), sPaint)
            }
        }

        // Bottom pills geometry first so center ring + title fit cleanly above
        val pillH = (h * 0.195f).coerceIn(21f * d, 26f * d)
        val pillTop = h - pad - pillH
        val pillGap = 6f * d
        val midX = w * 0.5f
        val plusRect = RectF(pad, pillTop, midX - pillGap * 0.5f, h - pad)
        val doneRect = RectF(midX + pillGap * 0.5f, pillTop, w - pad, h - pad)

        // Center thin gold/emerald progress ring + Amiri Surah title below ring
        val contentTop = topCy + 9f * d
        val contentBottom = pillTop - 6f * d
        val contentH = (contentBottom - contentTop).coerceAtLeast(48f * d)

        val ringR = min(availW * 0.24f, contentH * 0.30f).coerceIn(18f * d, 28f * d)
        val ringCx = w * 0.5f
        val ringCy = contentTop + ringR + 2f * d
        WidgetEditorialCanvas.drawProgressRing(
            canvas = canvas,
            cx = ringCx,
            cy = ringCy,
            radius = ringR,
            strokeWidth = 2.8f * d,
            progress = pct.coerceAtLeast(0.03f),
            activeColor = if (doneToday) accent else goldAccent
        )

        val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (ringR * 0.62f).coerceIn(11f * d, 16f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        val pageStr = CountdownCalculator.applyNumeralStyle(page.toString(), config.numeralStyle)
        canvas.drawText(pageStr, ringCx, WidgetEditorialCanvas.verticalCenterBaseline(ringCy - ringR * 0.10f, pageNumPaint), pageNumPaint)

        val ofPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (ringR * 0.32f).coerceIn(7f * d, 8.8f * d)
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        val totalStr = CountdownCalculator.applyNumeralStyle("/604", config.numeralStyle)
        canvas.drawText(totalStr, ringCx, ringCy + ringR * 0.46f, ofPaint)

        val titleCy = (ringCy + ringR + contentBottom) * 0.5f
        val surahPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = 15.5f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = surahName,
            x = w * 0.5f,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(titleCy, surahPaint),
            maxWidthPx = availW,
            paint = surahPaint,
            minTextSizePx = 11.5f * d
        )

        val oneStr = CountdownCalculator.applyNumeralStyle("1", config.numeralStyle)
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = plusRect,
            label = "+$oneStr",
            textPaint = pillPaint,
            accentColor = goldAccent,
            density = d
        )
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = doneRect,
            label = "✓",
            textPaint = pillPaint,
            accentColor = accent,
            isCompleted = doneToday,
            isHighlighted = !doneToday,
            density = d
        )
    }

    /**
     * EXPANDED 4×2 Editorial Wird Card:
     * - Top: Emerald eyebrow (right) + Today's progress & crisp vector streak mark (left).
     * - Middle: Generous Amiri Bold Surah Hero + Ayah/Page/Khatma ETA subtitle + slim emerald/gold progress bar.
     * - Bottom: Crisp obsidian-frosted "+١ صفحة" & "تم الورد ✓" pills (zero muddy gradient!).
     */
    private fun drawExpanded4x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        goldAccent: Int,
        surahName: String,
        ayahNumber: Int,
        page: Int,
        pagesToday: Int,
        dailyGoal: Int,
        doneToday: Boolean,
        pct: Float,
        estDays: Int,
        streak: Int
    ) {
        val isAr = config.isArabic
        val tfAmiriBold = WidgetEditorialCanvas.amiriBold(context)
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfRegular = WidgetEditorialCanvas.plexRegular(context)

        val padH = 16f * d
        val padTop = 12f * d
        val padBottom = 10f * d
        val availW = (w - padH * 2f).coerceAtLeast(100f * d)
        val align = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isAr) w - padH else padH

        // Top row: Eyebrow + Status & Vector Streak Mark
        val topCy = padTop + 7f * d
        val statusLabel = if (doneToday) {
            if (isAr) "تم اليوم ✓" else "Done ✓"
        } else {
            val todayStr = CountdownCalculator.applyNumeralStyle("$pagesToday/$dailyGoal", config.numeralStyle)
            if (isAr) "$todayStr ص" else "$todayStr p"
        }
        val statusPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = 11f * d
            color = if (doneToday) WidgetEditorialCanvas.EMERALD_DONE_TEXT else WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        var oppEdgeX = if (isAr) padH else w - padH
        var oppUsedW = 0f
        if (streak >= 1) {
            val markSize = 10f * d
            val sStr = CountdownCalculator.applyNumeralStyle(streak.toString(), config.numeralStyle)
            val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfSemiBold
                textSize = 10.5f * d
                color = goldAccent
                textAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            val sTextW = sPaint.measureText(sStr)
            if (isAr) {
                WidgetEditorialCanvas.drawStreakMark(canvas, oppEdgeX + markSize * 0.5f, topCy, markSize, goldAccent)
                canvas.drawText(sStr, oppEdgeX + markSize + 3.5f * d, WidgetEditorialCanvas.verticalCenterBaseline(topCy, sPaint), sPaint)
                oppEdgeX += markSize + 3.5f * d + sTextW + 8f * d
                oppUsedW += markSize + 3.5f * d + sTextW + 8f * d
            } else {
                WidgetEditorialCanvas.drawStreakMark(canvas, oppEdgeX - markSize * 0.5f, topCy, markSize, goldAccent)
                canvas.drawText(sStr, oppEdgeX - markSize - 3.5f * d, WidgetEditorialCanvas.verticalCenterBaseline(topCy, sPaint), sPaint)
                oppEdgeX -= markSize + 3.5f * d + sTextW + 8f * d
                oppUsedW += markSize + 3.5f * d + sTextW + 8f * d
            }
        }
        val statusW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = statusLabel,
            x = oppEdgeX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, statusPaint),
            maxWidthPx = availW * 0.42f,
            paint = statusPaint,
            minTextSizePx = 9f * d
        )
        oppUsedW += statusW + 10f * d

        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.5f * d
            color = accent
            textAlign = align
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = if (isAr) "ورد القرآن اليومي" else "DAILY QURAN WIRD",
            x = anchorX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, eyebrowPaint),
            maxWidthPx = (availW - oppUsedW).coerceAtLeast(60f * d),
            paint = eyebrowPaint,
            minTextSizePx = 9f * d
        )

        // Bottom frosted action pills
        val pillH = (h * 0.21f).coerceIn(24f * d, 29f * d)
        val pillBottom = h - padBottom
        val pillTop = pillBottom - pillH
        val pillGap = 9f * d
        val midX = w * 0.5f

        // Slim emerald-gold progress bar cleanly above pills
        val barH = 3.8f * d
        val barY = pillTop - 9f * d - barH
        val barRect = RectF(padH, barY, w - padH, barY + barH)
        WidgetEditorialCanvas.drawProgressBar(
            canvas = canvas,
            rect = barRect,
            progress = pct.coerceAtLeast(0.02f),
            isRtl = isAr,
            activeColor = accent,
            secondaryActiveColor = goldAccent
        )

        // Middle band: Generous Amiri Surah Hero + Ayah/Page/Khatma ETA subtitle
        val midTop = topCy + 10f * d
        val midBottom = barY - 6f * d
        val midH = (midBottom - midTop).coerceAtLeast(32f * d)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfAmiriBold
            textSize = (h * 0.165f).coerceIn(19f * d, 24f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = align
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = surahName,
            x = anchorX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(midTop + midH * 0.34f, titlePaint),
            maxWidthPx = availW,
            paint = titlePaint,
            minTextSizePx = 14f * d
        )

        val ayStr = CountdownCalculator.applyNumeralStyle(ayahNumber.toString(), config.numeralStyle)
        val pStr = CountdownCalculator.applyNumeralStyle(page.toString(), config.numeralStyle)
        val tStr = CountdownCalculator.applyNumeralStyle("604", config.numeralStyle)
        val estStr = CountdownCalculator.applyNumeralStyle(estDays.toString(), config.numeralStyle)
        val subText = if (isAr) {
            "آية $ayStr · ص $pStr من $tStr · باقي ~$estStr يوم للختمة"
        } else {
            "Ayah $ayStr · p.$pStr/$tStr · ~$estStr days left"
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular
            textSize = 10.8f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = align
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = subText,
            x = anchorX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(midTop + midH * 0.80f, subPaint),
            maxWidthPx = availW,
            paint = subPaint,
            minTextSizePx = 8.8f * d
        )

        // Draw bottom pills (matching wird_plus_4x2 left & wird_done_4x2 right)
        val oneStr = CountdownCalculator.applyNumeralStyle("1", config.numeralStyle)
        val plusRect = RectF(padH, pillTop, midX - pillGap * 0.5f, pillBottom)
        val doneRect = RectF(midX + pillGap * 0.5f, pillTop, w - padH, pillBottom)

        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = plusRect,
            label = if (isAr) "+$oneStr صفحة" else "+${oneStr} Page",
            textPaint = pillPaint,
            accentColor = goldAccent,
            isCompleted = false,
            isHighlighted = false,
            density = d
        )
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = doneRect,
            label = if (isAr) "تم الورد ✓" else "Done ✓",
            textPaint = pillPaint,
            accentColor = accent,
            isCompleted = doneToday,
            isHighlighted = !doneToday,
            density = d
        )
    }
}
