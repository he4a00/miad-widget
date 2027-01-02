package app.miad.countdown.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.LivePrayerNotificationHelper
import app.miad.countdown.widget.MiadAdhkarWidgetProvider
import app.miad.countdown.widget.MiadAlarmScheduler
import app.miad.countdown.widget.MiadHadithWidgetProvider
import app.miad.countdown.widget.MiadQuranWirdWidgetProvider
import app.miad.countdown.widget.MiadTodayGlanceWidgetProvider
import app.miad.countdown.widget.MiadWeatherWidgetProvider
import app.miad.countdown.widget.MiadWidgetProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupSummary(
    val exportedAt: String,
    val storeCount: Int,
    val entryCount: Int,
    val rawJson: String
)

/**
 * 1-Tap full offline JSON Backup & Restore covering all Miad preferences,
 * events, Mushaf bookmark/Wird ribbon/starred ayahs/notes, Hadith progress/favorites/notes,
 * custom Adhkar, daily rituals, personal Du'a Vault, widget backdrop preferences,
 * companion alert toggles, and 30-day consistency heatmap.
 */
object MiadBackupManager {

    private val BACKUP_STORES = listOf(
        "miad_countdown_prefs",
        "miad_events_prefs",
        "miad_weather_prefs",
        "miad_prayer_prefs",
        "miad_adhkar_prefs",
        "miad_structured_adhkar_prefs",
        "miad_quran_wird_prefs",
        "miad_quran_ayah_prefs",
        "miad_quran_audio_prefs",
        "miad_hadith_prefs",
        "miad_personalization_prefs",
        "miad_daily_intention_prefs",
        "miad_daily_ritual_prefs",
        "miad_dua_vault_prefs",
        "miad_widget_prefs",
        "miad_companion_alerts_prefs",
        "miad_streaks_stats_prefs",
        "miad_ramadan_prefs"
    )

    fun defaultBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        return "miad-backup-$stamp.json"
    }

    fun exportToJson(context: Context): String {
        val appCtx = context.applicationContext
        val root = JSONObject().apply {
            put("app", "Miad")
            put("schemaVersion", 1)
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
        }
        val storesObj = JSONObject()
        for (storeName in BACKUP_STORES) {
            val prefs = appCtx.getSharedPreferences(storeName, Context.MODE_PRIVATE)
            val all = prefs.all
            if (all.isEmpty()) continue
            val entriesObj = JSONObject()
            for ((key, value) in all) {
                if (value == null) continue
                val entry = JSONObject()
                when (value) {
                    is String -> {
                        entry.put("t", "S")
                        entry.put("v", value)
                    }
                    is Int -> {
                        entry.put("t", "I")
                        entry.put("v", value)
                    }
                    is Long -> {
                        entry.put("t", "L")
                        entry.put("v", value)
                    }
                    is Float -> {
                        entry.put("t", "F")
                        entry.put("v", value.toDouble())
                    }
                    is Boolean -> {
                        entry.put("t", "B")
                        entry.put("v", value)
                    }
                    is Set<*> -> {
                        entry.put("t", "SS")
                        val arr = JSONArray()
                        value.forEach { if (it is String) arr.put(it) }
                        entry.put("v", arr)
                    }
                    else -> continue
                }
                entriesObj.put(key, entry)
            }
            if (entriesObj.length() > 0) {
                storesObj.put(storeName, entriesObj)
            }
        }
        root.put("stores", storesObj)
        return root.toString(2)
    }

    fun writeBackupToUri(context: Context, uri: Uri): Boolean {
        return runCatching {
            val json = exportToJson(context)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun shareBackupFile(context: Context): Boolean {
        return runCatching {
            val json = exportToJson(context)
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val file = File(dir, defaultBackupFileName())
            file.writeText(json, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Miad Backup")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, "Miad Backup").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun inspectBackupUri(context: Context, uri: Uri): BackupSummary? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: return null
            val root = JSONObject(raw)
            if (root.optString("app") != "Miad") return null
            val stores = root.optJSONObject("stores") ?: return null
            var storeCount = 0
            var entryCount = 0
            val storeKeys = stores.keys()
            while (storeKeys.hasNext()) {
                val sName = storeKeys.next()
                if (sName !in BACKUP_STORES) continue
                val entries = stores.optJSONObject(sName) ?: continue
                storeCount++
                entryCount += entries.length()
            }
            if (storeCount == 0) return null
            BackupSummary(
                exportedAt = root.optString("exportedAt", ""),
                storeCount = storeCount,
                entryCount = entryCount,
                rawJson = raw
            )
        }.getOrNull()
    }

    fun restoreFromJson(context: Context, rawJson: String): Boolean {
        return runCatching {
            val appCtx = context.applicationContext
            val root = JSONObject(rawJson)
            if (root.optString("app") != "Miad") return false
            val stores = root.optJSONObject("stores") ?: return false

            val storeKeys = stores.keys()
            while (storeKeys.hasNext()) {
                val storeName = storeKeys.next()
                if (storeName !in BACKUP_STORES) continue
                val entries = stores.optJSONObject(storeName) ?: continue
                val editor = appCtx.getSharedPreferences(storeName, Context.MODE_PRIVATE).edit()
                editor.clear()
                val keys = entries.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = entries.optJSONObject(key) ?: continue
                    when (obj.optString("t")) {
                        "S" -> editor.putString(key, obj.optString("v", ""))
                        "I" -> editor.putInt(key, obj.optInt("v", 0))
                        "L" -> editor.putLong(key, obj.optLong("v", 0L))
                        "F" -> editor.putFloat(key, obj.optDouble("v", 0.0).toFloat())
                        "B" -> editor.putBoolean(key, obj.optBoolean("v", false))
                        "SS" -> {
                            val arr = obj.optJSONArray("v")
                            val set = LinkedHashSet<String>()
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    set.add(arr.optString(i, ""))
                                }
                            }
                            editor.putStringSet(key, set)
                        }
                    }
                }
                editor.apply()
            }

            // Refresh all 6 widgets & reschedule alarms cleanly
            val restoredConfig = MiadPreferences.getInstance(appCtx).readConfig()
            MiadWidgetProvider.updateAllWidgets(appCtx)
            MiadWeatherWidgetProvider.updateAllWidgets(appCtx)
            MiadAdhkarWidgetProvider.updateAllWidgets(appCtx)
            MiadTodayGlanceWidgetProvider.updateAllWidgets(appCtx)
            MiadQuranWirdWidgetProvider.updateAllWidgets(appCtx)
            MiadHadithWidgetProvider.updateAllWidgets(appCtx)
            LivePrayerNotificationHelper.refresh(appCtx)
            MiadAlarmScheduler.scheduleMilestones(appCtx, restoredConfig)
            CompanionAlertScheduler.rescheduleAll(appCtx)
            true
        }.getOrDefault(false)
    }
}
