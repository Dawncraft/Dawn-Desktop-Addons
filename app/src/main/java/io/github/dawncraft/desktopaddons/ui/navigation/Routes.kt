package io.github.dawncraft.desktopaddons.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
data object MainTabsRoute : NavKey

@Serializable
data object SentenceWidgetDetailRoute : NavKey

@Serializable
data object SentenceRoute : NavKey

@Serializable
data object LoginRoute : NavKey

@Serializable
data class WallpaperEditorRoute(val sceneId: String) : NavKey

@Serializable
data object AssetLibraryRoute : NavKey

@Serializable
data object LicensesRoute : NavKey
