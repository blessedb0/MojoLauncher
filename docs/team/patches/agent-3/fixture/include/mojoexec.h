#ifndef VOID_GLFW_FIXTURE_MOJOEXEC_H
#define VOID_GLFW_FIXTURE_MOJOEXEC_H

#ifdef __cplusplus
extern "C" {
#endif

void *mojoexec_acq_egl_handle(void);
void *mojoexec_acq_vulkan_handle(void);

#ifdef __cplusplus
}
#endif

#endif
