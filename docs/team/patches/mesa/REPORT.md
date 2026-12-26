# VOID Mesa workstream report

Date: 2026-12-26

## Branch state inspected

- Repository: `blessedb0/VoidLauncher`
- `void-launcher` HEAD at inspection: `e843656a37013b0ec4d011f7cd6658747a1db025`
- `void-team-coordination` HEAD at inspection: `71e8f67cd438ff549fa51124e2e82872bb3d9930`
- No Mesa AAR is tracked under `app_void/libs`; that directory contains only ExagearApacheCommons.jar, exp4j, gson, shaderc.aar and spvc.aar.

## Confirmed build dependency

`.github/workflows/android.yml` downloads the `mesa-aar` artifact from `MojoLauncher/mesa-unified2`, workflow `android.yml`, branch `mojo/26.3`, into `app_void/libs`. The download uses `secrets.MESA_ACTIONS`. The current workflow's dependency is an artifact-hosting dependency, not evidence that Mesa itself is Mojo-owned.

`app_void/build.gradle` consumes local `*.aar` files through `fileTree(dir: 'libs', include: ['*.jar', '*.aar'])`.

## Confirmed renderer contracts

Inspected `MesaRenderSpec.java`:
- Built-in Mesa probes for `libEGL_mesa.so` in `Tools.NATIVE_LIB_DIR`.
- Built-in Mesa, Zink, and Freedreno share the Mesa EGL entry point.
- Zink sets `MESA_LOADER_DRIVER_OVERRIDE=zink`, requests desktop GL 4.6 / GLSL 460, and preloads Vulkan.
- Freedreno sets `MESA_LOADER_DRIVER_OVERRIDE=kgsl`, is gated to Adreno devices, and can set sysmem/UBWC options.
- External Mesa is a separate provider plugin.
- Legacy external Zink expects `libEGL_legacy.so`; it is not assumed to be in the built-in Mesa AAR.

Inspected `BuiltinDriver.java`:
- Built-in Adreno Vulkan driver expects `libvulkan_freedreno.so`.
- The Java code checks for that file in the native library directory, but does not prove whether the Mesa AAR supplies it.

## Current blockers

1. The exact `mesa-aar` artifact bytes and archive metadata are unavailable in the tracked source tree and accessible build outputs.
2. The exact AAR ABI matrix, SONAMEs, NEEDED dependencies, packaged assets and build provenance remain unknown.
3. The custom Mojo Mesa branch may carry Android-specific packaging/build changes. A generic upstream Mesa build cannot be assumed to match it.
4. No exact target-device/GPU matrix is documented by the AAR itself.
5. Therefore no replacement Meson options or driver selection is committed in this batch.

## Work delivered

Added `tools/inspect_mesa_aar.py`, a read-only AAR/ELF inspector. It reports ZIP members, ABI directories, ELF machine, SONAME, NEEDED, RPATH/RUNPATH, SHA-256 and sizes. It supports explicit required ABIs/libraries and JSON output.

Validation:
- `python3 -m py_compile tools/inspect_mesa_aar.py`: passed.
- Synthetic AAR fixture: passed for ZIP integrity, x86_64 ELF machine matching, SONAME extraction and SHA-256 reporting.
- Real Mesa AAR: not available; not tested.
- Mesa Android build: not run.
- APK/device runtime: not run.

## Decision

Keep the existing Mojo-hosted artifact download unchanged for now. Do not remove the `Get Mesa` step and do not change the Gradle dependency or package naming until a VOID-built candidate has been inspected and validated.

Next: inspect the exact current AAR, record its ABI/library/SONAME/dependency matrix, then create a pinned upstream-source build recipe and deterministic AAR packager.

## Continued recovery — 2026-12-26

### Additional repository discovery

GitHub repository search found a public repository named `Log4Java/mesa-unified2`. It is a fork of `MojoLauncher/mesaunified-packager`, not an accessible mirror of the former `MojoLauncher/mesa-unified2` build branch. Its only branch is `master`; it has no `mojo/26.3` branch and no successful workflow run corresponding to that branch.

The packager source contains only AAR assembly scripts. `create_aar.sh` expects prebuilt archives named `mesa-arm64`, `mesa-armv7`, `mesa-x86_64`, and `mesa-x86` in an externally supplied package directory. It does not build Mesa or establish the source revision, patches, Meson options, NDK, or toolchain provenance. This is not enough to reproduce the original binary package.

