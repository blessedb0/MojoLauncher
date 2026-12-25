package git.artdeell.voidlauncher.progress;

import static git.artdeell.mojo.Tools.BYTE_TO_MB;

import git.artdeell.mojo.Tools;

/** Adapts byte-transfer callbacks to the VOID-owned task progress manager. */
public class VoidDownloaderProgressWrapper implements Tools.DownloaderFeedback {
    private final int progressString;
    private final String progressRecord;
    public String extraString = null;

    public VoidDownloaderProgressWrapper(int progressString, String progressRecord) {
        this.progressString = progressString;
        this.progressRecord = progressRecord;
    }

    @Override
    public void updateProgress(int currentBytes, int maximumBytes) {
        Object[] values;
        if (extraString != null) {
            values = new Object[] {
                    extraString,
                    currentBytes / BYTE_TO_MB,
                    maximumBytes / BYTE_TO_MB
            };
        } else {
            values = new Object[] {
                    currentBytes / BYTE_TO_MB,
                    maximumBytes / BYTE_TO_MB
            };
        }

        int percentage = maximumBytes <= 0
                ? 0
                : (int) Math.max((float) currentBytes / maximumBytes * 100f, 0f);
        VoidProgressManager.submitProgress(progressRecord, percentage, progressString, values);
    }
}
