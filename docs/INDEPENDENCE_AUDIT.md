# VOID independence audit

Updated: 2026-12-25

This document tracks upstream-derived components that are still present in the repository. A component is not considered replaced merely because its directory, package, or displayed name changes.

## Current native submodules

| Path | Upstream repository | Pinned revision | Upstream license metadata | Current decision |
|---|---|---|---|---|
| `mojoexec` | `MojoLauncher/mojoexec` | `9ec4b836e93900135bad823eaac16ebc81cf6b98` | MIT; upstream LICENSE file found | Can be studied and replaced with a clean implementation. If existing source is copied or adapted, retain required MIT notice. |
| `glfw` | `MojoLauncher/glfw` | `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6` | zlib/libpng; upstream LICENSE.md found | Large window/input platform layer. Prefer upstream GLFW with a VOID-maintained Android patch set, or a separately developed backend. Do not claim authorship of upstream GLFW. |
| `sdl` | `libsdl-org/SDL` | `c63845bd49c5a7667d1de0f6134f85ed1ccc8889` | Zlib | Official upstream SDL with a VOID-maintained Android controller patch in `app_void/src/main/jni/patches/sdl-android-gamepad.patch`. Keep upstream notices and validate the patch during clean CMake configuration. |
| `NoBlocklist` | `MojoLauncher/NoBlocklist` | `f4209d4755d6af6a19fedbe578313e29ebfc45ff` | No license file or SPDX metadata found in inspected upstream revision | **Do not copy, adapt, redistribute, or rewrite from its source until the owner clarifies licensing/permission.** A clean-room implementation from independently documented behavior may be possible, subject to legal review. |

## Other known inherited integration

- Java source package `git.artdeell.mojo` remains in the Android app. It contains core launcher functionality and must be migrated file-by-file, with all imports, reflection strings, JNI bindings, manifest authorities and resource references updated together.
- Android namespace/application ID still use inherited identifiers. Changing the application ID can make Android treat the app as a different package and can break in-place updates or access to existing app data. Plan an explicit migration before changing it.
- Build scripts still reference upstream-hosted runtime and library artifacts. Each artifact needs an origin, version, checksum, license and replacement/hosting plan.
- The Android app also uses third-party libraries whose licenses and attribution must be checked independently of the three remaining native submodules.

## Required migration gates

A component can be removed only after all gates pass:

1. Inventory its public API and every call site in Java, JNI, C/C++, Gradle and CI.
2. Confirm license and redistribution rights for the current implementation and any replacement.
3. Implement the VOID-owned replacement without copying restricted source.
4. Build all affected APK variants.
5. Test install/update, login, instance creation and Minecraft launch on Android.
6. Compare runtime logs and graphics/input behavior against the current known-good build.
7. Remove the old submodule and its build wiring only after successful validation.

## Immediate next steps

1. Finish migrating the remaining MojoLauncher-hosted native integrations: GLFW and MojoExec.
2. Map MojoExec's C API and JNI call sites in the main repository; design a VOID-owned runtime bridge with a compatibility layer.
3. Inventory GLFW/SDL patches relative to their upstream projects so VOID-specific changes are explicit and maintainable.
4. Audit runtime and Maven/JitPack artifacts, including checksums and licenses.
5. Migrate Java packages only in cohesive batches with automated reference checks.

## Independence definition

VOID can become a separately maintained project while still using properly licensed third-party libraries. Independence does not require rewriting mature libraries such as GLFW or SDL from scratch; it requires clear provenance, compliant licensing, VOID-owned integration code, reproducible builds and no unnecessary runtime dependence on the former launcher project.


## Build configuration audit (2026-12-25)

The Android Gradle module still contains these direct upstream references:

| Item | Current reference | Risk / migration note |
|---|---|---|
| Java 8 runtime archive | `MojoLauncher/android-openjdk-build-multiarch`, rolling release, `jre%d-pojav.zip` | High. Pin an immutable artifact, verify checksum and license, mirror it under VOID-controlled release storage, then switch URL. Do not change the runtime layout without testing Java 8 game launch. |
| CacioCavallo artifacts | JitPack coordinates under `com.github.MojoLauncher` at commit `d0efb5aaba` and related CacioCavallo17 coordinate | High. Identify exact source commits, licenses, transitive dependencies and binary checksums. Build/publish under a VOID-controlled Maven namespace only if redistribution terms allow it. |
| OpenAL Soft Android AAR | `com.github.MojoLauncher:alsoft-android-aar:f369161d5f` | Medium/high. Identify upstream source and license; compare with official OpenAL Soft Android builds before replacing. |
| Portrait SDP/SSP | `com.github.PojavLauncherTeam:portrait-sdp`, `portrait-ssp` | Medium. These are separate upstream dependencies, not Mojo code. Keep attribution/license or replace with a maintained alternative. |
| Android gamepad / joystick / ExtendedView | Mathias-Boulay Maven coordinates | Third-party dependencies. Do not remove solely because they are not VOID-authored; verify actual usage and license first. |

### Legacy Android identifiers

The Gradle module still declares namespace `git.artdeell.mojo` and application ID `git.artdeell.mjlaunch`. These are not cosmetic strings: Android resource generation, manifest authorities, saved app data, JNI names and installed-app update identity may depend on them.

