package app.miad.countdown.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import app.miad.countdown.service.QuranAudioService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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

enum class QuranReciter(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val everyAyahFolder: String
) {
    ALAFASY("alafasy", "مشاري العفاسي", "Mishary Alafasy", "Alafasy_128kbps"),
    HUSARY("husary", "محمود خليل الحصري", "Mahmoud Al-Husary", "Husary_128kbps"),
    HUSARY_MUALLIM("husary_muallim", "الحصري (المعلّم للحفظ)", "Al-Husary (Muallim)", "Husary_Muallim_128kbps"),
    MINSHAWI("minshawi", "محمد صديق المنشاوي", "Mohamed Al-Minshawi", "Minshawy_Murattal_128kbps"),
    ABDUL_BASIT("abdulbasit", "عبدالباسط عبدالصمد", "Abdul Basit", "Abdul_Basit_Murattal_192kbps"),
    SUDAIS("sudais", "عبدالرحمن السديس", "Abdurrahman As-Sudais", "Abdurrahmaan_As-Sudais_192kbps"),
    MUAIQLY("muaiqly", "ماهر المعيقلي", "Maher Al-Muaiqly", "MaherAlMuaiqly128kbps"),
    DOSARI("dosari", "ياسر الدوسري", "Yasser Al-Dosari", "Yasser_Ad-Dussary_128kbps"),
    GHAMDI("ghamdi", "سعد الغامدي", "Saad Al-Ghamdi", "Ghamadi_40kbps");

    companion object {
        fun fromId(id: String?): QuranReciter =
            entries.firstOrNull { it.id == id } ?: ALAFASY
    }
}

enum class AyahRepeatMode(val count: Int, val labelAr: String, val labelEn: String) {
    ONCE(1, "1×", "1×"),
    TWICE(2, "2×", "2×"),
    THREE(3, "3×", "3×"),
    FIVE(5, "5×", "5×"),
    INFINITE(-1, "∞", "∞");

    fun next(): AyahRepeatMode = entries[(ordinal + 1) % entries.size]
}

enum class SleepTimerMode(val minutes: Int, val labelAr: String, val labelEn: String) {
    OFF(0, "مؤقت", "Timer"),
    MIN_15(15, "15 د", "15m"),
    MIN_30(30, "30 د", "30m"),
    MIN_60(60, "60 د", "60m"),
    END_OF_SURAH(-1, "نهاية السورة", "End Surah");

    fun next(): SleepTimerMode = entries[(ordinal + 1) % entries.size]
}

data class QuranAudioState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val surahNumber: Int = 1,
    val ayahNumber: Int = 1,
    val pageNumber: Int = 1,
    val surahNameAr: String = "الفاتحة",
    val surahNameEn: String = "Al-Faatiha",
    val reciter: QuranReciter = QuranReciter.ALAFASY,
    val repeatMode: AyahRepeatMode = AyahRepeatMode.ONCE,
    val speed: Float = 1.0f,
    val sleepTimer: SleepTimerMode = SleepTimerMode.OFF,
    val sleepEndsAtMillis: Long = 0L,
    val downloadingSurah: Int? = null,
    val downloadSurahDone: Int = 0,
    val downloadSurahTotal: Int = 0,
    val errorMessage: String? = null,
    val loopSurahNumber: Int = 0,
    val loopStartAyah: Int = 0,
    val loopEndAyah: Int = 0,
    val pauseGapSeconds: Int = 0, // 0 = Off, 2 = 2s, 4 = 4s, -1 = Auto
    val isInPauseGap: Boolean = false
) {
    val hasActiveLoop: Boolean
        get() = loopSurahNumber > 0 && loopStartAyah > 0 && loopEndAyah >= loopStartAyah
}

/**
 * Full offline-cached Quran ayah-by-ayah recitation engine using EveryAyah CDN.
 * Supports 5 reciters, automatic per-ayah caching, next-3-ayah prefetching,
 * 1-tap full Surah offline download, memorization repeat (1x..∞), playback speed,
 * and sleep timer.
 */
object QuranAudioEngine {

