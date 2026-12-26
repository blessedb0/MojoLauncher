package git.artdeell.voidlauncher.runtime;

import android.system.Os;
import android.util.Log;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.R;
import git.artdeell.mojo.utils.jre.JavaRunner;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;
import org.apache.commons.io.IOUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * VOID-owned runtime inventory, metadata and installation implementation.
 *
 * Runtime metadata, extraction and installation are owned by this package.
 * Runtime feed URLs and signing keys are deliberately outside this class: changing the trust
 * root or distribution endpoint requires a separate, coordinated supply-chain migration.
 */
public final class VoidRuntimeManager {
    private static final Map<String, VoidRuntimeDescriptor> CACHE =
            new HashMap<String, VoidRuntimeDescriptor>();

    private static final String JAVA_VERSION_PREFIX = "JAVA_VERSION=\"";
    private static final String OS_ARCH_PREFIX = "OS_ARCH=\"";
    private static final String LEGACY_VERSION_MARKER = "pojav_version";
    private static final String LAST_UPDATE_MARKER = "last_check_time";
    private static final String STAGING_PREFIX = ".__void_stage_";
    private static final String BACKUP_PREFIX = ".__void_backup_";

    private VoidRuntimeManager() { }

    public static synchronized List<VoidRuntimeDescriptor> getRuntimes(File runtimeRoot) {
        File root = ensureRuntimeRoot(runtimeRoot);
        ArrayList<VoidRuntimeDescriptor> runtimes = new ArrayList<VoidRuntimeDescriptor>();
        File[] children = root.listFiles();
        if (children == null) throw new IllegalStateException("Unable to list runtime directory");

        for (File child : children) {
            if (!child.isDirectory() || child.getName().startsWith(".__void_")) continue;
            runtimes.add(read(root, child.getName()));
        }
        return runtimes;
    }

    public static String getExactJreName(File runtimeRoot, int majorVersion) {
        for (VoidRuntimeDescriptor runtime : getRuntimes(runtimeRoot)) {
            if (runtime.javaVersion == majorVersion) return runtime.name;
        }
        return null;
    }

    /** Selects the lowest installed Java version that is still compatible with the target. */
    public static String getNearestJreName(File runtimeRoot, int majorVersion) {
        VoidRuntimeDescriptor selected = null;
        int smallestDelta = Integer.MAX_VALUE;
        for (VoidRuntimeDescriptor runtime : getRuntimes(runtimeRoot)) {
            if (runtime.javaVersion < majorVersion) continue;
            int delta = runtime.javaVersion - majorVersion;
            if (delta < smallestDelta) {
                selected = runtime;
                smallestDelta = delta;
            }
        }
        return selected == null ? null : selected.name;
    }

    public static synchronized void installRuntimeNamed(File runtimeRoot, String nativeLibraryDir,
                                           InputStream runtimeInputStream, String name) throws IOException {
        try (InputStream archive = runtimeInputStream) {
            installTransaction(runtimeRoot, name, new StageInstaller() {
                @Override public void install(File stagingDirectory) throws IOException {
                    extractTarXz(archive, stagingDirectory);
                    unpack200(nativeLibraryDir, stagingDirectory);
                    // Validate and prepare all runtime libraries before the staging directory
                    // replaces an existing installation. Import failures must preserve the old runtime.
                    prepareRuntimeDirectory(stagingDirectory, nativeLibraryDir, name);
                }
            });
            forceReread(runtimeRoot, name);
        } finally {
            ProgressLayout.clearProgress(ProgressLayout.UNPACK_RUNTIME);
        }
    }

    public static synchronized void installRuntimeNamedBinpack(File runtimeRoot, String nativeLibraryDir,
                                                   InputStream universalArchive,
                                                   InputStream platformArchive,
                                                   String name, String binpackVersion) throws IOException {
        try (InputStream universal = universalArchive;
             InputStream platform = platformArchive) {
            installTransaction(runtimeRoot, name, new StageInstaller() {
                @Override public void install(File stagingDirectory) throws IOException {
                    extractTarXz(universal, stagingDirectory);
                    extractTarXz(platform, stagingDirectory);
                    unpack200(nativeLibraryDir, stagingDirectory);
                    writeText(new File(stagingDirectory, LEGACY_VERSION_MARKER), binpackVersion);
                    // Complete all runtime preparation before activation so failure preserves
                    // the previously installed runtime in the backup directory.
                    prepareRuntimeDirectory(stagingDirectory, nativeLibraryDir, name);
                }
            });
            forceReread(runtimeRoot, name);
        } finally {
            ProgressLayout.clearProgress(ProgressLayout.UNPACK_RUNTIME);
        }
    }