Changing them is a separate package migration. It must update the manifest, Java package declarations, generated `R` imports, JNI symbols, provider authorities, deep links, file access and any external authentication callbacks. It can also make Android install the app as a separate application instead of updating the existing one. Therefore these identifiers remain unchanged until a complete migration and data/update plan is prepared.

### CI policy during the refactor

The Android workflow is intentionally manual-only (`workflow_dispatch`) while the independence work is in progress. Each push still records source changes and commits, but does not automatically produce an APK or a GitHub Release. Run the workflow once the integrated code batch is ready for validation. This avoids spending Actions time and creating confusing releases for every small source change.

### Next implementation order

1. Replace rolling runtime download with a pinned, checksummed VOID-hosted artifact after its provenance and redistribution terms are confirmed.
2. Reproduce CacioCavallo artifacts from verified source and publish/mirror them only under their license terms.
3. Replace the Mojo-hosted OpenAL AAR with a verified compatible build.
4. Migrate package/application identifiers as one coordinated change, not a global text replacement.
5. Only then remove obsolete signing configurations and build variants after confirming no supported release path uses them.


### Runtime artifact integrity hardening (2026-12-25)

The full APK currently packages Java 8 from the upstream rolling release. The exact asset observed during this audit was:

- Asset: `jre8-pojav.zip`
- Upstream release: `MojoLauncher/android-openjdk-build-multiarch`, tag `rolling`
- SHA-256 observed from GitHub release metadata: `a97cf40dc2eb1e642c3b5188260d7c42908a8f603556cc52492bf29d03eab6b3`

The Gradle download task now verifies this digest before extracting the runtime. If the upstream rolling tag is republished with different bytes, the build fails instead of silently packaging an unreviewed runtime.

This is an integrity safeguard, **not independence**: the download still comes from MojoLauncher. The next step is to establish a VOID-controlled, license-compliant runtime artifact and switch the URL only after matching the archive layout and validating Minecraft startup.

### Obsolete signing configurations removed

The unused Mojo-era Google Play and public release signing configurations and their `gplay`/`pubRelease` build types were removed from `app_void/build.gradle`. The active workflow builds `fullDebug` and `noruntimeDebug`; no current workflow step referenced those signing variants. The debug signing configuration remains because it is required for test APK installation.


### Java runtime updater and application log identity (2026-12-25)

A source inspection found two remaining direct Mojo-era identity/origin values in the Java layer:

- `Tools.APP_NAME` was `MojoLauncher`. It is used as the Android-side log tag for launcher diagnostics. It is now `Void Laucher`; this does not alter package IDs, JNI symbols, runtime paths or Minecraft startup.
- `NewJREUtil.DOWNLOAD_URL` is `https://mojolauncher.github.io/jre-download/`. The internal runtime updater fetches version metadata and signed runtime components from this host. This is an active runtime dependency, not just a cosmetic URL. It must not be replaced with a guessed VOID URL: first reproduce the metadata format, signature bundle, per-architecture archives and update behavior, then host and verify a compatible runtime feed.

`Tools.URL_HOME` also still contains the old Mojo website URL. It is retained pending call-site tracing; changing it without confirming the UI/action that consumes it could redirect users incorrectly.

The runtime updater is therefore still a concrete blocker for full infrastructure independence.


### Runtime packaging and legacy game-storage path (2026-12-25)

A deeper read of the current Gradle configuration and `Tools.java` identified additional active compatibility boundaries:

- The **full** build variant packages Java 8 from `MojoLauncher/android-openjdk-build-multiarch` using the rolling asset `jre8-pojav.zip`. Gradle pins its SHA-256 to `a97cf40dc2eb1e642c3b5188260d7c42908a8f603556cc52492bf29d03eab6b3`. The checksum protects integrity against unexpected artifact changes, but it does not make the source or hosting infrastructure VOID-owned.
- The same Gradle configuration resolves CacioCavallo and CacioCavallo17 from the MojoLauncher JitPack coordinates. These remain active packaging dependencies and must be replaced or deliberately maintained with license-compliant provenance before infrastructure independence.
- OpenAL is still resolved as `com.github.MojoLauncher:alsoft-android-aar:f369161d5f`.
- The application storage fallback in `Tools.java` still uses `/games/PojavLauncher` on Android versions where app-specific external storage is unavailable. On modern Android, the primary path comes from `getExternalFilesDir(null)`; on older Android this legacy path may preserve access to existing Minecraft data. Renaming it without a migration/copy strategy can make users appear to lose their instances and worlds.
- `Tools.URL_HOME` is still initialized to the old Mojo website. Its consumers have not yet been proven unused or mapped to a VOID destination, so it remains unchanged pending call-site tracing.

### Practical independence boundary

The VOID can own its product identity while maintaining compatible data paths and third-party libraries. A safe migration must distinguish:
1. Branding-only strings and log tags (safe to replace after checking display use).
2. App-owned package IDs and authorities (must migrate together).
3. User data directories (require migration or a compatibility fallback).
4. External companion package IDs (must match the companion apps actually installed).
5. Third-party runtime artifacts and Maven/JitPack hosting (require source, license, reproducible build and distribution provenance).

No storage directory, runtime URL, dependency coordinate or signature-verification behavior was changed in this pass.
