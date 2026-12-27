package io.github.dawncraft.desktopaddons.service

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Parcel
import android.os.RemoteException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.CopyOnWriteArraySet

enum class PrivilegeProvider(val id: Int) {
    None(-1),
    Shizuku(0),
    Root(1),
    System(2),
}

sealed interface PrivilegeStatus {
    data object Unavailable : PrivilegeStatus
    data object NoPermission : PrivilegeStatus
    data class Granted(val version: Int? = null) : PrivilegeStatus
}

interface PrivilegeService {
    val provider: PrivilegeProvider
    suspend fun checkStatus(): PrivilegeStatus
    suspend fun isAvailable(): Boolean
    suspend fun requestPermission(): Boolean
    fun observeStatus(onChanged: (connected: Boolean) -> Unit): () -> Unit = {}
    suspend fun getGlobalSetting(key: String): String?
    suspend fun getSystemProperty(key: String, def: String): String?
    suspend fun setSystemProperty(key: String, value: String): Boolean
    suspend fun pokeSystemProps(): Boolean
    suspend fun setProviderHeld(held: Boolean): Boolean
    suspend fun transactSystemService(
        serviceName: String,
        interfaceName: String,
        methodName: String,
        writeArgs: (Parcel) -> Unit,
        readReply: (Parcel) -> Unit = { it.readException() },
    ): Boolean
    fun disconnect()
}

abstract class AidlPrivilegeService : PrivilegeService {
    protected abstract suspend fun getService(bind: Boolean): IPrivilegeService?

    override suspend fun isAvailable(): Boolean = checkStatus() is PrivilegeStatus.Granted

    override suspend fun getGlobalSetting(key: String): String? =
        withService { it.getGlobalSetting(key) }

    override suspend fun getSystemProperty(key: String, def: String): String? =
        withService { it.getSystemProperty(key, def) }

    override suspend fun setSystemProperty(key: String, value: String): Boolean =
        withService {
            it.setSystemProperty(key, value)
            true
        } ?: false

    override suspend fun pokeSystemProps(): Boolean =
        withService {
            it.pokeSystemProps()
            true
        } ?: false

    override suspend fun setProviderHeld(held: Boolean): Boolean =
        withService(bind = held) { it.setProviderHeld(held) } == true

    override suspend fun transactSystemService(
        serviceName: String,
        interfaceName: String,
        methodName: String,
        writeArgs: (Parcel) -> Unit,
        readReply: (Parcel) -> Unit,
    ): Boolean {
        val targetBinder = getSystemServiceBinder(serviceName) ?: return false
        val targetCode = getTransactionCode(interfaceName, methodName) ?: return false
        return withService { service ->
            val targetData = Parcel.obtain()
            val wrapperData = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                targetData.writeInterfaceToken(interfaceName)
                writeArgs(targetData)
                wrapperData.writeInterfaceToken(PrivilegeRemoteService.INTERFACE_DESCRIPTOR)
                wrapperData.writeStrongBinder(targetBinder)
                wrapperData.writeInt(targetCode)
                wrapperData.writeInt(0)
                wrapperData.appendFrom(targetData, 0, targetData.dataSize())
                service.asBinder().transact(PrivilegeRemoteService.TRANSACT_REMOTE_CODE, wrapperData, reply, 0)
                readReply(reply)
                true
            } finally {
                targetData.recycle()
                wrapperData.recycle()
                reply.recycle()
            }
        } ?: false
    }

    private suspend fun <T> withService(bind: Boolean = true, block: (IPrivilegeService) -> T): T? =
        withContext(Dispatchers.IO) {
            val service = getService(bind) ?: return@withContext null
            runCatching { block(service) }.getOrNull()
        }

    @SuppressLint("PrivateApi")
    private fun getSystemServiceBinder(serviceName: String): IBinder? = runCatching {
        val clazz = Class.forName("android.os.ServiceManager")
        clazz.getMethod("getService", String::class.java).invoke(null, serviceName) as? IBinder
    }.getOrNull()

    private fun getTransactionCode(interfaceName: String, methodName: String): Int? = runCatching {
        val stubClass = Class.forName("$interfaceName\$Stub")
        val field = stubClass.getDeclaredField("TRANSACTION_$methodName")
        field.isAccessible = true
        field.getInt(null)
    }.getOrNull()
}

abstract class BinderPrivilegeService : AidlPrivilegeService() {
    private val bindMutex = Mutex()
    private val listeners = CopyOnWriteArraySet<(Boolean) -> Unit>()
    @Volatile
    private var remoteService: IPrivilegeService? = null
    @Volatile
    private var activeConnection: ServiceConnection? = null

    protected abstract suspend fun bindRemote(connection: ServiceConnection)
    protected abstract fun unbindRemote(connection: ServiceConnection)

    override fun observeStatus(onChanged: (Boolean) -> Unit): () -> Unit {
        listeners.add(onChanged)
        return { listeners.remove(onChanged) }
    }

    override fun disconnect() {
        val conn = activeConnection
        remoteService = null
        activeConnection = null
        if (conn != null) {
            try {
                unbindRemote(conn)
            } catch (_: Throwable) {
            }
        }
    }

    override suspend fun getService(bind: Boolean): IPrivilegeService? {
        remoteService?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        if (!bind || !isAvailable()) return null
        return bindMutex.withLock {
            remoteService?.takeIf { it.asBinder().pingBinder() }?.let { return@withLock it }
            disconnect()
            val deferred = CompletableDeferred<IPrivilegeService?>()
            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    if (activeConnection !== this) return
                    val proxy = IPrivilegeService.Stub.asInterface(service)
                    remoteService = proxy
                    try {
                        service?.linkToDeath({ disconnected(proxy) }, 0)
                    } catch (_: RemoteException) {
                        disconnected(proxy)
                    }
                    if (!deferred.complete(remoteService) && remoteService != null) {
                        listeners.forEach { it(true) }
                    }
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    disconnected(remoteService)
                }

                private fun disconnected(proxy: IPrivilegeService?) {
                    if (activeConnection !== this) return
                    if (proxy != null && remoteService === proxy) {
                        remoteService = null
                        listeners.forEach { it(false) }
                    }
                    deferred.complete(null)
                }
            }
            activeConnection = connection
            val bound = runCatching {
                bindRemote(connection)
                withTimeoutOrNull(BIND_TIMEOUT_MS) { deferred.await() }
            }.getOrNull()
            if (bound == null) {
                disconnect()
            }
            bound
        }
    }

    companion object {
        private const val BIND_TIMEOUT_MS = 5000L
    }
}
