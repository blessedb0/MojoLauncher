# VOID Independence Status

Updated: 2026-12-26

## Current estimate: 34%

This is an engineering estimate, not a GitHub metric or a legal certification. It measures how much of the product's implementation and delivery chain is demonstrably controlled and maintained by VOID, not how different the interface looks.

The repository metadata currently reports `fork: false`. That means GitHub does not classify this repository as a fork in its repository metadata. It does **not** mean the source code has become independent: the project README correctly continues to disclose its MojoLauncher/PojavLauncher origins and adapted components.

## Score breakdown

| Area | Estimated completion | Evidence / remaining work |
|---|---:|---|
| Product identity and UI | 88% | Both launcher orientations use VOID-owned layouts, monochrome design tokens and a custom sidebar. Home/store, settings, auth and instance-management screens now live in VOID packages. The account and instance spinners have VOID-owned implementations and updated XML references; custom buttons preserve explicit screen styling. Remaining legacy assets, secondary dialogs and control screens still need a complete audit. F3 was confirmed normal by the user and remains untouched. |
| Java application layer | 66% | VOID owns the navigation/preferences layer, home/store/auth screens, auth/account model and login services, instance editor/profile UI, instance adapters/content manager, modloader installation screens, and account/instance widgets. Authentication uses a direct `VoidAuthenticationHost`; home launch calls the coordinator directly; instance-profile refresh now follows view/fragment lifecycle rather than a global event listener. Static account/instance persistence, `LauncherActivity`, `GameActivity`/`GameRunner`, renderer and many platform integrations still depend on legacy Mojo packages and APIs. The instance editor now receives control-layout selection through Fragment Result; the old file-selector class remains a compatibility facade. |
| Android package identity | 10% | Manifest uses `VoidApplication`, but namespace, application ID, provider authorities and many source packages remain legacy identifiers. |
| Native layer | 9% | A VOID-owned EGL/Vulkan provider, loader backend and lease adapter are now wired into the GLFW Android loader through a guarded CMake integration. Host tests and pinned-source patch application pass; Android NDK/APK validation is still blocked before CMake by the Mesa artifact step. GLFW and MojoExec remain Mojo-hosted submodules, and isolated/custom loader paths still use MojoExec. |
| Build and runtime supply chain | 6% | Java 8, CacioCavallo, CacioCavallo17, OpenAL, LTW and Mesa still come from Mojo-hosted sources or Actions artifacts; the two portrait layout-dimension artifacts have been removed and their landscape resources are now VOID-owned. |
| Licensing and provenance | 45% | Initial inventory and migration criteria are documented; several artifacts still lack verified license/provenance and need legal review. |
| Verification and release process | 42% | Dedicated native provider/adapter host tests, GLFW patch-application checks and Java unit tests pass, including run 51904553289 after the direct authentication/launch contract refactor. A consolidated Android/NDK build and physical-device regression remain outstanding because CI has not completed the integrated Mesa/Android pipeline. |

Historical subsections below retain the estimate recorded at the time of each audit; when they differ, this top-level status and the latest handoff are authoritative.\n\nThe overall estimate is rounded to **34%** because the largest technical areas (native runtime, app package identity and external build dependencies) remain inherited. UI progress alone must not dominate the independence score.

## VOID UI, instance and authentication ownership — 2026-12-26

