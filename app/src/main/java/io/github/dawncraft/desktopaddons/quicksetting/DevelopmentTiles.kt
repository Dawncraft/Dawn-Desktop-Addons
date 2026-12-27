package io.github.dawncraft.desktopaddons.quicksetting

import android.os.Build
import androidx.annotation.RequiresApi
import io.github.dawncraft.desktopaddons.service.PrivilegeServiceLocator
import io.github.dawncraft.desktopaddons.util.isDevelopmentSettingsEnabled

@RequiresApi(api = Build.VERSION_CODES.N)
abstract class DevelopmentTiles : SwitchTile() {
    protected val privilegeService = PrivilegeServiceLocator.service

    override suspend fun onAfterClick() {
        privilegeService.pokeSystemProps()
    }

    override suspend fun isAvailable(): Boolean =
        isDevelopmentSettingsEnabled(privilegeService) && privilegeService.isAvailable()

    class ShowLayout : DevelopmentTiles() {
        override suspend fun isEnabled(): Boolean =
            privilegeService.getSystemProperty("debug.layout", "false").toBoolean()

        override suspend fun setEnabled(enabled: Boolean) {
            privilegeService.setSystemProperty("debug.layout", enabled.toString())
        }
    }
}
