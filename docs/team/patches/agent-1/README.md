# Agent 1 — VOID Runtime Manifest and Release Trust Patch Series

**Status:** review-only source patch series. Nothing in this series is integrated into \`void-launcher\`.

**Current source base reviewed:** \`void-launcher\` HEAD \`e843656a37013b0ec4d011f7cd6658747a1db025\`.

## Patch order

Apply only after coordinator review, in this order:

1. \`VoidRuntimeManifest-v1.patch\` — strict candidate schema-v1 parser and immutable metadata model. Original SHA-256: \`000c205922b0d409070490843bc1fcc91d9c238b5987d596aa7dd8af65b8c447\`.
2. \`0002-runtime-auth-and-sequence.patch\` — detached signature authentication, injected trust resolver, monotonic release-sequence policy and JUnit tests. Published as a four-file new-file patch.

Both patches add files only. They do not modify the active updater, feed, certificate, runtime manager, runtime marker, Gradle, CMake, native code, or existing runtime installations.

## Schema-v1 manifest

The parser patch defines exactly these top-level fields:

- \`schemaVersion\`: integer \`1\`.
- \`javaMajor\`: \`17\`, \`21\`, or \`25\`.
- \`releaseSequence\`: positive signed 64-bit integer.
- \`architecture\`: \`arm64\`, \`arm\`, \`x86_64\`, or \`x86\`.
- \`artifacts\`: exactly two records, \`universal.tar.xz\` and \`bin-<architecture>.tar.xz\`.

Each artifact contains exactly \`fileName\`, positive \`sizeBytes\`, and a 64-character hexadecimal \`sha256\`. The parser rejects duplicate/unknown keys, unsupported schema/runtime/architecture values, malformed UTF-8/JSON, unsafe filenames, invalid numbers, duplicate/missing artifacts, and oversized/deep documents. Java 8 remains on its separate packaged-runtime path.

## Detached signature envelope

Schema v1 accepts one algorithm only: **\`SHA256withRSA\`**. The detached envelope is ASCII with exactly four LF-separated lines and no trailing newline:

\`\`\`text
VOID-MANIFEST-SIGNATURE-V1
<keyId>
SHA256withRSA
<canonical-base64-signature>
\`\`\`

Rules:

- The signature covers the exact received manifest byte array. The implementation does not parse and reserialize JSON before verification.
- The envelope is not embedded in the JSON. The signature is detached.
- \`keyId\` must match \`[a-z0-9][a-z0-9._-]{0,63}\`.
- CR, NUL, non-ASCII bytes, extra/missing lines, trailing LF, malformed/non-canonical Base64, empty signatures, unknown key IDs, and every algorithm other than the fixed value are rejected.
- Manifest bytes are limited to 64 KiB; envelope bytes to 2 KiB.
- The resolver is injected as \`TrustedKeyResolver.resolve(keyId)\`. A missing result is a hard failure; there is no key fallback.
- The resolved key must be RSA with a 2048–4096-bit modulus, and the signature length must match the modulus.
- Signature verification completes before \`VoidRuntimeManifest.parse(rawBytes)\` is called. The authenticated result also checks the expected Java major and architecture supplied by the caller.
- Tests generate ephemeral RSA keys only. No production key, private key, key ID registry, or Mojo trust root is embedded or published.

The public API is:

\`\`\`java
VoidRuntimeManifestAuthenticator.authenticate(
    rawManifestBytes, detachedEnvelopeBytes, trustedKeyResolver,
    expectedJavaMajor, expectedArchitecture);
\`\`\`

The caller must separately verify each downloaded artifact's observed size and SHA-256 against the authenticated manifest metadata before staging/installing it. The authenticator does not download files, calculate archive digests, or change the existing archive RSA verifier.

## Release-sequence policy

\`VoidRuntimeReleaseSequencePolicy\` scopes state by \`java-<major>/<architecture>\`.

- Missing state is sequence \`0\` (first VOID-manifest install).
- Candidate sequence must be positive and strictly greater than the committed value.
- Duplicate and lower values are rejected.
- \`prepare()\` is read-only and does not reserve or advance state.
- \`commit()\` delegates to an injected \`ReleaseStateStore.commitIfUnchanged\`.
- The store contract requires a per-key atomic/serialized compare-and-commit: recheck the expected old sequence, run the supplied operation, and persist the new sequence only if the operation returns normally. If verification, staging/install, or persistence fails, the old sequence must remain.
- The supplied operation must verify **all** required artifacts and complete the runtime staging/install transaction before returning.
- Stale concurrent decisions fail before their work callback is run. The store implementation, not the policy object, owns durable locking and atomic persistence.

No Android persistence adapter is included. This is deliberate: durable state belongs at the protected updater/persistence integration boundary, which this assignment does not authorize changing.

## Legacy compatibility and migration boundary

The current live path remains untouched:

- Legacy feed root: \`https://mojolauncher.github.io/jre-download/\`.
- Existing \`version\` response: line-oriented \`filename:base64-signature\` bundle.
- Existing archive verification: \`SHA256withRSA\` using the current \`cert.pem\`.
- Existing install/rollback path and \`pojav_version\` marker remain unchanged.
- Java 8 packaging remains separate.

The legacy bundle is not a v1 envelope. There is no automatic format sniffing and no fallback from an invalid/unknown VOID signature to the legacy trust root. A future migration must explicitly select a legacy or VOID feed route before parsing. A failed VOID signature must fail closed.

### Future integration proposal (not part of these patches)

Minimal future integration requires coordinator approval for:

1. \`app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeUpdateCoordinator.java\`: explicit feed-mode selection; download raw manifest and detached envelope; call \`authenticate\` with the expected runtime major/architecture; verify both artifact sizes/digests; then call the sequence policy around the existing staged install.
2. New \`VoidRuntimeTrustedKeys.java\` (or an equivalently reviewed resolver): pin only project-owner-approved public keys and stable key IDs. Private signing keys stay outside Git, APK assets, CI logs, and the repository.
3. New \`VoidRuntimeReleaseSequenceStore.java\`: durable app-private state implementation. It must serialize commits per runtime key and atomically persist after the full install transaction. A crash after installation but before sequence persistence may cause an idempotent reinstall; it must never persist a sequence before the install has completed.
4. A separately approved VOID feed contract and URLs for the raw manifest, detached signature, and archives. No production URL is proposed here.

For key rotation, the resolver may explicitly trust old and new key IDs during a coordinator-defined overlap window. Retiring a key requires a reviewed application trust-set update. Unknown IDs remain rejected. The sequence counter is independent of key ID so rotation cannot reset rollback protection.

Existing legacy-installed runtimes remain launchable during migration because these patches do not alter their files or marker. The first successful VOID-manifest installation starts from sequence zero unless a separately approved migration imports a trusted higher floor. Do not infer a legacy sequence from the opaque \`pojav_version\` text.

## Validation evidence and limitations

The continuation workspace used OpenJDK/Javac \`21.0.12.1\` and targeted Java 8 compatibility.

- The release-sequence policy and its nine JUnit-style test methods were compiled and executed against the actual policy source: **9 passed, 0 failed**.
- The fourteen signature-authentication tests were compiled and executed with ephemeral RSA/EC keys. In this local run, \`VoidRuntimeManifest\` was represented by a small parser-contract test double because the original parser source exists only inside the separate patch and could not be materialized into this workspace. **These 14 passes validate envelope parsing, key resolution, exact-byte signature checks, RSA restrictions, runtime expectation checks, and rejection flow; they do not revalidate the real JSON parser or the full parser/authenticator integration.**
- Combined harness result: **23 passed, 0 failed**. Harness was a temporary minimal JUnit-4-compatible runner; it was not the project's Gradle/JUnit execution.
- The new patch was applied with \`git apply --check\` and \`git apply\` in a clean empty worktree; \`git diff --check\` passed. This validates the new-file patch syntax, not application of the complete two-patch series against the actual source tree.
- \`app_void/build.gradle\` confirms JUnit \`4.13.2\`; no Gradle executable was available in the workspace.
- No Android SDK/NDK was configured. No Gradle task, Android build, APK, CI, live feed request, real archive hash verification, updater integration, durable Android state adapter, or device test was run.

Exact local commands:

\`\`\`sh
javac --release 8 -Xlint:all -d /tmp/void-agent1/out \\
  $(find /tmp/void-agent1/src /tmp/void-agent1/test -name '*.java')
java -cp /tmp/void-agent1/out Runner \\
  git.artdeell.voidlauncher.runtime.VoidRuntimeManifestSecurityTest \\
  git.artdeell.voidlauncher.runtime.VoidRuntimeReleaseSequencePolicyTest

git init -q /tmp/void-agent1/patchcheck
git -C /tmp/void-agent1/patchcheck apply --check \\
  /tmp/void-agent1/0002-runtime-auth-and-sequence.patch
git -C /tmp/void-agent1/patchcheck apply \\
  /tmp/void-agent1/0002-runtime-auth-and-sequence.patch
git -C /tmp/void-agent1/patchcheck diff --check
\`\`\`

Javac emitted only the standard warning that source/target level 8 is obsolete on JDK 21.

## Agent boundaries and handoff

- No Agent 2 or Agent 3 files were changed. Their published reports were reviewed; their native graphics work has no dependency on this Java distribution layer.
- No files were changed on \`void-launcher\`.
- These patches are not production integration and do not change the project's independence estimate.
- Coordinator review is required before any transfer or activation.
