package git.artdeell.mojo.instances.profcompat;

import android.content.res.AssetManager;

import java.io.IOException;

/** Compatibility facade for legacy integrations; implementation is VOID-owned. */
@Deprecated
public final class ProfileWatcher {
    private ProfileWatcher() {}

    public static String consumePendingVersion(AssetManager assets) throws IOException {
        return git.artdeell.voidlauncher.instances.install.VoidProfileWatcher.consumePendingVersion(assets);
    }

    public static void installDefaultProfiles(AssetManager assets) throws IOException {
        git.artdeell.voidlauncher.instances.install.VoidProfileWatcher.installDefaultProfiles(assets);
    }
}
