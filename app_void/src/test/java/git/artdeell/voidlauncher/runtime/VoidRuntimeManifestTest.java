package git.artdeell.voidlauncher.runtime;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class VoidRuntimeManifestTest {
    private static final String HASH_A = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String HASH_B = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789";

    @Test
    public void parsesValidManifestAndExposesImmutableMetadata() {
        VoidRuntimeManifest manifest = VoidRuntimeManifest.parse(validManifest("arm64", 21, 42));

        assertEquals(1, manifest.schemaVersion);
        assertEquals(21, manifest.javaMajor);
        assertEquals(42L, manifest.releaseSequence);
        assertEquals("arm64", manifest.architecture);
        assertEquals(2, manifest.artifacts.size());
        assertEquals(8192L, manifest.getArtifact("universal.tar.xz").sizeBytes);
        assertEquals(HASH_A, manifest.getArtifact("universal.tar.xz").sha256);
        assertNotNull(manifest.getArtifact("bin-arm64.tar.xz"));
        assertNull(manifest.getArtifact("bin-x86.tar.xz"));
        try {
            manifest.artifacts.clear();
            fail("Manifest artifact map must be immutable");
        } catch (UnsupportedOperationException expected) {
            // Expected.
        }
    }

    @Test
    public void acceptsAllCurrentlyManagedMajorsAndArchitectureLabels() {
        int[] majors = {17, 21, 25};
        String[] architectures = {"arm64", "arm", "x86_64", "x86"};
        for (int major : majors) {
            for (String architecture : architectures) {
                VoidRuntimeManifest manifest = VoidRuntimeManifest.parse(
                        validManifest(architecture, major, 1));
                assertEquals(major, manifest.javaMajor);
                assertEquals(architecture, manifest.architecture);
                assertNotNull(manifest.getArtifact("bin-" + architecture + ".tar.xz"));
            }
        }
    }

    @Test
    public void parsesUtf8ByteInputAndNormalizesSha256Case() {
        String json = validManifest("x86", 17, 3).replace(HASH_A, HASH_A.toUpperCase());
        VoidRuntimeManifest manifest = VoidRuntimeManifest.parse(json.getBytes(StandardCharsets.UTF_8));
        assertEquals(HASH_A, manifest.getArtifact("universal.tar.xz").sha256);
    }

    @Test
    public void matchesObservedArchiveSizeAndDigestExactly() {
        VoidRuntimeManifest manifest = VoidRuntimeManifest.parse(validManifest("arm", 25, 9));
        assertTrue(manifest.matchesArtifact("universal.tar.xz", 8192, HASH_A));
        assertTrue(manifest.matchesArtifact("universal.tar.xz", 8192, HASH_A.toUpperCase()));
        assertFalse(manifest.matchesArtifact("universal.tar.xz", 8191, HASH_A));
        assertFalse(manifest.matchesArtifact("universal.tar.xz", 8192, HASH_B));
        assertFalse(manifest.matchesArtifact("unknown.tar.xz", 8192, HASH_A));
        assertFalse(manifest.matchesArtifact("universal.tar.xz", 8192, "not-a-hash"));
    }

    @Test
    public void rejectsNullEmptyAndOversizedDocuments() {
        assertInvalid((String) null);
        assertInvalid("");
        assertInvalid(repeat(' ', 64 * 1024 + 1));
        assertInvalid((byte[]) null);
        assertInvalid(new byte[] {(byte) 0xc3, (byte) 0x28});
        assertInvalid(new byte[0]);
    }

    @Test
    public void rejectsUnknownSchemaJavaMajorAndArchitecture() {
        assertInvalid(validManifest("arm64", 21, 1).replace("\"schemaVersion\":1", "\"schemaVersion\":2"));
        assertInvalid(validManifest("arm64", 8, 1));
        assertInvalid(validManifest("arm64", 23, 1));
        assertInvalid(validManifest("mips", 21, 1));
    }

    @Test
    public void rejectsInvalidReleaseSequenceAndNonIntegralNumbers() {
        assertInvalid(validManifest("arm64", 21, 1).replace("\"releaseSequence\":1", "\"releaseSequence\":0"));
        assertInvalid(validManifest("arm64", 21, 1).replace("\"releaseSequence\":1", "\"releaseSequence\":-1"));
        assertInvalid(validManifest("arm64", 21, 1).replace("\"releaseSequence\":1", "\"releaseSequence\":1.0"));
        assertInvalid(validManifest("arm64", 21, 1).replace("\"releaseSequence\":1", "\"releaseSequence\":1e2"));
        assertInvalid(validManifest("arm64", 21, 1).replace("\"releaseSequence\":1", "\"releaseSequence\":9223372036854775808"));
    }

    @Test
    public void rejectsMissingAndUnsupportedRootFields() {
        assertInvalid(validManifest("arm64", 21, 1).replace(",\"releaseSequence\":1", ""));
        assertInvalid(validManifest("arm64", 21, 1).replace("\"artifacts\":", "\"futureField\":true,\"artifacts\":"));
    }

    @Test
    public void rejectsDuplicateKeysAtRootAndArtifactLevels() {
        assertInvalid(validManifest("arm64", 21, 1).replace("\"schemaVersion\":1", "\"schemaVersion\":1,\"schemaVersion\":1"));
        assertInvalid(validManifest("arm64", 21, 1).replace("\"sizeBytes\":8192", "\"sizeBytes\":8192,\"sizeBytes\":8192"));
        assertInvalid(validManifest("arm64", 21, 1).replace("\"schemaVersion\":1", "\"schemaVersion\":1,\"schema\\u0056ersion\":1"));
    }

    @Test
    public void rejectsMissingDuplicateAndUnexpectedArtifacts() {
        String valid = validManifest("arm64", 21, 1);
        assertInvalid(valid.replace(",{\"fileName\":\"bin-arm64.tar.xz\",\"sizeBytes\":4096,\"sha256\":\"" + HASH_B + "\"}", ""));
        assertInvalid(valid.replace("bin-arm64.tar.xz", "universal.tar.xz"));
        assertInvalid(valid.replace("bin-arm64.tar.xz", "bin-x86.tar.xz"));
        assertInvalid(valid.replace("\"artifacts\":[", "\"artifacts\":[{"));
    }

    @Test
    public void rejectsUnsafeOrUnknownArchiveFilenames() {
        String valid = validManifest("arm64", 21, 1);
        assertInvalid(valid.replace("universal.tar.xz", "../universal.tar.xz"));
        assertInvalid(valid.replace("universal.tar.xz", "/universal.tar.xz"));
        assertInvalid(valid.replace("universal.tar.xz", "https://host/universal.tar.xz"));
        assertInvalid(valid.replace("universal.tar.xz", "folder\\\\universal.tar.xz"));
        assertInvalid(valid.replace("universal.tar.xz", "universal.tar.xz?download=1"));
    }

    @Test
    public void rejectsInvalidSizesAndDigests() {
        String valid = validManifest("arm64", 21, 1);
        assertInvalid(valid.replace("\"sizeBytes\":8192", "\"sizeBytes\":0"));
        assertInvalid(valid.replace("\"sizeBytes\":8192", "\"sizeBytes\":-1"));
        assertInvalid(valid.replace("\"sizeBytes\":8192", "\"sizeBytes\":1.5"));
        assertInvalid(valid.replace("\"sizeBytes\":8192", "\"sizeBytes\":9223372036854775808"));
        assertInvalid(valid.replace(HASH_A, "short"));
        assertInvalid(valid.replace(HASH_A, repeat('g', 64)));
    }

    @Test
    public void rejectsWrongJsonTypesMalformedSyntaxAndTrailingContent() {
        String valid = validManifest("arm64", 21, 1);
        assertInvalid(valid.replace("\"javaMajor\":21", "\"javaMajor\":\"21\""));
        assertInvalid(valid.replace("\"artifacts\":[", "\"artifacts\":{"));
        assertInvalid(valid.substring(0, valid.length() - 1));
        assertInvalid(valid + " true");
        assertInvalid(valid.replace("\"schemaVersion\":1", "//comment\n\"schemaVersion\":1"));
        assertInvalid(valid.replace("\"schemaVersion\":1", "\"schemaVersion\":01"));
        assertInvalid(valid.replace("\"architecture\":\"arm64\"", "\"architecture\":\"\\uD800\""));
        assertInvalid(valid.replace("\"javaMajor\":21", "\"javaMajor\":NaN"));
    }

    @Test
    public void rejectsExtraArtifactFieldsAndIncorrectArtifactTypes() {
        String valid = validManifest("arm64", 21, 1);
        assertInvalid(valid.replace("\"sha256\":\"" + HASH_A + "\"", "\"sha256\":\"" + HASH_A + "\",\"url\":\"https://example.invalid/a\""));
        assertInvalid(valid.replace("\"sha256\":\"" + HASH_A + "\"", "\"sha256\":null"));
    }

    @Test
    public void rejectsTooManyNestedJsonValues() {
        StringBuilder nested = new StringBuilder();
        for (int i = 0; i < 14; i++) nested.append('[');
        nested.append('0');
        for (int i = 0; i < 14; i++) nested.append(']');
        assertInvalid(nested.toString());
    }

    private static String validManifest(String architecture, int javaMajor, long sequence) {
        return "{\"schemaVersion\":1,\"javaMajor\":" + javaMajor
                + ",\"releaseSequence\":" + sequence
                + ",\"architecture\":\"" + architecture + "\",\"artifacts\":["
                + "{\"fileName\":\"universal.tar.xz\",\"sizeBytes\":8192,\"sha256\":\""
                + HASH_A + "\"},"
                + "{\"fileName\":\"bin-" + architecture + ".tar.xz\",\"sizeBytes\":4096,\"sha256\":\""
                + HASH_B + "\"}]}";
    }

    private static void assertInvalid(String input) {
        try {
            VoidRuntimeManifest.parse(input);
            fail("Expected invalid manifest to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
    }

    private static void assertInvalid(byte[] input) {
        try {
            VoidRuntimeManifest.parse(input);
            fail("Expected invalid manifest bytes to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
    }

    private static String repeat(char value, int count) {
        char[] chars = new char[count];
        java.util.Arrays.fill(chars, value);
        return new String(chars);
    }
}
