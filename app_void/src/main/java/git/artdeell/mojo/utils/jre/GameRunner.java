package git.artdeell.mojo.utils.jre;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import git.artdeell.mojo.game.renderer.GameRenderer;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.voidlauncher.auth.accounts.Account;

/**
 * Compatibility facade for integrations still referring to the historical
 * GameRunner package. The game launch coordinator is owned by VOID.
 */
@Deprecated
public final class GameRunner {
    private GameRunner() {}

    public static void launchGame(AppCompatActivity activity, Account account,
                                  Instance instance, String versionId, java.io.File[] classpath,
                                  GameRenderer gameRenderer) throws Throwable {
        git.artdeell.voidlauncher.game.launch.VoidGameRunner.launchGame(
                activity, account, instance, versionId, classpath, gameRenderer);
    }

    public static @NonNull String pickRuntime(Instance instance, int targetJavaVersion) {
        return git.artdeell.voidlauncher.game.launch.VoidGameRunner.pickRuntime(instance, targetJavaVersion);
    }
}
