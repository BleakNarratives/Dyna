package com.example.system

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.DynaAppGraph
import com.example.MainActivity
import com.example.core.bus.EventSeverity
import com.example.core.bus.PetRockMood

/**
 * Android Quick Settings Tile ("Notification Shelf / Tray Presence").
 * Allows the operator to inspect Pet Rock / Dyna sync readiness from the OS shade
 * and jump directly into the Pet Rock 2027 switchboard in one tap.
 */
class DynaTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val repo = DynaAppGraph.getRepository(applicationContext)
        val latest = repo.eventBus.recentEvents.value.firstOrNull()
        qsTile?.apply {
            state = Tile.STATE_ACTIVE
            label = "Dyna Rock"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = latest?.topic ?: "Swarm Ready"
            }
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val repo = DynaAppGraph.getRepository(applicationContext)
        repo.eventBus.emit(
            topic = "os.tile_tap",
            sourceNode = "qs-shelf",
            summary = "Operator summoned Pet Rock 2027 from Quick Settings tray",
            severity = EventSeverity.INFO,
            moodHint = PetRockMood.THINKING
        )

        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                2027,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
