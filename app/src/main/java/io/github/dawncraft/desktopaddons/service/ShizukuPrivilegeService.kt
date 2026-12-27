package io.github.dawncraft.desktopaddons.service

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import io.github.dawncraft.desktopaddons.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private const val PERMISSION_REQUEST_CODE = 233

class ShizukuPrivilegeService(
    context: Context,
) : BinderPrivilegeService() {
    private val appContext = context.applicationContext

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, PrivilegeRemoteService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("privilege")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    override val provider: PrivilegeProvider = PrivilegeProvider.Shizuku

    override suspend fun checkStatus(): PrivilegeStatus = runCatching {
        when {
            !Shizuku.pingBinder() -> PrivilegeStatus.Unavailable
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                PrivilegeStatus.Granted(Shizuku.getVersion())
            else -> PrivilegeStatus.NoPermission
        }
    }.getOrDefault(PrivilegeStatus.Unavailable)

    override fun observeStatus(onChanged: (Boolean) -> Unit): () -> Unit {
        val stopObserving = super.observeStatus(onChanged)
        val received = Shizuku.OnBinderReceivedListener { onChanged(true) }
        val dead = Shizuku.OnBinderDeadListener { onChanged(false) }
        Shizuku.addBinderReceivedListener(received)
        Shizuku.addBinderDeadListener(dead)
        return {
            stopObserving()
            Shizuku.removeBinderReceivedListener(received)
            Shizuku.removeBinderDeadListener(dead)
        }
    }

    override suspend fun requestPermission(): Boolean {
        if (!Shizuku.pingBinder()) return false
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
        if (Shizuku.shouldShowRequestPermissionRationale()) return false

        val result = CompletableDeferred<Boolean>()
        val permission = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == PERMISSION_REQUEST_CODE) {
                result.complete(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        val dead = Shizuku.OnBinderDeadListener { result.complete(false) }
        val handler = Handler(Looper.getMainLooper())
        Shizuku.addRequestPermissionResultListener(permission, handler)
        Shizuku.addBinderDeadListener(dead, handler)
        try {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            return result.await()
        } finally {
            Shizuku.removeRequestPermissionResultListener(permission)
            Shizuku.removeBinderDeadListener(dead)
        }
    }

    override suspend fun bindRemote(connection: ServiceConnection) {
        withContext(Dispatchers.Main.immediate) {
            Shizuku.bindUserService(userServiceArgs, connection)
        }
    }

    override fun unbindRemote(connection: ServiceConnection) {
        if (Shizuku.pingBinder()) {
            Shizuku.unbindUserService(userServiceArgs, connection, true)
        }
    }
}
