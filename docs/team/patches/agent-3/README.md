# Agent 3 GLFW patch workspace

## Audit snapshot

- `0001-mojo-android-delta-audit.patch` is a source-diff snapshot generated from GitHub's compare endpoint.
- Base: official `glfw/glfw` commit `63e379983175bff6d66d1f5443d137167be26e4a` (`LWJGL IME support`).
- Target: `MojoLauncher/glfw` commit `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.
- GitHub compare: 48 commits ahead, 37 changed files.
- One added file (`jni_bindings/consumer-rules.pro`) has no textual patch in the API response and is therefore not represented in the snapshot. It is an empty file according to the tree metadata.
- The snapshot intentionally retains MojoExec references and other inherited identifiers. It is an audit artifact, **not** the final VOID patch series and must not be integrated as-is.
- No submodule pin, application CMake, or code-branch source was changed.

## Planned sanitized series

The final series will split Android platform registration, lifecycle, input/IME, clipboard/cursor, gamepad, EGL/Vulkan, and VOID runtime-provider integration into reviewable patches. MojoExec calls and internal build dependencies will be removed only after Agent 2 and the coordinator approve the loader-provider ABI. Configure-time source rewriting should become explicit patches, but root CMake is protected and requires approval.

## Validation

This artifact was assembled from GitHub compare metadata. No local `git apply --check`, compile, NDK build, ABI build or device test has been performed. Do not treat it as validated.
