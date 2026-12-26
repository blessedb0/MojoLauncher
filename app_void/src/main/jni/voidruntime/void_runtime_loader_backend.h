#ifndef VOID_RUNTIME_LOADER_BACKEND_H
#define VOID_RUNTIME_LOADER_BACKEND_H
#include "void_runtime_provider.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef struct void_runtime_loader_backend void_runtime_loader_backend_t;
/* Creates a real dlopen/dlclose backend. Destroy only after provider_destroy(). */
void_runtime_result_t void_runtime_loader_backend_create(void_runtime_loader_backend_t **out_backend,
                                                          void_runtime_provider_backend_t *out_descriptor);
void void_runtime_loader_backend_destroy(void_runtime_loader_backend_t *backend);
/* Public app-namespace EGL and system Vulkan only. No private linker API is used. */
#ifdef __cplusplus
}
#endif
#endif
