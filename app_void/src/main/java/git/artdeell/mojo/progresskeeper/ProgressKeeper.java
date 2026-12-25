package git.artdeell.mojo.progresskeeper;

import git.artdeell.voidlauncher.progress.VoidProgressManager;

/**
 * Compatibility facade for existing launcher call sites.
 *
 * Task state and listener dispatch are owned by VoidProgressManager; this
 * class intentionally contains no progress-tracking implementation.
 */
@Deprecated
public final class ProgressKeeper {
    private ProgressKeeper() {
    }

    public static void submitProgress(String progressRecord, int progress, int resid, Object... values) {
        VoidProgressManager.submitProgress(progressRecord, progress, resid, values);
    }

    public static boolean hasProgressKey(String key) {
        return VoidProgressManager.hasProgressKey(key);
    }

    public static void addListener(String progressRecord, ProgressListener listener) {
        VoidProgressManager.addListener(progressRecord, listener);
    }

    public static void removeListener(String progressRecord, ProgressListener listener) {
        VoidProgressManager.removeListener(progressRecord, listener);
    }

    public static void addTaskCountListener(TaskCountListener listener) {
        VoidProgressManager.addTaskCountListener(listener);
    }

    public static void addTaskCountListener(TaskCountListener listener, boolean runUpdate) {
        VoidProgressManager.addTaskCountListener(listener, runUpdate);
    }

    public static void removeTaskCountListener(TaskCountListener listener) {
        VoidProgressManager.removeTaskCountListener(listener);
    }

    public static void waitUntilDone(Runnable runnable) {
        VoidProgressManager.waitUntilDone(runnable);
    }

    public static int getTaskCount() {
        return VoidProgressManager.getTaskCount();
    }

    public static boolean hasOngoingTasks() {
        return VoidProgressManager.hasOngoingTasks();
    }
}
