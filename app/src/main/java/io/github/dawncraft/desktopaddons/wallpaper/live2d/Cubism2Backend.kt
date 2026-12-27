package io.github.dawncraft.desktopaddons.wallpaper.live2d

import android.content.Context
import android.opengl.GLES11Ext
import android.view.Surface
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem
import jp.live2d.android.Live2DModelAndroid
import jp.live2d.android.UtOpenGL
import jp.live2d.framework.L2DExpressionMotion
import jp.live2d.framework.L2DPhysics
import jp.live2d.framework.L2DStandardID
import jp.live2d.framework.L2DTargetPoint
import jp.live2d.motion.Live2DMotion
import jp.live2d.motion.MotionQueueManager
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import javax.microedition.khronos.opengles.GL10

internal class Cubism2Context(
    val egl: EGL10,
    val display: EGLDisplay,
    val config: EGLConfig,
    val context: EGLContext,
    val pbuffer: EGLSurface,
    val gl: GL10,
    val renderGl: GL10,
)

internal class Cubism2ModelAdapter(
    private val model: Live2DModelAndroid,
    private val motions: List<Live2DMotion>,
    private val expressions: List<L2DExpressionMotion>,
    private val physics: L2DPhysics?,
    item: Live2DItem,
) : Live2DModelAdapter {
    private val state = Live2DPlaybackState()
    private val motionManager = MotionQueueManager()
    private val expressionManager = MotionQueueManager()
    private val dragManager = L2DTargetPoint()

    init {
        state.configure(
            motionCount = motions.size,
            initialMotionIndex = item.activeMotionIndex,
            initialExpressionIndex = item.activeExpressionIndex,
            physicsEnabled = item.enablePhysics,
            eyeTrackEnabled = item.enableEyeTrack,
        )
    }

    override val canvasAspectRatio: Float
        get() {
            val h = model.canvasHeight.takeIf { it > 0f } ?: return 1f
            return (model.canvasWidth / h).coerceIn(0.4f, 2.5f)
        }

    override var physicsEnabled: Boolean
        get() = state.physicsEnabled
        set(value) {
            state.physicsEnabled = value
        }

    override var eyeTrackEnabled: Boolean
        get() = state.eyeTrackEnabled
        set(value) {
            state.eyeTrackEnabled = value
        }

    override fun playMotion(index: Int) = state.playMotion(index)
    override fun playRandomMotion() = state.playRandomMotion()
    override fun setExpression(index: Int) = state.setExpression(index)

    override fun lookAt(nx: Float, ny: Float) {
        if (!state.eyeTrackEnabled) return
        dragManager.set(nx.coerceIn(-1f, 1f), ny.coerceIn(-1f, 1f))
    }

    override fun resetLook() {
        dragManager.set(0f, 0f)
    }

    fun render(gl: GL10, renderGl: GL10, width: Int, height: Int) {
        val nextMotion = state.consumePendingMotion()
        if (nextMotion >= 0) {
            motions.getOrNull(nextMotion)?.let { motionManager.startMotion(it, false) }
        }
        state.consumePendingExpression()?.let { nextExp ->
            if (nextExp < 0) {
                expressionManager.stopAllMotions()
            } else {
                expressions.getOrNull(nextExp)?.let { expressionManager.startMotion(it, false) }
            }
        }

        model.loadParam()
        if (motionManager.isFinished) {
            motions.getOrNull(state.activeMotionIndex)?.let { motionManager.startMotion(it, false) }
        } else {
            motionManager.updateParam(model)
        }
        model.saveParam()

        expressionManager.updateParam(model)

        dragManager.update()
        if (state.eyeTrackEnabled) {
            val dragX = dragManager.x
            val dragY = dragManager.y
            model.addToParamFloat(L2DStandardID.PARAM_ANGLE_X, dragX * 30f)
            model.addToParamFloat(L2DStandardID.PARAM_ANGLE_Y, dragY * 30f)
            model.addToParamFloat(L2DStandardID.PARAM_BODY_ANGLE_X, dragX * 10f)
            model.addToParamFloat(L2DStandardID.PARAM_EYE_BALL_X, dragX)
            model.addToParamFloat(L2DStandardID.PARAM_EYE_BALL_Y, dragY)
        }

        if (state.physicsEnabled) {
            physics?.updateParam(model)
        }

        val cw = model.canvasWidth.coerceAtLeast(1f)
        val ch = model.canvasHeight.coerceAtLeast(1f)
        gl.glViewport(0, 0, width, height)
        gl.glMatrixMode(GL10.GL_PROJECTION)
        gl.glLoadIdentity()
        gl.glOrthof(0f, cw, ch, 0f, 0.5f, -0.5f)

        gl.glMatrixMode(GL10.GL_MODELVIEW)
        gl.glLoadIdentity()
        gl.glClearColor(0f, 0f, 0f, 0f)
        gl.glClear(GL10.GL_COLOR_BUFFER_BIT)
        gl.glEnable(GL10.GL_BLEND)
        gl.glBlendFunc(GL10.GL_ONE, GL10.GL_ONE_MINUS_SRC_ALPHA)
        gl.glDisable(GL10.GL_DEPTH_TEST)
        gl.glDisable(GL10.GL_CULL_FACE)

        model.setGL(renderGl)
        model.update()
        model.draw()
        gl.glFlush()
    }

    fun release(gl: GL10) {
        model.setGL(gl)
        model.deleteTextures()
    }
}

