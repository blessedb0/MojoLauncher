package git.artdeell.voidlauncher.auth;

import androidx.annotation.NonNull;

import git.artdeell.voidlauncher.auth.listener.LoginListener;
import git.artdeell.voidlauncher.auth.accounts.Account;

public interface BackgroundLogin {
    void createAccount(@NonNull LoginListener loginListener, String code);
    void refreshAccount(@NonNull LoginListener loginListener, Account account);
    interface Creator {
        BackgroundLogin create();
    }
}