Two Actions artifacts named `mesa-aar` are exposed by the public fork:
- Artifact `11452222378`, ZIP SHA-256 `9f2d5de438d2d14ca0ea79fa75af61eb53718077717eff0613a87fc904142527`.
- Artifact `11452661729`, ZIP SHA-256 `c5b0ce6ef3b17c928ce026152d9cac6ea1bd2b83767d397e35b82d2cf3607bec`.

Both were downloaded and inspected. They are not the original Mesa payload:
- The first contains a 2,786-byte AAR with only two 24-byte `libsoftpipe.so` placeholder files (arm64-v8a and armeabi-v7a). Both fail ELF validation. It has no `libEGL_mesa.so`.
- The second contains a 2,072-byte AAR with empty ABI directories and no shared libraries.
- Neither contains the expected built-in Mesa EGL or Freedreno Vulkan libraries.
- The public fork's artifacts therefore must not be used as a replacement or treated as proof of original package contents.

A repository code search also found historical launcher workflows which explicitly used `continue-on-error: true` for the Mesa artifact download. This explains how an APK workflow could succeed while Mesa download failed. The current VOID workflow no longer marks this step non-fatal, so its present 404 is now a hard build failure. The 404 is not evidence that Mesa itself is unavailable upstream; it is evidence that the configured repository/branch/workflow tuple cannot currently be resolved by the action.

### Inspector hardening and tests

Intended/changed paths in this batch:
- `docs/team/patches/mesa/tools/inspect_mesa_aar.py`: strengthen archive path/duplicate checks, validate ELF magic, compare machine labels exactly, capture AAR metadata/license paths, and verify required libraries for every explicitly required ABI.
- `docs/team/patches/mesa/tools/test_inspect_mesa_aar.py`: add executable host tests for valid ELF/SONAME, per-ABI library requirements, malformed/empty ELF, architecture mismatch, nested library paths, duplicate ZIP members, and unsafe ZIP paths.
- `docs/team/patches/mesa/README.md`: update tool usage and tested scope.
- `docs/team/patches/mesa/REPORT.md`: record findings, validation, and limits.

Validation run locally with Python 3.13.5, GCC/cc and GNU readelf:
- `python3 -m py_compile inspect_mesa_aar.py test_inspect_mesa_aar.py`: passed.
- `python3 -m unittest -v test_inspect_mesa_aar`: 7 tests passed.
- The inspector was run against both recovered public-fork AARs. Both correctly failed the required `arm64-v8a/libEGL_mesa.so` assertion; the first also correctly rejected the 24-byte invalid ELF placeholders.
- These are host structural tests only. They do not constitute Mesa compilation, Android ABI validation, APK packaging validation, or device runtime validation.

### Current boundary

The original `MojoLauncher/mesa-unified2` repository/ref remains inaccessible through the connected GitHub API (404). The public `Log4Java/mesa-unified2` fork is a packager-only fork with placeholder artifacts and no original build branch. No actual original `mesa-aar` bytes or exact binary build recipe have been recovered. Do not change the production workflow or replace the AAR until a real, reproducible candidate is built and validated.


## Source-build research and validation update — 2026-12-26

Published `ANDROID-BUILD-RESEARCH.md` with the official Mesa Meson/Android-NDK build model and the exact compatibility gap against the inherited VOID renderer contract.

Key finding: the official Mesa Android guide's Turnip KGSL example explicitly disables EGL and builds no Gallium drivers. It is therefore not a valid complete recipe for VOID's current built-in renderer, which requires `libEGL_mesa.so` and a Gallium/Zink-capable path. Upstream also distinguishes the Freedreno Vulkan KGSL backend from Gallium Freedreno KGSL support. The inherited `MESA_LOADER_DRIVER_OVERRIDE=kgsl` path may depend on downstream modifications that are no longer available for inspection.

No Meson option set has been marked compatible, and no source revision has been pinned. This avoids creating an unverified replacement that could break existing renderers.

### Published patch files and commits

