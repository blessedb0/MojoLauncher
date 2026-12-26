# Agent 2 — VOID Native Graphics Runtime Provider (Round 2 delivery)

Status: **provider backend implemented and host-validated; not integrated into the launcher**. The GLFW adapter is deliberately not included in this patch because Agent 3 has not accepted the earlier seam and the project owner has required shared adapter/lifecycle decisions to be reviewed jointly.

## Scope and ownership

This delivery owns only:

- `app_void/src/main/jni/voidruntime/void_runtime_provider.c` — two ABI-v1 validation corrections, preserving the published public API.
- `app_void/src/main/jni/voidruntime/void_runtime_loader_backend.c`
- `app_void/src/main/jni/voidruntime/void_runtime_loader_backend.h`
- `app_void/src/test/native/voidruntime_backend/**` — host tests, fake libraries, isolated CMake fixture and NDK compile script.

It does **not** contain GLFW source, an adapter implementation/header, renderer/bootstrap wiring, MojoExec changes, shared CMake/Gradle changes, or submodule changes. The CMake project is an isolated test/compile fixture only.

## Implemented backend

The backend uses the platform's public dynamic-loader API:

- EGL app namespace: `dlopen(path, RTLD_NOW | RTLD_LOCAL)`.
- Explicit EGL soname policy: `libEGL.so`, or a normalized absolute path.
- System Vulkan: `dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL)` only when `VOID_RUNTIME_VULKAN_SYSTEM` is explicitly requested.
- Handle release: exactly one provider release callback per wrapper; the callback performs `dlclose`.

Path policy rejects empty/oversized values, relative paths (except the explicit EGL soname), `.` and `..` segments, repeated separators, control characters, backslashes and semicolons. This is lexical validation, not filesystem canonicalization; the Android linker still decides whether the library and dependencies are accessible in the app namespace.

The backend advertises exactly:

- `VOID_RUNTIME_CAP_EGL_APP_NAMESPACE`
- `VOID_RUNTIME_CAP_VULKAN_SYSTEM_LOADER`

`dlopen` uses the caller's current namespace; it does **not** create an isolated linker namespace.

## Fail-closed capability matrix

| Request | Result | Fallback |
|---|---|---|
| EGL app namespace | Supported via public `dlopen` | None beyond explicit `libEGL.so` or supplied absolute path |
| EGL isolated namespace | `VOID_RUNTIME_ERROR_ISOLATION_REQUIRED` | No app namespace fallback |
| Vulkan system loader | Supported via explicit `libvulkan.so` | No custom-driver substitution |
| Custom Vulkan isolated driver | `VOID_RUNTIME_ERROR_ISOLATION_REQUIRED` | No system loader fallback |
| QGL interception | Unsupported | No interception or path rewrite |
| Private linker namespace/hooks | Unsupported | No private symbol lookup, structure scanning or fabricated handles |

MojoExec remains responsible for all existing isolated EGL/custom Vulkan/QGL flows. This patch does not change any current renderer call site or disable any MojoExec path.

## Contract corrections included

The original ABI-v1 provider contract accepted unknown capability bits and allowed system Vulkan requests to pass driver-search or QGL arguments through to the backend. The 0002a patch corrects both validations before backend dispatch. The ABI version and public function signatures are unchanged.

## Host validation

Run after applying patches 0001, 0002a, 0002b and 0002c in order:

```sh
app_void/src/test/native/voidruntime_backend/run-host-tests.sh
SANITIZE=1 app_void/src/test/native/voidruntime_backend/run-host-tests.sh
CC=clang app_void/src/test/native/voidruntime_backend/run-host-tests.sh
cmake -S app_void/src/test/native/voidruntime_backend \
  -B /tmp/void-runtime-provider-build -G Ninja -DCMAKE_BUILD_TYPE=Debug
cmake --build /tmp/void-runtime-provider-build --parallel
ctest --test-dir /tmp/void-runtime-provider-build --output-on-failure
```

Observed in this environment:

- GCC `cc` 14.2.0 strict C11 build: both host executables passed.
- GCC AddressSanitizer + UndefinedBehaviorSanitizer: both executables passed.
- Clang 17 strict C11 build: both executables passed.
- CMake 3.31.6 + Ninja: configure/build succeeded; CTest 2/2 passed.
- Full clean patch-series replay: patch 0001 `git apply --check` + apply, then each of 0002a, 0002b and 0002c with `git apply --check` + apply, followed by `git diff --check`, all succeeded.
- The contract's original `void_runtime_provider_test` passed in normal and ASan/UBSan builds.

