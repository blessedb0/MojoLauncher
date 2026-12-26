# VOID Mesa — source audit and AAR pipeline

Status: **official Mesa 26.3.2 built by VOID for all four Android ABIs; candidate AAR and static audit passed; Android runtime validation and production approval remain pending**.

Repository: `blessedb0/VoidLauncher`  
Work branch: `void-launcher`  
Production branch: `void-launcher` (unchanged)

## Runtime contract

The current launcher source expects:
- `libEGL_mesa.so` for the built-in Mesa EGL entry point;
- `libgallium_dri.so` as a dependency of that EGL library;
- `libvulkan_freedreno.so` for the built-in Adreno Vulkan driver used by Zink (arm64-v8a in the verified candidate build);
- `MESA_LOADER_DRIVER_OVERRIDE=kgsl` for the direct Freedreno renderer;
- `MESA_LOADER_DRIVER_OVERRIDE=zink` plus Vulkan preload for Zink.

The original Mojo `mesa-aar` remains unavailable. A separate public Mesa 26.3.2 source fork now provides a strong candidate recipe and successful external CI outputs, but it is not proven identical to Mojo's `mojo/26.3` branch. See [SOURCE-CANDIDATE-2026-12-26.md](SOURCE-CANDIDATE-2026-12-26.md).

## Candidate ABI/library matrix

The independently built 26.3.2 reference artifacts contain this minimal set matching the inspected launcher contract:

| ABI | Required libraries |
|---|---|
| `armeabi-v7a` | `libEGL_mesa.so`, `libgallium_dri.so` |
| `arm64-v8a` | same, plus `libvulkan_freedreno.so` |
| `x86` | `libEGL_mesa.so`, `libgallium_dri.so` |
| `x86_64` | `libEGL_mesa.so`, `libgallium_dri.so` |

The source build statically links libdrm, so its resulting shared objects do not need a dynamic `libdrm.so`. It also produces `libGLESv1_CM.so`, `libGLESv2.so`, and a Vulkan ICD JSON on arm64; those are not included in the minimal reference AAR until their need and collision risk are checked against the launcher runtime. The public CopperLauncher wrapper's `libdrm.so` list is not treated as authoritative for this independently built payload.

## Tools delivered

- `tools/inspect_mesa_aar.py`: ZIP/ELF inspection, exact ABI-machine checks, SONAME/NEEDED/RPATH extraction, license inventory, duplicate/path checks, and required libraries per ABI through `--require-library-for ABI:NAME.so`.
- `tools/package_mesa_aar.py`: deterministic AAR assembly with an explicit per-ABI library matrix, ELF checks, license/provenance requirements, normalized ZIP entries, embedded build manifest, and a valid empty `classes.jar` for Gradle AAR structure.
- `tools/test_inspect_mesa_aar.py` and `tools/test_package_mesa_aar.py`: host regression suites.

Example packaging interface (only after the VOID source build has generated and audited the staged libraries):

```bash
python3 tools/package_mesa_aar.py out/mesa-stage out/mesa-void.aar \
  --abi armeabi-v7a --abi arm64-v8a --abi x86 --abi x86_64 \
  --library libEGL_mesa.so \
  --library libgallium_dri.so \
  --library-for arm64-v8a:libvulkan_freedreno.so \
  --license out/mesa-install/share/licenses/mesa/license.rst \
  --license out/mesa-install/share/licenses/mesa/libdrm-license.txt \
  --license out/mesa-install/share/licenses/mesa/licenses/MIT \
  --license out/mesa-install/share/licenses/mesa/licenses/Apache-2.0 \
  --license out/mesa-install/share/licenses/mesa/licenses/BSL-1.0 \
  --license out/mesa-install/share/licenses/mesa/licenses/GPL-1.0-or-later \
  --license out/mesa-install/share/licenses/mesa/licenses/GPL-2.0-only \
  --license out/mesa-install/share/licenses/mesa/licenses/SGI-B-2.0 \
  --license out/mesa-install/share/licenses/mesa/licenses/exceptions/Linux-Syscall-Note \
  --provenance out/mesa-build-provenance.json

python3 tools/inspect_mesa_aar.py out/mesa-void.aar \
  --require-abi armeabi-v7a --require-abi arm64-v8a --require-abi x86 --require-abi x86_64 \
  --require-library libEGL_mesa.so \
  --require-library libgallium_dri.so \
  --require-library-for arm64-v8a:libvulkan_freedreno.so \
  --json out/mesa-aar-audit.json
```

