package git.artdeell.mojo.multirt;

import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.runtime.VoidRuntimeDescriptor;
import git.artdeell.voidlauncher.runtime.VoidRuntimeManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * @deprecated Compatibility facade. Runtime metadata, selection, extraction and installation
 * are implemented by git.artdeell.voidlauncher.runtime.VoidRuntimeManager.
 */
@Deprecated
public final class MultiRTUtils {
    private MultiRTUtils() { }

    private static File runtimeRoot() {
        if (Tools.MULTIRT_HOME == null) {
            throw new IllegalStateException("Runtime directory has not been initialized");
        }
        return new File(Tools.MULTIRT_HOME);
    }

    private static String nativeLibraryDir() {
        if (Tools.NATIVE_LIB_DIR == null) {
            throw new IllegalStateException("Native library directory has not been initialized");
        }
        return Tools.NATIVE_LIB_DIR;
    }

    private static Runtime adapt(VoidRuntimeDescriptor descriptor) {
        return new Runtime(descriptor.name, descriptor.versionString,
                descriptor.arch, descriptor.javaVersion);
    }

    public static List<Runtime> getRuntimes() {
        List<VoidRuntimeDescriptor> descriptors =
                VoidRuntimeManager.getRuntimes(runtimeRoot());
        ArrayList<Runtime> runtimes = new ArrayList<Runtime>(descriptors.size());
        for (VoidRuntimeDescriptor descriptor : descriptors) runtimes.add(adapt(descriptor));
        return runtimes;
    }

    public static String getExactJreName(int majorVersion) {
        return VoidRuntimeManager.getExactJreName(runtimeRoot(), majorVersion);
    }

    public static String getNearestJreName(int majorVersion) {
        return VoidRuntimeManager.getNearestJreName(runtimeRoot(), majorVersion);
    }

    public static void installRuntimeNamed(String nativeLibDir, InputStream runtimeInputStream,
                                           String name) throws IOException {
        VoidRuntimeManager.installRuntimeNamed(runtimeRoot(), nativeLibDir, runtimeInputStream, name);
    }

    public static void postPrepare(String name) throws IOException {
        VoidRuntimeManager.postPrepare(runtimeRoot(), nativeLibraryDir(), name);
    }

    public static void installRuntimeNamedBinpack(InputStream universalFileInputStream,
                                                   InputStream platformBinsInputStream,
                                                   String name, String binpackVersion) throws IOException {
        VoidRuntimeManager.installRuntimeNamedBinpack(runtimeRoot(), nativeLibraryDir(),
                universalFileInputStream, platformBinsInputStream, name, binpackVersion);
    }

    public static String readInternalRuntimeVersion(String name) {
        return VoidRuntimeManager.readInternalRuntimeVersion(runtimeRoot(), name);
    }

    public static long readLastUpdateTime(String name) {
        return VoidRuntimeManager.readLastUpdateTime(runtimeRoot(), name);
    }

    public static void writeLastUpdateTime(String name, long time) {
        VoidRuntimeManager.writeLastUpdateTime(runtimeRoot(), name, time);
    }

    public static void removeRuntimeNamed(String name) throws IOException {
        VoidRuntimeManager.removeRuntimeNamed(runtimeRoot(), name);
    }

    public static File getRuntimeHome(String name) {
        return VoidRuntimeManager.getRuntimeHome(runtimeRoot(), name);
    }

    public static Runtime forceReread(String name) {
        return adapt(VoidRuntimeManager.forceReread(runtimeRoot(), name));
    }

    public static Runtime read(String name) {
        return adapt(VoidRuntimeManager.read(runtimeRoot(), name));
    }
}
