package app.miad.countdown.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class TafsirEdition(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val isRtl: Boolean
) {
    MUYASSAR("muyassar", "الميسّر", "Muyassar", "التفسير الميسّر (أوفلاين)", "Tafsir Al-Muyassar (Offline)", true),
    SAADI("saadi", "السعدي", "Al-Sa'di", "تفسير السعدي", "Tafsir Al-Sa'di (Arabic)", true),
    SAHIH_EN("sahih_en", "Sahih EN", "Sahih EN", "الترجمة الإنجليزية (صحيح إنترناشونال)", "Sahih International (English)", false)
}

object TafsirEditionRepository {

    private fun cacheFile(context: Context, edition: TafsirEdition, surah: Int, ayah: Int): File {
        val dir = File(context.applicationContext.filesDir, "tafsir_cache").apply { mkdirs() }
        return File(dir, "${edition.id}_${surah}_${ayah}.txt")
    }

    fun getCached(context: Context, edition: TafsirEdition, surah: Int, ayah: Int): String? {
        if (edition == TafsirEdition.MUYASSAR) {
            return QuranRepository.getInstance(context).getTafsir(surah, ayah).takeIf { it.isNotBlank() }
        }
        val f = cacheFile(context, edition, surah, ayah)
        return if (f.exists() && f.length() > 2L) runCatching { f.readText() }.getOrNull()?.takeIf { it.isNotBlank() } else null
    }

    suspend fun fetchEdition(
        context: Context,
        edition: TafsirEdition,
        surah: Int,
        ayah: Int
    ): String? = withContext(Dispatchers.IO) {
        getCached(context, edition, surah, ayah)?.let { return@withContext it }

        val fetched: String? = when (edition) {
            TafsirEdition.MUYASSAR -> QuranRepository.getInstance(context).getTafsir(surah, ayah)
            TafsirEdition.SAADI -> fetchQuranEncSaadi(surah, ayah) ?: fetchAlQuranCloud(surah, ayah, "ar.jalalayn")
            TafsirEdition.SAHIH_EN -> fetchAlQuranCloud(surah, ayah, "en.sahih")
        }?.trim()?.takeIf { it.isNotBlank() }

        if (fetched != null && edition != TafsirEdition.MUYASSAR) {
            runCatching { cacheFile(context, edition, surah, ayah).writeText(fetched) }
        }
        fetched
    }

    private fun fetchQuranEncSaadi(surah: Int, ayah: Int): String? {
        val url = "https://quranenc.com/api/v1/translation/aya/arabic_saadi/$surah/$ayah"
        val body = httpGet(url) ?: return null
        return runCatching {
            val root = JSONObject(body)
            root.optJSONObject("result")?.optString("translation")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun fetchAlQuranCloud(surah: Int, ayah: Int, editionCode: String): String? {
        val url = "https://api.alquran.cloud/v1/ayah/$surah:$ayah/$editionCode"
        val body = httpGet(url) ?: return null
        return runCatching {
            val root = JSONObject(body)
            root.optJSONObject("data")?.optString("text")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "MiadQuran/29.0")
                instanceFollowRedirects = true
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
