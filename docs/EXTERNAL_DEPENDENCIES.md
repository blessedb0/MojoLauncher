# External dependency and supply-chain inventory

Updated: 2026-12-25

This file lists active third-party and upstream-hosted components observed in the current `void-launcher` source tree and build workflow. It is an engineering inventory, not a license opinion. Keep upstream names and required notices; independence does not mean removing attribution.

## Native source submodules

| Local path | Current upstream | Current role | Migration status |
|---|---|---|---|
| `glfw/` | `MojoLauncher/glfw` | Android GLFW platform/window integration | Mojo-hosted fork; not replaced |
| `mojoexec/` | `MojoLauncher/mojoexec` | Native execution/render specification bridge | Mojo-specific component; requires clean-room replacement or permission/license review |
| `sdl/` | `libsdl-org/SDL`, pinned upstream commit `c63845bd49c5a7667d1de0f6134f85ed1ccc8889` | SDL Android integration | Official upstream source plus a small VOID-maintained Android gamepad patch |

## Gradle and runtime artifacts

| Dependency | Current source in build | Why it matters |
|---|---|---|
| Java 8 runtime archive | `MojoLauncher/android-openjdk-build-multiarch`, rolling release asset `jre8-pojav.zip` | Full APK runtime payload; SHA-256 is pinned in Gradle |
| CacioCavallo `cacio-shared` | MojoLauncher JitPack coordinates | Java AWT compatibility |
| CacioCavallo `cacio-androidnw` | MojoLauncher JitPack coordinates | Android native window integration |
| CacioCavallo17 `cacio-tta` | MojoLauncher JitPack coordinates | Java 17+ compatibility path |
| OpenAL Android AAR | `MojoLauncher/alsoft-android-aar` | Audio native library |

| LTW AAR | Downloaded from `MojoLauncher/LTW` Actions artifact | Runtime renderer integration; CI patches one native branding string |
| Mesa AAR | Currently downloaded from `MojoLauncher/mesa-unified2` Actions artifact | Mesa renderer binaries; Mesa itself is independent open-source software, while this prebuilt artifact's hosting/build pipeline is Mojo-controlled |

## CI actions and services

The workflow also consumes third-party GitHub Actions for checkout, artifact download, Gradle/JDK setup, ccache, artifact upload and release publishing. These are not Mojo dependencies, but they are external supply-chain inputs and should be pinned to reviewed commit SHAs as a separate hardening task.

The store's Modrinth API smoke tests call `api.modrinth.com`. This is an intentional external service integration, not a Mojo dependency. It should remain documented as a service dependency unless VOID builds a compatible catalog backend.

## Local binary inventory

The current app-local library directory contains:

- `ExagearApacheCommons.jar`
- `exp4j-0.4.9-SNAPSHOT.jar`
- `gson-2.8.6.jar`
- `shaderc.aar`
- `spvc.aar`

Each binary needs a matching source/version/license record and checksum. A filename alone is insufficient provenance. Do not remove a binary until call sites and runtime loading paths have been traced.

## Migration priorities

1. **Highest:** Java runtime updater and packaged Java 8 artifact. Reproduce metadata, signature bundle format, architecture-specific archives, cryptographic verification and rollback behavior before changing its host. See [the detailed runtime feed and signing-key migration map](JRE_RUNTIME_FEED_MIGRATION.md) for the exact current protocol and trust boundary.
2. **High:** CacioCavallo and OpenAL. Identify exact source revisions, upstream license terms and build recipes; prefer direct upstream artifacts over a Mojo-hosted fork when API/ABI compatibility is proven.
3. **High:** LTW and Mesa. Record exact workflow run IDs, artifact digests, source commits, build options and license notices. Establish VOID-controlled reproducible builds before changing CI download sources.
4. **Medium:** GLFW and SDL. Separate VOID patches from upstream code and evaluate whether they can be rebased onto independent upstream releases without losing Android-specific behavior.
5. **Critical architectural work:** MojoExec. It is a Mojo-specific bridge; replace its contract with a VOID-owned interface only after mapping all JNI/native callers and preserving renderer/display behavior.
6. **Ongoing:** Pin third-party GitHub Actions to immutable commit SHAs and maintain an update policy.

