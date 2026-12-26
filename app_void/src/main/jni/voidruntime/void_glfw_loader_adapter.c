#include "void_glfw_loader_adapter.h"

#include "void_runtime_loader_backend.h"

#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define ADAPTER_PATH_CAPACITY 1024u

struct void_glfw_loader_lease {
    struct void_glfw_loader_lease *next;
    void_runtime_handle_t *provider_handle;
    void *native_module;
    int active;
};

struct void_glfw_loader_adapter {
    pthread_mutex_t mutex;
    void_runtime_loader_backend_t *backend;
    void_runtime_provider_t *provider;
    struct void_glfw_loader_lease *leases;
    size_t active_leases;
    int configured;
    int initialized;
    int shutdown;
    void_glfw_egl_mode_t egl_mode;
    void_glfw_vulkan_mode_t vulkan_mode;
    char egl_path[ADAPTER_PATH_CAPACITY];
    char driver_library[ADAPTER_PATH_CAPACITY];
    char driver_search_path[ADAPTER_PATH_CAPACITY];
    char qgl_path[ADAPTER_PATH_CAPACITY];
};

static void set_error(char *out, size_t capacity, const char *message)
{
    if (out != NULL && capacity != 0)
        (void) snprintf(out, capacity, "%s", message != NULL ? message : "");
}

static int copy_path(char *dst, size_t capacity, const char *src)
{
    size_t length = src != NULL ? strlen(src) : 0;
    if (length >= capacity)
        return 0;
    if (length != 0)
        memcpy(dst, src, length);
    dst[length] = '\0';
    return 1;
}

static void_glfw_loader_result_t map_provider_result(void_runtime_result_t result)
{
    switch (result) {
        case VOID_RUNTIME_OK:
            return VOID_GLFW_LOADER_OK;
        case VOID_RUNTIME_ERROR_ISOLATION_REQUIRED:
            return VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED;
        case VOID_RUNTIME_ERROR_OUT_OF_MEMORY:
            return VOID_GLFW_LOADER_ERROR_OUT_OF_MEMORY;
        case VOID_RUNTIME_ERROR_INVALID_STATE:
            return VOID_GLFW_LOADER_ERROR_INVALID_STATE;
        case VOID_RUNTIME_ERROR_INVALID_ARGUMENT:
            return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
        case VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE:
            return VOID_GLFW_LOADER_ERROR_UNSUPPORTED_MODE;
        default:
            return VOID_GLFW_LOADER_ERROR_BACKEND_FAILED;
    }
}

void_glfw_loader_result_t void_glfw_loader_adapter_create(
    void_glfw_loader_adapter_t **out_adapter)
{
    if (out_adapter == NULL)
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    *out_adapter = NULL;

    void_glfw_loader_adapter_t *adapter = calloc(1, sizeof(*adapter));
    if (adapter == NULL)
        return VOID_GLFW_LOADER_ERROR_OUT_OF_MEMORY;
    if (pthread_mutex_init(&adapter->mutex, NULL) != 0) {
        free(adapter);
        return VOID_GLFW_LOADER_ERROR_PROVIDER_FAILED;
    }
    *out_adapter = adapter;
    return VOID_GLFW_LOADER_OK;
}

