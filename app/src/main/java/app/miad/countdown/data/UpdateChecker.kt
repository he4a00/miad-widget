package app.miad.countdown.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val apkUrl: String,
    val notesAr: String,
    val notesEn: String,
    val isUpdateAvailable: Boolean
)

/**
 * Lightweight, zero-dependency in-app update checker reading `latest.json`
 * from the GitHub `apk` branch, plus post-update release notes state tracking.
 */
object UpdateChecker {
    private const val LATEST_JSON_URL =
        "https://raw.githubusercontent.com/he4a00/miad-widget/apk/latest.json"
    private const val PREFS_NAME = "miad_update_state"
    private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
    private const val KEY_DISMISSED_UPDATE_CODE = "dismissed_update_code"
    private const val KEY_DISMISSED_UPDATE_AT = "dismissed_update_at"
    private const val DISMISS_COOLDOWN_MS = 12L * 60L * 60L * 1000L // 12 hours

    fun currentVersionName(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "16.4.0"
        } catch (_: Exception) {
            "16.4.0"
        }
    }

    fun currentVersionCode(context: Context): Int {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode
            }
        } catch (_: Exception) {
            27
        }
    }

    fun shouldShowReleaseNotes(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSeen = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)
        return currentVersionCode(context) > lastSeen
    }

    fun markReleaseNotesSeen(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersionCode(context)).apply()
    }

    fun shouldPromptUpdate(context: Context, info: AppUpdateInfo): Boolean {
        if (!info.isUpdateAvailable) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dismissedCode = prefs.getInt(KEY_DISMISSED_UPDATE_CODE, 0)
        val dismissedAt = prefs.getLong(KEY_DISMISSED_UPDATE_AT, 0L)
        if (info.latestVersionCode > dismissedCode) return true
        return (System.currentTimeMillis() - dismissedAt) >= DISMISS_COOLDOWN_MS
    }

    fun dismissUpdatePrompt(context: Context, versionCode: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_DISMISSED_UPDATE_CODE, versionCode)
            .putLong(KEY_DISMISSED_UPDATE_AT, System.currentTimeMillis())
            .apply()
    }

    fun currentReleaseNotes(isArabic: Boolean): List<String> = if (isArabic) {
        listOf(
            "• نافذة تلقائية لعرض ملخص الجديد بعد كل تحديث + تنبيه تلقائي فوري عند توفر إصدار أحدث.",
            "• أيقونة خط عربي جديدة «ميعاد» بالذهبي والأسود الليلي مع شاشة بداية فخمة بإضاءة ذهبية ناعمة.",
            "• إشعارات منبثقة (Heads-Up) تظهر أمامك فوراً بخط IBM Plex Sans أكبر وأيقونة أوضح.",
            "• مصحف المدينة الرسمي ١٥ سطر بخط مجمع الملك فهد (ستايل تطبيق آية) مع تقليب من اليمين لليسار وتحميل أوفلاين.",
            "• استوديو مخصص لودجت ورد القرآن (٤×٢) + تظليل الآية والتفسير الميسر وفواصل متعددة."
        )
    } else {
        listOf(
            "• Automatic What's New pop-up right after every update + automatic Update Available dialog when a newer version ships.",
            "• New Obsidian & Gold Arabic calligraphy app icon with a refined golden-halo splash screen.",
            "• Live heads-up pop-up notifications with larger IBM Plex Sans Arabic font and crisper icon.",
            "• Authentic 15-line King Fahd Complex Madinah Mushaf (Ayah style) with RTL book swiping & 1-tap offline download.",
            "• Dedicated Quran Wird Studio (4×2 widget), ayah highlight quick bar, Tafsir Al-Muyassar & multiple bookmarks."
        )
    }

    suspend fun checkForUpdate(context: Context): AppUpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST_JSON_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val o = JSONObject(body)
            val remoteCode = o.optInt("versionCode", 0)
            val remoteName = o.optString("versionName", "")
            val apkUrl = o.optString("apkUrl", "")
            if (remoteCode <= 0 || apkUrl.isBlank()) return@withContext null

            val localCode = currentVersionCode(context)
            AppUpdateInfo(
                latestVersionCode = remoteCode,
                latestVersionName = remoteName,
                apkUrl = apkUrl,
                notesAr = o.optString("notesAr", ""),
                notesEn = o.optString("notesEn", ""),
                isUpdateAvailable = remoteCode > localCode
            )
        } catch (_: Exception) {
            null
        }
    }
}
