# Preliminary KGSL backend code review

Date: 2026-12-26 (follow-up source audit)  
Target: `Vera-Firefly/Mesa26.3.2` source commit `5952a76beeecdf2d1f0c2b5b99af5733645f5a00`  
Patch under review: `361d3b693107cb54553a844984e1ac4241503def`  
Status: **not approved for production; compile evidence only**

This is a static source review. It is not a runtime assessment and does not prove that any issue below reproduces on a device. The patch commit is marked `Generated-by: LLM`, so its implementation must be independently reviewed.

## Follow-up corrections

The first review described the GPU timestamp source as unverified. That wording was too broad and is corrected here:

- KGSL's `KGSL_PERFCOUNTER_GROUP_ALWAYSON` with countable 0 is the Adreno always-on RBBM timer.
- Mesa's shared `fd_ticks_to_ns()` converts that timer at 19.2 MHz.
- Turnip's KGSL backend reads the same group/countable pair, corroborating the intended source.
- Turnip masks the returned value to 32 bits because older KGSL versions may return garbage in the upper 32 bits. The Gallium KGSL path currently stores the full value without that compatibility mask. This is a narrower compatibility concern; the timer source and 19.2 MHz conversion are not inherently unverified.

Relevant source:
- Candidate `src/freedreno/drm/kgsl/kgsl_pipe.c` (`FD_TIMESTAMP`)
- Candidate `src/freedreno/common/freedreno_common.h` (`fd_ticks_to_ns`)
- Candidate `src/freedreno/vulkan/tu_knl_kgsl.cc` (Turnip's KGSL always-on read and upper-bit mask)
- Linux/Android KGSL UAPI defines the perfcounter group and read structures.

## Blocking validation items

### 1. CPU access to imported DMA-BUFs has no cache-coherency bracket

The common `fd_bo_cpu_prep()` path waits for the BO's known fences, then calls the backend `cpu_prep` hook only for shared BOs (unless explicit sync is active). The KGSL hook currently returns success unconditionally.

For KGSL-imported DMA-BUFs, `kgsl_bo_map()` mmaps the imported file descriptor directly. The Linux DMA-BUF userspace contract requires `DMA_BUF_IOCTL_SYNC` START/END around CPU access to a mapped DMA-BUF; this is cache coherency, not a replacement for waiting on GPU fences.

The existing Freedreno BO backend interface has a prep callback but no matching backend CPU-fini callback. Adding only a START ioctl would leave the access bracket incomplete. The correct fix therefore needs an API/lifecycle design that brackets the actual CPU map access (or a proven KGSL-specific equivalent), plus handling of EINTR/EAGAIN. Do not add a one-sided ioctl to `kgsl_bo_cpu_prep()`.

This concern is specifically about imported/shared DMA-BUF CPU mappings. It should not be generalized into a claim that every native KGSL allocation requires DMA-BUF sync.

### 2. `FD_BO_CACHED_COHERENT` is not translated for native KGSL allocations

- The common Freedreno contract says the default caching mode is write-combine and `FD_BO_CACHED_COHERENT` requests the cached/coherent mode.
- The KGSL Gallium `kgsl_bo_new()` currently maps only `FD_BO_GPUREADONLY`; it does not map `FD_BO_CACHED_COHERENT` to KGSL cache flags.
- KGSL UAPI exposes `KGSL_CACHEMODE_WRITEBACK` and `KGSL_MEMFLAGS_IOCOHERENT`.
- Turnip's KGSL allocation path distinguishes host-cached from host-coherent memory: it selects WRITEBACK for host-cached and adds IOCOHERENT for host-coherent.

This is strong evidence that the Gallium backend's current omission is real. However, the exact Gallium mapping must preserve the semantics of `FD_BO_CACHED_COHERENT` and be checked against supported kernel versions; copying Turnip's Vulkan memory-property mapping mechanically would be incorrect because the APIs express different contracts.

### 3. Cache maintenance ioctl semantics still need backend-specific validation

KGSL UAPI exposes both `IOCTL_KGSL_GPUMEM_SYNC_CACHE` (with CLEAN/TO_GPU and INV/FROM_GPU operations) and `IOCTL_KGSL_GPUOBJ_SYNC`. The header describes the former as L2 cache synchronization for memory headed to/from the GPU. These interfaces are not interchangeable with DMA-BUF CPU-access bracketing.

Before implementing cache operations, map each Freedreno BO allocation type to its actual KGSL kernel object and cache policy. Then validate CPU-write→GPU-read and GPU-write→CPU-read visibility on supported Android kernels. Avoid blindly issuing both cache ioctls or assuming they cover imported DMA-BUF CPU cache maintenance.

### 4. Always-on timestamp compatibility needs a focused check

The timer source is corroborated: group ALWAYSON/countable 0, 19.2 MHz. The remaining question is upper-bit compatibility:
- Turnip masks `perf.value & 0xffffffff` and documents garbage in upper bits on older KGSL.
- Gallium's `kgsl_pipe_get_param(FD_TIMESTAMP)` currently returns the full 64-bit value.
- A blanket 32-bit mask in Gallium is not approved here because Gallium exposes an absolute timestamp and wraparound/monotonicity behavior must be considered.

Check the supported KGSL kernel matrix and choose a compatibility-safe representation before changing this code.

## Known incomplete or reduced functionality

- `kgsl_pipe_set_param()` always returns `-1`; current call sites found are system-profiling paths, so this appears to affect profiling rather than ordinary Minecraft rendering.
- `kgsl_bo_madvise()` is a no-op and returns the requested `willneed` value, changing memory-reclamation behavior.
- `kgsl_bo_set_name()` is a no-op, primarily affecting diagnostics.
- `kgsl_pipe_get_param()` supports only a subset of common Freedreno parameters.
- The KGSL device sets `FD_FEATURE_DIRECT_RESET`; the common Gallium context therefore uses the direct reset-status path rather than the otherwise-unimplemented fault-counter query path.
- KGSL contexts request `KGSL_CONTEXT_NO_FAULT_TOLERANCE`. Confirm intent and recovery behavior against target Android kernels.

## Positive findings

- Android EGL explicitly handles `MESA_LOADER_DRIVER_OVERRIDE=kgsl`.
- It opens `/dev/kgsl-3d0`, selects the KGSL DRI driver and bypasses ordinary DRM render-node validation for this path.
- Android window surfaces connect to `NATIVE_WINDOW_API_EGL` and disconnect during cleanup.
- The source advertises direct reset-status support and DMA-BUF import support.
- The candidate fork's external CI compiled all four Android ABIs; this is not a VOID-controlled build.

## Required acceptance tests

1. Validate native and DMA-HEAP BO allocation, mapping, import/export and destruction on real Adreno devices.
2. Verify CPU-to-GPU and GPU-to-CPU visibility for native and imported BOs, including repeated updates, readbacks, staging transfers and shared-resource paths.
3. Verify always-on timestamps are monotonic and converted correctly across the supported KGSL kernel matrix, including upper-bit behavior.
4. Exercise EGL window creation/destruction, context loss, reset status and renderer teardown.
5. Run Minecraft Java with direct Freedreno and Zink/Turnip paths, including resource uploads and readbacks.
6. Repeat on each supported ABI/device class and capture logs plus stability measurements.

**Decision:** retain this source fork as the best current build reference, but do not copy its KGSL patch into production or switch the VOID Mesa source pin until the cache/coherency issues are resolved and the backend is validated on devices. No production source or workflow was changed.


## Additional lifecycle trace — 2026-12-26

A follow-up trace through the common Freedreno BO layer and Gallium transfer path sharpens the DMA-BUF finding.

### What is already synchronized

`fd_bo_cpu_prep()` does more than the KGSL backend comment suggests:
1. flushes deferred submits for the BO;
2. waits all locally tracked GPU fences;
3. for shared BOs using implicit synchronization, calls the backend `cpu_prep` hook.

Therefore the KGSL hook being a no-op does **not** mean the driver skips all GPU-fence waiting. The missing part is the DMA-BUF CPU cache-access protocol, which is distinct from fence completion.

### Why a one-sided `DMA_BUF_IOCTL_SYNC` is wrong

- `kgsl_bo_map()` maps imported DMA-BUF file descriptors with `MAP_SHARED`.
- `kgsl_bo_cpu_prep()` is invoked before CPU access on the shared/implicit-sync path, but currently does nothing.
- The generic Gallium `fd_resource_transfer_unmap()` does not call a backend CPU-fini hook; it only handles staging/upload bookkeeping and releases the transfer.
- `fd_bo_map()` caches and returns a persistent mapping, and other internal Freedreno call sites access mapped BOs outside the Gallium transfer API.

A correct implementation needs a scoped CPU-access lifecycle that covers START and END, with correct READ/WRITE direction and error handling. This likely requires extending the BO backend contract with a matching finish hook and instrumenting the actual map/unmap or scoped-access call sites. It must also account for persistent direct mappings; adding START in `kgsl_bo_cpu_prep()` alone would leave the DMA-BUF access bracket open and is rejected.

### Allocation flags

The common Freedreno flag definition states that the default cache mode is write-combine and `FD_BO_CACHED_COHERENT` requests cached/coherent memory. The candidate `kgsl_bo_new()` currently only translates `FD_BO_GPUREADONLY` and leaves the coherent flag unused for native KGSL allocations.

For `FD_BO_SHARED` or `FD_BO_SCANOUT`, the candidate allocates from `/dev/dma_heap/system` (or legacy ION) and imports the resulting DMA-BUF into KGSL with `flags = 0`; the exporter controls the DMA-BUF allocation/cache properties. Do not assume that KGSL import flags can retroactively change the exporter cache mode.

Turnip's KGSL allocator provides a useful reference for the KGSL cache-mode UAPI: it requests WRITEBACK for host-cached allocations and adds IOCOHERENT for host-coherent allocations. This is evidence for the available controls, not a drop-in mapping for Gallium's distinct `FD_BO_CACHED_COHERENT` contract.

### Required follow-up

1. Trace every CPU mapping/access path for shared/imported BOs, not only `pipe_transfer`.
2. Define a begin/end access contract with READ/WRITE direction, nesting/threading rules, and failure propagation.
3. Implement native KGSL cache-mode translation for coherent BOs and define the exporter policy for DMA-HEAP/ION BOs.
4. Validate visibility in both directions on target KGSL kernels and multiple Adreno generations.
