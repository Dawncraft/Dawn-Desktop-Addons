package io.github.dawncraft.desktopaddons.quicksetting

import android.os.Build
import androidx.annotation.RequiresApi
import io.github.dawncraft.desktopaddons.util.FifthGHelper

@RequiresApi(api = Build.VERSION_CODES.N)
class SwitchFifthGTile : SwitchTile() {
    override suspend fun isAvailable(): Boolean = FifthGHelper.instance?.isFifthGSupported() == true
    override suspend fun isEnabled(): Boolean = FifthGHelper.instance?.isFifthGEnabled() == true
    override suspend fun setEnabled(enabled: Boolean) {
        FifthGHelper.instance?.setFifthGEnabled(enabled)
    }
}
