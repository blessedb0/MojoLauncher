package git.artdeell.mojo;

import android.content.res.AssetManager;

import git.artdeell.mojo.utils.jre.RuntimeSelectionException;
import git.artdeell.voidlauncher.runtime.VoidRuntimeUpdateCoordinator;

import java.io.IOException;

/** @deprecated Runtime update selection is implemented by the VOID runtime subsystem. */
@Deprecated
public final class NewJREUtil {
    public NewJREUtil() { }

    public static void installNewJreIfNeeded(AssetManager assets, JVersionList.Version versionInfo)
            throws IOException, RuntimeSelectionException {
        VoidRuntimeUpdateCoordinator.installNewJreIfNeeded(assets, versionInfo);
    }
}
