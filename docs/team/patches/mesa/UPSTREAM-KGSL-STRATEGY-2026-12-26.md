# VOID Mesa — upstream KGSL strategy review

Date: 2026-12-26  
Production branch: `void-launcher`  
Decision status: **preferred upstream direction identified; build and runtime validation still required**

## Executive finding

The earlier candidate `Vera-Firefly/Mesa26.3.2` adds a custom KGSL backend to **Gallium Freedreno**. That is not the current upstream Mesa direction.

The official Mesa 26.3.2 source mirror explicitly documents that the Freedreno Gallium driver does not support KGSL and recommends **Zink with Turnip** on KGSL systems. The associated upstream Mesa change states that Gallium KGSL support is no longer planned and points users to Zink instead.

This changes the preferred VOID strategy:

1. First build an upstream Mesa package using **Gallium Zink + Vulkan Freedreno/Turnip with KGSL**.
2. Preserve the current custom Gallium KGSL fork only as an experimental reference for the launcher's separate direct-Freedreno renderer.
3. Do not carry the generated custom KGSL patch into the default Mesa package unless there is a proven requirement that cannot be met by Zink/Turnip and the backend passes a full memory/coherency audit.

This approach reduces custom driver code and avoids adopting the candidate fork's unresolved Gallium KGSL cache/coherency issues. It does not prove Zink/Turnip will work with VOID's EGL integration or every target Adreno device; those remain test gates.

## Official source pin discovered

Google's Android Mesa mirror exposes the official Mesa release tag:

- Repository: `https://android.googlesource.com/platform/external/mesa3d`
- Tag: `upstream-mesa-26.3.2`
- Commit: `959338a325b2ef29977b68cd67fd34df39a97093`
- Annotated tag object: `836d3e166a4ca671463fb12fd4d1370e68032863`
- Mesa version: `26.3.2`

The tag commit is a Mesa version bump commit. The full commit and tag identity are recorded here so the build can be pinned and independently verified.

## Upstream evidence

The official Mesa 26.3.2 `meson.options` states:

> The freedreno gallium driver doesn't support KGSL. On those systems, zink with Turnip should be used instead.

The official Android build documentation provides an Android NDK example for building the Freedreno Vulkan driver with:

- `-Dvulkan-drivers=freedreno`
- `-Dfreedreno-kmds=kgsl`

The documentation's example disables EGL and Gallium because it is a Turnip-only example. VOID must adapt the configuration to include EGL and Gallium Zink; it must not copy that example unchanged.

An upstream Mesa change (commit `fc76edc3e4798a1b1d773b7683cebf72114b36e1`) changed the old comment that Gallium KGSL support was planned/in progress to the current statement that it is no longer planned, and directs KGSL users to Zink with Turnip.

References:
- Official source tag: `https://android.googlesource.com/platform/external/mesa3d/+/refs/tags/upstream-mesa-26.3.2`
- Official Meson options: `https://android.googlesource.com/platform/external/mesa3d/+/refs/tags/upstream-mesa-26.3.2/meson.options`
- Official Android build guide: `https://docs.mesa3d.org/android`
- Upstream policy/history change: `https://chromium.googlesource.com/external/gitlab.freedesktop.org/mesa/mesa/+/fc76edc3e4798a1b1d773b7683cebf72114b36e1%5E!/`

## Candidate VOID build configuration

The following is a **configuration hypothesis**, not a validated build command:

```text
-Dplatforms=android
-Dplatform-sdk-version=29
-Dandroid-stub=true
-Dandroid-libbacktrace=disabled
-Degl=enabled
-Dgallium-drivers=zink
-Dvulkan-drivers=freedreno
-Dfreedreno-kmds=kgsl
-Dglx=disabled
-Dllvm=disabled
```

Additional options must be selected after Meson setup confirms the dependency graph and target names. Do not assume that every option from the custom fork's recipe remains valid or necessary. In particular, do not enable Gallium `freedreno` for KGSL in the upstream build.

The expected packaging targets to verify (not assume) are:
- `libEGL_mesa.so`
- `libgallium_dri.so` containing Zink
- `libvulkan_freedreno.so` (Turnip KGSL)
- the correct Vulkan ICD manifest or the launcher-native loader contract, if required

AAR packaging must be based on actual ELF NEEDED/SONAME inspection and the app's native loader behavior, not on a copied ABI matrix.

## Compatibility implications for VOID's renderer selector

Current launcher source has a distinct `FreedrenoRenderSpec` that sets `MESA_LOADER_DRIVER_OVERRIDE=kgsl` and advertises itself on Adreno devices. That is a direct Gallium KGSL path.

An upstream Zink+Turnip AAR does **not** automatically provide this Gallium KGSL driver. If VOID adopts the upstream package as its default, the direct Freedreno renderer must remain unavailable or be handled by a separately validated custom backend. Do not let the renderer selector advertise an implementation that the AAR does not contain.

