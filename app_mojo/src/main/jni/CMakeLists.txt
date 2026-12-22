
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

# GLFW 3.5's generic EGL chooser checks EGL_OPENGL_ES2_BIT for every GLES
# context >= 2. On some Android GLES 3 drivers (including Mali implementations),
# EGL configs advertise GLES 3 support with EGL_OPENGL_ES3_BIT_KHR (0x0040)
# without also advertising the ES2 bit. LTW forces a GLES 3 context, so the
# old check rejects every valid window config and GLFW reports:
# "EGL: Failed to find support for OpenGL ES 2 or later".
# Patch only the bundled GLFW source before add_subdirectory() compiles it.
set(VOID_GLFW_EGL_SOURCE "${CMAKE_CURRENT_LIST_DIR}/glfw/src/egl_context.c")
file(READ "${VOID_GLFW_EGL_SOURCE}" VOID_GLFW_EGL_CONTENT)
set(VOID_GLFW_ES2_SELECTION [=[
        if (ctxconfig->major == 1)
            apiBit = EGL_OPENGL_ES_BIT;
        else
            apiBit = EGL_OPENGL_ES2_BIT;
]=])
set(VOID_GLFW_ES3_SELECTION [=[
        if (ctxconfig->major == 1)
            apiBit = EGL_OPENGL_ES_BIT;
        else if (ctxconfig->major >= 3)
            // Android EGL drivers are inconsistent: some expose ES3 configs
            // with only EGL_OPENGL_ES3_BIT_KHR, while others expose the ES2 bit
            // for configs that still accept an ES3 context. Accept either here;
            // the requested EGL_CONTEXT_CLIENT_VERSION remains 3.
            apiBit = EGL_OPENGL_ES2_BIT | 0x0040; // EGL_OPENGL_ES3_BIT_KHR
        else
            apiBit = EGL_OPENGL_ES2_BIT;
]=])
string(FIND "${VOID_GLFW_EGL_CONTENT}" "${VOID_GLFW_ES2_SELECTION}" VOID_GLFW_ES2_POSITION)
if(NOT VOID_GLFW_ES2_POSITION EQUAL -1)
    string(REPLACE "${VOID_GLFW_ES2_SELECTION}" "${VOID_GLFW_ES3_SELECTION}" VOID_GLFW_EGL_CONTENT "${VOID_GLFW_EGL_CONTENT}")
    file(WRITE "${VOID_GLFW_EGL_SOURCE}" "${VOID_GLFW_EGL_CONTENT}")
elseif(NOT VOID_GLFW_EGL_CONTENT MATCHES "apiBit = 0x0040; // EGL_OPENGL_ES3_BIT_KHR")
    message(FATAL_ERROR "VOID Renderer fix: could not patch GLFW GLES 3 EGL config selection")
endif()
message(STATUS "VOID: GLFW EGL config selection supports the GLES 3 bit")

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