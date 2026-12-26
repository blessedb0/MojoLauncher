
cmake_minimum_required(VERSION 3.22.1)

# Keep per-frame FPS instrumentation out of normal builds. Enable explicitly for profiling.
option(VOID_ENABLE_FPS_COUNTER "Enable native EGL swap-rate logging for profiling" OFF)

# Optimize native hot paths in debug APKs without removing debug symbols.
# This covers GLFW/EGL, SDL and JNI bridge code used while Minecraft is running.
add_compile_options("$<$<CONFIG:Debug>:-O2>") # VOID_DEBUG_NATIVE_OPTIMIZATION

# Will be useful to speedup builds on Github Actions
find_program(CCACHE_PROGRAM ccache NO_CACHE)
if(CCACHE_PROGRAM)
	set(CMAKE_C_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
	set(CMAKE_CXX_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
	message(STATUS "Using ccache: ${CCACHE_PROGRAM}")
endif()

# Verify the exact native dependency revisions before applying VOID's source
# integrations. This prevents silently patching an unexpected upstream layout.
function(void_require_submodule_revision submodule_path expected_revision)
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/${submodule_path}" rev-parse HEAD
        RESULT_VARIABLE revision_result
        OUTPUT_VARIABLE actual_revision
        OUTPUT_STRIP_TRAILING_WHITESPACE
        ERROR_QUIET
    )
    if(NOT revision_result EQUAL 0)
        message(FATAL_ERROR
            "VOID native dependency check: cannot read git revision for '${submodule_path}'. "
            "Initialize repository submodules before configuring CMake.")
    endif()
    if(NOT actual_revision STREQUAL expected_revision)
        message(FATAL_ERROR
            "VOID native dependency check: '${submodule_path}' is at ${actual_revision}, "
            "but this integration was reviewed for ${expected_revision}. "
            "Review and update the native integration before changing this pin.")
    endif()
    message(STATUS "VOID native dependency verified: ${submodule_path} @ ${actual_revision}")
endfunction()

void_require_submodule_revision("glfw" "7a6c6ceb51f20cd0db84dec2914ac1a0237051f6")
void_require_submodule_revision("mojoexec" "9ec4b836e93900135bad823eaac16ebc81cf6b98")
void_require_submodule_revision("sdl" "c63845bd49c5a7667d1de0f6134f85ed1ccc8889")

# Apply the reviewed MojoExec-to-VOID state migration against the exact submodule pin.
set(VOID_MOJOEXEC_PATCH_FILE "${CMAKE_CURRENT_LIST_DIR}/patches/mojoexec-void-runtime-bridge.patch")
execute_process(
    COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/mojoexec" apply --unidiff-zero --reverse --check "${VOID_MOJOEXEC_PATCH_FILE}"
    RESULT_VARIABLE VOID_MOJOEXEC_PATCH_ALREADY_APPLIED
    OUTPUT_QUIET
    ERROR_QUIET
)
if(NOT VOID_MOJOEXEC_PATCH_ALREADY_APPLIED EQUAL 0)
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/mojoexec" apply --unidiff-zero --check "${VOID_MOJOEXEC_PATCH_FILE}"
        RESULT_VARIABLE VOID_MOJOEXEC_PATCH_CHECK
        OUTPUT_QUIET
        ERROR_QUIET
    )
    if(NOT VOID_MOJOEXEC_PATCH_CHECK EQUAL 0)
        message(FATAL_ERROR "VOID MojoExec state migration patch does not apply to the pinned source revision")
    endif()
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/mojoexec" apply --unidiff-zero "${VOID_MOJOEXEC_PATCH_FILE}"
        RESULT_VARIABLE VOID_MOJOEXEC_PATCH_RESULT
    )
    if(NOT VOID_MOJOEXEC_PATCH_RESULT EQUAL 0)
        message(FATAL_ERROR "Failed to apply VOID MojoExec state migration patch")
    endif()
endif()


# ------ VOID runtime integration (MojoExec backend; replacement pending) ------

add_subdirectory(mojoexec)