internal class Cubism2Backend : Live2DGLBackend<Cubism2Context, EGLSurface, Cubism2ModelAdapter> {
    override val threadName: String = "Cubism2GLThread"

    override fun initContext(appContext: Context): Cubism2Context? {
        val egl = EGLContext.getEGL() as EGL10
        val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        if (display == EGL10.EGL_NO_DISPLAY) return null
        if (!egl.eglInitialize(display, IntArray(2))) return null

        val configSpec = intArrayOf(
            EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT or EGL10.EGL_PBUFFER_BIT,
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        if (!egl.eglChooseConfig(display, configSpec, configs, 1, numConfig) || numConfig[0] <= 0) {
            egl.eglTerminate(display)
            return null
        }
        val config = configs[0] ?: run {
            egl.eglTerminate(display)
            return null
        }
        val eglContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, null)
        val pbuffer = egl.eglCreatePbufferSurface(
            display,
            config,
            intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE),
        )
        if (eglContext == EGL10.EGL_NO_CONTEXT || pbuffer == EGL10.EGL_NO_SURFACE ||
            !egl.eglMakeCurrent(display, pbuffer, pbuffer, eglContext)
        ) {
            if (pbuffer != EGL10.EGL_NO_SURFACE) egl.eglDestroySurface(display, pbuffer)
            if (eglContext != EGL10.EGL_NO_CONTEXT) egl.eglDestroyContext(display, eglContext)
            egl.eglTerminate(display)
            return null
        }
        val gl = eglContext.gl as GL10
        val hasSeparateBlend = gl.glGetString(GL10.GL_EXTENSIONS)?.contains("GL_OES_blend_func_separate") == true
        return Cubism2Context(egl, display, config, eglContext, pbuffer, gl, Live2DGL10(gl, hasSeparateBlend))
    }

    override fun createWindowSurface(ctx: Cubism2Context, surface: Surface): EGLSurface? {
        val eglSurface = ctx.egl.eglCreateWindowSurface(ctx.display, ctx.config, surface, null)
        return eglSurface.takeIf { it != EGL10.EGL_NO_SURFACE }
    }

    override fun makeCurrent(ctx: Cubism2Context, surface: EGLSurface): Boolean =
        ctx.egl.eglMakeCurrent(ctx.display, surface, surface, ctx.context)

    override fun makePbufferCurrent(ctx: Cubism2Context) {
        ctx.egl.eglMakeCurrent(ctx.display, ctx.pbuffer, ctx.pbuffer, ctx.context)
    }

    override fun swapBuffers(ctx: Cubism2Context, surface: EGLSurface) {
        ctx.egl.eglSwapBuffers(ctx.display, surface)
    }

    override fun destroyWindowSurface(ctx: Cubism2Context, surface: EGLSurface) {
        ctx.egl.eglDestroySurface(ctx.display, surface)
    }

    override fun loadModel(
        ctx: Cubism2Context,
        appContext: Context,
        item: Live2DItem,
        width: Int,
        height: Int,
    ): Cubism2ModelAdapter? {
        val model = runCatching {
            Live2DPlaybackState.openStream(appContext, item.assetDir, item.mocFile, item.isAsset).use { input ->
                Live2DModelAndroid.loadModel(input).apply {
                    setGL(ctx.gl)
                    setPremultipliedAlpha(true)
                    item.textureFiles.forEachIndexed { index, path ->
                        Live2DPlaybackState.openStream(appContext, item.assetDir, path, item.isAsset).use { texInput ->
                            setTexture(index, UtOpenGL.loadTexture(ctx.gl, texInput, false))
                        }
                    }
                }
            }
        }.getOrNull() ?: return null

        val motions = item.motionFiles.mapNotNull { path ->
            runCatching {
                Live2DPlaybackState.openStream(appContext, item.assetDir, path, item.isAsset)
                    .use(Live2DMotion::loadMotion)
            }.getOrNull()
        }
        val expressions = item.expressionFiles.mapNotNull { path ->
            runCatching {
                Live2DPlaybackState.openStream(appContext, item.assetDir, path, item.isAsset)
                    .use(L2DExpressionMotion::loadJson)
            }.getOrNull()
        }
        val physics = item.physicsFile?.let { path ->
            runCatching {
                Live2DPlaybackState.openStream(appContext, item.assetDir, path, item.isAsset)
                    .use(L2DPhysics::load)
            }.getOrNull()
        }
        return Cubism2ModelAdapter(model, motions, expressions, physics, item)
    }

    override fun drawModel(ctx: Cubism2Context, model: Cubism2ModelAdapter, dtSec: Float, width: Int, height: Int) {
        model.render(ctx.gl, ctx.renderGl, width, height)
    }

    override fun releaseModel(ctx: Cubism2Context, model: Cubism2ModelAdapter) {
        model.release(ctx.gl)
    }

    override fun destroyContext(ctx: Cubism2Context) {
        ctx.egl.eglMakeCurrent(ctx.display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        ctx.egl.eglDestroySurface(ctx.display, ctx.pbuffer)
        ctx.egl.eglDestroyContext(ctx.display, ctx.context)
        ctx.egl.eglTerminate(ctx.display)
    }
}

