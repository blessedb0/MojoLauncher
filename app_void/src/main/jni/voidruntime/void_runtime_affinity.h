#ifndef VOID_RUNTIME_AFFINITY_H
#define VOID_RUNTIME_AFFINITY_H

#ifdef __cplusplus
extern "C" {
#endif

/* Called by GLFW when the EGL context becomes current on a thread. */
void void_runtime_set_big_core_affinity_enabled(int enabled);
void void_runtime_make_big_core_affine(void);

#ifdef __cplusplus
}
#endif

#endif /* VOID_RUNTIME_AFFINITY_H */
