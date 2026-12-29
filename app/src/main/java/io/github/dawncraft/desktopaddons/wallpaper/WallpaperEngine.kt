package io.github.dawncraft.desktopaddons.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import androidx.core.util.tryWrite
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.PixelBufferDescriptor
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import io.github.dawncraft.desktopaddons.wallpaper.data.CameraControlMode
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperAssetImporter
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import io.github.dawncraft.desktopaddons.wallpaper.scene.BackgroundLayer
import io.github.dawncraft.desktopaddons.wallpaper.scene.CameraOptics
import io.github.dawncraft.desktopaddons.wallpaper.scene.CameraStrategy
import io.github.dawncraft.desktopaddons.wallpaper.scene.ParallaxCamera
import io.github.dawncraft.desktopaddons.wallpaper.scene.SceneContext
import io.github.dawncraft.desktopaddons.wallpaper.scene.SceneElement
import io.github.dawncraft.desktopaddons.wallpaper.scene.SceneElementFactory
import io.github.dawncraft.desktopaddons.wallpaper.script.WallpaperScriptHost
import io.github.dawncraft.desktopaddons.wallpaper.script.WallpaperScriptStatus
import io.github.sceneview.EngineDestroyQueue
import io.github.sceneview.SceneNodeManager
import io.github.sceneview.collision.CollisionSystem
import io.github.sceneview.createView
import io.github.sceneview.loaders.EnvironmentLoader
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.node.Node
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.ByteBuffer
import kotlin.math.abs