    /**
     * Installs into a sibling staging directory and swaps it into place only after extraction
     * and Java 8 pack conversion complete. If activation fails, the previous runtime is restored.
     */
    private static void installTransaction(File runtimeRoot, String name,
                                           StageInstaller installer) throws IOException {
        File root = ensureRuntimeRoot(runtimeRoot);
        File destination = VoidArchivePathPolicy.resolveRuntimeDirectory(root, name);
        File staging = createTemporaryDirectory(root, STAGING_PREFIX);
        File backup = null;
        boolean committed = false;

        try {
            installer.install(staging);

            if (destination.exists()) {
                backup = createTemporaryPath(root, BACKUP_PREFIX);
                if (!destination.renameTo(backup)) {
                    throw new IOException("Unable to preserve the currently installed runtime");
                }
            }

            if (!staging.renameTo(destination)) {
                throw new IOException("Unable to activate the newly installed runtime");
            }
            committed = true;
        } finally {
            if (!committed) {
                deleteDirectoryQuietly(staging);
                if (backup != null && backup.exists() && !destination.exists()) {
                    if (!backup.renameTo(destination)) {
                        Log.e("VoidRuntimeManager",
                                "Runtime installation failed and the previous runtime could not be restored from "
                                        + backup.getAbsolutePath());
                    }
                }
            } else if (backup != null) {
                deleteDirectoryQuietly(backup);
            }
        }
    }

    private static File ensureRuntimeRoot(File runtimeRoot) {
        if (runtimeRoot == null) throw new IllegalStateException("Runtime directory is not configured");
        if (!runtimeRoot.exists() && !runtimeRoot.mkdirs() && !runtimeRoot.isDirectory()) {
            throw new IllegalStateException("Unable to create runtime directory");
        }
        if (!runtimeRoot.isDirectory()) throw new IllegalStateException("Runtime root is not a directory");
        try {
            return runtimeRoot.getCanonicalFile();
        } catch (IOException e) {
            throw new IllegalStateException("Unable to resolve runtime directory", e);
        }
    }

    private static File createTemporaryDirectory(File root, String prefix) throws IOException {
        File temporary = createTemporaryPath(root, prefix);
        if (!temporary.mkdir()) throw new IOException("Unable to create runtime staging directory");
        return temporary;
    }

    private static File createTemporaryPath(File root, String prefix) throws IOException {
        File temporary = File.createTempFile(prefix, ".tmp", root);
        if (!temporary.delete()) throw new IOException("Unable to prepare temporary runtime path");
        return temporary;
    }

    private static void deleteDirectoryQuietly(File directory) {
        try {
            if (directory.exists()) {
                org.apache.commons.io.FileUtils.deleteDirectory(directory);
            }
        } catch (IOException e) {
            Log.w("VoidRuntimeManager", "Unable to clean temporary runtime directory "
                    + directory.getAbsolutePath(), e);
        }
    }

