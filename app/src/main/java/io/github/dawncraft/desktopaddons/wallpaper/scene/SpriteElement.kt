package io.github.dawncraft.desktopaddons.wallpaper.scene

import com.google.android.filament.utils.TextureType
import dev.romainguy.kotlin.math.Float3
import io.github.dawncraft.desktopaddons.wallpaper.data.PlaneImageItem
import io.github.sceneview.node.ImageNode

class SpriteElement private constructor(
    initialItem: PlaneImageItem,
    private val imageNode: ImageNode,
    private val imageAspect: Float,
) : SceneElement<PlaneImageItem>(initialItem, imageNode) {
    init {
        applyTransform(initialItem.transform)
        imageNode.isVisible = initialItem.visible
    }

    override fun sync(newItem: PlaneImageItem) {
        val prevWidth = item.width
        super.sync(newItem)
        if (prevWidth != newItem.width) {
            val w = newItem.width.coerceIn(0.3f, 6f)
            val h = w / imageAspect.coerceIn(0.2f, 5f)
            imageNode.updateGeometry(
                size = Float3(w, h, 0f),
                center = Float3(0f),
                normal = Float3(0f, 0f, 1f),
            )
        }
    }

    override fun onFrame(
        frameTimeNanos: Long,
        dtSec: Float,
        eyePos: Float3,
        allowIdleMotion: Boolean,
        orbitDragDelta: Float,
    ) {
        if (item.billboard && allowIdleMotion) {
            imageNode.lookAt(eyePos)
        }
    }

    override fun worldBoundsCorners(): List<Float3> = planeBoundsCorners(imageNode)

    companion object {
        fun create(ctx: SceneContext, item: PlaneImageItem): SpriteElement? {
            val bitmap = BitmapLoader.load(ctx.context, item.assetPath, item.isAsset, maxSize = 1024) ?: return null
            val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
            val w = item.width.coerceIn(0.3f, 6f)
            val h = w / aspect.coerceIn(0.2f, 5f)
            val node = ImageNode(
                materialLoader = ctx.materialLoader,
                bitmap = bitmap,
                size = Float3(w, h, 0f),
                center = Float3(0f),
                normal = Float3(0f, 0f, 1f),
                type = TextureType.COLOR,
                builderApply = {
                    castShadows(false)
                    receiveShadows(false)
                    culling(false)
                },
            )
            return SpriteElement(item, node, aspect)
        }
    }
}
