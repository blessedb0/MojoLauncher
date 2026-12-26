# VOID Team Board

Updated: 2026-12-25 (coordinator refresh)

## Repository baseline

- Repository: https://github.com/blessedb0/VoidLauncher
- Official code branch: `void-launcher`
- Verified source HEAD: `3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1`
- Coordination branch: `void-team-coordination`
- Verified coordination HEAD before this board update: `4f8bbcdc64fd0aca4532f8830fd5a395e6b24645`
- Current documented independence estimate: **29%** (`docs/INDEPENDENCE_STATUS.md`)
- Do not increase the percentage for plans, reports, patch files or unintegrated code. Increase it only after reviewed implementation is transferred to `void-launcher` and the relevant validation succeeds.

## Corrected delivery state

The previous board text was stale. The following deliverables are published on `void-team-coordination`:

| Agent | Published deliverable | Actual state | Not yet proven |
|---|---|---|---|
| 1 | `docs/team/patches/agent-1/VoidRuntimeManifest-v1.patch`, README and report | Strict standalone Java manifest parser patch; candidate schema only | Production signature/authentication, updater integration, Gradle/Android tests, feed migration |
| 2 | `docs/team/patches/agent-2/0001-void-runtime-provider-contract.patch`, README and report | Native provider lifecycle/capability contract and host test harness | Real Android backend, GLFW adapter acceptance, NDK/ABI/device validation, source integration |
| 3 | `docs/team/patches/agent-3/0001..0006-*.patch`, README and report | Six-patch extraction of audited Android GLFW fork delta | Clean-base apply, reproducible build, behavior/ABI/device validation; not yet an independent GLFW implementation |

Agent 2 **has published his first contract deliverable**. This is not completion of MojoExec replacement. Agent 3 has not yet formally accepted the proposed GLFW adapter seam. None of these three agent patches has been integrated into `void-launcher`.

## Source branch changes already present

The source branch contains recent Java/application ownership work that must not be redone or overwritten:
- VOID Store adapter moved into an owned package;
- legacy architecture API delegated to an owned resolver;
- architecture detection hardened;
- Store category installation dispatch preserved;
- Android game storage policy extracted;
- additional progress/runtime/network/integrity ownership changes documented in `docs/INDEPENDENCE_STATUS.md`.

The active Java/application architecture work owns its touched files. All agents must inspect the latest source diff before proposing overlap.

## Workstream ownership and protected boundaries

| Agent | Exclusive workstream | Protected boundaries |
|---|---|---|
| Agent 1 | Java Runtime manifest, authenticity and release-state verification | No Android identity, Store, storage, architecture resolver, native C/C++, GLFW, MojoExec, shared Gradle/CMake |
| Agent 2 | Native graphics provider implementation and loader adapter proposal | No GLFW source/patch edits, Java Runtime distribution, Android identity, shared CMake integration |
| Agent 3 | GLFW Android patch series, clean-base validation and provider-seam integration patch | No MojoExec source/patch edits, Java Runtime distribution, Android identity, shared CMake integration |

Shared/protected files remain:
- root Gradle settings/build files;
- `app_void/build.gradle` and Android manifests;
- shared/top-level CMake and native build wiring;
- submodule URLs/pins;
- application ID, namespace, authorities and callback identifiers;
- files touched by the active Java/application architecture session.

## Round 2 — coordinator authorization

The coordinator has issued a bounded START for the three isolated workstreams described in `docs/team/ROUND-2-BATCH.md`.

This START authorizes agents to prepare substantial, reviewable implementation patches and validation evidence on the coordination branch only. It does **not** authorize:
- commits directly to `void-launcher`;
- submodule pin changes;
- deleting MojoExec or changing its active fallback;
- changing feed URLs, certificates, signing keys or production runtime trust;
- changing shared CMake/Gradle wiring;
- integrating unvalidated code.

Each agent must still re-read the current source HEAD and reports, publish its exact intended paths and validation plan before editing, and stop on a real ownership conflict. Do not repeat already completed audits. Work through the full assigned batch rather than stopping after a trivial skeleton.

## Cross-agent compatibility requirements

1. Agent 2 owns the native graphics loader-provider boundary only. It is not the Java Runtime/JRE distribution system owned by Agent 1.
2. GLFW must continue to see a raw native module handle (`void *`) and must not depend on the provider's opaque wrapper/backend callback ABI.
3. The provider adapter must retain its opaque handle wrapper until after GLFW has destroyed all EGL/Vulkan objects and completed loader teardown.
4. Isolated EGL requests must fail closed if isolated namespace capability is absent. No ordinary soname fallback may weaken an isolation request.
5. A selected custom Vulkan driver must fail closed if isolated custom-driver loading is unavailable. System Vulkan is permitted only when system mode was explicitly selected.
6. Do not fabricate Android linker namespace handles, copy private linker internals blindly, or claim support for an Android/OEM range without evidence.
7. Agent 1's JRE manifest/authentication work has no dependency on the native provider. Do not create shared classes, JNI APIs or CMake dependencies between those layers.

## Integration gate

Every delivery must include:
- exact changed-file list and complete patch;
- source base/HEAD and conflict analysis;
- third-party provenance/license review;
- tests actually run, with commands and results;
- untested cases stated explicitly;
- compatibility, failure-mode and rollback analysis.

Only reviewed, applied, built and regression-tested implementation may count toward the independence percentage. The coordinator alone authorizes transfer into `void-launcher`.


## Round 2 completion directive — 2026-12-26

The coordinator reviewed the published evidence against the original Round 2 acceptance criteria. The batch is **not yet complete**:
- Agent 1's latest report remains parser-only; detached signature authentication and anti-rollback are not published.
- Agent 2's latest report remains a provider contract/test harness; no real app-namespace EGL/system Vulkan backend or accepted GLFW adapter is published.
- Agent 3 has added substantial patch accounting and helper scripts, but its report says the validator/fixture were not executed, clean-base git application was not run, and no NDK/ABI/device build was run. Agent 3 explicitly did not accept Agent 2's adapter proposal.

A continuation directive and individual prompts were published:
- Shared completion batch: `docs/team/ROUND-2-COMPLETION-BATCH.md`
- Agent 1: `docs/team/prompts/ROUND-2-CONTINUE-AGENT-1.md`
- Agent 2: `docs/team/prompts/ROUND-2-CONTINUE-AGENT-2.md`
- Agent 3: `docs/team/prompts/ROUND-2-CONTINUE-AGENT-3.md`

The latest source branch HEAD at directive creation was `e843656a37013b0ec4d011f7cd6658747a1db025`. This includes the instance/store version-picker separation and import cleanup; agents must re-fetch before source comparison. The continuation remains coordination-branch-only. No source integration or independence percentage change is authorized by these documents.
