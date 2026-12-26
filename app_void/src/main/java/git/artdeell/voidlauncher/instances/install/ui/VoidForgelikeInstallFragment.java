package git.artdeell.voidlauncher.instances.install.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.widget.ExpandableListAdapter;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.voidlauncher.instances.install.VoidInstanceInstaller;
import git.artdeell.voidlauncher.VoidApplication;
import git.artdeell.mojo.modding.forge.ForgelikeUtils;
import git.artdeell.mojo.modding.forge.ForgelikeVersionListAdapter;
import git.artdeell.mojo.modding.ModloaderListenerProxy;

import java.io.File;
import java.io.IOException;
import java.util.List;

public abstract class VoidForgelikeInstallFragment extends VoidModVersionListFragment<List<String>> {
    private final ForgelikeUtils mUtils;
    public VoidForgelikeInstallFragment(ForgelikeUtils utils, String mFragmentTag) {
        super(mFragmentTag);
        this.mUtils = utils;
    }

    @Override
    public List<String> loadVersionList() throws IOException {
        return mUtils.downloadVersions();
    }

    @Override
    public Runnable createDownloadTask(Object selectedVersion, ModloaderListenerProxy listenerProxy) {
        return ()->createInstance((String) selectedVersion, listenerProxy);
    }

    @Override
    public ExpandableListAdapter createAdapter(List<String> versionList, LayoutInflater layoutInflater) {
        return new ForgelikeVersionListAdapter(versionList, layoutInflater, mUtils);
    }

    @Override
    public void onDownloadFinished(Context context, File downloadedFile) {
    }

    private void createInstance(String selectedVersion, ModloaderListenerProxy listenerProxy) {
        try {
            ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 0);
            VoidInstanceInstaller instanceInstaller = mUtils.createInstaller(selectedVersion);
            VoidApplication.getInstance().getInstanceRepository().createInstance(instance -> {
                instance.name = mUtils.getName();
                instance.icon = mUtils.getIconName();
                instance.installer = instanceInstaller;
            }, selectedVersion);
            ProgressLayout.clearProgress(ProgressLayout.INSTALL_MODPACK);
            instanceInstaller.start();
            listenerProxy.onDownloadFinished(null);
        }catch (IOException e) {
            listenerProxy.onDownloadError(e);
        }
    }
}
