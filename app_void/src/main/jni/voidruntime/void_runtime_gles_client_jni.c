#include "void_runtime_gles_client.h"

#include <jni.h>

JNIEXPORT jboolean JNICALL
Java_git_artdeell_voidruntime_VoidRuntimeBridge_prepareGlesClient(
        JNIEnv *env, jclass clazz, jstring library_path)
{
    (void) clazz;
    if (library_path == NULL)
        return JNI_FALSE;

    const char *path = (*env)->GetStringUTFChars(env, library_path, NULL);
    if (path == NULL)
        return JNI_FALSE;

    const int loaded = void_runtime_prepare_gles_client(path);
    (*env)->ReleaseStringUTFChars(env, library_path, path);
    return loaded ? JNI_TRUE : JNI_FALSE;
}
