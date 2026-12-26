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
