package io.github.dawncraft.desktopaddons.ui.settings

import android.content.ComponentName
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.api.UpdateApi
import io.github.dawncraft.desktopaddons.api.UserApi
import io.github.dawncraft.desktopaddons.broadcast.ZenModeBroadcastReceiver
import io.github.dawncraft.desktopaddons.data.AppInfo
import io.github.dawncraft.desktopaddons.quicksetting.DevelopmentTiles
import io.github.dawncraft.desktopaddons.quicksetting.SwitchFifthGTile
import io.github.dawncraft.desktopaddons.service.KeepAliveManager
import io.github.dawncraft.desktopaddons.service.PrivilegeProvider
import io.github.dawncraft.desktopaddons.service.PrivilegeService
import io.github.dawncraft.desktopaddons.service.PrivilegeServiceLocator
import io.github.dawncraft.desktopaddons.service.PrivilegeStatus
import io.github.dawncraft.desktopaddons.util.FifthGHelper
import io.github.dawncraft.desktopaddons.util.isComponentEnabled
import io.github.dawncraft.desktopaddons.util.isDevelopmentSettingsEnabled
import io.github.dawncraft.desktopaddons.util.packageInfo
import io.github.dawncraft.desktopaddons.util.setComponentEnabled
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UpdateStatus {
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data object Error : UpdateStatus
    data class Available(val appInfo: AppInfo) : UpdateStatus
}

data class SettingsUiState(
    val versionName: String = "",
    val privilegeProvider: PrivilegeProvider = PrivilegeProvider.None,
    val privilegeStatus: PrivilegeStatus = PrivilegeStatus.Unavailable,
    val keepAlive: Boolean = false,
    val hideAppIcon: Boolean = false,
    val zenPermissionGranted: Boolean = false,
    val zenModeSwitch: Boolean = false,
    val fifthGSupported: Boolean = false,
    val fifthGTileEnabled: Boolean = false,
    val devTileSupported: Boolean = false,
    val devTileEnabled: Boolean = false,
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val updateStatus: UpdateStatus = UpdateStatus.Checking,
)

