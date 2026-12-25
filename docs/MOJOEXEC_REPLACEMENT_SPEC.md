# VOID Native Runtime Bridge — replacement specification

Updated: 2026-12-25

## Purpose

Define the smallest stable VOID-owned JNI/C interface that can replace the current MojoExec bridge without changing renderer behavior. This document is a design and call-site inventory, not an implementation claim.

## Current Java contract

The app imports `git.artdeell.mojoexec.MojoExec` from the MojoExec submodule through its JNI bindings. The currently declared native methods are:

| Java method | Current role | Migration requirement |
|---|---|---|
| `prepareEgl(String eglPath, boolean useBypass, boolean useGles, int glesVersion)` | Stores EGL library path, optionally obtains Android primary linker namespace and preloads EGL; legacy GLES args are ignored | Preserve exact boolean/error behavior, namespace handling, and EGL preload ordering |
| `setDisplayParams(int width, int height, float hz)` | Compatibility JNI shim forwards to VOID display state; active caller uses `VoidRuntimeBridge` | Preserve values and units; do not derive or modify screen resolution |
| `configureCustomVulkanDriver(String libraryName, String librarySearchPath)` | Compatibility JNI shim forwards to `void_runtime_vulkan_config`; active app uses `VoidRuntimeBridge` | Preserve namespace isolation and null-path semantics |
| `setQglConfigPath(String configPath)` | Compatibility JNI shim forwards to `void_runtime_vulkan_config`; active app uses `VoidRuntimeBridge` | Preserve exact path and hook timing |
| `preloadVulkan()` | Preloads Vulkan | Preserve loader namespace and error semantics |
| `setNativeLibraryDir(String dir)` | Compatibility JNI shim forwards to VOID path provider; active caller uses `VoidRuntimeBridge` | Preserve path lifetime and ownership |
| `setUseBigCoreAffinity(boolean enable)` | Compatibility JNI shim forwards to `void_runtime_set_big_core_affinity_enabled`; MojoExec no longer builds `affinity.c` | Preserve preference semantics and thread-only affinity behavior |

## Native state contract after VOID migration

The pinned VOID patch removes the MojoExec render-spec structure/global from the built header and implementation. The replacement ownership is:

- GLES client and API version: process variables `VOID_FORCE_GLES_CONTEXT` and `VOID_GLES_VERSION`, applied by `GameRenderer.setupEnvironment()` after version/mod variables and before native renderer setup.
- Display dimensions and refresh rate: mutex-protected `void_runtime_display` state, exposed through `VoidRuntimeBridge.setDisplayParams()`.
- Native library search path: `void_runtime_paths` state, exposed through `VoidRuntimeBridge.setNativeLibraryDir()` and consumed by the namespace helper.
- CPU affinity: `void_runtime_affinity`; MojoExec no longer compiles its original `affinity.c`.

The old MojoExec JNI setters are retained as compatibility adapters that forward to these VOID-owned APIs. They no longer own independent state. Vulkan driver configuration and QGL path are also now owned by `void_runtime_vulkan_config`.



## Important behavior in the current implementation

- `prepareEgl` copies the Java EGL path into native-owned storage.
- With namespace bypass enabled, it requires a primary Android linker namespace before continuing.
- It opens the EGL library with `RTLD_LOCAL | RTLD_NOW`.
- The legacy GLES/version parameters remain in the JNI signature but are ignored; renderer requirements are configured before this call through VOID process environment.
- `setDisplayParams` is now a compatibility adapter to the VOID-owned display state.
- The current source logs the upstream component name. VOID may replace product-facing logs only after the new implementation is integrated and diagnostics remain useful.

## Proposed VOID-owned API

Use a new package and symbol namespace; do not create a second class with the old fully-qualified name.

Implemented Java API:
- `git.artdeell.voidruntime.VoidRuntimeBridge`

Implemented native API modules:
- `void_runtime_display.h/.c`
- `void_runtime_paths.h/.c`
- `void_runtime_affinity.h/.c`
- `void_runtime_vulkan_config.h/.c`

