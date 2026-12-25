package git.artdeell.voidlauncher.progress;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class VoidDownloaderProgressWrapperTest {
    @Test
    public void forwardsDownloadProgressAndFileLabelToVoidManager() {
        final int[] progress = {-1};
        final int[] resource = {-1};
        final Object[][] values = {null};
        String taskKey = "void-downloader-wrapper-test";

        VoidProgressListener listener = new VoidProgressListener() {
            @Override public void onProgressStarted() { }
            @Override public void onProgressUpdated(int currentProgress, int resourceId, Object... args) {
                progress[0] = currentProgress;
                resource[0] = resourceId;
                values[0] = args;
            }
            @Override public void onProgressEnded() { }
        };

        VoidProgressManager.addListener(taskKey, listener);
        try {
            VoidDownloaderProgressWrapper wrapper =
                    new VoidDownloaderProgressWrapper(1234, taskKey);
            wrapper.extraString = "installer.jar";

            // The first callback starts the task; the next one reports the byte update.
            wrapper.updateProgress(0, 4 * 1024 * 1024);
            wrapper.updateProgress(2 * 1024 * 1024, 4 * 1024 * 1024);

            assertEquals(50, progress[0]);
            assertEquals(1234, resource[0]);
            assertArrayEquals(new Object[] {"installer.jar", 2.0f, 4.0f}, values[0]);
        } finally {
            VoidProgressManager.removeListener(taskKey, listener);
            VoidProgressManager.submitProgress(taskKey, -1, -1);
        }
    }

    @Test
    public void reportsZeroAndNonNegativeSizeWhenTotalSizeIsUnknown() {
        final int[] progress = {-1};
        final Object[][] capturedValues = {null};
        String taskKey = "void-downloader-unknown-size-test";
        VoidProgressListener listener = new VoidProgressListener() {
            @Override public void onProgressStarted() { }
            @Override public void onProgressUpdated(int currentProgress, int resourceId, Object... args) {
                progress[0] = currentProgress;
                capturedValues[0] = args;
            }
            @Override public void onProgressEnded() { }
        };

        VoidProgressManager.addListener(taskKey, listener);
        try {
            VoidDownloaderProgressWrapper wrapper = new VoidDownloaderProgressWrapper(1, taskKey);

            // An unknown Content-Length is represented as -1 by HttpURLConnection.
            wrapper.updateProgress(0, -1);
            wrapper.updateProgress(1024, -1);

            assertEquals(0, progress[0]);
            assertArrayEquals(new Object[] {1024f / (1024 * 1024), 0f}, capturedValues[0]);
        } finally {
            VoidProgressManager.removeListener(taskKey, listener);
            VoidProgressManager.submitProgress(taskKey, -1, -1);
        }
    }

    @Test
    public void capsProgressAtOneHundredPercent() {
        final int[] progress = {-1};
        String taskKey = "void-downloader-overflow-test";
        VoidProgressListener listener = new VoidProgressListener() {
            @Override public void onProgressStarted() { }
            @Override public void onProgressUpdated(int currentProgress, int resourceId, Object... args) {
                progress[0] = currentProgress;
            }
            @Override public void onProgressEnded() { }
        };

        VoidProgressManager.addListener(taskKey, listener);
        try {
            VoidDownloaderProgressWrapper wrapper = new VoidDownloaderProgressWrapper(1, taskKey);
            wrapper.updateProgress(0, 1024);
            wrapper.updateProgress(2048, 1024);
            assertEquals(100, progress[0]);
        } finally {
            VoidProgressManager.removeListener(taskKey, listener);
            VoidProgressManager.submitProgress(taskKey, -1, -1);
        }
    }
}
