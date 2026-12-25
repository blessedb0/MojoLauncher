# External dependency and supply-chain inventory

Updated: 2026-12-25

This file lists active third-party and upstream-hosted components observed in the current `void-launcher` source tree and build workflow. It is an engineering inventory, not a license opinion. Keep upstream names and required notices; independence does not mean removing attribution.

## Native source submodules

| Local path | Current upstream | Current role | Migration status |
|---|---|---|---|
| `glfw/` | `MojoLauncher/glfw` | Android GLFW platform/window integration | Mojo-hosted fork; not replaced |
| `mojoexec/` | `MojoLauncher/mojoexec` | Native execution/render specification bridge | Mojo-specific component; requires clean-room replacement or permission/license review |
| `sdl/` | `MojoLauncher/MojoSDL` | SDL Android integration | Mojo-hosted fork; not replaced |
| `NoBlocklist/` | `MojoLauncher/NoBlocklist` | Runtime support component | Provenance/license still needs verification |

## Gradle and runtime artifacts

| Dependency | Current source in build | Why it matters |
|---|---|---|
| Java 8 runtime archive | `MojoLauncher/android-openjdk-build-multiarch`, rolling release asset `jre8-pojav.zip` | Full APK runtime payload; SHA-256 is pinned in Gradle |
| CacioCavallo `cacio-shared` | MojoLauncher JitPack coordinates | Java AWT compatibility |
| CacioCavallo `cacio-androidnw` | MojoLauncher JitPack coordinates | Android native window integration |
| CacioCavallo17 `cacio-tta` | MojoLauncher JitPack coordinates | Java 17+ compatibility path |
| OpenAL Android AAR | `MojoLauncher/alsoft-android-aar` | Audio native library |
| Portrait SDP/SSP | `PojavLauncherTeam` JitPack coordinates | Layout dimensions and text scaling |
| LTW AAR | Downloaded from `MojoLauncher/LTW` Actions artifact | Runtime renderer integration; CI patches one native branding string |
| Mesa AAR | Downloaded from `MojoLauncher/mesa-unified2` Actions artifact | Mesa renderer binaries |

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

1. **Highest:** Java runtime updater and packaged Java 8 artifact. Reproduce metadata, signature bundle format, architecture-specific archives, cryptographic verification and rollback behavior before changing its host.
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
