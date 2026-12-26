package git.artdeell.voidlauncher.ui;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Applies the shared monochrome card treatment to AndroidX preference lists. */
public final class VoidPreferenceListDecorator {
    private VoidPreferenceListDecorator() { }

    public static void apply(@NonNull RecyclerView list,
                             @ColorInt int backgroundColor,
                             @DrawableRes int cardBackground) {
        final float density = list.getResources().getDisplayMetrics().density;
        final int horizontalPadding = dp(density, 16);
        list.setBackgroundColor(backgroundColor);
        list.setClipToPadding(false);
        list.setPadding(horizontalPadding, dp(density, 10),
                horizontalPadding, dp(density, 18));
        list.setVerticalScrollBarEnabled(false);
        list.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(@NonNull View child) {
                child.setBackgroundResource(cardBackground);
                child.setPadding(dp(density, 12), child.getPaddingTop(),
                        dp(density, 12), child.getPaddingBottom());
                ViewGroup.LayoutParams raw = child.getLayoutParams();
                if (raw instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) raw;
                    margins.setMargins(0, dp(density, 3), 0, dp(density, 3));
                    child.setLayoutParams(margins);
                }
            }

            @Override
            public void onChildViewDetachedFromWindow(@NonNull View child) { }
        });
    }

    private static int dp(float density, float value) {
        return (int) (value * density + 0.5f);
    }
}