Compatibility JNI adapters now forward legacy MojoExec setters into VOID-owned state. The active renderer call sites use `VoidRuntimeBridge`; keep the loader library loaded until EGL/Vulkan loading and all native consumers have been replaced. Do not change the renderer selection flow during this migration.

## Required call-site audit before implementation

Search the complete app and native source for every invocation/declaration of:
- `MojoExec.`
- `mojoexec_renderspec`
- `mojoexec_acq_egl_handle`
- `mojoexec_acq_vulkan_handle`
- `mojoexec_native_dir`
- `make_bigcore_affine`
- `configureCustomVulkanDriver`
- `setQglConfigPath`
- `preloadVulkan`
- `setUseBigCoreAffinity`

For each call, record caller, thread, initialization order, native library load order, and failure handling. Search must include Java/Kotlin, C/C++, CMake, Gradle, JNI registration and dynamically loaded libraries.

## Migration sequence

1. Finish the call-site and symbol audit; record every native symbol exported/consumed by the submodule.
2. Identify which functions are generic Android loader functionality and which depend on Mojo-specific code or patches.
3. Implement VOID-owned C interface and Java wrapper without changing existing call sites.
4. Add a temporary adapter that forwards to the existing MojoExec implementation, allowing side-by-side comparison.
5. Display state, native-library path state, GLES selection and affinity have moved to VOID-owned implementations. The remaining replacement work is the EGL/Vulkan loader boundary, which must preserve Android namespace, SONAME, hook and failure semantics.
6. Build all supported ABIs and test LTW, GL4ES, Vulkan/Zink where supported, login-to-world startup, window resize and display metrics.
7. Remove the MojoExec submodule only after no app/native references or unresolved dynamic symbols remain and the new bridge passes device tests.

## Non-goals and safety rails

- Do not replace EGL or Vulkan loading with a simplistic `dlopen` wrapper.
- Do not remove Android linker namespace handling without proving it is unnecessary on supported Android versions.
- Do not change display width/height or refresh rate as part of this migration.
- Do not rename the app's Java package or Android application ID in this workstream.
- Do not remove upstream notices or copy code without confirming license and redistribution permissions.
- Do not claim independence based only on a new package name or a successful compile.

## Current conclusion

MojoExec is not a disposable label or unused library. It provides real JNI and native loader behavior. A VOID-owned replacement is feasible as a staged migration, but a safe replacement requires the complete caller/symbol map and ABI tests. No runtime source was changed as part of this specification.


## First function migrated into VOID-owned code

The big-core affinity toggle has been moved to a small VOID-owned JNI library:

- Java: `git.artdeell.voidruntime.VoidRuntimeBridge`
- Native library: `libvoidruntime.so`
- Native API: `void_runtime_make_big_core_affine()`

The existing `PREF_BIG_CORE_AFFINITY` preference remains the source of the enabled/disabled value. GLFW calls the VOID function when its EGL context becomes current. The bridge scans CPU frequency metadata once per process, caches the fastest available CPU set, and attempts affinity at most once per context thread. If cpufreq metadata is unavailable, it safely leaves the thread unpinned.

The GLFW call is redirected by the version-pinned CMake integration; the upstream MojoExec implementation still exists in its submodule but this affinity path no longer calls it. Its `affinity.c` source is still part of that upstream submodule build for now, but no active app/GLFW call uses it. Other MojoExec functions (EGL/Vulkan loader and render-spec data) remain active. This migration is source-level only until a full Android build and device test pass.


## Display metadata migrated to VOID-owned bridge (source implementation, pending validation)

The application no longer calls `MojoExec.setDisplayParams`. `GameView.refreshSize()` now calls `VoidRuntimeBridge.setDisplayParams`, implemented in `void_runtime_display_jni.c`. The new native state lives in `void_runtime_display.c` and is exposed through `void_runtime_display.h`.

GLFW's Android synthetic monitor is patched by the app CMake integration to include the VOID display header and read a thread-safe snapshot from `void_runtime_get_display_params()`. The GLFW target links to `voidruntime`. This moves width, height and refresh-rate metadata out of the MojoExec render-spec data path without changing Minecraft's requested window dimensions or video settings.

