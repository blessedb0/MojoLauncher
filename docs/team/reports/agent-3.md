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
- The JNI binding Java files have now been reviewed through Git history: whitebelyash and Maksim Belov are identified contributors, and no per-file alternate license headers were found. Preserve the root GLFW Zlib license and do not move/relicense the bridge until redistribution-rights and root-license compatibility are confirmed.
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
- The patches are a fork-derived Android backend with targeted VOID correctness changes, not a clean-room VOID implementation. File-level provenance review is documented; application validation and the remaining Java/AOSP provenance confirmations are required before integration.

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
2. At the initial patch-series delivery, before the continuation's correctness hardening, all 37 extracted core sections matched the audit snapshot. The current continuation intentionally revises four sections (`android_window.c`, `android_window_hook.c`, `android_input_queue.c`, `android_input_queue.h`); current accounting is **33/37 unchanged** with 37/37 core paths still covered. This validates extraction fidelity for unchanged files, not Git's application algorithm.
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

 
---

## Round 2 continuation — queue/window correctness, bounded memory, host CMake and provenance

**Status:** substantial source-level hardening and host validation delivered on `void-team-coordination`. Clean-base Git application and Android NDK/device validation remain blocked by the execution environment.

### Files changed in this continuation

- `docs/team/patches/agent-3/0002-android-window-surface-lifecycle.patch`
- `docs/team/patches/agent-3/0003-android-input-queue-and-touch.patch`
- `docs/team/patches/agent-3/tools/verify_patch_series.py`
- `docs/team/patches/agent-3/tools/verify_android_sources.py`
- `docs/team/patches/agent-3/tools/validate-series.sh`
- `docs/team/patches/agent-3/tools/test-host-cmake-fixture.sh`
- `docs/team/patches/agent-3/fixture/CMakeLists.txt`
- `docs/team/patches/agent-3/tests/android_input_queue_test.c`
- `docs/team/patches/agent-3/tools/test_android_input_queue.sh`
- `docs/team/patches/agent-3/README.md`
- `docs/team/patches/agent-3/FILE-ACCOUNTING.md`
- `docs/team/patches/agent-3/THIRD-PARTY-PROVENANCE.md`
- `docs/team/patches/agent-3/FAILURE-ROLLBACK.md`
- This report.

No application branch files, shared/root CMake, Gradle, MojoExec sources, submodule pin or files owned by other agents were changed.

### Defects found and implementation delivered

1. **Input queue lost wakeup:** producer notification was not synchronized with the consumer's condition predicate. The consumer could check an empty queue, a producer could signal, and the consumer could then sleep despite a queued event. The queue now checks and changes the predicate under the same mutex as the condition notification. Wait and timed-wait use predicate loops; a persistent `wake_pending` flag preserves eventless wakeups.
2. **Fixed queue capacity:** the inherited two-buffer/atomic queue had a fixed 512-event capacity without a safe growth/rejection path. It is now a mutex-protected FIFO that grows geometrically from 64 to a hard limit of 65,536 events. Allocation overflow is checked. At the hard cap or on allocation failure, enqueue returns false rather than overwriting memory or growing without bound.
3. **Payload ownership:** Unicode buffers are freed if enqueue fails. Queue destruction now drains pending events through a caller-supplied discard callback, and the Android callback frees pending Unicode payloads. The queue's producer/waiter threads must be stopped before destruction; this lifecycle precondition is documented.
4. **Cursor-state data race:** JNI and GLFW threads shared cursor coordinates without a dedicated lock. Reads and writes now use `mouse_pos_mutex`.
5. **Lost cursor notifications:** an unconditional flag clear could erase a producer update racing with dispatch. `push_flag_events` now uses `atomic_exchange(&update_flags, 0)`; a later producer update remains pending for the next processing pass.
6. **Incorrect flag mask:** the inherited `FLAG_APP_FOCUS (1 >> 1)` expression evaluated to zero. The masks now use left shifts.
7. **UTF-16 allocation:** allocation now uses `sizeof(*codepoints)`, checks failure before JNI writes, and avoids pointer-size allocation errors.
8. **AOSP provenance:** `android_window_hook.c` now carries an explicit Android Open Source Project copyright/SPDX/Apache-2.0 notice for the native-window declarations adapted from AOSP headers.

