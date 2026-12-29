import io.github.dawncraft.desktopaddons.wallpaper.data.CameraControlMode
import io.github.dawncraft.desktopaddons.wallpaper.data.CameraFitMode
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneCamera
import io.github.dawncraft.desktopaddons.wallpaper.scene.CameraOptics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

class CameraOpticsTest {
    @Test
    fun fixedParallaxPosePreservesConfiguredOrientationWithScrollAndGyroInput() {
        val camera = SceneCamera(mode = CameraControlMode.FIXED, yaw = 20f, pitch = 10f)

        val stationary = CameraOptics.computeParallaxPose(camera, 0f, 0f, 0f)
        val withInput = CameraOptics.computeParallaxPose(camera, 1f, -1f, 1f)

        assertEquals(stationary, withInput)
    }

    @Test
    fun cameraPoseClampsCombinedPitchAndDistance() {
        val camera = SceneCamera(pitch = 60f, distance = 100f)
        val pitchLimit = Math.toRadians(75.0)

        val raised = CameraOptics.computeCameraPose(camera, extraPitchDeg = 45f)
        val lowered = CameraOptics.computeCameraPose(camera.copy(pitch = -60f, distance = 0f), extraPitchDeg = -45f)

        assertEquals(12.0 * sin(pitchLimit), raised.eyeY, 1e-5)
        assertEquals(12.0 * cos(pitchLimit), raised.eyeZ, 1e-5)
        assertEquals(-1.2 * sin(pitchLimit), lowered.eyeY, 1e-5)
        assertEquals(1.2 * cos(pitchLimit), lowered.eyeZ, 1e-5)
    }

    @Test
    fun adaptiveFovClampsExtremeLensSettingsAndViewportRatios() {
        assertEquals(20.0, CameraOptics.computeAdaptiveVerticalFov(1.0, 1.0), 1e-5)
        assertEquals(90.0, CameraOptics.computeAdaptiveVerticalFov(160.0, 1.0), 1e-5)
        assertEquals(110.0, CameraOptics.computeAdaptiveVerticalFov(90.0, 0.01), 1e-5)
        assertEquals(
            CameraOptics.computeAdaptiveVerticalFov(45.0, 0.25),
            CameraOptics.computeAdaptiveVerticalFov(45.0, 0.01),
            1e-5,
        )
    }

    @Test
    fun parallaxCameraPoseStaysBounded() {
        val cam = SceneCamera(distance = 4.0f, yaw = 0f, pitch = 0f, fov = 45f)
        val center = CameraOptics.computeCameraPose(cam)
        assertEquals(0.0, center.eyeX, 1e-4)
        assertEquals(4.0, center.eyeZ, 1e-4)

        val shifted = CameraOptics.computeCameraPose(cam, offsetX = 0.5f, extraYawDeg = 10f)
        assertTrue(shifted.eyeX > 0.5)
        assertTrue(shifted.eyeZ > 3.5)

        val panCam = SceneCamera(distance = 4.0f, mode = CameraControlMode.PAN)
        val panned = CameraOptics.computeCameraPose(panCam, offsetX = 0.5f, offsetY = 0f)
        assertEquals(0.5, panned.eyeX, 1e-4)
        assertEquals(0.5, panned.centerX, 1e-4)
        assertEquals(0.0, panned.eyeY, 1e-4)
        assertEquals(0.0, panned.centerY, 1e-4)

        val fixedCam = SceneCamera(distance = 4.0f, mode = CameraControlMode.FIXED)
        val fixed = CameraOptics.computeCameraPose(fixedCam, parallelPan = true)
        assertEquals(0.0, fixed.eyeX, 1e-4)
        assertEquals(0.0, fixed.eyeY, 1e-4)
        assertEquals(4.0, fixed.eyeZ, 1e-4)

        val panWithRange = SceneCamera(distance = 3.0f, mode = CameraControlMode.PAN, scrollRange = 0.15f, gyroRange = 0.5f)
        val panPose = CameraOptics.computeParallaxPose(panWithRange, scrollFactor = -1f, gyroXFactor = 1f, gyroYFactor = 1f)
        assertEquals(-0.15, panPose.eyeX, 1e-4)
        assertEquals(-0.15, panPose.centerX, 1e-4)
        assertEquals(0.0, panPose.eyeY, 1e-4)

        val orbitWithRange = SceneCamera(distance = 3.0f, mode = CameraControlMode.ORBIT, scrollRange = 0.2f, gyroRange = 0.1f)
        val orbitPose = CameraOptics.computeParallaxPose(orbitWithRange, scrollFactor = 0.5f, gyroXFactor = 1f, gyroYFactor = 0.5f)
        assertTrue(orbitPose.eyeX > 0.2)
        assertTrue(orbitPose.centerY < 0.0)
    }

