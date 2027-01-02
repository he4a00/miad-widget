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

class MiadAdhkarWidgetProvider : AppWidgetProvider() {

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
        when (intent.action) {
            ACTION_TASBIH_TAP -> {
                val repo = AdhkarRepository.getInstance(context)
                val nextCount = repo.readTasbihCount() + 1
                repo.saveTasbihCount(nextCount)
                app.miad.countdown.data.StructuredAdhkarRepository.getInstance(context).recordTasbihActivity()
                app.miad.countdown.data.SensoryAudioEngine.playTasbihClickIfEnabled(context, nextCount % 33 == 0)
                updateAllWidgets(context)
            }
            ACTION_SHUFFLE -> {
                AdhkarRepository.getInstance(context).shuffleNext()
                updateAllWidgets(context)
                MiadWidgetProvider.updateAllWidgets(context)
                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_TASBIH_TAP = "app.miad.countdown.ACTION_ADHKAR_TASBIH_TAP"
        const val ACTION_SHUFFLE = "app.miad.countdown.ACTION_ADHKAR_SHUFFLE"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MiadAdhkarWidgetProvider::class.java)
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
            val bitmap = AdhkarWidgetRenderer.render(
                context = context,
                config = config,
                widthPx = widthPx.toInt(),
                heightPx = heightPx.toInt(),
                density = density * scale
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_adhkar)
            views.setImageViewBitmap(R.id.adhkar_widget_canvas, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_ADHKAR)
            }
            val openPi = PendingIntent.getActivity(
                context,
                6100 + appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.adhkar_open_zone, openPi)

            val tasbihIntent = Intent(context, MiadAdhkarWidgetProvider::class.java).apply {
                action = ACTION_TASBIH_TAP
            }
            val tasbihPi = PendingIntent.getBroadcast(
                context,
                6200 + appWidgetId,
                tasbihIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.adhkar_tasbih_zone, tasbihPi)

            val shuffleIntent = Intent(context, MiadAdhkarWidgetProvider::class.java).apply {
                action = ACTION_SHUFFLE
            }
            val shufflePi = PendingIntent.getBroadcast(
                context,
                6300 + appWidgetId,
                shuffleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.adhkar_shuffle_zone, shufflePi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
