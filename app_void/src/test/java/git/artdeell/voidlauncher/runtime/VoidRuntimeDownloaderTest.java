package git.artdeell.voidlauncher.runtime;

import org.junit.Test;

import java.io.File;
import java.io.IOException;

import static org.junit.Assert.fail;

public class VoidRuntimeDownloaderTest {
    @Test
    public void rejectsInsecureHttpRuntimeFeeds() throws Exception {
        try {
            VoidRuntimeDownloader.downloadString("http://127.0.0.1/runtime/version");
            fail("HTTP runtime feed must be rejected before opening a connection");
        } catch (IOException expected) {
            // Expected: the runtime supply chain requires HTTPS.
        }
    }

    @Test
    public void rejectsNonHttpRuntimeSources() throws Exception {
        File file = File.createTempFile("void-runtime-feed", ".txt");
        try {
            VoidRuntimeDownloader.downloadString(file.toURI().toString());
            fail("Non-HTTP runtime source must be rejected");
        } catch (IOException expected) {
            // Expected.
        } finally {
            file.delete();
        }
    }
}
