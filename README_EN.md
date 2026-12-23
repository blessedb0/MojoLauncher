<div align="center">

<img src="assets/void-mark.svg" width="104" alt="VOID Launcher">

# VOID Launcher

**Minecraft: Java Edition on Android.**

An open-source Android launcher with a minimalist monochrome interface and a focus on customization.

[Português](README.md) · [Download APK](https://github.com/blessedb0/VoidLauncher/releases/latest) · [Installation](#installation) · [Building](#building)

[![Android CI](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml/badge.svg?branch=void-launcher)](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml)
[![License](https://img.shields.io/badge/license-LGPL--3.0-blue.svg)](LICENSE)

</div>

---

## About

**VOID Launcher** is an Android launcher for Minecraft: Java Edition. It is developed from the MojoLauncher codebase, which in turn uses components from PojavLauncher.

The project aims to preserve the underlying engine's core capabilities while building a distinct visual identity and improving the user experience.

## Highlights

- VOID monochrome visual identity.
- Minecraft version and instance management.
- Mod-loader installation flows, including Fabric, Quilt and Forge where supported.
- Customizable touch controls.
- Rendering and runtime integrations inherited from the upstream engine.

Compatibility and performance depend on the device, GPU, driver and Minecraft version.

## Downloads

**Latest APK:** [open Releases and download VOID Launcher](https://github.com/blessedb0/VoidLauncher/releases/latest).

Testing builds are also available in [GitHub Actions](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml?query=branch%3Avoid-launcher). Open a successful run and download `app-debug` under **Artifacts**. The `app-debug-noruntime` package does not include the runtime.

APK files belong in Releases/Artifacts rather than the source tree, keeping large binaries out of Git history.

## Installation

1. Download the `app-debug` artifact.
2. Extract the ZIP file.
3. Open the APK on Android and allow installation when prompted.
4. Launch VOID Launcher and follow the in-app instructions.

Only install APKs obtained from this official repository. Test builds may contain bugs and are not stable releases.

## Building

### Requirements

- Git with submodule support.
- JDK 17.
- Android SDK (compile SDK 36).
- Android NDK 29.0.14206865.
- The Gradle Wrapper included in this repository.

### Clone the repository

```bash
git clone --recurse-submodules https://github.com/blessedb0/VoidLauncher.git
cd VoidLauncher
git checkout void-launcher
```

If you already cloned without submodules:

```bash
git submodule update --init --recursive
```

### Build the debug APK

Linux or macOS:

```bash
./gradlew :app_void:assembleFullDebug
```

Windows:

```powershell
.\gradlew.bat :app_mojo:assembleFullDebug
```

Output:

```
app_void/build/outputs/apk/full/debug/app_void-full-debug.apk
```

To build the variant without the bundled runtime:

```bash
./gradlew :app_mojo:assembleNoruntimeDebug
```

### Signed builds

Debug builds use the included development signing configuration. Publishing builds require private keystores and passwords supplied locally or through CI secrets. These files are not distributed in this repository; never commit keystores, passwords or tokens.

## Repository layout

| Path | Contents |
| --- | --- |
| `.github/workflows/` | Build automation and continuous integration |
| `app_void/` | Android application, UI, launcher logic and native integration |
| `forge_installer/` | Supporting Forge installer module |
| `assets/` | VOID visual identity |
| `.github/workflows/` | Builds, checks and APK publishing |
| `gradle/` | Gradle Wrapper |
| `docs/` | Technical project documentation |

Derived native components retain their directories and license notices for compatibility.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for bug reports and pull request guidelines.

## Development status

VOID Launcher is under active development. Features may change between builds. Report bugs through [Issues](https://github.com/blessedb0/VoidLauncher/issues).

When filing a report, include your device model, Android version, launcher build, Minecraft version and loader (if relevant), and reproducible steps. Remove personal information from logs and screenshots.

## Credits and licensing

VOID Launcher is a derivative work and retains components from earlier projects. Copyright notices, attributions and third-party licenses must be preserved.

- [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)
- [GNU LGPL v3](https://www.gnu.org/licenses/lgpl-3.0.html) — also see [LICENSE](LICENSE) and each component's notices.

## Disclaimer

Minecraft is a trademark of Mojang Studios. This project is independent and is not affiliated with, associated with or endorsed by Mojang Studios or Microsoft.
