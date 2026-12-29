package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.dawncraft.desktopaddons.ui.theme.LocalLiquidGlassEnabled
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DawnTopAppBar(
    title: String,
    backdrop: LayerBackdrop?,
    scrollBehavior: ScrollBehavior,
    isContentScrolled: Boolean,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val navigationIcon: @Composable () -> Unit = {
        if (onBack != null) {
            DawnTopBarIconButton(
                symbol = MiuixIcons.Symbol.Back,
                onClick = onBack,
                plainModifier = Modifier.padding(start = 12.dp),
            )
        }
    }
    if (backdrop != null) {
        val blurDistance = with(LocalDensity.current) { GlassTopAppBarDefaults.ProgressiveBlurRampDistance.toPx() }
        GlassTopAppBar(
            title = title,
            scrollBehavior = scrollBehavior,
            isContentScrolled = isContentScrolled,
            expandable = false,
            progressiveBlur = true,
            backgroundAlpha = { (-scrollBehavior.state.visualContentOffset / blurDistance).coerceIn(0f, 1f) },
            backdrop = backdrop,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        SmallTopAppBar(
            title = title,
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}

@Composable
internal fun DawnTopBarIconButton(
    symbol: VariableSymbol,
    onClick: () -> Unit,
    contentDescription: String? = null,
    plainModifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        Symbol(symbol = symbol, contentDescription = contentDescription, tint = MiuixTheme.colorScheme.onSurface)
    }
    if (LocalLiquidGlassEnabled.current) {
        GlassIconButton(onClick = onClick, content = content)
    } else {
        IconButton(onClick = onClick, modifier = plainModifier, content = content)
    }
}
