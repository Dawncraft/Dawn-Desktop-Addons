import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.ui.wallpaper.EditorSession
import io.github.dawncraft.desktopaddons.wallpaper.data.AssetKind
import io.github.dawncraft.desktopaddons.wallpaper.data.CameraFitMode
import io.github.dawncraft.desktopaddons.wallpaper.data.ImportedAsset
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Model3DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.PlaneImageItem
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneBackground
import io.github.dawncraft.desktopaddons.wallpaper.data.Transform3D
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperSceneUnitTest {
    @Test
    fun scenePolymorphicSerializationRoundTrip() {
        val original = WallpaperScene(
            id = "scene_test",
            name = "Test Scene",
            background = SceneBackground.Gradient(0xFF112233L, 0xFF445566L),
            items = listOf(
                Model3DItem(id = "m1", name = "Starry", assetPath = "models/starry_night.glb", isAsset = true, transform = Transform3D(x = 0.5f, scale = 1.2f)),
                Live2DItem(
                    id = "l1",
                    name = "Character",
                    assetDir = "/tmp/character",
                    isAsset = false,
                    mocFile = "model.moc",
                    textureFiles = listOf("texture_00.png"),
                    motionFiles = listOf("action/idle.mtn"),
                ),
                PlaneImageItem(id = "p1", name = "Sticker", assetPath = "/tmp/a.png", billboard = true),
            ),
        )
        val encoded = AppStorage.json.encodeToString(original)
        val decoded = AppStorage.json.decodeFromString<WallpaperScene>(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun cameraFramingIsSavedAndUndoableWhilePreviewOrientationIsTemporary() {
        val legacy = """{"id":"old","name":"Old","camera":{"fov":38.0}}"""
        val scene = AppStorage.json.decodeFromString<WallpaperScene>(legacy)
        assertEquals(CameraFitMode.FIT, scene.camera.fitMode)
        val session = EditorSession(scene)
        session.previewLandscape = true
        assertFalse(session.isDirty)
        assertFalse(session.canUndo)

        session.updateCamera(scene.camera.copy(fitMode = CameraFitMode.COVER), commit = true)
        val saved = AppStorage.json.encodeToString(session.scene)
        val restored = EditorSession(AppStorage.json.decodeFromString<WallpaperScene>(saved))
        assertEquals(CameraFitMode.COVER, restored.scene.camera.fitMode)
        assertFalse(restored.previewLandscape)

        session.undo()
        assertEquals(scene, session.scene)
        assertTrue(session.previewLandscape)
        session.redo()
        assertEquals(restored.scene, session.scene)
    }

    @Test
    fun wallpaperSettingsSerializationRoundTrip() {
        val settings = WallpaperSettings(
            touchInteractive = false,
            gyroParallax = true,
            gyroStrength = 0.75f,
            scrollParallax = false,
            scrollStrength = 0.3f,
            targetFps = 20,
        )
        val encoded = AppStorage.json.encodeToString(settings)
        val decoded = AppStorage.json.decodeFromString<WallpaperSettings>(encoded)
        assertEquals(settings, decoded)
    }

    @Test
    fun reorderSceneItemsSwapsAndSeparatesZDepth() {
        val a = Model3DItem(id = "a", name = "A", assetPath = "models/starry_night.glb", isAsset = true, transform = Transform3D(z = 0.2f))
        val b = Model3DItem(id = "b", name = "B", assetPath = "models/starry_night.glb", isAsset = true, transform = Transform3D(z = -0.3f))
        val swapped = EditorSession.reorderSceneItemsByZ(listOf(a, b), fromIndex = 1, toIndex = 0)
        assertEquals(listOf("b", "a"), swapped.map { it.id })
        assertEquals(0.2f, swapped[0].transform.z, 1e-4f)
        assertEquals(-0.3f, swapped[1].transform.z, 1e-4f)

        val c = Model3DItem(id = "c", name = "C", assetPath = "models/starry_night.glb", isAsset = true, transform = Transform3D(z = 0f))
        val d = Model3DItem(id = "d", name = "D", assetPath = "models/starry_night.glb", isAsset = true, transform = Transform3D(z = 0f))
        val separated = EditorSession.reorderSceneItemsByZ(listOf(c, d), fromIndex = 1, toIndex = 0)
        assertEquals(listOf("d", "c"), separated.map { it.id })
        assertTrue(separated[0].transform.z > separated[1].transform.z)
    }

    @Test
    fun videoBackgroundAndAssetSerializationRoundTrip() {
        val scene = WallpaperScene(
            id = "scene_video",
            name = "Video Scene",
            background = SceneBackground.Video("/tmp/demo.mp4", isAsset = false),
        )
        val encoded = AppStorage.json.encodeToString(scene)
        assertEquals(scene, AppStorage.json.decodeFromString<WallpaperScene>(encoded))

        val asset = ImportedAsset(
            id = "vid_1",
            name = "Demo",
            kind = AssetKind.VIDEO,
            path = "/tmp/video.mp4",
            previewPath = "/tmp/preview.webp",
        )
        val encodedAsset = AppStorage.json.encodeToString(asset)
        assertEquals(asset, AppStorage.json.decodeFromString<ImportedAsset>(encodedAsset))
    }

    @Test
    fun sceneScriptSerializationAndLegacyCompatibility() {
        val withScript = WallpaperScene(
            id = "scene_js",
            name = "Scripted",
            script = "function onUpdate(dt) { scene.log(dt); }",
        )
        val encoded = AppStorage.json.encodeToString(withScript)
        assertEquals(withScript, AppStorage.json.decodeFromString<WallpaperScene>(encoded))

        val legacyJson = """{"id":"old","name":"Old"}"""
        val decoded = AppStorage.json.decodeFromString<WallpaperScene>(legacyJson)
        assertEquals("", decoded.script)
    }

    @Test
    fun cubism2AndCubism5Live2DItemsCoexistInSceneSerialization() {
        val scene = WallpaperScene(
            id = "scene_coexist",
            name = "Coexist",
            items = listOf(
                Live2DItem(
                    id = "c2",
                    name = "Cubism2",
                    assetDir = "/tmp/character",
                    isAsset = false,
                    mocFile = "model.moc",
                    textureFiles = listOf("texture_00.png"),
                ),
                Live2DItem(
                    id = "c5",
                    name = "Cubism5",
                    assetDir = "/tmp/hiyori",
                    isAsset = false,
                    mocFile = "Hiyori.moc3",
                    textureFiles = listOf("Hiyori.2048/texture_00.png"),
                    modelJsonFile = "Hiyori.model3.json",
                    poseFile = "Hiyori.pose3.json",
                    cubismVersion = 5,
                ),
            ),
        )
        val decoded = AppStorage.json.decodeFromString<WallpaperScene>(AppStorage.json.encodeToString(scene))
        assertEquals(scene, decoded)
        assertEquals(false, (decoded.items[0] as Live2DItem).isCubism5)
        assertEquals(true, (decoded.items[1] as Live2DItem).isCubism5)
    }

    @Test
    fun editorSessionHistoryAndSelectionManagement() {
        val base = WallpaperScene(id = "s1", name = "Initial")
        val session = EditorSession(base)
        assertFalse(session.isDirty)
        assertFalse(session.canUndo)
        assertFalse(session.canRedo)

        val item = Model3DItem(id = "m1", name = "Model", assetPath = "models/starry_night.glb", isAsset = true)
        session.addItem(item)
        assertTrue(session.isDirty)
        assertTrue(session.canUndo)
        assertEquals("m1", session.selectedItemId)

        session.updateItemTransform("m1", Transform3D(x = 1f), commit = false)
        session.updateItemTransform("m1", Transform3D(x = 2f), commit = true)
        assertEquals(2f, session.scene.items.first().transform.x, 1e-4f)

        session.undo()
        assertEquals(0f, session.scene.items.first().transform.x, 1e-4f)
        assertTrue(session.canRedo)

        session.redo()
        assertEquals(2f, session.scene.items.first().transform.x, 1e-4f)

        session.deleteItem("m1")
        assertTrue(session.scene.items.isEmpty())
        assertNull(session.selectedItemId)
    }

    @Test
    fun editorSessionDirtyStateTracksLastSave() {
        val item = Model3DItem(id = "m1", name = "Model")
        val session = EditorSession(WallpaperScene(id = "s1", name = "Initial", items = listOf(item)))
        val moved = item.transform.copy(x = 0.05f)

        session.updateItemTransform(item.id, moved, commit = false)
        assertTrue(session.isDirty)
        session.commitCurrent()
        session.undo()
        assertFalse(session.isDirty)
        session.redo()
        assertTrue(session.isDirty)

        session.markSaved(session.scene.copy(thumbnailPath = "s1.png", updatedAt = 1L))
        assertFalse(session.isDirty)
        session.undo()
        assertTrue(session.isDirty)
        session.redo()
        assertFalse(session.isDirty)

        session.undo()
        session.updateItemTransform(item.id, moved, commit = true)
        assertFalse(session.isDirty)
    }
}