- Migrated authentication/account classes into `git.artdeell.voidlauncher.auth`: account model/store, auth type, background-login contract, Microsoft/Ely.by login implementations, login listener and OAuth token model. Updated the account spinner, launcher activity, game activity and game runner callers.
- Migrated authentication UI, instance editor/profile selector, instance adapters and per-instance content manager into VOID packages.
- Migrated the ten modloader installation-screen classes into `git.artdeell.voidlauncher.instances.install.ui`; the profile selector now opens the VOID-owned Fabric/Forge/OptiFine/Quilt/BTA/NeoForge variants.
- Replaced the generic account widget with `VoidAccountSpinner` and the version/profile widget with `VoidInstanceSpinner`; updated portrait and landscape XML references.
- The instance JSON format, account data paths, login protocol behavior and underlying Mojo utility dependencies were intentionally preserved. These moves establish VOID ownership boundaries but do not claim that every underlying service has been rewritten independently.
- Validation: `VOID Java Unit Tests` run [51903977246](https://github.com/blessedb0/VoidLauncher/actions/runs/51903977246) passed on commit `0eab97a7fef28f0cf591e2cb95d52bfa190cfe81`.
- No integrated APK/NDK build, physical-device test, benchmark or release was performed in this batch.

## Direct VOID authentication and launch contracts — 2026-12-26

- Added `VoidAuthenticationHost` and routed OAuth completion, local-account creation and auth-method selection directly through the launcher activity.
- Removed the login/account-refresh event-bus listeners from `VoidAccountSpinner`; it now exposes direct methods for authorization results, local account creation and account reload.
- The home Play action now calls `launchSelectedInstance()` directly through `VoidHomeHost`. The old `ExtraCore` launch listener remains only as a compatibility adapter for any legacy callers.
- Java unit-test workflow [51904396391](https://github.com/blessedb0/VoidLauncher/actions/runs/51904396391) passed the direct authentication contract; workflow [51904553289](https://github.com/blessedb0/VoidLauncher/actions/runs/51904553289) passed the direct launch-path refactor.
- No integrated APK/NDK build, physical-device regression, benchmark or release was performed.

## VOID file-selector result contract — 2026-12-26

- Added `VoidFileSelectorFragment` under the VOID files UI namespace.
- Migrated `VoidInstanceEditorFragment` from consuming `ExtraCore.FILE_SELECTOR` to the Fragment Result API.
- Kept the historical `FileSelectorFragment` class as a compatibility facade and dual-published the legacy event so un-migrated callers continue to work.
- Validation: Java workflow [51907237587](https://github.com/blessedb0/VoidLauncher/actions/runs/51907237587) passed `:app_void:testFullDebugUnitTest` on commit `ba29b4c4983765cba97ed6a17afde144827ed7d9`.
- No integrated APK/NDK build or device test was performed.

## VOID lifecycle-based instance refresh — 2026-12-26

- Removed `ExtraCore`/global refresh-listener coupling from `VoidInstanceSpinner`.
- Profile data reloads when the spinner attaches and when `VoidHomeFragment` resumes, so returning from the instance editor/install flow refreshes the visible list through Android lifecycle events.
- Java unit-test workflow [51904764089](https://github.com/blessedb0/VoidLauncher/actions/runs/51904764089) passed on commit `3b222e475328c60109f05b82cb45dc7366c8baa6`.
- No integrated APK/NDK build, physical-device regression, benchmark or release was performed.

## Confirmed remaining coupling

- Git submodules: `glfw` and `mojoexec` still use MojoLauncher URLs. `sdl` now points to `libsdl-org/SDL` at a pinned official revision with a VOID-maintained Android gamepad patch. `NoBlocklist` was removed from the tree and build graph.
- Gradle/CI artifacts: Java 8 runtime, CacioCavallo, CacioCavallo17, OpenAL, LTW and Mesa still resolve from MojoLauncher infrastructure. The two PojavLauncherTeam portrait SDP/SSP resource artifacts no longer resolve through Gradle; their landscape fallback dimensions are now local resources with the Intuit MIT notice preserved.
- Android identifiers: `namespace git.artdeell.mojo`, `applicationId git.artdeell.mjlaunch`, legacy Java package and provider authorities.
- Legacy game storage fallback: `/games/PojavLauncher`, which needs a safe data migration strategy.
- Runtime distribution implementation is owned by `VoidRuntimeUpdateCoordinator`, `VoidRuntimeDownloader` and `VoidRuntimeSignatureVerifier`; the old `NewJREUtil` and `SignatureCheckUtil` entry points were removed after the caller audit. The feed and signing certificate remain MojoLauncher-hosted.

## Completed separation work (not yet equivalent to full independence)

- VOID-specific application entry point is used by the manifest.
- Removed the obsolete `MojoApplication` compatibility bridge and corrected the executor reference to `VoidApplication`.
- Updated the application log tag to `Void Laucher`.
- Added native submodule revision guards to avoid silently applying reviewed integration assumptions to unexpected source revisions.
- Added provenance, Android identity, package visibility and dependency migration audits.
- Removed the non-essential NoBlocklist submodule and all known Gradle/settings/CMake references; normal Minecraft server blocklist behavior is restored.
- Made the native EGL swap-rate counter opt-in (`VOID_ENABLE_FPS_COUNTER=OFF` by default), avoiding its per-frame timing overhead in normal builds.
- Moved the optional big-core CPU-affinity control used by GLFW from MojoExec into the VOID-owned `libvoidruntime.so`; the existing user preference remains unchanged. This source migration has not yet passed a full build/device test.
- Migrated task-progress state and listener dispatch into `git.artdeell.voidlauncher.progress.VoidProgressManager`; the old `ProgressKeeper`, listener and downloader-wrapper compatibility classes were removed after migrating their final active consumer.
- Replaced stale `MojoApplication.sExecutorService` references across 24 Java source files with the existing `VoidApplication.sExecutorService`, restoring the executor call sites to the VOID application owner.

## VOID settings and launcher-surface ownership — 2026-12-26

- Moved the five settings fragments into `git.artdeell.voidlauncher.ui.preferences.screens`.
- Moved the custom seek-bar and part-file-cache preferences into `git.artdeell.voidlauncher.ui.preferences.widgets`; updated all six preference XML screens to instantiate the VOID classes.
- Moved the home and store fragments into `git.artdeell.voidlauncher.ui.home` and `git.artdeell.voidlauncher.store.ui`, updating the activity, layouts, local-login and profile-selection callers.
- Added `VoidHomeHost`; the home fragment now delegates launch and account-refresh actions to its host rather than calling `ExtraCore` itself. The activity retains the compatibility adapter while the broader event bus migration remains future work.
- Updated `MineButton` to preserve explicitly declared per-screen VOID backgrounds and text colors, using a dark monochrome default only when no screen-specific treatment exists.
- `VoidMiscPreferences` now uses the VOID permission-host contract instead of depending directly on `LauncherActivity`.
- Validation: GitHub Actions run 51901797249 passed ` :app_void:testFullDebugUnitTest` on commit `c15de4d4be9a2cc6c4bd39ae4afa89dbb556e93f`. This is Java unit-test/compile validation only; no integrated APK build, NDK build, physical-device test or release was performed.

## VOID provider and signed-runtime security integration — 2026-12-26

The Agent 2/3 native provider work has been adapted and connected to the existing Android GLFW build path:

- Added VOID-owned provider and loader-backend implementations plus the GLFW loader adapter and opaque per-acquisition leases under app_void/src/main/jni/voidruntime.
- The adapter keeps EGL app-namespace and Vulkan system-loader modes explicit, rejects unsupported isolated modes, and retains lease tombstones until adapter destruction so duplicate releases can be rejected safely.
- The Android GLFW integration now acquires/releases EGL and Vulkan through the VOID adapter. Explicit isolated EGL and custom Vulkan driver requests continue through the established MojoExec path; no silent fallback is introduced.
- The root CMake target compiles the provider/backend/adapter into libvoidruntime.so, links dl, and applies the guarded integration script only after the existing GLES patches.
- Added native host tests for provider/adapter lifecycle, pointer reuse with unique leases, duplicate release, fail-closed modes and concurrency. The CI patch-check script also initializes the pinned GLFW submodule, applies the existing GLES adaptation, runs the production CMake integration script and checks the resulting diff.

Agent 1's runtime-security primitives are also integrated:
- Added strict VOID runtime manifest parsing and detached RSA signature authentication.
- Added monotonic release-sequence policy and a persistent, atomic sequence store that commits only after the install callback succeeds.
- Reused the existing Apache Commons Codec dependency for Base64 on the app's minimum Android API level rather than relying on java.util.Base64.

Validation:
- GitHub Actions run 51898542659 completed successfully: native provider/adapter host tests and the GLFW integration script both passed, including git diff --check.
- GitHub Actions run 51897911136 completed successfully: gradle :app_void:testFullDebugUnitTest passed, including the manifest, authenticator, sequence policy/store and runtime-manager concurrency tests.
- Android build run 51898433950 stopped at the pre-existing Mesa artifact retrieval step before CMake/NDK configuration. Therefore the GLFW integration is host-validated and wired into CMake, but is not yet Android-compiled or device-tested.
- The active runtime updater has deliberately not switched to the new manifest path: VOID still needs its own published runtime feed, production signing key and artifact pipeline. The existing Mojo feed/certificate remain in use until that replacement is available.

The overall estimate moves from 29% to 30%. The native layer moves from 5% to 9%, the Java application layer from 46% to 48%, and verification from 35% to 38%. These are conservative source-and-host-validation estimates, not proof of a working Android APK. No release was created.

## Definition of 100%

Do not mark the project 100% independent until all of the following are true:

1. The app's own Java/Kotlin namespace, Android ID strategy and provider authorities are intentionally VOID-owned and migrated without data loss.
2. Native integrations are implemented and maintained by VOID, or are cleanly consumed as independent third-party upstreams with no Mojo-hosted code dependency.
3. Build and runtime artifacts are sourced from reproducible, documented and license-compliant pipelines controlled by VOID where appropriate.
4. No active build, runtime update, download, or required feature depends on MojoLauncher infrastructure.
5. All third-party notices and source/license obligations are satisfied; no unlicensed code is copied or relabeled.
6. A clean clone including submodules can build from scratch, and the resulting APK passes install/upgrade, login, instance, renderer, store, controls and Minecraft launch regression tests.
7. The repository's description, documentation and release notes accurately disclose project history and third-party origins.

See [the detailed external dependency inventory](EXTERNAL_DEPENDENCIES.md) for the full source and build supply-chain map.\n\n## Next highest-value engineering step

The Java-managed runtime implementation is now VOID-owned, but its active feed and signing trust root are still Mojo-hosted. The next high-value step is to build a reproducible VOID-controlled runtime distribution and signing pipeline, while separately rebuilding the packaged Java 8 artifact. In parallel, complete a clean Android/NDK build and device regression before counting source-only native migrations.


## Update after SDL and affinity migration (2026-12-25)

The SDL submodule now resolves to official `libsdl-org/SDL` at commit `c63845bd49c5a7667d1de0f6134f85ed1ccc8889`, not the MojoLauncher downstream. A small, reviewable VOID patch preserves Android physical-gamepad activation without disabling emulated touch controls during subsystem initialization. The SDL target no longer links directly to MojoExec.

The optional CPU-affinity control was also moved into the VOID-owned `libvoidruntime.so`; the existing preference is preserved and is not forced on. These source changes have not yet passed a full APK build or device regression test, so the percentage increase is modest and provisional.


## Detailed native dependency audit (2026-12-25)

The exact MojoExec API and GLFW fork history are now documented in:
- [MojoExec API map](MOJOEXEC_API_MAP.md)
- [GLFW migration analysis](GLFW_MIGRATION_ANALYSIS.md)

The pinned MojoExec Java binding declares seven native methods. Only the affinity control has been moved to VOID-owned code. Six JNI methods and the C ABI remain active: EGL preparation, display parameters, native library path, custom Vulkan driver configuration, QGL config path and Vulkan preload. The native library also provides Android linker namespace handling and custom Vulkan loader/driver isolation. It is therefore a functional runtime dependency, not just a branding artifact.

The GLFW submodule is a heavily adapted Android fork, not stock GLFW with a small Mojo patch. Its history includes Android surface/window lifecycle, input, gamepad, keyboard/IME, clipboard, Vulkan and EGL behavior. The current final commit adds the MojoExec affinity hook, but earlier commits carry required platform integration. A direct switch to upstream GLFW is unsafe until these changes are reconstructed and tested as a VOID-maintained patch series.

No additional code migration was made during this pass; changing the submodule or deleting MojoExec without a replacement would risk breaking game startup and renderers. The independence estimate remains 23% pending functional implementation and validation.


## Display metadata decoupled from MojoExec (2026-12-25; unvalidated)

The app-level display metadata path has been moved to the VOID-owned runtime bridge. `GameView` calls `VoidRuntimeBridge.setDisplayParams`; GLFW's Android synthetic monitor reads the values from a mutex-protected VOID native state object. This removes one Java-to-MojoExec setter call and one GLFW read dependency on MojoExec's render-spec struct. The forced-GLES state has moved to VOID process configuration. The remaining MojoExec EGL/Vulkan loader functions and native linker integrations are still active. The change has not yet passed a clean build or device test, so the overall independence estimate remains 23% pending validation.


## Additional native decoupling: GLES context specification (2026-12-25; unvalidated)

GLFW's Android window backend now receives forced GLES selection/version through VOID process configuration instead of MojoExec's render-spec structure. The ordering is confirmed in the Java caller: renderer environment setup runs before native renderer initialization. This removes the GLFW context-selection dependency on two MojoExec state fields and removes a CMake-time source rewrite inside the MojoExec submodule. The migration is source-level only; the 23% estimate is unchanged until integrated build and device validation.


## Native state migration update (2026-12-25; unvalidated)

The next implementation batch moved more MojoExec-owned state into VOID without removing the loader prematurely:

- Native-library path storage now lives in `void_runtime_paths.c`; `GameRenderer` calls `VoidRuntimeBridge.setNativeLibraryDir`, and MojoExec's namespace helper reads the VOID provider.
- The MojoExec render-spec struct/global is removed from the patched build. GLFW gets GLES selection from VOID environment and display metrics from VOID display state.
- The MojoExec target no longer compiles `affinity.c`; compatibility JNI setters forward to VOID display, path and affinity APIs.
- MojoExec remains for EGL/Vulkan loading, custom driver isolation, QGL config and preload operations.

No build or device test has run. Keep the independence estimate at **23%** until a clean build and renderer regression tests validate these changes.


## Vulkan configuration migration (2026-12-25; unvalidated)

The app-facing Vulkan configuration setters moved from MojoExec into `void_runtime_vulkan_config`. `GameRenderer` now calls the VOID bridge for custom driver library/search path and QGL config path. The patched MojoExec loader reads VOID-owned snapshots, while legacy JNI methods forward into the same provider. The private Vulkan loader SONAME is now `libvoidvulkan.so`.

The remaining app-facing MojoExec Java calls are EGL preparation and Vulkan preload; GLFW still calls the native EGL/Vulkan handle functions. The loader and linker-hook implementation itself is not yet independent. No build or device validation has run; keep the independence estimate at **23%**.


## Vulkan config state and release-safety update (2026-12-25; unvalidated)

Custom Vulkan driver configuration and QGL path are now stored in `void_runtime_vulkan_config`; `GameRenderer` calls the VOID bridge, and patched MojoExec loader code reads VOID snapshots. Only EGL preparation and Vulkan preload remain active MojoExec Java calls. The underlying loader remains third-party.

The Android workflow now has a `publish_release` boolean input that defaults to `false`. Building and uploading workflow artifacts no longer refreshes release metadata or creates a prerelease unless that input is explicitly enabled. No build or device test has run; independence remains **23%**.


## CI validation status — 2026-12-25

A build-only GitHub Actions run (`51836753091`) was started against code HEAD `d30f92e16fa6ca40a4f92084e1d1bb93aad963b6`. It stopped at the Mesa artifact download because the workflow attempted to fetch a prebuilt AAR from `MojoLauncher/mesa-unified2` and no `MESA_ACTIONS` token was configured. Compilation did not begin. This is a CI artifact-hosting dependency, not evidence that Mesa itself is Mojo-owned. No manual action is required from the user at this point: the planned migration is to build the required Mesa components from official source using a VOID-maintained Android NDK/Meson pipeline. Do not remove the existing artifact step until the replacement matches its ABI, libraries, SONAMEs and runtime behavior. See `MESA_VOID_MIGRATION.md`. No APK was produced and no release was created. Independence remains **23%** pending source migration, a clean build and Android tests.


## Distribution identity finding and loader separation (2026-12-25)

The developer reports an Uptodown submission rejection stating that the APK files matched an existing MojoLauncher app. The exact automated reason/report was not provided, so this is treated as a distribution-identity warning rather than proof of a specific matching algorithm. The current APK still has legacy Android identity values (`namespace git.artdeell.mojo`, `applicationId git.artdeell.mjlaunch`, and matching provider authorities), plus Mojo-specific native targets and packages. These are now high-priority identity and implementation migrations; do not attempt to bypass duplicate detection with superficial binary edits. Replace the app namespace/package identity deliberately, preserve required third-party notices, and document the impact on upgrades before changing the application ID.

Two additional source-level loader separations are now present but unvalidated: (1) the VOID GLES client handle is wired into both GLFW Android loader hooks, with MojoExec fallback only for isolated-namespace providers; (2) the system Vulkan preference bypasses MojoExec and uses GLFW's standard Android `libvulkan.so` loader, while custom Vulkan drivers retain the existing isolated namespace path. These do not change the 23% estimate until a clean Android build and device regression test pass.

## Java application ownership migration (2026-12-25; unit tests passed)

A concrete Java ownership migration was completed on `void-launcher`:

- Added `VoidProgressManager`, `VoidProgressListener` and `VoidTaskCountListener` under `git.artdeell.voidlauncher.progress`. Active task state, progress snapshots, listener dispatch, task counts and wait-until-idle behavior now live in VOID-owned code.
- Replaced the final `ProgressKeeper` call in `AccountSpinner` with `VoidProgressManager.waitUntilDone`; removed `ProgressKeeper`, `ProgressListener`, `TaskCountListener` and the unused legacy `DownloaderProgressWrapper` after a full app source/test caller audit.
- Updated 24 Java source files to use `VoidApplication.sExecutorService` rather than the removed `MojoApplication` class. This fixes the compile break left by the incomplete application-class migration without reintroducing a Mojo compatibility class.
- Added four focused `VoidProgressManagerTest` cases covering task lifecycle, late listener snapshots, task-count listener removal and wait-until-idle behavior.
- GitHub Actions run `51842956660` completed successfully on commit `9e267975c394f3cf9482f98d7ebd53de434aa06d`: `gradle :app_void:testFullDebugUnitTest` passed, including compilation of the app Java sources and unit-test sources.

The Java application layer estimate increases from 25% to 28%; the overall engineering estimate increases from 23% to 24%. This is a limited increase because most of the Java tree, Android identity, native runtime and external supply chain remain inherited. No APK assembly, renderer test or Android device test was run. The new CI workflow is test-only and does not publish releases.


## VOID-owned Java runtime subsystem migration — 2026-12-25

The runtime-management core has been migrated from the legacy package into git.artdeell.voidlauncher.runtime:

- VoidRuntimeManager owns runtime discovery, metadata parsing, Java-version selection, cache invalidation, install/removal, Java 8 pack conversion and archive extraction. `MultiRTUtils` and the unused `multirt.Runtime` adapter were removed after confirming no external source callers.
- VoidArchivePathPolicy validates runtime names, tar entry paths and symbolic-link targets against the canonical staging root. Paths that traverse outside the install directory are rejected.
- Runtime replacement now uses a sibling staging directory and backup. Extraction, Java 8 pack conversion, release metadata validation and final AWT compatibility preparation happen before activation. If preparation or activation fails, the previous runtime is preserved/restored rather than being replaced by a partially prepared directory.
- VoidRuntimeUpdateCoordinator owns the Java 17/21/25 runtime selection and update lifecycle; its public entry point is `updateRuntimeIfNeeded`, called directly by `MoJsonDownloader`. `NewJREUtil` was removed.
- VoidRuntimeSignatureVerifier owns the existing RSA/SHA-256 signature bundle decoding and verification. `SignatureCheckUtil` was removed after confirming there were no active callers.
- VoidRuntimeDownloader owns HTTPS runtime metadata/archive transport, timeout handling, bounded metadata responses, cancellation and progress reporting. The runtime coordinator no longer uses the old general-purpose DownloadUtils transport.
- Added unit tests for archive path traversal and symlink rejection, runtime metadata/selection/cache behavior, signed archive verification, malformed signature bundles, and rejection of insecure/non-HTTP runtime feed schemes.

Validation:
- 51844579434 — runtime manager/extraction migration passed.
- 51844943980 — update coordinator/signature verifier migration passed.
- 51845195273 — dedicated HTTPS runtime downloader migration passed.
- 51845432003 — final runtime pre-activation preparation/rollback correction passed.
- These workflows run gradle :app_void:testFullDebugUnitTest. They compile Java application/test sources and execute unit tests. They do not build an APK, run the CMake/NDK toolchain, or validate the launcher on an Android device.

The runtime implementation moved to VOID, but distribution is not yet independent: Java 17/21/25 archives still come from https://mojolauncher.github.io/jre-download/ and are verified against the existing MojoLauncher public certificate in cert.pem. The packaged Java 8 runtime also remains sourced from the MojoLauncher OpenJDK-build release. Do not count these feed/key/archive sources as migrated.

The Java application-layer estimate increases from 28% to 38%. The overall engineering estimate increases conservatively from 24% to 27%. This remains far below 80% overall: Android package identity, most UI/application code, MojoExec/GLFW, build artifacts, runtime distribution and device-level verification remain open.


## Runtime and progress consumer migration — 2026-12-25

The VOID-owned Java runtime and progress subsystems are now used directly by the launcher's active execution and UI paths, rather than only being available behind legacy adapters.

- GameRunner selects and validates runtimes through VoidRuntimeManager; JavaRunner starts the JVM from the VOID runtime descriptor and runtime root.
- AWTActivity selects runtimes for executable JAR files through the VOID manager.
- Tools uses VOID APIs for selected-runtime validation and imported runtime installation/preparation.
- The runtime list, instance editor and runtime spinner now use VoidRuntimeDescriptor and VoidRuntimeManager directly.
- The mod-store task UI, launcher progress layout and download progress wrapper now subscribe to or submit progress through VoidProgressManager and its VOID listener contracts.
- Legacy `MultiRTUtils`, `Runtime`, `NewJREUtil`, `SignatureCheckUtil`, `ProgressKeeper`, progress listener interfaces and `DownloaderProgressWrapper` were removed on 2026-12-25 after repository-wide Java/test call-site audits. The active runtime-management UI classes remain under their existing `multirt` package and use VOID runtime descriptors directly.
- Changed 13 Java consumers/adapters across runtime execution, runtime management UI, and task progress. The migration preserves existing runtime directory names and the <Default> selection behavior.

Validation:
- GitHub Actions run 51851008036, commit f683a66f9a695bd4d0a5c31f332977da218cd9e2, completed successfully.
- The exact task gradle :app_void:testFullDebugUnitTest completed with BUILD SUCCESSFUL; Java app sources and unit tests compiled and the unit tests passed.
- This was not an APK assembly, Android NDK/CMake build, or device test. Runtime launch, archive import on Android and store progress behavior still require device regression.

The Java application-layer estimate increases from 38% to **42%** because the runtime/progress implementations are now connected directly to more production call paths. The overall estimate increases conservatively from 27% to **28%**. This is not 40% overall and does not establish Uptodown acceptance. Android package identity, native execution/loading, inherited application packages, Mojo-hosted runtime artifacts and device-level validation remain substantial blockers.


## VOID network transport and file-integrity migration — 2026-12-25

The launcher now has a shared VOID-owned network layer in `git.artdeell.voidlauncher.net`:

- `VoidHttpDownloader` owns generic HTTP/HTTPS transfers, monitored downloads, cancellation, parent-directory creation, content-length queries, HTTP metadata reads and injector availability pings.
- Runtime-specific downloads delegate to this common layer through `VoidRuntimeDownloader`. Runtime metadata requires HTTPS, is bounded to 1 MiB, and runtime archives use the HTTPS-only monitored transfer path, including a final redirect-scheme check.
- `VoidDownloadFeedback` is now the only download progress callback contract. The nested `Tools.DownloaderFeedback` interface and old `DownloaderProgressWrapper` adapter were removed after all call sites migrated.
- `DownloadUtils` remains as a source-compatible facade for other legacy callers, but its core HTTP transport delegates to `VoidHttpDownloader`.
- `VoidFileIntegrity` now owns SHA-1 file verification and the existing five-attempt download/recheck policy. Its implementation uses Java security APIs directly and does not rely on the legacy `HashUtils` implementation.
- Runtime installer, modpack installer and Minecraft version/asset metadata download paths now call `VoidFileIntegrity` directly. `DownloadUtils.ensureSha1` remains as a deprecated compatibility facade that converts the VOID verification exception to the existing `VerificationException` type.

Tests cover local HTTP text/file downloads, progress callbacks, invalid/non-HTTP schemes, runtime HTTPS enforcement, SHA-1 known vectors, uppercase hex, malformed checksums, retry count, checksum success and the no-checksum compatibility rule.

Validation:
- GitHub Actions run **51857080829**, commit `4fc4c15826d7bf3a15445548d35d0d67513c8e30`, completed successfully.
- `gradle :app_void:testFullDebugUnitTest` reported `BUILD SUCCESSFUL`.
- This validates Java application/test compilation and unit tests only. It is not an APK assembly, Android NDK/CMake build, or device test.

The Java application-layer estimate increases from 42% to **45%**. The overall engineering estimate increases conservatively from 28% to **29%**. The runtime distribution source and signing trust root are still MojoLauncher-hosted, and the remainder of the native layer, Android identity and many Java packages are still inherited. Do not claim 40% overall or Uptodown acceptance.


## Pojav portrait SDP/SSP dependency removal — 2026-12-25

- Audited all 351 Java source files and 228 app XML resources for static `_Nsdp` / `_Nssp` references. The uses were limited to Android dimensions and text-size resources; no Java classes or runtime APIs from either artifact were used.
- Confirmed the four manifest-declared launcher activities use `sensorLandscape`.
- Inspected the exact pinned PojavLauncherTeam source commits. Their generated resource tables mark the `values/` set as the default fallback used in landscape: `_Nsdp = Ndp`, `_minusNsdp = -Ndp`, and `_Nssp = Nsp`. The responsive `values-sw...dp-port` resource sets apply only in portrait.
- Replaced both JitPack dependencies with the local resource table `app_void/src/main/res/values/void_scalable_dimensions.xml`, preserving the entire positive SDP, negative SDP and positive SSP fallback resource-key ranges. Existing XML and Java call sites remain unchanged, so the landscape values remain equivalent.
- Preserved the upstream Intuit MIT license notice in `app_void/src/main/assets/licenses/LICENSE-intuit-sdp-ssp`.
- Expanded the Java unit-test workflow path filters to include app Gradle changes, resources, manifest and license notices, so this type of change is validated by CI.
- Validation: GitHub Actions run **51859529480**, on commit `00342578464868e64fc7d767ed76f036712f292b`, completed successfully; `gradle :app_void:testFullDebugUnitTest` reported `BUILD SUCCESSFUL`. This validates Java compilation and Android resource processing used by the unit-test task. No APK assembly, CMake/NDK build or Android device test was performed.
- Overall independence estimate remains **29%**, Java application layer **45%** until the resource merge and Java compile validation complete; the larger inherited native/runtime/build dependencies dominate the remaining score.


## Legacy compatibility adapter removal — 2026-12-25

The final active progress consumer, `AccountSpinner`, now waits through `VoidProgressManager.waitUntilDone`. A full audit of the 351 application Java sources and 9 Java test sources found no remaining direct callers of the deprecated runtime/progress entry points.

Removed from the active source tree:
- `NewJREUtil`, `SignatureCheckUtil`, `MultiRTUtils` and its unused `multirt.Runtime` adapter.
- `ProgressKeeper`, `ProgressListener`, `TaskCountListener` and the unused `DownloaderProgressWrapper`.
- The deprecated nested `Tools.DownloaderFeedback` contract and the corresponding old `DownloadUtils.downloadFileMonitored` overload.

The active runtime UI classes (`MultiRTConfigDialog`, `RTRecyclerViewAdapter`, `RTSpinnerAdapter`) remain intact and use `VoidRuntimeDescriptor` / `VoidRuntimeManager` directly. The existing `DownloadUtils` class remains as a compatibility facade for unrelated cache/network call sites; the unused SHA-1 wrapper is still present pending a separate full audit of the legacy download pipeline.

The runtime updater's public entry point is now `VoidRuntimeUpdateCoordinator.updateRuntimeIfNeeded`, called directly by `MoJsonDownloader`.

The overall estimate remains **29%**, and the Java application-layer estimate is now **46%** after the runtime/progress compatibility adapters were removed and their direct callers were migrated. This reduces legacy API surface but does not replace the still-inherited native, application and distribution systems.


## Transactional download publishing and truncated-response detection — 2026-12-26

The VOID-owned `VoidHttpDownloader` now writes file transfers to temporary sibling files and publishes them only after the transfer completes. The destination is never opened for truncation before the network response has been accepted.

- Generic file downloads and monitored downloads use a temporary file in the destination directory.
- The temporary file is flushed and synchronized before publication.
- Publication uses a same-directory rename; if replacement is not supported, the implementation preserves the previous destination in a backup and restores it if publishing fails.
- HTTP Content-Length is checked against the number of bytes actually received for generic transfers, bounded HTTPS metadata and monitored downloads. Truncated responses fail before publication.
- Temporary files are cleaned after failures; an existing valid runtime/archive remains untouched.
- Tests cover HTTP error responses, truncated responses, monitored transfer failure, destination preservation and temporary-file cleanup.

Validation:
- GitHub Actions run **51874547414**, commit `7f79e28c0f9c3a01f301807c2ac5794e9a16d497`, completed successfully.
- `gradle :app_void:testFullDebugUnitTest` reported `BUILD SUCCESSFUL`.
- This validates Java compilation and unit tests only. It is not an APK assembly, Android NDK/CMake build, or device test.

This reliability improvement does not materially change the independence score: it strengthens an already VOID-owned subsystem. The overall estimate remains **29%**; the Java application-layer estimate is now **46%**, reflecting the removal of unused legacy runtime/progress compatibility APIs after a full caller audit. The build/runtime supply-chain subscore is **6%** after removing the two PojavLauncherTeam dimension artifacts. Large native, Android identity and runtime distribution dependencies remain.


## VOID visual identity and Java ownership batch — 2026-12-26

The launcher presentation and shared settings layer received a coordinated ownership pass on `void-launcher`:

- Renamed both orientation variants of `activity_mojo_ui.xml` to `activity_void_launcher.xml` and updated the activity resource reference.
- Standardized shared monochrome surface, outline, muted-text and ripple tokens; refined the launcher wordmark and landscape subtitle.
- Added a selected/ripple navigation selector, accessibility descriptions and consistent icon/label selection styling.
- Extracted `VoidNavigationController` and `VoidPreferenceListDecorator` into the VOID namespace.
- Moved the shared settings base to `VoidPreferenceFragment`, introduced `VoidPreferenceHost`, and moved the back preference to `VoidBackButtonPreference`.
- Migrated all five settings child fragments and all six preference XML screens. The back action now calls the VOID host contract rather than publishing the legacy Mojo ExtraCore back event.
- The account spinner's transparent background was explicitly preserved; it is not part of the sidebar ripple treatment.

Validation:
- UI/resource/navigation batch: runs **51899331643**, **51899454803** and **51899486028** completed successfully.
- Preference-host migration: run **51899883131** completed successfully.
- Back-action migration: run **51900111778** completed successfully after removing a stale listener-cleanup reference.
- Run **51899734959** failed because the miscellaneous settings fragment still called the removed `getLauncherActivity()` helper. The fragment was migrated to `VoidPreferenceHost` and `requireActivity()`; run 51899883131 then passed.
- Run **51900021248** failed because one old `mBackPreferenceListener` cleanup reference remained after removing the listener. That reference was removed in commit `16fec7e77c98e2e285b942c876be083fa2a191a1`; run 51900111778 passed on the corrected commit.
- These workflows compile the application Java sources/resources and run unit tests. They are **not** a full APK assembly, native NDK build, emulator test or physical-device regression.

The engineering estimate moves from 30% to **31%**: product identity/UI from 80% to **82%**, and the Java application layer from 48% to **50%**. The score remains conservative because package identity, most Java business logic, native execution, runtime artifacts and the external build supply chain are still coupled to inherited components. No release was created.
