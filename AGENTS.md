# VOID Launcher — project guidance

## Project identity

This repository develops VOID Launcher, an Android launcher for Minecraft: Java Edition. The Android application module is `app_void`. The active development branch is `void-launcher`.

Do not describe the current codebase as fully independent while inherited or third-party components remain. Distinguish original VOID code, adapted upstream code and external dependencies.

## Engineering rules

- Inspect the real source, Gradle configuration, manifests, native build files and workflows before changing behavior.
- Preserve working launch, authentication, instance management, store, renderer and touch-control flows unless the task explicitly targets them.
- Prefer cohesive changes over scattered cosmetic replacements.
- Do not rename Java/Kotlin packages, JNI symbols, native library names, manifest authorities, application IDs or Gradle modules without updating every producer, consumer, reflection string, JNI binding, build script and migration path.
- Never replace an upstream dependency URL with a guessed VOID URL. A replacement must exist, be versioned, build reproducibly and pass runtime tests first.
- Keep external component licenses, copyright headers, NOTICE files and attribution. Do not delete legal notices as part of branding cleanup.
- Treat generated binaries and downloaded runtime artifacts as build outputs, not source code.
- Do not commit credentials, keystores, API tokens, user data or local machine configuration.

## Validation

For changes affecting Android code, run the relevant unit tests and build tasks. For renderer, GLFW, SDL, EGL, JNI, runtime or instance-startup changes, a successful compile is insufficient: verify launch behavior on a real Android device when possible and inspect logs for regressions.

For CI changes, confirm the workflow still runs on pushes to `void-launcher`, produces the full debug APK and publishes the expected artifact.

## Contribution style

Use clear commit messages describing the subsystem and change. Keep changes reviewable and document any remaining dependency, license or device-test requirement.
