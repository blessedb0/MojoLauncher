# Agent 3 — GLFW patch failure and rollback analysis

## Application boundary

The ordered patch series is:

1. 0001-android-platform-registration.patch
2. 0002-android-window-surface-lifecycle.patch
3. 0003-android-input-queue-and-touch.patch
4. 0004-keyboard-ime-clipboard-cursor.patch
5. 0005-android-gamepad.patch
6. 0006-egl-vulkan-integration.patch
7. 0007-void-renderer-state-bridge.patch

The first six patches produce the fork-derived Android GLFW source baseline with four documented queue/window/provenance corrections. Patch 0007 is an upper-integration overlay and requires the existing VOID runtime headers and voidruntime target. It is not a standalone upstream patch.

## Safe application and rollback

- Apply only in a disposable clean worktree at the exact upstream base 63e379983175bff6d66d1f5443d137167be26e4a.
- Run git apply --check for every patch before applying that patch.
- Apply in the exact order above. Stop immediately on the first failed check/application; do not continue on a partially applied tree.
- After all patches, run the Python source validator, host queue regression runner, host CMake fixture, git diff --check and inspect git diff --stat.
- To roll back a fully applied series, reverse in strict opposite order (0007 down to 0001), each with git apply --reverse --check followed by git apply --reverse. Confirm git status --porcelain is empty.
- If any reverse check fails, discard the disposable worktree and recreate it from the exact base; do not attempt ad hoc hunk repair on the production branch.
- The existing coordinator integration must separately remove only the superseded GLFW source rewrite/file patch blocks after reviewing the source patch. Do not remove MojoExec patching or shared CMake blocks outside Agent 3 ownership.

The committed validate-series.sh implements the clean-worktree check/apply/source-test/reverse sequence. It has not completed because the execution container cannot resolve github.com, and no local source checkout is available.

## Runtime failure behavior

### Input queue

- The queue grows geometrically from 64 to a hard maximum of 65,536 events.
- At the hard cap or on allocation failure, _input_queue_push returns false. The Android enqueue wrapper frees transferred Unicode payload memory on this failure. Other non-owning event values are rejected rather than overflowing the queue.
- The cap bounds memory under producer floods. The event producer is not blocked waiting for consumer capacity.
- Queue destruction drains pending events using an explicit discard callback; the Android callback releases pending Unicode buffers.
- Producers and the event-wait thread must be stopped before _input_queue_destroy. Destroying a queue while a producer/waiter still uses its mutex/condition variable is invalid and remains a lifecycle requirement for the Android owner.
- Allocation-failure injection is not currently part of the host tests. The cap rejection path is tested.

### Cursor/update flags

- Cursor coordinates are read and written under mouse_pos_mutex.
- push_flag_events atomically exchanges update_flags to zero before dispatch. A producer update racing after the exchange remains pending for the next event-processing pass.
- FLAG_MOUSE_POS and FLAG_APP_FOCUS use left-shift masks; the inherited FLAG_APP_FOCUS right-shift expression evaluated to zero.

### EGL/Vulkan

- EGL isolated namespace acquisition and custom Vulkan driver acquisition remain MojoExec-owned.
- The custom Vulkan mode fails closed if its selected custom handle is missing; it does not silently load libvulkan.so.
- The ordinary EGL soname loop is not yet gated by an explicit isolated-EGL requirement. A future adapter must communicate the required mode before GLFW loader initialization and suppress the ordinary loop when isolation was required but unavailable. Until then, Agent 3 does not claim isolated-EGL fail-closed behavior.
- No private linker namespace, QGL hook or linker interception is implemented by this series.

### Android window hook and device risks

- android_window_hook.c depends on a private ANativeWindow layout derived from AOSP headers. OEM/API changes can invalidate the layout assumptions; device/API validation is mandatory.
- EGL surface lifecycle, Vulkan surface/presentation, renderer-specific context attributes, touch/IME, clipboard and gamepad behavior are not host-testable through the queue fixture.
- No Android NDK compile, ABI build, APK, renderer startup or device test has been run.

## Known residual limitations

1. The full series has not passed git apply --check or actual sequential application because the container cannot resolve github.com and the GitHub connector does not mount repository contents into the local workspace.
2. The full static verifier has not run against an applied complete GLFW tree. Its queue-specific semantic checks were run against the local source/test copy.
3. The full Android CMake fixture remains unrun because ANDROID_NDK_HOME and ANDROID_NDK_ROOT are unset. The host-only CMake fixture compiles the queue source only.
4. The adapter seam is rejected for this batch because Agent 2 has not published a concrete adapter header/exported function ABI, mode handoff or teardown hook. See README and report.
5. Java bridge contributor history is identified, but redistribution-rights/root-license compatibility confirmation and the exact historical AOSP system/window.h revision remain open review items. See THIRD-PARTY-PROVENANCE.md.
