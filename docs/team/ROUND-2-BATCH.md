# VOID Launcher — Round 2 implementation batch

Coordinator: ChatGPT session coordinating the VOID team  
Repository: `blessedb0/VoidLauncher`  
Source branch: `void-launcher`  
Work/patch branch: `void-team-coordination`  
Verified source base at authorization: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`  
Verified coordination base at authorization: `4f8bbcdc64fd0aca4532f8830fd5a395e6b24645`

## Purpose and delivery standard

This is a substantial implementation round, not another audit-only cycle. Each agent is expected to work through a coherent engineering batch: inspect current code, implement real functionality in its exclusive scope, write meaningful tests, run all feasible validation, document limitations, and publish a complete review patch.

Do not optimize for number of files or lines. Do not create stubs, rename-only changes, speculative abstractions, or tests that merely restate the implementation. Do not stop after creating a skeleton. Continue until the assigned batch is internally consistent or a specific technical/legal blocker is demonstrated with evidence.

All implementation must remain reviewable and isolated under `docs/team/patches/agent-N/` on `void-team-coordination`. Do not commit source changes directly to `void-launcher`. Do not merge the coordination branch wholesale. The coordinator will transfer only approved source patches.

## Shared constraints

- Re-read `docs/team/README.md`, `BOARD.md`, your assignment and your latest report.
- Fetch the current `void-launcher` HEAD and inspect relevant source files and recent diffs. The recorded base may have advanced.
- Inspect the other agents' current published patches before defining an interface.
- Preserve tested launcher behavior and user data.
- Retain all third-party copyright/license notices and document provenance.
- No global replacement of Mojo/Pojav/MJ identifiers.
- No unsupported claims about Android linker namespace support, device compatibility, build success or FPS.
- No source integration, submodule pin changes, release creation or protected build-file changes.
- Update your report with exact files, commands, results, logs/artifacts and remaining blockers.

## Agent 1 — Java Runtime manifest authenticity and release-state layer

### Mission

Advance the existing parser-only patch into a robust, testable authenticity and anti-rollback layer for the managed Java 17/21/25 runtime metadata. This is the Java Runtime distribution workstream; it is unrelated to Agent 2's native EGL/Vulkan provider.

Start from:
- `docs/team/patches/agent-1/VoidRuntimeManifest-v1.patch`
- `docs/team/patches/agent-1/README.md`
- `docs/team/reports/agent-1.md`
- current runtime implementation on `void-launcher`, especially `VoidRuntimeManifest` proposal, `VoidRuntimeUpdateCoordinator`, `VoidRuntimeSignatureVerifier`, `VoidRuntimeManager`, archive path policy and existing RSA verification.

### Required work

1. Reconcile the existing parser patch against the latest source tree. Do not assume the parser is already integrated.
2. Design and implement a detached-manifest-signature verification layer. The signature must cover the exact raw manifest bytes received (no ambiguous JSON reserialization/canonicalization). Make the accepted signature algorithm explicit and fixed for schema v1; reject unsupported algorithms and malformed envelopes.
3. Use an injected trusted-key resolver/key set. Do not embed a made-up production key, reuse the Mojo key as a VOID key, generate a production key, or publish private key material. Tests may generate ephemeral RSA keys at runtime.
4. Add strict tests for valid signature, altered manifest bytes, altered signature, unknown key ID, malformed Base64/envelope, unsupported algorithm, truncated/oversized input, duplicate JSON keys, invalid artifact metadata, and mismatched Java major/architecture.
5. Implement a small, testable release-sequence/anti-rollback policy abstraction. The policy must reject lower or repeated sequence values according to an explicit rule, handle first install, and avoid updating trusted state before all required artifacts are verified and staged. If durable Android persistence requires a protected/shared file or updater integration beyond this patch's safe boundary, implement the isolated policy interface and tests, then submit the exact integration proposal rather than editing protected files.
6. Preserve the current legacy feed and RSA archive verification path. Do not switch production URLs, replace `cert.pem`, change keys, alter feed hosting, or disrupt existing runtime installations.
7. Add regression coverage for legacy metadata compatibility and existing installed-runtime continuity where feasible. Include a migration design for a future dual-trust period, key rotation and rollback recovery.
8. Provide a complete patch series with source, tests and README. Include reproducible commands; run the project's Gradle unit tests if the environment allows, otherwise report exactly what was run and why the official task could not run.

### Ownership

Agent 1 may own new runtime Java classes and their unit tests. It must not edit Android identity, Store, storage policy, architecture resolver, JNI/native code, shared Gradle/CMake, or another agent's paths. Any change to the active updater coordinator or persistent Android preference integration must be proposed first in the report and kept out of the patch unless explicitly authorized.

### Acceptance criteria

- Manifest parsing and detached signature verification are separate, explicit trust steps.
- Exact bytes are authenticated.
- No unknown key/algorithm silently falls back to legacy trust.
- Sequence state changes only after verified/staged success; rollback behavior is tested.
- Legacy installs/feed remain launchable and unchanged.
- All negative tests pass.
- No production key or URL is invented.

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

## Agent 3 — GLFW clean-base patch validation and Android integration hardening

### Mission

Turn the current six-patch extraction into a reproducible, buildable and reviewable VOID-maintained Android GLFW patch series. This batch must prove the patches apply to the stated upstream base and must remove accidental dependence on configure-time source rewriting where that can be safely represented inside the patch series.

Start from:
- `docs/team/patches/agent-3/0001..0006-*.patch`
- `docs/team/patches/agent-3/README.md`
- `docs/team/reports/agent-3.md`
- Agent 2's provider contract and latest adapter proposal.

### Required work

1. Create a clean checkout/worktree at exact upstream base `63e379983175bff6d66d1f5443d137167be26e4a`. Run `git apply --check` and apply all six patches in order. Fix real context/order/whitespace/dependency issues in the patch files; do not alter the recorded base merely to make patches apply.
2. Compare the resulting tree against the audited Mojo fork snapshot and produce a per-file/per-hunk accounting of retained, intentionally omitted and changed behavior. Preserve attribution and license notices.
3. Build/configure the patched GLFW Android target with the actual NDK/CMake toolchain where available. If root integration is protected, use an isolated fixture with an explicit MojoExec compatibility stub solely for compile validation; never pretend the stub validates runtime behavior. Test all feasible ABIs and report missing toolchains.
4. Audit and harden window/surface lifecycle, pause/resume, input queue ordering, touch/mouse mapping, keyboard/IME, clipboard/cursor, gamepad initialization, EGL surface recreation, Vulkan surface lifetime and synthetic monitor metadata. Add focused tests or static checks where practical; document device-only cases.
5. Remove avoidable MojoExec references from the GLFW patch series only where an equivalent VOID-owned contract/state is already present and validated. Do not remove the EGL/Vulkan acquisition path for isolation-required modes.
6. Review Agent 2's raw-handle adapter seam. Provide explicit acceptance or a concrete change request. If compatible, add a separate `0007-void-runtime-provider-adapter.patch` that uses only the agreed adapter functions and raw module handles, retaining fail-closed behavior for isolation-required modes. Do not include provider implementation files in Agent 3's patch.
7. Ensure the series is deterministic, idempotency-safe, and documented with exact base, order, commands, compiler/NDK versions, ABI results and known limitations.
8. Do not change the project's GLFW submodule URL/pin, root CMake, Gradle, MojoExec source or JNI binding in this batch.

### Ownership

Agent 3 owns only its GLFW patch series, its clean-room validation fixture/scripts and its report. It does not edit Agent 2's provider files, MojoExec, Java Runtime code or protected shared build files.

### Acceptance criteria

- All six patches apply cleanly and sequentially to the exact upstream base.
- Resulting source tree is accounted for against the audited fork; no unexplained missing Android behavior.
- At least an isolated Android configure/build is completed if toolchain is available, otherwise the exact blocker is recorded.
- Lifecycle/input/renderer risks are covered by a concrete regression matrix.
- Agent 2's adapter is explicitly accepted or rejected with reasons; patch 0007 exists only if both sides agree.
- No claim of full GLFW independence or device compatibility without evidence.

## Cross-review and completion protocol

- Agent 1 must review the Agent 2 README only for the distinction between Java Runtime distribution and native graphics provider; no source changes across workstreams.
- Agent 2 must review Agent 3's proposed raw-handle seam and report compatibility or blockers.
- Agent 3 must review Agent 2's adapter contract and explicitly accept/reject it.
- No agent edits another agent's files or patches.
- Each agent publishes one complete delivery with patch series, README, report, test evidence and a concise handoff.
- If a task is blocked, complete all independent work first, then document the blocker precisely; do not stop the entire batch because one adapter dependency is pending.

## What counts as progress

This round does not promise a percentage increase. A published patch is not integrated progress. The coordinator will:
1. review each patch and cross-agent contract;
2. apply approved patches to a clean copy of the current `void-launcher` source;
3. run relevant Java unit tests, native host tests, NDK/ABI builds, APK build and device regression as available;
4. transfer only validated changes to `void-launcher`;
5. recalculate `docs/INDEPENDENCE_STATUS.md` from actual integrated ownership and validation evidence.

The existing documented estimate remains **29%** until those gates pass.
