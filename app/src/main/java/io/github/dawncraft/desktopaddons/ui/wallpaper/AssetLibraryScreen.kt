package io.github.dawncraft.desktopaddons.ui.wallpaper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.ui.component.DawnCard
import io.github.dawncraft.desktopaddons.ui.component.DawnDialog
import io.github.dawncraft.desktopaddons.ui.component.DawnDialogButton
import io.github.dawncraft.desktopaddons.ui.component.DawnSegmentedTabRow
import io.github.dawncraft.desktopaddons.ui.component.DawnTextField
import io.github.dawncraft.desktopaddons.ui.component.DawnTopAppBar
import io.github.dawncraft.desktopaddons.ui.component.DawnTopBarIconButton
import io.github.dawncraft.desktopaddons.ui.component.ItemIcon
import io.github.dawncraft.desktopaddons.ui.component.adaptiveHorizontalPadding
import io.github.dawncraft.desktopaddons.ui.theme.rememberScreenBackdrop
import io.github.dawncraft.desktopaddons.ui.theme.screenBackdrop
import io.github.dawncraft.desktopaddons.wallpaper.data.AssetKind
import io.github.dawncraft.desktopaddons.wallpaper.data.ImportedAsset
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperAssetImporter
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperPresets
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Rename
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

@Composable
fun AssetLibraryScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val importedAssets by AppStorage.importedAssetsFlow.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showImportDialog by remember { mutableStateOf(false) }
    var menuAsset by remember { mutableStateOf<ImportedAsset?>(null) }
    var showMenuDialog by remember { mutableStateOf(false) }
    var renameAsset by remember { mutableStateOf<ImportedAsset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }

    val assetPickers = rememberAssetImportLaunchers()

    val tabs = listOf(
        stringResource(R.string.wallpaper_assets_local),
        stringResource(R.string.wallpaper_assets_online),
    )

    val localLive2d = importedAssets.filter { it.kind == AssetKind.LIVE2D }
    val localModels = importedAssets.filter { it.kind == AssetKind.MODEL_3D }
    val localImages = importedAssets.filter { it.kind == AssetKind.IMAGE_2D }
    val localVideos = importedAssets.filter { it.kind == AssetKind.VIDEO }
    val gridState = rememberLazyGridState()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberScreenBackdrop()

    Scaffold(
        topBar = {
            val scrolled = selectedTab == 0 && gridState.canScrollBackward
            DawnTopAppBar(
                title = stringResource(R.string.wallpaper_asset_library),
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = scrolled,
                onBack = onBack,
                actions = {
                    DawnTopBarIconButton(
                        symbol = MiuixIcons.Symbol.Import,
                        onClick = { showImportDialog = true },
                        contentDescription = stringResource(R.string.wallpaper_import),
                        plainModifier = Modifier.padding(end = 12.dp),
                    )
                },
                bottomContent = {
                    DawnSegmentedTabRow(
                        tabs = tabs,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        backdrop = backdrop,
                        isContentScrolled = scrolled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = adaptiveHorizontalPadding(420.dp), vertical = 8.dp),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .screenBackdrop(backdrop)
                .navigationBarsPadding(),
        ) {
            if (selectedTab == 0) {
                LazyVerticalGrid(
                    columns = wallpaperGridCells(),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + 6.dp,
                        bottom = 6.dp,
                        start = 12.dp,
                        end = 12.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SmallTitle(
                            text = stringResource(R.string.wallpaper_type_live2d),
                            insideMargin = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    if (localLive2d.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyAssetCard()
                        }
                    }
                    items(localLive2d, key = { it.id }) { asset ->
                        AssetLibraryCard(
                            name = asset.name,
                            previewPath = asset.previewPath,
                            placeholderTag = "L2D",
                            isBuiltin = false,
                            onMoreClick = {
                                menuAsset = asset
                                showMenuDialog = true
                            },
                        )
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SmallTitle(
                            text = stringResource(R.string.wallpaper_assets_3d_models),
                            insideMargin = PaddingValues(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                        )
                    }
                    items(WallpaperPresets.models, key = { "b_3d_${it.id}" }) { tpl ->
                        AssetLibraryCard(
                            name = tpl.name,
                            previewPath = null,
                            placeholderTag = "3D",
                            isBuiltin = true,
                            onMoreClick = null,
                        )
                    }
                    items(localModels, key = { it.id }) { asset ->
                        AssetLibraryCard(
                            name = asset.name,
                            previewPath = asset.previewPath,
                            placeholderTag = "3D",
                            isBuiltin = false,
                            onMoreClick = {
                                menuAsset = asset
                                showMenuDialog = true
                            },
                        )
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SmallTitle(
                            text = stringResource(R.string.wallpaper_assets_images),
                            insideMargin = PaddingValues(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                        )
                    }
                    if (localImages.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyAssetCard()
                        }
                    } else {
                        items(localImages, key = { it.id }) { asset ->
                            AssetLibraryCard(
                                name = asset.name,
                                previewPath = asset.previewPath,
                                placeholderTag = "2D",
                                isBuiltin = false,
                                onMoreClick = {
                                    menuAsset = asset
                                    showMenuDialog = true
                                },
                            )
                        }
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SmallTitle(
                            text = stringResource(R.string.wallpaper_assets_videos),
                            insideMargin = PaddingValues(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                        )
                    }
                    if (localVideos.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyAssetCard()
                        }
                    } else {
                        items(localVideos, key = { it.id }) { asset ->
                            AssetLibraryCard(
                                name = asset.name,
                                previewPath = asset.previewPath,
                                placeholderTag = "MP4",
                                isBuiltin = false,
                                onMoreClick = {
                                    menuAsset = asset
                                    showMenuDialog = true
                                },
                            )
                        }
                    }
                }
            } else {
                // TODO: Fetch downloadable Live2D & 3D asset catalog from Dawncraft server
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .padding(horizontal = 12.dp, vertical = 16.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    DawnCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(vertical = 36.dp, horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Symbol(
                                symbol = MiuixIcons.Symbol.CloudFill,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = stringResource(R.string.wallpaper_assets_online_todo),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }

        DawnDialog(
            show = showImportDialog,
            title = stringResource(R.string.wallpaper_import),
            onDismissRequest = { showImportDialog = false },
        ) {
            DawnCard(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(R.string.wallpaper_import_live2d),
                    onClick = {
                        showImportDialog = false
                        assetPickers.pickLive2D()
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.wallpaper_import_3d),
                    onClick = {
                        showImportDialog = false
                        assetPickers.pickModel3D()
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.wallpaper_import_image),
                    onClick = {
                        showImportDialog = false
                        assetPickers.pickImage()
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.wallpaper_import_video),
                    onClick = {
                        showImportDialog = false
                        assetPickers.pickVideo()
                    },
                )
            }
        }

        val curAsset = menuAsset
        DawnDialog(
            show = showMenuDialog && curAsset != null,
            title = curAsset?.name,
            onDismissRequest = { showMenuDialog = false },
        ) {
            if (curAsset != null) {
                DawnCard(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.wallpaper_rename),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Rename) },
                        onClick = {
                            showMenuDialog = false
                            renameAsset = curAsset
                            renameText = curAsset.name
                            showRenameDialog = true
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.wallpaper_delete),
                        startAction = { ItemIcon(MiuixIcons.Symbol.Delete) },
                        onClick = {
                            showMenuDialog = false
                            WallpaperAssetImporter.deleteAsset(context, curAsset.id)
                        },
                    )
                }
            }
        }

        val curRename = renameAsset
        DawnDialog(
            show = showRenameDialog && curRename != null,
            title = stringResource(R.string.wallpaper_rename),
            onDismissRequest = { showRenameDialog = false },
        ) {
            if (curRename != null) {
                DawnTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    DawnDialogButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = { showRenameDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    DawnDialogButton(
                        text = stringResource(android.R.string.ok),
                        onClick = {
                            val trimmed = renameText.trim()
                            if (trimmed.isNotEmpty()) {
                                WallpaperAssetImporter.renameAsset(curRename.id, trimmed)
                            }
                            showRenameDialog = false
                        },
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAssetCard() {
    DawnCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 20.dp, horizontal = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.wallpaper_assets_empty),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun AssetLibraryCard(
    name: String,
    previewPath: String?,
    placeholderTag: String,
    isBuiltin: Boolean,
    onMoreClick: (() -> Unit)?,
) {
    val file = previewPath?.let(::File)?.takeIf { it.isFile }
    DawnCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MiuixTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (file != null) {
                AsyncImage(
                    model = file,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = placeholderTag,
                    style = MiuixTheme.textStyles.title3,
                    color = MiuixTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                )
            }
            if (isBuiltin) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.85f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.wallpaper_assets_builtin),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = MiuixTheme.textStyles.title4,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(28.dp),
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.More,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
