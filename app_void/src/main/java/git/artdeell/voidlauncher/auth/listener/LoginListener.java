package git.artdeell.voidlauncher.auth.listener;

import git.artdeell.voidlauncher.auth.accounts.Account;

public interface LoginListener{
    void onLoginDone(Account account);
    void onLoginError(Throwable errorMessage);
    void onLoginProgress(int step);
    void setMaxLoginProgress(int max);
}
