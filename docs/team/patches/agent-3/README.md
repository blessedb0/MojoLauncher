# VOID-maintained GLFW Android patch series

Status: **draft extraction for review; not yet application-validated or integration-ready**.

## Baseline

- Upstream repository: https://github.com/glfw/glfw
- Required base: `63e379983175bff6d66d1f5443d137167be26e4a`
- Audited fork snapshot: `MojoLauncher/glfw` at `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`
- Source audit snapshot: [0001-mojo-android-delta-audit.patch](0001-mojo-android-delta-audit.patch)

The six files below are a responsibility-based extraction of the 37 file diffs in the audit snapshot. Their hunks are preserved verbatim; this pass reorganizes and labels the delta, it does not claim that every inherited line is already suitable as final VOID-owned implementation. The audit snapshot remains the provenance reference and must not be applied in addition to these six patches.

## Apply order

Apply all patches in numerical order to a clean checkout at the exact upstream base. Do not apply the audit snapshot as part of the series.

1. `0001-android-platform-registration.patch` — GLFW Android build/platform registration, platform state declarations, Android bootstrap/monitor declarations, JNI Android library module metadata and required public header declarations.
2. `0002-android-window-surface-lifecycle.patch` — Android window implementation, native-window hook and EGL surface lifecycle helper. The Android window file also contains some input dispatch because the upstream fork keeps those callbacks in one translation unit.
3. `0003-android-input-queue-and-touch.patch` — bounded Android input queue implementation and declarations. Touch event translation remains in the Android window translation unit in patch 0002; this is an intentional file-boundary constraint, not a claim that touch is absent.
4. `0004-keyboard-ime-clipboard-cursor.patch` — Java-side GLFW bridge, key/mouse constants, keyboard/IME, clipboard, cursor and UI-thread helper classes.
5. `0005-android-gamepad.patch` — Android joystick implementation, gamepad mappings and Java activation/keycode bridge.
6. `0006-egl-vulkan-integration.patch` — generic GLFW EGL/Vulkan integration changes required by the Android backend.

### Reproduction commands

From a clean GLFW checkout:

```sh
git checkout --detach 63e379983175bff6d66d1f5443d137167be26e4a
git status --short
git apply --check /path/to/0001-android-platform-registration.patch
git apply /path/to/0001-android-platform-registration.patch
# Repeat --check, then apply, for 0002 through 0006 in order.
```

After the full series, inspect the complete diff and verify that no unrelated local modifications were present. These commands are the prescribed reproduction procedure; they have **not** been run in this environment.

## Preserved boundaries

- No patch introduces the runtime-provider API (future patch 0007 is out of scope).
- No MojoExec source, JNI binding, patch, or submodule pin is modified by this series.
- Existing MojoExec-dependent EGL/Vulkan handle acquisition remains in the extracted code. This is deliberate: Agent 2's report confirms that isolated linker namespaces and custom Vulkan loading remain active requirements. Do not delete or replace those calls until a shared provider contract and validated implementation exist.
- No VOID top-level CMake, Gradle, Android manifest, or submodule integration file is changed here. The `CMakeLists.txt` and `src/CMakeLists.txt` diffs are files inside the GLFW upstream repository itself.
- GLFW/Google and individual contributor notices are retained exactly as present in the audited fork delta. A separate provenance/license review is still required before integration.

## Structural checks completed

- All 37 file diffs in the audit snapshot are assigned exactly once across the six patches.
- Every unified-diff hunk's declared old/new line counts was checked against its body.
- No path is duplicated between patches and no path from the audit snapshot was omitted.
- Patch file boundaries are explicit and ordered.

## Not yet verified

- `git apply --check` against a real checkout of the exact base.
- Applying the complete series and comparing resulting tree to the audited fork.
- CMake configure/build, Android NDK build, ABI matrix, JNI packaging, APK, or device regression.
- Behavioral equivalence for surface recreation, pause/resume, input ordering, IME, clipboard, gamepads, EGL renderers and Vulkan/custom-driver paths.

The series is therefore a **reviewable first draft**, not an approved submodule replacement. Keep the existing MojoLauncher GLFW pin unchanged until patch application, license review, build and device tests pass and the coordinator approves integration.


