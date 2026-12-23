package git.artdeell.mojo;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceControlFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceExperimentalFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceJavaFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceMiscellaneousFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceVideoFragment;

/** VOID-branded entry page for the existing launcher settings categories. */
public class VoidSettingsFragment extends Fragment {
    public static final String TAG="VoidSettingsFragment";
    public VoidSettingsFragment(){ super(R.layout.fragment_void_settings); }

    @Override public void onViewCreated(@NonNull View view,@Nullable Bundle state) {
        super.onViewCreated(view,state);
        bind(view,R.id.void_settings_customization,VoidCustomizationFragment.class,VoidCustomizationFragment.TAG);
        bind(view,R.id.void_settings_video,LauncherPreferenceVideoFragment.class,"VOID_SETTINGS_VIDEO");
        bind(view,R.id.void_settings_controls,LauncherPreferenceControlFragment.class,"VOID_SETTINGS_CONTROLS");
        bind(view,R.id.void_settings_java,LauncherPreferenceJavaFragment.class,"VOID_SETTINGS_JAVA");
        bind(view,R.id.void_settings_general,LauncherPreferenceMiscellaneousFragment.class,"VOID_SETTINGS_GENERAL");
        bind(view,R.id.void_settings_experimental,LauncherPreferenceExperimentalFragment.class,"VOID_SETTINGS_EXPERIMENTAL");
    }

    private void bind(View root,int id,Class<? extends Fragment> fragmentClass,String tag) {
        root.findViewById(id).setOnClickListener(v->Tools.swapFragment(requireActivity(),fragmentClass,tag,null));
    }
}
