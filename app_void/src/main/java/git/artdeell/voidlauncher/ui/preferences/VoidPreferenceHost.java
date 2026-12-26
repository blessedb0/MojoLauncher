package git.artdeell.voidlauncher.ui.preferences;

/** Minimal permission contract required by VOID-owned preference screens. */
public interface VoidPreferenceHost {
    void askForPermission(int minApi, String permission);
    boolean checkForPermission(int minApi, String permission);
    boolean checkForPermissionRationale(int minApi, String permission);
    void onPreferenceBackRequested();
}
