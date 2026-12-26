package git.artdeell.voidlauncher.runtime;

/** Strict per-runtime release monotonicity policy with transactional state advancement. */
public final class VoidRuntimeReleaseSequencePolicy {
    private final ReleaseStateStore store;

    public VoidRuntimeReleaseSequencePolicy(ReleaseStateStore store) {
        if (store == null) throw new IllegalArgumentException("Release state store is required");
        this.store = store;
    }

    /** Durable implementations must serialize this operation per runtime key. */
    public interface ReleaseStateStore {
        /** Returns zero when no authenticated VOID sequence has ever been committed. */
        long read(String runtimeKey) throws Exception;

        /**
         * Atomically checks current == expected, executes work, and persists next only if work
         * returns normally. Implementations must serialize competing calls for runtimeKey and
         * must leave the old value untouched when work throws or persistence fails.
         */
        boolean commitIfUnchanged(String runtimeKey, long expected, long next,
                                  StagedInstall work) throws Exception;
    }

    /** Must verify every required artifact, stage it, and finish the install transaction. */
    public interface StagedInstall {
        void verifyAndStageAllArtifacts() throws Exception;
    }

    public static final class Decision {
        public final String runtimeKey;
        public final long previousSequence;
        public final long candidateSequence;

        private Decision(String runtimeKey, long previous, long candidate) {
            this.runtimeKey = runtimeKey;
            this.previousSequence = previous;
            this.candidateSequence = candidate;
        }
    }

    /** Read-only preflight. A decision is not a reservation and must be rechecked on commit. */
    public Decision prepare(int javaMajor, String architecture, long candidateSequence) throws Exception {
        String key = runtimeKey(javaMajor, architecture);
        if (candidateSequence <= 0) throw new IllegalArgumentException("Release sequence must be positive");
        long current = store.read(key);
        if (current < 0) throw new IllegalStateException("Stored release sequence is corrupt");
        if (candidateSequence <= current) {
            throw new IllegalArgumentException("Release sequence is not strictly newer");
        }
        return new Decision(key, current, candidateSequence);
    }

    /**
     * Runs full artifact verification/staging before the store may persist the sequence. If
     * verification, staging, installation, or persistence fails, the store contract keeps the
     * prior sequence. Concurrent stale decisions fail without advancing state.
     */
    public void commit(Decision decision, StagedInstall work) throws Exception {
        if (decision == null || work == null) {
            throw new IllegalArgumentException("Decision and staged work are required");
        }
        boolean committed = store.commitIfUnchanged(decision.runtimeKey,
                decision.previousSequence, decision.candidateSequence, work);
        if (!committed) throw new IllegalStateException("Release state changed; prepare again");
    }

    public static String runtimeKey(int javaMajor, String architecture) {
        if (javaMajor != 17 && javaMajor != 21 && javaMajor != 25) {
            throw new IllegalArgumentException("Unsupported Java major");
        }
        if (!("arm64".equals(architecture) || "arm".equals(architecture)
                || "x86_64".equals(architecture) || "x86".equals(architecture))) {
            throw new IllegalArgumentException("Unsupported architecture");
        }
        return "java-" + javaMajor + "/" + architecture;
    }
}
