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

        val padH = 14f * d
        val padV = 10f * d

        // 1. Header strip (top): Category badge + Total Tasbih count on opposite side
        val headerY = padV + 10f * d
        val totalLabel = if (isArabic) {
            CountdownCalculator.applyNumeralStyle("المجموع $tasbihTotal", config.numeralStyle)
        } else {
            CountdownCalculator.applyNumeralStyle("Total $tasbihTotal", config.numeralStyle)
        }
        val totalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular
            color = palette.secondaryText
            alpha = 215
            textSize = 9.5f * d
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val totalX = if (isArabic) padH else safeW - padH
        canvas.drawText(totalLabel, totalX, headerY, totalPaint)

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = accent
            textSize = 10.5f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val catLabelRaw = if (isArabic) "أذكار ميعاد · ${repo.readCategory().labelAr}" else "Miad Adhkar · ${repo.readCategory().labelEn}"
        val maxCatW = (safeW - padH * 2f - totalPaint.measureText(totalLabel) - 8f * d).coerceAtLeast(60f * d)
        val catLabel = TextUtils.ellipsize(catLabelRaw, headerPaint, maxCatW, TextUtils.TruncateAt.END).toString()
        val headerX = if (isArabic) safeW - padH else padH
        canvas.drawText(catLabel, headerX, headerY, headerPaint)

        // Shared bottom interactive pill strip geometry
        val pillH = 20f * d
        val pillBottom = safeH - padV * 0.72f
        val pillTop = pillBottom - pillH
        val pillRadius = pillH / 2f
        val frostedBgColor = if (palette.isLight) Color.argb(158, 255, 255, 255) else Color.argb(42, 255, 255, 255)
        val frostedDarkBacking = Color.argb(56, 8, 12, 22)
        val frostedStrokeColor = if (palette.isLight) ThemeArtworkRenderer.withAlpha(accent, 118) else Color.argb(104, 255, 255, 255)

        // 2. Physical Left 34%: Interactive 33-cycle Tasbih Ring + frosted "+١ تسبيح" / "+1" pill (aligned to adhkar_tasbih_zone)
        val zoneSplitX = safeW * 0.34f
        val leftZonePad = padH * 0.55f
        val leftZoneRight = (zoneSplitX - 4f * d).coerceAtLeast(leftZonePad + 54f * d)
        val ringAreaW = (leftZoneRight - leftZonePad).coerceAtLeast(54f * d)
        val ringCx = (leftZonePad + leftZoneRight) * 0.5f
        val ringSpaceTop = headerY + 5f * d
        val ringSpaceBottom = pillTop - 5f * d
        val ringSpaceH = (ringSpaceBottom - ringSpaceTop).coerceAtLeast(36f * d)
        val ringCy = ringSpaceTop + ringSpaceH * 0.5f
        val ringRadius = min(ringAreaW * 0.38f, ringSpaceH * 0.44f)

        // Soft backing halo
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isLight) Color.argb(22, 0, 0, 0) else Color.argb(38, 255, 255, 255)
        }
        canvas.drawCircle(ringCx, ringCy, ringRadius + 3.5f * d, haloPaint)

        // Track ring
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f * d
            color = if (palette.isLight) Color.argb(42, 0, 0, 0) else Color.argb(54, 255, 255, 255)
        }
        canvas.drawCircle(ringCx, ringCy, ringRadius, trackPaint)

        // Active progress arc
        val arcRect = RectF(ringCx - ringRadius, ringCy - ringRadius, ringCx + ringRadius, ringCy + ringRadius)
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.5f * d
            strokeCap = Paint.Cap.ROUND
            color = accent
        }
        canvas.drawArc(arcRect, -90f, 360f * cycleProgress, false, arcPaint)

        // Center count inside ring (scales proportionally so it never crowds small heights)
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            color = palette.primaryText
            textSize = (ringRadius * 0.68f).coerceIn(13f * d, 19.5f * d)
            textAlign = Paint.Align.CENTER
        }
        val countStr = CountdownCalculator.applyNumeralStyle(cycleCount.toString(), config.numeralStyle)
        canvas.drawText(countStr, ringCx, ringCy + countPaint.textSize * 0.16f, countPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = palette.secondaryText
            textSize = (ringRadius * 0.34f).coerceIn(8f * d, 9.5f * d)
            textAlign = Paint.Align.CENTER
        }
        val subStr = CountdownCalculator.applyNumeralStyle("/ 33", config.numeralStyle)
        canvas.drawText(subStr, ringCx, ringCy + ringRadius * 0.56f, subPaint)

        // Frosted Tasbih tap pill inside left 34% zone (+١ تسبيح / +1)
        val plusOneStr = CountdownCalculator.applyNumeralStyle("+1", config.numeralStyle)
        val tasbihPillRaw = if (isArabic) "$plusOneStr تسبيح" else plusOneStr
        val tasbihPillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 9.8f * d
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        val maxTasbihPillW = (leftZoneRight - leftZonePad).coerceAtLeast(44f * d)
        val tasbihPillText = TextUtils.ellipsize(tasbihPillRaw, tasbihPillPaint, (maxTasbihPillW - 12f * d).coerceAtLeast(24f * d), TextUtils.TruncateAt.END).toString()
        val tasbihPillW = (tasbihPillPaint.measureText(tasbihPillText) + 14f * d).coerceIn(44f * d, maxTasbihPillW)
        val tasbihPillRect = RectF(
            (ringCx - tasbihPillW / 2f).coerceAtLeast(leftZonePad),
            pillTop,
            (ringCx + tasbihPillW / 2f).coerceAtMost(leftZoneRight),
            pillBottom
        )
        if (!palette.isLight) {
            canvas.drawRoundRect(tasbihPillRect, pillRadius, pillRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frostedDarkBacking })
        }
        canvas.drawRoundRect(tasbihPillRect, pillRadius, pillRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frostedBgColor })
        canvas.drawRoundRect(
            tasbihPillRect, pillRadius, pillRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.85f * d
                color = ThemeArtworkRenderer.withAlpha(accent, if (palette.isLight) 125 else 140)
            }
        )
        val tasbihBaseY = tasbihPillRect.centerY() - (tasbihPillPaint.fontMetrics.ascent + tasbihPillPaint.fontMetrics.descent) / 2f
        canvas.drawText(tasbihPillText, tasbihPillRect.centerX(), tasbihBaseY, tasbihPillPaint)

        // 3. Physical Right 66%: Diacritized Dhikr text + source + frosted "↻ ذكر" / "↻ Next" pill (aligned to adhkar_shuffle_zone)
        val textLeft = zoneSplitX + 8f * d
        val textWidth = (safeW - padH - textLeft).toInt().coerceAtLeast(100)
        val dhikrText = CountdownCalculator.applyNumeralStyle(dhikr.text(isArabic), config.numeralStyle)

        val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            color = palette.primaryText
            textSize = 13f * d
        }
        val layout = StaticLayout.Builder
            .obtain(dhikrText, 0, dhikrText.length, dhikrPaint, textWidth)
            .setAlignment(if (isArabic) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2.2f * d, 1.0f)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val textAreaTop = headerY + 7f * d
        val textAreaBottom = pillTop - 5f * d
        val drawTop = textAreaTop + ((textAreaBottom - textAreaTop - layout.height).coerceAtLeast(0f) * 0.45f)

        canvas.save()
        canvas.translate(textLeft, drawTop)
        layout.draw(canvas)
        canvas.restore()

        // Frosted Shuffle pill inside right 66% zone (↻ ذكر / ↻ Next) + source attribution alongside it
        val shufflePillRaw = if (isArabic) "↻ ذكر" else "↻ Next"
        val shufflePillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 9.8f * d
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        val maxShufflePillW = (textWidth * 0.52f).coerceAtLeast(48f * d)
        val shufflePillText = TextUtils.ellipsize(shufflePillRaw, shufflePillPaint, (maxShufflePillW - 12f * d).coerceAtLeast(24f * d), TextUtils.TruncateAt.END).toString()
        val shufflePillW = (shufflePillPaint.measureText(shufflePillText) + 14f * d).coerceIn(48f * d, maxShufflePillW)
        val shufflePillRect = if (isArabic) {
            RectF(textLeft, pillTop, textLeft + shufflePillW, pillBottom)
        } else {
            RectF(safeW - padH - shufflePillW, pillTop, safeW - padH, pillBottom)
        }
        if (!palette.isLight) {
            canvas.drawRoundRect(shufflePillRect, pillRadius, pillRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frostedDarkBacking })
        }
        canvas.drawRoundRect(shufflePillRect, pillRadius, pillRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frostedBgColor })
        canvas.drawRoundRect(
            shufflePillRect, pillRadius, pillRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.85f * d
                color = frostedStrokeColor
            }
        )
        val shuffleBaseY = shufflePillRect.centerY() - (shufflePillPaint.fontMetrics.ascent + shufflePillPaint.fontMetrics.descent) / 2f
        canvas.drawText(shufflePillText, shufflePillRect.centerX(), shuffleBaseY, shufflePillPaint)

        val source = dhikr.source(isArabic)
        val sourceMaxW = (textWidth - shufflePillW - 8f * d)
        if (source.isNotBlank() && sourceMaxW >= 24f * d) {
            val sourcePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfMedium
                color = palette.secondaryText
                alpha = 210
                textSize = 9.2f * d
                textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val ellipsizedSource = TextUtils.ellipsize(source, sourcePaint, sourceMaxW, TextUtils.TruncateAt.END).toString()
            val srcX = if (isArabic) safeW - padH else textLeft
            val srcBaseY = shufflePillRect.centerY() - (sourcePaint.fontMetrics.ascent + sourcePaint.fontMetrics.descent) / 2f
            canvas.drawText(ellipsizedSource, srcX, srcBaseY, sourcePaint)
        }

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
