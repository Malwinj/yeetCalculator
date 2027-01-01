package com.malwinj.yeetcalculator.floating

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.malwinj.yeetcalculator.R

/** Quick Settings tile that opens and closes the floating calculator. */
class FloatingTileService : TileService() {
    override fun onStartListening() = showState(FloatingCalcService.isRunning)

    private fun showState(active: Boolean) {
        qsTile?.apply {
            icon = Icon.createWithResource(this@FloatingTileService, R.drawable.ic_floating_tile)
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        if (FloatingCalcService.isRunning) {
            stopService(Intent(this, FloatingCalcService::class.java))
            showState(false)
            return
        }

        val intent = Intent(this, FloatingCalcActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
