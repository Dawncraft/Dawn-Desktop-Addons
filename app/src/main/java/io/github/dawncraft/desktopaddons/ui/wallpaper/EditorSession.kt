package io.github.dawncraft.desktopaddons.ui.wallpaper

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.dawncraft.desktopaddons.wallpaper.data.AssetKind
import io.github.dawncraft.desktopaddons.wallpaper.data.ImportedAsset
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Model3DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.PlaneImageItem
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneBackground
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneCamera
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneItem
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneLighting
import io.github.dawncraft.desktopaddons.wallpaper.data.Transform3D
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene
import io.github.dawncraft.desktopaddons.wallpaper.editor.GizmoMode
import java.util.UUID

enum class EditorDockMode {
    ASSETS,
    LAYERS,
    ADJUST,
    ENVIRONMENT,
}

class EditorSession(
    initialScene: WallpaperScene,
    initialLandscape: Boolean = false,
) {
    var scene: WallpaperScene by mutableStateOf(initialScene)
        private set

    var selectedItemId: String? by mutableStateOf(initialScene.items.firstOrNull()?.id)
    var dockMode: EditorDockMode? by mutableStateOf(
        if (initialScene.items.isEmpty()) EditorDockMode.ASSETS else EditorDockMode.ADJUST,
    )
    var gizmoMode: GizmoMode by mutableStateOf(GizmoMode.MOVE)
    var cleanPreview: Boolean by mutableStateOf(false)
    var previewLandscape: Boolean by mutableStateOf(initialLandscape)

    private val undoStack = mutableStateListOf<WallpaperScene>()
    private val redoStack = mutableStateListOf<WallpaperScene>()
    private var committedSnapshot: WallpaperScene = initialScene
    private var savedSnapshot by mutableStateOf(initialScene)

    val isDirty: Boolean get() = scene != savedSnapshot
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val selectedItem: SceneItem? get() = scene.items.firstOrNull { it.id == selectedItemId }

    fun toggleDock(clicked: EditorDockMode) {
        dockMode = if (dockMode == clicked) null else clicked
    }

    fun applyScene(next: WallpaperScene, commitHistory: Boolean) {
        if (commitHistory && next != committedSnapshot) {
            undoStack.add(committedSnapshot)
            if (undoStack.size > MAX_HISTORY) undoStack.removeAt(0)
            redoStack.clear()
            committedSnapshot = next
        }
        scene = next
    }

    fun commitCurrent() {
        applyScene(scene, commitHistory = true)
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.add(scene)
        restoreSnapshot(undoStack.removeAt(undoStack.lastIndex))
        if (selectedItemId != null && scene.items.none { it.id == selectedItemId }) {
            selectedItemId = scene.items.firstOrNull()?.id
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(scene)
        restoreSnapshot(redoStack.removeAt(redoStack.lastIndex))
    }

    private fun restoreSnapshot(snapshot: WallpaperScene) {
        scene = snapshot.copy(thumbnailPath = savedSnapshot.thumbnailPath, updatedAt = savedSnapshot.updatedAt)
        committedSnapshot = scene
    }

    fun addItem(item: SceneItem) {
        applyScene(scene.copy(items = scene.items + item), commitHistory = true)
        selectedItemId = item.id
        dockMode = EditorDockMode.ADJUST
    }

    fun addBuiltinModel(template: Model3DItem) {
        addItem(template.copy(id = newItemId(), transform = Transform3D(scale = 0.75f)))
    }

    fun addImportedAsset(asset: ImportedAsset) {
        when (asset.kind) {
            AssetKind.MODEL_3D -> addItem(
                Model3DItem(id = newItemId(), name = asset.name, assetPath = asset.path, isAsset = false),
            )
            AssetKind.IMAGE_2D -> addItem(
                PlaneImageItem(id = newItemId(), name = asset.name, assetPath = asset.path, isAsset = false),
            )
            AssetKind.VIDEO -> updateBackground(
                SceneBackground.Video(asset.path, isAsset = false),
                commit = true,
            )
            AssetKind.LIVE2D -> asset.live2dMeta?.let { meta ->
                addItem(
                    Live2DItem(
                        id = newItemId(),
                        name = asset.name,
                        assetDir = asset.path,
                        isAsset = false,
                        mocFile = meta.mocFile,
                        textureFiles = meta.textureFiles,
                        motionFiles = meta.motionFiles,
                        expressionFiles = meta.expressionFiles,
                        physicsFile = meta.physicsFile,
                        poseFile = meta.poseFile,
                        modelJsonFile = meta.modelJsonFile,
                        cubismVersion = meta.cubismVersion,
                    ),
                )
            }
        }
    }

    fun updateItem(updated: SceneItem, commit: Boolean) {
        applyScene(
            scene.copy(items = scene.items.map { if (it.id == updated.id) updated else it }),
            commitHistory = commit,
        )
    }

    fun updateItemTransform(id: String, transform: Transform3D, commit: Boolean) {
        applyScene(
            scene.copy(items = scene.items.map { if (it.id == id) it.withTransform(transform) else it }),
            commitHistory = commit,
        )
    }

    fun toggleVisible(id: String) {
        applyScene(
            scene.copy(items = scene.items.map { if (it.id == id) it.withVisible(!it.visible) else it }),
            commitHistory = true,
        )
    }

    fun reorderItems(fromIndex: Int, toIndex: Int) {
        applyScene(
            scene.copy(items = reorderSceneItemsByZ(scene.items, fromIndex, toIndex)),
            commitHistory = false,
        )
    }

    fun duplicateItem(id: String) {
        val src = scene.items.firstOrNull { it.id == id } ?: return
        val copyId = newItemId()
        val offset = src.transform.copy(x = (src.transform.x + 0.25f).coerceIn(-3f, 3f))
        val copy = when (src) {
            is Model3DItem -> src.copy(id = copyId, transform = offset)
            is Live2DItem -> src.copy(id = copyId, transform = offset)
            is PlaneImageItem -> src.copy(id = copyId, transform = offset)
        }
        addItem(copy)
    }

    fun deleteItem(id: String) {
        val remaining = scene.items.filterNot { it.id == id }
        applyScene(scene.copy(items = remaining), commitHistory = true)
        if (selectedItemId == id) selectedItemId = remaining.firstOrNull()?.id
    }

    fun updateBackground(bg: SceneBackground, commit: Boolean) {
        applyScene(scene.copy(background = bg), commitHistory = commit)
    }

    fun updateLighting(lighting: SceneLighting, commit: Boolean) {
        applyScene(scene.copy(lighting = lighting), commitHistory = commit)
    }

    fun updateCamera(camera: SceneCamera, commit: Boolean) {
        applyScene(scene.copy(camera = camera), commitHistory = commit)
    }

    fun updateScript(script: String) {
        applyScene(scene.copy(script = script), commitHistory = true)
    }

    fun rename(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            applyScene(scene.copy(name = trimmed), commitHistory = true)
        }
    }

    fun markSaved(savedScene: WallpaperScene) {
        scene = savedScene
        committedSnapshot = savedScene
        savedSnapshot = savedScene
    }

    private fun newItemId(): String = "item_${UUID.randomUUID().toString().take(8)}"

    companion object {
        const val MAX_HISTORY = 30

        fun reorderSceneItemsByZ(
            items: List<SceneItem>,
            fromIndex: Int,
            toIndex: Int,
        ): List<SceneItem> {
            if (items.size < 2 || fromIndex == toIndex) return items
            val sorted = items.sortedByDescending { it.transform.z }.toMutableList()
            if (fromIndex !in sorted.indices || toIndex !in sorted.indices) return items

            val zSlots = sorted.map { it.transform.z }.toMutableList()
            for (i in 1 until zSlots.size) {
                if (zSlots[i - 1] - zSlots[i] < 0.05f) {
                    zSlots[i] = (zSlots[i - 1] - 0.1f).coerceIn(-3.5f, 2f)
                }
            }
            val moved = sorted.removeAt(fromIndex)
            sorted.add(toIndex, moved)
            return sorted.mapIndexed { idx, item ->
                item.withTransform(item.transform.copy(z = zSlots[idx]))
            }
        }
    }
}
