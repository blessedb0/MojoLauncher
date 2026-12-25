#ifndef VOID_RUNTIME_EGL_H
#define VOID_RUNTIME_EGL_H

#ifdef __cplusplus
extern "C" {
#endif

/* Load an EGL client library in the app linker namespace and retain its handle. */
int void_runtime_prepare_egl(const char *library_path);

/* Return the retained EGL client handle, or NULL if VOID has not loaded one. */
void *void_runtime_acquire_egl_handle(void);

#ifdef __cplusplus
}
#endif

#endif /* VOID_RUNTIME_EGL_H */
