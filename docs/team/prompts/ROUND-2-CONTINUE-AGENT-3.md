# Agent 3 — Continue and complete Round 2

This is a continuation of your existing Round 2 mission, not a new assignment. Read `docs/team/ROUND-2-COMPLETION-BATCH.md`, your original `ROUND-2-AGENT-3.md`, `ROUND-2-BATCH.md`, your latest report, Agent 2's exact provider README/header proposal and the current source branch state.

Your report already contains substantial patch accounting and helper assets. However, it explicitly says the validator/self-tests and CMake fixture were not executed, no clean local upstream checkout or actual sequential `git apply` was run, no NDK/ABI/APK/device validation was run, and the provider adapter was not accepted. Complete and execute the remaining work; do not repeat audits already done.

## Required engineering work

1. Re-fetch current source HEAD and confirm GLFW submodule pin and exact upstream base. Preserve the recorded upstream base `63e379983175bff6d66d1f5443d137167be26e4a` unless you prove a concrete upstream mismatch.
2. Execute your Python patch validator and all self-tests. Execute shell syntax validation for the clean-base workflow. Execute the host CMake fixture with available CMake/Ninja/Clang; record actual output and exit codes. Fix any failures in your own files.
3. Attempt a clean exact-base checkout using the available GitHub source/history access. If normal clone remains blocked, document the exact DNS/network failure and still run every offline validation possible. Never state that a patch applied cleanly when only a context parser ran.
4. Where an exact base tree is available, run in order: `git apply --check` for all patches, sequential `git apply`, `git diff --check`, source assertions, reverse apply and clean-tree verification. Save reproducible logs or summarized machine-readable evidence.
5. Review Agent 2's newly published adapter header and ABI. Record explicit accept/reject with exact reasons. If accepted, add a separate `0008-void-runtime-provider-adapter.patch` (or next available number) that uses only the agreed functions, passes mode selection before loader initialization, exposes raw borrowed handles to GLFW and retains wrappers until teardown. If rejected, state the precise required API/lifetime changes and continue all other independent validation.
6. Audit Android lifecycle/input/EGL/Vulkan/IME/gamepad code for concrete defects and fix only those inside your GLFW patch ownership. Add regression tests/static checks that verify behavior and ordering, not merely the existence of strings.
7. Preserve all GLFW/Google/other third-party notices. Provide a complete file-by-file provenance and behavior accounting against the audited fork.
8. Keep MojoExec active for unsupported isolation-required paths. Do not edit Agent 2 files, MojoExec source, shared CMake/Gradle, submodule pins or application integration.
9. Build the Android NDK fixture and ABIs if the toolchain is available. If absent, report the exact missing NDK/toolchain evidence; do not describe stub builds as Android runtime validation.

## Ownership and output

Own only Agent 3's patch series, validator/scripts, isolated fixture and report. Publish under `docs/team/patches/agent-3/` and `docs/team/reports/agent-3.md` on `void-team-coordination`. No source commit to `void-launcher`.

## Work standard

Do not stop after generating helper scripts. Execute them, repair them and provide evidence. Do not stop because Agent 2's adapter is pending; complete all independent validation first, then record the cross-agent decision precisely. No guessed adapter APIs.

At completion report:
- exact upstream base, current GLFW pin and source HEAD;
- patch list/order and per-file/hunk accounting;
- executed commands, tool versions, exit codes and test counts;
- actual clean-base apply status or proven network blocker;
- adapter acceptance/rejection and exact interface revision;
- license/provenance disposition;
- NDK/ABI/device tests run and not run;
- exact commit SHA and file links.

Reply with `CONTINUING ROUND 2` and intended paths/validation plan before editing, then proceed under the existing bounded authorization.