class WallpaperEngine(
    private val context: Context,
    initialStrategy: CameraStrategy = ParallaxCamera(context),
) {
    val engine: Engine = Engine.create()
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = createView(engine)
    private val cameraEntity: Int = EntityManager.get().create()
    val camera: Camera = engine.createCamera(cameraEntity)

    private val modelLoader = ModelLoader(engine, context)
    val materialLoader = MaterialLoader(engine, context)
    private val environmentLoader = EnvironmentLoader(engine, context)
    private val collisionSystem = CollisionSystem(view)
    val nodeManager = SceneNodeManager(scene, collisionSystem)

    private val deferredReleases = DeferredSurfaceReleaser()
    private val sceneContext = SceneContext(
        context = context,
        engine = engine,
        modelLoader = modelLoader,
        materialLoader = materialLoader,
        environmentLoader = environmentLoader,
        deferSurfaceRelease = deferredReleases::enqueue,
    )
    private val backgroundLayer = BackgroundLayer(sceneContext, scene, nodeManager)
    private val elements = LinkedHashMap<String, SceneElement<*>>()
    private val elementKeys = HashMap<String, String>()
    private var scriptHost: WallpaperScriptHost? = null

    private val _scriptStatus = MutableStateFlow(WallpaperScriptStatus())
    val scriptStatus: StateFlow<WallpaperScriptStatus> = _scriptStatus.asStateFlow()

    var cameraStrategy: CameraStrategy = initialStrategy
        private set

    var activeScene: WallpaperScene? = null
        private set

    var settings: WallpaperSettings = WallpaperSettings()
        private set

    var viewportWidth: Int = 1
        private set

    var viewportHeight: Int = 1
        private set

    var draggingItemId: String? = null
    var onFrameRendered: ((Camera, Int, Int) -> Unit)? = null

    private var swapChain: SwapChain? = null
    private var isRunning = false
    private var destroyed = false
    private var lastFrameNanos = 0L
    private var lastRenderNanos = 0L

    private var touchDownX = 0f
    private var touchDownY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    val scriptHandlesTouch: Boolean
        get() = scriptHost?.handlesTouch == true

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning) return
            Choreographer.getInstance().postFrameCallback(this)
            val minIntervalNanos = 1_000_000_000L / settings.targetFps.coerceIn(15, 60)
            if (lastRenderNanos != 0L && frameTimeNanos - lastRenderNanos < minIntervalNanos - 2_000_000L) {
                return
            }
            renderFrame(frameTimeNanos)
            lastRenderNanos = frameTimeNanos
        }
    }

    init {
        renderer.clearOptions = Renderer.ClearOptions().apply {
            clear = true
        }
        view.scene = scene
        view.camera = camera
    }

    fun attachSurface(surface: Surface) {
        detachSurface()
        if (surface.isValid) {
            swapChain = engine.createSwapChain(surface)
        }
    }

    fun detachSurface() {
        swapChain?.let {
            engine.destroySwapChain(it)
            swapChain = null
        }
    }

    fun resize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        viewportWidth = width
        viewportHeight = height
        view.viewport = Viewport(0, 0, width, height)
        cameraStrategy.onViewportResized(width, height)
        applyCameraProjection()
    }

    fun setCameraStrategy(strategy: CameraStrategy) {
        if (cameraStrategy === strategy) return
        activeScene?.let { cameraStrategy.setActive(false, it.camera, settings) }
        cameraStrategy = strategy
        if (viewportWidth > 1 && viewportHeight > 1) {
            strategy.onViewportResized(viewportWidth, viewportHeight)
        }
        activeScene?.let { strategy.setActive(isRunning, it.camera, settings) }
    }

    fun setSettings(newSettings: WallpaperSettings) {
        if (settings == newSettings) return
        settings = newSettings
        elements.values.forEach { it.onSettingsChanged(newSettings) }
        activeScene?.let {
            cameraStrategy.onConfigChanged(it.camera, newSettings)
            cameraStrategy.setActive(isRunning, it.camera, newSettings)
        }
    }

    fun setScene(newScene: WallpaperScene) {
        val oldScene = activeScene
        if (oldScene == newScene) return
        activeScene = newScene

        val cameraChanged = oldScene?.camera != newScene.camera
        if (cameraChanged || oldScene.background != newScene.background || oldScene.lighting != newScene.lighting) {
            applyCameraProjection()
        }
        backgroundLayer.setPaused(!isRunning)

        if (cameraChanged) {
            cameraStrategy.onConfigChanged(newScene.camera, settings)
            cameraStrategy.setActive(isRunning, newScene.camera, settings)
        }

        syncElements(newScene)

        val scriptChanged = oldScene == null || oldScene.script != newScene.script
        if (scriptChanged) {
            val hadScript = oldScene?.script?.isNotBlank() == true
            scriptHost?.close()
            scriptHost = null
            _scriptStatus.value = WallpaperScriptStatus()
            if (hadScript) {
                newScene.items.forEach { item -> elements[item.id]?.syncAny(item) }
            }
            if (newScene.script.isNotBlank()) {
                scriptHost = WallpaperScriptHost(newScene.script) { status ->
                    _scriptStatus.value = status
                }.apply {
                    setPaused(!isRunning)
                }
            }
        }
    }

    fun start() {
        if (isRunning || destroyed) return
        isRunning = true
        lastFrameNanos = System.nanoTime()
        lastRenderNanos = 0L
        activeScene?.let { cameraStrategy.setActive(true, it.camera, settings) }
        backgroundLayer.setPaused(false)
        scriptHost?.setPaused(false)
        elements.values.forEach {
            it.onSettingsChanged(settings)
            it.onPausedChanged(false)
        }
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stop() {
        isRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        activeScene?.let { cameraStrategy.setActive(false, it.camera, settings) }
        backgroundLayer.setPaused(true)
        scriptHost?.setPaused(true)
        elements.values.forEach { it.onPausedChanged(true) }
    }

    fun onOffsetsChanged(xOffset: Float) {
        cameraStrategy.onScrollOffset(xOffset)
        scriptHost?.dispatchScroll(xOffset)
    }

    fun onTouchEvent(event: MotionEvent, enforceInteractiveSetting: Boolean = true) {
        if (enforceInteractiveSetting && !settings.touchInteractive) return
        val curScene = activeScene ?: return
        val w = viewportWidth.coerceAtLeast(1)
        val h = viewportHeight.coerceAtLeast(1)
        val nx = (event.x / w) * 2f - 1f
        val ny = -(event.y / h) * 2f + 1f
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.x
                touchDownY = event.y
                lastTouchX = event.x
                lastTouchY = event.y
                scriptHost?.dispatchTouch("down", nx, ny, 0f, 0f)
                elements.values.forEach { it.onPointerLook(nx, ny) }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - touchDownX
                val stepDx = (event.x - lastTouchX) / w
                val stepDy = -(event.y - lastTouchY) / h
                lastTouchX = event.x
                lastTouchY = event.y
                scriptHost?.dispatchTouch("move", nx, ny, stepDx, stepDy)
                if (!scriptHandlesTouch) {
                    cameraStrategy.onTouchDrag(dx, h, curScene.camera)
                }
                elements.values.forEach { it.onPointerLook(nx, ny) }
            }
            MotionEvent.ACTION_UP -> {
                scriptHost?.dispatchTouch("up", nx, ny, 0f, 0f)
                val moved = abs(event.x - touchDownX) + abs(event.y - touchDownY)
                if (moved < 24f) {
                    val hitId = hitTestItem(event.x, event.y)
                    if (hitId != null) {
                        elements[hitId]?.onTap()
                    } else {
                        elements.values.forEach { it.onTap() }
                    }
                }
                cameraStrategy.onTouchRelease()
                elements.values.forEach { it.onPointerReset() }
            }
            MotionEvent.ACTION_CANCEL -> {
                scriptHost?.dispatchTouch("cancel", nx, ny, 0f, 0f)
                cameraStrategy.onTouchRelease()
                elements.values.forEach { it.onPointerReset() }
            }
        }
    }

    fun hitTestItem(x: Float, y: Float): String? {
        val hits = collisionSystem.hitTest(x, y)
        for (hit in hits) {
            var cur: Node? = hit.node
            while (cur != null) {
                val n = cur.name
                if (n != null && elements.containsKey(n)) return n
                cur = cur.parent
            }
        }
        val curScene = activeScene ?: return null
        if (viewportWidth <= 1 || viewportHeight <= 1) return null
        val sorted = curScene.items.filter { it.visible }.sortedByDescending { it.transform.z }
        for (item in sorted) {
            val rect = projectItemBounds(item.id) ?: continue
            rect.inset(-16f, -16f)
            if (rect.contains(x, y)) return item.id
        }
        return null
    }

    fun projectItemBounds(itemId: String): RectF? {
        if (viewportWidth <= 1 || viewportHeight <= 1) return null
        val element = elements[itemId] ?: return null
        if (!element.node.isVisible) return null
        val corners = element.worldBoundsCorners()
        val vp = CameraOptics.buildViewProjectionMatrix(camera)
        val w = viewportWidth.toFloat()
        val h = viewportHeight.toFloat()

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (pt in corners) {
            val projected = CameraOptics.projectPoint(vp, pt, w, h) ?: continue
            if (projected.x < minX) minX = projected.x
            if (projected.y < minY) minY = projected.y
            if (projected.x > maxX) maxX = projected.x
            if (projected.y > maxY) maxY = projected.y
        }
        if (!minX.isFinite() || !maxX.isFinite() || maxX - minX < 4f || maxY - minY < 4f) return null
        val pad = 10f
        return RectF(
            minX.coerceIn(pad, w - pad),
            minY.coerceIn(pad, h - pad),
            maxX.coerceIn(pad, w - pad),
            maxY.coerceIn(pad, h - pad),
        )
    }

    suspend fun captureThumbnail(sceneId: String, excludedNode: Node): String? {
        if (viewportWidth <= 1 || viewportHeight <= 1) return null
        val width = 480
        val height = (width * viewportHeight.toFloat() / viewportWidth).toInt().coerceIn(240, 960)
        val pixels = ByteBuffer.allocateDirect(width * height * 4)
        val ready = CompletableDeferred<Unit>()
        val buffer = PixelBufferDescriptor(pixels, Texture.Format.RGBA, Texture.Type.UBYTE)
        buffer.setCallback(Handler(Looper.getMainLooper())) { ready.complete(Unit) }
        withTimeoutOrNull(1500L) {
            while (isRunning && swapChain != null) {
                val rendered = runCatching { renderThumbnail(width, height, excludedNode, buffer) }.getOrNull() ?: break
                if (rendered) return@withTimeoutOrNull ready.await()
                awaitFrame()
            }
            null
        } ?: return null

        return withContext(Dispatchers.IO) {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            runCatching {
                bitmap.copyPixelsFromBuffer(pixels)
                val outFile = WallpaperAssetImporter.thumbnailFile(context, sceneId)
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                AtomicFile(outFile).tryWrite { check(bitmap.compress(format, 85, it)) }
                outFile.absolutePath
            }.getOrNull().also {
                bitmap.recycle()
            }
        }
    }

    private fun renderThumbnail(width: Int, height: Int, excludedNode: Node, buffer: PixelBufferDescriptor): Boolean {
        if (!renderer.shouldRenderFrame()) return false
        val target = engine.createSwapChain(width, height, SwapChain.CONFIG_READABLE)
        val viewport = view.viewport
        val visible = excludedNode.isVisible
        try {
            if (!renderer.beginFrame(target)) return false
            try {
                excludedNode.isVisible = false
                view.viewport = Viewport(0, 0, width, height)
                renderer.render(view)
                renderer.readPixels(0, 0, width, height, buffer)
            } finally {
                renderer.endFrame()
            }
            return true
        } finally {
            view.viewport = viewport
            excludedNode.isVisible = visible
            engine.destroySwapChain(target)
        }
    }

    private fun currentAspect(): Double =
        (viewportWidth.toDouble() / viewportHeight.coerceAtLeast(1).toDouble())
            .takeIf { viewportWidth > 1 && viewportHeight > 1 }
            ?: CameraOptics.REFERENCE_PORTRAIT_ASPECT

    private fun applyCameraProjection() {
        val curScene = activeScene ?: return
        val config = curScene.camera
        val aspect = currentAspect()
        val vFov = CameraOptics.computeAdaptiveVerticalFov(config.fov.toDouble(), aspect, config.fitMode)
        camera.setProjection(vFov, aspect, 0.1, 100.0, Camera.Fov.VERTICAL)
        backgroundLayer.sync(
            background = curScene.background,
            lighting = curScene.lighting,
            viewportAspect = aspect.toFloat(),
            verticalFovDeg = vFov,
            cameraDistance = config.distance,
        )
    }

    private fun syncElements(newScene: WallpaperScene) {
        val nextIds = newScene.items.mapTo(HashSet()) { it.id }
        val toRemove = elements.keys.filter { it !in nextIds }
        for (id in toRemove) {
            elements.remove(id)?.let { elem ->
                nodeManager.removeNode(elem.node)
                elem.destroy()
            }
            elementKeys.remove(id)
        }

        for (item in newScene.items) {
            val contentKey = SceneElement.contentKeyOf(item)
            val existing = elements[item.id]
            if (existing != null && elementKeys[item.id] == contentKey) {
                existing.syncAny(item)
            } else {
                if (existing != null) {
                    nodeManager.removeNode(existing.node)
                    existing.destroy()
                }
                val created = SceneElementFactory.create(sceneContext, item) ?: continue
                created.onSettingsChanged(settings)
                created.onPausedChanged(!isRunning)
                nodeManager.addNode(created.node)
                elements[item.id] = created
                elementKeys[item.id] = contentKey
            }
        }
    }

    private fun renderFrame(frameTimeNanos: Long) {
        val currentSwapChain = swapChain ?: return
        val curScene = activeScene ?: return
        modelLoader.updateLoad()
        val dtSec = ((frameTimeNanos - lastFrameNanos).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
        lastFrameNanos = frameTimeNanos

        val pose = cameraStrategy.step(curScene.camera, settings)
        camera.lookAt(pose.eyeX, pose.eyeY, pose.eyeZ, pose.centerX, pose.centerY, pose.centerZ, 0.0, 1.0, 0.0)

        val eyePos = pose.eyeFloat3
        val orbitDragDelta = if (!scriptHandlesTouch && curScene.camera.mode == CameraControlMode.ORBIT) {
            cameraStrategy.consumeOrbitSpinDelta()
        } else {
            0f
        }
        for ((id, elem) in elements) {
            elem.onFrame(
                frameTimeNanos = frameTimeNanos,
                dtSec = dtSec,
                eyePos = eyePos,
                allowIdleMotion = id != draggingItemId,
                orbitDragDelta = orbitDragDelta,
            )
        }

        scriptHost?.let { host ->
            host.dispatchFrame(dtSec, viewportWidth, viewportHeight)
            host.drainCommands { cmd -> elements[cmd.itemId]?.applyCommand(cmd) }
        }

        if (renderer.beginFrame(currentSwapChain, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
            EngineDestroyQueue.of(engine).drain()
            deferredReleases.onFrameCompleted()
        }
        onFrameRendered?.invoke(camera, viewportWidth, viewportHeight)
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        stop()
        detachSurface()
        scriptHost?.close()
        scriptHost = null
        elements.values.forEach { elem ->
            nodeManager.removeNode(elem.node)
            elem.destroy()
        }
        elements.clear()
        elementKeys.clear()
        backgroundLayer.destroy()
        EngineDestroyQueue.of(engine).drainAll()
        collisionSystem.destroy()
        modelLoader.destroy()
        materialLoader.destroy()
        environmentLoader.destroy()
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
        deferredReleases.flushAll()
    }

    private class DeferredSurfaceReleaser {
        private class Entry(var framesLeft: Int, val action: () -> Unit)

        private val entries = mutableListOf<Entry>()

        @Synchronized
        fun enqueue(action: () -> Unit) {
            entries.add(Entry(framesLeft = 3, action = action))
        }

        fun onFrameCompleted() {
            val ready = synchronized(this) {
                if (entries.isEmpty()) return
                val out = mutableListOf<() -> Unit>()
                val it = entries.iterator()
                while (it.hasNext()) {
                    val entry = it.next()
                    entry.framesLeft--
                    if (entry.framesLeft <= 0) {
                        out.add(entry.action)
                        it.remove()
                    }
                }
                out
            }
            ready.forEach { it() }
        }

        fun flushAll() {
            val all = synchronized(this) {
                val copy = entries.map { it.action }
                entries.clear()
                copy
            }
            all.forEach { it() }
        }
    }
}
