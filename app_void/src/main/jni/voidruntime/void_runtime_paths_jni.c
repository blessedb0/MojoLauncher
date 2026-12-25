#include "void_runtime_paths.h"

#include <jni.h>

JNIEXPORT void JNICALL
Java_git_artdeell_voidruntime_VoidRuntimeBridge_setNativeLibraryDir(
        JNIEnv *env, jclass clazz, jstring directory)
{
    (void) clazz;
    if (directory == NULL)
        return;

    const char *path = (*env)->GetStringUTFChars(env, directory, NULL);
    if (path == NULL)
        return;

    void_runtime_set_native_library_dir(path);
    (*env)->ReleaseStringUTFChars(env, directory, path);
}
