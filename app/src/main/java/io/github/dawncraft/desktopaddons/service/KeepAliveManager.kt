package io.github.dawncraft.desktopaddons.service

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.DAApplication
import io.github.dawncraft.desktopaddons.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class KeepAliveStatus(@StringRes val summary: Int) {
    Off(R.string.keep_alive_summary),
    Foreground(R.string.keep_alive_foreground),
    Shizuku(R.string.keep_alive_shizuku),
    Root(R.string.keep_alive_root),
    System(R.string.keep_alive_system),
    Waiting(R.string.keep_alive_waiting),
    Unsupported(R.string.keep_alive_unsupported),
    ForegroundFailed(R.string.keep_alive_foreground_failed),
}

object KeepAliveManager {
    private val privilegeService = PrivilegeServiceLocator.service
    private val mutex = Mutex()
    private val _status = MutableStateFlow(KeepAliveStatus.Off)
    val status: StateFlow<KeepAliveStatus> = _status.asStateFlow()
    private var stopObserving: (() -> Unit)? = null

    internal val useForegroundService: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            privilegeService.provider == PrivilegeProvider.None

    fun refresh(context: Context) {
        val app = context.applicationContext
        update {
            if (!AppStorage.keepAlive) return@update
            if (useForegroundService) {
                if (_status.value != KeepAliveStatus.Foreground && !DaemonService.startService(app)) {
                    _status.value = KeepAliveStatus.ForegroundFailed
                }
            } else {
                refreshPrivilege(privilegeService.provider)
            }
        }
    }

    fun stop(context: Context) {
        val app = context.applicationContext
        update { stopCurrent(app) }
    }

    suspend fun switchProvider(context: Context, provider: PrivilegeProvider) {
        mutex.withLock {
            if (provider == privilegeService.provider) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                stopCurrent(context)
            }
            PrivilegeServiceLocator.switchProvider(provider)
        }
        refresh(context)
    }

    private fun update(block: suspend () -> Unit) {
        DAApplication.appScope.launch(Dispatchers.Main.immediate) {
            mutex.withLock { block() }
        }
    }

    private suspend fun refreshPrivilege(provider: PrivilegeProvider, connected: Boolean = true) {
        if (stopObserving == null) {
            stopObserving = privilegeService.observeStatus { available ->
                update {
                    if (!AppStorage.keepAlive || privilegeService.provider != provider) return@update
                    if (!available || _status.value == KeepAliveStatus.Waiting) {
                        refreshPrivilege(provider, available)
                    }
                }
            }
        }
        _status.value = withContext(Dispatchers.IO) {
            when {
                !connected || !privilegeService.isAvailable() -> {
                    privilegeService.setProviderHeld(false)
                    KeepAliveStatus.Waiting
                }
                !privilegeService.setProviderHeld(true) -> KeepAliveStatus.Unsupported
                provider == PrivilegeProvider.Shizuku -> KeepAliveStatus.Shizuku
                provider == PrivilegeProvider.Root -> KeepAliveStatus.Root
                else -> KeepAliveStatus.System
            }
        }
    }

    private suspend fun stopCurrent(context: Context) {
        if (stopObserving != null) {
            stopObserving?.invoke()
            stopObserving = null
            privilegeService.setProviderHeld(false)
        } else if (useForegroundService) {
            DaemonService.stopService(context)
        }
        _status.value = KeepAliveStatus.Off
    }

    internal fun onForegroundStarted(success: Boolean) {
        _status.value = if (success) KeepAliveStatus.Foreground else KeepAliveStatus.ForegroundFailed
    }

    internal fun onForegroundStopped() {
        _status.compareAndSet(KeepAliveStatus.Foreground, KeepAliveStatus.Off)
    }
}