    private const val PREFS_NAME = "miad_quran_audio_prefs"
    private const val KEY_RECITER = "reciter_id"
    private const val KEY_SPEED = "playback_speed"
    private val SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(QuranAudioState())
    val state: StateFlow<QuranAudioState> = _state.asStateFlow()

    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var focusRequest: AudioFocusRequest? = null
    @Volatile
    private var playJob: Job? = null
    @Volatile
    private var sleepJob: Job? = null
    @Volatile
    private var surahDownloadJob: Job? = null
    @Volatile
    private var repeatPlayedCount: Int = 0

    private var onServiceSync: (() -> Unit)? = null

    fun registerServiceSync(callback: (() -> Unit)?) {
        onServiceSync = callback
    }

    fun init(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedReciter = QuranReciter.fromId(prefs.getString(KEY_RECITER, null))
        val savedSpeed = prefs.getFloat(KEY_SPEED, 1.0f).coerceIn(0.75f, 1.5f)
        _state.value = _state.value.copy(reciter = savedReciter, speed = savedSpeed)
    }

    fun playAyah(context: Context, surahNumber: Int, ayahNumber: Int) {
        init(context)
        val ctx = context.applicationContext
        val repo = QuranRepository.getInstance(ctx)
        val pair = repo.getAyah(surahNumber, ayahNumber) ?: return
        val (surah, ayah) = pair

        repeatPlayedCount = 0
        _state.value = _state.value.copy(
            isActive = true,
            isPlaying = false,
            isBuffering = true,
            surahNumber = surah.number,
            ayahNumber = ayah.numberInSurah,
            pageNumber = ayah.page,
            surahNameAr = surah.nameAr.removePrefix("سُورَةُ ").trim(),
            surahNameEn = surah.nameEn,
            errorMessage = null
        )
        startOrUpdateService(ctx)
        loadAndStartCurrentAyah(ctx)
    }

    fun togglePlayPause(context: Context) {
        init(context)
        val cur = _state.value
        val mp = mediaPlayer
        if (cur.isPlaying && mp != null) {
            runCatching { mp.pause() }
            _state.value = cur.copy(isPlaying = false, isBuffering = false)
            onServiceSync?.invoke()
        } else if (!cur.isPlaying && !cur.isBuffering && mp != null) {
            requestAudioFocus(context)
            runCatching {
                applySpeed(mp, cur.speed)
                mp.start()
            }
            _state.value = cur.copy(isPlaying = true)
            onServiceSync?.invoke()
        } else {
            playAyah(context, cur.surahNumber, cur.ayahNumber)
        }
    }

    fun nextAyah(context: Context) {
        init(context)
        val cur = _state.value
        val next = resolveNextAyah(context, cur.surahNumber, cur.ayahNumber) ?: return
        playAyah(context, next.first, next.second)
    }

    fun prevAyah(context: Context) {
        init(context)
        val cur = _state.value
        val prev = resolvePrevAyah(context, cur.surahNumber, cur.ayahNumber) ?: return
        playAyah(context, prev.first, prev.second)
    }

