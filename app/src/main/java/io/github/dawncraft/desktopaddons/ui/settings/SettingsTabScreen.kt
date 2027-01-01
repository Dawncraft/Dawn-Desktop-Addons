package io.github.dawncraft.desktopaddons.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.api.UpdateApi
import io.github.dawncraft.desktopaddons.data.AppDarkMode
import io.github.dawncraft.desktopaddons.data.AppInfo
import io.github.dawncraft.desktopaddons.data.AppPageTransition
import io.github.dawncraft.desktopaddons.data.AppThemeStyle
import io.github.dawncraft.desktopaddons.data.UiSettings
import io.github.dawncraft.desktopaddons.service.PrivilegeProvider
import io.github.dawncraft.desktopaddons.service.PrivilegeStatus
import io.github.dawncraft.desktopaddons.ui.component.DawnCard
import io.github.dawncraft.desktopaddons.ui.component.DawnDialog
import io.github.dawncraft.desktopaddons.ui.component.DawnDialogButton
import io.github.dawncraft.desktopaddons.ui.component.DawnDropdownPreference
import io.github.dawncraft.desktopaddons.ui.component.DawnTopAppBar
import io.github.dawncraft.desktopaddons.ui.component.ItemIcon
import io.github.dawncraft.desktopaddons.ui.component.adaptiveHorizontalPadding
import io.github.dawncraft.desktopaddons.ui.theme.rememberScreenBackdrop
import io.github.dawncraft.desktopaddons.ui.theme.screenBackdrop
import io.github.dawncraft.desktopaddons.ui.wallpaper.WallpaperPreferences
import io.github.dawncraft.desktopaddons.util.formatFileSize
import io.github.dawncraft.desktopaddons.util.openUrl
import io.github.dawncraft.desktopaddons.util.toast
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Background
import top.yukonga.miuix.kmp.icon.symbol.BorderlessCanvas
import top.yukonga.miuix.kmp.icon.symbol.Contacts
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.PadDevice
import top.yukonga.miuix.kmp.icon.symbol.QuietMode
import top.yukonga.miuix.kmp.icon.symbol.Remove2
import top.yukonga.miuix.kmp.icon.symbol.Security2
import top.yukonga.miuix.kmp.icon.symbol.SignalStrength
import top.yukonga.miuix.kmp.icon.symbol.Slideshow
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
fun SettingsTabScreen(
    uiSettings: UiSettings,
    bottomPadding: Dp = 0.dp,
    onOpenSentences: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenLicenses: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()
    val keepAliveStatus by viewModel.keepAliveStatus.collectAsState()

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateDialogInfo by remember { mutableStateOf<AppInfo?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.setZenModeSwitch(context, true)
        } else {
            context.toast(R.string.no_notification_permission)
        }
    }

    DisposableEffect(viewModel, context, state.privilegeProvider) {
        val stopObserving = viewModel.observePrivilegeStatus(context)
        onDispose(stopObserving)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkUpdate(useCache = true)
    }

    val themeStyleLabels = listOf(
        stringResource(R.string.theme_style_miui),
        stringResource(R.string.theme_style_material),
    )
    val darkModeLabels = listOf(
        stringResource(R.string.dark_mode_system),
        stringResource(R.string.dark_mode_light),
        stringResource(R.string.dark_mode_dark),
    )
    val navStyleLabels = listOf(
        stringResource(R.string.nav_bar_floating),
        stringResource(R.string.nav_bar_classic),
    )
    val transitionLabels = listOf(
        stringResource(R.string.page_transition_miuix),
        stringResource(R.string.page_transition_modal),
        stringResource(R.string.page_transition_none),
    )
    val privilegeProviders = viewModel.privilegeProviders
    val privilegeProviderLabels = privilegeProviders.map { provider ->
        when (provider) {
            PrivilegeProvider.None -> stringResource(R.string.privilege_provider_none)
            PrivilegeProvider.Shizuku -> stringResource(R.string.privilege_provider_shizuku)
            PrivilegeProvider.Root -> stringResource(R.string.privilege_provider_root)
            PrivilegeProvider.System -> stringResource(R.string.privilege_provider_system)
        }
    }
    val supportsLiquidGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberScreenBackdrop()
    val horizontalPadding = adaptiveHorizontalPadding()

    Scaffold(
        topBar = {
            DawnTopAppBar(
                title = stringResource(R.string.tab_settings),
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = listState.canScrollBackward,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .screenBackdrop(backdrop)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding + 28.dp,
                start = horizontalPadding,
                end = horizontalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SmallTitle(text = stringResource(R.string.settings_user))
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = if (state.isLoggedIn) state.username else stringResource(R.string.user_not_log_in),
                        summary = stringResource(
                            if (state.isLoggedIn) R.string.user_logout else R.string.user_log_in_summary,
                        ),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Contacts) },
                        onClick = {
                            if (state.isLoggedIn) showLogoutDialog = true else onOpenLogin()
                        },
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_appearance))
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    DawnDropdownPreference(
                        items = themeStyleLabels,
                        selectedIndex = uiSettings.themeStyle.ordinal,
                        title = stringResource(R.string.theme_style),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Theme) },
                        onSelectedIndexChange = { index ->
                            AppStorage.updateUiSettings {
                                it.copy(themeStyle = AppThemeStyle.entries[index])
                            }
                        },
                    )
                    DawnDropdownPreference(
                        items = darkModeLabels,
                        selectedIndex = uiSettings.darkMode.ordinal,
                        title = stringResource(R.string.dark_mode),
                        startAction = { ItemIcon(SettingsIcons.DarkMode) },
                        onSelectedIndexChange = { index ->
                            AppStorage.updateUiSettings {
                                it.copy(darkMode = AppDarkMode.entries[index])
                            }
                        },
                    )
                    if (uiSettings.themeStyle == AppThemeStyle.Miui) {
                        SwitchPreference(
                            checked = supportsLiquidGlass && uiSettings.liquidGlass,
                            onCheckedChange = { enabled ->
                                AppStorage.updateUiSettings { it.copy(liquidGlass = enabled) }
                            },
                            title = stringResource(R.string.liquid_glass),
                            startAction = { ItemIcon(MiuixIcons.Symbol.QuietMode, supportsLiquidGlass) },
                            enabled = supportsLiquidGlass,
                        )
                    } else {
                        SwitchPreference(
                            checked = uiSettings.monetColor,
                            onCheckedChange = { enabled ->
                                AppStorage.updateUiSettings { it.copy(monetColor = enabled) }
                            },
                            title = stringResource(R.string.monet_color),
                            startAction = { ItemIcon(MiuixIcons.Symbol.Background) },
                        )
                    }
                    DawnDropdownPreference(
                        items = navStyleLabels,
                        selectedIndex = if (uiSettings.floatingNavBar) 0 else 1,
                        title = stringResource(R.string.nav_bar_style),
                        startAction = { ItemIcon(MiuixIcons.Symbol.PadDevice) },
                        onSelectedIndexChange = { index ->
                            AppStorage.updateUiSettings { it.copy(floatingNavBar = index == 0) }
                        },
                    )
                    DawnDropdownPreference(
                        items = transitionLabels,
                        selectedIndex = uiSettings.pageTransition.ordinal,
                        title = stringResource(R.string.page_transition),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Slideshow) },
                        onSelectedIndexChange = { index ->
                            AppStorage.updateUiSettings {
                                it.copy(pageTransition = AppPageTransition.entries[index])
                            }
                        },
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.wallpaper_name))
                WallpaperPreferences()
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_home_widgets))
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.widget_open_sentences),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Notes) },
                        onClick = onOpenSentences,
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_lock_screen_widgets))
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.notification_policy_access_permission),
                        summary = stringResource(
                            if (state.zenPermissionGranted) R.string.has_notification_policy_access_permission
                            else R.string.no_notification_policy_access_permission,
                        ),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Lock) },
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        },
                    )
                    SwitchPreference(
                        checked = state.zenModeSwitch,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setZenModeSwitch(context, enabled)
                            }
                        },
                        title = stringResource(R.string.enable_zen_mode_switch),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Remove2, state.zenPermissionGranted) },
                        enabled = state.zenPermissionGranted,
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_quick_tiles))
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = state.fifthGTileEnabled,
                        onCheckedChange = { viewModel.setFifthGTile(context, it) },
                        title = stringResource(R.string.fifthg_switch),
                        startAction = { ItemIcon(MiuixIcons.Symbol.SignalStrength, state.fifthGSupported) },
                        enabled = state.fifthGSupported,
                    )
                    SwitchPreference(
                        checked = state.devTileEnabled,
                        onCheckedChange = { viewModel.setDevTile(context, it) },
                        title = stringResource(R.string.dev_tiles_switch),
                        startAction = { ItemIcon(MiuixIcons.Symbol.BorderlessCanvas, state.devTileSupported) },
                        enabled = state.devTileSupported,
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_environment))
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    DawnDropdownPreference(
                        items = privilegeProviderLabels,
                        selectedIndex = privilegeProviders.indexOf(state.privilegeProvider),
                        title = stringResource(R.string.privilege_provider),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Security2) },
                        onSelectedIndexChange = { index ->
                            viewModel.setPrivilegeProvider(context, privilegeProviders[index])
                        },
                    )
                    if (state.privilegeProvider != PrivilegeProvider.None) {
                        PrivilegePreference(state.privilegeProvider, state.privilegeStatus) {
                            viewModel.requestPrivilegePermission(context) { granted ->
                                context.toast(
                                    if (granted) R.string.request_permission_successfully
                                    else R.string.root_request_failed,
                                )
                            }
                        }
                    }
                    SwitchPreference(
                        checked = state.keepAlive,
                        onCheckedChange = { viewModel.setKeepAlive(context, it) },
                        title = stringResource(R.string.keep_alive),
                        summary = stringResource(keepAliveStatus.summary),
                        startAction = { ItemIcon(SettingsIcons.KeepAlive) },
                    )
                    SwitchPreference(
                        checked = state.hideAppIcon,
                        onCheckedChange = { viewModel.setHideAppIcon(context, it) },
                        title = stringResource(R.string.hide_app_icon),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Hide) },
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_about))
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    val versionPrefix = stringResource(R.string.version, state.versionName)
                    val (updateTitle, updateSummary) = when (val status = state.updateStatus) {
                        UpdateStatus.Checking ->
                            stringResource(R.string.check_update) to "$versionPrefix · ${stringResource(R.string.checking_update)}"
                        UpdateStatus.Error ->
                            stringResource(R.string.check_update) to "$versionPrefix · ${stringResource(R.string.update_error)}"
                        UpdateStatus.UpToDate ->
                            stringResource(R.string.check_update) to "$versionPrefix · ${stringResource(R.string.no_update)}"
                        is UpdateStatus.Available ->
                            stringResource(R.string.get_update) to "$versionPrefix → ${stringResource(R.string.has_update, status.appInfo.version)}"
                    }
                    BasicComponent(
                        title = updateTitle,
                        summary = updateSummary,
                        startAction = { ItemIcon(MiuixIcons.Symbol.Update) },
                        onClick = {
                            val currentStatus = state.updateStatus
                            if (currentStatus is UpdateStatus.Available) {
                                updateDialogInfo = currentStatus.appInfo
                                showUpdateDialog = true
                            } else {
                                viewModel.checkUpdate(useCache = false) { result ->
                                    when (result) {
                                        UpdateApi.Result.Busy -> context.toast(R.string.checking_update)
                                        UpdateApi.Result.Error -> context.toast(R.string.update_error)
                                        is UpdateApi.Result.Success -> {
                                            if (state.versionName.isNotEmpty() && state.versionName != result.appInfo.version) {
                                                context.toast(R.string.notify_update)
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    )
                    val githubUrl = stringResource(R.string.github_url)
                    ArrowPreference(
                        title = stringResource(R.string.visit_github),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Link) },
                        onClick = { context.openUrl(githubUrl) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.library_licenses),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Info) },
                        onClick = onOpenLicenses,
                    )
                }
            }
        }

        DawnDialog(
            show = showLogoutDialog,
            title = stringResource(R.string.settings_user),
            summary = stringResource(R.string.user_logout_confirm),
            onDismissRequest = { showLogoutDialog = false },
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                DawnDialogButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { showLogoutDialog = false },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                DawnDialogButton(
                    text = stringResource(android.R.string.ok),
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                    },
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val info = updateDialogInfo
        DawnDialog(
            show = showUpdateDialog && info != null,
            title = info?.let {
                "${stringResource(R.string.get_update)} ${stringResource(R.string.has_update, it.version)}"
            },
            onDismissRequest = { showUpdateDialog = false },
        ) {
            if (info != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.update_dialog_time, info.releaseTime),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        text = stringResource(R.string.update_dialog_size, info.size.formatFileSize()),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = info.message.trim(),
                        style = MiuixTheme.textStyles.body2,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    DawnDialogButton(
                        text = stringResource(R.string.update_dialog_ignore),
                        onClick = { showUpdateDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    DawnDialogButton(
                        text = stringResource(R.string.update_dialog_download),
                        onClick = {
                            context.openUrl(info.downloadUrl)
                            showUpdateDialog = false
                        },
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivilegePreference(
    provider: PrivilegeProvider,
    status: PrivilegeStatus,
    onRequest: () -> Unit,
) {
    when (status) {
        is PrivilegeStatus.Granted -> BasicComponent(
            title = when {
                provider == PrivilegeProvider.System -> stringResource(R.string.system_has_permission)
                status.version != null -> stringResource(R.string.shizuku_has_permission, status.version)
                else -> stringResource(R.string.root_has_permission)
            },
            startAction = { ItemIcon(MiuixIcons.Symbol.Ok) },
        )
        PrivilegeStatus.NoPermission -> ArrowPreference(
            title = stringResource(R.string.request_privilege),
            startAction = { ItemIcon(MiuixIcons.Symbol.Unlock) },
            onClick = onRequest,
        )
        PrivilegeStatus.Unavailable -> BasicComponent(
            title = stringResource(R.string.request_privilege),
            summary = if (provider == PrivilegeProvider.Shizuku) stringResource(R.string.shizuku_not_found) else null,
            startAction = { ItemIcon(MiuixIcons.Symbol.Unlock, enabled = false) },
            enabled = false,
        )
    }
}
