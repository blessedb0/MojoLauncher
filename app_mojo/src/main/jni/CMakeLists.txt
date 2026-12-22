
cmake_minimum_required(VERSION 3.22.1)

# Will be useful to speedup builds on Github Actions
find_program(CCACHE_PROGRAM ccache NO_CACHE)
if(CCACHE_PROGRAM)
	set(CMAKE_C_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
	set(CMAKE_CXX_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
	message(STATUS "Using ccache: ${CCACHE_PROGRAM}")
endif()

# ------ MojoExec ------

add_subdirectory(mojoexec)

# ------   GLFW   ------

# Android EGL drivers and the OpenLTW EGL shim expose different renderable bits.
# LTW translates EGL_OPENGL_ES3_BIT_KHR (0x0040) into EGL_OPENGL_BIT (0x0008),
# while GLFW 3.5 checks only EGL_OPENGL_ES2_BIT for GLES contexts >= 2.
# Accept ES2, ES3, and LTW's translated bit; keep the requested GLES context
# version unchanged and preserve the remaining EGL config checks.
set(VOID_GLFW_EGL_SOURCE "${CMAKE_CURRENT_LIST_DIR}/glfw/src/egl_context.c")
file(READ "${VOID_GLFW_EGL_SOURCE}" VOID_GLFW_EGL_CONTENT)
string(REPLACE
    "apiBit = EGL_OPENGL_ES2_BIT;"
    "apiBit = (EGL_OPENGL_ES2_BIT | 0x0040 | EGL_OPENGL_BIT); // ES2, ES3, or LTW-translated GL bit"
    VOID_GLFW_EGL_CONTENT
    "${VOID_GLFW_EGL_CONTENT}")
if(NOT VOID_GLFW_EGL_CONTENT MATCHES "apiBit = \\(EGL_OPENGL_ES2_BIT \\| 0x0040 \\| EGL_OPENGL_BIT\\)")
    message(FATAL_ERROR "VOID EGL fix: failed to enable GLES 3 EGL config matching")
endif()
file(WRITE "${VOID_GLFW_EGL_SOURCE}" "${VOID_GLFW_EGL_CONTENT}")
message(STATUS "VOID: GLFW accepts GLES 2, GLES 3, and LTW EGL renderable config bits")

set(GLFW_BUILD_WAYLAND  OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_X11      OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_ANDROID  ON  CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL        OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS   ON  CACHE BOOL "" FORCE)

add_subdirectory(glfw)

target_compile_options(glfw PRIVATE -Wno-nullability-completeness)

# ------   SDL   ------

set(SDL_SHARED       ON CACHE BOOL "" FORCE)
set(SDL_VIDEO        ON CACHE BOOL "" FORCE)
set(SDL_AUDIO		 ON CACHE BOOL "" FORCE)
set(SDL_STATIC       OFF CACHE BOOL "" FORCE)
set(SDL_CAMERA		 OFF CACHE BOOL "" FORCE)
set(SDL_TESTS		 OFF CACHE BOOL "" FORCE)
set(SDL_EXAMPLES	 OFF CACHE BOOL "" FORCE)
set(SDL3_MAINPROJECT OFF CACHE BOOL "" FORCE)
add_subdirectory(sdl)
target_link_libraries(SDL3-shared PRIVATE mojoexec)

# ----------------------

project("MojoLauncher")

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