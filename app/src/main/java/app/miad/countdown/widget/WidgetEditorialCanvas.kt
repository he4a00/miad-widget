package app.miad.countdown.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.DrawableRes
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.WeatherCondition
import kotlin.math.min

/**
 * Shared Widgets 3.0 — Compact Editorial Glass rendering engine for all 6 Miad home-screen widgets.
 *
 * Key guarantees:
 * - Pure Obsidian Frosted Glass by default (`isArtBackdropEnabled == false`); distinct per-category
 *   artwork when enabled (`isArtBackdropEnabled == true`), never cloning a single moon across widgets.
 * - True bundled IBM Plex Sans Arabic & Amiri typography rendered directly on high-DPI Canvas bitmaps.
 * - Responsive form-factor resolver (`COMPACT_4X1`, `SQUARE_2X2`, `EXPANDED_4X2`) with safe RemoteViews
 *   IPC pixel capping (always under 1060×620 px so `TransactionTooLargeException` cannot happen).
 * - Zero raw emojis: vector streak flame/star mark, vector crescent, and bespoke `ic_weather_*` bitmaps.
 */
object WidgetEditorialCanvas {

    const val PREFS_NAME = "miad_widget_prefs"
    const val KEY_ART_BACKDROP_ENABLED = "widget_art_backdrop_enabled"

    // Quiet Obsidian-Gold Luxury Palette
    val OBSIDIAN_TOP: Int = Color.parseColor("#131823")
    val OBSIDIAN_BASE: Int = Color.parseColor("#0E121A")
    val OBSIDIAN_BOTTOM: Int = Color.parseColor("#090C12")

    val INK_PRIMARY: Int = Color.parseColor("#F5F2EA")
    val INK_SECONDARY: Int = Color.parseColor("#A4ACB9")
    val INK_MUTED: Int = Color.parseColor("#6E7788")

    // Distinct per-category radial glow & rim accents
    val ACCENT_GLANCE_GOLD: Int = Color.parseColor("#D6B46C")
    val ACCENT_COUNTDOWN_GOLD: Int = Color.parseColor("#D6B46C")
    val ACCENT_QURAN_EMERALD: Int = Color.parseColor("#34D399")
    val ACCENT_ADHKAR_INDIGO: Int = Color.parseColor("#818CF8")
    val ACCENT_HADITH_AMBER: Int = Color.parseColor("#E5B869")
    val ACCENT_WEATHER_SKY: Int = Color.parseColor("#60A5FA")

    val EMERALD_DONE_TEXT: Int = Color.parseColor("#6EE7B7")
    val EMERALD_DONE_FILL: Int = Color.argb(46, 52, 211, 153)
    val EMERALD_DONE_STROKE: Int = Color.argb(170, 52, 211, 153)

    private const val MAX_CANVAS_WIDTH_PX = 1040f
    private const val MAX_CANVAS_HEIGHT_PX = 620f

    enum class WidgetFormFactor {
        COMPACT_4X1,
        SQUARE_2X2,
        EXPANDED_4X2
    }

    data class WidgetCanvasSpec(
        val widthPx: Int,
        val heightPx: Int,
        val density: Float,
        val formFactor: WidgetFormFactor,
        val widthDp: Int,
        val heightDp: Int
    )

    // ── Widget Backdrop Preference (DEFAULT: false = Pure Obsidian Frosted Glass) ──

