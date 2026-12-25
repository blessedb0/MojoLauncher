# Android package-query and runtime discovery audit

Updated: 2026-12-25

This audit records the package identifiers declared in the Android manifest's `<queries>` block. These identifiers are used for Android package-visibility checks and must not be confused with the VOID application's own package ID.

## Manifest queries currently present

| Package | Likely role | Migration decision |
|---|---|---|
| `git.mojo.ffmpeg` | Optional FFmpeg companion app | Trace the runtime detection/launch call before changing. |
| `git.mojo.angle` | ANGLE renderer companion | Retain until renderer discovery and user selection are migrated. |
| `git.mojo.zink` | Zink/Vulkan translation companion | Retain until renderer discovery and user selection are migrated. |
| `git.mojo.mesa` | Mesa companion package | Retain until renderer discovery and user selection are migrated. |
| `git.artdeell.mojo` | Legacy app package visibility | Determine whether this is used for self/legacy-install detection; remove only after tracing all callers. |
| `git.artdeell.mojo.debug` | Legacy debug app package visibility | Determine whether update/migration detection still needs it. |
| `git.artdeell.mojo.pub` | Legacy public app package visibility | Determine whether public-build coexistence or migration detection needs it. |
| `git.mojo.natives` | Native companion package | Trace installation/discovery path before replacing. |

The labels above are functional hypotheses based on package names, not proof of actual runtime use. They are deliberately marked for source tracing.

## Important distinction

The app's own Gradle `applicationId` is `git.artdeell.mjlaunch`, while the manifest query list contains several separate companion package IDs. Renaming the app ID does not imply that external renderer package IDs should be renamed: those names identify separately installed applications and must match the packages actually published by their maintainers.

## Required source trace before cleanup

For every query package, search Java/Kotlin and native code for:

- `getPackageInfo`, `getApplicationInfo`, `PackageManager` and package visibility checks.
- Explicit `Intent` package/component names.
- Renderer discovery, availability and installation flows.
- Runtime/native library loading and companion-app handoff.
- Upgrade, import/export and legacy-install migration logic.

Only remove a query when the matching package is no longer detected or launched by any supported flow. If VOID replaces a companion app, update its published package ID and all callers together.

## Safe migration boundary

The manifest query list was not changed in this audit. Removing entries without a full call-site trace could silently hide an installed renderer from Android 11+ package visibility and make a working renderer appear unavailable.
