package git.artdeell.voidlauncher.progress;

/** Receives lifecycle and progress updates for a named VOID task. */
public interface VoidProgressListener {
    void onProgressStarted();
    void onProgressUpdated(int progress, int resourceId, Object... values);
    void onProgressEnded();
}
