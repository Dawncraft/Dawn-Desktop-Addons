package io.github.dawncraft.desktopaddons

import android.content.Context
import android.os.Build
import com.tencent.mmkv.MMKV
import io.github.dawncraft.desktopaddons.data.AppDarkMode
import io.github.dawncraft.desktopaddons.data.AppPageTransition
import io.github.dawncraft.desktopaddons.data.AppThemeStyle
import io.github.dawncraft.desktopaddons.data.SentenceWidgetConfig
import io.github.dawncraft.desktopaddons.data.UiSettings
import io.github.dawncraft.desktopaddons.service.PrivilegeProvider
import io.github.dawncraft.desktopaddons.wallpaper.data.ImportedAsset
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperPresets
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperScene
import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object AppStorage {
    private const val KEY_MIGRATED = "migrated_from_sp"
    private const val KEY_KEEP_ALIVE = "keep_alive"
    private const val KEY_ZEN_MODE_SWITCH = "zen_mode_switch"
    private const val KEY_PRIVILEGE_PROVIDER = "privilege_provider"
    private const val KEY_RESTORE_ROOT_ACCESS = "restore_root_access"
    private const val KEY_TOKEN = "token"
    private const val KEY_REFRESH_TIMER = "refresh_timer"
    private const val KEY_USERNAME = "username"

    private const val KEY_UI_THEME_STYLE = "ui_theme_style"
    private const val KEY_UI_DARK_MODE = "ui_dark_mode"
    private const val KEY_UI_LIQUID_GLASS = "ui_liquid_glass"
    private const val KEY_UI_MONET_COLOR = "ui_monet_enabled"
    private const val KEY_UI_FLOATING_NAV = "ui_floating_nav"
    private const val KEY_UI_PAGE_TRANSITION = "ui_page_transition"

    private const val KEY_ACTIVE_SCENE_ID = "active_scene_id"
    private const val KEY_SCENES_JSON = "scenes_json"
    private const val KEY_IMPORTED_ASSETS_JSON = "imported_assets_json"
    private const val KEY_WALLPAPER_SETTINGS = "wallpaper_settings"
    private const val KEY_WALLPAPER_REVISION = "wallpaper_revision"

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private lateinit var settingsKv: MMKV
    private lateinit var widgetKv: MMKV
    private lateinit var wallpaperKv: MMKV

    private val _uiSettings = MutableStateFlow(UiSettings())
    val uiSettings: StateFlow<UiSettings> = _uiSettings.asStateFlow()

    private val _activeSceneIdFlow = MutableStateFlow(WallpaperPresets.scenes.first().id)
    val activeSceneIdFlow: StateFlow<String> = _activeSceneIdFlow.asStateFlow()

    private val _wallpaperSettings = MutableStateFlow(WallpaperSettings())
    val wallpaperSettings: StateFlow<WallpaperSettings> = _wallpaperSettings.asStateFlow()

    private val _savedScenesFlow = MutableStateFlow<List<WallpaperScene>>(emptyList())
    val savedScenesFlow: StateFlow<List<WallpaperScene>> = _savedScenesFlow.asStateFlow()

    private val _importedAssetsFlow = MutableStateFlow<List<ImportedAsset>>(emptyList())
    val importedAssetsFlow: StateFlow<List<ImportedAsset>> = _importedAssetsFlow.asStateFlow()

    fun init(context: Context) {
        MMKV.initialize(context)
        settingsKv = MMKV.mmkvWithID("settings", MMKV.MULTI_PROCESS_MODE)
        widgetKv = MMKV.mmkvWithID("sentence_widgets", MMKV.MULTI_PROCESS_MODE)
        wallpaperKv = MMKV.mmkvWithID("wallpaper_scenes", MMKV.MULTI_PROCESS_MODE)

        if (!settingsKv.decodeBool(KEY_MIGRATED, false)) {
            val spName = "${context.packageName}_preferences"
            val oldSp = context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            if (oldSp.all.isNotEmpty()) {
                settingsKv.importFromSharedPreferences(oldSp)
                oldSp.edit().clear().apply()
            }
            settingsKv.encode(KEY_MIGRATED, true)
        }

        _uiSettings.value = loadUiSettings()
        _activeSceneIdFlow.value = activeSceneId
        _wallpaperSettings.value = loadWallpaperSettings()
        _savedScenesFlow.value = loadSavedScenes()
        _importedAssetsFlow.value = loadImportedAssets()
    }

    var keepAlive: Boolean
        get() = settingsKv.decodeBool(KEY_KEEP_ALIVE, false)
        set(value) {
            settingsKv.encode(KEY_KEEP_ALIVE, value)
        }

    var zenModeSwitch: Boolean
        get() = settingsKv.decodeBool(KEY_ZEN_MODE_SWITCH, false)
        set(value) {
            settingsKv.encode(KEY_ZEN_MODE_SWITCH, value)
        }

    var privilegeProvider: PrivilegeProvider?
        get() {
            if (!settingsKv.containsKey(KEY_PRIVILEGE_PROVIDER)) return null
            val id = settingsKv.decodeInt(KEY_PRIVILEGE_PROVIDER, PrivilegeProvider.None.id)
            return PrivilegeProvider.entries.firstOrNull { it.id == id } ?: PrivilegeProvider.None
        }
        set(value) {
            if (value == null) settingsKv.removeValueForKey(KEY_PRIVILEGE_PROVIDER)
            else settingsKv.encode(KEY_PRIVILEGE_PROVIDER, value.id)
            restoreRootAccess = false
        }

    var restoreRootAccess: Boolean
        get() = settingsKv.decodeBool(KEY_RESTORE_ROOT_ACCESS, false)
        set(value) {
            settingsKv.encode(KEY_RESTORE_ROOT_ACCESS, value)
        }

    var username: String?
        get() = settingsKv.decodeString(KEY_USERNAME, null)
        set(value) {
            if (value == null) settingsKv.removeValueForKey(KEY_USERNAME)
            else settingsKv.encode(KEY_USERNAME, value)
        }

    var activeSceneId: String
        get() = wallpaperKv.decodeString(KEY_ACTIVE_SCENE_ID, null) ?: WallpaperPresets.scenes.first().id
        set(value) {
            wallpaperKv.encode(KEY_ACTIVE_SCENE_ID, value)
            bumpWallpaperRevision()
            _activeSceneIdFlow.value = value
        }

    val wallpaperRevision: Long
        get() = wallpaperKv.decodeLong(KEY_WALLPAPER_REVISION, 0L)

    fun bumpWallpaperRevision() {
        wallpaperKv.encode(KEY_WALLPAPER_REVISION, System.currentTimeMillis())
    }

    fun hasToken(): Boolean = settingsKv.containsKey(KEY_TOKEN)

    fun getToken(): String? = settingsKv.decodeString(KEY_TOKEN, null)

    fun setToken(token: String) {
        settingsKv.encode(KEY_TOKEN, token)
        settingsKv.encode(KEY_REFRESH_TIMER, System.currentTimeMillis())
    }

    fun removeToken() {
        settingsKv.removeValueForKey(KEY_TOKEN)
        settingsKv.removeValueForKey(KEY_REFRESH_TIMER)
    }

    fun needRefresh(): Boolean {
        val refreshTimer = settingsKv.decodeLong(KEY_REFRESH_TIMER, 0L)
        return hasToken() && System.currentTimeMillis() - refreshTimer > 86_400_000L
    }

    fun updateUiSettings(transform: (UiSettings) -> UiSettings) {
        val updated = transform(_uiSettings.value)
        settingsKv.encode(KEY_UI_THEME_STYLE, updated.themeStyle.ordinal)
        settingsKv.encode(KEY_UI_DARK_MODE, updated.darkMode.ordinal)
        settingsKv.encode(KEY_UI_LIQUID_GLASS, updated.liquidGlass)
        settingsKv.encode(KEY_UI_MONET_COLOR, updated.monetColor)
        settingsKv.encode(KEY_UI_FLOATING_NAV, updated.floatingNavBar)
        settingsKv.encode(KEY_UI_PAGE_TRANSITION, updated.pageTransition.ordinal)
        _uiSettings.value = updated
    }

    private fun loadUiSettings(): UiSettings {
        val styleIdx = settingsKv.decodeInt(KEY_UI_THEME_STYLE, 0)
        val darkIdx = settingsKv.decodeInt(KEY_UI_DARK_MODE, 0)
        val transIdx = settingsKv.decodeInt(KEY_UI_PAGE_TRANSITION, 0)
        val defaultGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        return UiSettings(
            themeStyle = AppThemeStyle.entries.getOrElse(styleIdx) { AppThemeStyle.Miui },
            darkMode = AppDarkMode.entries.getOrElse(darkIdx) { AppDarkMode.System },
            liquidGlass = settingsKv.decodeBool(KEY_UI_LIQUID_GLASS, defaultGlass),
            monetColor = settingsKv.decodeBool(KEY_UI_MONET_COLOR, true),
            floatingNavBar = settingsKv.decodeBool(KEY_UI_FLOATING_NAV, true),
            pageTransition = AppPageTransition.entries.getOrElse(transIdx) { AppPageTransition.Miuix },
        )
    }

    fun loadWallpaperSettings(): WallpaperSettings {
        val raw = wallpaperKv.decodeString(KEY_WALLPAPER_SETTINGS, null) ?: return WallpaperSettings()
        return runCatching { json.decodeFromString<WallpaperSettings>(raw) }.getOrDefault(WallpaperSettings())
    }

    fun updateWallpaperSettings(transform: (WallpaperSettings) -> WallpaperSettings) {
        val updated = transform(_wallpaperSettings.value)
        wallpaperKv.encode(KEY_WALLPAPER_SETTINGS, json.encodeToString(updated))
        bumpWallpaperRevision()
        _wallpaperSettings.value = updated
    }

    fun loadSavedScenes(): List<WallpaperScene> {
        val raw = wallpaperKv.decodeString(KEY_SCENES_JSON, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<WallpaperScene>>(raw) }.getOrDefault(emptyList())
    }

    fun saveScenes(scenes: List<WallpaperScene>) {
        wallpaperKv.encode(KEY_SCENES_JSON, json.encodeToString(scenes))
        bumpWallpaperRevision()
        _savedScenesFlow.value = scenes
    }

    fun loadImportedAssets(): List<ImportedAsset> {
        val raw = wallpaperKv.decodeString(KEY_IMPORTED_ASSETS_JSON, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ImportedAsset>>(raw) }.getOrDefault(emptyList())
    }

    fun saveImportedAssets(assets: List<ImportedAsset>) {
        wallpaperKv.encode(KEY_IMPORTED_ASSETS_JSON, json.encodeToString(assets))
        _importedAssetsFlow.value = assets
    }

    fun getWidgetConfig(appWidgetId: Int): SentenceWidgetConfig? {
        val raw = widgetKv.decodeString(appWidgetId.toString(), null) ?: return null
        return runCatching { json.decodeFromString<SentenceWidgetConfig>(raw) }.getOrNull()
    }

    fun saveWidgetConfig(config: SentenceWidgetConfig) {
        widgetKv.encode(config.id.toString(), json.encodeToString(config))
    }

    fun deleteWidgetConfig(appWidgetId: Int) {
        widgetKv.removeValueForKey(appWidgetId.toString())
    }
}
