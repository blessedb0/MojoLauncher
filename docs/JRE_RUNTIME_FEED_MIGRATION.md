# Java runtime feed migration map

Updated: 2026-12-26  
Branch: `void-launcher`  
Initial source-audit revision: `9951df2db7655857da7ceaf9e4098e4a5ef56557`; current implementation update: `7f79e28c0f9c3a01f301807c2ac5794e9a16d497`

## Scope

This document maps the app-managed Java 17/21/25 runtime update path. It is separate from the Java 8 archive packaged by Gradle. The original protocol/source inventory remains valid; the implementation has since been migrated into VOID-owned classes, but the feed, certificate and binaries have not been migrated.

## Runtime updater call chain

- `git.artdeell.voidlauncher.runtime.VoidRuntimeUpdateCoordinator` owns runtime selection, update orchestration and the current feed endpoint. Its `updateRuntimeIfNeeded` method is called directly by `MoJsonDownloader`; the old `NewJREUtil` class was removed after a caller audit.
- `git.artdeell.voidlauncher.runtime.VoidRuntimeDownloader` is the runtime-specific HTTPS facade; it delegates byte transport to `git.artdeell.voidlauncher.net.VoidHttpDownloader`.
- `git.artdeell.voidlauncher.runtime.VoidRuntimeSignatureVerifier` parses the signature bundle and verifies archive bytes.
- `git.artdeell.voidlauncher.runtime.VoidRuntimeManager` extracts, prepares, installs and removes runtimes. The old `MultiRTUtils` facade and unused `multirt.Runtime` adapter were removed after a caller audit.
- `git.artdeell.voidlauncher.runtime.VoidRuntimeDescriptor` represents installed runtime metadata.
- `app_void/src/main/assets/cert.pem` still contains the X.509 certificate whose public key is used for archive verification. The old `SignatureCheckUtil` facade was removed; the coordinator calls `VoidRuntimeSignatureVerifier` directly.

## Current feed protocol

The current base URL in `VoidRuntimeUpdateCoordinator.LEGACY_RUNTIME_FEED` is:

`https://mojolauncher.github.io/jre-download/`

The updater does not retrieve a simple version number. For each internal runtime, it requests:

`<base>/<runtime-path>/version`

Current runtime entries are:

| Runtime | Installed name | Feed path |
|---|---|---|
| Java 17 | `Internal-17` | `components/jre-new` |
| Java 21 | `Internal-21` | `components/jre-21` |
| Java 25 | `Internal-25` | `components/jre-25` |

The response is a newline-separated signature bundle. Each accepted line has the form:

`filename:base64-signature`

The decoder accepts only Base64-decoded signatures of 512 bytes (RSA-4096). The updater requires entries for both `universal.tar.xz` and the current architecture's `bin-<arch>.tar.xz`. Supported architecture labels produced by `Architecture.archAsString` are `arm64`, `arm`, `x86_64` and `x86`.

The two archive files are downloaded separately and verified using `SHA256withRSA` against the public key loaded from the bundled `cert.pem`. The signature is checked over the archive bytes before extraction. The response string itself is used as the installed runtime's `pojav_version` marker.

After verification, `VoidRuntimeManager.installRuntimeNamedBinpack` extracts the universal and architecture-specific tar.xz archives, unpacks Java 8 `.pack` files where present, writes the marker, and refreshes runtime metadata. `postPrepare` performs additional runtime preparation.

## Update and failure behavior

- A successfully installed internal runtime is checked at most once per 72-hour interval, using its `last_check_time` marker.
- If the feed's version request fails and a runtime is already installed, the updater retains the installed runtime and continues.
- If the feed request fails and no internal runtime is installed, runtime selection fails with the missing-runtime state.
- Missing signature entries, invalid signatures or archive installation errors fail the update; they must not be treated as a successful update.
- The updater compares the downloaded signature-bundle text with the stored marker to decide whether to reinstall.
- The runtime updater does not define the Java 8 full-APK archive source. That separate artifact is downloaded by `app_void/build.gradle` from the MojoLauncher OpenJDK build release and has a pinned SHA-256.

## Signing-key ownership finding

The bundled `cert.pem` identifies its organization as **MojoLauncher**. `VoidRuntimeSignatureVerifier.readPublicKey()` extracts its public key and uses it directly for RSA signature verification; the current code does not perform certificate-chain or certificate-validity-period validation. The key is therefore part of the trust root for every runtime archive accepted by this updater.

