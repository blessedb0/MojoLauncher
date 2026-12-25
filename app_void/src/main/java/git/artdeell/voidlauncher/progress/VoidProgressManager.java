package git.artdeell.voidlauncher.progress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * VOID-owned task progress registry.
 *
 * The public methods preserve the legacy ProgressKeeper lifecycle contract:
 * a task starts on its first non-terminal update and ends when both progress
 * and resource id are -1. Listener callbacks are delivered synchronously on
 * the thread that submits the update.
 */
public final class VoidProgressManager {
    private static final Map<String, List<VoidProgressListener>> PROGRESS_LISTENERS = new HashMap<>();
    private static final Map<String, ProgressSnapshot> ACTIVE_TASKS = new HashMap<>();
    private static final List<VoidTaskCountListener> TASK_COUNT_LISTENERS = new ArrayList<>();

    private VoidProgressManager() {
    }

    public static synchronized void submitProgress(
            String taskKey, int progress, int resourceId, Object... values) {
        ProgressSnapshot snapshot = ACTIVE_TASKS.get(taskKey);
        boolean started = snapshot == null;
        boolean ended = resourceId == -1 && progress == -1;

        if (ended) {
            started = false;
            ACTIVE_TASKS.remove(taskKey);
        } else if (started) {
            snapshot = new ProgressSnapshot();
            ACTIVE_TASKS.put(taskKey, snapshot);
        }

        if (ended || started) {
            updateTaskCount(ACTIVE_TASKS.size());
        }

        if (snapshot != null) {
            snapshot.progress = progress;
            snapshot.resourceId = resourceId;
            snapshot.values = values;
        }

        List<VoidProgressListener> listeners = PROGRESS_LISTENERS.get(taskKey);
        if (listeners == null) {
            return;
        }

        for (VoidProgressListener listener : listeners) {
            if (started) {
                listener.onProgressStarted();
            } else if (ended) {
                listener.onProgressEnded();
            } else {
                listener.onProgressUpdated(progress, resourceId, values);
            }
        }
    }

    private static void updateTaskCount(int count) {
        synchronized (TASK_COUNT_LISTENERS) {
            Iterator<VoidTaskCountListener> iterator = TASK_COUNT_LISTENERS.iterator();
            while (iterator.hasNext()) {
                if (iterator.next().onUpdateTaskCount(count)) {
                    iterator.remove();
                }
            }
        }
    }

    public static synchronized boolean hasProgressKey(String taskKey) {
        return ACTIVE_TASKS.containsKey(taskKey);
    }

    public static synchronized void addListener(String taskKey, VoidProgressListener listener) {
        ProgressSnapshot snapshot = ACTIVE_TASKS.get(taskKey);
        if (snapshot != null && (snapshot.resourceId != -1 || snapshot.progress != -1)) {
            listener.onProgressStarted();
            listener.onProgressUpdated(snapshot.progress, snapshot.resourceId, snapshot.values);
        } else {
            listener.onProgressEnded();
        }

        List<VoidProgressListener> listeners = PROGRESS_LISTENERS.get(taskKey);
        if (listeners == null) {
            listeners = new ArrayList<>();
            PROGRESS_LISTENERS.put(taskKey, listeners);
        }
        listeners.add(listener);
    }

    public static synchronized void removeListener(String taskKey, VoidProgressListener listener) {
        List<VoidProgressListener> listeners = PROGRESS_LISTENERS.get(taskKey);
        if (listeners != null) {
            listeners.remove(listener);
            if (listeners.isEmpty()) {
                PROGRESS_LISTENERS.remove(taskKey);
            }
        }
    }

    public static void addTaskCountListener(VoidTaskCountListener listener) {
        addTaskCountListener(listener, true);
    }

    public static void addTaskCountListener(VoidTaskCountListener listener, boolean runUpdate) {
        if (runUpdate) {
            synchronized (VoidProgressManager.class) {
                listener.onUpdateTaskCount(ACTIVE_TASKS.size());
            }
        }
        synchronized (TASK_COUNT_LISTENERS) {
            if (!TASK_COUNT_LISTENERS.contains(listener)) {
                TASK_COUNT_LISTENERS.add(listener);
            }
        }
    }

    public static void removeTaskCountListener(VoidTaskCountListener listener) {
        synchronized (TASK_COUNT_LISTENERS) {
            TASK_COUNT_LISTENERS.remove(listener);
        }
    }

    /**
     * Runs the callback when no tracked tasks remain.
     * The callback runs synchronously on the thread that observes the count
     * reaching zero; it should not perform long-running work.
     */
    public static void waitUntilDone(final Runnable callback) {
        if (getTaskCount() == 0) {
            callback.run();
            return;
        }

        VoidTaskCountListener listener = taskCount -> {
            if (taskCount == 0) {
                callback.run();
                return true;
            }
            return false;
        };
        addTaskCountListener(listener);
    }

    public static synchronized int getTaskCount() {
        return ACTIVE_TASKS.size();
    }

    public static boolean hasOngoingTasks() {
        return getTaskCount() > 0;
    }

    private static final class ProgressSnapshot {
        private int progress;
        private int resourceId;
        private Object[] values;
    }
}
