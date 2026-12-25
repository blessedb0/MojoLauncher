# VOID Independence Status

Updated: 2026-12-25

## Current estimate: 25%

This is an engineering estimate, not a GitHub metric or a legal certification. It measures how much of the product's implementation and delivery chain is demonstrably controlled and maintained by VOID, not how different the interface looks.

The repository metadata currently reports `fork: false`. That means GitHub does not classify this repository as a fork in its repository metadata. It does **not** mean the source code has become independent: the project README correctly continues to disclose its MojoLauncher/PojavLauncher origins and adapted components.

## Score breakdown

| Area | Estimated completion | Evidence / remaining work |
|---|---:|---|
| Product identity and UI | 80% | VOID branding and several original screens/features exist; inherited Java architecture and assets still need systematic review. |
| Java application layer | 25% | Some VOID-owned code and integrations exist, but the majority of source remains under the legacy `git.artdeell.mojo` package. |
| Android package identity | 10% | Manifest uses `VoidApplication`, but namespace, application ID, provider authorities and many source packages remain legacy identifiers. |
| Native layer | 5% | VOID-specific changes exist, but GLFW, MojoExec, SDL and NoBlocklist remain pinned submodules hosted under MojoLauncher. |
| Build and runtime supply chain | 10% | CI is under VOID control, but Java 8, CacioCavallo and OpenAL are still resolved from MojoLauncher-hosted sources/artifacts. |
| Licensing and provenance | 45% | Initial inventory and migration criteria are documented; several artifacts still lack verified license/provenance and need legal review. |
| Verification and release process | 35% | Existing CI and releases work, but the recent cleanup commits have not received a consolidated full build and device regression test. |

The overall estimate is rounded to **25%** because the largest technical areas (native runtime, app package identity and external build dependencies) remain inherited. UI progress alone must not dominate the independence score.

## Confirmed remaining coupling

- Git submodules: `glfw`, `mojoexec`, `sdl`, `NoBlocklist`, all currently using MojoLauncher URLs.
- Gradle artifacts: Java 8 runtime, CacioCavallo, CacioCavallo17 and OpenAL Android AAR still resolve from MojoLauncher infrastructure.
- Android identifiers: `namespace git.artdeell.mojo`, `applicationId git.artdeell.mjlaunch`, legacy Java package and provider authorities.
- Legacy game storage fallback: `/games/PojavLauncher`, which needs a safe data migration strategy.
- Runtime updater: `NewJREUtil` still points at the MojoLauncher JRE feed.

## Completed separation work (not yet equivalent to full independence)

- VOID-specific application entry point is used by the manifest.
- Removed the obsolete `MojoApplication` compatibility bridge and corrected the executor reference to `VoidApplication`.
- Updated the application log tag to `Void Laucher`.
- Added native submodule revision guards to avoid silently applying reviewed integration assumptions to unexpected source revisions.
- Added provenance, Android identity, package visibility and dependency migration audits.

## Definition of 100%

Do not mark the project 100% independent until all of the following are true:

1. The app's own Java/Kotlin namespace, Android ID strategy and provider authorities are intentionally VOID-owned and migrated without data loss.
2. Native integrations are implemented and maintained by VOID, or are cleanly consumed as independent third-party upstreams with no Mojo-hosted code dependency.
3. Build and runtime artifacts are sourced from reproducible, documented and license-compliant pipelines controlled by VOID where appropriate.
4. No active build, runtime update, download, or required feature depends on MojoLauncher infrastructure.
5. All third-party notices and source/license obligations are satisfied; no unlicensed code is copied or relabeled.
6. A clean clone including submodules can build from scratch, and the resulting APK passes install/upgrade, login, instance, renderer, store, controls and Minecraft launch regression tests.
7. The repository's description, documentation and release notes accurately disclose project history and third-party origins.

## Next highest-value engineering step

Do not rename hundreds of Java files yet. First create a complete dependency map for the Java runtime updater and artifact resolver, then design a VOID-controlled, signature-verified runtime manifest and distribution pipeline. Only migrate after the exact archive formats, signatures, architecture matrix, licensing and update semantics are understood.
