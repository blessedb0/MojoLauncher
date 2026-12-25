# Native integration ownership map

Updated: 2026-12-25

This document records what the current build actually does. It is intentionally conservative: a VOID label in a log or a CMake comment does not make an upstream implementation VOID-owned.

## Verified native build flow

The Android app configures native code from `app_void/src/main/jni/CMakeLists.txt`.

That file currently:

- Adds the `mojoexec` source directory as the runtime bridge.
- No longer rewrites `mojoexec/mojoexec.c` to export GLES settings; `GameRenderer.setupEnvironment()` already sets the VOID process variables before native renderer setup.
- Redirects GLFW's big-core affinity hook to the VOID-owned `void_runtime_make_big_core_affine()` implementation in `libvoidruntime.so`.
- Applies a version-pinned VOID patch to make GLFW Android context selection read the process environment rather than MojoExec render-spec fields. Other GLFW source integrations still handle the monitor identity, LTW EGL configuration and forward-compatible GLES context behavior.
- Adds an EGL swap counter that reports submitted buffer swaps per second.
- Applies these changes during CMake configuration, directly inside checked-out submodule working trees.

## Why this is not yet independent

The CMake integration is maintained in the VOID repository, but the files being rewritten belong to external submodules. The build therefore depends on the exact upstream source layout and marker strings. If an upstream revision changes, a string replacement can fail or target the wrong code.

The MojoExec bridge is not unused: the current CMake file adds it to the native build and uses its render-spec structure. Removing it before implementing a compatible bridge would break the renderer initialization path.

GLFW and SDL are also active Gradle native dependencies. Their removal requires replacement Android backends, not directory cleanup.

## Required migration

### 1. Stop modifying third-party source trees during configuration

Move every VOID-specific native change into one of these maintainable forms:

- A separately maintained VOID patch series applied explicitly to pinned upstream revisions; or
- A VOID-owned fork/mirror with the changes committed and reviewed as normal source.

The preferred long-term outcome is a reproducible patch series with documented upstream base commits and automated checks that verify each patch applies cleanly.

### 2. Replace the MojoExec runtime bridge

The optional big-core affinity hook has now moved to `voidruntime/void_runtime_affinity.c`; GLFW no longer calls `mojoexec_make_bigcore_affine()` in the patched build. The remaining MojoExec uses still include EGL/Vulkan loader and render-spec behavior.

Before full replacement, map all remaining uses of:

- `mojoexec_renderspec`
- `force_gles_context`
- `override_major_version`
- `disp_width`, `disp_height`, and refresh rate
- JNI entry points and Java callers
- EGL context setup and renderer selection

Implement a VOID-owned C/JNI interface and preserve a compatibility adapter until all callers have moved. Test GL4ES, LTW, Vulkan/Zink paths where supported, game launch and F3 display output.

### 3. Own the GLFW and SDL integration

Pin upstream revisions, record the exact VOID patch set, and build from those pinned sources. Preserve third-party notices and identify which code is upstream versus VOID-maintained.

### 4. Make dependencies reproducible

The Android Gradle build currently downloads the Java 8 runtime from a rolling MojoLauncher GitHub release, downloads CacioCavallo artifacts through MojoLauncher JitPack coordinates, and resolves an OpenAL Soft AAR through MojoLauncher. These must be replaced only after source provenance, redistribution rights, versions, hashes and runtime compatibility are verified.

## Current status

- VOID app identity and several UI/native integrations are maintained in this repository.
- The build still relies on MojoLauncher-hosted runtime/library artifacts.
- Native code still compiles MojoExec and applies VOID patches to upstream GLFW/MojoExec source during configuration.
- GLFW remains a MojoLauncher-hosted Android fork. SDL now points to official `libsdl-org/SDL` with a VOID-maintained Android controller patch. NoBlocklist has been removed from the repository and build graph.
- The Android namespace and application ID are still legacy identifiers and require a coordinated package migration.

**Independence is not complete.** Do not remove this status until all runtime/build dependencies are owned or intentionally retained as properly licensed third-party components, all patches are reproducible, and the APK has passed integrated device tests.


## Follow-up after NoBlocklist removal (2026-12-25)

The native CMake revision guard still referenced the deleted `NoBlocklist` submodule after its Gradle and Git submodule entries were removed. That stale guard would stop CMake configuration because the directory no longer exists. The guard has now been removed from `app_void/src/main/jni/CMakeLists.txt`. The remaining revision guards are only for GLFW, MojoExec and SDL.

This is a consistency fix for the previous removal, not a native backend replacement. A clean CMake/Gradle build is still required to verify the full integration.


## MojoExec replacement specification

A detailed staged migration contract is now available in [MOJOEXEC_REPLACEMENT_SPEC.md](MOJOEXEC_REPLACEMENT_SPEC.md). It records the current Java JNI methods, native render-spec fields, observed EGL initialization semantics, proposed VOID-owned Java/C namespaces, call-site audit requirements, and a migration sequence that preserves the existing renderer path until the replacement is proven.

