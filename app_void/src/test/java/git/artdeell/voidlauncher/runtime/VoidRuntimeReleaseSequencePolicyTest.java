package git.artdeell.voidlauncher.runtime;

import org.junit.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class VoidRuntimeReleaseSequencePolicyTest {
    @Test public void firstInstallAcceptsPositiveSequenceOnlyAfterStaging() throws Exception {
        MemoryStore store = new MemoryStore();
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        VoidRuntimeReleaseSequencePolicy.Decision decision = policy.prepare(21, "arm64", 1);
        assertEquals(0, store.read(decision.runtimeKey));
        policy.commit(decision, () -> {
            assertEquals(0, store.read(decision.runtimeKey));
            store.staged = true;
        });
        assertTrue(store.staged);
        assertEquals(1, store.read(decision.runtimeKey));
    }

    @Test public void strictlyIncreasingReleaseIsAccepted() throws Exception {
        MemoryStore store = new MemoryStore();
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        commit(policy, 4); commit(policy, 5);
        assertEquals(5, store.read("java-21/arm64"));
    }

    @Test public void duplicateAndLowerSequencesAreRejected() throws Exception {
        MemoryStore store = new MemoryStore();
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        commit(policy, 8);
        expectInvalid(() -> policy.prepare(21, "arm64", 8));
        expectInvalid(() -> policy.prepare(21, "arm64", 7));
    }

    @Test public void failedVerificationOrStagingDoesNotAdvanceStateAndCanRetry() throws Exception {
        MemoryStore store = new MemoryStore();
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        VoidRuntimeReleaseSequencePolicy.Decision decision = policy.prepare(21, "arm64", 9);
        try {
            policy.commit(decision, () -> { throw new Exception("artifact hash mismatch"); });
            fail("expected failure");
        } catch (Exception expected) {
            assertEquals("artifact hash mismatch", expected.getMessage());
        }
        assertEquals(0, store.read(decision.runtimeKey));
        policy.commit(decision, () -> store.staged = true);
        assertEquals(9, store.read(decision.runtimeKey));
    }

    @Test public void failedDurableWriteDoesNotAdvanceInMemoryState() throws Exception {
        MemoryStore store = new MemoryStore(); store.failPersist = true;
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        VoidRuntimeReleaseSequencePolicy.Decision decision = policy.prepare(17, "x86", 2);
        try {
            policy.commit(decision, () -> store.staged = true);
            fail("expected persistence failure");
        } catch (Exception expected) {
            assertEquals("simulated durable write failure", expected.getMessage());
        }
        assertEquals(0, store.read(decision.runtimeKey));
    }

    @Test public void staleConcurrentDecisionCannotCommitTwice() throws Exception {
        MemoryStore store = new MemoryStore();
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        VoidRuntimeReleaseSequencePolicy.Decision a = policy.prepare(25, "x86_64", 3);
        VoidRuntimeReleaseSequencePolicy.Decision b = policy.prepare(25, "x86_64", 4);
        policy.commit(a, () -> { });
        try {
            policy.commit(b, () -> fail("stale work must not run"));
            fail("expected stale decision");
        } catch (IllegalStateException expected) {
            assertEquals("Release state changed; prepare again", expected.getMessage());
        }
        assertEquals(3, store.read("java-25/x86_64"));
    }

    @Test public void concurrentCommitOfSameDecisionRunsWorkOnlyOnce() throws Exception {
        MemoryStore store = new MemoryStore();
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        VoidRuntimeReleaseSequencePolicy.Decision decision = policy.prepare(21, "arm", 11);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger workCount = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger successCount = new java.util.concurrent.atomic.AtomicInteger();
        Runnable attempt = () -> {
            try {
                start.await();
                policy.commit(decision, workCount::incrementAndGet);
                successCount.incrementAndGet();
            } catch (IllegalStateException expected) {
                // The other transaction won.
            } catch (Exception unexpected) {
                throw new RuntimeException(unexpected);
            }
        };
        Thread first = new Thread(attempt); Thread second = new Thread(attempt);
        first.start(); second.start(); start.countDown(); first.join(); second.join();
        assertEquals(1, successCount.get()); assertEquals(1, workCount.get());
        assertEquals(11, store.read("java-21/arm"));
    }

    @Test public void stateIsScopedByJavaMajorAndArchitecture() throws Exception {
        MemoryStore store = new MemoryStore();
        VoidRuntimeReleaseSequencePolicy policy = new VoidRuntimeReleaseSequencePolicy(store);
        commit(policy, 10);
        VoidRuntimeReleaseSequencePolicy.Decision other = policy.prepare(21, "x86", 1);
        policy.commit(other, () -> { });
        assertEquals(10, store.read("java-21/arm64"));
        assertEquals(1, store.read("java-21/x86"));
    }

    @Test public void rejectsUnsupportedRuntimeAndInvalidSequence() throws Exception {
        expectInvalid(() -> VoidRuntimeReleaseSequencePolicy.runtimeKey(8, "arm64"));
        expectInvalid(() -> VoidRuntimeReleaseSequencePolicy.runtimeKey(21, "mips"));
        VoidRuntimeReleaseSequencePolicy policy =
                new VoidRuntimeReleaseSequencePolicy(new MemoryStore());
        expectInvalid(() -> policy.prepare(21, "arm64", 0));
    }

    private static void commit(VoidRuntimeReleaseSequencePolicy policy, long sequence) throws Exception {
        VoidRuntimeReleaseSequencePolicy.Decision decision = policy.prepare(21, "arm64", sequence);
        policy.commit(decision, () -> { });
    }

    private interface CheckedAction { void run() throws Exception; }

    private static void expectInvalid(CheckedAction action) {
        try { action.run(); fail("Expected rejection"); }
        catch (IllegalArgumentException expected) { }
        catch (Exception unexpected) { throw new AssertionError(unexpected); }
    }

    private static final class MemoryStore implements VoidRuntimeReleaseSequencePolicy.ReleaseStateStore {
        private final Map<String, Long> values = new HashMap<>();
        boolean staged;
        boolean failPersist;

        @Override public synchronized long read(String key) {
            Long value = values.get(key);
            return value == null ? 0 : value;
        }

        @Override public synchronized boolean commitIfUnchanged(String key, long expected, long next,
                VoidRuntimeReleaseSequencePolicy.StagedInstall work) throws Exception {
            if (read(key) != expected) return false;
            work.verifyAndStageAllArtifacts();
            if (failPersist) throw new Exception("simulated durable write failure");
            values.put(key, next);
            return true;
        }
    }
}
