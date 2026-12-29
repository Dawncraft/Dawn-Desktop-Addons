package io.github.dawncraft.desktopaddons.wallpaper.data

import io.github.dawncraft.desktopaddons.wallpaper.script.PresetScripts

internal object WallpaperPresets {
    private val phaseBeam: Model3DItem = Model3DItem(
        id = "tpl_phase_beam",
        name = "镭光",
        assetPath = "models/phase_beam.glb",
        isAsset = true,
        animationIndex = 0,
        autoAnimate = false,
        autoRotateSpeed = 0f,
    )

    private val goodMorning: Model3DItem = Model3DItem(
        id = "tpl_good_morning",
        name = "早安",
        assetPath = "models/good_morning.glb",
        isAsset = true,
        animationIndex = 0,
        autoAnimate = true,
        autoRotateSpeed = 0f,
    )

    private val stillLife: Model3DItem = Model3DItem(
        id = "tpl_still_life_3d",
        name = "3D 静物",
        assetPath = "models/still_life_3d.glb",
        isAsset = true,
        autoAnimate = false,
        autoRotateSpeed = 0f,
    )

    private val starryNight: Model3DItem = Model3DItem(
        id = "tpl_starry_night",
        name = "星夜观测台",
        assetPath = "models/starry_night.glb",
        isAsset = true,
        autoAnimate = true,
        autoRotateSpeed = 0f,
    )

    val models: List<Model3DItem> = listOf(
        phaseBeam,
        goodMorning,
        stillLife,
        starryNight,
    )

    val scenes: List<WallpaperScene> = listOf(
        WallpaperScene(
            id = "preset_phase_beam",
            name = "镭光",
            isPreset = true,
            background = SceneBackground.SolidColor(0xFF0A0620L),
            camera = SceneCamera(
                distance = 2.65f,
                fov = 45f,
                mode = CameraControlMode.FIXED,
                scrollRange = 0.08f,
                fitMode = CameraFitMode.COVER,
            ),
            items = listOf(
                phaseBeam.copy(
                    id = "item_phase_beam",
                    transform = Transform3D(x = 0f, y = 0f, z = 0f, scale = 1f),
                ),
            ),
            script = PresetScripts.phaseBeam,
        ),
        WallpaperScene(
            id = "preset_good_morning",
            name = "早安",
            isPreset = true,
            background = SceneBackground.SolidColor(0xFF1A2E05L),
            camera = SceneCamera(
                distance = 2.65f,
                fov = 43.99f,
                mode = CameraControlMode.FIXED,
                scrollRange = 0.08f,
                fitMode = CameraFitMode.COVER,
            ),
            items = listOf(
                goodMorning.copy(
                    id = "item_good_morning",
                    transform = Transform3D(x = 0f, y = 0f, z = 0f, scale = 1.24f),
                ),
            ),
            script = PresetScripts.goodMorning,
        ),
        WallpaperScene(
            id = "preset_still_life_3d",
            name = "3D 静物",
            isPreset = true,
            background = SceneBackground.Image("backgrounds/still_life_bg.jpg", isAsset = true),
            camera = SceneCamera(distance = 2.9f, pitch = 8f, fov = 38f, mode = CameraControlMode.ORBIT, scrollRange = 0.18f, gyroRange = 0.16f),
            items = listOf(
                stillLife.copy(
                    id = "item_still_life_3d",
                    transform = Transform3D(x = 0f, y = -0.02f, z = 0f, scale = 0.96f),
                ),
            ),
            script = PresetScripts.stillLife,
        ),
    )
}
