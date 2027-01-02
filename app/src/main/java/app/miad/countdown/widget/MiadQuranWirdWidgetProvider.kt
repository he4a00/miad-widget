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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIRD_PLUS_PAGE -> {
                val qRepo = QuranRepository.getInstance(context)
                val bm = qRepo.readBookmark()
                val beforePagesToday = qRepo.readPagesReadToday()
                val nextPage = (bm.page + 1).coerceAtMost(QuranRepository.TOTAL_PAGES)
                qRepo.savePageProgress(nextPage)
                // savePageProgress -> saveBookmark increments pages today when advancing by +1 page;
                // ensure pages today still increments if on page 604 or if bookmark fallback ran.
                if (qRepo.readPagesReadToday() == beforePagesToday) {
                    qRepo.addPagesReadToday(1)
                }
                updateAllWidgets(context)
                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
            }
            ACTION_WIRD_TOGGLE_DONE -> {
                QuranRepository.getInstance(context).toggleWirdCompletedToday()
                updateAllWidgets(context)
                MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_WIRD_PLUS_PAGE = "app.miad.countdown.ACTION_WIRD_PLUS_PAGE"
        const val ACTION_WIRD_TOGGLE_DONE = "app.miad.countdown.ACTION_WIRD_TOGGLE_DONE"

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
            views.setOnClickPendingIntent(R.id.wird_open_zone, openPi)

            val plusPageIntent = Intent(context, MiadQuranWirdWidgetProvider::class.java).apply {
                action = ACTION_WIRD_PLUS_PAGE
            }
            val plusPagePi = PendingIntent.getBroadcast(
                context,
                88100 + appWidgetId,
                plusPageIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.wird_plus_page_zone, plusPagePi)

            val toggleDoneIntent = Intent(context, MiadQuranWirdWidgetProvider::class.java).apply {
                action = ACTION_WIRD_TOGGLE_DONE
            }
            val toggleDonePi = PendingIntent.getBroadcast(
                context,
                88200 + appWidgetId,
                toggleDoneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.wird_done_zone, toggleDonePi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
