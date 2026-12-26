#include "void_runtime_loader_backend.h"

#include <dlfcn.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define VOID_LOADER_PATH_LIMIT 4096u

struct void_runtime_loader_backend {
    int initialized;
};

static void set_error(char *out, size_t capacity, const char *message)
{
    if (out != NULL && capacity != 0)
        (void) snprintf(out, capacity, "%s", message);
}

static int valid_library_path(const char *path, int allow_egl_soname)
{
    if (path == NULL)
        return 0;
    const size_t length = strlen(path);
    if (length == 0 || length >= VOID_LOADER_PATH_LIMIT)
        return 0;
    if (allow_egl_soname && strcmp(path, "libEGL.so") == 0)
        return 1;
    if (path[0] != '/')
        return 0;

    const char *segment = path + 1;
    if (*segment == '\0')
        return 0;
    for (const unsigned char *cursor = (const unsigned char *) path; *cursor; ++cursor) {
        if (*cursor < 0x20 || *cursor == 0x7f || *cursor == '\\' || *cursor == ';')
            return 0;
    }
    for (const char *cursor = path + 1; ; ++cursor) {
        if (*cursor == '/' || *cursor == '\0') {
            const size_t segment_length = (size_t) (cursor - segment);
            if (segment_length == 0 ||
                (segment_length == 1 && segment[0] == '.') ||
                (segment_length == 2 && segment[0] == '.' && segment[1] == '.'))
                return 0;
            if (*cursor == '\0')
                break;
            segment = cursor + 1;
        }
    }
    return 1;
}

static int backend_initialize(void *userdata, char *error, size_t capacity)
{
    struct void_runtime_loader_backend *backend = userdata;
    if (backend == NULL) {
        set_error(error, capacity, "missing loader backend");
        return 0;
    }
    backend->initialized = 1;
    return 1;
}

static void backend_shutdown(void *userdata)
{
    struct void_runtime_loader_backend *backend = userdata;
    if (backend != NULL)
        backend->initialized = 0;
}

static int backend_prepare_egl(void *userdata, const char *path,
                               void_runtime_egl_requirement_t requirement,
                               void **out_handle, char *error, size_t capacity)
{
    if (out_handle != NULL)
        *out_handle = NULL;
    struct void_runtime_loader_backend *backend = userdata;
    if (backend == NULL || !backend->initialized) {
        set_error(error, capacity, "loader backend is not initialized");
        return 0;
    }
    if (requirement != VOID_RUNTIME_EGL_APP_NAMESPACE) {
        set_error(error, capacity,
                  "isolated EGL namespace is unsupported by the public loader backend");
        return 0;
    }
    if (!valid_library_path(path, 1)) {
        set_error(error, capacity,
                  "EGL path must be libEGL.so or a normalized absolute path without traversal");
        return 0;
    }

    void *handle = dlopen(path, RTLD_NOW | RTLD_LOCAL);
    if (handle == NULL) {
        const char *diagnostic = dlerror();
        set_error(error, capacity, diagnostic != NULL ? diagnostic : "dlopen failed for EGL");
        return 0;
    }
    *out_handle = handle;
    return 1;
}

static int backend_prepare_vulkan(void *userdata, void_runtime_vulkan_mode_t mode,
                                  const char *driver_library,
                                  const char *driver_search_path,
                                  const char *qgl_config_path,
                                  void **out_handle, char *error, size_t capacity)
{
    if (out_handle != NULL)
        *out_handle = NULL;
    struct void_runtime_loader_backend *backend = userdata;
    if (backend == NULL || !backend->initialized) {
        set_error(error, capacity, "loader backend is not initialized");
        return 0;
    }
    if (mode != VOID_RUNTIME_VULKAN_SYSTEM) {
        set_error(error, capacity,
                  "custom-driver namespace loading is unsupported by the public loader backend");
        return 0;
    }
    if ((driver_library != NULL && driver_library[0] != '\0') ||
        (driver_search_path != NULL && driver_search_path[0] != '\0') ||
        (qgl_config_path != NULL && qgl_config_path[0] != '\0')) {
        set_error(error, capacity,
                  "system Vulkan mode accepts no custom-driver or QGL paths");
        return 0;
    }

    void *handle = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    if (handle == NULL) {
        const char *diagnostic = dlerror();
        set_error(error, capacity,
                  diagnostic != NULL ? diagnostic : "dlopen failed for system Vulkan");
        return 0;
    }
    *out_handle = handle;
    return 1;
}

static void backend_release(void *userdata, void_runtime_resource_t resource, void *handle)
{
    (void) userdata;
    (void) resource;
    if (handle != NULL)
        (void) dlclose(handle);
}

void_runtime_result_t void_runtime_loader_backend_create(
    void_runtime_loader_backend_t **out_backend,
    void_runtime_provider_backend_t *out_descriptor)
{
    if (out_backend == NULL || out_descriptor == NULL)
        return VOID_RUNTIME_ERROR_INVALID_ARGUMENT;
    *out_backend = NULL;
    memset(out_descriptor, 0, sizeof(*out_descriptor));

    struct void_runtime_loader_backend *backend = calloc(1, sizeof(*backend));
    if (backend == NULL)
        return VOID_RUNTIME_ERROR_OUT_OF_MEMORY;

    out_descriptor->abi_version = VOID_RUNTIME_PROVIDER_ABI_VERSION;
    out_descriptor->struct_size = (uint32_t) sizeof(*out_descriptor);
    out_descriptor->capabilities = VOID_RUNTIME_CAP_EGL_APP_NAMESPACE |
                                   VOID_RUNTIME_CAP_VULKAN_SYSTEM_LOADER;
    out_descriptor->userdata = backend;
    out_descriptor->initialize = backend_initialize;
    out_descriptor->shutdown = backend_shutdown;
    out_descriptor->prepare_egl = backend_prepare_egl;
    out_descriptor->prepare_vulkan = backend_prepare_vulkan;
    out_descriptor->release_handle = backend_release;
    *out_backend = backend;
    return VOID_RUNTIME_OK;
}

void void_runtime_loader_backend_destroy(void_runtime_loader_backend_t *backend)
{
    free(backend);
}
