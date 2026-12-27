package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DawnFloatingActionButton(
    onClick: () -> Unit,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    content: @Composable (Color) -> Unit,
) {
    val contentColor = MiuixTheme.colorScheme.onSurface
    if (backdrop != null) {
        GlassFloatingActionButton(
            onClick = onClick,
            backdrop = backdrop,
            material = GlassTopAppBarDefaults.buttonMaterial(),
            fill = GlassTopAppBarDefaults.buttonFill(),
            stroke = GlassTopAppBarDefaults.buttonStroke(),
            modifier = modifier,
        ) {
            content(contentColor)
        }
    } else {
        FloatingActionButton(
            onClick = onClick,
            containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
            modifier = modifier,
        ) {
            content(contentColor)
        }
    }
}
