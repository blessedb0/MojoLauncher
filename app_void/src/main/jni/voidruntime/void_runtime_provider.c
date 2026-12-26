#include "void_runtime_provider.h"

#include <stdlib.h>
#include <stdio.h>
#include <string.h>

struct void_runtime_provider {
    void_runtime_provider_backend_t backend;
    void_runtime_provider_state_t state;
    size_t active_handles;
};

struct void_runtime_handle {
    void_runtime_provider_t *owner;
    void_runtime_resource_t resource;
    void *native_handle;
};

static void set_error(char *error, size_t capacity, const char *message)
{
    if (error == NULL || capacity == 0)
        return;
    (void) snprintf(error, capacity, "%s", message != NULL ? message : "");
}

void_runtime_result_t void_runtime_provider_create(
    const void_runtime_provider_backend_t *backend,
    void_runtime_provider_t **out_provider)
{
    if (out_provider == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    *out_provider = NULL;
    if (backend == NULL || backend->initialize == NULL || backend->shutdown == NULL ||
        backend->release_handle == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if (backend->abi_version != VOID_RUNTIME_PROVIDER_ABI_VERSION ||
        backend->struct_size < sizeof(void_runtime_provider_backend_t))
        return VOID_RUNTIME_ERROR_ABI_MISMATCH;

    const uint64_t egl_caps = VOID_RUNTIME_CAP_EGL_APP_NAMESPACE |
                              VOID_RUNTIME_CAP_EGL_ISOLATED_NAMESPACE;
    const uint64_t vulkan_caps = VOID_RUNTIME_CAP_VULKAN_SYSTEM_LOADER |
                                 VOID_RUNTIME_CAP_VULKAN_CUSTOM_DRIVER_ISOLATED;
    const uint64_t known_caps = egl_caps | vulkan_caps |
        VOID_RUNTIME_CAP_VULKAN_QGL_INTERCEPT |
        VOID_RUNTIME_CAP_ANDROID_PRIVATE_LINKER_NAMESPACE |
        VOID_RUNTIME_CAP_ANDROID_PRIVATE_LINKER_HOOKS;
    if ((backend->capabilities & ~known_caps) != 0)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if ((backend->capabilities & egl_caps) != 0 && backend->prepare_egl == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if ((backend->capabilities & vulkan_caps) != 0 && backend->prepare_vulkan == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if ((backend->capabilities & VOID_RUNTIME_CAP_VULKAN_QGL_INTERCEPT) != 0 &&
        (backend->capabilities & VOID_RUNTIME_CAP_VULKAN_CUSTOM_DRIVER_ISOLATED) == 0)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;

    void_runtime_provider_t *provider = (void_runtime_provider_t *) calloc(1, sizeof(*provider));
    if (provider == NULL)
        return VOID_RUNTIME_ERROR_OUT_OF_MEMORY;
    memcpy(&provider->backend, backend, sizeof(*backend));
    provider->state = VOID_RUNTIME_PROVIDER_CREATED;
    *out_provider = provider;
    return VOID_RUNTIME_OK;
}

void_runtime_result_t void_runtime_provider_initialize(void_runtime_provider_t *provider)
{
    if (provider == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if (provider->state != VOID_RUNTIME_PROVIDER_CREATED)
        return VOID_RUNTIME_ERROR_INVALID_STATE;

    provider->state = VOID_RUNTIME_PROVIDER_INITIALIZING;
    char error[VOID_RUNTIME_PROVIDER_ERROR_CAPACITY] = {0};
    if (!provider->backend.initialize(provider->backend.userdata, error, sizeof(error))) {
        /* Allow the backend to clean up partial initialization before entering FAILED. */
        provider->backend.shutdown(provider->backend.userdata);
        provider->state = VOID_RUNTIME_PROVIDER_FAILED;
        return VOID_RUNTIME_ERROR_INITIALIZATION_FAILED;
    }
    provider->state = VOID_RUNTIME_PROVIDER_READY;
    return VOID_RUNTIME_OK;
}

void_runtime_provider_state_t void_runtime_provider_get_state(
    const void_runtime_provider_t *provider)
{
    return provider != NULL ? provider->state : VOID_RUNTIME_PROVIDER_FAILED;
}

uint64_t void_runtime_provider_get_capabilities(const void_runtime_provider_t *provider)
{
    return provider != NULL ? provider->backend.capabilities : 0;
}

static void_runtime_result_t create_handle(void_runtime_provider_t *provider,
                                           void_runtime_resource_t resource,
                                           void *native_handle,
                                           void_runtime_handle_t **out_handle)
{
    if (native_handle == NULL)
        return VOID_RUNTIME_ERROR_BACKEND_FAILED;
    void_runtime_handle_t *handle = (void_runtime_handle_t *) calloc(1, sizeof(*handle));
    if (handle == NULL) {
        provider->backend.release_handle(provider->backend.userdata, resource, native_handle);
        return VOID_RUNTIME_ERROR_OUT_OF_MEMORY;
    }
    handle->owner = provider;
    handle->resource = resource;
    handle->native_handle = native_handle;
    ++provider->active_handles;
    *out_handle = handle;
    return VOID_RUNTIME_OK;
}

void_runtime_result_t void_runtime_provider_prepare_egl(
    void_runtime_provider_t *provider, const char *library_path,
    void_runtime_egl_requirement_t requirement, void_runtime_handle_t **out_handle,
    char *error, size_t error_capacity)
{
    if (out_handle != NULL)
        *out_handle = NULL;
    if (provider == NULL || out_handle == NULL || library_path == NULL || library_path[0] == '\0')
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if (provider->state != VOID_RUNTIME_PROVIDER_READY)
        return VOID_RUNTIME_ERROR_INVALID_STATE;

    uint64_t required_capability;
    if (requirement == VOID_RUNTIME_EGL_APP_NAMESPACE)
        required_capability = VOID_RUNTIME_CAP_EGL_APP_NAMESPACE;
    else if (requirement == VOID_RUNTIME_EGL_ISOLATED_NAMESPACE)
        required_capability = VOID_RUNTIME_CAP_EGL_ISOLATED_NAMESPACE;
    else
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if ((provider->backend.capabilities & required_capability) == 0) {
        set_error(error, error_capacity, "provider cannot satisfy requested EGL namespace requirement");
        return requirement == VOID_RUNTIME_EGL_ISOLATED_NAMESPACE
                   ? VOID_RUNTIME_ERROR_ISOLATION_REQUIRED
                   : VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE;
    }

    void *native_handle = NULL;
    if (!provider->backend.prepare_egl(provider->backend.userdata, library_path,
                                       requirement, &native_handle, error, error_capacity))
        return VOID_RUNTIME_ERROR_BACKEND_FAILED;
    return create_handle(provider, VOID_RUNTIME_RESOURCE_EGL, native_handle, out_handle);
}

void_runtime_result_t void_runtime_provider_prepare_vulkan(
    void_runtime_provider_t *provider, void_runtime_vulkan_mode_t mode,
    const char *driver_library, const char *driver_search_path,
    const char *qgl_config_path, void_runtime_handle_t **out_handle,
    char *error, size_t error_capacity)
{
    if (out_handle != NULL)
        *out_handle = NULL;
    if (provider == NULL || out_handle == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if (provider->state != VOID_RUNTIME_PROVIDER_READY)
        return VOID_RUNTIME_ERROR_INVALID_STATE;

    uint64_t required_capability;
    void_runtime_resource_t resource;
    if (mode == VOID_RUNTIME_VULKAN_SYSTEM) {
        required_capability = VOID_RUNTIME_CAP_VULKAN_SYSTEM_LOADER;
        resource = VOID_RUNTIME_RESOURCE_VULKAN_SYSTEM;
        if ((driver_library != NULL && driver_library[0] != '\0') ||
            (driver_search_path != NULL && driver_search_path[0] != '\0') ||
            (qgl_config_path != NULL && qgl_config_path[0] != '\0'))
            return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    } else if (mode == VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED) {
        required_capability = VOID_RUNTIME_CAP_VULKAN_CUSTOM_DRIVER_ISOLATED;
        resource = VOID_RUNTIME_RESOURCE_VULKAN_CUSTOM_DRIVER;
        if (driver_library == NULL || driver_library[0] == '\0')
            return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
        if (qgl_config_path != NULL && qgl_config_path[0] != '\0' &&
            (provider->backend.capabilities & VOID_RUNTIME_CAP_VULKAN_QGL_INTERCEPT) == 0) {
            set_error(error, error_capacity, "provider cannot intercept the requested QGL configuration path");
            return VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE;
        }
    } else {
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    }

    if ((provider->backend.capabilities & required_capability) == 0) {
        set_error(error, error_capacity, "provider cannot satisfy requested Vulkan loading mode");
        return mode == VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED
                   ? VOID_RUNTIME_ERROR_ISOLATION_REQUIRED
                   : VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE;
    }

    void *native_handle = NULL;
    if (!provider->backend.prepare_vulkan(provider->backend.userdata, mode,
                                          driver_library, driver_search_path,
                                          qgl_config_path, &native_handle,
                                          error, error_capacity))
        return VOID_RUNTIME_ERROR_BACKEND_FAILED;
    return create_handle(provider, resource, native_handle, out_handle);
}

void_runtime_resource_t void_runtime_handle_get_resource(const void_runtime_handle_t *handle)
{
    return handle != NULL ? handle->resource : (void_runtime_resource_t) 0;
}

void *void_runtime_handle_get_native(const void_runtime_handle_t *handle)
{
    return handle != NULL ? handle->native_handle : NULL;
}

void_runtime_result_t void_runtime_handle_release(void_runtime_handle_t *handle)
{
    if (handle == NULL || handle->owner == NULL || handle->native_handle == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    void_runtime_provider_t *provider = handle->owner;
    provider->backend.release_handle(provider->backend.userdata, handle->resource,
                                     handle->native_handle);
    if (provider->active_handles > 0)
        --provider->active_handles;
    handle->owner = NULL;
    handle->native_handle = NULL;
    free(handle);
    return VOID_RUNTIME_OK;
}

void_runtime_result_t void_runtime_provider_shutdown(void_runtime_provider_t *provider)
{
    if (provider == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if (provider->state != VOID_RUNTIME_PROVIDER_READY &&
        provider->state != VOID_RUNTIME_PROVIDER_FAILED)
        return VOID_RUNTIME_ERROR_INVALID_STATE;
    if (provider->active_handles != 0)
        return VOID_RUNTIME_ERROR_HANDLES_STILL_ACTIVE;
    if (provider->state == VOID_RUNTIME_PROVIDER_READY)
        provider->backend.shutdown(provider->backend.userdata);
    provider->state = VOID_RUNTIME_PROVIDER_SHUTDOWN;
    return VOID_RUNTIME_OK;
}

void_runtime_result_t void_runtime_provider_destroy(void_runtime_provider_t *provider)
{
    if (provider == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    if (provider->state == VOID_RUNTIME_PROVIDER_READY ||
        provider->state == VOID_RUNTIME_PROVIDER_INITIALIZING ||
        provider->active_handles != 0)
        return VOID_RUNTIME_ERROR_INVALID_STATE;
    free(provider);
    return VOID_RUNTIME_OK;
}

const char *void_runtime_result_string(void_runtime_result_t result)
{
    switch (result) {
        case VOID_RUNTIME_OK: return "ok";
        case VOID_RUNTIME_ERROR_INVALID_ARGUMENT: return "invalid argument";
        case VOID_RUNTIME_ERROR_ABI_MISMATCH: return "provider ABI mismatch";
        case VOID_RUNTIME_ERROR_INVALID_STATE: return "invalid provider state";
        case VOID_RUNTIME_ERROR_OUT_OF_MEMORY: return "out of memory";
        case VOID_RUNTIME_ERROR_INITIALIZATION_FAILED: return "provider initialization failed";
        case VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE: return "capability unavailable";
        case VOID_RUNTIME_ERROR_ISOLATION_REQUIRED: return "required isolation unavailable";
        case VOID_RUNTIME_ERROR_BACKEND_FAILED: return "backend operation failed";
        case VOID_RUNTIME_ERROR_HANDLES_STILL_ACTIVE: return "provider handles still active";
        default: return "unknown runtime provider error";
    }
}
