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
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.SensoryAudioEngine
import app.miad.countdown.data.StructuredAdhkarRepository
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor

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
                StructuredAdhkarRepository.getInstance(context).recordTasbihActivity()
                SensoryAudioEngine.playTasbihClickIfEnabled(context, nextCount % 33 == 0)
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
            val spec = WidgetEditorialCanvas.resolveCanvasSpec(
                context = context,
                options = options,
                defaultWidthDp = 300,
                defaultHeightDp = 76
            )

            val config = MiadPreferences.getInstance(context).readConfig()
            val bitmap = AdhkarWidgetRenderer.render(
                context = context,
                config = config,
                widthPx = spec.widthPx,
                heightPx = spec.heightPx,
                density = spec.density,
                formFactor = spec.formFactor
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_adhkar)
            views.setImageViewBitmap(R.id.adhkar_widget_canvas, bitmap)

            views.setViewVisibility(
                R.id.adhkar_overlay_4x1,
                if (spec.formFactor == WidgetFormFactor.COMPACT_4X1) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.adhkar_overlay_2x2,
                if (spec.formFactor == WidgetFormFactor.SQUARE_2X2) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.adhkar_overlay_4x2,
                if (spec.formFactor == WidgetFormFactor.EXPANDED_4X2) View.VISIBLE else View.GONE
            )

            val openPi = PendingIntent.getActivity(
                context,
                6100 + appWidgetId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_ADHKAR)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val tasbihPi = PendingIntent.getBroadcast(
                context,
                6200 + appWidgetId,
                Intent(context, MiadAdhkarWidgetProvider::class.java).apply {
                    action = ACTION_TASBIH_TAP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val shufflePi = PendingIntent.getBroadcast(
                context,
                6300 + appWidgetId,
                Intent(context, MiadAdhkarWidgetProvider::class.java).apply {
                    action = ACTION_SHUFFLE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.adhkar_tasbih_4x1, tasbihPi)
            views.setOnClickPendingIntent(R.id.adhkar_shuffle_4x1, shufflePi)
            views.setOnClickPendingIntent(R.id.adhkar_open_4x1, openPi)

            views.setOnClickPendingIntent(R.id.adhkar_open_top_2x2, openPi)
            views.setOnClickPendingIntent(R.id.adhkar_tasbih_2x2, tasbihPi)
            views.setOnClickPendingIntent(R.id.adhkar_shuffle_2x2, shufflePi)
            views.setOnClickPendingIntent(R.id.adhkar_open_bot_2x2, openPi)

            views.setOnClickPendingIntent(R.id.adhkar_open_top_4x2, openPi)
            views.setOnClickPendingIntent(R.id.adhkar_tasbih_4x2, tasbihPi)
            views.setOnClickPendingIntent(R.id.adhkar_open_body_4x2, openPi)
            views.setOnClickPendingIntent(R.id.adhkar_shuffle_4x2, shufflePi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
