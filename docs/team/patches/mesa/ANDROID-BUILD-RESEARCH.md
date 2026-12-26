# VOID Mesa — Android source-build research

Date: 2026-12-26

## Scope and evidence

This document records the official Mesa Android build path and the compatibility gaps that must be resolved before writing a production recipe. It is not a claim that VOID Mesa has been compiled.

The application source at `void-launcher` HEAD `e843656a37013b0ec4d011f7cd6658747a1db025` has these expectations in `MesaRenderSpec.java`:

- Built-in EGL entry point: `libEGL_mesa.so`.
- Built-in Vulkan driver check: `libvulkan_freedreno.so` (the Java code does not prove which package supplies it).
- The base Mesa renderer loads the EGL library through MojoExec's EGL preparation API.
- Zink selects `MESA_LOADER_DRIVER_OVERRIDE=zink`, requests desktop GL 4.6 / GLSL 460, and preloads Vulkan.
- The in-tree Freedreno renderer sets `MESA_LOADER_DRIVER_OVERRIDE=kgsl` and is gated to Adreno devices.
- Legacy external Zink expects `libEGL_legacy.so`, which belongs to a separate external plugin path and is not assumed to be part of the built-in AAR.

## Official Mesa Android build model

The current official Mesa Android documentation describes out-of-tree builds with Meson and the Android NDK. It gives a cross-file example and a Turnip/Freedreno Vulkan build using:

- `-Dplatforms=android`
- `-Dplatform-sdk-version=34`
- `-Dandroid-stub=true`
- `-Degl=disabled`
- `-Dgallium-drivers=`
- `-Dvulkan-drivers=freedreno`
- `-Dfreedreno-kmds=kgsl`

That documented command is specifically a Vulkan-only Turnip build: EGL is disabled and Gallium drivers are empty. It cannot, unchanged, produce the `libEGL_mesa.so` entry point required by VOID's built-in Mesa renderer.

Official references:
- https://docs.mesa3d.org/android.html
- https://github.com/mirror/mesa/blob/main/meson.options

## Important driver boundary

Do not confuse the Vulkan Freedreno KGSL backend with the Gallium Freedreno OpenGL driver. The current upstream Mesa Meson options explicitly document that Gallium Freedreno does not support KGSL, while KGSL is an available kernel-mode option for the Freedreno driver configuration. The exact upstream release/branch must be checked before selecting options.

This creates a compatibility question in the inherited VOID renderer: `FreedrenoRenderSpec` sets `MESA_LOADER_DRIVER_OVERRIDE=kgsl`. That name may rely on downstream patches or a custom driver packaging convention. The old `mojo/26.3` source/build branch is unavailable, so we cannot establish whether it patched upstream Gallium or packaged a different loader arrangement.

For a modern upstream candidate, a plausible architecture is Zink (Gallium OpenGL) over the Freedreno Vulkan/Turnip KGSL driver. This is only a research hypothesis; it must be proven by a successful Meson configure/build, ELF dependency inspection, Android loading, and actual Minecraft startup. It is not a drop-in replacement for the existing Freedreno renderer path.

## Packaging implications

Mesa's documented Android build outputs include generic names such as `libEGL.so` and `libgallium_dri.so`. VOID currently probes for `libEGL_mesa.so`. A package step must therefore explicitly verify and, if required, adapt:
- filename and SONAME;
- every DT_NEEDED dependency and its Android availability;
- the Gallium driver module selection/loader naming;
- Vulkan ICD/module loading and the expected `libvulkan_freedreno.so` location;
- Android API level and each packaged ABI;
- required license/notice files.

A filename-only rename is not sufficient evidence of compatibility. Any SONAME/DT_NEEDED rewrite must be deliberate and verified using readelf plus runtime tests.

The old packager scripts assemble `jni/<abi>/` from prebuilt `mesa-arm64`, `mesa-armv7`, `mesa-x86_64`, and `mesa-x86` archives. They do not compile Mesa, pin source, define Meson options, or establish the origin of those prebuilt archives.

