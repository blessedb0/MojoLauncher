# VOID-maintained GLFW Android patch series

Status: **draft extraction for review; not yet application-validated or integration-ready**.

## Baseline

- Upstream repository: https://github.com/glfw/glfw
- Required base: `63e379983175bff6d66d1f5443d137167be26e4a`
- Audited fork snapshot: `MojoLauncher/glfw` at `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`
- Source audit snapshot: [0001-mojo-android-delta-audit.patch](0001-mojo-android-delta-audit.patch)

The six core patches began as a responsibility-based extraction of the 37 file diffs in the audit snapshot. During the continuation, four new-file sections were deliberately revised for queue/window correctness and AOSP attribution; the other 33 remain verbatim to the audit delta. The audit snapshot remains the raw provenance reference and must not be applied in addition to these six patches.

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
- GLFW/Google and individual contributor notices are retained. The file-level source/license review is recorded in THIRD-PARTY-PROVENANCE.md; remaining checks are Java redistribution rights confirmation and pinning the exact historical AOSP system/window.h revision.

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

The six core patches still cover the exact 37 audited file paths. Thirty-three file sections remain byte-for-byte equivalent to the audit delta (ignoring Git index metadata); four sections were deliberately revised: `src/android_window.c`, `src/android_window_hook.c`, `src/android_input_queue.c`, and `src/android_input_queue.h` (queue correctness plus AOSP provenance). A seventh, separate state-integration patch is also included:

7. **0007-void-renderer-state-bridge.patch** — replaces GLFW-specific configure-time source rewrites with explicit patch hunks for VOID-owned display metadata, monitor identity, forced-GLES process configuration, EGL context/affinity behavior, the app-namespace GLES client handoff, optional successful-swap profiling, and custom-Vulkan fail-closed selection.

Patch 0007 applies after 0001–0006, whose source baseline is fork-derived from audited revision 7a6c6ceb51f20cd0db84dec2914ac1a0237051f6 with the three documented queue/window corrections. It requires the existing VOID runtime headers and voidruntime target already present in the launcher tree. It is an upper-integration overlay, not a standalone upstream GLFW patch.

### Round 2 implementation decisions

- android_monitor.c now reads the thread-safe void_runtime_display_params_t snapshot and reports the product monitor identity "Void Laucher". The MojoExec render-spec read is removed from this file.
- android_window.c now reads VOID_FORCE_GLES_CONTEXT and VOID_GLES_VERSION. The version parser accepts only a complete integer in the supported 1–6 range and defaults to GLES 3 for an invalid/missing value. The MojoExec render-spec include/read is removed from this file.
- egl_context.c redirects the big-core affinity hook to void_runtime_make_big_core_affine(), uses the LTW GLES 3 renderable marker and forward-compatible context flag, and adds optional swap-rate instrumentation. The counter runs only when VOID_ENABLE_FPS_COUNTER is defined and increments only after a successful eglSwapBuffers; normal builds retain the direct swap call without per-frame clock sampling.
- The selected VOID app-namespace GLES client handle is consumed at the GLES client-loader boundary, before ordinary soname probing. MojoExec's isolated GLES-client fallback remains available after that path.
- android_init.c continues to use mojoexec_acq_egl_handle() for the EGL module handle and mojoexec_acq_vulkan_handle() for a configured custom Vulkan driver. The old helper patch that returned a GLES client handle from _glfwLoadEglAndroid() was intentionally not copied: an EGL loader handle and a GLES client handle are different modules and must not be interchanged.
- vulkan.c checks the explicit VOID custom-driver selection before falling back to libvulkan.so. If a custom driver was requested but its MojoExec loader handle is unavailable, initialization returns failure instead of silently loading the system Vulkan loader. The system loader is used only when no custom driver was selected.
- No private linker namespace implementation is added. Isolated EGL and custom Vulkan loading remain on MojoExec.
- The Android event queue was rewritten from an atomic double-buffer with unprotected condition-variable notifications into a mutex-protected dynamically growing FIFO capped at 65,536 events. When the cap or allocator limit is reached, enqueue returns failure; the Android wrapper releases transferred Unicode payloads rather than leaking them. Wait predicates are checked in loops under the same mutex as producer notifications; a persistent wake flag preserves non-event wakeups; callbacks execute outside the lock; pending owned payloads are discarded during queue teardown.
- `android_window.c` now handles queue-allocation failure by freeing transferred Unicode payloads, frees pending Unicode payloads on window teardown, and allocates UTF-16 storage using `sizeof(*codepoints)` rather than pointer size.
- Android cursor coordinates are protected by a dedicated mutex across JNI updates and GLFW reads/writes. `push_flag_events` consumes update flags with `atomic_exchange`, preventing a producer update from being erased by a later unconditional zero-store. The flag masks now use left shifts; the inherited `FLAG_APP_FOCUS` right-shift expression evaluated to zero.

