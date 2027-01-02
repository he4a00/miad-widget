package app.miad.countdown.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor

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
            val spec = WidgetEditorialCanvas.resolveCanvasSpec(
                context = context,
                options = options,
                defaultWidthDp = 300,
                defaultHeightDp = 76
            )

            val config = MiadPreferences.getInstance(context).readConfig()
            val bm = QuranRepository.getInstance(context).readBookmark()
            val bitmap = QuranWirdWidgetRenderer.render(
                context = context,
                config = config,
                widthPx = spec.widthPx,
                heightPx = spec.heightPx,
                density = spec.density,
                formFactor = spec.formFactor
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_quran)
            views.setImageViewBitmap(R.id.quran_widget_canvas, bitmap)

            views.setViewVisibility(
                R.id.quran_overlay_4x1,
                if (spec.formFactor == WidgetFormFactor.COMPACT_4X1) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.quran_overlay_2x2,
                if (spec.formFactor == WidgetFormFactor.SQUARE_2X2) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.quran_overlay_4x2,
                if (spec.formFactor == WidgetFormFactor.EXPANDED_4X2) View.VISIBLE else View.GONE
            )

            val openPi = PendingIntent.getActivity(
                context,
                8800 + appWidgetId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_QURAN)
                    putExtra(MainActivity.EXTRA_OPEN_SURAH, bm.surahNumber)
                    putExtra(MainActivity.EXTRA_OPEN_AYAH, bm.ayahNumber)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val plusPagePi = PendingIntent.getBroadcast(
                context,
                88100 + appWidgetId,
                Intent(context, MiadQuranWirdWidgetProvider::class.java).apply {
                    action = ACTION_WIRD_PLUS_PAGE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val toggleDonePi = PendingIntent.getBroadcast(
                context,
                88200 + appWidgetId,
                Intent(context, MiadQuranWirdWidgetProvider::class.java).apply {
                    action = ACTION_WIRD_TOGGLE_DONE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.wird_open_4x1, openPi)
            views.setOnClickPendingIntent(R.id.wird_plus_4x1, plusPagePi)
            views.setOnClickPendingIntent(R.id.wird_done_4x1, toggleDonePi)

            views.setOnClickPendingIntent(R.id.wird_open_2x2, openPi)
            views.setOnClickPendingIntent(R.id.wird_plus_2x2, plusPagePi)
            views.setOnClickPendingIntent(R.id.wird_done_2x2, toggleDonePi)

            views.setOnClickPendingIntent(R.id.wird_open_4x2, openPi)
            views.setOnClickPendingIntent(R.id.wird_plus_4x2, plusPagePi)
            views.setOnClickPendingIntent(R.id.wird_done_4x2, toggleDonePi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
