# VOID Launcher — engineering guide

VOID Launcher is an Android application for Minecraft: Java Edition. The active app module is `app_void`; the primary development branch is `void-launcher`.

## Source-of-truth rules

- Trust source code, Gradle configuration, manifests, native build files and CI over stale documentation.
- Classify code as original VOID implementation, adapted upstream implementation or third-party dependency.
- Do not claim complete independence while upstream-derived code or services remain.
- Preserve required copyright, attribution and license notices.

## Change rules

- Keep existing stable launch, authentication, instance, store, renderer and controls behavior intact unless explicitly changing it.
- Before renaming packages, modules, JNI symbols, native libraries, authorities or identifiers, search every reference and update all callers, reflection strings, native bindings and build scripts together.
- Never invent replacement repositories or artifact URLs.
- Do not remove a dependency until a maintained replacement is available and the build plus runtime behavior have been validated.
- Avoid committing generated APKs, credentials, keystores, tokens or personal data.

## Validation

Compile affected variants and run relevant tests. Changes to native integration, graphics, runtime startup or input require device-level testing where possible. Record any remaining device, license or external dependency work clearly.
