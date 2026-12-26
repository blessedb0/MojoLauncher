package git.artdeell.voidlauncher.instances.ui;

import android.graphics.drawable.Drawable;

public class VoidInstanceAdapterExtra {
    public final int id;
    public final int name;
    public final Drawable icon;

    public VoidInstanceAdapterExtra(int id, int name, Drawable icon) {
        this.id = id;
        this.name = name;
        this.icon = icon;
    }
}
