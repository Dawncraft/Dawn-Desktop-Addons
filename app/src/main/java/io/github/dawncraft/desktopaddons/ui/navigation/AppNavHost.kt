package io.github.dawncraft.desktopaddons.ui.navigation

import androidx.compose.runtime.Composable
import io.github.dawncraft.desktopaddons.data.AppPageTransition
import io.github.dawncraft.desktopaddons.data.UiSettings
import io.github.dawncraft.desktopaddons.ui.MainTabsScreen
import io.github.dawncraft.desktopaddons.ui.settings.LicensesScreen
import io.github.dawncraft.desktopaddons.ui.settings.LoginScreen
import io.github.dawncraft.desktopaddons.ui.settings.SentenceScreen
import io.github.dawncraft.desktopaddons.ui.wallpaper.AssetLibraryScreen
import io.github.dawncraft.desktopaddons.ui.wallpaper.WallpaperEditorScreen
import io.github.dawncraft.desktopaddons.ui.widget.SentenceWidgetDetailScreen
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.rememberNavController
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions

private fun resolveTransition(mode: AppPageTransition): NavTransition = when (mode) {
    AppPageTransition.Miuix -> NavTransitions.MiuixDefault
    AppPageTransition.Modal -> NavTransitions.Modal
    AppPageTransition.None -> NavTransitions.None
}

@Composable
fun AppNavHost(uiSettings: UiSettings) {
    val navController = rememberNavController<AppRoute>(MainTabsRoute)
    NavDisplay(
        navController = navController,
        transition = resolveTransition(uiSettings.pageTransition),
    ) {
        entry<MainTabsRoute> {
            MainTabsScreen(
                uiSettings = uiSettings,
                onOpenSentenceWidgetDetail = { navController.push(SentenceWidgetDetailRoute) },
                onOpenSentences = { navController.push(SentenceRoute) },
                onOpenWallpaperEditor = { id -> navController.push(WallpaperEditorRoute(id)) },
                onOpenAssetLibrary = { navController.push(AssetLibraryRoute) },
                onOpenLogin = { navController.push(LoginRoute) },
                onOpenLicenses = { navController.push(LicensesRoute) },
            )
        }
        entry<SentenceWidgetDetailRoute> {
            SentenceWidgetDetailScreen(onBack = { navController.pop() })
        }
        entry<SentenceRoute> {
            SentenceScreen(onBack = { navController.pop() })
        }
        entry<LoginRoute> {
            LoginScreen(onBack = { navController.pop() })
        }
        entry<WallpaperEditorRoute> { route ->
            WallpaperEditorScreen(
                sceneId = route.sceneId,
                onBack = { navController.pop() },
                onOpenAssetLibrary = { navController.push(AssetLibraryRoute) },
            )
        }
        entry<AssetLibraryRoute> {
            AssetLibraryScreen(onBack = { navController.pop() })
        }
        entry<LicensesRoute> {
            LicensesScreen(onBack = { navController.pop() })
        }
    }
}