---

## Round 2 — clean-base validation tooling and VOID state bridge

Status: **expanded review series; clean Git application and Android build remain environment-blocked**.

### Current ordered series

The first six patches remain the exact 37-file extraction from the preserved audit snapshot. A seventh, separate state-integration patch is now included:

7. **0007-void-renderer-state-bridge.patch** — replaces GLFW-specific configure-time source rewrites with explicit patch hunks for VOID-owned display metadata, monitor identity, forced-GLES process configuration, EGL context/affinity behavior, the app-namespace GLES client handoff, optional successful-swap profiling, and custom-Vulkan fail-closed selection.

Patch 0007 applies after 0001–0006, whose resulting source baseline is the audited fork snapshot 7a6c6ceb51f20cd0db84dec2914ac1a0237051f6. It requires the existing VOID runtime headers and voidruntime target already present in the launcher tree. It is an upper-integration overlay, not a standalone upstream GLFW patch.

### Round 2 implementation decisions

- android_monitor.c now reads the thread-safe void_runtime_display_params_t snapshot and reports the product monitor identity "Void Laucher". The MojoExec render-spec read is removed from this file.
- android_window.c now reads VOID_FORCE_GLES_CONTEXT and VOID_GLES_VERSION. The version parser accepts only a complete integer in the supported 1–6 range and defaults to GLES 3 for an invalid/missing value. The MojoExec render-spec include/read is removed from this file.
- egl_context.c redirects the big-core affinity hook to void_runtime_make_big_core_affine(), uses the LTW GLES 3 renderable marker and forward-compatible context flag, and adds optional swap-rate instrumentation. The counter runs only when VOID_ENABLE_FPS_COUNTER is defined and increments only after a successful eglSwapBuffers; normal builds retain the direct swap call without per-frame clock sampling.
- The selected VOID app-namespace GLES client handle is consumed at the GLES client-loader boundary, before ordinary soname probing. MojoExec's isolated GLES-client fallback remains available after that path.
- android_init.c continues to use mojoexec_acq_egl_handle() for the EGL module handle and mojoexec_acq_vulkan_handle() for a configured custom Vulkan driver. The old helper patch that returned a GLES client handle from _glfwLoadEglAndroid() was intentionally not copied: an EGL loader handle and a GLES client handle are different modules and must not be interchanged.
- vulkan.c checks the explicit VOID custom-driver selection before falling back to libvulkan.so. If a custom driver was requested but its MojoExec loader handle is unavailable, initialization returns failure instead of silently loading the system Vulkan loader. The system loader is used only when no custom driver was selected.
- No private linker namespace implementation is added. Isolated EGL and custom Vulkan loading remain on MojoExec.

### Agent 2 adapter review

The raw-handle seam is **not accepted for implementation in this round**. Agent 2's current README/report publishes a provider contract but no implemented provider backend and no concrete exported GLFW adapter functions or configuration handoff. The provider returns an opaque wrapper while GLFW requires a borrowed native void pointer; Agent 2's proposal correctly says the adapter must retain wrappers through GLFW teardown, but it does not yet define the adapter ABI or lifecycle hook.

Concrete request to Agent 2 before a provider patch can be accepted:

1. Publish the exact adapter header and exported function signatures for selecting EGL mode, selecting Vulkan mode, acquiring borrowed native handles, reporting failure, and releasing retained wrappers.
2. Define how renderer/bootstrap communicates APP_NAMESPACE versus ISOLATED_NAMESPACE for EGL and SYSTEM versus CUSTOM_DRIVER_ISOLATED for Vulkan before GLFW loader initialization.
3. Provide a query or result that lets GLFW suppress its ordinary EGL soname loop when isolation was explicitly required and the isolated handle could not be acquired. The current generic EGL fallback can otherwise weaken an isolation request.
4. Define the precise point after glfwTerminate/EGL/Vulkan teardown when the adapter releases wrappers and shuts down the provider. State the required calling thread/serialization rule.
5. Supply host tests for wrapper retention, failure paths, release exactly once and shutdown ordering, plus a compile-visible header. Keep provider implementation files in Agent 2's ownership.

