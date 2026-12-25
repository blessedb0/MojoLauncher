package git.artdeell.voidlauncher.runtime;

import java.io.File;
import java.io.IOException;

/**
 * Path validation for untrusted runtime archives.
 *
 * Archive paths and symbolic-link targets must remain inside the runtime installation root.
 * Canonical paths are used so that a previously extracted symlink cannot redirect a later
 * archive entry outside the staging directory.
 */
public final class VoidArchivePathPolicy {
    private VoidArchivePathPolicy() { }

    public static File resolveRuntimeDirectory(File runtimeRoot, String runtimeName) throws IOException {
        if (runtimeRoot == null) throw new IOException("Runtime root is missing");
        if (runtimeName == null || runtimeName.length() == 0
                || ".".equals(runtimeName) || "..".equals(runtimeName)
                || runtimeName.indexOf('/') >= 0 || runtimeName.indexOf('\\') >= 0
                || runtimeName.indexOf('\0') >= 0) {
            throw new IOException("Invalid runtime name");
        }

        File root = runtimeRoot.getCanonicalFile();
        File target = new File(root, runtimeName).getCanonicalFile();
        if (!root.equals(target.getParentFile())) {
            throw new IOException("Runtime directory escapes its root");
        }
        return target;
    }

    public static File resolveEntry(File extractionRoot, String entryName) throws IOException {
        if (extractionRoot == null) throw new IOException("Extraction root is missing");
        if (entryName == null || entryName.length() == 0 || entryName.indexOf('\0') >= 0
                || entryName.indexOf('\\') >= 0 || entryName.startsWith("/")
                || hasWindowsDrivePrefix(entryName)) {
            throw new IOException("Invalid archive entry path");
        }

        File root = extractionRoot.getCanonicalFile();
        File destination = new File(root, entryName).getCanonicalFile();
        requireWithinRoot(root, destination, "Archive entry escapes extraction root");
        return destination;
    }

    public static String validateSymbolicLinkTarget(File extractionRoot, File linkPath,
                                                     String linkTarget) throws IOException {
        if (linkTarget == null || linkTarget.length() == 0 || linkTarget.indexOf('\0') >= 0
                || linkTarget.indexOf('\\') >= 0 || linkTarget.startsWith("/")
                || hasWindowsDrivePrefix(linkTarget)) {
            throw new IOException("Invalid symbolic-link target");
        }

        File root = extractionRoot.getCanonicalFile();
        File linkParent = linkPath.getParentFile();
        if (linkParent == null) throw new IOException("Symbolic link has no parent directory");
        File canonicalParent = linkParent.getCanonicalFile();
        requireWithinRoot(root, canonicalParent, "Symbolic-link parent escapes extraction root");

        File resolvedTarget = new File(canonicalParent, linkTarget).getCanonicalFile();
        requireWithinRoot(root, resolvedTarget, "Symbolic-link target escapes extraction root");
        return linkTarget;
    }

    private static boolean hasWindowsDrivePrefix(String path) {
        return path.length() >= 2
                && ((path.charAt(0) >= 'A' && path.charAt(0) <= 'Z')
                || (path.charAt(0) >= 'a' && path.charAt(0) <= 'z'))
                && path.charAt(1) == ':';
    }

    private static void requireWithinRoot(File root, File candidate, String message) throws IOException {
        String rootPath = root.getCanonicalPath();
        String candidatePath = candidate.getCanonicalPath();
        if (!candidatePath.equals(rootPath)
                && !candidatePath.startsWith(rootPath + File.separator)) {
            throw new IOException(message);
        }
    }
}