The tests load temporary fake EGL and Vulkan shared objects, resolve a test symbol with `dlsym`, prove that handles remain loaded until release, test two independently retained EGL handles, reject malformed and over-limit paths, reject isolated/custom modes without fallback, reject system Vulkan custom/QGL arguments, reject unknown capability bits, verify active-handle shutdown refusal, verify failed-initialization cleanup, and verify missing system Vulkan returns no handle. The missing-loader test wraps `dlopen` for `libvulkan.so`, so the failure case is deterministic even on hosts that have a Vulkan loader installed.

## Android NDK status

No Android ABI build was possible in this environment:

- `ANDROID_NDK_HOME` is unset.
- `ANDROID_NDK_ROOT` is unset.
- `build-android-abis.sh` exited with status 2 and printed: `Android NDK unavailable: set ANDROID_NDK_HOME or ANDROID_NDK_ROOT to an installed NDK`.

When available, run:

```sh
ANDROID_NDK_HOME=/path/to/android-ndk \
ANDROID_ABIS=arm64-v8a,armeabi-v7a,x86,x86_64 \
app_void/src/test/native/voidruntime_backend/build-android-abis.sh
```

This script compiles the isolated provider library only. It does not build an APK or validate runtime behavior on Android devices.

## GLFW coordination — explicitly not implemented here

Agent 3's current report (`docs/team/reports/agent-3.md`, blob `4188aea319a45e0e081b0835beb2deb355adbbbd`) explicitly declined acceptance of the previous adapter proposal because it lacked an exact header/function contract, mode handoff before GLFW loader initialization, explicit fallback suppression, and verified teardown ordering. Agent 3 also identified that its platform unload path must not `dlclose` a borrowed provider handle before the provider releases it.

Per the project owner's instruction, Agent 2 does not now create or alter an adapter header, adapter implementation, GLFW patch, or GLFW-owned interface unilaterally. The provider backend is independently complete for public loader paths. The remaining adapter contract requires a joint coordinator/Agent 2/Agent 3 decision covering:

1. EGL app-versus-isolated mode and Vulkan system-versus-custom-isolated mode selection before GLFW's loader request.
2. How an isolation-required failure suppresses GLFW's generic EGL soname fallback and Vulkan system fallback.
3. Which layer owns the borrowed raw module pointer and wrapper retention.
4. Exact release ordering after renderer objects and GLFW loader/platform teardown.
5. Serialized owner-thread and error-propagation rules.

No claim of Agent 3 acceptance is made. No GLFW file was modified.

## Integration, compatibility and rollback

- No renderer or GLFW call site is connected to this backend.
- No shared CMake or Gradle file is modified.
- No MojoExec code or active fallback is removed.
- No Android API-level, OEM, ABI, APK or device compatibility range is claimed.
- Rollback is to omit/revert the 0002a–0002c patch series; patch 0001 remains the standalone provider contract, and all current MojoExec behavior remains unchanged.

Patches 0002a–0002c must be reviewed and transferred by the coordinator; do not merge the coordination branch wholesale.


## Round 3 — concrete adapter ABI (review patch)

Apply after 0001 and 0002a–0002c:

1. `0003a-void-glfw-loader-adapter.patch`
2. `0003b-void-glfw-loader-lease-tombstones.patch`
3. `0003c-void-glfw-loader-adapter-tests.patch`

The exact header is `app_void/src/main/jni/voidruntime/void_glfw_loader_adapter.h`. It exposes create/configure/initialize, EGL and Vulkan acquire, lease-based release, shutdown and destroy. Configuration must be immutable before `glfwInit()`. Every acquire returns a borrowed native module pointer plus a unique opaque lease token. GLFW must retain the token and must not call ordinary `dlclose` for provider-owned pointers.

The adapter mutex serializes provider and registry operations. Each lease token is unique per acquisition, even when `dlopen` returns the same native pointer. Released tokens remain as tombstones until adapter destruction, making duplicate release deterministic. Shutdown refuses while leases are active and is called only after GLFW termination. Isolated EGL and custom isolated Vulkan remain fail-closed; no weaker-mode fallback is attempted.

Current capability support remains only EGL app namespace and explicit system Vulkan. The adapter does not replace MojoExec isolated namespaces, Mesa custom-driver loading or QGL. Existing MojoExec paths must remain available for those modes.

Host tests and a standalone runner are included in 0003c, but **Round 3 tests have not yet been executed**. No Android NDK, ABI, APK, GLFW or device validation is claimed. Agent 3 must review and explicitly accept the ABI before any GLFW-owned integration patch is created.
