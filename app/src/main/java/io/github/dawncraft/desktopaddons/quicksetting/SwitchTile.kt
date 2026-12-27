package io.github.dawncraft.desktopaddons.quicksetting

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@RequiresApi(api = Build.VERSION_CODES.N)
abstract class SwitchTile : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        tileScope.launch {
            refresh()
        }
    }

    override fun onClick() {
        val targetState = qsTile?.state == Tile.STATE_INACTIVE
        tileScope.launch {
            if (isAvailable()) {
                setEnabled(targetState)
                onAfterClick()
            }
            refresh()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        tileScope.cancel()
    }

    private suspend fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (isAvailable()) {
            if (isEnabled()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        } else {
            Tile.STATE_UNAVAILABLE
        }
        tile.updateTile()
    }

    protected open suspend fun onAfterClick() = Unit
    protected abstract suspend fun isAvailable(): Boolean
    protected abstract suspend fun isEnabled(): Boolean
    protected abstract suspend fun setEnabled(enabled: Boolean)
}
