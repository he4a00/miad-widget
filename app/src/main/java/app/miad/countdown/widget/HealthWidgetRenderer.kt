package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HabitTrack
import app.miad.countdown.data.HealthRepository
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.StreakStatsRepository

object HealthWidgetRenderer {

    fun render(
        context: Context,
        config: MiadConfig,
        widthPx: Int,
        heightPx: Int,
        density: Float
    ): Bitmap {
        val w = widthPx.coerceAtLeast(360)
        val h = heightPx.coerceAtLeast(180)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val palette = config.theme.resolvePalette(context)
        val isArabic = config.isArabic
        val repo = HealthRepository.getInstance(context)
        val healthCfg = repo.readConfig()
        val daily = repo.readDailyState()
        val caffeine = repo.computeCaffeineCutoffStatus()
        val streak = StreakStatsRepository.getInstance(context).computeSnapshot(HabitTrack.HEALTH).currentStreak

        val fontRegular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT
        val fontMedium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT_BOLD
        val fontBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val fmtNum: (String) -> String = { CountdownCalculator.applyNumeralStyle(it, config.numeralStyle) }

        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val cornerRadius = 22f * density

        // Background gradient card
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(palette.bgTop, palette.bgBottom),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)

        // Subtle border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * density
            color = if (palette.isLight) Color.argb(30, 0, 0, 0) else Color.argb(40, 255, 255, 255)
        }
        canvas.drawRoundRect(
            RectF(1f * density, 1f * density, w - 1f * density, h - 1f * density),
            cornerRadius, cornerRadius, borderPaint
        )

        val primaryColor = palette.primaryText
        val secondaryColor = palette.secondaryText
        val waterBlue = Color.parseColor("#38BDF8")
        val stepEmerald = Color.parseColor("#34D399")
        val sleepIndigo = Color.parseColor("#A78BFA")
        val warmAmber = Color.parseColor("#F5C86B")

        val padX = 16f * density
        val padY = 13f * density

        // ─── Top Header Row ──────────────────────────────────────────────────
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 13.5f * density
            color = primaryColor
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val titleText = if (isArabic) "💧 صحتي · اليوم" else "💧 My Health · Today"
        canvas.drawText(
            titleText,
            if (isArabic) w - padX else padX,
            padY + 13f * density,
            headerPaint
        )

        // Streak badge on opposite top corner
        val badgeText = "🔥 ${fmtNum(streak.toString())}"
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 11.5f * density
            color = if (streak > 0) warmAmber else secondaryColor
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        canvas.drawText(
            badgeText,
            if (isArabic) padX else w - padX,
            padY + 13f * density,
            badgePaint
        )

        // ─── Left Zone (LTR): Hydration Ring + 1-Tap "+250ml" Button ────────
        val leftColWidth = w * 0.40f
        val ringCenterX = padX + (leftColWidth - padX) * 0.5f
        val ringRadius = (h * 0.19f).coerceIn(22f * density, 34f * density)
        val ringCenterY = padY + 26f * density + ringRadius

        val ringTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f * density
            color = Color.argb(46, 56, 189, 248)
        }
        val ringArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f * density
            strokeCap = Paint.Cap.ROUND
            color = waterBlue
        }
        val ringRect = RectF(
            ringCenterX - ringRadius,
            ringCenterY - ringRadius,
            ringCenterX + ringRadius,
            ringCenterY + ringRadius
        )
        canvas.drawArc(ringRect, -90f, 360f, false, ringTrackPaint)
        canvas.drawArc(ringRect, -90f, 360f * daily.waterProgress.coerceAtLeast(0.03f), false, ringArcPaint)

        // Center % text inside ring
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 11.5f * density
            color = primaryColor
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            fmtNum("${(daily.waterProgress * 100).toInt()}%"),
            ringCenterX,
            ringCenterY + 4f * density,
            pctPaint
        )

        // "+250 ml" 1-tap pill button aligned with bottom-left tap zone
        val btnH = 26f * density
        val btnW = (leftColWidth - padX * 1.15f).coerceAtLeast(88f * density)
        val btnTop = h - padY - btnH
        val btnRect = RectF(
            ringCenterX - btnW / 2f,
            btnTop,
            ringCenterX + btnW / 2f,
            btnTop + btnH
        )
        val btnBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(66, 56, 189, 248)
        }
        val btnBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * density
            color = Color.argb(165, 56, 189, 248)
        }
        canvas.drawRoundRect(btnRect, 13f * density, 13f * density, btnBgPaint)
        canvas.drawRoundRect(btnRect, 13f * density, 13f * density, btnBorderPaint)

        val btnTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 11f * density
            color = Color.parseColor("#E0F2FE")
            textAlign = Paint.Align.CENTER
        }
        val addLabel = if (isArabic) "+٢٥٠ مل 💧" else "+250 ml 💧"
        canvas.drawText(addLabel, btnRect.centerX(), btnRect.centerY() + 4f * density, btnTextPaint)

        // ─── Right Zone (LTR): Water ml, Steps Bar, Caffeine/Bedtime ─────────
        val rightStart = leftColWidth + 8f * density
        val rightEnd = w - padX
        val rightAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        val rightAnchorX = if (isArabic) rightEnd else rightStart

        val waterValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 14f * density
            color = waterBlue
            textAlign = rightAlign
        }
        val waterText = if (isArabic) {
            "${fmtNum(daily.waterMl.toString())} / ${fmtNum(daily.effectiveWaterGoalMl.toString())} مل"
        } else {
            "${fmtNum(daily.waterMl.toString())} / ${fmtNum(daily.effectiveWaterGoalMl.toString())} ml"
        }
        val row1Y = padY + 42f * density
        canvas.drawText(waterText, rightAnchorX, row1Y, waterValPaint)

        // Steps + active minutes line
        val stepsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMedium
            textSize = 11.5f * density
            color = stepEmerald
            textAlign = rightAlign
        }
        val stepsText = if (isArabic) {
            "🚶 ${fmtNum(daily.steps.toString())} خطوة · ${fmtNum(daily.activeMinutes.toString())} د"
        } else {
            "🚶 ${fmtNum(daily.steps.toString())} steps · ${fmtNum(daily.activeMinutes.toString())}m"
        }
        val row2Y = row1Y + 23f * density
        canvas.drawText(stepsText, rightAnchorX, row2Y, stepsPaint)

        // Steps progress bar
        val barTop = row2Y + 7f * density
        val barH = 5.5f * density
        val barRect = RectF(rightStart, barTop, rightEnd, barTop + barH)
        val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 52, 211, 153)
        }
        val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stepEmerald
        }
        canvas.drawRoundRect(barRect, 4f * density, 4f * density, barTrackPaint)
        val fillW = (barRect.width() * daily.stepsProgress).coerceAtLeast(8f * density)
        val fillRect = if (isArabic) {
            RectF(barRect.right - fillW, barTop, barRect.right, barTop + barH)
        } else {
            RectF(barRect.left, barTop, barRect.left + fillW, barTop + barH)
        }
        canvas.drawRoundRect(fillRect, 4f * density, 4f * density, barFillPaint)

        // Caffeine / Bedtime status line at bottom
        val cutoffStr = HealthRepository.formatTime12(
            caffeine.cutoffHour24, caffeine.cutoffMinute, isArabic, config.numeralStyle
        )
        val bedStr = HealthRepository.formatTime12(
            healthCfg.targetBedtimeHour, healthCfg.targetBedtimeMinute, isArabic, config.numeralStyle
        )
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontRegular
            textSize = 10.5f * density
            color = if (caffeine.isPastCutoff) sleepIndigo else secondaryColor
            textAlign = rightAlign
        }
        val footerText = if (caffeine.isPastCutoff) {
            if (isArabic) "🌙 النوم المستهدف: $bedStr" else "🌙 Bedtime: $bedStr"
        } else {
            if (isArabic) "☕ آخر كافيين: $cutoffStr" else "☕ Caffeine cutoff: $cutoffStr"
        }
        canvas.drawText(footerText, rightAnchorX, h - padY - 6f * density, footerPaint)

        return bitmap
    }
}
