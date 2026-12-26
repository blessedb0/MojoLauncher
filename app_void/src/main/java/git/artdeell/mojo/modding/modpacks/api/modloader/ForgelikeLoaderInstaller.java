package git.artdeell.mojo.modding.modpacks.api.modloader;

import git.artdeell.voidlauncher.instances.install.VoidInstanceInstaller;
import git.artdeell.mojo.modding.forge.ForgelikeUtils;

import java.io.IOException;

public class ForgelikeLoaderInstaller implements LoaderInstaller {
    private final ForgelikeUtils mUtils;
    private final String gameVersion;
    private final String loaderVersion;

    public ForgelikeLoaderInstaller(ForgelikeUtils utils, String gameVersion, String loaderVersion) {
        this.mUtils = utils;
        this.gameVersion = gameVersion;
        this.loaderVersion = loaderVersion;
    }

    @Override
    public boolean requiresGuiInstallation() {
        return true;
    }

    @Override
    public VoidInstanceInstaller createInstaller() throws IOException {
        return mUtils.createInstaller(gameVersion, loaderVersion);
    }

    @Override
    public String installHeadlessly() throws IOException {
        throw new RuntimeException("ForgelikeLoaderInstaller only supports GUI installation");
    }
}
