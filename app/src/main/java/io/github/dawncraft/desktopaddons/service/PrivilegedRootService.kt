package io.github.dawncraft.desktopaddons.service

import android.content.Intent
import android.os.IBinder
import com.topjohnwu.superuser.ipc.RootService

class PrivilegedRootService : RootService() {
    override fun onBind(intent: Intent): IBinder = PrivilegeRemoteService(exitOnDestroy = false)

    override fun onUnbind(intent: Intent): Boolean = false
}
