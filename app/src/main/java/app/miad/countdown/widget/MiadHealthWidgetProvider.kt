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
import app.miad.countdown.data.HealthRepository
import app.miad.countdown.data.MiadPreferences

class MiadHealthWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id)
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
        if (intent.action == ACTION_HEALTH_ADD_WATER) {
            HealthRepository.getInstance(context).addWater(250)
            updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_HEALTH_ADD_WATER = "app.miad.countdown.ACTION_HEALTH_ADD_WATER"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MiadHealthWidgetProvider::class.java)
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
            val bitmap = HealthWidgetRenderer.render(
                context = context,
                config = config,
                widthPx = widthPx.toInt(),
                heightPx = heightPx.toInt(),
                density = density * scale
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_health)
            views.setImageViewBitmap(R.id.health_widget_canvas, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_HEALTH)
            }
            val openPi = PendingIntent.getActivity(
                context,
                9100 + appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.health_open_zone_top, openPi)
            views.setOnClickPendingIntent(R.id.health_open_zone_bottom, openPi)

            val addWaterIntent = Intent(context, MiadHealthWidgetProvider::class.java).apply {
                action = ACTION_HEALTH_ADD_WATER
            }
            val addWaterPi = PendingIntent.getBroadcast(
                context,
                9150 + appWidgetId,
                addWaterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.health_add_water_zone, addWaterPi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
