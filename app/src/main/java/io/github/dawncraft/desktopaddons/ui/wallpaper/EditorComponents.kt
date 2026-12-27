package io.github.dawncraft.desktopaddons.ui.wallpaper

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.util.toast
import io.github.dawncraft.desktopaddons.wallpaper.data.ImportedAsset
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperAssetImporter
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.window.WindowDialog
import kotlin.math.roundToInt

val StudioBg = Color(0xFF0B0C10)
val StudioDeckBg = Color(0xFF14161D)
val StudioCardBg = Color(0xFF1E212B)
val StudioCardActive = Color(0xFF282D3B)
val StudioAccent = Color(0xFF3B82F6)
val StudioTextPrimary = Color(0xFFF3F4F6)
val StudioTextMuted = Color(0xFF9CA3AF)
val StudioDivider = Color(0xFF262A36)

val RainbowRingBrush = Brush.sweepGradient(
    listOf(
        Color(0xFFFF4D4D),
        Color(0xFFFFB84D),
        Color(0xFF4DFF88),
        Color(0xFF4DC3FF),
        Color(0xFFB84DFF),
        Color(0xFFFF4D4D),
    ),
)

class AssetImportLaunchers(
    val pickLive2D: () -> Unit,
    val pickModel3D: () -> Unit,
    val pickImage: () -> Unit,
    val pickVideo: () -> Unit,
)

@Composable
fun rememberAssetImportLaunchers(
    onImported: (ImportedAsset) -> Unit = {},
): AssetImportLaunchers {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val live2dPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                WallpaperAssetImporter.importLive2DZip(context, uri)
                    .onSuccess {
                        context.toast(R.string.wallpaper_import_success)
                        onImported(it)
                    }
                    .onFailure { context.toast(R.string.wallpaper_import_failed) }
            }
        }
    }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                WallpaperAssetImporter.importModel3D(context, uri)
                    .onSuccess {
                        context.toast(R.string.wallpaper_import_success)
                        onImported(it)
                    }
                    .onFailure { context.toast(R.string.wallpaper_import_failed) }
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                WallpaperAssetImporter.importImage(context, uri)
                    .onSuccess {
                        context.toast(R.string.wallpaper_import_success)
                        onImported(it)
                    }
                    .onFailure { context.toast(R.string.wallpaper_import_failed) }
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                WallpaperAssetImporter.importVideo(context, uri)
                    .onSuccess {
                        context.toast(R.string.wallpaper_import_success)
                        onImported(it)
                    }
                    .onFailure { context.toast(R.string.wallpaper_import_failed) }
            }
        }
    }

    return remember(live2dPicker, modelPicker, imagePicker, videoPicker) {
        AssetImportLaunchers(
            pickLive2D = { live2dPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            pickModel3D = { modelPicker.launch(arrayOf("*/*")) },
            pickImage = { imagePicker.launch(arrayOf("image/*")) },
            pickVideo = { videoPicker.launch(arrayOf("video/*")) },
        )
    }
}

@Composable
internal fun UnderlineSectionTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) StudioTextPrimary else StudioTextMuted,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(width = 24.dp, height = 2.dp)
                .clip(CircleShape)
                .background(if (selected) StudioAccent else Color.Transparent),
        )
    }
}

@Composable
internal fun BgModeTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) StudioCardActive else StudioCardBg)
            .border(
                width = if (selected) 1.2.dp else 0.dp,
                color = if (selected) StudioAccent else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon()
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) StudioTextPrimary else StudioTextMuted,
            maxLines = 1,
        )
    }
}

@Composable
internal fun GradientEndpointButton(
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.5.dp, RainbowRingBrush, CircleShape),
        )
        Text(text = label, fontSize = 11.sp, color = Color.White)
    }
}

@Composable
internal fun ParamGroupRow(
    label: String,
    stacked: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    if (stacked) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = label, fontSize = 11.sp, color = StudioTextMuted, maxLines = 1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = content,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = StudioTextMuted,
                modifier = Modifier.width(46.dp),
                maxLines = 1,
            )
            content()
        }
    }
}

@Composable
internal fun ParamSectionHeader(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        color = StudioTextMuted,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
internal fun NumericFieldBox(
    axis: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    decimals: Int,
    axisColor: Color,
    modifier: Modifier = Modifier,
    onValueCommit: (Float) -> Unit,
) {
    var showInput by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }
    val formatted = if (decimals == 0) "${value.roundToInt()}" else String.format("%.${decimals}f", value)

    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(StudioCardBg)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .clickable { onValueCommit((value - step).coerceIn(range.start, range.endInclusive)) },
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "−", fontSize = 12.sp, color = StudioTextMuted)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable {
                    textInput = formatted
                    showInput = true
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = axis,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = axisColor,
                softWrap = false,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = formatted,
                fontSize = 10.sp,
                color = StudioTextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .clickable { onValueCommit((value + step).coerceIn(range.start, range.endInclusive)) },
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "+", fontSize = 12.sp, color = StudioTextMuted)
        }
    }

    WindowDialog(
        show = showInput,
        title = axis,
        onDismissRequest = { showInput = false },
    ) {
        TextField(
            value = textInput,
            onValueChange = { textInput = it },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                text = stringResource(android.R.string.cancel),
                onClick = { showInput = false },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = {
                    textInput.trim().toFloatOrNull()?.let { parsed ->
                        onValueCommit(parsed.coerceIn(range.start, range.endInclusive))
                    }
                    showInput = false
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun CompactActionTag(
    symbol: VariableSymbol,
    text: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (danger) Color(0xFFF87171) else StudioTextPrimary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StudioCardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Symbol(symbol = symbol, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text = text, fontSize = 11.sp, color = tint)
    }
}

@Composable
internal fun StudioPillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) StudioAccent else StudioCardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else StudioTextPrimary,
            maxLines = 1,
        )
    }
}
