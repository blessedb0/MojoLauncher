# Agent 3 — GLFW per-file / per-hunk accounting

This document accounts for every file section in the clean-base series. Hunk counts are taken from the published unified patches. The six core patches cover the audited 37-file MojoLauncher fork delta. Thirty-three file sections remain identical to the audit snapshot (after removing Git index metadata); four sections were deliberately changed for queue/window correctness and AOSP provenance. Patch 0007 is a VOID-specific overlay applied after the fork-derived state.

## Core patches 0001–0006

| Patch | File | Status | Hunks | Changed behavior / retained responsibility |
|---|---|---:|---:|---|
| 0001 | .gitignore | Modified | 1 | Adds Android build intermediates to ignored artifacts; no runtime behavior. |
| 0001 | CMakeLists.txt | Modified | 2 | Registers the Android GLFW build option and Android platform build path; preserves ordinary GLFW platform builds. |
| 0001 | include/GLFW/glfw3.h | Modified | 1 | Adds the Android platform identifier and required Android Vulkan surface declarations. |
| 0001 | jni_bindings/.gitignore | New | 1 | Ignores generated Android/Gradle build outputs. |
| 0001 | jni_bindings/build.gradle | New | 1 | Defines the Android Java bridge module and dependencies, including the existing MojoExec JNI project dependency. |
| 0001 | jni_bindings/consumer-rules.pro | New | 0 | Empty module rules file; no behavior or keep rule is introduced. |
| 0001 | jni_bindings/proguard-rules.pro | New | 1 | Preserves Java bridge members required by JNI/reflection. |
| 0001 | jni_bindings/src/main/AndroidManifest.xml | New | 1 | Supplies the Android library manifest. |
| 0001 | jni_bindings/src/main/res/values/attributes.xml | New | 1 | Declares the cursor drawable styleable attribute. |
| 0001 | src/CMakeLists.txt | Modified | 2 | Adds Android backend sources/definitions and links Android, log and MojoExec dependencies. |
| 0001 | src/android_init.c | New | 1 | Registers the Android platform vtable, initializes/terminates the backend and exposes retained MojoExec EGL/Vulkan loader acquisition. |
| 0001 | src/android_monitor.c | New | 1 | Adds the synthetic Android monitor and display-mode metadata. Its display-state source is replaced by VOID state in patch 0007. |
| 0001 | src/android_platform.h | New | 1 | Declares Android platform state, EGL/Vulkan types and backend functions. |
| 0001 | src/internal.h | Modified | 2 | Adds Android-specific window/library/monitor/context/cursor state slots to GLFW internal structures. |
| 0001 | src/platform.c | Modified | 2 | Adds Android platform connection/dispatch registration. |
| 0001 | src/platform.h | Modified | 3 | Adds Android platform callback declarations and platform structure wiring. |
| 0002 | src/android_egl_context_hook.h | New | 1 | Declares Android EGL surface-management, swap-attention and loader hooks. |
| 0002 | src/android_window.c | New | 1 | Implements Android window lifecycle, ANativeWindow ownership, surface callbacks, input dispatch, touch/mouse, keyboard/IME, clipboard/cursor and Android Vulkan surface support. Later correctness hardening adds Unicode payload cleanup on enqueue failure and teardown, fixes UTF-16 allocation sizing, protects cursor coordinates with a mutex, and atomically consumes update flags to avoid lost notifications; forced-GLES state reads are replaced by VOID process configuration in patch 0007. |
| 0002 | src/android_window_hook.c | New | 1 | Implements the native-window query/prerotation hook; the AOSP-derived declarations now carry an explicit Apache-2.0 attribution/SPDX notice. Its private native-window layout assumptions remain device/API/OEM-sensitive. |
| 0003 | src/android_input_queue.c | New | 1 | Replaces the inherited dual-buffer/atomic queue with a mutex-protected dynamically growing FIFO capped at 65,536 events; producer notification and wait predicates share the mutex, a persistent wake flag preserves eventless notifications, callbacks run outside the lock, and pending payloads are drained through a destructor callback. |
| 0003 | src/android_input_queue.h | New | 1 | Declares the dynamic FIFO state, wake-pending flag and queue operations without a JNI header dependency. The inherited Pojav-labelled include guard is removed as part of the owned queue rewrite, not counted as independent functionality. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/FallbackCursorDrawable.java | New | 1 | Provides a fallback Android cursor drawable. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GLFW.java | New | 1 | Implements the Java-side static/native bridge for surface lifecycle, raw keys, cursor, clipboard and gamepad callbacks/buffers. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GLFWClipboard.java | New | 1 | Defines the clipboard provider interface. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GLFWCursor.java | New | 1 | Wraps Android Bitmap cursor data and hotspot coordinates. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GrabListener.java | New | 1 | Bridges pointer-grab/touch interaction callbacks. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/KeyCodes.java | New | 1 | Maps Android keyboard codes to GLFW key/scancode values. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/MouseCodes.java | New | 1 | Maps Android mouse buttons to GLFW button values. |
| 0004 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/utils/Utils.java | New | 1 | Provides Android UI-thread dispatch helpers used by the Java bridge. |
| 0005 | src/android_joystick.c | New | 1 | Implements Android joystick discovery/state polling and JNI gamepad connection notification. |
| 0005 | src/android_joystick.h | New | 1 | Declares Android joystick initialization, termination, polling and mapping hooks. |
| 0005 | src/mappings.h | Modified | 1 | Adds the Android gamepad GUID/mapping. |
| 0005 | src/mappings.h.in | Modified | 1 | Adds the corresponding generated mapping-template entry. |
| 0005 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GamepadEnableHandler.java | New | 1 | Defines the Java callback that enables direct gamepad buffers. |
| 0005 | jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GamepadKeycodes.java | New | 1 | Maps Android gamepad key codes to the bridge's controller layout. |
| 0006 | src/egl_context.c | Modified | 10 | Adds Android EGL module/client loading, context attribute handling and surface lifecycle integration. Patch 0007 redirects affinity, selects the VOID GLES client, moves LTW fixes into source and adds optional successful-swap profiling; the isolated MojoExec EGL fallback remains. |
| 0006 | src/vulkan.c | Modified | 2 | Adds Android Vulkan loader selection and Android surface extension handling. Patch 0007 adds fail-closed behavior when an explicitly selected custom driver cannot be acquired. |

