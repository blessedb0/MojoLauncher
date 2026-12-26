package git.artdeell.voidlauncher.ui.auth;

import git.artdeell.voidlauncher.ui.home.VoidHomeFragment;

import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;

import java.util.regex.Pattern;

public class LocalLoginFragment extends Fragment {
    public static final String TAG = "LOCAL_LOGIN_FRAGMENT";
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,16}$");

    private EditText usernameInput;
    private Button enterButton;

    public LocalLoginFragment() {
        super(R.layout.fragment_local_login);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        usernameInput = view.findViewById(R.id.login_edit_email);
        enterButton = view.findViewById(R.id.login_button);

        enterButton.setEnabled(false);
        enterButton.setAlpha(0.48f);

        usernameInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateEnterButton(s);
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });

        usernameInput.setOnEditorActionListener((TextView textView, int actionId, KeyEvent event) -> {
            boolean submit = actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_UP);
            if (submit && enterButton.isEnabled()) {
                submitLocalAccount();
                return true;
            }
            return false;
        });

        enterButton.setOnClickListener(v -> submitLocalAccount());
        usernameInput.requestFocus();
    }

    private void updateEnterButton(CharSequence value) {
        boolean valid = USERNAME_PATTERN.matcher(value.toString().trim()).matches();
        enterButton.setEnabled(valid);
        enterButton.setAlpha(valid ? 1.0f : 0.48f);
    }

    private void submitLocalAccount() {
        String username = usernameInput.getText().toString().trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            usernameInput.setError(getString(R.string.local_login_bad_username_text));
            usernameInput.requestFocus();
            return;
        }

        Context context = requireContext();
        InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(usernameInput.getWindowToken(), 0);

        if (!(requireActivity() instanceof VoidAuthenticationHost)) {
            Tools.showError(context, new IllegalStateException("Authentication host is unavailable"));
            return;
        }
        ((VoidAuthenticationHost) requireActivity()).onLocalAccountRequested(username);
        Tools.swapFragment(requireActivity(), VoidHomeFragment.class, VoidHomeFragment.TAG, null);
    }
}
