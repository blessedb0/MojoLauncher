# VOID Launcher — Round 2 Agent 3 — prompt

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

Read the complete shared batch contract before editing: [ROUND-2-BATCH.md](../ROUND-2-BATCH.md). Follow the latest [team board](../BOARD.md).
