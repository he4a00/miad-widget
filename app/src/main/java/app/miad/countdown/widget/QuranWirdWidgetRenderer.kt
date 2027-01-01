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

        val padH = 16f * d
        val availW = (w - padH * 2).coerceAtLeast(100f)
        val align = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isAr) w - padH else padH
        val oppAnchorX = if (isAr) padH else w - padH
        val oppAlign = if (isAr) Paint.Align.LEFT else Paint.Align.RIGHT

        // Top eyebrow label
        canvas.drawText(
            if (isAr) "ورد القرآن اليومي" else "DAILY QURAN WIRD",
            anchorX, 26f * d,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = semibold
                textSize = 11.5f * d
                color = accent
                textAlign = align
            }
        )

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
        canvas.drawText(
            statusText,
            oppAnchorX, 26f * d,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 12f * d
                color = if (doneToday) Color.parseColor("#4ADE80") else palette.primaryText
                textAlign = oppAlign
            }
        )

        // Main Surah title (ellipsized cleanly for narrow widths)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 21f * d
            color = palette.primaryText
            textAlign = align
        }
        val surahTitle = TextUtils.ellipsize(
            if (isAr) bm.surahNameAr else bm.surahNameEn,
            titlePaint,
            availW,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(surahTitle, anchorX, h * 0.50f, titlePaint)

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
            textSize = 11.5f * d
            color = palette.secondaryText
            textAlign = align
        }
        val subText = TextUtils.ellipsize(rawSubText, subPaint, availW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(subText, anchorX, h * 0.69f, subPaint)

        // Sleek Khatma progress bar at bottom
        val barY = h - 20f * d
        val barH = 5f * d
        val barRect = RectF(padH, barY, w - padH, barY + barH)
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
