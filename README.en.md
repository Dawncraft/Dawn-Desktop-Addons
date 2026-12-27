<p align="center">
  <img src="./app_icon.png" width="96" height="96" alt="Dawn Desktop Addons">
</p>

<h1 align="center">Dawn Desktop Addons</h1>

<p align="center">Interactive live wallpapers, app widgets, and quick settings tiles for Android</p>

<p align="center">
  <a href="./app/build.gradle.kts"><img src="https://img.shields.io/badge/Android-7.0%2B-2E9260?logo=android&amp;logoColor=white&amp;style=for-the-badge" height="24" alt="Android 7.0+"></a>
  <a href="./gradle/libs.versions.toml"><img src="https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&amp;logoColor=white&amp;style=for-the-badge" height="24" alt="Kotlin 2.5.0"></a>
  <a href="./app/src/main/java/io/github/dawncraft/desktopaddons/ui"><img src="https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&amp;logoColor=white&amp;style=for-the-badge" height="24" alt="Jetpack Compose"></a>
  <a href="./LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-2563B8?style=for-the-badge" height="24" alt="GPLv3"></a>
</p>

<p align="center">
  <a href="./README.md">简体中文</a> · <strong>English</strong>
</p>

## Features

- The **wallpaper editor** layers images, Live2D models, and 3D models over still or video backgrounds, with controls for lighting and camera position.
- **Model imports** support standalone `.glb` and `.gltf` files. For Live2D models and 3D models with external assets, import the entire model folder as a ZIP archive.
- **Live wallpapers** respond to touch and use home screen scrolling and device motion to create parallax effects. JavaScript can customize animations and gesture handling.
- The **quote widget** updates daily or on tap. Quotes from Dawncraft can also be pinned by ID.
- **Quick controls** include a lock screen notification for Do Not Disturb and Quick Settings tiles for 5G and layout bounds.

## Compatibility and permissions

Dawn Desktop Addons supports Android 7.0 (API 24) and later on `arm64-v8a` and `x86_64`.

| Feature | Requirements |
| --- | --- |
| Lock screen Do Not Disturb switch | Notification permission and Do Not Disturb access |
| 5G tile | Available on select Xiaomi, Redmi, Huawei, and Honor devices. Huawei and Honor devices require elevated access. |
| Show layout bounds | Developer options enabled and elevated access |

For features that require elevated access, select Shizuku, Root, or System under **Settings → Authorization mode**.

## Build from source

Building the app requires JDK 21 and Android SDK Platform 37.2.

Due to licensing requirements, the Live2D wallpaper prototype is distributed in source form only. Place both runtime libraries listed below in `framework/libs/` before building.

| File | Source |
| --- | --- |
| `live2d_android.jar` | A licensed copy of the Cubism 2 SDK for Android. [Live2D has discontinued Cubism 2.1 SDK downloads](https://help.live2d.com/en/other/other_20/). |
| `Live2DCubismCore.aar` | Cubism 5 Core from the [Cubism SDK for Java](https://www.live2d.com/en/sdk/download/java/) |

Build the debug APK from the project root.

```sh
# Linux / macOS
sh gradlew :app:assembleDebug
```

```powershell
# Windows
.\gradlew.bat :app:assembleDebug
```

Gradle writes the APK to `app/build/outputs/apk/debug/app-debug.apk`.

## Acknowledgments

- [Hitokoto](https://hitokoto.cn/) and Dawncraft provide the quotes.
- [Miuix](https://github.com/compose-miuix-ui/miuix) provides UI components, icons, and themes.
- [Shizuku](https://github.com/RikkaApps/Shizuku) enables access to system services.
- [libsu](https://github.com/topjohnwu/libsu) enables the app to run services as root.
- FiveGSwitcher inspired the 5G tile.

## Licenses

Dawncraft Studio maintains this project and licenses its own code under the [GNU GPL v3.0](./LICENSE). Models, textures, and motions have their own licenses.

Live2D Inc. holds the copyright to the Live2D code in `framework`. The original SDK terms apply to Cubism 2. The Cubism 5 Java Framework uses the [Live2D Open Software License](https://www.live2d.com/eula/live2d-open-software-license-agreement_en.html) and Cubism Core uses the [Live2D Proprietary Software License](https://www.live2d.com/eula/live2d-proprietary-software-license-agreement_en.html).

Before publishing an app with Live2D support, review the [Cubism SDK Release License](https://www.live2d.com/en/sdk/license/) and the [requirements for expandable applications](https://www.live2d.com/en/sdk/license/expandable/).
