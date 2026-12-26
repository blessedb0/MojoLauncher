cmake_minimum_required(VERSION 3.22.1)
project(VoidGlfwAndroidCompileFixture C)

if(NOT ANDROID)
    message(FATAL_ERROR "This fixture must be configured with the Android NDK toolchain.")
endif()
if(NOT DEFINED GLFW_SOURCE_DIR OR NOT IS_DIRECTORY "\${GLFW_SOURCE_DIR}")
    message(FATAL_ERROR "Set GLFW_SOURCE_DIR to the patched GLFW source tree.")
endif()
if(NOT DEFINED VOID_RUNTIME_INCLUDE_DIR OR NOT IS_DIRECTORY "\${VOID_RUNTIME_INCLUDE_DIR}")
    message(FATAL_ERROR "Set VOID_RUNTIME_INCLUDE_DIR to the VOID native runtime headers.")
endif()

# Explicit compatibility stubs exist only to compile GLFW in isolation. They do
# not emulate linker namespaces, renderer selection, loader success or lifetime.
add_library(mojoexec STATIC stubs/mojoexec_stub.c)
target_include_directories(mojoexec PUBLIC "\${CMAKE_CURRENT_SOURCE_DIR}/include")

add_library(voidruntime STATIC stubs/void_runtime_stub.c)
target_include_directories(voidruntime
    PUBLIC
        "\${VOID_RUNTIME_INCLUDE_DIR}"
        "\${CMAKE_CURRENT_SOURCE_DIR}/include"
)

set(GLFW_BUILD_ANDROID ON CACHE BOOL "" FORCE)
set(GLFW_BUILD_WAYLAND OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_X11 OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)

add_subdirectory("\${GLFW_SOURCE_DIR}" glfw)
target_link_libraries(glfw PRIVATE voidruntime)

message(STATUS "VOID GLFW compile fixture: MojoExec/VOID runtime functions are stubs; runtime behavior is NOT validated.")
