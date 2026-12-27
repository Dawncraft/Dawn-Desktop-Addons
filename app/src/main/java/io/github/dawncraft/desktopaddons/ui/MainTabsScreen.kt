package io.github.dawncraft.desktopaddons.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.data.UiSettings
import io.github.dawncraft.desktopaddons.ui.settings.SettingsTabScreen
import io.github.dawncraft.desktopaddons.ui.theme.isLiquidGlassActive
import io.github.dawncraft.desktopaddons.ui.wallpaper.EditorIcons
import io.github.dawncraft.desktopaddons.ui.wallpaper.WallpaperTabScreen
import io.github.dawncraft.desktopaddons.ui.widget.WidgetTabScreen
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.LocalNavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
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
    val useLiquidGlass = uiSettings.isLiquidGlassActive()

    val widgetIcon = remember { MiuixIcons.Symbol.Widget.toImageVector() }
    val wallpaperIcon = EditorIcons.Wallpaper
    val settingsIcon = remember { MiuixIcons.Symbol.Settings.toImageVector() }

    val items = listOf(
        NavigationItem(stringResource(R.string.tab_widgets), widgetIcon),
        NavigationItem(stringResource(R.string.tab_wallpaper), wallpaperIcon),
        NavigationItem(stringResource(R.string.tab_settings), settingsIcon),
    )

    val glassBackdrop = if (useLiquidGlass && uiSettings.floatingNavBar) {
        rememberLayerBackdrop()
    } else {
        null
    }

    Scaffold(
        bottomBar = {
            when {
                glassBackdrop != null -> {
                    GlassNavigationBar(
                        items = items.map { GlassNavigationItem(icon = it.icon, label = it.label) },
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        backdrop = glassBackdrop,
                    )
                }
                uiSettings.floatingNavBar -> {
                    CompositionLocalProvider(
                        LocalNavigationBarDisplayMode provides NavigationBarDisplayMode.IconAndText,
                    ) {
                        FloatingNavigationBar(cornerRadius = 32.dp) {
                            items.forEachIndexed { index, item ->
                                FloatingNavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = item.icon,
                                    label = item.label,
                                )
                            }
                        }
                    }
                }
                else -> {
                    NavigationBar(mode = NavigationBarDisplayMode.IconAndText) {
                        items.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = item.icon,
                                label = item.label,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val contentModifier = if (glassBackdrop != null) {
            Modifier
                .fillMaxSize()
                .layerBackdrop(glassBackdrop)
        } else {
            Modifier.fillMaxSize()
        }
        Box(modifier = contentModifier) {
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
