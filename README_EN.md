<div align="center">

<img src="assets/void-mark.svg" width="104" alt="VOID Launcher">

# VOID Launcher

**Minecraft: Java Edition on Android.**

An open-source Android launcher focused on a distinctive monochrome interface, instance management and an integrated content experience.

[Português](README.md) · [Downloads](#downloads) · [Installation](#installation) · [Building](#building) · [License](#license)

[![Android CI](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml/badge.svg?branch=void-launcher)](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml)
[![License](https://img.shields.io/badge/license-LGPL--3.0-blue.svg)](LICENSE)

</div>

---

## About

**VOID Launcher** is an Android application for running Minecraft: Java Edition. Its current implementation combines original VOID features with adapted and third-party components. The project is progressively replacing inherited implementation details with maintained VOID modules.

## Features

- VOID monochrome interface.
- Minecraft instance and version management.
- Integrated catalog for mods, shaders, resource packs and modpacks.
- Mod-loader installation flows where supported by the selected Minecraft version.
- Customizable touch controls.
- Android rendering and runtime integration.

Compatibility and performance depend on the device, GPU, driver and Minecraft version.

## Downloads

**Testing APK builds:**

1. Open [GitHub Actions](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml?query=branch%3Avoid-launcher).
2. Select the latest run marked **Success** on `void-launcher`.
3. Under **Artifacts**, download `app-debug` for the full APK.
4. Extract the ZIP and install the APK on Android.

The `app-debug-noruntime` artifact does not include the bundled runtime and is not recommended for most users.

> Actions artifacts are test builds and may expire. Stable versions are published under [Releases](https://github.com/blessedb0/VoidLauncher/releases).

## Installation

1. Download the `app-debug` artifact or a release APK.
2. Extract the artifact ZIP if necessary.
3. Open the APK on Android and allow installation when prompted.
4. Launch VOID and follow the in-app instructions.

Only install APKs obtained from this official repository. Test builds may contain bugs.

## Building

### Requirements

- Git with submodule support.
- JDK 17.
- Android SDK (compile SDK 36).
- Android NDK 29.0.14206865.
- The Gradle Wrapper included in this repository.

### Clone

```bash
git clone --recurse-submodules https://github.com/blessedb0/VoidLauncher.git
cd VoidLauncher
git checkout void-launcher
```

Initialize or update submodules:

```bash
git submodule update --init --recursive
```

### Build the full debug APK

Linux or macOS:

```bash
./gradlew :app_void:assembleFullDebug
```

Windows:

```powershell
.\\gradlew.bat :app_void:assembleFullDebug
```

Output:

```
app_void/build/outputs/apk/full/debug/app_void-full-debug.apk
```

Build without the bundled runtime:

```bash
./gradlew :app_void:assembleNoruntimeDebug
```

## Repository layout

| Path | Purpose |
| --- | --- |
| `.github/workflows/` | Build automation and CI |
| `app_void/` | Android application |
| `assets/` | VOID visual assets |
| `glfw/`, `sdl/`, `mojoexec/`, `NoBlocklist/` | Native and compatibility components currently used by the build |
| `forge_installer/` | Forge installation component |
| `gradle/` | Gradle wrapper and build configuration |

Some components are external or derived and retain their own upstream licenses and notices. See [third-party notices](app_void/src/main/assets/licenses) and [LICENSE](LICENSE).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Before changing runtime, rendering, native integration or dependency code, document the affected call paths and verify both build and launch behavior.

## Bug reports

Use [Issues](https://github.com/blessedb0/VoidLauncher/issues). Include the device model, Android version, VOID build, Minecraft version and loader, and reproducible steps. Remove personal information, tokens and account details from logs.

## Credits and licensing

VOID is being developed as an independent project while it still contains adapted code and third-party components from earlier open-source projects. Required copyright notices, attribution and license texts must remain with the relevant code.

- [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher) — upstream source for components still being replaced or maintained.
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) — upstream ancestry of certain components.
- [GNU LGPL v3](https://www.gnu.org/licenses/lgpl-3.0.html) — see [LICENSE](LICENSE) and the notices shipped with each component.

Minecraft is a trademark of Mojang Studios. VOID is not affiliated with or endorsed by Mojang Studios or Microsoft.
