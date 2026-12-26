# VOID Team Coordination

This folder is the shared coordination point for parallel VOID Launcher sessions.

## Branch roles

- `void-launcher`: official source-of-truth branch for application code.
- `void-team-coordination`: coordination documents and agent reports only.

Do not merge this coordination branch wholesale into the application branch. Transfer only reviewed documentation when the coordinator requests it.

## Required startup procedure

Every agent must:
1. Read this file and `BOARD.md`.
2. Read its assigned task file.
3. Fetch the current `void-launcher` HEAD and inspect recent commits before editing.
4. Check the board for file ownership and conflicts.
5. Never assume an older handoff or conversation summary is current.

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
