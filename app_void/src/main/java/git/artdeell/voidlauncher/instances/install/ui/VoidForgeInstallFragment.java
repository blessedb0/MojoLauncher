package git.artdeell.voidlauncher.instances.install.ui;

import android.content.Context;

import androidx.annotation.NonNull;

import git.artdeell.mojo.R;

import git.artdeell.mojo.modding.forge.ForgelikeUtils;

public class VoidForgeInstallFragment extends VoidForgelikeInstallFragment {
    public static final String TAG = "VoidForgeInstallFragment";
    public VoidForgeInstallFragment() {
        super(ForgelikeUtils.FORGE_UTILS, TAG);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
    }

    @Override
    public int getTitleText() {
        return R.string.forge_dl_select_version;
    }

    @Override
    public int getNoDataMsg() {
        return R.string.forge_dl_no_installer;
    }
}
