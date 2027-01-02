package app.miad.countdown.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MiadWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
        if (appWidgetIds.isNotEmpty()) {
            MiadAlarmScheduler.scheduleNextMinuteTick(context)
            refreshWeatherAsyncIfNeeded(context)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingleWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            MiadAlarmScheduler.ACTION_TICK,
            ACTION_REFRESH -> {
                updateAllWidgets(context)
                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                MiadAlarmScheduler.scheduleNextMinuteTick(context)
                refreshWeatherAsyncIfNeeded(context, force = intent.action == ACTION_REFRESH)
            }
            ACTION_SHUFFLE_DHIKR -> {
                app.miad.countdown.data.AdhkarRepository.getInstance(context).shuffleNext()
                updateAllWidgets(context)
                MiadAdhkarWidgetProvider.updateAllWidgets(context)
                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
            }
            ACTION_CYCLE_EVENT -> {
                val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val baseConfig = MiadPreferences.getInstance(context).readConfig()
                val eventsRepo = app.miad.countdown.data.CountdownEventsRepository.getInstance(context)
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    eventsRepo.cycleWidgetEvent(widgetId, baseConfig)
                    updateSingleWidget(context, AppWidgetManager.getInstance(context), widgetId)
                } else {
                    updateAllWidgets(context)
                }
                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        MiadAlarmScheduler.scheduleNextMinuteTick(context)
        val config = MiadPreferences.getInstance(context).readConfig()
        MiadAlarmScheduler.scheduleMilestones(context, config)
        refreshWeatherAsyncIfNeeded(context, force = true)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!MiadAlarmScheduler.hasActiveMinuteWidgets(context)) {
            MiadAlarmScheduler.cancelMinuteTicks(context)
        }
    }

    private fun refreshWeatherAsyncIfNeeded(context: Context, force: Boolean = false) {
        val config = MiadPreferences.getInstance(context).readConfig()
        if (!config.showWeather) return
        val repo = WeatherRepository.getInstance(context)
        if (!force && !repo.isCacheStale()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.fetchWeatherIfNeeded(force = force)
                updateAllWidgets(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "app.miad.countdown.ACTION_REFRESH"
        const val ACTION_SHUFFLE_DHIKR = "app.miad.countdown.ACTION_SHUFFLE_DHIKR"
        const val ACTION_CYCLE_EVENT = "app.miad.countdown.ACTION_CYCLE_EVENT"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MiadWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
            MiadAlarmScheduler.scheduleNextMinuteTick(context)
        }

        fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 290)
                .coerceAtLeast(110)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
                .coerceAtLeast(56)

            val sizeMode = WidgetSizeMode.fromDp(minWidthDp, minHeightDp)
            val density = context.resources.displayMetrics.density
            val maxDim = 960f
            var widthPx = minWidthDp * density
            var heightPx = minHeightDp * density
            val scale = minOf(1f, maxDim / maxOf(widthPx, heightPx))
            widthPx *= scale
            heightPx *= scale

            val baseConfig = MiadPreferences.getInstance(context).readConfig()
            val eventsRepo = app.miad.countdown.data.CountdownEventsRepository.getInstance(context)
            val allEvents = eventsRepo.readEvents(baseConfig)
            val config = eventsRepo.resolveConfigForWidget(appWidgetId, baseConfig)
            val snapshot = CountdownCalculator.compute(config)
            val cachedWeather = WeatherRepository.getInstance(context).readCachedWeather()

            val bitmap = WidgetBitmapRenderer.render(
                context = context,
                config = config,
                snapshot = snapshot,
                widthPx = widthPx.toInt(),
                heightPx = heightPx.toInt(),
                sizeMode = sizeMode,
                density = density * scale,
                weather = cachedWeather
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad)
            views.setImageViewBitmap(R.id.widget_canvas, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_COUNTDOWN)
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent)

            // Top title zone -> cycle between saved countdowns right from the home screen (when 2+ exist)
            if (allEvents.size > 1 && (sizeMode == WidgetSizeMode.MEDIUM_4X2 || sizeMode == WidgetSizeMode.WIDE_4X1)) {
                val cycleIntent = Intent(context, MiadWidgetProvider::class.java).apply {
                    action = ACTION_CYCLE_EVENT
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                val cyclePi = PendingIntent.getBroadcast(
                    context,
                    appWidgetId * 10 + 1,
                    cycleIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_cycle_tap_zone, cyclePi)
            } else {
                views.setOnClickPendingIntent(R.id.widget_cycle_tap_zone, openPendingIntent)
            }

            // Bottom Dhikr tap zone -> only shuffle when Dhikr is actually rendered on this widget
            val rendersDhikr = config.showDailyQuote &&
                !config.minimalMode &&
                sizeMode == WidgetSizeMode.MEDIUM_4X2 &&
                config.layoutStyle != app.miad.countdown.data.WidgetLayoutStyle.DAYS_DOT_GRID
            if (rendersDhikr) {
                val shuffleIntent = Intent(context, MiadWidgetProvider::class.java).apply {
                    action = ACTION_SHUFFLE_DHIKR
                }
                val shufflePi = PendingIntent.getBroadcast(
                    context,
                    appWidgetId * 10 + 2,
                    shuffleIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_dhikr_tap_zone, shufflePi)
            } else {
                views.setOnClickPendingIntent(R.id.widget_dhikr_tap_zone, openPendingIntent)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val prefs = context.applicationContext.getSharedPreferences("miad_events_prefs", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        appWidgetIds.forEach { id -> editor.remove("widget_event_$id") }
        editor.apply()
    }
}
