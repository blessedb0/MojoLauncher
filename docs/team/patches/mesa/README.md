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
- Built-in Adreno Vulkan driver: `libvulkan_freedreno.so` (the code does not yet prove that this file comes from the Mesa AAR).
- Legacy external Zink: `libEGL_legacy.so` (provided by a separate external plugin, not assumed to be part of the built-in AAR).

The inspection script defaults to requiring only `libEGL_mesa.so`. Additional library requirements must be explicitly requested after the real artifact's layout is known.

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

- Python syntax compilation: passed.
- Synthetic AAR fixture containing an x86_64 ELF shared object: passed.
- SONAME extraction, ABI-machine matching, and SHA-256 report: passed.
- Actual Mojo Mesa AAR inspection: **not run**, because the artifact is not available in the VOID repository or current accessible build outputs.
- Mesa Android compilation and device validation: **not run**.

## Build direction

Mesa's official Android guide supports out-of-tree Meson builds using the Android NDK. It documents Android cross files and driver-specific options. This does not establish the exact configuration for VOID's custom EGL package. We must first inspect the current AAR and identify the current renderer/driver behavior, then pin the upstream Mesa source revision and exact options.

Do not remove the existing CI download in this batch. Do not publish or package a speculative replacement. The current build must remain functional until a VOID-built AAR passes ABI, symbol/dependency, packaging, and device regression checks.

## Next engineering gate

Obtain the exact current `mesa-aar` from a known-good build or provide a build artifact that can be inspected. Run the audit tool and use its output to define the reproducible VOID build recipe and deterministic AAR assembly.

## Android source-build research

See [`ANDROID-BUILD-RESEARCH.md`](ANDROID-BUILD-RESEARCH.md) for the official Meson/NDK build model, the Vulkan-only Turnip example, the inherited EGL/Gallium/Zink compatibility gap, and the gates required before selecting a VOID build configuration.
