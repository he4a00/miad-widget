package app.miad.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.DrawableRes
import app.miad.countdown.R
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.ResolvedThemePalette
import app.miad.countdown.data.SurfaceFinish
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.WeatherSnapshot
import app.miad.countdown.data.WidgetTheme
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.sin

object ThemeArtworkRenderer {

    enum class DayPhase { DAWN, DAY, SUNSET, NIGHT }

    enum class CategoryWorld { DEFAULT, WEATHER, PRAYER, QURAN, ADHKAR, HADITH }

    private val bitmapCache = ConcurrentHashMap<Int, Bitmap>()

    fun currentDayPhase(
        nowMillis: Long = System.currentTimeMillis(),
        context: Context? = null
    ): DayPhase {
        if (context != null) {
            try {
                val schedule = app.miad.countdown.data.PrayerEngine.computeForContext(context, nowMillis)
                val fajr = schedule.entryFor(app.miad.countdown.data.PrayerName.FAJR)?.epochMillis
                val sunrise = schedule.entryFor(app.miad.countdown.data.PrayerName.SUNRISE)?.epochMillis
                val maghrib = schedule.entryFor(app.miad.countdown.data.PrayerName.MAGHRIB)?.epochMillis
                val isha = schedule.entryFor(app.miad.countdown.data.PrayerName.ISHA)?.epochMillis
                if (fajr != null && sunrise != null && maghrib != null && isha != null) {
                    return when {
                        nowMillis in fajr until (sunrise + 45L * 60_000L) -> DayPhase.DAWN
                        nowMillis in (sunrise + 45L * 60_000L) until (maghrib - 45L * 60_000L) -> DayPhase.DAY
                        nowMillis in (maghrib - 45L * 60_000L) until isha -> DayPhase.SUNSET
                        else -> DayPhase.NIGHT
                    }
                }
            } catch (_: Exception) {
                // Fall back to clock hours
            }
        }
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..7 -> DayPhase.DAWN
            in 8..16 -> DayPhase.DAY
            in 17..19 -> DayPhase.SUNSET
            else -> DayPhase.NIGHT
        }
    }

    fun isCurrentlyDay(
        nowMillis: Long = System.currentTimeMillis(),
        weather: WeatherSnapshot? = null,
        context: Context? = null
    ): Boolean {
        if (weather != null) return weather.isDay
        if (context != null) {
            val phase = currentDayPhase(nowMillis, context)
            return phase == DayPhase.DAWN || phase == DayPhase.DAY
        }
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return hour in 6..18
    }

    /**
     * Maps the 6 Living Thematic Worlds to their bespoke Nano Banana Day & Night paintings.
     */
    @DrawableRes
    fun paintingResFor(theme: WidgetTheme, isDay: Boolean): Int? = when (theme) {
        WidgetTheme.MOONLIT_NIGHT -> if (isDay) R.drawable.art_moonlit_day else R.drawable.art_moonlit_night
        WidgetTheme.NATURE -> if (isDay) R.drawable.art_nature_day else R.drawable.art_nature_night
        WidgetTheme.TACTICAL -> if (isDay) R.drawable.art_tactical_day else R.drawable.art_tactical_night
        WidgetTheme.JAPANESE_ZEN -> if (isDay) R.drawable.art_zen_day else R.drawable.art_zen_night
        WidgetTheme.DESERT_DUNES -> if (isDay) R.drawable.art_desert_day else R.drawable.art_desert_night
        WidgetTheme.DEEP_OCEAN -> if (isDay) R.drawable.art_ocean_day else R.drawable.art_ocean_night
        else -> null
    }

    /**
     * Intelligent Nano Banana Weather & Sky-Phase Painting Resolver:
     * Selects bespoke atmospheric artwork for Rain, Storm, Snow, Fog, Cloudy,
     * Fajr Dawn, Maghrib Sunset, Sunny Day, and Starlit Clear Night.
     */
    @DrawableRes
    fun weatherPaintingResFor(
        condition: WeatherCondition?,
        phase: DayPhase,
        isDay: Boolean
    ): Int = when (condition) {
        WeatherCondition.STORM -> R.drawable.art_weather_storm
        WeatherCondition.RAIN -> R.drawable.art_weather_rain
        WeatherCondition.SNOW -> R.drawable.art_weather_snow
        WeatherCondition.FOG -> R.drawable.art_weather_fog
        WeatherCondition.CLOUDY -> R.drawable.art_weather_cloudy
        WeatherCondition.PARTLY_CLOUDY -> when {
            phase == DayPhase.DAWN -> R.drawable.art_weather_dawn
            phase == DayPhase.SUNSET -> R.drawable.art_weather_sunset
            isDay -> R.drawable.art_weather_cloudy
            else -> R.drawable.art_weather_clear_night
        }
        WeatherCondition.CLEAR, null -> when (phase) {
            DayPhase.DAWN -> R.drawable.art_weather_dawn
            DayPhase.SUNSET -> R.drawable.art_weather_sunset
            DayPhase.DAY -> R.drawable.art_weather_sunny
            DayPhase.NIGHT -> R.drawable.art_weather_clear_night
        }
    }

    private fun isBrightWeatherPainting(@DrawableRes resId: Int): Boolean =
        resId == R.drawable.art_weather_sunny ||
            resId == R.drawable.art_weather_cloudy ||
            resId == R.drawable.art_weather_fog ||
            resId == R.drawable.art_weather_snow ||
            resId == R.drawable.art_prayer_dhuhr ||
            resId == R.drawable.art_prayer_asr ||
            resId == R.drawable.art_adhkar_morning ||
            resId == R.drawable.art_hadith_hub

    /**
     * Resolves the bespoke Nano Banana living painting for each Category World:
     * - PRAYER: shifts live across Fajr, Dhuhr, Asr, Maghrib, and Isha
     * - QURAN: warm sunlit study & brass mosque lantern
     * - ADHKAR: shifts live across Morning botanical, Evening lantern, and Sleep starlit sky
     * - HADITH: serene Madinah courtyard & emerald dome aura
     * - WEATHER: live weather & sky-phase painting
     */
    @DrawableRes
    fun categoryPaintingResFor(
        context: Context,
        world: CategoryWorld,
        condition: WeatherCondition?,
        phase: DayPhase,
        isDay: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Int? = when (world) {
        CategoryWorld.DEFAULT -> null
        CategoryWorld.WEATHER -> weatherPaintingResFor(condition, phase, isDay)
        CategoryWorld.QURAN -> R.drawable.art_quran_hub
        CategoryWorld.HADITH -> R.drawable.art_hadith_hub
        CategoryWorld.ADHKAR -> {
            val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
            when (hour) {
                in 5..13 -> R.drawable.art_adhkar_morning
                in 14..20 -> R.drawable.art_adhkar_evening
                else -> R.drawable.art_adhkar_sleep
            }
        }
        CategoryWorld.PRAYER -> {
            val activePrayer = runCatching {
                val schedule = app.miad.countdown.data.PrayerEngine.computeForContext(context, nowMillis)
                val fajr = schedule.entryFor(app.miad.countdown.data.PrayerName.FAJR)?.epochMillis ?: 0L
                val dhuhr = schedule.entryFor(app.miad.countdown.data.PrayerName.DHUHR)?.epochMillis ?: 0L
                val asr = schedule.entryFor(app.miad.countdown.data.PrayerName.ASR)?.epochMillis ?: 0L
                val maghrib = schedule.entryFor(app.miad.countdown.data.PrayerName.MAGHRIB)?.epochMillis ?: 0L
                val isha = schedule.entryFor(app.miad.countdown.data.PrayerName.ISHA)?.epochMillis ?: 0L
                when {
                    nowMillis in fajr until dhuhr -> app.miad.countdown.data.PrayerName.FAJR
                    nowMillis in dhuhr until asr -> app.miad.countdown.data.PrayerName.DHUHR
                    nowMillis in asr until maghrib -> app.miad.countdown.data.PrayerName.ASR
                    nowMillis in maghrib until isha -> app.miad.countdown.data.PrayerName.MAGHRIB
                    else -> app.miad.countdown.data.PrayerName.ISHA
                }
            }.getOrNull()
            when (activePrayer) {
                app.miad.countdown.data.PrayerName.FAJR -> R.drawable.art_prayer_fajr
                app.miad.countdown.data.PrayerName.DHUHR -> R.drawable.art_prayer_dhuhr
                app.miad.countdown.data.PrayerName.ASR -> R.drawable.art_prayer_asr
                app.miad.countdown.data.PrayerName.MAGHRIB -> R.drawable.art_prayer_maghrib
                app.miad.countdown.data.PrayerName.ISHA -> R.drawable.art_prayer_isha
                else -> when (phase) {
                    DayPhase.DAWN -> R.drawable.art_prayer_fajr
                    DayPhase.DAY -> R.drawable.art_prayer_dhuhr
                    DayPhase.SUNSET -> R.drawable.art_prayer_maghrib
                    DayPhase.NIGHT -> R.drawable.art_prayer_isha
                }
            }
        }
    }

    fun loadCachedBitmap(context: Context, @DrawableRes resId: Int): Bitmap? {
        bitmapCache[resId]?.let { if (!it.isRecycled) return it }
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(context.resources, resId, opts)
            if (decoded != null) {
                bitmapCache[resId] = decoded
            }
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun drawWeatherIcon(
        context: Context,
        canvas: Canvas,
        condition: WeatherCondition,
        isDay: Boolean,
        dest: RectF
    ) {
        val bmp = loadCachedBitmap(context, condition.iconResId(isDay)) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bmp, null, dest, paint)
    }

    fun applyDaylightTint(
        baseColor: Int,
        isLight: Boolean,
        enabled: Boolean,
        phase: DayPhase,
        weather: WeatherCondition? = null
    ): Int {
        if (!enabled) return baseColor
        val tint = when (weather) {
            WeatherCondition.RAIN -> Color.parseColor("#3B698F")
            WeatherCondition.STORM -> Color.parseColor("#243054")
            WeatherCondition.SNOW -> Color.parseColor("#93C5FD")
            WeatherCondition.FOG -> Color.parseColor("#94A3B8")
            WeatherCondition.CLOUDY -> Color.parseColor("#64748B")
            else -> when (phase) {
                DayPhase.DAWN -> Color.parseColor("#F59E84")
                DayPhase.DAY -> Color.parseColor("#FBBF24")
                DayPhase.SUNSET -> Color.parseColor("#F97316")
                DayPhase.NIGHT -> Color.parseColor("#1D2E5E")
            }
        }
        val strength = when (weather) {
            WeatherCondition.RAIN, WeatherCondition.STORM -> if (isLight) 0.14f else 0.22f
            else -> if (isLight) 0.10f else 0.16f
        }
        return blend(baseColor, tint, strength)
    }

    fun drawSurfaceFinish(
        canvas: Canvas,
        rect: RectF,
        finish: SurfaceFinish,
        palette: ResolvedThemePalette,
        accent: Int,
        d: Float
    ) {
        when (finish) {
            SurfaceFinish.MATTE -> Unit
            SurfaceFinish.FROSTED_GLASS -> {
                val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, rect.width() * 0.55f, rect.height() * 0.72f,
                        Color.argb(if (palette.isLight) 66 else 26, 255, 255, 255),
                        Color.argb(0, 255, 255, 255),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, sheen)
            }
            SurfaceFinish.SOFT_GLOW -> {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    val cx = rect.width() * 0.25f
                    val cy = rect.height() * 0.20f
                    val r = rect.width().coerceAtLeast(rect.height()) * 0.78f
                    shader = RadialGradient(
                        cx, cy, r,
                        intArrayOf(
                            withAlpha(accent, if (palette.isLight) 40 else 58),
                            withAlpha(accent, 0)
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, glow)
            }
            SurfaceFinish.DOT_GRID -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(palette.primaryText, if (palette.isLight) 20 else 24)
                }
                val step = 16f * d
                var y = step
                while (y < rect.height()) {
                    var x = step
                    while (x < rect.width()) {
                        canvas.drawCircle(x, y, 0.9f * d, dotPaint)
                        x += step
                    }
                    y += step
                }
            }
        }
    }

    /**
     * Renders bespoke Nano Banana Day/Night/Weather scenic paintings with intelligent
     * live-weather blending, smart auto-scrim for razor-sharp typography, and rich
     * animated atmospheric weather effects (sunbeams, rain + glass droplets, storm lightning,
     * volumetric clouds, fog, snow, and starlight).
     */
    fun drawLivingMotif(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        progress: Float,
        d: Float,
        animPhase: Float = 0f,
        nowMillis: Long = System.currentTimeMillis(),
        weather: WeatherSnapshot? = null,
        preferWeatherArtwork: Boolean = false,
        categoryWorld: CategoryWorld = CategoryWorld.DEFAULT
    ) {
        val effectiveWeather = weather ?: runCatching {
            app.miad.countdown.data.WeatherRepository.getInstance(context).readCachedWeather()
        }.getOrNull()
        val phase = currentDayPhase(nowMillis, context)
        val isDayNow = if (config.daylightAdaptive) {
            isCurrentlyDay(nowMillis, effectiveWeather, context)
        } else {
            palette.isLight
        }

        // 1. Custom User Photo Backdrop (takes priority over theme painting when set)
        val persRepo = app.miad.countdown.data.PersonalizationRepository.getInstance(context)
        val persConfig = persRepo.readConfig()
        val customBmp = if (persConfig.hasCustomBackdrop) {
            persRepo.loadCustomBackdropBitmap(persConfig.customBackdropSoftBlur)
        } else null

        if (customBmp != null) {
            val artAlpha = (config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
            drawCenterCrop(canvas, customBmp, rect, artAlpha)
            val scrimBase = if (palette.isLight) Color.parseColor("#F5F1E8") else Color.parseColor("#080A12")
            val scrimAlpha = (persConfig.customBackdropScrim.coerceIn(0.10f, 0.85f) * 255).toInt()
            canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(scrimBase, scrimAlpha) })
        } else if (config.artVisibility > 0.02f) {
            val opacityFactor = config.artVisibility.coerceIn(0f, 1f) * config.glassOpacity.coerceIn(0.45f, 1f)
            val weatherRes = weatherPaintingResFor(effectiveWeather?.condition, phase, isDayNow)
            val effectiveWorld = when {
                preferWeatherArtwork -> CategoryWorld.WEATHER
                config.perCategoryWorlds && categoryWorld != CategoryWorld.DEFAULT -> categoryWorld
                else -> CategoryWorld.DEFAULT
            }
            val categoryRes = if (effectiveWorld != CategoryWorld.DEFAULT) {
                categoryPaintingResFor(context, effectiveWorld, effectiveWeather?.condition, phase, isDayNow, nowMillis)
            } else null
            val themeRes = paintingResFor(config.theme, isDayNow)

            var drewBrightSky = false
            if (categoryRes != null) {
                // Dedicated Category World painting (Weather, Prayer 5-times, Quran, Adhkar, Hadith)
                val cBmp = loadCachedBitmap(context, categoryRes)
                if (cBmp != null) {
                    drawCenterCrop(canvas, cBmp, rect, (opacityFactor * 255).toInt())
                    drewBrightSky = isBrightWeatherPainting(categoryRes)
                }
            } else {
                // Theme World painting first
                if (themeRes != null) {
                    val tBmp = loadCachedBitmap(context, themeRes)
                    if (tBmp != null) {
                        drawCenterCrop(canvas, tBmp, rect, (opacityFactor * 255).toInt())
                    }
                }
                // Intelligent live weather & sky-phase atmospheric cross-blend (never double-layer night moon art!)
                if (config.daylightAdaptive) {
                    val blendWeight = when (effectiveWeather?.condition) {
                        WeatherCondition.RAIN, WeatherCondition.STORM, WeatherCondition.SNOW -> if (themeRes != null) 0.45f else 0.34f
                        WeatherCondition.FOG, WeatherCondition.CLOUDY -> if (themeRes != null) 0.30f else 0.26f
                        WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY -> when (phase) {
                            DayPhase.DAWN, DayPhase.SUNSET -> if (themeRes != null) 0.30f else 0.28f
                            DayPhase.DAY -> if (themeRes != null) 0.24f else 0.22f
                            DayPhase.NIGHT -> if (themeRes != null) 0f else 0.24f
                        }
                        null -> if (phase == DayPhase.DAWN || phase == DayPhase.SUNSET) 0.24f else 0f
                    }
                    if (blendWeight > 0.01f) {
                        val wBmp = loadCachedBitmap(context, weatherRes)
                        if (wBmp != null) {
                            drawCenterCrop(canvas, wBmp, rect, (opacityFactor * blendWeight * 255).toInt())
                            if (blendWeight >= 0.30f && isBrightWeatherPainting(weatherRes)) {
                                drewBrightSky = true
                            }
                        }
                    }
                }
            }

            // 2. Smart cinematic auto-scrim so typography stays crisp & effortless to read
            val useLightScrim = palette.isLight && isDayNow && effectiveWeather?.condition != WeatherCondition.STORM &&
                effectiveWeather?.condition != WeatherCondition.RAIN
            val scrimColor = if (useLightScrim) {
                Color.parseColor("#F5F1E8")
            } else {
                Color.parseColor("#080B14")
            }
            val boostForBright = if (!useLightScrim && drewBrightSky) 28 else 0
            val scrimTopAlpha = ((if (useLightScrim) 132 else 142) + boostForBright).coerceAtMost(215)
            val scrimMidAlpha = ((if (useLightScrim) 96 else 104) + boostForBright).coerceAtMost(195)
            val scrimBotAlpha = ((if (useLightScrim) 146 else 164) + boostForBright).coerceAtMost(225)

            canvas.drawRect(
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, rect.top, 0f, rect.bottom,
                        intArrayOf(
                            withAlpha(scrimColor, scrimTopAlpha),
                            withAlpha(scrimColor, scrimMidAlpha),
                            withAlpha(scrimColor, scrimBotAlpha)
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
        }

        // 3. Subtle living ambient sparkles/fireflies for atmospheric depth
        if (animPhase > 0f && (!isDayNow || config.theme == WidgetTheme.NATURE)) {
            drawAmbientParticles(canvas, rect, accent, palette, d, animPhase)
        }

        // 4. Rich live weather atmosphere effects (sunbeams, rain + droplets, storm lightning, clouds, fog, snow, stars)
        if ((config.showWeather || config.daylightAdaptive || preferWeatherArtwork) && effectiveWeather != null) {
            drawWeatherAtmosphere(canvas, rect, effectiveWeather, phase, palette, d, animPhase)
        }
    }

    /**
     * Signature Gallery / Magazine Split surface for Home Screen widgets:
     * - Clean matte base across the card tinted by live sky/weather phase
     * - Nano Banana Weather or Theme painting occupies ~56% on one side completely unobstructed
     * - Silky multi-stop horizontal gradient dissolve melts the painting seamlessly into
     *   the pure matte editorial typography panel
     * - Live procedural weather atmosphere overlay (raindrops, sunbeams, snow, lightning)
     */
    fun drawGallerySplitSurface(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: MiadConfig,
        palette: ResolvedThemePalette,
        accent: Int,
        artOnLeft: Boolean,
        d: Float,
        weather: WeatherSnapshot? = null,
        nowMillis: Long = System.currentTimeMillis(),
        preferWeatherArtwork: Boolean = false
    ) {
        val effectiveWeather = weather ?: runCatching {
            app.miad.countdown.data.WeatherRepository.getInstance(context).readCachedWeather()
        }.getOrNull()
        val alphaInt = (config.glassOpacity.coerceIn(0.45f, 1f) * 255).toInt()
        val phase = currentDayPhase(nowMillis, context)
        val topColor = applyDaylightTint(
            palette.bgTop,
            palette.isLight,
            config.daylightAdaptive,
            phase,
            effectiveWeather?.condition
        )
        val matteBase = palette.bgBottom

        // 1. Clean matte editorial base
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, rect.height(),
                    withAlpha(topColor, alphaInt),
                    withAlpha(matteBase, alphaInt),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2. Custom User Photo Backdrop (spans full widget cleanly with blur + contrast scrim)
        val persRepo = app.miad.countdown.data.PersonalizationRepository.getInstance(context)
        val persConfig = persRepo.readConfig()
        val customBmp = if (persConfig.hasCustomBackdrop) {
            persRepo.loadCustomBackdropBitmap(persConfig.customBackdropSoftBlur)
        } else null

        if (customBmp != null) {
            drawCenterCrop(canvas, customBmp, rect, alphaInt)
            val scrimBase = if (palette.isLight) Color.parseColor("#F5F1E8") else Color.parseColor("#080A12")
            val scrimAlpha = (persConfig.customBackdropScrim.coerceIn(0.10f, 0.85f) * alphaInt).toInt()
            canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(scrimBase, scrimAlpha) })
        } else {
            // 2b. Unobstructed Nano Banana Painting on one side
            val isDayNow = if (config.daylightAdaptive) isCurrentlyDay(nowMillis, effectiveWeather, context) else palette.isLight
            val weatherRes = weatherPaintingResFor(effectiveWeather?.condition, phase, isDayNow)
            val themeRes = paintingResFor(config.theme, isDayNow)
            val primaryArtRes = if (preferWeatherArtwork) weatherRes else (themeRes ?: if (config.daylightAdaptive) weatherRes else null)

            if (primaryArtRes != null && config.artVisibility > 0.02f) {
                val bmp = loadCachedBitmap(context, primaryArtRes)
                if (bmp != null) {
                    val artAlpha = (config.artVisibility.coerceIn(0f, 1f) * (alphaInt / 255f) * 255).toInt()
                    val artWidth = rect.width() * 0.58f
                    val artRect = if (artOnLeft) {
                        RectF(rect.left, rect.top, rect.left + artWidth, rect.bottom)
                    } else {
                        RectF(rect.right - artWidth, rect.top, rect.right, rect.bottom)
                    }
                    drawCenterCrop(canvas, bmp, artRect, artAlpha)

                    // Intelligent weather overlay blend on non-weather themes during dramatic weather
                    if (!preferWeatherArtwork && themeRes != null && config.daylightAdaptive && effectiveWeather != null) {
                        val blendW = when (effectiveWeather.condition) {
                            WeatherCondition.RAIN, WeatherCondition.STORM, WeatherCondition.SNOW -> 0.45f
                            WeatherCondition.FOG, WeatherCondition.CLOUDY -> 0.28f
                            WeatherCondition.CLEAR -> if (phase == DayPhase.DAWN || phase == DayPhase.SUNSET) 0.30f else 0f
                            else -> 0f
                        }
                        if (blendW > 0.01f) {
                            loadCachedBitmap(context, weatherRes)?.let { wBmp ->
                                drawCenterCrop(canvas, wBmp, artRect, (artAlpha * blendW).toInt())
                            }
                        }
                    }

                    // 3. Soft-edge horizontal gradient dissolve into matte typography panel
                    val solidMatte = withAlpha(matteBase, alphaInt)
                    val clearMatte = withAlpha(matteBase, 0)
                    val midMatte = withAlpha(matteBase, (alphaInt * 0.68f).toInt())
                    val dissolveShader = if (artOnLeft) {
                        LinearGradient(
                            rect.left + rect.width() * 0.24f, 0f,
                            rect.left + rect.width() * 0.59f, 0f,
                            intArrayOf(clearMatte, midMatte, solidMatte),
                            floatArrayOf(0f, 0.58f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    } else {
                        LinearGradient(
                            rect.right - rect.width() * 0.24f, 0f,
                            rect.right - rect.width() * 0.59f, 0f,
                            intArrayOf(clearMatte, midMatte, solidMatte),
                            floatArrayOf(0f, 0.58f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = dissolveShader })
                }
            } else {
                // Subtle atmospheric aura on the art side for non-painting matte themes
                val cx = if (artOnLeft) rect.width() * 0.16f else rect.width() * 0.84f
                canvas.drawRect(
                    rect,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            cx, rect.centerY(), rect.width() * 0.45f,
                            intArrayOf(withAlpha(accent, if (palette.isLight) 32 else 40), withAlpha(accent, 0)),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                )
            }
        }

        // 4. Live Weather Atmosphere FX on Gallery Split widgets too!
        if ((config.showWeather || config.daylightAdaptive || preferWeatherArtwork) && effectiveWeather != null) {
            drawWeatherAtmosphere(canvas, rect, effectiveWeather, phase, palette, d, animPhase = 0.25f)
        }

        // 5. Optional subtle finish sheen (excluding noisy dots over art)
        if (config.surfaceFinish == SurfaceFinish.FROSTED_GLASS) {
            drawSurfaceFinish(canvas, rect, SurfaceFinish.FROSTED_GLASS, palette, accent, d)
        }
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dest: RectF, alpha: Int) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val dw = dest.width()
        val dh = dest.height()
        val srcRatio = bw / bh
        val dstRatio = dw / dh

        val src = if (srcRatio > dstRatio) {
            val scaledW = bh * dstRatio
            val left = ((bw - scaledW) / 2f).toInt()
            Rect(left, 0, (left + scaledW).toInt(), bmp.height)
        } else {
            val scaledH = bw / dstRatio
            val top = ((bh - scaledH) / 2f).toInt()
            Rect(0, top, bmp.width, (top + scaledH).toInt())
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
        }
        canvas.drawBitmap(bmp, src, dest, paint)
    }

    private fun drawAmbientParticles(
        canvas: Canvas,
        rect: RectF,
        accent: Int,
        palette: ResolvedThemePalette,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val pts = listOf(
            0.14f to 0.22f, 0.32f to 0.16f, 0.68f to 0.24f,
            0.84f to 0.32f, 0.22f to 0.72f, 0.76f to 0.68f,
            0.48f to 0.14f, 0.56f to 0.78f
        )
        pts.forEachIndexed { idx, (px, py) ->
            val pulse = 0.35f + 0.65f * sin(animPhase * 2f * PI + idx * 1.1).toFloat()
            val driftY = sin(animPhase * 2f * PI + idx * 0.7).toFloat() * 6f * d
            paint.color = withAlpha(
                if (idx % 2 == 0) accent else palette.primaryText,
                (pulse * 125).toInt()
            )
            canvas.drawCircle(w * px, h * py + driftY, (1.1f + (idx % 2) * 0.7f) * d, paint)
        }
    }

    private fun drawWeatherAtmosphere(
        canvas: Canvas,
        rect: RectF,
        weather: WeatherSnapshot,
        phase: DayPhase,
        palette: ResolvedThemePalette,
        d: Float,
        animPhase: Float
    ) {
        val w = rect.width()
        val h = rect.height()
        when (weather.condition) {
            WeatherCondition.CLEAR -> {
                if (weather.isDay) {
                    // Warm solar radial bloom + gentle diagonal golden sunbeams
                    val sunX = w * 0.86f
                    val sunY = h * 0.12f
                    val bloomR = w.coerceAtLeast(h) * 0.58f
                    val coreColor = when (phase) {
                        DayPhase.DAWN -> Color.parseColor("#FDBA74")
                        DayPhase.SUNSET -> Color.parseColor("#FB923C")
                        else -> Color.parseColor("#FDE68A")
                    }
                    val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            sunX, sunY, bloomR,
                            intArrayOf(
                                withAlpha(coreColor, if (palette.isLight) 85 else 72),
                                withAlpha(coreColor, if (palette.isLight) 28 else 22),
                                withAlpha(coreColor, 0)
                            ),
                            floatArrayOf(0f, 0.42f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, bloomPaint)

                    // Subtle diagonal sunbeams
                    val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        strokeCap = Paint.Cap.ROUND
                    }
                    for (rIdx in 0..3) {
                        val pulse = 0.72f + 0.28f * sin(animPhase * 2f * PI + rIdx * 1.3).toFloat()
                        val endX = w * (0.15f + rIdx * 0.20f)
                        val endY = h * (0.72f + (rIdx % 2) * 0.18f)
                        rayPaint.strokeWidth = (14f + rIdx * 4f) * d
                        rayPaint.shader = LinearGradient(
                            sunX, sunY, endX, endY,
                            withAlpha(coreColor, (22 * pulse).toInt()),
                            withAlpha(coreColor, 0),
                            Shader.TileMode.CLAMP
                        )
                        canvas.drawLine(sunX, sunY, endX, endY, rayPaint)
                    }
                } else {
                    // Clear Starlit Night: subtle moonlight halo + crisp twinkling stars
                    val moonX = w * 0.84f
                    val moonY = h * 0.18f
                    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            moonX, moonY, w.coerceAtLeast(h) * 0.36f,
                            intArrayOf(withAlpha(Color.parseColor("#CBD5E1"), 42), withAlpha(Color.WHITE, 0)),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, haloPaint)
                    val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    for (i in 0 until 14) {
                        val sx = ((i * 0.237f + 0.08f) % 0.92f) * w + w * 0.04f
                        val sy = ((i * 0.163f + 0.05f) % 0.62f) * h + h * 0.04f
                        val twinkle = 0.35f + 0.65f * sin(animPhase * 2f * PI + i * 1.7).toFloat()
                        starPaint.color = withAlpha(Color.WHITE, (twinkle * 155).toInt())
                        canvas.drawCircle(sx, sy, (0.75f + (i % 3) * 0.35f) * d, starPaint)
                    }
                }
            }
            WeatherCondition.RAIN, WeatherCondition.STORM -> {
                val isStorm = weather.condition == WeatherCondition.STORM
                // Storm cloud electric lightning glow
                if (isStorm) {
                    val flashPulse = (0.45f + 0.55f * sin(animPhase * 4f * PI).toFloat()).coerceIn(0f, 1f)
                    val boltX = w * 0.32f
                    val boltY = h * 0.18f
                    val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            boltX, boltY, w.coerceAtLeast(h) * 0.48f,
                            intArrayOf(
                                withAlpha(Color.parseColor("#DBEAFE"), (78 * flashPulse).toInt()),
                                withAlpha(Color.parseColor("#93C5FD"), (24 * flashPulse).toInt()),
                                withAlpha(Color.WHITE, 0)
                            ),
                            floatArrayOf(0f, 0.45f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, flashPaint)
                }

                // Back layer: soft misty rain streaks
                val backDropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(
                        if (palette.isLight) Color.parseColor("#47698F") else Color.parseColor("#B8D4F8"),
                        if (isStorm) 75 else 54
                    )
                    strokeWidth = 0.9f * d
                    strokeCap = Paint.Cap.ROUND
                }
                // Front layer: crisp bright rain streaks
                val frontDropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(
                        if (palette.isLight) Color.parseColor("#2B4C73") else Color.parseColor("#E0EEFF"),
                        if (isStorm) 130 else 96
                    )
                    strokeWidth = 1.35f * d
                    strokeCap = Paint.Cap.ROUND
                }
                val count = if (isStorm) 32 else 22
                for (i in 0 until count) {
                    val isFront = i % 3 == 0
                    val baseX = ((i * 0.173f + 0.04f) % 1.05f) * w
                    val speed = if (isFront) 2.4f else 1.7f
                    val fallOffset = ((animPhase * speed + i * 0.19f) % 1f)
                    val y1 = fallOffset * (h + 26f * d) - 14f * d
                    val x1 = baseX - fallOffset * (if (isStorm) 24f else 15f) * d
                    val dx = (if (isStorm) 6.5f else 4.2f) * d
                    val dy = (if (isFront) 16f else 11f) * d
                    canvas.drawLine(x1, y1, x1 - dx, y1 + dy, if (isFront) frontDropPaint else backDropPaint)
                }

                // Subtle translucent glass raindrops with specular highlight
                val beadFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(Color.WHITE, if (palette.isLight) 42 else 30)
                }
                val beadSpec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(Color.WHITE, if (palette.isLight) 115 else 95)
                }
                val dropletCoords = listOf(
                    0.12f to 0.24f, 0.26f to 0.72f, 0.44f to 0.18f,
                    0.68f to 0.82f, 0.82f to 0.34f, 0.91f to 0.66f,
                    0.18f to 0.56f, 0.74f to 0.20f
                )
                dropletCoords.forEachIndexed { idx, (px, py) ->
                    val r = (2.1f + (idx % 3) * 0.9f) * d
                    val cx = w * px
                    val cy = h * py
                    canvas.drawCircle(cx, cy, r, beadFill)
                    canvas.drawCircle(cx - r * 0.28f, cy - r * 0.28f, r * 0.32f, beadSpec)
                }
            }
            WeatherCondition.SNOW -> {
                val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 24) {
                    val fall = ((animPhase * 0.85f + i * 0.127f) % 1f)
                    val x = ((i * 0.193f) % 1f) * w + sin(fall * 2f * PI + i).toFloat() * 8f * d
                    val y = fall * h
                    val r = (1.1f + (i % 3) * 0.65f) * d
                    flakePaint.color = withAlpha(Color.WHITE, if (i % 3 == 0) 190 else 125)
                    canvas.drawCircle(x, y, r, flakePaint)
                }
            }
            WeatherCondition.FOG -> {
                val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0..2) {
                    val y = h * (0.28f + i * 0.26f)
                    val bandH = 22f * d
                    fogPaint.shader = LinearGradient(
                        0f, y - bandH, 0f, y + bandH,
                        intArrayOf(
                            withAlpha(Color.WHITE, 0),
                            withAlpha(Color.WHITE, if (palette.isLight) 42 else 28),
                            withAlpha(Color.WHITE, 0)
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, y - bandH, w, y + bandH, fogPaint)
                }
            }
            WeatherCondition.PARTLY_CLOUDY, WeatherCondition.CLOUDY -> {
                // Soft top atmospheric cloud haze + gentle sun-peek for partly cloudy daytime
                val cloudVeil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h * 0.45f,
                        intArrayOf(
                            withAlpha(Color.parseColor("#CBD5E1"), if (palette.isLight) 44 else 30),
                            withAlpha(Color.parseColor("#CBD5E1"), 0)
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h * 0.45f, cloudVeil)

                if (weather.condition == WeatherCondition.PARTLY_CLOUDY && weather.isDay) {
                    val peekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            w * 0.85f, h * 0.14f, w.coerceAtLeast(h) * 0.42f,
                            intArrayOf(withAlpha(Color.parseColor("#FDE68A"), 52), withAlpha(Color.WHITE, 0)),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, peekPaint)
                }
            }
        }
    }

    fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    fun blend(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
