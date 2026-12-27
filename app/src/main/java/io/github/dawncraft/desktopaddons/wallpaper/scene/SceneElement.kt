package io.github.dawncraft.desktopaddons.wallpaper.scene

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.view.Surface
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Stream
import com.google.android.filament.Texture
import com.google.android.filament.android.StreamHelper
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Float4
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Model3DItem
import io.github.dawncraft.desktopaddons.wallpaper.data.PlaneImageItem
import io.github.dawncraft.desktopaddons.wallpaper.data.SceneItem
import io.github.dawncraft.desktopaddons.wallpaper.data.Transform3D
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import io.github.dawncraft.desktopaddons.wallpaper.script.ScriptCommand
import io.github.sceneview.EngineDestroyQueue
import io.github.sceneview.loaders.EnvironmentLoader
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.node.Node
import io.github.sceneview.node.PlaneNode
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.pow

class SceneContext(
    val context: Context,
    val engine: Engine,
    val modelLoader: ModelLoader,
    val materialLoader: MaterialLoader,
    val environmentLoader: EnvironmentLoader,
    val deferSurfaceRelease: (() -> Unit) -> Unit,
)

class ExternalSurfacePlane(
    private val engine: Engine,
    private val materialLoader: MaterialLoader,
    private val deferSurfaceRelease: (() -> Unit) -> Unit,
    initialSize: Float3 = Float3(1f, 1f, 0f),
    bufferSize: Int = 0,
    touchable: Boolean = false,
) {
    val surfaceTexture: SurfaceTexture = SurfaceTexture(0).apply {
        detachFromGLContext()
        if (bufferSize > 0) setDefaultBufferSize(bufferSize, bufferSize)
    }
    val surface: Surface = Surface(surfaceTexture)
    private val stream: Stream = StreamHelper.setStreamSource(Stream.Builder(), surfaceTexture).build(engine)
    private val texture: Texture = Texture.Builder()
        .sampler(Texture.Sampler.SAMPLER_EXTERNAL)
        .format(Texture.InternalFormat.RGBA8)
        .build(engine)
        .apply { setExternalStream(engine, stream) }

    private val viewMaterial: MaterialInstance =
        materialLoader.createViewInstance(texture, unlit = true, invertFrontFaceWinding = false)

    val node: PlaneNode = PlaneNode(
        engine = engine,
        size = initialSize,
        center = Float3(0f),
        normal = Float3(0f, 0f, 1f),
        builderApply = {
            castShadows(false)
            receiveShadows(false)
            culling(false)
        },
    ).apply {
        materialInstance = viewMaterial
        isTouchable = touchable
        isEditable = false
    }

    private val destroyed = AtomicBoolean(false)
    private val producerReleased = AtomicBoolean(false)
    private val filamentFencePassed = AtomicBoolean(false)
    private val surfaceReleased = AtomicBoolean(false)

    fun setBufferSize(width: Int, height: Int) {
        if (destroyed.get() || width <= 0 || height <= 0) return
        try {
            surfaceTexture.setDefaultBufferSize(width, height)
        } catch (_: Throwable) {
        }
    }

    fun updatePlaneSize(width: Float, height: Float) {
        if (destroyed.get() || node.isDestroyed) return
        node.updateGeometry(
            size = Float3(width, height, 0f),
            center = Float3(0f),
            normal = Float3(0f, 0f, 1f),
        )
    }

    fun notifyProducerReleased() {
        producerReleased.set(true)
        tryReleaseSurface()
    }

    fun destroy(producerAlreadyReleased: Boolean = true) {
        if (!destroyed.compareAndSet(false, true)) return
        if (producerAlreadyReleased) producerReleased.set(true)
        node.destroy()
        try {
            materialLoader.destroyMaterialInstance(viewMaterial)
        } catch (_: Throwable) {
        }
        EngineDestroyQueue.of(engine).apply {
            enqueueTexture(texture)
            enqueueStream(stream)
        }
        deferSurfaceRelease {
            filamentFencePassed.set(true)
            tryReleaseSurface()
        }
    }

    private fun tryReleaseSurface() {
        if (!producerReleased.get() || !filamentFencePassed.get()) return
        if (!surfaceReleased.compareAndSet(false, true)) return
        try {
            surface.release()
        } catch (_: Throwable) {
        }
        try {
            surfaceTexture.release()
        } catch (_: Throwable) {
        }
    }
}

