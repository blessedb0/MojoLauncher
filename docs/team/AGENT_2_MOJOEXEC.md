# Agent 2 — MojoExec functional independence

## Objective

Reduce the remaining functional dependency on MojoExec by implementing and validating VOID-owned replacements for its active APIs, without breaking EGL/Vulkan loading, Android linker namespace behavior or renderer startup.

## Read first

- `docs/CHATGPT_PROJECT_GUIDE.md`
- `docs/INDEPENDENCE_STATUS.md`
- `docs/MOJOEXEC_API_MAP.md`
- `docs/MOJOEXEC_REPLACEMENT_SPEC.md`
- `docs/MOJOEXEC_PINNED_SOURCE_AUDIT.md`
- `docs/NATIVE_INDEPENDENCE_MAP.md`

## Scope

Audit the exact pinned MojoExec source and remaining JNI/C ABI calls. For each function, record callers, lifecycle assumptions, Android linker/EGL/Vulkan responsibilities, and a safe VOID replacement boundary. Implement only isolated VOID-owned native source/API slices that do not overlap the current GLFW workstream.

Preserve behavior for EGL preparation, Vulkan preload/driver isolation, linker namespaces, QGL config handling and native library paths. Do not replace complex loader behavior with a naive `dlopen` or simple rename.

## Do not touch

- GLFW source, GLFW patch files or GLFW submodule pin;
- runtime distribution Java/feed code;
- Android package identity or manifests;
- shared CMake integration/top-level native build wiring without coordinator approval;
- files owned by another active session.

## Deliverables

1. Updated API-to-caller matrix with exact source paths and JNI symbols.
2. Isolated VOID-owned replacement implementation or reviewable patch.
3. Explicit list of remaining MojoExec APIs and why they remain.
4. ABI, linker, EGL/Vulkan compatibility risks and validation plan.
5. Updated report at `docs/team/reports/agent-2.md`.

No submodule deletion, URL change or pin change without coordinator approval. No build/device-test claims without logs or reproducible evidence.
