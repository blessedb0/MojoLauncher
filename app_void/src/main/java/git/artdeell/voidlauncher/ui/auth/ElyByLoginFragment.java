package git.artdeell.voidlauncher.ui.auth;

import android.net.Uri;
import android.util.Base64;

import git.artdeell.mojo.extra.ExtraConstants;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class ElyByLoginFragment extends OAuthFragment {
    public static final String TAG = "ELYBY_LOGIN_FRAGMENT";
    private static final String CLIENT_ID = "void-laucher";
    private static final String REDIRECT_URI = "internalredirect://complete";
    private static final ConcurrentMap<String, String> PENDING_VERIFIERS = new ConcurrentHashMap<>();

    private static String randomUrlSafe(int byteCount) {
        byte[] bytes = new byte[byteCount];
        new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    private static String sha256UrlSafe(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
            return Base64.encodeToString(digest, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private final String mState;
    private final String mCodeVerifier;

    public ElyByLoginFragment() {
        this(randomUrlSafe(32), randomUrlSafe(32));
    }

    private ElyByLoginFragment(String state, String verifier) {
        super("internalredirect", buildAuthorizationUrl(state, verifier), ExtraConstants.ELYBY_LOGIN_TODO);
        mState = state;
        mCodeVerifier = verifier;
        PENDING_VERIFIERS.put(state, verifier);
    }

    private static String buildAuthorizationUrl(String state, String verifier) {
        String challenge = sha256UrlSafe(verifier);
        return "https://account.ely.by/oauth2/v1" +
                "?client_id=" + CLIENT_ID +
                "&redirect_uri=internalredirect%3A%2F%2Fcomplete" +
                "&response_type=code" +
                "&scope=account_info%20offline_access%20minecraft_server_session" +
                "&description=Void%20Laucher" +
                "&state=" + state +
                "&code_challenge=" + challenge +
                "&code_challenge_method=S256";
    }

    @Override
    protected String getAuthorizationResult(Uri uri, String code) {
        String returnedState = uri.getQueryParameter("state");
        if(returnedState == null || !mState.equals(returnedState)) return null;
        String verifier = PENDING_VERIFIERS.remove(mState);
        if(verifier == null) return null;
        return code + "\n" + verifier;
    }
}
