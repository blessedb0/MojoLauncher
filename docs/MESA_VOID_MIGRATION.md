# VOID Mesa migration plan

Updated: 2026-12-25

## Ownership boundary

Mesa is an independent open-source graphics project; it is not MojoLauncher technology. VOID must keep Mesa where it is required. The dependency to remove is the current acquisition path for a prebuilt Mesa AAR from the MojoLauncher-hosted `mesa-unified2` GitHub Actions artifact.

The current Android workflow downloads artifact `mesa-aar` from repository `MojoLauncher/mesa-unified2`, branch `mojo/26.3`, into `app_void/libs`. The app's Gradle `fileTree(dir: 'libs', include: ['*.jar', '*.aar'])` consumes local AARs. The failed workflow asked for `MESA_ACTIONS` because the artifact download action requires a GitHub token. This is a hosting/access dependency, not evidence that Mesa itself belongs to MojoLauncher.

## Target state

- Build the required Mesa components from an official Mesa source revision using a VOID-maintained, reproducible Android build recipe.
- Store the selected source revision, patches, Meson options, NDK version, API level, ABI, tool versions, and output hashes in the repository.
- Package only the driver/library components actually required by the launcher's renderer integration.
- Keep Mesa license notices and upstream attribution.
- Remove the Mojo-hosted Mesa artifact download only after the VOID-built artifact has the expected ABI, library names, SONAMEs, and runtime behavior.

## Required investigation before implementation

1. Identify the exact contents of the existing `mesa-aar` artifact: AAR metadata, JNI ABIs, shared-library names, SONAMEs, dependencies, assets, and license notices. The artifact is not checked into this repository, and the former artifact repository is not publicly readable from the current GitHub connection; do not guess its contents.
2. Trace how the app selects and loads each Mesa library, including renderer names, Vulkan driver overrides, environment variables, and native-library search paths.
3. Identify the target GPU/driver families supported by the current integration. Do not assume that every Android device uses the same Mesa driver.
4. Select a compatible official Mesa revision and the minimal driver set. A generic upstream build is not automatically ABI- or behavior-compatible with the existing AAR.
5. Build separate Android ABI outputs as required by the app, then assemble a deterministic AAR with preserved licenses and metadata.
6. Validate APK packaging, library loading, EGL/Vulkan initialization, renderer fallback, and Minecraft startup on supported devices before switching CI.

## Official build approach

Mesa's current Android documentation describes out-of-tree builds using Meson and the Android NDK. It provides an Android cross-file workflow and requires selecting the relevant Gallium and/or Vulkan drivers. The exact options must be chosen only after the existing AAR and supported GPU targets are identified.

References:
- https://docs.mesa3d.org/android.html
- https://docs.mesa3d.org/meson.html
- https://docs.mesa3d.org/install.html

## Current status

- Source-level finding: the CI step `Get Mesa` is the only currently identified Mojo-hosted Mesa acquisition point in the Android workflow.
- Mesa itself is not being classified as Mojo-owned and must not be removed merely to eliminate branding.
- No token is required from the user for the investigation or for a future VOID-owned source build.
- No source-build workflow has been committed yet. The old artifact download must remain until a compatible replacement is built and validated; deleting it now would break the build.
- No APK build or device validation has been performed for this migration.
