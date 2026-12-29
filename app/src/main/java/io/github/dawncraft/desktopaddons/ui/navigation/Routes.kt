package io.github.dawncraft.desktopaddons.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface AppRoute : NavKey

@Serializable
data object MainTabsRoute : AppRoute

@Serializable
data object SentenceWidgetDetailRoute : AppRoute

@Serializable
data object SentenceRoute : AppRoute

@Serializable
data object LoginRoute : AppRoute

@Serializable
data class WallpaperEditorRoute(val sceneId: String) : AppRoute

@Serializable
data object AssetLibraryRoute : AppRoute

@Serializable
data object LicensesRoute : AppRoute
