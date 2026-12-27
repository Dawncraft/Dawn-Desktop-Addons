package io.github.dawncraft.desktopaddons.wallpaper.data

import android.content.Context
import io.github.dawncraft.desktopaddons.AppStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID

object WallpaperLibrary {
    val scenesFlow: Flow<List<WallpaperScene>> = AppStorage.savedScenesFlow.map(::mergeWithPresets)

    fun getAllScenes(): List<WallpaperScene> = mergeWithPresets(AppStorage.loadSavedScenes())

    fun findById(id: String): WallpaperScene {
        val scenes = getAllScenes()
        val scene = scenes.firstOrNull { it.id == id } ?: scenes.first()
        return resolveImportedLive2D(scene, AppStorage.importedAssetsFlow.value)
    }

    internal fun resolveImportedLive2D(scene: WallpaperScene, assets: List<ImportedAsset>): WallpaperScene {
        if (scene.items.none { it is Live2DItem && it.isAsset }) return scene
        val items = scene.items.map { item ->
            if (item !is Live2DItem || !item.isAsset) return@map item
            val meta = Live2DPackageMeta(
                mocFile = item.mocFile,
                textureFiles = item.textureFiles,
                motionFiles = item.motionFiles,
                expressionFiles = item.expressionFiles,
                physicsFile = item.physicsFile,
                poseFile = item.poseFile,
                modelJsonFile = item.modelJsonFile,
                cubismVersion = item.cubismVersion,
            )
            val asset = assets.firstOrNull {
                it.kind == AssetKind.LIVE2D && it.name == item.name && it.live2dMeta == meta
            } ?: return@map item
            item.copy(assetDir = asset.path, isAsset = false)
        }
        return scene.copy(items = items)
    }

    fun getActiveScene(): WallpaperScene = findById(AppStorage.activeSceneId)

    fun saveScene(scene: WallpaperScene) {
        val saved = AppStorage.loadSavedScenes().toMutableList()
        val stamped = scene.copy(updatedAt = System.currentTimeMillis())
        val index = saved.indexOfFirst { it.id == stamped.id }
        if (index >= 0) saved[index] = stamped else saved.add(stamped)
        AppStorage.saveScenes(saved)
    }

    fun createBlankScene(name: String): WallpaperScene {
        val scene = WallpaperScene(
            id = "scene_${UUID.randomUUID().toString().take(8)}",
            name = name,
            isPreset = false,
            updatedAt = System.currentTimeMillis(),
            background = SceneBackground.SolidColor(0xFF000000L),
            camera = SceneCamera(mode = CameraControlMode.FIXED),
        )
        saveScene(scene)
        return scene
    }

    fun duplicateScene(sourceId: String, newName: String): WallpaperScene {
        val src = findById(sourceId)
        val copy = src.copy(
            id = "scene_${UUID.randomUUID().toString().take(8)}",
            name = newName,
            isPreset = false,
            thumbnailPath = null,
            updatedAt = System.currentTimeMillis(),
        )
        saveScene(copy)
        return copy
    }

    fun renameScene(id: String, newName: String) {
        val scene = findById(id)
        saveScene(scene.copy(name = newName))
    }

    fun deleteScene(context: Context, id: String) {
        val scene = findById(id)
        if (scene.isPreset) {
            resetPreset(context, id)
            return
        }
        scene.thumbnailPath?.let { File(it).delete() }
        val remaining = AppStorage.loadSavedScenes().filterNot { it.id == id }
        AppStorage.saveScenes(remaining)
        if (AppStorage.activeSceneId == id) {
            AppStorage.activeSceneId = WallpaperPresets.scenes.first().id
        }
    }

    fun resetPreset(context: Context, id: String) {
        val existing = AppStorage.loadSavedScenes().firstOrNull { it.id == id }
        existing?.thumbnailPath?.let { File(it).delete() }
        val remaining = AppStorage.loadSavedScenes().filterNot { it.id == id }
        AppStorage.saveScenes(remaining)
    }

    private fun mergeWithPresets(saved: List<WallpaperScene>): List<WallpaperScene> {
        val savedById = saved.associateBy { it.id }
        val presets = WallpaperPresets.scenes.map { preset -> savedById[preset.id] ?: preset }
        val presetIds = presets.mapTo(mutableSetOf()) { it.id }
        val custom = saved.filterNot { it.isPreset || it.id in presetIds }.sortedByDescending { it.updatedAt }
        return presets + custom
    }
}