    public static synchronized void postPrepare(File runtimeRoot, String nativeLibraryDir, String name) throws IOException {
        File destination = VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name);
        if (!destination.exists()) return;
        prepareRuntimeDirectory(destination, nativeLibraryDir, name);
    }

    private static void prepareRuntimeDirectory(File runtimeDirectory, String nativeLibraryDir,
                                                String runtimeName) throws IOException {
        VoidRuntimeDescriptor runtime = readFromDirectory(runtimeDirectory, runtimeName);
        if (runtime.versionString == null || runtime.arch == null) {
            throw new IOException("Runtime release metadata is missing or invalid");
        }

        File vmPath = JavaRunner.findVmPath(runtimeDirectory, runtime.arch);
        if (vmPath == null) throw new IOException("Could not find libjvm.so after extraction");
        File parent = vmPath.getParentFile();
        if (parent == null || parent.getParentFile() == null) {
            throw new IOException("Unexpected libjvm.so directory layout");
        }
        File libDir = parent.getParentFile();

        File freetypeWithVersion = new File(libDir, "libfreetype.so.6");
        File freetype = new File(libDir, "libfreetype.so");
        if (freetypeWithVersion.exists()
                && (!freetype.exists() || freetypeWithVersion.length() != freetype.length())) {
            if (!freetypeWithVersion.renameTo(freetype)) {
                throw new IOException("Failed to normalize freetype library name");
            }
        }
        copyNativeCompatibilityLibrary(nativeLibraryDir, "libawt_xawt.so", libDir);
    }

    private static void copyNativeCompatibilityLibrary(String nativeLibraryDir, String name,
                                                       File destination) throws IOException {
        File source = new File(nativeLibraryDir, name);
        File target = new File(destination, name);
        try (InputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(target)) {
            IOUtils.copy(input, output);
        }
    }

    public static String readInternalRuntimeVersion(File runtimeRoot, String name) {
        try {
            File versionFile = new File(VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name),
                    LEGACY_VERSION_MARKER);
            return versionFile.isFile() ? readText(versionFile) : null;
        } catch (IOException e) {
            Log.w("VoidRuntimeManager", "Unable to read runtime version marker", e);
            return null;
        }
    }

    public static long readLastUpdateTime(File runtimeRoot, String name) {
        try {
            File updateFile = new File(VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name),
                    LAST_UPDATE_MARKER);
            if (!updateFile.isFile()) return -1;
            return Long.parseLong(readText(updateFile).trim());
        } catch (IOException | NumberFormatException e) {
            return -1;
        }
    }

    public static void writeLastUpdateTime(File runtimeRoot, String name, long time) {
        try {
            File updateFile = new File(VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name),
                    LAST_UPDATE_MARKER);
            writeText(updateFile, Long.toString(time));
        } catch (IOException e) {
            Log.w("VoidRuntimeManager", "Unable to write runtime update marker", e);
        }
    }

    public static synchronized void removeRuntimeNamed(File runtimeRoot, String name) throws IOException {
        File destination = VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name);
        if (destination.exists()) {
            org.apache.commons.io.FileUtils.deleteDirectory(destination);
        }
        CACHE.remove(cacheKey(runtimeRoot, name));
    }

    public static synchronized File getRuntimeHome(File runtimeRoot, String name) {
        try {
            File destination = VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name);
            if (!destination.exists() || read(runtimeRoot, name).versionString == null) {
                throw new IllegalStateException("Selected runtime is broken!");
            }
            return destination;
        } catch (IOException e) {
            throw new IllegalStateException("Selected runtime path is invalid", e);
        }
    }

    public static synchronized VoidRuntimeDescriptor forceReread(File runtimeRoot, String name) {
        CACHE.remove(cacheKey(runtimeRoot, name));
        return read(runtimeRoot, name);
    }

    public static synchronized VoidRuntimeDescriptor read(File runtimeRoot, String name) {
        String key = cacheKey(runtimeRoot, name);
        VoidRuntimeDescriptor cached = CACHE.get(key);
        if (cached != null) return cached;

        File release;
        try {
            release = new File(VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name), "release");
        } catch (IOException e) {
            return new VoidRuntimeDescriptor(name);
        }
        if (!release.isFile()) return new VoidRuntimeDescriptor(name);

        try {
            VoidRuntimeDescriptor descriptor = readFromDirectory(
                    VoidArchivePathPolicy.resolveRuntimeDirectory(runtimeRoot, name), name);
            CACHE.put(key, descriptor);
            return descriptor;
        } catch (IOException | IllegalArgumentException e) {
            return new VoidRuntimeDescriptor(name);
        }
    }

    private static VoidRuntimeDescriptor readFromDirectory(File runtimeDirectory,
                                                            String runtimeName) throws IOException {
        File release = new File(runtimeDirectory, "release");
        if (!release.isFile()) throw new IOException("Runtime release metadata is missing");
        String content = readText(release);
        String javaVersion = extractQuotedValue(content, JAVA_VERSION_PREFIX);
        String osArch = extractQuotedValue(content, OS_ARCH_PREFIX);
        if (javaVersion == null || osArch == null) {
            throw new IOException("Runtime release metadata is invalid");
        }
        int javaVersionInt = parseJavaMajorVersion(javaVersion);
        return new VoidRuntimeDescriptor(runtimeName, javaVersion, osArch, javaVersionInt);
    }

    private static String cacheKey(File runtimeRoot, String name) {
        try {
            return runtimeRoot.getCanonicalPath() + File.separator + name;
        } catch (IOException e) {
            return runtimeRoot.getAbsolutePath() + File.separator + name;
        }
    }

    private static String extractQuotedValue(String content, String prefix) {
        int start = content.indexOf(prefix);
        if (start < 0) return null;
        start += prefix.length();
        int end = content.indexOf('"', start);
        if (end < 0) return null;
        return content.substring(start, end);
    }

    private static int parseJavaMajorVersion(String version) {
        String[] parts = version.split("\\.");
        if (parts.length == 0) throw new IllegalArgumentException("Invalid Java version");
        if ("1".equals(parts[0])) {
            if (parts.length < 2) throw new IllegalArgumentException("Invalid legacy Java version");
            return Integer.parseInt(parts[1]);
        }
        return Integer.parseInt(parts[0]);
    }

    private static String readText(File file) throws IOException {
        try (InputStream input = new FileInputStream(file);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writeText(File file, String value) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Unable to create runtime metadata directory");
        }
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.getFD().sync();
        }
    }

    private static void unpack200(String nativeLibraryDir, File runtimeDirectory) throws IOException {
        Collection<File> packedFiles = new ArrayList<File>();
        collectFilesWithSuffix(runtimeDirectory, ".pack", packedFiles);
        if (packedFiles.isEmpty()) return;

        File workDirectory = new File(nativeLibraryDir);
        if (!workDirectory.isDirectory()) throw new IOException("Native library directory is unavailable");

        for (File packedFile : packedFiles) {
            String packedPath = packedFile.getAbsolutePath();
            String unpackedPath = packedPath.substring(0, packedPath.length() - ".pack".length());
            Process process;
            try {
                process = new ProcessBuilder("./libunpack200.so", "-r", packedPath, unpackedPath)
                        .directory(workDirectory)
                        .redirectErrorStream(true)
                        .start();
                int exitCode = process.waitFor();
                if (exitCode != 0) {
                    throw new IOException("libunpack200 failed with exit code " + exitCode
                            + " for " + packedFile.getName());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while converting Java 8 packed classes", e);
            }
        }
    }

    private static void collectFilesWithSuffix(File directory, String suffix,
                                               Collection<File> destination) throws IOException {
        File[] children = directory.listFiles();
        if (children == null) throw new IOException("Unable to inspect extracted runtime files");
        for (File child : children) {
            if (child.isDirectory()) {
                collectFilesWithSuffix(child, suffix, destination);
            } else if (child.getName().endsWith(suffix)) {
                destination.add(child);
            }
        }
    }

    private static void extractTarXz(InputStream archive, File extractionRoot) throws IOException {
        File root = extractionRoot.getCanonicalFile();
        byte[] buffer = new byte[8192];

        try (TarArchiveInputStream tarInput =
                     new TarArchiveInputStream(new XZCompressorInputStream(archive))) {
            TarArchiveEntry entry;
            while ((entry = tarInput.getNextTarEntry()) != null) {
                File destination = VoidArchivePathPolicy.resolveEntry(root, entry.getName());
                ProgressLayout.setProgress(ProgressLayout.UNPACK_RUNTIME, 100,
                        R.string.global_unpacking, entry.getName());

                if (destination.equals(root)) {
                    if (entry.isDirectory()) continue;
                    throw new IOException("Archive entry targets the runtime root as a file");
                }

                File parent = destination.getParentFile();
                ensureDirectory(parent);

                if (entry.isSymbolicLink()) {
                    String linkTarget = VoidArchivePathPolicy.validateSymbolicLinkTarget(
                            root, destination, entry.getLinkName());
                    if (destination.exists()) {
                        throw new IOException("Archive contains a duplicate symbolic-link path");
                    }
                    try {
                        Os.symlink(linkTarget, destination.getAbsolutePath());
                    } catch (Exception e) {
                        throw new IOException("Unable to create runtime symbolic link "
                                + entry.getName(), e);
                    }
                } else if (entry.isDirectory()) {
                    ensureDirectory(destination);
                } else {
                    if (destination.exists() && destination.isDirectory()) {
                        throw new IOException("Archive file conflicts with an existing directory");
                    }
                    try (FileOutputStream output = new FileOutputStream(destination)) {
                        IOUtils.copyLarge(tarInput, output, buffer);
                    }
                }
            }
        }
    }

    private static void ensureDirectory(File directory) throws IOException {
        if (directory == null) throw new IOException("Runtime archive path has no parent");
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Unable to create runtime directory " + directory.getAbsolutePath());
        }
        if (!directory.isDirectory()) {
            throw new IOException("Runtime archive path component is not a directory");
        }
    }

    private interface StageInstaller {
        void install(File stagingDirectory) throws IOException;
    }
}
