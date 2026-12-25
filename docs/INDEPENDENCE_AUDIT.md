# VOID independence audit

Updated: 2026-12-25

This document tracks upstream-derived components that are still present in the repository. A component is not considered replaced merely because its directory, package, or displayed name changes.

## Current native submodules

| Path | Upstream repository | Pinned revision | Upstream license metadata | Current decision |
|---|---|---|---|---|
| `mojoexec` | `MojoLauncher/mojoexec` | `9ec4b836e93900135bad823eaac16ebc81cf6b98` | MIT; upstream LICENSE file found | Can be studied and replaced with a clean implementation. If existing source is copied or adapted, retain required MIT notice. |
| `glfw` | `MojoLauncher/glfw` | `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6` | zlib/libpng; upstream LICENSE.md found | Large window/input platform layer. Prefer upstream GLFW with a VOID-maintained Android patch set, or a separately developed backend. Do not claim authorship of upstream GLFW. |
| `sdl` | `MojoLauncher/MojoSDL` | `b997051f89c348168788730e732979e1af2aa995` | zlib/libpng project license; additional vendored notices exist | Large third-party platform library. Keep notices for SDL and vendored components. Replace only after a working Android input/video backend exists. |
| `NoBlocklist` | `MojoLauncher/NoBlocklist` | `f4209d4755d6af6a19fedbe578313e29ebfc45ff` | No license file or SPDX metadata found in inspected upstream revision | **Do not copy, adapt, redistribute, or rewrite from its source until the owner clarifies licensing/permission.** A clean-room implementation from independently documented behavior may be possible, subject to legal review. |

## Other known inherited integration

- Java source package `git.artdeell.mojo` remains in the Android app. It contains core launcher functionality and must be migrated file-by-file, with all imports, reflection strings, JNI bindings, manifest authorities and resource references updated together.
- Android namespace/application ID still use inherited identifiers. Changing the application ID can make Android treat the app as a different package and can break in-place updates or access to existing app data. Plan an explicit migration before changing it.
- Build scripts still reference upstream-hosted runtime and library artifacts. Each artifact needs an origin, version, checksum, license and replacement/hosting plan.
- The Android app also uses third-party libraries whose licenses and attribution must be checked independently of the four native submodules.

## Required migration gates

A component can be removed only after all gates pass:

1. Inventory its public API and every call site in Java, JNI, C/C++, Gradle and CI.
2. Confirm license and redistribution rights for the current implementation and any replacement.
3. Implement the VOID-owned replacement without copying restricted source.
4. Build all affected APK variants.
5. Test install/update, login, instance creation and Minecraft launch on Android.
6. Compare runtime logs and graphics/input behavior against the current known-good build.
7. Remove the old submodule and its build wiring only after successful validation.

## Immediate next steps

1. Resolve the missing license/permission status for NoBlocklist before any source reuse.
2. Map MojoExec's C API and JNI call sites in the main repository; design a VOID-owned runtime bridge with a compatibility layer.
3. Inventory GLFW/SDL patches relative to their upstream projects so VOID-specific changes are explicit and maintainable.
4. Audit runtime and Maven/JitPack artifacts, including checksums and licenses.
5. Migrate Java packages only in cohesive batches with automated reference checks.

## Independence definition

VOID can become a separately maintained project while still using properly licensed third-party libraries. Independence does not require rewriting mature libraries such as GLFW or SDL from scratch; it requires clear provenance, compliant licensing, VOID-owned integration code, reproducible builds and no unnecessary runtime dependence on the former launcher project.