class SettingsViewModel(
    private val privilegeService: PrivilegeService,
) : ViewModel() {
    constructor() : this(PrivilegeServiceLocator.service)

    val privilegeProviders = PrivilegeServiceLocator.providers
    val keepAliveStatus = KeepAliveManager.status
    private val _uiState = MutableStateFlow(SettingsUiState(privilegeProvider = privilegeService.provider))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    private var refreshJob: Job? = null
    private var permissionJob: Job? = null

    fun observePrivilegeStatus(context: Context): () -> Unit =
        privilegeService.observeStatus { viewModelScope.launch { refresh(context) } }

    fun refresh(context: Context) {
        val versionName = context.packageInfo?.versionName.orEmpty()
        val zenGranted = ZenModeBroadcastReceiver.isZenModeGranted(context)
        var zenEnabled = AppStorage.zenModeSwitch
        if (!zenGranted && zenEnabled) {
            ZenModeBroadcastReceiver.unregister(context)
            AppStorage.zenModeSwitch = false
            zenEnabled = false
        }

        val aliasComponent = ComponentName(context, "io.github.dawncraft.desktopaddons.ui.MainActivityAlias")
        val fifthGComponent = ComponentName(context, SwitchFifthGTile::class.java)
        val devComponent = ComponentName(context, DevelopmentTiles.ShowLayout::class.java)

        val provider = privilegeService.provider
        _uiState.update {
            it.copy(
                versionName = versionName,
                privilegeProvider = provider,
                privilegeStatus = if (provider == it.privilegeProvider) it.privilegeStatus else PrivilegeStatus.Unavailable,
                devTileSupported = provider == it.privilegeProvider && it.devTileSupported,
                keepAlive = AppStorage.keepAlive,
                hideAppIcon = !context.isComponentEnabled(aliasComponent),
                zenPermissionGranted = zenGranted,
                zenModeSwitch = zenEnabled,
                isLoggedIn = AppStorage.hasToken(),
                username = AppStorage.username.orEmpty(),
            )
        }

        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val status = privilegeService.checkStatus()
            val devTileSupported = status is PrivilegeStatus.Granted &&
                context.isDevelopmentSettingsEnabled(privilegeService)
            val fifthGSupported = FifthGHelper.instance?.isFifthGSupported() == true
            if (!devTileSupported) {
                context.setComponentEnabled(devComponent, false)
            }
            if (!fifthGSupported) {
                context.setComponentEnabled(fifthGComponent, false)
            }
            _uiState.update {
                it.copy(
                    privilegeStatus = status,
                    devTileSupported = devTileSupported,
                    devTileEnabled = context.isComponentEnabled(devComponent),
                    fifthGSupported = fifthGSupported,
                    fifthGTileEnabled = context.isComponentEnabled(fifthGComponent),
                )
            }
        }
    }

    fun setPrivilegeProvider(context: Context, provider: PrivilegeProvider) {
        permissionJob?.cancel()
        viewModelScope.launch {
            KeepAliveManager.switchProvider(context, provider)
            refresh(context)
        }
    }

    fun requestPrivilegePermission(context: Context, onResult: (Boolean) -> Unit) {
        if (permissionJob?.isActive == true) return
        permissionJob = viewModelScope.launch {
            val provider = privilegeService.provider
            val granted = privilegeService.requestPermission()
            if (privilegeService.provider != provider) return@launch
            if (granted) KeepAliveManager.refresh(context)
            refresh(context)
            if (granted || provider == PrivilegeProvider.Root) onResult(granted)
        }
    }

    fun setKeepAlive(context: Context, enabled: Boolean) {
        AppStorage.keepAlive = enabled
        if (enabled) KeepAliveManager.refresh(context) else KeepAliveManager.stop(context)
        _uiState.update { it.copy(keepAlive = enabled) }
    }

    fun setHideAppIcon(context: Context, hide: Boolean) {
        val alias = ComponentName(context, "io.github.dawncraft.desktopaddons.ui.MainActivityAlias")
        context.setComponentEnabled(alias, !hide)
        _uiState.update { it.copy(hideAppIcon = hide) }
    }

    fun setZenModeSwitch(context: Context, enabled: Boolean) {
        AppStorage.zenModeSwitch = enabled
        if (enabled) ZenModeBroadcastReceiver.register(context) else ZenModeBroadcastReceiver.unregister(context)
        _uiState.update { it.copy(zenModeSwitch = enabled) }
    }

    fun setFifthGTile(context: Context, enabled: Boolean) {
        val component = ComponentName(context, SwitchFifthGTile::class.java)
        context.setComponentEnabled(component, enabled)
        _uiState.update { it.copy(fifthGTileEnabled = enabled) }
    }

    fun setDevTile(context: Context, enabled: Boolean) {
        if (enabled && !_uiState.value.devTileSupported) return
        val component = ComponentName(context, DevelopmentTiles.ShowLayout::class.java)
        context.setComponentEnabled(component, enabled)
        _uiState.update { it.copy(devTileEnabled = enabled) }
    }

    fun logout() {
        viewModelScope.launch {
            UserApi.logout()
            _uiState.update { it.copy(isLoggedIn = false) }
        }
    }

    fun checkUpdate(useCache: Boolean, onNotify: (UpdateApi.Result) -> Unit = {}) {
        viewModelScope.launch {
            if (!useCache) {
                _uiState.update { it.copy(updateStatus = UpdateStatus.Checking) }
            }
            val result = UpdateApi.checkUpdate(useCache)
            val currentVersion = _uiState.value.versionName
            when (result) {
                UpdateApi.Result.Busy -> Unit
                UpdateApi.Result.Error -> _uiState.update { it.copy(updateStatus = UpdateStatus.Error) }
                is UpdateApi.Result.Success -> {
                    val status = if (currentVersion.isNotEmpty() && currentVersion != result.appInfo.version) {
                        UpdateStatus.Available(result.appInfo)
                    } else {
                        UpdateStatus.UpToDate
                    }
                    _uiState.update { it.copy(updateStatus = status) }
                }
            }
            onNotify(result)
        }
    }
}
