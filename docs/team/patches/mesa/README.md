# VOID Mesa — artifact audit batch

Status: **audit tooling delivered; Mesa source build not yet approved for integration**.

Repository: `blessedb0/VoidLauncher`  
Source branch inspected: `void-launcher`  
Work branch: `void-team-coordination`  
Scope: inspect the current Mesa Android AAR before selecting a source revision, Meson options, driver set, ABI matrix, or packaging layout.

## Why this batch comes first

The application currently consumes local AARs from `app_void/libs`, while CI downloads a file named `mesa-aar` from the MojoLauncher Actions workflow on branch `mojo/26.3`. That artifact is not checked into VOID, and its exact archive contents have not been established. Replacing it before learning its ABI layout, SONAMEs, dependencies, and metadata would be guesswork.

The current application integration establishes these names:
- Built-in Mesa EGL: `libEGL_mesa.so`.
- Built-in Adreno Vulkan driver check: `libvulkan_freedreno.so` (the Java code does not prove which archive supplies it).
- Zink selects the Mesa Gallium driver through `MESA_LOADER_DRIVER_OVERRIDE=zink` and preloads Vulkan.
- Legacy external Zink expects `libEGL_legacy.so`, provided by a separate external plugin.

A public downstream packager, `CopperLauncher/Mesa-AAR-Builder`, reports a target set of `libEGL_mesa.so`, `libgallium_dri.so`, and `libdrm.so` across four ABIs, plus `libvulkan_freedreno.so` for arm64-v8a. Its script extracts those files from Mojo's nightly APK and does not compile Mesa or fail if individual files are absent. Treat this as a reported packaging target, not an audited inventory of the actual APK. See `ANDROID-BUILD-RESEARCH.md`.

The inspector defaults to requiring only `libEGL_mesa.so`; pass additional requirements explicitly after auditing the real artifact.

## Tool

`tools/inspect_mesa_aar.py` performs a read-only inspection:
- ZIP integrity and complete member listing;
- Android ABI directories under `jni/<abi>/`;
- ELF machine/ABI consistency;
- ELF SONAME, NEEDED, RPATH/RUNPATH;
- SHA-256 and size for each shared library;
- optional required ABI/library assertions, including per-library presence in every explicitly required ABI;
- duplicate/unsafe ZIP member detection, ELF magic validation, exact machine matching, AAR metadata and license-file inventory;
- machine-readable JSON output.

Example:

```bash
python3 tools/inspect_mesa_aar.py path/to/mesa.aar \
  --require-abi arm64-v8a \
  --require-library libEGL_mesa.so \
  --json mesa-aar-audit.json
```

The script requires `llvm-readelf` or `readelf`. A structurally valid AAR is not proof of EGL/Vulkan runtime compatibility.

## Validation performed

- Python syntax compilation: passed for both tools and both test modules.
- Combined host suite: 15 tests passed (7 inspector tests and 8 packager tests) using GCC-built x86_64 ELF fixtures and GNU readelf.
- Coverage includes SONAME/ABI checks, per-ABI library presence, malformed ELF, ZIP duplicate/path safety, deterministic AAR bytes, embedded provenance/license metadata, package-name validation, and packager-to-inspector round trip.
- Two public-fork placeholder AARs were inspected and correctly rejected; they are not original Mesa artifacts.
- Actual original Mojo Mesa AAR inspection, Mesa Android compilation, APK packaging validation, and device validation: **not run**.

## Build direction

Mesa's official Android guide supports out-of-tree Meson builds using the Android NDK. It documents Android cross files and driver-specific options. This does not establish the exact configuration for VOID's custom EGL package. We must first inspect the current AAR and identify the current renderer/driver behavior, then pin the upstream Mesa source revision and exact options.

Do not remove the existing CI download in this batch. Do not publish or package a speculative replacement. The current build must remain functional until a VOID-built AAR passes ABI, symbol/dependency, packaging, and device regression checks.

## Next engineering gate

Obtain the exact current `mesa-aar` from a known-good build or provide a build artifact that can be inspected. Run the audit tool and use its output to define the reproducible VOID build recipe and deterministic AAR assembly.

## Android source-build research

See [`ANDROID-BUILD-RESEARCH.md`](ANDROID-BUILD-RESEARCH.md) for the official Meson/NDK build model, the Vulkan-only Turnip example, the inherited EGL/Gallium/Zink compatibility gap, and the gates required before selecting a VOID build configuration.


## Deterministic AAR packaging

`tools/package_mesa_aar.py` assembles a candidate AAR from a staged directory containing `<abi>/<library>.so` files. It refuses missing libraries, unsupported ABIs, symlinked library inputs, malformed ELF files, ABI-machine mismatches, missing license files, incomplete provenance, and invalid package names. It writes sorted entries with normalized timestamps and permissions, and embeds a machine-readable build manifest plus license hashes.

Example (only after a real Mesa build has produced and audited these files):

```bash
python3 tools/package_mesa_aar.py out/mesa-stage out/mesa-void.aar \
  --abi arm64-v8a \
  --library libEGL_mesa.so \
  --library libgallium_dri.so \
  --license out/mesa-source/LICENSE \
  --provenance out/mesa-build-provenance.json

python3 tools/inspect_mesa_aar.py out/mesa-void.aar \
  --require-abi arm64-v8a \
  --require-library libEGL_mesa.so \
  --require-library libgallium_dri.so \\
  --require-library libdrm.so
```

The example mirrors the external packager's reported target matrix; it is not yet validated against the actual Mojo APK or a VOID build. The per-ABI flag packages `libvulkan_freedreno.so` only for arm64-v8a. Keep this matrix provisional until every file is checked in the original APK and its ELF dependencies are resolved. The provenance JSON must include `mesa_version`, `source_revision`, `ndk_version`, `android_api`, and `meson_options`.

Run both host suites from this directory:

```bash
python3 -m unittest -v test_inspect_mesa_aar test_package_mesa_aar
```
