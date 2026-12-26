package git.artdeell.voidlauncher.auth.impl;

import static git.artdeell.voidlauncher.VoidApplication.sExecutorService;

import android.util.Log;

import androidx.annotation.NonNull;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.auth.AuthType;
import git.artdeell.voidlauncher.auth.BackgroundLogin;
import git.artdeell.voidlauncher.VoidApplication;
import git.artdeell.voidlauncher.auth.accounts.Account;
import git.artdeell.voidlauncher.auth.listener.LoginListener;
import git.artdeell.voidlauncher.auth.model.OAuthTokenResponse;
import git.artdeell.mojo.utils.PresentableException;

import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.Callable;

public class ElyByBackgroundLogin implements BackgroundLogin {
    public static final BackgroundLogin.Creator CREATOR = ElyByBackgroundLogin::new;
    private static final String authTokenUrl = "https://account.ely.by/api/oauth2/v1/token";
    private static final String accountInfoUrl = "https://account.ely.by/api/account/v1/info";
    private static final String CLIENT_ID = "void-laucher";
    private static final String REDIRECT_URI = "internalredirect://complete";
    private static final String SCOPES = "account_info offline_access minecraft_server_session";

    private OAuthTokenResponse mOAuthData;
    private ElyAccountInfo mAccountInfo;
    private long mExpiresAt;

    private ElyByBackgroundLogin() {}

    private void acquireAccountDetails(@NonNull LoginListener loginListener, Callable<Void> continuation,
                                       String code, boolean isRefresh) {
        ProgressLayout.setProgress(ProgressLayout.AUTHENTICATE, 0);
        sExecutorService.execute(() -> {
            loginListener.setMaxLoginProgress(2);
            try {
                notifyProgress(loginListener, 1);
                acquireTokens(isRefresh, code);
                notifyProgress(loginListener, 2);
                mAccountInfo = acquireAccountData(mOAuthData.accessToken);
                continuation.call();
            } catch (Exception e) {
                Log.e("ElyByAuth", "Exception thrown during authentication", e);
                Tools.runOnUiThread(() -> loginListener.onLoginError(e));
            } finally {
                ProgressLayout.clearProgress(ProgressLayout.AUTHENTICATE);
            }
        });
    }

    private void fillAccount(Account acc) {
        acc.expiresAt = mExpiresAt;
        acc.authType = AuthType.ELY_BY;
        acc.accessToken = mOAuthData.accessToken;
        if(mOAuthData.refreshToken != null) acc.refreshToken = mOAuthData.refreshToken;
        acc.username = mAccountInfo.username;
        acc.profileId = mAccountInfo.uuid;
        acc.xuid = null;
        acc.updateSkinFace();
    }

    @Override
    public void createAccount(@NonNull LoginListener loginListener, String authorizationResult) {
        acquireAccountDetails(loginListener, () -> {
            Account account = VoidApplication.getInstance().getAccountRepository().create(this::fillAccount);
            Tools.runOnUiThread(() -> loginListener.onLoginDone(account));
            return null;
        }, authorizationResult, false);
    }

    @Override
    public void refreshAccount(@NonNull LoginListener loginListener, Account account) {
        acquireAccountDetails(loginListener, () -> {
            fillAccount(account);
            account.save();
            Tools.runOnUiThread(() -> loginListener.onLoginDone(account));
            return null;
        }, account.refreshToken, true);
    }

    private void acquireTokens(boolean isRefresh, String authorizationData) throws IOException, PresentableException {
        URL url = new URL(authTokenUrl);
        String formData;
        if(isRefresh) {
            formData = CommonLoginUtils.convertToFormData(
                    "client_id", CLIENT_ID,
                    "scope", SCOPES,
                    "refresh_token", authorizationData,
                    "grant_type", "refresh_token"
            );
        } else {
            String[] values = authorizationData.split("\\n", 2);
            if(values.length != 2 || values[0].isEmpty() || values[1].isEmpty()) {
                throw new IllegalArgumentException("Missing Ely.by PKCE authorization data");
            }
            formData = CommonLoginUtils.convertToFormData(
                    "client_id", CLIENT_ID,
                    "redirect_uri", REDIRECT_URI,
                    "grant_type", "authorization_code",
                    "code", values[0],
                    "code_verifier", values[1]
            );
        }
        mOAuthData = CommonLoginUtils.exchangeAuthCode(url, formData);
        mExpiresAt = mOAuthData.expiresIn * 1000L + System.currentTimeMillis();
    }

    private ElyAccountInfo acquireAccountData(String accessToken) throws IOException, PresentableException {
        URL url = new URL(accountInfoUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestProperty("Authorization", "Bearer " + accessToken);
        conn.setUseCaches(false);
        conn.connect();
        if(conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
            try (InputStreamReader reader = new InputStreamReader(conn.getInputStream())) {
                return Tools.GLOBAL_GSON.fromJson(reader, ElyAccountInfo.class);
            } finally {
                conn.disconnect();
            }
        }
        throw CommonLoginUtils.getResponseThrowable(conn);
    }

    private void notifyProgress(LoginListener listener, int step) {
        Tools.runOnUiThread(() -> listener.onLoginProgress(step));
        ProgressLayout.setProgress(ProgressLayout.AUTHENTICATE, step * 50);
    }

    private static class ElyAccountInfo {
        public String uuid;
        public String username;
    }
}
