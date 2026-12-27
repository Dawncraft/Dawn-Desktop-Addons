package io.github.dawncraft.desktopaddons.wallpaper.live2d

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import android.view.Surface
import com.live2d.sdk.cubism.core.ICubismLogger
import com.live2d.sdk.cubism.framework.CubismDefaultParameterId.ParameterId
import com.live2d.sdk.cubism.framework.CubismFramework
import com.live2d.sdk.cubism.framework.CubismFrameworkConfig
import com.live2d.sdk.cubism.framework.CubismModelSettingJson
import com.live2d.sdk.cubism.framework.ICubismLoadFileFunction
import com.live2d.sdk.cubism.framework.effect.CubismBreath
import com.live2d.sdk.cubism.framework.effect.CubismEyeBlink
import com.live2d.sdk.cubism.framework.id.CubismId
import com.live2d.sdk.cubism.framework.math.CubismMatrix44
import com.live2d.sdk.cubism.framework.model.CubismUserModel
import com.live2d.sdk.cubism.framework.motion.CubismExpressionMotion
import com.live2d.sdk.cubism.framework.motion.CubismMotion
import com.live2d.sdk.cubism.framework.rendering.android.CubismOffscreenManagerAndroid
import com.live2d.sdk.cubism.framework.rendering.android.CubismRendererAndroid
import com.live2d.sdk.cubism.framework.rendering.android.CubismShaderAndroid
import io.github.dawncraft.desktopaddons.wallpaper.data.Live2DItem

internal class Cubism5Context(
    val display: EGLDisplay,
    val config: EGLConfig,
    val context: EGLContext,
    val pbuffer: EGLSurface,
)

internal class Cubism5ModelAdapter : CubismUserModel(), Live2DModelAdapter {
    private val state = Live2DPlaybackState()
    private val idParamAngleX: CubismId
    private val idParamAngleY: CubismId
    private val idParamAngleZ: CubismId
    private val idParamBodyAngleX: CubismId
    private val idParamEyeBallX: CubismId
    private val idParamEyeBallY: CubismId
    private val idParamBreath: CubismId

    private val projection = CubismMatrix44.create()
    private val textureIds = mutableListOf<Int>()
    private var motions: List<CubismMotion> = emptyList()
    private var expressions: List<CubismExpressionMotion> = emptyList()

    init {
        val idManager = CubismFramework.getIdManager()
        idParamAngleX = idManager.getId(ParameterId.ANGLE_X.id)
        idParamAngleY = idManager.getId(ParameterId.ANGLE_Y.id)
        idParamAngleZ = idManager.getId(ParameterId.ANGLE_Z.id)
        idParamBodyAngleX = idManager.getId(ParameterId.BODY_ANGLE_X.id)
        idParamEyeBallX = idManager.getId(ParameterId.EYE_BALL_X.id)
        idParamEyeBallY = idManager.getId(ParameterId.EYE_BALL_Y.id)
        idParamBreath = idManager.getId(ParameterId.BREATH.id)
    }

