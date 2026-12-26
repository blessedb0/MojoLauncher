package git.artdeell.voidlauncher.ui.preferences;

import android.content.Context;
import android.content.ContextWrapper;
import android.util.AttributeSet;

import androidx.preference.Preference;

import git.artdeell.mojo.R;

public final class VoidBackButtonPreference extends Preference {
    public VoidBackButtonPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    @SuppressWarnings("unused") public VoidBackButtonPreference(Context context) {
        this(context, null);
    }

    private void init(){
        if(getTitle() == null){
            setTitle(R.string.preference_back_title);
        }
        if(getIcon() == null){
            setIcon(R.drawable.ic_px_arrow_left);
        }
    }


    @Override
    protected void onClick() {
        VoidPreferenceHost host = findHost(getContext());
        if (host != null) host.onPreferenceBackRequested();
    }

    private static VoidPreferenceHost findHost(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof VoidPreferenceHost) return (VoidPreferenceHost) current;
            Context base = ((ContextWrapper) current).getBaseContext();
            if (base == current) break;
            current = base;
        }
        return current instanceof VoidPreferenceHost ? (VoidPreferenceHost) current : null;
    }
}
