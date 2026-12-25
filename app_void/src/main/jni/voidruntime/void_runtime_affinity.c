#define _GNU_SOURCE

#include "void_runtime_affinity.h"

#include <errno.h>
#include <jni.h>
#include <pthread.h>
#include <sched.h>
#include <stdio.h>
#include <stdlib.h>
#include <unistd.h>

static int g_affinity_enabled = 0;
static pthread_once_t g_affinity_once = PTHREAD_ONCE_INIT;
static cpu_set_t g_big_core_set;
static int g_big_core_available = 0;
static _Thread_local int g_thread_affinity_attempted = 0;

static unsigned long read_cpu_max_frequency(unsigned int cpu)
{
    char path[128];
    char value[64];
    unsigned long frequency = 0;

    int written = snprintf(path, sizeof(path),
                           "/sys/devices/system/cpu/cpu%u/cpufreq/cpuinfo_max_freq",
                           cpu);
    if (written <= 0 || (size_t) written >= sizeof(path))
        return 0;

    FILE *file = fopen(path, "r");
    if (file == NULL)
        return 0;

    if (fgets(value, sizeof(value), file) != NULL)
        frequency = strtoul(value, NULL, 10);

    fclose(file);
    return frequency;
}

static void discover_fastest_cpu(void)
{
    long configured_cpus = sysconf(_SC_NPROCESSORS_CONF);
    if (configured_cpus <= 0)
        return;

    if (configured_cpus > CPU_SETSIZE)
        configured_cpus = CPU_SETSIZE;

    unsigned long fastest_frequency = 0;
    int fastest_cpu = -1;

    for (unsigned int cpu = 0; cpu < (unsigned int) configured_cpus; ++cpu) {
        unsigned long frequency = read_cpu_max_frequency(cpu);
        if (frequency > fastest_frequency) {
            fastest_frequency = frequency;
            fastest_cpu = (int) cpu;
        }
    }

    if (fastest_cpu < 0)
        return;

    CPU_ZERO(&g_big_core_set);
    CPU_SET(fastest_cpu, &g_big_core_set);
    g_big_core_available = 1;
}

void void_runtime_set_big_core_affinity_enabled(int enabled)
{
    __atomic_store_n(&g_affinity_enabled, enabled ? 1 : 0, __ATOMIC_RELEASE);
}

JNIEXPORT void JNICALL
Java_git_artdeell_voidruntime_VoidRuntimeBridge_setBigCoreAffinityEnabled(
        JNIEnv *env, jclass clazz, jboolean enabled)
{
    (void) env;
    (void) clazz;
    void_runtime_set_big_core_affinity_enabled(enabled == JNI_TRUE);
}

void void_runtime_make_big_core_affine(void)
{
    if (!__atomic_load_n(&g_affinity_enabled, __ATOMIC_ACQUIRE) ||
        g_thread_affinity_attempted)
        return;

    /* Scan sysfs and build the CPU set only once for the process. */
    if (pthread_once(&g_affinity_once, discover_fastest_cpu) != 0)
        return;

    g_thread_affinity_attempted = 1;
    if (!g_big_core_available)
        return;

    /* This affects only the current EGL/context thread. */
    (void) sched_setaffinity(0, sizeof(g_big_core_set), &g_big_core_set);
}