The Zink renderer already selects `MESA_LOADER_DRIVER_OVERRIDE=zink` and preloads Vulkan, so it is the natural route to validate first. Any selector change must be made as a separate, explicit app-code change with unit/build validation and Android device testing; it is not part of this research-only commit.

## Build and runtime acceptance gates

1. Fetch the official tag and verify commit/tag identities and clean source state.
2. Run Meson setup for each target ABI with the Zink+Turnip configuration; archive the full Meson configure log and `meson configure` output.
3. Compile all required ABIs in VOID-controlled CI with the pinned NDK/tool versions.
4. Inspect each shared object: ELF class/machine, SONAME, NEEDED, RPATH/RUNPATH, 16 KiB page alignment, exported entry points and hashes.
5. Confirm the Vulkan loader can discover and load `libvulkan_freedreno.so` from the launcher's actual runtime path. Verify whether the ICD JSON is required or whether MojoExec's built-in driver loader bypasses it.
6. Assemble AAR with all upstream licenses/notices and deterministic provenance.
7. Build APK and inspect packaged native libraries for collisions and ABI splits.
8. On real Adreno Android devices, validate EGL window creation, Turnip device creation, Zink GL context/version, Minecraft startup, shader compilation, framebuffer correctness, resource uploads/readbacks, suspend/resume and teardown.
9. Compare stability and performance against the currently working renderer; do not promise FPS gains without measurements.

## Decision record

- **Preferred default candidate:** official Mesa 26.3.2 + Zink + Turnip KGSL.
- **Experimental only:** `Vera-Firefly/Mesa26.3.2` custom Gallium KGSL backend.
- **Not approved:** switching the current AAR download, changing Gradle/workflow wiring, removing the direct Freedreno option, or shipping either candidate.
- **Reason:** upstream has a supported KGSL route through Turnip/Zink; the custom Gallium KGSL patch has unresolved cache/coherency issues and is not upstream-supported.

## VOID Vulkan loader contract verified against the pinned MojoExec submodule

The production branch pins the `mojoexec` submodule at `9ec4b836e93900135bad823eaac16ebc81cf6b98`. Its `vulkan_loader.c` implements a direct-library override:

- it receives a Vulkan driver library basename and optional isolated search path;
- creates an isolated Android linker namespace only when a custom search path is supplied;
- opens the configured driver library directly with `linker_ns_dlopen()`;
- installs the linker hook and obtains the hooked `libvulkan.so` handle;
- does not enumerate Vulkan ICD JSON manifests for this custom-driver path.

The app's `BuiltinDriver` expects `libvulkan_freedreno.so` in `Tools.NATIVE_LIB_DIR`; the built-in path returns the basename rather than a package directory. Therefore the official Zink+Turnip AAR must place `libvulkan_freedreno.so` in the exact native library directory visible to the primary MojoExec namespace. A Vulkan ICD JSON is not part of this specific built-in override contract, although it may still be useful for independent Vulkan-loader validation.

This removes one uncertainty from packaging, but does not prove the library can load: its ELF dependencies must also resolve in the primary namespace. Verify this with the final APK's native-library layout and device logs.


## Official-source build pipeline added

A candidate-only script now exists at `tools/build_mesa_android_upstream_abi.sh`. It pins both the official annotated tag object and peeled Mesa commit, verifies the checkout remote and clean state, checks NDK/Meson/Ninja/Python versions, reuses the 16 KiB-aligned cross-file generator, and configures Gallium Zink plus Turnip KGSL. It deliberately does not enable Gallium Freedreno.

The script checks for `libEGL_mesa.so`, `libgallium_dri.so`, and (arm64 only) `libvulkan_freedreno.so`, preserves Mesa license files, and writes a build-info manifest into each ABI tarball.

Validation: `bash -n` passed in the working container. The script has **not** been run against the Android NDK; Meson configure/build, AAR packaging, APK build, and device runtime validation remain pending. Its output library matrix is a minimum expected contract, not a completed transitive dependency audit.


## Automated candidate build and AAR assembly

Added a dedicated GitHub Actions workflow, `.github/workflows/mesa-upstream-candidate.yml`. It builds all four Android ABIs from the pinned official Mesa tag, stores one tarball per ABI, then assembles and structurally inspects a candidate AAR. The workflow is isolated from the production Android APK workflow and does not publish a release or change Gradle dependencies.

The upstream packager validates every ABI build manifest against `UPSTREAM-BUILD-LOCK.json`, checks safe archive members, preserves the full upstream license tree in a nested license bundle, packages the common EGL/Gallium/GLAPI libraries and the arm64 Turnip library, and records per-ABI archive hashes and build provenance.

The expected package now includes `libglapi.so` in every ABI, following the official Mesa Android packaging layout. This is a build-time packaging expectation; final ELF NEEDED relationships still need to be confirmed from the generated candidate.
