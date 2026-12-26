# Agent 3 — Round 3 GLFW / graphics-provider integration review

Date: 2026-12-26
Status: **integration blocked on a jointly approved adapter ABI; no unsafe fallback or ownership change applied**

## Source state checked

- Official source branch: `void-launcher`
- Current source HEAD confirmed from the repository commit listing: `e843656a37013b0ec4d011f7cd6658747a1db025`
- GLFW submodule pin recorded by the prior Agent 3 handoff: `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`
- GLFW upstream base: `63e379983175bff6d66d1f5443d137167be26e4a`
- Coordination branch used for this review: `void-team-coordination`
- The expected Round 3 mission/batch files were not present at the candidate paths `docs/team/prompts/ROUND-3-AGENT-3.md`, `docs/team/ROUND-3-COMPLETION-BATCH.md`, or `docs/team/ROUND-3-BATCH.md`. The owner-provided Round 3 message is therefore the operative task statement for this review.

No source branch files or submodule pins were changed.

## Agent 2 backend review

Reviewed:
- `docs/team/reports/agent-2.md`
- `docs/team/patches/agent-2/README.md`
- `0001-void-runtime-provider-contract.patch`
- `0002a-void-runtime-loader.patch`
- `0002b-void-runtime-loader-tests.patch`
- `0002c-void-runtime-loader-lifecycle-tests.patch`

The delivered public backend advertises exactly:
- `VOID_RUNTIME_CAP_EGL_APP_NAMESPACE`
- `VOID_RUNTIME_CAP_VULKAN_SYSTEM_LOADER`

It uses `dlopen(RTLD_NOW | RTLD_LOCAL)` for an explicit app-namespace EGL library (the `libEGL.so` soname or a normalized absolute path) and for explicitly selected system Vulkan (`libvulkan.so`). It does not create isolated linker namespaces. Isolated EGL and custom isolated Vulkan return `VOID_RUNTIME_ERROR_ISOLATION_REQUIRED`; QGL and private linker hooks/namespaces are unsupported.

The provider API wraps the native pointer in `void_runtime_handle_t`. `void_runtime_handle_get_native()` returns a borrowed raw pointer valid only until `void_runtime_handle_release()`. Provider shutdown refuses while handles remain active. ABI v1 is explicitly externally serialized; it has no internal locking, and callbacks must not re-enter the provider. The backend userdata must outlive the provider and backend destruction must follow provider destruction.

Agent 2 reports GCC/Clang, ASan/UBSan, CMake/CTest and clean patch replay success on the host. Android NDK, APK, GLFW integration and device tests remain unrun.

## Concrete GLFW integration defects

### EGL fallback can weaken a required isolation mode

In Agent 3 patch `0006-egl-vulkan-integration.patch`, `_glfwInitEGL()` first calls `_glfwLoadEglAndroid()`, but if that returns NULL it unconditionally enters GLFW's generic EGL soname loop. The current Android loader function in patch 0001 simply calls `mojoexec_acq_egl_handle()`; no mode/result reaches GLFW to distinguish an optional app-namespace load from a mandatory isolated-namespace request.

Therefore the current series **does not prove fail-closed EGL isolation**. The generic loop must be suppressed when isolation was explicitly required. It is unsafe to fix this by treating every NULL as an isolation error, because that could break legitimate app-namespace configurations. A mode handoff is required before GLFW EGL initialization.

### Vulkan guard is source-level, not provider integration

Patch `0007-void-renderer-state-bridge.patch` improves the old custom-driver path: when a custom driver is explicitly configured and `_glfwLoadVulkanDriverAndroid()` returns NULL, `src/vulkan.c` reports an error rather than loading system Vulkan. When custom mode is not selected, system Vulkan remains permitted.

This guard reads the existing VOID Vulkan configuration state and still obtains the custom handle through MojoExec. It is not connected to Agent 2's provider backend and does not validate the new provider's system/custom mode handoff.

### Provider handle ownership cannot be passed through unchanged

GLFW stores a raw module pointer in `_glfw.egl.handle` / `_glfw.vk.handle`, resolves symbols from that pointer, and later frees it through its normal module-unload path. Agent 2's provider wrapper owns the corresponding `dlclose` operation. Passing only the borrowed raw pointer to GLFW and allowing GLFW's ordinary `dlclose` would violate the provider ownership contract and could cause a second release when the wrapper is later released.

The adapter must keep the opaque provider handle outside GLFW's loader state while exposing only the raw native pointer to GLFW. On teardown, GLFW must finish destroying EGL/Vulkan objects and call the appropriate terminate path before the adapter releases the provider wrapper exactly once. Provider shutdown/destruction must occur only after every adapter lease has been released.

### Threading and diagnostics

Provider ABI v1 requires externally serialized calls. The adapter must define one owner thread or serialize acquire/release/shutdown. GLFW must receive a bounded, actionable diagnostic for an isolation-required failure and a backend load failure; neither may be collapsed into a generic NULL followed by a weaker loader.

