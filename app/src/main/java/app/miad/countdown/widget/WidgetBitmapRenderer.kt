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
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.CountdownSnapshot
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ProgressStyle
import app.miad.countdown.data.ResolvedThemePalette
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.data.WidgetLayoutStyle
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

enum class WidgetSizeMode {
    COMPACT_2X2,
    MEDIUM_4X2,
    WIDE_4X1;

    companion object {
        fun fromDp(widthDp: Int, heightDp: Int): WidgetSizeMode {
            return when {
                heightDp < 105 -> WIDE_4X1
                widthDp < 220 -> COMPACT_2X2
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
        density: Float = context.resources.displayMetrics.density,
        weather: WeatherSnapshot? = null
    ): Bitmap {
        ensureFonts(context)
        val w = widthPx.coerceAtLeast(240)
        val h = heightPx.coerceAtLeast(100)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val d = density.coerceIn(1.5f, 3.5f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val cornerRadius = (config.cornerRadiusDp * d).coerceAtMost(min(w, h) * 0.44f)
        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Gallery Diptych: Countdown places the unobstructed painting on the RIGHT (artOnLeft = false)
        // melting into a calm matte editorial panel on the LEFT.
        val useSplit = sizeMode != WidgetSizeMode.COMPACT_2X2 &&
            config.layoutStyle == WidgetLayoutStyle.BALANCED_HERO
        if (useSplit) {
            ThemeArtworkRenderer.drawGallerySplitSurface(
                context = context,
                canvas = canvas,
                rect = rect,
                config = config,
                palette = palette,
                accent = accent,
                artOnLeft = false,
                d = d,
                weather = weather
            )
        } else {
            val alphaInt = (config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
            val topColor = ThemeArtworkRenderer.applyDaylightTint(
                palette.bgTop, palette.isLight, config.daylightAdaptive,
                ThemeArtworkRenderer.currentDayPhase()
            )
            canvas.drawRect(
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, rect.height(),
                        ThemeArtworkRenderer.withAlpha(topColor, alphaInt),
                        ThemeArtworkRenderer.withAlpha(palette.bgBottom, alphaInt),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            ThemeArtworkRenderer.drawLivingMotif(
                context, canvas, rect, config, palette, accent, snapshot.progress, d,
                weather = weather
            )
        }

        canvas.restore()

        // Crisp 1dp hairline border
        val strokeWidth = 1f * d
        val borderRect = RectF(
            rect.left + strokeWidth / 2f,
            rect.top + strokeWidth / 2f,
            rect.right - strokeWidth / 2f,
            rect.bottom - strokeWidth / 2f
        )
        canvas.drawRoundRect(
            borderRect,
            cornerRadius,
            cornerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                shader = LinearGradient(
                    0f, 0f, 0f, rect.height(),
                    palette.borderTop,
                    palette.borderBottom,
                    Shader.TileMode.CLAMP
                )
            }
        )

        when (sizeMode) {
            WidgetSizeMode.MEDIUM_4X2 -> when (config.layoutStyle) {
                WidgetLayoutStyle.BALANCED_HERO -> drawGallerySplitCountdown4x2(
                    canvas, rect, config, palette, accent, snapshot, d
                )
                WidgetLayoutStyle.INLINE_TRIO -> drawInlineTrio(
                    canvas, rect, config, palette, accent, snapshot, d
                )
                WidgetLayoutStyle.DAYS_DOT_GRID -> drawDaysDotGrid(
                    canvas, rect, config, palette, accent, snapshot, d
                )
            }
            WidgetSizeMode.COMPACT_2X2 -> drawCompact2x2(
                canvas, rect, config, palette, accent, snapshot, d
            )
            WidgetSizeMode.WIDE_4X1 -> drawWideGallery4x1(
                canvas, rect, config, palette, accent, snapshot, d
            )
        }

        return bitmap
    }

    /**
     * Signature v7.0 Gallery Split Countdown (4×2):
     * - RIGHT 44%: Pure unobstructed Nano Banana painting (moon, mountains, Fuji, dunes, sea)
     * - LEFT 56%: Calm matte editorial typography — strictly 3 clean elements:
     *   1. Quiet Title
     *   2. Oversized Hero Days + compact H:M underneath
     *   3. Sleek progress hairline/ticks along the bottom of the typography zone
     */
    private fun drawGallerySplitCountdown4x2(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padLeft = 22f * d
        val padV = 18f * d
        val panelRight = rect.width() * 0.60f
        val panelW = (panelRight - padLeft).coerceAtLeast(110f * d)
        val heroTypeface = if (config.heroBold) cachedBold else cachedMedium

        val align = Paint.Align.LEFT
        val anchorX = padLeft

        // Element 1: Quiet Title (optional in Minimal Mode)
        if (!config.minimalMode) {
            val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
            val titleText = CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 12.5f * d
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 235)
                textAlign = align
            }
            val ellipsized = TextUtils.ellipsize(titleText, titlePaint, panelW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipsized, anchorX, padV + 11f * d, titlePaint)
        }

        // Element 2: Oversized Hero Days + quiet H · M line directly below
        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)

        val heroSize = (rect.height() * 0.36f).coerceIn(40f * d, 58f * d)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = heroTypeface
            textSize = heroSize
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = Paint.Align.LEFT
        }
        val unitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 14.5f * d
            color = accent
            textAlign = Paint.Align.LEFT
        }

