# AGENT 2 — FINAL HANDOFF

**Closure date:** 2026-12-26  
**Agent:** 2 — Native Graphics Runtime Provider / VOID Mesa native runtime infrastructure  
**Repository:** `blessedb0/VoidLauncher`  
**Coordination branch:** `void-team-coordination`  
**Official code branch:** `void-launcher` (not modified by this agent)

## 1. Original responsibility

Agent 2 was responsible for the native graphics runtime provider and the VOID-owned native runtime infrastructure intended to supply graphics-loader modules to the GLFW integration. The responsibility included:

- Defining a VOID-owned provider boundary around native EGL/Vulkan module acquisition.
- Implementing supported public-loader paths without pretending that public Android APIs provide arbitrary private linker namespaces.
- Defining explicit capability and failure behavior for unsupported isolated modes.
- Providing ownership/lifetime semantics for native module handles.
- Publishing a concrete adapter ABI for Agent 3 to review and integrate inside GLFW.
- Supplying host-side tests and technical documentation.
- Preserving existing MojoExec paths for capabilities not replaced and validated.

Agent 2 did not own GLFW internals, Java Runtime, MojoExec replacement, shared build configuration, renderer integration, or the official branch.

## 2. Work produced

### Round 2 — VOID runtime provider and loader backend

The Round 2 patch series added or extended these source paths when applied to the intended source baseline:

- `app_void/src/main/jni/voidruntime/void_runtime_loader_backend.c`
- `app_void/src/main/jni/voidruntime/void_runtime_loader_backend.h`
- `app_void/src/main/jni/voidruntime/void_runtime_provider.c`
- Associated provider declarations and host fixture files carried by the patch series.

Implemented behavior in that patch series:

- EGL app-namespace loading through public `dlopen(path, RTLD_NOW | RTLD_LOCAL)`.
- Explicit `libEGL.so` selection or an absolute lexically normalized library path.
- Explicit system Vulkan loading through `dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL)`.
- Provider ABI-v1 validation and rejection of unknown capability bits.
- Rejection of driver/search/QGL parameters in system Vulkan mode.
- Capability advertisement limited to EGL app namespace and system Vulkan loader.
- Explicit fail-closed errors for EGL isolated namespace and custom isolated Vulkan modes.
- Release callbacks that close provider-owned dynamic-loader handles.
- No private Android linker introspection, fabricated namespace handles, or silent downgrade from isolation to a weaker mode.

Unsupported functionality intentionally remained unsupported: arbitrary isolated linker namespaces, custom isolated Mesa driver loading, private linker hooks, and QGL interception. MojoExec was not removed.

### Round 3 — concrete VOID adapter ABI

The Round 3 patch series added:

- `app_void/src/main/jni/voidruntime/void_glfw_loader_adapter.h`
- `app_void/src/main/jni/voidruntime/void_glfw_loader_adapter.c`
- `app_void/src/test/native/voidruntime_adapter/void_glfw_loader_adapter_test.c`
- `app_void/src/test/native/voidruntime_adapter/fake_loader.c`
- `app_void/src/test/native/voidruntime_adapter/run-host-tests.sh`

These paths are contained in published patches. They were **not applied to the official source branch**.

The adapter API defines:

- Adapter create, configure, initialize, shutdown, and destroy.
- EGL acquisition and Vulkan acquisition.
- Explicit EGL modes: app namespace and isolated namespace.
- Explicit Vulkan modes: system loader and custom isolated driver.
- A borrowed native module pointer plus a unique opaque lease token for every successful acquisition.
- Release by lease token, never by raw native pointer.
- Independent leases even if two acquisitions return the same native pointer.
- Duplicate-release detection through lease tombstones retained until adapter destruction.
- Shutdown refusal while active leases remain.
- Immutable copied configuration after configure.
- Bounded diagnostic strings and distinct adapter error codes.
- Mutex serialization of adapter/provider operations.
- Fail-closed behavior for unsupported isolated modes; no silent fallback.

The documented intended lifecycle is:

1. Create adapter.
2. Configure adapter before `glfwInit()`.
3. Initialize adapter.
4. Acquire native modules and retain each returned lease alongside its borrowed pointer.
5. Destroy GLFW renderer/EGL/Vulkan resources and terminate GLFW.
6. Release every acquired lease exactly once.
7. Shut down provider/adapter.
8. Destroy adapter.

The GLFW side must not call its ordinary `dlclose` path on provider-owned borrowed pointers. The application owner must shut down the adapter only after GLFW has terminated and all leases have been released.

## 3. Exact published patch and documentation paths

All paths below are on `void-team-coordination` under `docs/team/patches/agent-2/` unless otherwise stated.

### Round 2

- `0002a-void-runtime-loader.patch`
- `0002b-void-runtime-loader-tests.patch`
- `0002c-void-runtime-loader-lifecycle-tests.patch`

### Round 3

- `0003a-void-glfw-loader-adapter.patch`
- `0003b-void-glfw-loader-lease-tombstones.patch`
- `0003c-void-glfw-loader-adapter-tests.patch`

