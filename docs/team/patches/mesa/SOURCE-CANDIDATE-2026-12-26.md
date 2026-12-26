# VOID Mesa — source candidate audit

Date: 2026-12-26  
Status: **research candidate only; not approved for production integration**

## Candidate source

- Repository: [Vera-Firefly/Mesa26.3.2](https://github.com/Vera-Firefly/Mesa26.3.2)
- Source commit: [`5952a76beeecdf2d1f0c2b5b99af5733645f5a00`](https://github.com/Vera-Firefly/Mesa26.3.2/commit/5952a76beeecdf2d1f0c2b5b99af5733645f5a00)
- Mesa version file: `26.3.2`
- KGSL Android integration commit: [`361d3b693107cb54553a844984e1ac4241503def`](https://github.com/Vera-Firefly/Mesa26.3.2/commit/361d3b693107cb54553a844984e1ac4241503def)
- External CI run: [`50257969365`](https://github.com/Vera-Firefly/Mesa26.3.2/actions/runs/50257969365)

This is a public downstream source fork with a complete Android build workflow. It is **not** the inaccessible `MojoLauncher/mesa-unified2` repository, and there is no evidence that its source commit is identical to Mojo's `mojo/26.3` branch. It is a viable source/build reference for a VOID-maintained pipeline, not an approved production pin.

## KGSL Android path

The KGSL patch commit changes the Android EGL and Freedreno path so the launcher environment variable can select a direct KGSL Gallium driver:

1. `eglapi.c` reads `MESA_LOADER_DRIVER_OVERRIDE=kgsl` into `disp->Options.Kgsl`.
2. `platform_android.c:droid_load_driver` selects driver name `kgsl`.
3. `platform_android.c:droid_open_device` opens `/dev/kgsl-3d0` and probes the DRI screen for KGSL.
4. Android surface creation calls `native_window_api_connect(..., NATIVE_WINDOW_API_EGL)`; cleanup disconnects it.
5. The KGSL Android initialization path bypasses the ordinary DRM render-node validation when `Options.Kgsl` is active.
6. New Gallium Freedreno KGSL backend files are added under `src/freedreno/drm/kgsl/`.

This matches the current VOID Java contract more closely than a stock upstream Mesa build: `FreedrenoRenderSpec` sets `MESA_LOADER_DRIVER_OVERRIDE=kgsl`, while Zink selects `zink`.

**Code-review warning:** the KGSL integration commit message includes `Generated-by: LLM`. CI compilation is not proof of correctness. The KGSL BO allocation/import/export, submit/fence handling, reset status, Android native-window connect/disconnect, and device lifetime code need manual review and actual Adreno runtime testing before this patch is adopted.

## Reproducible Android build recipe observed

The source repository's `.github/scripts/build-android.sh`, `.github/scripts/android-cross.py`, and `.github/workflows/build.yml` provide a complete candidate recipe.

Toolchain pins:
- Android NDK: `29.0.14206865` (same NDK version currently declared by VOID's `app_void/build.gradle`);
- Android API: 29;
- Meson: 1.10.2;
- Ninja: 1.13.0;
- Python: 3.12;
- Mako: 1.3.10;
- packaging: 25.0;
- ply: 3.11;
- PyYAML: 6.0.3.

The cross file uses the NDK LLVM toolchain for all four Android ABIs and links with `-Wl,-z,max-page-size=16384` to support 16 KiB page alignment.

The source build first builds libdrm 2.4.133 as a static library. Its Meson wrap pins:
- source archive: `libdrm-2.4.133.tar.xz`;
- SHA-256: `fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5`.

The Mesa configure options used by the candidate are:

```text
-Dplatforms=android
-Dplatform-sdk-version=29
-Dandroid-stub=true
-Dandroid-libbacktrace=disabled
-Dandroid-strict=false
-Dgallium-drivers=zink,virgl,freedreno,softpipe
-Dvulkan-drivers=freedreno             # arm64-v8a only
-Dfreedreno-kmds=kgsl
-Degl=enabled
-Degl-lib-suffix=_mesa
-Dgles1=enabled
-Dgles2=enabled
-Dopengl=true
-Dglx=disabled
-Dgbm=disabled
-Dllvm=disabled
-Dexpat=disabled
-Dxmlconfig=disabled
-Dzstd=disabled
-Dlmsensors=disabled
-Dbuild-tests=false
-Dvideo-codecs=[]
```

The Turnip Vulkan driver is built only for arm64-v8a. The Gallium build includes Zink, VirGL, Freedreno and softpipe. This is the observed candidate recipe; VOID still needs to review whether all these drivers are needed and whether the patch can be maintained on official Mesa source.

## External CI evidence

Run `50257969365` completed successfully with six jobs:
- Linux x64;
- Windows x64;
- Android arm32;
- Android x86;
- Android arm64;
- Android x86_64.

The four Android artifacts were downloaded and inspected:
- `17209940213`: armeabi-v7a;
- `17208683838`: arm64-v8a;
- `17209755784`: x86;
- `17209497024`: x86_64.

These are artifacts from the external repository's CI, not from VOID. Their logs show the EGL and Gallium targets linking successfully; arm64 additionally links `libvulkan_freedreno.so`.

## Actual ELF inventory from those artifacts

All four ABIs contain:
- `libEGL_mesa.so`;
- `libgallium_dri.so`;
- `libGLESv1_CM.so`;
- `libGLESv2.so`.

arm64-v8a additionally contains:
- `libvulkan_freedreno.so`;
- `share/vulkan/icd.d/freedreno_icd.armv8-a.json`.

The minimal AAR reference package used only the two EGL/Gallium libraries on every ABI and the Vulkan Freedreno library on arm64, matching the inspected VOID Java runtime contract. GLES libraries and the ICD JSON remain optional pending a full native-loader/call-site audit.

Readelf results:
- `libEGL_mesa.so` SONAME is exactly `libEGL_mesa.so`; its NEEDED entries are `libgallium_dri.so`, `liblog.so`, `libnativewindow.so`, `libsync.so`, `libm.so`, `libdl.so`, and `libc.so`.
- `libgallium_dri.so` SONAME is exactly `libgallium_dri.so`; it needs `liblog.so`, `libsync.so`, `libz.so`, `libm.so`, `libdl.so`, and `libc.so`.
- `libvulkan_freedreno.so` SONAME is exactly `libvulkan_freedreno.so`; it needs `liblog.so`, `libnativewindow.so`, `libsync.so`, `libm.so`, `libz.so`, `libdl.so`, and `libc.so`.
- No dynamic `libdrm.so` is required by these outputs; libdrm is linked statically in this recipe.
- All inspected shared objects match their ABI machine and report Android API 29 / NDK r29 (14206865).

The artifacts also contain Mesa and third-party license notices under `share/licenses/mesa/`; the reference AAR preserved the Mesa license, libdrm license, MIT, Apache-2.0, BSL-1.0, GPL notices, SGI-B-2.0, and Linux syscall exception notice.

## VOID packaging validation

The VOID packager was run against the downloaded external CI binaries, staged in the observed ABI matrix. It produced a reference AAR:
- size: 24,929,725 bytes;
- SHA-256: `531f98deb790c0a70b7578bf28fb97ddac0079a4f1d032e053319e94aee605c0`.

The VOID inspector then verified all four ABIs, the two common libraries, and `libvulkan_freedreno.so` only for arm64-v8a. Result: no ZIP/ELF errors and no missing required libraries. The inspector correctly labels this as structurally valid; runtime compatibility is not established.

The packager now emits a valid empty `classes.jar`, AAR metadata, a deterministic build manifest, and license files. The per-ABI inspector and packager paths are covered by the 21 passing host tests.

## Differences and unresolved points

- The candidate source is 26.3.2; Mesa 26.3.3 is newer. The KGSL patch has not been rebased or tested against 26.3.3.
- The source commit is not proven to match the original Mojo branch.
- The KGSL patch is marked as generated by an LLM and has no device runtime evidence.
- The source build's output includes GLES libraries and an ICD JSON; whether VOID needs them is not yet proven.
- The original Mojo AAR still has not been recovered, so its exact payload and the reason the Copper wrapper copies a dynamic `libdrm.so` remain unknown.
- No VOID-owned Mesa compilation, APK build, Android install, EGL context test, Vulkan load test, or Minecraft startup test has been performed.

## Next gates

1. Manually review the KGSL patch and its license/provenance.
2. Decide whether to maintain this patch on official Mesa 26.3.2 or rebase it to 26.3.3.
3. Build the pinned source in VOID-owned CI with the same NDK/tool versions.
4. Run the VOID AAR packager and inspector against those new binaries.
5. Validate on an Adreno Android device and a non-Adreno/Chromebook path before changing protected Gradle or CI files.


## Preliminary KGSL code-review findings

A static review is now recorded in [`KGSL-CODE-REVIEW.md`](KGSL-CODE-REVIEW.md). The most important unresolved item is that `kgsl_bo_cpu_prep()` is a no-op even though the backend maps native and DMA-HEAP buffers, and the KGSL UAPI exposes explicit GPU-object cache synchronization. The patch also does not visibly honor `FD_BO_CACHED_COHERENT`, and its `FD_TIMESTAMP` implementation reads an ALWAYSON performance counter whose compatibility with the common GPU-timestamp conversion path is unproven.

The device advertises `FD_FEATURE_DIRECT_RESET`, which avoids the unsupported fault-counter query during ordinary context initialization. `kgsl_pipe_set_param()` remains unimplemented; current call sites found are profiling paths. These findings are validation blockers, not claims of a confirmed device failure.


## VOID-owned candidate build and packaging scripts

The workstream now contains a candidate-only build orchestration layer:

- `tools/requirements-mesa-build.txt` pins Meson 1.10.2, Ninja 1.13.0, Mako 1.3.10, packaging 25.0, ply 3.11 and PyYAML 6.0.3.
- `tools/android_cross.py` generates Meson cross files for all four ABIs and applies the observed 16 KiB max-page-size linker flags.
- `tools/build_mesa_android_abi_candidate.sh` requires the exact source commit and Mesa VERSION, checks the NDK/tool versions and libdrm wrap hash, builds static libdrm and Mesa out-of-tree, and emits one ABI tarball with a build-info manifest and license notices.
- `tools/package_mesa_aar_candidate.sh` checks each ABI tarball's source/NDK/API/libdrm pins and exact per-ABI Meson options, rejects unsafe tar entries, assembles the minimal EGL/Gallium/Vulkan matrix, embeds provenance, and runs the AAR inspector.

The package orchestrator was run end-to-end against the downloaded external CI binaries placed into four test tarballs with locally generated build-info manifests. It produced a structurally valid AAR (24,930,307 bytes; SHA-256 `2418ebfac3d95a8660c70549d5ac61afeaa6f1c5636134cbf14e0477442837a9`). This validates the packaging stage and manifest checks, not the new source build.

Host validation now totals **26 passing tests**: 9 inspector, 12 packager and 5 Android cross-file tests. Both candidate shell scripts pass `bash -n`.

The actual Android NDK build script has **not** been executed in VOID. It remains a research candidate and is not wired into GitHub Actions or Gradle. A real build, device tests, and the KGSL code-review blockers remain outstanding.