### Tests and validation actually executed

**Host queue regression suite — seven tests:**
- FIFO ordering and growth to 4,096 events.
- Hard-cap rejection at 65,536 events without count/capacity corruption.
- Four concurrent producers, preserving per-producer FIFO order across 4,000 events.
- Producer enqueue wakes a blocked consumer.
- Eventless wake notification is not lost.
- Preposted wake and monotonic timed-wait behavior.
- Pending owned payload is discarded during queue destruction.

Results:
- GCC 14.2 with `-std=c11 -Wall -Wextra -Werror -pedantic`: 7/7 passed.
- Clang 17 with the same strict warnings: 7/7 passed.
- GCC AddressSanitizer + UndefinedBehaviorSanitizer with leak detection: 7/7 passed.
- GCC ThreadSanitizer with `halt_on_error=1`: 7/7 passed; no race report.
- Unsanitized GCC stress loop after the hard-cap change: 50 consecutive runs passed.
- CMake 3.31.6 + Ninja + Clang 17 host fixture: configure and build succeeded; CTest 1/1 passed. This host-only target compiles the queue implementation and test; it does not compile Android/JNI sources.

**Python and shell validation:**
- The current patch-parser self-test class was copied into a local execution workspace and run: 7/7 tests passed (valid patch, hunk mismatch, path traversal, duplicate sections, incomplete blank hunk, binary patch rejection, and valid hunk separator).
- Python bytecode compilation passed for the local validator copies.
- Queue-specific semantic assertions passed against the local queue source/header and a test stub containing the cursor synchronization entry points. The full source verifier was not run against an applied complete GLFW tree.
- `bash -n` passed for all four shell scripts: series validator, Android fixture runner, host queue runner and host CMake runner.
- The Android fixture runner was invoked and exited 2 with the expected missing-NDK diagnostic. This is a recorded environment blocker, not a build failure of the source.
- The full Python `verify_series` step was attempted in the local workspace but could not find the patch files because the GitHub connector does not mount repository files into the container. The full committed validator therefore remains unexecuted against the actual patch directory.

**Patch accounting performed through the GitHub file/history connector:**
- 42 patch file sections across patches 0001–0007: 37 core sections plus five intentional overlay touches.
- 66 unified-diff hunks total.
- Core patches contain 37 unique audited paths; no duplicate path exists within the core series.
- 33/37 core file sections remain identical to the preserved audit snapshot after removing Git index metadata. The four intentional changes are `src/android_window.c`, `src/android_window_hook.c`, `src/android_input_queue.c` and `src/android_input_queue.h`.
- Zero added lines with trailing whitespace.
- Patch 0007 was rechecked against the exact raw fork source at `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`: 14/14 old-context hunks matched across five files. This remains a source-context check, not `git apply`.

### Clean-base checkout blocker

