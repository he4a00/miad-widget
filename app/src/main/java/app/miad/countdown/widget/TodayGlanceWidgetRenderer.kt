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
        val prayerConfig = prayerConfigOverride ?: app.miad.countdown.data.PrayerRepository.getInstance(context).readConfig()
        val prayerSchedule = PrayerEngine.computeForContext(context, nowMillis, prayerConfig)
        val isRamadanMode = app.miad.countdown.data.RamadanRepository.getInstance(context)
            .isRamadanModeActive(prayerConfig.hijriOffsetDays, nowMillis)
        val dhikrLine = CountdownCalculator.applyNumeralStyle(
            ThemeQuotes.getDailyLine(context, effectiveConfig, snapshot, nowMillis),
            effectiveConfig.numeralStyle
        )

        val padH = 16f * d
        val padV = 12f * d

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

        // Subtle divider line above Dhikr (computed before middle zone so middle rows never touch it)
        val divY = safeH - padV - 23f * d

        // ── ZONE 2 (Middle Row): Next Prayer + Golden Ramadan Iftar/Suhoor Tag + Hijri Date ──
        val midY = (safeH * 0.52f).coerceAtMost(divY - 22f * d)
        val nextName = if (isArabic) prayerSchedule.nextPrayer.name.labelAr else prayerSchedule.nextPrayer.name.labelEn
        val nextTime = PrayerEngine.formatTime12h(
            prayerSchedule.nextPrayer.epochMillis, isArabic, config.numeralStyle, prayerSchedule.utcOffsetSeconds
        )
        val remStr = PrayerEngine.formatRemainingCompact(prayerSchedule.remainingMillis(nowMillis), isArabic, config.numeralStyle)
        val prayerHeadline = if (isArabic) {
            "صلاة $nextName بعد $remStr · $nextTime"
        } else {
            "$nextName in $remStr · $nextTime"
        }

        // Compute live Iftar / Suhoor tag when Ramadan Mode is active (real Ramadan or Preview Mode)
        val ramadanTagText: String? = if (isRamadanMode) {
            val fajrMs = prayerSchedule.entryFor(app.miad.countdown.data.PrayerName.FAJR)?.epochMillis
            val maghribMs = prayerSchedule.entryFor(app.miad.countdown.data.PrayerName.MAGHRIB)?.epochMillis
            if (fajrMs != null && maghribMs != null) {
                if (nowMillis in fajrMs until maghribMs) {
                    val ramRem = PrayerEngine.formatRemainingCompact((maghribMs - nowMillis).coerceAtLeast(0L), isArabic, config.numeralStyle)
                    if (isArabic) "🌙 الإفطار $ramRem" else "🌙 Iftar $ramRem"
                } else {
                    val targetFajr = if (nowMillis < fajrMs) {
                        fajrMs
                    } else {
                        PrayerEngine.computeEntriesForDate(
                            epochMillis = nowMillis + 86_400_000L,
                            latitude = prayerSchedule.latitude,
                            longitude = prayerSchedule.longitude,
                            config = prayerConfig,
                            utcOffsetSecondsOverride = prayerSchedule.utcOffsetSeconds
                        ).firstOrNull { it.name == app.miad.countdown.data.PrayerName.FAJR }?.epochMillis
                            ?: (fajrMs + 86_400_000L)
                    }
                    val ramRem = PrayerEngine.formatRemainingCompact((targetFajr - nowMillis).coerceAtLeast(0L), isArabic, config.numeralStyle)
                    if (isArabic) "🌙 الإمساك $ramRem" else "🌙 Suhoor $ramRem"
                }
            } else null
        } else null

        // Crisp frosted 1-tap Prayer Check-In pill on physical left 30% (matches glance_prayer_checkin_zone)
        val checkedToday = app.miad.countdown.data.PrayerRepository.getInstance(context).readCheckedPrayersToday()
        val chkCount = checkedToday.size.coerceIn(0, 5)
        val allPrayed = chkCount >= 5
        val chkLabelRaw = if (isArabic) "✓ صليت" else "✓ Prayed"
        val chkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            textSize = if (isArabic) 10.5f * d else 9.8f * d
            color = if (allPrayed) {
                if (palette.isLight) Color.parseColor("#15803D") else Color.parseColor("#4ADE80")
            } else {
                palette.primaryText
            }
            textAlign = Paint.Align.CENTER
        }
        val maxChkW = (safeW * 0.30f - padH - 2f * d).coerceAtLeast(52f * d)
        val chkLabel = TextUtils.ellipsize(chkLabelRaw, chkPaint, (maxChkW - 10f * d).coerceAtLeast(32f * d), TextUtils.TruncateAt.END).toString()
        val chkW = (chkPaint.measureText(chkLabel) + 14f * d).coerceIn(50f * d, maxChkW)
        val chkH = 21.5f * d
        val chkTop = midY - 13.5f * d
        val chkRect = RectF(padH, chkTop, padH + chkW, chkTop + chkH)
        if (!allPrayed && !palette.isLight) {
            canvas.drawRoundRect(
                chkRect, chkH / 2f, chkH / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 8, 12, 22) }
            )
        }
        canvas.drawRoundRect(
            chkRect, chkH / 2f, chkH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    allPrayed && palette.isLight -> Color.argb(48, 22, 163, 74)
                    allPrayed -> Color.argb(58, 74, 222, 128)
                    palette.isLight -> Color.argb(158, 255, 255, 255)
                    else -> Color.argb(44, 255, 255, 255)
                }
            }
        )
        canvas.drawRoundRect(
            chkRect, chkH / 2f, chkH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.9f * d
                color = when {
                    allPrayed && palette.isLight -> Color.argb(155, 22, 163, 74)
                    allPrayed -> Color.argb(175, 74, 222, 128)
                    else -> ThemeArtworkRenderer.withAlpha(accent, if (palette.isLight) 125 else 145)
                }
            }
        )
        val chkBaseY = chkRect.centerY() - (chkPaint.fontMetrics.ascent + chkPaint.fontMetrics.descent) / 2f
        canvas.drawText(chkLabel, chkRect.centerX(), chkBaseY, chkPaint)

        // Subtle daily prayer tally directly beneath the frosted check-in pill
        val tallyStr = CountdownCalculator.applyNumeralStyle("$chkCount/5", config.numeralStyle)
        val tallyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfMedium
            textSize = 9.2f * d
            color = if (allPrayed) {
                if (palette.isLight) Color.parseColor("#15803D") else Color.parseColor("#4ADE80")
            } else {
                palette.secondaryText
            }
            textAlign = Paint.Align.CENTER
        }
        val subRowY = (midY + 16f * d).coerceAtMost(divY - 5.5f * d)
        canvas.drawText(tallyStr, chkRect.centerX(), subRowY, tallyPaint)

        val prayerMaxW = (safeW - padH * 2f - chkW - 10f * d).coerceAtLeast(80f * d)
        val prayerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold
            color = palette.primaryText
            textSize = 13.2f * d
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
            textSize = 10.2f * d
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        if (ramadanTagText != null) {
            val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tfSemiBold
                textSize = 9.2f * d
                color = if (palette.isLight) Color.parseColor("#8A5D00") else Color.parseColor("#F5CE66")
                textAlign = Paint.Align.CENTER
            }
            val maxTagW = (prayerMaxW * 0.56f).coerceAtLeast(62f * d)
            val ellipTag = TextUtils.ellipsize(ramadanTagText, tagPaint, (maxTagW - 10f * d).coerceAtLeast(36f * d), TextUtils.TruncateAt.END).toString()
            val tagW = (tagPaint.measureText(ellipTag) + 12f * d).coerceAtMost(maxTagW)
            val tagH = 16.5f * d
            val tagBottom = (divY - 3.5f * d).coerceAtMost(subRowY + 4f * d)
            val tagTop = tagBottom - tagH
            val tagRect = if (isArabic) {
                RectF(chkRect.right + 8f * d, tagTop, chkRect.right + 8f * d + tagW, tagBottom)
            } else {
                RectF(safeW - padH - tagW, tagTop, safeW - padH, tagBottom)
            }
            canvas.drawRoundRect(
                tagRect, tagH / 2f, tagH / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (palette.isLight) Color.argb(46, 180, 130, 20) else Color.argb(56, 212, 175, 55)
                }
            )
            canvas.drawRoundRect(
                tagRect, tagH / 2f, tagH / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 0.85f * d
                    color = if (palette.isLight) Color.argb(145, 168, 118, 16) else Color.argb(175, 245, 206, 102)
                }
            )
            val tagBaseY = tagRect.centerY() - (tagPaint.fontMetrics.ascent + tagPaint.fontMetrics.descent) / 2f
            canvas.drawText(ellipTag, tagRect.centerX(), tagBaseY, tagPaint)

            val hijriMaxW = (prayerMaxW - tagW - 8f * d).coerceAtLeast(36f * d)
            val ellipHijri = TextUtils.ellipsize(hijriStr, hijriPaint, hijriMaxW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipHijri, midX, subRowY, hijriPaint)
        } else {
            val ellipHijri = TextUtils.ellipsize(hijriStr, hijriPaint, prayerMaxW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipHijri, midX, subRowY, hijriPaint)
        }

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