## Validation performed

- **21 host tests passed**: 9 inspector tests and 12 packager tests, using Python 3.13.5, GCC and GNU readelf.
- The tests cover malformed ELF, architecture mismatch, per-ABI requirements, ZIP path/duplicate handling, deterministic output, provenance/license metadata, symlink rejection, and a valid `classes.jar`.
- A reference AAR was assembled locally from the four ABI artifacts produced by the external Mesa 26.3.2 CI run, then inspected with the new per-ABI checks. It was structurally valid with no missing required libraries or ELF-machine errors.
- Reference AAR: 24,929,725 bytes; SHA-256 `531f98deb790c0a70b7578bf28fb97ddac0079a4f1d032e053319e94aee605c0`.
- The external source repository's CI compiled all four Android ABIs successfully. This is external CI evidence, **not a VOID build**.

## Remaining gates

The KGSL Android integration patch in the candidate source commit is marked `Generated-by: LLM`. Its preliminary review found unresolved imported-DMA-BUF CPU cache-coherency bracketing, ignored coherent-cache flags, a narrowed KGSL timestamp upper-bit compatibility concern, and an unimplemented profiling parameter. See [KGSL-CODE-REVIEW.md](KGSL-CODE-REVIEW.md). It compiles, but no Android device runtime validation was found. Resolve those items and reproduce the build under VOID-owned CI before requesting changes to protected Gradle/workflow files.

No production workflow, Gradle file, renderer selection, CMake file, or `void-launcher` source was changed in this batch.


## Candidate source-build orchestration

The patch directory now includes:
- `tools/requirements-mesa-build.txt`: pinned Meson/Ninja/Python build dependencies;
- `tools/android_cross.py`: VOID-owned NDK-to-Meson cross-file generator with 16 KiB linker alignment;
- `tools/build_mesa_android_abi_candidate.sh`: one-ABI candidate build, strict source/NDK/toolchain pin checks, static libdrm build, Mesa build and build-info manifest;
- `tools/package_mesa_aar_candidate.sh`: validates four ABI tarballs and their build-info manifests, rejects unsafe tar paths, assembles the AAR and runs the per-ABI inspector.

Candidate build invocation (one isolated source checkout per ABI job):

```bash
MESA_SOURCE_DIR=/path/to/pinned/Mesa26.3.2 \
ANDROID_NDK_HOME=/path/to/android-ndk-r29 \
ANDROID_ABI=arm64-v8a \
OUTPUT_DIR=/path/to/abi-artifacts \
tools/build_mesa_android_abi_candidate.sh
```

After all four ABI tarballs exist:

```bash
tools/package_mesa_aar_candidate.sh /path/to/abi-artifacts dist/void-mesa-26.3.2.aar
```

This pipeline is **candidate-only**. The build script was syntax-checked but not run against the Android NDK in this session. No GitHub Actions workflow or production Gradle file was changed.

## Latest host validation

- **26 tests passed**: 9 AAR inspector, 12 AAR packager, 5 Android cross-file tests.
- `bash -n` passed for both candidate shell scripts.
- The candidate packaging script completed end-to-end using the real external Mesa CI shared libraries staged into four test tarballs with locally generated build-info manifests. It validated the ABI-specific library matrix and generated a structurally valid reference AAR.
- Reference AAR with full provenance: 24,930,307 bytes; SHA-256 `2418ebfac3d95a8660c70549d5ac61afeaa6f1c5636134cbf14e0477442837a9`.
- The test tarballs were assembled for packaging validation; they are **not outputs of the new VOID candidate build script**.


