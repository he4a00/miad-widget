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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import kotlin.math.min

object AdhkarWidgetRenderer {

    private var tfRegularCache: Typeface? = null
    private var tfMediumCache: Typeface? = null
    private var tfSemiBoldCache: Typeface? = null
    private var tfBoldCache: Typeface? = null

    private fun ensureFonts(context: Context) {
        if (tfRegularCache != null) return
        tfRegularCache = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT
        tfMediumCache = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: tfRegularCache
        tfSemiBoldCache = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) ?: tfMediumCache
        tfBoldCache = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: tfSemiBoldCache
    }

    fun render(
        context: Context,
        config: MiadConfig,
        widthPx: Int,
        heightPx: Int,
        density: Float
    ): Bitmap {
        ensureFonts(context)
        val safeW = widthPx.coerceAtLeast(360)
        val safeH = heightPx.coerceAtLeast(180)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val d = density.coerceAtLeast(1.5f)
        val isArabic = config.isArabic
        val nowMillis = System.currentTimeMillis()

        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val phase = ThemeArtworkRenderer.currentDayPhase(nowMillis, context)
        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, phase
        )
        val rect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat())
        val cornerRadius = config.cornerRadiusDp * d

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Full-bleed gradient + Nano Banana theme art
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, safeH.toFloat(), topColor, palette.bgBottom, Shader.TileMode.CLAMP)
            alpha = (config.glassOpacity * 255).toInt().coerceIn(80, 255)
        }
        canvas.drawRect(rect, bgPaint)

        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(
            context = context,
            canvas = canvas,
            rect = rect,
            config = config.copy(showWeather = false),
            palette = palette,
            accent = accent,
            progress = 0.5f,
            d = d,
            animPhase = 0f,
            nowMillis = nowMillis,
            categoryWorld = ThemeArtworkRenderer.CategoryWorld.ADHKAR
        )

        // Subtle scrim for crisp diacritized Arabic contrast
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isLight) Color.argb(60, 255, 255, 255) else Color.argb(90, 6, 8, 16)
        }
        canvas.drawRect(rect, scrimPaint)

        val tfRegular = tfRegularCache ?: Typeface.DEFAULT
        val tfMedium = tfMediumCache ?: tfRegular
        val tfSemiBold = tfSemiBoldCache ?: tfMedium
        val tfBold = tfBoldCache ?: tfSemiBold

        val repo = AdhkarRepository.getInstance(context)
        val dhikr = repo.currentDhikr(nowMillis)
        val tasbihTotal = repo.readTasbihCount()
        val cycleCount = if (tasbihTotal == 0) 0 else ((tasbihTotal - 1) % 33) + 1
        val cycleProgress = cycleCount / 33f

        val padH = 16f * d
        val padV = 12f * d

        // 1. Header strip (top): Category badge + subtle shuffle hint
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = accent
            textSize = 10.5f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val catLabel = if (isArabic) "أذكار ميعاد · ${repo.readCategory().labelAr}" else "Miad Adhkar · ${repo.readCategory().labelEn}"
        val headerX = if (isArabic) safeW - padH else padH
        val headerY = padV + 10f * d
        canvas.drawText(catLabel, headerX, headerY, headerPaint)

        // 2. Physical Left: Interactive 33-cycle Tasbih Ring (aligned to 112dp adhkar_tasbih_zone)
        val ringAreaW = min(104f * d, safeW * 0.34f)
        val ringCx = padH * 0.6f + ringAreaW * 0.5f
        val ringCy = headerY + (safeH - headerY - padV) * 0.52f
        val ringRadius = min(ringAreaW * 0.36f, (safeH - headerY - padV) * 0.38f)

        // Soft backing halo
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isLight) Color.argb(22, 0, 0, 0) else Color.argb(38, 255, 255, 255)
        }
        canvas.drawCircle(ringCx, ringCy, ringRadius + 4f * d, haloPaint)

        // Track ring
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.5f * d
            color = if (palette.isLight) Color.argb(42, 0, 0, 0) else Color.argb(54, 255, 255, 255)
        }
        canvas.drawCircle(ringCx, ringCy, ringRadius, trackPaint)

        // Active progress arc
        val arcRect = RectF(ringCx - ringRadius, ringCy - ringRadius, ringCx + ringRadius, ringCy + ringRadius)
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.8f * d
            strokeCap = Paint.Cap.ROUND
            color = accent
        }
        canvas.drawArc(arcRect, -90f, 360f * cycleProgress, false, arcPaint)

        // Center count inside ring
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            color = palette.primaryText
            textSize = 20f * d
            textAlign = Paint.Align.CENTER
        }
        val countStr = CountdownCalculator.applyNumeralStyle(cycleCount.toString(), config.numeralStyle)
        canvas.drawText(countStr, ringCx, ringCy + 4f * d, countPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = palette.secondaryText
            textSize = 9.5f * d
            textAlign = Paint.Align.CENTER
        }
        val subStr = CountdownCalculator.applyNumeralStyle("/ 33", config.numeralStyle)
        canvas.drawText(subStr, ringCx, ringCy + 16f * d, subPaint)

        val totalLabel = if (isArabic) {
            CountdownCalculator.applyNumeralStyle("المجموع $tasbihTotal", config.numeralStyle)
        } else {
            CountdownCalculator.applyNumeralStyle("Total $tasbihTotal", config.numeralStyle)
        }
        val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular
            color = palette.secondaryText
            alpha = 200
            textSize = 9.5f * d
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(totalLabel, ringCx, ringCy + ringRadius + 14f * d, totalPaint)

        // 3. Physical Right: Diacritized Dhikr text + source (tap anywhere here to shuffle)
        val textLeft = padH * 0.6f + ringAreaW + 10f * d
        val textWidth = (safeW - padH - textLeft).toInt().coerceAtLeast(100)
        val dhikrText = CountdownCalculator.applyNumeralStyle(dhikr.text(isArabic), config.numeralStyle)

        val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            color = palette.primaryText
            textSize = 13.5f * d
        }
        val layout = StaticLayout.Builder
            .obtain(dhikrText, 0, dhikrText.length, dhikrPaint, textWidth)
            .setAlignment(if (isArabic) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2.5f * d, 1.0f)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val textAreaTop = headerY + 10f * d
        val textAreaBottom = safeH - padV - 14f * d
        val drawTop = textAreaTop + ((textAreaBottom - textAreaTop - layout.height).coerceAtLeast(0f) * 0.42f)

        canvas.save()
        canvas.translate(textLeft, drawTop)
        layout.draw(canvas)
        canvas.restore()

        // Source + tap hint at bottom of right column
        val source = dhikr.source(isArabic)
        val bottomHint = if (source.isNotBlank()) {
            if (isArabic) "$source  ·  اضغط لتغيير الذكر ↻" else "$source · Tap for next ↻"
        } else {
            if (isArabic) "اضغط لتغيير الذكر ↻" else "Tap for next Dhikr ↻"
        }
        val sourcePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = palette.secondaryText
            alpha = 210
            textSize = 9.5f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val ellipsizedSource = TextUtils.ellipsize(bottomHint, TextPaint(sourcePaint), textWidth.toFloat(), TextUtils.TruncateAt.END).toString()
        val srcX = if (isArabic) safeW - padH else textLeft
        canvas.drawText(ellipsizedSource, srcX, safeH - padV - 2f * d, sourcePaint)

        canvas.restore()

        // Crisp subtle border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * d
            shader = LinearGradient(0f, 0f, 0f, safeH.toFloat(), palette.borderTop, palette.borderBottom, Shader.TileMode.CLAMP)
        }
        val inset = 0.75f * d
        canvas.drawRoundRect(
            RectF(inset, inset, safeW - inset, safeH - inset),
            cornerRadius, cornerRadius, borderPaint
        )

        return bmp
    }
}