Changing only `DOWNLOAD_URL` would not create an independent VOID runtime supply chain: VOID would still trust archives signed by the MojoLauncher key. Replacing the certificate without a corresponding VOID-controlled signing and release pipeline would break verification of the existing feed. Do not replace, regenerate, or remove this certificate as a cosmetic cleanup.

## Safe migration requirements

Before changing the feed or verifier:

1. Establish a reproducible build process for every supported runtime version and architecture, with source revisions, build options, archive layout and license notices recorded.
2. Create a VOID-controlled signing key and keep its private component outside the repository and build logs. The app should embed only the corresponding public certificate/key.
3. Define a versioned manifest format that binds runtime version, architecture, filenames, sizes and cryptographic digests/signatures. The manifest must itself be authenticated by the VOID trust root; archive signatures alone do not prevent replay of an older valid archive.
4. Design a compatibility transition. Existing installs may contain Mojo-signed runtime archives and stored `pojav_version` markers. Preserve the existing runtime if it is already valid, and define explicitly whether legacy-signed updates remain temporarily supported or users must install a new VOID-signed runtime.
5. Test interrupted downloads, corrupted manifests, missing architecture artifacts, invalid signatures, rollback/replay cases, storage exhaustion, failed extraction and recovery to the previously installed runtime.
6. Migrate the Java 8 packaged runtime separately; it has a different source, archive format and verification mechanism.

Do not point production clients at a guessed VOID URL, remove the old trust key, or replace the feed until the new pipeline and transition behavior are implemented and validated.

## Validation status

- Source inspection: completed for the files listed above.
- Runtime feed response and live archive bytes: not fetched or independently verified in this audit.
- Signing private key ownership and build reproducibility: not established.
- Android build and device tests: not run.
- Independence estimate: unchanged at 23%.

## Java 8 packaged runtime — separate provenance audit

The Java 8 payload used by the **full** Gradle flavor is independent of the Java 17/21/25 in-app updater above.

### Exact artifact currently consumed

- Repository: `MojoLauncher/android-openjdk-build-multiarch`, a public fork of `PojavLauncherTeam/android-openjdk-build-multiarch`; GitHub metadata identifies the upstream parent as `BoardwalkApp/boardwalk2-openjdk-build`.
- Build branch: `buildjre8`.
- Release: mutable tag `rolling`, asset `jre8-pojav.zip`.
- Current observed release asset SHA-256: `a97cf40dc2eb1e642c3b5188260d7c42908a8f603556cc52492bf29d03eab6b3`.
- Asset size at audit time: 29,105,721 bytes.
- The SHA-256 matches the value already pinned in `app_void/build.gradle`. This is an important integrity check: the build fails if the downloaded ZIP does not match that digest. The digest does not prove that the runtime is VOID-built or that the upstream build is reproducible.

### What the upstream workflow actually does

The upstream workflow builds four Android architectures (`aarch64`, `aarch32`, `x86_64`, `x86`) in separate matrix jobs, then combines their JRE archives into `jre8-pojav.zip`.

The build scripts show that:
- `clonejdk.sh` clones `openjdk/jdk8u` for 64-bit and x86 builds, and `openjdk/aarch32-port-jdk8u` for 32-bit ARM. These are shallow clones without an explicit commit SHA, so the source revision can move between workflow runs.
- Android-specific patches are stored in the fork's `patches/` directory. The build applies the general Android patch, branding patch and architecture-specific patch.
- The Android CI workflow runs on Ubuntu 24.04 and builds each architecture separately before repacking.
- `repackjre.sh` constructs a universal archive and four architecture-specific `bin-*.tar.xz` archives; it writes the GitHub workflow commit SHA into the resulting `version` file.
- The release job uploads the archive to the mutable `rolling` release only when the workflow runs in the MojoLauncher repository on branch `buildjre8`.
- The upstream workflow uses GitHub-hosted Actions and third-party actions. Its build scripts and patches are public and can be reviewed, but the current Gradle consumer downloads only the final ZIP.

### Important reproducibility and trust gaps

1. The consumer checksum pins one known ZIP, but the upstream build does not pin the OpenJDK source commit in `clonejdk.sh`. A future upstream workflow run can therefore build a different source revision.
2. The Gradle URL points to a mutable `rolling` release. The checksum protects this app build from silently accepting a changed asset, but an update requires a deliberate checksum review.
3. `buildjdk.sh` runs `git apply --reject ... || echo` for its patch series. Patch failures may be logged and the build continues; a reproducible VOID pipeline should fail immediately if a required patch does not apply cleanly.
4. The fork repository metadata reports no declared repository license. OpenJDK and every included/modified component retain their own licensing obligations; review the exact upstream files and notices before reusing scripts or patches.
5. The release ZIP's digest and filename do not provide a source-to-binary attestation. A VOID pipeline should publish the source commit, patch hashes, toolchain/NDK revisions, build options, archive manifest and final SHA-256 together.

