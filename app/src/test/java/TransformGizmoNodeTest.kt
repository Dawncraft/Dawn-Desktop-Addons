import dev.romainguy.kotlin.math.Float2
import io.github.dawncraft.desktopaddons.wallpaper.editor.GizmoAxis
import io.github.dawncraft.desktopaddons.wallpaper.editor.TransformGizmoNode
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sqrt

class TransformGizmoNodeTest {
    @Test
    fun rotationRingsStayInTheirAxisPlanesAndKeepTheirRadius() {
        val angle = (PI / 4.0).toFloat()
        val radius = 2f
        val diagonal = radius / sqrt(2f)

        val x = TransformGizmoNode.ringPoint(GizmoAxis.X, angle, radius)
        assertEquals(0f, x.x, 1e-5f)
        assertEquals(diagonal, x.y, 1e-5f)
        assertEquals(diagonal, x.z, 1e-5f)

        val y = TransformGizmoNode.ringPoint(GizmoAxis.Y, angle, radius)
        assertEquals(diagonal, y.x, 1e-5f)
        assertEquals(0f, y.y, 1e-5f)
        assertEquals(diagonal, y.z, 1e-5f)

        val z = TransformGizmoNode.ringPoint(GizmoAxis.Z, angle, radius)
        assertEquals(diagonal, z.x, 1e-5f)
        assertEquals(diagonal, z.y, 1e-5f)
        assertEquals(0f, z.z, 1e-5f)
    }

    @Test
    fun segmentWithCoincidentEndpointsUsesDistanceToTheEndpoint() {
        val endpoint = Float2(3f, 4f)
        val touch = Float2(0f, 0f)

        assertEquals(5f, TransformGizmoNode.distanceToSegment(touch, endpoint, endpoint), 1e-5f)
        assertEquals(0f, TransformGizmoNode.distanceToSegment(endpoint, endpoint, endpoint), 1e-5f)
    }

    @Test
    fun distanceToSegmentProjectsOntoTheSegmentAndClampsAtTheEndpoint() {
        assertEquals(0f, TransformGizmoNode.distanceToSegment(Float2(5f, 0f), Float2(0f, 0f), Float2(10f, 0f)), 1e-4f)
        assertEquals(3f, TransformGizmoNode.distanceToSegment(Float2(5f, 3f), Float2(0f, 0f), Float2(10f, 0f)), 1e-4f)
        assertEquals(5f, TransformGizmoNode.distanceToSegment(Float2(13f, 4f), Float2(0f, 0f), Float2(10f, 0f)), 1e-4f)
    }
}