## Candidate source-build gates

Before a production build recipe is selected:

1. Choose and pin an official Mesa source archive/tag and verify its SHA-256 from an authoritative release source.
2. Pin the NDK, Meson, Ninja, Python build dependencies and Android API level.
3. Define the target ABI matrix based on the launcher's actual supported packaging targets; do not assume the four old packager directories are all required.
4. Test Meson configuration with the exact intended EGL + Gallium/Zink + Freedreno Vulkan options. Save `meson configure`, build logs and target list.
5. Build the candidate and inventory all output ELF files, symbols, SONAMEs, NEEDED dependencies, relocations, and hashes.
6. Assemble a deterministic AAR with only the necessary libraries and full license notices.
7. Install the APK on Android devices representing each supported GPU/ABI path. Verify EGL initialization, Vulkan/Turnip loading, Zink GL context creation, renderer fallback, and Minecraft startup.
8. Only after all relevant checks pass, propose switching the protected Android workflow from the external artifact to the VOID-built AAR.

## Explicitly not done

- No production Mesa source revision has been pinned.
- No Meson option set has been declared compatible with VOID.
- No Mesa source build or Android NDK build has been run.
- No VOID AAR has been assembled.
- No APK workflow has been changed.
- No Android device runtime validation has been performed.


## New evidence: downstream AAR payload and independent Android build recipe

