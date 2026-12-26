# Agent 1 — VOID Runtime Manifest parser patch

**Status:** review patch only; not integrated into \`void-launcher\`.

**Source base inspected:** \`void-launcher\` at \`3ff53cec1a26c3325e7e76f07a5aba72fa89b4d1\`.

**Patch:** \`VoidRuntimeManifest-v1.patch\`  
**SHA-256:** \`000c205922b0d409070490843bc1fcc91d9c238b5987d596aa7dd8af65b8c447\`

## Proposed schema v1 (candidate; coordinator approval required)

The manifest is JSON with exactly these top-level fields:

- \`schemaVersion\`: integer \`1\`.
- \`javaMajor\`: one of \`17\`, \`21\`, \`25\` (the app-managed runtime versions currently updated by the in-app updater).
- \`releaseSequence\`: positive signed 64-bit integer. The parser checks positivity and representation only; it does not enforce monotonicity or anti-replay policy.
- \`architecture\`: one of \`arm64\`, \`arm\`, \`x86_64\`, \`x86\`.
- \`artifacts\`: exactly two archive records: \`universal.tar.xz\` and \`bin-<architecture>.tar.xz\`.

Every archive record contains exactly \`fileName\` (string), \`sizeBytes\` (positive signed 64-bit integer) and \`sha256\` (64 hexadecimal characters). The parser normalizes hashes to lowercase and provides \`matchesArtifact(...)\` for comparing a caller-computed digest and observed byte count with the metadata.

Example (illustrative values only):

\`\`\`json
{
  "schemaVersion": 1,
  "javaMajor": 21,
  "releaseSequence": 42,
  "architecture": "arm64",
  "artifacts": [
    {
      "fileName": "universal.tar.xz",
      "sizeBytes": 8192,
      "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    },
    {
      "fileName": "bin-arm64.tar.xz",
      "sizeBytes": 4096,
      "sha256": "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"
    }
  ]
}
\`\`\`

## Security boundary

This parser is metadata validation only. The candidate deliberately has no signature field, algorithm selector, key ID, certificate, URL or trust decision. It does not authenticate the manifest, calculate a digest from archive bytes, change the existing RSA verification, compare releaseSequence against trusted persisted state, or provide replay/rollback protection. A future integration must not treat successful parsing as proof of authenticity.

Java 8 remains on its separate packaged-runtime path. No current updater, downloader, signature verifier, certificate, feed URL, runtime marker, archive extraction or installation code is changed by this patch.

## Files added by the patch

1. \`app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifest.java\`
2. \`app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestTest.java\`

No Gradle or dependency changes are needed; the parser uses only the Java standard library and tests use the existing JUnit 4 dependency.

## Validation performed

- Compiled parser and test class with JDK \`javac 21.0.12.1\`, targeting Java 8 language/API compatibility (\`--release 8\`).
- Executed all 15 test methods using a small local JUnit-4-compatible annotation/assertion harness because Gradle and a local JUnit jar were not available in this environment: **15 passed, 0 failed**. The harness itself is not part of the patch.
- Applied the generated patch with \`git apply\` in a clean empty Git worktree: passed.
- Did not run the project's Gradle task, Android build, APK build, CI, runtime download, RSA signature verification, or device test.

## Required review before integration

Coordinator must approve or revise the candidate schema, confirm which architectures and Java majors are in scope, and separately define manifest authentication, key custody/rotation, trusted sequence persistence and replay/downgrade behavior. Until then this is a review patch only and must not be wired into production downloads.
