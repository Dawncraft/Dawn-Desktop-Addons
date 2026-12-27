package io.github.dawncraft.desktopaddons.data

enum class AppThemeStyle {
    Miui,
    Material,
}

enum class AppDarkMode {
    System,
    Light,
    Dark,
}

enum class AppPageTransition {
    Miuix,
    Modal,
    None,
}

data class UiSettings(
    val themeStyle: AppThemeStyle = AppThemeStyle.Miui,
    val darkMode: AppDarkMode = AppDarkMode.System,
    val liquidGlass: Boolean = true,
    val monetColor: Boolean = true,
    val floatingNavBar: Boolean = true,
    val pageTransition: AppPageTransition = AppPageTransition.Miuix,
)
