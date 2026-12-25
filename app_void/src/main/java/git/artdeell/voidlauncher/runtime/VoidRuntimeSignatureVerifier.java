package git.artdeell.voidlauncher.runtime;

import android.content.res.AssetManager;

import org.apache.commons.codec.binary.Base64;

import java.io.IOException;
import java.io.InputStream;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.util.LinkedHashMap;
import java.util.Map;

/** VOID-owned verifier for the existing signed runtime archive format. */
public final class VoidRuntimeSignatureVerifier {
    private final PublicKey publicKey;

    public VoidRuntimeSignatureVerifier(PublicKey publicKey) {
        if (publicKey == null) throw new IllegalArgumentException("Runtime signing key is missing");
        this.publicKey = publicKey;
    }

    public static Map<String, byte[]> decodeSignatureBundle(String bundle) {
        LinkedHashMap<String, byte[]> signatures = new LinkedHashMap<String, byte[]>();
        if (bundle == null || bundle.length() == 0) return signatures;

        String[] lines = bundle.split("\\n");
        for (String line : lines) {
            int separator = line.indexOf(':');
            if (separator <= 0 || separator != line.lastIndexOf(':')
                    || separator == line.length() - 1) continue;

            String fileName = line.substring(0, separator);
            String encoded = line.substring(separator + 1);
            try {
                byte[] signature = decodeRsa4096FromBase64(encoded);
                if (signature != null) signatures.put(fileName, signature);
            } catch (IllegalArgumentException ignored) {
                // Invalid entries are omitted; the updater separately requires both archives.
            }
        }
        return signatures;
    }

    public static byte[] decodeRsa4096FromBase64(String encoded) {
        if (encoded == null || !Base64.isBase64(encoded)) return null;
        byte[] decoded = Base64.decodeBase64(encoded);
        return decoded.length == 512 ? decoded : null;
    }

    public boolean verify(InputStream input, byte[] signatureBytes) throws IOException {
        if (input == null || signatureBytes == null) return false;

        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(publicKey);
            byte[] buffer = new byte[65535];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (count > 0) signature.update(buffer, 0, count);
            }
            return signature.verify(signatureBytes);
        } catch (InvalidKeyException | NoSuchAlgorithmException | SignatureException e) {
            throw new IOException("Unable to verify the runtime archive signature", e);
        }
    }

    public static VoidRuntimeSignatureVerifier create(AssetManager assets) throws IOException {
        return new VoidRuntimeSignatureVerifier(readPublicKey(assets));
    }

    public static PublicKey readPublicKey(AssetManager assets) throws IOException {
        try (InputStream certificateStream = assets.open("cert.pem")) {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            Certificate certificate = factory.generateCertificate(certificateStream);
            return certificate.getPublicKey();
        } catch (CertificateException e) {
            throw new IOException("Unable to load the runtime signing certificate", e);
        }
    }
}
