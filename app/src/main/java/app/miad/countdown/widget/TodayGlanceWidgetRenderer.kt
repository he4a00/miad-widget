package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.CountdownEventsRepository
import app.miad.countdown.data.FullWeatherReport
import app.miad.countdown.data.HabitTrack
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerConfig
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.PrayerSchedule
import app.miad.countdown.data.RamadanRepository
import app.miad.countdown.data.StreakStatsRepository
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.formatTempValue
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor

object TodayGlanceWidgetRenderer {

    private val OBLIGATORY_ORDER = listOf(
        PrayerName.FAJR,
        PrayerName.DHUHR,
        PrayerName.ASR,
        PrayerName.MAGHRIB,
        PrayerName.ISHA
    )

    fun render(
        context: Context,
        config: MiadConfig,
        report: FullWeatherReport?,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        prayerConfigOverride: PrayerConfig? = null,
        formFactor: WidgetFormFactor = WidgetEditorialCanvas.inferFormFactorFromPx(widthPx, heightPx, density)
    ): Bitmap {
        val safeW = widthPx.coerceAtLeast(220)
        val safeH = heightPx.coerceAtLeast(112)
        val d = density.coerceIn(1.4f, 3.2f)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val nowMillis = System.currentTimeMillis()
        val isArabic = config.isArabic

        val accent = config.customAccentArgb ?: WidgetEditorialCanvas.ACCENT_GLANCE_GOLD
        val cornerRadius = WidgetEditorialCanvas.resolveCornerRadius(config.cornerRadiusDp, safeW, safeH, d)
        val useArt = WidgetEditorialCanvas.isArtBackdropEnabled(context)
        val phase = ThemeArtworkRenderer.currentDayPhase(nowMillis, context)
        val isDay = report?.isDay ?: ThemeArtworkRenderer.isCurrentlyDay(nowMillis, report?.toSnapshot(), context)
        val artRes = if (useArt) {
            ThemeArtworkRenderer.categoryPaintingResFor(
                context = context,
                world = ThemeArtworkRenderer.CategoryWorld.PRAYER,
                condition = report?.condition,
                phase = phase,
                isDay = isDay,
                nowMillis = nowMillis
            )
        } else null

        WidgetEditorialCanvas.drawEditorialGlassSurface(
            canvas = canvas,
            width = safeW,
            height = safeH,
            cornerRadius = cornerRadius,
            accentColor = accent,
            opacityFraction = config.glassOpacity,
            artDrawableRes = artRes,
            useArtBackdrop = useArt,
            context = context,
            density = d
        )

        val prayerConfig = prayerConfigOverride ?: PrayerRepository.getInstance(context).readConfig()
        val schedule = PrayerEngine.computeForContext(context, nowMillis, prayerConfig)
        val checkedToday = PrayerRepository.getInstance(context).readCheckedPrayersToday()
        val completedMask = OBLIGATORY_ORDER.map { checkedToday.contains(it) }
        val checkedCount = completedMask.count { it }
        val allPrayed = checkedCount >= 5

        val activeIqama = PrayerEngine.resolveActiveIqama(context, schedule, nowMillis)
        val isIqamaActive = activeIqama != null
        val heroAccent = if (isIqamaActive) WidgetEditorialCanvas.EMERALD_DONE_TEXT else accent
        val nextName = if (activeIqama != null) {
            if (isArabic) "إقامة ${activeIqama.prayerNameAr}" else "Iqama ${activeIqama.prayerNameEn}"
        } else {
            if (isArabic) schedule.nextPrayer.name.labelAr else schedule.nextPrayer.name.labelEn
        }
        val remStr = if (activeIqama != null) {
            PrayerEngine.formatIqamaCountdown(activeIqama.remainingMillis, config.numeralStyle)
        } else {
            PrayerEngine.formatRemainingCompact(schedule.remainingMillis(nowMillis), isArabic, config.numeralStyle)
        }
        val nextTime = if (activeIqama != null) {
            PrayerEngine.formatTime12h(
                activeIqama.iqamaTimeMillis, isArabic, config.numeralStyle, schedule.utcOffsetSeconds
            )
        } else {
            PrayerEngine.formatTime12h(
                schedule.nextPrayer.epochMillis, isArabic, config.numeralStyle, schedule.utcOffsetSeconds
            )
        }
        val tempText = if (report != null) {
            formatTempValue(report.temperatureC, config.tempUnit, config.numeralStyle)
        } else "--°"
        val cond = report?.condition ?: WeatherCondition.PARTLY_CLOUDY
        val cityName = report?.cityName ?: schedule.cityName

        when (formFactor) {
            WidgetFormFactor.COMPACT_4X1 -> drawCompact4x1(
                context = context,
                canvas = canvas,
                w = safeW.toFloat(),
                h = safeH.toFloat(),
                d = d,
                config = config,
                accent = heroAccent,
                isIqamaActive = isIqamaActive,
                nextName = nextName,
                remStr = remStr,
                nextTime = nextTime,
                completedMask = completedMask,
                checkedCount = checkedCount,
                allPrayed = allPrayed,
                cond = cond,
                isDay = isDay,
                tempText = tempText
            )
            WidgetFormFactor.SQUARE_2X2 -> drawSquare2x2(
                context = context,
                canvas = canvas,
                w = safeW.toFloat(),
                h = safeH.toFloat(),
                d = d,
                config = config,
                accent = heroAccent,
                isIqamaActive = isIqamaActive,
                nextName = nextName,
                remStr = remStr,
                nextTime = nextTime,
                completedMask = completedMask,
                allPrayed = allPrayed,
                cond = cond,
                isDay = isDay,
                tempText = tempText,
                cityName = cityName
            )
            WidgetFormFactor.EXPANDED_4X2 -> drawExpanded4x2(
                context = context,
                canvas = canvas,
                w = safeW.toFloat(),
                h = safeH.toFloat(),
                d = d,
                config = config,
                prayerConfig = prayerConfig,
                schedule = schedule,
                accent = heroAccent,
                isIqamaActive = isIqamaActive,
                nextName = nextName,
                remStr = remStr,
                nextTime = nextTime,
                completedMask = completedMask,
                checkedCount = checkedCount,
                allPrayed = allPrayed,
                cond = cond,
                isDay = isDay,
                tempText = tempText,
                cityName = cityName,
                nowMillis = nowMillis
            )
        }

        return bmp
    }