### Maintained documentation

- `docs/team/patches/agent-2/README.md`
- `docs/team/reports/agent-2.md`
- This closure report: `docs/team/closure/AGENT-2-FINAL-HANDOFF.md`

No patch was intentionally deleted or replaced by a simplified implementation. The Round 3 tombstone patch received hunk-count corrections during publication; the final published patch is the one named above.

## 4. Commits and hashes

### Round 2 publication

The previously recorded Round 2 artifact commits are:

- `14b07df520def6f79c67c3c1c8dd19de7cb67ff9` — coordination branch state recorded after Round 2 publication.
- Patch blob `0002a`: `a141b2542e23baee8d3c36df307ed5ab75ceee76`.
- Patch blob `0002b`: `3ea634d91137722a1009581753a2991af4545799`.
- Patch blob `0002c`: `cdcfc6055f87ec7c72ce8694d69511e9e7a59976`.
- README blob: `6b9c6c9fe97301e9744a4d79f4ac9661d3e9ca6c`.
- Report blob: `bf1d256cd4b206cf63916700e1cf5a43213e8ed1`.

### Round 3 publication

- `c9aebcbde547bd04d1d838c8cc5414d70bdb3068` — publishes `0003a`.
- `36cfd764406696fda026ac7cbec541536e832100` — initial `0003b) tombstone patch.
- `924b6d6bc7abca445ef2143fedd00956a030af95` — publishes `0003c` tests.
- `40c48fb39df4f2140d9ff583bd3a6534d4296132` — first correction to `0003b`.
- `a3d7e71e31ecfad3d7deb4cb59fc51e1f931c37f` — second correction to `0003b`.
- `71e8f67cd438ff549fa51124e2e82872bb3d9930` — final recorded Agent 2 implementation/documentation commit and coordination branch HEAD before this closure report.

The Round 3 patch blob IDs last inspected were:

- `0003a`: `e4a1ca24e745f2b40a4c55caaed56cc3c7df3342`.
- `0003b`: `779284b8b83577a8b41080b5e91da3a988552de9`.
- `0003c`: `368d7cd3fc6ab286c4f110453ee82e2a9d624db9`.

Documentation update commits:

- `60b551da917db648b3ab1ff205188a64add9b7b1` — Round 3 README update.
- `af2d450137851f66237053a9010dfc640ea57f72` — Round 3 Agent 2 report update.

**Important:** The GitHub publication history contains several successive commits because each patch and subsequent correction/documentation update was published separately. The hash `71e8f67...` is the last Agent 2 implementation-related commit before this administrative closure report. The closure report publication itself creates one additional documentation-only commit.

## 5. Tests actually executed and results

### Round 2 — executed host validation

The Round 2 report records the following completed checks:

- GCC `cc` 14.2, strict C11 compilation.
- Clang 17, strict C11 compilation.
- AddressSanitizer and UndefinedBehaviorSanitizer runs.
- CMake 3.31.6 with Ninja.
- CTest: 2/2 tests passed.
- Fake EGL/Vulkan shared-library fixtures.
- Symbol lookup and handle lifetime/release behavior.
- Path validation and fail-closed cases.
- Deterministic missing-Vulkan behavior through a `dlopen` wrapper.
- Clean patch replay for the Round 2 series, with `git apply --check` before each application and `git diff --check`.
- Shell syntax checks.

These results apply to the Round 2 provider/backend and its test fixture. They do not establish Round 3 adapter correctness or Android/GLFW integration.

### Round 3 — limited static patch inspection only

- The published Round 3 patch files were retrieved from GitHub.
- A local structural inspection of unified-diff hunk counts was performed after correcting the tombstone patch.
- The final inspected hunk counts were internally consistent.

This is **not** equivalent to `git apply --check`, compilation, or running the tests.

### Not executed for Round 3

- Round 3 host test runner.
- GCC or Clang compilation of the adapter.
- ASan/UBSan or other sanitizer run for the adapter.
- CMake/CTest integration of the adapter.
- `git apply --check` against a clean checkout of the actual source baseline.
- Reverse-apply verification.
- Android NDK compilation for arm64-v8a, armeabi-v7a, x86, or x86_64.
- APK build.
- GLFW integration build.
- Minecraft renderer startup.
- Device testing.

The previous environment check found `ANDROID_NDK_HOME` and `ANDROID_NDK_ROOT` unset. The Android ABI runner exited with status 2 and reported that the NDK was unavailable. A prior attempt to obtain a local GitHub checkout also failed due to DNS resolution. These are environment limitations, not successful validation.

## 6. Compatibility actually demonstrated

| Area | Evidence / status |
|---|---|
| Round 2 provider host code | Compiled and tested on the recorded host toolchain |
| Round 2 CTest fixture | 2/2 passed |
| Round 2 ASan/UBSan | Executed and recorded as passing |
| Round 2 patch replay | Clean replay recorded |
| Round 3 adapter source | Published as patch; not compiled |
| Round 3 adapter tests | Published; not executed |
| Android ABIs | Not compiled |
| GLFW integration | Not implemented by Agent 2; awaiting Agent 3 review/integration |
| Mesa custom isolated driver | Not supported by this provider backend |
| Private Android linker namespace | Not implemented |
| QGL/private linker hooks | Not implemented |
| APK / device / Minecraft runtime | Not validated by Agent 2 |

The provider must not be described as a complete Mesa replacement. The system Vulkan loader is not equivalent to loading a custom Mesa Vulkan driver in an isolated namespace.

## 7. Known issues, incomplete work, and risks

1. **Round 3 adapter remains uncompiled and unexecuted.** The code and tests are a reviewable implementation proposal, not a validated integration.
2. **Patch applicability remains unverified.** Structural hunk-count checks passed, but the series still requires clean-checkout `git apply --check`, sequential application, `git diff --check`, and reverse-apply verification.
3. **Provider ABI compatibility must be checked against the exact source baseline.** The adapter calls provider functions and enum names from the Round 2 provider. The maintainer must replay Round 2 first and compile Round 3 against that exact result.
4. **Adapter initialization/configuration details require review.** Agent 3 should verify the adapter's configuration semantics, provider lifecycle, cleanup after partial initialization, and exact call ordering before adopting the interface.
5. **Lease ownership is a cross-component contract.** GLFW must preserve each opaque lease token beside its borrowed module pointer. Calling ordinary `dlclose` on the borrowed pointer would violate ownership.
6. **Shutdown ordering is mandatory.** All GLFW-owned resources and loader users must be destroyed, GLFW must be terminated, and every lease must be released before adapter shutdown.
7. **Threading contract needs integration-level review.** Adapter operations are mutex-serialized. Provider callbacks must not re-enter the adapter while its mutex is held. GLFW and application shutdown sequencing must avoid deadlocks and use-after-free.
8. **Isolated modes intentionally fail.** The public backend currently supports only EGL app namespace and explicit system Vulkan. It does not provide isolated EGL or a custom isolated Vulkan driver.
9. **MojoExec remains necessary for unsupported functionality.** Do not remove it or redirect its isolated-mode callsites to the weaker public loader.
10. **No Android compatibility claim is established.** NDK/API-level behavior, linker behavior, ABI differences, and runtime library availability remain unverified.
11. **No performance claim is established.** No FPS or rendering-performance measurements were performed by Agent 2.

## 8. Dependencies and ownership boundaries

### Required components

- Round 2 VOID runtime provider/backend.
- Existing native build configuration that compiles the provider sources.
- Android NDK for Android ABI validation.
- GLFW platform loader integration owned by Agent 3.
- Application lifecycle owner responsible for configuring before GLFW initialization and shutting down after GLFW termination.
- Existing MojoExec paths for isolated EGL/custom Mesa/QGL functionality not supplied by the public provider.

### Explicitly not modified by Agent 2

- GLFW-owned source files or Agent 3 patches.
- Java Runtime / Agent 1 files.
- MojoExec implementation and JNI callsites.
- Shared CMake configuration.
- Gradle files.
- Renderer integration and shared lifecycle.
- Submodule pins.
- Official `void-launcher` source branch.

## 9. Required continuation steps for the maintainer

1. Preserve the current coordination branch and all published commits.
2. Replay the Round 2 patch series onto the exact intended clean source baseline.
3. Apply Round 3 patches in order: `0003a`, `0003b`, `0003c`; run `git apply --check` before each patch.
4. Run `git diff --check`, compile the adapter with strict GCC and Clang flags, execute the host runner, and run ASan/UBSan.
5. Review/fix any API or implementation defects discovered by compilation and tests, retaining the original published patches and history.
6. Ask Agent 3 / the maintainer to review and explicitly accept the ABI before any GLFW-owned integration is merged.
7. In GLFW, retain the lease token for every acquired provider-owned module; do not use generic `dlclose` on borrowed pointers; propagate isolation-required errors without fallback; release leases after the relevant GLFW resources are destroyed.
8. Validate initialization and shutdown ordering across repeated launch/terminate cycles and concurrent loader use.
9. Build all supported Android ABIs with the project NDK/toolchain and validate on actual devices.
10. Keep MojoExec enabled for isolated modes until an alternative implementation has equivalent tested behavior.
11. Only after integration and real Mesa/runtime validation should project independence or capability percentages be increased.

## 10. Final preservation and closure statement

Agent 2's source implementations, tests, scripts, patches, documentation, and commit history are preserved in the published coordination-branch artifacts listed above. No official branch merge was performed. No branch, commit, patch, or historical file was deleted. No release was created.

**Last Agent 2 implementation-related commit:** `71e8f67cd438ff549fa51124e2e82872bb3d9930`  
**Branch preserved:** `void-team-coordination`  
**Official branch left unchanged by Agent 2:** `void-launcher`  
**Final validation state:** Round 2 host validation recorded; Round 3 adapter published but not compiled or executed; Android, GLFW, APK, and device integration not validated.

This report is the formal handoff. Agent 2's active development participation is closed. No further implementation, patch modification, commit, branch change, integration, or background development will be performed by this agent.
