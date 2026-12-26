#ifndef VOID_RUNTIME_PROVIDER_H
#define VOID_RUNTIME_PROVIDER_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define VOID_RUNTIME_PROVIDER_ABI_VERSION 1u
#define VOID_RUNTIME_PROVIDER_ERROR_CAPACITY 192u

typedef struct void_runtime_provider void_runtime_provider_t;
typedef struct void_runtime_handle void_runtime_handle_t;

typedef enum {
    VOID_RUNTIME_PROVIDER_CREATED = 0,
    VOID_RUNTIME_PROVIDER_INITIALIZING,
    VOID_RUNTIME_PROVIDER_READY,
    VOID_RUNTIME_PROVIDER_FAILED,
    VOID_RUNTIME_PROVIDER_SHUTDOWN
} void_runtime_provider_state_t;

typedef enum {
    VOID_RUNTIME_OK = 0,
    VOID_RUNTIME_ERROR_INVALID_ARGUMENT,
    VOID_RUNTIME_ERROR_ABI_MISMATCH,
    VOID_RUNTIME_ERROR_INVALID_STATE,
    VOID_RUNTIME_ERROR_OUT_OF_MEMORY,
    VOID_RUNTIME_ERROR_INITIALIZATION_FAILED,
    VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE,
    VOID_RUNTIME_ERROR_ISOLATION_REQUIRED,
    VOID_RUNTIME_ERROR_BACKEND_FAILED,
    VOID_RUNTIME_ERROR_HANDLES_STILL_ACTIVE
} void_runtime_result_t;

typedef enum {
    VOID_RUNTIME_RESOURCE_EGL = 1,
    VOID_RUNTIME_RESOURCE_VULKAN_SYSTEM,
    VOID_RUNTIME_RESOURCE_VULKAN_CUSTOM_DRIVER
} void_runtime_resource_t;

typedef enum {
    VOID_RUNTIME_EGL_APP_NAMESPACE = 1,
    VOID_RUNTIME_EGL_ISOLATED_NAMESPACE = 2
} void_runtime_egl_requirement_t;

typedef enum {
    VOID_RUNTIME_VULKAN_SYSTEM = 1,
    VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED = 2
} void_runtime_vulkan_mode_t;

/* Capability bits describe verified backend behavior, never intended behavior. */
enum {
    VOID_RUNTIME_CAP_EGL_APP_NAMESPACE = UINT64_C(1) << 0,
    VOID_RUNTIME_CAP_EGL_ISOLATED_NAMESPACE = UINT64_C(1) << 1,
    VOID_RUNTIME_CAP_VULKAN_SYSTEM_LOADER = UINT64_C(1) << 2,
    VOID_RUNTIME_CAP_VULKAN_CUSTOM_DRIVER_ISOLATED = UINT64_C(1) << 3,
    VOID_RUNTIME_CAP_VULKAN_QGL_INTERCEPT = UINT64_C(1) << 4,
    VOID_RUNTIME_CAP_ANDROID_PRIVATE_LINKER_NAMESPACE = UINT64_C(1) << 5,
    VOID_RUNTIME_CAP_ANDROID_PRIVATE_LINKER_HOOKS = UINT64_C(1) << 6
};

typedef struct {
    uint32_t abi_version;
    uint32_t struct_size;
    uint64_t capabilities;
    void *userdata;

    /* Return non-zero on success. On failure, write a bounded diagnostic. */
    int (*initialize)(void *userdata, char *error, size_t error_capacity);
    void (*shutdown)(void *userdata);

    /* Native handles are opaque void pointers; callers must not inspect them. */
    int (*prepare_egl)(void *userdata, const char *library_path,
                       void_runtime_egl_requirement_t requirement,
                       void **native_handle, char *error, size_t error_capacity);
    int (*prepare_vulkan)(void *userdata, void_runtime_vulkan_mode_t mode,
                          const char *driver_library, const char *driver_search_path,
                          const char *qgl_config_path, void **native_handle,
                          char *error, size_t error_capacity);
    void (*release_handle)(void *userdata, void_runtime_resource_t resource,
                           void *native_handle);
} void_runtime_provider_backend_t;

/*
 * The descriptor and callback table are copied; userdata must outlive the provider.
 * v1 is externally serialized: every call (including getters and handle release)
 * must be made by one owner thread or protected by caller-side synchronization.
 * Backend callbacks must not re-enter this provider. No internal locking exists.
 * initialize() failure must leave userdata safe for one shutdown() cleanup call.
 */
void_runtime_result_t void_runtime_provider_create(
    const void_runtime_provider_backend_t *backend,
    void_runtime_provider_t **out_provider);
void_runtime_result_t void_runtime_provider_initialize(void_runtime_provider_t *provider);
void_runtime_provider_state_t void_runtime_provider_get_state(
    const void_runtime_provider_t *provider);
uint64_t void_runtime_provider_get_capabilities(const void_runtime_provider_t *provider);

/* Isolation is an explicit requirement. The dispatcher never weakens it. */
void_runtime_result_t void_runtime_provider_prepare_egl(
    void_runtime_provider_t *provider, const char *library_path,
    void_runtime_egl_requirement_t requirement, void_runtime_handle_t **out_handle,
    char *error, size_t error_capacity);
void_runtime_result_t void_runtime_provider_prepare_vulkan(
    void_runtime_provider_t *provider, void_runtime_vulkan_mode_t mode,
    const char *driver_library, const char *driver_search_path,
    const char *qgl_config_path, void_runtime_handle_t **out_handle,
    char *error, size_t error_capacity);

void_runtime_resource_t void_runtime_handle_get_resource(
    const void_runtime_handle_t *handle);
/* Borrowed backend-native handle; valid only until void_runtime_handle_release(). */
void *void_runtime_handle_get_native(const void_runtime_handle_t *handle);
void_runtime_result_t void_runtime_handle_release(void_runtime_handle_t *handle);

/* Shutdown refuses to invalidate backend handles still held by a caller. */
void_runtime_result_t void_runtime_provider_shutdown(void_runtime_provider_t *provider);
void_runtime_result_t void_runtime_provider_destroy(void_runtime_provider_t *provider);
const char *void_runtime_result_string(void_runtime_result_t result);

#ifdef __cplusplus
}
#endif

#endif /* VOID_RUNTIME_PROVIDER_H */