### Agent 2 adapter review

The raw-handle seam is **rejected for implementation in this round**. The exact Agent 2 README revision reviewed describes provider ABI v1, mode enums, wrapper/native-handle ownership and externally serialized calls, but it does not publish a GLFW adapter header, exported adapter functions, a renderer/bootstrap configuration handoff or a GLFW teardown hook. The provider patch is still a dispatcher/contract with a host test double, not a real Android backend. A header lookup for the proposed `void_runtime_provider_glfw.h` returned 404. The general ownership concept is sound, but the current proposal is not an implementable bilateral ABI.

Concrete request to Agent 2 before a provider patch can be accepted:

1. Publish the exact adapter header and exported function signatures for selecting EGL mode, selecting Vulkan mode, acquiring borrowed native handles, reporting failure, and releasing retained wrappers.
2. Define how renderer/bootstrap communicates APP_NAMESPACE versus ISOLATED_NAMESPACE for EGL and SYSTEM versus CUSTOM_DRIVER_ISOLATED for Vulkan before GLFW loader initialization.
3. Provide a query or result that lets GLFW suppress its ordinary EGL soname loop when isolation was explicitly required and the isolated handle could not be acquired. The current generic EGL fallback can otherwise weaken an isolation request.
4. Define the precise point after glfwTerminate/EGL/Vulkan teardown when the adapter releases wrappers and shuts down the provider. State the required calling thread/serialization rule.
5. Supply a compile-visible adapter header and host tests for wrapper retention, failure paths, release exactly once and shutdown ordering. Keep provider implementation files in Agent 2's ownership.

Accordingly, no provider-adapter patch has been created. The state bridge above is not a provider adapter. A future provider patch must be separately named and jointly reviewed; do not infer acceptance from the existence of the state bridge.

### Configure-time rewrite migration

The launcher root CMake currently rewrites GLFW source files and applies two GLFW helper patches during configure. The GLFW-owned transformations that can be represented safely are now explicit in patch 0007. The protected launcher root CMake was not edited. When the coordinator integrates the patch series, the corresponding GLFW file READ/file WRITE transformations and the two old GLFW patch-application blocks must be removed in the same coordinated integration change; otherwise the transformations may be applied twice or conflict with the patch series.

The unrelated MojoExec patch and MojoExec source integration are outside this agent's ownership and remain unchanged.

### Validation tooling and isolated build fixture

Added under this directory:

