package git.artdeell.voidlauncher.net;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class VoidFileIntegrityTest {
    @Test
    public void verifiesKnownShaOneDigestAndUppercaseHex() throws Exception {
        File file = writeTempFile("abc");
        String knownSha1 = "a9993e364706816aba3e25717850c26c9cd0d89d";

        assertTrue(VoidFileIntegrity.matchesSha1(file, knownSha1));
        assertTrue(VoidFileIntegrity.matchesSha1(file, knownSha1.toUpperCase(java.util.Locale.ROOT)));
        assertFalse(VoidFileIntegrity.matchesSha1(file, "0000000000000000000000000000000000000000"));
    }

    @Test
    public void rejectsMalformedShaOneValues() throws Exception {
        File file = writeTempFile("abc");
        try {
            VoidFileIntegrity.matchesSha1(file, "not-a-sha1");
            fail("Malformed SHA-1 must be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("SHA-1"));
        }
    }

    @Test
    public void retriesDownloadUntilChecksumMatches() throws Exception {
        File file = writeTempFile("bad");
        final int[] attempts = {0};
        VoidFileIntegrity.ensureSha1(file,
                "a9993e364706816aba3e25717850c26c9cd0d89d",
                () -> {
                    attempts[0]++;
                    write(file, "abc");
                });

        assertEquals(1, attempts[0]);
        assertTrue(VoidFileIntegrity.matchesSha1(file,
                "a9993e364706816aba3e25717850c26c9cd0d89d"));
    }

    @Test
    public void preservesFiveAttemptLimitAndVerificationException() throws Exception {
        File file = writeTempFile("bad");
        final int[] attempts = {0};
        try {
            VoidFileIntegrity.ensureSha1(file,
                    "a9993e364706816aba3e25717850c26c9cd0d89d",
                    () -> {
                        attempts[0]++;
                        write(file, "still-wrong");
                    });
            fail("Incorrect file checksum must fail after five attempts");
        } catch (VoidVerificationException expected) {
            assertEquals(5, attempts[0]);
        }
    }

    @Test
    public void missingChecksumKeepsExistingFileWithoutRedownload() throws Exception {
        File file = writeTempFile("existing");
        final int[] calls = {0};

        VoidFileIntegrity.ensureSha1(file, null, () -> calls[0]++);

        assertEquals(0, calls[0]);
        assertTrue(file.isFile());
    }

    @Test
    public void missingFileWithoutChecksumIsDownloadedOnce() throws Exception {
        File root = Files.createTempDirectory("void-integrity").toFile();
        File file = new File(root, "artifact.jar");
        final int[] calls = {0};

        VoidFileIntegrity.ensureSha1(file, null, () -> {
            calls[0]++;
            write(file, "downloaded");
        });

        assertEquals(1, calls[0]);
        assertTrue(file.isFile());
    }

    private static File writeTempFile(String value) throws IOException {
        File file = File.createTempFile("void-integrity", ".bin");
        write(file, value);
        return file;
    }

    private static void write(File file, String value) throws IOException {
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
        }
    }
}
