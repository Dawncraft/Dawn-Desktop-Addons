package io.github.dawncraft.desktopaddons.wallpaper.live2d

import android.content.Context
import android.view.Surface
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import java.io.File
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.random.Random

interface Live2DSession {
    fun setPaused(pause: Boolean)
    fun setTargetFps(fps: Int)
    fun lookAt(nx: Float, ny: Float)
    fun resetLook()
    fun playMotion(index: Int)
    fun playRandomMotion()
    fun setExpression(index: Int)
    fun setPhysicsEnabled(enabled: Boolean)
    fun setEyeTrackEnabled(enabled: Boolean)
    fun release()
}

interface Live2DModelAdapter {
    val canvasAspectRatio: Float
    var physicsEnabled: Boolean
    var eyeTrackEnabled: Boolean
    fun playMotion(index: Int)
    fun playRandomMotion()
    fun setExpression(index: Int)
    fun lookAt(nx: Float, ny: Float)
    fun resetLook()
}

class Live2DPlaybackState {
    @Volatile
    var activeMotionIndex: Int = 0
        private set

    @Volatile
    private var pendingMotionIndex: Int = -1

    @Volatile
    private var pendingExpressionIndex: Int = NO_PENDING_EXPRESSION

    @Volatile
    var physicsEnabled: Boolean = true

    @Volatile
    var eyeTrackEnabled: Boolean = true

    private var motionCount: Int = 0

    fun configure(
        motionCount: Int,
        initialMotionIndex: Int,
        initialExpressionIndex: Int,
        physicsEnabled: Boolean,
        eyeTrackEnabled: Boolean,
    ) {
        this.motionCount = motionCount
        this.physicsEnabled = physicsEnabled
        this.eyeTrackEnabled = eyeTrackEnabled
        activeMotionIndex = if (motionCount > 0) initialMotionIndex.coerceIn(0, motionCount - 1) else 0
        pendingMotionIndex = if (motionCount > 0) activeMotionIndex else -1
        pendingExpressionIndex = initialExpressionIndex
    }

    fun playMotion(index: Int) {
        if (motionCount <= 0) return
        val safe = index.coerceIn(0, motionCount - 1)
        activeMotionIndex = safe
        pendingMotionIndex = safe
    }

    fun playRandomMotion(random: Random = Random.Default) {
        if (motionCount <= 0) return
        pendingMotionIndex = if (motionCount > 1) {
            var next = random.nextInt(motionCount - 1)
            if (next >= activeMotionIndex) next++
            next
        } else {
            0
        }
    }

    fun setExpression(index: Int) {
        pendingExpressionIndex = index
    }

    fun consumePendingMotion(): Int {
        val next = pendingMotionIndex
        if (next >= 0) pendingMotionIndex = -1
        return next
    }

    fun consumePendingExpression(): Int? {
        val next = pendingExpressionIndex
        if (next == NO_PENDING_EXPRESSION) return null
        pendingExpressionIndex = NO_PENDING_EXPRESSION
        return next
    }

    companion object {
        private const val NO_PENDING_EXPRESSION = Int.MIN_VALUE

        fun openStream(context: Context, baseDir: String, relativePath: String, isAsset: Boolean): InputStream {
            return if (isAsset) {
                val fullPath = if (baseDir.isEmpty()) relativePath else "$baseDir/$relativePath"
                context.assets.open(fullPath)
            } else {
                File(baseDir, relativePath).inputStream()
            }
        }

        fun readBytes(context: Context, baseDir: String, relativePath: String, isAsset: Boolean): ByteArray? =
            runCatching {
                openStream(context, baseDir, relativePath, isAsset).use { it.readBytes() }
            }.getOrNull()
    }
}

interface Live2DGLBackend<C, S, M : Live2DModelAdapter> {
    val threadName: String
    fun initContext(appContext: Context): C?
    fun createWindowSurface(ctx: C, surface: Surface): S?
    fun makeCurrent(ctx: C, surface: S): Boolean
    fun makePbufferCurrent(ctx: C)
    fun swapBuffers(ctx: C, surface: S)
    fun destroyWindowSurface(ctx: C, surface: S)
    fun loadModel(ctx: C, appContext: Context, item: Live2DItem, width: Int, height: Int): M?
    fun drawModel(ctx: C, model: M, dtSec: Float, width: Int, height: Int)
    fun releaseModel(ctx: C, model: M)
    fun destroyContext(ctx: C)
}

