package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

data class PersonalizationConfig(
    val tasbihSoundEnabled: Boolean = false,
    val prayerChimeEnabled: Boolean = false,
    val hasCustomBackdrop: Boolean = false,
    val customBackdropScrim: Float = 0.44f,
    val customBackdropSoftBlur: Boolean = false,
    val backdropVersion: Long = 0L
)

class PersonalizationRepository private constructor(private val context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val backdropFile: File
        get() = File(context.applicationContext.filesDir, BACKDROP_FILENAME)

    fun readConfig(): PersonalizationConfig = PersonalizationConfig(
        tasbihSoundEnabled = prefs.getBoolean(KEY_TASBIH_SOUND, false),
        prayerChimeEnabled = prefs.getBoolean(KEY_PRAYER_CHIME, false),
        hasCustomBackdrop = prefs.getBoolean(KEY_HAS_BACKDROP, false) && backdropFile.exists(),
        customBackdropScrim = prefs.getFloat(KEY_BACKDROP_SCRIM, 0.44f).coerceIn(0.10f, 0.85f),
        customBackdropSoftBlur = prefs.getBoolean(KEY_BACKDROP_BLUR, false),
        backdropVersion = prefs.getLong(KEY_BACKDROP_VERSION, 0L)
    )

    fun saveConfig(config: PersonalizationConfig) {
        prefs.edit()
            .putBoolean(KEY_TASBIH_SOUND, config.tasbihSoundEnabled)
            .putBoolean(KEY_PRAYER_CHIME, config.prayerChimeEnabled)
            .putFloat(KEY_BACKDROP_SCRIM, config.customBackdropScrim.coerceIn(0.10f, 0.85f))
            .putBoolean(KEY_BACKDROP_BLUR, config.customBackdropSoftBlur)
            .apply()
    }

    /**
     * Safely decodes, downscales (max 1280px), and copies the picked gallery photo into app-private storage
     * so all 4 home-screen widgets can read it reliably even after reboots.
     */
    fun importBackdropFromUri(uri: Uri): Boolean {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / sample > 1280) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return false
            FileOutputStream(backdropFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            decoded.recycle()
            cachedBackdropBitmap = null
            cachedBlurredBitmap = null
            prefs.edit()
                .putBoolean(KEY_HAS_BACKDROP, true)
                .putLong(KEY_BACKDROP_VERSION, System.currentTimeMillis())
                .apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearBackdrop() {
        try {
            if (backdropFile.exists()) backdropFile.delete()
        } catch (_: Exception) { }
        cachedBackdropBitmap = null
        cachedBlurredBitmap = null
        prefs.edit()
            .putBoolean(KEY_HAS_BACKDROP, false)
            .putLong(KEY_BACKDROP_VERSION, System.currentTimeMillis())
            .apply()
    }

    fun loadCustomBackdropBitmap(softBlur: Boolean): Bitmap? {
        if (!prefs.getBoolean(KEY_HAS_BACKDROP, false) || !backdropFile.exists()) return null
        if (!softBlur) {
            cachedBackdropBitmap?.let { if (!it.isRecycled) return it }
            val bmp = BitmapFactory.decodeFile(backdropFile.absolutePath) ?: return null
            cachedBackdropBitmap = bmp
            return bmp
        }
        cachedBlurredBitmap?.let { if (!it.isRecycled) return it }
        val base = loadCustomBackdropBitmap(softBlur = false) ?: return null
        // Fast, zero-dependency soft atmospheric blur via bilinear downscale -> upscale
        val smallW = (base.width / 18).coerceAtLeast(24)
        val smallH = (base.height / 18).coerceAtLeast(24)
        val tiny = Bitmap.createScaledBitmap(base, smallW, smallH, true)
        val soft = Bitmap.createScaledBitmap(tiny, base.width, base.height, true)
        tiny.recycle()
        cachedBlurredBitmap = soft
        return soft
    }

    companion object {
        private const val PREFS_NAME = "miad_personalization_prefs"
        private const val BACKDROP_FILENAME = "custom_backdrop.jpg"
        private const val KEY_TASBIH_SOUND = "tasbih_sound_enabled"
        private const val KEY_PRAYER_CHIME = "prayer_chime_enabled"
        private const val KEY_HAS_BACKDROP = "has_custom_backdrop"
        private const val KEY_BACKDROP_SCRIM = "custom_backdrop_scrim"
        private const val KEY_BACKDROP_BLUR = "custom_backdrop_blur"
        private const val KEY_BACKDROP_VERSION = "custom_backdrop_version"

        @Volatile
        private var cachedBackdropBitmap: Bitmap? = null

        @Volatile
        private var cachedBlurredBitmap: Bitmap? = null

        @Volatile
        private var instance: PersonalizationRepository? = null

        fun getInstance(context: Context): PersonalizationRepository {
            return instance ?: synchronized(this) {
                instance ?: PersonalizationRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
