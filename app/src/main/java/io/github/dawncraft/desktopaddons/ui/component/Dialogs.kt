package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.dawncraft.desktopaddons.ui.theme.LocalLiquidGlassEnabled
import io.github.dawncraft.desktopaddons.ui.theme.LocalOverlayBackdrop
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun DawnDialog(
    show: Boolean,
    title: String?,
    summary: String? = null,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (LocalLiquidGlassEnabled.current) {
        GlassDialog(
            show = show,
            backdrop = LocalOverlayBackdrop.current,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
            content = content,
        )
    } else {
        WindowDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
            content = content,
        )
    }
}

@Composable
internal fun DawnDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    insideMargin: PaddingValues? = null,
) {
    if (LocalLiquidGlassEnabled.current) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = if (primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
            insideMargin = insideMargin ?: GlassDialogButtonDefaults.InsideMargin,
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    } else {
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = if (primary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
            insideMargin = insideMargin ?: ButtonDefaults.InsideMargin,
        )
    }
}

@Composable
internal fun DawnDropdownPreference(
    items: List<String>,
    selectedIndex: Int,
    title: String,
    startAction: @Composable () -> Unit,
    onSelectedIndexChange: (Int) -> Unit,
) {
    if (LocalLiquidGlassEnabled.current) {
        GlassDropdownPreference(
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            startAction = startAction,
            onSelectedIndexChange = onSelectedIndexChange,
            backdrop = LocalOverlayBackdrop.current,
        )
    } else {
        WindowDropdownPreference(
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            startAction = startAction,
            onSelectedIndexChange = onSelectedIndexChange,
        )
    }
}
