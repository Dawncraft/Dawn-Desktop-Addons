package io.github.dawncraft.desktopaddons.ui.wallpaper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.ui.component.ItemIcon
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Panorama
import top.yukonga.miuix.kmp.icon.symbol.Surround
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import kotlin.math.roundToInt

private val FpsOptions = listOf(20, 30, 60)

@Composable
fun WallpaperSettingsSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
) {
    WindowBottomSheet(
        show = show,
        title = stringResource(R.string.wallpaper_settings_title),
        onDismissRequest = onDismissRequest,
    ) {
        WallpaperPreferences(
            modifier = Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        )
    }
}

@Composable
fun WallpaperPreferences(modifier: Modifier = Modifier) {
    val settings by AppStorage.wallpaperSettings.collectAsState()
    val fpsLabels = listOf(
        stringResource(R.string.wallpaper_fps_20),
        stringResource(R.string.wallpaper_fps_30),
        stringResource(R.string.wallpaper_fps_60),
    )
    val fpsIndex = when {
        settings.targetFps <= 20 -> 0
        settings.targetFps <= 30 -> 1
        else -> 2
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            SwitchPreference(
                checked = settings.touchInteractive,
                onCheckedChange = { enabled ->
                    AppStorage.updateWallpaperSettings { it.copy(touchInteractive = enabled) }
                },
                title = stringResource(R.string.wallpaper_touch_interactive),
                startAction = { ItemIcon(EditorIcons.TouchTap) },
            )

            SwitchPreference(
                checked = settings.gyroParallax,
                onCheckedChange = { enabled ->
                    AppStorage.updateWallpaperSettings { it.copy(gyroParallax = enabled) }
                },
                title = stringResource(R.string.wallpaper_gyro_parallax),
                startAction = { ItemIcon(MiuixIcons.Symbol.Surround) },
            )
            if (settings.gyroParallax) {
                StrengthSliderRow(
                    value = settings.gyroStrength,
                    onValueChange = { v ->
                        AppStorage.updateWallpaperSettings { it.copy(gyroStrength = v) }
                    },
                )
            }

            SwitchPreference(
                checked = settings.scrollParallax,
                onCheckedChange = { enabled ->
                    AppStorage.updateWallpaperSettings { it.copy(scrollParallax = enabled) }
                },
                title = stringResource(R.string.wallpaper_scroll_parallax),
                startAction = { ItemIcon(MiuixIcons.Symbol.Panorama) },
            )
            if (settings.scrollParallax) {
                StrengthSliderRow(
                    value = settings.scrollStrength,
                    onValueChange = { v ->
                        AppStorage.updateWallpaperSettings { it.copy(scrollStrength = v) }
                    },
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            WindowDropdownPreference(
                items = fpsLabels,
                selectedIndex = fpsIndex,
                title = stringResource(R.string.wallpaper_target_fps),
                startAction = { ItemIcon(EditorIcons.FpsGauge) },
                onSelectedIndexChange = { idx ->
                    AppStorage.updateWallpaperSettings { it.copy(targetFps = FpsOptions[idx]) }
                },
            )
        }
    }
}

@Composable
private fun StrengthSliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 52.dp, end = 16.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.wallpaper_strength),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = "${(value * 100).roundToInt()}%",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.1f..1f,
        )
    }
}
