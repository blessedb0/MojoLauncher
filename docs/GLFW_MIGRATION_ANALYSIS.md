# GLFW migration analysis — 2026-12-25

## Current pin

The app submodule `glfw` is pinned to `MojoLauncher/glfw@7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.

The final pinned commit is a three-line affinity integration:
- Adds `mojoexec.h` use in Android EGL context code.
- Calls `mojoexec_make_bigcore_affine()` after making an EGL context current.

This last commit's parent is `7900e19fd2dbcad5abb4affc3b9d56c27e164c59`. The previous VOID migration replaced that one call with `void_runtime_make_big_core_affine()` during CMake configuration, but the source still includes `mojoexec.h` for other required APIs.

## Fork divergence

Comparing the fork's initial Android implementation commit `db84f5cace5d771ea6c295c4b4f96cce32f594d2` with the current pin reports 18 commits ahead and 0 behind within the MojoLauncher fork. This is not a clean upstream GLFW branch; it is a substantial Android platform adaptation.

The divergence includes:
- Android-native window/surface lifecycle and resize handling.
- Android input queue, keyboard/scancode mapping and IME behavior.
- Gamepad input support.
- Clipboard integration.
- Vulkan surface/loader integration.
- Cursor/window state behavior and JNI callbacks.
- EGL client-library fallback and custom loader hooks.
- Render-spec based monitor dimensions and refresh rate.
- Migration of the old PojavExec integration to MojoExec.
- A final MojoExec CPU-affinity hook.

Not all these changes are Mojo-exclusive. Several are general Android platform features needed by this launcher. Replacing the fork with stock upstream GLFW would remove these adaptations and is not safe.

## Confirmed key commits in fork history

The GitHub history for Android source files includes:
- `bfb279b7f0dadb9ccb61a149ce1b50d25900a93f` — Android platform introduction.
- `f8a6b6445e4d474ebd66914e00cdee343709b0df` — Minecraft and IME stubs.
- `5d90aa13002cbb3ccbadd427053d0588de9e6671` — clipboard support.
- `96ba9db2a9c7e64ed938b6c0f15384906f7238aa` — Vulkan support.
- `e6ce4fe746846fa3761f3bd0e4f94ba080ba71e0` — custom lock-free input queue.
- `68a38a5a5956f6febaddf75fc5934280a6f6a8c1` — queue locking and timeout wait.
- `55fa8381294ca90af1bcdee54a0fda2e4ea7875e` — gamepad input.
- `5bace360e4ecd0f5912a9d337093b386dd6cea63` — custom EGL loading through PojavExec.
- `68b9d0634ab83cc869e09ef4ed6c13b93997daee` — flexible EGL render spec.
- `c342690e61cf433767e8c170c311574fd085318a` — move dynamically loaded PojavExec logic into MojoExec.
- `7900e19fd2dbcad5abb4affc3b9d56c27e164c59` — MojoExec and platform changes merge.
- `4d7d4488152ff7e7c76b5d0575f1f68a2b846c38` — asynchronous window visibility.
- `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6` — MojoExec affinity setter.

The fork's merge history also includes a fix for NULL dereference in the Android event poller and other Android behavior changes. Preserve those fixes unless equivalent behavior is independently verified.

## Migration strategy

Do not point the submodule at stock GLFW and do not delete the Android platform layer.

Preferred route:
1. Identify the exact upstream GLFW commit from which the fork's Android implementation diverged.
2. Reconstruct a reproducible patch series for Android platform changes, with each patch categorized as generic Android support, launcher integration, or Mojo-specific coupling.
3. Replace MojoExec calls with a documented VOID-owned runtime interface, one behavior at a time.
4. Keep upstream GLFW as the base where the license and history permit; maintain Android-specific changes as VOID patches or in a VOID-controlled mirror.
5. Validate surface lifecycle, input, gamepad, clipboard, IME, EGL and Vulkan on device before changing the submodule URL or pin.

## Current status

This is source-history analysis only. No GLFW source or submodule pin was changed in this analysis. The stock upstream migration is not ready to merge because it would discard required Android behavior.
