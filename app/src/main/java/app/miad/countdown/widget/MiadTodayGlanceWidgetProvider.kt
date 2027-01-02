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
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.widget.WidgetEditorialCanvas.WidgetFormFactor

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
            ACTION_PRAYER_CHECKIN -> {
                val pRepo = PrayerRepository.getInstance(context)
                val checked = pRepo.readCheckedPrayersToday()
                val now = System.currentTimeMillis()
                val sched = PrayerEngine.computeForContext(context, now)
                val activeIqamaPrayer = PrayerEngine.resolveActiveIqama(context, sched, now)
                    ?.prayerName
                    ?.takeIf { !checked.contains(it) }
                val obligatory = PrayerName.entries.filter { it.isObligatory }
                val passedUnchecked = sched.entries
                    .filter { it.name.isObligatory && it.epochMillis <= now && !checked.contains(it.name) }
                    .lastOrNull()?.name
                val target = activeIqamaPrayer ?: passedUnchecked ?: obligatory.firstOrNull { !checked.contains(it) }
                if (target != null) {
                    pRepo.togglePrayerCheckedToday(target)
                }
                updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_SHUFFLE = "app.miad.countdown.ACTION_GLANCE_SHUFFLE"
        const val ACTION_PRAYER_CHECKIN = "app.miad.countdown.ACTION_GLANCE_PRAYER_CHECKIN"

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
            val spec = WidgetEditorialCanvas.resolveCanvasSpec(
                context = context,
                options = options,
                defaultWidthDp = 300,
                defaultHeightDp = 76
            )

            val config = MiadPreferences.getInstance(context).readConfig()
            val weatherRepo = WeatherRepository.getInstance(context)
            val report = weatherRepo.readCachedReport(weatherRepo.getActiveCity().id)

            val bitmap = TodayGlanceWidgetRenderer.render(
                context = context,
                config = config,
                report = report,
                widthPx = spec.widthPx,
                heightPx = spec.heightPx,
                density = spec.density,
                formFactor = spec.formFactor
            )

            val views = RemoteViews(context.packageName, R.layout.widget_miad_glance)
            views.setImageViewBitmap(R.id.glance_widget_canvas, bitmap)

            views.setViewVisibility(
                R.id.glance_overlay_4x1,
                if (spec.formFactor == WidgetFormFactor.COMPACT_4X1) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.glance_overlay_2x2,
                if (spec.formFactor == WidgetFormFactor.SQUARE_2X2) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.glance_overlay_4x2,
                if (spec.formFactor == WidgetFormFactor.EXPANDED_4X2) View.VISIBLE else View.GONE
            )

            val openPrayerPi = PendingIntent.getActivity(
                context,
                6400 + appWidgetId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_PRAYER)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openWeatherPi = PendingIntent.getActivity(
                context,
                6425 + appWidgetId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_WEATHER)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openCountdownPi = PendingIntent.getActivity(
                context,
                6450 + appWidgetId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_COUNTDOWN)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val checkInPi = PendingIntent.getBroadcast(
                context,
                6550 + appWidgetId,
                Intent(context, MiadTodayGlanceWidgetProvider::class.java).apply {
                    action = ACTION_PRAYER_CHECKIN
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // 4x1 bindings
            views.setOnClickPendingIntent(R.id.glance_weather_4x1, openWeatherPi)
            views.setOnClickPendingIntent(R.id.glance_checkin_4x1, checkInPi)
            views.setOnClickPendingIntent(R.id.glance_open_4x1, openPrayerPi)

            // 2x2 bindings
            views.setOnClickPendingIntent(R.id.glance_open_2x2, openPrayerPi)
            views.setOnClickPendingIntent(R.id.glance_checkin_2x2, checkInPi)

            // 4x2 bindings
            views.setOnClickPendingIntent(R.id.glance_open_top_4x2, openPrayerPi)
            views.setOnClickPendingIntent(R.id.glance_checkin_4x2, checkInPi)
            views.setOnClickPendingIntent(R.id.glance_open_mid_4x2, openPrayerPi)
            views.setOnClickPendingIntent(R.id.glance_open_bottom_4x2, openCountdownPi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