**Accounting:** 37 file sections; 52 hunks in patches 0001–0006. Thirty-four sections remain byte-for-byte equivalent to the audit snapshot after removing Git index metadata; the four intentional reworks are android_window.c, android_window_hook.c, android_input_queue.c and android_input_queue.h. The empty consumer-rules file is a new-file section with no textual hunk.

## VOID state overlay — patch 0007

| File | Hunks | Changed behavior | Retained behavior |
|---|---:|---|---|
| src/android_monitor.c | 2 | Reads display dimensions/refresh from void_runtime_display and sets the monitor identity to "Void Laucher". | Synthetic Android monitor and GLFW video-mode API remain. |
| src/android_window.c | 2 | Reads forced-GLES selection/version from validated VOID process environment instead of MojoExec render-spec state. | Android window, surface, input and lifecycle implementation remains. |
| src/android_init.c | 2 | Returns no custom Vulkan handle when no custom driver is selected; custom selection still calls MojoExec. | EGL module acquisition and custom-driver loader acquisition remain MojoExec-owned. |
| src/egl_context.c | 6 | Uses VOID affinity and app-namespace GLES client state; makes LTW GLES 3 config/context flags explicit; adds opt-in successful-swap profiling. | Generic EGL setup, Android surface lifecycle and isolated MojoExec GLES-client fallback remain. |
| src/vulkan.c | 2 | Rejects a missing custom-driver handle before any system Vulkan fallback. | System Vulkan remains available when custom mode was not selected. |

**Accounting:** 5 files; 14 hunks. Patch 0007 is not the runtime-provider adapter and does not replace isolated namespace handling.

## Retained behavior

