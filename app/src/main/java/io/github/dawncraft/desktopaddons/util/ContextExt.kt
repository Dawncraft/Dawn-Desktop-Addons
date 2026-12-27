package io.github.dawncraft.desktopaddons.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ComponentInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import io.github.dawncraft.desktopaddons.service.PrivilegeService

val Context.packageInfo: PackageInfo?
    get() = runCatching { packageManager.getPackageInfo(packageName, 0) }.getOrNull()

@Suppress("DEPRECATION")
fun Context.isComponentEnabled(componentName: ComponentName): Boolean {
    val pm = packageManager
    return when (pm.getComponentEnabledSetting(componentName)) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
        else -> runCatching {
            val flags = PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_DISABLED_COMPONENTS
            val info = pm.getPackageInfo(componentName.packageName, flags)
            val components = buildList<ComponentInfo> {
                info.activities?.let(::addAll)
                info.services?.let(::addAll)
            }
            components.firstOrNull { it.name == componentName.className }?.isEnabled == true
        }.getOrDefault(false)
    }
}

fun Context.setComponentEnabled(componentName: ComponentName, enabled: Boolean) {
    if (isComponentEnabled(componentName) == enabled) return
    packageManager.setComponentEnabledSetting(
        componentName,
        if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )
}

suspend fun Context.isDevelopmentSettingsEnabled(privilegeService: PrivilegeService): Boolean {
    val key = Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
        privilegeService.getGlobalSetting(key) == "1"
    } else {
        Settings.Global.getInt(contentResolver, key, 0) == 1
    }
}

fun Context.openUrl(url: String, newTask: Boolean = false) {
    val customTabsIntent = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_SYSTEM)
        .build()
    if (newTask) {
        customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    customTabsIntent.launchUrl(this, url.toUri())
}

fun Context.copyToClipboard(text: String) {
    val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText(packageName, text))
}

fun Context.toast(msg: String) {
    val duration = if (msg.length < 15) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
    Toast.makeText(this, msg, duration).show()
}

fun Context.toast(@StringRes resId: Int) {
    toast(getString(resId))
}
