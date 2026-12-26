#include "void_runtime_display.h"
#include "void_runtime_affinity.h"
#include "void_runtime_gles_client.h"
#include "void_runtime_vulkan_config.h"

/* Compile-only placeholders; no runtime selection or loader behavior is tested. */
void_runtime_display_params_t void_runtime_get_display_params(void)
{
    const void_runtime_display_params_t params = { 1280, 720, 60.0f };
    return params;
}

void void_runtime_make_big_core_affine(void)
{
}

void *void_runtime_acquire_gles_client_handle(void)
{
    return 0;
}

int void_runtime_has_custom_vulkan_driver(void)
{
    return 0;
}
