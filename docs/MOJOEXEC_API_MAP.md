# MojoExec API and native coupling map — 2026-12-25

## Exact source pin

- Repository: https://github.com/MojoLauncher/mojoexec
- Revision: `9ec4b836e93900135bad823eaac16ebc81cf6b98`
- Java binding: `jni_bindings/src/main/java/git/artdeell/mojoexec/MojoExec.java`
- Public C header: `include/mojoexec.h`
- Main implementation: `mojoexec.c`
- Vulkan implementation: `vulkan_loader.c`
- Namespace helpers: `driver_helper/nsbypass.c`
- Build targets: `mojoexec`, `linkerhook`, and arm64-only `fopenhook`.

## Java JNI surface

| Method | Native implementation | Responsibility | Replacement risk |
|---|---|---|---|
| `prepareEgl(String, boolean, boolean, int)` | `mojoexec.c` | Copies EGL path, optionally obtains Android primary linker namespace, preloads EGL and configures forced GLES/version fields. | Critical: Android linker namespace and load order. |
| `setDisplayParams(int,int,float)` | `mojoexec.c` | Stores width, height and refresh rate in render-spec state. | Low complexity, but GLFW monitor code consumes the fields. |
| `setNativeLibraryDir(String)` | `mojoexec.c` | Stores native library directory; used to create primary linker namespace. | High: namespace search path and lifetime. |
| `configureCustomVulkanDriver(String,String)` | `vulkan_loader.c` | Stores driver library and optional isolated search path. | Critical: custom driver namespace and linker hook. |
| `setQglConfigPath(String)` | `vulkan_loader.c` | Stores Qualcomm config override path. | High: arm64-specific fopen hook behavior. |
| `preloadVulkan()` | `vulkan_loader.c` | Attempts custom driver initialization. | Critical: driver loading and fallback semantics. |
| `setUseBigCoreAffinity(boolean)` | `affinity.c` | Enables old thread affinity hook. | This call path was moved to VOID's bridge; old implementation remains compiled in upstream submodule. |

## C ABI consumed by GLFW

The public header declares:
- `mojoexec_renderspec` with `force_gles_context`, `override_major_version`, `disp_width`, `disp_height`, `disp_hz`.
- `mojoexec_native_dir`.
- `mojoexec_acq_vulkan_handle()`.
- `mojoexec_acq_egl_handle()`.
- `mojoexec_make_bigcore_affine()` (affinity call redirected by VOID CMake integration, but symbol remains in the upstream source).

GLFW's Android monitor mode now reads dimensions and refresh rate from the VOID-owned display state. Android context creation now reads `VOID_FORCE_GLES_CONTEXT` and `VOID_GLES_VERSION` from process environment, set by `GameRenderer.setupEnvironment()` before `maybeSetupRenderer()`. The pinned GLFW `android_window.c` no longer includes `mojoexec.h` or reads `force_gles_context` / `override_major_version`. `egl_context.c` still consumes MojoExec EGL/Vulkan loader functions; the old render-spec fields remain in the third-party component but are no longer consumed by this app's GLFW integration.

## Internal behavior that must be preserved or deliberately redesigned

### EGL
- Stores the Java EGL path in native-owned memory.
- If namespace bypass is requested, obtains the primary namespace first.
- Opens EGL with `RTLD_LOCAL | RTLD_NOW`, either through `android_dlopen_ext` in the primary namespace or ordinary `dlopen`.
- Only sets forced GLES fields after successful preload.

### Android linker namespace
- The namespace helper dynamically locates private Android linker namespace functions.
- Creates an isolated namespace and links selected platform libraries.
- Uses the native library directory as part of namespace setup.
- This is version-sensitive Android behavior; do not replace it with a plain `dlopen` wrapper.

### Vulkan
- Supports system Vulkan fallback.
- For custom drivers, creates a driver namespace when a custom path is supplied.
- Loads linker hook support and uses a uniquely named Vulkan loader copy to avoid SONAME collisions.
- On arm64, can install a QGL config fopen hook.
- The native path contains project-specific symbols and logging, including `libmjlvlk.so` and `app__pojav_linkerhook_pass_handles`; these need provenance and redesign, not blind string replacement.

## Safe replacement order

1. Replace the display render-spec data with a VOID-owned struct and accessors, after confirming every GLFW read/write.
2. Replace native library path storage and lifecycle with a VOID-owned API, while retaining the exact namespace search behavior until independently implemented and tested.
3. Move EGL loading behind a VOID-owned API only after Android linker namespace behavior and error semantics are covered by tests.
4. Move custom Vulkan driver configuration, QGL override and preload logic as a separate workstream.
5. Remove old Java JNI bindings, C symbols, CMake target and submodule only after all call sites and dynamic symbols are gone.

Do not copy the source into a new VOID file and merely rename symbols. For any adapted source, retain required license notices and clearly document provenance. For clean-room replacements, use independently derived requirements and tests.

## Validation required

- All supported Android ABIs compile.
- EGL load with and without namespace bypass behaves correctly.
- LTW and GL4ES start.
- Mesa/Zink/Turnip paths tested only on supported hardware.
- F3 monitor dimensions and refresh rate remain correct.
- Renderer native-library search paths remain correct.
- No unresolved JNI/native symbols.
- No regression in Minecraft startup, surface recreation or exit.

## Current status

The affinity call was moved to VOID-owned code, but the remaining six Java methods and the native EGL/Vulkan behavior still depend on MojoExec. This document is an API map and staged plan, not a claim that MojoExec has been replaced.


## Follow-up: display mode state moved to VOID (2026-12-25)

The app call site for `setDisplayParams(int,int,float)` has been migrated to `VoidRuntimeBridge.setDisplayParams`. The new VOID JNI bridge stores width, height and refresh rate in a mutex-protected process state; GLFW Android monitor code reads a snapshot through `void_runtime_get_display_params()`. The CMake integration patches the pinned GLFW Android monitor source and links GLFW to `voidruntime`.

This removes one app-to-MojoExec JNI call and removes GLFW's monitor-mode read dependency on `mojoexec_renderspec.disp_width/disp_height/disp_hz`. The original MojoExec setter remains in the third-party submodule and still writes its legacy fields, but the VOID app no longer calls it. It is not safe to delete the submodule or its render-spec header yet because EGL forced-GLES state and Vulkan/EGL loader functions remain in use.

Validation: source-level review only; clean build and Android device test pending.


## GLES context selection decoupled from MojoExec (2026-12-25; pending validation)

The renderer setup order is enforced in `GameRunner.launchGame()`: `JREUtils.setGameEnvironment()` applies version/mod variables first, then `gameRenderer.setupEnvironment(activity)` applies renderer variables through Android `Os.setenv`, so the selected renderer's GLES requirements take precedence before `maybeSetupRenderer()` calls native EGL preparation. Based on that caller ordering, GLFW no longer needs MojoExec's process-global GLES render-spec fields. A VOID-maintained patch removes the MojoExec header and reads the already-exported `VOID_FORCE_GLES_CONTEXT` / `VOID_GLES_VERSION` values instead. This does not replace MojoExec's EGL loader, linker namespace, Vulkan driver handling, or native library path behavior.

The old `MojoExec.prepareEgl` parameters still populate legacy render-spec fields, but the app's GLFW context-selection path no longer consumes those fields. A clean Android build and LTW/GL4ES/Mesa regression tests are required before considering this migration validated.