- Android platform registration and the Java JNI module remain present.
- ANativeWindow creation/ownership, surface create/update/destroy callbacks, pause/resume handling and EGL surface recreation remain in the Android backend.
- Android input queue FIFO ordering, dynamic growth, producer wakeups, eventless wakeups, timed waits and pending-payload cleanup are now covered by seven host regression tests; touch/mouse translation remains in android_window.c.
- Keyboard/scancode/raw-key, Unicode/IME/preedit, clipboard and cursor bridge paths remain.
- Physical gamepad initialization, direct-buffer contract, connection notifications and mapping remain.
- Android Vulkan surface creation/presentation and EGL loader/context/surface hooks remain.
- GLFW and Google/contributor license/copyright notices remain as present in the audited source delta.

## Intentionally omitted or deferred

1. No runtime-provider adapter patch is included. Agent 2 has not published the concrete adapter ABI, renderer mode handoff, wrapper-retention implementation or release hook; its provider remains a contract without a registered native backend.
2. No isolated EGL/custom Vulkan loader path is removed. MojoExec acquisition remains because public NDK APIs do not supply the required private linker namespace behavior.
3. The ordinary EGL soname fallback is not yet suppressed for an explicitly isolated EGL request. Agent 2 must expose a reliable isolation-required state/result before GLFW can fail closed without guessing.
4. No MojoExec source, JNI binding, submodule, pin, CMake or Gradle dependency is removed.
5. No root launcher CMake, root Gradle, Android manifest, or upper integration is changed. The coordinator must remove the now-superseded GLFW configure-time text rewrites and old GLFW helper-patch application blocks when transferring the series.
6. No JNI Java package relocation is attempted because per-file provenance/licensing still needs review.
7. No Pojav include-guard rename is counted as independence.
8. No GLFW 3.6 rebase is attempted.
9. No behavior is claimed as device-validated; native-window hooks, lifecycle, input, renderers and Vulkan require NDK/device testing.

## Provenance and validation interpretation

The six core diff sections were compared against the preserved audit snapshot. Thirty-four of 37 sections remain exact after removing Git index metadata; the other three are documented queue/window correctness reworks. The audit records the upstream 63e379-to-fork 7a6c source delta. Patch 0007 was separately replayed against the exact fork raw source with a context checker. These checks establish accounting and source intent, not successful Git application; clean-base Git application, Android build and device validation remain outstanding.

 
## Queue correctness hardening and host test evidence

The inherited queue used two fixed 512-event buffers and atomics for producer/consumer switching. The consumer checked the empty predicate outside the condition-variable mutex, and producers broadcast without taking that mutex. A producer could therefore signal between the consumer's empty check and its wait, leaving the consumer asleep while an event was queued. The fixed array also had no capacity guard.

The revised queue uses one dynamically growing ring protected by wait_mutex. Enqueue updates count and signals while holding that mutex. Both wait functions loop on count == 0 && !wake_pending under the same mutex. The eventless wake path sets wake_pending and broadcasts while locked, so a notification sent before the waiter begins waiting remains observable. Dequeue snapshots the current batch and invokes callbacks outside the lock. Queue destruction accepts a discard callback and drains pending events before releasing storage; the Android callback frees queued Unicode payloads. Enqueue failure also frees transferred Unicode payloads.

The Java bulk-Unicode bridge now allocates using sizeof(*codepoints), checks allocation failure before GetStringRegion, and the enqueue wrapper frees the transferred buffer if the queue cannot grow.

Host regression suite: seven tests cover FIFO ordering and growth to 4096 events, hard-cap rejection at 65,536 events, four concurrent producers with per-producer FIFO, producer wakeup, eventless wakeup, preposted wakeup and timed wait, and pending payload cleanup during destruction.

Actual results:
- GCC 14.2, strict warnings: 7 tests passed.
- Clang 17, strict warnings: 7 tests passed.
- GCC AddressSanitizer + UndefinedBehaviorSanitizer with leak detection: 7 tests passed.
- GCC ThreadSanitizer: 7 tests passed, no race report.
- Unsanitized GCC stress loop: 100 consecutive runs passed.

The tests compile the queue code and host harness only. They do not validate Android JNI scheduling, surface lifecycle, input devices or device behavior.
