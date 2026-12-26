# Agent 1 — Runtime distribution report

- Agent: 1
- Assigned workstream: Java Runtime distribution, update, verification and supply-chain independence.
- Status: investigation batch complete; implementation design prepared, awaiting coordinator approval before source changes.
- `void-launcher` HEAD inspected: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`.
- `void-team-coordination` HEAD inspected: `fd7c29de6e4b642829598633bdd68ee19b24937a`.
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
