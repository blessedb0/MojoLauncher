# VOID Launcher — Round 2 Agent 1 — prompt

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

Read the complete shared batch contract before editing: [ROUND-2-BATCH.md](../ROUND-2-BATCH.md). Follow the latest [team board](../BOARD.md).
