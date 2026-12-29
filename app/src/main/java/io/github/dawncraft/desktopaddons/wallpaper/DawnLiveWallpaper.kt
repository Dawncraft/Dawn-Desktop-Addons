package io.github.dawncraft.desktopaddons.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import io.github.dawncraft.desktopaddons.AppStorage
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
            if (isPreview) {
                preview?.started = true
            } else {
                activeEngines.add(this)
            }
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
                if (!isPreview) applyPreviewScene(applicationContext)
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

    private class Preview(val sceneId: String, val wallpaperIds: Pair<Int, Int>, val chooser: Boolean) {
        var started = false
    }

    companion object {
        private val activeEngines = mutableSetOf<SceneWallpaperEngine>()
        private var preview: Preview? = null

        val isHomeWallpaperActive: Boolean
            get() = activeEngines.any { it.isHomeWallpaper }

        fun getPreviewScene(): WallpaperScene =
            WallpaperLibrary.findById(preview?.sceneId ?: AppStorage.activeSceneId)

        fun applyScene(sceneId: String) {
            preview = null
            AppStorage.activeSceneId = sceneId
            activeEngines.forEach { if (it.isVisible) it.syncFromStorage() }
        }

        fun beginPreview(context: Context, sceneId: String, chooser: Boolean) {
            preview = Preview(sceneId, getWallpaperIds(context), chooser)
        }

        fun endPreview(context: Context): Boolean {
            val current = preview ?: return true
            val applied = applyPreviewScene(context)
            preview = null
            return applied || current.started || current.chooser
        }

        private fun applyPreviewScene(context: Context): Boolean {
            val current = preview ?: return false
            val ids = getWallpaperIds(context)
            if (ids == current.wallpaperIds) return false
            if (current.chooser && !isSelected(context, current.wallpaperIds, ids)) return false
            applyScene(current.sceneId)
            return true
        }

        private fun isSelected(context: Context, before: Pair<Int, Int>, after: Pair<Int, Int>): Boolean {
            val manager = WallpaperManager.getInstance(context)
            val component = ComponentName(context, DawnLiveWallpaper::class.java)
            if (before.first != after.first && (isHomeWallpaperActive || manager.wallpaperInfo?.component == component)) {
                return true
            }
            return before.second != after.second && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                manager.getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.component == component
        }

        private fun getWallpaperIds(context: Context): Pair<Int, Int> {
            val manager = WallpaperManager.getInstance(context)
            return manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) to
                manager.getWallpaperId(WallpaperManager.FLAG_LOCK)
        }
    }
}
