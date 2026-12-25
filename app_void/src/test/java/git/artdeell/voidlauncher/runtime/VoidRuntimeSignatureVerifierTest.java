package git.artdeell.voidlauncher.runtime;

import org.apache.commons.codec.binary.Base64;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class VoidRuntimeSignatureVerifierTest {
    @Test
    public void decodesOnlyWellFormedRsa4096SignatureEntries() {
        String valid = Base64.encodeBase64String(new byte[512]);
        String invalidLength = Base64.encodeBase64String(new byte[128]);
        Map<String, byte[]> decoded = VoidRuntimeSignatureVerifier.decodeSignatureBundle(
                "universal.tar.xz:" + valid + "\n"
                        + "bin-arm64.tar.xz:" + invalidLength + "\n"
                        + "broken-line\n"
                        + ":missing-name\n");

        assertEquals(1, decoded.size());
        assertNotNull(decoded.get("universal.tar.xz"));
        assertEquals(512, decoded.get("universal.tar.xz").length);
        assertNull(decoded.get("bin-arm64.tar.xz"));
    }

    @Test
    public void verifiesArchiveBytesAndRejectsModifiedContent() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();

        byte[] archive = "VOID runtime archive test".getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(pair.getPrivate());
        signer.update(archive);
        byte[] signedDigest = signer.sign();

        VoidRuntimeSignatureVerifier verifier =
                new VoidRuntimeSignatureVerifier(pair.getPublic());
        assertTrue(verifier.verify(new ByteArrayInputStream(archive), signedDigest));

        byte[] modified = "modified runtime archive".getBytes(StandardCharsets.UTF_8);
        assertFalse(verifier.verify(new ByteArrayInputStream(modified), signedDigest));
        assertFalse(verifier.verify(new ByteArrayInputStream(archive), null));
    }

    @Test
    public void ignoresEmptyAndMalformedSignatureBundles() {
        assertTrue(VoidRuntimeSignatureVerifier.decodeSignatureBundle(null).isEmpty());
        assertTrue(VoidRuntimeSignatureVerifier.decodeSignatureBundle("").isEmpty());
        assertTrue(VoidRuntimeSignatureVerifier.decodeSignatureBundle("no-separator").isEmpty());
    }
}