GitHub API metadata confirms the required upstream commit `63e379983175bff6d66d1f5443d137167be26e4a) and the fork pin `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`. The compare endpoint in `MojoLauncher/glfw` reports the fork pin 48 commits ahead of the exact upstream base, with that base as merge base and 37 changed file paths.

A real local `git ls-remote` and `git clone --filter=blob:none --no-checkout` were both attempted. Both exited 128 with `Could not resolve host: github.com`. The GitHub connector could read commit/tree/file APIs but could not create a local Git checkout.

Consequently, these remain **not run**:
- `git apply --check` and actual sequential application of 0001–0007.
- Reverse application and post-application `git diff --check`.
- Full Android CMake/NDK compile, all four ABI builds, JNI Gradle build, APK, renderer startup or device regression.

`ANDROID_NDK_HOME` and `ANDROID_NDK_ROOT` are unset. The host CMake fixture validates the queue only and is not represented as Android compilation.

### Provenance review and adapter decision

The new `THIRD-PARTY-PROVENANCE.md` records the GLFW Zlib root license, Android backend notices, AOSP Apache-2.0 origins, and the Git history authorship for the Java bridge, native-window hook and input queue. The source hook now carries an AOSP Apache-2.0 SPDX notice. The exact historical AOSP `system/window.h` revision remains unrecorded, and the product license bundle must include the Apache-2.0 text. The Java bridge has no per-file license headers; its commit history identifies whitebelyash and Maksim Belov, and the root GLFW Zlib license is retained. Do not move or relicense those files independently.

**Agent 2 adapter: REJECTED for implementation in this batch.** The reviewed Agent 2 README blob was `e890b9c5693b8aff228436f858e707b917a44dbe`; report blob was `b7999ce030cafb6323a7cf61abbf391ccb5a3155`. It describes a provider contract and ownership model, but no compile-visible GLFW adapter header, exported adapter functions, renderer/bootstrap mode handoff or GLFW teardown hook were found. No candidate adapter header exists in the Agent 2 artifact tree. The current proposal is not a complete bilateral ABI, so no provider-adapter patch was created.

Before reconsideration, Agent 2 must publish exact configure/acquire/error/release function signatures; EGL app-namespace versus isolated-namespace and Vulkan system versus custom-isolated mode handoff before GLFW loader initialization; a fail-closed signal that suppresses the ordinary EGL soname loop when isolation is required; exact wrapper-release timing after GLFW/EGL/Vulkan teardown with thread serialization rules; and host tests for wrapper retention, failure cleanup, release exactly once and shutdown ordering.

### Handoff state

- Source branch at the continuation directive: `void-launcher` HEAD `e843656a37013b0ec4d011f7cd6658747a1db025`; GLFW submodule pin remains `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.
- No files were committed to `void-launcher`.
- No code was transferred or integrated into the application branch.
- Independence estimate remains 29%; coordination-branch patches and host-only tests are not integrated production independence.
- Agent 2 has published its provider contract/proposal, but has **not** delivered the concrete GLFW adapter or real provider backend required for integration.
- Review artifacts: README, FILE-ACCOUNTING, THIRD-PARTY-PROVENANCE and FAILURE-ROLLBACK under `docs/team/patches/agent-3/`.

The technical work that could be validated independently is complete. The remaining work is gated on a network-capable clean checkout, Android NDK/device validation, exact AOSP source pin confirmation and Agent 2's adapter ABI.


---

## Round 3 — provider compatibility and GLFW integration gate (2026-12-26)

The current source HEAD was rechecked as `e843656a37013b0ec4d011f7cd6658747a1db025`; no source files or submodule pins were changed. The expected Round 3 mission/batch files were not found at the candidate paths, so the owner-provided Round 3 instruction is treated as the task statement.

Agent 2's public backend patch series was reviewed. It provides app-namespace EGL and explicitly selected system Vulkan through public `dlopen`/`dlclose`, and returns isolation-required for isolated EGL/custom Vulkan. It does not create private namespaces and is not yet connected to GLFW. Provider ABI v1 is externally serialized; native handles are borrowed raw pointers backed by provider wrapper handles that must be released exactly once before provider shutdown.

A concrete issue remains in GLFW patch 0006: `_glfwInitEGL()` calls `_glfwLoadEglAndroid()`, then unconditionally tries the generic EGL soname loop if the Android acquisition returns NULL. The current function does not pass the requested EGL mode or distinguish an isolation-required error. Therefore mandatory EGL isolation can still be weakened by fallback. The patch-0007 Vulkan guard prevents system fallback when the existing VOID config says a custom driver was explicitly selected, but that path still calls MojoExec and is not integrated with Agent 2's provider.

Passing Agent 2's raw native pointer directly into GLFW's ordinary module-free path is also unsafe: GLFW would `dlclose` the pointer while the provider wrapper still owns the release callback. The provider wrapper must be retained by an adapter outside GLFW; GLFW should see only the raw module pointer and a simple ownership discriminator, and adapter release must occur after EGL/Vulkan termination. Provider shutdown must happen after all leases are released. ABI v1 calls require owner-thread serialization or an adapter lock.