## Rules

- Never replace an upstream URL with a guessed VOID URL.
- Never copy or redistribute code/artifacts without verified rights and required notices.
- Prefer independently maintained upstream projects where they provide the same functionality and are license-compatible.
- Record exact commit IDs, release asset URLs, SHA-256 hashes and build recipes.
- Validate a clean build and device behavior before declaring any dependency migrated.


## CI supply-chain hardening applied (2026-12-25)

The Android workflow now pins each GitHub Action to an immutable commit SHA rather than a movable major-version tag:

| Action | Pinned commit |
|---|---|
| `actions/checkout` v3 | `a37ce9120846195fa4ece8f58b268e6043cb2f26` |
| `dawidd6/action-download-artifact` v6 | `bf251b5aa9c2f7eeb574a96ee720e24f801b7c11` |
| `gradle/actions/setup-gradle` v4.4.3 | `48b5f213c81028ace310571dc5ec0fbbca0b2947` |
| `actions/setup-java` v3 | `e9fbacdec3bb3b6036605a3e6f7995d66773a8c6` |
| `jianmingyong/ccache-action` v1 | `c31f64380632d9caeed1385ac306c556c02325a8` |
| `actions/upload-artifact` v4 | `ea165f8d65b6e75b540449e92b4886f43607fa02` |
| `softprops/action-gh-release` v3.1.1 | `4b16ca36ffa01f3b44351ceb81325d21f48602d5` |

The workflow token permission was reduced from `actions: write` to `actions: read`; `contents: write` remains required for release publishing. The two Mojo artifact download steps no longer silently continue on failure: missing LTW/Mesa artifacts should fail the workflow at the acquisition stage rather than producing a confusing later build failure.

This hardens CI reproducibility and least privilege. It does **not** remove the Mojo-hosted LTW/Mesa artifacts or other upstream dependencies. Those remain migration work.


## Dependency removed from VOID (2026-12-25)

### NoBlocklist — removed

The `NoBlocklist` submodule was removed from the repository and build graph:

- Removed its Git submodule entry from `.gitmodules`.
- Removed `include ':NoBlocklist'` from `settings.gradle`.
- Removed the `projectJarDependency` packaging task from `app_void/build.gradle`.
- Removed the `NoBlocklist` gitlink from the repository tree.

The upstream component's stated purpose is to prevent Mojang's server blocklist from loading. VOID no longer packages this bypass component; Minecraft's normal server blocklist behavior is restored. This deliberately removes a non-essential inherited behavior rather than reimplementing it under a new name.

Verification performed against the branch tree: no `NoBlocklist` project inclusion, packaging reference, .gitmodules entry, or submodule gitlink remains. A full Gradle build and device test are still required to verify integration.


## SDL upstream migration\n\nThe SDL submodule now points to the official `libsdl-org/SDL` repository at commit `c63845bd49c5a7667d1de0f6134f85ed1ccc8889`. The one downstream Android controller behavior needed by VOID is preserved in `app_void/src/main/jni/patches/sdl-android-gamepad.patch` and applied by CMake. The SDL target no longer links directly to MojoExec. A clean build must confirm the patch application and JNI integration.\n\n## Removed component

`NoBlocklist` was removed from `void-launcher` on 2026-12-25. Its Gradle project inclusion, packaging task, `.gitmodules` entry, gitlink and stale CMake revision guard were removed. The launcher no longer packages the blocklist-bypass component, so Minecraft's normal server blocklist behavior applies. It is not an active dependency and should not be counted among remaining submodules.


