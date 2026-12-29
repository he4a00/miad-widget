package app.miad.countdown.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ThemeQuotes
import java.io.File
import java.io.FileOutputStream

object PosterCardExporter {

    fun sharePosterCard(context: Context, config: MiadConfig) {
        val bitmap = renderPoster(context, config)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "miad_countdown_card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = if (config.isArabic) "مشاركة بطاقة ميعاد" else "Share Miad Card"
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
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
        val phase = ThemeArtworkRenderer.currentDayPhase()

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

        canvas.drawText(titleText, cx, 540f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 46f
            color = palette.secondaryText
            textAlign = Paint.Align.CENTER
        })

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
        canvas.drawText(hmText, cx, 1140f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = medium
            textSize = 40f
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        })

        val dhikr = ThemeQuotes.getDailyDhikr(context, config, snapshot)
        val quote = CountdownCalculator.applyNumeralStyle(dhikr.text(config.isArabic), config.numeralStyle)
        val source = dhikr.source(config.isArabic)
        drawMultilineCentered(
            canvas, quote, cx, 1300f, 880f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 38f
                color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 238)
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(source, cx, 1440f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 28f
            color = accent
            textAlign = Paint.Align.CENTER
        })

        canvas.drawText(
            "$dateText  ·  ${CountdownCalculator.smartProgressLabel(config, snapshot)}",
            cx, 1660f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 32f
                color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 200)
                textAlign = Paint.Align.CENTER
            }
        )

        canvas.drawText(
            if (config.isArabic) "ميعاد" else "MIAD",
            cx, 1780f,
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
        val bitmap = renderWeatherPoster(context, countdownConfig, weatherConfig, report)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "miad_weather_card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = if (countdownConfig.isArabic) "مشاركة بطاقة الطقس" else "Share Weather Card"
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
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
        val phase = ThemeArtworkRenderer.currentDayPhase()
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
        canvas.drawText(advice, cx, 1290f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 34f
            color = ThemeArtworkRenderer.withAlpha(palette.primaryText, 230)
            textAlign = Paint.Align.CENTER
        })

        val meta = if (isArabic) {
            "الرطوبة ${CountdownCalculator.applyNumeralStyle("${report.humidity}%", effective.numeralStyle)}  ·  الرياح ${CountdownCalculator.applyNumeralStyle("${report.windKmh.toInt()}", effective.numeralStyle)} كم/س  ·  AQI ${CountdownCalculator.applyNumeralStyle("${report.aqiUs}", effective.numeralStyle)}"
        } else {
            "Humidity ${report.humidity}%  ·  Wind ${report.windKmh.toInt()} km/h  ·  AQI ${report.aqiUs}"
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

    fun shareDhikrPosterCard(
        context: Context,
        config: MiadConfig,
        dhikr: app.miad.countdown.data.DhikrItem
    ) {
        val bitmap = renderDhikrPoster(context, config, dhikr)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "miad_dhikr_card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val title = if (config.isArabic) "مشاركة بطاقة ذكر" else "Share Dhikr Card"
        context.startActivity(Intent.createChooser(shareIntent, title))
    }

    private fun renderDhikrPoster(
        context: Context,
        config: MiadConfig,
        dhikr: app.miad.countdown.data.DhikrItem
    ): Bitmap {
        val w = 1080
        val h = 1920
        val d = 3.0f
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val phase = ThemeArtworkRenderer.currentDayPhase()

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT

        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, phase
        )
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), topColor, palette.bgBottom, Shader.TileMode.CLAMP)
        })
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(context, canvas, rect, config, palette, accent, 0.5f, d)

        val cx = w / 2f
        val mainPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 62f
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        drawMultilineCentered(canvas, dhikr.text(config.isArabic), cx, 860f, 860f, mainPaint)

        canvas.drawText(
            dhikr.source(config.isArabic),
            cx, 1220f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 36f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )

        canvas.drawText(
            if (config.isArabic) "ميعاد · أذكار" else "MIAD · ADHKAR",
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

    fun shareAyahPosterCard(
        context: Context,
        config: MiadConfig,
        ayah: app.miad.countdown.data.QuranAyah
    ) {
        val bitmap = renderAyahPoster(context, config, ayah)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "miad_ayah_card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val title = if (config.isArabic) "مشاركة بطاقة آية" else "Share Ayah Card"
        context.startActivity(Intent.createChooser(shareIntent, title))
    }

    fun shareHadithPosterCard(
        context: Context,
        config: MiadConfig,
        hadith: app.miad.countdown.data.HadithItem,
        chapterName: String? = null
    ) {
        val isAr = config.isArabic
        val ref = hadith.reference(isAr, chapterName)
        val mainText = if (isAr) hadith.shortPreviewAr(420) else hadith.shortPreviewEn(420)
        val subText = if (isAr) {
            hadith.shortPreviewEn(180).ifBlank { ref }
        } else {
            hadith.narratorEn.ifBlank { ref }
        }
        val synthetic = app.miad.countdown.data.QuranAyah(
            id = "hadith_${hadith.id}",
            textAr = mainText,
            surahAr = ref,
            surahEn = hadith.reference(false, chapterName),
            ayahNumber = hadith.numberInBook,
            tafsirAr = subText,
            tafsirEn = subText
        )
        val bitmap = renderAyahPoster(context, config, synthetic)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "miad_hadith_card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val title = if (isAr) "مشاركة بطاقة حديث" else "Share Hadith Card"
        context.startActivity(Intent.createChooser(shareIntent, title))
    }

    private fun renderAyahPoster(
        context: Context,
        config: MiadConfig,
        ayah: app.miad.countdown.data.QuranAyah
    ): Bitmap {
        val w = 1080
        val h = 1920
        val d = 3.0f
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val palette = config.theme.resolvePalette(context)
        val accent = config.customAccentArgb ?: palette.defaultAccent
        val phase = ThemeArtworkRenderer.currentDayPhase()

        val bold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT
        val regular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT

        val topColor = ThemeArtworkRenderer.applyDaylightTint(
            palette.bgTop, palette.isLight, config.daylightAdaptive, phase
        )
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), topColor, palette.bgBottom, Shader.TileMode.CLAMP)
        })
        ThemeArtworkRenderer.drawSurfaceFinish(canvas, rect, config.surfaceFinish, palette, accent, d)
        ThemeArtworkRenderer.drawLivingMotif(context, canvas, rect, config, palette, accent, 0.5f, d)

        val cx = w / 2f
        canvas.drawText(
            if (config.isArabic) "آيَةُ الْيَوْمِ" else "AYAH OF THE DAY",
            cx, 620f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 32f
                color = accent
                letterSpacing = 0.12f
                textAlign = Paint.Align.CENTER
            }
        )

        val ayahPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold
            textSize = 60f
            color = palette.primaryText
            textAlign = Paint.Align.CENTER
        }
        drawMultilineCentered(canvas, "﴿ ${ayah.textAr} ﴾", cx, 760f, 880f, ayahPaint)

        canvas.drawText(
            ayah.reference(config.isArabic),
            cx, 1140f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = medium
                textSize = 36f
                color = accent
                textAlign = Paint.Align.CENTER
            }
        )

        val tafsirPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 34f
            color = palette.secondaryText
            textAlign = Paint.Align.CENTER
        }
        drawMultilineCentered(canvas, ayah.tafsir(config.isArabic), cx, 1250f, 840f, tafsirPaint)

        canvas.drawText(
            if (config.isArabic) "ميعاد · آية وتدبّر" else "MIAD · DAILY AYAH",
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

    fun shareMonthlyReflectionCard(
        context: Context,
        config: MiadConfig,
        activeDays30: Int,
        streakDays: Int,
        tasbihTotal: Int
    ) {
        val bitmap = renderMonthlyReflectionPoster(context, config, activeDays30, streakDays, tasbihTotal)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "miad_monthly_reflection.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val title = if (config.isArabic) "مشاركة ملخّص الشهر" else "Share Monthly Reflection"
        context.startActivity(Intent.createChooser(shareIntent, title))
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
        val phase = ThemeArtworkRenderer.currentDayPhase()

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
                cell.isGraceUsed -> android.graphics.Color.parseColor("#88FBBF24")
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

        val dir = File(context.cacheDir, "shared_posters").apply { mkdirs() }
        val file = File(dir, "miad_streak_${snapshot.track.id}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = if (isAr) "مشاركة بطاقة الإنجاز" else "Share Progress Card"
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }

    private fun drawMultilineCentered(
        canvas: Canvas,
        text: String,
        cx: Float,
        startY: Float,
        maxWidth: Float,
        paint: TextPaint
    ) {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val test = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(test) <= maxWidth) {
                current = test
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = word
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        val lineH = paint.textSize * 1.48f
        lines.forEachIndexed { idx, line ->
            canvas.drawText(line, cx, startY + idx * lineH, paint)
        }
    }
}
