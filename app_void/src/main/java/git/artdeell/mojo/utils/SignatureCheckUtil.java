package git.artdeell.mojo.utils;

import android.content.res.AssetManager;

import git.artdeell.voidlauncher.runtime.VoidRuntimeSignatureVerifier;

import java.io.IOException;
import java.io.InputStream;
import java.security.PublicKey;
import java.util.Map;

/** @deprecated Use the VOID-owned runtime signature verifier. */
@Deprecated
public class SignatureCheckUtil {
    private final VoidRuntimeSignatureVerifier delegate;

    public SignatureCheckUtil(PublicKey publicKey) {
        delegate = new VoidRuntimeSignatureVerifier(publicKey);
    }

    public static Map<String, byte[]> decodeSignatureBundle(String bundle) {
        return VoidRuntimeSignatureVerifier.decodeSignatureBundle(bundle);
    }

    public static byte[] decodeRsa4096FromBase64(String encoded) {
        return VoidRuntimeSignatureVerifier.decodeRsa4096FromBase64(encoded);
    }

    public boolean verify(InputStream inputStream, byte[] signatureBytes) throws IOException {
        return delegate.verify(inputStream, signatureBytes);
    }

    public static SignatureCheckUtil create(AssetManager assets) throws IOException {
        PublicKey publicKey = VoidRuntimeSignatureVerifier.readPublicKey(assets);
        return new SignatureCheckUtil(publicKey);
    }
}
