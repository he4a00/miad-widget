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
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MiadWeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
        if (appWidgetIds.isNotEmpty()) {
            WeatherAlertScheduler.scheduleWeatherRefresh(context)
            refreshWeatherAsync(context, force = false)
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
            ACTION_WEATHER_TICK,
            ACTION_WEATHER_REFRESH -> {
                updateAllWidgets(context)
                WeatherAlertScheduler.scheduleWeatherRefresh(context)
                refreshWeatherAsync(context, force = intent.action == ACTION_WEATHER_REFRESH)
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WeatherAlertScheduler.scheduleWeatherRefresh(context)
        val wCfg = WeatherRepository.getInstance(context).readWeatherWidgetConfig()
        WeatherAlertScheduler.scheduleMorningBrief(context, wCfg.alertMorningBrief)
        refreshWeatherAsync(context, force = true)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!WeatherAlertScheduler.hasActiveWeatherWidgets(context)) {
            WeatherAlertScheduler.cancelWeatherRefresh(context)
        }
    }

    private fun refreshWeatherAsync(context: Context, force: Boolean) {
        val repo = WeatherRepository.getInstance(context)
        val city = repo.getActiveCity()
        if (!force && !repo.isCacheStale(city.id)) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Never overwrite an accurate GPS city with an ISP IP fallback during background refreshes
                val report = repo.fetchFullReport(city, force = force, allowIpFallback = false)
                updateAllWidgets(appContext)
                MiadWidgetProvider.updateAllWidgets(appContext)
                MiadTodayGlanceWidgetProvider.updateAllWidgets(appContext)
                if (report != null) {
                    WeatherAlertScheduler.evaluateLiveAlerts(appContext, report)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_WEATHER_TICK = "app.miad.countdown.ACTION_WEATHER_TICK"
        const val ACTION_WEATHER_REFRESH = "app.miad.countdown.ACTION_WEATHER_REFRESH"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MiadWeatherWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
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

            val sizeMode = WeatherWidgetSizeMode.fromDp(minWidthDp, minHeightDp)
            val density = context.resources.displayMetrics.density
            val maxDim = 980f
            var widthPx = minWidthDp * density
            var heightPx = minHeightDp * density
            val scale = minOf(1f, maxDim / maxOf(widthPx, heightPx))
            widthPx *= scale
            heightPx *= scale

            val countdownConfig = MiadPreferences.getInstance(context).readConfig()
            val repo = WeatherRepository.getInstance(context)
            val weatherConfig = repo.readWeatherWidgetConfig()
            val report = repo.readCachedReport(repo.getActiveCity().id)

            val bitmap = WeatherWidgetRenderer.render(
                context = context,
                countdownConfig = countdownConfig,
                weatherConfig = weatherConfig,
                report = report,
                widthPx = widthPx.toInt(),
                heightPx = heightPx.toInt(),
                sizeMode = sizeMode,
                density = density * scale
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_weather)
            views.setImageViewBitmap(R.id.weather_widget_canvas, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_WEATHER)
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                5000 + appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.weather_widget_root, openPendingIntent)

            val refreshIntent = Intent(context, MiadWeatherWidgetProvider::class.java).apply {
                action = ACTION_WEATHER_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context,
                9500 + appWidgetId,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.weather_widget_refresh_zone, refreshPi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
