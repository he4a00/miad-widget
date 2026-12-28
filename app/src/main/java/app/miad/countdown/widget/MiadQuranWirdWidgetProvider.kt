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
import app.miad.countdown.data.QuranRepository

class MiadQuranWirdWidgetProvider : AppWidgetProvider() {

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

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MiadQuranWirdWidgetProvider::class.java)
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
            val bm = QuranRepository.getInstance(context).readBookmark()
            val bitmap = QuranWirdWidgetRenderer.render(
                context = context,
                config = config,
                widthPx = widthPx.toInt(),
                heightPx = heightPx.toInt(),
                density = density * scale
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_quran)
            views.setImageViewBitmap(R.id.quran_widget_canvas, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_QURAN)
                putExtra(MainActivity.EXTRA_OPEN_SURAH, bm.surahNumber)
                putExtra(MainActivity.EXTRA_OPEN_AYAH, bm.ayahNumber)
            }
            val openPi = PendingIntent.getActivity(
                context,
                8800 + appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.quran_widget_root, openPi)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
