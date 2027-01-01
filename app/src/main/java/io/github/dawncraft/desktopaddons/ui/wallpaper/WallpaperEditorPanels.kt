package io.github.dawncraft.desktopaddons.ui.wallpaper

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.ui.component.DawnDialog
import io.github.dawncraft.desktopaddons.ui.component.DawnDialogButton
import io.github.dawncraft.desktopaddons.ui.component.DawnTextField
import io.github.dawncraft.desktopaddons.wallpaper.data.AssetKind
import io.github.dawncraft.desktopaddons.wallpaper.data.CameraControlMode
import io.github.dawncraft.desktopaddons.wallpaper.data.CameraFitMode
import io.github.dawncraft.desktopaddons.wallpaper.data.ImportedAsset
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Model3DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.PlaneImageItem
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneBackground
import io.github.dawncraft.desktopaddons.wallpaper.data.Transform3D
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperPresets
import io.github.dawncraft.desktopaddons.wallpaper.script.WallpaperScriptStatus
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyColumnState
import top.yukonga.miuix.kmp.basic.ColorPicker
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Panorama
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.RotateLeft
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import java.io.File

private enum class ColorPickTarget {
    BG_SOLID,
    BG_GRADIENT_TOP,
    BG_GRADIENT_BOTTOM,
    SUN_COLOR,
}

private val PresetSolidColors = listOf(
    0xFF0B1020L,
    0xFF141828L,
    0xFF1F1630L,
    0xFF2B1B2EL,
    0xFF0E2433L,
    0xFF102A26L,
    0xFF242424L,
    0xFF1C2541L,
    0xFF3A1C35L,
    0xFF1A2A1FL,
    0xFF2E2218L,
    0xFFE8EDF5L,
)

private val PresetGradients = listOf(
    0xFF1A1C3EL to 0xFF0B1020L,
    0xFF28203CL to 0xFF0E1324L,
    0xFF173753L to 0xFF0A1929L,
    0xFF3E2631L to 0xFF17131EL,
    0xFF0F2027L to 0xFF203A43L,
    0xFF361F4EL to 0xFF121830L,
    0xFF1E3A5FL to 0xFF2B5876L,
    0xFF42275AL to 0xFF734B6DL,
    0xFF0D2F2AL to 0xFF07161AL,
    0xFF4B2838L to 0xFF1D1E38L,
)

private val PresetSunColors = listOf(
    0xFFFFF6EBL,
    0xFFFFFFFFL,
    0xFFFFDFBAL,
    0xFFCFE8FFL,
    0xFFFFC9D6L,
    0xFFD9C9FFL,
)

