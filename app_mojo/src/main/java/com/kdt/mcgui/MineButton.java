package com.kdt.mcgui;

import android.content.*;
import android.graphics.*;
import android.util.*;

import androidx.core.content.res.ResourcesCompat;

import git.artdeell.mojo.R;

public class MineButton extends androidx.appcompat.widget.AppCompatButton {
	
	public MineButton(Context ctx) {
		this(ctx, null);
	}
	
	public MineButton(Context ctx, AttributeSet attrs) {
		super(ctx, attrs);
		init();
	}

	public void init() {
		setTypeface(ResourcesCompat.getFont(getContext(), R.font.noto_sans_bold));
		// MineButton previously forced the upstream blue bitmap selector here,
		// overriding every background declared in XML. Use the shared VOID surface
		// so every screen (instances, installers, dialogs and account flows) stays
		// monochrome instead of silently reverting to the old MJ blue.
		setBackground(ResourcesCompat.getDrawable(getResources(), R.drawable.void_play_button, null));
		setBackgroundTintList(null);
		setTextColor(0xFF111111);
		setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimensionPixelSize(R.dimen._13ssp));
	}

}
