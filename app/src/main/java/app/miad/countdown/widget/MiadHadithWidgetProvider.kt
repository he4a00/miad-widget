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
import app.miad.countdown.data.HadithRepository
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor

class MiadHadithWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_HADITH_SHUFFLE) {
            HadithRepository.getInstance(context).shuffleDailyHadith()
            updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_HADITH_SHUFFLE = "app.miad.countdown.ACTION_HADITH_SHUFFLE"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MiadHadithWidgetProvider::class.java)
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
                defaultHeightDp = 148
            )

            val config = MiadPreferences.getInstance(context).readConfig()
            val hadith = HadithRepository.getInstance(context).dailyHadith()
            val bitmap = HadithWidgetRenderer.render(
                context = context,
                config = config,
                widthPx = spec.widthPx,
                heightPx = spec.heightPx,
                density = spec.density,
                formFactor = spec.formFactor
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_hadith)
            views.setImageViewBitmap(R.id.hadith_widget_canvas, bitmap)

            val isCompact4x1 = spec.formFactor == WidgetFormFactor.COMPACT_4X1
            views.setViewVisibility(R.id.hadith_overlay_4x1, if (isCompact4x1) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.hadith_overlay_tall, if (!isCompact4x1) View.VISIBLE else View.GONE)

            val openPi = PendingIntent.getActivity(
                context,
                8900 + appWidgetId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_HADITH)
                    if (hadith != null) {
                        putExtra(MainActivity.EXTRA_OPEN_HADITH_ID, hadith.id)
                    }
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val shufflePi = PendingIntent.getBroadcast(
                context,
                8950 + appWidgetId,
                Intent(context, MiadHadithWidgetProvider::class.java).apply {
                    action = ACTION_HADITH_SHUFFLE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.hadith_shuffle_4x1, shufflePi)
            views.setOnClickPendingIntent(R.id.hadith_open_4x1, openPi)

            views.setOnClickPendingIntent(R.id.hadith_shuffle_zone_left, shufflePi)
            views.setOnClickPendingIntent(R.id.hadith_open_zone_top, openPi)
            views.setOnClickPendingIntent(R.id.hadith_open_zone_body, openPi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