@Composable
fun StudioBottomDeck(
    session: EditorSession,
    importedAssets: List<ImportedAsset>,
    scriptStatus: WallpaperScriptStatus,
    assetPickers: AssetImportLaunchers,
    onDeleteImportedAsset: (ImportedAsset) -> Unit,
    onOpenAssetLibrary: () -> Unit,
    isSidePanel: Boolean = false,
    isTablet: Boolean = false,
) {
    val mode = session.dockMode
    val containerModifier = if (isSidePanel) {
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
            .background(StudioDeckBg)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
    } else {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(StudioDeckBg)
            .navigationBarsPadding()
    }

    if (isSidePanel && mode == null) {
        Column(
            modifier = containerModifier.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DockTabs(mode = null, compact = true, mergeLayers = isTablet, onToggle = session::toggleDock)
        }
        return
    }

    Column(modifier = containerModifier) {
        if (mode != null) {
            val panelHeight = when (mode) {
                EditorDockMode.ASSETS -> 154.dp
                EditorDockMode.LAYERS -> 186.dp
                EditorDockMode.ADJUST -> 196.dp
                EditorDockMode.ENVIRONMENT -> 212.dp
            }
            Box(
                modifier = if (isSidePanel) {
                    Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)
                } else {
                    Modifier.fillMaxWidth().height(panelHeight).padding(top = 8.dp)
                },
            ) {
                when (mode) {
                    EditorDockMode.ASSETS -> StudioAssetsPanel(
                        session = session,
                        importedAssets = importedAssets,
                        assetPickers = assetPickers,
                        compact = isSidePanel,
                        onDeleteImportedAsset = onDeleteImportedAsset,
                        onOpenAssetLibrary = onOpenAssetLibrary,
                    )
                    EditorDockMode.LAYERS, EditorDockMode.ADJUST -> when {
                        isTablet -> StudioLayersInspectorPanel(session = session)
                        mode == EditorDockMode.LAYERS -> StudioLayersPanel(session = session)
                        else -> StudioInspectorPanel(session = session, compact = isSidePanel)
                    }
                    EditorDockMode.ENVIRONMENT -> StudioEnvironmentPanel(
                        session = session,
                        importedImages = importedAssets.filter { it.kind == AssetKind.IMAGE_2D },
                        importedVideos = importedAssets.filter { it.kind == AssetKind.VIDEO },
                        scriptStatus = scriptStatus,
                        compact = isSidePanel,
                        onPickVideo = assetPickers.pickVideo,
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = StudioDivider)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = if (isSidePanel) 6.dp else 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockTabs(mode = mode, compact = isSidePanel, mergeLayers = isTablet, onToggle = session::toggleDock)
        }
    }
}

@Composable
private fun DockTabs(
    mode: EditorDockMode?,
    compact: Boolean,
    mergeLayers: Boolean,
    onToggle: (EditorDockMode) -> Unit,
) {
    val layersLabel = stringResource(R.string.wallpaper_layers)
    val inspectorLabel = stringResource(R.string.wallpaper_inspector)
    val inspectorMode = if (mergeLayers && mode == EditorDockMode.LAYERS) EditorDockMode.LAYERS else EditorDockMode.ADJUST

    DockModeTab(
        symbol = MiuixIcons.Symbol.Add,
        label = stringResource(R.string.wallpaper_add_asset),
        selected = mode == EditorDockMode.ASSETS,
        compact = compact,
        onClick = { onToggle(EditorDockMode.ASSETS) },
    )
    if (!mergeLayers) {
        DockModeTab(
            symbol = MiuixIcons.Symbol.ListView,
            label = layersLabel,
            selected = mode == EditorDockMode.LAYERS,
            compact = compact,
            onClick = { onToggle(EditorDockMode.LAYERS) },
        )
    }
    DockModeTab(
        symbol = MiuixIcons.Symbol.Tune,
        label = if (mergeLayers) "$layersLabel/$inspectorLabel" else inspectorLabel,
        selected = mode == inspectorMode,
        compact = compact,
        onClick = { onToggle(inspectorMode) },
    )
    DockModeTab(
        imageVector = EditorIcons.Environment,
        label = stringResource(R.string.wallpaper_environment),
        selected = mode == EditorDockMode.ENVIRONMENT,
        compact = compact,
        onClick = { onToggle(EditorDockMode.ENVIRONMENT) },
    )
}

@Composable
private fun DockModeTab(
    symbol: VariableSymbol? = null,
    imageVector: ImageVector? = null,
    label: String,
    selected: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (selected) StudioTextPrimary else StudioTextMuted
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 18.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (symbol != null) {
            Symbol(symbol = symbol, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        } else if (imageVector != null) {
            Icon(imageVector = imageVector, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(width = 14.dp, height = 2.dp)
                .clip(CircleShape)
                .background(if (selected) StudioAccent else Color.Transparent),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudioAssetsPanel(
    session: EditorSession,
    importedAssets: List<ImportedAsset>,
    assetPickers: AssetImportLaunchers,
    compact: Boolean = false,
    onDeleteImportedAsset: (ImportedAsset) -> Unit,
    onOpenAssetLibrary: () -> Unit,
) {
    var category by remember { mutableIntStateOf(0) }
    val categories = listOf(
        stringResource(R.string.wallpaper_type_live2d),
        stringResource(R.string.wallpaper_type_3d),
        stringResource(R.string.wallpaper_assets_images),
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = if (compact) Arrangement.spacedBy(12.dp) else Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                categories.forEachIndexed { idx, label ->
                    UnderlineSectionTab(
                        text = label,
                        selected = category == idx,
                        onClick = { category = idx },
                    )
                }
            }
            Text(
                text = stringResource(R.string.wallpaper_assets_manage),
                fontSize = 12.sp,
                color = StudioAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenAssetLibrary)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        AdaptiveThumbGrid(
            vertical = compact,
            minCellWidth = 72.dp,
            rowHeight = 98.dp,
            spacing = 10.dp,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 10.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .aspectRatio(72f / 88f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioCardBg)
                        .border(1.dp, StudioAccent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable {
                            when (category) {
                                0 -> assetPickers.pickLive2D()
                                1 -> assetPickers.pickModel3D()
                                else -> assetPickers.pickImage()
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Import,
                        contentDescription = null,
                        tint = StudioAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = stringResource(R.string.wallpaper_import), fontSize = 11.sp, color = StudioAccent)
                }
            }

            when (category) {
                0 -> {
                    items(importedAssets.filter { it.kind == AssetKind.LIVE2D }, key = { it.id }) { asset ->
                        AssetThumbTile(
                            name = asset.name,
                            previewPath = asset.previewPath,
                            badge = "L2D",
                            onClick = { session.addImportedAsset(asset) },
                            onLongClick = { onDeleteImportedAsset(asset) },
                        )
                    }
                }
                1 -> {
                    items(WallpaperPresets.models, key = { it.id }) { tpl ->
                        AssetThumbTile(
                            name = tpl.name,
                            previewPath = null,
                            badge = "3D",
                            onClick = { session.addBuiltinModel(tpl) },
                            onLongClick = null,
                        )
                    }
                    items(importedAssets.filter { it.kind == AssetKind.MODEL_3D }, key = { it.id }) { asset ->
                        AssetThumbTile(
                            name = asset.name,
                            previewPath = asset.previewPath,
                            badge = "3D",
                            onClick = { session.addImportedAsset(asset) },
                            onLongClick = { onDeleteImportedAsset(asset) },
                        )
                    }
                }
                else -> {
                    items(importedAssets.filter { it.kind == AssetKind.IMAGE_2D }, key = { it.id }) { asset ->
                        AssetThumbTile(
                            name = asset.name,
                            previewPath = asset.previewPath,
                            badge = "2D",
                            onClick = { session.addImportedAsset(asset) },
                            onLongClick = { onDeleteImportedAsset(asset) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AssetThumbTile(
    name: String,
    previewPath: String?,
    badge: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .aspectRatio(72f / 88f)
            .clip(RoundedCornerShape(14.dp))
            .background(StudioCardBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(StudioCardActive),
            contentAlignment = Alignment.Center,
        ) {
            val file = previewPath?.let(::File)?.takeIf { it.isFile }
            if (file != null) {
                AsyncImage(
                    model = file,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = badge,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StudioTextPrimary.copy(alpha = 0.85f),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = name,
            fontSize = 10.sp,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AdaptiveThumbGrid(
    vertical: Boolean,
    minCellWidth: Dp,
    rowHeight: Dp,
    spacing: Dp,
    contentPadding: PaddingValues,
    content: LazyGridScope.() -> Unit,
) {
    val arrangement = Arrangement.spacedBy(spacing)
    if (vertical) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minCellWidth),
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            horizontalArrangement = arrangement,
            verticalArrangement = arrangement,
            content = content,
        )
    } else {
        LazyHorizontalGrid(
            rows = GridCells.Fixed(1),
            modifier = Modifier.fillMaxWidth().height(rowHeight),
            contentPadding = contentPadding,
            horizontalArrangement = arrangement,
            verticalArrangement = arrangement,
            content = content,
        )
    }
}

@Composable
private fun AdaptiveChipRow(
    wrap: Boolean,
    spacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val arrangement = Arrangement.spacedBy(spacing)
    if (wrap) {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = arrangement,
            verticalArrangement = arrangement,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    } else {
        Row(
            modifier = modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

@Composable
private fun StudioLayersInspectorPanel(session: EditorSession) {
    if (session.scene.items.isEmpty()) {
        StudioLayersPanel(session = session)
        return
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StudioLayersPanel(
            session = session,
            modifier = Modifier.fillMaxWidth().heightIn(max = 232.dp),
        )
        HorizontalDivider(thickness = 0.5.dp, color = StudioDivider)
        StudioInspectorPanel(session = session, compact = true)
    }
}

@Composable
private fun StudioLayersPanel(
    session: EditorSession,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val items = session.scene.items
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.wallpaper_no_layers), fontSize = 13.sp, color = StudioTextMuted)
        }
        return
    }
    val sorted = items.sortedByDescending { it.transform.z }
    val haptic = LocalHapticFeedback.current
    val latestSession by rememberUpdatedState(session)
    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyColumnState(lazyListState) { from, to ->
        latestSession.reorderItems(from.index, to.index)
    }

    LaunchedEffect(session.selectedItemId) {
        val index = sorted.indexOfFirst { it.id == session.selectedItemId }
        if (index >= 0 && lazyListState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            lazyListState.animateScrollToItem(index)
        }
    }

    LazyColumn(
        state = lazyListState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(sorted, key = { it.id }) { item ->
            ReorderableItem(reorderState, key = item.id) { isDragging ->
                val isSelected = item.id == session.selectedItemId
                val tag = when (item) {
                    is Live2DItem -> "L2D"
                    is Model3DItem -> "3D"
                    is PlaneImageItem -> "2D"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDragging || isSelected) StudioCardActive else StudioCardBg)
                        .border(
                            width = if (isDragging || isSelected) 1.dp else 0.dp,
                            color = when {
                                isDragging -> StudioAccent
                                isSelected -> StudioAccent.copy(alpha = 0.8f)
                                else -> Color.Transparent
                            },
                            shape = RoundedCornerShape(12.dp),
                        )
                        .longPressDraggableHandle(
                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragStopped = { session.commitCurrent() },
                        )
                        .clickable { session.selectedItemId = item.id }
                        .padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .draggableHandle(
                                onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDragStopped = { session.commitCurrent() },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = EditorIcons.DragHandle,
                            contentDescription = null,
                            tint = if (isDragging) StudioAccent else StudioTextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) StudioAccent.copy(alpha = 0.22f) else StudioDeckBg)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = tag,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) StudioAccent else StudioTextMuted,
                        )
                    }
                    Text(
                        text = item.name,
                        fontSize = 13.sp,
                        color = if (item.visible) StudioTextPrimary else StudioTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    LayerRowIcon(
                        symbol = if (item.visible) MiuixIcons.Symbol.Show else MiuixIcons.Symbol.Hide,
                        tint = if (item.visible) StudioTextPrimary else StudioTextMuted,
                        onClick = { session.toggleVisible(item.id) },
                    )
                    LayerRowIcon(
                        symbol = MiuixIcons.Symbol.Copy,
                        onClick = { session.duplicateItem(item.id) },
                    )
                    LayerRowIcon(
                        symbol = MiuixIcons.Symbol.Delete,
                        tint = Color(0xFFF87171),
                        onClick = { session.deleteItem(item.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LayerRowIcon(
    symbol: VariableSymbol,
    tint: Color = StudioTextPrimary,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, minWidth = 30.dp, minHeight = 30.dp) {
        Symbol(symbol = symbol, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun StudioInspectorPanel(
    session: EditorSession,
    compact: Boolean = false,
) {
    val item = session.selectedItem
    if (item == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.wallpaper_select_hint), fontSize = 13.sp, color = StudioTextMuted)
        }
        return
    }

    val t = item.transform
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = item.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = StudioTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactActionTag(
                    symbol = MiuixIcons.Symbol.Reset,
                    text = stringResource(R.string.wallpaper_reset),
                    onClick = { session.updateItem(item.withTransform(Transform3D()), true) },
                )
                CompactActionTag(
                    symbol = MiuixIcons.Symbol.Delete,
                    text = stringResource(R.string.wallpaper_delete),
                    danger = true,
                    onClick = { session.deleteItem(item.id) },
                )
            }
        }

        ParamGroupRow(label = stringResource(R.string.wallpaper_position), stacked = compact) {
            NumericFieldBox("X", t.x, -3f..3f, 0.05f, 2, Color(0xFFF87171), Modifier.weight(1f)) {
                session.updateItem(item.withTransform(t.copy(x = it)), true)
            }
            NumericFieldBox("Y", t.y, -3f..3f, 0.05f, 2, Color(0xFF4ADE80), Modifier.weight(1f)) {
                session.updateItem(item.withTransform(t.copy(y = it)), true)
            }
            NumericFieldBox("Z", t.z, -3.5f..2f, 0.1f, 2, Color(0xFF60A5FA), Modifier.weight(1f)) {
                session.updateItem(item.withTransform(t.copy(z = it)), true)
            }
        }

        ParamGroupRow(label = stringResource(R.string.wallpaper_rotation), stacked = compact) {
            NumericFieldBox("X", t.rotX, -180f..180f, 5f, 0, Color(0xFFF87171), Modifier.weight(1f)) {
                session.updateItem(item.withTransform(t.copy(rotX = it)), true)
            }
            NumericFieldBox("Y", t.rotY, -180f..180f, 5f, 0, Color(0xFF4ADE80), Modifier.weight(1f)) {
                session.updateItem(item.withTransform(t.copy(rotY = it)), true)
            }
            NumericFieldBox("Z", t.rotZ, -180f..180f, 5f, 0, Color(0xFF60A5FA), Modifier.weight(1f)) {
                session.updateItem(item.withTransform(t.copy(rotZ = it)), true)
            }
        }

        ParamGroupRow(label = stringResource(R.string.wallpaper_scale), stacked = compact) {
            NumericFieldBox("×", t.scale, 0.1f..4f, 0.05f, 2, StudioAccent, Modifier.weight(1f)) {
                session.updateItem(item.withTransform(t.copy(scale = it)), true)
            }
        }

        when (item) {
            is Live2DItem -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPillChip(
                        text = stringResource(R.string.wallpaper_physics),
                        selected = item.enablePhysics,
                        onClick = { session.updateItem(item.copy(enablePhysics = !item.enablePhysics), true) },
                    )
                    StudioPillChip(
                        text = stringResource(R.string.wallpaper_eye_track),
                        selected = item.enableEyeTrack,
                        onClick = { session.updateItem(item.copy(enableEyeTrack = !item.enableEyeTrack), true) },
                    )
                    StudioPillChip(
                        text = stringResource(R.string.wallpaper_tap_motion),
                        selected = item.tapRandomMotion,
                        onClick = { session.updateItem(item.copy(tapRandomMotion = !item.tapRandomMotion), true) },
                    )
                }
                if (item.motionFiles.isNotEmpty()) {
                    ParamSectionHeader(stringResource(R.string.wallpaper_motion))
                    AdaptiveChipRow(wrap = compact, spacing = 6.dp) {
                        item.motionFiles.forEachIndexed { idx, path ->
                            StudioPillChip(
                                text = formatLive2DFileName(path),
                                selected = item.activeMotionIndex == idx,
                                onClick = { session.updateItem(item.copy(activeMotionIndex = idx), true) },
                            )
                        }
                    }
                }
                if (item.expressionFiles.isNotEmpty()) {
                    ParamSectionHeader(stringResource(R.string.wallpaper_expression))
                    val entries = listOf(-1 to stringResource(R.string.wallpaper_expression_none)) +
                        item.expressionFiles.mapIndexed { idx, p -> idx to formatLive2DFileName(p) }
                    AdaptiveChipRow(wrap = compact, spacing = 6.dp) {
                        entries.forEach { (idx, label) ->
                            StudioPillChip(
                                text = label,
                                selected = item.activeExpressionIndex == idx,
                                onClick = { session.updateItem(item.copy(activeExpressionIndex = idx), true) },
                            )
                        }
                    }
                }
            }
            is Model3DItem -> {
                ParamGroupRow(label = stringResource(R.string.wallpaper_auto_rotate)) {
                    NumericFieldBox("°/s", item.autoRotateSpeed, -120f..120f, 6f, 0, StudioAccent, Modifier.weight(1f)) {
                        session.updateItem(item.copy(autoRotateSpeed = it), true)
                    }
                    StudioPillChip(
                        text = stringResource(R.string.wallpaper_auto_animate),
                        selected = item.autoAnimate,
                        onClick = { session.updateItem(item.copy(autoAnimate = !item.autoAnimate), true) },
                    )
                }
            }
            is PlaneImageItem -> {
                ParamGroupRow(label = stringResource(R.string.wallpaper_width)) {
                    NumericFieldBox("W", item.width, 0.3f..6f, 0.1f, 2, StudioAccent, Modifier.weight(1f)) {
                        session.updateItem(item.copy(width = it), true)
                    }
                    StudioPillChip(
                        text = stringResource(R.string.wallpaper_billboard),
                        selected = item.billboard,
                        onClick = { session.updateItem(item.copy(billboard = !item.billboard), true) },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun StudioEnvironmentPanel(
    session: EditorSession,
    importedImages: List<ImportedAsset>,
    importedVideos: List<ImportedAsset>,
    scriptStatus: WallpaperScriptStatus,
    compact: Boolean = false,
    onPickVideo: () -> Unit,
) {
    val background = session.scene.background
    val lighting = session.scene.lighting
    val camera = session.scene.camera
    val script = session.scene.script

    var topSection by remember { mutableIntStateOf(0) }
    var colorTarget by remember { mutableStateOf<ColorPickTarget?>(null) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var draftScript by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UnderlineSectionTab(stringResource(R.string.wallpaper_env_background), topSection == 0) { topSection = 0 }
            UnderlineSectionTab(stringResource(R.string.wallpaper_env_lighting), topSection == 1) { topSection = 1 }
            UnderlineSectionTab(stringResource(R.string.wallpaper_camera), topSection == 2) { topSection = 2 }
            UnderlineSectionTab(stringResource(R.string.wallpaper_env_script), topSection == 3) { topSection = 3 }
        }

        when (topSection) {
            0 -> {
                val bgMode = when (background) {
                    is SceneBackground.SolidColor -> 0
                    is SceneBackground.Gradient -> 1
                    is SceneBackground.Image -> 2
                    is SceneBackground.Panorama -> 3
                    is SceneBackground.Video -> 4
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BgModeTile(
                        label = stringResource(R.string.wallpaper_bg_solid),
                        selected = bgMode == 0,
                        onClick = {
                            if (background !is SceneBackground.SolidColor) {
                                session.updateBackground(SceneBackground.SolidColor(0xFF101624L), true)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color((background as? SceneBackground.SolidColor)?.colorArgb ?: 0xFF283A66L))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(5.dp)),
                        )
                    }
                    BgModeTile(
                        label = stringResource(R.string.wallpaper_bg_gradient),
                        selected = bgMode == 1,
                        onClick = {
                            if (background !is SceneBackground.Gradient) {
                                session.updateBackground(SceneBackground.Gradient(), true)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        val g = background as? SceneBackground.Gradient
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(g?.topColorArgb ?: 0xFF3B82F6L),
                                            Color(g?.bottomColorArgb ?: 0xFF0E1528L),
                                        ),
                                    ),
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(5.dp)),
                        )
                    }
                    BgModeTile(
                        label = stringResource(R.string.wallpaper_bg_image),
                        selected = bgMode == 2,
                        onClick = {
                            val first = importedImages.firstOrNull()
                            session.updateBackground(SceneBackground.Image(first?.path.orEmpty(), isAsset = false), first != null)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Image,
                            contentDescription = null,
                            tint = if (bgMode == 2) StudioAccent else StudioTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    BgModeTile(
                        label = stringResource(R.string.wallpaper_bg_video),
                        selected = bgMode == 4,
                        onClick = {
                            val first = importedVideos.firstOrNull()
                            session.updateBackground(SceneBackground.Video(first?.path.orEmpty(), isAsset = false), first != null)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = EditorIcons.Video,
                            contentDescription = null,
                            tint = if (bgMode == 4) StudioAccent else StudioTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    BgModeTile(
                        label = stringResource(R.string.wallpaper_bg_panorama),
                        selected = bgMode == 3,
                        onClick = {
                            val first = importedImages.firstOrNull()
                            session.updateBackground(SceneBackground.Panorama(first?.path.orEmpty(), isAsset = false), first != null)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Panorama,
                            contentDescription = null,
                            tint = if (bgMode == 3) StudioAccent else StudioTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                when (background) {
                    is SceneBackground.SolidColor -> {
                        val hex = String.format("#%06X", (background.colorArgb and 0xFFFFFFL).toInt())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StudioCardBg)
                                    .border(1.dp, StudioDivider, RoundedCornerShape(12.dp))
                                    .clickable { colorTarget = ColorPickTarget.BG_SOLID }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(background.colorArgb))
                                        .border(2.dp, RainbowRingBrush, CircleShape),
                                )
                                Text(text = hex, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = StudioTextPrimary)
                            }
                            AdaptiveChipRow(wrap = compact, spacing = 8.dp, modifier = Modifier.weight(1f)) {
                                PresetSolidColors.forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(
                                                width = if (argb == background.colorArgb) 2.dp else 1.dp,
                                                color = if (argb == background.colorArgb) StudioAccent else Color.White.copy(alpha = 0.2f),
                                                shape = CircleShape,
                                            )
                                            .clickable { session.updateBackground(SceneBackground.SolidColor(argb), true) },
                                    )
                                }
                            }
                        }
                    }
                    is SceneBackground.Gradient -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(background.topColorArgb), Color(background.bottomColorArgb)),
                                        ),
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                GradientEndpointButton(
                                    label = stringResource(R.string.wallpaper_color_top),
                                    color = Color(background.topColorArgb),
                                    onClick = { colorTarget = ColorPickTarget.BG_GRADIENT_TOP },
                                )
                                GradientEndpointButton(
                                    label = stringResource(R.string.wallpaper_color_bottom),
                                    color = Color(background.bottomColorArgb),
                                    onClick = { colorTarget = ColorPickTarget.BG_GRADIENT_BOTTOM },
                                )
                            }
                            val presetShape = if (compact) RoundedCornerShape(10.dp) else CircleShape
                            AdaptiveThumbGrid(
                                vertical = compact,
                                minCellWidth = 54.dp,
                                rowHeight = 38.dp,
                                spacing = 8.dp,
                                contentPadding = PaddingValues(bottom = 10.dp),
                            ) {
                                items(PresetGradients) { (top, bottom) ->
                                    val selected = background.topColorArgb == top && background.bottomColorArgb == bottom
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(presetShape)
                                            .background(Brush.verticalGradient(listOf(Color(top), Color(bottom))))
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) StudioAccent else Color.White.copy(alpha = 0.2f),
                                                shape = presetShape,
                                            )
                                            .clickable { session.updateBackground(SceneBackground.Gradient(top, bottom), true) },
                                    )
                                }
                            }
                        }
                    }
                    is SceneBackground.Image,
                    is SceneBackground.Panorama -> {
                        val isPano = background is SceneBackground.Panorama
                        val activePath = when (background) {
                            is SceneBackground.Image -> background.assetPath
                            is SceneBackground.Panorama -> background.assetPath
                        }
                        if (importedImages.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StudioCardBg)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.wallpaper_no_imported_images),
                                    fontSize = 12.sp,
                                    color = StudioTextMuted,
                                    modifier = Modifier.weight(1f),
                                )
                                StudioPillChip(
                                    text = stringResource(R.string.wallpaper_go_assets),
                                    selected = true,
                                    onClick = { session.dockMode = EditorDockMode.ASSETS },
                                )
                            }
                        } else {
                            AdaptiveThumbGrid(
                                vertical = compact,
                                minCellWidth = 64.dp,
                                rowHeight = 64.dp,
                                spacing = 8.dp,
                                contentPadding = PaddingValues(bottom = 10.dp),
                            ) {
                                items(importedImages, key = { it.id }) { asset ->
                                    val selected = asset.path == activePath
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) StudioAccent else StudioDivider,
                                                shape = RoundedCornerShape(10.dp),
                                            )
                                            .clickable {
                                                val next = if (isPano) {
                                                    SceneBackground.Panorama(asset.path, isAsset = false)
                                                } else {
                                                    SceneBackground.Image(asset.path, isAsset = false)
                                                }
                                                session.updateBackground(next, true)
                                            },
                                    ) {
                                        AsyncImage(
                                            model = File(asset.path),
                                            contentDescription = asset.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    is SceneBackground.Video -> {
                        AdaptiveThumbGrid(
                            vertical = compact,
                            minCellWidth = 64.dp,
                            rowHeight = 64.dp,
                            spacing = 8.dp,
                            contentPadding = PaddingValues(bottom = 10.dp),
                        ) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(StudioCardBg)
                                        .border(1.dp, StudioAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                        .clickable(onClick = onPickVideo),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Symbol(
                                        symbol = MiuixIcons.Symbol.Import,
                                        contentDescription = null,
                                        tint = StudioAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(text = stringResource(R.string.wallpaper_import), fontSize = 9.sp, color = StudioAccent)
                                }
                            }
                            items(importedVideos, key = { it.id }) { asset ->
                                val selected = !background.isAsset && background.assetPath == asset.path
                                val thumb = asset.previewPath?.let(::File)?.takeIf { it.isFile }
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(StudioCardBg)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) StudioAccent else StudioDivider,
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable {
                                            session.updateBackground(SceneBackground.Video(asset.path, isAsset = false), true)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (thumb != null) {
                                        AsyncImage(
                                            model = thumb,
                                            contentDescription = asset.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(text = "MP4", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = StudioTextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ParamGroupRow(label = stringResource(R.string.wallpaper_light_ibl), stacked = compact) {
                        NumericFieldBox("K", lighting.iblIntensity / 1000f, 2f..60f, 2f, 0, StudioAccent, Modifier.weight(1f)) {
                            session.updateLighting(lighting.copy(iblIntensity = it * 1000f), true)
                        }
                        NumericFieldBox(
                            axis = stringResource(R.string.wallpaper_light_sun),
                            value = lighting.sunIntensity / 1000f,
                            range = 0f..150f,
                            step = 5f,
                            decimals = 0,
                            axisColor = Color(0xFFFBBF24),
                            modifier = Modifier.weight(1f),
                        ) {
                            session.updateLighting(lighting.copy(sunIntensity = it * 1000f), true)
                        }
                    }
                    ParamGroupRow(label = stringResource(R.string.wallpaper_sun_azimuth), stacked = compact) {
                        NumericFieldBox("H°", lighting.sunAzimuth, -180f..180f, 10f, 0, StudioTextMuted, Modifier.weight(1f)) {
                            session.updateLighting(lighting.copy(sunAzimuth = it), true)
                        }
                        NumericFieldBox("V°", lighting.sunElevation, 0f..85f, 5f, 0, StudioTextMuted, Modifier.weight(1f)) {
                            session.updateLighting(lighting.copy(sunElevation = it), true)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = stringResource(R.string.wallpaper_sun_color), fontSize = 11.sp, color = StudioTextMuted)
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(lighting.sunColorArgb))
                                .border(2.5.dp, RainbowRingBrush, CircleShape)
                                .clickable { colorTarget = ColorPickTarget.SUN_COLOR },
                        )
                        PresetSunColors.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (argb == lighting.sunColorArgb) 2.dp else 1.dp,
                                        color = if (argb == lighting.sunColorArgb) StudioAccent else StudioDivider,
                                        shape = CircleShape,
                                    )
                                    .clickable { session.updateLighting(lighting.copy(sunColorArgb = argb), true) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            2 -> {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BgModeTile(
                            label = stringResource(R.string.wallpaper_camera_fixed),
                            selected = camera.mode == CameraControlMode.FIXED,
                            onClick = { session.updateCamera(camera.copy(mode = CameraControlMode.FIXED), true) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Symbol(
                                symbol = MiuixIcons.Symbol.Lock,
                                contentDescription = null,
                                tint = if (camera.mode == CameraControlMode.FIXED) StudioAccent else StudioTextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        BgModeTile(
                            label = stringResource(R.string.wallpaper_camera_pan),
                            selected = camera.mode == CameraControlMode.PAN,
                            onClick = { session.updateCamera(camera.copy(mode = CameraControlMode.PAN), true) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = EditorIcons.PanHorizontal,
                                contentDescription = null,
                                tint = if (camera.mode == CameraControlMode.PAN) StudioAccent else StudioTextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        BgModeTile(
                            label = stringResource(R.string.wallpaper_camera_orbit),
                            selected = camera.mode == CameraControlMode.ORBIT,
                            onClick = { session.updateCamera(camera.copy(mode = CameraControlMode.ORBIT), true) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Symbol(
                                symbol = MiuixIcons.Symbol.RotateLeft,
                                contentDescription = null,
                                tint = if (camera.mode == CameraControlMode.ORBIT) StudioAccent else StudioTextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    ParamGroupRow(label = stringResource(R.string.wallpaper_camera_framing), stacked = compact) {
                        StudioPillChip(
                            text = stringResource(R.string.wallpaper_camera_fit),
                            selected = camera.fitMode == CameraFitMode.FIT,
                            onClick = { session.updateCamera(camera.copy(fitMode = CameraFitMode.FIT), true) },
                        )
                        StudioPillChip(
                            text = stringResource(R.string.wallpaper_camera_cover),
                            selected = camera.fitMode == CameraFitMode.COVER,
                            onClick = { session.updateCamera(camera.copy(fitMode = CameraFitMode.COVER), true) },
                        )
                    }
                    ParamGroupRow(label = stringResource(R.string.wallpaper_camera), stacked = compact) {
                        NumericFieldBox("FOV", camera.fov, 25f..75f, 2f, 0, StudioAccent, Modifier.weight(1f)) {
                            session.updateCamera(camera.copy(fov = it), true)
                        }
                        NumericFieldBox(
                            axis = stringResource(R.string.wallpaper_distance),
                            value = camera.distance,
                            range = 1.6f..8.0f,
                            step = 0.2f,
                            decimals = 1,
                            axisColor = StudioTextMuted,
                            modifier = Modifier.weight(1f),
                        ) {
                            session.updateCamera(camera.copy(distance = it), true)
                        }
                    }
                    when (camera.mode) {
                        CameraControlMode.PAN -> {
                            ParamGroupRow(label = stringResource(R.string.wallpaper_camera_parallax), stacked = compact) {
                                NumericFieldBox(
                                    axis = stringResource(R.string.wallpaper_camera_pan_range),
                                    value = camera.scrollRange,
                                    range = 0f..0.8f,
                                    step = 0.05f,
                                    decimals = 2,
                                    axisColor = StudioAccent,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    session.updateCamera(camera.copy(scrollRange = it), true)
                                }
                            }
                        }
                        CameraControlMode.ORBIT -> {
                            ParamGroupRow(label = stringResource(R.string.wallpaper_camera_parallax), stacked = compact) {
                                NumericFieldBox(
                                    axis = stringResource(R.string.wallpaper_camera_scroll_range),
                                    value = camera.scrollRange,
                                    range = 0f..0.8f,
                                    step = 0.05f,
                                    decimals = 2,
                                    axisColor = StudioAccent,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    session.updateCamera(camera.copy(scrollRange = it), true)
                                }
                                NumericFieldBox(
                                    axis = stringResource(R.string.wallpaper_camera_gyro_range),
                                    value = camera.gyroRange,
                                    range = 0f..0.8f,
                                    step = 0.05f,
                                    decimals = 2,
                                    axisColor = StudioTextMuted,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    session.updateCamera(camera.copy(gyroRange = it), true)
                                }
                            }
                        }
                        CameraControlMode.FIXED -> Unit
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val statusText = when {
                        script.isBlank() -> stringResource(R.string.wallpaper_script_empty)
                        scriptStatus.error != null -> "${stringResource(R.string.wallpaper_script_error)}: ${scriptStatus.error}"
                        else -> stringResource(R.string.wallpaper_script_running)
                    }
                    val statusColor = when {
                        scriptStatus.error != null -> Color(0xFFF87171)
                        script.isNotBlank() -> Color(0xFF4ADE80)
                        else -> StudioTextMuted
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioCardBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = statusText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = statusColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            scriptStatus.logs.lastOrNull()?.let { lastLog ->
                                Text(
                                    text = lastLog,
                                    fontSize = 10.sp,
                                    color = StudioTextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        StudioPillChip(
                            text = stringResource(R.string.wallpaper_script_edit),
                            selected = true,
                            onClick = {
                                draftScript = script
                                showScriptDialog = true
                            },
                        )
                    }
                    Text(
                        text = stringResource(R.string.wallpaper_script_hint),
                        fontSize = 10.sp,
                        color = StudioTextMuted,
                        lineHeight = 14.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }

    DawnDialog(
        show = showScriptDialog,
        title = stringResource(R.string.wallpaper_env_script),
        onDismissRequest = { showScriptDialog = false },
    ) {
        DawnTextField(
            value = draftScript,
            onValueChange = { draftScript = it },
            singleLine = false,
            minLines = 8,
            maxLines = 14,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DawnDialogButton(
                text = stringResource(R.string.wallpaper_script_clear),
                onClick = {
                    draftScript = ""
                    session.updateScript("")
                    showScriptDialog = false
                },
                modifier = Modifier.weight(1f),
            )
            DawnDialogButton(
                text = stringResource(android.R.string.cancel),
                onClick = { showScriptDialog = false },
                modifier = Modifier.weight(1f),
            )
            DawnDialogButton(
                text = stringResource(R.string.wallpaper_script_run),
                onClick = {
                    session.updateScript(draftScript)
                    showScriptDialog = false
                },
                primary = true,
                modifier = Modifier.weight(1f),
            )
        }
    }

    val activeTarget = colorTarget
    DawnDialog(
        show = activeTarget != null,
        title = when (activeTarget) {
            ColorPickTarget.SUN_COLOR -> stringResource(R.string.wallpaper_sun_color)
            ColorPickTarget.BG_GRADIENT_TOP -> stringResource(R.string.wallpaper_color_top)
            ColorPickTarget.BG_GRADIENT_BOTTOM -> stringResource(R.string.wallpaper_color_bottom)
            else -> stringResource(R.string.wallpaper_custom_color)
        },
        onDismissRequest = { colorTarget = null },
    ) {
        if (activeTarget != null) {
            val initialColor = when (activeTarget) {
                ColorPickTarget.BG_SOLID -> Color((background as? SceneBackground.SolidColor)?.colorArgb ?: 0xFF101624L)
                ColorPickTarget.BG_GRADIENT_TOP -> Color((background as? SceneBackground.Gradient)?.topColorArgb ?: 0xFF1A1C3EL)
                ColorPickTarget.BG_GRADIENT_BOTTOM -> Color((background as? SceneBackground.Gradient)?.bottomColorArgb ?: 0xFF0B1020L)
                ColorPickTarget.SUN_COLOR -> Color(lighting.sunColorArgb)
            }
            ColorPicker(
                color = initialColor,
                onColorChanged = { c ->
                    val argb = c.toArgb().toLong() and 0xFFFFFFFFL
                    when (activeTarget) {
                        ColorPickTarget.BG_SOLID -> session.updateBackground(SceneBackground.SolidColor(argb), false)
                        ColorPickTarget.BG_GRADIENT_TOP -> {
                            val cur = (background as? SceneBackground.Gradient) ?: SceneBackground.Gradient()
                            session.updateBackground(cur.copy(topColorArgb = argb), false)
                        }
                        ColorPickTarget.BG_GRADIENT_BOTTOM -> {
                            val cur = (background as? SceneBackground.Gradient) ?: SceneBackground.Gradient()
                            session.updateBackground(cur.copy(bottomColorArgb = argb), false)
                        }
                        ColorPickTarget.SUN_COLOR -> session.updateLighting(lighting.copy(sunColorArgb = argb), false)
                    }
                },
                showPreview = true,
            )
            Spacer(modifier = Modifier.height(12.dp))
            DawnDialogButton(
                text = stringResource(android.R.string.ok),
                onClick = {
                    val finished = activeTarget
                    colorTarget = null
                    if (finished == ColorPickTarget.SUN_COLOR) {
                        session.updateLighting(lighting, true)
                    } else {
                        session.updateBackground(background, true)
                    }
                },
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formatLive2DFileName(path: String): String {
    val name = path.substringAfterLast('/')
    val suffixes = listOf(".motion3.json", ".exp3.json", ".exp.json")
    for (suffix in suffixes) {
        if (name.endsWith(suffix, ignoreCase = true)) {
            return name.dropLast(suffix.length)
        }
    }
    return name.substringBeforeLast('.')
}
