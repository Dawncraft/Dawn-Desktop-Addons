package io.github.dawncraft.desktopaddons.wallpaper.scene

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.Matrix as GLMatrix
import com.google.android.filament.Camera
import dev.romainguy.kotlin.math.Float2
import dev.romainguy.kotlin.math.Float3
import io.github.dawncraft.desktopaddons.wallpaper.data.CameraControlMode
import io.github.dawncraft.desktopaddons.wallpaper.data.CameraFitMode
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneCamera
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class CameraPose(
    val eyeX: Double,
    val eyeY: Double,
    val eyeZ: Double,
    val centerX: Double,
    val centerY: Double,
    val centerZ: Double,
) {
    val eyeFloat3: Float3
        get() = Float3(eyeX.toFloat(), eyeY.toFloat(), eyeZ.toFloat())
}

object CameraOptics {
    const val REFERENCE_PORTRAIT_ASPECT = 9.0 / 16.0
    const val BACKGROUND_PLANE_Z = -6.5f

    fun computeAdaptiveVerticalFov(
        baseVerticalFovDeg: Double,
        viewportAspect: Double,
        fitMode: CameraFitMode = CameraFitMode.FIT,
    ): Double {
        val safeFov = baseVerticalFovDeg.coerceIn(20.0, 90.0)
        val ratio = REFERENCE_PORTRAIT_ASPECT / viewportAspect.coerceIn(0.25, 4.0)
        val factor = when (fitMode) {
            CameraFitMode.FIT -> maxOf(1.0, ratio)
            CameraFitMode.COVER -> minOf(1.0, ratio)
        }
        if (factor == 1.0) return safeFov
        val halfFov = Math.toRadians(safeFov * 0.5)
        return Math.toDegrees(atan(tan(halfFov) * factor) * 2.0).coerceAtMost(110.0)
    }

    fun computeBackgroundPlaneSize(
        imageAspect: Float,
        viewportAspect: Float,
        verticalFovDeg: Double,
        cameraDistance: Float,
        preserveImageAspect: Boolean,
    ): Pair<Float, Float> {
        val dist = (cameraDistance - BACKGROUND_PLANE_Z).coerceAtLeast(3f).toDouble()
        val halfH = dist * tan(Math.toRadians(verticalFovDeg * 0.5))
        val needH = (halfH * 2.0 * 1.55).toFloat()
        val needW = needH * viewportAspect.coerceIn(0.25f, 4f)
        if (!preserveImageAspect) return needW to needH
        val imgAspect = imageAspect.coerceIn(0.1f, 10f)
        return if (needW / needH > imgAspect) {
            needW to (needW / imgAspect)
        } else {
            (needH * imgAspect) to needH
        }
    }

    fun computeParallaxPose(
        camera: SceneCamera,
        scrollFactor: Float,
        gyroXFactor: Float,
        gyroYFactor: Float,
    ): CameraPose {
        val scrollRange = camera.scrollRange.coerceIn(0f, 1f)
        val gyroRange = camera.gyroRange.coerceIn(0f, 1f)
        return when (camera.mode) {
            CameraControlMode.FIXED -> computeCameraPose(camera = camera, parallelPan = true)
            CameraControlMode.PAN -> computeCameraPose(
                camera = camera,
                offsetX = scrollFactor * scrollRange,
                offsetY = 0f,
                extraYawDeg = 0f,
                extraPitchDeg = 0f,
                parallelPan = true,
            )
            CameraControlMode.ORBIT -> computeCameraPose(
                camera = camera,
                offsetX = gyroXFactor * gyroRange + scrollFactor * scrollRange,
                offsetY = -gyroYFactor * (gyroRange * 0.7f),
                extraYawDeg = gyroXFactor * (gyroRange * 25f) + scrollFactor * (scrollRange * 25f),
                extraPitchDeg = gyroYFactor * (gyroRange * 20f),
                parallelPan = false,
            )
        }
    }

    fun computeCameraPose(
        camera: SceneCamera,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        extraYawDeg: Float = 0f,
        extraPitchDeg: Float = 0f,
        parallelPan: Boolean = camera.mode == CameraControlMode.PAN,
    ): CameraPose {
        val yawRad = Math.toRadians((camera.yaw + extraYawDeg).toDouble())
        val pitchRad = Math.toRadians((camera.pitch + extraPitchDeg).coerceIn(-75f, 75f).toDouble())
        val dist = camera.distance.coerceIn(1.2f, 12f).toDouble()
        val cosPitch = cos(pitchRad)
        val eyeX = dist * sin(yawRad) * cosPitch + offsetX
        val eyeY = dist * sin(pitchRad) + offsetY
        val eyeZ = dist * cos(yawRad) * cosPitch
        val centerFactor = if (parallelPan) 1.0 else 0.35
        return CameraPose(
            eyeX = eyeX,
            eyeY = eyeY,
            eyeZ = eyeZ,
            centerX = offsetX * centerFactor,
            centerY = offsetY * centerFactor,
            centerZ = 0.0,
        )
    }