void_glfw_loader_result_t void_glfw_loader_adapter_configure(
    void_glfw_loader_adapter_t *adapter,
    const void_glfw_loader_config_t *config)
{
    if (adapter == NULL || config == NULL ||
        config->struct_size < sizeof(void_glfw_loader_config_t))
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;

    if (pthread_mutex_lock(&adapter->mutex) != 0)
        return VOID_GLFW_LOADER_ERROR_PROVIDER_FAILED;
    if (adapter->configured || adapter->initialized || adapter->shutdown) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_STATE;
    }
    if ((config->egl_mode != VOID_GLFW_EGL_APP_NAMESPACE &&
         config->egl_mode != VOID_GLFW_EGL_ISOLATED_NAMESPACE) ||
        (config->vulkan_mode != VOID_GLFW_VULKAN_SYSTEM_LOADER &&
         config->vulkan_mode != VOID_GLFW_VULKAN_CUSTOM_ISOLATED_DRIVER)) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_UNSUPPORTED_MODE;
    }
    if (config->vulkan_mode == VOID_GLFW_VULKAN_CUSTOM_ISOLATED_DRIVER &&
        (config->vulkan_driver_library == NULL ||
         config->vulkan_driver_library[0] == '\0')) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    }
    if (config->vulkan_mode == VOID_GLFW_VULKAN_SYSTEM_LOADER &&
        ((config->vulkan_driver_library != NULL && config->vulkan_driver_library[0] != '\0') ||
         (config->vulkan_driver_search_path != NULL && config->vulkan_driver_search_path[0] != '\0') ||
         (config->qgl_config_path != NULL && config->qgl_config_path[0] != '\0'))) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    }

    const char *egl = config->egl_library_path;
    if (egl == NULL || egl[0] == '\0')
        egl = "libEGL.so";
    if (!copy_path(adapter->egl_path, sizeof(adapter->egl_path), egl) ||
        !copy_path(adapter->driver_library, sizeof(adapter->driver_library),
                   config->vulkan_driver_library) ||
        !copy_path(adapter->driver_search_path, sizeof(adapter->driver_search_path),
                   config->vulkan_driver_search_path) ||
        !copy_path(adapter->qgl_path, sizeof(adapter->qgl_path),
                   config->qgl_config_path)) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    }

    adapter->egl_mode = config->egl_mode;
    adapter->vulkan_mode = config->vulkan_mode;
    adapter->configured = 1;
    (void) pthread_mutex_unlock(&adapter->mutex);
    return VOID_GLFW_LOADER_OK;
}

void_glfw_loader_result_t void_glfw_loader_adapter_initialize(
    void_glfw_loader_adapter_t *adapter)
{
    if (adapter == NULL)
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    (void) pthread_mutex_lock(&adapter->mutex);
    if (!adapter->configured || adapter->initialized || adapter->shutdown) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_STATE;
    }

    void_runtime_provider_backend_t descriptor;
    memset(&descriptor, 0, sizeof(descriptor));
    void_runtime_result_t result =
        void_runtime_loader_backend_create(&adapter->backend, &descriptor);
    if (result == VOID_RUNTIME_OK)
        result = void_runtime_provider_create(&descriptor, &adapter->provider);
    if (result == VOID_RUNTIME_OK)
        result = void_runtime_provider_initialize(adapter->provider);

    if (result != VOID_RUNTIME_OK) {
        if (adapter->provider != NULL) {
            if (void_runtime_provider_get_state(adapter->provider) ==
                VOID_RUNTIME_PROVIDER_FAILED) {
                (void) void_runtime_provider_shutdown(adapter->provider);
            }
            (void) void_runtime_provider_destroy(adapter->provider);
            adapter->provider = NULL;
        }
        if (adapter->backend != NULL) {
            void_runtime_loader_backend_destroy(adapter->backend);
            adapter->backend = NULL;
        }
        (void) pthread_mutex_unlock(&adapter->mutex);
        return map_provider_result(result);
    }

    adapter->initialized = 1;
    (void) pthread_mutex_unlock(&adapter->mutex);
    return VOID_GLFW_LOADER_OK;
}

static void_glfw_loader_result_t acquire(
    void_glfw_loader_adapter_t *adapter,
    void_runtime_handle_t *provider_handle,
    void **out_native,
    void_glfw_loader_lease_t **out_lease,
    char *error,
    size_t error_capacity)
{
    if (provider_handle == NULL) {
        set_error(error, error_capacity, "provider returned no handle");
        return VOID_GLFW_LOADER_ERROR_BACKEND_FAILED;
    }
    struct void_glfw_loader_lease *lease = calloc(1, sizeof(*lease));
    if (lease == NULL) {
        (void) void_runtime_handle_release(provider_handle);
        set_error(error, error_capacity, "out of memory creating loader lease");
        return VOID_GLFW_LOADER_ERROR_OUT_OF_MEMORY;
    }
    lease->provider_handle = provider_handle;
    lease->native_module = void_runtime_handle_get_native(provider_handle);
    if (lease->native_module == NULL) {
        (void) void_runtime_handle_release(provider_handle);
        free(lease);
        set_error(error, error_capacity, "provider returned a null native module");
        return VOID_GLFW_LOADER_ERROR_BACKEND_FAILED;
    }
    lease->active = 1;
    lease->next = adapter->leases;
    adapter->leases = lease;
    ++adapter->active_leases;
    *out_native = lease->native_module;
    *out_lease = lease;
    return VOID_GLFW_LOADER_OK;
}

