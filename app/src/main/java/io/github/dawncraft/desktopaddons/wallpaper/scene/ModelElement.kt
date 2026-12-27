package io.github.dawncraft.desktopaddons.wallpaper.scene

import dev.romainguy.kotlin.math.Float3
import io.github.dawncraft.desktopaddons.wallpaper.data.Model3DItem
import io.github.dawncraft.desktopaddons.wallpaper.script.ScriptCommand
import io.github.sceneview.node.ModelNode
import io.github.sceneview.node.Node
import io.github.sceneview.node.RenderableNode
import java.io.File

class ModelElement private constructor(
    initialItem: Model3DItem,
    private val modelNode: ModelNode,
    private val unitScale: Float,
) : SceneElement<Model3DItem>(initialItem, modelNode) {
    private var spinOffset = 0f
    private var childNodes: Map<String, Node>? = null
    private var renderableByName: Map<String, RenderableNode>? = null

    init {
        applyTransform(initialItem.transform)
        modelNode.isVisible = initialItem.visible
        syncAnimation(initialItem)
    }

    override fun sync(newItem: Model3DItem) {
        val prev = item
        super.sync(newItem)
        if (prev.autoAnimate != newItem.autoAnimate || prev.animationIndex != newItem.animationIndex) {
            syncAnimation(newItem)
        }
    }

    override fun applyScale(scale: Float) {
        val s = scale * unitScale
        modelNode.scale = Float3(s, s, s)
    }

    override fun onFrame(
        frameTimeNanos: Long,
        dtSec: Float,
        eyePos: Float3,
        allowIdleMotion: Boolean,
        orbitDragDelta: Float,
    ) {
        modelNode.onFrame(frameTimeNanos)
        if (!allowIdleMotion) return
        val speed = item.autoRotateSpeed
        if (speed != 0f || orbitDragDelta != 0f) {
            spinOffset = (spinOffset + speed * dtSec + orbitDragDelta) % 360f
            modelNode.rotation = Float3(
                item.transform.rotX,
                normalizeAngle(item.transform.rotY + spinOffset),
                item.transform.rotZ,
            )
        }
    }

    override fun applyCommand(cmd: ScriptCommand) {
        when (cmd) {
            is ScriptCommand.SetNodeTransform -> {
                val child = findChildNode(cmd.nodeName) ?: return
                child.position = Float3(cmd.x, cmd.y, cmd.z)
                child.rotation = Float3(cmd.rx, cmd.ry, cmd.rz)
                val s = cmd.scale.coerceIn(0.0001f, 6f)
                child.scale = Float3(s, s, s)
            }
            is ScriptCommand.SetNodeVisible -> {
                findChildNode(cmd.nodeName)?.isVisible = cmd.visible
            }
            is ScriptCommand.SetNodeOpacity -> {
                val renderable = findRenderableNode(cmd.nodeName) ?: return
                val rm = renderable.renderableManager
                val inst = renderable.renderableInstance
                val primCount = rm.getPrimitiveCount(inst)
                for (i in 0 until primCount) {
                    try {
                        rm.getMaterialInstanceAt(inst, i).setParameter("baseColorFactor", 1f, 1f, 1f, cmd.alpha)
                    } catch (_: Throwable) {
                    }
                }
            }
            is ScriptCommand.PlayAnimation -> {
                if (modelNode.animationCount <= 0) return
                val idx = cmd.trackIndex.coerceIn(0, modelNode.animationCount - 1)
                modelNode.playingAnimations.clear()
                modelNode.playAnimation(idx, loop = cmd.loop)
            }
            else -> super.applyCommand(cmd)
        }
    }

    override fun worldBoundsCorners(): List<Float3> {
        val b = modelNode.worldBoundingBox
        val cx = b.center[0]
        val cy = b.center[1]
        val cz = b.center[2]
        val hx = b.halfExtent[0].coerceAtLeast(0.05f)
        val hy = b.halfExtent[1].coerceAtLeast(0.05f)
        val hz = b.halfExtent[2].coerceAtLeast(0.05f)
        return buildList(8) {
            for (sx in -1..1 step 2) {
                for (sy in -1..1 step 2) {
                    for (sz in -1..1 step 2) {
                        add(Float3(cx + sx * hx, cy + sy * hy, cz + sz * hz))
                    }
                }
            }
        }
    }

    private fun syncAnimation(target: Model3DItem) {
        modelNode.playingAnimations.clear()
        if (target.autoAnimate && modelNode.animationCount > 0) {
            modelNode.playAnimation(target.animationIndex.coerceIn(0, modelNode.animationCount - 1), loop = true)
        }
    }

    private fun findChildNode(name: String): Node? {
        val map = childNodes ?: modelNode.nodes
            .mapNotNull { n -> n.name?.let { it to n } }
            .toMap()
            .also { childNodes = it }
        return map[name]
    }

    private fun findRenderableNode(name: String): RenderableNode? {
        val map = renderableByName ?: modelNode.renderableNodes
            .mapNotNull { n -> n.name?.let { it to n } }
            .toMap()
            .also { renderableByName = it }
        return map[name]
    }

    companion object {
        fun create(ctx: SceneContext, item: Model3DItem): ModelElement? {
            if (item.assetPath.isBlank()) return null
            val instance = runCatching {
                if (item.isAsset) {
                    ctx.modelLoader.createModelInstance(item.assetPath)
                } else {
                    val file = File(item.assetPath)
                    if (!file.isFile) return null
                    ctx.modelLoader.createModelInstance(file)
                }
            }.getOrNull() ?: return null

            val node = if (item.isAsset) {
                ModelNode(modelInstance = instance, autoAnimate = false)
            } else {
                ModelNode(modelInstance = instance, autoAnimate = false, scaleToUnits = 1.6f)
            }
            val unitScale = if (item.isAsset) 1f else node.scale.x
            return ModelElement(item, node, unitScale)
        }
    }
}
