package git.artdeell.voidlauncher.progress;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VoidProgressManagerTest {
    @Test
    public void taskLifecycleNotifiesListenersAndTracksCount() {
        final int[] events = new int[3];
        VoidProgressListener listener = new VoidProgressListener() {
            @Override public void onProgressStarted() { events[0]++; }
            @Override public void onProgressUpdated(int progress, int resourceId, Object... values) {
                events[1]++;
                assertEquals(40, progress);
                assertEquals(7, resourceId);
                assertEquals("download", values[0]);
            }
            @Override public void onProgressEnded() { events[2]++; }
        };

        VoidProgressManager.addListener("lifecycle-test", listener);
        VoidProgressManager.submitProgress("lifecycle-test", 10, 7, "starting");
        VoidProgressManager.submitProgress("lifecycle-test", 40, 7, "download");
        assertTrue(VoidProgressManager.hasProgressKey("lifecycle-test"));
        assertEquals(1, VoidProgressManager.getTaskCount());

        VoidProgressManager.submitProgress("lifecycle-test", -1, -1);
        assertFalse(VoidProgressManager.hasProgressKey("lifecycle-test"));
        assertEquals(0, VoidProgressManager.getTaskCount());
        assertEquals(1, events[0]);
        assertEquals(1, events[1]);
        assertEquals(2, events[2]);

        VoidProgressManager.removeListener("lifecycle-test", listener);
    }

    @Test
    public void lateListenerReceivesCurrentSnapshot() {
        VoidProgressManager.submitProgress("snapshot-test", 65, 12, "file.bin");
        final int[] calls = new int[2];

        VoidProgressListener listener = new VoidProgressListener() {
            @Override public void onProgressStarted() { calls[0]++; }
            @Override public void onProgressUpdated(int progress, int resourceId, Object... values) {
                calls[1]++;
                assertEquals(65, progress);
                assertEquals(12, resourceId);
                assertEquals("file.bin", values[0]);
            }
            @Override public void onProgressEnded() { }
        };
        VoidProgressManager.addListener("snapshot-test", listener);

        assertEquals(1, calls[0]);
        assertEquals(1, calls[1]);
        VoidProgressManager.submitProgress("snapshot-test", -1, -1);
        VoidProgressManager.removeListener("snapshot-test", listener);
    }

    @Test
    public void taskCountListenerCanRemoveItselfAtZero() {
        final int[] lastCount = {-1};
        VoidTaskCountListener listener = count -> {
            lastCount[0] = count;
            return count == 0;
        };

        VoidProgressManager.addTaskCountListener(listener, false);
        VoidProgressManager.submitProgress("count-test", 1, 1);
        VoidProgressManager.submitProgress("count-test", -1, -1);
        VoidProgressManager.submitProgress("count-test-2", 1, 1);

        assertEquals(0, lastCount[0]);
        assertEquals(1, VoidProgressManager.getTaskCount());
        VoidProgressManager.submitProgress("count-test-2", -1, -1);
    }

    @Test
    public void waitUntilDoneRunsImmediatelyWhenIdleAndAfterLastTaskOtherwise() {
        final int[] calls = {0};
        VoidProgressManager.waitUntilDone(() -> calls[0]++);
        assertEquals(1, calls[0]);

        VoidProgressManager.submitProgress("wait-test", 10, 1);
        VoidProgressManager.waitUntilDone(() -> calls[0]++);
        assertEquals(1, calls[0]);

        VoidProgressManager.submitProgress("wait-test", -1, -1);
        assertEquals(2, calls[0]);
    }
}