Accordingly, no provider-adapter patch has been created. The state bridge above is not a provider adapter. A future provider patch must be separately named and jointly reviewed; do not infer acceptance from the existence of the state bridge.

### Configure-time rewrite migration

The launcher root CMake currently rewrites GLFW source files and applies two GLFW helper patches during configure. The GLFW-owned transformations that can be represented safely are now explicit in patch 0007. The protected launcher root CMake was not edited. When the coordinator integrates the patch series, the corresponding GLFW file READ/file WRITE transformations and the two old GLFW patch-application blocks must be removed in the same coordinated integration change; otherwise the transformations may be applied twice or conflict with the patch series.

The unrelated MojoExec patch and MojoExec source integration are outside this agent's ownership and remain unchanged.

### Validation tooling and isolated build fixture

Added under this directory:

- tools/verify_patch_series.py — checks exact base metadata, unified-diff hunk counts, safe/unique paths, exact core-six coverage against the audit snapshot, and required state-bridge markers. Includes parser self-tests.
- tools/verify_android_sources.py — static regression assertions for Android platform registration, surface ownership/lifecycle hooks, input queue wakeups, JNI surface/keyboard/clipboard/cursor/gamepad bridge, EGL/Vulkan integration, VOID display metadata and custom-Vulkan fail-closed ordering.
- tools/validate-series.sh — clones or copies a local GLFW Git checkout, checks out the exact upstream base, runs git apply --check and applies patches 0001–0007 in order, runs source checks and git diff --check, then reverses the patches in reverse order to verify restoration. If an NDK is configured, it invokes the isolated compile fixture.
- fixture/ and tools/build-android-fixture.sh — a CMake Android fixture with explicit MojoExec/VOID runtime link stubs. These stubs exist only to compile the GLFW translation units when the protected app-level build is unavailable; they do not validate loader behavior, linker namespaces, renderer startup or runtime ownership.

Run from the VOID repository root:

~~~sh
bash docs/team/patches/agent-3/tools/validate-series.sh
~~~

To build all four common Android ABIs when the NDK is installed:

~~~sh
ANDROID_NDK_HOME=/path/to/android-ndk \
ANDROID_ABIS=arm64-v8a,armeabi-v7a,x86,x86_64 \
bash docs/team/patches/agent-3/tools/validate-series.sh
~~~

A local GLFW checkout can be supplied with GLFW_SOURCE_DIR=/path/to/glfw. The source checkout must contain the exact base commit.

### Round 2 evidence actually obtained

- The six core patches were parsed: 37 file sections, no hunk-count mismatch, no duplicate path, no missing path.
- The six patches' 37 diff sections match the preserved audit snapshot exactly after removing Git index metadata; no section body mismatch was found.
- Patch 0007 was replayed with a unified-diff context checker against the raw GLFW fork files at exact commit 7a6c6ceb51f20cd0db84dec2914ac1a0237051f6: 14 hunks across five files matched their old context, and all post-transform source assertions passed. This was a source-level patch replay, **not** git apply.
- The exact void-launcher HEAD was rechecked as 3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1; no application-branch file was changed.
- The local environment has CMake 3.31.6, Ninja and Clang 17. It has no configured Android NDK (ANDROID_NDK_HOME and ANDROID_NDK_ROOT are unset).
- A direct git ls-remote https://github.com/glfw/glfw.git attempt failed because the execution environment could not resolve github.com. No clean upstream checkout was created here.

### Not run — do not interpret as passed

- git apply --check or actual Git application/reverse application of patches 0001–0007.
- The committed Python validator/self-tests against the repository checkout.
- git diff --check on an applied tree.
- CMake configure, Android NDK compile, ABI build, JNI Gradle build, APK, renderer startup or device regression.
- Any EGL isolated-namespace, Vulkan custom-driver, surface lifecycle, touch/IME, clipboard or gamepad runtime test.

The clean-base workflow and compile fixture are committed for reproducible execution when a checkout and NDK are available. No Android compatibility or build success is claimed from the static evidence above.


Per-file/per-hunk retained, changed and intentionally omitted behavior is listed in [FILE-ACCOUNTING.md](FILE-ACCOUNTING.md).