abstract class SceneElement<T : SceneItem>(
    initialItem: T,
    val node: Node,
) {
    var item: T = initialItem
        protected set

    init {
        node.name = initialItem.id
        node.isTouchable = true
        node.isEditable = false
    }

    @Suppress("UNCHECKED_CAST")
    fun syncAny(newItem: SceneItem) {
        sync(newItem as T)
    }

    open fun sync(newItem: T) {
        item = newItem
        applyTransform(newItem.transform)
        node.isVisible = newItem.visible
    }

    open fun applyTransform(transform: Transform3D) {
        node.position = Float3(transform.x, transform.y, transform.z)
        node.rotation = Float3(transform.rotX, transform.rotY, transform.rotZ)
        applyScale(transform.scale.coerceIn(0.1f, 5f))
    }

    open fun applyScale(scale: Float) {
        node.scale = Float3(scale, scale, scale)
    }

    open fun onFrame(
        frameTimeNanos: Long,
        dtSec: Float,
        eyePos: Float3,
        allowIdleMotion: Boolean,
        orbitDragDelta: Float,
    ) {}

    open fun onPausedChanged(paused: Boolean) {}
    open fun onSettingsChanged(settings: WallpaperSettings) {}
    open fun onPointerLook(nx: Float, ny: Float) {}
    open fun onPointerReset() {}
    open fun onTap() {}

    open fun applyCommand(cmd: ScriptCommand) {
        when (cmd) {
            is ScriptCommand.SetItemPosition -> node.position = Float3(cmd.x, cmd.y, cmd.z)
            is ScriptCommand.SetItemRotation -> node.rotation = Float3(cmd.rx, cmd.ry, cmd.rz)
            is ScriptCommand.SetItemScale -> applyScale(cmd.scale.coerceIn(0.0001f, 6f))
            is ScriptCommand.SetItemVisible -> node.isVisible = cmd.visible
            else -> Unit
        }
    }

    abstract fun worldBoundsCorners(): List<Float3>

    open fun destroy() {
        node.destroy()
    }

    protected fun planeBoundsCorners(plane: PlaneNode): List<Float3> {
        val hx = plane.geometry.size.x * 0.5f
        val hy = plane.geometry.size.y * 0.5f
        val wt = plane.worldTransform
        return buildList(4) {
            for (sx in -1..1 step 2) {
                for (sy in -1..1 step 2) {
                    val p = wt * Float4(sx * hx, sy * hy, 0f, 1f)
                    add(Float3(p.x, p.y, p.z))
                }
            }
        }
    }

    companion object {
        fun contentKeyOf(item: SceneItem): String = when (item) {
            is Model3DItem -> "model:${item.assetPath}:${item.isAsset}"
            is Live2DItem -> "live2d:${item.assetDir}:${item.mocFile}:${item.isAsset}"
            is PlaneImageItem -> "sprite:${item.assetPath}:${item.isAsset}"
        }

        fun normalizeAngle(deg: Float): Float = ((deg + 180f) % 360f + 360f) % 360f - 180f
    }
}

object SceneElementFactory {
    fun create(ctx: SceneContext, item: SceneItem): SceneElement<*>? = when (item) {
        is Model3DItem -> ModelElement.create(ctx, item)
        is PlaneImageItem -> SpriteElement.create(ctx, item)
        is Live2DItem -> Live2DElement.create(ctx, item)
    }
}

internal object BitmapLoader {
    fun load(context: Context, path: String, isAsset: Boolean, maxSize: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(context, path, isAsset)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > maxSize) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        openStream(context, path, isAsset)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()

    fun createGradient(topArgb: Long, bottomArgb: Long): Bitmap {
        val bitmap = Bitmap.createBitmap(64, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                bitmap.height.toFloat(),
                topArgb.toInt(),
                bottomArgb.toInt(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
        return bitmap
    }

    fun argbToLinearFloat4(argb: Long): Float4 {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return Float4(srgbToLinear(r), srgbToLinear(g), srgbToLinear(b), 1f)
    }

    private fun openStream(context: Context, path: String, isAsset: Boolean) =
        if (isAsset) context.assets.open(path) else File(path).takeIf { it.isFile }?.inputStream()

    private fun srgbToLinear(c: Float): Float =
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055) / 1.055).pow(2.4).toFloat()
}