A public downstream project, [CopperLauncher/Mesa-AAR-Builder](https://github.com/CopperLauncher/Mesa-AAR-Builder), documents and implements a packager that downloads the public Mojo nightly APK, extracts selected native libraries, and wraps them in an AAR. It does **not** build Mesa from source. Its reported target matrix is:

| ABI | Reported libraries |
|---|---|
| `armeabi-v7a` | `libEGL_mesa.so`, `libgallium_dri.so`, `libdrm.so` |
| `arm64-v8a` | same three plus `libvulkan_freedreno.so` |
| `x86` | `libEGL_mesa.so`, `libgallium_dri.so`, `libdrm.so` |
| `x86_64` | `libEGL_mesa.so`, `libgallium_dri.so`, `libdrm.so` |

Important limitation: its shell script copies files only when present and only aborts if *no* matching libraries were collected. Therefore this table is a reported packaging target, not an independently verified inventory of every ABI in the Mojo APK. The original APK download was not available to the build container in this session. The repository is still useful evidence that the Mesa AAR is a wrapper around native libraries rather than a Java library.

An independent Android Mesa build script in [armada-os/armada](https://github.com/armada-os/armada/blob/main/packages/mesa-android/build.sh) confirms the expected upstream output locations and the Android filename mapping:
- `src/egl/libEGL.so` is staged as `libEGL_mesa.so`;
- `src/gallium/targets/dri/libgallium_dri.so`;
- `src/freedreno/vulkan/libvulkan_freedreno.so`.

That script uses Meson + Android NDK, `-Dplatforms=android`, `-Dandroid-stub=true`, `-Degl=enabled`, and a Freedreno Vulkan build. It is an independent example, not VOID's approved recipe: its default Gallium driver and kernel mode are not the combination required by the inherited Adreno/KGSL renderer.

## Renderer compatibility decision

The actual VOID Java contract was re-read at:
- [MesaRenderSpec.java](https://github.com/blessedb0/VoidLauncher/blob/void-launcher/app_void/src/main/java/git/artdeell/mojo/game/renderer/impl/MesaRenderSpec.java)
- [BuiltinDriver.java](https://github.com/blessedb0/VoidLauncher/blob/void-launcher/app_void/src/main/java/git/artdeell/mojo/vulkan/driver/BuiltinDriver.java)

It exposes three distinct requirements:
1. Mesa base renderer loads `libEGL_mesa.so`.
2. Zink sets `MESA_LOADER_DRIVER_OVERRIDE=zink`, requests GL 4.6 / GLSL 460, and preloads Vulkan.
3. The separate Freedreno renderer sets `MESA_LOADER_DRIVER_OVERRIDE=kgsl`.

Mesa 26.3 upstream's own `meson.options` explicitly says the Gallium Freedreno driver does not support KGSL and recommends Zink with Turnip on KGSL systems. Therefore a stock upstream build configured with only `-Dgallium-drivers=freedreno` is not a valid replacement for the direct Freedreno renderer. The upstream-compatible candidate for the Zink path is:

```text
-Dplatforms=android
-Dplatform-sdk-version=34
-Dandroid-stub=true
-Dandroid-libbacktrace=disabled
-Degl=enabled
-Dgallium-drivers=zink
-Dvulkan-drivers=freedreno
-Dfreedreno-kmds=kgsl
-Dllvm=disabled
```

This is a **candidate configuration only**, not yet a successful configure/build. It aims at the inherited Zink renderer. Full parity with the direct Freedreno renderer requires recovering and auditing the downstream KGSL Gallium implementation/patches used by the inaccessible Mojo branch, or proving that the renderer contract can be fulfilled another way. We must not silently ship a Zink-only package while leaving the direct Freedreno option appearing supported.

## Current source candidate

Mesa 26.3.3 is the latest 26.3 point release available on 2026-12-26. Its official release notes publish the source archive checksum:

- Archive: `https://archive.mesa3d.org/mesa-26.3.3.tar.xz`
- SHA-256: `36d5dd6f96244ceb3ab27e93cd20da63c8c57800151d032955d4d7adc81df025`
- Release notes: `https://docs.mesa3d.org/relnotes/26.3.3.html`

This is a reproducible source candidate for a new VOID branch of work, not proof that it matches Mojo's `mojo/26.3` build. The launcher currently pins NDK `29.0.14206865` in `app_void/build.gradle`; using that same NDK and Android API 34 is the preferred first test matrix, subject to Meson configure validation.

## AAR matrix implementation

The VOID packager now supports a per-ABI library matrix via repeatable `--library-for ABI:NAME.so`. This allows common EGL/Gallium/libdrm libraries to be required in each selected ABI while adding the Vulkan Freedreno library only to arm64-v8a, without silently omitting required files. The external matrix above remains provisional until actual APK inspection.

## Remaining gates

- Retrieve and inspect the actual Mojo nightly APK or original Mesa AAR to verify every ABI, SONAME, NEEDED entry, and runtime-only dependency.
- Recover the original KGSL Gallium patchset, or decide on an explicit, tested alternative for the direct Freedreno renderer.
- Run Meson configure and build for each required ABI using the pinned source archive and NDK.
- Verify the exact EGL entry point and SONAME expected by MojoExec; a file rename alone is not enough.
- Only then produce a VOID AAR and request integration into protected Gradle/CI files.


## Verified source-build candidate and real Android artifacts — 2026-12-26

A much stronger source candidate has now been found: [`Vera-Firefly/Mesa26.3.2`](https://github.com/Vera-Firefly/Mesa26.3.2), source commit `5952a76beeecdf2d1f0c2b5b99af5733645f5a00`. This is a public Mesa 26.3.2 downstream source tree with its own Android cross-file generator, build script, and GitHub Actions matrix. It is not the inaccessible Mojo source repository and is not proven identical to `mojo/26.3`.

Its KGSL Android patch is commit `361d3b693107cb54553a844984e1ac4241503def`. Unlike the earlier source references, this patch explicitly handles the Android EGL platform: it maps `MESA_LOADER_DRIVER_OVERRIDE=kgsl` to a KGSL option, opens `/dev/kgsl-3d0`, bypasses ordinary DRM render-node validation for that path, and connects/disconnects the Android native window for EGL surfaces. This is directly aligned with the current VOID `FreedrenoRenderSpec` environment contract.

**Important review caveat:** that patch commit's message includes `Generated-by: LLM`. The code compiles in the external CI, but no device runtime test was found. It must be manually reviewed before adoption.

### Observed build pins and options

The candidate workflow uses NDK `29.0.14206865` (the same NDK version currently declared in VOID's `app_void/build.gradle`), Android API 29, Meson 1.10.2, Ninja 1.13.0, and Python 3.12. Its Android cross file sets 16 KiB max page size linker flags. It builds libdrm 2.4.133 statically, pinned by SHA-256 `fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5`.

The Mesa options are recorded in [`SOURCE-CANDIDATE-2026-12-26.md`](SOURCE-CANDIDATE-2026-12-26.md) and the machine-readable `SOURCE-CANDIDATE-LOCK.json`. The key settings are Android EGL enabled with `egl-lib-suffix=_mesa`, Gallium Zink/VirGL/Freedreno/softpipe, and `freedreno-kmds=kgsl`; Turnip Vulkan is built only for arm64-v8a.

### External CI and ELF inspection

External CI run `50257969365` completed successfully for Android arm32, arm64, x86, and x86_64 (as well as Linux and Windows jobs). The four Android artifacts were downloaded and inspected; their native libraries match the ABI machine and identify Android API 29 / NDK r29.

Observed minimal library matrix:
- all four ABIs: `libEGL_mesa.so` and `libgallium_dri.so`;
- arm64-v8a only: `libvulkan_freedreno.so`.

The ELF SONAMEs exactly match those filenames. `libEGL_mesa.so` depends on `libgallium_dri.so` plus Android system libraries. `libgallium_dri.so` and `libvulkan_freedreno.so` also depend only on system libraries. No dynamic `libdrm.so` is required by this candidate because libdrm is linked statically. The artifacts also contain GLES libraries and a Vulkan ICD JSON; these remain optional until the launcher's actual call paths and duplicate-library risks are checked.

The VOID packager assembled a reference AAR from these real external CI binaries and the included license notices. The VOID inspector validated all four ABIs and the arm64-only Vulkan library requirement with no ZIP/ELF errors or missing required libraries. This is a packaging/structure validation only, not a VOID build or runtime test.

### Updated decision

The earlier stock-upstream conclusion remains true: stock Mesa 26.3 does not provide the direct Gallium KGSL path expected by `MESA_LOADER_DRIVER_OVERRIDE=kgsl`. The newly found downstream patch supplies that path, including Android EGL integration. It is a credible candidate to review and maintain as a VOID patch series, but it is not approved for production until its KGSL BO/submit/sync logic is reviewed and tested on real Adreno devices.

Mesa 26.3.3 is newer than this candidate's 26.3.2 base. First reproduce and audit the known 26.3.2 recipe, then decide whether to rebase the reviewed KGSL patch to 26.3.3. Do not silently upgrade the source version or drop direct Freedreno support.


## Candidate build orchestration added to VOID patch directory

A candidate-only pipeline now exists under `docs/team/patches/mesa/tools/`:
- `android_cross.py` generates NDK Meson cross files for arm64-v8a, armeabi-v7a, x86 and x86_64, including 16 KiB max-page-size linker flags.
- `build_mesa_android_abi_candidate.sh` builds one ABI from the pinned source checkout, validates the exact commit/toolchain/libdrm hash, builds libdrm statically, compiles Mesa and emits a build-info manifest plus license notices.
- `package_mesa_aar_candidate.sh` validates all four ABI manifests and per-ABI Meson options, rejects unsafe tar entries, assembles the AAR and runs the inspector.
- `requirements-mesa-build.txt` pins the Python build dependencies.

The cross-file generator passed five host tests; both shell scripts passed `bash -n`. The packaging script was exercised end-to-end against the actual external CI shared libraries placed in test tarballs with locally generated build-info manifests. That reference AAR passed the structural inspector.

The source build script itself has not been executed in VOID because the current environment does not contain the pinned Mesa checkout and Android NDK toolchain. No workflow or Gradle integration was made. This is a reproducible candidate recipe, not yet a reproducibly rebuilt VOID artifact.
