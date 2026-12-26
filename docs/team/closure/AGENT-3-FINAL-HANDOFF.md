# Agent 3 — Final Technical Handoff

- Project: VOID Launcher
- Agent: 3
- Responsibility: GLFW Android fork preservation, separation and patch delivery; GLFW-side runtime-provider integration.
- Closure date: 2026-12-26
- Status: **Administrative closure. No further implementation or integration work is authorized or will be performed by this agent.**
- Repository: `blessedb0/VoidLauncher`
- Coordination branch: `void-team-coordination`
- Official source branch: `void-launcher`

## 1. Original responsibility

Agent 3 was responsible for the GLFW Android platform workstream: auditing the inherited Android GLFW fork, preserving its Android-specific behavior and third-party provenance, decomposing the fork delta into reviewable patches, and defining/integrating the GLFW side of the VOID runtime-provider boundary after Agent 2 supplied the provider and adapter implementation.

Agent 3 did not own MojoExec, Java Runtime, the provider backend, the top-level shared CMake integration, or the official source-branch integration decision.

## 2. Final implementation and deliverables

### 2.1 Provenance and source audit

The current GLFW submodule pin reviewed during the work was:

- GLFW submodule commit: `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`
- Upstream GLFW base: `63e379983175bff6d66d1f5443d137167be26e4a`
- Upstream repository: `glfw/glfw`
- The Android fork delta is substantial (GitHub compare reported 48 commits from the upstream base to the pinned fork); it is not a simple branding change.

The audit mapped Android platform registration, ANativeWindow/surface lifecycle, event queue and touch input, keyboard/IME, clipboard/cursor, gamepads, EGL, Vulkan, synthetic monitor metadata and JNI Java bindings. It also identified remaining MojoExec coupling and configure-time source rewrites in the parent build.

The audit snapshot is a provenance/review artifact, not a clean VOID implementation and not a claim that inherited MojoExec coupling has been removed.

### 2.2 GLFW patch series

The following patch artifacts were published under:

`docs/team/patches/agent-3/`

- `0001-mojo-android-delta-audit.patch` — source-delta/provenance audit snapshot; not a sanitized production patch.
- `0001-android-platform-registration.patch` — Android platform/build registration and associated bootstrap/monitor/JNI metadata.
- `0002-android-window-surface-lifecycle.patch` — Android window and native-window/EGL surface lifecycle.
- `0003-android-input-queue-and-touch.patch` — Android event queue and touch/input handling.
- `0004-keyboard-ime-clipboard-cursor.patch` — keyboard/IME, clipboard, cursor and Java bridge changes.
- `0005-android-gamepad.patch` — Android gamepad/joystick integration.
- `0006-android-vulkan-egl-integration.patch` — Android EGL/Vulkan integration.
- `0007-void-runtime-provider-api.patch` — GLFW runtime-provider boundary.
- `0008-void-glfw-provider-loader-integration.patch` — GLFW-side integration with Agent 2's adapter, lease ownership and loader selection.
- `0009-void-runtime-provider-build-wiring.patch` — parent-repository build wiring for the provider/backend/adapter source files.

The exact patch contents and application order are preserved in `docs/team/patches/agent-3/README.md`. The first seven patches target the documented GLFW fork-derived source state; patch 0008 is applied inside the GLFW submodule after the preceding GLFW patches; patch 0009 is applied from the VoidLauncher repository root after Agent 2's provider and adapter source patches.

### 2.3 Provider integration behavior in patches 0008 and 0009

Patch 0008 is designed to:

- Initialize/configure the adapter before GLFW acquires EGL/Vulkan loader modules.
- Use provider leases for app-namespace EGL and explicitly selected system Vulkan.
- Keep the borrowed raw module pointer separate from the opaque lease token.
- Release provider leases from GLFW EGL/Vulkan termination paths rather than passing provider-owned pointers to the ordinary GLFW module-free path.
- Shut down/destroy the adapter only after the relevant GLFW loader releases.
- Fail closed: do not probe generic EGL sonames after a selected provider acquisition fails; do not fall back to system Vulkan after a selected custom-driver acquisition fails.
- Preserve the existing MojoExec path for explicitly isolated EGL and configured custom isolated Vulkan, because the public provider backend does not implement those isolation capabilities.
- Preserve the renderer's existing selection signals, including `egl_use_bypass`, `native_egl_path` and the configured custom Vulkan driver state.