        val heroY = rect.height() * 0.56f
        canvas.drawText(daysStr, anchorX, heroY, heroPaint)
        val daysW = heroPaint.measureText(daysStr)
        canvas.drawText(dayUnit, anchorX + daysW + 8f * d, heroY - 3f * d, unitPaint)

        // Crisp quiet Hours · Minutes caption
        val hmText = if (isArabic) {
            "$hStr ساعة  ·  $mStr دقيقة"
        } else {
            "${hStr}h  ·  ${mStr}m"
        }
        val hmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12.5f * d
            color = palette.secondaryText
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(hmText, anchorX, heroY + 22f * d, hmPaint)

        // Element 3: Sleek Progress Indicator spanning the left panel cleanly
        if (config.progressStyle != ProgressStyle.HIDDEN) {
            val barY = rect.height() - padV - 2f * d
            drawProgressBar(
                canvas = canvas,
                style = config.progressStyle,
                left = anchorX,
                right = panelRight - 8f * d,
                centerY = barY,
                progress = snapshot.progress,
                rtl = false,
                accent = accent,
                trackColor = palette.trackColor,
                tickCount = 16,
                d = d
            )
        }
    }

    /**
     * Slim 4×1 Gallery Split Countdown (zero squishing!):
     * Painting breathes on the Right; clean 2-line countdown on the Left.
     */
    private fun drawWideGallery4x1(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padLeft = 20f * d
        val panelW = rect.width() * 0.56f - padLeft

        val dStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val mainText = if (isArabic) "$dStr يوم · $hStr س $mStr د" else "${dStr}d · ${hStr}h ${mStr}m"

        val mainPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 20f * d
            color = palette.primaryText
            textAlign = Paint.Align.LEFT
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 11.5f * d
            color = palette.secondaryText
            textAlign = Paint.Align.LEFT
        }
        if (!config.minimalMode) {
            val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
            val title = TextUtils.ellipsize(
                CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle),
                titlePaint, panelW, TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(title, padLeft, rect.centerY() - 8f * d, titlePaint)
            canvas.drawText(mainText, padLeft, rect.centerY() + 14f * d, mainPaint)
        } else {
            val baseline = rect.centerY() - (mainPaint.fontMetrics.ascent + mainPaint.fontMetrics.descent) / 2f
            canvas.drawText(mainText, padLeft, baseline, mainPaint)
        }
    }

    private fun drawInlineTrio(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 22f * d
        val padTop = 16f * d
        val padBottom = 16f * d
        val heroTypeface = if (config.heroBold) cachedBold else cachedMedium

        var contentTop = padTop
        if (!config.minimalMode) {
            val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
            val titleText = CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 12.5f * d
                color = palette.secondaryText
                textAlign = Paint.Align.CENTER
            }
            val ellipsized = TextUtils.ellipsize(titleText, titlePaint, rect.width() - padH * 2f, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipsized, rect.centerX(), padTop + 11f * d, titlePaint)
            contentTop = padTop + 20f * d
        }

        val hasProgress = config.progressStyle != ProgressStyle.HIDDEN
        val bottomReserve = if (hasProgress) 24f * d else 6f * d
        val centerY = (contentTop + (rect.height() - padBottom - bottomReserve)) / 2f

        val entries = listOf(
            Triple(CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle), CountdownCalculator.dayUnitLabel(snapshot.days, isArabic), true),
            Triple(CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle), CountdownCalculator.hourUnitLabel(snapshot.hours, isArabic), false),
            Triple(CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle), CountdownCalculator.minuteUnitLabel(snapshot.minutes, isArabic), false)
        )

        val colW = (rect.width() - padH * 2f) / 3f
        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = heroTypeface
            textSize = 42f * d
            letterSpacing = -0.04f
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12f * d
            textAlign = Paint.Align.CENTER
        }

        entries.forEachIndexed { i, (num, unit, isPrimary) ->
            val colIdx = if (isArabic) (2 - i) else i
            val cx = padH + colW * colIdx + colW / 2f
            numPaint.color = if (isPrimary) accent else palette.primaryText
            labelPaint.color = palette.secondaryText
            val baseline = centerY - (numPaint.fontMetrics.ascent + numPaint.fontMetrics.descent) / 2f - 4f * d
            canvas.drawText(num, cx, baseline, numPaint)
            canvas.drawText(unit, cx, baseline + 17f * d, labelPaint)
        }

        if (hasProgress) {
            drawProgressBar(
                canvas, config.progressStyle, padH, rect.width() - padH,
                rect.height() - padBottom, snapshot.progress, isArabic, accent, palette.trackColor, 22, d
            )
        }
    }

    private fun drawDaysDotGrid(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 22f * d
        val padTop = 16f * d
        val padBottom = 16f * d

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 28f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12f * d
            color = palette.secondaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val topY = padTop + 21f * d
        canvas.drawText("$daysStr $dayUnit", if (isArabic) rect.width() - padH else padH, topY, heroPaint)

        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        canvas.drawText(
            if (isArabic) "$hStr س · $mStr د" else "${hStr}h · ${mStr}m",
            if (isArabic) padH else rect.width() - padH,
            topY - 4f * d,
            subPaint
        )

        val rawTotal = snapshot.totalDays.coerceAtLeast(1)
        val groupSize = if (rawTotal > 96) ceil(rawTotal / 84.0).toInt() else 1
        val dotCount = ceil(rawTotal.toDouble() / groupSize).toInt().coerceIn(7, 96)
        val doneDots = (snapshot.progress * dotCount).roundToInt().coerceIn(0, dotCount)
        val todayIndex = doneDots.coerceAtMost(dotCount - 1)

        val cols = when {
            dotCount <= 14 -> dotCount
            dotCount <= 28 -> 14
            dotCount <= 48 -> 12
            else -> 16
        }
        val rows = ceil(dotCount.toDouble() / cols).toInt().coerceAtLeast(1)
        val gridTop = topY + 14f * d
        val gridBottom = rect.height() - padBottom
        val gridW = rect.width() - padH * 2f
        val gridH = (gridBottom - gridTop).coerceAtLeast(24f * d)
        val cellW = gridW / cols
        val cellH = gridH / rows
        val radius = (min(cellW, cellH) * 0.27f).coerceIn(2.5f * d, 5.2f * d)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (idx in 0 until dotCount) {
            val r = idx / cols
            val cLogical = idx % cols
            val c = if (isArabic) (cols - 1 - cLogical) else cLogical
            val cx = padH + c * cellW + cellW / 2f
            val cy = gridTop + r * cellH + cellH / 2f

            when {
                idx < doneDots -> {
                    dotPaint.color = ThemeArtworkRenderer.withAlpha(accent, 235)
                    canvas.drawCircle(cx, cy, radius, dotPaint)
                }
                idx == todayIndex && !snapshot.isReached -> {
                    dotPaint.color = accent
                    canvas.drawCircle(cx, cy, radius * 1.18f, dotPaint)
                }
                else -> {
                    dotPaint.color = palette.trackColor
                    canvas.drawCircle(cx, cy, radius * 0.88f, dotPaint)
                }
            }
        }
    }

    private fun drawCompact2x2(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 18f * d
        val padV = 16f * d
        val align = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isArabic) rect.width() - padH else padH

        if (!config.minimalMode) {
            val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 11.5f * d
                color = palette.secondaryText
                textAlign = align
            }
            val ellipsized = TextUtils.ellipsize(
                CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle),
                titlePaint, rect.width() - padH * 2f, TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(ellipsized, anchorX, padV + 10f * d, titlePaint)
        }

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = (rect.height() * 0.36f).coerceIn(40f * d, 58f * d)
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = align
        }
        val heroY = rect.height() * 0.57f
        canvas.drawText(daysStr, anchorX, heroY, heroPaint)

        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val subText = if (isArabic) "$dayUnit · $hStr س $mStr د" else "$dayUnit · ${hStr}h ${mStr}m"
        canvas.drawText(
            subText,
            anchorX,
            heroY + 22f * d,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 12f * d
                color = accent
                textAlign = align
            }
        )

        if (config.progressStyle != ProgressStyle.HIDDEN) {
            drawProgressBar(
                canvas, config.progressStyle, padH, rect.width() - padH,
                rect.height() - padV - 2f * d, snapshot.progress, isArabic, accent, palette.trackColor, 14, d
            )
        }
    }

    private fun drawProgressBar(
        canvas: Canvas,
        style: ProgressStyle,
        left: Float,
        right: Float,
        centerY: Float,
        progress: Float,
        rtl: Boolean,
        accent: Int,
        trackColor: Int,
        tickCount: Int,
        d: Float
    ) {
        val totalW = (right - left).coerceAtLeast(24f)
        val clamped = progress.coerceIn(0f, 1f)
        when (style) {
            ProgressStyle.TICK_TIMELINE -> {
                val activeCount = (clamped * tickCount).roundToInt().coerceIn(if (clamped >= 0f) 1 else 0, tickCount)
                val step = if (tickCount > 1) totalW / (tickCount - 1) else totalW
                val tickW = (2.1f * d).coerceAtMost(step * 0.45f)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until tickCount) {
                    val logicalIdx = if (rtl) (tickCount - 1 - i) else i
                    val cx = left + i * step
                    val isActive = logicalIdx < activeCount
                    val isTip = logicalIdx == (activeCount - 1).coerceAtLeast(0)
                    val tickH = when {
                        isTip -> 9.5f * d
                        isActive -> 5.8f * d
                        else -> 4f * d
                    }
                    paint.color = when {
                        isTip -> accent
                        isActive -> ThemeArtworkRenderer.withAlpha(accent, 210)
                        else -> trackColor
                    }
                    val hw = if (isTip) tickW * 0.72f else tickW * 0.5f
                    canvas.drawRoundRect(
                        RectF(cx - hw, centerY - tickH / 2f, cx + hw, centerY + tickH / 2f),
                        hw, hw, paint
                    )
                }
            }
            ProgressStyle.SOLID_HAIRLINE -> {
                val barH = 3.2f * d
                canvas.drawRoundRect(
                    RectF(left, centerY - barH / 2f, right, centerY + barH / 2f),
                    barH / 2f, barH / 2f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
                )
                val fillW = (totalW * clamped.coerceAtLeast(0.04f)).coerceAtMost(totalW)
                val fillRect = if (rtl) {
                    RectF(right - fillW, centerY - barH / 2f, right, centerY + barH / 2f)
                } else {
                    RectF(left, centerY - barH / 2f, left + fillW, centerY + barH / 2f)
                }
                canvas.drawRoundRect(fillRect, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
            }
            ProgressStyle.HIDDEN -> Unit
        }
    }
}
