# Agent 1 — Runtime distribution independence

## Objective

Make the Minecraft Java runtime distribution/update chain VOID-controlled and reproducible, removing required dependence on MojoLauncher-hosted feeds/artifacts where technically and legally possible.

## Read first

- `docs/CHATGPT_PROJECT_GUIDE.md`
- `docs/INDEPENDENCE_STATUS.md`
- `docs/JRE_RUNTIME_FEED_MIGRATION.md`
- `docs/EXTERNAL_DEPENDENCIES.md`
- `docs/THIRD_PARTY_PROVENANCE.md`

## Scope

Investigate and implement isolated changes in the Java runtime distribution layer, including the current VOID-owned runtime update/download/signature components and their feed/metadata integration. Determine how Java 8 and other runtime artifacts are currently obtained, verified, staged, activated, rolled back and updated.

Prioritize a safe design for a VOID-controlled feed and trust root. Preserve signature verification, archive path validation, transactional replacement, rollback, compatibility with supported Java versions and existing installed runtimes.

## Do not touch

- Android namespace/applicationId/provider authorities or manifests;
- Store, architecture resolver, or Android game storage policy;
- GLFW, MojoExec, SDL, Mesa or native C/C++ source;
- root Gradle files, shared CMake files or submodule pins;
- files owned by another active session.

If a shared build file must change, document the exact reason and request coordinator approval first.

## Deliverables

1. File-level map of all remaining Mojo-hosted runtime feeds/artifacts and their consumers.
2. Implementation or a reviewable patch for one non-overlapping runtime-distribution slice.
3. Migration/rollback plan that does not strand existing users or invalidate current runtimes.
4. Provenance and license notes for every artifact involved.
5. Updated report at `docs/team/reports/agent-1.md`.

Do not replace a signing key or feed URL with placeholders and call it complete. Do not weaken signature verification. Do not claim independence until the complete delivery path is controlled and validated.
