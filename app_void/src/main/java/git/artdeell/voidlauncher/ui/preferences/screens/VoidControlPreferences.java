package git.artdeell.voidlauncher.ui.preferences.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.preference.PreferenceCategory;

import git.artdeell.mojo.R;
import git.artdeell.voidlauncher.ui.preferences.VoidPreferenceFragment;
import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.ui.preferences.widgets.VoidSeekBarPreference;
import git.artdeell.mojo.prefs.LauncherPreferences;

public class VoidControlPreferences extends VoidPreferenceFragment {
    private boolean mGyroAvailable = false;
    @Override
    public void onCreatePreferences(Bundle b, String str) {
        // Get values
        int longPressTrigger = LauncherPreferences.PREF_LONGPRESS_TRIGGER;
        int prefButtonSize = (int) LauncherPreferences.PREF_BUTTONSIZE;
        int mouseScale = (int) (LauncherPreferences.PREF_MOUSESCALE * 100);
        int gyroSampleRate = LauncherPreferences.PREF_GYRO_SAMPLE_RATE;
        float mouseSpeed = LauncherPreferences.PREF_MOUSESPEED;
        float gyroSpeed = LauncherPreferences.PREF_GYRO_SENSITIVITY;
        float joystickDeadzone = LauncherPreferences.PREF_DEADZONE_SCALE;


        //Triggers a write for some reason which resets the value
        addPreferencesFromResource(R.xml.pref_control);

        VoidSeekBarPreference seek2 = requirePreference("timeLongPressTrigger",
                VoidSeekBarPreference.class);
        seek2.setValue(longPressTrigger);
        seek2.setSuffix(" ms");

        VoidSeekBarPreference seek3 = requirePreference("buttonscale",
                VoidSeekBarPreference.class);
        seek3.setValue(prefButtonSize);
        seek3.setSuffix(" %");

        VoidSeekBarPreference seek4 = requirePreference("mousescale",
                VoidSeekBarPreference.class);
        seek4.setValue(mouseScale);
        seek4.setSuffix(" %");

        VoidSeekBarPreference seek6 = requirePreference("mousespeed",
                VoidSeekBarPreference.class);
        seek6.setValue((int)(mouseSpeed *100f));
        seek6.setSuffix(" %");

        VoidSeekBarPreference deadzoneSeek = requirePreference("gamepad_deadzone_scale",
                VoidSeekBarPreference.class);
        deadzoneSeek.setValue((int) (joystickDeadzone * 100f));
        deadzoneSeek.setSuffix(" %");

        VoidSeekBarPreference buttonTransparency = requirePreference("buttonTransparency",
                VoidSeekBarPreference.class);
        buttonTransparency.setValue(LauncherPreferences.PREF_BUTTON_TRANSPARENCY);
        buttonTransparency.setSuffix(" %");


        Context context = getContext();
        if(context != null) {
            mGyroAvailable = Tools.deviceSupportsGyro(context);
        }
        PreferenceCategory gyroCategory =  requirePreference("gyroCategory",
                PreferenceCategory.class);
        gyroCategory.setVisible(mGyroAvailable);

        VoidSeekBarPreference gyroSensitivitySeek = requirePreference("gyroSensitivity",
                VoidSeekBarPreference.class);
        gyroSensitivitySeek.setValue((int) (gyroSpeed*100f));
        gyroSensitivitySeek.setSuffix(" %");

        VoidSeekBarPreference gyroSampleRateSeek = requirePreference("gyroSampleRate",
                VoidSeekBarPreference.class);
        gyroSampleRateSeek.setValue(gyroSampleRate);
        gyroSampleRateSeek.setSuffix(" ms");
        computeVisibility();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        super.onSharedPreferenceChanged(p, s);
        computeVisibility();
    }

    private void computeVisibility(){
        requirePreference("timeLongPressTrigger").setVisible(!LauncherPreferences.PREF_DISABLE_GESTURES);
        requirePreference("gyroSensitivity").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroSampleRate").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroInvertX").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroInvertY").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroSmoothing").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
    }

}
