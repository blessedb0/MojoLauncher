<h1 align="center">VOID Launcher</h1>

<p align="center">
  <strong>Minecraft: Java Edition on Android.</strong><br>
  A mobile launcher with a focused black-and-white interface.
</p>

<p align="center">
  <img src="app_mojo/src/main/res/drawable/void_mark.xml" width="88" alt="VOID geometric mark">
</p>

## About

VOID Launcher is an Android launcher project for Minecraft: Java Edition. This repository is currently built on the MojoLauncher codebase, itself based on PojavLauncher. The project preserves the upstream Minecraft runtime, native rendering integrations, instance handling and installation flows while developing a distinct VOID identity and user experience.

The goal is a complete, usable launcher—not a static interface mockup.

## Project direction

- VOID visual identity: black surfaces, white typography and the approved geometric V mark.
- Mobile-first home screen in portrait and landscape.
- Existing Minecraft Java version and instance management.
- Automatic Java runtime selection supported by the underlying engine.
- Existing Forge/Fabric installation flows and compatible mod-loader support.
- Custom touch controls and renderer configuration inherited from the engine.
- Clear diagnostics and a reproducible Android build.

Feature availability remains dependent on the underlying engine, Android device, GPU driver and Minecraft version. Performance claims must be validated on real devices.

## Build

The debug APK is built with:

```bash
gradle :app_mojo:assembleFullDebug
```

The repository's Android toolchain uses JDK 17, Gradle 8.14.5, Android SDK 36 and NDK 29.0.14206865.

A GitHub Actions workflow is provided at `.github/workflows/void-android.yml`. When enabled, it builds the full-runtime debug APK and uploads it as the `void-launcher-debug-apk` workflow artifact.

## Development branch

The active VOID development branch is `void-launcher`. The upstream baseline branch is `v3_openjdk`.

## Upstream attribution and licensing

VOID Launcher is a derivative work. It retains and builds upon MojoLauncher and PojavLauncher and their respective third-party components. Their copyright notices, license texts and applicable source-distribution obligations must remain intact.

The repository's upstream license is **GNU Lesser General Public License v3.0 (LGPL-3.0)**. Third-party components may have separate licenses; consult the included license files and upstream notices before redistribution.

- [MojoLauncher upstream](https://github.com/MojoLauncher/MojoLauncher)
- [PojavLauncher upstream](https://github.com/PojavLauncherTeam/PojavLauncher)
- [LGPL-3.0](https://www.gnu.org/licenses/lgpl-3.0.html)

## Status

The VOID branding and responsive home-screen work are in development. A successful build and on-device test are required before calling an APK ready for installation or public distribution.
