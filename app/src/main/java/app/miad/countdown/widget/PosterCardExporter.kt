package app.miad.countdown.widget

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.HijriCalendarHelper
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PrayerRepository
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
    val ruleColor: Int,
    val isLight: Boolean = false
) {
    OBSIDIAN(
        id = "obsidian",
        labelAr = "أوبسيديان",
        labelEn = "Obsidian",
        bgColor = Color.parseColor("#0D1016"),
        primaryColor = Color.parseColor("#F5F3EE"),
        secondaryColor = Color.parseColor("#9AA3B2"),
        accentColor = Color.parseColor("#D4B475"),
        ruleColor = Color.parseColor("#38D4B475"),
        isLight = false
    ),
    IVORY(
        id = "ivory",
        labelAr = "عاجي",
        labelEn = "Ivory",
        bgColor = Color.parseColor("#FAF7F2"),
        primaryColor = Color.parseColor("#181A1F"),
        secondaryColor = Color.parseColor("#5C606A"),
        accentColor = Color.parseColor("#9C7B45"),
        ruleColor = Color.parseColor("#339C7B45"),
        isLight = true
    ),
    SAND(
        id = "sand",
        labelAr = "رملي",
        labelEn = "Sand",
        bgColor = Color.parseColor("#EFE8DC"),
        primaryColor = Color.parseColor("#231D16"),
        secondaryColor = Color.parseColor("#6A5E50"),
        accentColor = Color.parseColor("#8E6538"),
        ruleColor = Color.parseColor("#388E6538"),
        isLight = true
    ),
    EMERALD(
        id = "emerald",
        labelAr = "زمردي",
        labelEn = "Emerald",
        bgColor = Color.parseColor("#081B16"),
        primaryColor = Color.parseColor("#F3F7F5"),
        secondaryColor = Color.parseColor("#9CB8AE"),
        accentColor = Color.parseColor("#D8BC7E"),
        ruleColor = Color.parseColor("#3AD8BC7E"),
        isLight = false
    ),
    ROYAL_NAVY(
        id = "royal_navy",
        labelAr = "كحلي",
        labelEn = "Navy",
        bgColor = Color.parseColor("#0A1326"),
        primaryColor = Color.parseColor("#F4F7FC"),
        secondaryColor = Color.parseColor("#9BA9C4"),
        accentColor = Color.parseColor("#DEC080"),
        ruleColor = Color.parseColor("#3ADEC080"),
        isLight = false
    ),
    ROSE_PARCHMENT(
        id = "rose_parchment",
        labelAr = "وردي",
        labelEn = "Rose",
        bgColor = Color.parseColor("#F6ECE8"),
        primaryColor = Color.parseColor("#2B1C1A"),
        secondaryColor = Color.parseColor("#755A56"),
        accentColor = Color.parseColor("#9E5E59"),
        ruleColor = Color.parseColor("#369E5E59"),
        isLight = true
    ),
    CHARCOAL(
        id = "charcoal",
        labelAr = "فحمي",
        labelEn = "Charcoal",
        bgColor = Color.parseColor("#18191D"),
        primaryColor = Color.parseColor("#F4F4F5"),
        secondaryColor = Color.parseColor("#A1A1AA"),
        accentColor = Color.parseColor("#D6C39A"),
        ruleColor = Color.parseColor("#36D6C39A"),
        isLight = false
    );

    companion object {
        fun fromId(id: String?): ShareCardStyle = entries.firstOrNull { it.id == id } ?: OBSIDIAN
    }
}

enum class ShareCardBackgroundMode(val id: String, val labelAr: String, val labelEn: String) {
    SOLID("solid", "لون هادئ", "Solid"),
    GRADIENT("gradient", "تدرّج", "Gradient"),
    SCENIC("scenic", "لوحة فنية", "Scenic"),
    CUSTOM_PHOTO("photo", "صورة", "Photo");

    companion object {
        fun fromId(id: String?): ShareCardBackgroundMode = entries.firstOrNull { it.id == id } ?: SOLID
    }
}

enum class ShareCardGradient(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val topColor: Int,
    val midColor: Int,
    val bottomColor: Int
) {
    MIDNIGHT_GOLD("midnight_gold", "ليل ذهبي", "Midnight Gold", Color.parseColor("#0A0F1E"), Color.parseColor("#17182B"), Color.parseColor("#2A2116")),
    DEEP_EMERALD("deep_emerald", "زمرد عميق", "Deep Emerald", Color.parseColor("#051713"), Color.parseColor("#0D2B23"), Color.parseColor("#163D31")),
    DUSK_INDIGO("dusk_indigo", "شفق نيلي", "Dusk Indigo", Color.parseColor("#0D1026"), Color.parseColor("#1E1B42"), Color.parseColor("#34224A")),
    WARM_AMBER("warm_amber", "عنبر دافئ", "Warm Amber", Color.parseColor("#1C120B"), Color.parseColor("#322012"), Color.parseColor("#4B301B"));

    companion object {
        fun fromId(id: String?): ShareCardGradient = entries.firstOrNull { it.id == id } ?: MIDNIGHT_GOLD
    }
}

