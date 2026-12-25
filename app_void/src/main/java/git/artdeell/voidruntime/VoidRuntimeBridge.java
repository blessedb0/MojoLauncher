package git.artdeell.voidruntime;

/**
 * VOID-owned Android runtime helpers independent from the renderer API.
 * The existing launcher preference still controls the affinity behavior.
 */
public final class VoidRuntimeBridge {
    static {
        System.loadLibrary("voidruntime");
    }

    private VoidRuntimeBridge() {
        // Utility class.
    }

    /**
     * Configure whether the EGL context thread should be pinned to the fastest
     * CPU core available through Android's cpufreq sysfs interface.
     */
    public static native void setBigCoreAffinityEnabled(boolean enabled);

    /** Update the synthetic Android monitor mode used by GLFW. */
    public static native void setDisplayParams(int width, int height, float refreshRate);

    /** Configure the native-library search path used by the Android linker namespace. */
    public static native void setNativeLibraryDir(String directory);
}
