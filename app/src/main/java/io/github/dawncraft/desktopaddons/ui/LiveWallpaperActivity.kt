package io.github.dawncraft.desktopaddons.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.ui.theme.DawnTheme
import io.github.dawncraft.desktopaddons.ui.wallpaper.WallpaperScreen
import io.github.dawncraft.desktopaddons.wallpaper.DawnLiveWallpaper

class LiveWallpaperActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiSettings by AppStorage.uiSettings.collectAsState()
            DawnTheme(uiSettings = uiSettings) {
                WallpaperScreen(
                    onSceneClick = { id ->
                        DawnLiveWallpaper.applyScene(id)
                        setResult(RESULT_OK)
                        finish()
                    },
                    onBack = { finish() },
                )
            }
        }
    }
}
