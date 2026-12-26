# VOID Launcher — Round 2 completion batch

Coordinator directive: continue and complete the existing Round 2 missions. This is **not a new round** and does not replace the original assignments.

Repository: `blessedb0/VoidLauncher`  
Official source branch: `void-launcher`  
Patch/report branch: `void-team-coordination`  
Source HEAD at this directive: `e843656a37013b0ec4d011f7cd6658747a1db025`  
Coordination HEAD at this directive: `414dc201382ea4b6e8cce71ff5f7846b026524d4`

## Why this continuation exists

The published Round 2 evidence is incomplete:
- Agent 1's latest report still describes the parser-only Round 1 patch. No Round 2 signature verifier or anti-rollback implementation is published.
- Agent 2's latest report still describes a provider contract and host test double. It explicitly says there is no real backend and no NDK/ABI/device validation.
- Agent 3 has published additional patch accounting, a patch validator, static Android assertions, a clean-base shell workflow and an NDK fixture. However, the report explicitly says the validator/fixture were not executed, the exact clean-base `git apply` flow was not run, no Android build was run, and Agent 2's adapter was not accepted.

Do not treat documentation or scripts that have not been executed as completed validation. Do not start unrelated work or claim Round 2 complete until the assigned acceptance criteria below are evidenced.

## Global execution contract

1. Re-read your original `ROUND-2-AGENT-N.md`, `ROUND-2-BATCH.md`, your latest report, the board and all relevant peer artifacts.
2. Re-fetch current `void-launcher` HEAD before any source comparison. The recorded SHA above is a baseline, not permission to assume no new commits exist.
3. Work only within your assigned ownership and publish source patches under `docs/team/patches/agent-N/` on `void-team-coordination`.
4. Do not commit implementation directly to `void-launcher`; do not change submodule pins, protected CMake/Gradle integration, app identity, production runtime URLs/keys, or active MojoExec fallbacks.
5. Continue through the entire coherent batch. Do not stop after a skeleton, design note, test file, or a small subset when more authorized work remains.
6. Run every feasible test. A script's existence is not evidence that it passed. Record exact commands, tool versions, exit codes and concise outputs. If blocked, finish all independent work first and prove the blocker.
7. Review cross-agent interfaces in the shared docs. Agent 2 must publish a concrete adapter contract; Agent 3 must record explicit accept/reject with reasons. Agent 1's Java Runtime work remains separate from native graphics loading.
8. Preserve third-party license notices, provenance and compatibility. No rename-only code, fake capabilities, silent fallback or unsupported device claims.
9. Deliver a complete patch series, README, updated report, changed-file inventory, source-base analysis, test evidence, untested matrix and rollback/failure analysis.
10. The coordinator will review and transfer only approved source patches. Do not merge the coordination branch wholesale.

## Agent 1 completion target

Complete detached signature verification for the candidate Java 17/21/25 manifest and a testable anti-rollback policy. The parser-only patch is not sufficient.

Required:
- Add an explicit, fixed schema-v1 signature algorithm and verify the exact received manifest bytes. Do not parse and reserialize before signature verification.
- Inject trusted public keys through a resolver/key-set interface. Never invent or publish a production key; use ephemeral test keys only.
- Reject unknown key IDs, unsupported algorithms, malformed envelopes/Base64, altered bytes/signatures, truncated and oversized inputs.
- Add a release-sequence policy covering first install, strictly increasing releases, duplicate/lower sequence rejection, and commit timing only after all required artifacts have been verified and staged.
- Add comprehensive positive/negative tests, including legacy compatibility boundaries and key rotation/migration behavior.
- Do not change the live feed, cert.pem, production keys, URLs, active updater coordinator, persistent Android state, Gradle or CMake. If integration needs protected files, submit a precise proposal and keep it outside the patch.
- Run the actual Gradle unit-test task if possible; otherwise compile/run tests with a clearly documented harness and state that it is not the official Gradle task.