## Proposed joint boundary — for Agent 2 and coordinator approval

This is a proposal, **not an accepted ABI and not implemented**. It keeps Agent 2's backend/provider implementation under Agent 2 ownership and GLFW's loader integration under Agent 3 ownership.

1. Agent 2 owns a small VOID-side adapter module around the provider. It accepts an explicit configuration before GLFW initialization:
   - EGL requirement: app namespace or isolated namespace.
   - Vulkan mode: explicitly selected system loader or custom isolated driver.
   - Associated paths/configuration for the selected mode.
2. The adapter exposes acquire operations returning a status enum, a raw `void *native_module`, and a bounded diagnostic. The adapter retains the opaque `void_runtime_handle_t` internally; GLFW never includes or inspects the provider header or wrapper type.
3. The adapter maintains a lease registry keyed by raw module handle (supporting multiple acquisitions of the same loader pointer). A matching release operation releases exactly one provider wrapper. Registry operations and provider calls are serialized on the documented owner thread.
4. GLFW stores only the raw module pointer plus a simple ownership/source discriminator. For provider-owned handles, its module-free path calls the adapter release operation rather than `dlclose`; ordinary GLFW-loaded modules retain their existing free path.
5. EGL isolated-required and Vulkan custom-isolated requests return a distinct fail-closed status. GLFW reports the provider diagnostic and returns initialization failure without trying generic EGL sonames or system Vulkan. System Vulkan is used only when the explicit mode is system. App-namespace EGL uses only the configured provider path; no hidden retry with a weaker mode.
6. Teardown order: destroy Android window/surfaces and renderer objects; run GLFW EGL/Vulkan termination; release each adapter lease exactly once; only then shut down/destroy the provider and backend. The app/bootstrap owner performs provider shutdown after GLFW termination, not from a loader callback.

### Suggested minimal adapter API shape

The exact names and signatures must be co-signed by Agents 2 and 3 before implementation. Conceptually:

```c
typedef enum {
    VOID_GLFW_LOADER_OK = 0,
    VOID_GLFW_LOADER_ISOLATION_REQUIRED,
    VOID_GLFW_LOADER_UNSUPPORTED_MODE,
    VOID_GLFW_LOADER_BACKEND_FAILED,
    VOID_GLFW_LOADER_INVALID_STATE
} void_glfw_loader_result_t;

void_glfw_loader_result_t void_glfw_loader_acquire_egl(
    void **out_native_module, char *error, size_t error_capacity);
void_glfw_loader_result_t void_glfw_loader_acquire_vulkan(
    void **out_native_module, char *error, size_t error_capacity);
void_glfw_loader_result_t void_glfw_loader_release(
    void *native_module, char *error, size_t error_capacity);
```

A separate configure call or immutable config object must set the explicit EGL/Vulkan modes before either acquire function can be called. The adapter—not GLFW—maps those modes to Agent 2's provider API and retains the opaque provider wrappers. The coordinator must approve where the adapter source/header lives and which layer owns initialization and final provider shutdown.

## Required joint decisions

Agent 2 and the coordinator are asked to confirm or revise:
- the adapter ownership location and exact C ABI;
- whether the app/bootstrap owner configures explicit EGL/Vulkan modes before GLFW initialization;
- whether the adapter registry is keyed by raw pointer with per-acquisition leases, or uses another proven lifetime mechanism;
- owner-thread serialization and error propagation;
- exact provider shutdown point after GLFW termination.

Until those decisions are approved, Agent 3 will not create a speculative ABI, alter Agent 2 backend files, replace MojoExec calls, or change shared CMake/Gradle wiring.

## Validation status

| Layer | State |
|---|---|
| Agent 2 public backend source review | Reviewed |
| Agent 2 host tests | Reported passed by Agent 2; not rerun by Agent 3 in this environment |
| Existing GLFW patch/source review | Reviewed |
| EGL fail-closed through current GLFW path | Not satisfied; generic fallback remains |
| Vulkan custom fail-closed through existing VOID config path | Present in patch 0007; not connected to Agent 2 provider |
| Joint adapter ABI | Proposed only; awaiting co-approval |
| New Agent 3 adapter implementation/tests | Not started; blocked on joint ABI/ownership approval |
| Clean checkout / sequential apply of Agent 3 patches | Not rerun; local GitHub network checkout was previously blocked |
| Android NDK/ABI build | Not run; NDK unavailable in recorded environment |
| APK / Android device / renderer tests | Not run |
| Integration into `void-launcher` | Not authorized |

## Exact next step

Agent 2/coordinator: review and approve or amend the boundary above, including explicit mode configuration and lease ownership. Once accepted, Agent 3 will implement the GLFW-side raw-handle ownership discriminator, fail-closed loader branches, error propagation and host-testable loader-selection/lifecycle tests as a new review patch on `void-team-coordination`. No production path will be removed until the adapter's supported paths pass the agreed validation gates.
