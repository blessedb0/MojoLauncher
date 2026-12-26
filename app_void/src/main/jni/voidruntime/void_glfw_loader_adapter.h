#ifndef VOID_GLFW_LOADER_ADAPTER_H
#define VOID_GLFW_LOADER_ADAPTER_H

#include <stddef.h>
#include "void_runtime_provider.h"

#ifdef __cplusplus
extern "C" {
#endif

#define VOID_GLFW_LOADER_ERROR_CAPACITY 192u

typedef struct void_glfw_loader_adapter void_glfw_loader_adapter_t;
typedef struct void_glfw_loader_lease void_glfw_loader_lease_t;

typedef enum {
    VOID_GLFW_LOADER_OK = 0,
    VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT,
    VOID_GLFW_LOADER_ERROR_INVALID_STATE,
    VOID_GLFW_LOADER_ERROR_UNSUPPORTED_MODE,
    VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED,
    VOID_GLFW_LOADER_ERROR_BACKEND_FAILED,
    VOID_GLFW_LOADER_ERROR_OUT_OF_MEMORY,
    VOID_GLFW_LOADER_ERROR_INVALID_LEASE,
    VOID_GLFW_LOADER_ERROR_DUPLICATE_RELEASE,
    VOID_GLFW_LOADER_ERROR_LEASES_ACTIVE,
    VOID_GLFW_LOADER_ERROR_PROVIDER_FAILED
} void_glfw_loader_result_t;

typedef enum {
    VOID_GLFW_EGL_APP_NAMESPACE = 1,
    VOID_GLFW_EGL_ISOLATED_NAMESPACE = 2
} void_glfw_egl_mode_t;

typedef enum {
    VOID_GLFW_VULKAN_SYSTEM_LOADER = 1,
    VOID_GLFW_VULKAN_CUSTOM_ISOLATED_DRIVER = 2
} void_glfw_vulkan_mode_t;

/*
 * All strings are copied during configure(). NULL paths select the documented
 * default only for EGL app namespace and system Vulkan. Custom Vulkan requires
 * driver_library. Isolated modes are explicit requests and never fall back.
 */
typedef struct {
    size_t struct_size;
    void_glfw_egl_mode_t egl_mode;
    void_glfw_vulkan_mode_t vulkan_mode;
    const char *egl_library_path;
    const char *vulkan_driver_library;
    const char *vulkan_driver_search_path;
    const char *qgl_config_path;
} void_glfw_loader_config_t;

/* Create -> configure -> initialize -> acquire/release -> shutdown -> destroy. */
void_glfw_loader_result_t void_glfw_loader_adapter_create(
    void_glfw_loader_adapter_t **out_adapter);

void_glfw_loader_result_t void_glfw_loader_adapter_configure(
    void_glfw_loader_adapter_t *adapter,
    const void_glfw_loader_config_t *config);

/* Must complete before glfwInit() and before either acquire call. */
void_glfw_loader_result_t void_glfw_loader_adapter_initialize(
    void_glfw_loader_adapter_t *adapter);

void_glfw_loader_result_t void_glfw_loader_acquire_egl(
    void_glfw_loader_adapter_t *adapter,
    void **out_borrowed_native_module,
    void_glfw_loader_lease_t **out_lease,
    char *error,
    size_t error_capacity);

void_glfw_loader_result_t void_glfw_loader_acquire_vulkan(
    void_glfw_loader_adapter_t *adapter,
    void **out_borrowed_native_module,
    void_glfw_loader_lease_t **out_lease,
    char *error,
    size_t error_capacity);

/*
 * Release exactly the lease returned by one successful acquire. The lease is
 * an opaque per-acquisition token, not the native pointer. Two leases may
 * expose the same native pointer and remain independently releasable.
 */
void_glfw_loader_result_t void_glfw_loader_release(
    void_glfw_loader_adapter_t *adapter,
    void_glfw_loader_lease_t *lease,
    char *error,
    size_t error_capacity);

/*
 * Call only after GLFW termination and destruction of all renderer resources.
 * Returns LEASES_ACTIVE without releasing anything if any lease remains.
 */
void_glfw_loader_result_t void_glfw_loader_adapter_shutdown(
    void_glfw_loader_adapter_t *adapter,
    char *error,
    size_t error_capacity);

/* Legal only after successful shutdown (or before initialize). */
void_glfw_loader_result_t void_glfw_loader_adapter_destroy(
    void_glfw_loader_adapter_t *adapter);

const char *void_glfw_loader_result_string(void_glfw_loader_result_t result);

#ifdef __cplusplus
}
#endif
#endif
