import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Model3DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.PlaneImageItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Transform3D
import io.github.dawncraft.desktopaddons.wallpaper.scene.BitmapLoader
import io.github.dawncraft.desktopaddons.wallpaper.scene.SceneElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SceneElementTest {
    @Test
    fun live2DContentKeyChangesWhenTheModelSourceChanges() {
        val model = Live2DItem(
            id = "character",
            name = "Character",
            assetDir = "models/character",
            mocFile = "model.moc",
            textureFiles = listOf("texture.png"),
        )
        val key = SceneElement.contentKeyOf(model)

        assertNotEquals(key, SceneElement.contentKeyOf(model.copy(assetDir = "models/other")))
        assertNotEquals(key, SceneElement.contentKeyOf(model.copy(mocFile = "other.moc")))
        assertNotEquals(key, SceneElement.contentKeyOf(model.copy(isAsset = false)))
        assertEquals(
            key,
            SceneElement.contentKeyOf(
                model.copy(transform = Transform3D(x = 2f), visible = false, activeMotionIndex = 1),
            ),
        )
    }

    @Test
    fun rotationAnglesWrapIntoSignedHalfTurnRange() {
        assertEquals(-180f, SceneElement.normalizeAngle(180f), 1e-5f)
        assertEquals(-180f, SceneElement.normalizeAngle(-180f), 1e-5f)
        assertEquals(-179f, SceneElement.normalizeAngle(541f), 1e-5f)
        assertEquals(179f, SceneElement.normalizeAngle(-541f), 1e-5f)
        assertEquals(0f, SceneElement.normalizeAngle(720f), 1e-5f)
    }

    @Test
    fun backgroundColorConvertsSrgbChannelsToLinearLight() {
        val color = BitmapLoader.argbToLinearFloat4(0xFF0A80FFL)

        assertEquals(0.00303527f, color.x, 1e-6f)
        assertEquals(0.2158605f, color.y, 1e-6f)
        assertEquals(1f, color.z, 1e-6f)
        assertEquals(1f, color.w, 1e-6f)
    }

    @Test
    fun sceneElementContentKeyDistinguishesRebuildVsInPlaceSync() {
        val m1 = Model3DItem(id = "m", name = "A", assetPath = "models/a.glb", isAsset = true, transform = Transform3D(x = 0f))
        val m2 = m1.copy(transform = Transform3D(x = 1f), autoRotateSpeed = 30f, visible = false)
        val m3 = m1.copy(assetPath = "models/b.glb")
        assertEquals(SceneElement.contentKeyOf(m1), SceneElement.contentKeyOf(m2))
        assertNotEquals(SceneElement.contentKeyOf(m1), SceneElement.contentKeyOf(m3))

        val s1 = PlaneImageItem(id = "p", name = "Img", assetPath = "/a.png", width = 1.5f, billboard = false)
        val s2 = s1.copy(width = 2.5f, billboard = true)
        val s3 = s1.copy(assetPath = "/b.png")
        assertEquals(SceneElement.contentKeyOf(s1), SceneElement.contentKeyOf(s2))
        assertNotEquals(SceneElement.contentKeyOf(s1), SceneElement.contentKeyOf(s3))
    }
}
