# Agent 2 — Round 2 completion report

Status: **public-loader backend implementation delivered as a review patch; host validation passed; Android and GLFW integration remain gated**.

## Revisions reviewed

- Official source branch `void-launcher`: `e843656a37013b0ec4d011f7cd6658747a1db025` (re-fetched before source comparison; unchanged at final check).
- Coordination branch before publication: `93660a11e06b0dfa96bef4db7e219c231ebd992a`.
- Shared completion directive: `docs/team/ROUND-2-COMPLETION-BATCH.md`.
- Individual continuation prompt: `docs/team/prompts/ROUND-2-CONTINUE-AGENT-2.md`.
- Agent 3 current report reviewed: blob `4188aea319a45e0e081b0835beb2deb355adbbbd`.
- Agent 3 current README reviewed: blob `7013bebe5bce8a8a1d3ba4412fa93d4900166111`.
- Agent 3 patch series reviewed, including Android loader integration patch `0006-android-vulkan-egl-integration.patch` (blob `365ce7139834fc1d9270ee7aaf5c60427ada8fb4`) and renderer state bridge `0007-void-renderer-state-bridge.patch` (blob `cd431cd23178fdd507a28a3417041ade2d850353`).

The current source branch contains an existing `voidruntime` directory with GLES-client, Vulkan-config, paths, display and affinity helpers, but no provider backend source/header. Renderer call sites remain connected to MojoExec for namespace-required EGL and Mesa/custom Vulkan. No source branch file was edited.

## Delivered patch

`docs/team/patches/agent-2/0002a-void-runtime-loader.patch`, `0002b-void-runtime-loader-tests.patch`, and `0002c-void-runtime-loader-lifecycle-tests.patch`, applied in that order after `0001-void-runtime-provider-contract.patch`.

The patch contains only provider/backend-owned files:

- `app_void/src/main/jni/voidruntime/void_runtime_loader_backend.c`
- `app_void/src/main/jni/voidruntime/void_runtime_loader_backend.h`
- ABI-v1 validation fixes in `app_void/src/main/jni/voidruntime/void_runtime_provider.c`
- `app_void/src/test/native/voidruntime_backend/**` host tests and isolated build scripts.

No GLFW adapter header or source is included. No GLFW patch, renderer call site, MojoExec file, JNI, shared CMake, Gradle or submodule pin is modified.

## Implementation

- Real app-namespace EGL loader using public `dlopen(RTLD_NOW | RTLD_LOCAL)`.
- Explicit EGL soname `libEGL.so` or normalized absolute-path policy.
- Real explicitly selected system Vulkan loader using `dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL)`.
- `dlclose` release callback owned by provider handles.
- Capabilities advertise only app-namespace EGL and system Vulkan.
- Isolated EGL/custom Vulkan fail with `VOID_RUNTIME_ERROR_ISOLATION_REQUIRED`; no fallback is attempted.
- QGL/private linker hooks/namespaces remain unsupported.
- Provider ABI-v1 now rejects unknown capability bits and rejects custom driver/search/QGL parameters in system Vulkan mode before backend callback dispatch. Public ABI version/signatures are unchanged.

## Validation actually executed

Toolchain:

- GCC `cc` 14.2.0.
- Clang 17.
- CMake 3.31.6.
- Ninja available.

Exact clean-series validation:

```sh
git init -q
git apply --check docs/team/patches/agent-2/0001-void-runtime-provider-contract.patch
git apply docs/team/patches/agent-2/0001-void-runtime-provider-contract.patch
git apply --check docs/team/patches/agent-2/0002a-void-runtime-loader.patch
git apply docs/team/patches/agent-2/0002a-void-runtime-loader.patch
git apply --check docs/team/patches/agent-2/0002b-void-runtime-loader-tests.patch
git apply docs/team/patches/agent-2/0002b-void-runtime-loader-tests.patch
git apply --check docs/team/patches/agent-2/0002c-void-runtime-loader-lifecycle-tests.patch
git apply docs/team/patches/agent-2/0002c-void-runtime-loader-lifecycle-tests.patch
git diff --check
```

Result: `FINAL_SPLIT_PATCH_SERIES_APPLY_OK`.

Provider contract tests:

```sh
cc -std=c11 -Wall -Wextra -Werror -pedantic \
  -Iapp_void/src/main/jni/voidruntime \
  app_void/src/main/jni/voidruntime/void_runtime_provider.c \
  app_void/src/test/native/void_runtime_provider_test.c \
  -o /tmp/void_runtime_provider_contract_test
/tmp/void_runtime_provider_contract_test
```

