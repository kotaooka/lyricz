package io.github.kotaooka.lyricz.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.annotation.SuppressLint
import android.os.Build
import kotlinx.coroutines.runBlocking
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.kotaooka.lyricz.LyriczApp
import io.github.kotaooka.lyricz.SheetActivity
import io.github.kotaooka.lyricz.overlay.FloatingActivity
import io.github.kotaooka.lyricz.overlay.OverlayService

class LyricsTileService : TileService() {
    private val opensFloating get() = (application as LyriczApp).settings.settings.value.tileOpensFloating

    override fun onStartListening() {
        qsTile?.apply {
            state = if (TileAction.active(opensFloating, OverlayService.running.value)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        val opens = runBlocking { (application as LyriczApp).settings.load().tileOpensFloating }
        when (TileAction.of(opens, OverlayService.running.value)) {
            TileAction.OpenSheet -> open(SheetActivity::class.java)
            TileAction.StartFloating -> open(FloatingActivity::class.java)
            TileAction.StopFloating -> OverlayService.stop(this)
        }
    }

    private fun open(activity: Class<*>) {
        val intent = Intent(this, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            startActivityAndCollapse(pending)
        } else {
            startOld(intent)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startOld(intent: Intent) = startActivityAndCollapse(intent)

    companion object {
        fun refresh(context: Context) {
            requestListeningState(context, ComponentName(context, LyricsTileService::class.java))
        }
    }
}
