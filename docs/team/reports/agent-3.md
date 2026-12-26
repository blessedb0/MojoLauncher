# Agent 3 — GLFW Android fork separation report

- Agent: 3
- Assigned workstream: GLFW Android fork separation and VOID-maintained patch series.
- Status: baseline/provenance audit complete; patch architecture mapped. No GLFW source patch has been applied yet. Runtime-loader boundary must be coordinated with Agent 2 before implementation.
- `void-launcher` HEAD inspected: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`.
- `void-team-coordination` HEAD inspected before this update: `da2e8823f3a2ae21486cafa750d52e44ac369263`.
- Current GLFW gitlink: `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6` (`MojoLauncher/glfw`).
- Paths edited in this batch: `docs/team/reports/agent-3.md` only.
- Patch workspace created on coordination branch: `docs/team/patches/agent-3/`. The source integration workspace under `app_void/src/main/jni/patches/` remains proposed only; do not edit protected root CMake to wire it yet.

## Required startup procedure completed

Read:
- `docs/team/README.md`
- `docs/team/BOARD.md`
- `docs/team/AGENT_3_GLFW.md`
- `docs/CHATGPT_PROJECT_GUIDE.md`
- `docs/INDEPENDENCE_STATUS.md`
- `docs/GLFW_MIGRATION_ANALYSIS.md`
- `docs/NATIVE_INDEPENDENCE_MAP.md`
- `docs/EXTERNAL_DEPENDENCIES.md`
- `docs/THIRD_PARTY_PROVENANCE.md`

Fetched the current code-branch HEAD, recent commits, GLFW gitlink, current submodule commit metadata, and the GLFW fork's commit graph. The code branch remained at `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1` during this audit. The coordination branch advanced independently; this report was based on its latest fetched HEAD.

## Findings / implementation

### Exact upstream base and divergence

The exact upstream GLFW commit used as the merge base for the current Android fork is:

- Upstream repository: `glfw/glfw`
- Base revision: `63e379983175bff6d66d1f5443d137167be26e4a`
- Upstream commit title: `LWJGL IME support`
- Official commit URL: https://github.com/glfw/glfw/commit/63e379983175bff6d66d1f5443d137167be26e4a

This is not a guessed historical version. The Mojo fork's `9f303545a835df6bd5ccf95c9e0e8a37a8bbf8a0` merge commit has `63e379983175bff6d66d1f5443d137167be26e4a` as its second parent. That merge brought the upstream LWJGL IME support into the Android fork.

GitHub's compare endpoint reports 48 commits from that upstream base to the pinned Mojo fork revision `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`. The diff is a substantial Android platform port, not a small branding patch. The 48-commit range includes Android implementation, later Android fixes, merge commits and MojoExec coupling. Do not treat all 48 commits as independently authored VOID work.

The exact current pin's last commit is `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6` (Android affinity hook). Its parent is `7900e19fd2dbcad5abb4affc3b9d56c27e164c59`. The subsequent Mojo fork commit `4d7d4488152ff7e7c76b5d0575f1f68a2b846c38` exists in the upstream fork history but is not the current VOID submodule pin.

The current official GLFW `master` has advanced to the 3.6 development line (`92dcf4ce74f2e2554a98fea09be7c705c17daa5a`). Do not silently rebase to it in the first patch batch. The known integration base is 63e379; a separate 3.6 rebase should happen only after the Android patch series is reproducible and tested.

### Required Android behavior to preserve

The current fork adds or modifies these functional areas:

| Area | Source map | Required behavior / review notes |
|---|---|---|
| Platform registration | `CMakeLists.txt`, `src/CMakeLists.txt`, `include/GLFW/glfw3.h`, `src/internal.h`, `src/platform.c`, `src/platform.h` | Android platform ID, platform dispatch and Android-only compilation/link inputs. |
| Window/surface lifecycle | `src/android_init.c`, `src/android_platform.h`, `src/android_window.c`, `src/android_window_hook.c`, `src/android_egl_context_hook.h` | ANativeWindow ownership, surface create/destroy/update callbacks, pause/resume, resize, visibility and safe EGL surface replacement. Keep the `surfaceOwner`, `surfaceDestroyed`, `surfaceUpdated`, `ownedByVulkan` and `surfaceInUse` synchronization semantics until equivalent behavior is tested. |
| Event queue and touch/mouse | `src/android_input_queue.c`, `src/android_input_queue.h`, `src/android_window.c`, `src/input.c` | Lock/queue behavior, timeout waits, event wakeups, pointer coordinate conversion, mouse/touch emulation and cursor position callbacks. Preserve the NULL-poller fix and input ordering. |
| Keyboard and IME | `src/android_window.c`, `src/android_platform.h`, `src/internal.h`, `src/platform.h`, upstream IME changes in 63e379, `jni_bindings/**` | Android keycode/scancode mapping, raw key events, Unicode input, IME status, preedit/cursor rectangle and text commit. Keep upstream LWJGL IME work distinct from Android-specific Java glue. |
| Clipboard and cursor | `src/android_window.c`, `jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GLFWClipboard.java`, `GLFWCursor.java`, `FallbackCursorDrawable.java` | Clipboard callbacks and cursor creation/use/visibility integration. |
| Physical gamepads | `src/android_joystick.c`, `src/android_joystick.h`, `jni_bindings/.../GamepadEnableHandler.java`, `GamepadKeycodes.java`, `GLFW.java` | Android joystick discovery, direct buffers, button/axis mapping, connection notifications and initialization ordering. |
| EGL | `src/egl_context.c`, `src/android_egl_context_hook.h`, `src/android_init.c`, `src/android_window.c` | Dynamic client loading, EGL context attributes, surface invalidation/recreation and buffer swaps. Preserve renderer-specific behavior, including LTW's translated GLES 3 config requirement. |
| Vulkan | `src/android_platform.h`, `src/android_monitor.c`, `src/vulkan.c`, `src/android_init.c` | Android Vulkan surface creation, presentation support, native-window lifetime and custom-loader integration. Do not assume the system Vulkan loader replaces custom-driver isolation. |
| Synthetic monitor | `src/android_monitor.c` | Monitor dimensions/refresh metadata used by the game and F3 display. Keep VOID display metadata and monitor identity changes. |

The Android Java bridge is in the GLFW submodule's `jni_bindings/` Gradle module. It contains the Java callbacks and native method declarations required by the C backend; it is not safe to drop this module when replacing the submodule.

### Mojo-specific coupling still present

Search of the pinned GLFW source found direct MojoExec references in:

1. `src/android_init.c`: `mojoexec_acq_vulkan_handle()` and `mojoexec_acq_egl_handle()`.
2. `src/android_window.c`: `mojoexec_renderspec.force_gles_context` and `override_major_version`.
3. `src/android_monitor.c`: `mojoexec_renderspec.disp_width`, `disp_height`, `disp_hz`.
4. `src/egl_context.c`: `mojoexec_make_bigcore_affine()`.
5. `src/CMakeLists.txt`: requires and links the `mojoexec` target.
6. `jni_bindings/build.gradle`: `api project(":mojoexec:jni_bindings")`.

The CMake layer currently performs source-file rewrites against the GLFW submodule at configure time. In `app_void/src/main/jni/CMakeLists.txt`, it rewrites the monitor name, replaces display metadata reads, changes the LTW GLES 3 renderable marker, injects the optional EGL swap-rate counter, redirects the affinity call, changes the LTW GLES forward-compatible flag, and applies two GLFW patches. This makes the effective GLFW source differ from its checked-in submodule tree and makes patch order/idempotency part of the build contract.

Existing patch files inspected:
- `app_void/src/main/jni/patches/glfw-gles-env.patch`: removes the MojoExec render-spec dependency for forced GLES selection and reads VOID process configuration.
- `app_void/src/main/jni/patches/glfw-void-gles-client-loader.patch`: adds the VOID GLES client loader, but retains MojoExec fallback calls for EGL and custom Vulkan.

The existing work is partial decoupling, not yet an independent GLFW integration. The source tree still has direct MojoExec includes/calls and the GLFW target still links MojoExec. The current root CMake also inserts `mojoexec.h` alongside the VOID affinity header. Do not claim the GLFW dependency is removed.

### Proposed VOID-maintained patch series

Build a deterministic patch series against upstream base `63e379983175bff6d66d1f5443d137167be26e4a`, preserving upstream copyright/license notices:

1. `0001-android-platform-registration.patch` — Android platform ID, build registration, internal platform dispatch and required GLFW core hooks.
2. `0002-android-window-surface-lifecycle.patch` — Android window backend, JNI surface callbacks, native-window ownership, resize, visibility and EGL surface lifecycle.
3. `0003-android-input-queue-and-touch.patch` — event queue synchronization, timeout/wakeup semantics, touch/mouse coordinate handling and NULL-poller fix.
4. `0004-android-keyboard-ime-clipboard-cursor.patch` — key/scancode mapping, Unicode/raw-key callbacks, IME/preedit integration, clipboard and cursor Java bridge.
5. `0005-android-gamepad.patch` — physical joystick/gamepad discovery, buffer contract and Java enable callbacks.
6. `0006-android-vulkan-egl-integration.patch` — Vulkan surface support and EGL loader/context/surface hooks, without assuming stock Android loader equivalence.
7. `0007-void-runtime-provider-api.patch` — replace direct MojoExec calls with a small injected runtime-provider contract. API shape and ownership must be agreed with Agent 2 first; GLFW must not implement private linker namespace handling itself.
8. `0008-void-local-renderer-and-monitor-fixes.patch` — move the existing VOID monitor identity/display metadata, GLES selection, LTW context attributes and optional profiling changes into explicit, ordered patches instead of configure-time text rewriting.
9. `0009-remove-mojo-build-coupling.patch` — remove the internal GLFW MojoExec link and audit whether the JNI Gradle dependency is unused; retain only dependencies actually required by the bridge.

This is a logical patch decomposition, not a claim that these patch files already exist. The first reproducible implementation batch should separate patches 0001–0006 from 0007–0009 so the Android platform can be audited independently of the runtime loader replacement. The app-level root CMake and submodule pin are protected; do not wire or switch them without coordinator approval.

### Runtime-provider coordination with Agent 2

Agent 2's current report identifies MojoExec's remaining critical boundary as isolated EGL/System ANGLE and custom Vulkan loading. Agent 3 must not replace these with blind `dlopen`, fabricate namespace handles, or silently load custom drivers into the app namespace.

Proposed boundary: GLFW receives an opaque, explicitly initialized provider/vtable for acquiring EGL and Vulkan loader handles and any required post-context hook. The VOID runtime implementation owns loader policy and platform-specific namespace capabilities. Agent 2 owns the provider implementation and MojoExec replacement; Agent 3 owns the GLFW call boundary and its tests. Final ABI, initialization order, null/failure semantics and handle lifetime require a joint review before patch 0007 is written.

### License and provenance

- The MojoLauncher GLFW repository declares the Zlib license. Preserve the full GLFW license and all source headers.
- The Android backend sources retain GLFW/Google copyright notices; preserve these unchanged.
- The current JNI binding Java files need a file-level provenance/license check before they are moved or copied into a VOID-owned package. Do not infer a separate license solely from the GLFW C source license.
- The remaining Pojav string in `src/android_input_queue.h` is an inherited include-guard label. It is a cleanup candidate only; changing it is not an independence milestone.
- No third-party source or notice was removed or copied into a new location in this batch.

## Files inspected and intended/changed

Inspected (read-only):
- Root `.gitmodules` and GLFW gitlink.
- `app_void/src/main/jni/CMakeLists.txt` (including all GLFW patch/rewrite integration).
- `app_void/src/main/jni/patches/glfw-gles-env.patch`.
- `app_void/src/main/jni/patches/glfw-void-gles-client-loader.patch`.
- Pinned Mojo fork sources: `src/android_init.c`, `src/android_platform.h`, `src/android_window.c`, `src/android_window_hook.c`, `src/android_input_queue.c`, `src/android_input_queue.h`, `src/android_joystick.c`, `src/android_joystick.h`, `src/android_monitor.c`, `src/android_egl_context_hook.h`, `src/egl_context.c`, `src/vulkan.c`, `src/CMakeLists.txt`, `src/platform.c`, `src/platform.h`, `src/internal.h`, and selected `jni_bindings/**` Java/Gradle files.
- Upstream and fork commit metadata and compare history for base `63e379...` and pin `7a6c...`.

Changed:
- `docs/team/reports/agent-3.md` on `void-team-coordination`.
- `docs/team/patches/agent-3/README.md` on `void-team-coordination`.
- `docs/team/patches/agent-3/0001-mojo-android-delta-audit.patch` on `void-team-coordination` (142,871 characters; audit snapshot only).

Intended future source/patch paths, not edited:
- `app_void/src/main/jni/patches/glfw-void/` (proposed patch series directory).
- The GLFW submodule's `src/**`, `include/GLFW/**`, `jni_bindings/**`, and internal `CMakeLists.txt` only through reviewed patches.
- Protected `app_void/src/main/jni/CMakeLists.txt` and root submodule pin are proposals only; coordinator approval required before touching.

## Dependencies and conflicts

- No Agent 1 overlap found.
- Agent 2 owns MojoExec and the native loader replacement. GLFW provider API must be jointly specified; Agent 3 will not edit MojoExec source, headers, patch files or loader implementation.
- Shared CMake, top-level native build wiring and submodule pins are protected by the board. No such file was edited.
- Agent 2's runtime provider must define supported EGL/Vulkan loader capabilities, failure behavior and lifetime before GLFW can remove the final fallback.
- The Java binding dependency on `:mojoexec:jni_bindings` must be checked for actual class usage before removal; no Gradle integration was edited.
- No source-code change was pushed to `void-launcher`.

## Tests actually run

- GitHub source/history/API inspection only.
- No local Git clone was possible in the execution environment (network DNS unavailable); no local patch application or `git diff --check` was run.
- No CMake configure, Android NDK compile, ABI build, APK assembly, GLFW unit test, renderer test or Android device test was run.
- No compatibility is claimed for EGL, Vulkan, touch, keyboard/IME, gamepad or clipboard beyond static source presence.

## Validation status

Static source and history audit only. No patch series has been applied or compiled. No APK/device validation is claimed. Independence remains the documented 29%; this audit does not justify changing the percentage.

## Regression matrix required before integration

| Area | Required tests |
|---|---|
| ABIs | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` where the project supports/builds them. |
| EGL lifecycle | Create context; pause/resume; destroy/recreate surface; resize; repeated swap; rotate/reconfigure; background/foreground; shutdown while surface changes. |
| Renderers | LTW, GL4ES and Mesa paths supported by the build; verify GLES 2/3 selection and LTW translated renderable/context flags. |
| Vulkan | Create Android surface; presentation support; resize/recreate/destroy; system loader and custom driver paths; fail closed when required isolation/provider unavailable. |
| Touch/mouse | Single/multi-touch, pointer down/up/cancel, absolute coordinate mapping, cursor grab/release, mouse emulation and resize during input. |
| Keyboard/IME | Hardware keyboard, modifiers, key repeat, scancode names, raw keys, Unicode, compose/preedit/commit, selection/cursor rectangle and keyboard show/hide. |
| Gamepads | Connect/disconnect, buttons, axes, direct-buffer capacity/order, focus and activity lifecycle. |
| Clipboard/cursor | Read/write clipboard including null/empty values; cursor create/use/destroy and fallback cursor. |

## Remaining risks

1. The fork is a substantial Android backend; a stock GLFW replacement is not viable without the patch series.
2. The current pinned code still directly depends on MojoExec for EGL/Vulkan loader handles and contains Mojo-specific compile/link references.
3. Root CMake mutates GLFW source in-place at configure time; this can produce dirty submodule trees and patch-order drift.
4. LTW's GLES 3 translated renderable marker and forward-compatible context flag are renderer-specific and must remain covered by regression tests.
5. System ANGLE and custom Vulkan may require isolated linker namespace behavior not provided by public NDK APIs. No replacement may silently weaken this isolation.
6. Surface ownership, EGL/Vulkan synchronization and Android event queue behavior are concurrency-sensitive; static source review is insufficient.
7. JNI binding Java files need provenance/license verification before being relocated.
8. Rebase to GLFW 3.6 is a separate compatibility project; do not combine it with the first decoupling batch.

## Exact next action

Jointly review the GLFW runtime-provider ABI with Agent 2 and the coordinator. Then create the first reproducible patch batch against upstream base 63e379, starting with Android platform registration/lifecycle/input and retaining all license headers. Keep the current submodule pin and protected root CMake unchanged until the patch series applies cleanly and the coordinator approves integration.

## Change state

- Coordination report updated on `void-team-coordination`.
- No GLFW or MojoExec source changes.
- No submodule URL/pin, Gradle, root CMake or top-level native wiring changes.
- No code commit created on `void-launcher`.
- Coordination patch artifact commit: `3282f40d53b84e605aebb005d2d65525ea3c5844`.
- Generated audit snapshot `docs/team/patches/agent-3/0001-mojo-android-delta-audit.patch` in coordination commit `3282f40d53b84e605aebb005d2d65525ea3c5844`. It records the 37-file textual diff from upstream base `63e379...` to current pin `7a6c...`; GitHub compare reports 48 commits ahead. The empty `jni_bindings/consumer-rules.pro` has no textual patch and is documented as omitted. This is an unsanitized provenance artifact, not the final VOID patch series; it intentionally still contains MojoExec coupling and has not been applied or tested.


## START execution — first six GLFW patches (2026-12-26)

The coordinator issued START for patches 0001–0006 with explicit constraints: retain the exact upstream base `63e379983175bff6d66d1f5443d137167be26e4a`; do not touch MojoExec, do not implement runtime-provider 0007, do not remove currently required MojoExec calls, do not change the GLFW submodule pin, shared/top-level CMake or upper integration, and do not rebase to GLFW 3.6.

### Files created on the coordination branch

Created a responsibility-based draft series in `docs/team/patches/agent-3/`:

| Patch | Scope | Files |
|---|---|---:|
| `0001-android-platform-registration.patch` | GLFW Android platform/build registration, bootstrap, monitor and JNI module metadata | 16 |
| `0002-android-window-surface-lifecycle.patch` | Android window, native-window hook and EGL surface lifecycle helper | 3 |
| `0003-android-input-queue-and-touch.patch` | Android input queue source/header | 2 |
| `0004-keyboard-ime-clipboard-cursor.patch` | Java bridge, keyboard/IME, clipboard, cursor and helpers | 8 |
| `0005-android-gamepad.patch` | Android joystick, mappings and Java gamepad bridge | 6 |
| `0006-egl-vulkan-integration.patch` | GLFW EGL and Vulkan integration changes | 2 |

Total: 37 file diffs, all assigned exactly once. The original `0001-mojo-android-delta-audit.patch` remains unchanged as the raw comparison/provenance artifact; it must not be applied alongside the six-patch series.

### Method and differences

The six draft patches were produced by extracting the original per-file unified diffs verbatim and grouping them by responsibility. No source implementation was rewritten in this pass. The Android window implementation is a single large translation unit containing both surface lifecycle and some input dispatch, so it remains wholly in patch 0002; patch 0003 isolates the separate queue implementation. This avoids splitting a file's context hunks into overlapping patches.

All GLFW/Google and contributor copyright/license headers remain as present in the source delta. The Java bridge module and its Gradle metadata are retained. No root VOID integration files, MojoExec files/patches, submodule gitlink, or shared build files were changed. The GLFW-internal `CMakeLists.txt` and `src/CMakeLists.txt` diffs are upstream-project files inside the patch series, not the VOID root CMake integration.

### Dependency and Agent 2 coordination

Agent 2's current report confirms that namespace-required EGL preparation and custom Vulkan loading still depend on MojoExec; the public NDK does not expose a supported arbitrary linker-namespace API. Accordingly, the extracted EGL/Vulkan and bootstrap changes retain the existing MojoExec acquisition calls and fallback behavior. No runtime-provider signature, opaque handle contract, loader replacement, or 0007 patch was invented. Agent 2's report remains the authority for that unresolved boundary.

### Checks actually performed

- Parsed all 37 file sections from the preserved audit snapshot and verified that each was assigned once across patches 0001–0006.
- Checked every unified-diff hunk's declared old/new line counts against its actual context/addition/deletion lines; no mismatch was found.
- Checked for duplicate and omitted paths; none were found.
- Confirmed patch order and exact base are recorded in the workspace README.

### Tests not run / limitations

- No local checkout of GLFW base was available in this execution environment, so `git apply --check` and actual sequential application were **not run**.
- No clean-tree equivalence comparison against fork revision `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.
- No CMake configure, compiler, NDK, ABI, JNI packaging, APK or device test.
- No runtime-provider or MojoExec migration.
- The patches are a draft extraction from the audit delta, not yet a fully reviewed clean-room VOID implementation. They preserve inherited code and dependencies; additional provenance review and application validation are required before integration.

### Current boundaries and status

- `void-launcher` was not modified; the official GLFW gitlink remains unchanged.
- No MojoExec, shared/top-level CMake, Gradle root, Android manifest, or upper integration file was modified.
- No rebase to GLFW 3.6.
- Independence percentage is unchanged; source extraction without application/build/device validation does not justify a score increase.
- Next step: obtain a clean checkout at the exact base, run `git apply --check` and apply sequentially, compare the result with the pinned fork, then review each patch's provenance and Android behavior. Runtime-provider work remains blocked on the Agent 2/coordinator contract.


---

## Round 2 — GLFW patch validation, state bridge and Android compile fixture

- Agent: 3
- Status: **substantial review delivery published; clean Git apply/NDK build blocked by environment; provider adapter explicitly not accepted yet**.
- Source branch inspected: void-launcher HEAD 3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1. Branch metadata and recent commits were rechecked; the intervening commits concern storage-policy extraction and documentation, not GLFW. No source branch files were changed.
- Coordination branch at task start: 1432a7fc284e0ca03d4c64061594337fc25512a6.
- Required documents read: docs/team/README.md, docs/team/BOARD.md, docs/team/ROUND-2-BATCH.md, docs/team/prompts/ROUND-2-AGENT-3.md, docs/team/AGENT_3_GLFW.md, Agent 2 README/report, Agent 3 README/report, and the earlier GLFW migration/provenance analysis referenced by the Agent 3 assignment.

### Files created or updated on void-team-coordination

Patch series:
- docs/team/patches/agent-3/0001-android-platform-registration.patch — retained.
- docs/team/patches/agent-3/0002-android-window-surface-lifecycle.patch — retained.
- docs/team/patches/agent-3/0003-android-input-queue-and-touch.patch — retained.
- docs/team/patches/agent-3/0004-keyboard-ime-clipboard-cursor.patch — retained.
- docs/team/patches/agent-3/0005-android-gamepad.patch — retained.
- docs/team/patches/agent-3/0006-egl-vulkan-integration.patch — retained.
- docs/team/patches/agent-3/0007-void-renderer-state-bridge.patch — new 5-file overlay patch, applied after 0001–0006.

Validation tools/fixture:
- docs/team/patches/agent-3/tools/verify_patch_series.py
- docs/team/patches/agent-3/tools/verify_android_sources.py
- docs/team/patches/agent-3/tools/validate-series.sh
- docs/team/patches/agent-3/tools/build-android-fixture.sh
- docs/team/patches/agent-3/fixture/CMakeLists.txt
- docs/team/patches/agent-3/fixture/include/mojoexec.h
- docs/team/patches/agent-3/fixture/stubs/mojoexec_stub.c
- docs/team/patches/agent-3/fixture/stubs/void_runtime_stub.c

Documentation:
- docs/team/patches/agent-3/README.md
- docs/team/patches/agent-3/FILE-ACCOUNTING.md
- docs/team/reports/agent-3.md

No other agent paths, GLFW submodule contents, MojoExec source, root CMake/Gradle, submodule pin, Android manifest, or application branch files were edited.

### Patch 0007 — actual state migration

The previous launcher root CMake performs GLFW-specific text rewrites during configure. The new patch captures the safe GLFW-side changes explicitly:

1. Android synthetic monitor name becomes "Void Laucher"; display dimensions and refresh rate are read from the existing thread-safe void_runtime_display state.
2. Forced GLES selection reads VOID_FORCE_GLES_CONTEXT and VOID_GLES_VERSION. The version parser uses strtol and accepts only a complete value from 1 through 6, defaulting to 3 for invalid/missing input.
3. EGL context activation calls the existing VOID affinity hook instead of MojoExec's affinity function.
4. LTW GLES 3 config selection and forward-compatible context attributes are explicit source changes.
5. Optional swap profiling is guarded by VOID_ENABLE_FPS_COUNTER. Disabled builds make no per-frame clock call; enabled builds count only successful eglSwapBuffers calls.
6. The retained VOID app-namespace GLES client handle is consumed at the GLES client-loader boundary before ordinary soname probing. MojoExec remains the isolated GLES-client fallback.
7. A selected custom Vulkan driver cannot silently fall back to libvulkan.so if the custom handle is missing. System Vulkan loading remains available when no custom driver is configured.

A source defect was found in the previous helper patch glfw-void-gles-client-loader.patch: it changed _glfwLoadEglAndroid() to return void_runtime_acquire_gles_client_handle(). That crosses two different loader responsibilities: _glfwLoadEglAndroid() supplies the EGL module, while the later client-loader path supplies GLES. The new state patch intentionally keeps _glfwLoadEglAndroid() on mojoexec_acq_egl_handle() and places the VOID GLES client handle in the correct client-loader location. Do not apply the old helper patch on top of 0007.

The existing app-level root CMake remains protected and unchanged. The coordinator must remove the corresponding GLFW file(READ)/file(WRITE) blocks and old GLFW patch application calls only when transferring the approved series; otherwise source rewrites may be duplicated.

### Agent 2 provider adapter decision

Agent 2's README/report were reviewed. The provider is still a contract/dispatcher with host tests, not a registered native backend. No concrete exported GLFW adapter functions or configuration handoff have been published. The raw-handle idea is conceptually compatible only if the adapter retains opaque provider wrappers while GLFW borrows raw module pointers, but the actual adapter ABI and lifecycle are not yet specified.

Decision: **do not accept the proposed adapter for implementation yet; do not create a provider-adapter patch.** Concrete request recorded in the Agent 3 README:
- exact adapter header and exported acquire/configure/release signatures;
- explicit EGL app-versus-isolated requirement and Vulkan system-versus-custom-isolated mode handoff before GLFW loader initialization;
- an explicit isolated-EGL failure result that suppresses the ordinary EGL soname fallback;
- exact wrapper-release point after GLFW/EGL/Vulkan teardown and serialized-call ownership;
- tests for retention, failure, release exactly once and shutdown ordering.

Additional blocker: current EGL loader code may continue to its generic soname loop if MojoExec's isolated EGL acquisition returns NULL. Without an explicit "isolation required" state exposed before GLFW loads EGL, suppressing this fallback would be guesswork. This remains unresolved and is not represented as fixed.

### Validation evidence actually obtained

1. Parsed all six core patches and the audit snapshot through the GitHub file connector. The six patches contain 37 file sections; all hunk old/new counts match; no duplicate paths exist.
2. Compared each extracted core patch file section against the preserved 37-file audit snapshot. Result: **37/37 diff sections match exactly** after stripping Git index metadata. There are no missing, extra or duplicate file paths. This validates extraction fidelity, not Git's application algorithm.
3. Fetched the exact pinned fork source files at 7a6c6ceb51f20cd0db84dec2914ac1a0237051f6 and replayed patch 0007 with a unified-diff context checker. Result: **14 hunks across 5 files matched exact old context**; the transformed sources contained all required VOID markers, retained MojoExec isolated-loader calls, and removed the obsolete render-spec reads from android_monitor.c/android_window.c. This is a source-level replay, not git apply.
3a. A separate scan of added lines across patches 0001–0007 found zero trailing-whitespace additions. This is a patch-text scan, not git diff --check.
3b. Final series accounting is 42 patch file sections and 66 hunks total: 37 unique core files plus five state-overlay touches. The per-file counts and behavior disposition are in FILE-ACCOUNTING.md.
4. Added a Python patch validator with hunk accounting, safe path checks, exact core-six/audit path accounting and parser self-tests.
5. Added static Android regression assertions covering platform registration, ANativeWindow lifecycle flags and callbacks, event queue condition-variable wakeups, JNI surface/key/clipboard/cursor/gamepad bridge, EGL surface hooks, Vulkan Android surface support, VOID display state and custom-Vulkan fail-closed ordering.
6. Added a reproducible clean-base shell workflow that runs Git apply checks/application in order, source assertions, diff whitespace checks and reverse application. Added an Android NDK CMake fixture with explicit compile-only MojoExec/VOID stubs.

### Environment blockers and tests not run

- A direct git ls-remote https://github.com/glfw/glfw.git failed with "Could not resolve host: github.com". The environment could access GitHub connector file/history APIs but could not create a local Git clone.
- Therefore no clean local upstream checkout, git apply --check, actual patch application, reverse application, or git diff --check was run.
- CMake 3.31.6, Ninja and Clang 17 are installed. ANDROID_NDK_HOME and ANDROID_NDK_ROOT are unset and no Android NDK toolchain file is available.
- No CMake Android configure/build, ABI build, JNI Gradle build, APK, renderer launch, or device regression was run.
- The committed Python validator/self-tests and the isolated CMake fixture were not executed locally. Their existence is not reported as test success.
- The CMake fixture uses stubbed MojoExec and VOID functions only to permit compile validation. Even if it builds, it cannot validate namespace isolation, actual library loading, handle lifetime, renderer selection, Vulkan custom-driver behavior or Android runtime behavior.

### Regression matrix and unresolved device checks

| Area | Required device/NDK validation |
|---|---|
| ABIs | arm64-v8a, armeabi-v7a, x86 and x86_64 where supported by the app/toolchain. |
| Window lifecycle | Android surface create/update/destroy; pause/resume; background/foreground; resize/rotation; repeated EGL surface recreation; shutdown during surface transition. |
| Native-window hook | OEM/API compatibility of ANativeWindow_real layout, magic/version checks and query-hook replacement/restoration. |
| EGL | EGL module selection, GLES client selection, context creation/current, pbuffer/window transitions, swap failure, surface recreation, teardown. |
| Renderers | LTW translated GLES 3 marker/forward flag, GL4ES and Mesa paths; confirm no visual quality or Minecraft graphics-setting changes. |
| Vulkan | Android surface creation/presentation; system loader path; custom driver success; custom driver missing/failure must fail closed; teardown after GLFW. |
| Input | Queue ordering under concurrent producer/consumer, timed waits, wakeups, touch down/move/up/cancel, coordinate conversion, mouse emulation and resize during input. |
| Keyboard/IME | Hardware key/scancode/modifier/repeat, Unicode, preedit/commit, IME visibility/status and cursor rectangle. |
| Clipboard/cursor | Null/empty and non-ASCII clipboard values; cursor create/use/destroy/fallback and JNI global-reference lifetime. |
| Gamepad | Connect/disconnect, direct-buffer capacity/order, button/axis mapping, focus/activity lifecycle and repeated initialization/termination. |

### Independence and handoff

- No code was transferred to void-launcher; no application branch commit was created.
- No GLFW submodule pin, MojoExec implementation or shared build integration was changed.
- The 29% independence estimate remains unchanged. A patch published on the coordination branch is not integrated or validated independence.
- Agent 2 has **not** published an accepted GLFW adapter implementation or delivered a compatible provider backend; its published state remains contract/proposal only.
- Current coordination artifacts are published on void-team-coordination. The exact final branch HEAD and artifact commit references are recorded in the handoff after verification.
