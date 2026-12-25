package git.artdeell.voidlauncher.runtime;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class VoidArchivePathPolicyTest {
    @Test
    public void acceptsEntriesInsideExtractionRoot() throws Exception {
        File root = createTempDirectory("void-path-root");
        File resolved = VoidArchivePathPolicy.resolveEntry(root, "lib/aarch64/libjvm.so");
        assertEquals(new File(root, "lib/aarch64/libjvm.so").getCanonicalFile(), resolved);
    }

    @Test
    public void rejectsTraversalAbsoluteAndWindowsDrivePaths() throws Exception {
        File root = createTempDirectory("void-path-root");
        assertRejected(() -> VoidArchivePathPolicy.resolveEntry(root, "../../outside"));
        assertRejected(() -> VoidArchivePathPolicy.resolveEntry(root, "/system/bin/sh"));
        assertRejected(() -> VoidArchivePathPolicy.resolveEntry(root, "C:/Windows/system32"));
        assertRejected(() -> VoidArchivePathPolicy.resolveEntry(root, "folder\\..\\outside"));
    }

    @Test
    public void rejectsRuntimeNamesThatCanEscapeTheRuntimeRoot() throws Exception {
        File root = createTempDirectory("void-runtime-root");
        assertRejected(() -> VoidArchivePathPolicy.resolveRuntimeDirectory(root, "../other"));
        assertRejected(() -> VoidArchivePathPolicy.resolveRuntimeDirectory(root, "nested/runtime"));
        assertRejected(() -> VoidArchivePathPolicy.resolveRuntimeDirectory(root, ".."));
    }

    @Test
    public void rejectsSymbolicLinksThatEscapeTheExtractionRoot() throws Exception {
        File root = createTempDirectory("void-link-root");
        File link = new File(root, "lib/link");
        assertRejected(() ->
                VoidArchivePathPolicy.validateSymbolicLinkTarget(root, link, "../../../outside"));
        assertRejected(() ->
                VoidArchivePathPolicy.validateSymbolicLinkTarget(root, link, "/system/lib/libc.so"));
    }

    @Test
    public void rejectsEntriesReachedThroughAnEscapingSymbolicLink() throws Exception {
        File root = createTempDirectory("void-link-root");
        File outside = createTempDirectory("void-link-outside");
        try {
            Files.createSymbolicLink(new File(root, "redirect").toPath(), outside.toPath());
        } catch (UnsupportedOperationException | IOException e) {
            // The production target is Android/Linux; this test runs where symlink support exists.
            return;
        }

        assertRejected(() -> VoidArchivePathPolicy.resolveEntry(root, "redirect/escape.txt"));
    }

    private static File createTempDirectory(String prefix) throws IOException {
        File directory = File.createTempFile(prefix, ".tmp");
        if (!directory.delete() || !directory.mkdir()) {
            throw new IOException("Unable to create test directory");
        }
        return directory;
    }

    private static void assertRejected(CheckedPath action) throws Exception {
        try {
            action.run();
            fail("Expected the path policy to reject the supplied path");
        } catch (IOException expected) {
            // Expected.
        }
    }

    private interface CheckedPath {
        void run() throws Exception;
    }
}
