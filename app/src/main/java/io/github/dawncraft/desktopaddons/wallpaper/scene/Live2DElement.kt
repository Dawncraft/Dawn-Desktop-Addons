package io.github.dawncraft.desktopaddons.wallpaper.scene

import android.os.Handler
import android.os.Looper
import dev.romainguy.kotlin.math.Float3
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import io.github.dawncraft.desktopaddons.wallpaper.live2d.Live2DRenderers
import io.github.dawncraft.desktopaddons.wallpaper.live2d.Live2DSession
import io.github.dawncraft.desktopaddons.wallpaper.script.ScriptCommand

class Live2DElement private constructor(
    ctx: SceneContext,
    initialItem: Live2DItem,
    private val surfacePlane: ExternalSurfacePlane,
    bufferSize: Int,
) : SceneElement<Live2DItem>(initialItem, surfacePlane.node) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val session: Live2DSession
    @Volatile
    private var released = false

    init {
        applyTransform(initialItem.transform)
        surfacePlane.node.isVisible = initialItem.visible
        session = Live2DRenderers.createSession(
            context = ctx.context.applicationContext,
            surface = surfacePlane.surface,
            item = initialItem,
            width = bufferSize,
            height = bufferSize,
            onAspectReady = { aspect ->
                mainHandler.post {
                    if (!released) {
                        surfacePlane.updatePlaneSize(DEFAULT_HEIGHT * aspect, DEFAULT_HEIGHT)
                    }
                }
            },
            onReleased = {
                surfacePlane.notifyProducerReleased()
            },
        )
    }

    override fun sync(newItem: Live2DItem) {
        val prev = item
        super.sync(newItem)
        if (released) return
        if (prev.activeMotionIndex != newItem.activeMotionIndex) {
            session.playMotion(newItem.activeMotionIndex)
        }
        if (prev.activeExpressionIndex != newItem.activeExpressionIndex) {
            session.setExpression(newItem.activeExpressionIndex)
        }
        if (prev.enablePhysics != newItem.enablePhysics) {
            session.setPhysicsEnabled(newItem.enablePhysics)
        }
        if (prev.enableEyeTrack != newItem.enableEyeTrack) {
            session.setEyeTrackEnabled(newItem.enableEyeTrack)
        }
    }

    override fun onPausedChanged(paused: Boolean) {
        if (!released) session.setPaused(paused)
    }

    override fun onSettingsChanged(settings: WallpaperSettings) {
        if (!released) session.setTargetFps(settings.targetFps)
    }

    override fun onPointerLook(nx: Float, ny: Float) {
        if (!released) session.lookAt(nx, ny)
    }

    override fun onPointerReset() {
        if (!released) session.resetLook()
    }

    override fun onTap() {
        if (!released && item.tapRandomMotion) {
            session.playRandomMotion()
        }
    }

    override fun applyCommand(cmd: ScriptCommand) {
        when (cmd) {
            is ScriptCommand.PlayAnimation -> if (!released) session.playMotion(cmd.trackIndex)
            else -> super.applyCommand(cmd)
        }
    }

    override fun worldBoundsCorners(): List<Float3> = planeBoundsCorners(surfacePlane.node)

    override fun destroy() {
        if (released) return
        released = true
        session.release()
        surfacePlane.destroy(producerAlreadyReleased = false)
    }

    companion object {
        private const val DEFAULT_HEIGHT = 2.2f

        fun create(ctx: SceneContext, item: Live2DItem, bufferSize: Int = 1024): Live2DElement {
            val plane = ExternalSurfacePlane(
                engine = ctx.engine,
                materialLoader = ctx.materialLoader,
                deferSurfaceRelease = ctx.deferSurfaceRelease,
                initialSize = Float3(DEFAULT_HEIGHT, DEFAULT_HEIGHT, 0f),
                bufferSize = bufferSize,
                touchable = true,
            )
            return Live2DElement(ctx, item, plane, bufferSize)
        }
    }
}
