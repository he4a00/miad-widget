package app.miad.countdown.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ThemeQuotes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ShareCardStyle(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val bgColor: Int,
    val primaryColor: Int,
    val secondaryColor: Int,
    val accentColor: Int,
    val ruleColor: Int
) {
    IVORY(
        id = "ivory",
        labelAr = "عاجي",
        labelEn = "Ivory",
        bgColor = Color.parseColor("#FAF7F2"),
        primaryColor = Color.parseColor("#181A1F"),
        secondaryColor = Color.parseColor("#5C606A"),
        accentColor = Color.parseColor("#9C7B45"),
        ruleColor = Color.parseColor("#2E9C7B45")
    ),
    OBSIDIAN(
        id = "obsidian",
        labelAr = "أوبسيديان",
        labelEn = "Obsidian",
        bgColor = Color.parseColor("#0D1016"),
        primaryColor = Color.parseColor("#F5F3EE"),
        secondaryColor = Color.parseColor("#9AA3B2"),
        accentColor = Color.parseColor("#D4B475"),
        ruleColor = Color.parseColor("#33D4B475")
    ),
    SAND(
        id = "sand",
        labelAr = "رملي",
        labelEn = "Sand",
        bgColor = Color.parseColor("#EFE8DC"),
        primaryColor = Color.parseColor("#231D16"),
        secondaryColor = Color.parseColor("#6A5E50"),
        accentColor = Color.parseColor("#8E6538"),
        ruleColor = Color.parseColor("#338E6538")
    );

    companion object {
        fun fromId(id: String?): ShareCardStyle = entries.firstOrNull { it.id == id } ?: OBSIDIAN
    }
}

enum class ShareCardAspect(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val widthPx: Int,
    val heightPx: Int
) {
    POST_4_5("4_5", "٤:٥ منشور", "4:5 Post", 1080, 1350),
    STORY_9_16("9_16", "٩:١٦ قصة", "9:16 Story", 1080, 1920),
    SQUARE_1_1("1_1", "١:١ مربع", "1:1 Square", 1080, 1080);

    companion object {
        fun fromId(id: String?): ShareCardAspect = entries.firstOrNull { it.id == id } ?: POST_4_5
    }
}

data class ShareCardPreviewRequest(
    val fileName: String,
    val chooserTitle: String,
    val eyebrow: String,
    val bodyText: String,
    val reference: String,
    val footnote: String?,
    val footerBrand: String,
    val bodyFontSize: Float,
    val isArabic: Boolean
)

object PosterCardExporter {

    private val _previewRequest = kotlinx.coroutines.flow.MutableStateFlow<ShareCardPreviewRequest?>(null)
    val previewRequest: kotlinx.coroutines.flow.StateFlow<ShareCardPreviewRequest?> = _previewRequest

    fun dismissPreview() {
        _previewRequest.value = null
    }

    private val exportScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val PREF_FILE = "miad_personalization_prefs"
    private const val KEY_SHARE_STYLE = "share_card_style"
    private const val KEY_SHARE_ARTISTIC_FRAME = "share_card_artistic_frame"

    fun readShareStyle(context: Context): ShareCardStyle {
        val prefs = context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        return ShareCardStyle.fromId(prefs.getString(KEY_SHARE_STYLE, ShareCardStyle.OBSIDIAN.id))
    }