    fun buildViewProjectionMatrix(camera: Camera): FloatArray {
        val viewD = DoubleArray(16)
        val projD = DoubleArray(16)
        camera.getViewMatrix(viewD)
        camera.getProjectionMatrix(projD)
        val viewMat = FloatArray(16) { viewD[it].toFloat() }
        val projMat = FloatArray(16) { projD[it].toFloat() }
        val vp = FloatArray(16)
        GLMatrix.multiplyMM(vp, 0, projMat, 0, viewMat, 0)
        return vp
    }

    fun projectPoint(vp: FloatArray, pt: Float3, viewWidth: Float, viewHeight: Float): Float2? {
        val src = floatArrayOf(pt.x, pt.y, pt.z, 1f)
        val dst = FloatArray(4)
        GLMatrix.multiplyMV(dst, 0, vp, 0, src, 0)
        val w = dst[3]
        if (w <= 0.001f) return null
        val px = (dst[0] / w + 1f) * 0.5f * viewWidth
        val py = (1f - dst[1] / w) * 0.5f * viewHeight
        return Float2(px, py)
    }
}

interface CameraStrategy {
    fun setActive(active: Boolean, camera: SceneCamera, settings: WallpaperSettings) {}
    fun onConfigChanged(camera: SceneCamera, settings: WallpaperSettings) {}
    fun onScrollOffset(xOffset: Float) {}
    fun onViewportResized(width: Int, height: Int) {}
    fun onTouchDrag(dxFromDown: Float, viewHeight: Int, camera: SceneCamera) {}
    fun onTouchRelease() {}
    fun consumeOrbitSpinDelta(): Float = 0f
    fun reset(camera: SceneCamera) {}
    fun step(camera: SceneCamera, settings: WallpaperSettings): CameraPose
}

