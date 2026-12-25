#include "void_runtime_display_internal.h"

#include <pthread.h>

static pthread_mutex_t g_display_params_mutex = PTHREAD_MUTEX_INITIALIZER;
static void_runtime_display_params_t g_display_params = {0, 0, 60.0f};

void void_runtime_set_display_params(int width, int height, float refresh_rate)
{
    pthread_mutex_lock(&g_display_params_mutex);
    g_display_params.width = width;
    g_display_params.height = height;
    g_display_params.refresh_rate = refresh_rate > 0.0f ? refresh_rate : 60.0f;
    pthread_mutex_unlock(&g_display_params_mutex);
}

void_runtime_display_params_t void_runtime_get_display_params(void)
{
    void_runtime_display_params_t snapshot;
    pthread_mutex_lock(&g_display_params_mutex);
    snapshot = g_display_params;
    pthread_mutex_unlock(&g_display_params_mutex);
    return snapshot;
}
