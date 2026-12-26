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