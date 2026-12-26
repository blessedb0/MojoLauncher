# Preliminary KGSL backend code review

Date: 2026-12-26  
Target: `Vera-Firefly/Mesa26.3.2` source commit `5952a76beeecdf2d1f0c2b5b99af5733645f5a00`  
Patch under review: `361d3b693107cb54553a844984e1ac4241503def`  
Status: **not approved for production; compile evidence only**

This is a static source review of the downstream KGSL Gallium + Android EGL patch. It is not a runtime assessment and does not prove that any issue below reproduces on a device. The patch commit is marked `Generated-by: LLM`, so the implementation must be independently reviewed rather than trusted because its CI build passed.

## Blocking validation items

### 1. CPU/GPU cache synchronization is a no-op

- `src/freedreno/drm/kgsl/kgsl_bo.c:37-42` implements `kgsl_bo_cpu_prep()` as an unconditional success return.
- The same BO implementation allocates shared/scanout buffers from `/dev/dma_heap/system` and maps imported DMA-BUFs directly with `mmap` (`kgsl_bo.c:211-275`, `75-108`).
- The source's KGSL UAPI header defines `KGSL_GPUOBJ_SYNC` and cache-operation structures (`src/freedreno/vulkan/msm_kgsl.h:1479-1507`), but the KGSL Gallium backend does not call that ioctl.
- It also does not issue `DMA_BUF_IOCTL_SYNC` around CPU mappings.

The source comment claims implicit synchronization makes this a no-op. That may be valid for a specific KGSL allocation/cache policy, but the code does not establish that guarantee for both native GPUOBJ allocations and DMA-HEAP imported buffers. Before integration, verify the cache semantics on supported Android kernels and either prove the no-op is correct or implement the required CPU/GPU cache synchronization.

### 2. Requested coherent-cache flags are not visibly honored

- Common Freedreno command-buffer flags include `FD_BO_CACHED_COHERENT` (`src/freedreno/drm/freedreno_priv.h:47`).
- `kgsl_bo_new()` only maps `FD_BO_GPUREADONLY` to a KGSL allocation flag (`kgsl_bo.c:279-309`).
- It does not explicitly select a KGSL cache mode or preserve the common coherent-cache allocation flag.
- The KGSL UAPI header defines write-combine, uncached, write-through and write-back cache modes, plus `KGSL_MEMFLAGS_IOCOHERENT`.

This needs review against the expected cache policy for command buffers and mapped resources. A compile pass cannot validate CPU writes becoming visible to the GPU or GPU writes becoming visible to the CPU.

### 3. GPU timestamp source is unverified

`kgsl_pipe_get_param(FD_TIMESTAMP)` reads `KGSL_PERFCOUNTER_GROUP_ALWAYSON` with the default countable value (`kgsl_pipe.c:105-114`). Gallium consumes `FD_TIMESTAMP` as GPU ticks and converts it through `fd_ticks_to_ns()` (`freedreno_screen.c`); Perfetto also reads it.

The selected counter must be proven to be a monotonic GPU timestamp with the frequency expected by the common conversion path. If it is a generic always-on performance counter, timer queries, timestamp queries, profiling and frame-time measurements may be wrong. Validate the exact KGSL counter semantics on target kernels.

## Known incomplete or reduced functionality

- `kgsl_pipe_set_param()` always returns `-1` (`kgsl_pipe.c:121-126`). The current call sites found are system profiling paths (`FD_SYSPROF`), so this appears to affect profiling rather than ordinary Minecraft rendering.
- `kgsl_bo_madvise()` is a no-op and returns the requested `willneed` value (`kgsl_bo.c:30-35`). This can change memory-reclamation behavior.
- `kgsl_bo_set_name()` is a no-op (`kgsl_bo.c:14-19`), which is primarily diagnostic.
- `kgsl_pipe_get_param()` supports only a subset of the common Freedreno parameters; unsupported values return `-1`.
- The KGSL device sets `FD_FEATURE_DIRECT_RESET` (`kgsl_device.c:31`). The Gallium context uses the direct reset-status path when this feature is set, so the otherwise-unimplemented `FD_CTX_FAULTS` / `FD_GLOBAL_FAULTS` query path is not used during ordinary context initialization.
- KGSL contexts request `KGSL_CONTEXT_NO_FAULT_TOLERANCE` (`kgsl_pipe.c:219-225`). Confirm that this is intentional for the target Android kernels and that recovery behavior is acceptable.

## Positive findings

- The Android EGL path explicitly handles `MESA_LOADER_DRIVER_OVERRIDE=kgsl`.
- It opens `/dev/kgsl-3d0`, selects the `kgsl` DRI driver, and bypasses ordinary DRM render-node validation for this path.
- Android window surfaces connect to `NATIVE_WINDOW_API_EGL` and disconnect during cleanup.
- The device advertises direct reset-status support and DMA-BUF import support.
- The source compiled for all four Android ABIs in its external CI workflow.

## Required acceptance tests

Before treating the patch as production-ready:
1. Validate native and DMA-HEAP BO allocation, mapping, import/export and destruction on real Adreno devices.
2. Verify CPU-to-GPU and GPU-to-CPU visibility under repeated buffer updates, readbacks, staging transfers and shared-resource paths.
3. Confirm GPU timestamps are monotonic and correctly converted to nanoseconds.
4. Exercise EGL window creation/destruction, context loss, reset status and renderer teardown.
5. Run Minecraft Java with the direct Freedreno path and Zink/Turnip path, including resource uploads and readbacks.
6. Repeat on each supported ABI/device class and capture logs plus measured stability results.

**Decision:** retain this source fork as the best current build reference, but do not copy its KGSL patch into production or switch the VOID Mesa source pin until the blocking items above are resolved. No production source or workflow was changed.
