# Third-party component provenance and license review

Updated: 2026-12-25

This inventory separates upstream components from VOID-authored integration code. A dependency is not considered VOID-owned merely because the app brands it as VOID.

| Component | Upstream repository / coordinates | Declared license / status | VOID action required |
|---|---|---|---|
| GLFW Android backend | `MojoLauncher/glfw`, pinned submodule commit `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6` | Zlib | Keep copyright and license notices. Extract VOID-specific changes into a documented patch set or maintained fork. |
| MojoExec | `MojoLauncher/mojoexec`, pinned commit `9ec4b836e93900135bad823eaac16ebc81cf6b98` | MIT | Map API/JNI use, then replace the bridge incrementally with a VOID-owned implementation. Retain MIT notices for any reused code. |
| SDL downstream | `MojoLauncher/MojoSDL`, pinned commit `b997051f89c348168788730e732979e1af2aa995` | Zlib (repository metadata) | This is an SDL downstream with additional non-upstreamable patches. Identify and document the patch delta before deciding whether to upstream, maintain a VOID fork, or replace it. |
| NoBlocklist | `MojoLauncher/NoBlocklist`, pinned commit `f4209d4755d6af6a19fedbe578313e29ebfc45ff` | Not confirmed in repository metadata during this review | Inspect its source headers and license file before copying, rewriting, or removing it. |
| CacioCavallo | JitPack coordinate `com.github.MojoLauncher:caciocavallo:cacio-shared/cacio-androidnw:d0efb5aaba` | Source repository metadata declares GPL-2.0 | Review GPL obligations and exact source revision before redistributing modified binaries or replacing coordinates. |
| CacioCavallo17 | JitPack coordinate `com.github.MojoLauncher:caciocavallo17:cacio-tta:-411454b006-1` | Source repository metadata declares GPL-2.0 | Confirm exact source project and artifact composition; review GPL obligations before redistribution. |
| OpenAL Soft Android AAR | `com.github.MojoLauncher:alsoft-android-aar:f369161d5f` | Not confirmed from repository metadata | Obtain source, license, build recipe and binary hash before replacing or mirroring. |
| Java 8 runtime | `MojoLauncher/android-openjdk-build-multiarch`, rolling release asset | Runtime distribution licensing must be checked against the bundled OpenJDK build and its notices | Current archive hash is pinned in Gradle, but origin remains external. Establish reproducible build/provenance and compliant distribution before hosting under VOID. |
| Portrait SDP / SSP | `com.github.PojavLauncherTeam:portrait-sdp`, `portrait-ssp` | Not reviewed in this pass | These are not Mojo components; retain attribution and review their licenses independently. |

## Important distinction

Independence does not mean deleting every third-party library or rewriting permissively licensed upstream projects solely to remove their names. GLFW, SDL, OpenAL, Java and AWT compatibility layers are legitimate third-party building blocks. VOID can become an independent product while correctly crediting and complying with their licenses.

The goal is to own the launcher architecture, native integration, patches, build pipeline, release artifacts and operational decisions. Upstream code may remain as a declared third-party dependency when technically and legally appropriate.

## Current conclusion

The project is not yet independent of MojoLauncher infrastructure or source. The active native submodules and build-time artifacts remain coupled to MojoLauncher. No license-sensitive code has been copied into VOID-owned files or removed based on guesswork in this review.