enum class ShareCardScenicArt(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val drawableRes: Int
) {
    QURAN_LANTERN("quran_lantern", "فانوس", "Lantern", R.drawable.art_quran_hub),
    PRAYER_FAJR("prayer_fajr", "الفجر", "Fajr", R.drawable.art_prayer_fajr),
    PRAYER_MAGHRIB("prayer_maghrib", "المغرب", "Maghrib", R.drawable.art_prayer_maghrib),
    PRAYER_ISHA("prayer_isha", "العشاء", "Isha", R.drawable.art_prayer_isha),
    ADHKAR_MORNING("adhkar_morning", "الصباح", "Morning", R.drawable.art_adhkar_morning),
    ADHKAR_SLEEP("adhkar_sleep", "السكون", "Starlit", R.drawable.art_adhkar_sleep),
    WEATHER_RAIN("weather_rain", "المطر", "Rain", R.drawable.art_weather_rain),
    WEATHER_SUNSET("weather_sunset", "الغروب", "Sunset", R.drawable.art_weather_sunset);

    companion object {
        fun fromId(id: String?): ShareCardScenicArt = entries.firstOrNull { it.id == id } ?: QURAN_LANTERN
    }
}

enum class ShareCardFontFamily(val id: String, val labelAr: String, val labelEn: String) {
    IBM_PLEX("ibm_plex", "IBM Plex عصري", "IBM Plex"),
    AMIRI("amiri", "أميري كلاسيكي", "Amiri Classic");

    companion object {
        fun fromId(id: String?): ShareCardFontFamily = entries.firstOrNull { it.id == id } ?: IBM_PLEX
    }
}

enum class ShareCardFontSize(val id: String, val labelAr: String, val labelEn: String, val multiplier: Float) {
    SMALL("small", "صغير", "S", 0.86f),
    MEDIUM("medium", "متوسط", "M", 1.0f),
    LARGE("large", "كبير", "L", 1.18f);

