# MojoExec pinned-source audit

Updated: 2026-12-25  
Repository pin: `MojoLauncher/mojoexec@9ec4b836e93900135bad823eaac16ebc81cf6b98`  
VOID integration: `app_void/src/main/jni/patches/mojoexec-void-runtime-bridge.patch`

## Purpose

This audit describes the exact native/JNI contract still supplied by the MojoExec submodule. It is a source-level audit, not a completed replacement. The submodule is MIT-licensed according to its repository metadata and contains a LICENSE file; retain its copyright/license notices for any code that remains or is adapted.

## Contract consumed by the launcher

The Java binding is `git.artdeell.mojoexec.MojoExec`. Its native methods are:

| JNI method | Native responsibility | VOID migration status |
|---|---|---|
| `prepareEgl(path, useBypass, useGles, version)` | Stores EGL path, optionally creates primary isolated namespace, preloads EGL and sets render-spec GLES fields | GLES configuration state is redirected to VOID by the patch; EGL namespace and preload implementation still reside in MojoExec |
| `setDisplayParams(width,height,hz)` | Publishes display metadata for GLFW monitor mode | Forwarded to VOID-owned display state by the patch |
| `setNativeLibraryDir(dir)` | Sets the library directory used to create the primary linker namespace | Forwarded to VOID-owned path state; MojoExec still creates/uses the namespace |
| `setUseBigCoreAffinity(enabled)` | Enables the CPU-affinity preference | Forwarded to VOID-owned affinity state; GLFW call site is redirected by CMake |
| `configureCustomVulkanDriver(name,path)` | Configures custom Vulkan driver library and search path | Still implemented by MojoExec |
| `setQglConfigPath(path)` | Configures Adreno QGL config redirection | Still implemented by MojoExec |
| `preloadVulkan()` | Loads custom Vulkan driver and hooks the system Vulkan loader | Still implemented by MojoExec |

The public native header additionally exports:
- `mojoexec_acq_egl_handle()`
- `mojoexec_acq_vulkan_handle()`
- `mojoexec_make_bigcore_affine()`
- global `mojoexec_renderspec`
- global `mojoexec_native_dir`

VOID's current bridge patch removes the render-spec and native-directory globals from the public header and source, then forwards legacy JNI state setters into VOID-owned state. It does not yet replace the underlying namespace loader or custom Vulkan implementation.

## Native implementation groups

### Android linker namespace subsystem — critical blocker

The pinned source contains:
- `driver_helper/nsbypass.c`
- `driver_helper/android_namespace_func.h`
- `driver_helper/func_locator.c`
- `driver_helper/arm64_func_locator.c`
- `driver_helper/fake_dlfcn.c`
- `driver_helper/hook.c`

The implementation locates private linker namespace functions, creates isolated namespaces, links selected system libraries, and calls `android_dlopen_ext` with `ANDROID_DLEXT_USE_NAMESPACE`. It also has a unique-library path that copies/patches ELF SONAME metadata and loads the patched file by file descriptor. These are not ordinary portable NDK loader calls. Do not replace them with a fake namespace pointer or plain `dlopen()`; that would not preserve the isolation semantics required by custom drivers and System ANGLE.

### Custom Vulkan driver loader — still Mojo-owned

`vulkan_loader.c` configures and loads a custom driver in the primary or separate isolated namespace. It loads a linker hook, obtains Android's exported namespace accessor, forwards driver handles to the hook, and loads a uniquely renamed system Vulkan loader. On ARM64 it can also redirect the Adreno QGL configuration file through a custom `fopen` hook.

The VOID GLFW patch now bypasses this path when no custom Vulkan driver is configured and lets GLFW load Android's system Vulkan loader. When a custom driver is selected, this MojoExec path remains active. This is an intentional compatibility boundary, not a completed Vulkan migration.

### CPU affinity — state moved, implementation partly moved

The pinned `affinity.c` discovers the CPU with the highest reported maximum frequency and applies `sched_setaffinity` to the calling thread. VOID has its own affinity implementation and state; the GLFW call site is redirected to it by the CMake source integration. The legacy JNI setter forwards into VOID state. Keep behavior opt-in and validate on devices where CPU frequency sysfs nodes are restricted or absent.

### EGL client loading — partially replaced

VOID's `void_runtime_gles_client` loads ordinary app-namespace GLES client libraries and GLFW prefers that handle. The patched GLFW code still falls back to `mojoexec_acq_egl_handle()` when VOID cannot load the client. That fallback is required for paths such as System ANGLE that currently depend on namespace isolation. Removing it before a tested replacement would regress renderer compatibility.

## Patch and build integration observations

- The VOID patch is applied to the pinned MojoExec working tree during CMake configuration. It is guarded by exact submodule revision checks and an apply/reverse-check sequence.
- The patched target is still named `mojoexec`; the JNI package/class remains `git.artdeell.mojoexec.MojoExec`. This is an ABI bridge and a remaining inherited identifier, not evidence that the implementation has been replaced.
- The patch retains namespace-loader sources, linker hooks, custom Vulkan driver logic, and legacy acquisition entry points. It redirects state ownership for display parameters, native-library path storage and CPU affinity, while preserving the existing runtime path.
- The app's CMake target `mojort` and native `mojoawt` are separate inherited components. They are not covered by this audit and must not be assumed replaced because MojoExec state was redirected.

## Replacement sequence

1. Define a VOID-owned runtime interface with explicit contracts for library loading, driver isolation, renderer selection, display metadata and affinity.
2. Keep the current MojoExec backend behind that interface as a compatibility provider while the VOID backend is developed.
3. Implement a supported and testable replacement for isolated driver loading. The Android public NDK does not expose a stable API for creating arbitrary isolated linker namespaces; the design must account for this platform limitation rather than reimplement private linker internals under a new name.
4. Migrate ordinary EGL client loading first, then validate every renderer/provider combination. Retain the legacy namespace fallback until System ANGLE and custom driver paths have a valid replacement.
5. Reimplement custom Vulkan integration only after mapping all ABI-specific behavior, QGL configuration handling, driver isolation, linker hooks and failure recovery.
6. Remove the JNI compatibility class and submodule only after all Java/C/C++ callers have migrated and the full Android build/device matrix passes.

## Validation status

- Pinned source and JNI contract inspected: complete.
- VOID bridge patch source reviewed: complete.
- Patch application against a fresh initialized submodule checkout: not run in this audit.
- Android NDK build and device validation: not run.
- System ANGLE, LTW, GL4ES, system Vulkan and custom Vulkan compatibility: not newly tested.
- Independence estimate: unchanged at 23%.