- Inspector hardening: `tools/inspect_mesa_aar.py`, commit `bedbfc0aa42ec03155cb921f79a98d9460ac608a`.
- Host regression suite: `tools/test_inspect_mesa_aar.py`, commit `140d36ad53c25bfca230a1fa598e51465f303757`.
- Updated usage/validation notes: `README.md`, commit `dd057b7ce1e9c347d992806dc2c3f2c2a5c5cae6`.
- Android build research: `ANDROID-BUILD-RESEARCH.md`, commit `4ee9c86daf63f35b289cc77480f9b739e13974af`.
- Upstream recovery and placeholder-artifact evidence: `RECOVERY-2026-12-26.md`, commit `c2baa371722acb473a3238b2a76b1f2e2d88fc53`.

### Host validation actually run

Environment: Python 3.13.5, GCC/cc, GNU readelf.

- `python3 -m py_compile inspect_mesa_aar.py test_inspect_mesa_aar.py`: passed.
- `python3 -m unittest -v test_inspect_mesa_aar`: 7 tests passed.
- Both downloaded public-fork AARs were run through the hardened inspector with required `arm64-v8a/libEGL_mesa.so`; both failed as expected. One contains two 24-byte non-ELF text placeholders; the other contains no shared objects.
- The public fork's workflow logs were read directly and confirm that one workflow writes the literal placeholder text `Placeholder binary data` into `libsoftpipe.so`, while the other silently tolerates missing release archives and packages empty ABI directories.

All changed files remain isolated to `docs/team/patches/mesa/` on `void-team-coordination`. No protected application source, Gradle, CMake, workflow, submodule pin, or `void-launcher` file was modified.

### Remaining hard blocker

The exact old source/build repository and `mojo/26.3` branch remain unavailable. The only public similarly named fork is a packager-only repository with synthetic artifacts. The exact old Mesa source revision, patches, package inputs, NDK and Meson options cannot be reconstructed from the packager scripts alone. A VOID source build still requires a pinned official Mesa revision and a proven combined EGL + Zink/Gallium + Turnip configuration, followed by ABI, packaging and Android runtime validation.


## Additional packaging batch — paths and intent

The next isolated deliverable adds a deterministic AAR assembler and host tests, without touching Gradle or the Android workflow:

- `docs/team/patches/mesa/tools/package_mesa_aar.py`: package explicitly selected per-ABI ELF libraries, require license files and a machine-readable build-provenance manifest, validate ELF/ABI compatibility, and produce normalized ZIP timestamps/order/permissions for reproducible AAR bytes.
- `docs/team/patches/mesa/tools/test_package_mesa_aar.py`: test deterministic output, required ABI/library enforcement, ELF architecture rejection, license/provenance requirements, and generated AAR structure.

These files are confined to the Mesa workstream patch directory on `void-team-coordination`. No production dependency, renderer selection, or build workflow will be changed.


## Deterministic AAR packager delivered — 2026-12-26

Added a VOID-owned deterministic AAR assembly tool and regression suite under the Mesa patch directory:

- `tools/package_mesa_aar.py`
- `tools/test_package_mesa_aar.py`

The packager:
- accepts an explicit ABI/library matrix instead of copying arbitrary directories;
- rejects unsupported ABIs, missing files, symlinked native-library inputs, invalid ELF files, and ABI/machine mismatches;
- requires at least one license file and a provenance JSON containing Mesa version, source revision, NDK version, Android API, and Meson options;
- writes sorted ZIP entries with normalized timestamps and permissions;
- embeds a build manifest with ELF SONAME/NEEDED/hash data and license hashes;
- validates package namespace syntax.

The packager does not choose Mesa drivers, compile Mesa, or establish that any particular library set is compatible with the launcher. Its sample command is deliberately documented as a packaging interface only.

### Combined validation

Re-ran all host tests together:
- `python3 -m py_compile inspect_mesa_aar.py test_inspect_mesa_aar.py package_mesa_aar.py test_package_mesa_aar.py`: passed.
- `python3 -m unittest -v test_inspect_mesa_aar test_package_mesa_aar`: **15 tests passed**.
- The packager test builds a deterministic AAR twice and compares bytes, checks license/provenance embedding, validates missing-ABI and wrong-machine failures, rejects symlink inputs and malformed package names, and round-trips the generated AAR through the inspector.

The packager files were committed in `4444e9fab04c505d38e96b9a561b87b601945b78`; the package namespace regex correction is `9411d92389b432f55628c078657001974c7f4011`; the README usage and test instructions are in `53924c40ed96b1dbe946ddf5bcd3f6cbbcbb750b` and the combined validation update is in `c444f8c5c90d355c9f0bf09418e51d4e4d5a7cc4`.