Result: `void_runtime_provider_test: all tests passed`.

The same contract test passed with `-fsanitize=address,undefined` and `ASAN_OPTIONS=detect_leaks=1`.

Backend tests:

```sh
app_void/src/test/native/voidruntime_backend/run-host-tests.sh
SANITIZE=1 app_void/src/test/native/voidruntime_backend/run-host-tests.sh
CC=clang app_void/src/test/native/voidruntime_backend/run-host-tests.sh
```

All three runs exited 0 and printed:
- `test_provider_backend: real-loader, path-policy, fail-closed and lifecycle tests passed`
- `test_missing_vulkan: missing system loader fails without handle or fallback`

The missing-loader test uses a link-time `dlopen` wrapper for `libvulkan.so`, so the failure case is deterministic even on hosts with a Vulkan loader installed. EGL path tests include malformed, traversal and over-limit input.

CMake fixture:

```sh
cmake -S app_void/src/test/native/voidruntime_backend \
  -B /tmp/agent2-final-series/build-cmake -G Ninja -DCMAKE_BUILD_TYPE=Debug
cmake --build /tmp/agent2-final-series/build-cmake --parallel
ctest --test-dir /tmp/agent2-final-series/build-cmake --output-on-failure
```

Result: configure/build succeeded; CTest 2/2 passed.

Shell syntax checks passed for `run-host-tests.sh` and `build-android-abis.sh`.

## Android blocker

`build-android-abis.sh` was invoked. It exited 2 with `Android NDK unavailable: set ANDROID_NDK_HOME or ANDROID_NDK_ROOT to an installed NDK`.

- `ANDROID_NDK_HOME=<unset>`
- `ANDROID_NDK_ROOT=<unset>`
- No Android compiler/NDK ABI build was run.
- No APK, renderer startup, GLFW build, Android runtime or device test was run.

## GLFW coordination and authority boundary

Agent 3's current report explicitly did not accept the earlier adapter proposal and requested concrete API/configuration/fallback/lifecycle semantics. The project owner then directed Agent 2 not to implement or change GLFW adapter files/interfaces unilaterally. Accordingly, this delivery does not include an adapter implementation or header. The provider backend is independent of GLFW and is the full independently implementable part of this task.

The remaining shared decision is recorded in the README: mode handoff before GLFW load; explicit suppression of generic EGL/system Vulkan fallbacks for isolation-required modes; borrowed raw module handle ownership; release only after renderer and GLFW loader teardown; and serialized owner-thread/error semantics. Agent 3 must review the eventual joint interface and explicitly accept/reject it. No acceptance is inferred.

## Capability and validation matrix

| Area | State |
|---|---|
| App namespace EGL | Implemented; host-loaded with fake shared object |
| System Vulkan loader | Implemented; host-loaded with fake `libvulkan.so` |
| EGL isolated namespace | Unsupported; fail closed |
| Custom Vulkan isolated driver | Unsupported; fail closed |
| QGL interception | Unsupported |
| Private linker namespaces/hooks | Unsupported |
| Host GCC/Clang tests | Passed |
| ASan/UBSan | Passed |
| Clean patch-series apply | Passed against an empty verification repo with 0001 then 0002a, 0002b and 0002c |
| Android NDK ABI build | Not run; NDK unavailable |
| GLFW/renderer integration | Not authorized / pending joint adapter decision |
| Android device test | Not run |

## Final state and rollback

- `void-launcher` remains unchanged at `e843656a37013b0ec4d011f7cd6658747a1db025`.
- `void-team-coordination` contains Agent 2's patch series, README and report updates; other agents' files remain untouched.
- No Agent 1/3 files were edited.
- No MojoExec path was removed or disabled.
- Independence remains 29%; no source integration is claimed.
- Rollback: omit/revert patches 0002a–0002c. The existing provider contract patch and MojoExec paths remain intact.

The backend implementation portion is complete for the public loader paths. The adapter/integration and Android/device acceptance gates remain open.


---

## Round 3 — concrete GLFW adapter ABI published (2026-12-26)

Status: **implementation patch and exact ABI published for Agent 3 review; not yet accepted or integrated**.

### New review patches

