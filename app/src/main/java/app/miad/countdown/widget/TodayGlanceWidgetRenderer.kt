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
import app.miad.countdown.data.FullWeatherReport
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerConfig
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.ThemeQuotes
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.formatTempValue

object TodayGlanceWidgetRenderer {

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
        report: FullWeatherReport?,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        prayerConfigOverride: PrayerConfig? = null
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
            weather = report?.toSnapshot()
        )

        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isLight) Color.argb(60, 255, 255, 255) else Color.argb(95, 6, 8, 16)
        }
        canvas.drawRect(rect, scrimPaint)

        val tfRegular = tfRegularCache ?: Typeface.DEFAULT
        val tfMedium = tfMediumCache ?: tfRegular
        val tfSemiBold = tfSemiBoldCache ?: tfMedium
        val tfBold = tfBoldCache ?: tfSemiBold

        val activeEvent = app.miad.countdown.data.CountdownEventsRepository.getInstance(context).getActiveEvent(config)
        val effectiveConfig = app.miad.countdown.data.CountdownEventsRepository.getInstance(context)
            .resolveConfigForEvent(config, activeEvent)
        val snapshot = CountdownCalculator.compute(effectiveConfig, nowMillis)
        val prayerSchedule = PrayerEngine.computeForContext(context, nowMillis, prayerConfigOverride)
        val dhikrLine = CountdownCalculator.applyNumeralStyle(
            ThemeQuotes.getDailyLine(context, effectiveConfig, snapshot, nowMillis),
            effectiveConfig.numeralStyle
        )

        val padH = 16f * d
        val padV = 13f * d

        // ── ZONE 1 (Top Row): RTL-aware Weather opposite Countdown pill ──
        val iconSize = 26f * d
        val topRowCenterY = padV + iconSize * 0.52f

        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val overallStreak = app.miad.countdown.data.StreakStatsRepository.getInstance(context)
            .computeSnapshot(app.miad.countdown.data.HabitTrack.OVERALL).currentStreak
        val countdownBadge = if (overallStreak >= 1) {
            val stStr = CountdownCalculator.applyNumeralStyle(overallStreak.toString(), config.numeralStyle)
            "$daysStr $dayUnit · 🔥$stStr"
        } else {
            "$daysStr $dayUnit"
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            color = palette.primaryText
            textSize = 12f * d
            textAlign = Paint.Align.CENTER
        }
        val badgeW = badgeTextPaint.measureText(countdownBadge) + 20f * d
        val badgeH = 24f * d
        val badgeRect = if (isArabic) {
            RectF(padH, topRowCenterY - badgeH / 2f, padH + badgeW, topRowCenterY + badgeH / 2f)
        } else {
            RectF(safeW - padH - badgeW, topRowCenterY - badgeH / 2f, safeW - padH, topRowCenterY + badgeH / 2f)
        }
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isLight) Color.argb(30, 0, 0, 0) else Color.argb(46, 255, 255, 255)
        }
        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * d
            color = accent
            alpha = 180
        }
        canvas.drawRoundRect(badgeRect, badgeH / 2f, badgeH / 2f, badgeBg)
        canvas.drawRoundRect(badgeRect, badgeH / 2f, badgeH / 2f, badgeBorder)
        canvas.drawText(countdownBadge, badgeRect.centerX(), badgeRect.centerY() + 4f * d, badgeTextPaint)

        val cond = report?.condition ?: WeatherCondition.PARTLY_CLOUDY
        val isDay = report?.isDay ?: ThemeArtworkRenderer.isCurrentlyDay(nowMillis, null, context)
        val tempText = if (report != null) {
            formatTempValue(report.temperatureC, config.tempUnit, config.numeralStyle)
        } else "--°"
        val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            color = palette.primaryText
            textSize = 20f * d
        }
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = palette.secondaryText
            textSize = 11f * d
        }
        val cityRaw = report?.cityName ?: prayerSchedule.cityName
        val tempWidth = tempPaint.measureText(tempText)

        if (isArabic) {
            // Weather on physical right, Countdown pill on physical left
            val iconLeft = safeW - padH - iconSize
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, cond, isDay, RectF(iconLeft, padV, safeW - padH, padV + iconSize))
            tempPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(tempText, iconLeft - 7f * d, topRowCenterY + 6.5f * d, tempPaint)
            cityPaint.textAlign = Paint.Align.RIGHT
            val cityRight = iconLeft - 7f * d - tempWidth - 7f * d
            val maxCityW = (cityRight - badgeRect.right - 8f * d).coerceAtLeast(32f * d)
            val ellipCity = TextUtils.ellipsize(cityRaw, cityPaint, maxCityW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipCity, cityRight, topRowCenterY + 4f * d, cityPaint)
        } else {
            ThemeArtworkRenderer.drawWeatherIcon(context, canvas, cond, isDay, RectF(padH, padV, padH + iconSize, padV + iconSize))
            tempPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(tempText, padH + iconSize + 7f * d, topRowCenterY + 6.5f * d, tempPaint)
            cityPaint.textAlign = Paint.Align.LEFT
            val cityLeft = padH + iconSize + 7f * d + tempWidth + 7f * d
            val maxCityW = (badgeRect.left - cityLeft - 8f * d).coerceAtLeast(32f * d)
            val ellipCity = TextUtils.ellipsize(cityRaw, cityPaint, maxCityW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipCity, cityLeft, topRowCenterY + 4f * d, cityPaint)
        }

        // ── ZONE 2 (Middle Row): Next Prayer (or Ramadan Iftar/Suhoor) + Hijri Date ──
        val midY = safeH * 0.55f
        val ramadan = app.miad.countdown.data.IslamicOccasions.ramadanStatus(prayerSchedule, nowMillis)
        val prayerHeadline = if (ramadan != null) {
            val ramRem = PrayerEngine.formatRemainingCompact(
                (ramadan.targetEpochMillis - nowMillis).coerceAtLeast(0L), isArabic, config.numeralStyle
            )
            val ramTime = PrayerEngine.formatTime12h(
                ramadan.targetEpochMillis, isArabic, config.numeralStyle, prayerSchedule.utcOffsetSeconds
            )
            if (isArabic) "${ramadan.labelAr}: $ramRem · $ramTime" else "${ramadan.labelEn}: $ramRem · $ramTime"
        } else {
            val nextName = if (isArabic) prayerSchedule.nextPrayer.name.labelAr else prayerSchedule.nextPrayer.name.labelEn
            val nextTime = PrayerEngine.formatTime12h(
                prayerSchedule.nextPrayer.epochMillis, isArabic, config.numeralStyle, prayerSchedule.utcOffsetSeconds
            )
            val remStr = PrayerEngine.formatRemainingCompact(prayerSchedule.remainingMillis(nowMillis), isArabic, config.numeralStyle)
            if (isArabic) "صلاة $nextName بعد $remStr · $nextTime" else "$nextName in $remStr · $nextTime"
        }

        // Compact 1-tap Prayer Check-In pill on physical left of middle row (matches glance_prayer_checkin_zone)
        val checkedToday = app.miad.countdown.data.PrayerRepository.getInstance(context).readCheckedPrayersToday()
        val chkCount = checkedToday.size.coerceIn(0, 5)
        val chkLabel = "✓ ${CountdownCalculator.applyNumeralStyle("$chkCount/5", config.numeralStyle)}"
        val chkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = 10.5f * d
            color = if (chkCount >= 5) Color.parseColor("#4ADE80") else accent
            textAlign = Paint.Align.CENTER
        }
        val chkW = (chkPaint.measureText(chkLabel) + 16f * d).coerceAtLeast(48f * d)
        val chkH = 22f * d
        val chkTop = midY - 12f * d
        val chkRect = RectF(padH, chkTop, padH + chkW, chkTop + chkH)
        canvas.drawRoundRect(
            chkRect, chkH / 2f, chkH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (chkCount >= 5) Color.argb(46, 74, 222, 128) else ThemeArtworkRenderer.withAlpha(accent, 32)
            }
        )
        canvas.drawRoundRect(
            chkRect, chkH / 2f, chkH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.85f * d
                color = if (chkCount >= 5) Color.argb(130, 74, 222, 128) else ThemeArtworkRenderer.withAlpha(accent, 95)
            }
        )
        canvas.drawText(chkLabel, chkRect.centerX(), chkRect.centerY() + 3.6f * d, chkPaint)

        val prayerMaxW = (safeW - padH * 2f - chkW - 10f * d).coerceAtLeast(80f * d)
        val prayerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            color = palette.primaryText
            textSize = 13.5f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val midX = if (isArabic) safeW - padH else chkRect.right + 10f * d
        val ellipPrayer = TextUtils.ellipsize(prayerHeadline, prayerPaint, prayerMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipPrayer, midX, midY, prayerPaint)

        val hijriStr = CountdownCalculator.applyNumeralStyle(
            if (isArabic) prayerSchedule.hijriDateAr else prayerSchedule.hijriDateEn,
            config.numeralStyle
        )
        val hijriPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular
            color = accent
            textSize = 10.5f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val ellipHijri = TextUtils.ellipsize(hijriStr, hijriPaint, prayerMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipHijri, midX, midY + 15.5f * d, hijriPaint)

        // Subtle divider line above Dhikr
        val divY = safeH - padV - 23f * d
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isLight) Color.argb(28, 0, 0, 0) else Color.argb(38, 255, 255, 255)
            strokeWidth = 1f * d
        }
        canvas.drawLine(padH, divY, safeW - padH, divY, divPaint)

        // ── ZONE 3 (Bottom Row): Diacritized Daily Dhikr + subtle shuffle cue ──
        val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = palette.primaryText
            alpha = 235
            textSize = 11.5f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val baseY = safeH - padV - 3f * d
        val ellipsized = TextUtils.ellipsize(dhikrLine, dhikrPaint, safeW - padH * 2f - 18f * d, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsized, if (isArabic) safeW - padH else padH, baseY, dhikrPaint)
        val cuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 11.5f * d
            color = ThemeArtworkRenderer.withAlpha(accent, 185)
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        canvas.drawText("↻", if (isArabic) padH else safeW - padH, baseY, cuePaint)

        canvas.restore()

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
