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
| `src/android_input_queue.c`, `src/android_input_queue.h` | Original fork files include the author comment "Created by maks"; VOID has materially rewritten the queue implementation in the coordination patch | Preserve the original author comment. The synchronization/growth/payload-cleanup changes are VOID-authored changes; do not claim the inherited Android backend as wholly original. |
| `src/android_window_hook.c` | Contains declarations adapted from AOSP `frameworks/native/include/ui/egl/android_natives.h` at commit `41abd67` and `frameworks/native/libs/nativewindow/include/system/window.h` (the fork's original comment points to AOSP main) | Both referenced AOSP headers identify Apache License 2.0 ([android_natives.h](https://android.googlesource.com/platform/frameworks/native/+/41abd67/include/ui/egl/android_natives.h), [system/window.h](https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/libs/nativewindow/include/system/window.h)). The Agent 3 patch now adds an explicit AOSP copyright/SPDX/URL notice to the derived source file. Product distributions must include a copy of the Apache-2.0 license text in their third-party license materials. |
| `jni_bindings/src/main/java/**` and `jni_bindings/build.gradle` | Added in the MojoLauncher GLFW fork; Java files have no individual copyright/license header in the inspected snapshot | Retain the fork's package and source attribution as-is and preserve the root GLFW Zlib license. The original Java contributor provenance was not independently established; obtain upstream contributor confirmation before relocating or republishing these files outside the GLFW-derived module. |
| `jni_bindings/build.gradle` dependency on `:mojoexec:jni_bindings` | Existing MojoExec JNI module dependency | Retained unchanged. Agent 3 does not copy, relicense or modify MojoExec implementation. |

## Required notices and constraints

1. Preserve the root GLFW `LICENSE.md` when transferring the patches. Do not describe the Android backend as newly written VOID code.
2. Preserve Google/GLFW copyright lines in Android source files.
3. Keep the AOSP Apache-2.0 attribution added to `android_window_hook.c`; the product's third-party license bundle must include the full Apache-2.0 text.
4. Do not remove or replace the MojoExec JNI dependency until Agent 2 supplies a real, validated replacement and the coordinator approves integration.
5. Do not move the Java bridge out of the GLFW-derived module or relicense it independently until its original contributors/provenance are confirmed.
6. The AOSP `system/window.h` source reference in the inherited comment uses the moving `refs/heads/main` name. The code depends on a private native-window structure layout and is API/OEM-sensitive; pinning a precise AOSP source revision and testing binary layout on supported devices remain required before claiming broad compatibility.

## Scope of review

This review identifies the licenses visible in the exact fork snapshot and records the third-party origins referenced by the Android hook. It does not constitute legal advice or a device compatibility certification. The remaining Java bridge provenance and exact moving AOSP header revision are explicitly unresolved integration checks, not silently assumed to be VOID-owned.
