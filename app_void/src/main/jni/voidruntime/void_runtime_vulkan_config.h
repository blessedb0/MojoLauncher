#ifndef VOID_RUNTIME_VULKAN_CONFIG_H
#define VOID_RUNTIME_VULKAN_CONFIG_H

#ifdef __cplusplus
extern "C" {
#endif

typedef struct {
    const char *driver_library;
    const char *driver_search_path;
    const char *qgl_config_path;
} void_runtime_vulkan_config_t;

/* Config strings are immutable snapshots retained for safe concurrent loader use. */
void void_runtime_set_vulkan_driver_config(const char *library_name, const char *library_search_path);
void void_runtime_set_qgl_config_path(const char *config_path);
void_runtime_vulkan_config_t void_runtime_get_vulkan_config(void);
/* True only when the app explicitly configured a custom Vulkan driver. */
int void_runtime_has_custom_vulkan_driver(void);

#ifdef __cplusplus
}
#endif

#endif /* VOID_RUNTIME_VULKAN_CONFIG_H */