- tools/verify_patch_series.py — checks exact base metadata, unified-diff hunk counts, safe/unique paths, exact core-six path coverage, 33 unchanged diff bodies against the audit snapshot, four expected queue/window/provenance reworks, and required state-bridge markers. Includes malformed-hunk and binary-patch parser self-tests.
- tools/verify_android_sources.py — static assertions for Android platform registration, surface ownership/lifecycle hooks, JNI surface/keyboard/clipboard/cursor/gamepad bridge, EGL/Vulkan integration, VOID display metadata, custom-Vulkan fail-closed ordering, and the queue's mutex/wait/wake/callback/destructor ordering.
- tools/validate-series.sh — syntax-checks the shell/Python tools, clones or copies a local GLFW Git checkout, checks out the exact upstream base, runs git apply --check and applies patches 0001–0007 in order, runs static checks plus the host queue concurrency tests and git diff --check, then reverses the patches in reverse order to verify restoration. If an NDK is configured, it invokes the isolated compile fixture.
- tests/android_input_queue_test.c and tools/test_android_input_queue.sh — host tests for FIFO order, growth beyond 512 events, concurrent producers, producer wakeups, eventless wakeups, timed waits and pending payload cleanup.
- tools/test-host-cmake-fixture.sh — CMake/Ninja/Clang host fixture that compiles the patched queue and runs it through CTest without pretending to compile Android/JNI sources.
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
- The six core patches contain 37 file sections and 52 hunks. After the correctness hardening, 33/37 diff sections still match the preserved audit snapshot exactly after removing Git index metadata; the four documented window/queue/provenance sections intentionally differ.
- Patch 0007 was replayed with a unified-diff context checker against the raw GLFW fork files at exact commit 7a6c6ceb51f20cd0db84dec2914ac1a0237051f6: 14 hunks across five files matched their old context, and all post-transform source assertions passed. This was a source-level patch replay, **not** git apply.
- The source branch HEAD at the completion directive was rechecked as `e843656a37013b0ec4d011f7cd6658747a1db025`; its GLFW gitlink remains `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`. No application-branch file was changed.
- The local environment has CMake 3.31.6, Ninja and Clang 17. It has no configured Android NDK (ANDROID_NDK_HOME and ANDROID_NDK_ROOT are unset).
- A direct git ls-remote https://github.com/glfw/glfw.git attempt failed because the execution environment could not resolve github.com. No clean upstream checkout was created here.

### Not run — do not interpret as passed

- git apply --check or actual Git application/reverse application of patches 0001–0007.
- The full committed Python validator against a complete patch directory; the parser self-test suite was run separately because this execution container has no local checkout of the coordination branch.
- git diff --check on an applied tree.
- CMake configure, Android NDK compile, ABI build, JNI Gradle build, APK, renderer startup or device regression.
- Any EGL isolated-namespace, Vulkan custom-driver, surface lifecycle, touch/IME, clipboard or gamepad runtime test.

The clean-base workflow and compile fixture are committed for reproducible execution when a checkout and NDK are available. No Android compatibility or build success is claimed from the static evidence above.


Per-file/per-hunk retained, changed and intentionally omitted behavior is listed in [FILE-ACCOUNTING.md](FILE-ACCOUNTING.md). License/source origins and remaining provenance conditions are listed in [THIRD-PARTY-PROVENANCE.md](THIRD-PARTY-PROVENANCE.md). Safe application, failure behavior and rollback steps are listed in [FAILURE-ROLLBACK.md](FAILURE-ROLLBACK.md).

 
### Queue regression test commands and results

The queue source/header and host test were compiled in a temporary workspace using the published contents:

~~~sh
cc -std=c11 -D_POSIX_C_SOURCE=200809L -Wall -Wextra -Werror -pedantic \
  -pthread -I/tmp/agent3-round2 \
  /tmp/agent3-round2/android_input_queue.c \
  /tmp/agent3-round2/android_input_queue_test.c \
  -o /tmp/agent3-round2/queue-test
/tmp/agent3-round2/queue-test
~~~

Result: android_input_queue_test: 7 tests passed.

The same seven tests passed with GCC AddressSanitizer + UndefinedBehaviorSanitizer (-fsanitize=address,undefined, ASAN_OPTIONS=detect_leaks=1), GCC ThreadSanitizer (-fsanitize=thread, TSAN_OPTIONS=halt_on_error=1), and Clang 17 with -Wall -Wextra -Werror -pedantic. The Clang 17/CMake/Ninja host fixture also configured, built and passed CTest (1/1). The unsanitized GCC binary passed 50 consecutive stress iterations after the hard-cap change.