    fun saveShareStyle(context: Context, style: ShareCardStyle) {
        context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_SHARE_STYLE, style.id).apply()
    }

    fun readShareArtisticFrame(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SHARE_ARTISTIC_FRAME, false)
    }

    fun saveShareArtisticFrame(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHARE_ARTISTIC_FRAME, enabled).apply()
    }

    private fun shareBitmapAsync(
        context: Context,
        fileName: String,
        chooserTitle: String,
        render: (Context) -> Bitmap
    ) {
        val appCtx = context.applicationContext
        exportScope.launch {
            val uri = runCatching {
                val bitmap = render(appCtx)
                val dir = File(appCtx.cacheDir, "shared_cards").apply { mkdirs() }
                val file = File(dir, fileName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bitmap.recycle()
                FileProvider.getUriForFile(appCtx, "${appCtx.packageName}.fileprovider", file)
            }.getOrNull() ?: return@launch

            withContext(Dispatchers.Main) {
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                        if (context !is android.app.Activity) {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(chooser)
                }
            }
        }
    }

    fun sharePosterCard(context: Context, config: MiadConfig) {
        val chooserTitle = if (config.isArabic) "مشاركة بطاقة ميعاد" else "Share Miad Card"
        shareBitmapAsync(context, "miad_countdown_card.png", chooserTitle) { ctx ->
            renderPoster(ctx, config)
        }
    }

    private fun renderPoster(context: Context, config: MiadConfig): Bitmap {
        val w = 1080
        val h = 1920
        val d = 3.0f
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val snapshot = CountdownCalculator.compute(config)
        val weather = app.miad.countdown.data.WeatherRepository.getInstance(context).readCachedWeather()
        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val phase = ThemeArtworkRenderer.currentDayPhase(context = context)

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT
        val regular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT

        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, phase
        )
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                topColor, palette.bgBottom, Shader.TileMode.CLAMP
            )
        })
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(
            context, canvas, rect, config, palette, accent, snapshot.progress, d,
            weather = weather
        )

        val cx = w / 2f
        val weatherLine = if (config.showWeather && weather != null) {
            "  ·  ${weather.compactBadge(config.tempUnit, config.numeralStyle)}"
        } else ""
        val titleText = CountdownCalculator.applyNumeralStyle(
            if (snapshot.isCelebrationActive) config.celebrationMessage else config.title,
            config.numeralStyle
        ) + weatherLine
        val dateText = CountdownCalculator.formatDate(config.targetEpochMillis, config.language, config.numeralStyle)
        val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val hStr = CountdownCalculator.formatDigits(snapshot.hours, 2, config.numeralStyle)
        val mStr = CountdownCalculator.formatDigits(snapshot.minutes, 2, config.numeralStyle)

        drawStaticLayoutCentered(
            canvas, titleText, cx, 490f, 900f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 44f
                color = palette.secondaryText
            },
            maxLines = 2
        )

        canvas.drawText(daysStr, cx, 930f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 310f
            color = palette.primaryText
            letterSpacing = -0.04f
            textAlign = Paint.Align.CENTER
        })

        canvas.drawText(CountdownCalculator.dayUnitLabel(snapshot.days, config.isArabic), cx, 1020f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 52f
            color = accent
            textAlign = Paint.Align.CENTER
        })

        val hmText = if (config.isArabic) "$hStr ساعة  ·  $mStr دقيقة" else "$hStr hrs  ·  $mStr mins"
        canvas.drawText(hmText, cx, 1135f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 40f
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        })

        val dhikr = ThemeQuotes.getDailyDhikr(context, config, snapshot)
        val quote = CountdownCalculator.applyNumeralStyle(dhikr.text(config.isArabic), config.numeralStyle)
        val source = dhikr.source(config.isArabic)
        val quoteBottom = drawStaticLayoutCentered(
            canvas, quote, cx, 1255f, 880f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 36f
                color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 238)
            },
            maxLines = 4
        )
        canvas.drawText(source, cx, (quoteBottom + 44f).coerceAtMost(1590f), TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 28f
            color = accent
            textAlign = Paint.Align.CENTER
        })

        canvas.drawText(
            "$dateText  ·  ${CountdownCalculator.smartProgressLabel(config, snapshot)}",
            cx, 1680f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 32f
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 200)
                textAlign = Paint.Align.CENTER
            }
        )

        canvas.drawText(
            if (config.isArabic) "ميعاد" else "MIAD",
            cx, 1790f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 28f
                color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 120)
                letterSpacing = 0.25f
                textAlign = Paint.Align.CENTER
            }
        )

        return bitmap
    }

    fun shareWeatherPosterCard(
        context: Context,
        countdownConfig: MiadConfig,
        weatherConfig: app.miad.countdown.data.WeatherWidgetConfig,
        report: app.miad.countdown.data.FullWeatherReport
    ) {
        val chooserTitle = if (countdownConfig.isArabic) "مشاركة بطاقة الطقس" else "Share Weather Card"
        shareBitmapAsync(context, "miad_weather_card.png", chooserTitle) { ctx ->
            renderWeatherPoster(ctx, countdownConfig, weatherConfig, report)
        }
    }

    private fun renderWeatherPoster(
        context: Context,
        countdownConfig: MiadConfig,
        weatherConfig: app.miad.countdown.data.WeatherWidgetConfig,
        report: app.miad.countdown.data.FullWeatherReport
    ): Bitmap {
        val w = 1080
        val h = 1920
        val d = 3.0f
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val effective = weatherConfig.effectiveConfig(countdownConfig)
        val palette = effective.theme.resolvePalette(context)
        val accent = effective.customAccentArgb ?: palette.defaultAccent
        val phase = ThemeArtworkRenderer.currentDayPhase(context = context)
        val isArabic = effective.isArabic

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT
        val regular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT

        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, effective.daylightAdaptive, phase
        )
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), topColor, palette.bgBottom, Shader.TileMode.CLAMP)
        })
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, effective.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(
            context, canvas, rect, effective.copy(showWeather = true), palette, accent,
            report.sunProgress(), d, weather = report.toSnapshot()
        )

        val cx = w / 2f
        val iconSize = 180f
        ThemeArtworkRenderer.drawWeatherIcon(
            context, canvas, report.condition, report.isDay,
            RectF(cx - iconSize / 2f, 260f, cx + iconSize / 2f, 260f + iconSize)
        )
        canvas.drawText(report.cityName, cx, 500f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 54f
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        })

        canvas.drawText(
            report.displayTemp(effective.tempUnit, effective.numeralStyle),
            cx, 880f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 300f
                color = palette.primaryText
                letterSpacing = -0.04f
                textAlign = Paint.Align.CENTER
            }
        )

        canvas.drawText(
            "${report.condition.glyph(report.isDay)}  ${report.conditionLabel(isArabic)}",
            cx, 990f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 50f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )

        canvas.drawText(
            report.displayHighLow(effective.tempUnit, effective.numeralStyle, isArabic),
            cx, 1085f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 38f
                color = palette.secondaryText
                textAlign = Paint.Align.CENTER
            }
        )

        val advice = app.miad.countdown.data.WeatherAdvisor.outfitAndMoodLine(report, isArabic)
        drawStaticLayoutCentered(
            canvas, advice, cx, 1225f, 880f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 34f
                color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 230)
            },
            maxLines = 3
        )

        val aqiStr = if (report.aqiUs > 0) {
            CountdownCalculator.applyNumeralStyle("${report.aqiUs}", effective.numeralStyle)
        } else "--"
        val meta = if (isArabic) {
            "الرطوبة ${CountdownCalculator.applyNumeralStyle("${report.humidity}%", effective.numeralStyle)}  ·  الرياح ${CountdownCalculator.applyNumeralStyle("${report.windKmh.toInt()}", effective.numeralStyle)} كم/س  ·  AQI $aqiStr"
        } else {
            "Humidity ${report.humidity}%  ·  Wind ${report.windKmh.toInt()} km/h  ·  AQI $aqiStr"
        }
        canvas.drawText(meta, cx, 1520f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 30f
            color = palette.secondaryText
            textAlign = Paint.Align.CENTER
        })

        canvas.drawText(
            app.miad.countdown.data.WeatherAdvisor.moonPhaseLabel(System.currentTimeMillis(), isArabic),
            cx, 1610f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 30f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )

        canvas.drawText(
            if (isArabic) "طقس ميعاد" else "MIAD WEATHER",
            cx, 1780f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 28f
                color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 120)
                letterSpacing = 0.22f
                textAlign = Paint.Align.CENTER
            }
        )

        return bitmap
    }

    /**
     * Ultra-simple editorial card renderer shared by Ayah, Hadith, and Dhikr.
     * Uses generous breathing room, dynamic StaticLayout flow (zero text collisions),
     * a single hairline divider, and IBM Plex Sans Arabic typography.
     */
    fun renderMinimalEditorialCard(
        context: Context,
        style: ShareCardStyle,
        aspect: ShareCardAspect = ShareCardAspect.POST_4_5,
        eyebrow: String,
        bodyText: String,
        reference: String,
        footnote: String?,
        footerBrand: String,
        bodyFontSize: Float = 54f,
        artisticFrame: Boolean = false
    ): Bitmap {
        val w = aspect.widthPx
        val h = aspect.heightPx
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = w / 2f

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT
        val regular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT

        // Clean matte canvas (or bespoke Nano Banana artistic stationery frame!)
        canvas.drawColor(style.bgColor)
        if (artisticFrame) {
            val frameRes = if (style == ShareCardStyle.OBSIDIAN) R.drawable.art_share_frame_dark else R.drawable.art_share_frame_light
            val frameBmp = ThemeArtworkRenderer.loadCachedBitmap(context, frameRes)
            if (frameBmp != null) {
                val frameAlpha = if (style == ShareCardStyle.SAND) 185 else 245
                canvas.drawBitmap(
                    frameBmp,
                    null,
                    RectF(0f, 0f, w.toFloat(), h.toFloat()),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = frameAlpha }
                )
            }
        } else {
            // Subtle inner hairline frame (barely-there gallery mat)
            canvas.drawRoundRect(
                RectF(56f, 56f, w - 56f, h - 56f),
                36f, 36f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = style.ruleColor
                }
            )
        }

        val maxW = 840f
        val compactScale = if (aspect == ShareCardAspect.SQUARE_1_1) 0.88f else 1f
        val adaptiveBodySize = (when {
            bodyText.length > 360 -> (bodyFontSize - 16f).coerceAtLeast(34f)
            bodyText.length > 220 -> (bodyFontSize - 10f).coerceAtLeast(38f)
            bodyText.length > 130 -> (bodyFontSize - 4f).coerceAtLeast(44f)
            else -> bodyFontSize
        }) * compactScale

        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 26f
            color = style.accentColor
            letterSpacing = 0.16f
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = adaptiveBodySize
            color = style.primaryColor
        }
        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 31f
            color = style.accentColor
        }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 27f
            color = style.secondaryColor
        }

        val bodyMaxLines = when (aspect) {
            ShareCardAspect.SQUARE_1_1 -> 8
            ShareCardAspect.POST_4_5 -> 10
            ShareCardAspect.STORY_9_16 -> 14
        }
        val bodyLayout = buildCenteredLayout(bodyText, maxW, bodyPaint, maxLines = bodyMaxLines)
        val refLayout = buildCenteredLayout(reference, maxW, refPaint, maxLines = 2)
        val noteLayout = if (!footnote.isNullOrBlank()) {
            buildCenteredLayout(footnote.trim(), maxW - 40f, notePaint, maxLines = if (aspect == ShareCardAspect.SQUARE_1_1) 3 else 4)
        } else null

        // Vertically center the entire editorial stack between top & bottom logo clearance
        val eyebrowH = 42f
        val gapAfterEyebrow = if (aspect == ShareCardAspect.SQUARE_1_1) 32f else 46f
        val ruleGap = if (aspect == ShareCardAspect.SQUARE_1_1) 30f else 42f
        val gapAfterRef = if (noteLayout != null) 24f else 0f
        val totalBlockH = eyebrowH + gapAfterEyebrow + bodyLayout.height + ruleGap + 34f + refLayout.height + gapAfterRef + (noteLayout?.height ?: 0)
        val usableTop = 115f
        val usableBottom = h - 220f
        var cursorY = (usableTop + ((usableBottom - usableTop - totalBlockH).coerceAtLeast(0f) / 2f))

        // Eyebrow
        canvas.drawText(eyebrow, cx, cursorY + 26f, eyebrowPaint)
        cursorY += eyebrowH + gapAfterEyebrow

        // Main body
        canvas.save()
        canvas.translate(cx - maxW / 2f, cursorY)
        bodyLayout.draw(canvas)
        canvas.restore()
        cursorY += bodyLayout.height + ruleGap

        // Minimalist short gold hairline divider
        val ruleHalf = 48f
        canvas.drawLine(
            cx - ruleHalf, cursorY, cx + ruleHalf, cursorY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accentColor
                strokeWidth = 3f
                strokeCap = Paint.Cap.ROUND
            }
        )
        cursorY += 34f

        // Reference
        canvas.save()
        canvas.translate(cx - maxW / 2f, cursorY)
        refLayout.draw(canvas)
        canvas.restore()
        cursorY += refLayout.height + gapAfterRef

        // Optional tafsir / narrator note
        if (noteLayout != null) {
            canvas.save()
            canvas.translate(cx - (maxW - 40f) / 2f, cursorY)
            noteLayout.draw(canvas)
            canvas.restore()
        }

        // Quiet editorial app logo + brand mark at bottom
        val logoSize = 54
        val logoTop = (h - 190f).toInt()
        val logoLeft = (cx - logoSize / 2f).toInt()
        runCatching {
            val drawable = androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
                ?: androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
            if (drawable != null) {
                val logoRect = RectF(
                    logoLeft.toFloat(),
                    logoTop.toFloat(),
                    (logoLeft + logoSize).toFloat(),
                    (logoTop + logoSize).toFloat()
                )
                val clipPath = android.graphics.Path().apply {
                    addOval(logoRect, android.graphics.Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(clipPath)
                drawable.setBounds(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
                drawable.draw(canvas)
                canvas.restore()
                canvas.drawOval(
                    logoRect,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.style = Paint.Style.STROKE
                        strokeWidth = 1.8f
                        color = style.ruleColor
                    }
                )
            }
        }
        canvas.drawText(
            footerBrand,
            cx, h - 98f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 24f
                color = ThemeArtworkRenderer.withAlpha(style.secondaryColor, 185)
                letterSpacing = 0.14f
                textAlign = Paint.Align.CENTER
            }
        )

        return bitmap
    }

    fun exportEditorialCardNow(
        context: Context,
        request: ShareCardPreviewRequest,
        style: ShareCardStyle,
        aspect: ShareCardAspect,
        showFootnote: Boolean,
        artisticFrame: Boolean = false
    ) {
        shareBitmapAsync(context, request.fileName, request.chooserTitle) { ctx ->
            renderMinimalEditorialCard(
                context = ctx,
                style = style,
                aspect = aspect,
                eyebrow = request.eyebrow,
                bodyText = request.bodyText,
                reference = request.reference,
                footnote = if (showFootnote) request.footnote else null,
                footerBrand = request.footerBrand,
                bodyFontSize = request.bodyFontSize,
                artisticFrame = artisticFrame
            )
        }
    }

    fun shareDhikrPosterCard(
        context: Context,
        config: MiadConfig,
        dhikr: app.miad.countdown.data.DhikrItem,
        @Suppress("UNUSED_PARAMETER") style: ShareCardStyle = readShareStyle(context)
    ) {
        _previewRequest.value = ShareCardPreviewRequest(
            fileName = "miad_dhikr_card.png",
            chooserTitle = if (config.isArabic) "مشاركة بطاقة ذكر" else "Share Dhikr Card",
            eyebrow = if (config.isArabic) "ذِكْرٌ وَدُعَاءٌ" else "DHIKR & DU'A",
            bodyText = dhikr.text(config.isArabic),
            reference = dhikr.source(config.isArabic),
            footnote = null,
            footerBrand = if (config.isArabic) "ميعاد · أذكار" else "MIAD · ADHKAR",
            bodyFontSize = 56f,
            isArabic = config.isArabic
        )
    }

    fun shareAyahPosterCard(
        context: Context,
        config: MiadConfig,
        ayah: app.miad.countdown.data.QuranAyah,
        @Suppress("UNUSED_PARAMETER") style: ShareCardStyle = readShareStyle(context)
    ) {
        _previewRequest.value = ShareCardPreviewRequest(
            fileName = "miad_ayah_card.png",
            chooserTitle = if (config.isArabic) "مشاركة بطاقة آية" else "Share Ayah Card",
            eyebrow = if (config.isArabic) "آيَةُ الْيَوْمِ" else "AYAH OF THE DAY",
            bodyText = "﴿ ${ayah.textAr} ﴾",
            reference = ayah.reference(config.isArabic),
            footnote = ayah.tafsir(config.isArabic).takeIf { it.isNotBlank() },
            footerBrand = if (config.isArabic) "ميعاد · القرآن الكريم" else "MIAD · QURAN",
            bodyFontSize = 56f,
            isArabic = config.isArabic
        )
    }

    fun shareHadithPosterCard(
        context: Context,
        config: MiadConfig,
        hadith: app.miad.countdown.data.HadithItem,
        chapterName: String? = null,
        @Suppress("UNUSED_PARAMETER") style: ShareCardStyle = readShareStyle(context)
    ) {
        val isAr = config.isArabic
        val ref = hadith.reference(isAr, chapterName)
        val mainText = if (isAr) hadith.shortPreviewAr(420) else hadith.shortPreviewEn(420)
        val subText = if (isAr) null else hadith.narratorEn.takeIf { it.isNotBlank() }
        _previewRequest.value = ShareCardPreviewRequest(
            fileName = "miad_hadith_card.png",
            chooserTitle = if (isAr) "مشاركة بطاقة حديث" else "Share Hadith Card",
            eyebrow = if (isAr) "حَدِيثٌ نَبَوِيٌّ" else "PROPHETIC HADITH",
            bodyText = "« $mainText »",
            reference = ref,
            footnote = subText,
            footerBrand = if (isAr) "ميعاد · حديث شريف" else "MIAD · HADITH",
            bodyFontSize = 48f,
            isArabic = isAr
        )
    }

    fun shareMonthlyReflectionCard(
        context: Context,
        config: MiadConfig,
        activeDays30: Int,
        streakDays: Int,
        tasbihTotal: Int
    ) {
        val title = if (config.isArabic) "مشاركة ملخّص الشهر" else "Share Monthly Reflection"
        shareBitmapAsync(context, "miad_monthly_reflection.png", title) { ctx ->
            renderMonthlyReflectionPoster(ctx, config, activeDays30, streakDays, tasbihTotal)
        }
    }

    private fun renderMonthlyReflectionPoster(
        context: Context,
        config: MiadConfig,
        activeDays30: Int,
        streakDays: Int,
        tasbihTotal: Int
    ): Bitmap {
        val w = 1080
        val h = 1920
        val d = 3.0f
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val phase = ThemeArtworkRenderer.currentDayPhase(context = context)

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT

        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, phase
        )
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), topColor, palette.bgBottom, Shader.TileMode.CLAMP)
        })
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(context, canvas, rect, config, palette, accent, 0.7f, d)

        val cx = w / 2f
        val isAr = config.isArabic
        val daysStr = CountdownCalculator.applyNumeralStyle("$activeDays30 / 30", config.numeralStyle)
        val streakStr = CountdownCalculator.applyNumeralStyle(streakDays.toString(), config.numeralStyle)
        val tasbihStr = CountdownCalculator.applyNumeralStyle(tasbihTotal.toString(), config.numeralStyle)

        canvas.drawText(
            if (isAr) "ملخّص ميعاد الشهري" else "MONTHLY MIAD REFLECTION",
            cx, 520f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 36f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            daysStr,
            cx, 780f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 190f
                color = palette.primaryText
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            if (isAr) "أيام استمرارية في آخر ٣٠ يوماً" else "Active Days in the Last 30 Days",
            cx, 870f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 38f
                color = palette.secondaryText
                textAlign = Paint.Align.CENTER
            }
        )

        val statsLine = if (isAr) {
            "السلسلة: $streakStr أيام   ·   التسبيح: $tasbihStr"
        } else {
            "Streak: $streakStr days   ·   Tasbih: $tasbihStr"
        }
        canvas.drawText(
            statsLine,
            cx, 1080f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 44f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )

        val snapshot = CountdownCalculator.compute(config)
        val remDays = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
        val unit = CountdownCalculator.dayUnitLabel(snapshot.days, isAr)
        canvas.drawText(
            "${config.title} · $remDays $unit",
            cx, 1220f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 36f
                color = palette.primaryText
                textAlign = Paint.Align.CENTER
            }
        )

        canvas.drawText(
            if (isAr) "ميعاد · رفيقك اليومي" else "MIAD · DAILY COMPANION",
            cx, 1780f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 28f
                color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 120)
                letterSpacing = 0.2f
                textAlign = Paint.Align.CENTER
            }
        )
        return bitmap
    }

    fun shareStreakPosterCard(
        context: Context,
        config: MiadConfig,
        snapshot: app.miad.countdown.data.TrackStreakSnapshot,
        metrics: List<Pair<String, String>>
    ) {
        val isAr = config.isArabic
        val chooserTitle = if (isAr) "مشاركة بطاقة الإنجاز" else "Share Progress Card"
        shareBitmapAsync(context, "miad_streak_card.png", chooserTitle) { ctx ->
            renderStreakPoster(ctx, config, snapshot, metrics)
        }
    }

    private fun renderStreakPoster(
        context: Context,
        config: MiadConfig,
        snapshot: app.miad.countdown.data.TrackStreakSnapshot,
        metrics: List<Pair<String, String>>
    ): Bitmap {
        val w = 1080
        val h = 1350
        val d = 3.0f
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val isAr = config.isArabic

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val semibold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) ?: bold
        val regular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT

        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), palette.bgTop, palette.bgBottom, Shader.TileMode.CLAMP)
        })
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(context, canvas, rect, config, palette, accent, 0.5f, d)

        val cx = w / 2f

        // Eyebrow
        canvas.drawText(
            if (isAr) "ميعاد · ${snapshot.track.labelAr}" else "MIAD · ${snapshot.track.labelEn.uppercase()}",
            cx, 170f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = semibold
                textSize = 36f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )

        // Hero Streak number
        val streakNum = CountdownCalculator.applyNumeralStyle(snapshot.currentStreak.toString(), config.numeralStyle)
        canvas.drawText(
            "🔥 $streakNum",
            cx, 400f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                textSize = 188f
                color = palette.primaryText
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            if (isAr) "يوم متواصل · أفضل سلسلة ${CountdownCalculator.applyNumeralStyle(snapshot.bestStreak.toString(), config.numeralStyle)}"
            else "Day Streak · Best ${CountdownCalculator.applyNumeralStyle(snapshot.bestStreak.toString(), config.numeralStyle)}",
            cx, 485f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 38f
                color = palette.secondaryText
                textAlign = Paint.Align.CENTER
            }
        )

        // 30-day mini dots (3 rows x 10)
        val dotSize = 48f
        val dotGap = 18f
        val rowW = 10 * dotSize + 9 * dotGap
        val startX = (w - rowW) / 2f
        val startY = 560f
        snapshot.last30Days.forEachIndexed { idx, cell ->
            val r = idx / 10
            val c = idx % 10
            val x = startX + c * (dotSize + dotGap)
            val y = startY + r * (dotSize + dotGap)
            val dotColor = when {
                cell.completed -> accent
                cell.isGraceUsed -> Color.parseColor("#88FBBF24")
                else -> ThemeArtworkRenderer.withAlpha(palette.primaryText, 32)
            }
            canvas.drawRoundRect(
                RectF(x, y, x + dotSize, y + dotSize),
                12f, 12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
            )
        }

        // 2x2 Metric boxes
        val boxW = 420f
        val boxH = 155f
        val boxGap = 32f
        val gridX = (w - (boxW * 2 + boxGap)) / 2f
        val gridY = 820f
        metrics.take(4).forEachIndexed { idx, (label, value) ->
            val r = idx / 2
            val c = idx % 2
            val x = gridX + c * (boxW + boxGap)
            val y = gridY + r * (boxH + boxGap)
            val cardRect = RectF(x, y, x + boxW, y + boxH)
            canvas.drawRoundRect(
                cardRect, 28f, 28f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 22) }
            )
            canvas.drawText(
                label,
                cardRect.centerX(), y + 58f,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = regular
                    textSize = 30f
                    color = palette.secondaryText
                    textAlign = Paint.Align.CENTER
                }
            )
            canvas.drawText(
                value,
                cardRect.centerX(), y + 118f,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = bold
                    textSize = 44f
                    color = palette.primaryText
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // Brand footer
        canvas.drawText(
            if (isAr) "ميعاد · رفيق يومك" else "Miad · Your Daily Companion",
            cx, h - 76f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = semibold
                textSize = 32f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )

        return bitmap
    }

    private fun buildCenteredLayout(
        text: String,
        maxWidth: Float,
        paint: TextPaint,
        maxLines: Int
    ): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, maxWidth.toInt().coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.42f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun drawStaticLayoutCentered(
        canvas: Canvas,
        text: String,
        cx: Float,
        topY: Float,
        maxWidth: Float,
        paint: TextPaint,
        maxLines: Int = 6
    ): Float {
        val layout = buildCenteredLayout(text, maxWidth, paint, maxLines)
        canvas.save()
        canvas.translate(cx - maxWidth / 2f, topY)
        layout.draw(canvas)
        canvas.restore()
        return topY + layout.height
    }
}