## KGSL review refinement

A second static pass refined the timestamp finding: the KGSL ALWAYSON counter with countable 0 is the intended 19.2 MHz RBBM timer, matching Turnip's KGSL implementation and Mesa's shared tick conversion. The remaining concern is that Turnip masks upper 32 bits due to older KGSL returning garbage there, while Gallium currently returns the full value. A blind 32-bit mask is not approved because absolute timestamp wraparound must be considered.

The more concrete cache blockers are:
- imported DMA-BUF mappings need a complete CPU access START/END coherency bracket; the current Freedreno BO backend interface has no matching CPU-fini callback, so a one-sided ioctl is not a safe fix;
- Gallium KGSL allocations do not translate `FD_BO_CACHED_COHERENT` into KGSL writeback/coherency flags, unlike the explicit cache-mode handling in Turnip's KGSL allocation path.

KGSL exposes both L2 cache synchronization and GPU-object sync UAPI calls, but these are not automatically substitutes for DMA-BUF CPU access bracketing. The revised review records the exact distinction and the required tests. No production code changed.


## Further KGSL lifecycle audit

The common Freedreno BO layer flushes deferred submits and waits tracked GPU fences before invoking the backend CPU-prep hook for shared BOs. The candidate KGSL hook is still a no-op, so the remaining issue is specifically DMA-BUF CPU cache-access coherency, not an absence of all GPU-fence waiting.

The imported DMA-BUF path uses `MAP_SHARED`, while the Gallium transfer unmap path has no backend CPU-fini callback and `fd_bo_map()` retains persistent mappings. A complete fix needs a begin/end CPU-access contract that covers persistent and transfer mappings; a one-sided sync ioctl in `cpu_prep` is unsafe.

The native KGSL allocator also ignores `FD_BO_CACHED_COHERENT`. Shared/scanout BOs are allocated through DMA-HEAP or ION and imported with no KGSL cache flags, so their exporter cache policy must be treated separately. The detailed trace and required work are in `KGSL-CODE-REVIEW.md`.


## Preferred upstream route: Zink + Turnip KGSL

The official Mesa 26.3.2 source explicitly states that Gallium Freedreno does not support KGSL and recommends Zink with Turnip for KGSL systems. Upstream removed the previous expectation that Gallium KGSL support was planned. The VOID default candidate should therefore be official Mesa + Gallium Zink + Vulkan Freedreno/Turnip KGSL, not the custom Gallium KGSL fork.

Official source pin: `upstream-mesa-26.3.2`, commit `959338a325b2ef29977b68cd67fd34df39a97093`. The Android guide's Turnip example uses `-Dvulkan-drivers=freedreno -Dfreedreno-kmds=kgsl`; VOID must adapt it to EGL + Zink and validate the complete output. The exact strategy and gates are in [UPSTREAM-KGSL-STRATEGY-2026-12-26.md](UPSTREAM-KGSL-STRATEGY-2026-12-26.md).

The existing custom Gallium KGSL fork is retained only as an experimental reference. The launcher's direct Freedreno renderer uses Gallium KGSL semantics and must not be assumed compatible with an upstream Zink+Turnip-only AAR.


The launcher loader contract has now been traced to its pinned MojoExec submodule (`9ec4b836e93900135bad823eaac16ebc81cf6b98`): its custom Vulkan path directly opens the configured driver library by basename through an Android linker namespace and hooks the system `libvulkan.so`. The built-in Turnip library therefore belongs in `Tools.NATIVE_LIB_DIR`; an ICD JSON is not required by this custom override path. Transitive ELF dependencies and actual namespace loading still require APK/device validation. See the upstream strategy document.


## Official upstream build script

`tools/build_mesa_android_upstream_abi.sh` is the new candidate-only builder for official Mesa 26.3.2 Zink + Turnip/KGSL. It verifies the Google Android Mesa remote, annotated tag object and commit, clean source checkout, pinned NDK and build-tool versions, then creates one tarball per ABI with licenses and build provenance. It intentionally does not enable Gallium Freedreno on KGSL.

