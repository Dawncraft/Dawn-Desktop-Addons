package io.github.dawncraft.desktopaddons.ui.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.ui.component.DawnDialog
import io.github.dawncraft.desktopaddons.ui.component.DawnDialogButton
import io.github.dawncraft.desktopaddons.util.toast
import io.github.dawncraft.desktopaddons.wallpaper.DawnLiveWallpaper
import io.github.dawncraft.desktopaddons.wallpaper.WallpaperPermission

private enum class WallpaperPrompt(@StringRes val title: Int) {
    Permission(R.string.wallpaper_permission_title),
    PreviewFailed(R.string.wallpaper_preview_unavailable),
    Retry(R.string.wallpaper_retry_title),
}

private fun ActivityResultLauncher<Intent>.tryLaunch(intent: Intent): Boolean =
    runCatching { launch(intent) }.isSuccess

@Composable
internal fun rememberWallpaperChangeRequest(): (String) -> Unit {
    val context = LocalContext.current
    val permission = remember(context) { WallpaperPermission.get(context) }
    var pendingSceneId by rememberSaveable { mutableStateOf<String?>(null) }
    var prompt by rememberSaveable { mutableStateOf<WallpaperPrompt?>(null) }

    fun finish() {
        pendingSceneId = null
        prompt = null
    }

    val previewLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (DawnLiveWallpaper.endPreview(context)) {
            finish()
        } else {
            prompt = WallpaperPrompt.PreviewFailed
        }
    }

    fun openChooser(sceneId: String) {
        prompt = null
        DawnLiveWallpaper.beginPreview(context, sceneId, chooser = true)
        if (!previewLauncher.tryLaunch(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))) {
            DawnLiveWallpaper.endPreview(context)
            finish()
            context.toast(R.string.wallpaper_chooser_unavailable)
        }
    }

    fun openPreview(sceneId: String) {
        prompt = null
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(context, DawnLiveWallpaper::class.java),
            )
        }
        DawnLiveWallpaper.beginPreview(context, sceneId, chooser = false)
        if (!previewLauncher.tryLaunch(intent)) openChooser(sceneId)
    }

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val sceneId = pendingSceneId ?: return@rememberLauncherForActivityResult
        when (permission?.isGranted(context)) {
            true -> openPreview(sceneId)
            false -> finish()
            null -> prompt = WallpaperPrompt.Retry
        }
    }

    fun openSettings() {
        prompt = null
        if (permission != null && settingsLauncher.tryLaunch(permission.settingsIntent(context))) return
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
        if (!settingsLauncher.tryLaunch(details)) {
            finish()
            context.toast(R.string.wallpaper_settings_unavailable)
        }
    }

    val dialog = prompt
    DawnDialog(
        show = dialog != null,
        title = dialog?.let { stringResource(it.title) },
        summary = when (dialog) {
            WallpaperPrompt.Permission -> permission?.let {
                stringResource(it.instruction, stringResource(R.string.app_name))
            }
            WallpaperPrompt.PreviewFailed -> stringResource(
                R.string.wallpaper_preview_help_message,
                stringResource(R.string.wallpaper_name),
            )
            WallpaperPrompt.Retry -> stringResource(R.string.wallpaper_retry_message)
            null -> null
        },
        onDismissRequest = ::finish,
    ) {
        when (dialog) {
            WallpaperPrompt.PreviewFailed -> {
                DawnDialogButton(
                    text = stringResource(R.string.wallpaper_permission_check),
                    onClick = ::openSettings,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                DawnDialogButton(
                    text = stringResource(R.string.wallpaper_open_chooser),
                    onClick = { pendingSceneId?.let(::openChooser) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            WallpaperPrompt.Permission, WallpaperPrompt.Retry -> {
                val retry = dialog == WallpaperPrompt.Retry
                val action = if (retry) R.string.wallpaper_retry else R.string.wallpaper_permission_settings
                Row(modifier = Modifier.fillMaxWidth()) {
                    DawnDialogButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = ::finish,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    DawnDialogButton(
                        text = stringResource(action),
                        onClick = { if (retry) pendingSceneId?.let(::openPreview) else openSettings() },
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            null -> Unit
        }
    }

    return request@{ id ->
        if (pendingSceneId != null) return@request
        if (DawnLiveWallpaper.isHomeWallpaperActive) {
            DawnLiveWallpaper.applyScene(id)
            context.toast(R.string.wallpaper_applied)
            return@request
        }
        val manager = WallpaperManager.getInstance(context)
        if (!manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) {
            context.toast(R.string.wallpaper_restricted)
            return@request
        }
        pendingSceneId = id
        if (permission?.isGranted(context) == false) {
            prompt = WallpaperPrompt.Permission
        } else {
            openPreview(id)
        }
    }
}
