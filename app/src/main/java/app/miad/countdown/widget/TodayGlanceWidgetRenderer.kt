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
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.ThemeQuotes
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.formatTempValue

object TodayGlanceWidgetRenderer {

    fun render(
        context: Context,
        config: MiadConfig,
        report: FullWeatherReport?,
        widthPx: Int,
        heightPx: Int,
        density: Float
    ): Bitmap {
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

        val tfRegular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT
        val tfMedium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: tfRegular
        val tfSemiBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) ?: tfMedium
        val tfBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: tfSemiBold

        val snapshot = CountdownCalculator.compute(config, nowMillis)
        val prayerSchedule = PrayerEngine.computeForContext(context, nowMillis)
        val dhikrLine = CountdownCalculator.applyNumeralStyle(
            ThemeQuotes.getDailyLine(context, config, snapshot, nowMillis),
            config.numeralStyle
        )

        val padH = 16f * d
        val padV = 13f * d

        // ── ZONE 1 (Top Row): Weather (icon + temp + city) opposite Countdown pill ──
        val iconSize = 26f * d
        val topRowCenterY = padV + iconSize * 0.52f

        // Weather on physical left
        val cond = report?.condition ?: WeatherCondition.PARTLY_CLOUDY
        val isDay = report?.isDay ?: ThemeArtworkRenderer.isCurrentlyDay(nowMillis, null, context)
        ThemeArtworkRenderer.drawWeatherIcon(
            context, canvas, cond, isDay,
            RectF(padH, padV, padH + iconSize, padV + iconSize)
        )
        val tempText = if (report != null) {
            formatTempValue(report.temperatureC, config.tempUnit, config.numeralStyle)
        } else "--°"
        val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfBold
            color = palette.primaryText
            textSize = 20f * d
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(tempText, padH + iconSize + 7f * d, topRowCenterY + 6.5f * d, tempPaint)

        val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = palette.secondaryText
            textSize = 11f * d
            textAlign = Paint.Align.LEFT
        }
        val cityText = report?.cityName ?: prayerSchedule.cityName
        val tempWidth = tempPaint.measureText(tempText)
        canvas.drawText(cityText, padH + iconSize + 7f * d + tempWidth + 7f * d, topRowCenterY + 4f * d, cityPaint)

        // Countdown Pill on physical right
        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val dayUnit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
        val countdownBadge = if (isArabic) "$daysStr $dayUnit" else "$daysStr $dayUnit"
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            color = palette.primaryText
            textSize = 12f * d
            textAlign = Paint.Align.CENTER
        }
        val badgeW = badgeTextPaint.measureText(countdownBadge) + 20f * d
        val badgeH = 24f * d
        val badgeRect = RectF(safeW - padH - badgeW, topRowCenterY - badgeH / 2f, safeW - padH, topRowCenterY + badgeH / 2f)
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

        // ── ZONE 2 (Middle Row): Next Prayer + Remaining Time + Hijri Date ──
        val midY = safeH * 0.55f
        val nextName = if (isArabic) prayerSchedule.nextPrayer.name.labelAr else prayerSchedule.nextPrayer.name.labelEn
        val nextTime = PrayerEngine.formatTime12h(prayerSchedule.nextPrayer.epochMillis, isArabic, config.numeralStyle)
        val remStr = PrayerEngine.formatRemainingCompact(prayerSchedule.remainingMillis(nowMillis), isArabic, config.numeralStyle)
        val prayerHeadline = if (isArabic) {
            "صلاة $nextName بعد $remStr · $nextTime"
        } else {
            "$nextName in $remStr · $nextTime"
        }

        val prayerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            color = palette.primaryText
            textSize = 14f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val midX = if (isArabic) safeW - padH else padH
        canvas.drawText(prayerHeadline, midX, midY, prayerPaint)

        val hijriStr = CountdownCalculator.applyNumeralStyle(
            if (isArabic) prayerSchedule.hijriDateAr else prayerSchedule.hijriDateEn,
            config.numeralStyle
        )
        val hijriPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular
            color = accent
            textSize = 10.5f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        canvas.drawText(hijriStr, midX, midY + 15.5f * d, hijriPaint)

        // Subtle divider line above Dhikr
        val divY = safeH - padV - 23f * d
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isLight) Color.argb(28, 0, 0, 0) else Color.argb(38, 255, 255, 255)
            strokeWidth = 1f * d
        }
        canvas.drawLine(padH, divY, safeW - padH, divY, divPaint)

        // ── ZONE 3 (Bottom Row): Diacritized Daily Dhikr (tap to shuffle) ──
        val dhikrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            color = palette.primaryText
            alpha = 235
            textSize = 11.5f * d
            textAlign = Paint.Align.CENTER
        }
        val ellipsized = TextUtils.ellipsize(dhikrLine, dhikrPaint, safeW - padH * 2f, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsized, safeW / 2f, safeH - padV - 3f * d, dhikrPaint)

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
