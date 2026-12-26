# VOID-owned EGL/Vulkan loader integration for the pinned GLFW source.
# This script is included by the Android CMake build after existing GLES adaptations.
get_filename_component(VOID_JNI_ROOT "${CMAKE_CURRENT_LIST_DIR}/.." ABSOLUTE)
set(VOID_GLFW_SOURCE_DIR "${VOID_JNI_ROOT}/glfw/src")

set(VOID_ANDROID_INIT_FILE "${VOID_GLFW_SOURCE_DIR}/android_init.c")
file(READ "${VOID_ANDROID_INIT_FILE}" VOID_ANDROID_INIT)
if(NOT VOID_ANDROID_INIT MATCHES "VOID_PROVIDER_ADAPTER_HEADER")
    string(REPLACE
        [=[#include <mojoexec.h>]=]
        [=[#include <mojoexec.h>
#include <stdbool.h>
#include "void_glfw_loader_adapter.h" /* VOID_PROVIDER_ADAPTER_HEADER */]=]
        VOID_ANDROID_INIT
        "${VOID_ANDROID_INIT}")
endif()
if(NOT VOID_ANDROID_INIT MATCHES "initializeVoidGraphicsLoader")
    file(READ "${CMAKE_CURRENT_LIST_DIR}/void_glfw_android_loader_bridge.inc" VOID_ANDROID_BRIDGE)
    string(REPLACE
        [=[//////////////////////////////////////////////////////////////////////////
//////                       GLFW platform API                      //////
//////////////////////////////////////////////////////////////////////////]=]
        "${VOID_ANDROID_BRIDGE}
//////////////////////////////////////////////////////////////////////////
//////                       GLFW platform API                      //////
//////////////////////////////////////////////////////////////////////////"
        VOID_ANDROID_INIT
        "${VOID_ANDROID_INIT}")
endif()
string(REPLACE
    [=[void* _glfwLoadVulkanDriverAndroid(void) {
    if (!void_runtime_has_custom_vulkan_driver())
        return NULL; /* Let GLFW load Android's system Vulkan loader. */
    return mojoexec_acq_vulkan_handle();
}]=]
    [=[void* _glfwLoadVulkanDriverAndroid(void) {
    void* module = NULL;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};
    void_glfw_loader_result_t result;
    if (!g_void_loader_adapter || g_void_vulkan_lease || g_void_vulkan_module) {
        _glfwInputError(GLFW_PLATFORM_ERROR, "VOID Vulkan loader is not ready or already acquired");
        return NULL;
    }
    if (void_runtime_has_custom_vulkan_driver()) {
        module = mojoexec_acq_vulkan_handle();
        if (!module) {
            _glfwInputError(GLFW_API_UNAVAILABLE, "VOID custom Vulkan driver could not be loaded");
            return NULL;
        }
        g_void_vulkan_module = module;
        g_void_vulkan_legacy = 1;
        return module;
    }
    result = void_glfw_loader_acquire_vulkan(g_void_loader_adapter, &module,
                                              &g_void_vulkan_lease,
                                              error, sizeof(error));
    if (result != VOID_GLFW_LOADER_OK) {
        reportVoidLoaderFailure("Vulkan loader acquisition", result, error);
        g_void_vulkan_lease = NULL;
        return NULL;
    }
    g_void_vulkan_module = module;
    return module;
} /* VOID_PROVIDER_VULKAN_ACQUIRE */]=]
    VOID_ANDROID_INIT
    "${VOID_ANDROID_INIT}")
string(REPLACE
    [=[void* _glfwLoadEglAndroid(void) {
    void *handle = void_runtime_acquire_gles_client_handle();
    if (handle)
        return handle;
    return mojoexec_acq_egl_handle();
}]=]
    [=[void* _glfwLoadEglAndroid(void) {
    void* module = NULL;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};
    void_glfw_loader_result_t result;
    if (!g_void_loader_adapter || g_void_egl_lease || g_void_egl_module) {
        _glfwInputError(GLFW_PLATFORM_ERROR, "VOID EGL loader is not ready or already acquired");
        return NULL;
    }
    if (egl_use_bypass) {
        module = mojoexec_acq_egl_handle();
        if (!module) {
            _glfwInputError(GLFW_API_UNAVAILABLE, "VOID isolated EGL loader could not be acquired");
            return NULL;
        }
        g_void_egl_module = module;
        g_void_egl_legacy = 1;
        return module;
    }
    result = void_glfw_loader_acquire_egl(g_void_loader_adapter, &module,
                                           &g_void_egl_lease,
                                           error, sizeof(error));
    if (result != VOID_GLFW_LOADER_OK) {
        reportVoidLoaderFailure("EGL loader acquisition", result, error);
        g_void_egl_lease = NULL;
        return NULL;
    }
    g_void_egl_module = module;
    return module;
} /* VOID_PROVIDER_EGL_ACQUIRE */]=]
    VOID_ANDROID_INIT
    "${VOID_ANDROID_INIT}")
string(REPLACE
    [=[    _glfwPollMonitorsAndroid();
    android_notify_init();
    return android_init_window();]=]
    [=[    _glfwPollMonitorsAndroid();
    android_notify_init();
    if (!initializeVoidGraphicsLoader())
        return GLFW_FALSE;
    if (!android_init_window()) {
        terminateVoidGraphicsLoader();
        return GLFW_FALSE;
    }
    return GLFW_TRUE; /* VOID_PROVIDER_ANDROID_INIT */]=]
    VOID_ANDROID_INIT
    "${VOID_ANDROID_INIT}")
string(REPLACE
    [=[    _glfwTerminateEGL();
}]=]
    [=[    _glfwTerminateEGL();
    terminateVoidGraphicsLoader(); /* VOID_PROVIDER_ANDROID_TERMINATE */
}]=]
    VOID_ANDROID_INIT
    "${VOID_ANDROID_INIT}")
if(NOT VOID_ANDROID_INIT MATCHES "VOID_PROVIDER_ADAPTER_HEADER" OR
   NOT VOID_ANDROID_INIT MATCHES "initializeVoidGraphicsLoader" OR
   NOT VOID_ANDROID_INIT MATCHES "VOID_PROVIDER_VULKAN_ACQUIRE" OR
   NOT VOID_ANDROID_INIT MATCHES "VOID_PROVIDER_EGL_ACQUIRE" OR
   NOT VOID_ANDROID_INIT MATCHES "VOID_PROVIDER_ANDROID_INIT" OR
   NOT VOID_ANDROID_INIT MATCHES "VOID_PROVIDER_ANDROID_TERMINATE")
    message(FATAL_ERROR "VOID provider: Android GLFW loader integration failed to match pinned source")
endif()
file(WRITE "${VOID_ANDROID_INIT_FILE}" "${VOID_ANDROID_INIT}")

set(VOID_EGL_CONTEXT_FILE "${VOID_GLFW_SOURCE_DIR}/egl_context.c")
file(READ "${VOID_EGL_CONTEXT_FILE}" VOID_EGL_CONTEXT)
if(NOT VOID_EGL_CONTEXT MATCHES "VOID_PROVIDER_RELEASE_EGL_DECL")
    string(REPLACE
        [=[#include "void_runtime_gles_client.h"]=]
        [=[#include "void_runtime_gles_client.h"
extern void _glfwReleaseEglAndroid(void* module); /* VOID_PROVIDER_RELEASE_EGL_DECL */]=]
        VOID_EGL_CONTEXT
        "${VOID_EGL_CONTEXT}")
endif()
string(REPLACE
    [=[#if defined(__ANDROID__)
    _glfw.egl.handle = _glfwLoadEglAndroid();
    i = 0;
    if(!_glfw.egl.handle)
#endif
        for (i = 0; sonames[i]; i++) {
            _glfw.egl.handle = _glfwPlatformLoadModule(sonames[i]);
            if (_glfw.egl.handle)
                break;
        }]=]
    [=[#if defined(__ANDROID__)
    _glfw.egl.handle = _glfwLoadEglAndroid();
    if (!_glfw.egl.handle)
        return GLFW_FALSE; /* VOID_PROVIDER_EGL_NO_FALLBACK */
#else
    for (i = 0; sonames[i]; i++) {
        _glfw.egl.handle = _glfwPlatformLoadModule(sonames[i]);
        if (_glfw.egl.handle)
            break;
    }
#endif]=]
    VOID_EGL_CONTEXT
    "${VOID_EGL_CONTEXT}")
string(REPLACE
    [=[        _glfwPlatformFreeModule(_glfw.egl.handle);]=]
    [=[#if defined(__ANDROID__)
        if (_glfw.egl.handle)
            _glfwReleaseEglAndroid(_glfw.egl.handle); /* VOID_PROVIDER_EGL_RELEASE */
#else
        _glfwPlatformFreeModule(_glfw.egl.handle);
#endif]=]
    VOID_EGL_CONTEXT
    "${VOID_EGL_CONTEXT}")
if(NOT VOID_EGL_CONTEXT MATCHES "VOID_PROVIDER_RELEASE_EGL_DECL" OR
   NOT VOID_EGL_CONTEXT MATCHES "VOID_PROVIDER_EGL_RELEASE" OR
   NOT VOID_EGL_CONTEXT MATCHES "VOID_PROVIDER_EGL_NO_FALLBACK")
    message(FATAL_ERROR "VOID provider: EGL loader integration failed to match pinned source")
endif()
file(WRITE "${VOID_EGL_CONTEXT_FILE}" "${VOID_EGL_CONTEXT}")

set(VOID_VULKAN_FILE "${VOID_GLFW_SOURCE_DIR}/vulkan.c")
file(READ "${VOID_VULKAN_FILE}" VOID_VULKAN)
if(NOT VOID_VULKAN MATCHES "VOID_PROVIDER_RELEASE_VULKAN_DECL")
    string(REPLACE
        [=[#include "internal.h"]=]
        [=[#include "internal.h"
#if defined(__ANDROID__)
#include "void_runtime_vulkan_config.h"
extern void _glfwReleaseVulkanDriverAndroid(void* module); /* VOID_PROVIDER_RELEASE_VULKAN_DECL */
#endif]=]
        VOID_VULKAN
        "${VOID_VULKAN}")
endif()
string(REPLACE
    [=[#elif defined(__ANDROID__)
        // Use the custom Vulkan loader
        _glfw.vk.handle = _glfwLoadVulkanDriverAndroid();
        if(_glfw.vk.handle == NULL)
            _glfw.vk.handle = _glfwPlatformLoadModule("libvulkan.so");]=]
    [=[#elif defined(__ANDROID__)
        _glfw.vk.handle = _glfwLoadVulkanDriverAndroid();
        if (_glfw.vk.handle == NULL)
            return GLFW_FALSE; /* VOID_PROVIDER_VULKAN_NO_FALLBACK */]=]
    VOID_VULKAN
    "${VOID_VULKAN}")
string(REPLACE
    [=[    _glfwPlatformFreeModule(_glfw.vk.handle);]=]
    [=[#if defined(__ANDROID__)
    if (_glfw.vk.handle)
        _glfwReleaseVulkanDriverAndroid(_glfw.vk.handle); /* VOID_PROVIDER_VULKAN_RELEASE */
#else
    _glfwPlatformFreeModule(_glfw.vk.handle);
#endif]=]
    VOID_VULKAN
    "${VOID_VULKAN}")
if(NOT VOID_VULKAN MATCHES "VOID_PROVIDER_RELEASE_VULKAN_DECL" OR
   NOT VOID_VULKAN MATCHES "VOID_PROVIDER_VULKAN_RELEASE" OR
   NOT VOID_VULKAN MATCHES "VOID_PROVIDER_VULKAN_NO_FALLBACK")
    message(FATAL_ERROR "VOID provider: Vulkan loader integration failed to match pinned source")
endif()
file(WRITE "${VOID_VULKAN_FILE}" "${VOID_VULKAN}")
message(STATUS "VOID: GLFW EGL/Vulkan use VOID provider leases; explicit isolated paths remain MojoExec-owned")