# VOID-owned CPU affinity bridge. The existing launcher preference controls this;
# the bridge only applies affinity when GLFW makes the EGL context current.
add_library(voidruntime SHARED
        voidruntime/void_runtime_affinity.c
        voidruntime/void_runtime_gles_client.c
        voidruntime/void_runtime_gles_client_jni.c
        voidruntime/void_runtime_display.c
        voidruntime/void_runtime_display_jni.c
        voidruntime/void_runtime_paths.c
        voidruntime/void_runtime_paths_jni.c
        voidruntime/void_runtime_vulkan_config.c
        voidruntime/void_runtime_vulkan_config_jni.c
        voidruntime/void_runtime_provider.c
        voidruntime/void_runtime_loader_backend.c
        voidruntime/void_glfw_loader_adapter.c
)
target_include_directories(voidruntime PUBLIC "${CMAKE_CURRENT_LIST_DIR}/voidruntime")
target_link_libraries(voidruntime PRIVATE log dl)
# MojoExec will consume the native-library path from VOID-owned runtime state.
target_include_directories(mojoexec PRIVATE "${CMAKE_CURRENT_LIST_DIR}/voidruntime")
target_link_libraries(mojoexec PRIVATE voidruntime)



# Give Minecraft's F3 display entry the actual VOID monitor identity.
# The Android backend exposes one synthetic monitor; its name is read by
# GLFW's glfwGetMonitorName(), which Minecraft displays beside the resolution.
set(VOID_GLFW_ANDROID_MONITOR_SOURCE "${CMAKE_CURRENT_LIST_DIR}/glfw/src/android_monitor.c")
file(READ "${VOID_GLFW_ANDROID_MONITOR_SOURCE}" VOID_GLFW_ANDROID_MONITOR_CONTENT)
if(NOT VOID_GLFW_ANDROID_MONITOR_CONTENT MATCHES "VOID_ANDROID_MONITOR_NAME")
    string(REPLACE
        "\"Android SuperNoop 0\""
        "\"Void Laucher\" /* VOID_ANDROID_MONITOR_NAME */"
        VOID_GLFW_ANDROID_MONITOR_CONTENT
        "${VOID_GLFW_ANDROID_MONITOR_CONTENT}")
endif()
if(NOT VOID_GLFW_ANDROID_MONITOR_CONTENT MATCHES "VOID_ANDROID_MONITOR_NAME")
    message(FATAL_ERROR "VOID F3 identity fix: failed to set the Android monitor name")
endif()
file(WRITE "${VOID_GLFW_ANDROID_MONITOR_SOURCE}" "${VOID_GLFW_ANDROID_MONITOR_CONTENT}")
message(STATUS "VOID: GLFW Android monitor name set to Void Laucher")


