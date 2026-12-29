package io.github.dawncraft.desktopaddons.wallpaper

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.StringRes
import io.github.dawncraft.desktopaddons.R

internal abstract class WallpaperPermission {
    @get:StringRes
    abstract val instruction: Int

    abstract fun isGranted(context: Context): Boolean?
    abstract fun settingsIntent(context: Context): Intent

    companion object {
        fun get(context: Context): WallpaperPermission? = when (Build.MANUFACTURER.lowercase()) {
            "xiaomi", "redmi", "poco" -> Xiaomi.takeIf {
                it.settingsIntent(context).resolveActivity(context.packageManager) != null
            }
            else -> null
        }
    }

    private object Xiaomi : WallpaperPermission() {
        private const val OP_SET_LIVE_WALLPAPER = 10045
        private const val PERMISSION_ID = 67108864L

        override val instruction = R.string.wallpaper_permission_xiaomi

        override fun isGranted(context: Context): Boolean? = runCatching {
            val checkOp = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java,
            )
            val manager = context.getSystemService(AppOpsManager::class.java)
            when (checkOp.invoke(manager, OP_SET_LIVE_WALLPAPER, context.applicationInfo.uid, context.packageName)) {
                AppOpsManager.MODE_ALLOWED -> true
                AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED -> false
                else -> null
            }
        }.getOrNull()

        override fun settingsIntent(context: Context) =
            Intent("miui.intent.action.PERMISSION_APP_EDITOR_ACTIVITY").apply {
                setPackage("com.miui.securitycenter")
                putExtra("extra_permission_id", PERMISSION_ID)
                putExtra("extra_permission_name", context.getString(R.string.wallpaper_permission_service))
            }
    }
}
