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
| `prepareEgl(String, boolean, boolean, int)` | `mojoexec.c` | Copies EGL path, optionally obtains the primary linker namespace and preloads EGL. Legacy GLES/version arguments are retained for JNI compatibility but ignored; GLES selection is owned by VOID process configuration. | Critical: Android linker namespace and load order. |
| `setDisplayParams(int,int,float)` | `mojoexec.c` compatibility JNI shim | Forwards to `void_runtime_set_display_params`; the active app caller uses `VoidRuntimeBridge`. | VOID-owned display state. |
| `setNativeLibraryDir(String)` | `mojoexec.c` compatibility JNI shim | Forwards to `void_runtime_set_native_library_dir`; the active app caller uses `VoidRuntimeBridge`. `utils.c` reads the VOID provider. | High: namespace search path and lifetime. |
| `configureCustomVulkanDriver(String,String)` | `vulkan_loader.c` compatibility JNI shim | Forwards driver library/search path to `void_runtime_vulkan_config`; active app caller uses `VoidRuntimeBridge`. | Critical: custom driver namespace and linker hook. |
| `setQglConfigPath(String)` | `vulkan_loader.c` compatibility JNI shim | Forwards the Qualcomm config path to `void_runtime_vulkan_config`; active app caller uses `VoidRuntimeBridge`. | High: arm64-specific fopen hook behavior. |
| `preloadVulkan()` | `vulkan_loader.c` | Attempts custom driver initialization. | Critical: driver loading and fallback semantics. |
| `setUseBigCoreAffinity(boolean)` | `mojoexec.c` compatibility JNI shim | Forwards to `void_runtime_set_big_core_affinity_enabled`; MojoExec no longer builds `affinity.c`. | VOID-owned affinity implementation. |

## C ABI consumed by GLFW

The VOID patch removes `mojoexec_renderspec_t`, `mojoexec_renderspec`, `mojoexec_native_dir` and `mojoexec_make_bigcore_affine()` from the built MojoExec interface. The remaining GLFW-facing C ABI is limited to:
- `mojoexec_acq_vulkan_handle()`.
- `mojoexec_acq_egl_handle()`.

The primary namespace path is supplied by `void_runtime_get_native_library_dir()`. Display metadata, GLES context selection and CPU-affinity state are owned by `voidruntime`.

GLFW's Android monitor mode now reads dimensions and refresh rate from the VOID-owned display state. Android context creation now reads `VOID_FORCE_GLES_CONTEXT` and `VOID_GLES_VERSION` from process environment, set by `GameRenderer.setupEnvironment()` before `maybeSetupRenderer()`. The pinned GLFW `android_window.c` no longer includes `mojoexec.h` or reads `force_gles_context` / `override_major_version`. The pinned MojoExec patch removes the render-spec type and globals from the built header and implementation. `egl_context.c` and Android Vulkan initialization still consume the two remaining MojoExec loader functions.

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

The active app calls `MojoExec.prepareEgl()` only when the selected GLES provider requires an isolated linker namespace (currently System ANGLE). Native GLES and External ANGLE now preload their renderer client libraries through the VOID-owned `void_runtime_gles_client` module. Custom Vulkan driver isolation still uses MojoExec. When the user selects the system Vulkan driver, GLFW now bypasses MojoExec and uses its standard Android `libvulkan.so` loading path. This avoids invoking the custom-driver namespace loader when no custom driver was configured. GLFW prefers the VOID GLES-client handle and falls back to MojoExec for the isolated-namespace case. Custom Vulkan driver configuration and QGL path, like display metadata, native-library path, GLES selection and CPU affinity, are VOID-owned. Legacy JNI entry points remain as compatibility shims into `voidruntime`; the MojoExec render-spec struct/global and original affinity source are removed from the patched build. The Android namespace helper, System ANGLE path, custom Vulkan loader and linkerhook remain third-party and have not been replaced.


## Follow-up: display mode state moved to VOID (2026-12-25)

The app call site for `setDisplayParams(int,int,float)` uses `VoidRuntimeBridge.setDisplayParams`. The VOID JNI bridge stores width, height and refresh rate in a mutex-protected process state; GLFW Android monitor code reads a snapshot through `void_runtime_get_display_params()`.

The pinned MojoExec patch removes the render-spec structure/global from the built interface. Its legacy `setDisplayParams` JNI symbol is retained only as a compatibility shim forwarding to VOID state; it no longer writes MojoExec-owned fields.

Validation: source-level review only; clean build and Android device test pending.


## GLES context selection decoupled from MojoExec (2026-12-25; pending validation)

The renderer setup order is enforced in `GameRunner.launchGame()`: `JREUtils.setGameEnvironment()` applies version/mod variables first, then `gameRenderer.setupEnvironment(activity)` applies renderer variables through Android `Os.setenv`, so the selected renderer's GLES requirements take precedence before `maybeSetupRenderer()` calls native EGL preparation. Based on that caller ordering, GLFW no longer needs MojoExec's process-global GLES render-spec fields. A VOID-maintained patch removes the MojoExec header and reads the already-exported `VOID_FORCE_GLES_CONTEXT` / `VOID_GLES_VERSION` values instead. This does not replace MojoExec's EGL loader, linker namespace, Vulkan driver handling, or native library path behavior.

