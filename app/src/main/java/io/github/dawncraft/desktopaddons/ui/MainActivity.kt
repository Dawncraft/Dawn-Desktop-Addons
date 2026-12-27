package io.github.dawncraft.desktopaddons.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.service.KeepAliveManager
import io.github.dawncraft.desktopaddons.ui.navigation.AppNavHost
import io.github.dawncraft.desktopaddons.ui.theme.DawnTheme
import io.github.dawncraft.desktopaddons.wallpaper.DawnLiveWallpaper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiSettings by AppStorage.uiSettings.collectAsState()
            DawnTheme(uiSettings = uiSettings) {
                AppNavHost(uiSettings = uiSettings)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DawnLiveWallpaper.endPreview(this)
        window.decorView.post { KeepAliveManager.refresh(this) }
    }
}
