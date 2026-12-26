# VOID Team Coordination

This folder is the shared coordination point for parallel VOID Launcher sessions.

## Branch roles

- `void-launcher`: official source-of-truth branch for application code.
- `void-team-coordination`: coordination documents and agent reports only.

Do not merge this coordination branch wholesale into the application branch. Transfer only reviewed documentation when the coordinator requests it.

## One-line instruction for agents

When the project owner says **"ler a pasta de instrução do agente"**, interpret it as this complete startup command:

1. Read `docs/team/README.md`, `docs/team/BOARD.md`, and your own `docs/team/AGENT_<N>_*.md` assignment.
2. Read every project document listed under **Read first** in your assignment.
3. Read your existing report in `docs/team/reports/` and continue from it; do not repeat completed research.
4. Fetch the latest `void-launcher` HEAD and inspect recent commits and relevant diffs.
5. Check the board for ownership, protected files, and other active sessions.
6. Before any source edit, post the exact intended file paths, purpose, dependencies, and validation plan in your report.
7. Wait for the coordinator's explicit **START** approval. A report, audit, or "ready" message is not permission to edit source.
8. Work only within your assigned scope. If a dependency crosses another agent's boundary or touches a protected file, stop and request a decision.
9. Keep the report current with diffs, commits, tests actually run, and unresolved risks.

The agent must reply with exactly one status: `READY` (read and understood, waiting for START), `BLOCKED: <reason>`, or `NEEDS CLARIFICATION: <question>`. Do not begin implementation until all three agents have reported READY and the coordinator has issued START.

## Required startup procedure

Every agent must:
- Read this file and `BOARD.md`.
- Read its assigned task file and all documents listed in its "Read first" section.
- Fetch the current `void-launcher` HEAD and inspect recent commits before editing.
- Check the board for file ownership and conflicts.
- Never assume an older handoff or conversation summary is current.

## Parallel-work protocol

- Each agent owns only the scope assigned in its task file.
- Do not edit files owned by another agent.
- Shared files (root Gradle settings, app Gradle files, common CMake files, manifests, global package declarations, submodule pins) are protected: do not change them without explicit coordinator approval.
- Before editing, report the exact paths you intend to change in your report file.
- Do not push source-code changes directly to `void-launcher` without coordinator approval.
- Prepare changes in the agent workspace and return a diff/patch, changed-file list, rationale, and validation evidence.
- Coordination reports belong in `docs/team/reports/` on this branch. Keep reports factual and concise.
- If a task unexpectedly requires a protected/shared file or overlaps another agent, stop and request coordination instead of improvising.

## Engineering rules

- Preserve tested behavior and existing user data.
- No global search-and-replace of Mojo/Pojav/MJ identifiers.
- Do not remove third-party code, notices, licenses, or attribution without provenance and dependency review.
- A rename is not an independent implementation.
- Do not claim build/device validation unless it actually ran; distinguish source review, unit tests, CI, APK build, and device tests.
- Do not claim FPS gains without controlled benchmarks.
- No release creation or version bump unless the project owner requests it.

## Reporting format

Each agent must update its report with:
- task and current status;
- current source branch HEAD inspected;
- files inspected and intended/changed;
- implementation or findings;
- conflicts/dependencies discovered;
- tests actually run and results;
- exact next action;
- whether changes are committed, uncommitted, or only proposed.

The coordinator reviews reports, checks conflicts, and decides what is integrated into `void-launcher`.
