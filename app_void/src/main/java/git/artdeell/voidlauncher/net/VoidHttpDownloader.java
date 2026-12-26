package git.artdeell.voidlauncher.net;

import git.artdeell.voidlauncher.progress.VoidDownloadFeedback;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;

/**
 * VOID-owned HTTP transport for launcher downloads.
 *
 * The API is independent from Android UI classes and legacy Tools helpers. Runtime distribution
 * uses the HTTPS-only variants and separately verifies archive signatures before extraction.
 */
public final class VoidHttpDownloader {
    public static final String USER_AGENT = "Void Laucher";
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final int BUFFER_SIZE = 65535;

    private VoidHttpDownloader() { }

    public static void download(String address, OutputStream output) throws IOException {
        download(new URL(address), output);
    }

    public static void download(URL url, OutputStream output) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = openConnection(url, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS, false);
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("Server returned HTTP " + responseCode
                        + ": " + connection.getResponseMessage());
            }

            long expectedLength = readContentLength(connection);
            try (InputStream input = connection.getInputStream()) {
                long receivedLength = copy(input, output);
                verifyContentLength(expectedLength, receivedLength);
            }
        } catch (IOException e) {
            throw new IOException("Unable to download from " + url, e);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public static String downloadString(String address) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        download(address, output);
        return new String(output.toByteArray(), StandardCharsets.UTF_8);
    }

    public static String downloadHttpsString(String address, int maximumBytes) throws IOException {
        if (maximumBytes <= 0) throw new IllegalArgumentException("Metadata size limit must be positive");
        HttpURLConnection connection = null;
        try {
            connection = openConnection(new URL(address), CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS, true);
            int responseCode = connection.getResponseCode();
            requireHttpsFinalUrl(connection);
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("Server returned HTTP " + responseCode
                        + ": " + connection.getResponseMessage());
            }

            long expectedLength = readContentLength(connection);
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                long total = 0;
                while ((count = input.read(buffer)) != -1) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new IOException("Download cancelled");
                    }
                    if (count == 0) continue;
                    total += count;
                    if (total > maximumBytes) {
                        throw new IOException("HTTP response exceeded the configured size limit");
                    }
                    output.write(buffer, 0, count);
                }
                verifyContentLength(expectedLength, total);
                return new String(output.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new IOException("Unable to download HTTPS metadata from " + address, e);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * Download to a sibling temporary file and publish only after the complete response succeeds.
     * A failed transfer must never truncate a previously valid runtime or asset.
     */
    public static void downloadFile(String address, File outputFile) throws IOException {
        File temporaryFile = createTemporarySibling(outputFile);
        try {
            try (FileOutputStream output = new FileOutputStream(temporaryFile)) {
                download(address, output);
                output.flush();
                output.getFD().sync();
            }
            verifyContentLength(contentLength, total);
            publishTemporaryFile(temporaryFile, outputFile);
        } finally {
            if (temporaryFile.exists() && !temporaryFile.delete()) {
                temporaryFile.deleteOnExit();
            }
        }
    }

    public static void downloadFileMonitored(String address, File outputFile, byte[] buffer,
                                             VoidDownloadFeedback feedback) throws IOException {
        downloadFileMonitoredInternal(address, outputFile, buffer, feedback, false);
    }

    public static void downloadFileMonitoredHttps(String address, File outputFile, byte[] buffer,
                                                  VoidDownloadFeedback feedback) throws IOException {
        downloadFileMonitoredInternal(address, outputFile, buffer, feedback, true);
    }

    private static void downloadFileMonitoredInternal(String address, File outputFile, byte[] buffer,
                                                      VoidDownloadFeedback feedback,
                                                      boolean httpsOnly) throws IOException {
        if (feedback == null) throw new IllegalArgumentException("Download feedback is required");
        File temporaryFile = createTemporarySibling(outputFile);

        HttpURLConnection connection = null;
        try {
            connection = openConnection(new URL(address), CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS, httpsOnly);
            int responseCode = connection.getResponseCode();
            if (httpsOnly) requireHttpsFinalUrl(connection);
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("Server returned HTTP " + responseCode
                        + ": " + connection.getResponseMessage());
            }

            long contentLength = readContentLength(connection);
            byte[] transferBuffer = buffer == null || buffer.length == 0
                    ? new byte[BUFFER_SIZE] : buffer;
            long total = 0L;
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(temporaryFile)) {
                int count;
                while ((count = input.read(transferBuffer)) != -1) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new IOException("Download cancelled");
                    }
                    if (count == 0) continue;

                    output.write(transferBuffer, 0, count);
                    total += count;
                    int currentBytes = (int) Math.min(Integer.MAX_VALUE, total);
                    int maximumBytes = contentLength < 0 ? -1
                            : (int) Math.min(Integer.MAX_VALUE, contentLength);
                    feedback.updateProgress(currentBytes, maximumBytes);
                }
                output.flush();
                output.getFD().sync();
            }
            verifyContentLength(contentLength, total);
            publishTemporaryFile(temporaryFile, outputFile);
        } finally {
            if (connection != null) connection.disconnect();
            if (temporaryFile.exists() && !temporaryFile.delete()) {
                temporaryFile.deleteOnExit();
            }
        }
    }

    /**
     * Returns the content length in bytes, or -1 when the server does not expose it.
     */
    public static long getContentLength(String address) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = openConnection(new URL(address), 5000, 5000, false);
            connection.setRequestMethod("HEAD");
            connection.setDoInput(false);
            connection.setDoOutput(false);
            int responseCode = connection.getResponseCode();
            if (responseCode >= 200 && responseCode <= 299) {
                return connection.getContentLength();
            }
            return -1;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public static boolean pingInjectorUrl(String address) throws IOException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL("https", address, "/");
            connection = openConnection(url, 2000, 500, true);
            connection.setRequestProperty("User-Agent", "Void Laucher-Ping/1.0");
            connection.setRequestMethod("HEAD");
            connection.setDoInput(false);
            connection.setDoOutput(false);
            int responseCode = connection.getResponseCode();
            requireHttpsFinalUrl(connection);
            return responseCode == HttpURLConnection.HTTP_OK
                    && connection.getHeaderField("x-authlib-injector-api-location") != null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static HttpURLConnection openConnection(URL url, int connectTimeout, int readTimeout,
                                                    boolean httpsOnly) throws IOException {
        String protocol = url.getProtocol();
        if (httpsOnly) {
            if (!"https".equalsIgnoreCase(protocol)) {
                throw new IOException("This download endpoint requires HTTPS");
            }
        } else if (!"http".equalsIgnoreCase(protocol) && !"https".equalsIgnoreCase(protocol)) {
            throw new IOException("Only HTTP and HTTPS download URLs are supported");
        }

        URLConnection rawConnection = url.openConnection();
        if (!(rawConnection instanceof HttpURLConnection)) {
            throw new IOException("URL did not create an HTTP connection");
        }

        HttpURLConnection connection = (HttpURLConnection) rawConnection;
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setConnectTimeout(connectTimeout);
        connection.setReadTimeout(readTimeout);
        connection.setDoInput(true);
        return connection;
    }

    private static void requireHttpsFinalUrl(HttpURLConnection connection) throws IOException {
        if (!"https".equalsIgnoreCase(connection.getURL().getProtocol())) {
            throw new IOException("HTTPS server redirected to a non-HTTPS address");
        }
    }

    private static long readContentLength(HttpURLConnection connection) {
        String header = connection.getHeaderField("Content-Length");
        if (header == null) return -1L;
        try {
            long length = Long.parseLong(header.trim());
            return length < 0 ? -1L : length;
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    private static File createTemporarySibling(File destination) throws IOException {
        if (destination == null) throw new IOException("Download destination is missing");
        File absolute = destination.getAbsoluteFile();
        if (absolute.isDirectory()) throw new IOException("Download destination is a directory");
        File parent = absolute.getParentFile();
        if (parent == null) throw new IOException("Download destination has no parent directory");
        ensureParentDirectory(absolute);
        return File.createTempFile(".void-download-", ".part", parent);
    }

    /**
     * Rename within the destination directory so the completed file is published in one
     * filesystem operation. If the platform refuses replacement, retain a backup and restore
     * it if publishing the new file fails.
     */
    private static void publishTemporaryFile(File temporaryFile, File destination) throws IOException {
        File absolute = destination.getAbsoluteFile();
        if (temporaryFile.renameTo(absolute)) return;

        File parent = absolute.getParentFile();
        File backup = null;
        if (absolute.exists()) {
            backup = File.createTempFile(".void-download-backup-", ".bak", parent);
            if (!backup.delete()) {
                throw new IOException("Unable to prepare download destination backup");
            }
            if (!absolute.renameTo(backup)) {
                backup.delete();
                throw new IOException("Unable to preserve the existing download destination");
            }
        }

        if (!temporaryFile.renameTo(absolute)) {
            if (backup != null && !backup.renameTo(absolute)) {
                throw new IOException("Unable to publish downloaded file or restore previous destination; backup: "
                        + backup.getAbsolutePath());
            }
            throw new IOException("Unable to publish completed download to "
                    + absolute.getAbsolutePath());
        }

        if (backup != null && backup.exists() && !backup.delete()) backup.deleteOnExit();
    }

    private static void ensureParentDirectory(File file) throws IOException {
        if (file == null) throw new IOException("Download destination is missing");
        File absolute = file.getAbsoluteFile();
        File parent = absolute.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Unable to create download directory " + parent.getAbsolutePath());
        }
    }

    private static long copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        int count;
        long total = 0L;
        while ((count = input.read(buffer)) != -1) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("Download cancelled");
            if (count > 0) {
                output.write(buffer, 0, count);
                total += count;
            }
        }
        return total;
    }

    private static void verifyContentLength(long expected, long actual) throws IOException {
        if (expected >= 0L && expected != actual) {
            throw new IOException("Incomplete HTTP response: expected " + expected
                    + " bytes but received " + actual);
        }
    }
}
