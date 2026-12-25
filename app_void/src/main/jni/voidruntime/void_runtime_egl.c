#include "void_runtime_egl.h"

#include <dlfcn.h>
#include <pthread.h>
#include <stdlib.h>
#include <string.h>

static pthread_mutex_t g_egl_mutex = PTHREAD_MUTEX_INITIALIZER;
static char *g_egl_path = NULL;
static void *g_egl_handle = NULL;

int void_runtime_prepare_egl(const char *library_path)
{
    if (library_path == NULL || library_path[0] == '\0')
        return 0;

    pthread_mutex_lock(&g_egl_mutex);

    if (g_egl_handle != NULL && g_egl_path != NULL &&
        strcmp(g_egl_path, library_path) == 0) {
        pthread_mutex_unlock(&g_egl_mutex);
        return 1;
    }

    char *path_snapshot = strdup(library_path);
    if (path_snapshot == NULL) {
        pthread_mutex_unlock(&g_egl_mutex);
        return 0;
    }

    /*
     * Keep the handle and path alive for the process lifetime. GLFW may retain
     * function pointers obtained from this client after renderer setup returns.
     */
    void *handle = dlopen(path_snapshot, RTLD_LOCAL | RTLD_NOW);
    if (handle == NULL) {
        free(path_snapshot);
        pthread_mutex_unlock(&g_egl_mutex);
        return 0;
    }

    g_egl_path = path_snapshot;
    g_egl_handle = handle;
    pthread_mutex_unlock(&g_egl_mutex);
    return 1;
}

void *void_runtime_acquire_egl_handle(void)
{
    pthread_mutex_lock(&g_egl_mutex);
    void *handle = g_egl_handle;
    pthread_mutex_unlock(&g_egl_mutex);
    return handle;
}