The joint boundary proposal, candidate status model, teardown ordering, and exact approval questions are published in `docs/team/patches/agent-3/ROUND-3-INTEGRATION-REVIEW.md`. This is explicitly a proposal, not an accepted ABI. No adapter code or shared interface was implemented before Agent 2/coordinator approval; Agent 3 did not alter Agent 2 files, MojoExec, Java Runtime, shared CMake/Gradle, or `void-launcher`.

Validation distinction:
- Backend host tests: reported passed by Agent 2; not rerun by Agent 3.
- Existing GLFW patch series: source-reviewed; clean-base apply not rerun.
- New adapter code/tests: not implemented, blocked on joint ABI/ownership approval.
- Android NDK/ABI, APK, device, EGL/Vulkan renderer startup: not run.
- Launcher integration: not performed or authorized.

Exact next dependency: Agent 2 and the coordinator must approve/amend adapter ownership, explicit mode configuration before GLFW initialization, raw-handle lease/release contract, serialized owner thread, error propagation, and provider shutdown ordering. Once approved, Agent 3 will implement the GLFW-side integration and tests on `void-team-coordination` only. No existing loader fallback will be removed before replacement validation.


## Round 3 — conditional implementation authorization received (2026-12-26)

The project owner has authorized Round 3 implementation on the coordination branch, subject to the second explicit coordination decision: **Agent 2 must publish the concrete adapter ABI and adapter-owned tests; Agent 3 must review and formally accept that ABI before changing GLFW integration**. The architectural direction is approved, but the ABI itself is not approved. This is not permission for Agent 3 to invent or publish the provider adapter interface.

### Current cross-agent gate

The latest Agent 2 report and README were fetched again from `void-team-coordination`. They still describe the Round 2 public provider backend only. They do not yet publish:
- immutable pre-`glfwInit()` EGL/Vulkan mode configuration;
- adapter initialization/shutdown functions;
- concrete acquire signatures returning both a borrowed native pointer and a unique opaque lease ID;
- per-lease release signatures and duplicate-release behavior;
- bounded diagnostics and the complete adapter error enum;
- adapter-side active-lease shutdown refusal and concurrency/serialization contract;
- the Round 3 adapter implementation and required lease/lifecycle tests.

Accordingly, Agent 3 has **not** accepted an ABI and has not created a GLFW patch against a guessed interface. The next action required from Agent 2 is to publish the exact header/API, implementation ownership and test evidence. Agent 3 will then review every signature, mode transition, lease lifetime, error mapping and teardown guarantee, and record an explicit accept/reject review before implementing GLFW-owned files.

### Work performed after authorization

- Re-fetched Agent 2 report, README and patch overview from the coordination branch.
- Reconfirmed the provider's currently documented capability boundary: app-namespace EGL and explicitly selected system Vulkan are supported; isolated EGL and custom isolated Vulkan return isolation-required and are not implemented by the public backend.
- Reconfirmed Agent 2's prior report does not contain the newly required adapter ABI.
- Rechecked the environment: `ANDROID_NDK_HOME` and `ANDROID_NDK_ROOT` are unset.
- Retried `git ls-remote` against GitHub; it failed before repository access with `Could not resolve host: github.com`. Therefore no local clean checkout can currently be created for patch application/reverse-application validation.
- No GLFW, provider, MojoExec, Java Runtime, shared CMake/Gradle or official source-branch file was changed in this gate-review pass.

### Current MojoExec dependency matrix (source/report review; not runtime proof)

