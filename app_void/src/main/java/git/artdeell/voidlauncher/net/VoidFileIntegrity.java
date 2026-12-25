package git.artdeell.voidlauncher.net;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** VOID-owned file integrity checks used by metadata, installer and modpack downloads. */
public final class VoidFileIntegrity {
    private static final int SHA1_HEX_LENGTH = 40;
    private static final int HASH_BUFFER_SIZE = 65536;
    private static final int MAX_DOWNLOAD_ATTEMPTS = 5;

    private VoidFileIntegrity() { }

    public static boolean matchesSha1(File file, String expectedSha1) throws IOException {
        if (file == null || !file.isFile()) return false;
        byte[] expected = decodeSha1(expectedSha1);
        byte[] actual = calculateSha1(file);
        return MessageDigest.isEqual(expected, actual);
    }

    /**
     * Preserves the launcher's previous semantics: absent checksum accepts an existing file;
     * otherwise a missing or mismatched file is downloaded and checked up to five times.
     */
    public static void ensureSha1(File outputFile, String expectedSha1, DownloadAction action)
            throws IOException {
        if (outputFile == null) throw new IllegalArgumentException("Output file is required");
        if (action == null) throw new IllegalArgumentException("Download action is required");

        if (expectedSha1 == null) {
            if (outputFile.exists()) return;
            action.download();
            return;
        }

        boolean valid = matchesSha1(outputFile, expectedSha1);
        int attempts = 0;
        while (attempts < MAX_DOWNLOAD_ATTEMPTS && !valid) {
            attempts++;
            action.download();
            valid = matchesSha1(outputFile, expectedSha1);
        }

        if (!valid) {
            throw new VoidVerificationException(
                    "SHA-1 verification failed after " + MAX_DOWNLOAD_ATTEMPTS + " download attempts");
        }
    }

    private static byte[] calculateSha1(File file) throws IOException {
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-1 digest is unavailable", e);
        }

        byte[] buffer = new byte[HASH_BUFFER_SIZE];
        try (FileInputStream input = new FileInputStream(file)) {
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (count > 0) digest.update(buffer, 0, count);
            }
        }
        return digest.digest();
    }

    private static byte[] decodeSha1(String value) throws IOException {
        if (value == null || value.length() != SHA1_HEX_LENGTH) {
            throw new IOException("Invalid SHA-1 value: expected 40 hexadecimal characters");
        }

        byte[] decoded = new byte[SHA1_HEX_LENGTH / 2];
        for (int i = 0; i < decoded.length; i++) {
            int high = Character.digit(value.charAt(i * 2), 16);
            int low = Character.digit(value.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) {
                throw new IOException("Invalid SHA-1 value: non-hexadecimal character");
            }
            decoded[i] = (byte) ((high << 4) | low);
        }
        return decoded;
    }

    public interface DownloadAction {
        void download() throws IOException;
    }
}
