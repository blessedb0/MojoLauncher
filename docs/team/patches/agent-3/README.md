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
