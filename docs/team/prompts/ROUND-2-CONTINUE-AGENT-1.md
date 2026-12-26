# Agent 1 — Continue and complete Round 2

This is a continuation of your existing Round 2 mission, not a new assignment. Read `docs/team/ROUND-2-COMPLETION-BATCH.md`, your original `ROUND-2-AGENT-1.md`, `ROUND-2-BATCH.md`, your latest report and Agent 2/3 interface notes.

The published report still shows only the parser-only patch. Your next delivery must implement the signature-authentication and anti-rollback layer, not merely update documentation.

## Required engineering work

1. Re-fetch the latest `void-launcher` HEAD and inspect current runtime classes, especially `VoidRuntimeManifest` integration status, `VoidRuntimeUpdateCoordinator`, `VoidRuntimeSignatureVerifier`, `VoidRuntimeManager`, archive staging/path policy and existing RSA verification. Do not assume the parser patch is integrated.
2. Extend the parser-only patch with a detached signature envelope. Fix schema-v1 to one explicit algorithm supported by the current Java baseline (prefer the existing RSA/SHA-256 primitive if compatible); reject every other algorithm. Authenticate the exact raw manifest byte array before trusting parsed metadata.
3. Add an injected trusted-key resolver keyed by a validated key ID. The resolver must be testable and must not ship a fabricated production public key. Do not reuse Mojo's trust root as a new VOID key.
4. Validate malformed envelope fields, Base64, signature lengths, unknown key IDs, unsupported algorithms, altered manifest bytes, altered signature bytes, truncated/oversized documents, duplicate JSON keys and invalid artifact metadata.
5. Implement a pure release-sequence policy with explicit first-install behavior, strict monotonic acceptance, duplicate/lower sequence rejection and no state advancement before all required artifacts pass verification and staging. Model persistence as an injected interface; do not edit protected updater/preferences files.
6. Add tests for concurrent/duplicate decisions if the policy contract permits them, failed artifact verification, interrupted staging, retry after failure, key rotation and legacy-feed coexistence. Avoid tests that only mirror implementation branches.
7. Keep the existing live feed, certificate, key, URLs, archive verification, Java 8 packaging and updater behavior unchanged. Add a clear dual-trust migration proposal, but do not activate it.
8. Produce a patch series containing source and tests, README, exact test commands/results and a final report. Run the project's Gradle test task if possible; if not, compile/run with an explicitly identified harness and do not call that Gradle validation.

## Ownership and output

Only Agent 1's Java Runtime files and its own patch/report directory. No Android identity, Store, storage, architecture resolver, native C/C++, GLFW, MojoExec, shared Gradle/CMake or active updater/persistent-state edits. Any required protected integration must be proposed separately with exact paths and minimal API.

Publish on `void-team-coordination` under `docs/team/patches/agent-1/` and update `docs/team/reports/agent-1.md`. No source commit to `void-launcher`.

## Work standard

Do not stop after defining an interface or adding a signature helper. Complete the parser + signature + sequence policy + meaningful tests as one coherent batch. Continue through every safe independent requirement. If blocked, document the exact technical reason and finish all independent tests and artifacts first.

At completion report:
- exact source HEAD reviewed;
- exact files/patches added;
- full schema and signature-envelope contract;
- test commands, tool versions, pass/fail counts and raw relevant output;
- compatibility and rollback analysis;
- what remains untested;
- exact commit SHA and file links.

Reply with `CONTINUING ROUND 2` and your intended paths/validation plan before editing, then proceed under the existing bounded authorization.
