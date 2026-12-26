# Agent report — Agent 2 (MojoExec)

- Agent: 2
- Assigned workstream: MojoExec API/native replacement research and isolated VOID-owned implementation.
- Status: native graphics provider contract and cross-agent compatibility review published for coordination; no source integration. Agent 3's explicit acceptance of the proposed GLFW adapter seam remains pending.
- `void-launcher` HEAD inspected: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`.
- Coordination HEAD inspected: `2aa90969ced2fbdc8a39e9ecb7408045ef5bc2a7`.
- Paths claimed for editing: `docs/team/reports/agent-2.md` only. No source files edited.
- Required team docs read: `docs/team/README.md`, `BOARD.md`, `AGENT_2_MOJOEXEC.md`.
- Technical docs read: `CHATGPT_PROJECT_GUIDE.md`, `INDEPENDENCE_STATUS.md`, `MOJOEXEC_API_MAP.md`, `MOJOEXEC_REPLACEMENT_SPEC.md`, `MOJOEXEC_PINNED_SOURCE_AUDIT.md`, `NATIVE_INDEPENDENCE_MAP.md`.

## Findings / implementation

### Current active API-to-caller matrix

| Surface | Active caller / path | Current ownership and behavior | Migration status |
|---|---|---|---|
| `MojoExec.prepareEgl(path, bypass, useGles, version)` | `app_void/src/main/java/git/artdeell/mojo/game/renderer/impl/GLESRenderSpec.java` (when `GLESProvider.requiresNamespace()` is true); `MesaRenderSpec.java` (Mesa renderer/provider paths) | MojoExec stores the EGL path, optionally obtains the primary isolated linker namespace, then preloads EGL using `RTLD_LOCAL | RTLD_NOW`. Patched build ignores legacy GLES args; GLES selection is already VOID process environment. | Still active and critical for System ANGLE / namespace-required EGL. |
| `MojoExec.preloadVulkan()` | `MesaRenderSpec.java` (Mesa Vulkan setup paths) | MojoExec attempts custom-driver preload; no-op if no custom driver configured. | Still active for custom Vulkan initialization. |
| `mojoexec_acq_egl_handle()` | GLFW Android EGL backend (documented in API map; retained C ABI in patched header) | Returns the retained/preloaded EGL client handle; namespace path uses Android extended loading. | Still active as a GLFW fallback for namespace-required providers. |
| `mojoexec_acq_vulkan_handle()` | GLFW Android Vulkan backend (documented in API map; retained C ABI in patched header) | Uses isolated custom-driver loader when configured; otherwise the VOID GLFW integration bypasses this hook and uses system Vulkan loading. | Still required for custom Vulkan path. |
| `setNativeLibraryDir` | Active app caller: `GameRenderer.setRendererLibraryPath()` -> `VoidRuntimeBridge.setNativeLibraryDir()` | Native path state lives in `void_runtime_paths`; patched MojoExec namespace helper reads VOID-owned path. | Java-facing MojoExec setter is compatibility-only in the current patch. |
| `configureCustomVulkanDriver` | `GameRenderer.overrideVulkanDriver()` -> `VoidRuntimeBridge.configureCustomVulkanDriver()` | Driver library and search path stored in mutex-protected `void_runtime_vulkan_config`. | State is VOID-owned; loading/isolation remains MojoExec. |
| `setQglConfigPath` | `GameRenderer.overrideVulkanDriver()` -> `VoidRuntimeBridge.setQglConfigPath()` | QGL path stored in VOID-owned config state. | State is VOID-owned; arm64 fopen hook remains MojoExec. |
| `setDisplayParams` | `GameView.refreshSize()` -> `VoidRuntimeBridge.setDisplayParams()` | VOID display state is mutex-protected and read by GLFW's synthetic monitor. | VOID-owned; legacy setter is only an adapter. |
| `setUseBigCoreAffinity` | No active app caller found in reviewed Java call sites; preference uses `VoidRuntimeBridge.setBigCoreAffinityEnabled()` | VOID owns state and affinity implementation; patched MojoExec build excludes upstream `affinity.c`. | Compatibility-only. |

### Source and patch review

- MojoExec submodule pin in the code tree: `9ec4b836e93900135bad823eaac16ebc81cf6b98`.
- Reviewed pinned upstream files: `mojoexec.c`, `vulkan_loader.c`, `driver_helper/nsbypass.c`, `driver_helper/func_locator.c`, `include/mojoexec.h`.
- Reviewed VOID patch: `app_void/src/main/jni/patches/mojoexec-void-runtime-bridge.patch`. It removes the MojoExec render-spec struct/global and native-dir global from the patched interface, forwards legacy state setters into VOID state, and excludes the original affinity source from the MojoExec target.
- Reviewed existing VOID-owned native modules: `void_runtime_gles_client.[ch]`, `void_runtime_paths.[ch]`, `void_runtime_display.[ch]`, `void_runtime_vulkan_config.[ch]`, plus JNI adapters.
- Existing GLES client loader is a bounded implementation for app-namespace clients: it uses `dlopen(RTLD_LOCAL | RTLD_NOW)`, retains the handle for process lifetime, serializes access with a mutex, and preserves the previous successful handle if a later load fails. It does not implement isolated namespaces.
- The shared native CMake integration and GLFW patches are explicitly outside this agent's authority. No edits were made to either.

### Replacement boundary

The remaining hard dependency is not simply a library-open call. The pinned MojoExec implementation dynamically locates private Android linker entry points (`android_create_namespace`, `android_link_namespaces`), creates isolated namespaces, links platform libraries, and calls `android_dlopen_ext` with an opaque namespace handle. Its fallback locator includes private linker/ELF inspection. Custom Vulkan additionally relies on a linker hook, a separately loaded driver, a uniquely named Vulkan loader image, and an arm64 QGL `fopen` hook.

The public NDK contract does not provide a supported API for creating/managing arbitrary linker namespaces. A VOID-owned wrapper around `dlopen`, a fabricated namespace pointer, or a blind port of MojoExec's private symbol/ELF locator would not be a valid independent replacement and could break System ANGLE or custom-driver isolation. In particular, custom Vulkan must fail closed when isolation is required but unavailable; it must never silently load a third-party driver into the app namespace.

For that reason, this batch deliberately does not introduce a fake replacement implementation. The safe next deliverable is a VOID-owned loader-provider contract plus a capability matrix and test harness, followed by an explicitly approved implementation strategy for supported Android/OEM combinations. The existing MojoExec backend must remain active until that provider can meet the same contract.

## Dependencies and conflicts

- Agent 3 owns GLFW source and patches. This report only references the GLFW call boundary; no GLFW paths or patches were edited.
- Shared CMake/native build wiring is protected by the team board. Wiring any new native source into `voidruntime` requires coordinator approval.
- MojoExec submodule source, pin and patch were not modified.
- No collision with Agent 1's runtime distribution scope was found.
- System ANGLE and custom Vulkan isolation remain dependent on the pinned MojoExec implementation.
- JNI Java class `git.artdeell.mojoexec.MojoExec` remains part of the active compatibility boundary for the two operations above.

## Tests actually run

- Repository source/tree and pinned source inspection only.
- No compilation, unit test, Android NDK build, APK assembly, ABI build or device test was run by this agent.
- The Java unit-test workflow on code commit `3d1a8e642fcd9cf3e8a34a1132da21c7113aecbd` completed successfully (run `51878591098`), but it does not validate native C/C++ or MojoExec behavior.

## Validation status

Source audit only. No new implementation has been integrated or validated. Overall independence remains the repository's documented 29%; this audit does not justify changing that estimate.

## Remaining risks

1. Android private linker symbols and namespace semantics vary by API level and OEM; they are not a stable NDK ABI.
2. System ANGLE currently depends on namespace-required EGL preparation; removing that fallback can prevent renderer startup.
3. Custom Vulkan isolation, linkerhook symbol forwarding, loader SONAME collision avoidance and QGL interception are not replaced.
4. The existing MojoExec EGL path retains a native-owned path and handle with process-lifetime assumptions; any new backend must preserve ordering and lifetime.
5. All supported ABIs need separate verification; QGL interception is currently arm64-specific.
6. The source-level migrations already present have not yet received the integrated Android NDK/device validation documented in the project status.

## Exact next action

Coordinator review required: approve a new VOID-owned loader-provider API and the minimal CMake integration path, or assign a documented Android/OEM support matrix for a clean-room namespace backend. Until then, keep MojoExec active and do not edit protected CMake/GLFW files. Once approved, implement the provider contract in isolated `voidruntime` files and validate all supported ABIs before switching any renderer call site.

## Change state

Only this report is updated on `void-team-coordination`. No code changes, source commits, submodule changes, CMake changes, GLFW changes, builds or releases were made.


## Cross-agent compatibility review and provider contract publication — 2026-12-26

- Coordination branch HEAD used for artifact publication: `240acf8633dcbc6817d17b5f47e4c7b5866515cf`.
- Artifact commit published to `void-team-coordination`: `a2c755403e70da58b126ac31517d4c9ae0cf204e`.
- Published paths:
  - `docs/team/patches/agent-2/0001-void-runtime-provider-contract.patch`
    - Git blob SHA: `3556efd1000cd07459f0243aa183b09ab98bab63`
  - `docs/team/patches/agent-2/README.md`
    - Git blob SHA: `e890b9c5693b8aff228436f858e707b917a44dbe`
- This report update is a separate coordination commit so the artifact commit SHA and both file blob hashes can be recorded without a self-referential commit hash.

### Agent 3 — GLFW compatibility findings and decisions

Reviewed Agent 3's coordination artifacts, including the exact upstream base `63e379983175bff6d66d1f5443d137167be26e4a`, pinned fork `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`, patch 0001 platform registration, and patch 0006 EGL/Vulkan integration.

Findings:
- GLFW currently expects `void *` native module handles from `_glfwLoadEglAndroid()` and `_glfwLoadVulkanDriverAndroid()`; the draft functions return MojoExec-acquired handles.
- The provider exposes an opaque `void_runtime_handle_t` wrapper and a borrowed native pointer. Passing the wrapper itself to GLFW would be an ABI/type error.
- The current draft EGL soname fallback and custom-Vulkan-to-system-loader fallback can weaken an explicit isolation/custom-driver request if carried into a future provider-backed implementation.
- GLFW's loader handles must remain valid until GLFW has completed loader/context teardown.

Proposed compatibility resolution, recorded in the published Agent 2 README:
1. Keep GLFW's raw native `void *` loader ABI; do not expose the provider wrapper type to GLFW.
2. An Agent 2 adapter retains provider wrappers while GLFW borrows the native pointers; release only after GLFW teardown is complete.
3. Renderer/bootstrap must configure explicit EGL namespace requirement and Vulkan mode before GLFW requests a handle.
4. Isolated EGL failure must suppress ordinary EGL soname fallback.
5. A selected custom isolated Vulkan driver must fail closed; system Vulkan is allowed only when explicitly selected as system mode.
6. Keep Agent 3 patches 0001–0006 and MojoExec calls unchanged for now. A future jointly reviewed adapter/integration patch (proposed patch 0007) owns this seam.

No Agent 3 file, patch, GLFW source, submodule pin, or CMake file was changed. The README is a compatibility proposal for Agent 3 review; Agent 3 has not yet explicitly acknowledged/accepted the adapter ABI. Do not represent this as a completed bilateral sign-off.

### Agent 1 — Java Runtime distribution boundary

Reviewed Agent 1's current report and published candidate parser patch. The boundary is separate:
- Agent 1 owns Java 17/21/25 feed metadata, manifest parsing, archive signatures/hashes, installation, update and rollback; Java 8 packaging remains a separate flow.
- Agent 2's provider owns native EGL/Vulkan loader acquisition, capability checks and native handle lifecycle only.
- No C provider API depends on Agent 1's manifest parser, feed, certificate, Java archive layout, installed-runtime marker or updater.
- No Java class, manifest, JNI method, Gradle file or CMake file is shared or modified. Any future native library/driver path handoff must be an explicit renderer/native configuration value, not a dependency on the Java distribution parser.

This boundary and the naming distinction (“Native Graphics Runtime Provider” vs “Java Runtime Distribution”) are documented in the published README. No Agent 1 file was changed. No separate Agent 1 implementation change is required for this provider contract.

### Implementation review corrections

- Tightened Vulkan argument validation: a QGL config path is rejected in `VOID_RUNTIME_VULKAN_SYSTEM` mode; QGL redirection is only meaningful for the isolated custom-driver path.
- Documented ABI v1 concurrency precisely: all calls/getters/handle release/shutdown require single-owner serialization or caller-side synchronization; there are no internal locks, thread-affinity checks, or concurrent-destruction guarantees. Backend callbacks must not re-enter the same provider.
- Documented failed-initialization cleanup: backend `shutdown` is called once after failed `initialize`; backend must leave userdata safe for that cleanup.
- Documented wrapper/native ownership: backend owns native resource and releases it exactly once via `release_handle`; provider owns wrapper; `get_native` is borrowed and valid only until wrapper release; caller must stop GLFW/loader use first; provider shutdown refuses active wrappers.

### Reproducible tests and results

Host test without sanitizers:
```sh
cc -std=c11 -Wall -Wextra -Werror -pedantic \\
  -Iapp_void/src/main/jni/voidruntime \\
  app_void/src/main/jni/voidruntime/void_runtime_provider.c \\
  app_void/src/test/native/void_runtime_provider_test.c \\
  -o /tmp/void_runtime_provider_test