## Mesa ownership clarification

Mesa is not MojoLauncher technology and must not be removed merely because the current prebuilt AAR is hosted by MojoLauncher. The coupling is the artifact source and its build pipeline. VOID's target is to build the required Mesa components from official Mesa source with a reproducible VOID-maintained Android NDK/Meson recipe. See [MESA_VOID_MIGRATION.md](MESA_VOID_MIGRATION.md). The old artifact download must remain until its contents, ABI, SONAMEs, dependencies and renderer behavior have been matched by a VOID-built replacement.

## Java AWT and audio artifact source audit (2026-12-25)

### CacioCavallo

The app currently downloads `cacio-shared` and `cacio-androidnw` from the MojoLauncher JitPack fork at commit `d0efb5aaba3616ee27d1174de0bef647e859bc99`. GitHub identifies that repository as a fork of `PojavLauncherTeam/caciocavallo`, under GPL-2.0.

The exact pinned commit changes the native library lookup string from `libpojavexec_awt.so` to `libmojoawt.so`. The fork history also contains functional Android integration changes (native window creation notification, loading AWT from `LD_LIBRARY_PATH`, BGR screen output, and removal of Android Java classes). Therefore, simply switching to an older upstream JAR or changing the library name would be unsafe. The app's AWT/JNI initialization and the required native library ABI must be mapped before a VOID-owned packaging fork or upstream rebase is attempted.

The Java 17+ `cacio-tta` artifact is downloaded from a separate MojoLauncher CacioCavallo17 fork. It also needs its own commit and source/license audit; do not assume it is interchangeable with the Java 8 modules.

### OpenAL Android packaging

The app consumes `com.github.MojoLauncher:alsoft-android-aar:f369161d5f`. The public packaging repository is not itself a fork according to GitHub metadata. Its `.gitmodules` points to official upstream projects:
- OpenAL Soft: `kcat/openal-soft`, pinned in the packaging repository at `dc7d7054a5b4f3bec1dc23a42fd616a0847af948`.
- Oboe: `google/oboe`, pinned at `b15f5e39c01a7ada306d959e5129620b145fb8b4`.

This suggests the Mojo coupling is primarily the Android AAR build/distribution wrapper, not a proprietary audio engine. The appropriate path is to reproduce or replace the wrapper using the same reviewed upstream source revisions, then compare exported JNI/native symbols, ABI coverage, Android audio backend selection and runtime audio behavior before changing the dependency coordinate. Preserve OpenAL Soft and Oboe attribution and their respective licenses.

### UI dimension libraries

The former `portrait-sdp` and `portrait-ssp` coordinates pointed to PojavLauncherTeam forks of the original Intuit `sdp` and `ssp` projects. Both forks are MIT-licensed (Intuit copyright) and their generated `values-sw...dp-port` dimension tables are portrait-specific. The artifacts were removed from Gradle on 2026-12-25 after auditing all app Java/XML references and confirming that all four manifest-declared activities use `sensorLandscape`. Their default landscape fallback values are now provided by `app_void/src/main/res/values/void_scalable_dimensions.xml`; the MIT notice remains in the app assets.

### Migration order

1. Map Cacio Java/native initialization and the AWT library ABI; then reproduce the exact compatible build before changing either Cacio artifact.
2. Rebuild the OpenAL Android AAR from the pinned official OpenAL Soft and Oboe commits, with reproducible Gradle/NDK inputs and ABI checks.
3. Search resource XML and generated references for every SDP/SSP dimension token; remove the portrait-only libraries only if the search and a clean build prove they are unused.


## VOID runtime implementation ownership migration (2026-12-25)

