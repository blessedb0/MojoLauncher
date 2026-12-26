# Agent 1 — Runtime distribution report

- Agent: 1
- Assigned workstream: Java Runtime distribution, update, verification and supply-chain independence.
- Status: Round 2 continuation patch series published for review; detached authentication and anti-rollback logic are implemented as isolated source patches, not integrated.
- `void-launcher` HEAD inspected for Round 2 continuation: `e843656a37013b0ec4d011f7cd6658747a1db025` (parser/authenticator/sequence classes remain absent from the branch).
- `void-team-coordination` HEAD before the final report update: `a051ee31190a9b76e8c67a213dfd77644230eadc`.
- Paths claimed for the next isolated source slice (not edited in this batch):
  - `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifest.java` (proposed new class)
  - `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestTest.java` (proposed new test)
  - `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeUpdateCoordinator.java` (integration only after protocol and compatibility approval)
- Protected files explicitly not edited: `app_void/build.gradle`, root Gradle files, CMake, manifests, Store, architecture, storage, native code, GLFW and MojoExec.

## Findings / implementation

### Current Java 17/21/25 managed runtime flow

- `VoidRuntimeUpdateCoordinator` owns selection and update orchestration; `MoJsonDownloader` calls `updateRuntimeIfNeeded` directly.
- Runtime identifiers/feed paths:
  - Java 17: `Internal-17`, `components/jre-new`
  - Java 21: `Internal-21`, `components/jre-21`
  - Java 25: `Internal-25`, `components/jre-25`
- Feed root remains `https://mojolauncher.github.io/jre-download/`.
- Each runtime's `version` response is a newline-separated `filename:base64-signature` bundle. Required files are `universal.tar.xz` and `bin-<arch>.tar.xz`.
- The app downloads each archive over HTTPS and verifies its bytes with `SHA256withRSA` using the public key loaded from `app_void/src/main/assets/cert.pem`, before handing the archives to `VoidRuntimeManager.installRuntimeNamedBinpack`.
- `VoidRuntimeManager` extracts into a sibling staging directory and uses replacement/rollback behavior; archive path and symbolic-link validation are delegated to `VoidArchivePathPolicy`.
- Existing runtime installs are retained when a feed check fails. The updater checks at most once per 72 hours after a successful check.
- Installed update state is stored in the legacy-named `pojav_version` marker. Preserve it during migration so existing installs remain recognizable.

### Trust-boundary and protocol risks

1. **Critical schedule risk — certificate expiry:** the bundled X.509 certificate identifies MojoLauncher and its encoded validity interval is 2026-01-04 14:48:09Z through 2027-01-04 14:48:09Z. The current verifier extracts the public key but does not validate the certificate chain or validity interval, so archive signature verification itself does not automatically stop on expiry. Nevertheless, the expiry is an operational rotation deadline and must be confirmed with the current feed owner before then. Do not replace the certificate unilaterally.
2. The current signed bundle authenticates archive bytes, but does not authenticate a structured release manifest containing runtime version, architecture, sizes, hashes, minimum updater version and monotonic release sequence. A previously valid signature/archive pair can therefore be replayed unless a separate freshness policy exists.
3. The response text is used as the installed `pojav_version` marker. It is not a robust, typed version/release identity.
4. Java 8 is a separate supply chain: full flavor downloads `jre8-pojav.zip` from the mutable MojoLauncher `rolling` release. A pinned SHA-256 detects unexpected bytes at build time but does not make the build/source reproducible or VOID-controlled.
5. Java 8 source build scripts clone moving OpenJDK branches without a fixed source commit; the existing upstream patch process can tolerate failed patch applications. Both must be corrected in a future VOID-owned pipeline.
6. Provenance review identifies missing/uncertain license and build provenance for parts of the current runtime packaging. No mirroring/republication should happen until exact notices and redistribution rights are checked.

### Proposed migration design