The script passed `bash -n` only. No real NDK build has been run, and its expected core library matrix still needs ELF dependency inspection and Android runtime validation. See `UPSTREAM-BUILD-LOCK.json`.


## Automated official Mesa candidate pipeline

A dedicated workflow at `.github/workflows/mesa-upstream-candidate.yml` builds each ABI from the pinned official source and assembles a candidate AAR without touching the production APK workflow. The new `tools/package_mesa_android_upstream_aar.sh` verifies source/toolchain/options in every ABI manifest, rejects unsafe tar members, preserves the complete Mesa license hierarchy, packages the EGL/Gallium/GLAPI libraries plus arm64 Turnip, and produces an ELF audit.

The workflow is triggered by changes to the candidate build files on `void-launcher` or manually with workflow_dispatch. It uploads candidate artifacts only; it does not publish a GitHub Release or replace the production Mesa download.


The upstream packaging wrapper's provenance contract was checked against the shared AAR packager. It now writes the required top-level `meson_options` field as an ABI-keyed map (and retains the explicit `meson_options_by_abi` map), avoiding loss of architecture-specific configuration. The build step now explicitly checks `libglapi.so` before producing the ABI tarball.


## Fresh VOID-owned official build — 2026-12-26

The dedicated official-upstream workflow completed successfully in all four ABI jobs and the AAR packaging/inspection job:

- Workflow: [#51905413311](https://github.com/blessedb0/VoidLauncher/actions/runs/51905413311)
- Source: official Android Mesa mirror, tag `upstream-mesa-26.3.2`, commit `959338a325b2ef29977b68cd67fd34df39a97093`.
- Toolchain: NDK `29.0.14206865`, Android API 29, Meson 1.10.2, Ninja 1.13.0, Python 3.12, host glslang 15.1.0 for arm64 Turnip.
- AAR: `void-mesa-upstream-26.3.2.aar`, 20,839,652 bytes; SHA-256 `1b784d0c5a0c6dd258062116b0bd413a7015efa3e912c5cf50ef3854a296479c`.
- AAR is available as Actions artifact `void-mesa-upstream-26.3.2-candidate` (artifact ID `17895765824`); its ZIP SHA-256 is `f8dfcd0d4c8ab3c1b61a1fb6c141146f788706d560c207e43c3f76712aab0011`.
- Library matrix: EGL + Gallium DRI on all four ABIs; Turnip Vulkan driver only on arm64-v8a.
- The workflow inspector reported no errors or missing required libraries. Independent ELF review confirmed the ABI machine and SONAME for all nine shared libraries, no RPATH/RUNPATH, only Android platform or packaged-internal DT_NEEDED entries, and 16 KiB LOAD alignment for every ELF segment.
- The AAR preserves Mesa's license hierarchy and the libdrm MIT notice.

This is not a production replacement yet. The AAR has not been loaded by the Android app or tested on a device. In particular, the current direct Freedreno renderer expects Gallium KGSL and must not be selected for this Zink + Turnip package. Keep the existing production AAR acquisition and renderer selection unchanged until Zink/Turnip initialization and Minecraft startup are validated on supported hardware.


## Existing launcher Zink/Turnip selection path

A source trace of `GameActivity`, `GameRenderer`, `MesaRenderSpec`, `DriverManager` and `BuiltinDriver` confirms the intended arm64 path: by default, `GameActivity` configures the built-in Vulkan driver; `BuiltinDriver` selects `libvulkan_freedreno.so` when the device is Adreno and the library exists in `Tools.NATIVE_LIB_DIR`; then the Zink renderer preloads Vulkan before loading Mesa EGL. The preference to use the system Vulkan driver defaults to false. This aligns with the candidate AAR's arm64 library placement.

This is source-level compatibility evidence only. Device validation must still prove the AAR extraction path, Adreno driver selection, custom Vulkan namespace loading, EGL/Zink initialization, and Minecraft rendering. The direct Gallium Freedreno renderer remains excluded from this official Zink + Turnip candidate.
