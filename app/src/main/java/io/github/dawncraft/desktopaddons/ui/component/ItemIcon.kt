package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val ItemIconModifier = Modifier.size(22.dp)

@Composable
internal fun ItemIcon(symbol: VariableSymbol, enabled: Boolean = true) {
    Symbol(
        symbol = symbol,
        contentDescription = null,
        tint = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSurface,
        modifier = ItemIconModifier,
    )
}

@Composable
internal fun ItemIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onSurface,
        modifier = ItemIconModifier,
    )
}