All Mesa work remains confined to `docs/team/patches/mesa/` on `void-team-coordination`. The official `void-launcher` source branch, Android workflow, Gradle files, CMake, renderer selection, and submodule pins remain untouched.


## Source candidate and real artifact audit — 2026-12-26

### New source/build candidate

Found public source repository [`Vera-Firefly/Mesa26.3.2`](https://github.com/Vera-Firefly/Mesa26.3.2), pinned for research at `5952a76beeecdf2d1f0c2b5b99af5733645f5a00`. It includes a working Android build script and an explicit KGSL Android EGL integration patch (`361d3b693107cb54553a844984e1ac4241503def`). This is not the original Mojo repository and is not proven identical to its `mojo/26.3` branch.

The source patch maps `MESA_LOADER_DRIVER_OVERRIDE=kgsl` into the Android EGL path, opens `/dev/kgsl-3d0`, selects the KGSL Gallium driver, and manages Android native-window EGL connection lifecycle. The patch commit is marked `Generated-by: LLM`; successful compilation does not establish runtime correctness. It requires code review and Adreno device validation.

### External CI evidence

The source candidate's external GitHub Actions run `50257969365` completed successfully for all four Android ABIs and Linux/Windows jobs. The workflow pins:
- NDK `29.0.14206865` (matches the version in VOID's app Gradle file);
- Android API 29;
- Meson 1.10.2 and Ninja 1.13.0;
- libdrm 2.4.133 as a static dependency, source SHA-256 `fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5`;
- 16 KiB max-page-size linker flags in the Android cross file.

The observed minimal payload is `libEGL_mesa.so` + `libgallium_dri.so` for armeabi-v7a, arm64-v8a, x86 and x86_64, with `libvulkan_freedreno.so` only for arm64-v8a. The EGL SONAME exactly matches the launcher expectation. The candidate has no dynamic libdrm dependency because it links libdrm statically.

### Real artifact inspection and AAR packaging test

Downloaded and inspected the four external CI artifacts (artifact IDs `17209940213`, `17208683838`, `17209755784`, `17209497024`). Readelf confirmed Android API 29 / NDK r29 and the expected ELF machine/SONAME/NEEDED matrix.

Using the VOID packager, built a reference AAR from those real shared libraries and the source artifact's license notices:
- size: 24,929,725 bytes;
- SHA-256: `531f98deb790c0a70b7578bf28fb97ddac0079a4f1d032e053319e94aee605c0`.

The updated inspector verified the full four-ABI matrix and the arm64-only Vulkan requirement. It reported no ZIP/ELF errors or missing required libraries. This is a structurally valid reference package, not a VOID release or Android runtime validation.

### Tooling update and host tests

- `package_mesa_aar.py` now supports a per-ABI library matrix and emits a valid empty `classes.jar` alongside the manifest, AAR metadata, provenance manifest, and license files.
- `inspect_mesa_aar.py` now supports `--require-library-for ABI:NAME.so`, so an arm64-only Vulkan library can be asserted without incorrectly requiring it for 32-bit/x86 ABIs.
- Local host validation: `py_compile` passed and **21 tests passed** (9 inspector, 12 packager) using Python 3.13.5, GCC and GNU readelf. AArch64 test fixtures are structural header fixtures; the external CI artifacts were separately checked as real AArch64 ELF binaries.

### Decision and remaining work

This source candidate is credible enough to serve as the starting point for a VOID-maintained Mesa build pipeline, but not safe to integrate as-is. The KGSL patch needs manual review, particularly BO allocation/import/export, submit/fence synchronization, reset handling, and Android window lifecycle. No VOID-owned Mesa build, APK build, device installation, EGL initialization, Vulkan load, or Minecraft startup test has been performed. Protected Gradle/workflow files and the production `void-launcher` branch remain unchanged.


## Preliminary review of candidate KGSL backend

A focused source review was completed and recorded in `KGSL-CODE-REVIEW.md`.

Blocking validation items:
- `kgsl_bo_cpu_prep()` is a no-op while the backend maps native and DMA-HEAP buffers; the source UAPI defines `KGSL_GPUOBJ_SYNC`, but this backend does not use it.
- `FD_BO_CACHED_COHERENT` is not visibly translated into KGSL cache flags or cache policy.
- `FD_TIMESTAMP` is read from an ALWAYSON performance counter; its monotonicity and timebase must be verified before relying on Gallium timestamp conversion.
- `KGSL_CONTEXT_NO_FAULT_TOLERANCE` is requested and needs device-kernel validation.

Known reduced functionality:
- `kgsl_pipe_set_param()` returns `-1`; the call sites found are profiling paths.
- `madvise` and BO naming are no-ops.
- Unsupported common pipe parameters return `-1`.
- `FD_FEATURE_DIRECT_RESET` is set, so the common context avoids the otherwise-unimplemented reset-counter query during ordinary initialization.

These are not confirmed runtime failures, but they prevent approving the LLM-generated patch as production code based on compile logs alone. No patch from the candidate source was copied into VOID application code.


## Candidate build orchestration added — 2026-12-26

Added a VOID-maintained, candidate-only source-build and packaging pipeline under `tools/`:
- pinned build requirements;
- Android NDK Meson cross-file generator;
- per-ABI build script with exact source/NDK/Meson/Ninja/libdrm checks;
- packaging script that verifies build-info per ABI, rejects unsafe tar entries, embeds full provenance, and runs the inspector.

Validation:
- **26 host tests passed** (9 inspector, 12 packager, 5 cross-file generator).
- Both candidate shell scripts passed `bash -n`.
- The packaging script completed against the actual external CI Mesa shared libraries placed into test tarballs with locally generated build-info manifests. The resulting reference AAR is structurally valid, has the exact 4-ABI matrix, and includes full provenance. Size 24,930,307 bytes; SHA-256 `2418ebfac3d95a8660c70549d5ac61afeaa6f1c5636134cbf14e0477442837a9`.

Important distinction: the candidate Android source build script itself was not executed; no NDK source build, VOID CI build, APK build or device test has occurred. The packaging integration test does not substitute for those checks. No production workflow or Gradle file was changed.


## Additional KGSL lifecycle audit — 2026-12-26

Static trace of `fd_bo_cpu_prep()`, `kgsl_bo_map()` and Gallium `fd_resource_transfer_unmap()` confirms:
- the common layer already flushes deferred submits and waits its tracked GPU fences;
- the KGSL backend's `cpu_prep` is a no-op, leaving the distinct DMA-BUF CPU cache-access protocol unimplemented;
- imported DMA-BUFs are mapped with `MAP_SHARED`;
- Gallium transfer unmap has no backend finish hook, and `fd_bo_map()` can expose persistent mappings;
- the KGSL native allocator ignores `FD_BO_CACHED_COHERENT`;
- DMA-HEAP/ION allocations are imported with no KGSL cache flags, so exporter policy needs separate treatment.

This reinforces the decision not to integrate the candidate patch until a complete CPU-access lifecycle and cache policy are designed and tested. No renderer, workflow, Gradle or app source was changed.


## Official upstream KGSL strategy discovery — 2026-12-26

The official Mesa 26.3.2 tag was located in Google's Android Mesa mirror:
- tag `upstream-mesa-26.3.2`
- commit `959338a325b2ef29977b68cd67fd34df39a97093`
- annotated tag object `836d3e166a4ca671463fb12fd4d1370e68032863`

Its official `meson.options` explicitly states that the Freedreno Gallium driver does not support KGSL and recommends Zink with Turnip on KGSL systems. Upstream commit `fc76edc3e4798a1b1d773b7683cebf72114b36e1` updated the previous "planned/in-progress" note to say Gallium KGSL support is no longer planned.

The official Android guide demonstrates Turnip KGSL with `-Dvulkan-drivers=freedreno -Dfreedreno-kmds=kgsl`, but its example is Turnip-only and disables EGL/Gallium. VOID needs a separately validated EGL + Zink + Turnip configuration.

Decision: prioritize an official Mesa Zink+Turnip build as the default candidate. Keep the Vera-Firefly custom Gallium KGSL fork experimental only. The in-app direct Freedreno renderer expects Gallium KGSL and is not compatible with the upstream strategy unless a separately validated backend is included. Do not change the selector or production build wiring in this research pass.

Detailed strategy and acceptance gates: `UPSTREAM-KGSL-STRATEGY-2026-12-26.md`.


## Launcher Vulkan loader contract trace — 2026-12-26

Inspected the production `mojoexec` submodule at pinned commit `9ec4b836e93900135bad823eaac16ebc81cf6b98`:
- `vulkan_loader.c` directly opens the configured driver library with `linker_ns_dlopen()`;
- when a custom search path is provided it creates a separate Android linker namespace; the built-in path uses the primary namespace;
- it injects the linker hook and references the hooked system `libvulkan.so`;
- the custom-driver override path does not enumerate an ICD JSON manifest.

The app's `BuiltinDriver` uses the basename `libvulkan_freedreno.so` and checks for it in `Tools.NATIVE_LIB_DIR`. This establishes the expected placement for the built-in Turnip library, but not that its transitive dependencies resolve or that Zink/Turnip initializes on-device. Those remain APK and device test gates.


## Official Mesa build pipeline authored — 2026-12-26

Added `tools/build_mesa_android_upstream_abi.sh` and `UPSTREAM-BUILD-LOCK.json` for the official Mesa 26.3.2 Zink + Turnip/KGSL strategy.

The script:
- verifies the official Google Android Mesa remote, annotated tag object and peeled source commit;
- rejects dirty or mismatched source checkouts;
- pins NDK r29, Android API 29, Meson 1.10.2, Ninja 1.13.0 and Python 3.12;
- reuses the Android cross-file generator with 16 KiB linker alignment;
- builds Gallium Zink and the Freedreno Vulkan KGSL backend, without Gallium Freedreno;
- checks the expected EGL/Gallium libraries and arm64 Turnip library;
- preserves Mesa license files and emits build provenance.

Validation performed: `bash -n` passed. Not performed: real NDK checkout/build, Meson configure, ABI output inspection, AAR packaging, APK build, or device runtime tests. The script is a candidate build definition only; no production build wiring changed.


## Upstream AAR packaging and CI workflow authored — 2026-12-26

Added:
- `tools/package_mesa_android_upstream_aar.sh`, which validates each ABI tarball against the official-source lock, checks archive path/type safety, validates all build-manifest pins/options, preserves the full upstream license tree, packages EGL/Gallium/GLAPI plus arm64 Turnip, and runs the existing ELF/AAR inspector.
- `.github/workflows/mesa-upstream-candidate.yml`, an isolated four-ABI GitHub Actions build followed by AAR assembly and inspection. It is triggered by candidate-pipeline changes or manually, and only uploads workflow artifacts.

The build lock now records the exact ordered Meson option list per ABI, including the Vulkan driver selection, and the expected common library set includes `libglapi.so` in line with the official Android Mesa packaging layout.

No workflow run has been observed yet. No fresh Mesa build, AAR, APK or device test is claimed. Production workflow, Gradle dependency wiring and renderer selection remain unchanged.


## Packaging provenance correction — 2026-12-26

A final static review caught a contract mismatch before the first workflow run: the generic AAR builder requires a top-level `meson_options` provenance field, while the new per-ABI packager initially emitted only `meson_options_by_abi`. The upstream packager now supplies both fields as an ABI-keyed map, preserving the exact configuration for each architecture. The ABI builder also explicitly fails if `libglapi.so` is absent, matching the AAR library matrix and the official Android Mesa packaging layout.

This is a pre-run code correction; it does not count as a build or packaging test.


## Candidate CI bootstrap failure and correction — 2026-12-26

The first VOID official-upstream Mesa candidate workflow run (51898142049) checked out the pinned Mesa source successfully on all four ABI jobs, then failed in the Android SDK setup action before installing the NDK or starting any Mesa compilation. The log shows `sdkmanager tools` failing because Google no longer serves the deprecated `tools` package. No compiler, Meson, or Mesa source-build failure occurred in that run.

The candidate workflow now pins `android-actions/setup-android` v4 by commit and explicitly requests only `platform-tools`; the command-line tools are supplied by the action itself. The production Android/APK workflow remains unchanged and still uses the existing Mesa artifact until a VOID-built candidate is complete and validated. The production workflow's path filters now include the actual GLFW provider CMake integration script and bridge include under `app_void/src/main/jni/patches/**`, rather than relying on the obsolete provider patch file.

The corrected candidate workflow has not yet been dispatched or rerun. No VOID Mesa compilation, candidate AAR, APK, device test, or renderer validation is claimed.


## NDK path selection correction — 2026-12-26

The next candidate run passed source checkout, Python, Java and SDK bootstrap, but all four ABI jobs stopped at the script's NDK revision guard: the process selected an NDK directory whose `source.properties` reports 27.3.13750724 instead of the locked 29.0.14206865. This is an environment/path selection issue, not a Mesa compiler failure; Meson setup was not reached.

The workflow now invokes SDK Manager with explicit `--sdk_root` and `--install`, verifies the exact installed NDK revision at the expected SDK path, prints discovered NDK revisions on mismatch, and exports both `NDK_HOME` and `ANDROID_NDK_HOME` for later steps. The build script now honors an explicitly supplied `NDK_HOME` before consulting Android environment defaults. The lock remains pinned to NDK 29.0.14206865; no version downgrade or relaxed check was made.

The corrected workflow has not yet completed an ABI build. No Mesa AAR, APK or device validation is claimed.


## Static libdrm dependency added to official-source build — 2026-12-26

The first real NDK-backed Meson configure reached the official Mesa 26.3.2 source and passed the toolchain probes, then stopped because target `libdrm` was not present in the cross pkg-config environment. The candidate recipe had omitted the static libdrm build stage even though the previous audited source-fork recipe and provenance notes documented it.

The official-source candidate script now parses and verifies Mesa's own `subprojects/libdrm.wrap` pin (expected libdrm 2.4.133 and SHA-256 `fc68f9d0ba2ea63c9432a299e14fea09fad7a8a66e8039fcd7802ca59f77b4f5`), downloads that exact wrap, cross-builds libdrm as a static library with the same Android cross file, installs it into a private staging prefix, and directs both `PKG_CONFIG_LIBDIR` and `PKG_CONFIG_SYSROOT_DIR` to that target prefix before configuring Mesa. The build manifest and AAR packager now verify the libdrm version/hash as part of provenance.

This change preserves the intended no-dynamic-libdrm runtime contract. The corrected four-ABI build has not yet completed; no candidate AAR, APK or device validation is claimed.


## libdrm license notice preserved in candidate AAR — 2026-12-26

Because libdrm is built statically and therefore contributes no shared object to the AAR, its notice still needs to accompany the Mesa distribution. The ABI build now extracts the original MIT notice header from the pinned libdrm source's `xf86drm.c` into the per-ABI license tree. The AAR packager requires that notice and includes it as `libdrm/LICENSE.txt` alongside Mesa's complete license tree. The build lock records libdrm's MIT license. This is a packaging/provenance correction; the revised source build and final AAR inspection remain pending.


## VOID-owned official Mesa build and AAR audit — 2026-12-26

The candidate-only workflow has now completed a fresh build from the pinned official Mesa 26.3.2 Android mirror source. All four ABI jobs succeeded, followed by successful AAR assembly and structural inspection.

Evidence:
- Workflow run: [51905413311](https://github.com/blessedb0/VoidLauncher/actions/runs/51905413311)
- Source commit: `959338a325b2ef29977b68cd67fd34df39a97093`, tag object `836d3e166a4ca671463fb12fd4d1370e68032863`.
- AAR artifact ID: `17895765824`; artifact ZIP SHA-256: `f8dfcd0d4c8ab3c1b61a1fb6c141146f788706d560c207e43c3f76712aab0011`.
- AAR SHA-256: `1b784d0c5a0c6dd258062116b0bd413a7015efa3e912c5cf50ef3854a296479c`; size: 20,839,652 bytes.
- All four ABIs are present. The AAR contains nine shared libraries: `libEGL_mesa.so` and `libgallium_dri.so` on every ABI, plus `libvulkan_freedreno.so` on arm64-v8a.
- The AAR inspector returned zero errors, zero missing required ABIs, and zero missing required libraries.
- Independent `readelf -lW` review found every LOAD segment aligned at `0x4000` (16 KiB). ELF machine types and SONAMEs match the packaged ABI/library paths; no RPATH/RUNPATH was found.
- DT_NEEDED entries are limited to Android platform libraries and the AAR's internal `libgallium_dri.so` dependency. Mesa and libdrm license notices are present in the license archive.

The source-build and packaging pipeline is now demonstrated end-to-end. The production decision is unchanged: runtime validation has not been performed, and no APK/Gradle/renderer integration was made. The next gate is to validate the AAR through the launcher's existing Zink and custom Turnip loader path on an actual supported Android device, then verify Minecraft startup and rendering before considering any production switch.