/tmp/void_runtime_provider_test
```
Result: `void_runtime_provider_test: all tests passed`.

Host test with AddressSanitizer and UndefinedBehaviorSanitizer:
```sh
cc -std=c11 -Wall -Wextra -Werror -pedantic \\
  -fsanitize=address,undefined -g \\
  -Iapp_void/src/main/jni/voidruntime \\
  app_void/src/main/jni/voidruntime/void_runtime_provider.c \\
  app_void/src/test/native/void_runtime_provider_test.c \\
  -o /tmp/void_runtime_provider_test
/tmp/void_runtime_provider_test
```
Result: `void_runtime_provider_test: all tests passed`.

Patch syntax/applicability check:
```sh
mkdir -p /tmp/void-provider/verify-empty
git -C /tmp/void-provider/verify-empty init -q
git -C /tmp/void-provider/verify-empty apply --check ../0001-void-runtime-provider-contract.patch
```
Result: `PATCH_APPLY_CHECK_OK`. This check was against an empty verification worktree because all three proposed paths were confirmed absent from the current `void-launcher` tree. It validates patch syntax/new-file additions only; it is not an NDK build or an application to the complete source tree.

Not run: Android NDK/ABI build, GLFW build, APK, renderer launch, device test, or full integration test. No such validation is claimed.

### Conflict resolution and remaining coordination

- No source-path ownership collision with Agent 1 or Agent 3 was found.
- The GLFW handle type/lifetime and fallback semantics are real integration conflicts; they are resolved at the proposal/contract level above, but Agent 3's acknowledgement and the future adapter patch remain pending.
- The Java Runtime distribution boundary is explicit and non-overlapping.
- The provider has no backend implementation and does not replace MojoExec today. MojoExec remains active for isolated EGL, custom Vulkan, private linker namespace/hooks and QGL interception.
- No independence percentage increase is justified.
- `void-launcher` HEAD rechecked: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`; no files were changed on that branch.
- No Agent 1/3 report, patch, source, CMake, Gradle, renderer, GLFW, MojoExec source, or submodule pin was modified.

### Exact next action

Agent 3 and the coordinator should review the published adapter/lifecycle/fail-closed decisions and record acceptance or requested changes in their own coordination report. After that sign-off, Agent 2 can prepare a separate adapter proposal and tests without editing Agent 3 files. Keep all renderers and GLFW disconnected until a concrete backend passes ABI and device validation.
