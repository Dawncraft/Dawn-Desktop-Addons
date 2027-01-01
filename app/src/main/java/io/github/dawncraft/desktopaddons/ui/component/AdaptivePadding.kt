package io.github.dawncraft.desktopaddons.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun adaptiveHorizontalPadding(
    maxContentWidth: Dp = 640.dp,
    minPadding: Dp = 12.dp,
): Dp = ((LocalConfiguration.current.screenWidthDp.dp - maxContentWidth) / 2).coerceAtLeast(minPadding)
