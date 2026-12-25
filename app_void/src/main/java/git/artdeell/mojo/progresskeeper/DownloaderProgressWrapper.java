package git.artdeell.mojo.progresskeeper;

import git.artdeell.voidlauncher.progress.VoidDownloaderProgressWrapper;
import git.artdeell.mojo.Tools;

/** @deprecated Use the VOID-owned download progress adapter. */
@Deprecated
public class DownloaderProgressWrapper extends VoidDownloaderProgressWrapper implements Tools.DownloaderFeedback {
    public DownloaderProgressWrapper(int progressString, String progressRecord) {
        super(progressString, progressRecord);
    }
}
