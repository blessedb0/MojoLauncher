package git.artdeell.voidlauncher.runtime;

import java.nio.charset.Charset;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAKey;
import org.apache.commons.codec.binary.Base64;

/** Authenticates schema-v1 manifests before parsing or trusting any manifest metadata. */
public final class VoidRuntimeManifestAuthenticator {
    public static final String ALGORITHM = "SHA256withRSA";
    public static final String ENVELOPE_MAGIC = "VOID-MANIFEST-SIGNATURE-V1";
    private static final int MAX_MANIFEST_BYTES = 64 * 1024;
    private static final int MAX_ENVELOPE_BYTES = 2048;
    private static final Charset ASCII = Charset.forName("US-ASCII");

    private VoidRuntimeManifestAuthenticator() { }

    /** Resolves only explicitly trusted key identifiers. Implementations must not fall back. */
    public interface TrustedKeyResolver {
        PublicKey resolve(String keyId);
    }

    /** Immutable parsed envelope. The wire form is four LF-separated ASCII lines. */
    public static final class Envelope {
        public final String keyId;
        public final String algorithm;
        private final byte[] signature;

        private Envelope(String keyId, String algorithm, byte[] signature) {
            this.keyId = keyId;
            this.algorithm = algorithm;
            this.signature = signature.clone();
        }

        public byte[] getSignature() { return signature.clone(); }
    }

    /** Authenticated metadata; parsing occurs only after exact-byte signature verification. */
    public static final class AuthenticatedManifest {
        public final VoidRuntimeManifest manifest;
        public final String keyId;
        private final byte[] signedBytes;

        private AuthenticatedManifest(VoidRuntimeManifest manifest, String keyId, byte[] bytes) {
            this.manifest = manifest;
            this.keyId = keyId;
            this.signedBytes = bytes.clone();
        }

        public byte[] getSignedBytes() { return signedBytes.clone(); }
    }

    public static Envelope parseEnvelope(byte[] encoded) {
        if (encoded == null || encoded.length == 0 || encoded.length > MAX_ENVELOPE_BYTES) {
            throw invalid("Signature envelope length is invalid");
        }
        for (byte value : encoded) {
            int c = value & 0xff;
            if (c > 0x7f || c == '\r' || c == 0) {
                throw invalid("Envelope must be ASCII with LF separators");
            }
        }
        String wire = new String(encoded, ASCII);
        String[] fields = wire.split("\\n", -1);
        if (fields.length != 4 || !ENVELOPE_MAGIC.equals(fields[0])) {
            throw invalid("Malformed signature envelope");
        }
        String keyId = fields[1];
        if (!isValidKeyId(keyId)) throw invalid("Invalid signing key identifier");
        if (!ALGORITHM.equals(fields[2])) throw invalid("Unsupported manifest signature algorithm");
        String base64 = fields[3];
        if (base64.length() == 0 || base64.length() > 1024) {
            throw invalid("Invalid signature encoding length");
        }
        final byte[] signature;
        try {
            signature = Base64.decodeBase64(base64);
        } catch (IllegalArgumentException e) {
            throw invalid("Malformed signature Base64", e);
        }
        if (!Base64.isBase64(base64) || !Base64.encodeBase64String(signature).equals(base64)) {
            throw invalid("Non-canonical signature Base64");
        }
        if (signature.length == 0) throw invalid("Empty signature");
        return new Envelope(keyId, fields[2], signature);
    }

    /**
     * Verifies the exact received byte array, then parses it and checks its intended runtime.
     * The caller must supply a resolver backed by a coordinator-approved trust set.
     */
    public static AuthenticatedManifest authenticate(byte[] rawManifest, byte[] envelopeBytes,
                                                       TrustedKeyResolver resolver,
                                                       int expectedJavaMajor,
                                                       String expectedArchitecture) {
        if (rawManifest == null || rawManifest.length == 0 || rawManifest.length > MAX_MANIFEST_BYTES) {
            throw invalid("Manifest byte length is invalid");
        }
        if (resolver == null) throw invalid("Trusted-key resolver is missing");
        if (expectedJavaMajor != 17 && expectedJavaMajor != 21 && expectedJavaMajor != 25) {
            throw invalid("Unsupported expected Java major");
        }
        if (!isArchitecture(expectedArchitecture)) throw invalid("Unsupported expected architecture");

        Envelope envelope = parseEnvelope(envelopeBytes);
        PublicKey key = resolver.resolve(envelope.keyId);
        if (key == null) throw invalid("Unknown signing key identifier");
        if (!(key instanceof RSAKey)) throw invalid("Signing key is not RSA");
        int modulusBits = ((RSAKey) key).getModulus().bitLength();
        if (modulusBits < 2048 || modulusBits > 4096) {
            throw invalid("RSA key size is outside the allowed range");
        }
        if (envelope.signature.length != (((RSAKey) key).getModulus().bitLength() + 7) / 8) {
            throw invalid("Signature length does not match the RSA key");
        }

        try {
            Signature verifier = Signature.getInstance(ALGORITHM);
            verifier.initVerify(key);
            verifier.update(rawManifest);
            if (!verifier.verify(envelope.signature)) {
                throw invalid("Manifest signature verification failed");
            }
        } catch (GeneralSecurityException e) {
            throw invalid("Unable to verify manifest signature", e);
        }

        // Parsing only after successful authentication prevents unauthenticated metadata use.
        VoidRuntimeManifest manifest = VoidRuntimeManifest.parse(rawManifest);
        if (manifest.javaMajor != expectedJavaMajor
                || !expectedArchitecture.equals(manifest.architecture)) {
            throw invalid("Authenticated manifest targets a different runtime");
        }
        return new AuthenticatedManifest(manifest, envelope.keyId, rawManifest);
    }

    private static boolean isValidKeyId(String keyId) {
        if (keyId == null || keyId.length() == 0 || keyId.length() > 64) return false;
        for (int i = 0; i < keyId.length(); i++) {
            char c = keyId.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || (i > 0 && (c == '.' || c == '_' || c == '-')))) return false;
        }
        return true;
    }

    private static boolean isArchitecture(String value) {
        return "arm64".equals(value) || "arm".equals(value)
                || "x86_64".equals(value) || "x86".equals(value);
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    private static IllegalArgumentException invalid(String message, Throwable cause) {
        return new IllegalArgumentException(message, cause);
    }
}
