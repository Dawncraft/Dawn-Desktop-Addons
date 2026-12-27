package io.github.dawncraft.desktopaddons

import android.app.Application
import com.google.android.filament.utils.Utils as FilamentUtils
import io.github.dawncraft.desktopaddons.broadcast.ZenModeBroadcastReceiver
import io.github.dawncraft.desktopaddons.service.PrivilegeServiceLocator
import io.github.dawncraft.desktopaddons.util.initHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class DAApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppStorage.init(this)
        PrivilegeServiceLocator.init(this)
        initHttpClient(this)
        FilamentUtils.init()
        if (AppStorage.zenModeSwitch) {
            ZenModeBroadcastReceiver.register(this)
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        ZenModeBroadcastReceiver.unregister(this)
    }

    companion object {
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
