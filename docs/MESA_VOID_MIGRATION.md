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

- A VOID-maintained build pipeline now compiles official Mesa 26.3.2 from the pinned Android mirror revision. The recipe, source lock, glslang host build and packaging workflow are in this repository under `docs/team/patches/mesa/`.
- The fresh candidate build completed successfully for all four Android ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
- The pipeline assembled `void-mesa-upstream-26.3.2.aar` and its structural audit completed with no reported errors or missing required libraries.
- An independent ELF review confirmed the correct machine type and 16 KiB-compatible LOAD segment alignment (`p_align=0x4000`) for all nine packaged shared libraries. The observed DT_NEEDED entries resolve to Android platform libraries or the packaged `libgallium_dri.so`; no unexpected external shared dependency was found.
- Mesa and libdrm license notices are present in the AAR license bundle.
- Candidate artifact: GitHub Actions run [#51905413311](https://github.com/blessedb0/VoidLauncher/actions/runs/51905413311). AAR SHA-256: `1b784d0c5a0c6dd258062116b0bd413a7015efa3e912c5cf50ef3854a296479c`.
- This is a build and static-packaging milestone, not production approval. No APK has been rebuilt with this AAR, no Android device has loaded it, and no Minecraft session has been validated with it.
- The current in-app direct `FreedrenoRenderSpec` expects Gallium Freedreno KGSL, while this official package uses Gallium Zink plus Vulkan Turnip/KGSL. Do not select the legacy Freedreno spec for this package. Runtime integration must use a compatible Zink path and prove the custom Vulkan loader contract before production wiring changes.
- Keep the existing production Mesa acquisition step and renderer behavior unchanged until Android runtime validation is complete.

## Renderer integration traced in the app

The current Java renderer integration was inspected in the branch:

- `MesaRenderSpec.library()` expects the built-in library `libEGL_mesa.so`.
- The built-in Mesa renderer checks Android API 29+ and the presence of that library under `Tools.NATIVE_LIB_DIR`.
- Built-in Mesa exposes desktop Mesa, Zink and Freedreno renderer specs.
- Zink sets `MESA_LOADER_DRIVER_OVERRIDE=zink`, requests OpenGL 4.6 / GLSL 460, and preloads Vulkan.
- Freedreno sets `MESA_LOADER_DRIVER_OVERRIDE=kgsl`; its renderer is gated to Adreno devices and optionally configures sysmem / UBWC behavior.
- The external Mesa plugin is separate: it discovers a provider and resolves `libEGL_mesa.so` from that provider's library path.
- Legacy external Zink expects `libEGL_legacy.so`.
- The built-in Vulkan driver manager separately expects `libvulkan_freedreno.so` for its built-in Adreno driver. That library may be supplied by the Mesa package or another packaging layer; its exact origin still needs to be proven from the AAR contents and packaging outputs.

This confirms Mesa is an actual renderer dependency, not an ornamental or Mojo-only component. It also identifies the minimum names that must be accounted for during packaging. It does **not** yet establish the complete AAR contents or all transitive dependencies.

## Updated next actions

1. Inspect the exact current Mesa AAR from a known-good build/archive, if available, or reconstruct its expected payload from loader traces and source references.
2. Trace every reference to `libEGL_mesa.so`, `libEGL_legacy.so`, `libvulkan_freedreno.so`, and their dependencies through runtime loading and native library packaging.
3. Confirm supported target GPU families and ABIs; the in-tree Freedreno path is specifically Adreno/ KGSL, while Zink depends on a working Vulkan implementation.
4. Only then select the official Mesa driver set and build options. Do not build a random generic Mesa configuration and assume it replaces the existing AAR.


## VOID-owned candidate investigation — 2026-12-26

The Mesa investigation has progressed in the VOID repository under `docs/team/patches/mesa/`. This is research and candidate tooling only; it does not authorize changing the production renderer, Gradle dependency, or Android workflow.

### Candidate found

A public fork, `Vera-Firefly/Mesa26.3.2`, at source commit `5952a76beeecdf2d1f0c2b5b99af5733645f5a00`, provides a Mesa 26.3.2 Android build recipe and external CI artifacts for all four Android ABIs. Its KGSL Android patch is `361d3b693107cb54553a844984e1ac4241503def` and is marked `Generated-by: LLM`. It is not the official Mesa repository and has not been proven equivalent to the former Mojo-hosted artifact. Treat it as a candidate/reference only, not an approved upstream pin.

The inspected candidate configuration uses Android API 29, NDK `29.0.14206865`, Meson 1.10.2, Ninja 1.13.0, libdrm 2.4.133, Gallium `zink,virgl,freedreno,softpipe`, KGSL, and 16 KiB linker page alignment. The exact options and ABI differences are recorded in `docs/team/patches/mesa/SOURCE-CANDIDATE-2026-12-26.md` and `SOURCE-CANDIDATE-LOCK.json`.

### Candidate packaging matrix

The reference CI outputs contain:
- all four ABIs: `libEGL_mesa.so` and `libgallium_dri.so`;
- arm64-v8a: additionally `libvulkan_freedreno.so`;
- libdrm is statically linked in these outputs, with no dynamic `libdrm.so` dependency observed.

A deterministic AAR packager and structural ELF/AAR inspector are maintained in the Mesa workstream. The reference AAR is not an official VOID release and has not been validated by loading it in the app or on an Android device.

### KGSL review status

Static review found two concrete issues that block production approval:
1. Imported DMA-BUF CPU mappings need a complete CPU-access coherency lifecycle. The current Freedreno BO backend interface does not expose a matching CPU-fini hook, so a one-sided sync ioctl is not an acceptable patch.
2. The Gallium KGSL allocator does not translate `FD_BO_CACHED_COHERENT` into KGSL writeback/coherency flags.

The always-on timestamp source is corroborated as the 19.2 MHz RBBM timer (ALWAYSON group, countable 0), matching Turnip. A residual compatibility concern remains because Turnip masks upper 32 bits for older KGSL implementations, while the Gallium KGSL path returns the full value.

See `docs/team/patches/mesa/KGSL-CODE-REVIEW.md` for the full evidence and acceptance tests.

### Validation boundary

The workstream has 26 passing host tests across the AAR inspector, AAR packager and Android cross-file generator. Shell syntax checks passed. The packaging orchestrator was exercised with external CI libraries staged into test tarballs; this validates packaging, not a fresh VOID Mesa compilation.

The new per-ABI build script has not yet been run against a real Android NDK in a VOID-controlled build. No APK build, Android device runtime test, Minecraft startup test, or renderer stability test has been performed with this candidate.

### Production decision

Keep the existing Mesa acquisition step until a replacement is built and runtime-validated. Do not integrate the candidate KGSL patch, change renderer defaults, or remove the Mojo-hosted artifact download yet. The next engineering work is to resolve KGSL shared-memory/cache semantics, review or replace the generated KGSL patch, reproduce all ABI builds in VOID-controlled CI, and validate on real Adreno Android devices before modifying production build wiring.


## Upstream Mesa strategy refinement — 2026-12-26

A review of the official Mesa 26.3.2 source changed the preferred direction. The official `meson.options` explicitly states that Gallium Freedreno does not support KGSL and directs KGSL systems to Zink with Turnip. The upstream Mesa change that updated this guidance says Gallium KGSL support is no longer planned.

Official Mesa 26.3.2 source pin:
- Android mirror: `platform/external/mesa3d`
- Tag: `upstream-mesa-26.3.2`
- Commit: `959338a325b2ef29977b68cd67fd34df39a97093`
- Annotated tag object: `836d3e166a4ca671463fb12fd4d1370e68032863`

The official Android build guide demonstrates `-Dvulkan-drivers=freedreno -Dfreedreno-kmds=kgsl` for Turnip. VOID's build must adapt this to EGL + Gallium Zink; the official guide's Turnip-only example disables EGL and Gallium and must not be copied unchanged.

Preferred research path is now official Mesa + Zink + Turnip KGSL. The Vera-Firefly custom Gallium KGSL fork remains experimental only. The current in-app direct `FreedrenoRenderSpec` uses Gallium KGSL semantics and would not be supported by an upstream Zink+Turnip-only package; it must not be advertised as working unless a separate validated backend is included. No app renderer behavior has been changed.

See `docs/team/patches/mesa/UPSTREAM-KGSL-STRATEGY-2026-12-26.md` for source evidence, the candidate configuration, packaging expectations and acceptance gates.


### Built-in Vulkan loader contract

The production app pins MojoExec at `9ec4b836e93900135bad823eaac16ebc81cf6b98`. Its custom Vulkan override directly opens the configured library basename through an Android linker namespace and hooks the system `libvulkan.so`; it does not use an ICD JSON manifest for that override path. The built-in `BuiltinDriver` expects `libvulkan_freedreno.so` under `Tools.NATIVE_LIB_DIR`. The final AAR must therefore place Turnip there and include every non-platform ELF dependency needed by that namespace. See the Mesa upstream strategy document for the trace and validation gates.


## Fresh official Mesa candidate build — 2026-12-26

The first complete VOID-controlled build of the pinned official Mesa source has now succeeded. All four ABI build jobs and the AAR packaging/audit job passed in workflow run [#51905413311](https://github.com/blessedb0/VoidLauncher/actions/runs/51905413311).

Candidate artifact details:
- AAR: `void-mesa-upstream-26.3.2.aar`
- AAR size: 20,839,652 bytes
- AAR SHA-256: `1b784d0c5a0c6dd258062116b0bd413a7015efa3e912c5cf50ef3854a296479c`
- Actions artifact ID: `17895765824`
- Actions artifact ZIP SHA-256: `f8dfcd0d4c8ab3c1b61a1fb6c141146f788706d560c207e43c3f76712aab0011`
- Packaged shared libraries: 9 total; 3 for arm64-v8a and 2 for each remaining ABI.
- The arm64 artifact includes `libvulkan_freedreno.so`; non-arm64 artifacts do not.
- The AAR's embedded build metadata pins Mesa 26.3.2, NDK 29.0.14206865, Android API 29, Meson 1.10.2, Ninja 1.13.0, Python 3.12, libdrm 2.4.133 and host glslang 15.1.0 for Turnip.
- The preserved license bundle contains the upstream Mesa license tree and the libdrm MIT notice.

Static ELF review of the final AAR found all nine objects with the expected ABI machine, SONAME matching the packaged library name, no RPATH/RUNPATH, and 16 KiB LOAD segment alignment. Their DT_NEEDED entries are limited to Android platform libraries and the packaged internal `libgallium_dri.so`. The workflow's own AAR inspector reported zero errors, no missing required ABI and no missing required library.

The candidate's provenance deliberately records `runtime_validation: not_performed`. The AAR must remain a non-production candidate until its libraries are loaded on a supported Android device, EGL and Turnip initialize successfully through the VOID loader path, and Minecraft startup/rendering are tested.

### Zink/Turnip loader path traced in the current launcher source

A follow-up source trace confirmed how the candidate's arm64 Turnip library is selected:
- `GameActivity.onCreate()` calls `GameRenderer.overrideVulkanDriver()` when `PREF_ZINK_PREFER_SYSTEM_DRIVER` is false. The preference defaults to false in `LauncherPreferences`.
- `GameRenderer.overrideVulkanDriver()` asks `DriverManager` for the preferred driver. With no external driver preference, `BuiltinDriver` returns `libvulkan_freedreno.so` only when the device is Adreno and the file exists in `Tools.NATIVE_LIB_DIR`.
- `GameRenderer.maybeSetupRenderer()` sets the native library directory before renderer setup. `ZinkRenderSpec.setupRenderer()` then calls `MojoExec.preloadVulkan()` before loading `libEGL_mesa.so`.
- Therefore the candidate AAR's arm64 `libvulkan_freedreno.so` is in the expected built-in location for the existing Adreno/Zink path. If the user prefers the system Vulkan driver, the custom Turnip library is intentionally not selected.

This establishes a source-level loading path, not runtime proof. The next device test must confirm the AAR's JNI libraries are extracted into the expected native library directory, the built-in driver is selected, the custom Vulkan loader resolves Turnip and its namespace dependencies, EGL initializes Zink, and Minecraft renders. The legacy `FreedrenoRenderSpec` remains incompatible because it sets Gallium's `kgsl` override rather than Zink.
