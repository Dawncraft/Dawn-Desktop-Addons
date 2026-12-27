package io.github.dawncraft.desktopaddons.service

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.RemoteException
import android.util.Log
import androidx.annotation.Keep
import io.github.dawncraft.desktopaddons.BuildConfig
import kotlin.system.exitProcess

@Keep
@SuppressLint("PrivateApi")
class PrivilegeRemoteService(
    private val exitOnDestroy: Boolean,
) : IPrivilegeService.Stub() {
    private var providerHeld = false

    @Keep
    constructor() : this(exitOnDestroy = true)

    override fun destroy() {
        if (exitOnDestroy) {
            exitProcess(0)
        }
    }

    override fun getGlobalSetting(key: String): String? = runCatching {
        val process = ProcessBuilder("/system/bin/cmd", "settings", "get", "global", key)
            .redirectErrorStream(true)
            .start()
        val value = process.inputStream.bufferedReader().use { it.readText().trimEnd() }
        if (process.waitFor() == 0 && value != "null") value else null
    }.getOrNull()

    override fun getSystemProperty(key: String, def: String): String = runCatching {
        val clazz = Class.forName("android.os.SystemProperties")
        clazz.getMethod("get", String::class.java, String::class.java).invoke(null, key, def) as? String
    }.getOrNull() ?: def

    override fun setSystemProperty(key: String, value: String) {
        runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            clazz.getMethod("set", String::class.java, String::class.java).invoke(null, key, value)
        }.onFailure {
            Log.e(TAG, "Failed to set property $key", it)
        }
    }

    override fun pokeSystemProps() {
        val services = listServices() ?: return
        for (service in services) {
            val binder = checkService(service) ?: continue
            val data = Parcel.obtain()
            try {
                binder.transact(SYSPROPS_TRANSACTION, data, null, 0)
            } catch (_: RemoteException) {
            } catch (e: Exception) {
                Log.i(TAG, "Service '$service' failed to poke", e)
            } finally {
                data.recycle()
            }
        }
    }

    @Synchronized
    override fun setProviderHeld(held: Boolean): Boolean {
        if (providerHeld == held) return true
        return runCatching {
            val userId = Binder.getCallingUid() / PER_USER_RANGE
            val getService = ActivityManager::class.java.getMethod("getService")
            val manager = getService.invoke(null)
            if (held) {
                val acquire = getService.returnType.getMethod(
                    "getContentProviderExternal",
                    String::class.java, Int::class.javaPrimitiveType, IBinder::class.java, String::class.java,
                )
                if (acquire.invoke(manager, AUTHORITY, userId, this, TAG) == null) return false
            } else {
                val release = getService.returnType.getMethod(
                    "removeContentProviderExternalAsUser",
                    String::class.java, IBinder::class.java, Int::class.javaPrimitiveType,
                )
                release.invoke(manager, AUTHORITY, this, userId)
            }
            providerHeld = held
            true
        }.onFailure {
            Log.e(TAG, "Failed to change provider hold", it)
        }.getOrDefault(false)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == TRANSACT_REMOTE_CODE) {
            data.enforceInterface(INTERFACE_DESCRIPTOR)
            val target = data.readStrongBinder()
            val targetCode = data.readInt()
            val targetFlags = data.readInt()
            val targetData = Parcel.obtain()
            val targetReply = if (reply != null) Parcel.obtain() else null
            try {
                targetData.appendFrom(data, data.dataPosition(), data.dataAvail())
                target.transact(targetCode, targetData, targetReply, targetFlags)
                if (reply != null && targetReply != null) {
                    reply.appendFrom(targetReply, 0, targetReply.dataSize())
                }
            } finally {
                targetData.recycle()
                targetReply?.recycle()
            }
            return true
        }
        return super.onTransact(code, data, reply, flags)
    }

    private fun listServices(): Array<String>? = runCatching {
        val clazz = Class.forName("android.os.ServiceManager")
        @Suppress("UNCHECKED_CAST")
        clazz.getMethod("listServices").invoke(null) as? Array<String>
    }.getOrNull()

    private fun checkService(service: String): IBinder? = runCatching {
        val clazz = Class.forName("android.os.ServiceManager")
        clazz.getMethod("checkService", String::class.java).invoke(null, service) as? IBinder
    }.getOrNull()

    companion object {
        private const val TAG = "PrivilegeRemoteService"
        private const val AUTHORITY = "${BuildConfig.APPLICATION_ID}.shizuku"
        private const val PER_USER_RANGE = 100_000
        private const val SYSPROPS_TRANSACTION = ('_'.code shl 24) or ('S'.code shl 16) or ('P'.code shl 8) or 'R'.code
        const val TRANSACT_REMOTE_CODE = FIRST_CALL_TRANSACTION + 100
        val INTERFACE_DESCRIPTOR: String = IPrivilegeService::class.java.name
    }
}
