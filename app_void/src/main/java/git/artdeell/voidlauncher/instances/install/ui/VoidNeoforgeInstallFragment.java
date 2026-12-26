package git.artdeell.voidlauncher.instances.install.ui;

import android.content.Context;

import androidx.annotation.NonNull;

import git.artdeell.mojo.modding.forge.ForgelikeUtils;

import git.artdeell.mojo.R;

public class VoidNeoforgeInstallFragment extends VoidForgelikeInstallFragment {
    public static final String TAG = "VoidNeoforgeInstallFragment";
    public VoidNeoforgeInstallFragment() {
        super(ForgelikeUtils.NEOFORGE_UTILS, TAG);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
    }

    @Override
    public int getTitleText() {
        return R.string.neoforge_dl_select_version;
    }

    @Override
    public int getNoDataMsg() {
        return R.string.neoforge_dl_no_installer;
    }
}
