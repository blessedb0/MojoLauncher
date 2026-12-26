package git.artdeell.voidlauncher.instances.install.ui;

import git.artdeell.mojo.modding.fabric.FabriclikeUtils;
import git.artdeell.mojo.modding.ModloaderListenerProxy;

public class VoidQuiltInstallFragment extends VoidFabriclikeInstallFragment {

    public static final String TAG = "VoidQuiltInstallFragment";
    private static ModloaderListenerProxy sTaskProxy;

    public VoidQuiltInstallFragment() {
        super(FabriclikeUtils.QUILT_UTILS, TAG);
    }
}
