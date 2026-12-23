# VOID Launcher — project guidance

## Identity and architecture
- Product name: VOID Launcher.
- Android Gradle module: `app_void`.
- Main Java namespace currently remains `git.artdeell.mojo`; do not rename it during cosmetic cleanup. It is connected to manifests, JNI, native libraries, storage authorities and persisted app data.
- Preserve the established VOID monochrome visual identity in app-facing resources and documentation.

## Repository workflow
- Main development branch: `void-launcher`.
- Preserve working builds and native startup behavior. Changes to GLFW, EGL, LTW, renderers or JNI require Android runtime testing.
- Do not delete source, native code, submodules, licenses, build inputs or assets until their references and build usage have been verified.
- Keep APK binaries in GitHub Releases or Actions artifacts, not in the source tree.
- Never commit credentials, signing keys or local machine configuration.

## Build
- JDK 17, Android SDK 36 and NDK 29.0.14206865.
- Full debug APK: `./gradlew :app_void:assembleFullDebug`.
- No-runtime debug APK: `./gradlew :app_void:assembleNoruntimeDebug`.
- CI workflow: `.github/workflows/android.yml`.

## Upstream and licensing
VOID derives from MojoLauncher and PojavLauncher components. Preserve copyright notices, attributions, third-party licenses, native interfaces and upstream compatibility. Rename VOID-owned presentation and documentation without erasing technical provenance.
