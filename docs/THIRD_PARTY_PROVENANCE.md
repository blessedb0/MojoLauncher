# Third-party component provenance and license review

Updated: 2026-12-25

This inventory separates upstream components from VOID-authored integration code. A dependency is not considered VOID-owned merely because the app brands it as VOID.

| Component | Upstream repository / coordinates | Declared license / status | VOID action required |
|---|---|---|---|
| GLFW Android backend | `MojoLauncher/glfw`, pinned submodule commit `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6` | Zlib | Keep copyright and license notices. Extract VOID-specific changes into a documented patch set or maintained fork. |
| MojoExec | `MojoLauncher/mojoexec`, pinned commit `9ec4b836e93900135bad823eaac16ebc81cf6b98` | MIT | Map API/JNI use, then replace the bridge incrementally with a VOID-owned implementation. Retain MIT notices for any reused code. |
| SDL | `libsdl-org/SDL`, pinned upstream commit `c63845bd49c5a7667d1de0f6134f85ed1ccc8889` | Zlib | Use the official upstream source and keep the SDL license. VOID's small Android controller integration is maintained as a patch in this repository. |
| NoBlocklist | `MojoLauncher/NoBlocklist`, pinned commit `f4209d4755d6af6a19fedbe578313e29ebfc45ff` | Not confirmed in repository metadata during this review | Inspect its source headers and license file before copying, rewriting, or removing it. |
| CacioCavallo | JitPack coordinate `com.github.MojoLauncher:caciocavallo:cacio-shared/cacio-androidnw:d0efb5aaba` | Source repository metadata declares GPL-2.0 | Review GPL obligations and exact source revision before redistributing modified binaries or replacing coordinates. |
| CacioCavallo17 | JitPack coordinate `com.github.MojoLauncher:caciocavallo17:cacio-tta:-411454b006-1` | Source repository metadata declares GPL-2.0 | Confirm exact source project and artifact composition; review GPL obligations before redistribution. |
| OpenAL Soft Android AAR | `com.github.MojoLauncher:alsoft-android-aar:f369161d5f` | Not confirmed from repository metadata | Obtain source, license, build recipe and binary hash before replacing or mirroring. |
| Java 8 runtime | `MojoLauncher/android-openjdk-build-multiarch`, rolling release asset | Runtime distribution licensing must be checked against the bundled OpenJDK build and its notices | Current archive hash is pinned in Gradle, but origin remains external. Establish reproducible build/provenance and compliant distribution before hosting under VOID. |
| Portrait SDP / SSP (historical) | `PojavLauncherTeam/portrait-sdp` commit `ed33e89cbc7b8384ab19c064acf822a1e69de023`; `portrait-ssp` commit `6c02fd739b9dbe756073e5e519d89d4f2a4f7778` | MIT, copyright Intuit Inc. (verified from both LICENSE files) | Migrated to local VOID landscape fallback dimensions; full MIT notice retained in `app_void/src/main/assets/licenses/LICENSE-intuit-sdp-ssp`. No active Gradle dependency remains. |

## Important distinction

Independence does not mean deleting every third-party library or rewriting permissively licensed upstream projects solely to remove their names. GLFW, SDL, OpenAL, Java and AWT compatibility layers are legitimate third-party building blocks. VOID can become an independent product while correctly crediting and complying with their licenses.

The goal is to own the launcher architecture, native integration, patches, build pipeline, release artifacts and operational decisions. Upstream code may remain as a declared third-party dependency when technically and legally appropriate.

## Current conclusion

The project is not yet independent of MojoLauncher infrastructure or source. The active native submodules and build-time artifacts remain coupled to MojoLauncher. No license-sensitive code has been copied into VOID-owned files or removed based on guesswork in this review.


## Follow-up source-tree inspection

A second inspection of the upstream repository trees found:

- `MojoLauncher/NoBlocklist` has no root `LICENSE`, `COPYING` or `NOTICE` file in the inspected default-branch tree, and the repository metadata does not expose an SPDX license. Its README/build files are not a substitute for a license grant. Treat its reuse/redistribution terms as **unverified** until the copyright holder provides a clear license or permission.
- `MojoLauncher/alsoft-android-aar` likewise has no root license/notice file in the inspected tree. The AAR artifact coordinate alone does not establish the license of the Android wrapper or the bundled native OpenAL Soft binaries. Obtain the exact source commit, upstream OpenAL Soft license notices, wrapper license and binary provenance before mirroring.
- `MojoLauncher/android-openjdk-build-multiarch` exposes a build script and README on the inspected `buildjre8` branch, but the downloadable rolling runtime still needs its exact source commit/build provenance and bundled OpenJDK notices tied to the archive checksum.

No unlicensed source has been copied into VOID as part of this audit. The NoBlocklist component was subsequently removed from the VOID tree without copying or redistributing its source.

## Migration acceptance criteria

A component is ready to leave the Mojo-hosted dependency path only when all of the following are true:

1. Exact source revision and build recipe are recorded.
2. License and all required notices are preserved in the distribution.
3. Build output is reproducible or has a recorded cryptographic digest and provenance.
4. Artifact is stored in a VOID-controlled location, or the project deliberately documents why an external upstream remains.
5. Gradle/CMake integration no longer resolves it through MojoLauncher infrastructure.
6. A full APK build succeeds and device tests cover the affected runtime path.

Until these conditions pass, do not mark that component as migrated.


## SDP/SSP resource migration (2026-12-25)

The launcher used only the default landscape fallback values from the two PojavLauncherTeam resource artifacts. Their Gradle scripts explicitly identify the default `values/` resources as the fallback used in landscape; all app activities are `sensorLandscape`. The generated portrait-specific resource folders therefore were not selected by the active launcher activities.

VOID replaced the resource artifacts with its own `void_scalable_dimensions.xml` fallback resource table. Existing resource names are retained to avoid disturbing XML/Java callers. The Intuit MIT notice is preserved in the app's license assets. The full source commits and migration rationale are recorded in `docs/EXTERNAL_DEPENDENCIES.md`.