class Live2DRenderLoop<C, S, M : Live2DModelAdapter>(
    private val backend: Live2DGLBackend<C, S, M>,
) {
    private val lock = ReentrantLock()
    private val condition = lock.newCondition()
    private val glLifecycleLock = Any()
    private val sessions = mutableListOf<Session<S, M>>()
    private val pendingAdds = ArrayDeque<Session<S, M>>()
    private val pendingRemovals = ArrayDeque<Session<S, M>>()
    private var workerThread: Thread? = null

    fun createSession(
        context: Context,
        surface: Surface,
        item: Live2DItem,
        width: Int,
        height: Int,
        onAspectReady: (Float) -> Unit,
        onReleased: () -> Unit = {},
    ): Live2DSession {
        val appContext = context.applicationContext
        val session = Session<S, M>(
            appContext = appContext,
            surface = surface,
            item = item,
            width = width,
            height = height,
            onAspectReady = onAspectReady,
            onReleased = onReleased,
            onWake = ::notifyStateChanged,
            onReleaseRequest = ::requestRelease,
        )
        lock.withLock {
            sessions.add(session)
            pendingAdds.addLast(session)
            if (workerThread == null) {
                workerThread = Thread({ runLoop(appContext) }, backend.threadName).apply { start() }
            }
            condition.signalAll()
        }
        return session
    }

    private fun runLoop(appContext: Context): Unit = synchronized(glLifecycleLock) {
        val ctx = backend.initContext(appContext) ?: run {
            abortAllSessions()
            return
        }
        val activeSessions = mutableListOf<Session<S, M>>()
        try {
            while (true) {
                val toRemove = mutableListOf<Session<S, M>>()
                val toAdd = mutableListOf<Session<S, M>>()
                lock.withLock {
                    while (pendingRemovals.isNotEmpty()) toRemove.add(pendingRemovals.removeFirst())
                    while (pendingAdds.isNotEmpty()) toAdd.add(pendingAdds.removeFirst())
                }

                for (session in toRemove) {
                    activeSessions.remove(session)
                    destroySessionGL(ctx, session)
                }

                for (session in toAdd) {
                    if (session.released || !session.surface.isValid) {
                        session.finishRelease()
                        continue
                    }
                    val glSurface = backend.createWindowSurface(ctx, session.surface) ?: continue
                    if (!backend.makeCurrent(ctx, glSurface)) {
                        backend.destroyWindowSurface(ctx, glSurface)
                        continue
                    }
                    session.glSurface = glSurface
                    val model = backend.loadModel(ctx, session.appContext, session.item, session.width, session.height)
                    if (model != null) {
                        session.attachModel(model)
                        activeSessions.add(session)
                        session.onAspectReady(model.canvasAspectRatio)
                    } else {
                        backend.makePbufferCurrent(ctx)
                        backend.destroyWindowSurface(ctx, glSurface)
                        session.glSurface = null
                    }
                }

                var shouldExit = false
                lock.withLock {
                    while (pendingAdds.isEmpty() && pendingRemovals.isEmpty()) {
                        if (sessions.isEmpty()) {
                            workerThread = null
                            shouldExit = true
                            break
                        }
                        if (activeSessions.none { !it.isPaused && !it.released }) {
                            condition.await()
                        } else {
                            break
                        }
                    }
                }
                if (shouldExit) break

                val now = System.nanoTime()
                var minSleepMs = Long.MAX_VALUE
                for (session in activeSessions) {
                    if (session.isPaused || session.released) continue
                    val glSurface = session.glSurface ?: continue
                    val model = session.model ?: continue

                    val intervalNanos = session.frameIntervalMs * 1_000_000L
                    val elapsedNanos = if (session.lastDrawNanos == 0L) intervalNanos else now - session.lastDrawNanos
                    if (elapsedNanos >= intervalNanos - 1_000_000L) {
                        val dtSec = if (session.lastDrawNanos == 0L) {
                            0.016f
                        } else {
                            (elapsedNanos / 1_000_000_000f).coerceIn(0f, 0.1f)
                        }
                        session.lastDrawNanos = now
                        if (backend.makeCurrent(ctx, glSurface)) {
                            backend.drawModel(ctx, model, dtSec, session.width, session.height)
                            backend.swapBuffers(ctx, glSurface)
                        }
                        val nextSleep = (session.frameIntervalMs - (System.nanoTime() - now) / 1_000_000L).coerceAtLeast(1L)
                        if (nextSleep < minSleepMs) minSleepMs = nextSleep
                    } else {
                        val remainMs = ((intervalNanos - elapsedNanos) / 1_000_000L).coerceAtLeast(1L)
                        if (remainMs < minSleepMs) minSleepMs = remainMs
                    }
                }

                if (minSleepMs in 1L..200L) {
                    lock.withLock {
                        if (pendingAdds.isEmpty() && pendingRemovals.isEmpty()) {
                            condition.awaitNanos(minSleepMs * 1_000_000L)
                        }
                    }
                }
            }
        } catch (_: InterruptedException) {
        } finally {
            for (session in activeSessions) {
                destroySessionGL(ctx, session)
            }
            activeSessions.clear()
            backend.destroyContext(ctx)
            lock.withLock {
                while (pendingRemovals.isNotEmpty()) pendingRemovals.removeFirst().finishRelease()
                while (pendingAdds.isNotEmpty()) {
                    val s = pendingAdds.removeFirst()
                    if (s.released) s.finishRelease()
                }
                if (workerThread === Thread.currentThread()) {
                    workerThread = null
                }
            }
        }
    }

    private fun destroySessionGL(ctx: C, session: Session<S, M>) {
        backend.makePbufferCurrent(ctx)
        session.model?.let { backend.releaseModel(ctx, it) }
        session.model = null
        session.glSurface?.let {
            backend.destroyWindowSurface(ctx, it)
            session.glSurface = null
        }
        session.finishRelease()
    }

    private fun abortAllSessions() {
        lock.withLock {
            for (s in sessions) s.finishRelease()
            sessions.clear()
            pendingAdds.clear()
            pendingRemovals.clear()
            workerThread = null
        }
    }

    private fun requestRelease(session: Session<S, M>) {
        val hasWorker = lock.withLock {
            sessions.remove(session)
            if (workerThread != null) {
                pendingRemovals.addLast(session)
                condition.signalAll()
                true
            } else {
                false
            }
        }
        if (!hasWorker) {
            session.finishRelease()
            return
        }
        try {
            session.releaseLatch.await(400, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
        }
    }

    private fun notifyStateChanged() {
        lock.withLock { condition.signalAll() }
    }

    private class Session<S, M : Live2DModelAdapter>(
        val appContext: Context,
        val surface: Surface,
        val item: Live2DItem,
        val width: Int,
        val height: Int,
        val onAspectReady: (Float) -> Unit,
        private val onReleased: () -> Unit,
        private val onWake: () -> Unit,
        private val onReleaseRequest: (Session<S, M>) -> Unit,
    ) : Live2DSession {
        @Volatile
        var model: M? = null
        var glSurface: S? = null
        var lastDrawNanos: Long = 0L

        @Volatile
        var isPaused: Boolean = false
            private set

        @Volatile
        var released: Boolean = false

        @Volatile
        var frameIntervalMs: Long = 16L

        val releaseLatch = CountDownLatch(1)
        private val releaseNotified = AtomicBoolean(false)

        @Volatile
        private var pendingMotionIndex: Int? = null

        @Volatile
        private var pendingExpressionIndex: Int? = null

        @Volatile
        private var pendingPhysicsEnabled: Boolean? = null

        @Volatile
        private var pendingEyeTrackEnabled: Boolean? = null

        fun attachModel(loaded: M) {
            pendingPhysicsEnabled?.let { loaded.physicsEnabled = it }
            pendingEyeTrackEnabled?.let { loaded.eyeTrackEnabled = it }
            pendingMotionIndex?.let { loaded.playMotion(it) }
            pendingExpressionIndex?.let { loaded.setExpression(it) }
            model = loaded
        }

        fun finishRelease() {
            releaseLatch.countDown()
            if (released && releaseNotified.compareAndSet(false, true)) {
                onReleased()
            }
        }

        override fun setPaused(pause: Boolean) {
            isPaused = pause
            if (!pause) {
                lastDrawNanos = 0L
                onWake()
            }
        }

        override fun setTargetFps(fps: Int) {
            frameIntervalMs = (1000L / fps.coerceIn(15, 60)).coerceAtLeast(16L)
        }

        override fun lookAt(nx: Float, ny: Float) {
            model?.lookAt(nx, ny)
        }

        override fun resetLook() {
            model?.resetLook()
        }

        override fun playMotion(index: Int) {
            pendingMotionIndex = index
            model?.playMotion(index)
        }

        override fun playRandomMotion() {
            model?.playRandomMotion()
        }

        override fun setExpression(index: Int) {
            pendingExpressionIndex = index
            model?.setExpression(index)
        }

        override fun setPhysicsEnabled(enabled: Boolean) {
            pendingPhysicsEnabled = enabled
            model?.physicsEnabled = enabled
        }

        override fun setEyeTrackEnabled(enabled: Boolean) {
            pendingEyeTrackEnabled = enabled
            model?.let {
                it.eyeTrackEnabled = enabled
                if (!enabled) it.resetLook()
            }
        }

        override fun release() {
            if (released) return
            released = true
            onReleaseRequest(this)
        }
    }
}

object Live2DRenderers {
    private val cubism2Loop = Live2DRenderLoop(Cubism2Backend())
    private val cubism5Loop = Live2DRenderLoop(Cubism5Backend())

    fun createSession(
        context: Context,
        surface: Surface,
        item: Live2DItem,
        width: Int,
        height: Int,
        onAspectReady: (Float) -> Unit,
        onReleased: () -> Unit = {},
    ): Live2DSession {
        val loop = if (item.isCubism5) cubism5Loop else cubism2Loop
        return loop.createSession(context, surface, item, width, height, onAspectReady, onReleased)
    }
}
