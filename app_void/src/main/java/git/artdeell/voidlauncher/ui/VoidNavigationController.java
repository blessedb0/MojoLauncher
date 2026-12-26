package git.artdeell.voidlauncher.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;

import git.artdeell.mojo.R;

/** Owns the VOID launcher sidebar's interaction and selected-state presentation. */
public final class VoidNavigationController {
    public interface Actions {
        void onHome();
        void onInstances();
        void onStore();
        void onControls();
        void onSettings();
    }

    private final View root;

    public VoidNavigationController(@NonNull View root) {
        this.root = root;
    }

    public void bind(@NonNull Actions actions) {
        bindItem(R.id.void_nav_home, actions::onHome);
        bindItem(R.id.void_nav_instances, actions::onInstances);
        bindItem(R.id.void_nav_store, actions::onStore);
        bindItem(R.id.void_nav_controls, actions::onControls);
        bindItem(R.id.void_nav_settings, actions::onSettings);
    }

    public void select(@IdRes int selectedItemId) {
        selectItem(R.id.void_nav_home, selectedItemId == R.id.void_nav_home);
        selectItem(R.id.void_nav_store, selectedItemId == R.id.void_nav_store);
        selectItem(R.id.void_nav_instances, selectedItemId == R.id.void_nav_instances);
        selectItem(R.id.void_nav_controls, selectedItemId == R.id.void_nav_controls);
        selectItem(R.id.void_nav_settings, selectedItemId == R.id.void_nav_settings);
    }

    private void bindItem(@IdRes int id, @NonNull Runnable action) {
        View item = root.findViewById(id);
        if (item == null) return;
        item.setClickable(true);
        item.setFocusable(true);
        item.setBackgroundResource(R.drawable.void_nav_item);
        item.setOnClickListener(view -> action.run());
    }

    private void selectItem(@IdRes int id, boolean selected) {
        View item = root.findViewById(id);
        if (item == null) return;
        item.setSelected(selected);
        item.setBackgroundResource(R.drawable.void_nav_item);
        if (!(item instanceof ViewGroup)) return;

        ViewGroup group = (ViewGroup) item;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof ImageView) {
                ((ImageView) child).setColorFilter(selected ? 0xFFFFFFFF : 0xFF858585);
            } else if (child instanceof TextView) {
                TextView label = (TextView) child;
                label.setTextColor(selected ? 0xFFFFFFFF : 0xFFA5A5A5);
                label.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
        }
    }
}
