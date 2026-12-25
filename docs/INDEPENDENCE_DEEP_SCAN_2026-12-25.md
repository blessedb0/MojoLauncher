# VOID independence deep scan — 2026-12-25

## Scope and method

Read the current recursive Git tree and inspected the main Gradle, manifest, CMake, runtime-updater, storage, dependency, provenance and independence documents on `void-launcher`.

Observed HEAD before this scan: `92d25fc5ad34a9aa7bdc5e32a3a0d0f5471c8ee6`.

The tree contains 741 tracked files. There are 323 paths containing legacy identity/origin terms (including source paths, not necessarily 323 distinct independent defects), and 316 Java files remain under `app_void/src/main/java/git/artdeell/mojo/`. This is a measurable migration backlog, not a reason to perform a blind global rename.

## Confirmed active Mojo coupling

### Native source dependencies

`.gitmodules` currently contains:
- `glfw` → `https://github.com/MojoLauncher/glfw`, pinned tree entry `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.
- `mojoexec` → `https://github.com/MojoLauncher/mojoexec`, pinned tree entry `9ec4b836e93900135bad823eaac16ebc81cf6b98`.
- `sdl` → official `https://github.com/libsdl-org/SDL`, pinned tree entry `c63845bd49c5a7667d1de0f6134f85ed1ccc8889`.

CMake still builds MojoExec, links it into `mojort`, edits its source during configure to export renderer settings, and uses its render-spec structure for GLES context behavior. The previous CPU-affinity migration is partial: CMake still includes `mojoexec.h` and the remaining MojoExec runtime is active. GLFW remains a MojoLauncher-hosted fork. SDL is the only one of these three currently moved to official upstream with a VOID patch.

### Gradle and runtime distribution

The current `app_void/build.gradle` still resolves:
- Java 8 archive from `MojoLauncher/android-openjdk-build-multiarch` rolling release, asset pattern `jre%d-pojav.zip`.
- CacioCavallo artifacts from MojoLauncher JitPack coordinates.
- OpenAL Android AAR from `com.github.MojoLauncher:alsoft-android-aar:f369161d5f`.
- Portrait SDP/SSP from PojavLauncherTeam coordinates (related ecosystem dependency, not itself a MojoLauncher-owned artifact).

The current runtime updater `NewJREUtil.java` still reads `https://mojolauncher.github.io/jre-download/`. This is an active runtime feed and cannot be changed safely without understanding its metadata, signatures, architecture-specific payloads and update protocol.

### Android identity and compatibility

- Gradle namespace remains `git.artdeell.mojo`.
- Application IDs remain `git.artdeell.mjlaunch` and debug variant `git.artdeell.mjlaunch.debug`.
- Storage provider authorities still use the old application ID.
- Java sources still declare/import `git.artdeell.mojo`.
- Manifest package-visibility queries still list several `git.mojo.*` companion packages. These may identify optional renderer/runtime companion apps; do not delete until their actual use and replacement IDs are mapped.
- `Tools.java` retains `URL_HOME = https://mojolauncher.ru`.
- `Tools.java` retains `/games/PojavLauncher` as a compatibility storage path. Do not rename this path until data migration and old-world discovery are designed and tested.

### CMake and native names

The native build still contains targets such as `mojort` and source paths/headers tied to MojoExec. It also modifies MojoExec source at configure time. This is deeper coupling than branding and should be treated as a primary replacement project, not cleaned by renaming a target.

## Legacy files and assets requiring call-site review

- `app_void/src/main/assets/mojo.png` remains in the tree.
- `app_void/src/main/assets/licenses/LICENSE-mojoexec` must remain while MojoExec code is distributed; license notices are not disposable branding.
- 316 Java source files remain in the legacy package directory.
- The README explicitly credits MojoLauncher and PojavLauncherTeam. Keep accurate attribution and project history; do not remove credits to create a false impression of clean-room authorship.

The asset `mojo.png` was observed in the tree but its references were not fully traced in this scan. Do not delete until resource/name lookups and runtime uses are searched.

## Stale or conflicting documentation to reconcile

Some existing documentation has historical entries for NoBlocklist even though the current independence status says it has been removed. Reconcile the old audit/provenance tables with the current tree so they distinguish removed historical dependencies from active dependencies. Do not re-add NoBlocklist.

The Android identity migration document still mentions a deprecated `MojoApplication` bridge while the current status records its removal. Verify and correct that stale note in a documentation-only pass.

## Safe migration order