    fun isArtBackdropEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ART_BACKDROP_ENABLED, false)
    }

    fun setArtBackdropEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ART_BACKDROP_ENABLED, enabled).apply()
    }

    fun refreshAllWidgets(context: Context) {
        MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
        MiadQuranWirdWidgetProvider.updateAllWidgets(context)
        MiadAdhkarWidgetProvider.updateAllWidgets(context)
        MiadHadithWidgetProvider.updateAllWidgets(context)
        MiadWeatherWidgetProvider.updateAllWidgets(context)
        MiadWidgetProvider.updateAllWidgets(context)
    }

    // ── Cached Bundled Typefaces (IBM Plex Sans Arabic + Amiri) ──

    @Volatile private var plexRegularCache: Typeface? = null
    @Volatile private var plexMediumCache: Typeface? = null
    @Volatile private var plexSemiBoldCache: Typeface? = null
    @Volatile private var plexBoldCache: Typeface? = null
    @Volatile private var amiriRegularCache: Typeface? = null
    @Volatile private var amiriBoldCache: Typeface? = null

    fun plexRegular(context: Context): Typeface =
        plexRegularCache ?: (ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular)
            ?: Typeface.DEFAULT).also { plexRegularCache = it }

    fun plexMedium(context: Context): Typeface =
        plexMediumCache ?: (ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium)
            ?: plexRegular(context)).also { plexMediumCache = it }

    fun plexSemiBold(context: Context): Typeface =
        plexSemiBoldCache ?: (ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold)
            ?: plexMedium(context)).also { plexSemiBoldCache = it }

    fun plexBold(context: Context): Typeface =
        plexBoldCache ?: (ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold)
            ?: Typeface.DEFAULT_BOLD).also { plexBoldCache = it }

    fun amiriRegular(context: Context): Typeface =
        amiriRegularCache ?: (ResourcesCompat.getFont(context, R.font.amiri_regular)
            ?: plexRegular(context)).also { amiriRegularCache = it }

    fun amiriBold(context: Context): Typeface =
        amiriBoldCache ?: (ResourcesCompat.getFont(context, R.font.amiri_bold)
            ?: amiriRegular(context)).also { amiriBoldCache = it }

    // ── Responsive Size & Form-Factor Resolution ──

    fun resolveFormFactor(widthDp: Int, heightDp: Int): WidgetFormFactor {
        return when {
            heightDp < 102 && widthDp >= 175 -> WidgetFormFactor.COMPACT_4X1
            widthDp < 210 -> WidgetFormFactor.SQUARE_2X2
            heightDp < 108 -> WidgetFormFactor.COMPACT_4X1
            else -> WidgetFormFactor.EXPANDED_4X2
        }
    }

    fun inferFormFactorFromPx(widthPx: Int, heightPx: Int, density: Float): WidgetFormFactor {
        val safeD = density.coerceAtLeast(1f)
        val wDp = (widthPx / safeD).toInt()
        val hDp = (heightPx / safeD).toInt()
        return resolveFormFactor(wDp, hDp)
    }

    fun resolveCanvasSpec(
        context: Context,
        options: Bundle?,
        defaultWidthDp: Int,
        defaultHeightDp: Int
    ): WidgetCanvasSpec {
        val rawW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val rawH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        val widthDp = (if (rawW > 0) rawW else defaultWidthDp).coerceIn(110, 460)
        val heightDp = (if (rawH > 0) rawH else defaultHeightDp).coerceIn(56, 320)
        val formFactor = resolveFormFactor(widthDp, heightDp)

        val targetDensity = context.resources.displayMetrics.density.coerceIn(2.25f, 3.0f)
        var widthPx = widthDp * targetDensity
        var heightPx = heightDp * targetDensity

        val scaleW = MAX_CANVAS_WIDTH_PX / widthPx.coerceAtLeast(1f)
        val scaleH = MAX_CANVAS_HEIGHT_PX / heightPx.coerceAtLeast(1f)
        val scale = minOf(1f, scaleW, scaleH)

        widthPx *= scale
        heightPx *= scale

        return WidgetCanvasSpec(
            widthPx = widthPx.toInt().coerceAtLeast(220),
            heightPx = heightPx.toInt().coerceAtLeast(112),
            density = (targetDensity * scale).coerceAtLeast(1.4f),
            formFactor = formFactor,
            widthDp = widthDp,
            heightDp = heightDp
        )
    }

    fun resolveCornerRadius(cornerRadiusDp: Float, widthPx: Int, heightPx: Int, density: Float): Float {
        val clampedDp = cornerRadiusDp.coerceIn(14f, 28f)
        return (clampedDp * density).coerceAtMost(min(widthPx, heightPx) * 0.42f)
    }

    // ── Editorial Obsidian Frosted Glass Surface + Optional Distinct Art Backdrop ──

    fun drawEditorialGlassSurface(
        canvas: Canvas,
        width: Int,
        height: Int,
        cornerRadius: Float,
        accentColor: Int,
        opacityFraction: Float,
        @DrawableRes artDrawableRes: Int? = null,
        useArtBackdrop: Boolean = false,
        context: Context? = null,
        density: Float = 2.5f
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val rect = RectF(0f, 0f, w, h)
        val safeOpacity = opacityFraction.coerceIn(0.68f, 0.98f)
        val baseAlpha = (safeOpacity * 255f).toInt().coerceIn(175, 250)

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // 1. Deep Obsidian Charcoal Frosted Base
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(
                    withAlpha(OBSIDIAN_TOP, baseAlpha),
                    withAlpha(OBSIDIAN_BASE, baseAlpha),
                    withAlpha(OBSIDIAN_BOTTOM, (baseAlpha + 8).coerceAtMost(254))
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, basePaint)

        // 2. Optional Distinct Category Art Backdrop (ONLY when user opts in; never cloned moon)
        if (useArtBackdrop && artDrawableRes != null && context != null) {
            val artBmp = ThemeArtworkRenderer.loadCachedBitmap(context, artDrawableRes)
            if (artBmp != null) {
                drawCenterCrop(canvas, artBmp, rect, (safeOpacity * 215f).toInt().coerceIn(120, 225))
                // Editorial dark scrim guaranteeing razor-sharp ivory & gold legibility
                val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h,
                        intArrayOf(
                            Color.argb(168, 9, 12, 19),
                            Color.argb(138, 11, 15, 24),
                            Color.argb(188, 7, 10, 16)
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, scrimPaint)
            }
        } else {
            // 3. Pure Obsidian Frosted Glass: Subtle Category Radial Ambient Glows
            val primaryGlowRadius = maxOf(w, h) * 0.78f
            val topLeftGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.14f, h * 0.12f, primaryGlowRadius,
                    intArrayOf(
                        withAlpha(accentColor, 40),
                        withAlpha(accentColor, 14),
                        withAlpha(accentColor, 0)
                    ),
                    floatArrayOf(0f, 0.46f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, topLeftGlow)

            val bottomRightGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.90f, h * 0.92f, maxOf(w, h) * 0.65f,
                    intArrayOf(
                        withAlpha(accentColor, 26),
                        withAlpha(ACCENT_GLANCE_GOLD, 10),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, bottomRightGlow)
        }

        // 4. Subtle top frosted specular sheen (quiet luxury glass depth)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.42f,
                Color.argb(18, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h * 0.42f, sheenPaint)

        canvas.restore()

        // 5. Refined 1.2dp Specular Glass Hairline Border (#FFFFFF top highlight -> subtle champagne gold rim)
        drawEditorialGlassBorder(canvas, width, height, cornerRadius, accentColor, density)
    }

    fun drawEditorialGlassBorder(
        canvas: Canvas,
        width: Int,
        height: Int,
        cornerRadius: Float,
        accentColor: Int = ACCENT_GLANCE_GOLD,
        density: Float = 2.5f
    ) {
        val stroke = 1.2f * density
        val inset = stroke * 0.5f
        val borderRect = RectF(inset, inset, width - inset, height - inset)
        val rimTint = blend(ACCENT_GLANCE_GOLD, accentColor, 0.35f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(
                    Color.argb(66, 255, 255, 255),
                    Color.argb(26, 255, 255, 255),
                    withAlpha(rimTint, 56)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(borderRect, cornerRadius, cornerRadius, borderPaint)
    }

    // ── RTL & Fitted Typography Helpers ──

    /**
     * Draws multiline RTL/LTR text cleanly via [StaticLayout] with explicit [TextDirectionHeuristics].
     * Returns the rendered height in pixels.
     */
    fun drawRtlMultilineText(
        canvas: Canvas,
        text: CharSequence,
        left: Float,
        top: Float,
        maxWidthPx: Float,
        paint: TextPaint,
        maxLines: Int = 2,
        isRtl: Boolean = true,
        alignment: Layout.Alignment = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL,
        lineSpacingExtra: Float = 0f,
        lineSpacingMultiplier: Float = 1.08f
    ): Float {
        val safeWidth = maxWidthPx.toInt().coerceAtLeast(32)
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setTextDirection(if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    /**
     * Measures multiline height with the exact same StaticLayout config so callers can vertically center.
     */
    fun buildFittedMultilineLayout(
        text: CharSequence,
        maxWidthPx: Float,
        maxHeightPx: Float,
        basePaint: TextPaint,
        minTextSizePx: Float,
        maxLines: Int,
        isRtl: Boolean = true,
        alignment: Layout.Alignment = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL,
        lineSpacingMultiplier: Float = 1.12f
    ): StaticLayout {
        val safeWidth = maxWidthPx.toInt().coerceAtLeast(32)
        val workingPaint = TextPaint(basePaint)
        var size = basePaint.textSize
        var best: StaticLayout
        while (true) {
            workingPaint.textSize = size
            best = StaticLayout.Builder
                .obtain(text, 0, text.length, workingPaint, safeWidth)
                .setAlignment(alignment)
                .setTextDirection(if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
                .setLineSpacing(0f, lineSpacingMultiplier)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            val fitsHeight = best.height <= maxHeightPx
            val notEllipsized = best.lineCount <= maxLines &&
                (best.lineCount == 0 || best.getEllipsisCount(best.lineCount - 1) == 0)
            if ((fitsHeight && notEllipsized) || size <= minTextSizePx) {
                break
            }
            size = (size - 1.2f).coerceAtLeast(minTextSizePx)
        }
        return best
    }

    /**
     * Draws a single line of text, smoothly scaling text size down to [minTextSizePx] before ellipsizing.
     */
    fun drawFittedSingleLine(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        maxWidthPx: Float,
        paint: TextPaint,
        minTextSizePx: Float
    ): Float {
        val safeMax = maxWidthPx.coerceAtLeast(24f)
        val originalSize = paint.textSize
        var curSize = originalSize
        while (curSize > minTextSizePx && paint.measureText(text) > safeMax) {
            curSize = (curSize - 0.8f).coerceAtLeast(minTextSizePx)
            paint.textSize = curSize
        }
        val finalStr = if (paint.measureText(text) > safeMax) {
            TextUtils.ellipsize(text, paint, safeMax, TextUtils.TruncateAt.END).toString()
        } else {
            text
        }
        canvas.drawText(finalStr, x, baselineY, paint)
        val drawnW = paint.measureText(finalStr)
        paint.textSize = originalSize
        return drawnW
    }

    fun verticalCenterBaseline(centerY: Float, paint: Paint): Float {
        val fm = paint.fontMetrics
        return centerY - (fm.ascent + fm.descent) * 0.5f
    }

    // ── Frosted Obsidian Pill Button Drawer ──

    fun drawFrostedPill(
        canvas: Canvas,
        rect: RectF,
        label: String,
        textPaint: TextPaint,
        accentColor: Int,
        isCompleted: Boolean = false,
        isHighlighted: Boolean = false,
        density: Float = 2.5f
    ) {
        val radius = rect.height() * 0.5f

        val fillColor = when {
            isCompleted -> EMERALD_DONE_FILL
            isHighlighted -> withAlpha(accentColor, 34)
            else -> Color.argb(30, 255, 255, 255)
        }
        val strokeColor = when {
            isCompleted -> EMERALD_DONE_STROKE
            isHighlighted -> withAlpha(accentColor, 150)
            else -> Color.argb(66, 255, 255, 255)
        }

        // Subtle dark obsidian backing for deep contrast over any ambient glow
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 10, 13, 21) }
        )
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        )
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.95f * density
                color = strokeColor
            }
        )

        val prevAlign = textPaint.textAlign
        val prevColor = textPaint.color
        textPaint.textAlign = Paint.Align.CENTER
        if (isCompleted) {
            textPaint.color = EMERALD_DONE_TEXT
        }
        val maxTextW = (rect.width() - 10f * density).coerceAtLeast(16f * density)
        val baseY = verticalCenterBaseline(rect.centerY(), textPaint)
        drawFittedSingleLine(
            canvas = canvas,
            text = label,
            x = rect.centerX(),
            baselineY = baseY,
            maxWidthPx = maxTextW,
            paint = textPaint,
            minTextSizePx = (textPaint.textSize * 0.78f).coerceAtLeast(7.5f * density)
        )
        textPaint.textAlign = prevAlign
        textPaint.color = prevColor
    }

    // ── Crisp Thin Progress Ring & Progress Bar ──

    fun drawProgressRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        strokeWidth: Float,
        progress: Float,
        trackColor: Int = Color.argb(38, 255, 255, 255),
        activeColor: Int = ACCENT_GLANCE_GOLD,
        startAngle: Float = -90f
    ) {
        val clamped = progress.coerceIn(0f, 1f)
        val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        // Subtle inner translucent obsidian core (no chunky grey fill!)
        canvas.drawCircle(
            cx, cy, radius - strokeWidth * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(96, 12, 16, 26) }
        )

        // Crisp hairline track
        canvas.drawCircle(
            cx, cy, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = trackColor
            }
        )

        // Active sweep arc with luminous round caps
        if (clamped > 0.005f) {
            val sweep = 360f * clamped
            // Soft outer halo behind the arc
            canvas.drawArc(
                arcRect, startAngle, sweep, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth * 2.1f
                    strokeCap = Paint.Cap.ROUND
                    color = withAlpha(activeColor, 36)
                }
            )
            canvas.drawArc(
                arcRect, startAngle, sweep, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    color = activeColor
                }
            )
        }
    }

    fun drawProgressBar(
        canvas: Canvas,
        rect: RectF,
        progress: Float,
        isRtl: Boolean,
        trackColor: Int = Color.argb(34, 255, 255, 255),
        activeColor: Int = ACCENT_QURAN_EMERALD,
        secondaryActiveColor: Int = ACCENT_GLANCE_GOLD
    ) {
        val r = rect.height() * 0.5f
        canvas.drawRoundRect(
            rect, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        )
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val fillW = (rect.width() * clamped).coerceAtLeast(rect.height())
            val fillRect = if (isRtl) {
                RectF(rect.right - fillW, rect.top, rect.right, rect.bottom)
            } else {
                RectF(rect.left, rect.top, rect.left + fillW, rect.bottom)
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    fillRect.left, fillRect.top, fillRect.right, fillRect.top,
                    if (isRtl) secondaryActiveColor else activeColor,
                    if (isRtl) activeColor else secondaryActiveColor,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(fillRect, r, r, fillPaint)
        }
    }

    // ── Crisp 5-Prayer Completion Dot Strip ──

    /**
     * Draws 5 crisp prayer dots (Fajr -> Isha).
     * When [isRtl] is true, [anchorX] is the right edge and dots flow leftward; otherwise [anchorX] is left edge.
     * Returns total strip width in pixels.
     */
    fun drawPrayerDotsStrip(
        canvas: Canvas,
        anchorX: Float,
        centerY: Float,
        completedMask: List<Boolean>,
        isRtl: Boolean,
        dotRadius: Float,
        spacing: Float,
        activeColor: Int = ACCENT_GLANCE_GOLD,
        inactiveColor: Int = Color.argb(72, 255, 255, 255),
        density: Float = 2.5f
    ): Float {
        val count = 5
        val step = dotRadius * 2f + spacing
        val totalW = count * (dotRadius * 2f) + (count - 1) * spacing

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(activeColor, 54)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColor
        }
        val hollowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.15f * density
            color = inactiveColor
        }

        for (i in 0 until count) {
            val done = completedMask.getOrElse(i) { false }
            val cx = if (isRtl) {
                anchorX - dotRadius - i * step
            } else {
                anchorX + dotRadius + i * step
            }
            if (done) {
                canvas.drawCircle(cx, centerY, dotRadius * 1.55f, glowPaint)
                canvas.drawCircle(cx, centerY, dotRadius, fillPaint)
            } else {
                canvas.drawCircle(cx, centerY, dotRadius * 0.9f, hollowPaint)
            }
        }
        return totalW
    }

    // ── Crisp Geometric Vector Icons (ZERO Raw Emojis!) ──

    /**
     * Draws a crisp minimalist gold flame/spark vector icon for streaks (replaces raw 🔥 emoji).
     */
    fun drawStreakMark(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        color: Int = ACCENT_GLANCE_GOLD
    ) {
        val half = size * 0.5f
        val path = Path().apply {
            // Refined sculpted teardrop flame silhouette
            moveTo(cx, cy - half)
            cubicTo(
                cx + half * 0.72f, cy - half * 0.20f,
                cx + half * 0.76f, cy + half * 0.52f,
                cx, cy + half
            )
            cubicTo(
                cx - half * 0.76f, cy + half * 0.52f,
                cx - half * 0.72f, cy - half * 0.20f,
                cx, cy - half
            )
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, cy - half, cx, cy + half,
                blend(color, Color.WHITE, 0.28f),
                color,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, paint)

        // Subtle inner luminous core
        val inner = Path().apply {
            val r = half * 0.42f
            moveTo(cx, cy - r * 0.4f)
            cubicTo(cx + r * 0.65f, cy + r * 0.2f, cx + r * 0.55f, cy + r * 0.95f, cx, cy + r * 1.15f)
            cubicTo(cx - r * 0.55f, cy + r * 0.95f, cx - r * 0.65f, cy + r * 0.2f, cx, cy - r * 0.4f)
            close()
        }
        canvas.drawPath(inner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(175, 255, 250, 232)
        })
    }

    /**
     * Draws a crisp minimalist gold crescent vector icon (replaces raw 🌙 emoji in Ramadan tag).
     */
    fun drawCrescentMark(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int = ACCENT_GLANCE_GOLD
    ) {
        val outer = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
        val inner = Path().apply { addCircle(cx + radius * 0.42f, cy - radius * 0.16f, radius * 0.84f, Path.Direction.CW) }
        outer.op(inner, Path.Op.DIFFERENCE)
        canvas.drawPath(outer, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    // ── Bespoke Weather Icon Bitmap Loader (`ic_weather_*`) ──

    @DrawableRes
    fun weatherIconRes(condition: WeatherCondition, isDay: Boolean): Int = when (condition) {
        WeatherCondition.CLEAR -> if (isDay) R.drawable.ic_weather_sun else R.drawable.ic_weather_moon
        WeatherCondition.PARTLY_CLOUDY -> if (isDay) R.drawable.ic_weather_partly else R.drawable.ic_weather_cloud
        WeatherCondition.CLOUDY -> R.drawable.ic_weather_cloud
        WeatherCondition.FOG -> R.drawable.ic_weather_fog
        WeatherCondition.RAIN -> R.drawable.ic_weather_rain
        WeatherCondition.SNOW -> R.drawable.ic_weather_snow
        WeatherCondition.STORM -> R.drawable.ic_weather_storm
    }

    fun drawWeatherIconBitmap(
        context: Context,
        canvas: Canvas,
        condition: WeatherCondition,
        isDay: Boolean,
        dest: RectF
    ) {
        val bmp = ThemeArtworkRenderer.loadCachedBitmap(context, weatherIconRes(condition, isDay)) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bmp, null, dest, paint)
    }

    // ── Internal Geometry & Color Utilities ──

    fun drawHairlineDivider(
        canvas: Canvas,
        left: Float,
        right: Float,
        y: Float,
        density: Float,
        color: Int = Color.argb(30, 255, 255, 255)
    ) {
        canvas.drawLine(
            left, y, right, y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                strokeWidth = 0.85f * density
            }
        )
    }

    fun withAlpha(color: Int, alpha: Int): Int = Color.argb(
        alpha.coerceIn(0, 255),
        Color.red(color),
        Color.green(color),
        Color.blue(color)
    )

    fun blend(c1: Int, c2: Int, ratio: Float): Int {
        val r = ratio.coerceIn(0f, 1f)
        val inv = 1f - r
        return Color.rgb(
            (Color.red(c1) * inv + Color.red(c2) * r).toInt().coerceIn(0, 255),
            (Color.green(c1) * inv + Color.green(c2) * r).toInt().coerceIn(0, 255),
            (Color.blue(c1) * inv + Color.blue(c2) * r).toInt().coerceIn(0, 255)
        )
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dest: RectF, alpha: Int) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val dw = dest.width()
        val dh = dest.height()
        if (bw <= 0f || bh <= 0f || dw <= 0f || dh <= 0f) return
        val srcRatio = bw / bh
        val dstRatio = dw / dh
        val src = if (srcRatio > dstRatio) {
            val scaledW = bh * dstRatio
            val left = ((bw - scaledW) * 0.5f).toInt()
            Rect(left, 0, (left + scaledW).toInt(), bmp.height)
        } else {
            val scaledH = bw / dstRatio
            val top = ((bh - scaledH) * 0.5f).toInt()
            Rect(0, top, bmp.width, (top + scaledH).toInt())
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
        }
        canvas.drawBitmap(bmp, src, dest, paint)
    }
}
