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
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.QuranRepository

object QuranWirdWidgetRenderer {

    @Volatile private var cachedBold: Typeface? = null
    @Volatile private var cachedSemibold: Typeface? = null
    @Volatile private var cachedRegular: Typeface? = null

    private fun getFonts(context: Context): Triple<Typeface, Typeface, Typeface> {
        val b = cachedBold ?: (ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD).also { cachedBold = it }
        val sb = cachedSemibold ?: (ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) ?: b).also { cachedSemibold = it }
        val r = cachedRegular ?: (ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT).also { cachedRegular = it }
        return Triple(b, sb, r)
    }

    fun render(
        context: Context,
        config: MiadConfig,
        widthPx: Int,
        heightPx: Int,
        density: Float
    ): Bitmap {
        val w = widthPx.coerceAtLeast(240)
        val h = heightPx.coerceAtLeast(110)
        val d = density.coerceAtLeast(1.25f)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())

        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val radius = config.cornerRadiusDp.coerceIn(12f, 30f) * d
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        val dayPhase = ThemeArtworkRenderer.currentDayPhase(context = context)
        val topBg = ThemeArtworkRenderer.applyDaylightTint(palette.bgTop, palette.isLight, config.daylightAdaptive, dayPhase)
        val bgAlpha = (config.glassOpacity.coerceIn(0.35f, 1.0f) * 255).toInt()

        canvas.save()
        canvas.clipPath(clipPath)

        // Base surface matching Miad themes & glass opacity
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                ThemeArtworkRenderer.withAlpha(topBg, bgAlpha),
                ThemeArtworkRenderer.withAlpha(palette.bgBottom, bgAlpha),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bgPaint)
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        val (bold, semibold, regular) = getFonts(context)
        val qRepo = QuranRepository.getInstance(context)
        val bm = qRepo.readBookmark()
        val wCfg = qRepo.readConfig()
        val pagesToday = qRepo.readPagesReadToday()
        val doneToday = qRepo.isWirdCompletedToday()
        val pct = qRepo.khatmaProgress()
        val isAr = config.isArabic

        ThemeArtworkRenderer.drawLivingMotif(
            context, canvas, rect, config, palette, accent, pct.coerceIn(0.05f, 1f), d,
            categoryWorld = ThemeArtworkRenderer.CategoryWorld.QURAN
        )

        val isCompact = h < 118f * d
        val padH = 14f * d
        val padTop = if (isCompact) 9f * d else 11f * d
        val padBottom = if (isCompact) 7f * d else 9f * d
        val availW = (w - padH * 2).coerceAtLeast(100f)
        val align = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isAr) w - padH else padH
        val oppAnchorX = if (isAr) padH else w - padH
        val oppAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT

        val eyebrowY = padTop + 11f * d

        // Completion status + today's pages + subtle 🔥 streak badge on opposite side
        val quranStreak = app.miad.countdown.data.StreakStatsRepository.getInstance(context)
            .computeSnapshot(app.miad.countdown.data.HabitTrack.QURAN).currentStreak
        val streakSuffix = if (quranStreak >= 1) {
            " · 🔥${CountdownCalculator.applyNumeralStyle(quranStreak.toString(), config.numeralStyle)}"
        } else ""
        val statusText = if (doneToday) {
            (if (isAr) "تم اليوم ✓" else "Done ✓") + streakSuffix
        } else {
            val todayStr = CountdownCalculator.applyNumeralStyle("$pagesToday/${wCfg.dailyPagesGoal}", config.numeralStyle)
            (if (isAr) "$todayStr ص" else "$todayStr p") + streakSuffix
        }
        val statusPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = if (isCompact) 11f * d else 11.8f * d
            color = if (doneToday) (if (palette.isLight) Color.parseColor("#15803D") else Color.parseColor("#4ADE80")) else palette.primaryText
            textAlign = oppAlign
        }
        canvas.drawText(statusText, oppAnchorX, eyebrowY, statusPaint)

        // Top eyebrow label (ellipsized cleanly to avoid colliding with status text)
        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semibold
            textSize = if (isCompact) 10.5f * d else 11.2f * d
            color = accent
            textAlign = align
        }
        val maxEyebrowW = (availW - statusPaint.measureText(statusText) - 8f * d).coerceAtLeast(48f * d)
        val eyebrowLabel = TextUtils.ellipsize(
            if (isAr) "ورد القرآن اليومي" else "DAILY QURAN WIRD",
            eyebrowPaint,
            maxEyebrowW,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(eyebrowLabel, anchorX, eyebrowY, eyebrowPaint)

        // Bottom interactive frosted pills (matching wird_plus_page_zone left 50% & wird_done_zone right 50%)
        val pillH = (h * 0.19f).coerceIn(21f * d, 25f * d)
        val pillBottom = h - padBottom
        val pillTop = pillBottom - pillH
        val pillRadius = pillH / 2f
        val pillGap = 8f * d
        val midX = w / 2f

        // Sleek Khatma progress bar cleanly above the bottom action pills
        val barH = 4f * d
        val barY = pillTop - (if (isCompact) 6f * d else 8f * d) - barH
        val barRect = RectF(padH, barY, w - padH, barY + barH)

        // Middle band between eyebrow and progress bar (guarantees zero overlap at any height)
        val midTop = eyebrowY + 4f * d
        val midBottom = barY - 4f * d
        val midH = (midBottom - midTop).coerceAtLeast(24f * d)

        // Main Surah title (ellipsized cleanly for narrow widths)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = if (isCompact) 16f * d else 19.5f * d
            color = palette.primaryText
            textAlign = align
        }
        val surahTitle = TextUtils.ellipsize(
            if (isAr) bm.surahNameAr else bm.surahNameEn,
            titlePaint,
            availW,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(surahTitle, anchorX, midTop + midH * 0.45f, titlePaint)

        // Subtitle: Ayah · Page · Days to Khatma (ellipsized cleanly)
        val ayStr = CountdownCalculator.applyNumeralStyle(bm.ayahNumber.toString(), config.numeralStyle)
        val pStr = CountdownCalculator.applyNumeralStyle(bm.page.toString(), config.numeralStyle)
        val tStr = CountdownCalculator.applyNumeralStyle("604", config.numeralStyle)
        val estStr = CountdownCalculator.applyNumeralStyle(qRepo.estimatedDaysRemaining().toString(), config.numeralStyle)
        val rawSubText = if (isAr) {
            "آية $ayStr  ·  ص $pStr من $tStr  ·  باقي ~$estStr يوم للختمة"
        } else {
            "Ayah $ayStr  ·  p.$pStr/$tStr  ·  ~$estStr days left"
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = if (isCompact) 10.2f * d else 11.2f * d
            color = palette.secondaryText
            textAlign = align
        }
        val subText = TextUtils.ellipsize(rawSubText, subPaint, availW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(subText, anchorX, midTop + midH * 0.88f, subPaint)

        // Draw Khatma progress bar
        canvas.drawRoundRect(
            barRect, barH / 2f, barH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 38) }
        )
        val fillW = (barRect.width() * pct.coerceIn(0.03f, 1f))
        val fillRect = if (isAr) {
            RectF(barRect.right - fillW, barY, barRect.right, barY + barH)
        } else {
            RectF(barRect.left, barY, barRect.left + fillW, barY + barH)
        }
        canvas.drawRoundRect(
            fillRect, barH / 2f, barH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        )

        // Left pill: +١ صفحة / +1p (aligned to wird_plus_page_zone)
        val plusRect = RectF(padH, pillTop, midX - pillGap / 2f, pillBottom)
        val frostedBgColor = if (palette.isLight) Color.argb(158, 255, 255, 255) else Color.argb(42, 255, 255, 255)
        val frostedStrokeColor = if (palette.isLight) ThemeArtworkRenderer.withAlpha(accent, 115) else Color.argb(102, 255, 255, 255)

        if (!palette.isLight) {
            canvas.drawRoundRect(
                plusRect, pillRadius, pillRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 8, 12, 22) }
            )
        }
        canvas.drawRoundRect(
            plusRect, pillRadius, pillRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frostedBgColor }
        )
        canvas.drawRoundRect(
            plusRect, pillRadius, pillRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.9f * d
                color = frostedStrokeColor
            }
        )
        val oneStr = CountdownCalculator.applyNumeralStyle("1", config.numeralStyle)
        val plusLabelRaw = if (isAr) "+$oneStr صفحة" else "+${oneStr}p"
        val plusTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semibold
            textSize = if (isCompact) 10.2f * d else 11f * d
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        val plusLabel = TextUtils.ellipsize(plusLabelRaw, plusTextPaint, (plusRect.width() - 10f * d).coerceAtLeast(24f * d), TextUtils.TruncateAt.END).toString()
        val plusBaseY = plusRect.centerY() - (plusTextPaint.fontMetrics.ascent + plusTextPaint.fontMetrics.descent) / 2f
        canvas.drawText(plusLabel, plusRect.centerX(), plusBaseY, plusTextPaint)

        // Right pill: تم الورد ✓ / Done ✓ (aligned to wird_done_zone; gold/emerald active state when done!)
        val doneRect = RectF(midX + pillGap / 2f, pillTop, w - padH, pillBottom)
        if (doneToday) {
            canvas.drawRoundRect(
                doneRect, pillRadius, pillRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        doneRect.left, doneRect.top, doneRect.right, doneRect.bottom,
                        if (palette.isLight) Color.argb(56, 22, 163, 74) else Color.argb(72, 52, 211, 153),
                        if (palette.isLight) Color.argb(52, 202, 138, 4) else Color.argb(66, 245, 206, 102),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            canvas.drawRoundRect(
                doneRect, pillRadius, pillRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.05f * d
                    color = if (palette.isLight) Color.argb(170, 21, 128, 61) else Color.argb(195, 74, 222, 128)
                }
            )
        } else {
            if (!palette.isLight) {
                canvas.drawRoundRect(
                    doneRect, pillRadius, pillRadius,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 8, 12, 22) }
                )
            }
            canvas.drawRoundRect(
                doneRect, pillRadius, pillRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frostedBgColor }
            )
            canvas.drawRoundRect(
                doneRect, pillRadius, pillRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f * d
                    color = ThemeArtworkRenderer.withAlpha(accent, if (palette.isLight) 125 else 135)
                }
            )
        }
        val doneLabelRaw = if (isAr) "تم الورد ✓" else "Done ✓"
        val doneTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (doneToday) bold else semibold
            textSize = if (isCompact) 10.2f * d else 11f * d
            color = if (doneToday) {
                if (palette.isLight) Color.parseColor("#14532D") else Color.parseColor("#6EE7B7")
            } else {
                palette.primaryText
            }
            textAlign = Paint.Align.CENTER
        }
        val doneLabel = TextUtils.ellipsize(doneLabelRaw, doneTextPaint, (doneRect.width() - 10f * d).coerceAtLeast(24f * d), TextUtils.TruncateAt.END).toString()
        val doneBaseY = doneRect.centerY() - (doneTextPaint.fontMetrics.ascent + doneTextPaint.fontMetrics.descent) / 2f
        canvas.drawText(doneLabel, doneRect.centerX(), doneBaseY, doneTextPaint)

        // Unified luminous gradient hairline border
        canvas.restore()
        canvas.drawRoundRect(
            RectF(0.75f * d, 0.75f * d, w - 0.75f * d, h - 0.75f * d),
            radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.1f * d
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    palette.borderTop, palette.borderBottom, Shader.TileMode.CLAMP
                )
            }
        )
        return bitmap
    }
}
