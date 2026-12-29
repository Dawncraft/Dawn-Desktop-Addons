package io.github.dawncraft.desktopaddons.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.dawncraft.desktopaddons.data.AppDarkMode
import io.github.dawncraft.desktopaddons.data.AppThemeStyle
import io.github.dawncraft.desktopaddons.data.UiSettings
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

private val MaterialDefaultSeed = Color(0xFF6750A4)

val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }
internal val LocalOverlayBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

fun UiSettings.isLiquidGlassActive(): Boolean =
    themeStyle == AppThemeStyle.Miui && liquidGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@Composable
fun rememberScreenBackdrop(enabled: Boolean = true): LayerBackdrop? =
    if (enabled && LocalLiquidGlassEnabled.current) {
        rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    } else {
        null
    }

internal fun Modifier.screenBackdrop(backdrop: LayerBackdrop?): Modifier =
    if (backdrop != null) layerBackdrop(backdrop) else this

@Composable
fun DawnTheme(
    uiSettings: UiSettings,
    transparent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useMonet = uiSettings.themeStyle == AppThemeStyle.Material
    val colorSchemeMode = when (uiSettings.darkMode) {
        AppDarkMode.System -> if (useMonet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
        AppDarkMode.Light -> if (useMonet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        AppDarkMode.Dark -> if (useMonet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
    }
    val keyColor = when {
        uiSettings.themeStyle == AppThemeStyle.Material && !uiSettings.monetColor -> MaterialDefaultSeed
        else -> null
    }

    val controller = remember(colorSchemeMode, keyColor) {
        ThemeController(
            colorSchemeMode = colorSchemeMode,
            keyColor = keyColor,
        )
    }

    val isDark = when (uiSettings.darkMode) {
        AppDarkMode.Dark -> true
        AppDarkMode.Light -> false
        AppDarkMode.System -> systemDark
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MiuixTheme(controller = controller) {
        val glassEnabled = uiSettings.isLiquidGlassActive()
        val backdrop = if (glassEnabled && !transparent) {
            rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
        } else {
            null
        }
        CompositionLocalProvider(
            LocalLiquidGlassEnabled provides glassEnabled,
            LocalOverlayBackdrop provides backdrop,
        ) {
            Scaffold(containerColor = Color.Transparent, contentWindowInsets = WindowInsets(0)) {
                Box(Modifier.fillMaxSize().screenBackdrop(backdrop)) { content() }
            }
        }
    }
}