private class Live2DGL10(
    private val gl: GL10,
    private val hasSeparateBlend: Boolean,
) : GL10 by gl {
    override fun glBlendFunc(sfactor: Int, dfactor: Int) {
        when {
            sfactor == GL10.GL_ZERO && dfactor == GL10.GL_SRC_COLOR -> {
                if (hasSeparateBlend) {
                    GLES11Ext.glBlendFuncSeparateOES(
                        GL10.GL_DST_COLOR,
                        GL10.GL_ONE_MINUS_SRC_ALPHA,
                        GL10.GL_ZERO,
                        GL10.GL_ONE,
                    )
                } else {
                    gl.glBlendFunc(GL10.GL_DST_COLOR, GL10.GL_ONE_MINUS_SRC_ALPHA)
                }
            }
            sfactor == GL10.GL_SRC_ALPHA && dfactor == GL10.GL_ONE -> {
                if (hasSeparateBlend) {
                    GLES11Ext.glBlendFuncSeparateOES(
                        GL10.GL_ONE,
                        GL10.GL_ONE,
                        GL10.GL_ZERO,
                        GL10.GL_ONE,
                    )
                } else {
                    gl.glBlendFunc(GL10.GL_ONE, GL10.GL_ONE)
                }
            }
            else -> gl.glBlendFunc(sfactor, dfactor)
        }
    }
}
