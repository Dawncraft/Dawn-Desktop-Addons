package io.github.dawncraft.desktopaddons.wallpaper.scene

import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.google.android.filament.LightManager
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.utils.TextureType
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Float4
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneBackground
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneLighting
import io.github.sceneview.SceneNodeManager
import io.github.sceneview.environment.Environment
import io.github.sceneview.node.ImageNode
import io.github.sceneview.node.LightNode
import io.github.sceneview.node.PlaneNode
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

class BackgroundLayer(
    private val ctx: SceneContext,
    private val scene: Scene,
    private val nodeManager: SceneNodeManager,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentBackground: SceneBackground? = null
    private var currentLighting: SceneLighting? = null
    private var environment: Environment? = null
    private var iblEnvironment: Environment? = null
    private var sunLightNode: LightNode? = null

    private var planeNode: PlaneNode? = null
    private var videoPlane: ExternalSurfacePlane? = null
    private var mediaPlayer: MediaPlayer? = null
    private var videoPrepared = false
    private var paused = false
    private var imageAspect: Float = CameraOptics.REFERENCE_PORTRAIT_ASPECT.toFloat()
    private var preserveAspect: Boolean = true

    private var lastViewportAspect: Float = CameraOptics.REFERENCE_PORTRAIT_ASPECT.toFloat()
    private var lastVerticalFovDeg: Double = 45.0
    private var lastCameraDistance: Float = 3.2f

    fun sync(
        background: SceneBackground,
        lighting: SceneLighting,
        viewportAspect: Float,
        verticalFovDeg: Double,
        cameraDistance: Float,
    ) {
        lastViewportAspect = viewportAspect
        lastVerticalFovDeg = verticalFovDeg
        lastCameraDistance = cameraDistance

        val bgChanged = currentBackground != background
        val lightChanged = currentLighting != lighting
        if (!bgChanged && !lightChanged) {
            updateScale(viewportAspect, verticalFovDeg, cameraDistance)
            return
        }

        if (bgChanged || lightChanged) {
            rebuildEnvironment(background, lighting)
        }
        if (lightChanged || sunLightNode == null) {
            rebuildSunLight(lighting)
        }
        if (bgChanged) {
            rebuildBackgroundPlane(background)
        }
        updateScale(viewportAspect, verticalFovDeg, cameraDistance)
        currentBackground = background
        currentLighting = lighting
    }

    fun updateScale(viewportAspect: Float, verticalFovDeg: Double, cameraDistance: Float) {
        lastViewportAspect = viewportAspect
        lastVerticalFovDeg = verticalFovDeg
        lastCameraDistance = cameraDistance
        val node = planeNode ?: return
        val (w, h) = CameraOptics.computeBackgroundPlaneSize(
            imageAspect = imageAspect,
            viewportAspect = viewportAspect,
            verticalFovDeg = verticalFovDeg,
            cameraDistance = cameraDistance,
            preserveImageAspect = preserveAspect,
        )
        node.scale = Float3(w, h, 1f)
    }

    fun setPaused(pause: Boolean) {
        paused = pause
        val mp = mediaPlayer ?: return
        if (!videoPrepared) return
        try {
            if (pause) {
                if (mp.isPlaying) mp.pause()
            } else {
                if (!mp.isPlaying) mp.start()
            }
        } catch (_: Throwable) {
        }
    }

    fun destroy() {
        clearBackgroundPlane()
        sunLightNode?.let {
            nodeManager.removeNode(it)
            it.destroy()
        }
        sunLightNode = null
        clearEnvironment()
        currentBackground = null
        currentLighting = null
    }

    private fun rebuildEnvironment(background: SceneBackground, lighting: SceneLighting) {
        clearEnvironment()
        if (background is SceneBackground.Panorama) {
            val file = File(background.assetPath)
            if (!background.isAsset && file.isFile && file.extension.lowercase() == "hdr") {
                val hdrEnv = runCatching { ctx.environmentLoader.createHDREnvironment(file = file) }.getOrNull()
                if (hdrEnv != null) {
                    environment = hdrEnv
                    scene.indirectLight = hdrEnv.indirectLight
                    scene.skybox = hdrEnv.skybox
                    return
                }
            }
        }
        val base = runCatching {
            ctx.environmentLoader.createKTX1Environment(iblAssetFile = NEUTRAL_IBL, skyboxAssetFile = null)
        }.getOrNull()
        val indirectLight = base?.indirectLight?.apply {
            intensity = lighting.iblIntensity
        }
        val skyColor = when (background) {
            is SceneBackground.SolidColor -> BitmapLoader.argbToLinearFloat4(background.colorArgb)
            is SceneBackground.Gradient -> BitmapLoader.argbToLinearFloat4(background.bottomColorArgb)
            else -> Float4(0.05f, 0.07f, 0.12f, 1f)
        }
        val skybox = Skybox.Builder()
            .color(skyColor.x, skyColor.y, skyColor.z, 1f)
            .build(ctx.engine)
        val env = Environment(indirectLight = indirectLight, skybox = skybox)
        environment = env
        iblEnvironment = base
        scene.indirectLight = env.indirectLight
        scene.skybox = env.skybox
    }

    private fun clearEnvironment() {
        scene.indirectLight = null
        scene.skybox = null
        environment?.let(ctx.environmentLoader::destroyEnvironment)
        environment = null
        iblEnvironment?.let(ctx.environmentLoader::destroyEnvironment)
        iblEnvironment = null
    }

    private fun rebuildSunLight(lighting: SceneLighting) {
        sunLightNode?.let {
            nodeManager.removeNode(it)
            it.destroy()
        }
        val c = BitmapLoader.argbToLinearFloat4(lighting.sunColorArgb)
        val az = Math.toRadians(lighting.sunAzimuth.toDouble())
        val el = Math.toRadians(lighting.sunElevation.toDouble())
        val dx = (cos(el) * sin(az)).toFloat()
        val dy = (-sin(el)).toFloat()
        val dz = (-cos(el) * cos(az)).toFloat()
        val light = LightNode(
            engine = ctx.engine,
            type = LightManager.Type.DIRECTIONAL,
            apply = {
                color(c.x, c.y, c.z)
                intensity(lighting.sunIntensity)
                direction(dx, dy, dz)
                castShadows(false)
            },
        )
        sunLightNode = light
        nodeManager.addNode(light)
    }

    private fun rebuildBackgroundPlane(background: SceneBackground) {
        clearBackgroundPlane()
        if (background is SceneBackground.Video) {
            buildVideoPlane(background)
            return
        }
        val bitmap = when (background) {
            is SceneBackground.Gradient -> BitmapLoader.createGradient(background.topColorArgb, background.bottomColorArgb)
            is SceneBackground.Image -> BitmapLoader.load(ctx.context, background.assetPath, background.isAsset, maxSize = 1600)
            is SceneBackground.Panorama -> {
                val file = File(background.assetPath)
                if (!background.isAsset && file.extension.lowercase() == "hdr") null
                else BitmapLoader.load(ctx.context, background.assetPath, background.isAsset, maxSize = 1600)
            }
            is SceneBackground.SolidColor -> null
        } ?: return

        preserveAspect = background !is SceneBackground.Gradient
        imageAspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
        val node = ImageNode(
            materialLoader = ctx.materialLoader,
            bitmap = bitmap,
            size = Float3(1f, 1f, 0f),
            center = Float3(0f),
            normal = Float3(0f, 0f, 1f),
            type = TextureType.COLOR,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                culling(false)
            },
        ).apply {
            position = Float3(0f, 0f, CameraOptics.BACKGROUND_PLANE_Z)
            isTouchable = false
            isEditable = false
        }
        planeNode = node
        nodeManager.addNode(node)
    }

    private fun buildVideoPlane(background: SceneBackground.Video) {
        if (background.assetPath.isBlank()) return
        if (!background.isAsset && !File(background.assetPath).isFile) return

        val surfacePlane = ExternalSurfacePlane(
            engine = ctx.engine,
            materialLoader = ctx.materialLoader,
            deferSurfaceRelease = ctx.deferSurfaceRelease,
        )
        surfacePlane.node.position = Float3(0f, 0f, CameraOptics.BACKGROUND_PLANE_Z)
        videoPlane = surfacePlane
        planeNode = surfacePlane.node
        imageAspect = CameraOptics.REFERENCE_PORTRAIT_ASPECT.toFloat()
        preserveAspect = true
        nodeManager.addNode(surfacePlane.node)

        val player = MediaPlayer()
        mediaPlayer = player
        videoPrepared = false
        try {
            if (background.isAsset) {
                ctx.context.assets.openFd(background.assetPath).use { afd ->
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
            } else {
                player.setDataSource(background.assetPath)
            }
            player.isLooping = true
            player.setVolume(0f, 0f)
            player.setSurface(surfacePlane.surface)
            player.setOnVideoSizeChangedListener { _, w, h ->
                if (mediaPlayer === player && w > 0 && h > 0) {
                    surfacePlane.setBufferSize(w, h)
                    mainHandler.post {
                        if (videoPlane === surfacePlane) {
                            imageAspect = w.toFloat() / h
                            updateScale(lastViewportAspect, lastVerticalFovDeg, lastCameraDistance)
                        }
                    }
                }
            }
            player.setOnPreparedListener { mp ->
                if (mediaPlayer !== mp) return@setOnPreparedListener
                videoPrepared = true
                mp.isLooping = true
                if (!paused) {
                    try {
                        mp.start()
                    } catch (_: Throwable) {
                    }
                }
            }
            player.setOnErrorListener { mp, _, _ ->
                videoPrepared = false
                releasePlayer(mp)
                if (mediaPlayer === mp) mediaPlayer = null
                true
            }
            player.prepareAsync()
        } catch (_: Throwable) {
            releasePlayer(player)
            mediaPlayer = null
        }
    }

    private fun clearBackgroundPlane() {
        mediaPlayer?.let { releasePlayer(it) }
        mediaPlayer = null
        videoPrepared = false

        val vPlane = videoPlane
        if (vPlane != null) {
            nodeManager.removeNode(vPlane.node)
            vPlane.destroy(producerAlreadyReleased = true)
            videoPlane = null
            planeNode = null
            return
        }
        planeNode?.let {
            nodeManager.removeNode(it)
            it.destroy()
        }
        planeNode = null
    }

    private fun releasePlayer(mp: MediaPlayer) {
        try { mp.setOnPreparedListener(null) } catch (_: Throwable) {}
        try { mp.setOnVideoSizeChangedListener(null) } catch (_: Throwable) {}
        try { mp.setOnErrorListener(null) } catch (_: Throwable) {}
        try { if (mp.isPlaying) mp.stop() } catch (_: Throwable) {}
        try { mp.setSurface(null) } catch (_: Throwable) {}
        try { mp.release() } catch (_: Throwable) {}
    }

    companion object {
        private const val NEUTRAL_IBL = "environments/neutral/neutral_ibl.ktx"
    }
}
