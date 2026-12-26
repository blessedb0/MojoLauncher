package git.artdeell.voidlauncher.ui.preferences;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.recyclerview.widget.RecyclerView;

import git.artdeell.mojo.R;
import git.artdeell.voidlauncher.preferences.VoidLauncherPreferences;
import git.artdeell.voidlauncher.ui.VoidPreferenceListDecorator;

/** Shared VOID presentation and behavior for all preference screens. */
public class VoidPreferenceFragment extends PreferenceFragmentCompat implements SharedPreferences.OnSharedPreferenceChangeListener {
    protected Runnable mVisibilityUpdater = () -> {};

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.setBackgroundColor(getResources().getColor(R.color.background_app));
        RecyclerView list = getListView();
        VoidPreferenceListDecorator.apply(list,
                getResources().getColor(R.color.background_app),
                R.drawable.void_menu_card);
    }

    @Override
    public void onCreatePreferences(Bundle b, String str) {
        mVisibilityUpdater = this::updateVisibility;
        addPreferencesFromResource(R.xml.pref_main);
        setupNotificationRequestPreference();
    }

    private void updateVisibility() {
        Activity activity = getActivity();
        if (!(activity instanceof VoidPreferenceHost)) {
            requirePreference("notification_permission_request").setVisible(false);
            return;
        }
        boolean permissionGranted = ((VoidPreferenceHost) activity)
                .checkForPermission(33, Manifest.permission.POST_NOTIFICATIONS);
        requirePreference("notification_permission_request").setVisible(!permissionGranted);
    }

    private void setupNotificationRequestPreference() {
        Preference request = requirePreference("notification_permission_request");
        Activity activity = getActivity();
        if(activity instanceof VoidPreferenceHost) {
            request.setOnPreferenceClickListener(preference -> {
                ((VoidPreferenceHost) activity).askForPermission(33, Manifest.permission.POST_NOTIFICATIONS);
                return true;
            });
        } else {
            request.setVisible(false);
        }
        updateVisibility();
    }

    @Override public void onResume() {
        super.onResume();
        SharedPreferences prefs = getPreferenceManager().getSharedPreferences();
        if(prefs != null) prefs.registerOnSharedPreferenceChangeListener(this);
        mVisibilityUpdater.run();
    }

    @Override public void onPause() {
        SharedPreferences prefs = getPreferenceManager().getSharedPreferences();
        if(prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onPause();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        VoidLauncherPreferences.loadPreferences(getContext());
    }

    protected VoidPreferenceHost getPreferenceHost() {
        Activity activity = requireActivity();
        if (activity instanceof VoidPreferenceHost) return (VoidPreferenceHost) activity;
        throw new IllegalStateException("The hosting activity must implement VoidPreferenceHost");
    }

    protected Preference requirePreference(CharSequence key) {
        Preference preference = findPreference(key);
        if(preference != null) return preference;
        throw new IllegalStateException("Preference " + key + " is null");
    }

    @SuppressWarnings("unchecked")
    protected <T extends Preference> T requirePreference(CharSequence key, Class<T> preferenceClass) {
        Preference preference = requirePreference(key);
        if(preferenceClass.isInstance(preference)) return (T) preference;
        throw new IllegalStateException("Preference " + key + " is not an instance of " + preferenceClass.getSimpleName());
    }

}