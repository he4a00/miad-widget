package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class EventRecurrence(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    NONE("none", "مرة واحدة", "Once"),
    MONTHLY("monthly", "شهري ↻", "Monthly ↻"),
    YEARLY("yearly", "سنوي ↻", "Yearly ↻");

    companion object {
        fun fromId(raw: String?): EventRecurrence =
            entries.firstOrNull { it.id == raw } ?: NONE
    }
}

data class CountdownEvent(
    val id: String,
    val title: String,
    val targetEpochMillis: Long,
    val startEpochMillis: Long,
    val celebrationMessage: String = MiadConfig.DEFAULT_CELEBRATION_AR,
    val customAccentArgb: Int? = null,
    val isPrimary: Boolean = false,
    val icon: String = "",
    val note: String = "",
    val recurrence: EventRecurrence = EventRecurrence.NONE
)

class CountdownEventsRepository private constructor(private val context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Automatically rolls a recurring Monthly/Yearly event forward to the next future
     * occurrence once its target timestamp has passed, keeping the progress bar fresh.
     */
    private fun rollForwardIfNeeded(event: CountdownEvent, nowMillis: Long): Pair<CountdownEvent, Boolean> {
        if (event.recurrence == EventRecurrence.NONE || event.targetEpochMillis > nowMillis) {
            return event to false
        }
        val cal = Calendar.getInstance().apply { timeInMillis = event.targetEpochMillis }
        var prevTarget = event.targetEpochMillis
        var guard = 0
        while (cal.timeInMillis <= nowMillis && guard < 1200) {
            prevTarget = cal.timeInMillis
            when (event.recurrence) {
                EventRecurrence.MONTHLY -> cal.add(Calendar.MONTH, 1)
                EventRecurrence.YEARLY -> cal.add(Calendar.YEAR, 1)
                EventRecurrence.NONE -> break
            }
            guard++
        }
        val rolled = event.copy(
            targetEpochMillis = cal.timeInMillis,
            startEpochMillis = prevTarget
        )
        return rolled to true
    }

    fun readEvents(primaryConfig: MiadConfig = MiadPreferences.getInstance(context).readConfig()): List<CountdownEvent> {
        val now = System.currentTimeMillis()
        val primaryRecurrence = EventRecurrence.fromId(prefs.getString(KEY_PRIMARY_RECURRENCE, null))
        val rawPrimary = CountdownEvent(
            id = PRIMARY_EVENT_ID,
            title = primaryConfig.title,
            targetEpochMillis = primaryConfig.targetEpochMillis,
            startEpochMillis = primaryConfig.startEpochMillis,
            celebrationMessage = primaryConfig.celebrationMessage,
            customAccentArgb = primaryConfig.customAccentArgb,
            isPrimary = true,
            icon = prefs.getString(KEY_PRIMARY_ICON, "") ?: "",
            note = prefs.getString(KEY_PRIMARY_NOTE, "") ?: "",
            recurrence = primaryRecurrence
        )
        val (primary, primaryRolled) = rollForwardIfNeeded(rawPrimary, now)
        if (primaryRolled) {
            val miadPrefs = MiadPreferences.getInstance(context)
            miadPrefs.saveConfig(
                primaryConfig.copy(
                    targetEpochMillis = primary.targetEpochMillis,
                    startEpochMillis = primary.startEpochMillis
                )
            )
        }

        val raw = prefs.getString(KEY_EVENTS_JSON, null) ?: return listOf(primary)
        var anyExtraRolled = false
        val extras = try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.getString("id")
                    if (id == PRIMARY_EVENT_ID) continue
                    val rawEvt = CountdownEvent(
                        id = id,
                        title = o.getString("title"),
                        targetEpochMillis = o.getLong("target"),
                        startEpochMillis = o.optLong("start", now),
                        celebrationMessage = o.optString("celebration", MiadConfig.DEFAULT_CELEBRATION_AR),
                        customAccentArgb = if (o.has("accent") && !o.isNull("accent")) o.getInt("accent") else null,
                        isPrimary = false,
                        icon = o.optString("icon", ""),
                        note = o.optString("note", ""),
                        recurrence = EventRecurrence.fromId(o.optString("recurrence", "none"))
                    )
                    val (rolledEvt, didRoll) = rollForwardIfNeeded(rawEvt, now)
                    if (didRoll) anyExtraRolled = true
                    add(rolledEvt)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
        if (anyExtraRolled) {
            saveExtraEvents(extras)
        }
        return listOf(primary) + extras
    }

    fun addEvent(
        title: String,
        targetEpochMillis: Long,
        startEpochMillis: Long = System.currentTimeMillis(),
        celebrationMessage: String = MiadConfig.DEFAULT_CELEBRATION_AR,
        customAccentArgb: Int? = null,
        explicitId: String? = null,
        icon: String = "",
        note: String = "",
        recurrence: EventRecurrence = EventRecurrence.NONE
    ): CountdownEvent {
        val cleanTitle = title.trim().ifBlank { MiadConfig.DEFAULT_TITLE_AR }
        val existing = readEvents().filterNot { it.isPrimary }.toMutableList()
        val id = explicitId ?: "evt_${System.currentTimeMillis()}"
        existing.removeAll { it.id == id }
        val event = CountdownEvent(
            id = id,
            title = cleanTitle,
            targetEpochMillis = targetEpochMillis,
            startEpochMillis = startEpochMillis,
            celebrationMessage = celebrationMessage,
            customAccentArgb = customAccentArgb,
            isPrimary = false,
            icon = icon.trim(),
            note = note.trim(),
            recurrence = recurrence
        )
        existing.add(event)
        saveExtraEvents(existing)
        setActiveEventId(event.id)
        return event
    }

    fun updateEvent(event: CountdownEvent) {
        if (event.isPrimary || event.id == PRIMARY_EVENT_ID) {
            val miadPrefs = MiadPreferences.getInstance(context)
            val cfg = miadPrefs.readConfig()
            miadPrefs.saveConfig(
                cfg.copy(
                    title = event.title,
                    targetEpochMillis = event.targetEpochMillis,
                    startEpochMillis = event.startEpochMillis,
                    celebrationMessage = event.celebrationMessage,
                    customAccentArgb = event.customAccentArgb
                )
            )
            prefs.edit()
                .putString(KEY_PRIMARY_ICON, event.icon.trim())
                .putString(KEY_PRIMARY_NOTE, event.note.trim())
                .putString(KEY_PRIMARY_RECURRENCE, event.recurrence.id)
                .apply()
            return
        }
        val list = readEvents().filterNot { it.isPrimary }.map {
            if (it.id == event.id) event else it
        }
        saveExtraEvents(list)
    }

    fun deleteEvent(id: String) {
        if (id == PRIMARY_EVENT_ID) return
        val list = readEvents().filterNot { it.isPrimary || it.id == id }
        saveExtraEvents(list)
        if (readActiveEventId() == id) {
            setActiveEventId(PRIMARY_EVENT_ID)
        }
    }

    fun readActiveEventId(): String = prefs.getString(KEY_ACTIVE_EVENT_ID, PRIMARY_EVENT_ID) ?: PRIMARY_EVENT_ID

    fun setActiveEventId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_EVENT_ID, id).apply()
    }

    fun getActiveEvent(primaryConfig: MiadConfig = MiadPreferences.getInstance(context).readConfig()): CountdownEvent {
        val all = readEvents(primaryConfig)
        val activeId = readActiveEventId()
        return all.firstOrNull { it.id == activeId } ?: all.first()
    }

    fun readWidgetEventId(appWidgetId: Int): String? {
        val v = prefs.getString("widget_event_$appWidgetId", null)
        return if (v.isNullOrBlank()) null else v
    }

    fun setWidgetEventId(appWidgetId: Int, eventId: String?) {
        if (eventId.isNullOrBlank()) {
            prefs.edit().remove("widget_event_$appWidgetId").apply()
        } else {
            prefs.edit().putString("widget_event_$appWidgetId", eventId).apply()
        }
    }

    /**
     * Cycles the given home-screen widget to the next saved countdown without opening the app.
     */
    fun cycleWidgetEvent(appWidgetId: Int, baseConfig: MiadConfig): CountdownEvent {
        val all = readEvents(baseConfig)
        if (all.size <= 1) return all.first()
        val currentId = readWidgetEventId(appWidgetId) ?: getActiveEvent(baseConfig).id
        val currentIdx = all.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        val next = all[(currentIdx + 1) % all.size]
        setWidgetEventId(appWidgetId, next.id)
        return next
    }

    fun resolveConfigForEvent(baseConfig: MiadConfig, event: CountdownEvent): MiadConfig {
        val decoratedTitle = if (event.icon.isNotBlank()) "${event.icon} ${event.title}" else event.title
        if (event.isPrimary) return baseConfig.copy(
            title = decoratedTitle,
            targetEpochMillis = event.targetEpochMillis,
            startEpochMillis = event.startEpochMillis
        )
        return baseConfig.copy(
            title = decoratedTitle,
            targetEpochMillis = event.targetEpochMillis,
            startEpochMillis = event.startEpochMillis,
            celebrationMessage = event.celebrationMessage,
            customAccentArgb = event.customAccentArgb ?: baseConfig.customAccentArgb
        )
    }

    fun resolveConfigForWidget(appWidgetId: Int, baseConfig: MiadConfig): MiadConfig {
        val all = readEvents(baseConfig)
        val pinnedId = readWidgetEventId(appWidgetId)
        val chosen = if (pinnedId != null) {
            all.firstOrNull { it.id == pinnedId } ?: getActiveEvent(baseConfig)
        } else {
            getActiveEvent(baseConfig)
        }
        return resolveConfigForEvent(baseConfig, chosen)
    }

    private fun saveExtraEvents(list: List<CountdownEvent>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("target", e.targetEpochMillis)
                    put("start", e.startEpochMillis)
                    put("celebration", e.celebrationMessage)
                    if (e.customAccentArgb != null) put("accent", e.customAccentArgb)
                    if (e.icon.isNotBlank()) put("icon", e.icon)
                    if (e.note.isNotBlank()) put("note", e.note)
                    if (e.recurrence != EventRecurrence.NONE) put("recurrence", e.recurrence.id)
                }
            )
        }
        prefs.edit().putString(KEY_EVENTS_JSON, arr.toString()).apply()
    }

    companion object {
        const val PRIMARY_EVENT_ID = "primary_feb1"
        private const val PREFS_NAME = "miad_events_prefs"
        private const val KEY_EVENTS_JSON = "extra_events_json"
        private const val KEY_ACTIVE_EVENT_ID = "active_event_id"
        private const val KEY_PRIMARY_ICON = "primary_event_icon"
        private const val KEY_PRIMARY_NOTE = "primary_event_note"
        private const val KEY_PRIMARY_RECURRENCE = "primary_event_recurrence"

        @Volatile
        private var instance: CountdownEventsRepository? = null

        fun getInstance(context: Context): CountdownEventsRepository {
            return instance ?: synchronized(this) {
                instance ?: CountdownEventsRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
