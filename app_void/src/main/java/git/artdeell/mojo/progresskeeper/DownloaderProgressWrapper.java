package git.artdeell.mojo.progresskeeper;

import git.artdeell.voidlauncher.progress.VoidDownloaderProgressWrapper;

/** @deprecated Use the VOID-owned download progress adapter. */
@Deprecated
public class DownloaderProgressWrapper extends VoidDownloaderProgressWrapper {
    public DownloaderProgressWrapper(int progressString, String progressRecord) {
        super(progressString, progressRecord);
    }
}