| Function/path | Current replacement state | Evidence / limitation |
|---|---|---|
| EGL app-namespace library loading | Provider backend replacement exists as a review patch | Agent 2 reports public `dlopen` implementation; not wired into GLFW/bootstrap |
| EGL isolated namespace loading | No replacement | Provider reports isolation-required; existing MojoExec path remains necessary for current isolated flow |
| Vulkan system loader | Provider backend replacement exists as a review patch | Explicit `libvulkan.so` load exists; GLFW is not connected |
| Custom isolated Vulkan/Mesa driver | No replacement | Provider reports isolation-required; existing MojoExec custom path remains |
| QGL interception/private linker hooks | No replacement | Provider explicitly reports unsupported |
| GLFW module/symbol resolution and Android platform integration | No replacement delivered by this adapter task yet | Existing GLFW patch series remains the active review artifact |
| Runtime/Java distribution and management | Outside Agent 3 ownership | Agent 1's report and patch series govern this area |

This is a scoped matrix of the paths visible in the current Agent 2/3 reports, not a claim that all MojoExec call sites have been exhaustively enumerated. A full call-site inventory must be made from a clean source checkout before any MojoExec dependency is removed.

### Agent 3 implementation acceptance checklist for Agent 2's ABI

The published adapter contract must make all of the following mechanically testable before Agent 3 accepts it:

1. Configuration is complete and immutable before `glfwInit()`; both EGL and Vulkan modes are explicit, including unsupported isolated/custom modes.
2. Every successful acquire returns a borrowed native pointer and a unique opaque lease token. Two leases may carry the same pointer value and must still be independently releasable.
3. A lease token cannot be reused after release; duplicate release returns a deterministic error and never releases another lease.
4. Failed acquire returns no live lease and no partially owned native handle.
5. Adapter shutdown fails while any lease remains active; successful shutdown is legal only after GLFW termination and all lease releases.
6. Provider ABI-v1 calls are serialized as required; the adapter documents owner-thread rules and rejects invalid state rather than racing.
7. Error values distinguish invalid state, unsupported mode/isolation, backend load failure, allocation failure, invalid/unknown lease and duplicate release; diagnostics are bounded, terminated and safe to copy.
8. The adapter tests cover same-pointer/different-lease, individual and duplicate release, active-lease shutdown, acquire/init failure cleanup, unsupported modes with no fallback, concurrency/serialization, repeated cycles and leak/double-free detection.

### Validation status after authorization

| Required evidence | Status |
|---|---|
| Agent 2 exact adapter header and ABI | Pending |
| Agent 2 adapter implementation and lease tests | Pending |
| Agent 3 bilateral ABI review/acceptance | Pending |
| Agent 3 GLFW integration patch | Not started; correctly gated |
| Existing GLFW series clean checkout + sequential `git apply --check`/apply | Blocked: GitHub DNS unavailable in this environment |
| Reverse-apply in separate clean tree | Not run; same checkout blocker |
| `git diff --check` on a fully applied clean tree | Not run |
| Host GLFW loader/lifecycle tests | Not run; no accepted adapter ABI yet |
| Android NDK builds for arm64-v8a, armeabi-v7a, x86, x86_64 | Not run; NDK absent |
| JNI build, APK and device EGL/Vulkan startup | Not run |

No compatibility is claimed for any Android ABI. No MojoExec code has been removed, disabled or bypassed. No commits, merges or modifications were made to `void-launcher`, and no shared submodule pin was changed.

### Rollback and next batch

This pass changes only this coordination report. It adds no executable patch, so rollback is simply reverting this report commit. Once Agent 2 publishes its adapter header, source and test logs, Agent 3's next coherent batch is: bilateral ABI review; implement GLFW-owned loader mode handoff and per-lease bookkeeping; ensure provider-owned modules are never passed to GLFW's ordinary `dlclose` path; implement fail-closed EGL/Vulkan error propagation; then add host tests for selection, teardown ordering and repeated loader cycles. Android and clean patch-series validation remain separate gates and will be reported only with actual logs.


## Round 3 — GLFW provider integration implementation delivered (2026-12-26)

The owner approved the provider/adapter boundary after Agent 2 published the concrete adapter header, implementation and test source. Agent 3 has now delivered the GLFW-side implementation as two ordered patch artifacts on `void-team-coordination`:

- `docs/team/patches/agent-3/0008-void-glfw-provider-loader-integration.patch`
- `docs/team/patches/agent-3/0009-void-runtime-provider-build-wiring.patch`