# Move display mode metadata out of MojoExec. GLFW's synthetic Android monitor
# reads this small VOID-owned state block; it is not a graphics setting and
# does not change the requested Minecraft window dimensions.
set(VOID_GLFW_ANDROID_MONITOR_SOURCE "${CMAKE_CURRENT_LIST_DIR}/glfw/src/android_monitor.c")
file(READ "${VOID_GLFW_ANDROID_MONITOR_SOURCE}" VOID_GLFW_ANDROID_MONITOR_CONTENT)
if(NOT VOID_GLFW_ANDROID_MONITOR_CONTENT MATCHES "VOID_DISPLAY_PARAMS_HEADER")
    string(REPLACE
        [=[#include "mojoexec.h"]=]
        [=[#include "void_runtime_display.h" /* VOID_DISPLAY_PARAMS_HEADER */]=]
        VOID_GLFW_ANDROID_MONITOR_CONTENT
        "${VOID_GLFW_ANDROID_MONITOR_CONTENT}")
endif()
if(NOT VOID_GLFW_ANDROID_MONITOR_CONTENT MATCHES "VOID_DISPLAY_PARAMS_HEADER")
    message(FATAL_ERROR "VOID display bridge: failed to replace GLFW MojoExec header dependency")
endif()
if(NOT VOID_GLFW_ANDROID_MONITOR_CONTENT MATCHES "VOID_DISPLAY_PARAMS_READ")
    string(REPLACE
        [=[    mode.width = mojoexec_renderspec.disp_width;
    mode.height = mojoexec_renderspec.disp_height;]=]
        [=[    const void_runtime_display_params_t display = void_runtime_get_display_params();
    mode.width = display.width;
    mode.height = display.height; /* VOID_DISPLAY_PARAMS_READ */]=]
        VOID_GLFW_ANDROID_MONITOR_CONTENT
        "${VOID_GLFW_ANDROID_MONITOR_CONTENT}")
    string(REPLACE
        "    mode.refreshRate = (int) mojoexec_renderspec.disp_hz;"
        "    mode.refreshRate = (int) display.refresh_rate;"
        VOID_GLFW_ANDROID_MONITOR_CONTENT
        "${VOID_GLFW_ANDROID_MONITOR_CONTENT}")
endif()
if(NOT VOID_GLFW_ANDROID_MONITOR_CONTENT MATCHES "VOID_DISPLAY_PARAMS_READ")
    message(FATAL_ERROR "VOID display bridge: failed to migrate GLFW monitor dimensions")
endif()
file(WRITE "${VOID_GLFW_ANDROID_MONITOR_SOURCE}" "${VOID_GLFW_ANDROID_MONITOR_CONTENT}")
message(STATUS "VOID: GLFW Android monitor metadata now comes from voidruntime")

# ------   GLFW   ------

# LTW uses a translated EGL renderable marker for GLES 3. Keep this rewrite
# idempotent because Gradle configures the shared submodule once per ABI.
set(VOID_GLFW_EGL_SOURCE "${CMAKE_CURRENT_LIST_DIR}/glfw/src/egl_context.c")
file(READ "${VOID_GLFW_EGL_SOURCE}" VOID_GLFW_EGL_CONTENT)
if(NOT VOID_GLFW_EGL_CONTENT MATCHES "VOID_LTW_GLES3_CONFIG")
    string(REPLACE
        "apiBit = EGL_OPENGL_ES2_BIT;"
        "if (ctxconfig->major >= 3) {
            apiBit = EGL_OPENGL_BIT; // LTW-translated GLES 3 config [VOID_LTW_GLES3_CONFIG]
        } else {
            apiBit = EGL_OPENGL_ES2_BIT;
        }"
        VOID_GLFW_EGL_CONTENT
        "${VOID_GLFW_EGL_CONTENT}")
endif()
if(NOT VOID_GLFW_EGL_CONTENT MATCHES "VOID_LTW_GLES3_CONFIG")
    message(FATAL_ERROR "VOID EGL fix: failed to select the LTW GLES 3 EGL config")
endif()
file(WRITE "${VOID_GLFW_EGL_SOURCE}" "${VOID_GLFW_EGL_CONTENT}")
message(STATUS "VOID: GLFW selects LTW's translated GLES 3 renderable marker")

# Add a lightweight native frame-submission counter at the EGL swap boundary.
# It reports submitted buffer swaps per second (not guaranteed displayed FPS).
set(VOID_GLFW_FPS_SOURCE "${CMAKE_CURRENT_LIST_DIR}/glfw/src/egl_context.c")
file(READ "${VOID_GLFW_FPS_SOURCE}" VOID_GLFW_FPS_CONTENT)
if(NOT VOID_GLFW_FPS_CONTENT MATCHES "VOID_NATIVE_FPS_COUNTER")
    string(REPLACE
        "#include <assert.h>"
        [=[#include <assert.h>
#if defined(VOID_ENABLE_FPS_COUNTER)
#include <time.h>
#endif]=]
        VOID_GLFW_FPS_CONTENT
        "${VOID_GLFW_FPS_CONTENT}")
    string(REPLACE
        "    eglSwapBuffers(_glfw.egl.display, window->context.egl.surface);"
        [=[    eglSwapBuffers(_glfw.egl.display, window->context.egl.surface);
#if defined(VOID_ENABLE_FPS_COUNTER)
    /* VOID_NATIVE_FPS_COUNTER: profiling-only; no per-frame clock call in normal builds. */
    {
        static struct timespec void_fps_window_start = {0, 0};
        static unsigned long void_fps_frames = 0;
        struct timespec void_fps_now;
        if (clock_gettime(CLOCK_MONOTONIC, &void_fps_now) == 0) {
            if (void_fps_window_start.tv_sec == 0 &&
                void_fps_window_start.tv_nsec == 0) {
                void_fps_window_start = void_fps_now;
            }
            ++void_fps_frames;
            const long void_fps_elapsed_ns =
                (void_fps_now.tv_sec - void_fps_window_start.tv_sec) * 1000000000L +
                (void_fps_now.tv_nsec - void_fps_window_start.tv_nsec);
            if (void_fps_elapsed_ns >= 1000000000L) {
                const double void_fps_value =
                    (double) void_fps_frames * 1000000000.0 /
                    (double) void_fps_elapsed_ns;
                fprintf(stderr, "[VOID FPS] %.1f EGL swaps/s\\n", void_fps_value);
                void_fps_frames = 0;
                void_fps_window_start = void_fps_now;
            }
        }
    }
#endif]=]
        VOID_GLFW_FPS_CONTENT
        "${VOID_GLFW_FPS_CONTENT}")
endif()
if(NOT VOID_GLFW_FPS_CONTENT MATCHES "VOID_NATIVE_FPS_COUNTER")
    message(FATAL_ERROR "VOID FPS counter: failed to instrument the EGL swap path")
endif()
file(WRITE "${VOID_GLFW_FPS_SOURCE}" "${VOID_GLFW_FPS_CONTENT}")
message(STATUS "VOID: native EGL frame-submission counter enabled")

# GLFW normally omits desktop OpenGL context flags for an ES client. LTW's
# context bridge checks the forward-compatible bit before accepting GL 3.0.
# Emit that bit only when the Android backend explicitly marks a forced GLES
# context as forward-compatible; GLES 2 / GL4ES remains unchanged.
set(VOID_GLFW_EGL_CONTEXT_SOURCE "${CMAKE_CURRENT_LIST_DIR}/glfw/src/egl_context.c")
file(READ "${VOID_GLFW_EGL_CONTEXT_SOURCE}" VOID_GLFW_EGL_CONTEXT_CONTENT)

# Move optional big-core affinity out of MojoExec and into the VOID bridge.
if(NOT VOID_GLFW_EGL_CONTEXT_CONTENT MATCHES "VOID_RUNTIME_AFFINITY_HEADER")
    string(REPLACE
        [=[#include "mojoexec.h"]=]
        [=[#include "mojoexec.h"
#include "void_runtime_affinity.h" /* VOID_RUNTIME_AFFINITY_HEADER */]=]
        VOID_GLFW_EGL_CONTEXT_CONTENT
        "${VOID_GLFW_EGL_CONTEXT_CONTENT}")
endif()
if(NOT VOID_GLFW_EGL_CONTEXT_CONTENT MATCHES "VOID_RUNTIME_AFFINITY_CALL")
    string(REPLACE
        "mojoexec_make_bigcore_affine();"
        "void_runtime_make_big_core_affine(); /* VOID_RUNTIME_AFFINITY_CALL */"
        VOID_GLFW_EGL_CONTEXT_CONTENT
        "${VOID_GLFW_EGL_CONTEXT_CONTENT}")
endif()
if(NOT VOID_GLFW_EGL_CONTEXT_CONTENT MATCHES "VOID_RUNTIME_AFFINITY_HEADER" OR
   NOT VOID_GLFW_EGL_CONTEXT_CONTENT MATCHES "VOID_RUNTIME_AFFINITY_CALL")
    message(FATAL_ERROR "VOID runtime bridge: failed to redirect GLFW CPU-affinity hook")
endif()
if(NOT VOID_GLFW_EGL_CONTEXT_CONTENT MATCHES "VOID_LTW_GLES_FC_CONTEXT")
    string(REPLACE
        "        if (ctxconfig->client == GLFW_OPENGL_API)"
        "        /* VOID_LTW_GLES_FC_CONTEXT: LTW requires FC for GL 3.0. */\n        if (ctxconfig->client == GLFW_OPENGL_API ||\n            (ctxconfig->client == GLFW_OPENGL_ES_API && ctxconfig->forward))"
        VOID_GLFW_EGL_CONTEXT_CONTENT
        "${VOID_GLFW_EGL_CONTEXT_CONTENT}")
endif()
if(NOT VOID_GLFW_EGL_CONTEXT_CONTENT MATCHES "VOID_LTW_GLES_FC_CONTEXT")
    message(FATAL_ERROR "VOID EGL fix: failed to emit forward-compatible attributes for LTW GLES")
endif()
file(WRITE "${VOID_GLFW_EGL_CONTEXT_SOURCE}" "${VOID_GLFW_EGL_CONTEXT_CONTENT}")
message(STATUS "VOID: GLFW passes LTW's GLES 3 forward-compatible context flag")

# Apply a VOID-maintained patch that removes GLFW's dependency on MojoExec
# render-spec fields for GLES context selection. GameRenderer exports these
# process-wide variables before maybeSetupRenderer() is called.
set(VOID_GLFW_GLES_PATCH_FILE "${CMAKE_CURRENT_LIST_DIR}/patches/glfw-gles-env.patch")
execute_process(
    COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply --reverse --check "${VOID_GLFW_GLES_PATCH_FILE}"
    RESULT_VARIABLE VOID_GLFW_GLES_PATCH_ALREADY_APPLIED
    OUTPUT_QUIET
    ERROR_QUIET
)
if(NOT VOID_GLFW_GLES_PATCH_ALREADY_APPLIED EQUAL 0)
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply --check "${VOID_GLFW_GLES_PATCH_FILE}"
        RESULT_VARIABLE VOID_GLFW_GLES_PATCH_CHECK
        OUTPUT_QUIET
        ERROR_QUIET
    )
    if(NOT VOID_GLFW_GLES_PATCH_CHECK EQUAL 0)
        message(FATAL_ERROR "VOID GLFW GLES patch does not apply to the pinned Android backend")
    endif()
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply "${VOID_GLFW_GLES_PATCH_FILE}"
        RESULT_VARIABLE VOID_GLFW_GLES_PATCH_RESULT
    )
    if(NOT VOID_GLFW_GLES_PATCH_RESULT EQUAL 0)
        message(FATAL_ERROR "Failed to apply VOID GLFW GLES context patch")
    endif()
endif()
message(STATUS "VOID: GLFW GLES context selection uses VOID process configuration")

# Replace the non-isolated GLES client preload path with the VOID-owned loader.
# System ANGLE keeps the MojoExec namespace path until the namespace backend is replaced.
set(VOID_GLFW_GLES_CLIENT_PATCH_FILE "${CMAKE_CURRENT_LIST_DIR}/patches/glfw-void-gles-client-loader.patch")
execute_process(
    COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply --reverse --check "${VOID_GLFW_GLES_CLIENT_PATCH_FILE}"
    RESULT_VARIABLE VOID_GLFW_GLES_CLIENT_PATCH_ALREADY_APPLIED
    OUTPUT_QUIET
    ERROR_QUIET
)
if(NOT VOID_GLFW_GLES_CLIENT_PATCH_ALREADY_APPLIED EQUAL 0)
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply --check "${VOID_GLFW_GLES_CLIENT_PATCH_FILE}"
        RESULT_VARIABLE VOID_GLFW_GLES_CLIENT_PATCH_CHECK
        OUTPUT_QUIET
        ERROR_QUIET
    )
    if(NOT VOID_GLFW_GLES_CLIENT_PATCH_CHECK EQUAL 0)
        message(FATAL_ERROR "VOID GLES client patch does not apply to the pinned GLFW revision")
    endif()
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply "${VOID_GLFW_GLES_CLIENT_PATCH_FILE}"
        RESULT_VARIABLE VOID_GLFW_GLES_CLIENT_PATCH_RESULT
    )
    if(NOT VOID_GLFW_GLES_CLIENT_PATCH_RESULT EQUAL 0)
        message(FATAL_ERROR "Failed to apply VOID GLES client patch")
    endif()
endif()
message(STATUS "VOID: GLFW can acquire the GLES client through the VOID runtime bridge")

# Apply the reviewed provider/lease bridge after all existing GLFW GLES adaptations.
set(VOID_GLFW_PROVIDER_PATCH_FILE "${CMAKE_CURRENT_LIST_DIR}/patches/glfw-void-provider-loader.patch")
execute_process(
    COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply --reverse --check "${VOID_GLFW_PROVIDER_PATCH_FILE}"
    RESULT_VARIABLE VOID_GLFW_PROVIDER_PATCH_ALREADY_APPLIED
    OUTPUT_QUIET
    ERROR_QUIET
)
if(NOT VOID_GLFW_PROVIDER_PATCH_ALREADY_APPLIED EQUAL 0)
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply --check "${VOID_GLFW_PROVIDER_PATCH_FILE}"
        RESULT_VARIABLE VOID_GLFW_PROVIDER_PATCH_CHECK
        OUTPUT_QUIET
        ERROR_QUIET
    )
    if(NOT VOID_GLFW_PROVIDER_PATCH_CHECK EQUAL 0)
        message(FATAL_ERROR "VOID GLFW provider patch does not apply to the pinned post-GLES source")
    endif()
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/glfw" apply "${VOID_GLFW_PROVIDER_PATCH_FILE}"
        RESULT_VARIABLE VOID_GLFW_PROVIDER_PATCH_RESULT
    )
    if(NOT VOID_GLFW_PROVIDER_PATCH_RESULT EQUAL 0)
        message(FATAL_ERROR "Failed to apply VOID GLFW provider patch")
    endif()
endif()
message(STATUS "VOID: GLFW EGL/Vulkan use VOID provider leases; isolated paths remain MojoExec-owned")



set(GLFW_BUILD_WAYLAND  OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_X11      OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_ANDROID  ON  CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL        OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS   ON  CACHE BOOL "" FORCE)

add_subdirectory(glfw)
target_link_libraries(glfw PRIVATE voidruntime)

target_compile_options(glfw PRIVATE -Wno-nullability-completeness)

if(VOID_ENABLE_FPS_COUNTER)
    target_compile_definitions(glfw PRIVATE VOID_ENABLE_FPS_COUNTER=1)
    message(STATUS "VOID: native EGL swap-rate profiling enabled (adds per-frame timing overhead)")
else()
    message(STATUS "VOID: native EGL swap-rate profiling disabled")
endif()

# ------   SDL   ------

set(SDL_SHARED       ON CACHE BOOL "" FORCE)
set(SDL_VIDEO        ON CACHE BOOL "" FORCE)
set(SDL_AUDIO		 ON CACHE BOOL "" FORCE)
set(SDL_STATIC       OFF CACHE BOOL "" FORCE)
set(SDL_CAMERA		 OFF CACHE BOOL "" FORCE)
set(SDL_TESTS		 OFF CACHE BOOL "" FORCE)
set(SDL_EXAMPLES	 OFF CACHE BOOL "" FORCE)
set(SDL3_MAINPROJECT OFF CACHE BOOL "" FORCE)
# Apply the small VOID-maintained Android controller integration patch to upstream SDL.
# The base is pinned to a known official SDL commit; fail if the patch no longer applies.
set(VOID_SDL_PATCH_FILE "${CMAKE_CURRENT_LIST_DIR}/patches/sdl-android-gamepad.patch")
execute_process(
    COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/sdl" apply --reverse --check "${VOID_SDL_PATCH_FILE}"
    RESULT_VARIABLE VOID_SDL_PATCH_ALREADY_APPLIED
    OUTPUT_QUIET
    ERROR_QUIET
)
if(NOT VOID_SDL_PATCH_ALREADY_APPLIED EQUAL 0)
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/sdl" apply --check "${VOID_SDL_PATCH_FILE}"
        RESULT_VARIABLE VOID_SDL_PATCH_CHECK
        OUTPUT_QUIET
        ERROR_QUIET
    )
    if(NOT VOID_SDL_PATCH_CHECK EQUAL 0)
        message(FATAL_ERROR "VOID SDL patch does not apply to the pinned upstream SDL revision")
    endif()
    execute_process(
        COMMAND git -C "${CMAKE_CURRENT_LIST_DIR}/sdl" apply "${VOID_SDL_PATCH_FILE}"
        RESULT_VARIABLE VOID_SDL_PATCH_RESULT
    )
    if(NOT VOID_SDL_PATCH_RESULT EQUAL 0)
        message(FATAL_ERROR "Failed to apply VOID SDL Android controller patch")
    endif()
endif()

add_subdirectory(sdl)

# ----------------------

project("VoidLauncher")

add_library(mojort SHARED
        jvm_hooks/emui_iterator_fix_hook.c
        jvm_hooks/java_exec_hooks.c
        jvm_hooks/lwjgl_dlopen_hook.c
        jre_launcher/jre_launcher.c
        jre_launcher/native_library_hook.c
        jre_launcher/elf_hinter.c
        jre_launcher/abort_wait.c
        utils.c
        stdio_is.c
        minibridge.c
)

target_include_directories(mojort PRIVATE .)
target_link_libraries(mojort PRIVATE log mojoexec)

add_library(mojoawt SHARED
		awt/awt.c
		awt/awt_window.c
		awt/awt_util.c
		awt/awt_input.c
		awt/awt_clipboard.c
        awt/awt_mapper.c
)

target_link_libraries(mojoawt PRIVATE android log)

add_library(awt_headless SHARED 
	awt_xawt/dummy.c
)

add_library(awt_xawt SHARED
        awt_xawt/xawt_fake.c
)
target_link_libraries(awt_xawt PRIVATE awt_headless)