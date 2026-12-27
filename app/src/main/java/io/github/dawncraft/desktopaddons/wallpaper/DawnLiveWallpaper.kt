package io.github.dawncraft.desktopaddons.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.util.toast
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperLibrary
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene

class DawnLiveWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = SceneWallpaperEngine()

    private inner class SceneWallpaperEngine : Engine() {
        private var engine: WallpaperEngine? = null
        private var loadedRevision: Long = -1L

        val isHomeWallpaper: Boolean
            get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
                wallpaperFlags and WallpaperManager.FLAG_SYSTEM != 0

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            if (!isPreview) activeEngines.add(this)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            engine?.destroy()
            loadedRevision = -1L
            val created = WallpaperEngine(applicationContext)
            engine = created
            created.attachSurface(holder.surface)
            syncFromStorage()
            if (isVisible) created.start()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            engine?.resize(width, height)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                applyPreviewScene(applicationContext)
                syncFromStorage()
                engine?.start()
            } else {
                engine?.stop()
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int,
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            engine?.onOffsetsChanged(xOffset)
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            engine?.onTouchEvent(event)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            engine?.destroy()
            engine = null
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            activeEngines.remove(this)
            engine?.destroy()
            engine = null
            super.onDestroy()
        }

        fun syncFromStorage() {
            val rev = AppStorage.wallpaperRevision
            if (rev == loadedRevision) return
            loadedRevision = rev
            val target = engine ?: return
            target.setSettings(AppStorage.loadWallpaperSettings())
            val scene = if (isPreview) getPreviewScene() else WallpaperLibrary.getActiveScene()
            target.setScene(scene)
        }
    }

    companion object {
        private val activeEngines = mutableSetOf<SceneWallpaperEngine>()
        private var previewSceneId: String? = null
        private var previewWallpaperIds: Pair<Int, Int>? = null

        fun getPreviewScene(): WallpaperScene =
            WallpaperLibrary.findById(previewSceneId ?: AppStorage.activeSceneId)

        fun applyScene(sceneId: String) {
            previewSceneId = null
            AppStorage.activeSceneId = sceneId
            activeEngines.forEach { if (it.isVisible) it.syncFromStorage() }
        }

        private fun applyPreviewScene(context: Context) {
            val sceneId = previewSceneId ?: return
            if (getWallpaperIds(context) != previewWallpaperIds) applyScene(sceneId)
        }

        fun endPreview(context: Context) {
            applyPreviewScene(context)
            previewSceneId = null
        }

        private fun getWallpaperIds(context: Context): Pair<Int, Int> {
            val manager = WallpaperManager.getInstance(context)
            return manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) to
                manager.getWallpaperId(WallpaperManager.FLAG_LOCK)
        }

        fun setWallpaper(context: Context, sceneId: String) {
            if (activeEngines.any { it.isHomeWallpaper }) {
                applyScene(sceneId)
                context.toast(R.string.wallpaper_applied)
                return
            }

            previewSceneId = sceneId
            previewWallpaperIds = getWallpaperIds(context)
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(context, DawnLiveWallpaper::class.java),
                )
            }
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching { context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
            }
        }
    }
}
