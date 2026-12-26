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

Result: `SPLIT_PATCH_SERIES_APPLY_OK`.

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
  -B /tmp/agent2-split-series-verify/build-cmake2 -G Ninja -DCMAKE_BUILD_TYPE=Debug
cmake --build /tmp/agent2-split-series-verify/build-cmake2 --parallel
ctest --test-dir /tmp/agent2-split-series-verify/build-cmake2 --output-on-failure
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
