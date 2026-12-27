package io.github.dawncraft.desktopaddons.wallpaper.editor

import android.content.Context
import android.graphics.RectF
import android.view.MotionEvent
import android.view.SurfaceView
import dev.romainguy.kotlin.math.Float2
import dev.romainguy.kotlin.math.Float3
import io.github.dawncraft.desktopaddons.wallpaper.WallpaperEngine
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Transform3D
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import io.github.dawncraft.desktopaddons.wallpaper.scene.EditorOrbitCamera
import io.github.dawncraft.desktopaddons.wallpaper.scene.ParallaxCamera
import io.github.dawncraft.desktopaddons.wallpaper.scene.SceneElement
import io.github.dawncraft.desktopaddons.wallpaper.script.WallpaperScriptStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

class EditorStageController(
    context: Context,
    initialScene: WallpaperScene,
    initialSettings: WallpaperSettings,
) {
    private val orbitCamera = EditorOrbitCamera(initialScene.camera)
    private val parallaxCamera = ParallaxCamera(context)
    val wallpaperEngine = WallpaperEngine(context, initialStrategy = orbitCamera)
    private val gizmoNode = TransformGizmoNode(wallpaperEngine.engine, wallpaperEngine.materialLoader)

    private val _selectedScreenRect = MutableStateFlow<RectF?>(null)
    val selectedScreenRect: StateFlow<RectF?> = _selectedScreenRect.asStateFlow()

    val scriptStatus: StateFlow<WallpaperScriptStatus>
        get() = wallpaperEngine.scriptStatus

    private var selectedItemId: String? = null
    private var gizmoMode: GizmoMode = GizmoMode.MOVE
    private var highlightedAxis: GizmoAxis? = null
    private var cleanPreview: Boolean = false
    private var capturingThumbnail: Boolean = false

    init {
        wallpaperEngine.nodeManager.addNode(gizmoNode)
        wallpaperEngine.setSettings(initialSettings)
        wallpaperEngine.setScene(initialScene)
        wallpaperEngine.onFrameRendered = { _, _, _ -> updateSelectionRect() }
    }

    fun sync(
        scene: WallpaperScene,
        settings: WallpaperSettings,
        selectedItemId: String?,
        gizmoMode: GizmoMode,
        cleanPreview: Boolean,
    ) {
        this.selectedItemId = selectedItemId
        this.gizmoMode = gizmoMode
        this.cleanPreview = cleanPreview

        wallpaperEngine.setSettings(settings)
        wallpaperEngine.setScene(scene)
        wallpaperEngine.setCameraStrategy(if (cleanPreview) parallaxCamera else orbitCamera)
        updateGizmoVisual(scene)
    }

    fun resetCamera() {
        val cam = wallpaperEngine.activeScene?.camera ?: return
        orbitCamera.reset(cam)
    }

    fun pickItemAt(x: Float, y: Float): String? = wallpaperEngine.hitTestItem(x, y)

    fun pickGizmoHandle(x: Float, y: Float, hitThresholdPx: Float): GizmoPickResult? {
        val id = selectedItemId ?: return null
        val target = wallpaperEngine.activeScene?.items?.firstOrNull { it.id == id } ?: return null
        if (!target.visible) return null
        return TransformGizmoNode.pickHandle(
            camera = wallpaperEngine.camera,
            gizmoPos = Float3(target.transform.x, target.transform.y, target.transform.z + 0.08f),
            mode = gizmoMode,
            touch = Float2(x, y),
            viewWidth = wallpaperEngine.viewportWidth.toFloat(),
            viewHeight = wallpaperEngine.viewportHeight.toFloat(),
            hitThresholdPx = hitThresholdPx,
        )
    }

    fun setDragging(itemId: String?, axis: GizmoAxis?) {
        wallpaperEngine.draggingItemId = itemId
        highlightedAxis = axis
        wallpaperEngine.activeScene?.let(::updateGizmoVisual)
    }

    fun dragCamera(dx: Float, dy: Float, panGesture: Boolean, zoomFactor: Float) {
        val mode = wallpaperEngine.activeScene?.camera?.mode ?: return
        if (abs(dx) > 0.01f || abs(dy) > 0.01f) {
            orbitCamera.drag(dx, dy, panGesture, mode)
        }
        if (abs(zoomFactor - 1f) > 0.002f) {
            orbitCamera.zoom(zoomFactor, mode)
        }
    }

    fun dispatchPreviewTouch(event: MotionEvent) {
        wallpaperEngine.onTouchEvent(event, enforceInteractiveSetting = false)
    }

    suspend fun captureThumbnail(surfaceView: SurfaceView, sceneId: String): String? {
        return wallpaperEngine.captureThumbnail(
            surfaceView = surfaceView,
            sceneId = sceneId,
            onBeforeCapture = {
                capturingThumbnail = true
                wallpaperEngine.activeScene?.let(::updateGizmoVisual)
            },
            onAfterCapture = {
                capturingThumbnail = false
                wallpaperEngine.activeScene?.let(::updateGizmoVisual)
            },
        )
    }

    fun computeDragTransform(
        target: SceneItem,
        mode: GizmoMode,
        picked: GizmoPickResult?,
        panX: Float,
        panY: Float,
        zoom: Float,
        rotZ: Float,
        multiTouch: Boolean,
        viewHeight: Int,
    ): Transform3D {
        val t = target.transform
        if (multiTouch) {
            return t.copy(
                scale = (t.scale * zoom).coerceIn(0.1f, 4f),
                rotZ = SceneElement.normalizeAngle(t.rotZ - rotZ),
            )
        }
        val h = viewHeight.coerceAtLeast(1)
        return when (mode) {
            GizmoMode.MOVE -> when (picked?.axis) {
                GizmoAxis.X -> {
                    val proj = panX * picked.screenAxisDir.x + panY * picked.screenAxisDir.y
                    val delta = if (picked.pixelsPerUnit > 20f) proj / picked.pixelsPerUnit else proj * (3.2f / h)
                    t.copy(x = (t.x + delta).coerceIn(-3f, 3f))
                }
                GizmoAxis.Y -> {
                    val proj = panX * picked.screenAxisDir.x + panY * picked.screenAxisDir.y
                    val delta = if (picked.pixelsPerUnit > 20f) proj / picked.pixelsPerUnit else proj * (3.2f / h)
                    t.copy(y = (t.y + delta).coerceIn(-3f, 3f))
                }
                GizmoAxis.Z -> {
                    val delta = if (picked.pixelsPerUnit > 25f) {
                        (panX * picked.screenAxisDir.x + panY * picked.screenAxisDir.y) / picked.pixelsPerUnit
                    } else {
                        panY * 0.006f
                    }
                    t.copy(z = (t.z + delta).coerceIn(-3.5f, 2f))
                }
                else -> {
                    val factor = 3.2f / h
                    t.copy(
                        x = (t.x + panX * factor).coerceIn(-3f, 3f),
                        y = (t.y - panY * factor).coerceIn(-3f, 3f),
                    )
                }
            }
            GizmoMode.ROTATE -> when (picked?.axis) {
                GizmoAxis.X -> {
                    val proj = panX * picked.screenAxisDir.x + panY * picked.screenAxisDir.y
                    t.copy(rotX = SceneElement.normalizeAngle(t.rotX + proj * 0.55f))
                }
                GizmoAxis.Y -> {
                    val proj = panX * picked.screenAxisDir.x + panY * picked.screenAxisDir.y
                    t.copy(rotY = SceneElement.normalizeAngle(t.rotY + proj * 0.55f))
                }
                GizmoAxis.Z -> {
                    val proj = panX * picked.screenAxisDir.x + panY * picked.screenAxisDir.y
                    t.copy(rotZ = SceneElement.normalizeAngle(t.rotZ + proj * 0.55f))
                }
                else -> t.copy(
                    rotY = SceneElement.normalizeAngle(t.rotY + panX * 0.45f),
                    rotX = (t.rotX + panY * 0.35f).coerceIn(-180f, 180f),
                )
            }
            GizmoMode.SCALE -> {
                val delta = if (picked != null && picked.axis != GizmoAxis.CENTER) {
                    (panX * picked.screenAxisDir.x + panY * picked.screenAxisDir.y) * 0.004f
                } else {
                    (panX - panY) * 0.003f
                }
                t.copy(scale = (t.scale + delta).coerceIn(0.1f, 4f))
            }
        }
    }

    fun destroy() {
        wallpaperEngine.onFrameRendered = null
        wallpaperEngine.nodeManager.removeNode(gizmoNode)
        gizmoNode.destroy()
        wallpaperEngine.destroy()
    }

    private fun updateGizmoVisual(scene: WallpaperScene) {
        val selected = scene.items.firstOrNull { it.id == selectedItemId }
        val showGizmo = !cleanPreview && !capturingThumbnail && selected != null && selected.visible
        gizmoNode.setGizmoState(
            visible = showGizmo,
            mode = gizmoMode,
            highlightedAxis = highlightedAxis,
        )
        if (selected != null) {
            gizmoNode.position = Float3(selected.transform.x, selected.transform.y, selected.transform.z + 0.08f)
        } else {
            _selectedScreenRect.value = null
        }
    }

    private fun updateSelectionRect() {
        val id = selectedItemId
        if (cleanPreview || capturingThumbnail || id == null) {
            if (_selectedScreenRect.value != null) _selectedScreenRect.value = null
            return
        }
        val next = wallpaperEngine.projectItemBounds(id)
        val prev = _selectedScreenRect.value
        if (next == null) {
            if (prev != null) _selectedScreenRect.value = null
        } else if (hasRectChanged(prev, next)) {
            _selectedScreenRect.value = next
        }
    }

    private fun hasRectChanged(old: RectF?, next: RectF): Boolean {
        if (old == null) return true
        return abs(old.left - next.left) > 1.5f ||
            abs(old.top - next.top) > 1.5f ||
            abs(old.right - next.right) > 1.5f ||
            abs(old.bottom - next.bottom) > 1.5f
    }
}
