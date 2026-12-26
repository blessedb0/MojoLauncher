package git.artdeell.voidlauncher.net;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicReference;

import git.artdeell.voidlauncher.progress.VoidDownloadFeedback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class VoidHttpDownloaderTest {
    @Test
    public void downloadsTextFromLocalHttpServer() throws Exception {
        byte[] body = "VOID-HTTP-OK".getBytes(StandardCharsets.UTF_8);
        try (LocalHttpServer server = new LocalHttpServer(body)) {
            String result = VoidHttpDownloader.downloadString(server.url());
            server.await();

            assertEquals("VOID-HTTP-OK", result);
            assertTrue(server.requestLine.get().startsWith("GET "));
        }
    }

    @Test
    public void downloadsFileAndReportsProgressThroughVoidCallback() throws Exception {
        byte[] body = "runtime-artifact".getBytes(StandardCharsets.UTF_8);
        try (LocalHttpServer server = new LocalHttpServer(body)) {
            File root = Files.createTempDirectory("void-http-download").toFile();
            File target = new File(root, "nested/archive.bin");
            Files.createDirectories(target.getParentFile().toPath());
            Files.write(target.toPath(), "previous-valid-file".getBytes(StandardCharsets.UTF_8));
            final int[] current = {-1};
            final int[] maximum = {-1};
            VoidDownloadFeedback feedback = (downloaded, total) -> {
                current[0] = downloaded;
                maximum[0] = total;
            };

            VoidHttpDownloader.downloadFileMonitored(server.url(), target, null, feedback);
            server.await();

            assertEquals(body.length, current[0]);
            assertEquals(body.length, maximum[0]);
            assertEquals("runtime-artifact",
                    new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
            assertNoTemporaryDownloads(target.getParentFile());
        }
    }

    @Test
    public void failedFileDownloadPreservesExistingDestination() throws Exception {
        File root = Files.createTempDirectory("void-http-preserve").toFile();
        File target = new File(root, "archive.bin");
        Files.write(target.toPath(), "known-good".getBytes(StandardCharsets.UTF_8));

        try (LocalHttpServer server = new LocalHttpServer("server-error".getBytes(StandardCharsets.UTF_8), 503)) {
            try {
                VoidHttpDownloader.downloadFile(server.url(), target);
                fail("HTTP error must fail the download");
            } catch (IOException expected) {
                assertTrue(expected.getCause() != null);
                assertTrue(expected.getCause().getMessage().contains("HTTP 503"));
            }
            server.await();
        }

        assertEquals("known-good",
                new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
        assertNoTemporaryDownloads(root);
    }

    @Test
    public void failedMonitoredDownloadPreservesExistingDestination() throws Exception {
        File root = Files.createTempDirectory("void-http-monitored-preserve").toFile();
        File target = new File(root, "runtime.tar.xz");
        Files.write(target.toPath(), "installed-runtime".getBytes(StandardCharsets.UTF_8));

        try (LocalHttpServer server = new LocalHttpServer("unavailable".getBytes(StandardCharsets.UTF_8), 503)) {
            try {
                VoidHttpDownloader.downloadFileMonitored(server.url(), target, null,
                        (current, maximum) -> { });
                fail("HTTP error must fail the monitored download");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("HTTP 503"));
            }
            server.await();
        }

        assertEquals("installed-runtime",
                new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
        assertNoTemporaryDownloads(root);
    }

    private static void assertNoTemporaryDownloads(File directory) {
        File[] leftovers = directory.listFiles((dir, name) ->
                name.startsWith(".void-download-"));
        assertTrue("Temporary download files should be removed", leftovers == null || leftovers.length == 0);
    }

    @Test
    public void truncatedTransferDoesNotReplaceExistingDestination() throws Exception {
        File root = Files.createTempDirectory("void-http-truncated").toFile();
        File target = new File(root, "runtime.tar.xz");
        Files.write(target.toPath(), "complete-runtime".getBytes(StandardCharsets.UTF_8));

        try (LocalHttpServer server = new LocalHttpServer(
                "partial-bytes".getBytes(StandardCharsets.UTF_8), 200, 128)) {
            try {
                VoidHttpDownloader.downloadFile(server.url(), target);
                fail("A truncated HTTP response must fail");
            } catch (IOException expected) {
                assertTrue(expected.getCause() != null);
            }
            server.await();
        }

        assertEquals("complete-runtime",
                new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
        assertNoTemporaryDownloads(root);
    }

    @Test
    public void truncatedMonitoredTransferPreservesExistingDestination() throws Exception {
        File root = Files.createTempDirectory("void-http-monitored-truncated").toFile();
        File target = new File(root, "runtime.tar.xz");
        Files.write(target.toPath(), "installed-runtime".getBytes(StandardCharsets.UTF_8));

        try (LocalHttpServer server = new LocalHttpServer(
                "partial-bytes".getBytes(StandardCharsets.UTF_8), 200, 128)) {
            try {
                VoidHttpDownloader.downloadFileMonitored(server.url(), target, null,
                        (current, maximum) -> { });
                fail("A truncated monitored response must fail");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("Incomplete HTTP response"));
            }
            server.await();
        }

        assertEquals("installed-runtime",
                new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
        assertNoTemporaryDownloads(root);
    }

    @Test
    public void rejectsNonHttpSchemesBeforeOpeningAConnection() throws Exception {
        try {
            VoidHttpDownloader.downloadString("file:///tmp/void-runtime.txt");
            fail("Non-HTTP URL must be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getCause() != null);
            assertTrue(expected.getCause().getMessage().contains("HTTP"));
        }
    }

    @Test
    public void rejectsHttpForRuntimeMetadataEvenThoughGenericDownloadsAllowIt() throws Exception {
        try {
            VoidHttpDownloader.downloadHttpsString("http://127.0.0.1/runtime/version", 1024);
            fail("Runtime metadata must reject plain HTTP");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("HTTPS"));
        }
    }

    private static final class LocalHttpServer implements AutoCloseable {
        private final ServerSocket server;
        private final byte[] body;
        private final int statusCode;
        private final int declaredLength;
        private final Thread thread;
        final AtomicReference<String> requestLine = new AtomicReference<>();
        final AtomicReference<Throwable> failure = new AtomicReference<>();

        LocalHttpServer(byte[] body) throws IOException {
            this(body, 200);
        }

        LocalHttpServer(byte[] body, int statusCode) throws IOException {
            this(body, statusCode, body.length);
        }

        LocalHttpServer(byte[] body, int statusCode, int declaredLength) throws IOException {
            this.body = body;
            this.statusCode = statusCode;
            this.declaredLength = declaredLength;
            server = new ServerSocket(0);
            thread = new Thread(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(5000);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(
                            socket.getInputStream(), StandardCharsets.ISO_8859_1));
                    requestLine.set(reader.readLine());
                    String line;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {
                        // Consume request headers before writing the response.
                    }

                    OutputStream output = socket.getOutputStream();
                    String reason = this.statusCode == 200 ? "OK" : "Service Unavailable";
                    String headers = "HTTP/1.1 " + this.statusCode + " " + reason + "\r\n"
                            + "Content-Length: " + this.declaredLength + "\r\n"
                            + "Connection: close\r\n\r\n";
                    output.write(headers.getBytes(StandardCharsets.ISO_8859_1));
                    output.write(this.body);
                    output.flush();
                } catch (Throwable e) {
                    failure.set(e);
                }
            }, "void-http-test-server");
            thread.setDaemon(true);
            thread.start();
        }

        String url() {
            return "http://127.0.0.1:" + server.getLocalPort() + "/test";
        }

        void await() throws Exception {
            thread.join(5000);
            if (thread.isAlive()) throw new IOException("Local HTTP server timed out");
            Throwable error = failure.get();
            if (error != null) throw new IOException("Local HTTP server failed", error);
        }

        @Override
        public void close() throws IOException {
            server.close();
            if (thread.isAlive()) {
                try {
                    thread.join(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while stopping local HTTP server", e);
                }
            }
        }
    }
}
