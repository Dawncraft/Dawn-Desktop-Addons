package io.github.dawncraft.desktopaddons.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.data.UiSettings
import io.github.dawncraft.desktopaddons.ui.component.DawnNavigationBar
import io.github.dawncraft.desktopaddons.ui.settings.SettingsTabScreen
import io.github.dawncraft.desktopaddons.ui.theme.rememberScreenBackdrop
import io.github.dawncraft.desktopaddons.ui.theme.screenBackdrop
import io.github.dawncraft.desktopaddons.ui.wallpaper.EditorIcons
import io.github.dawncraft.desktopaddons.ui.wallpaper.WallpaperTabScreen
import io.github.dawncraft.desktopaddons.ui.widget.WidgetTabScreen
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Widget
import top.yukonga.miuix.kmp.symbol.toImageVector

@Composable
fun MainTabsScreen(
    uiSettings: UiSettings,
    onOpenSentenceWidgetDetail: () -> Unit,
    onOpenSentences: () -> Unit,
    onOpenWallpaperEditor: (String) -> Unit,
    onOpenAssetLibrary: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val stateHolder = rememberSaveableStateHolder()

    val widgetIcon = remember { MiuixIcons.Symbol.Widget.toImageVector() }
    val wallpaperIcon = EditorIcons.Wallpaper
    val settingsIcon = remember { MiuixIcons.Symbol.Settings.toImageVector() }

    val items = listOf(
        NavigationItem(stringResource(R.string.tab_widgets), widgetIcon),
        NavigationItem(stringResource(R.string.tab_wallpaper), wallpaperIcon),
        NavigationItem(stringResource(R.string.tab_settings), settingsIcon),
    )

    val backdrop = rememberScreenBackdrop(enabled = uiSettings.floatingNavBar)

    Scaffold(
        bottomBar = {
            DawnNavigationBar(
                items = items,
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                floating = uiSettings.floatingNavBar,
                backdrop = backdrop,
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().screenBackdrop(backdrop)) {
            stateHolder.SaveableStateProvider(selectedTab) {
                when (selectedTab) {
                    0 -> WidgetTabScreen(
                        bottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenSentenceWidget = onOpenSentenceWidgetDetail,
                    )
                    1 -> WallpaperTabScreen(
                        bottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenEditor = onOpenWallpaperEditor,
                        onOpenAssetLibrary = onOpenAssetLibrary,
                    )
                    else -> SettingsTabScreen(
                        uiSettings = uiSettings,
                        bottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenSentences = onOpenSentences,
                        onOpenLogin = onOpenLogin,
                        onOpenLicenses = onOpenLicenses,
                    )
                }
            }
        }
    }
}
