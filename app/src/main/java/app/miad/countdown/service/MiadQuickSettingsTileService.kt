package app.miad.countdown.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.miad.countdown.MainActivity
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.PrayerEngine

/**
 * Android Quick Settings Tile ("ميعاد" / "Miad"):
 * - Shows next prayer name + live countdown on the tile label/subtitle
 * - Single tap launches Adhkar Focus Reader directly
 * - Long press opens the Prayer tab via ACTION_QS_TILE_PREFERENCES
 */
class MiadQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_ADHKAR)
            putExtra(MainActivity.EXTRA_OPEN_FOCUS_READER, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                8401,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val cfg = MiadPreferences.getInstance(this).readConfig()
        val isArabic = cfg.isArabic
        val now = System.currentTimeMillis()
        val schedule = PrayerEngine.computeForContext(this, now)
        val next = schedule.nextPrayer
        val remMin = ((next.epochMillis - now).coerceAtLeast(0L) / 60_000L).toInt()
        val hrs = remMin / 60
        val mins = remMin % 60
        val remLabel = if (isArabic) {
            val hStr = CountdownCalculator.applyNumeralStyle(hrs.toString(), cfg.numeralStyle)
            val mStr = CountdownCalculator.applyNumeralStyle(mins.toString(), cfg.numeralStyle)
            if (hrs > 0) "${hStr}س ${mStr}د" else "${mStr}د"
        } else {
            if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
        }

        tile.state = Tile.STATE_ACTIVE
        tile.label = if (isArabic) "ميعاد · ${next.name.labelAr}" else "Miad · ${next.name.labelEn}"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isArabic) "باقي $remLabel" else "in $remLabel"
        }
        tile.updateTile()
    }
}