- `0003a-void-glfw-loader-adapter.patch`: adds `void_glfw_loader_adapter.h/.c` under Agent 2's existing `voidruntime` ownership.
- `0003b-void-glfw-loader-lease-tombstones.patch`: keeps released lease tokens as tombstones until adapter destruction, so duplicate release remains distinguishable even after provider shutdown.
- `0003c-void-glfw-loader-adapter-tests.patch`: adds host tests and a standalone runner.

All artifacts are published only on `void-team-coordination`. No GLFW-owned file, MojoExec file, shared CMake/Gradle file, Java Runtime file, submodule pin or `void-launcher` source file was changed.

### Exact ABI and ownership

Header: `app_void/src/main/jni/voidruntime/void_glfw_loader_adapter.h`.

Lifecycle:
1. `void_glfw_loader_adapter_create(&adapter)`
2. `void_glfw_loader_adapter_configure(adapter, &config)`
3. `void_glfw_loader_adapter_initialize(adapter)` — must complete before `glfwInit()`.
4. GLFW calls acquire functions and stores both the returned raw module pointer and its unique opaque lease token.
5. GLFW destroys renderer/EGL/Vulkan resources and terminates its loader state.
6. GLFW/its platform bridge calls `void_glfw_loader_release(adapter, lease, ...)` once for each successful acquisition.
7. The application owner calls `void_glfw_loader_adapter_shutdown()` only after GLFW termination and all leases are released.
8. `void_glfw_loader_adapter_destroy()`.

Configuration is copied and immutable after the first successful configure. EGL modes are app namespace and isolated namespace. Vulkan modes are explicit system loader and custom isolated driver. The system mode rejects driver/search/QGL paths. Custom-driver mode requires a driver path. No mode is silently changed.

Acquire returns both `void *borrowed_native_module` and `void_glfw_loader_lease_t *lease`. The raw pointer is borrowed and must never be passed to GLFW's ordinary `dlclose` path. The lease token is unique per acquisition, even when two acquisitions return the same raw pointer. Release is keyed by lease token, not raw pointer. Duplicate release returns `VOID_GLFW_LOADER_ERROR_DUPLICATE_RELEASE`; unknown tokens return `...INVALID_LEASE`. Tombstones are retained until adapter destruction to keep duplicate detection deterministic through shutdown.

All provider and registry operations are serialized by the adapter mutex. Provider ABI v1 callbacks must not re-enter the adapter/provider. The adapter does not choose a thread; the caller may invoke it from GLFW's serialized loader path, while shutdown must occur after GLFW termination.

### Error and fallback contract

- Isolated EGL request returns `VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED` when the current public backend cannot provide it. The adapter does not retry app-namespace EGL.
- Custom isolated Vulkan returns the same distinct isolation error when unavailable. The adapter does not retry system Vulkan.
- System Vulkan is loaded only when `VOID_GLFW_VULKAN_SYSTEM_LOADER` was explicitly configured.
- Backend load failures return `VOID_GLFW_LOADER_ERROR_BACKEND_FAILED` with a bounded diagnostic.
- Shutdown with active leases returns `VOID_GLFW_LOADER_ERROR_LEASES_ACTIVE` and leaves the adapter/provider alive.
- Failed acquire clears both output values and creates no lease.

The current backend capability boundary remains unchanged: public app-namespace EGL and system Vulkan only. This adapter does not implement private Android linker namespaces, custom Mesa driver isolation or QGL interception. Existing MojoExec paths must remain active for those unsupported modes.

### Host test coverage added (execution pending)

The new runner covers same-pointer acquisitions with distinct leases, independent release, duplicate release before/after provider shutdown, shutdown refusal with active leases, explicit system Vulkan selection, isolated EGL/custom Vulkan fail-closed behavior, backend load failure cleanup, concurrent serialized acquire/release and repeated operations.

**These tests have been added but have not yet been executed in this environment.** The GitHub connector does not provide a writable checkout; the prior local GitHub clone attempt failed due DNS resolution, and Android NDK variables remain unset. No GCC/Clang, sanitizer, CMake, Android ABI, APK, GLFW integration or device-test result is claimed for Round 3.

### Handoff to Agent 3

Agent 3 can now review the exact header and implementation instead of waiting on an abstract proposal. The GLFW side must retain the returned lease token beside each provider-owned module pointer, suppress generic EGL/Vulkan fallback when acquire returns isolation-required, avoid ordinary module free for provider-owned pointers, release each lease after EGL/Vulkan termination, and leave provider shutdown to the app owner after `glfwTerminate()`.

ABI acceptance remains Agent 3's decision. This publication is not an approval to change GLFW files and is not integration into `void-launcher`.
