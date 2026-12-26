# VOID Team Board

Updated: 2026-12-26

## Repository baseline

- Repository: https://github.com/blessedb0/VoidLauncher
- Official code branch: `void-launcher`
- Coordination branch: `void-team-coordination`
- Source HEAD at creation: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`
- Documented independence estimate: **29%** (`docs/INDEPENDENCE_STATUS.md`)
- Uptodown rejection identifier supplied by the project owner: `git.artdeell.mjlaunch.debug`
- Important: the identifier is the debug application ID according to `docs/ANDROID_IDENTITY_MIGRATION.md`; do not assume it proves that the uploaded artifact was a debug APK until the actual APK variant/metadata is checked.

## Work already appearing in recent history

The latest commits before this board include:
- VOID Store adapter moved into an owned package;
- legacy architecture API delegated to an owned resolver;
- architecture detection hardened;
- Store category installation dispatch preserved;
- Android game storage policy extracted;
- storage policy extraction recorded in documentation.

Do not redo or overwrite these changes. Re-read their diffs and current HEAD before touching related code. The session currently working on the Java/application architecture has priority over those files.

## Agent assignments

| Agent | Exclusive workstream | Protected boundaries |
|---|---|---|
| Agent 1 | Runtime distribution and JRE supply-chain independence | Do not edit Android identity, Store, storage policy, architecture resolver, native C/C++, GLFW, MojoExec, shared Gradle/CMake |
| Agent 2 | MojoExec API/native replacement research and isolated VOID-owned native implementation | Do not edit GLFW sources/patches, runtime distribution Java, Android identity, shared CMake integration without approval |
| Agent 3 | GLFW Android fork separation and VOID-maintained patch series | Do not edit MojoExec sources/patches, runtime distribution Java, Android identity, shared CMake integration without approval |
| Coordinator / averiguadora | Cross-workstream review, conflict detection, Android identity/Uptodown investigation, license/provenance review | No overlapping implementation unless explicitly assigned |

## Shared-file protection

The following are protected until the coordinator approves a specific patch:
- root `settings.gradle` and root build scripts;
- `app_void/build.gradle` and Android manifests;
- shared CMake files and top-level native build wiring;
- submodule URL/pin changes;
- application ID, namespace, provider authorities and callback identifiers;
- files touched by the active Java/application architecture session.

Agents may propose changes to protected files in their report, but must not edit them independently.

## Status

- Agent 1: awaiting assignment acceptance/report.
- Agent 2: awaiting assignment acceptance/report.
- Agent 3: awaiting assignment acceptance/report.
- Coordinator: reviewing current HEAD and Uptodown identity evidence.

## Integration gate

No source change is considered integrated merely because an agent says it is done. Require exact diff, path list, rationale, dependency/license check, and validation evidence. The coordinator compares the diff against the latest `void-launcher` before approving integration.
