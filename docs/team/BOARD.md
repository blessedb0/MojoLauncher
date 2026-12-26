# VOID Team Board

Updated: 2026-12-26

## Repository baseline

- Repository: https://github.com/blessedb0/VoidLauncher
- Official code branch: `void-launcher`
- Current official source HEAD checked by coordinator: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`
- Coordination branch: `void-team-coordination`
- Current coordination HEAD when this board was updated: `4135b1fc6d48e7ccb4f69c12a6b324133cc8327e`
- Documented independence estimate: **29%** (`docs/INDEPENDENCE_STATUS.md`)
- Target for this coordinated work batch: **at least 40%**, supported by documented code ownership and completed validation; do not change the percentage based on plans or reports alone.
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

## Agent assignments and boundaries

| Agent | Exclusive workstream | Protected boundaries |
|---|---|---|
| Agent 1 | Runtime distribution and JRE supply-chain independence | Do not edit Android identity, Store, storage policy, architecture resolver, native C/C++, GLFW, MojoExec, shared Gradle/CMake |
| Agent 2 | MojoExec API/native replacement research and isolated VOID-owned native implementation | Do not edit GLFW sources/patches, runtime distribution Java, Android identity, shared CMake integration without approval |
| Agent 3 | GLFW Android fork separation and VOID-maintained patch series | Do not edit MojoExec sources/patches, runtime distribution Java, Android identity, shared CMake integration without approval |
| Coordinator | Cross-workstream review, conflict detection, loader-provider contract, Android identity/Uptodown investigation, license/provenance review | No overlapping implementation unless explicitly assigned |

## Current confirmation state

All three agents have submitted substantive reports and confirmed that they read their assigned instructions:

- Agent 1: runtime supply-chain audit and proposed manifest-parser design received. No source code changed. Waiting on coordinator decisions for signing/feed trust and the implementation slice.
- Agent 2: MojoExec API/caller audit received. No source code changed. The private Android linker namespace boundary is a real blocker; a naive `dlopen` replacement is prohibited.
- Agent 3: GLFW fork/provenance audit and raw comparison snapshot received. No GLFW source patch applied. Must coordinate the runtime-provider ABI with Agent 2 before touching that seam.

**Gate: CLOSED.** The three reports are received, but the agents have not all explicitly returned the new `READY` acknowledgement under the one-line protocol, and the coordinator has not issued `START`. Do not interpret existing audit reports as permission to begin implementation.

## Coordinator's execution order after START

1. Lock the shared runtime-provider contract between Agents 2 and 3: ownership, initialization order, opaque handle lifetime, failure semantics, supported capabilities, and fail-closed behavior. No fabricated linker namespace handles or blind `dlopen` fallback.
2. Authorize Agent 3 to build the reproducible GLFW patch series in isolated batches, beginning with Android platform/lifecycle/input patches that do not require the provider seam. Preserve license headers and current submodule pin.
3. Authorize Agent 2 only on an isolated VOID-owned loader/provider slice whose feasibility is established. Keep MojoExec active for capabilities that cannot safely be replaced yet.
4. Authorize Agent 1 to implement the standalone, testable runtime manifest parser only after the manifest schema, signing algorithm, key custody, legacy compatibility, and replay policy are decided. Do not publish a new feed or rotate trust keys as part of parser-only work.
5. Review each agent's diff against the latest source HEAD, then run the appropriate unit, patch-application, NDK/ABI, build, and device validation before integration. Never integrate untested native loader changes.

## Shared-file protection

The following are protected until the coordinator approves a specific patch:
- root `settings.gradle` and root build scripts;
- `app_void/build.gradle` and Android manifests;
- shared CMake files and top-level native build wiring;
- submodule URL/pin changes;
- application ID, namespace, provider authorities and callback identifiers;
- files touched by the active Java/application architecture session.

Agents may propose changes to protected files in their report, but must not edit them independently.

## Integration gate

No source change is considered integrated merely because an agent says it is done. Require:
- exact diff and changed-file list;
- rationale and dependency/call-site analysis;
- third-party license/provenance review;
- tests actually run, with logs or reproducible commands;
- compatibility and rollback plan;
- conflict check against the latest `void-launcher` HEAD.

The coordinator decides whether a patch is accepted, revised, rejected, or staged for integration. Only the coordinator authorizes transfer into `void-launcher`.