The old `MojoExec.prepareEgl` GLES/version parameters remain in the Java/JNI signature for compatibility but are ignored by the patched native implementation. GLFW reads `VOID_FORCE_GLES_CONTEXT` and `VOID_GLES_VERSION`, set by the renderer before native EGL setup. A clean Android build and LTW/GL4ES/Mesa regression tests are required before considering this migration validated.


## VOID-owned native state migration (2026-12-25; source-level, pending build)

The pinned MojoExec patch removes the render-spec type/global and native-library-directory global from the built interface. `utils.c` obtains the namespace search path from `void_runtime_get_native_library_dir()`; the app sets it through `VoidRuntimeBridge.setNativeLibraryDir()`. The old MojoExec JNI setter remains only as a compatibility adapter into the same VOID state.

The MojoExec build no longer compiles `affinity.c`. The old affinity JNI entry point, if called by legacy code, forwards to `void_runtime_set_big_core_affinity_enabled()`. The old display setter similarly forwards to VOID display state. The remaining active MojoExec operations are EGL preparation, custom Vulkan driver configuration, QGL config path and Vulkan preload. Their loader implementations are still third-party and not yet replaced.

The patch is applied with `git apply --unidiff-zero` against the exact pinned submodule revision and guarded by reverse-check / forward-check logic. No clean native build or Android device validation has been run. Keep the independence estimate at 23% until that validation succeeds.


## Vulkan configuration state moved to VOID (2026-12-25; source-level, pending build)

The active `GameRenderer` path now calls `VoidRuntimeBridge.configureCustomVulkanDriver()` and `VoidRuntimeBridge.setQglConfigPath()`. The new `void_runtime_vulkan_config` module owns the driver library name, search path and optional QGL config path behind a mutex-protected snapshot API. The patched `vulkan_loader.c` reads that VOID state; legacy MojoExec JNI setters forward to the same provider.

The custom driver namespace is now named `void-runtime-vulkan-driver`, and the isolated Vulkan loader SONAME is `libvoidvulkan.so`. This changes internal names only; the loader still relies on MojoExec's namespace, hook and dynamic-loading implementation. The remaining active MojoExec runtime paths are isolated-namespace EGL/System ANGLE and custom Vulkan driver loading. Native GLES/External ANGLE use the VOID-owned GLES client loader; the system Vulkan preference uses GLFW's normal `libvulkan.so` loader. The remaining MojoExec paths are still pending replacement.

No build or device validation has been run. The independence estimate remains 23%.


## VOID-owned GLES client loading for app-namespace providers (2026-12-25; implementation pending validation)

The active GLES render-spec path now routes providers with `requiresNamespace() == false` through `VoidRuntimeBridge.prepareGlesClient()`. The new `void_runtime_gles_client` module opens the selected renderer client library (`libltw.so` or `libgl4es_114.so`) with `dlopen(RTLD_LOCAL | RTLD_NOW)`, retains the handle for process lifetime, and exposes it to the pinned GLFW Android backend. GLFW checks the VOID handle before falling back to MojoExec. Providers that require an isolated namespace (currently System ANGLE) continue through `MojoExec.prepareEgl()` unchanged.

This is a bounded replacement of the ordinary GLES client preload path, not a replacement for Android linker namespaces or the EGL provider itself. It deliberately preserves the System ANGLE path and the existing Vulkan backend. A clean build must verify the patch applies to the pinned GLFW revision, all ABIs compile, native symbol resolution succeeds, and Native GLES / External ANGLE / System ANGLE startup behavior remains intact. Host validation: the GLES-client C module compiled with `-std=c11 -Wall -Wextra -Werror` and a smoke test passed for null/empty paths, successful `dlopen`, idempotent repeated loading, and preservation of the existing handle after a failed load. This does not validate Android NDK/JNI integration, the GLFW patch application, ABI builds, or renderer startup on a device; do not count the migration as complete until those checks pass.


## VOID-owned system Vulkan selection (2026-12-25; pending Android validation)

The VOID Vulkan configuration state now exposes `void_runtime_has_custom_vulkan_driver()`. GLFW's Android loader hook returns `NULL` when no custom driver was configured, allowing its existing standard loader path to open Android's `libvulkan.so`. When a custom driver is configured, the hook retains the MojoExec isolation path. The app's `GameActivity` calls `GameRenderer.overrideVulkanDriver()` only when the system-driver preference is disabled, so the config state is the authoritative switch. Custom driver behavior is intentionally unchanged. This is a bounded removal of MojoExec from the system-driver path, not a replacement for custom Vulkan isolation. Build and device validation remain required.
