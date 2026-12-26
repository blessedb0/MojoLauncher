package git.artdeell.mojo.modding.modpacks.api.modloader;

import git.artdeell.voidlauncher.instances.install.VoidInstanceInstaller;

import java.io.IOException;

public interface LoaderInstaller {
    boolean requiresGuiInstallation();
    VoidInstanceInstaller createInstaller() throws IOException;
    String installHeadlessly() throws IOException;
}
