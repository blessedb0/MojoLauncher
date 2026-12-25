#ifndef VOID_RUNTIME_PATHS_H
#define VOID_RUNTIME_PATHS_H

#ifdef __cplusplus
extern "C" {
#endif

/* Process-wide native-library search path used while creating the primary linker namespace. */
void void_runtime_set_native_library_dir(const char *path);
const char *void_runtime_get_native_library_dir(void);

#ifdef __cplusplus
}
#endif

#endif /* VOID_RUNTIME_PATHS_H */