void_glfw_loader_result_t void_glfw_loader_acquire_egl(
    void_glfw_loader_adapter_t *adapter,
    void **out_native,
    void_glfw_loader_lease_t **out_lease,
    char *error,
    size_t error_capacity)
{
    if (out_native != NULL) *out_native = NULL;
    if (out_lease != NULL) *out_lease = NULL;
    if (adapter == NULL || out_native == NULL || out_lease == NULL)
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    (void) pthread_mutex_lock(&adapter->mutex);
    if (!adapter->initialized || adapter->shutdown) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_STATE;
    }
    const void_runtime_egl_requirement_t requirement =
        adapter->egl_mode == VOID_GLFW_EGL_ISOLATED_NAMESPACE
            ? VOID_RUNTIME_EGL_ISOLATED_NAMESPACE
            : VOID_RUNTIME_EGL_APP_NAMESPACE;
    void_runtime_handle_t *handle = NULL;
    void_runtime_result_t result = void_runtime_provider_prepare_egl(
        adapter->provider, adapter->egl_path, requirement, &handle, error, error_capacity);
    void_glfw_loader_result_t mapped = map_provider_result(result);
    if (mapped == VOID_GLFW_LOADER_OK)
        mapped = acquire(adapter, handle, out_native, out_lease, error, error_capacity);
    if (mapped == VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED)
        set_error(error, error_capacity, "requested EGL isolation is unavailable; fallback is forbidden");
    (void) pthread_mutex_unlock(&adapter->mutex);
    return mapped;
}

void_glfw_loader_result_t void_glfw_loader_acquire_vulkan(
    void_glfw_loader_adapter_t *adapter,
    void **out_native,
    void_glfw_loader_lease_t **out_lease,
    char *error,
    size_t error_capacity)
{
    if (out_native != NULL) *out_native = NULL;
    if (out_lease != NULL) *out_lease = NULL;
    if (adapter == NULL || out_native == NULL || out_lease == NULL)
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    (void) pthread_mutex_lock(&adapter->mutex);
    if (!adapter->initialized || adapter->shutdown) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_STATE;
    }
    const void_runtime_vulkan_mode_t mode =
        adapter->vulkan_mode == VOID_GLFW_VULKAN_CUSTOM_ISOLATED_DRIVER
            ? VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED
            : VOID_RUNTIME_VULKAN_SYSTEM;
    void_runtime_handle_t *handle = NULL;
    void_runtime_result_t result = void_runtime_provider_prepare_vulkan(
        adapter->provider, mode,
        adapter->driver_library[0] != '\0' ? adapter->driver_library : NULL,
        adapter->driver_search_path[0] != '\0' ? adapter->driver_search_path : NULL,
        adapter->qgl_path[0] != '\0' ? adapter->qgl_path : NULL,
        &handle, error, error_capacity);
    void_glfw_loader_result_t mapped = map_provider_result(result);
    if (mapped == VOID_GLFW_LOADER_OK)
        mapped = acquire(adapter, handle, out_native, out_lease, error, error_capacity);
    if (mapped == VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED)
        set_error(error, error_capacity, "requested custom Vulkan isolation is unavailable; system fallback is forbidden");
    (void) pthread_mutex_unlock(&adapter->mutex);
    return mapped;
}

