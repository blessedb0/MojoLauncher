package git.artdeell.mojo;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.appcompat.widget.SwitchCompat;

/** Stores and applies the VOID appearance independently from Minecraft settings. */
public final class VoidThemeManager {
    private static final String PREFS="void_theme";
    private static final String KEY_BACKGROUND="background", KEY_TEXT="text",
            KEY_BUTTON="button", KEY_BUTTON_TEXT="button_text", KEY_ACCENT="accent";
    private VoidThemeManager() {}

    public static final class Palette {
        public final int background, text, button, buttonText, accent;
        public Palette(int background,int text,int button,int buttonText,int accent) {
            this.background=background; this.text=text; this.button=button;
            this.buttonText=buttonText; this.accent=accent;
        }
    }

    public static Palette defaults() {
        return new Palette(Color.rgb(8,8,8),Color.WHITE,Color.rgb(233,234,236),
                Color.rgb(8,8,8),Color.rgb(214,217,222));
    }

    public static Palette load(Context context) {
        Palette d=defaults();
        android.content.SharedPreferences p=context.getApplicationContext()
                .getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        return new Palette(p.getInt(KEY_BACKGROUND,d.background),p.getInt(KEY_TEXT,d.text),
                p.getInt(KEY_BUTTON,d.button),p.getInt(KEY_BUTTON_TEXT,d.buttonText),
                p.getInt(KEY_ACCENT,d.accent));
    }

    public static boolean save(Context context,Palette p) {
        return context.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE)
                .edit().putInt(KEY_BACKGROUND,p.background).putInt(KEY_TEXT,p.text)
                .putInt(KEY_BUTTON,p.button).putInt(KEY_BUTTON_TEXT,p.buttonText)
                .putInt(KEY_ACCENT,p.accent).commit();
    }

    public static void apply(Activity activity) {
        if(activity==null) return;
        View root=activity.findViewById(android.R.id.content);
        if(root==null) return;
        Palette p=load(activity);
        applyView(root,p,activity);
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.LOLLIPOP) {
            activity.getWindow().setStatusBarColor(p.background);
            activity.getWindow().setNavigationBarColor(p.background);
        }
    }

    public static Drawable createButtonDrawable(Context c,int color,int accent,float radiusDp) {
        GradientDrawable shape=new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE); shape.setColor(color);
        shape.setCornerRadius(dp(c,radiusDp));
        shape.setStroke(dp(c,1),blend(color,accent,0.28f));
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(accent,55)),shape,null);
    }

    public static Drawable createSurfaceDrawable(Context c,Palette p) {
        GradientDrawable shape=new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE); shape.setColor(surfaceColor(p));
        shape.setCornerRadius(dp(c,16));
        shape.setStroke(dp(c,1),blend(p.background,p.text,0.13f));
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(p.accent,35)),shape,null);
    }

    public static int surfaceColor(Palette p) { return blend(p.background,p.text,0.055f); }
    public static int secondaryTextColor(Palette p) { return blend(p.background,p.text,0.68f); }
    public static int blend(int from,int to,float amount) {
        float f=Math.max(0f,Math.min(1f,amount));
        return Color.rgb(Math.round(Color.red(from)*(1f-f)+Color.red(to)*f),
                Math.round(Color.green(from)*(1f-f)+Color.green(to)*f),
                Math.round(Color.blue(from)*(1f-f)+Color.blue(to)*f));
    }
    private static int withAlpha(int color,int alpha) { return (color&0x00FFFFFF)|((alpha&255)<<24); }
    private static int dp(Context c,float v) { return Math.round(v*c.getResources().getDisplayMetrics().density); }

    private static void applyView(View v,Palette p,Context c) {
        int id=v.getId();
        if(id==android.R.id.content||id==R.id.container_fragment||id==R.id.fragment_menu_main
                ||id==R.id.fragment_void_settings||id==R.id.fragment_void_customization) {
            v.setBackgroundColor(p.background);
        } else if(id==R.id.void_sidebar) {
            v.setBackgroundColor(surfaceColor(p));
        } else if(id==R.id.void_top_bar||id==R.id._background_display_view) {
            v.setBackgroundColor(surfaceColor(p));
        }

        if("void_surface".equals(v.getTag())) v.setBackground(createSurfaceDrawable(c,p));

        if(isNav(id)) {
            if(v.isSelected()) {
                GradientDrawable selected=new GradientDrawable();
                selected.setShape(GradientDrawable.RECTANGLE);
                selected.setCornerRadius(dp(c,12));
                selected.setColor(blend(p.background,p.accent,0.18f));
                selected.setStroke(dp(c,1),withAlpha(p.accent,145));
                v.setBackground(selected);
            } else v.setBackground(new ColorDrawable(Color.TRANSPARENT));
        }

        if(v instanceof Button) {
            Button b=(Button)v;
            b.setBackground(createButtonDrawable(c,p.button,p.accent,id==R.id.play_button?16f:10f));
            b.setTextColor(p.buttonText);
        } else if(v instanceof TextView) {
            TextView t=(TextView)v;
            if(isNavChild(v)) {
                View parent=(View)v.getParent();
                t.setTextColor(parent.isSelected()?p.accent:secondaryTextColor(p));
            } else if(isSecondaryColor(t.getCurrentTextColor())) {
                t.setTextColor(secondaryTextColor(p));
            } else t.setTextColor(p.text);
        }

        if(v instanceof ImageButton&&id==R.id.setting_button)
            ((ImageButton)v).setBackground(createSurfaceDrawable(c,p));
        if(v instanceof ImageView&&isNavChild(v)) {
            View parent=(View)v.getParent();
            ((ImageView)v).setColorFilter(parent.isSelected()?p.accent:secondaryTextColor(p));
        }
        if(v instanceof SwitchCompat) {
            SwitchCompat sw=(SwitchCompat)v;
            sw.setThumbTintList(ColorStateList.valueOf(p.accent));
            sw.setTrackTintList(ColorStateList.valueOf(withAlpha(p.accent,105)));
        }
        if(v instanceof SeekBar) {
            SeekBar s=(SeekBar)v;
            s.setProgressTintList(ColorStateList.valueOf(p.accent));
            s.setThumbTintList(ColorStateList.valueOf(p.accent));
        } else if(v instanceof ProgressBar) {
            ProgressBar b=(ProgressBar)v;
            b.setIndeterminateTintList(ColorStateList.valueOf(p.accent));
            b.setProgressTintList(ColorStateList.valueOf(p.accent));
        }
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++) applyView(g.getChildAt(i),p,c);
        }
    }

    private static boolean isNav(int id) {
        return id==R.id.void_nav_home||id==R.id.void_nav_store||id==R.id.void_nav_instances
                ||id==R.id.void_nav_controls||id==R.id.void_nav_customization||id==R.id.void_nav_settings;
    }
    private static boolean isNavChild(View v) {
        ViewParent p=v.getParent();
        return p instanceof View&&isNav(((View)p).getId());
    }
    private static boolean isSecondaryColor(int color) {
        int r=Color.red(color),g=Color.green(color),b=Color.blue(color);
        int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
        int avg=(r+g+b)/3;
        return max-min<=14&&avg>=55&&avg<=215;
    }
}
