#include "void_runtime_paths.h"

#include <pthread.h>
#include <stdlib.h>
#include <string.h>

static pthread_mutex_t g_native_library_dir_mutex = PTHREAD_MUTEX_INITIALIZER;
static char *g_native_library_dir = NULL;
static int g_native_library_dir_consumed = 0;

void void_runtime_set_native_library_dir(const char *path)
{
    if (path == NULL || path[0] == '\0')
        return;

    char *copy = strdup(path);
    if (copy == NULL)
        return;

    pthread_mutex_lock(&g_native_library_dir_mutex);
    if (g_native_library_dir_consumed) {
        pthread_mutex_unlock(&g_native_library_dir_mutex);
        free(copy);
        return;
    }

    free(g_native_library_dir);
    g_native_library_dir = copy;
    pthread_mutex_unlock(&g_native_library_dir_mutex);
}

const char *void_runtime_get_native_library_dir(void)
{
    const char *path;
    pthread_mutex_lock(&g_native_library_dir_mutex);
    path = g_native_library_dir;
    if (path != NULL)
        g_native_library_dir_consumed = 1;
    pthread_mutex_unlock(&g_native_library_dir_mutex);
    return path;
}