class ParallaxCamera(context: Context) : CameraStrategy, SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private var registered = false
    private var basePitch = Float.NaN
    private var baseRoll = Float.NaN
    private val rotMatrix = FloatArray(9)
    private val orientation = FloatArray(3)

    private var targetGyroX = 0f
    private var targetGyroY = 0f
    private var smoothGyroX = 0f
    private var smoothGyroY = 0f
    private var targetScroll = 0f
    private var smoothScroll = 0f
    private var dragRotY = 0f
    private var targetTouchPanX = 0f
    private var touchPanX = 0f

    override fun setActive(active: Boolean, camera: SceneCamera, settings: WallpaperSettings) {
        setGyroActive(active && settings.gyroParallax && camera.mode == CameraControlMode.ORBIT)
    }

    override fun onConfigChanged(camera: SceneCamera, settings: WallpaperSettings) {
        if (registered && (!settings.gyroParallax || camera.mode != CameraControlMode.ORBIT)) {
            setGyroActive(false)
        }
    }

    override fun onScrollOffset(xOffset: Float) {
        targetScroll = (xOffset.coerceIn(0f, 1f) - 0.5f) * 2f
    }

    override fun onTouchDrag(dxFromDown: Float, viewHeight: Int, camera: SceneCamera) {
        when (camera.mode) {
            CameraControlMode.ORBIT -> dragRotY = (dxFromDown * 0.25f).coerceIn(-60f, 60f)
            CameraControlMode.PAN -> {
                val range = camera.scrollRange.coerceIn(0f, 1f)
                val scale = (range * 1.5f) / viewHeight.coerceAtLeast(1)
                targetTouchPanX = (-dxFromDown * scale).coerceIn(-range, range)
            }
            CameraControlMode.FIXED -> Unit
        }
    }

    override fun onTouchRelease() {
        targetTouchPanX = 0f
    }

    override fun consumeOrbitSpinDelta(): Float {
        dragRotY *= 0.94f
        return if (abs(dragRotY) > 0.05f) dragRotY * 0.06f else 0f
    }

    override fun reset(camera: SceneCamera) {
        dragRotY = 0f
        targetTouchPanX = 0f
        touchPanX = 0f
    }

    override fun step(camera: SceneCamera, settings: WallpaperSettings): CameraPose {
        touchPanX += (targetTouchPanX - touchPanX) * 0.16f
        val basePose = if (camera.mode == CameraControlMode.FIXED) {
            CameraOptics.computeCameraPose(camera = camera, parallelPan = true)
        } else {
            val useGyro = camera.mode == CameraControlMode.ORBIT && settings.gyroParallax
            val gX = if (useGyro) targetGyroX * settings.gyroStrength else 0f
            val gY = if (useGyro) targetGyroY * settings.gyroStrength else 0f
            val sX = if (settings.scrollParallax) targetScroll * settings.scrollStrength else 0f

            smoothGyroX += (gX - smoothGyroX) * 0.12f
            smoothGyroY += (gY - smoothGyroY) * 0.12f
            smoothScroll += (sX - smoothScroll) * 0.14f
            CameraOptics.computeParallaxPose(camera, smoothScroll, smoothGyroX, smoothGyroY)
        }
        return if (camera.mode == CameraControlMode.PAN) {
            basePose.copy(
                eyeX = basePose.eyeX + touchPanX,
                centerX = basePose.centerX + touchPanX,
            )
        } else {
            basePose
        }
    }

    private fun setGyroActive(active: Boolean) {
        if (active == registered) return
        val sm = sensorManager ?: return
        val sensor = rotationSensor ?: return
        if (active) {
            basePitch = Float.NaN
            baseRoll = Float.NaN
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            registered = true
        } else {
            sm.unregisterListener(this)
            registered = false
            targetGyroX = 0f
            targetGyroY = 0f
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
        SensorManager.getOrientation(rotMatrix, orientation)
        val pitch = orientation[1]
        val roll = orientation[2]
        if (basePitch.isNaN()) {
            basePitch = pitch
            baseRoll = roll
        }
        val rawRoll = atan2(sin((roll - baseRoll).toDouble()), cos((roll - baseRoll).toDouble())).toFloat()
        val rawPitch = atan2(sin((pitch - basePitch).toDouble()), cos((pitch - basePitch).toDouble())).toFloat()
        val dRoll = rawRoll.coerceIn(-0.45f, 0.45f)
        val dPitch = rawPitch.coerceIn(-0.45f, 0.45f)
        baseRoll += rawRoll * 0.004f
        basePitch += rawPitch * 0.004f
        targetGyroX = dRoll / 0.45f
        targetGyroY = dPitch / 0.45f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

class EditorOrbitCamera(initialCamera: SceneCamera) : CameraStrategy {
    private var yawRad = Math.toRadians(initialCamera.yaw.toDouble()).toFloat()
    private var pitchRad = Math.toRadians(initialCamera.pitch.coerceIn(-75f, 75f).toDouble()).toFloat()
    private var distance = initialCamera.distance.coerceIn(1.4f, 10f)
    private var target = Float3(0f)
    private var viewportH = 1000
    private var lastConfig = initialCamera

    override fun onViewportResized(width: Int, height: Int) {
        if (height > 0) viewportH = height
    }

    override fun onConfigChanged(camera: SceneCamera, settings: WallpaperSettings) {
        if (camera.distance != lastConfig.distance ||
            camera.yaw != lastConfig.yaw ||
            camera.pitch != lastConfig.pitch ||
            camera.mode != lastConfig.mode
        ) {
            reset(camera)
        }
        lastConfig = camera
    }

    override fun reset(camera: SceneCamera) {
        yawRad = Math.toRadians(camera.yaw.toDouble()).toFloat()
        pitchRad = Math.toRadians(camera.pitch.coerceIn(-75f, 75f).toDouble()).toFloat()
        distance = camera.distance.coerceIn(1.4f, 10f)
        target = Float3(0f)
        lastConfig = camera
    }

    fun drag(dx: Float, dy: Float, panGesture: Boolean, mode: CameraControlMode) {
        if (mode == CameraControlMode.FIXED) return
        val h = viewportH.coerceAtLeast(1)
        when {
            mode == CameraControlMode.PAN -> {
                val scale = distance / h
                target = Float3((target.x - dx * scale).coerceIn(-1.6f, 1.6f), 0f, 0f)
            }
            panGesture -> {
                val scale = distance / h
                val right = Float3(cos(yawRad), 0f, -sin(yawRad))
                val next = target + right * (-dx * scale) + Float3(0f, dy * scale, 0f)
                target = Float3(
                    next.x.coerceIn(-1.6f, 1.6f),
                    next.y.coerceIn(-1.6f, 1.6f),
                    next.z.coerceIn(-1.6f, 1.6f),
                )
            }
            else -> {
                val sens = 3.2f / h
                yawRad = (yawRad - dx * sens).coerceIn(-1.25f, 1.25f)
                pitchRad = (pitchRad + dy * sens).coerceIn(-1.15f, 1.15f)
            }
        }
    }

    fun zoom(zoomFactor: Float, mode: CameraControlMode) {
        if (mode == CameraControlMode.FIXED || zoomFactor <= 0.01f) return
        distance = (distance / zoomFactor).coerceIn(1.4f, 10f)
    }

    override fun step(camera: SceneCamera, settings: WallpaperSettings): CameraPose {
        val cosP = cos(pitchRad)
        val eyeX = target.x + distance * sin(yawRad) * cosP
        val eyeY = target.y + distance * sin(pitchRad)
        val eyeZ = target.z + distance * cos(yawRad) * cosP
        return CameraPose(
            eyeX = eyeX.toDouble(),
            eyeY = eyeY.toDouble(),
            eyeZ = eyeZ.toDouble(),
            centerX = target.x.toDouble(),
            centerY = target.y.toDouble(),
            centerZ = target.z.toDouble(),
        )
    }
}
