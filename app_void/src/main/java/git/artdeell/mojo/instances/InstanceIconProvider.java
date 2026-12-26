package git.artdeell.mojo.instances;

import android.content.res.Resources;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;

import git.artdeell.mojo.R;

import java.util.Objects;

/** Compatibility facade for the VOID-owned instance icon provider. */
@Deprecated
public final class InstanceIconProvider {
    public static final String FALLBACK_ICON_NAME = git.artdeell.voidlauncher.instances.ui.VoidInstanceIconProvider.FALLBACK_ICON_NAME;

    private InstanceIconProvider() {}

    public static @NonNull Drawable fetchIcon(Resources resources, @NonNull DisplayInstance instance) {
        return git.artdeell.voidlauncher.instances.ui.VoidInstanceIconProvider.fetchIcon(resources, instance);
    }

    public static void dropIcon(@NonNull Instance instance) {
        git.artdeell.voidlauncher.instances.ui.VoidInstanceIconProvider.dropIcon(instance);
    }

    public static boolean hasStaticIcon(String name) {
        return git.artdeell.voidlauncher.instances.ui.VoidInstanceIconProvider.hasStaticIcon(name);
    }
}