The upstream MojoExec class and setter still exist in the submodule, and its native render-spec fields are still populated by that implementation. They are now unused for GLFW monitor dimensions in this app integration. Do not remove the remaining MojoExec dependency based on this one migration: EGL and Vulkan APIs remain active.

Files changed:
- `app_void/src/main/java/git/artdeell/mojo/game/GameView.java`
- `app_void/src/main/java/git/artdeell/voidruntime/VoidRuntimeBridge.java`
- `app_void/src/main/jni/CMakeLists.txt`
- `app_void/src/main/jni/voidruntime/void_runtime_display.h`
- `app_void/src/main/jni/voidruntime/void_runtime_display_internal.h`
- `app_void/src/main/jni/voidruntime/void_runtime_display.c`
- `app_void/src/main/jni/voidruntime/void_runtime_display_jni.c`

No build or device test has been run yet. Treat this as implemented, not validated.


## Follow-up: GLFW GLES context selection moved to VOID process configuration (2026-12-25)

The full caller order was inspected and made explicit: `GameRunner.launchGame()` applies version/mod variables through `JREUtils.setGameEnvironment()` first, then invokes `gameRenderer.setupEnvironment()` before `maybeSetupRenderer()`. The GLES render spec inserts `VOID_FORCE_GLES_CONTEXT=1` and `VOID_GLES_VERSION` into its environment map; `GameRenderer.setupEnvironment()` applies them with Android `Os.setenv`, ensuring renderer requirements take precedence over any same-named version variable. The GLFW Android window backend can therefore consume these values directly without reading MojoExec's render-spec struct.

A version-pinned patch in `app_void/src/main/jni/patches/glfw-gles-env.patch` removes `#include <mojoexec.h>` from `android_window.c` and selects the GLES client/version from the process environment. The CMake-time rewrite of `mojoexec.c` that duplicated these environment exports was removed. This is a narrow API decoupling, not a replacement for MojoExec's EGL/Vulkan loader or Android linker namespace implementation. Build/device validation remains pending.


## Implementation update: native state moved into VOID (2026-12-25; unvalidated)

The current patch removes `mojoexec_renderspec_t`, `mojoexec_renderspec`, `mojoexec_native_dir` and the affinity symbol from the built MojoExec header. The MojoExec namespace helper now calls `void_runtime_get_native_library_dir()`; its CMake target links to `voidruntime`. Legacy display/path/affinity JNI entry points are adapters into VOID-owned state, and the original MojoExec `affinity.c` is no longer compiled.

The active application path now uses `VoidRuntimeBridge.setNativeLibraryDir()`, `setDisplayParams()` and `setBigCoreAffinityEnabled()`. Two MojoExec Java operations remain in active app use: `prepareEgl` and `preloadVulkan`. The GLFW native path also consumes the EGL/Vulkan handle acquisition C ABI. The EGL/Vulkan loader itself remains third-party and is the next major replacement target. No build/device validation has been run.


## Vulkan configuration ownership update (2026-12-25; unvalidated)

Driver library, driver search path and QGL config path now live in `void_runtime_vulkan_config`. `GameRenderer` configures them through `VoidRuntimeBridge`; the patched `vulkan_loader.c` reads immutable snapshots from VOID state. Legacy MojoExec JNI entry points forward to the same setters. The private namespace label is `void-runtime-vulkan-driver`, and the private SONAME is `libvoidvulkan.so`.

This moves configuration state only. Driver loading, linker hooks, QGL file interception, namespace creation and Vulkan handle acquisition still depend on MojoExec implementation. Build/device validation is pending.


## Latest state migration update — 2026-12-25 (unvalidated)

Vulkan driver library/search path and QGL config path now live in `void_runtime_vulkan_config`. `GameRenderer` configures them through `VoidRuntimeBridge`; the patched `vulkan_loader.c` reads VOID-owned snapshots. The old MojoExec JNI setters are compatibility adapters only. The private driver namespace label is `void-runtime-vulkan-driver` and the isolated loader SONAME is `libvoidvulkan.so`.

