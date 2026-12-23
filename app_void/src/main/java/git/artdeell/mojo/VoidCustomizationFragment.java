package git.artdeell.mojo;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import git.artdeell.mojo.colorselector.ColorSelector;
import java.util.Locale;

/** Changes are staged in a draft and only applied after the user taps Save. */
public class VoidCustomizationFragment extends Fragment {
    public static final String TAG="VoidCustomizationFragment";
    private static final int BG=0,TEXT=1,BUTTON=2,BUTTON_TEXT=3,ACCENT=4;
    private FrameLayout mRoot;
    private VoidThemeManager.Palette mDraft;
    private ColorSelector mColorSelector;
    private int mPickerField,mPickedColor;

    public VoidCustomizationFragment(){ super(R.layout.fragment_void_customization); }

    @Override public void onViewCreated(@NonNull View view,@Nullable Bundle state) {
        super.onViewCreated(view,state);
        mRoot=(FrameLayout)view;
        mDraft=VoidThemeManager.load(requireContext());
        mColorSelector=new ColorSelector(requireContext(),mRoot,color->mPickedColor=color);
        mColorSelector.setAlphaEnabled(false);

        bind(view,R.id.void_color_row_background,BG);
        bind(view,R.id.void_color_row_text,TEXT);
        bind(view,R.id.void_color_row_button,BUTTON);
        bind(view,R.id.void_color_row_button_text,BUTTON_TEXT);
        bind(view,R.id.void_color_row_accent,ACCENT);

        Button discard=view.findViewById(R.id.void_color_discard);
        Button restore=view.findViewById(R.id.void_color_restore);
        Button save=view.findViewById(R.id.void_color_save);
        discard.setOnClickListener(v->{mDraft=VoidThemeManager.load(requireContext());updatePreview();
            Toast.makeText(requireContext(),R.string.void_changes_discarded,Toast.LENGTH_SHORT).show();});
        restore.setOnClickListener(v->{mDraft=VoidThemeManager.defaults();updatePreview();
            Toast.makeText(requireContext(),R.string.void_defaults_restored,Toast.LENGTH_SHORT).show();});
        save.setOnClickListener(v->saveChanges());
        updatePreview();
    }

    private void bind(View root,int id,int field) {
        root.findViewById(id).setOnClickListener(v->openPicker(field));
    }

    private void openPicker(int field) {
        mPickerField=field; mPickedColor=getColor(mDraft,field);
        mColorSelector.setTitle(R.string.void_choose_color);
        mColorSelector.setStartButtonListener(android.R.string.cancel,v->mColorSelector.disappear(true));
        mColorSelector.setEndButtonListener(android.R.string.ok,v->{
            mDraft=withColor(mDraft,mPickerField,mPickedColor); updatePreview();
            mColorSelector.disappear(true);
        });
        mColorSelector.show(false,mPickedColor);
    }

    private int getColor(VoidThemeManager.Palette p,int field) {
        switch(field) {
            case BG:return p.background;
            case TEXT:return p.text;
            case BUTTON:return p.button;
            case BUTTON_TEXT:return p.buttonText;
            case ACCENT:return p.accent;
            default:return p.background;
        }
    }

    private VoidThemeManager.Palette withColor(VoidThemeManager.Palette p,int field,int color) {
        switch(field) {
            case BG:return new VoidThemeManager.Palette(color,p.text,p.button,p.buttonText,p.accent);
            case TEXT:return new VoidThemeManager.Palette(p.background,color,p.button,p.buttonText,p.accent);
            case BUTTON:return new VoidThemeManager.Palette(p.background,p.text,color,p.buttonText,p.accent);
            case BUTTON_TEXT:return new VoidThemeManager.Palette(p.background,p.text,p.button,color,p.accent);
            case ACCENT:return new VoidThemeManager.Palette(p.background,p.text,p.button,p.buttonText,color);
            default:return p;
        }
    }

    private void updatePreview() {
        row(R.id.void_color_swatch_background,R.id.void_color_value_background,mDraft.background);
        row(R.id.void_color_swatch_text,R.id.void_color_value_text,mDraft.text);
        row(R.id.void_color_swatch_button,R.id.void_color_value_button,mDraft.button);
        row(R.id.void_color_swatch_button_text,R.id.void_color_value_button_text,mDraft.buttonText);
        row(R.id.void_color_swatch_accent,R.id.void_color_value_accent,mDraft.accent);
        mRoot.findViewById(R.id.void_color_preview_card)
                .setBackground(VoidThemeManager.createSurfaceDrawable(requireContext(),mDraft));
        TextView title=mRoot.findViewById(R.id.void_color_preview_title);
        title.setTextColor(mDraft.text);
        TextView subtitle=mRoot.findViewById(R.id.void_color_preview_subtitle);
        subtitle.setTextColor(VoidThemeManager.secondaryTextColor(mDraft));
        Button preview=mRoot.findViewById(R.id.void_color_preview_button);
        preview.setBackground(VoidThemeManager.createButtonDrawable(requireContext(),mDraft.button,mDraft.accent,12f));
        preview.setTextColor(mDraft.buttonText);
        mRoot.findViewById(R.id.void_color_preview_accent).setBackgroundColor(mDraft.accent);
    }

    private void row(int swatchId,int valueId,int color) {
        View swatch=mRoot.findViewById(swatchId);
        GradientDrawable d=new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE); d.setColor(color);
        d.setCornerRadius(getResources().getDisplayMetrics().density*7f);
        d.setStroke(Math.max(1,Math.round(getResources().getDisplayMetrics().density)),
                VoidThemeManager.blend(color,mDraft.text,0.22f));
        swatch.setBackground(d);
        TextView value=mRoot.findViewById(valueId);
        value.setText(String.format(Locale.US,"#%06X",color&0x00FFFFFF));
        value.setTextColor(VoidThemeManager.secondaryTextColor(mDraft));
    }

    private void saveChanges() {
        if(!VoidThemeManager.save(requireContext(),mDraft)) {
            Toast.makeText(requireContext(),R.string.void_save_failed,Toast.LENGTH_LONG).show();
            return;
        }
        VoidThemeManager.apply(requireActivity());
        updatePreview();
        Toast.makeText(requireContext(),R.string.void_changes_saved,Toast.LENGTH_SHORT).show();
    }

    @Override public void onDestroyView() {
        if(mColorSelector!=null&&mColorSelector.isDisplaying()) mColorSelector.disappear(true);
        mColorSelector=null; mRoot=null;
        super.onDestroyView();
    }
}