### Recommended migration design

Do not copy the Mojo/Pojav repository wholesale into VOID. Instead, use the official OpenJDK source repositories and the existing Android build patches as an audit reference. Reconstruct the build pipeline in a VOID-owned repository or CI workflow, pin every OpenJDK commit and toolchain input, make patch application strict, and produce the same runtime directory layout expected by `components/jre`. Keep the existing known-good ZIP/checksum as the compatibility baseline until a VOID-built replacement has passed archive comparison, Java startup, Minecraft launch and all four ABI packaging checks.

This Java 8 build is a substantial independent deliverable. It is not safe to replace the existing Gradle URL with a new URL until the VOID build and migration checks pass.


## Implementation ownership update — 2026-12-25

The Java runtime updater's implementation has been separated from the old package entry points:

- Selection and update coordination: `VoidRuntimeUpdateCoordinator`.
- Runtime transport: `VoidRuntimeDownloader`, backed by the shared `VoidHttpDownloader`.
- Signature bundle decoding and RSA verification: `VoidRuntimeSignatureVerifier`.
- Archive extraction, staged installation and runtime metadata: `VoidRuntimeManager` and `VoidRuntimeDescriptor`.
- Old `NewJREUtil`, `SignatureCheckUtil` and `MultiRTUtils` entry points were removed on 2026-12-25 after auditing the full Java application and test source trees. `MoJsonDownloader` now calls `VoidRuntimeUpdateCoordinator.updateRuntimeIfNeeded` directly, while the coordinator uses `VoidRuntimeManager` and `VoidRuntimeSignatureVerifier` directly.

The common transport has HTTPS-only methods for runtime metadata and archives. Metadata is capped at 1 MiB, HTTPS redirects are checked, and archives are still signature-verified before extraction. Runtime installation occurs through the VOID manager's staging and rollback flow.

**The distribution trust boundary has not moved:** the feed URL remains `https://mojolauncher.github.io/jre-download/`; `cert.pem` remains the MojoLauncher certificate; Java 8's separately packaged artifact remains sourced from the MojoLauncher OpenJDK build release. Do not change the feed, embed a guessed key, or remove backward compatibility until VOID controls reproducible builds, signing-key custody, architecture packaging and a tested migration path.

Validation for the latest Java transport/integrity ownership work: GitHub Actions run `51857080829` passed `gradle :app_void:testFullDebugUnitTest` on commit `4fc4c15826d7bf3a15445548d35d0d67513c8e30`. No APK build, NDK/CMake build or Android device runtime test was performed.


## Legacy runtime facade removal — 2026-12-25

The deprecated `NewJREUtil`, `MultiRTUtils`, `multirt.Runtime` and `SignatureCheckUtil` classes have been deleted after an audit of all application Java source and test files found no external callers. `MoJsonDownloader` now calls `VoidRuntimeUpdateCoordinator.updateRuntimeIfNeeded` directly. The coordinator already uses `VoidRuntimeManager` and `VoidRuntimeSignatureVerifier` without the old entry points.

This removes the source-level Mojo compatibility APIs; it does **not** migrate the external runtime trust boundary. The Java 17/21/25 feed still points to `https://mojolauncher.github.io/jre-download/`, its RSA public key still comes from the bundled MojoLauncher certificate, and Java 8 in the full APK still comes from the MojoLauncher OpenJDK-build artifact. No feed, key or APK packaging changes were made.

Validation of the runtime/progress facade removal batch: GitHub Actions run `51862322298` passed `gradle :app_void:testFullDebugUnitTest` on commit `36862e68d94fbe9a0ff2d2fdc9f1aed64e7b2c0f`. This was not an APK or Android device test.


## Shared transport hardening — 2026-12-26

Runtime archive downloads use `VoidRuntimeDownloader`, which delegates to `VoidHttpDownloader.downloadFileMonitoredHttps`. The common VOID transport now stages downloads in a temporary sibling file, checks the received byte count against HTTP Content-Length when supplied, synchronizes the completed file and publishes it only after all checks pass. This prevents an interrupted or truncated runtime archive transfer from replacing an existing destination.

Validation: GitHub Actions run `51874547414` passed `gradle :app_void:testFullDebugUnitTest` on commit `7f79e28c0f9c3a01f301807c2ac5794e9a16d497`. The runtime feed URL and MojoLauncher certificate remain unchanged; no runtime trust-root migration or device test is claimed.
