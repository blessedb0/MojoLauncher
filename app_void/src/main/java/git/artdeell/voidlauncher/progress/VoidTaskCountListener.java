package git.artdeell.voidlauncher.progress;

/** Receives updates to the number of active VOID tasks. */
public interface VoidTaskCountListener {
    /**
     * @return true when this listener should be removed after the callback.
     */
    boolean onUpdateTaskCount(int taskCount);
}