These are host tests of the queue implementation. They do not validate JNI scheduling, Android lifecycle or device behavior.

### Additional current limitations

- The parser self-test suite now has seven tests. The full series validator could not be completed in this environment because the GitHub connector does not materialize repository files into the local container; the temporary workspace therefore did not contain the seven patch files and audit snapshot needed by verify_series.
- A real clone of the exact GLFW upstream commit was attempted and failed with DNS resolution error: Could not resolve host: github.com (git exit 128). No git apply --check, sequential apply, reverse apply or applied-tree git diff --check is claimed.
- ANDROID_NDK_HOME and ANDROID_NDK_ROOT are empty; the Android NDK fixture and ABI builds were not run.


---

## Round 3 — provider adapter accepted and GLFW integration delivered (2026-12-26)

The owner approved the integration boundary after Agent 2 published the concrete adapter ABI and implementation. The GLFW-owned integration is delivered as two separate patches because they target different Git roots:

1. **\`0008-void-glfw-provider-loader-integration.patch\`** — apply inside the GLFW submodule, after Agent 3 patches 0001–0007 and Agent 2 adapter files are present in the parent tree. It:
   - initializes/configures the adapter from Android platform initialization before any GLFW EGL/Vulkan loader acquisition;
   - uses the provider lease API for app-namespace EGL and system Vulkan;
   - stores the opaque lease token separately from GLFW's borrowed raw module pointer;
   - releases provider leases from \`_glfwTerminateEGL\` and \`_glfwTerminateVulkan\`, never passing provider-owned pointers to GLFW's ordinary module-free path;
   - shuts down/destroys the adapter only after Vulkan and EGL termination;
   - prevents generic EGL soname fallback and Vulkan system fallback after a selected loader acquisition fails;
   - preserves existing MojoExec paths for explicitly isolated EGL (\`egl_use_bypass\`) and configured custom isolated Vulkan drivers, with their ordinary module release path.
2. **\`0009-void-runtime-provider-build-wiring.patch\`** — apply from the VoidLauncher repository root after Agent 2 patches 0001, 0002a–0002c and 0003a–0003c have added provider/backend/adapter source files. It adds those three implementation files to the existing \`voidruntime\` target and links \`dl\`.

### Mode selection and ownership

- EGL app-namespace mode uses the renderer's existing \`native_egl_path\` snapshot. When the renderer explicitly selected isolated EGL through MojoExec's \`egl_use_bypass\`, GLFW retains that legacy path; failure does not fall back to app namespace or generic soname probing.
- Vulkan uses the provider's system loader only when no custom driver is configured. A configured custom isolated driver remains on MojoExec; if it fails, GLFW does not load system \`libvulkan.so\`.
- The adapter owns provider wrapper handles and their release callbacks. GLFW retains only raw borrowed module pointers and one opaque lease token per provider acquisition.
- Shutdown order is: renderer/window teardown, GLFW Vulkan loader release, Android/EGL teardown and EGL lease release, then adapter/provider shutdown and destruction.
- Agent 3 does not alter Agent 2 provider/adapter source or Java Runtime.

### Required application order

1. Apply Agent 2 provider contract/backend/adapter patches to the repository root in their documented order.
2. Apply Agent 3 patches 0001–0007 to a clean GLFW checkout at the documented fork-derived base.
3. Apply \`0008-void-glfw-provider-loader-integration.patch\` from inside that GLFW checkout.
4. Apply \`0009-void-runtime-provider-build-wiring.patch\` from the VoidLauncher repository root.
5. Configure/build the Android native target and run the Agent 2 adapter host tests plus the GLFW loader/lifecycle tests.

The two new patches are review artifacts on \`void-team-coordination\`; they have **not** been applied to a local clean checkout, compiled with the Android NDK, packaged into an APK or exercised on a device in this environment. Do not merge them into \`void-launcher\` or claim runtime validation until those gates pass.
