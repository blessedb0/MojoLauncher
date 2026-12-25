package git.artdeell.voidlauncher.progress;

/** Generic byte-transfer progress callback owned by the VOID download/progress layer. */
public interface VoidDownloadFeedback {
    void updateProgress(int currentBytes, int maximumBytes);
}
