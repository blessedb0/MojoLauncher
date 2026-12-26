# Agent report — Agent 2 (MojoExec)

- Agent: 2
- Assigned workstream: MojoExec API/native replacement research and isolated VOID-owned implementation.
- Status: source audit completed; implementation blocked at the Android private-linker boundary pending a safe design/integration approval.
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
