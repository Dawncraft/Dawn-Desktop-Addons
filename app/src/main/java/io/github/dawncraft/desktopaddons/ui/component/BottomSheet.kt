package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.dawncraft.desktopaddons.ui.theme.LocalOverlayBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@Composable
internal fun DawnBottomSheet(
    show: Boolean,
    title: String?,
    onDismissRequest: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val backdrop = LocalOverlayBackdrop.current
    if (backdrop != null) {
        GlassBottomSheet(
            show = show,
            backdrop = backdrop,
            title = title,
            onDismissRequest = onDismissRequest,
            progressiveBlur = true,
        ) { innerPadding ->
            content(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .navigationBarsPadding(),
            )
        }
    } else {
        WindowBottomSheet(
            show = show,
            title = title,
            onDismissRequest = onDismissRequest,
        ) {
            content(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()))
        }
    }
}
