#ifndef VOID_RUNTIME_GLES_CLIENT_H
#define VOID_RUNTIME_GLES_CLIENT_H

#ifdef __cplusplus
extern "C" {
#endif

/* Load the selected GLES client in the app linker namespace and retain its handle. */
int void_runtime_prepare_gles_client(const char *library_path);

/* Return the retained GLES client handle, or NULL if VOID has not loaded one. */
void *void_runtime_acquire_gles_client_handle(void);

#ifdef __cplusplus
}
#endif

#endif /* VOID_RUNTIME_GLES_CLIENT_H */
