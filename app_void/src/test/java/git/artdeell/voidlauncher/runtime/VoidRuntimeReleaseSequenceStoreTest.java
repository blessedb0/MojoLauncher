package git.artdeell.voidlauncher.runtime;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class VoidRuntimeReleaseSequenceStoreTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    private VoidRuntimeReleaseSequenceStore newStore() throws Exception {
        return new VoidRuntimeReleaseSequenceStore(temporary.newFolder("sequences"));
    }

    @Test public void missingStateStartsAtZeroAndSuccessfulWorkAdvancesIt() throws Exception {
        VoidRuntimeReleaseSequenceStore store = newStore();
        assertEquals(0L, store.read("java-21/arm64"));
        assertTrue(store.commitIfUnchanged("java-21/arm64", 0L, 4L,
                () -> { /* all artifacts staged and runtime transaction completed */ }));
        assertEquals(4L, store.read("java-21/arm64"));
    }

    @Test public void failedInstallDoesNotAdvanceSequence() throws Exception {
        VoidRuntimeReleaseSequenceStore store = newStore();
        assertTrue(store.commitIfUnchanged("java-21/arm64", 0L, 2L, () -> { }));
        try {
            store.commitIfUnchanged("java-21/arm64", 2L, 3L,
                    () -> { throw new java.io.IOException("simulated install failure"); });
            fail("Expected install failure");
        } catch (java.io.IOException expected) {
            assertEquals("simulated install failure", expected.getMessage());
        }
        assertEquals(2L, store.read("java-21/arm64"));
    }

    @Test public void staleDecisionDoesNotRunInstallCallback() throws Exception {
        VoidRuntimeReleaseSequenceStore store = newStore();
        assertTrue(store.commitIfUnchanged("java-21/arm64", 0L, 7L, () -> { }));
        AtomicInteger callbacks = new AtomicInteger();
        assertFalse(store.commitIfUnchanged("java-21/arm64", 0L, 8L,
                callbacks::incrementAndGet));
        assertEquals(0, callbacks.get());
        assertEquals(7L, store.read("java-21/arm64"));
    }

    @Test public void concurrentCompetingCommitsOnlyAdvanceOnce() throws Exception {
        final VoidRuntimeReleaseSequenceStore store = newStore();
        final CountDownLatch ready = new CountDownLatch(2);
        final CountDownLatch start = new CountDownLatch(1);
        final AtomicInteger committed = new AtomicInteger();
        final AtomicInteger callbacks = new AtomicInteger();
        Thread first = new Thread(() -> compete(store, 1L, ready, start, committed, callbacks));
        Thread second = new Thread(() -> compete(store, 2L, ready, start, committed, callbacks));
        first.start();
        second.start();
        ready.await();
        start.countDown();
        first.join();
        second.join();
        assertEquals(1, committed.get());
        assertEquals(1, callbacks.get());
        assertTrue(store.read("java-21/arm64") == 1L || store.read("java-21/arm64") == 2L);
    }

    @Test public void corruptStateFailsClosed() throws Exception {
        File directory = temporary.newFolder("corrupt");
        VoidRuntimeReleaseSequenceStore store = new VoidRuntimeReleaseSequenceStore(directory);
        File state = new File(directory, "java-21-arm64.sequence");
        try (FileOutputStream output = new FileOutputStream(state)) {
            output.write("not-a-sequence".getBytes(StandardCharsets.US_ASCII));
        }
        try {
            store.read("java-21/arm64");
            fail("Expected corrupt state to be rejected");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("invalid")
                    || expected.getMessage().contains("malformed"));
        }
    }

    @Test public void rejectsUnknownRuntimeKey() throws Exception {
        VoidRuntimeReleaseSequenceStore store = newStore();
        try {
            store.read("../java-21/arm64");
            fail("Expected invalid runtime key");
        } catch (IllegalArgumentException expected) {
            // Fail closed before constructing a filesystem path.
        }
    }

    private static void compete(VoidRuntimeReleaseSequenceStore store, long next,
                                CountDownLatch ready, CountDownLatch start,
                                AtomicInteger committed, AtomicInteger callbacks) {
        ready.countDown();
        try {
            start.await();
            if (store.commitIfUnchanged("java-21/arm64", 0L, next, callbacks::incrementAndGet)) {
                committed.incrementAndGet();
            }
        } catch (Exception error) {
            throw new AssertionError(error);
        }
    }
}