1. **MojoExec contract map:** inventory every C API, JNI binding, symbol, struct field and caller across Java, CMake, GLFW and runtime. Design a VOID-owned API boundary before removing any source.
2. **GLFW provenance and patch extraction:** compare the pinned MojoLauncher fork to an official GLFW upstream revision; isolate Android-specific changes and determine whether they can be maintained as a small patch set against official GLFW.
3. **Runtime updater:** document feed schema, signatures, keys, architecture matrix, archive layout and version-selection behavior. Build a VOID-controlled feed only after reproducibility and legal provenance are proven.
4. **Runtime and Maven artifacts:** map exact source commits, licenses, checksums and transitive dependencies for OpenJDK, CacioCavallo and OpenAL. Replace hosting only when artifact bytes/ABI and notices are validated.
5. **Package migration:** move Java package and Android namespace in cohesive batches; update generated R imports, manifest names, authorities, JNI/reflection strings, tests and companion-app discovery. Preserve upgrade/data continuity.
6. **Storage migration:** keep legacy game directory discovery or provide a tested copy/migration path before changing it.
7. **Branding cleanup:** trace old logo, strings, URLs and log tags; remove only confirmed unused material, preserve legal notices and accurate attribution.

## Validation state

This scan is static source/document inspection only. No clean Android build or device regression test was run as part of this scan. Do not treat any of the above as newly validated runtime behavior. Do not claim FPS gains or 100% independence.

## Next session must begin by

- Re-read the current branch HEAD and this report.
- Inspect all MojoExec call sites and its public headers.
- Compare the GLFW fork against official upstream.
- Update this report with exact file-level findings before modifying the native layer.


## Follow-up implementation: VOID-owned display metadata (2026-12-25)

One small MojoExec coupling was migrated at the app/GLFW boundary:
- Java caller: `GameView.refreshSize()` now uses `VoidRuntimeBridge.setDisplayParams`.
- Native implementation: `void_runtime_display_jni.c` and mutex-protected state in `void_runtime_display.c`.
- GLFW Android monitor: CMake integration replaces the MojoExec render-spec include and display width/height/refresh reads with the VOID API; GLFW links to `voidruntime`.
- The original MojoExec setter and render-spec fields remain in the third-party submodule but are no longer called/read by this app path.

This is source-level decoupling, not full MojoExec replacement. EGL loading, Android linker namespace behavior, forced GLES state and custom Vulkan driver loading still require MojoExec. No build/device test was run; the migration is pending validation.


## Implementation update after the scan (2026-12-25; unvalidated)

The original scan above is a historical snapshot. Since it was written, the VOID branch added source-level migrations:

1. GLFW's Android window context selection now uses `VOID_FORCE_GLES_CONTEXT` / `VOID_GLES_VERSION`; it no longer includes MojoExec or reads the MojoExec render-spec fields.
2. A version-pinned MojoExec patch removes the render-spec structure/global and native-directory global from the built interface. The namespace helper consumes `void_runtime_get_native_library_dir()`; the active app setter is `VoidRuntimeBridge.setNativeLibraryDir()`. The old JNI setter remains only as a compatibility adapter.

The MojoExec target now links to `voidruntime` for compatibility adapters and excludes its original `affinity.c`; display and affinity JNI shims forward into VOID-owned modules. The remaining active MojoExec functions are EGL preparation, custom Vulkan driver configuration, QGL config path and Vulkan preload. Their implementation still depends on the third-party loader and has not been replaced.

No clean build or Android device test has run. These are unvalidated source migrations; the independence estimate remains 23%.


## Vulkan configuration ownership update (2026-12-25; unvalidated)

The app's custom Vulkan driver library/search path and QGL config path have moved into `void_runtime_vulkan_config`. The app configures them through `VoidRuntimeBridge`; patched `vulkan_loader.c` reads VOID-owned snapshots. Legacy MojoExec JNI setters now forward to VOID state. The private driver namespace and loader SONAME were changed to VOID-specific names. This does not replace the linkerhook, namespace creation or Vulkan loading implementation; those remain the next major independence targets. No build/device validation has been run, and the 23% estimate remains unchanged.


## Vulkan configuration ownership and release guard (2026-12-25; unvalidated)

The app's custom Vulkan driver and QGL config state moved to `void_runtime_vulkan_config`; patched `vulkan_loader.c` consumes VOID-owned snapshots and the active app uses `VoidRuntimeBridge`. The remaining MojoExec app calls are EGL preparation and Vulkan preload. The actual loader and namespace implementation remain third-party. The workflow's release publishing now requires explicit `publish_release=true`; default builds do not publish releases. No build/device validation has been run; the 23% estimate remains unchanged.


## CI attempt after native state migration (2026-12-25)

The build-only workflow run `51836753091` stopped before compilation at the Mesa artifact download because the repository secret `MESA_ACTIONS` was missing. This is an external CI configuration blocker; no compiler diagnostics were produced. The release gate was not enabled, so no release was published. Native patch validation remains pending.


## Follow-up: portrait SDP/SSP resource dependencies removed (2026-12-25)

The earlier scan correctly identified the two PojavLauncherTeam JitPack artifacts as active at that revision. They have since been removed after an exact reference and orientation audit. All four manifest-declared app activities use `sensorLandscape`; the dependency generators document their plain `values/` dimension definitions as the landscape fallback and their `values-sw...dp-port` directories as portrait-only. VOID now carries the equivalent fallback keys locally, with the Intuit MIT notice retained. See `docs/EXTERNAL_DEPENDENCIES.md` and `docs/THIRD_PARTY_PROVENANCE.md` for pinned upstream commits and details.
