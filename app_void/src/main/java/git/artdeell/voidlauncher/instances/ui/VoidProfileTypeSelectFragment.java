package git.artdeell.voidlauncher.instances.ui;

import git.artdeell.voidlauncher.store.ui.VoidStoreFragment;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.instances.install.ui.VoidOptiFineInstallFragment;
import git.artdeell.voidlauncher.instances.install.ui.VoidFabricInstallFragment;
import git.artdeell.voidlauncher.instances.install.ui.VoidForgeInstallFragment;
import git.artdeell.voidlauncher.instances.install.ui.VoidQuiltInstallFragment;
import git.artdeell.voidlauncher.instances.install.ui.VoidBTAInstallFragment;
import git.artdeell.voidlauncher.instances.install.ui.VoidNeoforgeInstallFragment;
import git.artdeell.voidlauncher.instances.install.ui.VoidLegacyFabricInstallFragment;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.voidlauncher.instances.ui.VoidInstanceEditorFragment;

import java.io.IOException;

public class VoidProfileTypeSelectFragment extends Fragment {
    public static final String TAG = "VoidProfileTypeSelectFragment";
    public VoidProfileTypeSelectFragment() {
        super(R.layout.fragment_profile_type);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.vanilla_profile).setOnClickListener(v -> {
            try {
                Instance instance = Instances.createDefaultInstance();
                Instances.setSelectedInstance(instance);
                Tools.swapFragment(requireActivity(), VoidInstanceEditorFragment.class,
                        VoidInstanceEditorFragment.TAG, new Bundle(1));
            }catch (IOException e) {
                Tools.showError(view.getContext(), e);
            }
        });

        // NOTE: Special care needed! If you wll decide to add these to the back stack, please read
        // the comment in FabricInstallFragment.onDownloadFinished() and amend the code
        // in FabricInstallFragment.onDownloadFinished() and ModVersionListFragment.onDownloadFinished()
        view.findViewById(R.id.optifine_profile).setOnClickListener(v -> Tools.swapFragment(requireActivity(), OptiFineInstallFragment.class,
                OptiFineInstallFragment.TAG, null));
        view.findViewById(R.id.modded_profile_fabric).setOnClickListener((v)->
                Tools.swapFragment(requireActivity(), FabricInstallFragment.class, FabricInstallFragment.TAG, null));
        view.findViewById(R.id.modded_profile_forge).setOnClickListener((v)->
                Tools.swapFragment(requireActivity(), ForgeInstallFragment.class, ForgeInstallFragment.TAG, null));
        view.findViewById(R.id.modded_profile_modpack).setOnClickListener((v)-> {
            Bundle storeArgs = new Bundle(1);
            storeArgs.putString(VoidStoreFragment.ARG_INITIAL_CATEGORY, VoidStoreFragment.CATEGORY_MODPACKS);
            Tools.swapFragment(requireActivity(), VoidStoreFragment.class, VoidStoreFragment.TAG, storeArgs);
        });
        view.findViewById(R.id.modded_profile_quilt).setOnClickListener((v)->
                Tools.swapFragment(requireActivity(), QuiltInstallFragment.class, QuiltInstallFragment.TAG, null));
        view.findViewById(R.id.modded_profile_bta).setOnClickListener((v)->
                Tools.swapFragment(requireActivity(), BTAInstallFragment.class, BTAInstallFragment.TAG, null));
        view.findViewById(R.id.modded_profile_neoforge).setOnClickListener((v)->
                Tools.swapFragment(requireActivity(), NeoforgeInstallFragment.class, NeoforgeInstallFragment.TAG, null));
        view.findViewById(R.id.modded_profile_legacy_fabric).setOnClickListener((v) ->
                Tools.swapFragment(requireActivity(), LegacyFabricInstallFragment.class, LegacyFabricInstallFragment.TAG, null));
    }
}
