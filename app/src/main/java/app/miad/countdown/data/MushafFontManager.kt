package app.miad.countdown.data

import android.content.Context
import android.graphics.Typeface
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class MushafDownloadState(
    val cachedCount: Int = 2,
    val totalPages: Int = 604,
    val isDownloading: Boolean = false,
    val lastError: String? = null
) {
    val isFullyOffline: Boolean get() = cachedCount >= totalPages
    val progress: Float get() = (cachedCount.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
}

/**
 * Manages King Fahd Complex QCF V1 per-page TrueType fonts (p1.ttf..p604.ttf).
 * - Pages 1 & 2 are bundled in assets for instant first-launch offline rendering.
 * - Any other page downloads on demand (~90-145 KB), caches permanently on disk,
 *   and silently prefetches adjacent pages while reading.
 * - Supports a resumable 1-tap "Download All 604 Pages Offline" batch download.
 */
class MushafFontManager private constructor(private val appContext: Context) {

    private val fontsDir: File = File(appContext.filesDir, "mushaf_fonts").apply { mkdirs() }
    private val memoryCache = object : LruCache<Int, Typeface>(20) {}
    private val inflight = ConcurrentHashMap<Int, Object>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _downloadState = MutableStateFlow(
        MushafDownloadState(cachedCount = countCachedPagesInternal())
    )
    val downloadState: StateFlow<MushafDownloadState> = _downloadState.asStateFlow()

    @Volatile
    private var batchJob: Job? = null

    fun refreshCachedCount() {
        val count = countCachedPagesInternal()
        _downloadState.value = _downloadState.value.copy(cachedCount = count)
    }

    private fun countCachedPagesInternal(): Int {
        val diskPages = fontsDir.listFiles()?.count { f ->
            f.name.startsWith("p") && f.name.endsWith(".ttf") && f.length() > MIN_VALID_FONT_BYTES
        } ?: 0
        // Account for bundled pages 1 & 2 even before they're copied to disk
        var bonus = 0
        for (bundled in BUNDLED_PAGES) {
            val f = pageFile(bundled)
            if (!f.exists() || f.length() <= MIN_VALID_FONT_BYTES) bonus++
        }
        return (diskPages + bonus).coerceAtMost(TOTAL_PAGES)
    }

    private fun pageFile(page: Int): File = File(fontsDir, "p$page.ttf")

    fun getCachedTypeface(page: Int): Typeface? {
        val p = page.coerceIn(1, TOTAL_PAGES)
        memoryCache.get(p)?.let { return it }
        val f = pageFile(p)
        if (f.exists() && f.length() > MIN_VALID_FONT_BYTES) {
            return runCatching {
                Typeface.createFromFile(f).also { memoryCache.put(p, it) }
            }.getOrNull()
        }
        return null
    }

    suspend fun getOrFetchTypeface(page: Int): Typeface? = withContext(Dispatchers.IO) {
        val p = page.coerceIn(1, TOTAL_PAGES)
        getCachedTypeface(p)?.let { return@withContext it }

        val lock = inflight.computeIfAbsent(p) { Object() }
        synchronized(lock) {
            getCachedTypeface(p)?.let { return@withContext it }
            val target = pageFile(p)

            // 1. Copy from bundled assets if page 1 or 2
            if (p in BUNDLED_PAGES) {
                val copied = copyFromAssets(p, target)
                if (copied) {
                    return@withContext loadAndCache(p, target)
                }
            }

            // 2. Download from official Quran Foundation CDN
            val ok = downloadFontFile(p, target)
            if (ok) {
                refreshCachedCount()
                return@withContext loadAndCache(p, target)
            }
            null
        }
    }

    fun prefetchAround(page: Int) {
        val targets = listOf(page + 1, page + 2, page + 3, page - 1, page - 2)
            .filter { it in 1..TOTAL_PAGES }
        scope.launch {
            for (p in targets) {
                if (getCachedTypeface(p) == null) {
                    runCatching { getOrFetchTypeface(p) }
                }
            }
        }
    }

    fun startDownloadAll() {
        if (batchJob?.isActive == true) return
        batchJob = scope.launch {
            _downloadState.value = _downloadState.value.copy(
                isDownloading = true,
                lastError = null,
                cachedCount = countCachedPagesInternal()
            )
            val semaphore = Semaphore(6)
            var failures = 0
            try {
                coroutineScope {
                    val missing = (1..TOTAL_PAGES).filter { p ->
                        val f = pageFile(p)
                        !(f.exists() && f.length() > MIN_VALID_FONT_BYTES)
                    }
                    missing.map { p ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                if (!isActive) return@withPermit
                                val target = pageFile(p)
                                val ok = if (p in BUNDLED_PAGES) {
                                    copyFromAssets(p, target)
                                } else {
                                    downloadFontFile(p, target)
                                }
                                if (ok) {
                                    val count = countCachedPagesInternal()
                                    _downloadState.value = _downloadState.value.copy(cachedCount = count)
                                } else {
                                    failures++
                                }
                            }
                        }
                    }.awaitAll()
                }
                val finalCount = countCachedPagesInternal()
                _downloadState.value = MushafDownloadState(
                    cachedCount = finalCount,
                    totalPages = TOTAL_PAGES,
                    isDownloading = false,
                    lastError = if (finalCount < TOTAL_PAGES && failures > 0) "incomplete" else null
                )
            } catch (_: CancellationException) {
                _downloadState.value = _downloadState.value.copy(
                    cachedCount = countCachedPagesInternal(),
                    isDownloading = false
                )
            } catch (t: Throwable) {
                _downloadState.value = _downloadState.value.copy(
                    cachedCount = countCachedPagesInternal(),
                    isDownloading = false,
                    lastError = t.message ?: "error"
                )
            }
        }
    }

    fun cancelDownloadAll() {
        batchJob?.cancel()
        batchJob = null
        _downloadState.value = _downloadState.value.copy(
            cachedCount = countCachedPagesInternal(),
            isDownloading = false
        )
    }

    private fun copyFromAssets(page: Int, target: File): Boolean {
        return runCatching {
            val tmp = File(fontsDir, "p${page}.ttf.tmp")
            appContext.assets.open("mushaf_fonts/p$page.ttf").use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (tmp.length() > MIN_VALID_FONT_BYTES) {
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            } else {
                tmp.delete()
                false
            }
        }.getOrDefault(false)
    }

    private fun downloadFontFile(page: Int, target: File): Boolean {
        if (target.exists() && target.length() > MIN_VALID_FONT_BYTES) return true
        val urlStr = "$CDN_BASE/p$page.ttf"
        var conn: HttpURLConnection? = null
        val tmp = File(fontsDir, "p${page}.ttf.tmp")
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "MiadAndroid/16.2")
                instanceFollowRedirects = true
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return false
            conn.inputStream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (tmp.length() > MIN_VALID_FONT_BYTES) {
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            } else {
                tmp.delete()
                false
            }
        } catch (_: Throwable) {
            tmp.delete()
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun loadAndCache(page: Int, file: File): Typeface? {
        return runCatching {
            Typeface.createFromFile(file).also { memoryCache.put(page, it) }
        }.getOrNull()
    }

    companion object {
        private const val TOTAL_PAGES = 604
        private const val MIN_VALID_FONT_BYTES = 8_000L
        private val BUNDLED_PAGES = setOf(1, 2)
        private const val CDN_BASE = "https://verses.quran.foundation/fonts/quran/hafs/v1/ttf"

        @Volatile
        private var instance: MushafFontManager? = null

        fun getInstance(context: Context): MushafFontManager {
            return instance ?: synchronized(this) {
                instance ?: MushafFontManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
