package git.artdeell.voidlauncher.instances.install.ui;

import git.artdeell.mojo.modding.fabric.FabriclikeUtils;

public class VoidLegacyFabricInstallFragment extends FabriclikeInstallFragment {

    public static final String TAG = "VoidLegacyFabricInstallFragment";
    public VoidLegacyFabricInstallFragment() {
        super(FabriclikeUtils.LEGACY_FABRIC_UTILS, TAG);
    }
}