- Keep the current feed and certificate as a legacy verification path during transition. Existing installed runtimes and their marker must continue to launch.
- Build a new, versioned manifest parser as a standalone, testable class. Proposed canonical fields: schema version, runtime major, release sequence, architecture, archive filename, byte size, SHA-256, signature algorithm and detached signature. Reject unknown schema versions, duplicate entries, path-like filenames, unsupported algorithms, missing required architectures, invalid lengths, size/hash mismatch and non-monotonic releases.
- Authenticate the manifest itself with a new VOID-controlled signing key. The private key must be held outside Git, APK assets, source-controlled CI variables and logs; only the public verification material belongs in the app.
- Do not reuse the Mojo key as a VOID key and do not silently switch the production endpoint. Support a deliberate dual-trust migration: legacy Mojo signatures remain accepted only for legacy feed records while a VOID-signed feed is opt-in/explicitly selected; after a validated release window, coordinator may define retirement criteria.
- Build Java 17/21/25 archives reproducibly for arm, arm64, x86 and x86_64, recording exact source commits, patches, toolchain, archive layout, licenses, SHA-256 and signed manifest.
- Build Java 8 separately with pinned OpenJDK source commits and strict patch application; compare archive layout and run all ABI startup checks before proposing the protected Gradle integration change.
- Add regression tests for malformed/oversized manifests, duplicate or missing artifacts, wrong ABI, invalid/rotated keys, corrupted archive, replay/rollback, interrupted download, disk-full/extraction failure, recovery to prior runtime, and legacy installed-runtime continuity.

No source implementation is claimed in this batch because the team protocol requires source changes to be prepared separately and coordinator approval is required before integration. The proposed manifest/parser slice is deliberately isolated from other agents' Store, architecture, storage and native work.

## Files inspected and intended/changed

