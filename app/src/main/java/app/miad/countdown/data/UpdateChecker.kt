package app.miad.countdown.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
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

data class ApkDownloadProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val downloadedMb: String get() = String.format(java.util.Locale.US, "%.1f", downloadedBytes / (1024f * 1024f))
    val totalMb: String get() = if (totalBytes > 0L) String.format(java.util.Locale.US, "%.1f", totalBytes / (1024f * 1024f)) else "?"
    val percent: Int get() = (progress * 100f).toInt().coerceIn(0, 100)
}

/**
 * Lightweight, zero-dependency in-app update checker & 1-tap APK self-updater
 * reading `latest.json` from the GitHub `apk` branch.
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
            info.versionName ?: "17.0.0"
        } catch (_: Exception) {
            "17.0.0"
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
            28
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

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        versionName: String,
        onProgress: (ApkDownloadProgress) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "apk_updates").apply { mkdirs() }
        // Clean old cached APKs
        dir.listFiles()?.forEach { old -> runCatching { old.delete() } }
        val target = File(dir, "Miad-v${versionName.replace("[^0-9A-Za-z._-]".toRegex(), "_")}.apk")
        val tmp = File(dir, "${target.name}.part")

        var conn: HttpURLConnection? = null
        try {
            var currentUrl = apkUrl
            var redirects = 0
            while (redirects < 6) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12_000
                    readTimeout = 25_000
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "MiadUpdater/17.0")
                }
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank()) return@withContext null
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects++
                } else {
                    conn = c
                    break
                }
            }
            val activeConn = conn ?: return@withContext null
            if (activeConn.responseCode !in 200..299) return@withContext null

            val total = activeConn.contentLengthLong
            var downloaded = 0L
            onProgress(ApkDownloadProgress(0L, total))

            activeConn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var lastEmit = 0L
                    while (true) {
                        if (!isActive) throw CancellationException()
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L || (total > 0 && downloaded >= total)) {
                            lastEmit = now
                            onProgress(ApkDownloadProgress(downloaded, total))
                        }
                    }
                    output.flush()
                }
            }
            if (tmp.length() < 100_000L) {
                tmp.delete()
                return@withContext null
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            onProgress(ApkDownloadProgress(target.length(), target.length()))
            target
        } catch (ce: CancellationException) {
            tmp.delete()
            throw ce
        } catch (_: Throwable) {
            tmp.delete()
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun currentReleaseNotes(isArabic: Boolean): List<String> = if (isArabic) {
        listOf(
            "• استوديو بطاقات المشاركة الكامل: توحيد خط IBM Plex Sans Arabic مع واجهة بـ ٤ تبويبات (الخلفية · النص · الإطار · العناصر) وحفظ تلقائي لآخر إعداداتك مع زر إعادة الضبط.",
            "• خلفيات غنية ومتنوعة: ٧ ألوان تحريرية هادئة، ٤ تدرّجات فاخرة، ٨ لوحات فنية من ميعاد، أو اختيار صورة من معرض هاتفك مع تحكّم بالتعتيم والضبابية.",
            "• تحكّم متقدّم بالخط والإطار: التبديل بين IBM Plex وخط أميري الكلاسيكي، الحجم والسماكة وتباعد الأسطر والمحاذاة، ٤ أنماط إطارات (بلا إطار · ناعم · قوس مزدوج · زخرفة فنية) واختيار لون الزخرفة.",
            "• تحكّم بالعناصر وتصدير فوري: إظهار/إخفاء الشعار والعنوان والمصدر والتفسير والتاريخ الهجري، مع أزرار مشاركة وحفظ مباشر في المعرض (PNG) ونسخ النص."
        )
    } else {
        listOf(
            "• Complete Share Card Studio: unified IBM Plex Sans Arabic UI with a clean 4-tab bar (Background · Text · Frame · Elements), auto-saved preferences, and 1-tap Reset.",
            "• Rich Backdrops: 7 curated editorial palettes, 4 soft gradients, 8 bundled Miad scenic paintings, or pick a custom photo from your Gallery with live Dim & Blur sliders.",
            "• Advanced Typography & Frames: switch between IBM Plex Sans Arabic and Classic Amiri font, customize size, weight, line spacing & alignment, 4 frame styles (None · Hairline · Double Arch · Artistic), and custom accent colors.",
            "• Element Toggles & Actions: toggle Miad Logo, Eyebrow, Source Reference, Tafsir, and Hijri Date Stamp, plus direct Save to Gallery (PNG), Copy Text, and Share."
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
