package git.artdeell.voidlauncher.auth.accounts;

import git.artdeell.voidlauncher.VoidApplication;

import java.io.IOException;
import java.util.List;

/**
 * Compatibility facade for legacy authentication code.
 * All account persistence is owned by VoidAccountRepository.
 */
@Deprecated
public final class Accounts {
    public final List<Account> accounts;
    public final int selectionIndex;

    private Accounts(VoidAccountRepository.Snapshot snapshot) {
        this.accounts = snapshot.accounts;
        this.selectionIndex = snapshot.selectionIndex;
    }

    private static VoidAccountRepository repository() {
        return VoidApplication.getInstance().getAccountRepository();
    }

    public static Accounts load() throws IOException {
        return new Accounts(repository().load());
    }

    public static Account getCurrent() {
        return repository().getCurrent();
    }

    public static Account create(Setter setter) throws IOException {
        return repository().create(setter::writeAccount);
    }

    public static void setCurrent(Account account) {
        repository().setCurrent(account);
    }

    public static void delete(Account account) {
        repository().delete(account);
    }

    public interface Setter {
        void writeAccount(Account account) throws IOException;
    }
}
