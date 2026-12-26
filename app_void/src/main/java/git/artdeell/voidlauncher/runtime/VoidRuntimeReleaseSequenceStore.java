package git.artdeell.voidlauncher.runtime;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * App-private, per-runtime monotonic sequence storage.
 *
 * <p>The installer callback runs before the sequence file is atomically replaced. If verification,
 * staging, installation, or writing fails, the previously committed sequence remains authoritative.
 * The launcher currently runs this updater in one process; locks serialize all store instances in
 * that process. Files are placed in the caller-supplied private app directory.</p>
 */
public final class VoidRuntimeReleaseSequenceStore
        implements VoidRuntimeReleaseSequencePolicy.ReleaseStateStore {
    private static final Map<String, Object> LOCKS = new HashMap<String, Object>();
    private final File directory;

    public VoidRuntimeReleaseSequenceStore(File directory) throws IOException {
        if (directory == null) throw new IllegalArgumentException("Sequence directory is required");
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Unable to create runtime sequence directory");
        }
        this.directory = directory.getCanonicalFile();
        if (!this.directory.isDirectory()) {
            throw new IOException("Runtime sequence path is not a directory");
        }
    }

    @Override
    public long read(String runtimeKey) throws IOException {
        validateRuntimeKey(runtimeKey);
        synchronized (lockFor(runtimeKey)) {
            return readUnlocked(runtimeKey);
        }
    }

    @Override
    public boolean commitIfUnchanged(String runtimeKey, long expected, long next,
                                     VoidRuntimeReleaseSequencePolicy.StagedInstall work)
            throws Exception {
        validateRuntimeKey(runtimeKey);
        if (expected < 0 || next <= expected) {
            throw new IllegalArgumentException("Release sequence must advance monotonically");
        }
        if (work == null) throw new IllegalArgumentException("Staged install callback is required");

        synchronized (lockFor(runtimeKey)) {
            long current = readUnlocked(runtimeKey);
            if (current != expected) return false;

            // Do not advance durable rollback state until all verification and installation work
            // has returned successfully. A failed callback leaves the prior sequence untouched.
            work.verifyAndStageAllArtifacts();
            writeAtomically(runtimeKey, next);
            return true;
        }
    }

    private Object lockFor(String runtimeKey) {
        String lockKey = directory.getAbsolutePath() + "|" + runtimeKey;
        synchronized (LOCKS) {
            Object lock = LOCKS.get(lockKey);
            if (lock == null) {
                lock = new Object();
                LOCKS.put(lockKey, lock);
            }
            return lock;
        }
    }

    private long readUnlocked(String runtimeKey) throws IOException {
        File state = stateFile(runtimeKey);
        if (!state.exists()) return 0L;
        if (!state.isFile() || state.length() > 32L) {
            throw new IOException("Runtime release sequence state is invalid");
        }

        try (FileInputStream input = new FileInputStream(state);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[32];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                if (output.size() > 32) {
                    throw new IOException("Runtime release sequence state is oversized");
                }
            }
            String encoded = new String(output.toByteArray(), StandardCharsets.US_ASCII);
            if (encoded.length() == 0) throw new IOException("Runtime release sequence state is empty");
            for (int i = 0; i < encoded.length(); i++) {
                char c = encoded.charAt(i);
                if (c < '0' || c > '9') {
                    throw new IOException("Runtime release sequence state is malformed");
                }
            }
            try {
                long value = Long.parseLong(encoded);
                if (value <= 0) throw new IOException("Runtime release sequence state is invalid");
                return value;
            } catch (NumberFormatException e) {
                throw new IOException("Runtime release sequence state is out of range", e);
            }
        }
    }

    private void writeAtomically(String runtimeKey, long sequence) throws IOException {
        File target = stateFile(runtimeKey);
        File temporary = File.createTempFile(".void-sequence-", ".tmp", directory);
        boolean moved = false;
        try {
            byte[] bytes = Long.toString(sequence).getBytes(StandardCharsets.US_ASCII);
            try (FileOutputStream output = new FileOutputStream(temporary)) {
                output.write(bytes);
                output.flush();
                output.getFD().sync();
            }
            // The temporary file is a sibling of the destination, so rename is an atomic
            // same-filesystem replacement on Android/Linux.
            if (!temporary.renameTo(target)) {
                throw new IOException("Unable to atomically persist runtime release sequence");
            }
            moved = true;
        } finally {
            if (!moved && temporary.exists() && !temporary.delete()) {
                temporary.deleteOnExit();
            }
        }
    }

    private File stateFile(String runtimeKey) {
        return new File(directory, runtimeKey.replace('/', '-') + ".sequence");
    }

    private static void validateRuntimeKey(String key) {
        if (key == null) throw new IllegalArgumentException("Runtime key is required");
        if (!(key.equals("java-17/arm64") || key.equals("java-17/arm")
                || key.equals("java-17/x86_64") || key.equals("java-17/x86")
                || key.equals("java-21/arm64") || key.equals("java-21/arm")
                || key.equals("java-21/x86_64") || key.equals("java-21/x86")
                || key.equals("java-25/arm64") || key.equals("java-25/arm")
                || key.equals("java-25/x86_64") || key.equals("java-25/x86"))) {
            throw new IllegalArgumentException("Unsupported runtime sequence key");
        }
    }
}