    @Test
    fun adaptiveFovPreservesFramingAcrossAspectRatios() {
        val baseFov = 45.0
        assertEquals(baseFov, CameraOptics.computeAdaptiveVerticalFov(baseFov, 9.0 / 16.0), 1e-4)
        assertEquals(baseFov, CameraOptics.computeAdaptiveVerticalFov(baseFov, 16.0 / 9.0), 1e-4)

        val tallAspect = 9.0 / 21.0
        val tallVFov = CameraOptics.computeAdaptiveVerticalFov(baseFov, tallAspect)
        assertTrue(tallVFov > baseFov)
        val refHalfH = tan(Math.toRadians(baseFov * 0.5)) * (9.0 / 16.0)
        val tallHalfH = tan(Math.toRadians(tallVFov * 0.5)) * tallAspect
        assertEquals(refHalfH, tallHalfH, 1e-4)
    }

    @Test
    fun coverCropsTheReferenceFrameWithoutExpandingEitherAxis() {
        val baseFov = 45.0
        val referenceAspect = 9.0 / 16.0
        val refHalfH = tan(Math.toRadians(baseFov * 0.5)) * referenceAspect
        for (aspect in listOf(9.0 / 21.0, 9.0 / 20.0, referenceAspect)) {
            assertEquals(baseFov, CameraOptics.computeAdaptiveVerticalFov(baseFov, aspect, CameraFitMode.COVER), 1e-5)
        }
        for (aspect in listOf(3.0 / 4.0, 16.0 / 9.0, 20.0 / 9.0)) {
            val fov = CameraOptics.computeAdaptiveVerticalFov(baseFov, aspect, CameraFitMode.COVER)
            assertEquals(refHalfH, tan(Math.toRadians(fov * 0.5)) * aspect, 1e-5)
        }
    }

    @Test
    fun coverClampsInputsButAllowsNarrowVerticalFovOnWideScreens() {
        val extreme = CameraOptics.computeAdaptiveVerticalFov(1.0, 50.0, CameraFitMode.COVER)
        assertEquals(CameraOptics.computeAdaptiveVerticalFov(20.0, 4.0, CameraFitMode.COVER), extreme, 1e-5)
        assertTrue(extreme > 0.0 && extreme < 20.0)
    }

    @Test
    fun backgroundPlaneCoversUltrawideAndPortraitWithoutDistortion() {
        val (gradW, gradH) = CameraOptics.computeBackgroundPlaneSize(
            imageAspect = 0.5f,
            viewportAspect = 21f / 9f,
            verticalFovDeg = 45.0,
            cameraDistance = 3.2f,
            preserveImageAspect = false,
        )
        assertEquals(21f / 9f, gradW / gradH, 1e-3f)

        val (imgW, imgH) = CameraOptics.computeBackgroundPlaneSize(
            imageAspect = 0.75f,
            viewportAspect = 21f / 9f,
            verticalFovDeg = 45.0,
            cameraDistance = 3.2f,
            preserveImageAspect = true,
        )
        assertEquals(0.75f, imgW / imgH, 1e-3f)
        assertTrue(imgW >= gradW - 1e-3f)
        assertTrue(imgH >= gradH - 1e-3f)
    }
}
