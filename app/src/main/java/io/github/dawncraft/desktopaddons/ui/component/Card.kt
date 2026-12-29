package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.dawncraft.desktopaddons.ui.theme.LocalLiquidGlassEnabled
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
internal fun DawnCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalLiquidGlassEnabled.current) {
        GlassCard(
            modifier = modifier,
            insideMargin = insideMargin,
            pressFeedbackType = pressFeedbackType,
            onClick = onClick,
            onLongPress = onLongPress,
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            insideMargin = insideMargin,
            pressFeedbackType = pressFeedbackType,
            onClick = onClick,
            onLongPress = onLongPress,
            content = content,
        )
    }
}
