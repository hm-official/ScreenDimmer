package com.hm.dimmer

import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class DimTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivityAndCollapse(i)
            return
        }
        if (Prefs.enabled(this)) DimService.stop(this) else DimService.start(this)
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        t.state = if (Prefs.enabled(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "স্ক্রিন ডিমার"
        t.updateTile()
    }
}
