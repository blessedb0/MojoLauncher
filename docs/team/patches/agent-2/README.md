# Agent 2 — VOID Native Graphics Runtime Provider

Status: **review patch; isolated native contract only; not integrated**.

This provider is specifically the **native graphics loader boundary** for EGL/Vulkan. It is not the Java Runtime (JRE) distribution, download, manifest, signature, install, or update subsystem owned by Agent 1. The shared word “runtime” must not imply a dependency between these two systems.

## Patch contents

- `app_void/src/main/jni/voidruntime/void_runtime_provider.h`
- `app_void/src/main/jni/voidruntime/void_runtime_provider.c`
- `app_void/src/test/native/void_runtime_provider_test.c`

No renderer, GLFW, MojoExec, Java, JNI, CMake, Gradle, manifest, submodule, or application source integration is included. No source file from another agent is modified.

## Compatibility decisions with Agent 3 (GLFW)

Reviewed the current coordination-branch drafts:

- Agent 3 patch series base: GLFW upstream `63e379983175bff6d66d1f5443d137167be26e4a`.
- Current audited GLFW fork pin: `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.
- `0001-android-platform-registration.patch` currently defines `_glfwLoadEglAndroid()` and `_glfwLoadVulkanDriverAndroid()` as `void *` functions returning `mojoexec_acq_egl_handle()` / `mojoexec_acq_vulkan_handle()`.
- `0006-egl-vulkan-integration.patch` consumes those as GLFW loader module handles. It currently attempts ordinary EGL sonames if the Android EGL handle is null, and attempts `libvulkan.so` if the custom Vulkan handle is null.

The following interface decisions are proposed as the shared contract for a future Agent 2 adapter / Agent 3 patch 0007:

1. **Keep GLFW's loader seam stable.** The adapter presented to GLFW should continue returning the native loader handle as `void *`; GLFW must not depend on `void_runtime_handle_t` or include the provider's backend callback ABI.
2. **Keep ownership outside GLFW.** The provider adapter retains each `void_runtime_handle_t` wrapper while GLFW uses the borrowed native pointer. The wrapper/native handle must not be released until after GLFW has destroyed all EGL/Vulkan objects and completed loader teardown (`glfwTerminate`/equivalent). Only then may the adapter release wrappers, shut down the provider, and destroy it.
3. **Make requirements explicit before GLFW load.** The selected EGL requirement (app namespace vs isolated namespace) and Vulkan mode (system loader vs isolated custom driver) must be configured by the renderer/bootstrap owner before GLFW asks for a loader handle. The adapter must not infer isolation from a filename or silently weaken a request.
4. **Fail closed for isolated EGL.** If the renderer requested isolated EGL and provider acquisition fails or lacks `VOID_RUNTIME_CAP_EGL_ISOLATED_NAMESPACE`, the adapter must return failure. It must not let GLFW's ordinary soname loop become an implicit fallback. The current `0006` fallback is inherited draft behavior and must be gated by the explicit requirement in the future integration patch.
5. **Fail closed for custom Vulkan.** If a custom driver was selected and isolated loading is unavailable/fails, do not fall back to the system `libvulkan.so`; return an initialization error. The system loader path is allowed only when the selected mode is explicitly `VOID_RUNTIME_VULKAN_SYSTEM`.
6. **Preserve GLFW ABI isolation.** GLFW sees only borrowed native module handles. Provider lifecycle, diagnostics, capability checks and release remain in the VOID-owned adapter/bootstrap layer. The adapter's exact exported C functions and the configuration hand-off require a joint Agent 2/Agent 3 review before any integration patch is written.
7. **Retain MojoExec until replacement is validated.** Patches 0001–0006 may keep their current MojoExec calls for now. Do not remove them or alter their patch files as part of this contract. A future 0007 must replace only the approved acquisition seam after a real provider backend and ABI/device validation exist.

### GLFW conflict log and resolution

| Observed mismatch | Risk | Resolution for this batch |
|---|---|---|
| GLFW expects a raw `void *` module handle; provider exposes an opaque wrapper plus borrowed native handle | Passing the wrapper as a loader handle would be type-confused; releasing too early invalidates GLFW's handle | Preserve GLFW's raw-handle ABI through an Agent 2 adapter; adapter retains wrapper until GLFW teardown. No source changes made to Agent 3 patches. |
| GLFW's current EGL soname fallback can weaken an isolated EGL request | System/app namespace loading may occur after required isolation failed | Future adapter must carry explicit EGL requirement and suppress fallback for isolated requests. Existing draft remains unchanged and MojoExec remains active. |
| GLFW's current custom Vulkan null-handle fallback can select system Vulkan | A requested custom isolated driver could silently become the system loader | Future adapter must distinguish system mode from custom-driver mode and fail closed for custom mode. Existing draft remains unchanged. |
| GLFW's platform terminate path owns EGL teardown while provider owns native loader handles | Premature provider shutdown could invalidate a live loader | Provider wrapper ownership stays in the renderer/bootstrap adapter; release only after GLFW teardown has completed. Exact teardown hook is part of joint patch-0007 review. |

These are compatibility constraints, not completed GLFW integration. The current Agent 3 patch series is still marked draft and has not passed real `git apply --check`, build, ABI, or device tests according to its report.

## Compatibility boundary with Agent 1 (Java Runtime distribution)

- Agent 1 owns Java 17/21/25 runtime metadata parsing, artifact signature/hash validation, feed migration, installation and rollback. Java 8 remains a separate packaging flow.
- This provider owns only native EGL/Vulkan loader acquisition and native handle lifecycle.
- The provider accepts native library paths/driver configuration supplied by the graphics renderer; it does not download, parse, authenticate, install, select, or update a JRE.
- Agent 1's candidate `VoidRuntimeManifest` schema and tests do not depend on this C API. This C API does not depend on the JRE feed, `cert.pem`, `pojav_version`, Java runtime markers, or Java archive layout.
- No shared Java class, manifest, Gradle file, JNI method, or CMake file is proposed between the two workstreams. Any future path handoff must be an explicit renderer/native configuration value, not a dependency on the Java distribution parser.

This resolves the naming ambiguity: “Native Graphics Runtime Provider” and “Java Runtime Distribution” are separate layers with no direct dependency.

## Provider API semantics

### Capabilities

Capabilities are immutable declarations of backend behavior that has actually been verified. A backend must never advertise a capability merely because it intends to implement it.

| Capability | Required operation | Mechanism / portability | Current status |
|---|---|---|---|
| `EGL_APP_NAMESPACE` | EGL client opened in app namespace | NDK `dlopen`/`dlsym`; public API, subject to ABI/library availability | Contract only; existing VOID GLES client loader remains separate |
| `EGL_ISOLATED_NAMESPACE` | EGL client opened in isolated linker namespace | Android private linker namespace creation/linking and extended dlopen behavior; no stable public NDK API for arbitrary namespaces | Unsupported by new provider; MojoExec remains active |
| `VULKAN_SYSTEM_LOADER` | Platform Vulkan loader | Public platform loader path where device/OS exposes Vulkan | Contract only; current system path unchanged |
| `VULKAN_CUSTOM_DRIVER_ISOLATED` | Custom Vulkan driver in isolated namespace | Private namespace plus loader/driver interposition and loader identity behavior | Unsupported by new provider; MojoExec remains active |
| `VULKAN_QGL_INTERCEPT` | QGL config redirection for custom Vulkan | Existing arm64-specific `fopen` interception; no portable public NDK equivalent | Unsupported by new provider; MojoExec remains active |
| `ANDROID_PRIVATE_LINKER_NAMESPACE` | Private Android namespace mechanism available and verified | Private Android linker symbols; API/OEM-sensitive, not stable NDK ABI | No backend claims it |
| `ANDROID_PRIVATE_LINKER_HOOKS` | Required linker hook behavior available and verified | Private hook/symbol behavior; API/OEM/ABI-sensitive | No backend claims it |

No Android API-level/OEM support range is claimed for private linker APIs. A future implementation must produce a tested device/API/ABI matrix and runtime capability probe. Unsupported combinations must fail closed.

### Isolation and failure behavior

- EGL requests specify either `VOID_RUNTIME_EGL_APP_NAMESPACE` or `VOID_RUNTIME_EGL_ISOLATED_NAMESPACE`.
- Vulkan requests specify either `VOID_RUNTIME_VULKAN_SYSTEM` or `VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED`.
- Missing isolated EGL or custom-driver Vulkan capability returns `VOID_RUNTIME_ERROR_ISOLATION_REQUIRED` before invoking backend callbacks. No app-namespace `dlopen` or system-loader fallback is attempted by the provider.
- QGL redirection is an independent capability. A QGL path with no QGL capability returns `VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE` before backend invocation. QGL parameters are rejected on the system Vulkan mode.
- Backend operation failure returns `VOID_RUNTIME_ERROR_BACKEND_FAILED`; backend callbacks must clean any partially acquired resources before returning failure.
- A successful backend callback must return a non-NULL native handle. If wrapper allocation then fails, the provider immediately calls backend `release_handle`.

### State machine

`CREATED -> INITIALIZING -> READY` on successful initialization.

`CREATED -> INITIALIZING -> FAILED` on failed initialization; provider invokes backend `shutdown` once as the required partial-initialization cleanup.

`READY -> SHUTDOWN` on successful shutdown, only when there are no active handles.

`FAILED -> SHUTDOWN` is allowed after failed initialization cleanup and only when no handles exist. `SHUTDOWN -> destroy` frees the provider. A never-initialized `CREATED` provider may be destroyed directly. Repeated initialization, repeated shutdown, operations outside `READY`, or destroy while `READY`/`INITIALIZING`/handles-active are rejected.

### Handle ownership, validity and closure

- Provider wrapper handles are allocated/freed by the provider API. Each successful prepare creates one wrapper and increments the provider's active-handle count.
- Backend owns the native resource and defines its release callback. The provider calls `release_handle(userdata, resource, native_handle)` exactly once when the wrapper is released, or immediately if wrapper allocation fails after backend success.
- `void_runtime_handle_get_native()` returns a **borrowed** native pointer. It does not transfer ownership, increment a reference count, or extend lifetime. The pointer is valid only until the corresponding wrapper is released.
- The caller must stop all use of the native pointer before releasing the wrapper. For GLFW, that means after loader/context teardown, not merely after initialization returns.
- Provider shutdown refuses with `VOID_RUNTIME_ERROR_HANDLES_STILL_ACTIVE` while any wrapper remains active. Shutdown never invalidates outstanding native handles.
- Release each wrapper exactly once. Calling release again through a freed pointer is invalid C usage; the API cannot make a stale pointer safe.
- `userdata` is borrowed by the provider and must outlive provider destruction.

### Concurrency and reentrancy

ABI v1 is deliberately **externally serialized**, not internally thread-safe. All provider calls, getters, prepare/release operations and shutdown must be serialized by one owner thread or protected by caller-side synchronization. Backend callbacks must not re-enter the same provider. The API contains no mutexes, thread-affinity enforcement, atomic reference counting or concurrent destruction protection. A later ABI may add explicit synchronization, but callers must not assume it now.

## MojoExec responsibilities retained

- `MojoExec.prepareEgl(...)` for namespace-required EGL preparation.
- `mojoexec_acq_egl_handle()` for the retained isolated EGL client handle.
- `MojoExec.preloadVulkan()` and `mojoexec_acq_vulkan_handle()` for custom-driver loading.
- Private namespace creation/linking and symbol discovery; linker-hook behavior; unique Vulkan loader SONAME behavior; arm64 QGL interception.

No MojoExec API is disabled or removed by this patch.

## Reproducible host validation

Run from the repository root after applying the patch:

```sh
cc -std=c11 -Wall -Wextra -Werror -pedantic \
  -Iapp_void/src/main/jni/voidruntime \
  app_void/src/main/jni/voidruntime/void_runtime_provider.c \
  app_void/src/test/native/void_runtime_provider_test.c \
  -o /tmp/void_runtime_provider_test