No runtime code or renderer behavior was changed in this documentation step. The next code-level task is to complete the repository-wide caller and native-symbol audit before implementing the VOID bridge.


## Performance instrumentation update (2026-12-25)

The native EGL swap-rate counter is now opt-in. CMake defines `VOID_ENABLE_FPS_COUNTER` with a default of `OFF`; the GLFW target receives the compile definition only when explicitly enabled. The injected `clock_gettime`, counter arithmetic and log call are wrapped in `#if defined(VOID_ENABLE_FPS_COUNTER)`. Normal builds therefore do not execute the timing code on every buffer swap. This removes measurement overhead; it does not itself increase the Minecraft renderer's intrinsic FPS.


## Current code migration: CPU affinity (source-level, not yet build-validated)

The application preference `PREF_BIG_CORE_AFFINITY` now calls `VoidRuntimeBridge.setBigCoreAffinityEnabled()`. The new `libvoidruntime.so` implements the native hook used by GLFW. It caches CPU frequency discovery once per process and attempts pinning only on the EGL context thread. The preference is not forced on, and the old MojoExec affinity source remains in the submodule but is no longer called by the app's GLFW integration. The migration must pass the full ABI build and device test before it is considered complete.


## SDL source migration (2026-12-25)

The SDL gitlink was moved from the MojoLauncher downstream commit to its exact parent commit in the official `libsdl-org/SDL` repository. The single downstream behavior needed by VOID (disable emulated touch gamepad only when a physical joystick is actually opened) is carried in `app_void/src/main/jni/patches/sdl-android-gamepad.patch`. CMake verifies the patch can be applied or detects that it is already applied, and stops if the patch no longer matches the pinned SDL base. The old direct link from `SDL3-shared` to MojoExec was removed; SDL is no longer intentionally coupled to MojoExec. A clean build is required to prove there are no unresolved symbols.


## SDL patch preimage verification (2026-12-25)

The SDL patch was reconstructed from the exact pinned upstream source files and its unified-diff preimage/context hunks were checked against those files:

- `jni_bindings/src/main/java/git/mojo/sdl/SDLControllerManager.java`
- `src/core/android/SDL_android.c`
- `src/core/android/SDL_android.h`
- `src/joystick/android/SDL_sysjoystick.c`

All generated hunk contexts matched the pinned source revision. This is static source-context validation only; a clean CMake run must still execute `git apply --check`/apply and compile the SDL JNI/native targets before the migration is considered build-validated.


## GLES context selection decoupled (source-level; pending validation)

The GLFW Android window source no longer includes `mojoexec.h` or reads `mojoexec_renderspec.force_gles_context` / `override_major_version`. The VOID patch reads `VOID_FORCE_GLES_CONTEXT` and `VOID_GLES_VERSION`, which are applied to libc's process environment by `GameRenderer.setupEnvironment()` before the renderer's EGL setup. CMake no longer mutates MojoExec's source to repeat those environment writes. MojoExec remains required for EGL/Vulkan loading and namespace behavior.


## Current native ownership update (2026-12-25; source-level, pending validation)

- GLFW GLES context selection reads VOID process environment; the Android window source no longer includes MojoExec.
- MojoExec's render-spec struct/global and native-directory global are removed from the patched build.
- The namespace helper consumes the native-library search path from `void_runtime_paths`; the active Java caller uses `VoidRuntimeBridge.setNativeLibraryDir`.
- Display metadata and CPU-affinity state remain in VOID-owned native modules. MojoExec's old JNI setters are compatibility adapters only, and its original `affinity.c` is excluded from the build.
- The MojoExec shared library is linked against `voidruntime` for the path/display/affinity compatibility adapters. EGL and Vulkan loader functions remain the only active native dependency boundary that still requires MojoExec implementation work.
- Source migration only; clean build and device validation are pending. Independence remains 23% until tests pass.


## Vulkan state ownership update (2026-12-25; pending validation)

- Custom Vulkan driver library name and search path are stored by `void_runtime_vulkan_config`, not static globals in MojoExec.
- QGL config path is also stored in VOID-owned state.
- `GameRenderer` uses `VoidRuntimeBridge` setters; patched MojoExec JNI setters remain compatibility adapters.
- Patched `vulkan_loader.c` reads a mutex-protected snapshot and uses VOID-specific internal namespace / SONAME labels.
- The actual Vulkan driver loader, linkerhook, namespace helper and QGL interception remain third-party implementation. This is a state migration, not a completed loader rewrite.


## Latest Vulkan state ownership (2026-12-25; unvalidated)

The VOID-owned runtime now stores custom Vulkan driver library/search path and QGL config path. `GameRenderer` configures these through `VoidRuntimeBridge`; the patched MojoExec loader consumes immutable VOID-owned snapshots. Its legacy JNI methods are adapters only. The isolated Vulkan loader SONAME and custom driver namespace use VOID-specific names. This does not replace the linkerhook, Android namespace implementation or driver-loading algorithm.