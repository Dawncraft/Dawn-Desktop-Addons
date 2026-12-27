import io.github.dawncraft.desktopaddons.wallpaper.data.CameraControlMode
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneCamera
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import io.github.dawncraft.desktopaddons.wallpaper.scene.CameraPose
import io.github.dawncraft.desktopaddons.wallpaper.scene.EditorOrbitCamera
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class EditorOrbitCameraTest {
    private val settings = WallpaperSettings()

    @Test
    fun fixedCameraIgnoresDragAndZoomGestures() {
        val camera = SceneCamera(mode = CameraControlMode.FIXED, distance = 4f, yaw = 10f, pitch = 15f)
        val controller = EditorOrbitCamera(camera)
        val initial = controller.step(camera, settings)

        controller.drag(200f, -300f, panGesture = false, mode = camera.mode)
        controller.drag(200f, 300f, panGesture = true, mode = camera.mode)
        controller.zoom(2f, camera.mode)

        assertEquals(initial, controller.step(camera, settings))
    }

    @Test
    fun panModeMovesTheEyeAndTargetTogetherOnTheHorizontalAxis() {
        val camera = SceneCamera(mode = CameraControlMode.PAN, distance = 4f)
        val controller = EditorOrbitCamera(camera)
        controller.onViewportResized(500, 800)
        controller.onViewportResized(500, 0)

        controller.drag(100f, 500f, panGesture = false, mode = camera.mode)
        val moved = controller.step(camera, settings)

        assertEquals(-0.5, moved.centerX, 1e-5)
        assertEquals(moved.centerX, moved.eyeX, 1e-5)
        assertEquals(0.0, moved.centerY, 1e-5)
        assertEquals(0.0, moved.eyeY, 1e-5)
        assertEquals(4.0, moved.eyeZ, 1e-5)

        controller.drag(10_000f, 0f, panGesture = false, mode = camera.mode)
        assertEquals(-1.6, controller.step(camera, settings).centerX, 1e-5)
    }

    @Test
    fun orbitMovesTheEyeAroundTheTargetAndPanMovesAlongCameraRight() {
        val camera = SceneCamera(mode = CameraControlMode.ORBIT, distance = 4f, yaw = 90f)
        val controller = EditorOrbitCamera(camera)
        controller.onViewportResized(600, 800)

        controller.drag(100f, 50f, panGesture = true, mode = camera.mode)
        val panned = controller.step(camera, settings)
        assertEquals(0.0, panned.centerX, 1e-5)
        assertEquals(0.25, panned.centerY, 1e-5)
        assertEquals(0.5, panned.centerZ, 1e-5)

        controller.drag(200f, 0f, panGesture = false, mode = camera.mode)
        val orbited = controller.step(camera, settings)
        assertEquals(panned.centerX, orbited.centerX, 1e-5)
        assertEquals(panned.centerY, orbited.centerY, 1e-5)
        assertEquals(panned.centerZ, orbited.centerZ, 1e-5)
        assertEquals(panned.centerX + 4.0 * cos(0.8), orbited.eyeX, 1e-5)
        assertEquals(panned.centerZ + 4.0 * sin(0.8), orbited.eyeZ, 1e-5)
    }

    @Test
    fun zoomClampsDistanceAndIgnoresNonPositiveFactors() {
        val camera = SceneCamera(distance = 4f)
        val controller = EditorOrbitCamera(camera)

        controller.zoom(0f, camera.mode)
        assertEquals(4.0, controller.step(camera, settings).eyeZ, 1e-5)
        controller.zoom(100f, camera.mode)
        assertEquals(1.4, controller.step(camera, settings).eyeZ, 1e-5)
        controller.zoom(0.02f, camera.mode)
        assertEquals(10.0, controller.step(camera, settings).eyeZ, 1e-5)
    }

    @Test
    fun changingCameraPoseResetsGesturesButEditingFovKeepsTheCurrentPose() {
        val camera = SceneCamera(distance = 4f)
        val controller = EditorOrbitCamera(camera)
        controller.drag(50f, 75f, panGesture = true, mode = camera.mode)
        controller.zoom(2f, camera.mode)
        val edited = controller.step(camera, settings)

        val fovChanged = camera.copy(fov = 60f)
        controller.onConfigChanged(fovChanged, settings)
        assertEquals(edited, controller.step(fovChanged, settings))

        val distanceChanged = fovChanged.copy(distance = 5f)
        controller.onConfigChanged(distanceChanged, settings)
        assertEquals(CameraPose(0.0, 0.0, 5.0, 0.0, 0.0, 0.0), controller.step(distanceChanged, settings))
    }
}
