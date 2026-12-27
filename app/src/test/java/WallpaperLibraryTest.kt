import io.github.dawncraft.desktopaddons.wallpaper.data.AssetKind
import io.github.dawncraft.desktopaddons.wallpaper.data.ImportedAsset
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DPackageMeta
import io.github.dawncraft.desktopaddons.wallpaper.data.Model3DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneBackground
import io.github.dawncraft.desktopaddons.wallpaper.data.Transform3D
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperLibrary
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperPresets
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WallpaperLibraryTest {
    @Test
    fun legacyLive2DLayerUsesMatchingImportAndKeepsItsTransform() {
        val layer = Live2DItem(
            id = "layer",
            name = "Character",
            assetDir = "character",
            mocFile = "model.moc",
            textureFiles = listOf("texture.png"),
            transform = Transform3D(y = -0.5f, scale = 0.8f),
        )
        val imported = layer.copy(assetDir = "/tmp/existing", isAsset = false, id = "existing")
        val scene = WallpaperScene(id = "scene", name = "Scene", items = listOf(layer, imported))
        val meta = Live2DPackageMeta(mocFile = layer.mocFile, textureFiles = layer.textureFiles)
        val asset = ImportedAsset("model", layer.name, AssetKind.LIVE2D, "/tmp/model", live2dMeta = meta)
        val other = asset.copy(path = "/tmp/other", live2dMeta = meta.copy(motionFiles = listOf("idle.mtn")))

        assertEquals(scene, WallpaperLibrary.resolveImportedLive2D(scene, listOf(other, asset.copy(name = "Other"))))
        val resolved = WallpaperLibrary.resolveImportedLive2D(scene, listOf(other, asset))
        assertEquals(listOf(layer.copy(assetDir = asset.path, isAsset = false), imported), resolved.items)
    }

    @Test
    fun presetAssetFilesExistInAssetsDirectory() {
        val assetsRoot = File("src/main/assets")
        assertTrue("assets root missing: ${assetsRoot.absolutePath}", assetsRoot.isDirectory)
        for (preset in WallpaperPresets.scenes) {
            when (val bg = preset.background) {
                is SceneBackground.Image -> if (bg.isAsset) {
                    assertTrue("Missing bg asset ${bg.assetPath}", File(assetsRoot, bg.assetPath).isFile)
                }
                is SceneBackground.Video -> if (bg.isAsset) {
                    assertTrue("Missing video asset ${bg.assetPath}", File(assetsRoot, bg.assetPath).isFile)
                }
                else -> Unit
            }
            for (item in preset.items) {
                if (item is Model3DItem && item.isAsset && item.assetPath.isNotBlank()) {
                    assertTrue("Missing model asset ${item.assetPath}", File(assetsRoot, item.assetPath).isFile)
                }
            }
        }
    }

    @Test
    fun bundledPresetScriptsAreLoaded() {
        val scriptedPresets = WallpaperPresets.scenes.filter { it.script.isNotBlank() }
        assertTrue(scriptedPresets.any { it.id == "preset_still_life_3d" })
        assertTrue(scriptedPresets.any { it.id == "preset_good_morning" })
        assertTrue(scriptedPresets.any { it.id == "preset_phase_beam" })
    }

    @Test
    fun wallpaperPresetsContain3DModels() {
        assertTrue(WallpaperPresets.models.isNotEmpty())
        assertTrue(WallpaperPresets.scenes.any { s -> s.items.any { it is Model3DItem } })
    }
}