Patch 0009 adds the provider, backend and GLFW adapter implementation source files to the existing `voidruntime` target and links `dl`. It depends on Agent 2's source patches having been applied first.

These are patch-level implementation claims only. They are not evidence of successful application to a clean checkout or runtime integration.

## 3. Exact paths changed or published

### Agent 3-owned coordination artifacts

- `docs/team/reports/agent-3.md` — cumulative technical report and work log.
- `docs/team/patches/agent-3/README.md` — patch inventory, provenance, prerequisites, ordering, validation and rollback notes.
- `docs/team/patches/agent-3/0001-mojo-android-delta-audit.patch`
- `docs/team/patches/agent-3/0001-android-platform-registration.patch`
- `docs/team/patches/agent-3/0002-android-window-surface-lifecycle.patch`
- `docs/team/patches/agent-3/0003-android-input-queue-and-touch.patch`
- `docs/team/patches/agent-3/0004-keyboard-ime-clipboard-cursor.patch`
- `docs/team/patches/agent-3/0005-android-gamepad.patch`
- `docs/team/patches/agent-3/0006-android-vulkan-egl-integration.patch`
- `docs/team/patches/agent-3/0007-void-runtime-provider-api.patch`
- `docs/team/patches/agent-3/0008-void-glfw-provider-loader-integration.patch`
- `docs/team/patches/agent-3/0009-void-runtime-provider-build-wiring.patch`

### Source repository paths

No GLFW submodule source file, MojoExec file, root/shared CMake file, Gradle file, Java Runtime file, or official source-branch file was modified by Agent 3. The source paths described in the patches are patch targets, not files integrated into the official source branch.

## 4. Commits and branch history

The following Agent 3 coordination commits are explicitly confirmed in the available work record:

- `3282f40d53b84e605aebb005d2d65525ea3c5844` — audit snapshot and initial provenance/report artifacts.
- `1252727d037909c4dd1a0c524482ed56503260b5` — latest confirmed Agent 3 publication in the work record; includes the final Round 3 report/README updates and patches 0008/0009.

Earlier Agent 3 patch-series commits are preserved in the branch history and cumulative report. This handoff does not infer or fabricate hashes for commits whose exact identifiers are not present in the final session record.

At the last confirmed publication:
- `void-team-coordination` HEAD: `1252727d037909c4dd1a0c524482ed56503260b5`.
- `void-launcher` HEAD: `e843656a37013b0ec4d011f7cd6658747a1db025`.
- GLFW submodule pin on the official source branch: `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.

No merge into `void-launcher`, no force-push, no branch deletion, no release and no history rewrite was performed by Agent 3. The coordination branch was preserved.

## 5. Interfaces and contracts

The GLFW integration consumes the Agent 2 adapter contract. The adapter header is:

`app_void/src/main/jni/voidruntime/void_glfw_loader_adapter.h`

Relevant lifecycle and ownership contract, as published by Agent 2:

1. Create adapter.
2. Configure adapter.
3. Initialize adapter before `glfwInit()`.
4. For each provider-backed module acquisition, retain both the borrowed native module pointer and its unique opaque lease token.
5. Tear down renderer and GLFW EGL/Vulkan loader state.
6. Release each lease exactly once through the adapter.
7. Shut down only after all leases are released and GLFW has terminated.
8. Destroy adapter.

The raw native module pointer is borrowed and must not be passed to ordinary `dlclose`/GLFW module-free handling. Lease identity is independent of the raw pointer, including when multiple acquisitions return the same pointer. Duplicate and unknown releases have distinct errors. Shutdown with active leases must fail without destroying the live provider.

The provider backend supports app-namespace EGL and system Vulkan through public loader paths. Isolated EGL, custom isolated Vulkan, QGL/private linker hooks and private Android linker namespaces are not implemented by that backend; those modes must fail closed at the provider boundary and retain the explicitly selected legacy MojoExec route where the existing application still depends on it.

The provider ABI v1 caller contract requires external serialization; callbacks must not re-enter the provider. The adapter adds its own serialized lease registry/mutex as documented by Agent 2. Agent 3 did not modify or claim ownership of the Agent 2 interface implementation.

## 6. Tests actually executed and results

### Agent 3 host tests

The Android input queue source/header and host test were compiled in a temporary workspace with GCC using strict warnings:

```sh
cc -std=c11 -D_POSIX_C_SOURCE=200809L -Wall -Wextra -Werror -pedantic \
  -pthread -I/tmp/agent3-round2 \
  /tmp/agent3-round2/android_input_queue.c \
  /tmp/agent3-round2/android_input_queue_test.c \
  -o /tmp/agent3-round2/queue-test
