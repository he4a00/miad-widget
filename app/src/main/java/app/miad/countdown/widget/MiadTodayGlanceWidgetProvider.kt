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
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.WeatherRepository

class MiadTodayGlanceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id)
        }
        if (appWidgetIds.isNotEmpty()) {
            MiadAlarmScheduler.scheduleNextMinuteTick(context)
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

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        MiadAlarmScheduler.scheduleNextMinuteTick(context)
        WeatherAlertScheduler.scheduleWeatherRefresh(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!MiadAlarmScheduler.hasActiveMinuteWidgets(context)) {
            MiadAlarmScheduler.cancelMinuteTicks(context)
        }
        if (!WeatherAlertScheduler.hasActiveWeatherWidgets(context)) {
            WeatherAlertScheduler.cancelWeatherRefresh(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_SHUFFLE -> {
                AdhkarRepository.getInstance(context).shuffleNext()
                updateAllWidgets(context)
                MiadWidgetProvider.updateAllWidgets(context)
                MiadAdhkarWidgetProvider.updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_SHUFFLE = "app.miad.countdown.ACTION_GLANCE_SHUFFLE"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MiadTodayGlanceWidgetProvider::class.java)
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
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 290).coerceAtLeast(220)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130).coerceAtLeast(100)

            val density = context.resources.displayMetrics.density
            val maxDim = 960f
            var widthPx = minWidthDp * density
            var heightPx = minHeightDp * density
            val scale = minOf(1f, maxDim / maxOf(widthPx, heightPx))
            widthPx *= scale
            heightPx *= scale

            val config = MiadPreferences.getInstance(context).readConfig()
            val weatherRepo = WeatherRepository.getInstance(context)
            val report = weatherRepo.readCachedReport(weatherRepo.getActiveCity().id)

            val bitmap = TodayGlanceWidgetRenderer.render(
                context = context,
                config = config,
                report = report,
                widthPx = widthPx.toInt(),
                heightPx = heightPx.toInt(),
                density = density * scale
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_glance)
            views.setImageViewBitmap(R.id.glance_widget_canvas, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_PRAYER)
            }
            val openPi = PendingIntent.getActivity(
                context,
                6400 + appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.glance_widget_root, openPi)

            val shuffleIntent = Intent(context, MiadTodayGlanceWidgetProvider::class.java).apply {
                action = ACTION_SHUFFLE
            }
            val shufflePi = PendingIntent.getBroadcast(
                context,
                6500 + appWidgetId,
                shuffleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.glance_dhikr_tap_zone, shufflePi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
