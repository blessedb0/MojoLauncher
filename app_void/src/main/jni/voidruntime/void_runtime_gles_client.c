#include "void_runtime_gles_client.h"

#include <dlfcn.h>
#include <pthread.h>
#include <stdlib.h>
#include <string.h>

static pthread_mutex_t g_gles_client_mutex = PTHREAD_MUTEX_INITIALIZER;
static char *g_gles_client_path = NULL;
static void *g_gles_client_handle = NULL;

int void_runtime_prepare_gles_client(const char *library_path)
{
    if (library_path == NULL || library_path[0] == '\0')
        return 0;

    pthread_mutex_lock(&g_gles_client_mutex);

    if (g_gles_client_handle != NULL && g_gles_client_path != NULL &&
        strcmp(g_gles_client_path, library_path) == 0) {
        pthread_mutex_unlock(&g_gles_client_mutex);
        return 1;
    }

    char *path_snapshot = strdup(library_path);
    if (path_snapshot == NULL) {
        pthread_mutex_unlock(&g_gles_client_mutex);
        return 0;
    }

    /*
     * Retain handles for process lifetime. GLFW may keep function pointers
     * resolved from this client after renderer setup has returned.
     */
    void *handle = dlopen(path_snapshot, RTLD_LOCAL | RTLD_NOW);
    if (handle == NULL) {
        free(path_snapshot);
        pthread_mutex_unlock(&g_gles_client_mutex);
        return 0;
    }

    free(g_gles_client_path);
    g_gles_client_path = path_snapshot;
    g_gles_client_handle = handle;
    pthread_mutex_unlock(&g_gles_client_mutex);
    return 1;
}

void *void_runtime_acquire_gles_client_handle(void)
{
    pthread_mutex_lock(&g_gles_client_mutex);
    void *handle = g_gles_client_handle;
    pthread_mutex_unlock(&g_gles_client_mutex);
    return handle;
}