/tmp/agent3-round2/queue-test
```

Result: `android_input_queue_test: 7 tests passed`.

The same seven tests passed with:
- GCC AddressSanitizer + UndefinedBehaviorSanitizer, with leak detection enabled.
- GCC ThreadSanitizer, with halt-on-error enabled.
- Clang 17 with `-Wall -Wextra -Werror -pedantic`.

Additional host validation:
- The Clang 17/CMake/Ninja host fixture configured and built; CTest passed 1/1.
- The unsanitized GCC queue test binary passed 50 consecutive stress iterations after the hard-cap change.
- Static unified-diff hunk accounting for patches 0008 and 0009 passed: 8 hunks in 0008 and 1 hunk in 0009 had internally consistent old/new line counts and valid line prefixes.

These tests validate the isolated host queue implementation and patch-file structure only. They do not prove Android JNI scheduling, GLFW integration, or Android lifecycle correctness.

## 7. Tests not executed

The following were not executed by Agent 3:

- Clean checkout `git apply --check` for the complete Agent 3 series.
- Sequential application/reverse application of patches 0001–0009 to the exact intended clean GLFW and VoidLauncher trees.
- Applied-tree `git diff --check`.
- Agent 2 adapter host tests as part of Agent 3's integration validation.
- New GLFW loader/lease/lifecycle integration tests.
- CMake configure/build of the integrated Android native target.
- Android NDK compilation for any ABI.
- JNI Gradle build.
- APK assembly or installation.
- EGL/Vulkan renderer startup.
- LTW, GL4ES, Mesa or custom-driver device validation.
- Pause/resume, surface recreation, resize, shutdown and lifecycle stress on Android.
- Touch, keyboard/IME, clipboard, cursor and gamepad validation on a physical device.

A clean clone attempt failed because the execution environment could not resolve `github.com`. The Android NDK was unavailable in the environment. The final two patches were therefore not applied to a clean checkout. Structural hunk validation is not equivalent to `git apply --check`.

## 8. Compatibility proven vs. unvalidated

| Area | Evidence/status |
|---|---|
| Android queue C source, host build | Host tests passed |
| Queue test under GCC ASan/UBSan | Passed |
| Queue test under GCC TSan | Passed |
| Queue test under Clang 17 strict warnings | Passed |
| Queue stress | 50 consecutive host iterations passed |
| Clang/CMake/Ninja host fixture | Configure/build and CTest 1/1 passed |
| Patch 0008/0009 unified-diff structure | Hunk counts/prefix structure checked |
| GLFW patch series clean application | Not validated |
| Integrated provider adapter in GLFW | Not validated |
| Android native build / ABI compatibility | Not validated |
| JNI/Gradle compatibility | Not validated |
| EGL/Vulkan runtime compatibility | Not validated |
| LTW / GL4ES / Mesa device compatibility | Not validated |
| Android surface/activity lifecycle | Not validated |
| Touch, IME, clipboard, cursor, gamepad on device | Not validated |

No Android compatibility claim is made from host-only tests.

## 9. Known problems and incomplete/experimental work

1. **Patch application risk:** patches 0008 and 0009 were manually assembled and structurally checked, but were not tested with `git apply --check` against their exact target trees. Context mismatch or ordering issues may remain.
2. **Integration risk:** patch 0008 expects the Agent 2 adapter files/API and the preceding GLFW patch state. Patch 0009 expects Agent 2 provider/backend/adapter source patches to be present.
3. **Isolation boundary:** the public backend does not implement private Android linker namespaces, isolated EGL, custom isolated Vulkan or QGL interception. Existing MojoExec paths remain necessary for those modes.
4. **Lifecycle/ownership risk:** correctness depends on retaining lease tokens alongside borrowed raw module pointers and releasing them exactly once before adapter shutdown. Ordinary GLFW module-free must not close provider-owned pointers.
5. **Renderer state coupling:** integration relies on existing renderer state such as `egl_use_bypass`, `native_egl_path` and custom Vulkan driver configuration. Their initialization order and lifetime require integrated testing.
6. **Android concurrency:** surface ownership, EGL/Vulkan synchronization, input queue behavior and JNI callbacks are lifecycle-sensitive. Static review and host queue tests do not validate these interactions.
7. **Inherited fork coupling:** the pinned Android fork is a substantial port. Replacing it with stock GLFW is not safe without the complete platform behavior represented by the patch series.
8. **Build-system coupling:** parent CMake previously performed configure-time source rewrites against the submodule. The new root build-wiring patch was not applied to prove it composes with the current CMake state.
9. **Third-party provenance:** preserve GLFW's Zlib license and inherited Android/JNI copyright notices. Do not remove or relicense upstream material based on this handoff.
10. **Experimental status:** the patch series and integration artifacts are review candidates, not a validated production integration.

## 10. Dependencies and prerequisites for future maintainer work

- Agent 2's provider contract, loader backend, adapter and their source patches.
- The exact GLFW fork-derived base and pin documented above.
- Correct patch application order from Agent 3 README and Agent 2 documentation.
- Android NDK and supported ABI toolchains.
- Android Gradle/JNI toolchain.
- Device/emulator coverage for EGL/Vulkan and Android input/lifecycle.
- Retention of the MojoExec isolated-loader path until an independently validated replacement exists.
- License/provenance review before moving inherited Java or native sources.

## 11. Recommended maintainer validation sequence

This is a handoff checklist, not a new task being undertaken by Agent 3:

1. Fetch the current coordination branch and verify all patch artifacts and hashes.
2. Recreate a clean checkout at the exact documented GLFW base/pin.
3. Apply Agent 2 patches in their documented order.
4. Apply Agent 3 patches 0001–0007 to the GLFW tree, then 0008 inside GLFW.
5. Apply Agent 3 patch 0009 from the VoidLauncher root.
6. Run `git apply --check` before each patch, then inspect the final diff and run `git diff --check`.
7. Run Agent 2 provider/adapter host tests and Agent 3 queue tests.
8. Add/run GLFW-side tests for selected loader mode, lease ownership, duplicate release, failed acquire, no-fallback behavior and teardown order.
9. Configure and compile Android native targets for every supported ABI.
10. Build JNI/Gradle and APK; then test renderer startup and the Android lifecycle/input regression matrix.
11. Only after evidence is collected should the maintainer decide whether to integrate into `void-launcher`.

## 12. Preservation and closure declaration

All Agent 3 work products listed in this document are intended to remain preserved on `void-team-coordination`. The official `void-launcher` branch and GLFW submodule pin were left unchanged by Agent 3. No release was created and no history was rewritten.

This document records only evidence present in the final work record. It does not claim that the patch series is integrated, Android-compiled, packaged, or device-tested.

**Agent 3 participation is closed. No additional code, patch, branch, commit, integration, test run or background work will be performed by this agent after this handoff.**
