package git.artdeell.voidlauncher.progress;

/** Adapts byte-transfer callbacks to the VOID-owned task progress manager. */
public class VoidDownloaderProgressWrapper implements VoidDownloadFeedback {
    private static final float BYTES_PER_MEGABYTE = 1024f * 1024f;
    private final int progressString;
    private final String progressRecord;
    public String extraString = null;

    public VoidDownloaderProgressWrapper(int progressString, String progressRecord) {
        this.progressString = progressString;
        this.progressRecord = progressRecord;
    }

    @Override
    public void updateProgress(int currentBytes, int maximumBytes) {
        float currentMegabytes = Math.max(0f, currentBytes / BYTES_PER_MEGABYTE);
        float maximumMegabytes = maximumBytes <= 0
                ? 0f : maximumBytes / BYTES_PER_MEGABYTE;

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