### GLFW-side implementation

Patch 0008:
1. Creates/configures/initializes the Agent 2 adapter from Android platform initialization before GLFW attempts EGL or Vulkan loader acquisition.
2. Routes app-namespace EGL and system Vulkan through the provider adapter.
3. Keeps the raw native module pointer and the opaque per-acquisition lease token in separate fields. Provider-owned handles are never passed to GLFW's ordinary module-free function.
4. Releases provider leases from GLFW's EGL/Vulkan termination paths, after renderer/window teardown, then shuts down and destroys the adapter from Android platform termination.
5. Removes the generic Android EGL soname fallback after provider/selected-mode acquisition failure.
6. Removes the generic Vulkan system-loader fallback after a failed selected-mode acquisition.
7. Preserves the existing MojoExec isolated EGL path when the renderer has selected `egl_use_bypass`, and preserves configured custom isolated Vulkan driver loading through MojoExec. Those legacy handles are released through GLFW's existing module-free mechanism. A failed isolated/custom request does not weaken to app-namespace EGL or system Vulkan.

The EGL app-namespace path uses MojoExec's existing `native_egl_path` renderer bootstrap value as the provider path. Vulkan mode is selected from the existing VOID custom-driver configuration: custom driver means the preserved isolated MojoExec path; otherwise the provider's system loader is used.

Patch 0009 adds Agent 2's provider, loader backend and GLFW adapter C files to the existing `voidruntime` shared target and links the dynamic-loader library. It is deliberately a separate root-repository patch because 0008 applies inside the GLFW submodule.

### Ownership and teardown

- Agent 2 retains ownership of provider and adapter implementation.
- Agent 3 owns only the GLFW call sites, lease retention, module release dispatch and patch/build integration.
- Teardown order is renderer/window objects, GLFW Vulkan module/lease, Android platform and EGL module/lease, then adapter/provider shutdown and destruction.
- If a lease release fails, the patch reports the error and does not substitute an ordinary `dlclose`; adapter shutdown then refuses while the lease remains active.

### Validation status — do not overstate

Completed in this pass:
- Re-read Agent 2 adapter header/API and all three adapter patch artifacts.
- Re-read the exact pinned GLFW loader/termination call sites and the post-0007 Android loader selection behavior.
- Split the deliverable into a GLFW-submodule patch (0008) and a repository-root CMake wiring patch (0009).
- Recomputed unified-diff hunk counts for both new patch files.
- Published the implementation and application instructions in the Agent 3 patch README.

Not executed:
- No local clean Git checkout is available in this environment; GitHub DNS resolution previously failed. Therefore 0008 has not been run through `git apply --check` or applied/reversed against a local GLFW tree, and 0009 has not been applied to a local repository tree.
- Agent 2's new adapter tests were not run by Agent 3 in this pass.
- No GLFW-specific host loader/lease tests have been added or run yet.
- Android NDK/ABI build, JNI/Gradle build, APK, renderer startup, EGL/Vulkan device tests and lifecycle tests were not run. Android NDK variables remain unavailable in the recorded environment.

The source branch `void-launcher` remains untouched at HEAD `e843656a37013b0ec4d011f7cd6658747a1db025`; GLFW submodule pin remains `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`. No source integration was committed to the application branch. The deliverable is committed only to the authorized coordination branch; it is implementation-ready for clean-tree replay and validation, not yet a tested APK integration.


### Final patch integrity check

After aligning patch 0008's Android initialization hunk to the actual post-0007 source (including the existing VOID Vulkan-config include and custom-driver guard), the patch files were parsed again. Patch 0008 contains 8 unified-diff hunks and patch 0009 contains 1; all declared old/new hunk lengths match their bodies, and no unprefixed lines remain inside the hunks. This is a patch-format integrity check only, not a substitute for `git apply --check` against the exact clean trees.

Final coordination-branch HEAD at this report update: `9411d92389b432f55628c078657001974c7f4011`. The application branch remains `e843656a37013b0ec4d011f7cd6658747a1db025`.
