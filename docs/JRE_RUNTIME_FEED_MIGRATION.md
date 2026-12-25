# Java runtime feed migration map

Updated: 2026-12-25  
Branch: `void-launcher`  
Inspected code revision: `9951df2db7655857da7ceaf9e4098e4a5ef56557`

## Scope

This document maps the app-managed Java 17/21/25 runtime update path. It is separate from the Java 8 archive packaged by Gradle. It is a source audit only: no runtime source, URL, certificate, archive or build configuration was changed.

## Runtime updater call chain

- `app_void/src/main/java/git/artdeell/mojo/NewJREUtil.java` owns selection and update orchestration.
- `app_void/src/main/java/git/artdeell/mojo/utils/DownloadUtils.java` performs HTTP downloads.
- `app_void/src/main/java/git/artdeell/mojo/utils/SignatureCheckUtil.java` parses the signature bundle and verifies archive bytes.
- `app_void/src/main/java/git/artdeell/mojo/multirt/MultiRTUtils.java` extracts the archives and prepares the installed runtime.
- `app_void/src/main/java/git/artdeell/mojo/multirt/Runtime.java` represents the installed runtime metadata.
- `app_void/src/main/assets/cert.pem` contains the X.509 certificate whose public key is used for archive verification.

## Current feed protocol

The current base URL in `NewJREUtil.DOWNLOAD_URL` is:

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

After verification, `MultiRTUtils.installRuntimeNamedBinpack` extracts the universal and architecture-specific tar.xz archives, unpacks Java 8 `.pack` files where present, writes the marker, and refreshes runtime metadata. `postPrepare` performs additional runtime preparation.

## Update and failure behavior

- A successfully installed internal runtime is checked at most once per 72-hour interval, using its `last_check_time` marker.
- If the feed's version request fails and a runtime is already installed, the updater retains the installed runtime and continues.
- If the feed request fails and no internal runtime is installed, runtime selection fails with the missing-runtime state.
- Missing signature entries, invalid signatures or archive installation errors fail the update; they must not be treated as a successful update.
- The updater compares the downloaded signature-bundle text with the stored marker to decide whether to reinstall.
- The runtime updater does not define the Java 8 full-APK archive source. That separate artifact is downloaded by `app_void/build.gradle` from the MojoLauncher OpenJDK build release and has a pinned SHA-256.

## Signing-key ownership finding

The bundled `cert.pem` identifies its organization as **MojoLauncher**. `SignatureCheckUtil.create()` extracts its public key and uses it directly for RSA signature verification; the current code does not perform certificate-chain or certificate-validity-period validation. The key is therefore part of the trust root for every runtime archive accepted by this updater.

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
