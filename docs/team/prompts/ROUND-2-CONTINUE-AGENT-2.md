# Agent 2 — Continue and complete Round 2

This is a continuation of your existing Round 2 mission, not a new assignment. Read `docs/team/ROUND-2-COMPLETION-BATCH.md`, your original `ROUND-2-AGENT-2.md`, `ROUND-2-BATCH.md`, your latest report and Agent 3's latest GLFW patch/adapter decision.

Your current published package is a provider contract and host test harness. It is not a real backend and does not replace MojoExec. The next delivery must implement supported loader paths and publish the exact GLFW adapter contract.

## Required engineering work

1. Re-fetch current `void-launcher` HEAD and inspect the existing `voidruntime` native sources, current loader call sites and Agent 3's exact patch set. Reconcile your proposed files against current code; do not assume the source branch still matches old reports.
2. Implement a real app-namespace EGL backend using public loader APIs. Validate input paths, use explicit loading policy, retain the module handle for the entire consumer lifetime, and release exactly once after teardown. Never claim that ordinary `dlopen` creates a private namespace.
3. Implement an explicitly selected system Vulkan loader path where public Android APIs expose it. System Vulkan and custom-driver Vulkan must be separate modes with separate capability reporting.
4. Do not implement isolated EGL/custom-driver private linker namespaces by fabricating handles, scanning private linker structures or copying private MojoExec internals. If unavailable, report a specific capability error and fail closed. Never fall back to app/system loading when the request explicitly requires isolation.
5. Extend host tests to load temporary fake shared libraries and test success, missing library, invalid path, symbol lookup, lifetime, release exactly once, shutdown with live handles, initialization failure cleanup, invalid state transitions and no-fallback behavior.
6. Publish a concrete adapter ABI for GLFW in your own patch directory: exact header and exported function names/signatures, explicit EGL mode and Vulkan mode configuration before loader initialization, raw borrowed `void *` handles for GLFW, opaque provider-wrapper retention in the VOID adapter, exact release point after GLFW/renderer teardown, error/failure semantics and caller serialization rules.
7. Coordinate with Agent 3 only through the shared README/report. Link its current patch and record the exact contract it must review. Do not edit its files or claim acceptance on its behalf.
8. Run host tests normally and under ASan/UBSan if available. Run Android NDK/ABI compile if available. If NDK is absent, provide exact environment evidence and finish all host validation.
9. Keep all current MojoExec fallback paths active for unsupported isolated EGL/custom Vulkan/QGL behavior. Do not change GLFW, shared CMake/Gradle, submodule pins, renderer selection or application code.

## Ownership and output

Own only the provider C API/backend and native host tests under your patch directory. Keep integration proposals as documentation. Publish a complete patch series, README and updated report under `docs/team/patches/agent-2/` and `docs/team/reports/agent-2.md` on `void-team-coordination`. No source commit to `void-launcher`.

## Work standard

Do not stop at a contract, dispatcher, fake backend or README. The app-namespace EGL/system Vulkan paths must contain real load/release code and tests. If a capability cannot be safely implemented, make the failure explicit and finish the supported capabilities. Work through all independent tasks before declaring a blocker.

At completion report:
- exact source HEAD and Agent 3 revision reviewed;
- exact implementation/header/test paths;
- supported vs unsupported capability matrix;
- host and sanitizer commands/results;
- NDK/ABI status and exact blocker if unavailable;
- GLFW adapter lifetime/ordering contract;
- remaining device-only tests;
- exact commit SHA and file links.

Reply with `CONTINUING ROUND 2` and intended paths/validation plan before editing, then proceed under the existing bounded authorization.