The Java runtime management implementation is now maintained in VOID-owned source:
- Runtime inventory, metadata, selection, install/remove and extraction are implemented by VoidRuntimeManager.
- Runtime archive path and symlink validation is implemented by VoidArchivePathPolicy.
- Java 17/21/25 selection/update orchestration is implemented by VoidRuntimeUpdateCoordinator.
- Existing signature bundle parsing and archive verification are implemented by VoidRuntimeSignatureVerifier.
- Runtime metadata/archive HTTPS transport is implemented by VoidRuntimeDownloader.
- Legacy classes remain only as adapters for source compatibility.

The distribution supply chain is not migrated yet:
- Java 17/21/25 feed and archive hosting remains mojolauncher.github.io/jre-download.
- Runtime archive signatures still use the public certificate in app_void/src/main/assets/cert.pem, which identifies MojoLauncher.
- The Java 8 runtime shipped in the full APK flavor is still downloaded from the MojoLauncher OpenJDK-build repository/release.
- No VOID-controlled JDK build pipeline, private signing key, signed manifest, release archive or rollback migration path has been established.

Do not treat the new VOID transport/verification implementation as ownership of the runtime binaries. Replacing the feed and trust root must be one coordinated migration after reproducible builds, key custody, architecture packaging, backward compatibility and Android runtime validation are in place.



## VOID-owned download and integrity implementation (2026-12-25)

The app's HTTP transfer mechanism is now implemented in `git.artdeell.voidlauncher.net.VoidHttpDownloader`, including generic transfers, monitored file transfers, cancellation, content-length queries and injector pings. Runtime-specific transport delegates to it through `VoidRuntimeDownloader`, which restricts runtime metadata and archive transfers to HTTPS and bounds metadata responses to 1 MiB.

The network implementation is separate from the upstream service/artifact sources. Java 17/21/25 runtime metadata and signed archives still come from `mojolauncher.github.io/jre-download`, and the embedded runtime certificate still identifies MojoLauncher. Java 8 in the full APK is still sourced from the MojoLauncher OpenJDK build release. A VOID HTTP implementation does not make those binary distributions or trust roots VOID-owned.

File SHA-1 verification and the existing five-attempt retry behavior are implemented by `VoidFileIntegrity`. The runtime/installer/modpack/version metadata consumers now use the VOID implementation directly. `DownloadUtils` remains as a compatibility facade for older call sites; new VOID code should depend on the `git.artdeell.voidlauncher.net` APIs and `VoidDownloadFeedback`.

The Java unit-test workflow was expanded to run for every change under `app_void/src/main/java/git/artdeell/voidlauncher/**` and `app_void/src/test/java/git/artdeell/voidlauncher/**`, preventing future network/integrity code from falling outside the test workflow's path filters.


## Portrait SDP/SSP dependency migration (2026-12-25)

The two PojavLauncherTeam JitPack artifacts were removed from `app_void/build.gradle` after auditing all 351 app Java source files and 228 app XML resources for their dimension keys. GitHub Actions run `51859529480` passed `gradle :app_void:testFullDebugUnitTest` on commit `00342578464868e64fc7d767ed76f036712f292b`.

The pinned forks contain generated XML dimension values, not Java runtime classes used by the launcher. Their Gradle generators document that the default `values/` resources are the landscape fallback (`_Nsdp = Ndp`, `_Nssp = Nsp`); the scaled `values-sw...dp-port` resources are portrait-only. All four activities declared in the VOID manifest use `sensorLandscape`.

VOID now provides the full landscape fallback key ranges locally in `app_void/src/main/res/values/void_scalable_dimensions.xml`:
- positive SDP values `_1sdp` through `_600sdp`;
- negative SDP values `_minus1sdp` through `_minus60sdp`;
- positive SSP values `_1ssp` through `_100ssp`.

This preserves the current resolved dp/sp values without changing existing XML or Java call sites. The upstream license is MIT, copyright Intuit Inc.; the complete notice is retained at `app_void/src/main/assets/licenses/LICENSE-intuit-sdp-ssp`. The original PojavLauncherTeam forks are recorded as historical provenance, not active Gradle dependencies.
