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
import app.miad.countdown.data.ThemeQuotes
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
                heightDp < 88 -> WIDE_4X1
                widthDp < 230 -> COMPACT_2X2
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
        val h = heightPx.coerceAtLeast(110)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val d = density.coerceIn(1.5f, 3.5f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val cornerRadius = (config.cornerRadiusDp * d).coerceAtMost(min(w, h) * 0.44f)
        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val alphaInt = (config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
        val phase = ThemeArtworkRenderer.currentDayPhase()

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Base sky/surface gradient tinted subtly for daylight/night
        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop,
            palette.isLight,
            config.daylightAdaptive,
            phase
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

        // Surface finish texture
        ThemeArtworkRenderer.drawSurfaceFinish(
            canvas, rect, config.surfaceFinish, palette, accent, d
        )

        // Living Nano Banana painting + smart auto-scrim + weather atmosphere
        ThemeArtworkRenderer.drawLivingMotif(
            context, canvas, rect, config, palette, accent, snapshot.progress, d,
            weather = weather
        )

        canvas.restore()

        // Crisp 1dp hairline border
        val strokeWidth = 1.05f * d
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
            WidgetSizeMode.MEDIUM_4X2 -> {
                when (config.layoutStyle) {
                    WidgetLayoutStyle.BALANCED_HERO -> drawBalancedHero(
                        canvas, rect, config, palette, accent, snapshot, weather, d
                    )
                    WidgetLayoutStyle.INLINE_TRIO -> drawInlineTrio(
                        canvas, rect, config, palette, accent, snapshot, weather, d
                    )
                    WidgetLayoutStyle.DAYS_DOT_GRID -> drawDaysDotGrid(
                        canvas, rect, config, palette, accent, snapshot, d
                    )
                }
            }
            WidgetSizeMode.COMPACT_2X2 -> drawCompactEditorial(
                canvas, rect, config, palette, accent, snapshot, weather, d
            )
            WidgetSizeMode.WIDE_4X1 -> drawWideEditorial(
                canvas, rect, config, palette, accent, snapshot, d
            )
        }

        return bitmap
    }

    /**
     * 4×2 Balanced Hero (DEFAULT):
     * Eliminates the empty black gap in the middle!
     * Left/Right sides expand generously with larger, effortlessly legible typography.
     */
    private fun drawBalancedHero(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: app.miad.countdown.data.ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        weather: WeatherSnapshot?,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 22f * d
        val padTop = 16f * d
        val padBottom = 16f * d
        val heroTypeface = if (config.heroBold) cachedBold else cachedMedium

        // 1. Optional Header (hidden in Minimal Mode)
        var contentTop = padTop
        if (!config.minimalMode) {
            val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
            val titleText = CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
            val rightMeta = if (config.showWeather && weather != null) {
                weather.compactBadge(config.tempUnit, config.numeralStyle)
            } else if (snapshot.isReached) {
                if (isArabic) "منذ الوصول" else "ELAPSED"
            } else {
                CountdownCalculator.formatDate(config.targetEpochMillis, config.language, config.numeralStyle)
            }

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedSemiBold
                textSize = 13.5f * d
                color = palette.primaryText
                textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedSemiBold
                textSize = 12.5f * d
                color = if (config.showWeather && weather != null) accent else ThemeArtworkRenderer.withAlpha(palette.secondaryText, 235)
                textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            val headerY = padTop + 13f * d
            val maxTitleW = (rect.width() - padH * 2f - datePaint.measureText(rightMeta) - 16f * d)
                .coerceAtLeast(80f * d)
            val ellipsized = TextUtils.ellipsize(titleText, titlePaint, maxTitleW, TextUtils.TruncateAt.END).toString()

            if (isArabic) {
                canvas.drawText(ellipsized, rect.width() - padH, headerY, titlePaint)
                canvas.drawText(rightMeta, padH, headerY, datePaint)
            } else {
                canvas.drawText(ellipsized, padH, headerY, titlePaint)
                canvas.drawText(rightMeta, rect.width() - padH, headerY, datePaint)
            }
            contentTop = headerY + 10f * d
        }

        // 2. Bottom reserve for progress bar + smart label (+ optional tiny quote)
        val hasProgress = config.progressStyle != ProgressStyle.HIDDEN
        val bottomReserve = when {
            hasProgress && config.showDailyQuote && !config.minimalMode -> 40f * d
            hasProgress -> 28f * d
            config.showDailyQuote && !config.minimalMode -> 24f * d
            else -> 6f * d
        }
        val contentBottom = rect.height() - padBottom - bottomReserve
        val centerY = (contentTop + contentBottom) / 2f

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val hUnit = CountdownCalculator.hourUnitLabel(snapshot.hours, isArabic)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val mUnit = CountdownCalculator.minuteUnitLabel(snapshot.minutes, isArabic)

        // Centered divider splits the card harmoniously into ~56% (Days) / 44% (Hours & Minutes)
        val dividerX = if (isArabic) rect.width() * 0.44f else rect.width() * 0.56f
        val dividerH = ((contentBottom - contentTop) * 0.68f).coerceIn(38f * d, 58f * d)
        canvas.drawLine(
            dividerX,
            centerY - dividerH / 2f,
            dividerX,
            centerY + dividerH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 72)
                strokeWidth = 1.1f * d
            }
        )

        // Hero Days centered inside its generous half
        val heroZoneCenterX = if (isArabic) (dividerX + rect.width() - padH) / 2f else (padH + dividerX) / 2f
        val heroSize = ((contentBottom - contentTop) * 0.92f).coerceIn(48f * d, 68f * d)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = heroTypeface
            textSize = heroSize
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = Paint.Align.CENTER
        }
        val heroUnitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSemiBold
            textSize = 15f * d
            color = accent
            textAlign = Paint.Align.LEFT
        }
        val heroBaseline = centerY - (heroPaint.fontMetrics.ascent + heroPaint.fontMetrics.descent) / 2f - 1f * d
        val heroW = heroPaint.measureText(daysStr)
        val unitW = heroUnitPaint.measureText(dayUnit)
        val groupGap = 9f * d
        val groupTotalW = heroW + groupGap + unitW

        if (isArabic) {
            val heroDrawCenter = heroZoneCenterX + (groupTotalW - heroW) / 2f
            canvas.drawText(daysStr, heroDrawCenter, heroBaseline, heroPaint)
            heroUnitPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(dayUnit, heroDrawCenter - heroW / 2f - groupGap, heroBaseline - 4f * d, heroUnitPaint)
        } else {
            val heroDrawCenter = heroZoneCenterX - (groupTotalW - heroW) / 2f
            canvas.drawText(daysStr, heroDrawCenter, heroBaseline, heroPaint)
            heroUnitPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(dayUnit, heroDrawCenter + heroW / 2f + groupGap, heroBaseline - 4f * d, heroUnitPaint)
        }

        // Secondary Hours & Minutes balanced cleanly inside the other half (MUCH larger!)
        val subZoneCenterX = if (isArabic) (padH + dividerX) / 2f else (dividerX + rect.width() - padH) / 2f
        val subNumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 24f * d
            color = palette.primaryText
            letterSpacing = -0.02f
        }
        val subUnitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 13f * d
            color = palette.secondaryText
        }
        drawPairedStatRow(canvas, hStr, hUnit, subZoneCenterX, centerY - 12f * d, isArabic, subNumPaint, subUnitPaint, d)
        drawPairedStatRow(canvas, mStr, mUnit, subZoneCenterX, centerY + 17f * d, isArabic, subNumPaint, subUnitPaint, d)

        // 3. Optional daily quote + smart progress bar
        drawFooterArea(canvas, rect, config, palette, accent, snapshot, padH, padBottom, d)
    }

    /**
     * 4×2 Inline Trio: Oversized balanced 36 · 01 · 01 across full width.
     */
    private fun drawInlineTrio(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: app.miad.countdown.data.ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        weather: WeatherSnapshot?,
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
            val weatherBadge = if (config.showWeather && weather != null) {
                "  ·  ${weather.compactBadge(config.tempUnit, config.numeralStyle)}"
            } else ""
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedSemiBold
                textSize = 13f * d
                color = palette.secondaryText
                textAlign = Paint.Align.CENTER
            }
            val ellipsized = TextUtils.ellipsize("$titleText$weatherBadge", titlePaint, rect.width() - padH * 2f, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipsized, rect.centerX(), padTop + 12f * d, titlePaint)
            contentTop = padTop + 22f * d
        }

        val hasProgress = config.progressStyle != ProgressStyle.HIDDEN
        val bottomReserve = if (hasProgress) 34f * d else 8f * d
        val centerY = (contentTop + (rect.height() - padBottom - bottomReserve)) / 2f

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val hoursStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val minsStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)

        val entries = listOf(
            Triple(daysStr, CountdownCalculator.dayUnitLabel(snapshot.days, isArabic), true),
            Triple(hoursStr, CountdownCalculator.hourUnitLabel(snapshot.hours, isArabic), false),
            Triple(minsStr, CountdownCalculator.minuteUnitLabel(snapshot.minutes, isArabic), false)
        )
        val ordered = if (isArabic) entries else entries

        val colW = (rect.width() - padH * 2f) / 3f
        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = heroTypeface
            textSize = 44f * d
            letterSpacing = -0.04f
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12.5f * d
            textAlign = Paint.Align.CENTER
        }

        ordered.forEachIndexed { i, (num, unit, isPrimary) ->
            val colIdx = if (isArabic) (2 - i) else i
            val cx = padH + colW * colIdx + colW / 2f
            numPaint.color = if (isPrimary) accent else palette.primaryText
            labelPaint.color = palette.secondaryText
            val baseline = centerY - (numPaint.fontMetrics.ascent + numPaint.fontMetrics.descent) / 2f - 4f * d
            canvas.drawText(num, cx, baseline, numPaint)
            canvas.drawText(unit, cx, baseline + 18f * d, labelPaint)

            if (colIdx < 2) {
                val sepX = padH + colW * (colIdx + 1)
                canvas.drawLine(
                    sepX, centerY - 18f * d, sepX, centerY + 14f * d,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 48)
                        strokeWidth = 1f * d
                    }
                )
            }
        }

        drawFooterArea(canvas, rect, config, palette, accent, snapshot, padH, padBottom, d)
    }

    /**
     * 4×2 Days Dot-Grid: Creative visual matrix where 1 dot = 1 day of the journey.
     * Filled = elapsed, bright accent = today, faint = remaining.
     * Auto-groups cleanly if totalDays > 100.
     */
    private fun drawDaysDotGrid(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: app.miad.countdown.data.ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 22f * d
        val padTop = 16f * d
        val padBottom = 16f * d

        // Left/Right top: Days remaining + Title
        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 30f * d
            color = palette.primaryText
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12.5f * d
            color = palette.secondaryText
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val topY = padTop + 22f * d
        val topRight = if (isArabic) rect.width() - padH else padH
        val topLeft = if (isArabic) padH else rect.width() - padH
        val heroText = "$daysStr $dayUnit"
        canvas.drawText(heroText, topRight, topY, heroPaint)

        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val hmCompact = if (isArabic) "$hStr س · $mStr د" else "${hStr}h · ${mStr}m"
        canvas.drawText(hmCompact, topLeft, topY - 4f * d, subPaint)

        // Dot Matrix
        val rawTotal = snapshot.totalDays.coerceAtLeast(1)
        val groupSize = if (rawTotal > 96) ceil(rawTotal / 84.0).toInt() else 1
        val dotCount = ceil(rawTotal.toDouble() / groupSize).toInt().coerceIn(7, 96)
        val doneDots = (snapshot.progress * dotCount).roundToInt().coerceIn(0, dotCount)
        val todayIndex = (doneDots).coerceAtMost(dotCount - 1)

        val cols = when {
            dotCount <= 14 -> dotCount
            dotCount <= 28 -> 14
            dotCount <= 48 -> 12
            else -> 16
        }
        val rows = ceil(dotCount.toDouble() / cols).toInt().coerceAtLeast(1)

        val gridTop = topY + 14f * d
        val gridBottom = rect.height() - padBottom - (if (config.showDailyQuote && !config.minimalMode) 22f * d else 6f * d)
        val gridW = rect.width() - padH * 2f
        val gridH = (gridBottom - gridTop).coerceAtLeast(24f * d)
        val cellW = gridW / cols
        val cellH = gridH / rows
        val radius = (min(cellW, cellH) * 0.28f).coerceIn(2.6f * d, 5.5f * d)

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
                    dotPaint.style = Paint.Style.STROKE
                    dotPaint.strokeWidth = 1.1f * d
                    dotPaint.color = ThemeArtworkRenderer.withAlpha(accent, 110)
                    canvas.drawCircle(cx, cy, radius * 1.65f, dotPaint)
                    dotPaint.style = Paint.Style.FILL
                }
                else -> {
                    dotPaint.color = palette.trackColor
                    canvas.drawCircle(cx, cy, radius * 0.9f, dotPaint)
                }
            }
        }

        // Bottom smart caption or daily quote
        if (config.showDailyQuote && !config.minimalMode) {
            val line = CountdownCalculator.applyNumeralStyle(
                ThemeQuotes.getDailyLine(config, snapshot),
                config.numeralStyle
            )
            val qPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 11f * d
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 220)
                textAlign = Paint.Align.CENTER
            }
            val ellipsized = TextUtils.ellipsize(line, qPaint, gridW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipsized, rect.centerX(), rect.height() - padBottom, qPaint)
        }
    }

    private fun drawCompactEditorial(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: app.miad.countdown.data.ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        weather: WeatherSnapshot?,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 18f * d
        val padV = 16f * d
        val align = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        val anchorX = if (isArabic) rect.width() - padH else padH

        if (!config.minimalMode) {
            val badgeText = if (config.showWeather && weather != null) {
                weather.compactBadge(config.tempUnit, config.numeralStyle)
            } else {
                val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
                CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedSemiBold
                textSize = 12.5f * d
                color = if (config.showWeather && weather != null) accent else palette.secondaryText
                textAlign = align
            }
            val ellipsized = TextUtils.ellipsize(badgeText, titlePaint, rect.width() - padH * 2f, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipsized, anchorX, padV + 11f * d, titlePaint)
        }

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedMedium
            textSize = (rect.height() * 0.36f).coerceIn(42f * d, 60f * d)
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = align
        }
        val heroY = rect.height() * 0.56f
        canvas.drawText(daysStr, anchorX, heroY, heroPaint)

        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val subText = if (isArabic) "$dayUnit · $hStr س $mStr د" else "$dayUnit · ${hStr}h ${mStr}m"
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedMedium
            textSize = 12.5f * d
            color = accent
            textAlign = align
        }
        canvas.drawText(subText, anchorX, heroY + 23f * d, subPaint)

        if (config.progressStyle != ProgressStyle.HIDDEN) {
            drawProgressBar(
                canvas, config.progressStyle, padH, rect.width() - padH,
                rect.height() - padV - 2f * d, snapshot.progress, isArabic, accent, palette.trackColor, 16, d
            )
        }
    }

    private fun drawWideEditorial(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: app.miad.countdown.data.ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        d: Float
    ) {
        val isArabic = config.isArabic
        val padH = 20f * d
        val rowY = rect.centerY() + (if (config.progressStyle != ProgressStyle.HIDDEN) -3f * d else 1f * d)

        val dStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)
        val unitText = if (isArabic) "$dStr ي  ·  $hStr س  ·  $mStr د" else "${dStr}d  ·  ${hStr}h  ·  ${mStr}m"

        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (config.heroBold) cachedBold else cachedSemiBold
            textSize = 19.5f * d
            color = palette.primaryText
            textAlign = if (config.minimalMode) Paint.Align.CENTER else if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val textBaseline = rowY - (numPaint.fontMetrics.ascent + numPaint.fontMetrics.descent) / 2f

        if (config.minimalMode) {
            canvas.drawText(unitText, rect.centerX(), textBaseline, numPaint)
        } else {
            val rawTitle = if (snapshot.isCelebrationActive) config.celebrationMessage else config.title
            val titleText = CountdownCalculator.applyNumeralStyle(rawTitle, config.numeralStyle)
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 13f * d
                color = palette.secondaryText
                textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val maxTitleW = (rect.width() - padH * 2f - numPaint.measureText(unitText) - 18f * d).coerceAtLeast(60f * d)
            val title = TextUtils.ellipsize(titleText, titlePaint, maxTitleW, TextUtils.TruncateAt.END).toString()

            if (isArabic) {
                canvas.drawText(title, rect.width() - padH, textBaseline, titlePaint)
                canvas.drawText(unitText, padH, textBaseline, numPaint)
            } else {
                canvas.drawText(title, padH, textBaseline, titlePaint)
                canvas.drawText(unitText, rect.width() - padH, textBaseline, numPaint)
            }
        }

        if (config.progressStyle != ProgressStyle.HIDDEN) {
            drawProgressBar(
                canvas, config.progressStyle, padH, rect.width() - padH,
                rect.height() - 10f * d, snapshot.progress, isArabic, accent, palette.trackColor, 28, d
            )
        }
    }

    private fun drawFooterArea(
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: app.miad.countdown.data.ResolvedThemePalette,
        accent: Int,
        snapshot: CountdownSnapshot,
        padH: Float,
        padBottom: Float,
        d: Float
    ) {
        val isArabic = config.isArabic
        val hasProgress = config.progressStyle != ProgressStyle.HIDDEN
        val hasQuote = config.showDailyQuote && !config.minimalMode

        if (hasProgress) {
            val barY = rect.height() - padBottom - (if (hasQuote) 18f * d else 4f * d)
            val smartLabel = CountdownCalculator.smartProgressLabel(config, snapshot)
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedMedium
                textSize = 11f * d
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 235)
                textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            val labelW = labelPaint.measureText(smartLabel) + 14f * d
            if (isArabic) {
                canvas.drawText(smartLabel, padH, barY + 4f * d, labelPaint)
                drawProgressBar(
                    canvas, config.progressStyle, padH + labelW, rect.width() - padH,
                    barY, snapshot.progress, true, accent, palette.trackColor, 20, d
                )
            } else {
                canvas.drawText(smartLabel, rect.width() - padH, barY + 4f * d, labelPaint)
                drawProgressBar(
                    canvas, config.progressStyle, padH, rect.width() - padH - labelW,
                    barY, snapshot.progress, false, accent, palette.trackColor, 20, d
                )
            }
        }

        if (hasQuote) {
            val quote = CountdownCalculator.applyNumeralStyle(
                ThemeQuotes.getDailyLine(config, snapshot),
                config.numeralStyle
            )
            val qPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = cachedRegular
                textSize = 10.5f * d
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 210)
                textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val ellipsized = TextUtils.ellipsize(quote, qPaint, rect.width() - padH * 2f, TextUtils.TruncateAt.END).toString()
            val qX = if (isArabic) rect.width() - padH else padH
            canvas.drawText(ellipsized, qX, rect.height() - padBottom + 1f * d, qPaint)
        }
    }

    private fun drawPairedStatRow(
        canvas: Canvas,
        num: String,
        unit: String,
        centerX: Float,
        baselineY: Float,
        isArabic: Boolean,
        numPaint: Paint,
        unitPaint: Paint,
        d: Float
    ) {
        val gap = 7f * d
        val numW = numPaint.measureText(num)
        val unitW = unitPaint.measureText(unit)
        val totalW = numW + gap + unitW
        if (isArabic) {
            val startRight = centerX + totalW / 2f
            numPaint.textAlign = Paint.Align.RIGHT
            unitPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(num, startRight, baselineY, numPaint)
            canvas.drawText(unit, startRight - numW - gap, baselineY - 2f * d, unitPaint)
        } else {
            val startLeft = centerX - totalW / 2f
            numPaint.textAlign = Paint.Align.LEFT
            unitPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(num, startLeft, baselineY, numPaint)
            canvas.drawText(unit, startLeft + numW + gap, baselineY - 2f * d, unitPaint)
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
                val tickW = (2.3f * d).coerceAtMost(step * 0.48f)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until tickCount) {
                    val logicalIdx = if (rtl) (tickCount - 1 - i) else i
                    val cx = left + i * step
                    val isActive = logicalIdx < activeCount
                    val isTip = logicalIdx == (activeCount - 1).coerceAtLeast(0)
                    val tickH = when {
                        isTip -> 10.5f * d
                        isActive -> 6.5f * d
                        else -> 4.4f * d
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
                val barH = 3.5f * d
                val trackRect = RectF(left, centerY - barH / 2f, right, centerY + barH / 2f)
                canvas.drawRoundRect(trackRect, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = trackColor
                })
                val fillW = (totalW * clamped.coerceAtLeast(0.03f)).coerceAtMost(totalW)
                val fillRect = if (rtl) {
                    RectF(right - fillW, centerY - barH / 2f, right, centerY + barH / 2f)
                } else {
                    RectF(left, centerY - barH / 2f, left + fillW, centerY + barH / 2f)
                }
                canvas.drawRoundRect(fillRect, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accent
                })
            }
            ProgressStyle.HIDDEN -> Unit
        }
    }
}
