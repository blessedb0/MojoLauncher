#include "void_runtime_vulkan_config.h"

#include <jni.h>

JNIEXPORT void JNICALL
Java_git_artdeell_voidruntime_VoidRuntimeBridge_configureCustomVulkanDriver(
        JNIEnv *env, jclass clazz, jstring library_name, jstring library_search_path)
{
    (void) clazz;
    const char *library = library_name ? (*env)->GetStringUTFChars(env, library_name, NULL) : NULL;
    const char *search_path = library_search_path ? (*env)->GetStringUTFChars(env, library_search_path, NULL) : NULL;

    void_runtime_set_vulkan_driver_config(library, search_path);

    if (library != NULL)
        (*env)->ReleaseStringUTFChars(env, library_name, library);
    if (search_path != NULL)
        (*env)->ReleaseStringUTFChars(env, library_search_path, search_path);
}

JNIEXPORT void JNICALL
Java_git_artdeell_voidruntime_VoidRuntimeBridge_setQglConfigPath(
        JNIEnv *env, jclass clazz, jstring config_path)
{
    (void) clazz;
    const char *path = config_path ? (*env)->GetStringUTFChars(env, config_path, NULL) : NULL;
    void_runtime_set_qgl_config_path(path);
    if (path != NULL)
        (*env)->ReleaseStringUTFChars(env, config_path, path);
}
