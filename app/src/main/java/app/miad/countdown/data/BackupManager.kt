package app.miad.countdown.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 1-tap JSON Export & Import Backup (.miad.json) for all Miad preferences,
 * multiple countdowns, custom Adhkar, prayer settings, and personalization.
 */
object BackupManager {

    fun buildBackupJson(context: Context): String {
        val miadCfg = MiadPreferences.getInstance(context).readConfig()
        val eventsRepo = CountdownEventsRepository.getInstance(context)
        val extraEvents = eventsRepo.readEvents(miadCfg).filterNot { it.isPrimary }
        val prayerCfg = PrayerRepository.getInstance(context).readConfig()
        val adhkarRepo = AdhkarRepository.getInstance(context)
        val persCfg = PersonalizationRepository.getInstance(context).readConfig()

        val root = JSONObject().apply {
            put("schema", 1)
            put("app", "Miad")
            put("exportedAt", System.currentTimeMillis())

            put("countdown", JSONObject().apply {
                put("title", miadCfg.title)
                put("targetEpochMillis", miadCfg.targetEpochMillis)
                put("startEpochMillis", miadCfg.startEpochMillis)
                put("celebrationMessage", miadCfg.celebrationMessage)
                put("customQuote", miadCfg.customQuote)
                put("theme", miadCfg.theme.name)
                put("layoutStyle", miadCfg.layoutStyle.name)
                put("surfaceFinish", miadCfg.surfaceFinish.name)
                put("progressStyle", miadCfg.progressStyle.name)
                put("language", miadCfg.language.name)
                put("numeralStyle", miadCfg.numeralStyle.name)
                put("cornerRadiusDp", miadCfg.cornerRadiusDp.toDouble())
                put("glassOpacity", miadCfg.glassOpacity.toDouble())
                put("artVisibility", miadCfg.artVisibility.toDouble())
                put("heroBold", miadCfg.heroBold)
                put("minimalMode", miadCfg.minimalMode)
                put("showDailyQuote", miadCfg.showDailyQuote)
                put("daylightAdaptive", miadCfg.daylightAdaptive)
                if (miadCfg.customAccentArgb != null) put("customAccentArgb", miadCfg.customAccentArgb)
            })

            put("extraEvents", JSONArray().apply {
                extraEvents.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("target", e.targetEpochMillis)
                        put("start", e.startEpochMillis)
                        put("celebration", e.celebrationMessage)
                        if (e.customAccentArgb != null) put("accent", e.customAccentArgb)
                    })
                }
            })

            put("prayer", JSONObject().apply {
                put("method", prayerCfg.method.name)
                put("hanafiAsr", prayerCfg.hanafiAsr)
                put("remindersEnabled", prayerCfg.remindersEnabled)
                put("remindFajr", prayerCfg.remindFajr)
                put("remindDhuhr", prayerCfg.remindDhuhr)
                put("remindAsr", prayerCfg.remindAsr)
                put("remindMaghrib", prayerCfg.remindMaghrib)
                put("remindIsha", prayerCfg.remindIsha)
                put("morningBriefEnabled", prayerCfg.morningBriefEnabled)
                put("eveningBriefEnabled", prayerCfg.eveningBriefEnabled)
            })

            put("adhkar", JSONObject().apply {
                put("category", adhkarRepo.readCategory().name)
                put("rotation", adhkarRepo.readRotation().name)
                put("tasbihCount", adhkarRepo.readTasbihCount())
                put("custom", JSONArray().apply {
                    adhkarRepo.readCustomAdhkar().forEach { item ->
                        put(JSONObject().apply {
                            put("text", item.textAr)
                            put("source", if (item.sourceAr == "ذِكْرٌ خَاصٌّ") "" else item.sourceAr)
                        })
                    }
                })
            })

            put("personalization", JSONObject().apply {
                put("tasbihSoundEnabled", persCfg.tasbihSoundEnabled)
                put("prayerChimeEnabled", persCfg.prayerChimeEnabled)
                put("customBackdropScrim", persCfg.customBackdropScrim.toDouble())
                put("customBackdropSoftBlur", persCfg.customBackdropSoftBlur)
            })
        }
        return root.toString(2)
    }

    fun exportAndShareBackup(context: Context) {
        val json = buildBackupJson(context)
        val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(outDir, "miad_backup.miad.json")
        file.writeText(json, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Miad Backup (.miad.json)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export Miad Backup"))
    }

    fun importBackupFromUri(context: Context, uri: Uri): Boolean {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return false
            val root = JSONObject(raw)
            if (root.optString("app") != "Miad") return false

            root.optJSONObject("countdown")?.let { c ->
                val base = MiadPreferences.getInstance(context).readConfig()
                val restored = base.copy(
                    title = c.optString("title", base.title),
                    targetEpochMillis = c.optLong("targetEpochMillis", base.targetEpochMillis),
                    startEpochMillis = c.optLong("startEpochMillis", base.startEpochMillis),
                    celebrationMessage = c.optString("celebrationMessage", base.celebrationMessage),
                    customQuote = c.optString("customQuote", base.customQuote),
                    theme = WidgetTheme.entries.firstOrNull { it.name == c.optString("theme") } ?: base.theme,
                    layoutStyle = WidgetLayoutStyle.entries.firstOrNull { it.name == c.optString("layoutStyle") } ?: base.layoutStyle,
                    surfaceFinish = SurfaceFinish.entries.firstOrNull { it.name == c.optString("surfaceFinish") } ?: base.surfaceFinish,
                    progressStyle = ProgressStyle.entries.firstOrNull { it.name == c.optString("progressStyle") } ?: base.progressStyle,
                    language = AppLanguage.entries.firstOrNull { it.name == c.optString("language") } ?: base.language,
                    numeralStyle = NumeralStyle.entries.firstOrNull { it.name == c.optString("numeralStyle") } ?: base.numeralStyle,
                    cornerRadiusDp = c.optDouble("cornerRadiusDp", base.cornerRadiusDp.toDouble()).toFloat(),
                    glassOpacity = c.optDouble("glassOpacity", base.glassOpacity.toDouble()).toFloat(),
                    artVisibility = c.optDouble("artVisibility", base.artVisibility.toDouble()).toFloat(),
                    heroBold = c.optBoolean("heroBold", base.heroBold),
                    minimalMode = c.optBoolean("minimalMode", base.minimalMode),
                    showDailyQuote = c.optBoolean("showDailyQuote", base.showDailyQuote),
                    daylightAdaptive = c.optBoolean("daylightAdaptive", base.daylightAdaptive),
                    customAccentArgb = if (c.has("customAccentArgb") && !c.isNull("customAccentArgb")) c.getInt("customAccentArgb") else null
                )
                MiadPreferences.getInstance(context).saveConfig(restored)
            }

            root.optJSONArray("extraEvents")?.let { arr ->
                val repo = CountdownEventsRepository.getInstance(context)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    repo.addEvent(
                        title = o.getString("title"),
                        targetEpochMillis = o.getLong("target"),
                        startEpochMillis = o.optLong("start", System.currentTimeMillis()),
                        celebrationMessage = o.optString("celebration", MiadConfig.DEFAULT_CELEBRATION_AR),
                        customAccentArgb = if (o.has("accent") && !o.isNull("accent")) o.getInt("accent") else null,
                        explicitId = o.optString("id").ifBlank { null }
                    )
                }
                repo.setActiveEventId(CountdownEventsRepository.PRIMARY_EVENT_ID)
            }

            root.optJSONObject("prayer")?.let { p ->
                val base = PrayerRepository.getInstance(context).readConfig()
                PrayerRepository.getInstance(context).saveConfig(
                    base.copy(
                        method = PrayerCalcMethod.fromName(p.optString("method")),
                        hanafiAsr = p.optBoolean("hanafiAsr", base.hanafiAsr),
                        remindersEnabled = p.optBoolean("remindersEnabled", base.remindersEnabled),
                        remindFajr = p.optBoolean("remindFajr", base.remindFajr),
                        remindDhuhr = p.optBoolean("remindDhuhr", base.remindDhuhr),
                        remindAsr = p.optBoolean("remindAsr", base.remindAsr),
                        remindMaghrib = p.optBoolean("remindMaghrib", base.remindMaghrib),
                        remindIsha = p.optBoolean("remindIsha", base.remindIsha),
                        morningBriefEnabled = p.optBoolean("morningBriefEnabled", base.morningBriefEnabled),
                        eveningBriefEnabled = p.optBoolean("eveningBriefEnabled", base.eveningBriefEnabled)
                    )
                )
            }

            root.optJSONObject("adhkar")?.let { a ->
                val repo = AdhkarRepository.getInstance(context)
                DhikrCategory.entries.firstOrNull { it.name == a.optString("category") }?.let { repo.saveCategory(it) }
                DhikrRotation.entries.firstOrNull { it.name == a.optString("rotation") }?.let { repo.saveRotation(it) }
                repo.saveTasbihCount(a.optInt("tasbihCount", repo.readTasbihCount()))
                a.optJSONArray("custom")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        repo.addCustomDhikr(o.optString("text"), o.optString("source"))
                    }
                }
            }

            root.optJSONObject("personalization")?.let { per ->
                val repo = PersonalizationRepository.getInstance(context)
                val base = repo.readConfig()
                repo.saveConfig(
                    base.copy(
                        tasbihSoundEnabled = per.optBoolean("tasbihSoundEnabled", base.tasbihSoundEnabled),
                        prayerChimeEnabled = per.optBoolean("prayerChimeEnabled", base.prayerChimeEnabled),
                        customBackdropScrim = per.optDouble("customBackdropScrim", base.customBackdropScrim.toDouble()).toFloat(),
                        customBackdropSoftBlur = per.optBoolean("customBackdropSoftBlur", base.customBackdropSoftBlur)
                    )
                )
            }

            true
        } catch (_: Exception) {
            false
        }
    }
}
