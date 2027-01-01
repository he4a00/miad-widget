package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HadithRepository
import app.miad.countdown.data.MiadConfig

object HadithWidgetRenderer {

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
        ThemeArtworkRenderer.drawLivingMotif(
            context, canvas, rect, config, palette, accent, 0.45f, d,
            categoryWorld = ThemeArtworkRenderer.CategoryWorld.HADITH
        )

        val (_, semibold, regular) = getFonts(context)
        val repo = HadithRepository.getInstance(context)
        val hadith = repo.dailyHadith()
        val isAr = config.isArabic

        val padH = 16f * d
        val align = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isAr) w - padH else padH

        // Shuffle pill on top-left (always aligns with hadith_shuffle_zone_left in widget_miad_hadith.xml)
        val pillText = if (isAr) "↻ حديث آخر" else "↻ Next"
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semibold
            textSize = 10f * d
            color = accent
            textAlign = Paint.Align.CENTER
        }
        val pillW = (pillPaint.measureText(pillText) + 18f * d).coerceAtLeast(56f * d)
        val pillH = 21f * d
        val pillRect = RectF(padH, 10f * d, padH + pillW, 10f * d + pillH)
        canvas.drawRoundRect(
            pillRect, pillH / 2f, pillH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ThemeArtworkRenderer.withAlpha(accent, 34) }
        )
        canvas.drawRoundRect(
            pillRect, pillH / 2f, pillH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.8f * d
                color = ThemeArtworkRenderer.withAlpha(accent, 90)
            }
        )
        canvas.drawText(
            pillText,
            pillRect.centerX(),
            pillRect.centerY() + 3.5f * d,
            pillPaint
        )

        // Top eyebrow label — always anchored to top-right so it NEVER collides with top-left shuffle pill in LTR or RTL
        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semibold
            textSize = 11f * d
            color = accent
            textAlign = Paint.Align.RIGHT
        }
        val eyebrowAvailW = (w - padH - pillRect.right - 10f * d).coerceAtLeast(60f * d)
        val eyebrowRaw = if (isAr) "حديث اليوم · السنّة" else "HADITH OF THE DAY"
        val eyebrowStr = TextUtils.ellipsize(eyebrowRaw, eyebrowPaint, eyebrowAvailW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(eyebrowStr, w - padH, 24.5f * d, eyebrowPaint)

        // Main Hadith body text (wrapped cleanly up to 3 lines with user numeral style)
        val rawBody = if (hadith != null) {
            if (isAr) hadith.shortPreviewAr(170) else hadith.shortPreviewEn(170)
        } else {
            if (isAr) "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى"
            else "Actions are judged by intentions."
        }
        val bodyStr = CountdownCalculator.applyNumeralStyle(rawBody, config.numeralStyle)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semibold
            textSize = (if (isAr) 13.5f else 12.5f) * d
            color = palette.primaryText
        }
        val textWidth = (w - padH * 2).toInt().coerceAtLeast(100)
        val layoutAlign = if (isAr) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        val staticLayout = StaticLayout.Builder
            .obtain(bodyStr, 0, bodyStr.length, bodyPaint, textWidth)
            .setAlignment(layoutAlign)
            .setLineSpacing(2.5f * d, 1.0f)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val bodyTop = 38f * d
        canvas.save()
        canvas.translate(padH, bodyTop)
        staticLayout.draw(canvas)
        canvas.restore()

        // Footer reference line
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
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 10.5f * d
            color = palette.secondaryText
            textAlign = align
        }
        val ellipsizedRef = TextUtils.ellipsize(refStr, footerPaint, w - padH * 2, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedRef, anchorX, h - 13f * d, footerPaint)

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
