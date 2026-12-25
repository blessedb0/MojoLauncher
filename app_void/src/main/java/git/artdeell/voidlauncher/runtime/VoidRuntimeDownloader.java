package git.artdeell.voidlauncher.runtime;

import git.artdeell.voidlauncher.net.VoidHttpDownloader;
import git.artdeell.voidlauncher.progress.VoidDownloadFeedback;

import java.io.File;
import java.io.IOException;

/**
 * Runtime-specific HTTPS facade. Signature verification remains in the update coordinator;
 * this class delegates byte transport and bounded metadata reads to VOID's common HTTP layer.
 */
public final class VoidRuntimeDownloader {
    private static final int MAX_METADATA_BYTES = 1024 * 1024;

    private VoidRuntimeDownloader() { }

    public static String downloadString(String address) throws IOException {
        return VoidHttpDownloader.downloadHttpsString(address, MAX_METADATA_BYTES);
    }

    public static void downloadFileMonitored(String address, File outputFile, byte[] buffer,
                                             VoidDownloadFeedback listener) throws IOException {
        VoidHttpDownloader.downloadFileMonitoredHttps(address, outputFile, buffer, listener);
    }

    /** @deprecated Implement the shared VOID download callback. */
    @Deprecated
    public interface ProgressListener extends VoidDownloadFeedback {
    }
}
