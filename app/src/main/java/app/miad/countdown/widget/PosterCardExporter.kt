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

        val quote = CountdownCalculator.applyNumeralStyle(
            ThemeQuotes.getDailyLine(config, snapshot),
            config.numeralStyle
        )
        canvas.drawText(quote, cx, 1340f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regular
            textSize = 38f
            color = ThemeArtworkRenderer.withAlpha(palette.secondaryText, 230)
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
}
