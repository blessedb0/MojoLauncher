# VOID performance optimization audit

Updated: 2026-12-25

## Scope and honest boundary

The repository contains the Android launcher, native platform bridges, renderer selection/integration and packaging code. It does not contain Mojang's Minecraft Java game source. The launcher downloads Minecraft's version jars at runtime; therefore this repository cannot safely rewrite Minecraft's internal renderer, chunk meshing, entity simulation or Java game loop.

The performance work in this project can target the code we own or maintain around the game: JNI, EGL/Vulkan loading, GLFW/SDL integration, input dispatch, runtime launch, thread policy and packaged native libraries. This audit intentionally does not change Minecraft's in-game video settings, mod settings, render distance or resource-pack settings.

## Verified findings

### 1. Native EGL swap-rate counter — overhead removed from normal builds

The CMake integration previously inserted a call to `clock_gettime(CLOCK_MONOTONIC)`, counter updates and conditional logging at the GLFW EGL buffer-swap boundary. This is useful for profiling, but it ran on every swap even when the user was not actively measuring performance.

The CMake integration has been changed:

- `VOID_ENABLE_FPS_COUNTER` is a CMake option and defaults to `OFF`.
- The injected timing code and `<time.h>` include are compiled only when the option is explicitly enabled.
- The GLFW compile definition is added only when profiling is enabled.

For normal builds this removes the counter's per-swap clock call and arithmetic. It is a small, defensible reduction in overhead, not a claim of a measured FPS increase.

To enable diagnostics in a profiling build, pass `-DVOID_ENABLE_FPS_COUNTER=ON` to CMake. The output measures EGL buffer-swap submissions per second; it is **not guaranteed to equal frames actually displayed by the panel**.

### 2. Renderer setup is startup work, not the frame loop

`GameRenderer.setupEnvironment()` prepares environment variables and logs the chosen renderer before the game starts. `maybeSetupRenderer()` configures the EGL/Vulkan renderer during launch. These methods are not called once per rendered frame in the inspected flow, so removing their startup logging or changing their maps is unlikely to improve steady-state FPS.

The GLES path also exports `VOID_FORCE_GLES_CONTEXT` and `VOID_GLES_VERSION` to handle Android linker-namespace separation. Those are compatibility safeguards and must remain until the native bridge migration is complete.

### 3. GLFW and SDL backends primarily dispatch input and surface lifecycle

The inspected `GLFWBackend` and `SDLBackend` methods forward Android surface, mouse, keyboard, scroll and focus events to the respective native libraries. These are event-driven paths, not the Minecraft render loop itself. Avoid speculative event coalescing or dropping input events without a trace showing input dispatch is a bottleneck.

### 4. Native compiler optimization already exists for Debug

The native CMake configuration already applies `-O2` to Debug native targets while retaining debug symbols. No additional aggressive compiler flags were added. Raising this blindly to `-O3` can increase code size, register pressure and thermal load, and needs benchmark evidence for each ABI/GPU combination.

## Work intentionally not done

- No Minecraft graphics options or mod settings changed.
- No VSync, swap interval or frame cap changed.
- No renderer forced from LTW to GL4ES or vice versa.
- No CPU affinity default changed; big-core pinning can increase heat and trigger thermal throttling on phones.
- No input events were dropped or batched without profiling.
- No proprietary Minecraft game jar was modified.

## Next optimization targets

1. **Measure before changing:** capture repeatable frame-time data on the same phone, Minecraft version, world, renderer and modpack. Record average FPS, frame-time percentiles/1% lows, CPU/GPU utilization, memory pressure and thermal state.
2. **Native launch path:** finish the VOID-owned runtime bridge while preserving EGL/Vulkan namespace handling; this is primarily independence work and must not add work to the frame loop.
3. **Renderer integration:** inspect and profile LTW, GL4ES and Mesa interactions separately. Do not infer that a renderer is faster from its name or API level.
4. **Allocation/GC:** profile Java allocations during gameplay before changing launcher/game bridge classes. Startup allocation reductions do not necessarily improve steady-state FPS.
5. **JNI/event overhead:** instrument high-frequency input paths only if traces show they compete with the render thread.

## Validation gate

Any optimization that changes runtime behavior must be compared against the current known-good build on the same device and workload. Keep the existing renderer/startup path available until a test confirms the replacement. A build passing CI is necessary but not sufficient; gameplay tests and frame-time comparison are required.

## Current result

One production-path overhead was removed: the diagnostic EGL swap counter is disabled by default and can be enabled only for profiling. No quantitative FPS gain has yet been measured. The launcher can optimize its Android/native integration, but modifying Minecraft's internal Java game engine would require access to Mojang's game source, which is not part of this repository.


## Additional VOID-owned runtime work

The optional big-core affinity path was moved from the MojoExec bridge into `libvoidruntime.so`. The launcher preference remains unchanged and continues to control whether it is enabled. The VOID implementation discovers the fastest CPU from Android cpufreq metadata once per process, caches the CPU set, and attempts to pin only the EGL context thread once.

This does not guarantee higher FPS. It preserves the existing opt-in policy while removing the application's affinity control from MojoExec. Pinning can increase heat or cause thermal throttling, so the preference was not forced on.