    companion object {
        fun fromId(id: String?): ShareCardFontSize = entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class ShareCardFontWeight(val id: String, val labelAr: String, val labelEn: String) {
    REGULAR("regular", "عادي", "Regular"),
    MEDIUM("medium", "متوسط", "Medium"),
    BOLD("bold", "عريض", "Bold");

    companion object {
        fun fromId(id: String?): ShareCardFontWeight = entries.firstOrNull { it.id == id } ?: BOLD
    }
}

enum class ShareCardLineSpacing(val id: String, val labelAr: String, val labelEn: String, val multiplier: Float) {
    COMPACT("compact", "متقارب", "Compact", 1.24f),
    BALANCED("balanced", "متوازن", "Balanced", 1.44f),
    AIRY("airy", "مريح", "Airy", 1.70f);

    companion object {
        fun fromId(id: String?): ShareCardLineSpacing = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class ShareCardAlignment(val id: String, val labelAr: String, val labelEn: String) {
    CENTER("center", "توسيط", "Center"),
    RIGHT("right", "محاذاة يمين", "Right");

    companion object {
        fun fromId(id: String?): ShareCardAlignment = entries.firstOrNull { it.id == id } ?: CENTER
    }
}

enum class ShareCardFrameStyle(val id: String, val labelAr: String, val labelEn: String) {
    BORDERLESS("borderless", "بلا إطار", "None"),
    HAIRLINE("hairline", "إطار ناعم", "Hairline"),
    DOUBLE_ARCH("double_arch", "قوس مزدوج", "Arch"),
    ARTISTIC_GOLD("artistic", "زخرفة فنية", "Artistic");

    companion object {
        fun fromId(id: String?): ShareCardFrameStyle = entries.firstOrNull { it.id == id } ?: HAIRLINE
    }
}

enum class ShareCardAccent(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val colorInt: Int?
) {
    AUTO("auto", "تلقائي", "Auto", null),
    GOLD("gold", "ذهبي", "Gold", Color.parseColor("#D4B475")),
    EMERALD("emerald", "زمردي", "Emerald", Color.parseColor("#4FC29A")),
    SILVER("silver", "فضي", "Silver", Color.parseColor("#CBD5E1")),
    ROSE("rose", "وردي", "Rose", Color.parseColor("#E09198")),
    SKY("sky", "سماوي", "Sky", Color.parseColor("#7CC4FA"));

    companion object {
        fun fromId(id: String?): ShareCardAccent = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class ShareCardOptions(
    val style: ShareCardStyle = ShareCardStyle.OBSIDIAN,
    val aspect: ShareCardAspect = ShareCardAspect.POST_4_5,
    val bgMode: ShareCardBackgroundMode = ShareCardBackgroundMode.SOLID,
    val gradient: ShareCardGradient = ShareCardGradient.MIDNIGHT_GOLD,
    val scenicArt: ShareCardScenicArt = ShareCardScenicArt.QURAN_LANTERN,
    val customPhotoUri: String? = null,
    val backdropDim: Float = 0.48f,
    val backdropBlur: Float = 0.14f,
    val fontFamily: ShareCardFontFamily = ShareCardFontFamily.IBM_PLEX,
    val fontSize: ShareCardFontSize = ShareCardFontSize.MEDIUM,
    val fontWeight: ShareCardFontWeight = ShareCardFontWeight.BOLD,
    val lineSpacing: ShareCardLineSpacing = ShareCardLineSpacing.BALANCED,
    val alignment: ShareCardAlignment = ShareCardAlignment.CENTER,
    val frameStyle: ShareCardFrameStyle = ShareCardFrameStyle.HAIRLINE,
    val accent: ShareCardAccent = ShareCardAccent.AUTO,
    val showLogo: Boolean = true,
    val showEyebrow: Boolean = true,
    val showReference: Boolean = true,
    val showFootnote: Boolean = true,
    val showHijriDate: Boolean = false
)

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

    fun openEditorialPreview(
        fileName: String,
        chooserTitle: String,
        eyebrow: String,
        bodyText: String,
        reference: String,
        footnote: String?,
        footerBrand: String,
        isArabic: Boolean,
        bodyFontSize: Float = 50f
    ) {
        _previewRequest.value = ShareCardPreviewRequest(
            fileName = fileName,
            chooserTitle = chooserTitle,
            eyebrow = eyebrow,
            bodyText = bodyText,
            reference = reference,
            footnote = footnote,
            footerBrand = footerBrand,
            bodyFontSize = bodyFontSize,
            isArabic = isArabic
        )
    }

    private val exportScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val PREF_FILE = "miad_personalization_prefs"
    private const val KEY_SHARE_STYLE = "share_card_style"
    private const val KEY_SHARE_ARTISTIC_FRAME = "share_card_artistic_frame"
    private const val KEY_SHARE_ASPECT = "share_card_aspect"
    private const val KEY_SHARE_BG_MODE = "share_card_bg_mode"
    private const val KEY_SHARE_GRADIENT = "share_card_gradient"
    private const val KEY_SHARE_SCENIC = "share_card_scenic"
    private const val KEY_SHARE_DIM = "share_card_dim"
    private const val KEY_SHARE_BLUR = "share_card_blur"
    private const val KEY_SHARE_FONT_FAMILY = "share_card_font_family"
    private const val KEY_SHARE_FONT_SIZE = "share_card_font_size"
    private const val KEY_SHARE_FONT_WEIGHT = "share_card_font_weight"
    private const val KEY_SHARE_LINE_SPACING = "share_card_line_spacing"
    private const val KEY_SHARE_ALIGNMENT = "share_card_alignment"
    private const val KEY_SHARE_FRAME_STYLE = "share_card_frame_style"
    private const val KEY_SHARE_ACCENT = "share_card_accent"
    private const val KEY_SHARE_SHOW_LOGO = "share_card_show_logo"
    private const val KEY_SHARE_SHOW_EYEBROW = "share_card_show_eyebrow"
    private const val KEY_SHARE_SHOW_REF = "share_card_show_ref"
    private const val KEY_SHARE_SHOW_FOOTNOTE = "share_card_show_footnote"
    private const val KEY_SHARE_SHOW_HIJRI = "share_card_show_hijri"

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

    fun readShareOptions(context: Context): ShareCardOptions {
        val prefs = context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val savedFrame = prefs.getString(KEY_SHARE_FRAME_STYLE, null)
        val frameStyle = if (savedFrame != null) {
            ShareCardFrameStyle.fromId(savedFrame)
        } else if (prefs.getBoolean(KEY_SHARE_ARTISTIC_FRAME, false)) {
            ShareCardFrameStyle.ARTISTIC_GOLD
        } else {
            ShareCardFrameStyle.HAIRLINE
        }
        val bgMode = ShareCardBackgroundMode.fromId(prefs.getString(KEY_SHARE_BG_MODE, ShareCardBackgroundMode.SOLID.id))
        return ShareCardOptions(
            style = ShareCardStyle.fromId(prefs.getString(KEY_SHARE_STYLE, ShareCardStyle.OBSIDIAN.id)),
            aspect = ShareCardAspect.fromId(prefs.getString(KEY_SHARE_ASPECT, ShareCardAspect.POST_4_5.id)),
            bgMode = if (bgMode == ShareCardBackgroundMode.CUSTOM_PHOTO) ShareCardBackgroundMode.SOLID else bgMode,
            gradient = ShareCardGradient.fromId(prefs.getString(KEY_SHARE_GRADIENT, ShareCardGradient.MIDNIGHT_GOLD.id)),
            scenicArt = ShareCardScenicArt.fromId(prefs.getString(KEY_SHARE_SCENIC, ShareCardScenicArt.QURAN_LANTERN.id)),
            customPhotoUri = null,
            backdropDim = prefs.getFloat(KEY_SHARE_DIM, 0.48f).coerceIn(0.10f, 0.85f),
            backdropBlur = prefs.getFloat(KEY_SHARE_BLUR, 0.14f).coerceIn(0f, 1f),
            fontFamily = ShareCardFontFamily.fromId(prefs.getString(KEY_SHARE_FONT_FAMILY, ShareCardFontFamily.IBM_PLEX.id)),
            fontSize = ShareCardFontSize.fromId(prefs.getString(KEY_SHARE_FONT_SIZE, ShareCardFontSize.MEDIUM.id)),
            fontWeight = ShareCardFontWeight.fromId(prefs.getString(KEY_SHARE_FONT_WEIGHT, ShareCardFontWeight.BOLD.id)),
            lineSpacing = ShareCardLineSpacing.fromId(prefs.getString(KEY_SHARE_LINE_SPACING, ShareCardLineSpacing.BALANCED.id)),
            alignment = ShareCardAlignment.fromId(prefs.getString(KEY_SHARE_ALIGNMENT, ShareCardAlignment.CENTER.id)),
            frameStyle = frameStyle,
            accent = ShareCardAccent.fromId(prefs.getString(KEY_SHARE_ACCENT, ShareCardAccent.AUTO.id)),
            showLogo = prefs.getBoolean(KEY_SHARE_SHOW_LOGO, true),
            showEyebrow = prefs.getBoolean(KEY_SHARE_SHOW_EYEBROW, true),
            showReference = prefs.getBoolean(KEY_SHARE_SHOW_REF, true),
            showFootnote = prefs.getBoolean(KEY_SHARE_SHOW_FOOTNOTE, true),
            showHijriDate = prefs.getBoolean(KEY_SHARE_SHOW_HIJRI, false)
        )
    }

    fun saveShareOptions(context: Context, options: ShareCardOptions) {
        val persistedBg = if (options.bgMode == ShareCardBackgroundMode.CUSTOM_PHOTO) {
            ShareCardBackgroundMode.SOLID.id
        } else {
            options.bgMode.id
        }
        context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SHARE_STYLE, options.style.id)
            .putString(KEY_SHARE_ASPECT, options.aspect.id)
            .putString(KEY_SHARE_BG_MODE, persistedBg)
            .putString(KEY_SHARE_GRADIENT, options.gradient.id)
            .putString(KEY_SHARE_SCENIC, options.scenicArt.id)
            .putFloat(KEY_SHARE_DIM, options.backdropDim)
            .putFloat(KEY_SHARE_BLUR, options.backdropBlur)
            .putString(KEY_SHARE_FONT_FAMILY, options.fontFamily.id)
            .putString(KEY_SHARE_FONT_SIZE, options.fontSize.id)
            .putString(KEY_SHARE_FONT_WEIGHT, options.fontWeight.id)
            .putString(KEY_SHARE_LINE_SPACING, options.lineSpacing.id)
            .putString(KEY_SHARE_ALIGNMENT, options.alignment.id)
            .putString(KEY_SHARE_FRAME_STYLE, options.frameStyle.id)
            .putBoolean(KEY_SHARE_ARTISTIC_FRAME, options.frameStyle == ShareCardFrameStyle.ARTISTIC_GOLD)
            .putString(KEY_SHARE_ACCENT, options.accent.id)
            .putBoolean(KEY_SHARE_SHOW_LOGO, options.showLogo)
            .putBoolean(KEY_SHARE_SHOW_EYEBROW, options.showEyebrow)
            .putBoolean(KEY_SHARE_SHOW_REF, options.showReference)
            .putBoolean(KEY_SHARE_SHOW_FOOTNOTE, options.showFootnote)
            .putBoolean(KEY_SHARE_SHOW_HIJRI, options.showHijriDate)
            .apply()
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
     * Rich editorial card renderer shared by Ayah, Hadith, and Dhikr.
     * Supports 7 palettes, 4 gradients, 8 Nano Banana scenic backdrops, custom photos
     * with adjustable blur & dim scrim, IBM Plex Sans Arabic & Amiri Classic fonts,
     * 4 frame styles, custom accent colors, element toggles, and Hijri date stamp.
     */
    fun renderMinimalEditorialCard(
        context: Context,
        options: ShareCardOptions,
        eyebrow: String,
        bodyText: String,
        reference: String,
        footnote: String?,
        footerBrand: String,
        bodyFontSize: Float = 54f,
        isArabic: Boolean = true
    ): Bitmap {
        val aspect = options.aspect
        val w = aspect.widthPx
        val h = aspect.heightPx
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = w / 2f

        val plexBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
        val plexMedium = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_medium) ?: Typeface.DEFAULT
        val plexRegular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT
        val amiriBold = ResourcesCompat.getFont(context, R.font.amiri_bold) ?: plexBold
        val amiriRegular = ResourcesCompat.getFont(context, R.font.amiri_regular) ?: plexRegular

        val bodyTypeface = when (options.fontFamily) {
            ShareCardFontFamily.IBM_PLEX -> when (options.fontWeight) {
                ShareCardFontWeight.REGULAR -> plexRegular
                ShareCardFontWeight.MEDIUM -> plexMedium
                ShareCardFontWeight.BOLD -> plexBold
            }
            ShareCardFontFamily.AMIRI -> when (options.fontWeight) {
                ShareCardFontWeight.REGULAR -> amiriRegular
                ShareCardFontWeight.MEDIUM -> amiriRegular
                ShareCardFontWeight.BOLD -> amiriBold
            }
        }
        val uiTypeface = if (options.fontFamily == ShareCardFontFamily.AMIRI) amiriRegular else plexMedium
        val noteTypeface = if (options.fontFamily == ShareCardFontFamily.AMIRI) amiriRegular else plexRegular

        val isDarkCanvas = when (options.bgMode) {
            ShareCardBackgroundMode.SOLID -> !options.style.isLight
            ShareCardBackgroundMode.GRADIENT,
            ShareCardBackgroundMode.SCENIC,
            ShareCardBackgroundMode.CUSTOM_PHOTO -> true
        }

        val primaryColor = if (options.bgMode == ShareCardBackgroundMode.SOLID) {
            options.style.primaryColor
        } else {
            Color.parseColor("#F7F4EE")
        }
        val secondaryColor = if (options.bgMode == ShareCardBackgroundMode.SOLID) {
            options.style.secondaryColor
        } else {
            Color.parseColor("#D4DCE8")
        }
        val baseAccent = if (options.bgMode == ShareCardBackgroundMode.SOLID) {
            options.style.accentColor
        } else {
            Color.parseColor("#E4C584")
        }
        val accentColor = options.accent.colorInt?.let { chosen ->
            if (!isDarkCanvas) darkenForLightCanvas(chosen) else chosen
        } ?: baseAccent
        val ruleColor = ThemeArtworkRenderer.withAlpha(accentColor, if (isDarkCanvas) 76 else 64)

        // 1. Draw Background
        when (options.bgMode) {
            ShareCardBackgroundMode.SOLID -> {
                canvas.drawColor(options.style.bgColor)
            }
            ShareCardBackgroundMode.GRADIENT -> {
                val g = options.gradient
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w * 0.35f, h.toFloat(),
                        intArrayOf(g.topColor, g.midColor, g.bottomColor),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            ShareCardBackgroundMode.SCENIC -> {
                canvas.drawColor(Color.parseColor("#0B0F18"))
                val artBmp = ThemeArtworkRenderer.loadCachedBitmap(context, options.scenicArt.drawableRes)
                if (artBmp != null) {
                    drawCenterCroppedBlurred(canvas, artBmp, w, h, options.backdropBlur)
                }
                drawBackdropScrim(canvas, w, h, options.backdropDim)
            }
            ShareCardBackgroundMode.CUSTOM_PHOTO -> {
                canvas.drawColor(Color.parseColor("#0B0F18"))
                val photoBmp = options.customPhotoUri?.let { loadCustomPhotoBitmap(context, it, w, h) }
                if (photoBmp != null) {
                    drawCenterCroppedBlurred(canvas, photoBmp, w, h, options.backdropBlur)
                    photoBmp.recycle()
                } else {
                    val fallback = ThemeArtworkRenderer.loadCachedBitmap(context, options.scenicArt.drawableRes)
                    if (fallback != null) drawCenterCroppedBlurred(canvas, fallback, w, h, options.backdropBlur)
                }
                drawBackdropScrim(canvas, w, h, options.backdropDim)
            }
        }

        // 2. Draw Frame
        drawShareFrame(canvas, context, w, h, options.frameStyle, isDarkCanvas, accentColor, ruleColor, options.bgMode)

        // 3. Typography metrics & layout
        val maxW = 840f
        val compactScale = if (aspect == ShareCardAspect.SQUARE_1_1) 0.88f else 1f
        val amiriOpticalBoost = if (options.fontFamily == ShareCardFontFamily.AMIRI) 1.12f else 1.0f
        val adaptiveBodySize = (when {
            bodyText.length > 360 -> (bodyFontSize - 16f).coerceAtLeast(34f)
            bodyText.length > 220 -> (bodyFontSize - 10f).coerceAtLeast(38f)
            bodyText.length > 130 -> (bodyFontSize - 4f).coerceAtLeast(44f)
            else -> bodyFontSize
        }) * compactScale * options.fontSize.multiplier * amiriOpticalBoost

        val isRightAlign = options.alignment == ShareCardAlignment.RIGHT
        val staticAlign = if (isRightAlign) {
            if (isArabic) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE
        } else {
            Layout.Alignment.ALIGN_CENTER
        }
        val paintAlign = if (isRightAlign) Paint.Align.RIGHT else Paint.Align.CENTER
        val anchorX = if (isRightAlign) cx + maxW / 2f else cx

        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = plexMedium
            textSize = 26f
            color = accentColor
            letterSpacing = 0.14f
            textAlign = paintAlign
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyTypeface
            textSize = adaptiveBodySize
            color = primaryColor
            if (options.bgMode == ShareCardBackgroundMode.SCENIC || options.bgMode == ShareCardBackgroundMode.CUSTOM_PHOTO) {
                setShadowLayer(8f, 0f, 3f, Color.argb(115, 0, 0, 0))
            }
        }
        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = uiTypeface
            textSize = 31f
            color = accentColor
        }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = noteTypeface
            textSize = 27f
            color = secondaryColor
        }

        val bodyMaxLines = when (aspect) {
            ShareCardAspect.SQUARE_1_1 -> 8
            ShareCardAspect.POST_4_5 -> 10
            ShareCardAspect.STORY_9_16 -> 14
        }
        val bodyLayout = buildAlignedLayout(
            text = bodyText,
            maxWidth = maxW,
            paint = bodyPaint,
            alignment = staticAlign,
            lineSpacingMult = options.lineSpacing.multiplier,
            maxLines = bodyMaxLines
        )
        val refLayout = if (options.showReference && reference.isNotBlank()) {
            buildAlignedLayout(
                text = reference,
                maxWidth = maxW,
                paint = refPaint,
                alignment = staticAlign,
                lineSpacingMult = 1.32f,
                maxLines = 2
            )
        } else null
        val noteLayout = if (options.showFootnote && !footnote.isNullOrBlank()) {
            buildAlignedLayout(
                text = footnote.trim(),
                maxWidth = if (isRightAlign) maxW else maxW - 40f,
                paint = notePaint,
                alignment = staticAlign,
                lineSpacingMult = 1.38f,
                maxLines = if (aspect == ShareCardAspect.SQUARE_1_1) 3 else 4
            )
        } else null

        // Optional Hijri date stamp at top
        if (options.showHijriDate) {
            val hijriOffset = runCatching { PrayerRepository.getInstance(context).readConfig().hijriOffsetDays }.getOrDefault(0)
            val hijriText = if (isArabic) {
                HijriCalendarHelper.formatHijriAr(System.currentTimeMillis(), hijriOffset)
            } else {
                HijriCalendarHelper.formatHijriEn(System.currentTimeMillis(), hijriOffset)
            }
            canvas.drawText(
                hijriText,
                cx,
                114f,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = plexRegular
                    textSize = 23f
                    color = ThemeArtworkRenderer.withAlpha(secondaryColor, 200)
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // Vertically center editorial stack
        val showEyebrow = options.showEyebrow && eyebrow.isNotBlank()
        val eyebrowH = if (showEyebrow) 42f else 0f
        val gapAfterEyebrow = if (showEyebrow) (if (aspect == ShareCardAspect.SQUARE_1_1) 30f else 44f) else 0f
        val hasBottomMeta = refLayout != null || noteLayout != null
        val ruleGap = if (hasBottomMeta) (if (aspect == ShareCardAspect.SQUARE_1_1) 28f else 40f) else 0f
        val ruleAfterGap = if (hasBottomMeta) 34f else 0f
        val gapAfterRef = if (refLayout != null && noteLayout != null) 22f else 0f
        val totalBlockH = eyebrowH + gapAfterEyebrow + bodyLayout.height + ruleGap + ruleAfterGap + (refLayout?.height ?: 0) + gapAfterRef + (noteLayout?.height ?: 0)

        val usableTop = if (options.showHijriDate) 148f else 115f
        val usableBottom = if (options.showLogo) (h - 220f) else (h - 115f)
        var cursorY = (usableTop + ((usableBottom - usableTop - totalBlockH).coerceAtLeast(0f) / 2f))

        // Eyebrow
        if (showEyebrow) {
            canvas.drawText(eyebrow, anchorX, cursorY + 26f, eyebrowPaint)
            cursorY += eyebrowH + gapAfterEyebrow
        }

        // Main body
        canvas.save()
        canvas.translate(cx - maxW / 2f, cursorY)
        bodyLayout.draw(canvas)
        canvas.restore()
        cursorY += bodyLayout.height + ruleGap

        // Minimalist short accent hairline divider
        if (hasBottomMeta) {
            val ruleLen = 96f
            val ruleStartX = if (isRightAlign) (cx + maxW / 2f - ruleLen) else (cx - ruleLen / 2f)
            val ruleEndX = if (isRightAlign) (cx + maxW / 2f) else (cx + ruleLen / 2f)
            canvas.drawLine(
                ruleStartX, cursorY, ruleEndX, cursorY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    strokeWidth = 3f
                    strokeCap = Paint.Cap.ROUND
                }
            )
            cursorY += ruleAfterGap
        }

        // Reference
        if (refLayout != null) {
            canvas.save()
            canvas.translate(cx - maxW / 2f, cursorY)
            refLayout.draw(canvas)
            canvas.restore()
            cursorY += refLayout.height + gapAfterRef
        }

        // Optional tafsir / narrator note
        if (noteLayout != null) {
            val noteWidth = if (isRightAlign) maxW else maxW - 40f
            canvas.save()
            canvas.translate(cx - noteWidth / 2f, cursorY)
            noteLayout.draw(canvas)
            canvas.restore()
        }

        // Quiet editorial app logo + brand mark at bottom
        if (options.showLogo) {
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
                    val clipPath = Path().apply {
                        addOval(logoRect, Path.Direction.CW)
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
                            color = ruleColor
                        }
                    )
                }
            }
            canvas.drawText(
                footerBrand,
                cx, h - 98f,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = plexMedium
                    textSize = 24f
                    color = ThemeArtworkRenderer.withAlpha(secondaryColor, 195)
                    letterSpacing = 0.14f
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        return bitmap
    }

    private fun darkenForLightCanvas(colorInt: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(colorInt, hsv)
        hsv[2] = (hsv[2] * 0.68f).coerceAtMost(0.58f)
        hsv[1] = (hsv[1] * 1.15f).coerceAtMost(0.85f)
        return Color.HSVToColor(hsv)
    }

    private fun drawCenterCroppedBlurred(canvas: Canvas, src: Bitmap, dstW: Int, dstH: Int, blurAmount: Float) {
        val srcRatio = src.width.toFloat() / src.height.toFloat().coerceAtLeast(1f)
        val dstRatio = dstW.toFloat() / dstH.toFloat()
        val cropRect = if (srcRatio > dstRatio) {
            val newW = (src.height * dstRatio).toInt().coerceAtMost(src.width)
            val left = (src.width - newW) / 2
            Rect(left, 0, left + newW, src.height)
        } else {
            val newH = (src.width / dstRatio).toInt().coerceAtMost(src.height)
            val top = (src.height - newH) / 2
            Rect(0, top, src.width, top + newH)
        }
        val dstRect = RectF(0f, 0f, dstW.toFloat(), dstH.toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (blurAmount <= 0.03f) {
            canvas.drawBitmap(src, cropRect, dstRect, paint)
            return
        }

        // Fast, silky 2-pass bilinear downscale/upscale bokeh blur (zero RenderScript dependency)
        val scaleDown = (1f - blurAmount.coerceIn(0f, 1f) * 0.91f).coerceIn(0.05f, 0.35f)
        val smallW = (dstW * scaleDown).toInt().coerceIn(28, 260)
        val smallH = (dstH * scaleDown).toInt().coerceIn(28, 360)
        val pass1 = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        Canvas(pass1).drawBitmap(src, cropRect, RectF(0f, 0f, smallW.toFloat(), smallH.toFloat()), paint)

        val midW = (smallW * 0.65f).toInt().coerceAtLeast(20)
        val midH = (smallH * 0.65f).toInt().coerceAtLeast(20)
        val pass2 = Bitmap.createBitmap(midW, midH, Bitmap.Config.ARGB_8888)
        Canvas(pass2).drawBitmap(pass1, null, RectF(0f, 0f, midW.toFloat(), midH.toFloat()), paint)
        pass1.recycle()

        canvas.drawBitmap(pass2, null, dstRect, paint)
        pass2.recycle()
    }

    private fun drawBackdropScrim(canvas: Canvas, w: Int, h: Int, dimAmount: Float) {
        val d = dimAmount.coerceIn(0.10f, 0.85f)
        val edgeAlpha = ((d + 0.14f).coerceAtMost(0.92f) * 255).toInt()
        val midAlpha = (d * 255).toInt()
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    Color.argb(edgeAlpha, 7, 10, 18),
                    Color.argb(midAlpha, 7, 10, 18),
                    Color.argb(edgeAlpha, 7, 10, 18)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrimPaint)
    }

    private fun loadCustomPhotoBitmap(context: Context, uriString: String, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var inSample = 1
            while (bounds.outWidth / inSample > reqW * 2 || bounds.outHeight / inSample > reqH * 2) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    private fun drawShareFrame(
        canvas: Canvas,
        context: Context,
        w: Int,
        h: Int,
        frameStyle: ShareCardFrameStyle,
        isDarkCanvas: Boolean,
        accentColor: Int,
        ruleColor: Int,
        bgMode: ShareCardBackgroundMode
    ) {
        when (frameStyle) {
            ShareCardFrameStyle.BORDERLESS -> Unit
            ShareCardFrameStyle.HAIRLINE -> {
                canvas.drawRoundRect(
                    RectF(54f, 54f, w - 54f, h - 54f),
                    36f, 36f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.style = Paint.Style.STROKE
                        strokeWidth = 2.2f
                        color = ruleColor
                    }
                )
            }
            ShareCardFrameStyle.DOUBLE_ARCH -> {
                val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 2.2f
                    color = ThemeArtworkRenderer.withAlpha(accentColor, 115)
                }
                val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 1.6f
                    color = ThemeArtworkRenderer.withAlpha(accentColor, 72)
                }
                // Outer quiet hairline
                canvas.drawRoundRect(RectF(44f, 44f, w - 44f, h - 44f), 32f, 32f, innerStroke)

                // Inner architectural Islamic arch
                val left = 64f
                val right = w - 64f
                val bottom = h - 64f
                val topApex = 68f
                val archShoulderY = 210f
                val archPath = Path().apply {
                    moveTo(left, bottom - 28f)
                    lineTo(left, archShoulderY)
                    quadTo(left, topApex + 24f, w / 2f, topApex)
                    quadTo(right, topApex + 24f, right, archShoulderY)
                    lineTo(right, bottom - 28f)
                    quadTo(right, bottom, right - 28f, bottom)
                    lineTo(left + 28f, bottom)
                    quadTo(left, bottom, left, bottom - 28f)
                    close()
                }
                canvas.drawPath(archPath, outerStroke)

                // Delicate diamond finial at the arch apex
                val d = 9f
                val finial = Path().apply {
                    moveTo(w / 2f, topApex - d)
                    lineTo(w / 2f + d, topApex)
                    lineTo(w / 2f, topApex + d)
                    lineTo(w / 2f - d, topApex)
                    close()
                }
                canvas.drawPath(finial, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.FILL
                    color = ThemeArtworkRenderer.withAlpha(accentColor, 195)
                })
            }
            ShareCardFrameStyle.ARTISTIC_GOLD -> {
                val frameRes = if (isDarkCanvas) R.drawable.art_share_frame_dark else R.drawable.art_share_frame_light
                val frameBmp = ThemeArtworkRenderer.loadCachedBitmap(context, frameRes)
                if (frameBmp != null) {
                    val frameAlpha = when {
                        bgMode == ShareCardBackgroundMode.SCENIC || bgMode == ShareCardBackgroundMode.CUSTOM_PHOTO -> 95
                        bgMode == ShareCardBackgroundMode.GRADIENT -> 115
                        !isDarkCanvas -> 195
                        else -> 235
                    }
                    canvas.drawBitmap(
                        frameBmp,
                        null,
                        RectF(0f, 0f, w.toFloat(), h.toFloat()),
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = frameAlpha }
                    )
                }
            }
        }
    }

    private fun buildAlignedLayout(
        text: String,
        maxWidth: Float,
        paint: TextPaint,
        alignment: Layout.Alignment,
        lineSpacingMult: Float,
        maxLines: Int
    ): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, maxWidth.toInt().coerceAtLeast(100))
            .setAlignment(alignment)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    fun buildShareCopyText(request: ShareCardPreviewRequest, options: ShareCardOptions): String {
        return buildString {
            if (options.showEyebrow && request.eyebrow.isNotBlank()) {
                append(request.eyebrow).append("\n\n")
            }
            append(request.bodyText)
            if (options.showReference && request.reference.isNotBlank()) {
                append("\n\n— ").append(request.reference)
            }
            if (options.showFootnote && !request.footnote.isNullOrBlank()) {
                append("\n\n").append(request.footnote.trim())
            }
            if (options.showLogo && request.footerBrand.isNotBlank()) {
                append("\n\n").append(request.footerBrand)
            }
        }
    }

    fun exportEditorialCardNow(
        context: Context,
        request: ShareCardPreviewRequest,
        options: ShareCardOptions
    ) {
        shareBitmapAsync(context, request.fileName, request.chooserTitle) { ctx ->
            renderMinimalEditorialCard(
                context = ctx,
                options = options,
                eyebrow = request.eyebrow,
                bodyText = request.bodyText,
                reference = request.reference,
                footnote = request.footnote,
                footerBrand = request.footerBrand,
                bodyFontSize = request.bodyFontSize,
                isArabic = request.isArabic
            )
        }
    }

    fun saveEditorialCardToGallery(
        context: Context,
        request: ShareCardPreviewRequest,
        options: ShareCardOptions,
        onResult: (Boolean) -> Unit
    ) {
        val appCtx = context.applicationContext
        exportScope.launch {
            val saved = runCatching {
                val bitmap = renderMinimalEditorialCard(
                    context = appCtx,
                    options = options,
                    eyebrow = request.eyebrow,
                    bodyText = request.bodyText,
                    reference = request.reference,
                    footnote = request.footnote,
                    footerBrand = request.footerBrand,
                    bodyFontSize = request.bodyFontSize,
                    isArabic = request.isArabic
                )
                val stamp = System.currentTimeMillis()
                val baseName = request.fileName.removeSuffix(".png")
                val displayName = "${baseName}_$stamp.png"
                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Miad")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = appCtx.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                        true
                    } else false
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Miad").apply { mkdirs() }
                    val file = File(dir, displayName)
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    true
                }
                bitmap.recycle()
                ok
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                onResult(saved)
            }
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
