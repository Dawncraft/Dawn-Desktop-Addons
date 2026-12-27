package io.github.dawncraft.desktopaddons.service

import android.content.Context
import android.os.Parcel
import io.github.dawncraft.desktopaddons.AppStorage

class DelegatingPrivilegeService(
    private val resolve: () -> PrivilegeService?,
) : PrivilegeService {
    override val provider: PrivilegeProvider
        get() = resolve()?.provider ?: PrivilegeProvider.None

    override suspend fun checkStatus(): PrivilegeStatus = resolve()?.checkStatus() ?: PrivilegeStatus.Unavailable

    override suspend fun isAvailable(): Boolean = resolve()?.isAvailable() == true

    override suspend fun requestPermission(): Boolean = resolve()?.requestPermission() == true

    override fun observeStatus(onChanged: (Boolean) -> Unit): () -> Unit =
        resolve()?.observeStatus(onChanged) ?: {}

    override suspend fun getGlobalSetting(key: String): String? = resolve()?.getGlobalSetting(key)

    override suspend fun getSystemProperty(key: String, def: String): String? =
        resolve()?.getSystemProperty(key, def)

    override suspend fun setSystemProperty(key: String, value: String): Boolean =
        resolve()?.setSystemProperty(key, value) == true

    override suspend fun pokeSystemProps(): Boolean = resolve()?.pokeSystemProps() == true

    override suspend fun setProviderHeld(held: Boolean): Boolean = resolve()?.setProviderHeld(held) == true

    override suspend fun transactSystemService(
        serviceName: String,
        interfaceName: String,
        methodName: String,
        writeArgs: (Parcel) -> Unit,
        readReply: (Parcel) -> Unit,
    ): Boolean = resolve()?.transactSystemService(
        serviceName = serviceName,
        interfaceName = interfaceName,
        methodName = methodName,
        writeArgs = writeArgs,
        readReply = readReply,
    ) == true

    override fun disconnect() {
        resolve()?.disconnect()
    }
}

object PrivilegeServiceLocator {
    private lateinit var services: Map<PrivilegeProvider, PrivilegeService>
    val providers: List<PrivilegeProvider>
        get() = listOf(PrivilegeProvider.None) + services.keys

    val service: PrivilegeService = DelegatingPrivilegeService {
        services[AppStorage.privilegeProvider ?: PrivilegeProvider.System]
    }

    fun init(context: Context) {
        services = listOfNotNull(
            ShizukuPrivilegeService(context),
            RootPrivilegeService(context),
            SystemPrivilegeService.create(context),
        ).associateBy { it.provider }
    }

    fun switchProvider(provider: PrivilegeProvider) {
        if (provider !in providers || provider == service.provider) return
        service.disconnect()
        AppStorage.privilegeProvider = provider
    }
}
