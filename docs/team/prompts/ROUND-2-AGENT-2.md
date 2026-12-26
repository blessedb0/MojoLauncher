# VOID Launcher — Round 2 Agent 2 — prompt

## Agent 2 — VOID native graphics provider backend

### Mission

Turn the published provider contract into a real, testable VOID-owned backend for the capabilities that can be implemented safely with public APIs, while preserving MojoExec for isolated namespace/custom-driver operations that are not yet safely replaceable.

Start from:
- `docs/team/patches/agent-2/0001-void-runtime-provider-contract.patch`
- `docs/team/patches/agent-2/README.md`
- `docs/team/reports/agent-2.md`
- current `voidruntime` native sources and actual GLFW/renderer call sites on `void-launcher`.

### Required work

1. Reconcile the provider patch with the current native tree and improve any contract defects found by code review (argument validation, error propagation, lifecycle, ownership, integer/size bounds, reentrancy assumptions). Do not silently change the published ABI; document any versioned ABI adjustment.
2. Implement a real Android/app-namespace EGL backend using supported public loader APIs for the app namespace. It must retain a successfully loaded module for the full required lifetime and release it only after all consumers are done.
3. Implement the explicitly selected system Vulkan loader path where the platform exposes it. Keep system mode distinct from custom-driver mode.
4. For isolated EGL, custom Vulkan driver isolation, private linker namespaces, linker hooks and QGL interception: report unsupported unless a real, verifiable backend is present. Return explicit fail-closed errors. Do not fabricate namespace handles, scan private linker structures, blindly copy MojoExec internals, or fall back to app/system loading when isolation was requested.
5. Build host tests using temporary/fake shared libraries where practical. Cover success, missing library, invalid path, unsupported capability, explicit isolation failure, custom-driver failure, handle lifetime, release exactly once, shutdown with live handles, initialization failure cleanup and invalid state transitions.
6. Add Android NDK compile validation for supported ABIs if the environment provides the NDK. If unavailable, create reproducible build instructions and report the exact limitation; do not claim ABI/device validation.
7. Define a narrow GLFW adapter interface that exposes only raw borrowed `void *` module handles to GLFW. Provider opaque wrappers must remain owned by the VOID adapter and be retained until after GLFW loader teardown. Document exact acquire/release ordering and failure semantics.
8. Coordinate the adapter contract with Agent 3 through `docs/team/patches/agent-2/README.md` and the report. Do not edit Agent 3 patch files. If Agent 3 has not accepted the seam, finish the independent backend and publish the adapter as a proposal, clearly marking the integration portion blocked.
9. Keep current MojoExec behavior active for every capability not replaced and validated. Do not remove its submodule, JNI, linker hooks or fallback calls.

### Ownership

Agent 2 owns the provider C API/backend and native host tests under its patch directory. It does not own GLFW source/patches, Java Runtime classes, shared CMake/Gradle or submodule pins. Provide proposed CMake integration as documentation only.

### Acceptance criteria

- The backend actually loads/releases supported system modules; it is not just a test double.
- Capability flags reflect implemented and verified behavior only.
- Isolation requests fail closed with no fallback.
- Handle lifetime and teardown are explicit and tested.
- GLFW sees only borrowed raw handles, never provider internals.
- Existing MojoExec paths remain intact for unsupported capabilities.

Read the complete shared batch contract before editing: [ROUND-2-BATCH.md](../ROUND-2-BATCH.md). Follow the latest [team board](../BOARD.md).