Inspected:
- `docs/team/README.md`
- `docs/team/BOARD.md`
- `docs/team/AGENT_1_RUNTIME_DISTRIBUTION.md`
- `docs/CHATGPT_PROJECT_GUIDE.md`
- `docs/INDEPENDENCE_STATUS.md`
- `docs/JRE_RUNTIME_FEED_MIGRATION.md`
- `docs/EXTERNAL_DEPENDENCIES.md`
- `docs/THIRD_PARTY_PROVENANCE.md`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeDescriptor.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeDownloader.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManager.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeSignatureVerifier.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeUpdateCoordinator.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/net/VoidHttpDownloader.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/net/VoidFileIntegrity.java`
- `app_void/src/main/java/git/artdeell/mojo/tasks/mojson/MoJsonDownloader.java`
- `app_void/src/main/res/xml/pref_java.xml`
- `app_void/build.gradle` (read-only review; protected)
- `app_void/src/main/assets/cert.pem`

Changed:
- `docs/team/reports/agent-1.md` on coordination branch only.

## Dependencies and conflicts

- No overlap with Agents 2/3 or Store/architecture/storage work was found in the assigned scope.
- Runtime updater integration depends on a coordinator-approved VOID signing-key custody and feed-hosting decision.
- Java 8 Gradle integration is blocked on protected `app_void/build.gradle`; submit a separate narrowly scoped proposal for approval.
- Do not edit `JREUtils.java` / runtime execution or JNI files as part of this distribution batch; those are outside this workstream or cross the native boundary.
- Current feed/certificate ownership and availability need confirmation from the project owner/upstream before key rotation.

## Tests actually run

- No code tests run in this investigation batch.
- No build, APK assembly, runtime download, archive verification against live bytes, or Android device test was performed.
- Certificate validity dates were read from the checked-in PEM's X.509 validity fields; this was a static source inspection, not a live TLS certificate check.

## Validation status

Source review only. No implementation, build, CI or device validation is claimed.

## Remaining risks

- Imminent legacy certificate expiry date (2027-01-04 UTC) requires an owner-approved rotation plan.
- No VOID runtime build/signing/release infrastructure or private-key custody has been established.
- Legacy feed is not under VOID control; old signed archives and markers require a compatibility policy.
- Java 8 build source is not pinned reproducibly and its build integration is protected.
- Runtime archive rollback, downgrade policy and update freshness need explicit tests.

## Exact next action

Request coordinator approval for the isolated manifest/parser/test slice and for a separately reviewed signing-key/feed-hosting plan. Before implementing, agree the manifest schema, key custody, release sequence/freshness semantics and dual-trust migration behavior. Keep the current legacy feed operational until a VOID-built release has passed reproducibility, signature, ABI, install/upgrade, Minecraft launch and rollback tests.

## Change state

- Coordination report updated on `void-team-coordination`.
- No source-code files changed.
- No source commit created and no changes pushed to `void-launcher`.


## START authorization — isolated manifest parser batch (2026-12-26)

The project owner issued START for a parser-only implementation. The current void-launcher HEAD was rechecked as 3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1; the current coordination HEAD before this report update was 98f32b19e9a97e076537c59d8b8fd7169738e53a. The three-agent gate in the board is still recorded as closed, but this explicit owner instruction authorizes only this isolated Agent 1 slice; it does not authorize integration or changes to the updater.

### Exact authorized source paths and purpose

- app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifest.java — new dependency-free Java 8-compatible parser/model; metadata validation only.
- app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestTest.java — new JUnit 4 tests for valid manifests and rejection cases.

The patch and review notes will be delivered under docs/team/patches/agent-1/ on void-team-coordination. No source code will be committed to void-launcher.

### Candidate metadata schema (not yet approved as a production protocol)

The parser implementation uses a clearly marked candidate schema v1 containing exactly: schemaVersion (integer 1), javaMajor (17, 21 or 25), releaseSequence (positive integer), architecture (arm64, arm, x86_64 or x86), and artifacts (exactly two entries: universal.tar.xz and bin-<architecture>.tar.xz, each with fileName, positive sizeBytes and a 64-hex-character sha256). These values are grounded in the currently managed Java 17/21/25 feed and the existing four architecture labels.

The candidate intentionally contains no signature, algorithm, key identifier, certificate, URL, or trust-policy field. The parser does not authenticate the manifest, verify archive bytes, compare a sequence with stored trusted state, or claim anti-replay protection. Those decisions remain outside this parser and require coordinator protocol approval. Java 8 remains a separately packaged runtime and is not silently folded into this schema.

### Dependencies and validation plan

- Production parser: Java standard library only; compatible with the module's Java 8 source/target.
- Tests: existing JUnit 4.13.2 test dependency; no Gradle/dependency/build-file edits.
- Validate strict JSON syntax, duplicate keys at all object levels, exact schema fields/types, supported Java majors/architectures, positive integral sequence/size, exact required artifact pair, safe literal filenames, SHA-256 format, bounds, and metadata-vs-observed size/hash comparison.
- Run the new test class and Java compilation where the available environment permits; separately report whether the real Gradle unit-test task can run. No updater, downloader, signature verifier, certificate, URL, feed, installed-runtime marker, or archive-install behavior is to be modified.

Source edits begin only after this recorded path/purpose/dependency/validation plan.


## Parser implementation batch completed — review patch published (2026-12-26)

- Status: parser-only implementation prepared and published for coordinator review. Not integrated into application code; no source commit was made to void-launcher.
- Source branch HEAD rechecked at completion: 3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1 (unchanged during this batch).
- Coordination branch HEAD before this report update: 99d33382fb46aa2f1a84525cce2218c60b6ebc79.
- Review patch: docs/team/patches/agent-1/VoidRuntimeManifest-v1.patch (31,462 characters; local SHA-256 000c205922b0d409070490843bc1fcc91d9c238b5987d596aa7dd8af65b8c447).
- Patch notes/schema proposal: docs/team/patches/agent-1/README.md.

### Proposed files and implementation

- New proposed file: app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifest.java.
- New proposed test: app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestTest.java.
- The parser is standard-library-only and Java 8 source-compatible. It parses strict UTF-8/JSON with limits (64 KiB document, bounded nesting/value count/string length), rejects duplicate keys (including keys made equal by JSON escape decoding), unknown/missing fields, malformed JSON, unsupported schema versions, Java majors outside 17/21/25, architecture labels outside arm64/arm/x86_64/x86, invalid or duplicate archives, filenames with path/URL-like forms, non-positive/non-integral/overflowing sizes or sequences, and malformed SHA-256 strings.
- It requires exactly universal.tar.xz plus bin-<architecture>.tar.xz, makes parsed metadata immutable, normalizes valid SHA-256 values to lowercase, and provides matchesArtifact(...) for comparing metadata against caller-observed byte count and a caller-computed digest.
- The manifest schema is explicitly a CANDIDATE v1, not an approved production protocol. No signature field, algorithm, key ID, certificate, URL or trust policy was guessed. Parser success does not mean manifest authenticity. releaseSequence is checked only as a positive signed 64-bit integer; no monotonic sequence, anti-replay or downgrade policy is implemented.
- No updater/coordinator/download integration, RSA verification changes, cert.pem changes, feed/URL changes, runtime marker changes, archive installation changes, Gradle changes or Java 8 packaging changes were made. Java 8 remains separate.

### Tests and validation actually run

- JDK: javac 21.0.12.1 / OpenJDK 21.0.12.1.
- Compiled the new production class and test class with javac --release 8 -Xlint:all. Compilation succeeded; javac emitted only the toolchain's obsolete source/target 8 option warnings.
- Executed all 15 test methods using a temporary minimal JUnit-4-compatible annotation/assertion harness because a Gradle executable and local JUnit jar were unavailable: 15 passed, 0 failed. The temporary harness was not included in the patch; this was not a run of the project's JUnit/Gradle task.
- Ran git apply --check and git apply in a clean empty local Git worktree: both passed.
- Not run: Gradle unit-test task, Android/NDK/CMake build, APK assembly, GitHub Actions CI, live runtime download, actual archive hash calculation against downloaded bytes, RSA verification, install/rollback, or device test.

### Risks and next action

- Coordinator must approve/revise the candidate schema and confirm supported Java majors/architectures before production use.
- A separate decision is still required for manifest authentication, signing algorithm, key custody/rotation, signature representation, trusted release-sequence persistence, and replay/downgrade protection. The existing Mojo RSA trust and current feed remain untouched.
- Compatibility with installed runtimes is preserved by isolation: no existing flow or stored marker was changed; no production consumer reads this new parser yet.
- Next action: coordinator reviews the candidate schema and security boundaries, then issues a separate integration approval. Do not wire this parser into VoidRuntimeUpdateCoordinator until those decisions are explicit.

### Change state

- The review patch and README are committed only to docs/team/patches/agent-1/ on void-team-coordination.
- The two Java files exist as additions inside the patch only; they are not present in void-launcher.
- No production source changes, no runtime downloads, no APK/build outputs, and no release changes were made.


---

## Round 2 continuation — detached manifest authentication and release sequence

### Status and reviewed bases

- Status: **implementation patches published for coordinator review; not integrated into void-launcher.**
- Current source HEAD reviewed: e843656a37013b0ec4d011f7cd6658747a1db025.
- Coordination HEAD before this report update: a051ee31190a9b76e8c67a213dfd77644230eadc.
- Re-fetched void-launcher and confirmed VoidRuntimeManifest.java is absent. The active VoidRuntimeUpdateCoordinator, VoidRuntimeSignatureVerifier, VoidRuntimeManager, downloader and archive path policy were read again. The active updater still consumes the legacy line-oriented signature bundle and verifies archive bytes with the current cert.pem.
- app_void/build.gradle confirms testImplementation 'junit:junit:4.13.2'.
- Reviewed current Agent 2 and Agent 3 reports/patch notes. Their native graphics workstream is separate; no cross-agent API or source dependency is introduced.

### Published files on void-team-coordination

1. Retained parser patch: docs/team/patches/agent-1/VoidRuntimeManifest-v1.patch (SHA-256 recorded in the README).
2. New implementation patch: docs/team/patches/agent-1/0002-runtime-auth-and-sequence.patch.
   - GitHub blob SHA: df67222a8b562410539c531552294dd73aba4497.
   - Four new source/test files, 577 added lines:
     - app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestAuthenticator.java
     - app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeReleaseSequencePolicy.java
     - app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestSecurityTest.java
     - app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeReleaseSequencePolicyTest.java
3. Updated docs/team/patches/agent-1/README.md with envelope format, trust semantics, sequence semantics, migration proposal, patch order and validation caveats.

No other agent path was edited. No source file was committed to void-launcher.

### Signature envelope and authentication behavior

Schema v1 uses the one fixed algorithm SHA256withRSA. The detached ASCII envelope is exactly four LF-separated lines, with no CR and no trailing newline:

    VOID-MANIFEST-SIGNATURE-V1
    <keyId>
    SHA256withRSA
    <canonical-base64-signature>

The implementation:
- verifies the exact raw manifest byte array; it does not parse/reserialize before verification;
- limits manifest bytes to 64 KiB and envelope bytes to 2 KiB;
- validates the key ID grammar and canonical Base64;
- rejects unknown IDs, unsupported algorithms, malformed line counts, CR/NUL/non-ASCII, malformed or non-canonical Base64, empty/wrong-length signatures, non-RSA keys, and RSA moduli outside 2048–4096 bits;
- resolves public keys only through the injected TrustedKeyResolver; no default key or legacy-key fallback exists;
- parses the manifest only after successful RSA verification, then checks the expected Java major and architecture supplied by the caller;
- clones exposed byte arrays to avoid mutation of authenticated state.

No production key, private key, Mojo trust root, feed URL, or key registry was added.

### Release-sequence behavior

VoidRuntimeReleaseSequencePolicy keys state by Java major and architecture (java-<major>/<architecture>):
- absent state is zero;
- candidate values must be positive and strictly greater than current state;
- equal and lower sequences are rejected;
- prepare() is read-only and does not reserve/advance state;
- commit() delegates to an injected store operation that must atomically recheck the expected old value, serialize competing operations for the runtime key, run the complete artifact verification/staging/install callback, and persist the new sequence only after that callback returns normally;
- failed artifact verification/staging/install or failed persistence must leave the old sequence unchanged;
- a stale concurrent decision fails before its work callback runs.

The patch intentionally provides the persistence contract and tests, not an Android persistence implementation. The store contract is only as strong as its future implementation; the coordinator must review the lock/atomic-write semantics before integration.

### Validation actually performed in the continuation workspace

Environment:
- OpenJDK/Javac 21.0.12.1.
- gradle executable unavailable.
- Android SDK/NDK environment variables/toolchain unavailable.
- Project JUnit dependency confirmed as 4.13.2.

Tests:
- Nine release-sequence policy test methods compiled and executed against the actual policy source: 9 passed, 0 failed. Coverage includes first install, monotonic increase, duplicate/lower rejection, failed work with retry, failed persistence, stale decisions, concurrent duplicate commit, per-runtime scoping and invalid input.
- Fourteen signature-authentication test methods compiled and executed using ephemeral RSA/EC keys: 14 passed, 0 failed. In this local run, VoidRuntimeManifest was represented by a small parser-contract test double because the original parser implementation exists only inside the separate parser patch and was not materialized into this workspace. These 14 results validate the authenticator's envelope, exact-byte signature, key-resolution, RSA restrictions and rejection paths, but do not validate the real parser or full parser/authenticator integration.
- Combined harness output: tests: 23, passed: 23, failed: 0.
- The harness was a temporary minimal JUnit-4-compatible runner, not the project's Gradle/JUnit task.
- Javac command used:
  javac --release 8 -Xlint:all -d /tmp/void-agent1/out $(find /tmp/void-agent1/src /tmp/void-agent1/test -name '*.java')
- Runner command used:
  java -cp /tmp/void-agent1/out Runner git.artdeell.voidlauncher.runtime.VoidRuntimeManifestSecurityTest git.artdeell.voidlauncher.runtime.VoidRuntimeReleaseSequencePolicyTest
- Javac emitted only the standard JDK 21 warning that source/target 8 is obsolete.
- The locally generated equivalent of patch 0002 passed git apply --check, git apply, and git diff --check in a clean empty worktree. The published GitHub patch was separately checked for all four new-file hunk counts (all exact) and zero trailing-whitespace additions.
- This does not prove the complete two-patch series applies to the exact source tree. The original parser patch had its own earlier empty-worktree application evidence; no current Gradle task, Android build, APK, CI, live feed/archive, install transaction, persistent Android state, or device test was run.

### Compatibility, rollback and integration proposal

- No updater or existing runtime behavior changed. VoidRuntimeUpdateCoordinator, VoidRuntimeSignatureVerifier, cert.pem, feed URLs, archive downloader, VoidRuntimeManager, pojav_version, Java 8 packaging and existing runtime installs remain untouched.
- The legacy filename:base64-signature bundle is not treated as a v1 envelope. Future migration must explicitly choose a feed mode; a failed VOID signature must fail closed and must not trigger automatic legacy fallback.
- Existing legacy runtimes remain launchable because their installation and marker were not changed.
- Before production integration, coordinator approval is required for:
  1. VoidRuntimeUpdateCoordinator.java feed selection and calls to the authenticator/policy;
  2. a new VoidRuntimeTrustedKeys.java backed only by project-owner-approved public keys;
  3. a new VoidRuntimeReleaseSequenceStore.java implementing durable, serialized, atomic state persistence;
  4. a VOID feed contract/URL for raw manifest, detached signature and archives.
- The future coordinator path must authenticate raw metadata, verify observed archive size/SHA-256 for every required archive, and complete the existing staged install inside the sequence store's transactional callback before persisting the sequence. A crash after install but before sequence persistence may cause an idempotent reinstall; it must not allow a lower sequence to be committed after a higher one.
- Key rotation uses explicit key IDs and a coordinator-defined overlap set. Unknown IDs fail closed; retiring a key requires a reviewed trust-set update. No production trust set has been fabricated.

### Remaining validation and blockers

- Run the actual project Gradle unit-test task after applying both patches in a full checkout with Gradle available.
- Run the real parser's existing tests together with the new 14 authenticator tests; the parser/authenticator combined run remains unverified in this workspace.
- Run complete sequential application of parser patch then patch 0002 against a clean checkout of exact source HEAD e843656a37013b0ec4d011f7cd6658747a1db025.
- Implement and test the durable Android ReleaseStateStore only after approval of the protected updater/persistence integration boundary.
- Obtain approved VOID public-key material and feed protocol before any production activation.
- Android/NDK build, APK, live archive verification, installation/recovery and device compatibility remain untested.

### Independence and handoff

- No code was transferred to void-launcher; no application-branch commit was created.
- Independence percentage remains unchanged because the patches are unintegrated and the production trust/persistence/feed path is not active.
- Agent 2 has published a provider contract/test patch, but not a verified real backend or an accepted GLFW adapter. Agent 3's current report explicitly does not accept the proposed adapter ABI and has not completed clean-base application/NDK validation.
- Next action: coordinator reviews the two-patch Java Runtime series and separately authorizes any protected updater/trust/persistence integration.