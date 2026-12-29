package io.github.dawncraft.desktopaddons.wallpaper.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WallpaperScene(
    val id: String,
    val name: String,
    val isPreset: Boolean = false,
    val thumbnailPath: String? = null,
    val updatedAt: Long = 0L,
    val background: SceneBackground = SceneBackground.SolidColor(),
    val lighting: SceneLighting = SceneLighting(),
    val camera: SceneCamera = SceneCamera(),
    val items: List<SceneItem> = emptyList(),
    val script: String = "",
)

@Serializable
sealed interface SceneBackground {
    @Serializable
    @SerialName("solid")
    data class SolidColor(
        val colorArgb: Long = 0xFF101624L,
    ) : SceneBackground

    @Serializable
    @SerialName("gradient")
    data class Gradient(
        val topColorArgb: Long = 0xFF1A2238L,
        val bottomColorArgb: Long = 0xFF0B101CL,
    ) : SceneBackground

    @Serializable
    @SerialName("image")
    data class Image(
        val assetPath: String,
        val isAsset: Boolean = false,
    ) : SceneBackground

    @Serializable
    @SerialName("panorama")
    data class Panorama(
        val assetPath: String,
        val isAsset: Boolean = false,
    ) : SceneBackground

    @Serializable
    @SerialName("video")
    data class Video(
        val assetPath: String,
        val isAsset: Boolean = false,
    ) : SceneBackground
}

@Serializable
data class SceneLighting(
    val iblIntensity: Float = 26_000f,
    val sunIntensity: Float = 90_000f,
    val sunColorArgb: Long = 0xFFFFF6EBL,
    val sunAzimuth: Float = -35f,
    val sunElevation: Float = 45f,
)

@Serializable
enum class CameraControlMode {
    FIXED,
    PAN,
    ORBIT,
}

@Serializable
enum class CameraFitMode {
    FIT,
    COVER,
}

@Serializable
data class SceneCamera(
    val distance: Float = 3.8f,
    val yaw: Float = 0f,
    val pitch: Float = 0f,
    val fov: Float = 45f,
    val mode: CameraControlMode = CameraControlMode.ORBIT,
    val scrollRange: Float = 0.20f,
    val gyroRange: Float = 0.18f,
    val fitMode: CameraFitMode = CameraFitMode.FIT,
)

@Serializable
data class Transform3D(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scale: Float = 1f,
)

@Serializable
sealed interface SceneItem {
    val id: String
    val name: String
    val visible: Boolean
    val transform: Transform3D

    fun withTransform(transform: Transform3D): SceneItem
    fun withVisible(visible: Boolean): SceneItem
    fun withName(name: String): SceneItem
}

@Serializable
@SerialName("model_3d")
data class Model3DItem(
    override val id: String,
    override val name: String,
    override val visible: Boolean = true,
    override val transform: Transform3D = Transform3D(),
    val assetPath: String = "",
    val isAsset: Boolean = false,
    val animationIndex: Int = 0,
    val autoAnimate: Boolean = true,
    val autoRotateSpeed: Float = 24f,
) : SceneItem {
    override fun withTransform(transform: Transform3D) = copy(transform = transform)
    override fun withVisible(visible: Boolean) = copy(visible = visible)
    override fun withName(name: String) = copy(name = name)
}

@Serializable
@SerialName("live2d")
data class Live2DItem(
    override val id: String,
    override val name: String,
    override val visible: Boolean = true,
    override val transform: Transform3D = Transform3D(),
    val assetDir: String,
    val isAsset: Boolean = true,
    val mocFile: String,
    val textureFiles: List<String>,
    val motionFiles: List<String> = emptyList(),
    val expressionFiles: List<String> = emptyList(),
    val physicsFile: String? = null,
    val poseFile: String? = null,
    val modelJsonFile: String? = null,
    val cubismVersion: Int = 2,
    val activeMotionIndex: Int = 0,
    val activeExpressionIndex: Int = -1,
    val enablePhysics: Boolean = true,
    val enableEyeTrack: Boolean = true,
    val tapRandomMotion: Boolean = true,
) : SceneItem {
    val isCubism5: Boolean
        get() = cubismVersion >= 3 || mocFile.endsWith(".moc3", ignoreCase = true)

    override fun withTransform(transform: Transform3D) = copy(transform = transform)
    override fun withVisible(visible: Boolean) = copy(visible = visible)
    override fun withName(name: String) = copy(name = name)
}

@Serializable
@SerialName("plane_image")
data class PlaneImageItem(
    override val id: String,
    override val name: String,
    override val visible: Boolean = true,
    override val transform: Transform3D = Transform3D(),
    val assetPath: String,
    val isAsset: Boolean = false,
    val width: Float = 1.6f,
    val billboard: Boolean = false,
    val opacity: Float = 1f,
) : SceneItem {
    override fun withTransform(transform: Transform3D) = copy(transform = transform)
    override fun withVisible(visible: Boolean) = copy(visible = visible)
    override fun withName(name: String) = copy(name = name)
}

@Serializable
enum class AssetKind {
    MODEL_3D,
    LIVE2D,
    IMAGE_2D,
    VIDEO,
}

@Serializable
data class Live2DPackageMeta(
    val mocFile: String,
    val textureFiles: List<String>,
    val motionFiles: List<String> = emptyList(),
    val expressionFiles: List<String> = emptyList(),
    val physicsFile: String? = null,
    val poseFile: String? = null,
    val modelJsonFile: String? = null,
    val cubismVersion: Int = 2,
)

@Serializable
data class ImportedAsset(
    val id: String,
    val name: String,
    val kind: AssetKind,
    val path: String,
    val previewPath: String? = null,
    val live2dMeta: Live2DPackageMeta? = null,
    val createdAt: Long = 0L,
)

@Serializable
data class WallpaperSettings(
    val touchInteractive: Boolean = true,
    val gyroParallax: Boolean = true,
    val gyroStrength: Float = 0.5f,
    val scrollParallax: Boolean = true,
    val scrollStrength: Float = 0.5f,
    val targetFps: Int = 30,
)