    /**
     * COMPACT 4×1 Flagship Ribbon:
     * - Physical Right (64%): Bold hero Next Prayer + countdown ("الفجر · ٢ س ٥ د") + 5-dot prayer strip.
     * - Physical Left (36%): Bespoke weather icon + temp on top; sleek "✓ صليت" frosted pill on bottom.
     */
    private fun drawCompact4x1(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        isIqamaActive: Boolean,
        nextName: String,
        remStr: String,
        nextTime: String,
        completedMask: List<Boolean>,
        checkedCount: Int,
        allPrayed: Boolean,
        cond: WeatherCondition,
        isDay: Boolean,
        tempText: String
    ) {
        val isArabic = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val padH = 14f * d
        val splitX = w * 0.36f
        val leftZoneW = (splitX - padH - 6f * d).coerceAtLeast(62f * d)

        // ── LEFT ZONE (0..36%): Top weather chip + Bottom frosted "✓ صليت" pill ──
        val iconSize = (h * 0.30f).coerceIn(16f * d, 21f * d)
        val topRowCy = h * 0.27f
        val iconRect = RectF(padH, topRowCy - iconSize * 0.5f, padH + iconSize, topRowCy + iconSize * 0.5f)
        WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, cond, isDay, iconRect)

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (h * 0.25f).coerceIn(13f * d, 16.5f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.LEFT
        }
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = tempText,
            x = iconRect.right + 5f * d,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topRowCy, tempPaint),
            maxWidthPx = (splitX - iconRect.right - 9f * d).coerceAtLeast(24f * d),
            paint = tempPaint,
            minTextSizePx = 10.5f * d
        )

        val pillH = (h * 0.36f).coerceIn(21f * d, 27f * d)
        val pillTop = (h * 0.53f).coerceAtMost(h - 8f * d - pillH)
        val pillRect = RectF(padH, pillTop, (padH + leftZoneW).coerceAtMost(splitX - 4f * d), pillTop + pillH)
        val pillLabel = if (allPrayed) {
            val doneStr = CountdownCalculator.applyNumeralStyle("5/5", config.numeralStyle)
            if (isArabic) "✓ $doneStr" else "✓ $doneStr"
        } else {
            if (isArabic) "✓ صليت" else "✓ Prayed"
        }
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (pillH * 0.44f).coerceIn(9.5f * d, 11.5f * d)
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = pillRect,
            label = pillLabel,
            textPaint = pillPaint,
            accentColor = accent,
            isCompleted = allPrayed,
            isHighlighted = !allPrayed,
            density = d
        )

        // Subtle vertical divider separating left action column from right prayer hero
        canvas.drawLine(
            splitX + 2f * d, h * 0.18f,
            splitX + 2f * d, h * 0.82f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(26, 255, 255, 255)
                strokeWidth = 0.85f * d
            }
        )

        // ── RIGHT ZONE (36%..100%): Hero Next Prayer + Countdown + 5-dot prayer strip ──
        val rightEdge = w - padH
        val rightAvailW = (rightEdge - (splitX + 10f * d)).coerceAtLeast(80f * d)
        val heroLine = "$nextName · $remStr"
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (h * 0.29f).coerceIn(14.5f * d, 18.5f * d)
            color = if (isIqamaActive) WidgetEditorialCanvas.EMERALD_DONE_TEXT else WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val heroX = if (isArabic) rightEdge else splitX + 10f * d
        val heroCy = h * 0.36f
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = heroLine,
            x = heroX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(heroCy, heroPaint),
            maxWidthPx = rightAvailW,
            paint = heroPaint,
            minTextSizePx = 11.5f * d
        )

        // Bottom strip inside right zone: 5-prayer dots + next adhan time
        val subCy = h * 0.72f
        val dotR = (h * 0.056f).coerceIn(2.8f * d, 3.8f * d)
        val dotGap = 5.5f * d
        val dotsW = WidgetEditorialCanvas.drawPrayerDotsStrip(
            canvas = canvas,
            anchorX = heroX,
            centerY = subCy,
            completedMask = completedMask,
            isRtl = isArabic,
            dotRadius = dotR,
            spacing = dotGap,
            activeColor = if (allPrayed) WidgetEditorialCanvas.EMERALD_DONE_TEXT else accent,
            density = d
        )

        val tallyAndTime = CountdownCalculator.applyNumeralStyle("$checkedCount/5 · $nextTime", config.numeralStyle)
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = (h * 0.17f).coerceIn(9.2f * d, 11f * d)
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val subTextX = if (isArabic) heroX - dotsW - 8f * d else heroX + dotsW + 8f * d
        val subMaxW = (rightAvailW - dotsW - 10f * d).coerceAtLeast(36f * d)
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = tallyAndTime,
            x = subTextX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(subCy, subPaint),
            maxWidthPx = subMaxW,
            paint = subPaint,
            minTextSizePx = 8f * d
        )
    }

    /**
     * SQUARE 2×2 Editorial Card:
     * - Top: Weather chip (bespoke icon + temp + city).
     * - Center: Bold Next Prayer name + gold countdown + adhan time.
     * - Bottom: 5-dot prayer strip + sleek full-width "✓ صليت" pill.
     */
    private fun drawSquare2x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        accent: Int,
        isIqamaActive: Boolean,
        nextName: String,
        remStr: String,
        nextTime: String,
        completedMask: List<Boolean>,
        allPrayed: Boolean,
        cond: WeatherCondition,
        isDay: Boolean,
        tempText: String,
        cityName: String
    ) {
        val isArabic = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)

        val pad = 12f * d
        val availW = (w - pad * 2f).coerceAtLeast(60f * d)

        // Top Row: Weather icon + Temp + City
        val topCy = pad + 11f * d
        val iconSize = 18f * d
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = 13f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.LEFT
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.RIGHT
        }
        val iconRect = RectF(pad, topCy - iconSize * 0.5f, pad + iconSize, topCy + iconSize * 0.5f)
        WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, cond, isDay, iconRect)
        val drawnTempW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = tempText,
            x = iconRect.right + 4f * d,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, tempPaint),
            maxWidthPx = 42f * d,
            paint = tempPaint,
            minTextSizePx = 10f * d
        )
        val cityMaxW = (w - pad - (iconRect.right + 4f * d + drawnTempW + 6f * d)).coerceAtLeast(24f * d)
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = cityName,
            x = w - pad,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, cityPaint),
            maxWidthPx = cityMaxW,
            paint = cityPaint,
            minTextSizePx = 8.5f * d
        )

        // Center Hero: Next Prayer Name + Gold/Emerald Countdown
        val heroNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (h * 0.165f).coerceIn(17f * d, 23f * d)
            color = if (isIqamaActive) WidgetEditorialCanvas.EMERALD_DONE_TEXT else WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.CENTER
        }
        val heroCy = h * 0.40f
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = nextName,
            x = w * 0.5f,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(heroCy, heroNamePaint),
            maxWidthPx = availW,
            paint = heroNamePaint,
            minTextSizePx = 13f * d
        )

        val countdownPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = (h * 0.095f).coerceIn(10.5f * d, 13f * d)
            color = accent
            textAlign = Paint.Align.CENTER
        }
        val subLine = "$remStr · $nextTime"
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = subLine,
            x = w * 0.5f,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(h * 0.55f, countdownPaint),
            maxWidthPx = availW,
            paint = countdownPaint,
            minTextSizePx = 9f * d
        )

        // 5-dot strip centered above pill
        val dotR = 3.1f * d
        val dotGap = 6.5f * d
        val stripW = 5 * (dotR * 2f) + 4 * dotGap
        val dotsAnchorX = if (isArabic) (w + stripW) * 0.5f else (w - stripW) * 0.5f
        WidgetEditorialCanvas.drawPrayerDotsStrip(
            canvas = canvas,
            anchorX = dotsAnchorX,
            centerY = h * 0.67f,
            completedMask = completedMask,
            isRtl = isArabic,
            dotRadius = dotR,
            spacing = dotGap,
            activeColor = if (allPrayed) WidgetEditorialCanvas.EMERALD_DONE_TEXT else accent,
            density = d
        )

        // Bottom frosted "✓ صليت" pill (aligns with glance_checkin_2x2)
        val pillH = (h * 0.20f).coerceIn(22f * d, 28f * d)
        val pillRect = RectF(pad, h - pad - pillH, w - pad, h - pad)
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        val pillLabel = if (allPrayed) {
            if (isArabic) "✓ تمت الصلوات" else "✓ All Prayed"
        } else {
            if (isArabic) "✓ صليت" else "✓ Prayed"
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = pillRect,
            label = pillLabel,
            textPaint = pillPaint,
            accentColor = accent,
            isCompleted = allPrayed,
            isHighlighted = !allPrayed,
            density = d
        )
    }

    /**
     * EXPANDED 4×2 Editorial Dashboard:
     * - Top: Hijri Date (right) + Bespoke weather icon & temp & city (left).
     * - Middle: Large Hero Prayer + countdown + 5-dot strip (right 66%) + frosted "✓ صليت" pill (left 34%).
     * - Bottom calm secondary strip: Active Countdown OR Ramadan countdown + vector streak mark (NO emoji!).
     */
    private fun drawExpanded4x2(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        d: Float,
        config: MiadConfig,
        prayerConfig: PrayerConfig,
        schedule: PrayerSchedule,
        accent: Int,
        isIqamaActive: Boolean,
        nextName: String,
        remStr: String,
        nextTime: String,
        completedMask: List<Boolean>,
        checkedCount: Int,
        allPrayed: Boolean,
        cond: WeatherCondition,
        isDay: Boolean,
        tempText: String,
        cityName: String,
        nowMillis: Long
    ) {
        val isArabic = config.isArabic
        val tfBold = WidgetEditorialCanvas.plexBold(context)
        val tfSemiBold = WidgetEditorialCanvas.plexSemiBold(context)
        val tfMedium = WidgetEditorialCanvas.plexMedium(context)
        val tfRegular = WidgetEditorialCanvas.plexRegular(context)

        val padH = 16f * d
        val padV = 11f * d

        // ── TOP BAND (0..28%): Left weather chip + Right Hijri date ──
        val topCy = padV + 11f * d
        val iconSize = 21f * d
        val iconRect = RectF(padH, topCy - iconSize * 0.5f, padH + iconSize, topCy + iconSize * 0.5f)
        WidgetEditorialCanvas.drawWeatherIconBitmap(context, canvas, cond, isDay, iconRect)

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = 15.5f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
            textAlign = Paint.Align.LEFT
        }
        val drawnTempW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = tempText,
            x = iconRect.right + 5f * d,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, tempPaint),
            maxWidthPx = 46f * d,
            paint = tempPaint,
            minTextSizePx = 12f * d
        )
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.LEFT
        }
        val cityX = iconRect.right + 5f * d + drawnTempW + 6f * d
        val hijriStr = CountdownCalculator.applyNumeralStyle(
            if (isArabic) schedule.hijriDateAr else schedule.hijriDateEn,
            config.numeralStyle
        )
        val hijriPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11f * d
            color = accent
            textAlign = Paint.Align.RIGHT
        }
        val maxHijriW = (w * 0.46f).coerceAtLeast(80f * d)
        val drawnHijriW = WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = hijriStr,
            x = w - padH,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, hijriPaint),
            maxWidthPx = maxHijriW,
            paint = hijriPaint,
            minTextSizePx = 9f * d
        )
        val cityMaxW = (w - padH - drawnHijriW - 10f * d - cityX).coerceAtLeast(0f)
        if (cityMaxW >= 26f * d) {
            WidgetEditorialCanvas.drawFittedSingleLine(
                canvas = canvas,
                text = cityName,
                x = cityX,
                baselineY = WidgetEditorialCanvas.verticalCenterBaseline(topCy, cityPaint),
                maxWidthPx = cityMaxW,
                paint = cityPaint,
                minTextSizePx = 8.5f * d
            )
        }

        // ── MIDDLE BAND (28%..76%): Left 34% Check-In Pill + Right 66% Hero Prayer & 5-Dot Strip ──
        val divY = h * 0.76f
        val midTop = h * 0.28f
        val midCy = (midTop + divY) * 0.5f
        val splitX = w * 0.34f

        val pillH = 26f * d
        val pillW = (splitX - padH - 6f * d).coerceAtLeast(62f * d)
        val pillTop = midCy - pillH * 0.5f - 6f * d
        val pillRect = RectF(padH, pillTop, padH + pillW, pillTop + pillH)
        val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 11f * d
            color = WidgetEditorialCanvas.INK_PRIMARY
        }
        WidgetEditorialCanvas.drawFrostedPill(
            canvas = canvas,
            rect = pillRect,
            label = if (isArabic) "✓ صليت" else "✓ Prayed",
            textPaint = pillPaint,
            accentColor = accent,
            isCompleted = allPrayed,
            isHighlighted = !allPrayed,
            density = d
        )

        val tallyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.5f * d
            color = if (allPrayed) WidgetEditorialCanvas.EMERALD_DONE_TEXT else WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.CENTER
        }
        val tallyLabel = CountdownCalculator.applyNumeralStyle("$checkedCount / 5", config.numeralStyle)
        canvas.drawText(tallyLabel, pillRect.centerX(), pillRect.bottom + 12f * d, tallyPaint)

        // Right 66% Hero Prayer + Countdown + Time + 5-dot strip
        val rightEdge = w - padH
        val rightAvailW = (rightEdge - (splitX + 8f * d)).coerceAtLeast(100f * d)
        val heroX = if (isArabic) rightEdge else splitX + 8f * d

        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            textSize = (h * 0.145f).coerceIn(17f * d, 21f * d)
            color = if (isIqamaActive) WidgetEditorialCanvas.EMERALD_DONE_TEXT else WidgetEditorialCanvas.INK_PRIMARY
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val heroHeadline = "$nextName · $remStr"
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = heroHeadline,
            x = heroX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(midCy - 10f * d, heroPaint),
            maxWidthPx = rightAvailW,
            paint = heroPaint,
            minTextSizePx = 13f * d
        )

        val dotRowCy = midCy + 13f * d
        val dotR = 3.5f * d
        val dotGap = 6.5f * d
        val dotsW = WidgetEditorialCanvas.drawPrayerDotsStrip(
            canvas = canvas,
            anchorX = heroX,
            centerY = dotRowCy,
            completedMask = completedMask,
            isRtl = isArabic,
            dotRadius = dotR,
            spacing = dotGap,
            activeColor = if (allPrayed) WidgetEditorialCanvas.EMERALD_DONE_TEXT else accent,
            density = d
        )
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular
            textSize = 10.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val timeX = if (isArabic) heroX - dotsW - 10f * d else heroX + dotsW + 10f * d
        val timeMaxW = (rightAvailW - dotsW - 12f * d).coerceAtLeast(36f * d)
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = nextTime,
            x = timeX,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(dotRowCy, timePaint),
            maxWidthPx = timeMaxW,
            paint = timePaint,
            minTextSizePx = 8.5f * d
        )

        // ── BOTTOM BAND (76%..100%): Calm Secondary Line (Event or Ramadan + Vector Streak Mark) ──
        WidgetEditorialCanvas.drawHairlineDivider(canvas, padH, w - padH, divY, d)
        val botCy = (divY + h - 4f * d) * 0.5f

        val isRamadan = RamadanRepository.getInstance(context).isRamadanModeActive(prayerConfig.hijriOffsetDays, nowMillis)
        val overallStreak = StreakStatsRepository.getInstance(context).computeSnapshot(HabitTrack.OVERALL).currentStreak

        // Left side: Vector streak mark + streak number (ZERO 🔥 emoji!)
        var leftUsedW = 0f
        if (overallStreak >= 1) {
            val markSize = 11f * d
            val markCx = padH + markSize * 0.5f
            WidgetEditorialCanvas.drawStreakMark(canvas, markCx, botCy, markSize, accent)
            val streakStr = CountdownCalculator.applyNumeralStyle(
                if (isArabic) "$overallStreak يوم" else "${overallStreak}d",
                config.numeralStyle
            )
            val stPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfSemiBold
                textSize = 10.5f * d
                color = accent
                textAlign = Paint.Align.LEFT
            }
            val textW = WidgetEditorialCanvas.drawFittedSingleLine(
                canvas = canvas,
                text = streakStr,
                x = padH + markSize + 5f * d,
                baselineY = WidgetEditorialCanvas.verticalCenterBaseline(botCy, stPaint),
                maxWidthPx = 68f * d,
                paint = stPaint,
                minTextSizePx = 8.5f * d
            )
            leftUsedW = markSize + 5f * d + textW + 10f * d
        }

        // Right side: Countdown event summary or Ramadan Iftar/Suhoor (with crisp vector crescent)
        val activeEvent = CountdownEventsRepository.getInstance(context).getActiveEvent(config)
        val eventCfg = CountdownEventsRepository.getInstance(context).resolveConfigForEvent(config, activeEvent)
        val snap = CountdownCalculator.compute(eventCfg, nowMillis)
        val daysStr = CountdownCalculator.formatDigits(snap.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snap.days, isArabic)
        val eventLine = if (isRamadan) {
            val fajrMs = schedule.entryFor(PrayerName.FAJR)?.epochMillis
            val maghribMs = schedule.entryFor(PrayerName.MAGHRIB)?.epochMillis
            if (fajrMs != null && maghribMs != null && nowMillis in fajrMs until maghribMs) {
                val r = PrayerEngine.formatRemainingCompact((maghribMs - nowMillis).coerceAtLeast(0L), isArabic, config.numeralStyle)
                if (isArabic) "الإفطار بعد $r" else "Iftar in $r"
            } else {
                val titleClean = CountdownCalculator.applyNumeralStyle(eventCfg.title, config.numeralStyle)
                if (isArabic) "$daysStr $dayUnit · $titleClean" else "$daysStr $dayUnit · $titleClean"
            }
        } else {
            val titleClean = CountdownCalculator.applyNumeralStyle(eventCfg.title, config.numeralStyle)
            "$daysStr $dayUnit · $titleClean"
        }

        val secondaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 10.5f * d
            color = WidgetEditorialCanvas.INK_SECONDARY
            textAlign = Paint.Align.RIGHT
        }
        var rightTextAnchor = w - padH
        if (isRamadan) {
            WidgetEditorialCanvas.drawCrescentMark(canvas, w - padH - 5f * d, botCy, 4.8f * d, accent)
            rightTextAnchor -= 13f * d
        }
        val maxSecW = (rightTextAnchor - (padH + leftUsedW)).coerceAtLeast(60f * d)
        WidgetEditorialCanvas.drawFittedSingleLine(
            canvas = canvas,
            text = eventLine,
            x = rightTextAnchor,
            baselineY = WidgetEditorialCanvas.verticalCenterBaseline(botCy, secondaryPaint),
            maxWidthPx = maxSecW,
            paint = secondaryPaint,
            minTextSizePx = 8.5f * d
        )
    }
}
