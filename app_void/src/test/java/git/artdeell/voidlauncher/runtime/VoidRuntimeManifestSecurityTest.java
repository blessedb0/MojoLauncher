package git.artdeell.voidlauncher.runtime;

import org.junit.Test;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class VoidRuntimeManifestSecurityTest {
    private static final String JSON = "{\"schemaVersion\":1,\"javaMajor\":21,\"releaseSequence\":7,"
            + "\"architecture\":\"arm64\",\"artifacts\":["
            + "{\"fileName\":\"universal.tar.xz\",\"sizeBytes\":12,\"sha256\":\""
            + "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\"},"
            + "{\"fileName\":\"bin-arm64.tar.xz\",\"sizeBytes\":8,\"sha256\":\""
            + "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789\"}]}";

    @Test public void verifiesExactRawBytesBeforeParsing() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        VoidRuntimeManifestAuthenticator.AuthenticatedManifest result =
                authenticate(raw, envelope("key-a", pair, raw), pair);
        assertEquals(21, result.manifest.javaMajor);
        assertEquals("key-a", result.keyId);
        assertArrayEquals(raw, result.getSignedBytes());
    }

    @Test public void rejectsAlteredManifestBytes() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] signature = envelope("key-a", pair, raw); raw[raw.length - 2] ^= 1;
        expectInvalid(() -> authenticate(raw, signature, pair));
    }

    @Test public void rejectsAlteredSignatureBytes() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("key-a", pair, raw);
        env[env.length - 1] = env[env.length - 1] == 'A' ? (byte)'B' : (byte)'A';
        expectInvalid(() -> authenticate(raw, env, pair));
    }

    @Test public void rejectsUnknownKeyIdWithoutFallback() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("unknown", pair, raw);
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, env, id -> null, 21, "arm64"));
    }

    @Test public void rejectsUnsupportedAlgorithm() {
        byte[] env = (VoidRuntimeManifestAuthenticator.ENVELOPE_MAGIC
                + "\nkey-a\nSHA1withRSA\nAQ==").getBytes(StandardCharsets.US_ASCII);
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(env));
    }

    @Test public void rejectsMalformedBase64AndEnvelopeShape() {
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(
                wire("key-a", "SHA256withRSA", "%%%")));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(
                "bad\nkey-a\nSHA256withRSA\nAQ==".getBytes(StandardCharsets.US_ASCII)));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(
                (VoidRuntimeManifestAuthenticator.ENVELOPE_MAGIC
                        + "\nkey-a\nSHA256withRSA\nAQ==\n").getBytes(StandardCharsets.US_ASCII)));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(
                (VoidRuntimeManifestAuthenticator.ENVELOPE_MAGIC
                        + "\n../key\nSHA256withRSA\nAQ==").getBytes(StandardCharsets.US_ASCII)));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(new byte[2049]));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(
                (VoidRuntimeManifestAuthenticator.ENVELOPE_MAGIC
                        + "\r\nkey-a\nSHA256withRSA\nAQ==").getBytes(StandardCharsets.US_ASCII)));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.parseEnvelope(
                "universal.tar.xz:legacy".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test public void rejectsOversizedAndTruncatedDocuments() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("key-a", pair, raw);
        byte[] huge = new byte[65537];
        expectInvalid(() -> authenticate(huge, env, pair));
        byte[] truncated = new byte[raw.length - 3];
        System.arraycopy(raw, 0, truncated, 0, truncated.length);
        byte[] truncatedEnvelope = envelope("key-a", pair, truncated);
        expectInvalid(() -> authenticate(truncated, truncatedEnvelope, pair));
    }

    @Test public void rejectsDuplicateJsonKeysAfterValidSignature() throws Exception {
        KeyPair pair = keyPair();
        byte[] raw = JSON.replace("\"javaMajor\":21,", "\"javaMajor\":21,\"javaMajor\":21,")
                .getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("key-a", pair, raw);
        expectInvalid(() -> authenticate(raw, env, pair));
    }

    @Test public void rejectsInvalidArtifactMetadataAfterValidSignature() throws Exception {
        KeyPair pair = keyPair();
        byte[] raw = JSON.replace("\"sizeBytes\":12", "\"sizeBytes\":-1")
                .getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("key-a", pair, raw);
        expectInvalid(() -> authenticate(raw, env, pair));
    }

    @Test public void rejectsRuntimeMajorAndArchitectureMismatch() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("key-a", pair, raw);
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, env, id -> pair.getPublic(), 17, "arm64"));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, env, id -> pair.getPublic(), 21, "x86_64"));
    }

    @Test public void acceptsNewKeyDuringExplicitRotationOverlap() throws Exception {
        KeyPair oldKey = keyPair(), newKey = keyPair();
        byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("void-2027", newKey, raw);
        Map<String, java.security.PublicKey> keys = new HashMap<>();
        keys.put("legacy-transition", oldKey.getPublic());
        keys.put("void-2027", newKey.getPublic());
        assertEquals("void-2027", VoidRuntimeManifestAuthenticator.authenticate(
                raw, env, keys::get, 21, "arm64").keyId);
        byte[] oldEnvelope = envelope("legacy-transition", oldKey, raw);
        assertEquals("legacy-transition", VoidRuntimeManifestAuthenticator.authenticate(
                raw, oldEnvelope, keys::get, 21, "arm64").keyId);
    }

    @Test public void rejectsRsaSignatureLengthMismatch() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] malformed = wire("key-a", "SHA256withRSA", "AQ==");
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, malformed, id -> pair.getPublic(), 21, "arm64"));
    }

    @Test public void rejectsNonRsaAndWeakRsaKeys() throws Exception {
        byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        KeyPair ec = KeyPairGenerator.getInstance("EC").generateKeyPair();
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, wire("key-a", "SHA256withRSA", "AQ=="), id -> ec.getPublic(), 21, "arm64"));
        KeyPairGenerator weakGenerator = KeyPairGenerator.getInstance("RSA");
        weakGenerator.initialize(1024);
        KeyPair weak = weakGenerator.generateKeyPair();
        byte[] weakEnvelope = envelope("key-a", weak, raw);
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, weakEnvelope, id -> weak.getPublic(), 21, "arm64"));
    }

    @Test public void rejectsInvalidUtf8EvenWhenSignatureMatches() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = new byte[] {(byte)0xc3, (byte)0x28};
        byte[] env = envelope("key-a", pair, raw);
        expectInvalid(() -> authenticate(raw, env, pair));
    }

    @Test public void rejectsMissingResolverAndInvalidExpectedRuntime() throws Exception {
        KeyPair pair = keyPair(); byte[] raw = JSON.getBytes(StandardCharsets.UTF_8);
        byte[] env = envelope("key-a", pair, raw);
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(raw, env, null, 21, "arm64"));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, env, id -> pair.getPublic(), 8, "arm64"));
        expectInvalid(() -> VoidRuntimeManifestAuthenticator.authenticate(
                raw, env, id -> pair.getPublic(), 21, "mips"));
    }

    private static VoidRuntimeManifestAuthenticator.AuthenticatedManifest authenticate(
            byte[] raw, byte[] env, KeyPair pair) {
        return VoidRuntimeManifestAuthenticator.authenticate(
                raw, env, id -> "key-a".equals(id) ? pair.getPublic() : null, 21, "arm64");
    }

    private static KeyPair keyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static byte[] envelope(String keyId, KeyPair pair, byte[] raw) throws Exception {
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(pair.getPrivate()); signer.update(raw);
        return wire(keyId, "SHA256withRSA", java.util.Base64.getEncoder().encodeToString(signer.sign()));
    }

    private static byte[] wire(String keyId, String algorithm, String signature) {
        return (VoidRuntimeManifestAuthenticator.ENVELOPE_MAGIC + "\n" + keyId + "\n"
                + algorithm + "\n" + signature).getBytes(StandardCharsets.US_ASCII);
    }

    private interface CheckedAction { void run() throws Exception; }

    private static void expectInvalid(CheckedAction action) {
        try { action.run(); fail("Expected rejection"); }
        catch (IllegalArgumentException expected) { }
        catch (Exception unexpected) { throw new AssertionError(unexpected); }
    }
}
