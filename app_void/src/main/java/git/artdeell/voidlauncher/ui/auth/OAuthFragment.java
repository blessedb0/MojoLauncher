package git.artdeell.voidlauncher.ui.auth;

import android.content.Context;
import android.net.Uri;
import android.widget.Toast;

import androidx.fragment.app.FragmentActivity;

import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.auth.AuthType;
import git.artdeell.mojo.R;

public class OAuthFragment extends WebViewCompletionFragment {
    private static final String QUERY_ERROR_NAME = "error";
    private static final String QUERY_ERROR_DECRIPTION = "error_description";
    private static final String QUERY_OAUTH_CODE = "code";
    private static final String ERROR_ACCESS_DENIED = "access_denied";
    private final AuthType mAuthType;

    protected OAuthFragment(String mTrackedUrl, String mAuthUrl, AuthType authType) {
        super(mTrackedUrl, mAuthUrl);
        this.mAuthType = authType;
    }

    private void displayError(Context context, Uri uri) {
        String errorMessage = uri.getQueryParameter(QUERY_ERROR_DECRIPTION);
        if(errorMessage == null) errorMessage = uri.getQueryParameter(QUERY_ERROR_NAME);
        if(errorMessage == null) errorMessage = getString(R.string.oauth_unknown_error);
        Tools.dialog(context, getString(R.string.global_error), errorMessage);
    }

    /** Allows providers to attach validated, short-lived authorization data to the code. */
    protected String getAuthorizationResult(Uri uri, String code) {
        return code;
    }

    @Override
    protected void signalCompletion(String fullUrl) {
        FragmentActivity activity = getActivity();
        if(activity == null) return;
        Uri uri = Uri.parse(fullUrl);
        String error = uri.getQueryParameter(QUERY_ERROR_NAME);
        String code = uri.getQueryParameter(QUERY_OAUTH_CODE);
        if(code == null) {
            activity.onBackPressed();
            if(ERROR_ACCESS_DENIED.equals(error)) return;
            displayError(activity, uri);
            return;
        }
        String authorizationResult = getAuthorizationResult(uri, code);
        if(authorizationResult == null) {
            activity.onBackPressed();
            Toast.makeText(activity, "Ely.by authorization validation failed. Please try again.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!(activity instanceof VoidAuthenticationHost)) {
            activity.onBackPressed();
            Tools.showErrorRemote(new IllegalStateException("Authentication host is unavailable"));
            return;
        }
        ((VoidAuthenticationHost) activity).onAuthorizationCode(mAuthType, authorizationResult);
        Toast.makeText(activity, R.string.oauth_web_complete, Toast.LENGTH_SHORT).show();
        Tools.backToMainMenu(activity);
    }
}
