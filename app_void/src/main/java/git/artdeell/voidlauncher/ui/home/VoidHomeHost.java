package git.artdeell.voidlauncher.ui.home;

/** Actions the VOID home screen delegates to its hosting activity. */
public interface VoidHomeHost {
    void requestGameLaunch();
    void refreshAccountSpinner();
}