void_glfw_loader_result_t void_glfw_loader_release(
    void_glfw_loader_adapter_t *adapter,
    void_glfw_loader_lease_t *token,
    char *error,
    size_t error_capacity)
{
    if (adapter == NULL || token == NULL)
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    (void) pthread_mutex_lock(&adapter->mutex);
    struct void_glfw_loader_lease *lease = adapter->leases;
    while (lease != NULL && lease != token)
        lease = lease->next;
    if (lease == NULL) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        set_error(error, error_capacity, "unknown loader lease");
        return VOID_GLFW_LOADER_ERROR_INVALID_LEASE;
    }
    if (!lease->active) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        set_error(error, error_capacity, "loader lease was already released");
        return VOID_GLFW_LOADER_ERROR_DUPLICATE_RELEASE;
    }
    void_runtime_result_t result = void_runtime_handle_release(lease->provider_handle);
    if (result != VOID_RUNTIME_OK) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        set_error(error, error_capacity, void_runtime_result_string(result));
        return VOID_GLFW_LOADER_ERROR_PROVIDER_FAILED;
    }
    lease->provider_handle = NULL;
    lease->native_module = NULL;
    lease->active = 0;
    --adapter->active_leases;
    (void) pthread_mutex_unlock(&adapter->mutex);
    return VOID_GLFW_LOADER_OK;
}

void_glfw_loader_result_t void_glfw_loader_adapter_shutdown(
    void_glfw_loader_adapter_t *adapter,
    char *error,
    size_t error_capacity)
{
    if (adapter == NULL)
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    (void) pthread_mutex_lock(&adapter->mutex);
    if (!adapter->initialized || adapter->shutdown) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_STATE;
    }
    if (adapter->active_leases != 0) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        set_error(error, error_capacity, "cannot shut down while loader leases are active");
        return VOID_GLFW_LOADER_ERROR_LEASES_ACTIVE;
    }
    void_runtime_result_t result = void_runtime_provider_shutdown(adapter->provider);
    if (result == VOID_RUNTIME_OK)
        result = void_runtime_provider_destroy(adapter->provider);
    if (result != VOID_RUNTIME_OK) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        set_error(error, error_capacity, void_runtime_result_string(result));
        return VOID_GLFW_LOADER_ERROR_PROVIDER_FAILED;
    }
    adapter->provider = NULL;
    void_runtime_loader_backend_destroy(adapter->backend);
    adapter->backend = NULL;
    adapter->initialized = 0;
    adapter->shutdown = 1;

    (void) pthread_mutex_unlock(&adapter->mutex);
    return VOID_GLFW_LOADER_OK;
}

void_glfw_loader_result_t void_glfw_loader_adapter_destroy(
    void_glfw_loader_adapter_t *adapter)
{
    if (adapter == NULL)
        return VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT;
    (void) pthread_mutex_lock(&adapter->mutex);
    if (adapter->initialized || adapter->active_leases != 0) {
        (void) pthread_mutex_unlock(&adapter->mutex);
        return VOID_GLFW_LOADER_ERROR_INVALID_STATE;
    }
    struct void_glfw_loader_lease *lease = adapter->leases;
    while (lease != NULL) {
        struct void_glfw_loader_lease *next = lease->next;
        free(lease);
        lease = next;
    }
    adapter->leases = NULL;
    (void) pthread_mutex_unlock(&adapter->mutex);
    (void) pthread_mutex_destroy(&adapter->mutex);
    free(adapter);
    return VOID_GLFW_LOADER_OK;
}

const char *void_glfw_loader_result_string(void_glfw_loader_result_t result)
{
    switch (result) {
        case VOID_GLFW_LOADER_OK: return "ok";
        case VOID_GLFW_LOADER_ERROR_INVALID_ARGUMENT: return "invalid argument";
        case VOID_GLFW_LOADER_ERROR_INVALID_STATE: return "invalid adapter state";
        case VOID_GLFW_LOADER_ERROR_UNSUPPORTED_MODE: return "unsupported loading mode";
        case VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED: return "required isolation unavailable";
        case VOID_GLFW_LOADER_ERROR_BACKEND_FAILED: return "native loader backend failed";
        case VOID_GLFW_LOADER_ERROR_OUT_OF_MEMORY: return "out of memory";
        case VOID_GLFW_LOADER_ERROR_INVALID_LEASE: return "unknown lease";
        case VOID_GLFW_LOADER_ERROR_DUPLICATE_RELEASE: return "lease already released";
        case VOID_GLFW_LOADER_ERROR_LEASES_ACTIVE: return "leases still active";
        case VOID_GLFW_LOADER_ERROR_PROVIDER_FAILED: return "runtime provider operation failed";
        default: return "unknown adapter error";
    }
}