    override val canvasAspectRatio: Float
        get() {
            val m = model ?: return 1f
            val h = m.canvasHeight.takeIf { it > 0f } ?: return 1f
            return (m.canvasWidth / h).coerceIn(0.4f, 2.5f)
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

    fun load(context: Context, item: Live2DItem, width: Int, height: Int): Boolean {
        val mocBytes = Live2DPlaybackState.readBytes(context, item.assetDir, item.mocFile, item.isAsset) ?: return false
        loadModel(mocBytes, false)
        if (model == null) return false

        val setting = item.modelJsonFile
            ?.let { Live2DPlaybackState.readBytes(context, item.assetDir, it, item.isAsset) }
            ?.let { runCatching { CubismModelSettingJson(it) }.getOrNull() }

        val eyeBlinkIds = mutableListOf<CubismId>()
        val lipSyncIds = mutableListOf<CubismId>()
        if (setting != null) {
            for (i in 0 until setting.eyeBlinkParameterCount) {
                eyeBlinkIds.add(setting.getEyeBlinkParameterId(i))
            }
            for (i in 0 until setting.lipSyncParameterCount) {
                lipSyncIds.add(setting.getLipSyncParameterId(i))
            }
            if (eyeBlinkIds.isNotEmpty()) {
                eyeBlink = CubismEyeBlink.create(setting)
            }
        }

        breath = CubismBreath.create().apply {
            parameters = listOf(
                CubismBreath.BreathParameterData(idParamAngleX, 0f, 15f, 6.5345f, 0.5f),
                CubismBreath.BreathParameterData(idParamAngleY, 0f, 8f, 3.5345f, 0.5f),
                CubismBreath.BreathParameterData(idParamAngleZ, 0f, 10f, 5.5345f, 0.5f),
                CubismBreath.BreathParameterData(idParamBodyAngleX, 0f, 4f, 15.5345f, 0.5f),
                CubismBreath.BreathParameterData(idParamBreath, 0.5f, 0.5f, 3.2345f, 0.5f),
            )
        }

        val fadeTimesByPath = mutableMapOf<String, Pair<Float, Float>>()
        if (setting != null) {
            for (g in 0 until setting.motionGroupCount) {
                val group = setting.getMotionGroupName(g)
                for (i in 0 until setting.getMotionCount(group)) {
                    val file = setting.getMotionFileName(group, i).replace('\\', '/')
                    if (file.isNotEmpty() && file !in fadeTimesByPath) {
                        fadeTimesByPath[file] =
                            setting.getMotionFadeInTimeValue(group, i) to setting.getMotionFadeOutTimeValue(group, i)
                    }
                }
            }
        }

        motions = item.motionFiles.mapNotNull { path ->
            Live2DPlaybackState.readBytes(context, item.assetDir, path, item.isAsset)?.let { bytes ->
                loadMotion(bytes, false)?.apply {
                    fadeTimesByPath[path]?.let { (fadeIn, fadeOut) ->
                        if (fadeIn >= 0f) setFadeInTime(fadeIn)
                        if (fadeOut >= 0f) setFadeOutTime(fadeOut)
                    }
                    setEffectIds(eyeBlinkIds, lipSyncIds)
                }
            }
        }
        expressions = item.expressionFiles.mapNotNull { path ->
            Live2DPlaybackState.readBytes(context, item.assetDir, path, item.isAsset)?.let { loadExpression(it) }
        }
        item.physicsFile?.let { path ->
            Live2DPlaybackState.readBytes(context, item.assetDir, path, item.isAsset)?.let { loadPhysics(it) }
        }
        item.poseFile?.let { path ->
            Live2DPlaybackState.readBytes(context, item.assetDir, path, item.isAsset)?.let { loadPose(it) }
        }

        state.configure(
            motionCount = motions.size,
            initialMotionIndex = item.activeMotionIndex,
            initialExpressionIndex = item.activeExpressionIndex,
            physicsEnabled = item.enablePhysics,
            eyeTrackEnabled = item.enableEyeTrack,
        )

        model.saveParameters()

        setupRenderer(CubismRendererAndroid.create(width, height))
        val androidRenderer = getRenderer<CubismRendererAndroid>()
        androidRenderer.isPremultipliedAlpha(true)

        item.textureFiles.forEachIndexed { index, texPath ->
            val texId = loadTexture(context, item.assetDir, texPath, item.isAsset)
            if (texId != 0) {
                textureIds.add(texId)
                androidRenderer.bindTexture(index, texId)
            }
        }
        return true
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

    fun updateAndDraw(dtSec: Float) {
        val m = model ?: return
        val nextMotion = state.consumePendingMotion()
        if (nextMotion >= 0) {
            motions.getOrNull(nextMotion)?.let { motionManager.startMotionPriority(it, PRIORITY_FORCE) }
        }
        state.consumePendingExpression()?.let { nextExp ->
            if (nextExp < 0) {
                expressionManager.stopAllMotions()
            } else {
                expressions.getOrNull(nextExp)?.let { expressionManager.startMotionPriority(it, PRIORITY_FORCE) }
            }
        }

        var motionUpdated = false
        m.loadParameters()
        if (motionManager.isFinished) {
            motions.getOrNull(state.activeMotionIndex)?.let { motionManager.startMotionPriority(it, PRIORITY_IDLE) }
        } else {
            motionUpdated = motionManager.updateMotion(m, dtSec)
        }
        m.saveParameters()

        if (!motionUpdated) {
            eyeBlink?.updateParameters(m, dtSec)
        }

        expressionManager.updateMotion(m, dtSec)

        dragManager.update(dtSec)
        if (state.eyeTrackEnabled) {
            val dragX = dragManager.x
            val dragY = dragManager.y
            m.addParameterValue(idParamAngleX, dragX * 30f)
            m.addParameterValue(idParamAngleY, dragY * 30f)
            m.addParameterValue(idParamAngleZ, dragX * dragY * -30f)
            m.addParameterValue(idParamBodyAngleX, dragX * 10f)
            m.addParameterValue(idParamEyeBallX, dragX)
            m.addParameterValue(idParamEyeBallY, dragY)
        }

        breath?.updateParameters(m, dtSec)
        if (state.physicsEnabled) {
            physics?.evaluate(m, dtSec)
        }
        pose?.updateParameters(m, dtSec)
        m.update()

        projection.loadIdentity()
        projection.scale(1f / canvasAspectRatio, 1f)
        CubismMatrix44.multiply(modelMatrix.array, projection.array, projection.array)

        val renderer = getRenderer<CubismRendererAndroid>()
        renderer.setMvpMatrix(projection)
        renderer.drawModel()
    }

    fun release() {
        if (textureIds.isNotEmpty()) {
            GLES20.glDeleteTextures(textureIds.size, textureIds.toIntArray(), 0)
            textureIds.clear()
        }
        delete()
        motions = emptyList()
        expressions = emptyList()
    }

    private fun loadTexture(context: Context, baseDir: String, path: String, isAsset: Boolean): Int {
        val options = BitmapFactory.Options().apply { inPremultiplied = true }
        val bitmap = runCatching {
            Live2DPlaybackState.openStream(context, baseDir, path, isAsset)
                .use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull() ?: return 0

        val ids = IntArray(1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        bitmap.recycle()
        return ids[0]
    }

    companion object {
        private const val PRIORITY_IDLE = 1
        private const val PRIORITY_FORCE = 3
    }
}

internal class Cubism5Backend : Live2DGLBackend<Cubism5Context, EGLSurface, Cubism5ModelAdapter> {
    override val threadName: String = "Cubism5GLThread"

    private fun ensureFrameworkStarted(appContext: Context) {
        if (!CubismFramework.isStarted()) {
            val option = CubismFramework.Option().apply {
                logFunction = ICubismLogger { msg -> Log.d(TAG, msg) }
                loggingLevel = CubismFrameworkConfig.LogLevel.WARNING
                loadFileFunction = ICubismLoadFileFunction { path ->
                    runCatching { appContext.assets.open(path).use { it.readBytes() } }.getOrDefault(ByteArray(0))
                }
            }
            CubismFramework.startUp(option)
        }
        if (!CubismFramework.isInitialized()) {
            CubismFramework.initialize()
        }
    }

    override fun initContext(appContext: Context): Cubism5Context? {
        ensureFrameworkStarted(appContext)
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return null
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return null

        val configSpec = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        if (!EGL14.eglChooseConfig(display, configSpec, 0, configs, 0, 1, numConfig, 0) || numConfig[0] <= 0) {
            EGL14.eglTerminate(display)
            return null
        }
        val config = configs[0] ?: run {
            EGL14.eglTerminate(display)
            return null
        }
        val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val eglContext = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
        val pbufferAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        val pbuffer = EGL14.eglCreatePbufferSurface(display, config, pbufferAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT || pbuffer == EGL14.EGL_NO_SURFACE ||
            !EGL14.eglMakeCurrent(display, pbuffer, pbuffer, eglContext)
        ) {
            if (pbuffer != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, pbuffer)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
            EGL14.eglTerminate(display)
            return null
        }
        CubismShaderAndroid.deleteInstance()
        return Cubism5Context(display, config, eglContext, pbuffer)
    }

    override fun createWindowSurface(ctx: Cubism5Context, surface: Surface): EGLSurface? {
        val eglSurface = EGL14.eglCreateWindowSurface(
            ctx.display,
            ctx.config,
            surface,
            intArrayOf(EGL14.EGL_NONE),
            0,
        )
        return eglSurface.takeIf { it != EGL14.EGL_NO_SURFACE }
    }

    override fun makeCurrent(ctx: Cubism5Context, surface: EGLSurface): Boolean =
        EGL14.eglMakeCurrent(ctx.display, surface, surface, ctx.context)

    override fun makePbufferCurrent(ctx: Cubism5Context) {
        EGL14.eglMakeCurrent(ctx.display, ctx.pbuffer, ctx.pbuffer, ctx.context)
    }

    override fun swapBuffers(ctx: Cubism5Context, surface: EGLSurface) {
        EGL14.eglSwapBuffers(ctx.display, surface)
    }

    override fun destroyWindowSurface(ctx: Cubism5Context, surface: EGLSurface) {
        EGL14.eglDestroySurface(ctx.display, surface)
    }

    override fun loadModel(
        ctx: Cubism5Context,
        appContext: Context,
        item: Live2DItem,
        width: Int,
        height: Int,
    ): Cubism5ModelAdapter? {
        val model = Cubism5ModelAdapter()
        return if (model.load(appContext, item, width, height)) {
            model
        } else {
            model.release()
            null
        }
    }

    override fun drawModel(ctx: Cubism5Context, model: Cubism5ModelAdapter, dtSec: Float, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val offscreen = CubismOffscreenManagerAndroid.getInstance()
        offscreen.beginFrameProcess()
        model.updateAndDraw(dtSec)
        offscreen.endFrameProcess()
        offscreen.releaseStaleRenderTextures()
    }

    override fun releaseModel(ctx: Cubism5Context, model: Cubism5ModelAdapter) {
        model.release()
    }

    override fun destroyContext(ctx: Cubism5Context) {
        EGL14.eglMakeCurrent(ctx.display, ctx.pbuffer, ctx.pbuffer, ctx.context)
        CubismOffscreenManagerAndroid.releaseInstance()
        CubismShaderAndroid.deleteInstance()
        EGL14.eglMakeCurrent(ctx.display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(ctx.display, ctx.pbuffer)
        EGL14.eglDestroyContext(ctx.display, ctx.context)
        EGL14.eglTerminate(ctx.display)
    }

    companion object {
        private const val TAG = "Cubism5Backend"
    }
}
