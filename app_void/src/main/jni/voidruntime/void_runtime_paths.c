#include "void_runtime_paths.h"

#include <pthread.h>
#include <stdlib.h>
#include <string.h>

static pthread_mutex_t g_native_library_dir_mutex = PTHREAD_MUTEX_INITIALIZER;
static char *g_native_library_dir = NULL;

void void_runtime_set_native_library_dir(const char *path)
{
    if (path == NULL || path[0] == '\0')
        return;

    char *copy = strdup(path);
    if (copy == NULL)
        return;

    pthread_mutex_lock(&g_native_library_dir_mutex);
    if (g_native_library_dir != NULL && strcmp(g_native_library_dir, copy) == 0) {
        pthread_mutex_unlock(&g_native_library_dir_mutex);
        free(copy);
        return;
    }

    /*
     * Keep prior snapshots alive: Android's linker may retain the path pointer
     * while creating a namespace. Replacements are rare (renderer changes),
     * and the active namespace is cached after successful creation.
     */
    g_native_library_dir = copy;
    pthread_mutex_unlock(&g_native_library_dir_mutex);
}

const char *void_runtime_get_native_library_dir(void)
{
    const char *path;
    pthread_mutex_lock(&g_native_library_dir_mutex);
    path = g_native_library_dir;
    pthread_mutex_unlock(&g_native_library_dir_mutex);
    return path;
}
