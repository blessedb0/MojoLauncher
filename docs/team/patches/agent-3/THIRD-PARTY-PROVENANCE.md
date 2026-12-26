# Agent 3 — GLFW third-party provenance and license review

## Source baseline

- Upstream base: [glfw/glfw 63e379983175bff6d66d1f5443d137167be26e4a](https://github.com/glfw/glfw/commit/63e379983175bff6d66d1f5443d137167be26e4a), commit message "LWJGL IME support". GitHub reports the upstream commit signature as verified.
- Audited Android fork: [MojoLauncher/glfw 7a6c6ceb51f20cd0db84dec2914ac1a0237051f6](https://github.com/MojoLauncher/glfw/commit/7a6c6ceb51f20cd0db84dec2914ac1a0237051f6).
- GitHub compare in the MojoLauncher/glfw repository confirms the fork pin is 48 commits ahead of the exact upstream base, with the upstream base as merge base and 37 changed file paths.
- The fork's root [`LICENSE.md`](https://github.com/MojoLauncher/glfw/blob/7a6c6ceb51f20cd0db84dec2914ac1a0237051f6/LICENSE.md) is the GLFW Zlib-style license (Marcus Geelnard and Camilla Löwy copyright). The upstream base already contains this root license; the Agent 3 patch series does not remove or replace it.

## Per-area provenance

| Files / area | Provenance found | License / treatment |
|---|---|---|
| Existing GLFW platform/core files changed by the fork delta | GLFW upstream sources at the exact base commit | GLFW Zlib license. Existing notices are retained. |
| `src/android_init.c`, `src/android_monitor.c`, `src/android_platform.h`, `src/android_window.c`, `src/android_joystick.c`, `src/android_joystick.h` | Android backend files in the MojoLauncher fork; source headers include GLFW and Google copyright notices where present | Keep all inherited notices and the repository's root GLFW license. No upstream notice is stripped by the extraction. |
| `src/android_input_queue.c`, `src/android_input_queue.h` | Git history attributes the queue implementation to Maksim Belov (`68a38a5a5956`, preceded by `e6ce4fe74684` lock-free queue work); original comment also says "Created by maks" | Preserve the author comment and Git provenance. The bounded FIFO/synchronization/payload-cleanup changes are VOID-authored modifications; do not claim the inherited Android backend as wholly original. |
| `src/android_window_hook.c` | Introduced by MojoLauncher commit `96ba9db2a9c7` (Maksim Belov); contains declarations adapted from AOSP `android_natives.h` at `41abd67` and `system/window.h` (the fork comment points to AOSP main) | Both AOSP headers identify Apache License 2.0 ([android_natives.h](https://android.googlesource.com/platform/frameworks/native/+/41abd67/include/ui/egl/android_natives.h), [system/window.h](https://android.googlesource.com/platform/frameworks/native/+/b95ad4bd2bd19932c0f6110cf57f25a174052221/libs/nativewindow/include/system/window.h)). The Agent 3 patch adds explicit AOSP copyright/SPDX/URL attribution. The pinned `system/window.h` revision is an auditable license/layout reference, not proof of the exact historical source revision copied by the fork. Product distributions must include the Apache-2.0 license text in their third-party license materials. |
| `jni_bindings/src/main/java/**` and `jni_bindings/build.gradle` | Git history attributes GLFW.java bridge changes to whitebelyash (including merge `45dd10fe4b75`); GLFWClipboard/GLFWCursor to whitebelyash (`0fa326f20d07`); KeyCodes/GamepadKeycodes to Maksim Belov (`c342690e61cf`). Files have no individual license headers in the inspected snapshot. | Preserve contributor history, package and root GLFW Zlib license. Do not claim these inherited Java files as VOID-original or move/relicense them independently. |
| `jni_bindings/build.gradle` dependency on `:mojoexec:jni_bindings` | Existing MojoExec JNI module dependency | Retained unchanged. Agent 3 does not copy, relicense or modify MojoExec implementation. |

## Commit-history evidence

- `src/android_window_hook.c` was introduced in MojoLauncher commit `96ba9db2a9c7` by Maksim Belov.
- `src/android_input_queue.c` has the queue implementation commit `68a38a5a5956` by Maksim Belov, preceded by `e6ce4fe74684` ("Android: use custom lock-free queue"). The new VOID queue preserves this history while replacing the implementation.
- The Java bridge history identifies whitebelyash and Maksim Belov as contributors for the files listed in the table. The repository-level Zlib license remains applicable in the audited fork snapshot; no file-specific alternate license was found in those files.
- The exact AOSP `system/window.h` commit used by the original fork is still not recorded. Commit `b95ad4bd2bd19932c0f6110cf57f25a174052221` is a pinned AOSP revision whose file header confirms Apache-2.0 and whose `ANativeWindow` layout can be compared, but it does not prove the historical source revision.

## Required notices and constraints

1. Preserve the root GLFW `LICENSE.md` when transferring the patches. Do not describe the Android backend as newly written VOID code.
2. Preserve Google/GLFW copyright lines in Android source files.
3. Keep the AOSP Apache-2.0 attribution added to `android_window_hook.c`; the product's third-party license bundle must include the full Apache-2.0 text.
4. Do not remove or replace the MojoExec JNI dependency until Agent 2 supplies a real, validated replacement and the coordinator approves integration.
5. Do not move the Java bridge out of the GLFW-derived module or relicense it independently until the identified contributors' redistribution rights and root-license compatibility are confirmed.
6. The AOSP `system/window.h` source reference in the inherited comment uses the moving `refs/heads/main` name. The code depends on a private native-window structure layout and is API/OEM-sensitive; pinning a precise AOSP source revision and testing binary layout on supported devices remain required before claiming broad compatibility.

## Scope of review

This review identifies the licenses visible in the exact fork snapshot and records the third-party origins referenced by the Android hook. It does not constitute legal advice or a device compatibility certification. The remaining Java bridge redistribution-rights confirmation and exact historical AOSP header revision are explicitly unresolved integration checks, not silently assumed to be VOID-owned.
