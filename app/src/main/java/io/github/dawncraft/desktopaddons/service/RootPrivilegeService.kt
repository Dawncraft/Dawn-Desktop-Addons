package io.github.dawncraft.desktopaddons.service

import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.Looper
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ipc.RootService
import io.github.dawncraft.desktopaddons.AppStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RootPrivilegeService(
    context: Context,
) : BinderPrivilegeService() {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceIntent by lazy {
        Intent(appContext, PrivilegedRootService::class.java)
    }

    override val provider: PrivilegeProvider = PrivilegeProvider.Root

    override suspend fun checkStatus(): PrivilegeStatus = withContext(Dispatchers.IO) {
        val restore = AppStorage.restoreRootAccess
        val granted = Shell.isAppGrantedRoot() ?: (restore && Shell.getShell().isRoot)
        if (restore != granted) AppStorage.restoreRootAccess = granted
        if (granted) PrivilegeStatus.Granted() else PrivilegeStatus.NoPermission
    }

    override suspend fun requestPermission(): Boolean = withContext(Dispatchers.IO) {
        val cached = Shell.getCachedShell()
        if (cached != null && !cached.isRoot) {
            try {
                cached.close()
            } catch (_: Throwable) {
            }
        }
        Shell.getShell().isRoot
    }

    override suspend fun bindRemote(connection: ServiceConnection) {
        withContext(Dispatchers.Main.immediate) {
            RootService.bind(serviceIntent, connection)
        }
    }

    override fun unbindRemote(connection: ServiceConnection) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            RootService.unbind(connection)
        } else {
            mainHandler.post {
                try {
                    RootService.unbind(connection)
                } catch (_: Throwable) {
                }
            }
        }
    }
}
