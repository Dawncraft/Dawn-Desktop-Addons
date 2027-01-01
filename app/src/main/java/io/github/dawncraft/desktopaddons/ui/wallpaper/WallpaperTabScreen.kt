package io.github.dawncraft.desktopaddons.ui.wallpaper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.ui.component.DawnCard
import io.github.dawncraft.desktopaddons.ui.component.DawnDialog
import io.github.dawncraft.desktopaddons.ui.component.DawnDialogButton
import io.github.dawncraft.desktopaddons.ui.component.DawnFloatingActionButton
import io.github.dawncraft.desktopaddons.ui.component.DawnTextField
import io.github.dawncraft.desktopaddons.ui.component.DawnTopAppBar
import io.github.dawncraft.desktopaddons.ui.component.DawnTopBarIconButton
import io.github.dawncraft.desktopaddons.ui.component.ItemIcon
import io.github.dawncraft.desktopaddons.ui.theme.rememberScreenBackdrop
import io.github.dawncraft.desktopaddons.ui.theme.screenBackdrop
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneBackground
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperLibrary
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Rename
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import java.io.File

@Composable
fun WallpaperTabScreen(
    bottomPadding: Dp = 0.dp,
    onOpenEditor: (String) -> Unit,
    onOpenAssetLibrary: () -> Unit,
) {
    val context = LocalContext.current
    val requestWallpaperChange = rememberWallpaperChangeRequest()
    val defaultNewName = stringResource(R.string.wallpaper_new_scene)
    var menuScene by remember { mutableStateOf<WallpaperScene?>(null) }
    var showMenuDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WallpaperScene?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }

    WallpaperScreen(
        onSceneClick = onOpenEditor,
        bottomPadding = bottomPadding,
        onOpenAssetLibrary = onOpenAssetLibrary,
        onCreateScene = {
            val created = WallpaperLibrary.createBlankScene(defaultNewName)
            onOpenEditor(created.id)
        },
        onMoreClick = { scene ->
            menuScene = scene
            showMenuDialog = true
        },
    )

    val currentMenu = menuScene
    DawnDialog(
        show = showMenuDialog && currentMenu != null,
        title = currentMenu?.name,
        onDismissRequest = { showMenuDialog = false },
    ) {
        if (currentMenu != null) {
            DawnCard(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(R.string.wallpaper_apply),
                    startAction = { ItemIcon(EditorIcons.Wallpaper) },
                    onClick = {
                        showMenuDialog = false
                        requestWallpaperChange(currentMenu.id)
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.wallpaper_duplicate),
                    startAction = { ItemIcon(MiuixIcons.Symbol.Copy) },
                    onClick = {
                        showMenuDialog = false
                        WallpaperLibrary.duplicateScene(currentMenu.id, "${currentMenu.name} 副本")
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.wallpaper_rename),
                    startAction = { ItemIcon(MiuixIcons.Symbol.Rename) },
                    onClick = {
                        showMenuDialog = false
                        renameTarget = currentMenu
                        renameText = currentMenu.name
                        showRenameDialog = true
                    },
                )
                ArrowPreference(
                    title = stringResource(
                        if (currentMenu.isPreset) R.string.wallpaper_reset_preset else R.string.wallpaper_delete,
                    ),
                    startAction = {
                        ItemIcon(if (currentMenu.isPreset) MiuixIcons.Symbol.Reset else MiuixIcons.Symbol.Delete)
                    },
                    onClick = {
                        showMenuDialog = false
                        WallpaperLibrary.deleteScene(context, currentMenu.id)
                    },
                )
            }
        }
    }

    val currentRename = renameTarget
    DawnDialog(
        show = showRenameDialog && currentRename != null,
        title = stringResource(R.string.wallpaper_rename),
        onDismissRequest = { showRenameDialog = false },
    ) {
        if (currentRename != null) {
            DawnTextField(
                value = renameText,
                onValueChange = { renameText = it },
                label = stringResource(R.string.wallpaper_scene_name),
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
                            WallpaperLibrary.renameScene(currentRename.id, trimmed)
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

@Composable
fun WallpaperScreen(
    onSceneClick: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    bottomPadding: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    onOpenAssetLibrary: (() -> Unit)? = null,
    onCreateScene: (() -> Unit)? = null,
    onMoreClick: ((WallpaperScene) -> Unit)? = null,
) {
    val scenes by WallpaperLibrary.scenesFlow.collectAsState(initial = WallpaperLibrary.getAllScenes())
    val activeSceneId by AppStorage.activeSceneIdFlow.collectAsState()
    val gridState = rememberLazyGridState()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberScreenBackdrop()
    var showSettingsSheet by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            DawnTopAppBar(
                title = stringResource(R.string.activity_wallpaper),
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = gridState.canScrollBackward,
                onBack = onBack,
                actions = {
                    if (onOpenAssetLibrary != null) {
                        DawnTopBarIconButton(
                            symbol = MiuixIcons.Symbol.Folder,
                            onClick = onOpenAssetLibrary,
                            contentDescription = stringResource(R.string.wallpaper_asset_library),
                        )
                        if (backdrop != null) Spacer(Modifier.width(8.dp))
                    }
                    DawnTopBarIconButton(
                        symbol = MiuixIcons.Symbol.Settings,
                        onClick = { showSettingsSheet = true },
                        contentDescription = stringResource(R.string.wallpaper_settings_title),
                        plainModifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
        floatingActionButton = {
            if (onCreateScene != null) {
                DawnFloatingActionButton(
                    onClick = onCreateScene,
                    backdrop = backdrop,
                    modifier = Modifier.padding(bottom = (bottomPadding - 4.dp).coerceAtLeast(12.dp), end = 4.dp),
                ) { tint ->
                    Symbol(
                        symbol = MiuixIcons.Symbol.Add,
                        contentDescription = stringResource(R.string.wallpaper_new_scene),
                        tint = tint,
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = wallpaperGridCells(),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .screenBackdrop(backdrop)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = bottomPadding + if (onCreateScene != null) 80.dp else 12.dp,
                start = 12.dp,
                end = 12.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(scenes, key = { it.id }) { scene ->
                SceneGridCard(
                    scene = scene,
                    isActive = scene.id == activeSceneId,
                    onClick = { onSceneClick(scene.id) },
                    onMoreClick = onMoreClick?.let { action -> { action(scene) } },
                )
            }
        }

        WallpaperSettingsSheet(
            show = showSettingsSheet,
            onDismissRequest = { showSettingsSheet = false },
        )
    }
}

@Composable
internal fun wallpaperGridCells(): GridCells =
    if (LocalConfiguration.current.screenWidthDp >= 600) GridCells.Adaptive(200.dp) else GridCells.Fixed(2)

@Composable
private fun SceneGridCard(
    scene: WallpaperScene,
    isActive: Boolean,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)?,
) {
    val context = LocalContext.current
    val gradientColors = when (val bg = scene.background) {
        is SceneBackground.SolidColor -> listOf(Color(bg.colorArgb), Color(bg.colorArgb))
        is SceneBackground.Gradient -> listOf(Color(bg.topColorArgb), Color(bg.bottomColorArgb))
        else -> listOf(Color(0xFF1F2B47), Color(0xFF0E1628))
    }
    val thumbFile = scene.thumbnailPath?.let(::File)?.takeIf { it.isFile }

    DawnCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(10.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
        onLongPress = onMoreClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.78f)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(gradientColors)),
        ) {
            if (thumbFile != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbFile)
                        .memoryCacheKey("${thumbFile.absolutePath}_${scene.updatedAt}")
                        .build(),
                    contentDescription = scene.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Image,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = stringResource(R.string.wallpaper_no_preview),
                        style = MiuixTheme.textStyles.footnote1,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                }
            }

            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Ok,
                        contentDescription = stringResource(R.string.wallpaper_in_use),
                        tint = MiuixTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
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
                text = scene.name,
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
