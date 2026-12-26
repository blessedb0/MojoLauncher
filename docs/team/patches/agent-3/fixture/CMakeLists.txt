cmake_minimum_required(VERSION 3.22.1)
project(VoidGlfwAndroidCompileFixture C)

option(VOID_HOST_QUEUE_TEST_ONLY "Build only the Android input queue host regression test" OFF)

if(VOID_HOST_QUEUE_TEST_ONLY)
    if(NOT DEFINED GLFW_SOURCE_DIR OR NOT EXISTS "${GLFW_SOURCE_DIR}/src/android_input_queue.c")
        message(FATAL_ERROR "Set GLFW_SOURCE_DIR to a source tree containing src/android_input_queue.c.")
    endif()

    find_package(Threads REQUIRED)
    enable_testing()
    add_executable(android_input_queue_host_test
        "${GLFW_SOURCE_DIR}/src/android_input_queue.c"
        "${CMAKE_CURRENT_SOURCE_DIR}/../tests/android_input_queue_test.c"
    )
    target_include_directories(android_input_queue_host_test PRIVATE "${GLFW_SOURCE_DIR}/src")
    target_compile_features(android_input_queue_host_test PRIVATE c_std_11)
    target_compile_definitions(android_input_queue_host_test PRIVATE _POSIX_C_SOURCE=200809L)
    target_compile_options(android_input_queue_host_test PRIVATE -Wall -Wextra -Werror -pedantic)
    target_link_libraries(android_input_queue_host_test PRIVATE Threads::Threads)
    add_test(NAME android_input_queue_host_test COMMAND android_input_queue_host_test)
    message(STATUS "VOID host fixture: only the queue is compiled; Android/JNI/runtime behavior is not validated.")
    return()
endif()

if(NOT ANDROID)
    message(FATAL_ERROR "The full GLFW fixture must be configured with the Android NDK toolchain. Use -DVOID_HOST_QUEUE_TEST_ONLY=ON for host queue tests.")
endif()
if(NOT DEFINED GLFW_SOURCE_DIR OR NOT IS_DIRECTORY "${GLFW_SOURCE_DIR}")
    message(FATAL_ERROR "Set GLFW_SOURCE_DIR to the patched GLFW source tree.")
endif()
if(NOT DEFINED VOID_RUNTIME_INCLUDE_DIR OR NOT IS_DIRECTORY "${VOID_RUNTIME_INCLUDE_DIR}")
    message(FATAL_ERROR "Set VOID_RUNTIME_INCLUDE_DIR to the VOID native runtime headers.")
endif()

# Explicit compatibility stubs exist only to compile GLFW in isolation. They do
# not emulate linker namespaces, renderer selection, loader success or lifetime.
add_library(mojoexec STATIC stubs/mojoexec_stub.c)
target_include_directories(mojoexec PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/include")

add_library(voidruntime STATIC stubs/void_runtime_stub.c)
target_include_directories(voidruntime
    PUBLIC
        "${VOID_RUNTIME_INCLUDE_DIR}"
        "${CMAKE_CURRENT_SOURCE_DIR}/include"
)

set(GLFW_BUILD_ANDROID ON CACHE BOOL "" FORCE)
set(GLFW_BUILD_WAYLAND OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_X11 OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)

add_subdirectory("${GLFW_SOURCE_DIR}" glfw)
target_link_libraries(glfw PRIVATE voidruntime)

message(STATUS "VOID GLFW compile fixture: MojoExec/VOID runtime functions are stubs; runtime behavior is NOT validated.")
