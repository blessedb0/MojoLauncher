/* Existing renderer bootstrap state owned by MojoExec. */
extern bool egl_use_bypass;
extern char* native_egl_path;

 
/*
 * GLFW owns the borrowed module pointers; the VOID adapter owns provider
 * handles.  Never pass these pointers to _glfwPlatformFreeModule/dlclose.
 */
static void_glfw_loader_adapter_t* g_void_loader_adapter;
static void_glfw_loader_lease_t* g_void_egl_lease;
static void_glfw_loader_lease_t* g_void_vulkan_lease;
static void* g_void_egl_module;
static void* g_void_vulkan_module;
static int g_void_egl_legacy;
static int g_void_vulkan_legacy;

static int initializeVoidGraphicsLoader(void)
{
    void_glfw_loader_result_t result;
    void_glfw_loader_config_t config;
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};
    if (g_void_loader_adapter)
        return GLFW_TRUE;

    result = void_glfw_loader_adapter_create(&g_void_loader_adapter);
    if (result != VOID_GLFW_LOADER_OK)
        goto failed;

    memset(&config, 0, sizeof(config));
    config.struct_size = sizeof(config);
    /* Isolated EGL and custom Vulkan remain explicit MojoExec-owned paths. */
    config.egl_mode = VOID_GLFW_EGL_APP_NAMESPACE;
    config.vulkan_mode = VOID_GLFW_VULKAN_SYSTEM_LOADER;
    config.egl_library_path = native_egl_path;

    result = void_glfw_loader_adapter_configure(g_void_loader_adapter, &config);
    if (result != VOID_GLFW_LOADER_OK)
        goto failed;

    result = void_glfw_loader_adapter_initialize(g_void_loader_adapter);
    if (result != VOID_GLFW_LOADER_OK)
        goto failed;

    return GLFW_TRUE;

failed:
    _glfwInputError(GLFW_PLATFORM_ERROR,
                    "VOID graphics loader initialization failed: %s (%s)",
                    void_glfw_loader_result_string(result), error);
    if (g_void_loader_adapter) {
        (void) void_glfw_loader_adapter_destroy(g_void_loader_adapter);
        g_void_loader_adapter = NULL;
    }
    return GLFW_FALSE;
}

static void reportVoidLoaderFailure(const char* operation,
                                   void_glfw_loader_result_t result,
                                   const char* error)
{
    _glfwInputError(GLFW_PLATFORM_ERROR, "VOID %s failed: %s: %s",
                    operation, void_glfw_loader_result_string(result),
                    error ? error : "");
}

void _glfwReleaseEglAndroid(void* module)
{
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};
    void_glfw_loader_result_t result;
    if (!module || module != g_void_egl_module || !g_void_loader_adapter) {
        _glfwInputError(GLFW_PLATFORM_ERROR, "VOID EGL loader lease state is invalid");
        return;
    }
    if (g_void_egl_legacy) {
        _glfwPlatformFreeModule(module);
        g_void_egl_module = NULL;
        g_void_egl_legacy = 0;
        return;
    }
    if (!g_void_egl_lease) {
        _glfwInputError(GLFW_PLATFORM_ERROR, "VOID EGL provider lease is missing");
        return;
    }
    result = void_glfw_loader_release(g_void_loader_adapter, g_void_egl_lease,
                                      error, sizeof(error));
    if (result != VOID_GLFW_LOADER_OK) {
        reportVoidLoaderFailure("EGL lease release", result, error);
        return;
    }
    g_void_egl_lease = NULL;
    g_void_egl_module = NULL;
}

void _glfwReleaseVulkanDriverAndroid(void* module)
{
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};
    void_glfw_loader_result_t result;
    if (!module || module != g_void_vulkan_module || !g_void_loader_adapter) {
        _glfwInputError(GLFW_PLATFORM_ERROR, "VOID Vulkan loader lease state is invalid");
        return;
    }
    if (g_void_vulkan_legacy) {
        _glfwPlatformFreeModule(module);
        g_void_vulkan_module = NULL;
        g_void_vulkan_legacy = 0;
        return;
    }
    if (!g_void_vulkan_lease) {
        _glfwInputError(GLFW_PLATFORM_ERROR, "VOID Vulkan provider lease is missing");
        return;
    }
    result = void_glfw_loader_release(g_void_loader_adapter, g_void_vulkan_lease,
                                      error, sizeof(error));
    if (result != VOID_GLFW_LOADER_OK) {
        reportVoidLoaderFailure("Vulkan lease release", result, error);
        return;
    }
    g_void_vulkan_lease = NULL;
    g_void_vulkan_module = NULL;
}

static void terminateVoidGraphicsLoader(void)
{
    char error[VOID_GLFW_LOADER_ERROR_CAPACITY] = {0};
    void_glfw_loader_result_t result;
    if (!g_void_loader_adapter)
        return;
    result = void_glfw_loader_adapter_shutdown(g_void_loader_adapter,
                                                error, sizeof(error));
    if (result != VOID_GLFW_LOADER_OK) {
        reportVoidLoaderFailure("adapter shutdown", result, error);
        return;
    }
    result = void_glfw_loader_adapter_destroy(g_void_loader_adapter);
    if (result != VOID_GLFW_LOADER_OK) {
        reportVoidLoaderFailure("adapter destruction", result, "");
        return;
    }
    g_void_loader_adapter = NULL;
}

