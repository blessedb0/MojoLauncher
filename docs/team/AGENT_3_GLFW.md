# Agent 3 — GLFW Android fork independence

## Objective

Separate the Android-specific GLFW fork from MojoLauncher hosting and create a maintainable VOID-owned patch series against a clearly identified upstream GLFW revision.

## Read first

- `docs/CHATGPT_PROJECT_GUIDE.md`
- `docs/INDEPENDENCE_STATUS.md`
- `docs/GLFW_MIGRATION_ANALYSIS.md`
- `docs/NATIVE_INDEPENDENCE_MAP.md`
- `docs/EXTERNAL_DEPENDENCIES.md`
- `docs/THIRD_PARTY_PROVENANCE.md`

## Scope

Compare the currently pinned GLFW fork against its upstream base. Identify every required Android-specific delta: window/surface lifecycle, input queue, touch, keyboard/IME, gamepad, clipboard, EGL and Vulkan behavior. Separate upstream code, VOID changes and Mojo-specific changes. Produce a reproducible patch series or isolated VOID-owned source changes.

Do not assume stock GLFW can replace the fork. Preserve all required Android behavior and explain the base revision and patch order.

## Do not touch

- MojoExec source, JNI bindings or MojoExec patch files;
- runtime distribution Java/feed code;
- Android package identity or manifests;
- shared CMake integration/top-level native build wiring without coordinator approval;
- files owned by another active session.

## Deliverables

1. Exact upstream base revision and current fork revision.
2. File/commit map of all Android deltas, classified as required, obsolete, VOID-owned or Mojo-specific.
3. Reproducible patch series or reviewable isolated implementation.
4. Input/window/EGL/Vulkan regression matrix across supported ABIs.
5. Updated report at `docs/team/reports/agent-3.md`.

Do not switch the submodule pin or remove the existing fork before the patch series is complete and validated. Do not claim stock GLFW compatibility without tests.
