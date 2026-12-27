package io.github.dawncraft.desktopaddons.service

import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class SystemPrivilegeService private constructor(
    context: Context,
) : AidlPrivilegeService() {
    private val resolver = context.applicationContext.contentResolver
    private val service = PrivilegeRemoteService(exitOnDestroy = false)

    override val provider: PrivilegeProvider = PrivilegeProvider.System

    override suspend fun checkStatus(): PrivilegeStatus = PrivilegeStatus.Granted()
    override suspend fun requestPermission(): Boolean = true
    override suspend fun getService(bind: Boolean): IPrivilegeService = service
    override fun disconnect() = Unit

    override suspend fun getGlobalSetting(key: String): String? = withContext(Dispatchers.IO) {
        Settings.Global.getString(resolver, key)
    }

    companion object {
        fun create(context: Context): SystemPrivilegeService? {
            if (Process.myUid() != Process.SYSTEM_UID) return null
            val supported = runCatching {
                context.packageManager.checkSignatures(context.packageName, "android") == PackageManager.SIGNATURE_MATCH &&
                    File("/proc/self/attr/current").readText().startsWith("u:r:system_app:")
            }.getOrDefault(false)
            return if (supported) SystemPrivilegeService(context) else null
        }
    }
}