    fun selectReciter(context: Context, reciter: QuranReciter) {
        init(context)
        val ctx = context.applicationContext
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_RECITER, reciter.id).apply()
        val wasActive = _state.value.isActive
        val wasPlaying = _state.value.isPlaying || _state.value.isBuffering
        val s = _state.value.surahNumber
        val a = _state.value.ayahNumber
        _state.value = _state.value.copy(reciter = reciter)
        if (wasActive && wasPlaying) {
            playAyah(ctx, s, a)
        } else {
            onServiceSync?.invoke()
        }
    }

    fun cycleRepeatMode() {
        repeatPlayedCount = 0
        _state.value = _state.value.copy(repeatMode = _state.value.repeatMode.next())
    }

    fun setHifzLoopRange(
        context: Context,
        surahNumber: Int,
        startAyah: Int,
        endAyah: Int,
        repeatMode: AyahRepeatMode,
        pauseGapSeconds: Int
    ) {
        init(context)
        val repo = QuranRepository.getInstance(context)
        val maxAyah = repo.getSurah(surahNumber)?.ayahs?.size?.coerceAtLeast(1) ?: 1
        val safeStart = startAyah.coerceIn(1, maxAyah)
        val safeEnd = endAyah.coerceIn(safeStart, maxAyah)
        repeatPlayedCount = 0
        _state.value = _state.value.copy(
            loopSurahNumber = surahNumber,
            loopStartAyah = safeStart,
            loopEndAyah = safeEnd,
            repeatMode = repeatMode,
            pauseGapSeconds = pauseGapSeconds,
            isInPauseGap = false
        )
        playAyah(context, surahNumber, safeStart)
    }

    fun clearHifzLoop() {
        _state.value = _state.value.copy(
            loopSurahNumber = 0,
            loopStartAyah = 0,
            loopEndAyah = 0,
            pauseGapSeconds = 0,
            isInPauseGap = false
        )
    }

    fun cycleSpeed(context: Context) {
        init(context)
        val cur = _state.value.speed
        val idx = SPEEDS.indexOfFirst { kotlin.math.abs(it - cur) < 0.05f }
        val nextSpeed = SPEEDS[(idx + 1) % SPEEDS.size]
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putFloat(KEY_SPEED, nextSpeed).apply()
        _state.value = _state.value.copy(speed = nextSpeed)
        mediaPlayer?.let { mp ->
            if (_state.value.isPlaying) {
                runCatching { applySpeed(mp, nextSpeed) }
            }
        }
    }

    fun cycleSleepTimer() {
        val nextMode = _state.value.sleepTimer.next()
        sleepJob?.cancel()
        sleepJob = null
        val endsAt = if (nextMode.minutes > 0) {
            System.currentTimeMillis() + nextMode.minutes * 60_000L
        } else 0L
        _state.value = _state.value.copy(sleepTimer = nextMode, sleepEndsAtMillis = endsAt)

        if (nextMode.minutes > 0) {
            sleepJob = scope.launch {
                delay(nextMode.minutes * 60_000L)
                pauseForSleep()
            }
        }
    }

    private fun pauseForSleep() {
        val mp = mediaPlayer
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.pause() }
        }
        _state.value = _state.value.copy(
            isPlaying = false,
            isBuffering = false,
            isInPauseGap = false,
            sleepTimer = SleepTimerMode.OFF,
            sleepEndsAtMillis = 0L
        )
        onServiceSync?.invoke()
    }

    fun stopAndClose(context: Context) {
        playJob?.cancel()
        sleepJob?.cancel()
        releasePlayer()
        abandonAudioFocus(context)
        _state.value = _state.value.copy(
            isActive = false,
            isPlaying = false,
            isBuffering = false,
            isInPauseGap = false,
            loopSurahNumber = 0,
            loopStartAyah = 0,
            loopEndAyah = 0,
            pauseGapSeconds = 0,
            sleepTimer = SleepTimerMode.OFF,
            sleepEndsAtMillis = 0L,
            errorMessage = null
        )
        runCatching {
            context.applicationContext.stopService(Intent(context.applicationContext, QuranAudioService::class.java))
        }
    }

    fun isSurahCachedOffline(context: Context, reciter: QuranReciter, surahNumber: Int): Boolean {
        val surah = QuranRepository.getInstance(context).getSurah(surahNumber) ?: return false
        val dir = reciterDir(context, reciter)
        return surah.ayahs.all { ay ->
            val f = ayahFile(dir, surahNumber, ay.numberInSurah)
            f.exists() && f.length() > 1_000L
        }
    }

    fun downloadSurahOffline(context: Context, surahNumber: Int) {
        init(context)
        val ctx = context.applicationContext
        if (surahDownloadJob?.isActive == true && _state.value.downloadingSurah == surahNumber) {
            surahDownloadJob?.cancel()
            surahDownloadJob = null
            _state.value = _state.value.copy(downloadingSurah = null, downloadSurahDone = 0, downloadSurahTotal = 0)
            return
        }
        surahDownloadJob?.cancel()
        val reciter = _state.value.reciter
        val surah = QuranRepository.getInstance(ctx).getSurah(surahNumber) ?: return
        val total = surah.ayahs.size

        surahDownloadJob = scope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(
                downloadingSurah = surahNumber,
                downloadSurahDone = 0,
                downloadSurahTotal = total
            )
            val semaphore = Semaphore(4)
            var done = 0
            try {
                coroutineScope {
                    surah.ayahs.map { ay ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                if (!isActive) return@withPermit
                                ensureAyahCached(ctx, reciter, surahNumber, ay.numberInSurah)
                                synchronized(this@QuranAudioEngine) {
                                    done++
                                    _state.value = _state.value.copy(downloadSurahDone = done)
                                }
                            }
                        }
                    }.awaitAll()
                }
            } catch (_: CancellationException) {
                // Cancelled cleanly
            } finally {
                _state.value = _state.value.copy(downloadingSurah = null)
            }
        }
    }

    private fun loadAndStartCurrentAyah(ctx: Context) {
        playJob?.cancel()
        releasePlayer()

        val cur = _state.value
        val sNum = cur.surahNumber
        val aNum = cur.ayahNumber
        val reciter = cur.reciter

        playJob = scope.launch {
            val file = withContext(Dispatchers.IO) {
                ensureAyahCached(ctx, reciter, sNum, aNum)
            }
            if (!isActive) return@launch
            if (file == null) {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "offline"
                )
                onServiceSync?.invoke()
                return@launch
            }

            requestAudioFocus(ctx)
            val ok = runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        scope.launch { handleAyahCompleted(ctx) }
                    }
                    setOnErrorListener { _, _, _ ->
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false, errorMessage = "error")
                        onServiceSync?.invoke()
                        true
                    }
                    prepare()
                    applySpeed(this, _state.value.speed)
                    start()
                }
                mediaPlayer = mp
            }.isSuccess

            if (ok) {
                _state.value = _state.value.copy(isPlaying = true, isBuffering = false, errorMessage = null)
                onServiceSync?.invoke()
                prefetchNextAyahs(ctx, reciter, sNum, aNum)
            } else {
                _state.value = _state.value.copy(isPlaying = false, isBuffering = false, errorMessage = "error")
                onServiceSync?.invoke()
            }
        }
    }

    private fun handleAyahCompleted(ctx: Context) {
        val cur = _state.value
        if (!cur.isActive) return

        val lastDurationMs = runCatching { mediaPlayer?.duration?.toLong() ?: 3000L }.getOrDefault(3000L)
        val gapMs = when {
            cur.pauseGapSeconds > 0 -> cur.pauseGapSeconds * 1000L
            cur.pauseGapSeconds == -1 -> lastDurationMs.coerceIn(1500L, 8000L)
            else -> 0L
        }

        playJob?.cancel()
        playJob = scope.launch {
            if (gapMs > 0L) {
                _state.value = _state.value.copy(isInPauseGap = true)
                delay(gapMs)
                _state.value = _state.value.copy(isInPauseGap = false)
            }
            val nowState = _state.value
            if (!nowState.isActive || !nowState.isPlaying) return@launch

            repeatPlayedCount++
            val targetRepeats = nowState.repeatMode.count
            if (targetRepeats == -1 || repeatPlayedCount < targetRepeats) {
                // Replay same ayah cleanly
                val mp = mediaPlayer
                if (mp != null) {
                    val restarted = runCatching {
                        mp.seekTo(0)
                        applySpeed(mp, nowState.speed)
                        mp.start()
                    }.isSuccess
                    if (restarted) return@launch
                }
                loadAndStartCurrentAyah(ctx)
                return@launch
            }

            // Advance to next ayah (respecting active Hifz Ayah-Range Loop!)
            repeatPlayedCount = 0
            if (nowState.hasActiveLoop && nowState.loopSurahNumber == nowState.surahNumber) {
                val nextAyahInLoop = if (nowState.ayahNumber >= nowState.loopEndAyah) {
                    nowState.loopStartAyah
                } else {
                    nowState.ayahNumber + 1
                }
                playAyah(ctx, nowState.surahNumber, nextAyahInLoop)
                return@launch
            }

            val next = resolveNextAyah(ctx, nowState.surahNumber, nowState.ayahNumber)
            if (next == null) {
                // Reached end of Quran (Surah 114 last ayah)
                pauseForSleep()
                return@launch
            }
            if (nowState.sleepTimer == SleepTimerMode.END_OF_SURAH && next.first != nowState.surahNumber) {
                pauseForSleep()
                return@launch
            }
            playAyah(ctx, next.first, next.second)
        }
    }

    private fun resolveNextAyah(ctx: Context, surahNumber: Int, ayahNumber: Int): Pair<Int, Int>? {
        val repo = QuranRepository.getInstance(ctx)
        val surah = repo.getSurah(surahNumber) ?: return null
        if (ayahNumber < surah.ayahs.size) {
            return surahNumber to (ayahNumber + 1)
        }
        if (surahNumber < 114) {
            return (surahNumber + 1) to 1
        }
        return null
    }

    private fun resolvePrevAyah(ctx: Context, surahNumber: Int, ayahNumber: Int): Pair<Int, Int>? {
        if (ayahNumber > 1) {
            return surahNumber to (ayahNumber - 1)
        }
        if (surahNumber > 1) {
            val prevSurah = QuranRepository.getInstance(ctx).getSurah(surahNumber - 1) ?: return null
            return prevSurah.number to prevSurah.ayahs.size.coerceAtLeast(1)
        }
        return null
    }

    private fun prefetchNextAyahs(ctx: Context, reciter: QuranReciter, surahNumber: Int, ayahNumber: Int) {
        scope.launch(Dispatchers.IO) {
            var curS = surahNumber
            var curA = ayahNumber
            repeat(3) {
                val next = resolveNextAyah(ctx, curS, curA) ?: return@launch
                curS = next.first
                curA = next.second
                runCatching { ensureAyahCached(ctx, reciter, curS, curA) }
            }
        }
    }

    private fun reciterDir(ctx: Context, reciter: QuranReciter): File =
        File(File(ctx.filesDir, "quran_audio"), reciter.id).apply { mkdirs() }

    private fun ayahFile(dir: File, surahNumber: Int, ayahNumber: Int): File {
        val code = "%03d%03d".format(surahNumber, ayahNumber)
        return File(dir, "$code.mp3")
    }

    private fun ensureAyahCached(ctx: Context, reciter: QuranReciter, surahNumber: Int, ayahNumber: Int): File? {
        val dir = reciterDir(ctx, reciter)
        val target = ayahFile(dir, surahNumber, ayahNumber)
        if (target.exists() && target.length() > 1_000L) return target

        val code = "%03d%03d".format(surahNumber, ayahNumber)
        val urlStr = "https://everyayah.com/data/${reciter.everyAyahFolder}/$code.mp3"
        val tmp = File(dir, "$code.mp3.tmp")
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "MiadQuranAudio/17.0")
                instanceFollowRedirects = true
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (tmp.length() > 1_000L) {
                if (target.exists()) target.delete()
                tmp.renameTo(target)
                target
            } else {
                tmp.delete()
                null
            }
        } catch (_: Throwable) {
            tmp.delete()
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = PlaybackParams().setSpeed(speed.coerceIn(0.75f, 1.5f))
                mp.playbackParams = params
            }
        }
    }

    private fun requestAudioFocus(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        val mp = mediaPlayer
                        if (mp != null && _state.value.isPlaying) {
                            runCatching { mp.pause() }
                            _state.value = _state.value.copy(isPlaying = false)
                            onServiceSync?.invoke()
                        }
                    }
                }
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        }
    }

    private fun abandonAudioFocus(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        }
    }

    private fun releasePlayer() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
    }

    private fun startOrUpdateService(ctx: Context) {
        val intent = Intent(ctx, QuranAudioService::class.java).apply {
            action = QuranAudioService.ACTION_SYNC
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }
    }
}
