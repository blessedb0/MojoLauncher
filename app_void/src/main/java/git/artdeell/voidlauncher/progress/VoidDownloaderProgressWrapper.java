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
        float currentMegabytes = Math.max(0f, currentBytes / BYTE_TO_MB);
        float maximumMegabytes = maximumBytes <= 0
                ? 0f : maximumBytes / BYTE_TO_MB;

        Object[] values;
        if (extraString != null) {
            values = new Object[] {
                    extraString,
                    currentMegabytes,
                    maximumMegabytes
            };
        } else {
            values = new Object[] {
                    currentMegabytes,
                    maximumMegabytes
            };
        }

        int percentage = maximumBytes <= 0
                ? 0
                : (int) Math.max(0f, Math.min(100f,
                        (float) currentBytes / maximumBytes * 100f));
        VoidProgressManager.submitProgress(progressRecord, percentage, progressString, values);
    }
}
