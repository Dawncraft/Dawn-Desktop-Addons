package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

@Composable
fun DawnTopAppBar(
    title: String,
    backdrop: LayerBackdrop?,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (backdrop != null) {
        GlassTopAppBar(
            title = title,
            expandable = false,
            backdrop = backdrop,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    } else {
        SmallTopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
}
