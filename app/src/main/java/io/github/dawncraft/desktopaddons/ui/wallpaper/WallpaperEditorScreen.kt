package io.github.dawncraft.desktopaddons.ui.wallpaper

import android.app.Activity
import android.content.res.Configuration
import android.graphics.RectF
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.util.toast
import io.github.dawncraft.desktopaddons.wallpaper.DawnLiveWallpaper
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperAssetImporter
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperLibrary
import io.github.dawncraft.desktopaddons.wallpaper.editor.EditorStageController
import io.github.dawncraft.desktopaddons.wallpaper.editor.GizmoMode
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.RotateLeft
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.icon.symbol.Wallpaper
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.window.WindowDialog
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun WallpaperEditorScreen(
    sceneId: String,
    onBack: () -> Unit,
    onOpenAssetLibrary: () -> Unit = {},
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val rootView = LocalView.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val importedAssets by AppStorage.importedAssetsFlow.collectAsState()
    val wallpaperSettings by AppStorage.wallpaperSettings.collectAsState()
    val isDeviceLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val displayMetrics = context.resources.displayMetrics
    val devicePortraitAspect = remember(displayMetrics.widthPixels, displayMetrics.heightPixels) {
        val shortSide = minOf(displayMetrics.widthPixels, displayMetrics.heightPixels).coerceAtLeast(1)
        val longSide = maxOf(displayMetrics.widthPixels, displayMetrics.heightPixels).coerceAtLeast(1)
        (shortSide.toFloat() / longSide.toFloat()).coerceIn(0.4f, 0.85f)
    }

    val session = remember(sceneId) {
        EditorSession(WallpaperLibrary.findById(sceneId), initialLandscape = isDeviceLandscape)
    }
    LaunchedEffect(isDeviceLandscape) {
        session.previewLandscape = isDeviceLandscape
    }

    val stageController = remember(sceneId) {
        EditorStageController(context, session.scene, wallpaperSettings)
    }
    DisposableEffect(stageController) {
        onDispose { stageController.destroy() }
    }

    val selectedScreenRect by stageController.selectedScreenRect.collectAsState()
    val scriptStatus by stageController.scriptStatus.collectAsState()

    var stageSurfaceView by remember { mutableStateOf<SurfaceView?>(null) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }

    val assetPickers = rememberAssetImportLaunchers { asset ->
        session.addImportedAsset(asset)
    }

    LaunchedEffect(
        session.scene,
        wallpaperSettings,
        session.selectedItemId,
        session.gizmoMode,
        session.cleanPreview,
    ) {
        stageController.sync(
            scene = session.scene,
            settings = wallpaperSettings,
            selectedItemId = session.selectedItemId,
            gizmoMode = session.gizmoMode,
            cleanPreview = session.cleanPreview,
        )
    }

    DisposableEffect(lifecycleOwner, stageController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (stageSurfaceView?.holder?.surface?.isValid == true) {
                        stageController.wallpaperEngine.start()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> stageController.wallpaperEngine.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = session.cleanPreview || session.isDirty) {
        when {
            session.cleanPreview -> session.cleanPreview = false
            session.isDirty -> showDiscardDialog = true
        }
    }

    DisposableEffect(rootView, isDeviceLandscape) {
        val window = (rootView.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, rootView) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars ?: true
        val prevLightNav = controller?.isAppearanceLightNavigationBars ?: true
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = prevLightStatus
            controller?.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    fun saveSceneNow(showToast: Boolean = true, afterSave: (() -> Unit)? = null) {
        if (isSaving) return
        scope.launch {
            isSaving = true
            try {
                val thumbPath = stageSurfaceView?.let { sv ->
                    stageController.captureThumbnail(sv, session.scene.id)
                }
                val toSave = session.scene.copy(thumbnailPath = thumbPath ?: session.scene.thumbnailPath)
                WallpaperLibrary.saveScene(toSave)
                session.markSaved(toSave)
                if (showToast) context.toast(R.string.wallpaper_saved)
                afterSave?.invoke()
            } finally {
                isSaving = false
            }
        }
    }

    val targetAspect = if (session.previewLandscape) 1f / devicePortraitAspect else devicePortraitAspect
    val horizontalSafeInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    val latestCleanPreview by rememberUpdatedState(session.cleanPreview)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
            .then(if (session.cleanPreview) Modifier else Modifier.windowInsetsPadding(horizontalSafeInsets)),
    ) {
        AnimatedVisibility(
            visible = !session.cleanPreview,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(if (isDeviceLandscape) 46.dp else 52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopStudioIconButton(
                    symbol = MiuixIcons.Symbol.Back,
                    onClick = { if (session.isDirty) showDiscardDialog = true else onBack() },
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = session.scene.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = StudioTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            renameText = session.scene.name
                            showRenameDialog = true
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                TopStudioIconButton(
                    symbol = MiuixIcons.Symbol.Undo,
                    enabled = session.canUndo,
                    onClick = session::undo,
                )
                TopStudioIconButton(
                    symbol = MiuixIcons.Symbol.Redo,
                    enabled = session.canRedo,
                    onClick = session::redo,
                )
                TopStudioIconButton(
                    symbol = MiuixIcons.Symbol.Save,
                    enabled = session.isDirty,
                    onClick = { saveSceneNow() },
                )
                Spacer(modifier = Modifier.width(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(StudioAccent)
                        .clickable {
                            saveSceneNow(showToast = false) {
                                DawnLiveWallpaper.setWallpaper(context, session.scene.id)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Wallpaper,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.wallpaper_apply),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }

        AdaptiveEditorSplitLayout(
            isLandscape = isDeviceLandscape,
            cleanPreview = session.cleanPreview,
            deckCollapsed = session.dockMode == null,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            stage = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (session.cleanPreview) StudioBg else Color(0xFF07080B)),
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                horizontal = if (session.cleanPreview) 0.dp else 12.dp,
                                vertical = if (session.cleanPreview) 0.dp else 8.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        val containerAspect = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
                        val viewfinderModifier = if (session.cleanPreview) {
                            Modifier.fillMaxSize()
                        } else {
                            val fitted = if (containerAspect > targetAspect) {
                                Modifier.fillMaxHeight().aspectRatio(targetAspect)
                            } else {
                                Modifier.fillMaxWidth().aspectRatio(targetAspect)
                            }
                            fitted
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                        }

                        Box(
                            modifier = viewfinderModifier.onSizeChanged { stageSize = it },
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    SurfaceView(ctx).apply {
                                        stageSurfaceView = this
                                        setOnTouchListener { _, event ->
                                            if (latestCleanPreview) {
                                                stageController.dispatchPreviewTouch(event)
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        holder.addCallback(
                                            object : SurfaceHolder.Callback {
                                                override fun surfaceCreated(holder: SurfaceHolder) {
                                                    stageController.wallpaperEngine.attachSurface(holder.surface)
                                                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                                        stageController.wallpaperEngine.start()
                                                    }
                                                }

                                                override fun surfaceChanged(
                                                    holder: SurfaceHolder,
                                                    format: Int,
                                                    width: Int,
                                                    height: Int,
                                                ) {
                                                    stageController.wallpaperEngine.resize(width, height)
                                                }

                                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                                    stageController.wallpaperEngine.stop()
                                                    stageController.wallpaperEngine.detachSurface()
                                                }
                                            },
                                        )
                                    }
                                },
                                onRelease = {
                                    stageSurfaceView = null
                                },
                            )

                            if (!session.cleanPreview) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(stageController, session) {
                                            val hitThresholdPx = with(density) { 28.dp.toPx() }
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val startPos = down.position
                                                var dragged = false
                                                val initialSelectedId = session.selectedItemId
                                                val pickedHandle = if (initialSelectedId != null) {
                                                    stageController.pickGizmoHandle(startPos.x, startPos.y, hitThresholdPx)
                                                } else {
                                                    null
                                                }
                                                if (initialSelectedId != null) {
                                                    stageController.setDragging(initialSelectedId, pickedHandle?.axis)
                                                }
                                                try {
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val pressed = event.changes.filter { it.pressed }
                                                        if (pressed.isEmpty()) break

                                                        val pan = event.calculatePan()
                                                        val zoom = event.calculateZoom()
                                                        val rotZ = event.calculateRotation()
                                                        val moved = abs(pan.x) + abs(pan.y) > 1.5f ||
                                                            abs(zoom - 1f) > 0.004f ||
                                                            abs(rotZ) > 0.3f

                                                        if (moved) {
                                                            dragged = true
                                                            val target = session.selectedItem
                                                            if (target != null) {
                                                                val nextT = stageController.computeDragTransform(
                                                                    target = target,
                                                                    mode = session.gizmoMode,
                                                                    picked = pickedHandle,
                                                                    panX = pan.x,
                                                                    panY = pan.y,
                                                                    zoom = zoom,
                                                                    rotZ = rotZ,
                                                                    multiTouch = pressed.size >= 2,
                                                                    viewHeight = size.height,
                                                                )
                                                                session.updateItemTransform(target.id, nextT, commit = false)
                                                            } else {
                                                                stageController.dragCamera(
                                                                    dx = pan.x,
                                                                    dy = pan.y,
                                                                    panGesture = pressed.size >= 2,
                                                                    zoomFactor = zoom,
                                                                )
                                                            }
                                                            event.changes.forEach { it.consume() }
                                                        }
                                                    }
                                                    if (!dragged) {
                                                        session.selectedItemId = stageController.pickItemAt(startPos.x, startPos.y)
                                                    } else if (session.selectedItemId != null) {
                                                        session.commitCurrent()
                                                    }
                                                } finally {
                                                    stageController.setDragging(null, null)
                                                }
                                            }
                                        },
                                )
                            }

                            val rect = selectedScreenRect
                            if (!session.cleanPreview && rect != null && stageSize.width > 0 && stageSize.height > 0) {
                                SelectionFrameCanvas(
                                    rect = rect,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                val barWidthPx = with(density) { 126.dp.toPx() }
                                val barHeightPx = with(density) { 38.dp.toPx() }
                                val marginPx = with(density) { 8.dp.toPx() }
                                val barX = (rect.centerX() - barWidthPx * 0.5f)
                                    .coerceIn(marginPx, (stageSize.width - barWidthPx - marginPx).coerceAtLeast(marginPx))
                                val aboveY = rect.top - barHeightPx - marginPx
                                val belowY = rect.bottom + marginPx
                                val maxY = (stageSize.height - barHeightPx - marginPx).coerceAtLeast(marginPx)
                                val barY = when {
                                    aboveY >= marginPx -> aboveY
                                    belowY <= maxY -> belowY
                                    else -> marginPx
                                }
                                FloatingTransformIconBar(
                                    mode = session.gizmoMode,
                                    onModeChange = { session.gizmoMode = it },
                                    modifier = Modifier.offset { IntOffset(barX.roundToInt(), barY.roundToInt()) },
                                )
                            }
                        }
                    }

                    if (!session.cleanPreview) {
                        FloatingToolbar(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                            color = Color(0xB8000000),
                            cornerRadius = 18.dp,
                            outSidePadding = PaddingValues(0.dp),
                            showDivider = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                StageIconAction(
                                    icon = EditorIcons.ResetView,
                                    contentDescription = stringResource(R.string.wallpaper_reset_camera),
                                    onClick = stageController::resetCamera,
                                )
                                StageIconAction(
                                    icon = EditorIcons.FullscreenEnter,
                                    contentDescription = stringResource(R.string.wallpaper_preview),
                                    onClick = { session.cleanPreview = true },
                                )
                            }
                        }
                    } else {
                        FloatingToolbar(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .displayCutoutPadding()
                                .padding(16.dp),
                            color = Color(0xB8000000),
                            cornerRadius = 20.dp,
                            outSidePadding = PaddingValues(0.dp),
                            showDivider = false,
                        ) {
                            Box(modifier = Modifier.padding(4.dp)) {
                                StageIconAction(
                                    icon = EditorIcons.FullscreenExit,
                                    contentDescription = stringResource(R.string.wallpaper_exit_preview),
                                    onClick = { session.cleanPreview = false },
                                )
                            }
                        }
                    }
                }
            },
            deck = {
                StudioBottomDeck(
                    session = session,
                    importedAssets = importedAssets,
                    scriptStatus = scriptStatus,
                    assetPickers = assetPickers,
                    onDeleteImportedAsset = { WallpaperAssetImporter.deleteAsset(context, it.id) },
                    onOpenAssetLibrary = onOpenAssetLibrary,
                    isSidePanel = isDeviceLandscape,
                )
            },
        )
    }

    WindowDialog(
        show = showRenameDialog,
        title = stringResource(R.string.wallpaper_rename),
        onDismissRequest = { showRenameDialog = false },
    ) {
        TextField(
            value = renameText,
            onValueChange = { renameText = it },
            label = stringResource(R.string.wallpaper_scene_name),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                text = stringResource(android.R.string.cancel),
                onClick = { showRenameDialog = false },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = {
                    session.rename(renameText)
                    showRenameDialog = false
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f),
            )
        }
    }

    WindowDialog(
        show = showDiscardDialog,
        title = stringResource(R.string.wallpaper_unsaved_title),
        summary = stringResource(R.string.wallpaper_unsaved_msg),
        onDismissRequest = { showDiscardDialog = false },
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                text = stringResource(R.string.wallpaper_discard),
                onClick = {
                    showDiscardDialog = false
                    onBack()
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            TextButton(
                text = stringResource(R.string.wallpaper_save),
                onClick = {
                    showDiscardDialog = false
                    saveSceneNow(afterSave = onBack)
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SelectionFrameCanvas(
    rect: RectF,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val pad = 4.dp.toPx()
        val left = rect.left - pad
        val top = rect.top - pad
        val right = rect.right + pad
        val bottom = rect.bottom + pad
        val w = (right - left).coerceAtLeast(1f)
        val h = (bottom - top).coerceAtLeast(1f)

        drawRect(
            color = StudioAccent,
            topLeft = Offset(left, top),
            size = Size(w, h),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        val handleRadius = 4.dp.toPx()
        val corners = listOf(
            Offset(left, top),
            Offset(right, top),
            Offset(left, bottom),
            Offset(right, bottom),
        )
        corners.forEach { c ->
            drawCircle(color = Color.White, radius = handleRadius, center = c)
            drawCircle(
                color = StudioAccent,
                radius = handleRadius,
                center = c,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun FloatingTransformIconBar(
    mode: GizmoMode,
    onModeChange: (GizmoMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    FloatingToolbar(
        modifier = modifier,
        color = Color(0xDC14161D),
        cornerRadius = 19.dp,
        outSidePadding = PaddingValues(0.dp),
        showDivider = false,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransformIconButton(
                selected = mode == GizmoMode.MOVE,
                onClick = { onModeChange(GizmoMode.MOVE) },
            ) { tint ->
                Icon(imageVector = EditorIcons.Move, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            TransformIconButton(
                selected = mode == GizmoMode.ROTATE,
                onClick = { onModeChange(GizmoMode.ROTATE) },
            ) { tint ->
                Symbol(symbol = MiuixIcons.Symbol.RotateLeft, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            TransformIconButton(
                selected = mode == GizmoMode.SCALE,
                onClick = { onModeChange(GizmoMode.SCALE) },
            ) { tint ->
                Icon(imageVector = EditorIcons.Scale, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TransformIconButton(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    IconButton(
        onClick = onClick,
        backgroundColor = if (selected) StudioAccent else Color.Transparent,
        cornerRadius = 17.dp,
        minWidth = 34.dp,
        minHeight = 34.dp,
    ) {
        icon(if (selected) Color.White else StudioTextPrimary.copy(alpha = 0.88f))
    }
}

@Composable
private fun TopStudioIconButton(
    symbol: VariableSymbol,
    enabled: Boolean = true,
    tint: Color = StudioTextPrimary,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        minWidth = 38.dp,
        minHeight = 38.dp,
    ) {
        Symbol(
            symbol = symbol,
            contentDescription = null,
            tint = if (enabled) tint else StudioTextMuted.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun AdaptiveEditorSplitLayout(
    isLandscape: Boolean,
    cleanPreview: Boolean,
    deckCollapsed: Boolean,
    modifier: Modifier = Modifier,
    stage: @Composable () -> Unit,
    deck: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            Box(modifier = Modifier.layoutId("stage")) { stage() }
            if (!cleanPreview) {
                Box(modifier = Modifier.layoutId("deck")) { deck() }
            }
        },
    ) { measurables, constraints ->
        val stageMeasurable = measurables.first { it.layoutId == "stage" }
        val deckMeasurable = measurables.firstOrNull { it.layoutId == "deck" }

        if (deckMeasurable == null) {
            val stagePlaceable = stageMeasurable.measure(
                Constraints.fixed(constraints.maxWidth, constraints.maxHeight),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                stagePlaceable.placeRelative(0, 0)
            }
        } else if (isLandscape) {
            val deckWidth = if (deckCollapsed) {
                64.dp.roundToPx()
            } else {
                minOf(316.dp.roundToPx(), (constraints.maxWidth * 0.45f).roundToInt())
            }
            val stageWidth = (constraints.maxWidth - deckWidth).coerceAtLeast(1)
            val deckPlaceable = deckMeasurable.measure(
                Constraints.fixed(deckWidth, constraints.maxHeight),
            )
            val stagePlaceable = stageMeasurable.measure(
                Constraints.fixed(stageWidth, constraints.maxHeight),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                stagePlaceable.placeRelative(0, 0)
                deckPlaceable.placeRelative(stageWidth, 0)
            }
        } else {
            val deckPlaceable = deckMeasurable.measure(
                constraints.copy(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth, minHeight = 0),
            )
            val stageHeight = (constraints.maxHeight - deckPlaceable.height).coerceAtLeast(1)
            val stagePlaceable = stageMeasurable.measure(
                Constraints.fixed(constraints.maxWidth, stageHeight),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                stagePlaceable.placeRelative(0, 0)
                deckPlaceable.placeRelative(0, stageHeight)
            }
        }
    }
}

@Composable
private fun StageIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        minWidth = 32.dp,
        minHeight = 32.dp,
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(17.dp))
    }
}