Acceptance: exact-byte authentication, explicit trust resolution, strict anti-rollback policy, all negative tests passing, legacy runtime flow unchanged, no production trust material fabricated.

## Agent 2 completion target

Advance the published provider contract into a real VOID-owned backend for supported public loader paths, not merely a dispatcher/test double.

Required:
- Implement and test app-namespace EGL loading using public APIs and explicit path/soname policy.
- Implement the explicitly selected system Vulkan loader path where available. Keep system Vulkan distinct from custom-driver isolation.
- Report isolated EGL, custom Vulkan namespace isolation, private linker hooks and QGL interception unsupported unless a real backend is implemented and verified. Such requests must fail closed without app/system fallback.
- Use temporary fake shared libraries for host tests where possible. Cover successful load, missing/invalid library, path rejection, release exactly once, retained handle lifetime, shutdown with live handles, failed initialization cleanup and all invalid state transitions.
- Publish a concrete, versioned GLFW adapter header/API: exact acquire/configure/release functions, mode selection before GLFW loader initialization, raw borrowed `void *` module handles, provider wrapper retention and exact teardown ordering. No provider internals may leak into GLFW.
- Coordinate with Agent 3 in README/report. Do not edit GLFW files, shared CMake, MojoExec, Gradle or pins.
- Compile Android NDK/ABIs if available. If unavailable, run all host tests and provide reproducible NDK instructions with the exact missing-toolchain evidence.
- Keep existing MojoExec paths active for unsupported capabilities.

Acceptance: real backend code that loads/releases supported modules, truthful capabilities, fail-closed isolation behavior, executable host tests, concrete adapter contract, and explicit remaining Android validation gaps.

## Agent 3 completion target

Turn the current GLFW patch set and helper scripts into an actually validated, reproducible patch delivery.

Required:
- Re-read the complete patch series and current source/pin. Keep upstream base `63e379983175bff6d66d1f5443d137167be26e4a` fixed unless a documented upstream-history issue proves it cannot be used.
- Execute the Python validator and its self-tests; execute shell syntax checks; execute the isolated host/CMake fixture where its toolchain permits. Record exact outputs.
- Obtain a clean checkout/worktree of the exact upstream base if network/tooling permits, then run `git apply --check`, sequential apply, `git diff --check` and reverse apply for every patch. If network access remains blocked, do not claim these checks; finish every offline test and provide the exact commands/output proving the environmental blocker.
- Compare the resulting patch tree against the audited fork, with per-file accounting of retained, changed and intentionally omitted behavior.
- Review Agent 2's concrete adapter contract when published. Record explicit acceptance or rejection. If accepted, add a separate adapter patch using only the agreed functions; if rejected, specify exact ABI/lifecycle changes required and continue all independent GLFW validation.
- Harden the reproducibility scripts and static regression checks so they fail on real mismatches rather than merely checking for marker strings.
- Keep GLFW ownership isolated. Do not edit MojoExec, shared CMake/Gradle, submodule pins or Agent 2 files.
- Run Android NDK fixture/ABI build if the NDK becomes available; never describe stub compilation as runtime or device validation.

Acceptance: executed validator/tests, reproducible patch application evidence or a proven external blocker, explicit provider seam decision, accurate provenance/license review, no unexplained behavior loss, and a complete untested device matrix.

## Cross-agent synchronization

- Agent 1: publish the signature envelope and sequence-policy contract in its README; do not depend on Agent 2.
- Agent 2: publish the exact adapter header and lifecycle semantics as soon as the API is stable; do not edit Agent 3's files.
- Agent 3: review that exact header and record accept/reject; do not invent adapter functions.
- Each agent should link the exact peer commit and file revision reviewed. The coordinator will reconcile conflicts after all three completion reports are published.

## Completion gate

Round 2 is complete only when all three agents have published their implementation patches, executable validation evidence and final reports, or a specific blocker after all independent work is exhausted. Publication is not integration. Independence remains unchanged until reviewed source patches are transferred to `void-launcher`, built, and regression-tested.
