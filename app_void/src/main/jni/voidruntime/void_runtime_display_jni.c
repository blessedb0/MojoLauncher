#include "void_runtime_display_internal.h"

#include <jni.h>

JNIEXPORT void JNICALL
Java_git_artdeell_voidruntime_VoidRuntimeBridge_setDisplayParams(
        JNIEnv *env, jclass clazz, jint width, jint height, jfloat refresh_rate)
{
    (void) env;
    (void) clazz;
    if (width <= 0 || height <= 0)
        return;
    void_runtime_set_display_params(width, height, refresh_rate);
}
