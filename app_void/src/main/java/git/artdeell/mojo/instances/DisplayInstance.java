package git.artdeell.mojo.instances;

import java.io.File;

public class DisplayInstance {
    protected transient File mInstanceRoot;
    public String name;
    public String versionId;
    public String icon;

    public void attachStorageRoot(File instanceRoot) {
        if (instanceRoot == null) throw new IllegalArgumentException("instanceRoot == null");
        this.mInstanceRoot = instanceRoot;
    }

    public File getStorageRoot() {
        return mInstanceRoot;
    }

    public void sanitize() {
        sanitizeIcon();
    }

    public DisplayInstance() {
    }

    protected File getInstanceIconLocation() {
        return new File(mInstanceRoot, "icon.webp");
    }

    private void sanitizeIcon() {
        if(!InstanceIconProvider.hasStaticIcon(icon)) {
            icon = InstanceIconProvider.FALLBACK_ICON_NAME;
        }
    }
}