/tmp/void_runtime_provider_test
```

Sanitizer run used in the Agent 2 workspace:

```sh
cc -std=c11 -Wall -Wextra -Werror -pedantic \
  -fsanitize=address,undefined -g \
  -Iapp_void/src/main/jni/voidruntime \
  app_void/src/main/jni/voidruntime/void_runtime_provider.c \
  app_void/src/test/native/void_runtime_provider_test.c \
  -o /tmp/void_runtime_provider_test
/tmp/void_runtime_provider_test
```

Results for both commands: `void_runtime_provider_test: all tests passed`.

The test covers state preconditions, successful app-namespace EGL and system Vulkan paths, explicit isolation failures with backend callback counters proving no fallback callback ran, QGL capability rejection, QGL rejection on system Vulkan, active-handle shutdown refusal, release, initialization failure cleanup and invalid capability combinations.

Also run:

```sh
git apply --check docs/team/patches/agent-2/0001-void-runtime-provider-contract.patch
```

Previously verified against the clean code-branch worktree: `PATCH_APPLY_CHECK_OK`. This was a patch applicability check only, not a source integration or Android build. Re-run it against the exact current `void-launcher` HEAD before any future integration.

## Not run / limitations

- No Android NDK build, ABI build, APK, renderer startup, GLFW build, or device test.
- No backend implementation is registered; this is a provider contract/dispatcher and host test double only.
- No CMake/Gradle/JNI integration and no renderer/GLFW integration.
- No Android API/OEM private-linker support matrix can be claimed without real devices and runtime tests.
- No independence percentage change is justified; MojoExec remains active for the capabilities above.