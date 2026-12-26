#include "void_glfw_loader_adapter.h"

#include <assert.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static void configure(void_glfw_loader_adapter_t *adapter,
                      void_glfw_egl_mode_t egl_mode,
                      void_glfw_vulkan_mode_t vk_mode,
                      const char *egl_path,
                      const char *driver_path)
{
    void_glfw_loader_config_t config;
    memset(&config, 0, sizeof(config));
    config.struct_size = sizeof(config);
    config.egl_mode = egl_mode;
    config.vulkan_mode = vk_mode;
    config.egl_library_path = egl_path;
    config.vulkan_driver_library = driver_path;
    assert(void_glfw_loader_adapter_configure(adapter, &config) == VOID_GLFW_LOADER_OK);
}

static void test_same_pointer_has_independent_leases(const char *egl_path)
{
    void_glfw_loader_adapter_t *adapter = NULL;
    void *native_a = NULL, *native_b = NULL;
    void_glfw_loader_lease_t *lease_a = NULL, *lease_b = NULL;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};

    assert(void_glfw_loader_adapter_create(&adapter) == VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_acquire_egl(adapter, &native_a, &lease_a,
                                        error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_INVALID_STATE);
    configure(adapter, VOID_GLFW_EGL_APP_NAMESPACE,
              VOID_GLFW_VULKAN_SYSTEM_LOADER, egl_path, NULL);
    assert(void_glfw_loader_adapter_initialize(adapter) == VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_acquire_egl(adapter, &native_a, &lease_a,
                                        error, sizeof(error)) == VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_acquire_egl(adapter, &native_b, &lease_b,
                                        error, sizeof(error)) == VOID_GLFW_LOADER_OK);
    assert(native_a != NULL && native_a == native_b);
    assert(lease_a != NULL && lease_b != NULL && lease_a != lease_b);
    assert(void_glfw_loader_adapter_shutdown(adapter, error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_LEASES_ACTIVE);
    assert(void_glfw_loader_release(adapter, lease_a, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_release(adapter, lease_a, error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_DUPLICATE_RELEASE);
    assert(void_glfw_loader_release(adapter, lease_b, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_release(adapter, lease_b, error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_DUPLICATE_RELEASE);
    assert(void_glfw_loader_adapter_shutdown(adapter, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_release(adapter, lease_a, error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_DUPLICATE_RELEASE);
    assert(void_glfw_loader_adapter_destroy(adapter) == VOID_GLFW_LOADER_OK);
}

static void test_isolation_fails_closed(const char *egl_path)
{
    void_glfw_loader_adapter_t *adapter = NULL;
    void *native = (void *) 1;
    void_glfw_loader_lease_t *lease = (void_glfw_loader_lease_t *) 1;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};

    assert(void_glfw_loader_adapter_create(&adapter) == VOID_GLFW_LOADER_OK);
    configure(adapter, VOID_GLFW_EGL_ISOLATED_NAMESPACE,
              VOID_GLFW_VULKAN_CUSTOM_ISOLATED_DRIVER, egl_path,
              "/not/loaded/libvulkan_custom.so");
    assert(void_glfw_loader_adapter_initialize(adapter) == VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_acquire_egl(adapter, &native, &lease,
                                        error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED);
    assert(native == NULL && lease == NULL);
    assert(strstr(error, "fallback is forbidden") != NULL);
    assert(void_glfw_loader_acquire_vulkan(adapter, &native, &lease,
                                           error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_ISOLATION_REQUIRED);
    assert(native == NULL && lease == NULL);
    assert(strstr(error, "system fallback is forbidden") != NULL);
    assert(void_glfw_loader_adapter_shutdown(adapter, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_adapter_destroy(adapter) == VOID_GLFW_LOADER_OK);
}

static void test_explicit_system_vulkan(void)
{
    void_glfw_loader_adapter_t *adapter = NULL;
    void *native = NULL;
    void_glfw_loader_lease_t *lease = NULL;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};

    assert(void_glfw_loader_adapter_create(&adapter) == VOID_GLFW_LOADER_OK);
    configure(adapter, VOID_GLFW_EGL_APP_NAMESPACE,
              VOID_GLFW_VULKAN_SYSTEM_LOADER, "libEGL.so", NULL);
    assert(void_glfw_loader_adapter_initialize(adapter) == VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_acquire_vulkan(adapter, &native, &lease,
                                           error, sizeof(error)) == VOID_GLFW_LOADER_OK);
    assert(native != NULL && lease != NULL);
    assert(void_glfw_loader_release(adapter, lease, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_adapter_shutdown(adapter, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_adapter_destroy(adapter) == VOID_GLFW_LOADER_OK);
}

static void test_backend_failure_has_no_lease(void)
{
    void_glfw_loader_adapter_t *adapter = NULL;
    void *native = (void *) 1;
    void_glfw_loader_lease_t *lease = (void_glfw_loader_lease_t *) 1;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};

    assert(void_glfw_loader_adapter_create(&adapter) == VOID_GLFW_LOADER_OK);
    configure(adapter, VOID_GLFW_EGL_APP_NAMESPACE,
              VOID_GLFW_VULKAN_SYSTEM_LOADER,
              "/void-test-missing/libEGL.so", NULL);
    assert(void_glfw_loader_adapter_initialize(adapter) == VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_acquire_egl(adapter, &native, &lease,
                                        error, sizeof(error)) ==
           VOID_GLFW_LOADER_ERROR_BACKEND_FAILED);
    assert(native == NULL && lease == NULL);
    assert(void_glfw_loader_adapter_shutdown(adapter, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_adapter_destroy(adapter) == VOID_GLFW_LOADER_OK);
}

struct worker_args {
    void_glfw_loader_adapter_t *adapter;
    int iterations;
};

static void *worker(void *opaque)
{
    struct worker_args *args = opaque;
    for (int i = 0; i < args->iterations; ++i) {
        void *native = NULL;
        void_glfw_loader_lease_t *lease = NULL;
        char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};
        assert(void_glfw_loader_acquire_egl(args->adapter, &native, &lease,
                                            error, sizeof(error)) == VOID_GLFW_LOADER_OK);
        assert(native != NULL && lease != NULL);
        assert(void_glfw_loader_release(args->adapter, lease,
                                        error, sizeof(error)) == VOID_GLFW_LOADER_OK);
    }
    return NULL;
}

static void test_serialized_concurrent_leases(const char *egl_path)
{
    enum { THREADS = 4, ITERATIONS = 100 };
    pthread_t threads[THREADS];
    struct worker_args args;
    void_glfw_loader_adapter_t *adapter = NULL;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};

    assert(void_glfw_loader_adapter_create(&adapter) == VOID_GLFW_LOADER_OK);
    configure(adapter, VOID_GLFW_EGL_APP_NAMESPACE,
              VOID_GLFW_VULKAN_SYSTEM_LOADER, egl_path, NULL);
    assert(void_glfw_loader_adapter_initialize(adapter) == VOID_GLFW_LOADER_OK);
    args.adapter = adapter;
    args.iterations = ITERATIONS;
    for (int i = 0; i < THREADS; ++i)
        assert(pthread_create(&threads[i], NULL, worker, &args) == 0);
    for (int i = 0; i < THREADS; ++i)
        assert(pthread_join(threads[i], NULL) == 0);
    assert(void_glfw_loader_adapter_shutdown(adapter, error, sizeof(error)) ==
           VOID_GLFW_LOADER_OK);
    assert(void_glfw_loader_adapter_destroy(adapter) == VOID_GLFW_LOADER_OK);
}

int main(int argc, char **argv)
{
    assert(argc == 2);
    test_same_pointer_has_independent_leases(argv[1]);
    test_isolation_fails_closed(argv[1]);
    test_explicit_system_vulkan();
    test_backend_failure_has_no_lease();
    test_serialized_concurrent_leases(argv[1]);
    puts("void_glfw_loader_adapter_test: all tests passed");
    return 0;
}