The active app-facing MojoExec Java calls are now `prepareEgl` and `preloadVulkan`; the GLFW C ABI still uses the EGL/Vulkan handle functions. The actual loader, Android namespace implementation, linkerhook and QGL interception remain third-party. No build or device validation has run.


## Android linker namespace research — 2026-12-25

### Platform contract confirmed

The Android NDK documents `android_dlopen_ext()` and the `android_dlextinfo` structure, but explicitly marks `ANDROID_DLEXT_USE_NAMESPACE` as internal and states that there is no NDK API for creating or managing linker namespaces. The namespace pointer is opaque to ordinary NDK applications.

AOSP's Bionic source declares the namespace operations and exports symbols such as `android_create_namespace` and `android_link_namespaces` through `libdl_android`. Those are platform-internal interfaces, not a stable public NDK contract for third-party apps. Their presence in AOSP source must not be mistaken for a compatibility guarantee across Android releases or OEM builds.

References:
- Android NDK Dynamic Linker reference: https://developer.android.com/ndk/reference/group/libdl
- AOSP Bionic `android/dlext.h`: https://android.googlesource.com/platform/bionic/+/d90d067/libc/include/android/dlext.h
- AOSP `libdl_android` export map: https://android.googlesource.com/platform/bionic/+/667457767e873eeb9017ffa1ed0a62d27b0c64d1/libdl/libdl_android.map.txt
- AOSP Bionic namespace tests: https://android.googlesource.com/platform/bionic/+/refs/heads/main/tests/dlext_test.cpp

### What the pinned MojoExec backend actually does

The reviewed source at `MojoLauncher/mojoexec@9ec4b836e93900135bad823eaac16ebc81cf6b98` does not use only public NDK loader calls. Its namespace backend locates internal linker entry points, including through a custom ELF symbol reader that scans `/proc/self/maps`; on arm64 it also has an alternate locator. It then creates namespaces, links selected platform libraries, and calls `android_dlopen_ext()` with the resulting opaque namespace handle.

The namespace setup deliberately links `ld-android.so` and the native-loader libraries. The upstream source comments describe these links as necessary for internal loader symbol resolution and to avoid an OEM-specific deadlock. These are compatibility behaviors that need to be understood and tested, not copied blindly or deleted.

The existing implementation is therefore more than a wrapper around `dlopen`. Replacing it with plain `dlopen()`, or calling `android_dlopen_ext()` with a fabricated/null namespace, would not preserve custom-driver isolation.

### VOID implementation decision

Do not port `fake_dlfcn.c`, the arm64 locator, or MojoExec's namespace implementation by renaming files or symbols.

The VOID replacement must be a separately designed backend with:
1. A narrow VOID-owned namespace interface and explicit capability detection.
2. A documented-symbol path where available, with runtime validation of required symbols and function signatures.
3. A deliberate compatibility boundary for Android/OEM versions where those internal interfaces are unavailable; no blind memory scanning or unsafe guessed offsets.
4. Explicit failure when an isolated namespace is mandatory but cannot be created. Never silently load a custom driver into the app namespace.
5. A safe system-driver fallback only where the caller's renderer semantics permit it.
6. Device coverage across Android API levels and OEM linker implementations before removing the old backend.

### Call-site implication

`GLESRenderSpec.setupRenderer()` currently calls `MojoExec.prepareEgl()`. Its namespace requirement comes from the selected `GLESProvider`: the native provider and external ANGLE provider report that they do not require a separate namespace, while the system ANGLE provider reports that it does. A future fallback must preserve this distinction; it cannot simply disable namespace bypass globally.

The Vulkan custom-driver path has a stricter isolation requirement and must be treated separately from ordinary system Vulkan loading. The custom driver must not be loaded in the launcher's namespace merely to make initialization appear successful.

### Current engineering gate

This research establishes the platform constraint and replacement boundary; it does not implement or validate a new loader. The next code work is to define the VOID namespace capability API and test matrix, then build an independent implementation without copying MojoExec's ELF scanning or private linker hacks. Keep MojoExec in the build until EGL, system ANGLE, custom Vulkan driver isolation, and fallback behavior are covered by integrated Android tests.
