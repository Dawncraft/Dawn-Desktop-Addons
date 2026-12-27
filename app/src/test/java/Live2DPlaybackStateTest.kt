import io.github.dawncraft.desktopaddons.wallpaper.live2d.Live2DPlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Live2DPlaybackStateTest {
    private val state = Live2DPlaybackState()

    @Test
    fun reconfiguringWithoutMotionsClearsQueuedMotionAndAppliesNewSettings() {
        state.configure(3, 2, 1, physicsEnabled = true, eyeTrackEnabled = false)
        state.playMotion(1)
        state.setExpression(2)

        state.configure(0, 8, -1, physicsEnabled = false, eyeTrackEnabled = true)
        state.playMotion(1)
        state.playRandomMotion(Random(0))

        assertEquals(0, state.activeMotionIndex)
        assertEquals(-1, state.consumePendingMotion())
        assertEquals(-1, state.consumePendingExpression())
        assertNull(state.consumePendingExpression())
        assertFalse(state.physicsEnabled)
        assertTrue(state.eyeTrackEnabled)
    }

    @Test
    fun randomMotionReplaysTheOnlyAvailableMotion() {
        state.configure(1, 9, -1, physicsEnabled = true, eyeTrackEnabled = true)
        assertEquals(0, state.activeMotionIndex)
        assertEquals(0, state.consumePendingMotion())

        state.playRandomMotion(Random(0))

        assertEquals(0, state.consumePendingMotion())
        assertEquals(-1, state.consumePendingMotion())
    }

    @Test
    fun motionAndExpressionQueuesDeliverTheLatestRequestOnce() {
        state.configure(3, 1, 1, physicsEnabled = true, eyeTrackEnabled = true)

        state.playMotion(2)
        state.playMotion(-10)
        state.setExpression(5)
        state.setExpression(-1)

        assertEquals(0, state.activeMotionIndex)
        assertEquals(0, state.consumePendingMotion())
        assertEquals(-1, state.consumePendingMotion())
        assertEquals(-1, state.consumePendingExpression())
        assertNull(state.consumePendingExpression())
    }

    @Test
    fun live2DPlaybackStateHandlesMotionExpressionAndRandomNonRepeat() {
        val state = Live2DPlaybackState()
        state.configure(
            motionCount = 4,
            initialMotionIndex = 1,
            initialExpressionIndex = 2,
            physicsEnabled = true,
            eyeTrackEnabled = false,
        )
        assertEquals(1, state.activeMotionIndex)
        assertEquals(1, state.consumePendingMotion())
        assertEquals(-1, state.consumePendingMotion())
        assertEquals(2, state.consumePendingExpression())
        assertNull(state.consumePendingExpression())
        assertFalse(state.eyeTrackEnabled)

        val rng = Random(42)
        repeat(20) {
            state.playRandomMotion(rng)
            val next = state.consumePendingMotion()
            assertTrue(next in 0..3)
            assertNotEquals(1, next)
        }

        state.playMotion(99)
        assertEquals(3, state.activeMotionIndex)
        assertEquals(3, state.consumePendingMotion())
    }
}
