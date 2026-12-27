package com.omkar.latchgate

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

object TileSync {
    fun refresh(context: Context) {
        val app = context.applicationContext
        runCatching { TileService.requestListeningState(app, ComponentName(app, FocusTileService::class.java)) }
        runCatching { TileService.requestListeningState(app, ComponentName(app, ShieldsTileService::class.java)) }
    }
}

class FocusTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        tileScope.launch {
            val tile = qsTile ?: return@launch
            try {
                val repo = (application as LatchApp).repository.await()
                val prefs = repo.preferences.first()
                val now = System.currentTimeMillis()
                val pomo = prefs.pomodoro()
                val quickEnd = prefs.number("end")
                val active = pomo.isActive || quickEnd > now
                tile.icon = Icon.createWithResource(this@FocusTileService, R.drawable.latch)
                tile.label = if (active) "Focus active" else "Start focus"
                tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= 29) {
                    tile.subtitle = when {
                        pomo.isPaused -> "Paused"
                        pomo.isActive -> {
                            val mins = ((pomo.remainingMillis(now) + 59_999L) / 60_000L).coerceAtLeast(1L)
                            "C${pomo.currentCycle}/${pomo.totalCycles} · ${mins}m"
                        }
                        quickEnd > now -> {
                            val mins = ((quickEnd - now + 59_999L) / 60_000L).coerceAtLeast(1L)
                            "${mins}m left"
                        }
                        else -> "Deep Focus"
                    }
                }
            } catch (_: Exception) {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.label = "LatchGate"
                if (Build.VERSION.SDK_INT >= 29) tile.subtitle = "Unlock phone"
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_DEEP_FOCUS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(
                this, 5001, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

class ShieldsTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateFromVault()
    }

    override fun onClick() {
        super.onClick()
        val toggle = {
            tileScope.launch {
                try {
                    val repo = (application as LatchApp).repository.await()
                    repo.update { it.copy(paused = !it.paused) }
                    repo.syncWidgets()
                } catch (_: Exception) {
                } finally {
                    updateFromVault()
                }
            }
        }
        if (isLocked) unlockAndRun { toggle() } else toggle()
    }

    private fun updateFromVault() {
        tileScope.launch {
            val tile = qsTile ?: return@launch
            try {
                val repo = (application as LatchApp).repository.await()
                val prefs = repo.preferences.first()
                val running = Signals.running.value
                tile.icon = Icon.createWithResource(this@ShieldsTileService, R.drawable.latch)
                tile.label = "LatchGate shields"
                tile.state = if (prefs.paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= 29) {
                    tile.subtitle = when {
                        prefs.paused -> "Paused"
                        running -> "Monitoring"
                        else -> "Unpaused"
                    }
                }
            } catch (_: Exception) {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.label = "LatchGate"
                if (Build.VERSION.SDK_INT >= 29) tile.subtitle = "Unlock phone"
            }
            tile.updateTile()
        }
    }
}
