package com.kdt.mcgui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.core.content.res.ResourcesCompat;

import git.artdeell.mojo.R;

/** Shared legacy widget kept for compatibility, with VOID-owned visual defaults. */
public class MineButton extends androidx.appcompat.widget.AppCompatButton {

    public MineButton(Context ctx) {
        this(ctx, null);
    }

    public MineButton(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(attrs);
    }

    private void init(AttributeSet attrs) {
        setTypeface(ResourcesCompat.getFont(getContext(), R.font.noto_sans_bold));

        boolean hasXmlBackground = false;
        boolean hasXmlTextColor = false;
        if (attrs != null) {
            TypedArray values = getContext().obtainStyledAttributes(
                    attrs,
                    new int[] { android.R.attr.background, android.R.attr.textColor });
            try {
                hasXmlBackground = values.hasValue(0);
                hasXmlTextColor = values.hasValue(1);
            } finally {
                values.recycle();
            }
        }

        // Preserve explicitly selected VOID surfaces (filled play button or dark card).
        // Only provide a dark/white default when a screen has not chosen its own treatment.
        if (!hasXmlBackground) {
            setBackgroundResource(R.drawable.void_mine_button_background);
        }
        if (!hasXmlTextColor) {
            setTextColor(0xFFFFFFFF);
        }
        setBackgroundTintList(null);
        setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimensionPixelSize(R.dimen._13ssp));
    }
}
