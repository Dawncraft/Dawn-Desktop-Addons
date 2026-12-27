package io.github.dawncraft.desktopaddons.wallpaper.editor

import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import dev.romainguy.kotlin.math.Float2
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Float4
import io.github.dawncraft.desktopaddons.wallpaper.scene.CameraOptics
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.node.ConeNode
import io.github.sceneview.node.CubeNode
import io.github.sceneview.node.CylinderNode
import io.github.sceneview.node.Node
import io.github.sceneview.node.RenderableNode
import io.github.sceneview.node.SphereNode
import io.github.sceneview.node.TorusNode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class GizmoMode {
    MOVE,
    ROTATE,
    SCALE,
}

enum class GizmoAxis {
    X,
    Y,
    Z,
    CENTER,
}

data class GizmoPickResult(
    val axis: GizmoAxis,
    val screenOrigin: Float2,
    val screenAxisDir: Float2,
    val pixelsPerUnit: Float,
)

class TransformGizmoNode(
    engine: Engine,
    private val materialLoader: MaterialLoader,
) : Node(engine) {
    private val matX = materialLoader.createUnlitColorInstance(Float4(0.95f, 0.28f, 0.30f, 1f))
    private val matY = materialLoader.createUnlitColorInstance(Float4(0.24f, 0.85f, 0.42f, 1f))
    private val matZ = materialLoader.createUnlitColorInstance(Float4(0.26f, 0.56f, 0.98f, 1f))
    private val matCenter = materialLoader.createUnlitColorInstance(Float4(1f, 1f, 1f, 1f))
    private val matActive = materialLoader.createUnlitColorInstance(Float4(1f, 0.86f, 0.22f, 1f))

    private val materials = listOf(matX, matY, matZ, matCenter, matActive)
    private val handles = mutableMapOf<Pair<GizmoMode, GizmoAxis>, MutableList<RenderableNode>>()
    private val allContainers = mutableListOf<Node>()

    private var gizmoVisible = false
    private var currentMode = GizmoMode.MOVE
    private var highlightedAxis: GizmoAxis? = null

    init {
        isTouchable = false
        isEditable = false
        buildMoveHandles(engine)
        buildRotateHandles(engine)
        buildScaleHandles(engine)
        applyVisualState()
    }

    fun setGizmoState(
        visible: Boolean,
        mode: GizmoMode,
        highlightedAxis: GizmoAxis? = null,
    ) {
        this.gizmoVisible = visible
        this.currentMode = mode
        this.highlightedAxis = highlightedAxis
        applyVisualState()
    }

    private fun applyVisualState() {
        isVisible = gizmoVisible
        handles.forEach { (key, nodes) ->
            val (mode, axis) = key
            val show = gizmoVisible && mode == currentMode
            val mat = if (show && highlightedAxis == axis) matActive else baseMaterial(axis)
            nodes.forEach { node ->
                node.isVisible = show
                node.materialInstance = mat
            }
        }
    }

    private fun baseMaterial(axis: GizmoAxis): MaterialInstance = when (axis) {
        GizmoAxis.X -> matX
        GizmoAxis.Y -> matY
        GizmoAxis.Z -> matZ
        GizmoAxis.CENTER -> matCenter
    }

    private fun register(mode: GizmoMode, axis: GizmoAxis, node: RenderableNode) {
        handles.getOrPut(mode to axis) { mutableListOf() }.add(node)
    }

    private fun buildMoveHandles(engine: Engine) {
        val center = SphereNode(
            engine = engine,
            radius = 0.042f,
            materialInstance = matCenter,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            isTouchable = false
            isEditable = false
        }
        addChildNode(center)
        register(GizmoMode.MOVE, GizmoAxis.CENTER, center)

        addMoveAxis(engine, GizmoAxis.X, matX, Float3(0f, 0f, -90f))
        addMoveAxis(engine, GizmoAxis.Y, matY, Float3(0f, 0f, 0f))
        addMoveAxis(engine, GizmoAxis.Z, matZ, Float3(90f, 0f, 0f))
    }

    private fun addMoveAxis(
        engine: Engine,
        axis: GizmoAxis,
        material: MaterialInstance,
        rotationDeg: Float3,
    ) {
        val shaftLen = 0.50f
        val tipLen = 0.13f
        val root = Node(engine).apply {
            rotation = rotationDeg
            isTouchable = false
            isEditable = false
        }
        val shaft = CylinderNode(
            engine = engine,
            radius = 0.015f,
            height = shaftLen,
            center = Float3(0f, shaftLen * 0.5f, 0f),
            materialInstance = material,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            isTouchable = false
            isEditable = false
        }
        val tip = ConeNode(
            engine = engine,
            radius = 0.044f,
            height = tipLen,
            center = Float3(0f, shaftLen + tipLen * 0.5f, 0f),
            materialInstance = material,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            isTouchable = false
            isEditable = false
        }
        root.addChildNode(shaft)
        root.addChildNode(tip)
        addChildNode(root)
        allContainers.add(root)
        register(GizmoMode.MOVE, axis, shaft)
        register(GizmoMode.MOVE, axis, tip)
    }

    private fun buildRotateHandles(engine: Engine) {
        val center = SphereNode(
            engine = engine,
            radius = 0.032f,
            materialInstance = matCenter,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            isTouchable = false
            isEditable = false
        }
        addChildNode(center)
        register(GizmoMode.ROTATE, GizmoAxis.CENTER, center)

        addRotateRing(engine, GizmoAxis.X, matX, Float3(0f, 0f, 90f))
        addRotateRing(engine, GizmoAxis.Y, matY, Float3(0f, 0f, 0f))
        addRotateRing(engine, GizmoAxis.Z, matZ, Float3(90f, 0f, 0f))
    }

    private fun addRotateRing(
        engine: Engine,
        axis: GizmoAxis,
        material: MaterialInstance,
        rotationDeg: Float3,
    ) {
        val ring = TorusNode(
            engine = engine,
            majorRadius = ROTATE_RING_RADIUS,
            minorRadius = 0.014f,
            majorSegments = 48,
            minorSegments = 12,
            materialInstance = material,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            rotation = rotationDeg
            isTouchable = false
            isEditable = false
        }
        addChildNode(ring)
        register(GizmoMode.ROTATE, axis, ring)
    }

    private fun buildScaleHandles(engine: Engine) {
        val center = CubeNode(
            engine = engine,
            size = Float3(0.088f),
            materialInstance = matCenter,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            isTouchable = false
            isEditable = false
        }
        addChildNode(center)
        register(GizmoMode.SCALE, GizmoAxis.CENTER, center)

        addScaleAxis(engine, GizmoAxis.X, matX, Float3(0f, 0f, -90f))
        addScaleAxis(engine, GizmoAxis.Y, matY, Float3(0f, 0f, 0f))
        addScaleAxis(engine, GizmoAxis.Z, matZ, Float3(90f, 0f, 0f))
    }

    private fun addScaleAxis(
        engine: Engine,
        axis: GizmoAxis,
        material: MaterialInstance,
        rotationDeg: Float3,
    ) {
        val shaftLen = 0.48f
        val root = Node(engine).apply {
            rotation = rotationDeg
            isTouchable = false
            isEditable = false
        }
        val shaft = CylinderNode(
            engine = engine,
            radius = 0.015f,
            height = shaftLen,
            center = Float3(0f, shaftLen * 0.5f, 0f),
            materialInstance = material,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            isTouchable = false
            isEditable = false
        }
        val box = CubeNode(
            engine = engine,
            size = Float3(0.084f),
            center = Float3(0f, shaftLen + 0.042f, 0f),
            materialInstance = material,
            builderApply = {
                castShadows(false)
                receiveShadows(false)
                priority(7)
            },
        ).apply {
            isTouchable = false
            isEditable = false
        }
        root.addChildNode(shaft)
        root.addChildNode(box)
        addChildNode(root)
        allContainers.add(root)
        register(GizmoMode.SCALE, axis, shaft)
        register(GizmoMode.SCALE, axis, box)
    }

    override fun destroy() {
        handles.values.flatten().forEach { try { it.destroy() } catch (_: Throwable) {} }
        handles.clear()
        allContainers.forEach { try { it.destroy() } catch (_: Throwable) {} }
        allContainers.clear()
        super.destroy()
        materials.forEach { try { materialLoader.destroyMaterialInstance(it) } catch (_: Throwable) {} }
    }

    companion object {
        const val AXIS_HANDLE_LENGTH = 0.62f
        const val ROTATE_RING_RADIUS = 0.50f

        fun pickHandle(
            camera: Camera,
            gizmoPos: Float3,
            mode: GizmoMode,
            touch: Float2,
            viewWidth: Float,
            viewHeight: Float,
            hitThresholdPx: Float,
        ): GizmoPickResult? {
            if (viewWidth <= 1f || viewHeight <= 1f) return null
            val vp = CameraOptics.buildViewProjectionMatrix(camera)
            val origin = CameraOptics.projectPoint(vp, gizmoPos, viewWidth, viewHeight) ?: return null

            if (mode != GizmoMode.ROTATE && distance(touch, origin) <= hitThresholdPx * 0.85f) {
                return GizmoPickResult(GizmoAxis.CENTER, origin, Float2(1f, -1f), 1f)
            }

            return when (mode) {
                GizmoMode.MOVE, GizmoMode.SCALE -> {
                    val axes = listOf(
                        GizmoAxis.X to Float3(1f, 0f, 0f),
                        GizmoAxis.Y to Float3(0f, 1f, 0f),
                        GizmoAxis.Z to Float3(0f, 0f, 1f),
                    )
                    var best: GizmoPickResult? = null
                    var bestDist = hitThresholdPx
                    for ((axis, unit) in axes) {
                        val end = CameraOptics.projectPoint(
                            vp,
                            gizmoPos + unit * AXIS_HANDLE_LENGTH,
                            viewWidth,
                            viewHeight,
                        ) ?: continue
                        val d = distanceToSegment(touch, origin, end)
                        if (d < bestDist) {
                            bestDist = d
                            val dx = end.x - origin.x
                            val dy = end.y - origin.y
                            val len = hypot(dx, dy)
                            val dir = if (len > 4f) Float2(dx / len, dy / len) else Float2(0f, -1f)
                            val ppu = if (len > 4f) len / AXIS_HANDLE_LENGTH else 0f
                            best = GizmoPickResult(axis, origin, dir, ppu)
                        }
                    }
                    best
                }
                GizmoMode.ROTATE -> {
                    val rings = listOf(GizmoAxis.X, GizmoAxis.Y, GizmoAxis.Z)
                    val segments = 36
                    var best: GizmoPickResult? = null
                    var bestDist = hitThresholdPx
                    for (axis in rings) {
                        for (i in 0 until segments) {
                            val a0 = (2.0 * PI * i / segments).toFloat()
                            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
                            val p0 = CameraOptics.projectPoint(
                                vp,
                                gizmoPos + ringPoint(axis, a0, ROTATE_RING_RADIUS),
                                viewWidth,
                                viewHeight,
                            ) ?: continue
                            val p1 = CameraOptics.projectPoint(
                                vp,
                                gizmoPos + ringPoint(axis, a1, ROTATE_RING_RADIUS),
                                viewWidth,
                                viewHeight,
                            ) ?: continue
                            val d = distanceToSegment(touch, p0, p1)
                            if (d < bestDist) {
                                bestDist = d
                                val tx = p1.x - p0.x
                                val ty = p1.y - p0.y
                                val tLen = hypot(tx, ty)
                                val tangent = if (tLen > 0.5f) Float2(tx / tLen, ty / tLen) else Float2(1f, 0f)
                                best = GizmoPickResult(axis, origin, tangent, 1f)
                            }
                        }
                    }
                    best
                }
            }
        }

        internal fun ringPoint(axis: GizmoAxis, angleRad: Float, radius: Float): Float3 {
            val c = cos(angleRad) * radius
            val s = sin(angleRad) * radius
            return when (axis) {
                GizmoAxis.X -> Float3(0f, c, s)
                GizmoAxis.Y -> Float3(s, 0f, c)
                GizmoAxis.Z -> Float3(c, s, 0f)
                GizmoAxis.CENTER -> Float3(0f)
            }
        }

        internal fun distanceToSegment(p: Float2, a: Float2, b: Float2): Float {
            val vx = b.x - a.x
            val vy = b.y - a.y
            val wx = p.x - a.x
            val wy = p.y - a.y
            val lenSq = vx * vx + vy * vy
            if (lenSq < 1e-4f) return distance(p, a)
            val t = ((wx * vx + wy * vy) / lenSq).coerceIn(0f, 1f)
            val projX = a.x + t * vx
            val projY = a.y + t * vy
            return hypot(p.x - projX, p.y - projY)
        }

        private fun distance(a: Float2, b: Float2): Float = hypot(a.x - b.x, a.y - b.y)
    }
}
