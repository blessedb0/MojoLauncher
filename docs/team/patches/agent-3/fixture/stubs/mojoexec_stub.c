#include "mojoexec.h"

/* Compile-only placeholders. These never load a library or emulate isolation. */
void *mojoexec_acq_egl_handle(void)
{
    return 0;
}

void *mojoexec_acq_vulkan_handle(void)
{
    return 0;
}
