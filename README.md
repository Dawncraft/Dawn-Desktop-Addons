<p align="center">
  <img src="./app_icon.png" width="96" height="96" alt="Dawn Desktop Addons">
</p>

<h1 align="center">曙光桌面小部件</h1>

<p align="center">Android 动态壁纸、桌面小组件与快捷开关</p>

<p align="center">
  <a href="./app/build.gradle.kts"><img src="https://img.shields.io/badge/Android-7.0%2B-2E9260?logo=android&amp;logoColor=white&amp;style=for-the-badge" height="24" alt="Android 7.0+"></a>
  <a href="./gradle/libs.versions.toml"><img src="https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&amp;logoColor=white&amp;style=for-the-badge" height="24" alt="Kotlin 2.5.0"></a>
  <a href="./app/src/main/java/io/github/dawncraft/desktopaddons/ui"><img src="https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&amp;logoColor=white&amp;style=for-the-badge" height="24" alt="Jetpack Compose"></a>
  <a href="./LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-2563B8?style=for-the-badge" height="24" alt="GPLv3"></a>
</p>

<p align="center">
  <strong>简体中文</strong> · <a href="./README.en.md">English</a>
</p>

## 功能特性

- **壁纸编辑器**支持分层编辑图片、Live2D 和 3D 模型，可设置背景、镜头与光照。
- **模型导入**支持 `.glb` 和 `.gltf` 文件。Live2D 模型和带外部资源的 3D 模型需将完整目录打包为 ZIP 后导入。
- **动态壁纸**支持触摸交互、滑屏视差和陀螺仪视差，可通过 JavaScript 自定义动画和交互逻辑。
- **一言小组件**每日自动更新，支持点击刷新，也可按编号固定曙光工艺提供的句子。
- **快捷开关**可在锁屏通知中切换勿扰模式，在快捷设置面板中切换 5G 和布局边界显示。

## 兼容性与权限

支持 Android 7.0（API 24）及以上版本，适配 `arm64-v8a` 和 `x86_64`。

| 功能 | 使用条件 |
| --- | --- |
| 锁屏勿扰开关 | 允许发送通知并授予勿扰模式访问权限 |
| 5G 开关 | 适用于部分小米、Redmi、华为和荣耀机型，其中华为和荣耀需额外授权 |
| 显示布局边界 | 开启开发者选项并授予额外权限 |

需要额外授权时，可在「设置 → 授权模式」中选择 Shizuku、Root 或系统权限。

## 从源码构建

构建需要 JDK 21 和 Android SDK Platform 37.2。

因协议要求 Live2D 动态壁纸原型仅提供源码，需要额外将以下两个运行库放入 `framework/libs/`：

| 文件 | 来源 |
| --- | --- |
| `live2d_android.jar` | 已获授权的 Cubism 2 Android SDK。[官方已停止提供 Cubism 2.1 SDK 下载](https://help.live2d.com/zh-CHS/other/other_20/) |
| `Live2DCubismCore.aar` | [Cubism SDK for Java](https://www.live2d.com/zh-CHS/sdk/download/java/) 中的 Cubism 5 Core |

在项目根目录构建调试版 APK。

```sh
# Linux / macOS
sh gradlew :app:assembleDebug
```

```powershell
# Windows
.\gradlew.bat :app:assembleDebug
```

输出路径为 `app/build/outputs/apk/debug/app-debug.apk`。

## 致谢

- [一言（Hitokoto）](https://hitokoto.cn/)和曙光工艺提供句子服务。
- [Miuix](https://github.com/compose-miuix-ui/miuix) 提供界面组件、图标和主题。
- [Shizuku](https://github.com/RikkaApps/Shizuku) 提供系统服务访问支持。
- [libsu](https://github.com/topjohnwu/libsu) 支持以 Root 权限运行服务。
- 5G 开关的设计参考了 FiveGSwitcher。

## 开源许可

本项目由曙光工艺工作室维护，自有代码采用 [GNU GPL v3.0](./LICENSE)。模型、贴图和动作等素材遵循各自的授权条款。

`framework` 中的 Live2D 代码版权归 Live2D Inc. 所有。Cubism 2 遵循原 SDK 条款，Cubism 5 Java Framework 适用 [Live2D Open Software 许可](https://www.live2d.com/eula/live2d-open-software-license-agreement_cn.html)，Cubism Core 适用 [Live2D Proprietary Software 许可](https://www.live2d.com/eula/live2d-proprietary-software-license-agreement_cn.html)。

发布含 Live2D 功能的应用前，请查阅 [Cubism SDK 发行许可](https://www.live2d.com/zh-CHS/sdk/license/)和[可扩展应用的审查与签约要求](https://www.live2d.com/zh-CHS/sdk/license/expandable/)。
