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

    fun render(
        context: Context,
        config: MiadConfig,
        widthPx: Int,
        heightPx: Int,
        density: Float
    ): Bitmap {
        val w = widthPx.coerceAtLeast(220)
        val h = heightPx.coerceAtLeast(110)
        val d = density.coerceAtLeast(1f)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())

        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val radius = config.cornerRadiusDp.coerceIn(12f, 30f) * d
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        canvas.save()
        canvas.clipPath(clipPath)

        // Base surface matching Miad themes
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                palette.bgTop, palette.bgBottom, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bgPaint)
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(context, canvas, rect, config, palette, accent, 0.45f, d)

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val semibold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) ?: bold
        val regular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT

        val repo = HadithRepository.getInstance(context)
        val hadith = repo.dailyHadith()
        val isAr = config.isArabic

        val padH = 18f * d
        val align = if (isAr) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isAr) w - padH else padH

        // Top eyebrow label
        canvas.drawText(
            if (isAr) "حديث اليوم · السنّة" else "HADITH OF THE DAY",
            anchorX, 25f * d,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = semibold
                textSize = 11f * d
                color = accent
                textAlign = align
            }
        )

        // Shuffle pill on top-left (always aligns with hadith_shuffle_zone_left)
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

        // Main Hadith body text (wrapped cleanly up to 3 lines)
        val bodyStr = if (hadith != null) {
            if (isAr) hadith.shortPreviewAr(170) else hadith.shortPreviewEn(170)
        } else {
            if (isAr) "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى"
            else "Actions are judged by intentions."
        }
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
            if (isAr) "الأربعون النووية · حديث ١" else "40 Nawawi #1"
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 10.5f * d
            color = palette.secondaryText
            textAlign = align
        }
        val ellipsizedRef = TextUtils.ellipsize(refStr, footerPaint, w - padH * 2, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedRef, anchorX, h - 13f * d, footerPaint)

        // Crisp hairline border
        canvas.restore()
        canvas.drawRoundRect(
            RectF(0.75f * d, 0.75f * d, w - 0.75f * d, h - 0.75f * d),
            radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f * d
                color = palette.borderTop
            }
        )
        return bitmap
    }
}
