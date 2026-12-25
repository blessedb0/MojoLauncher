package git.artdeell.voidlauncher.net;

import git.artdeell.voidlauncher.progress.VoidDownloadFeedback;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;

/**
 * VOID-owned HTTP transport for launcher downloads.
 *
 * The API is intentionally independent from Android UI classes and legacy Tools helpers.
 * Callers own task state and decide whether a source requires HTTPS or signature verification.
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
            connection = openConnection(url, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS);
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("Server returned HTTP " + responseCode
                        + ": " + connection.getResponseMessage());
            }

            try (InputStream input = connection.getInputStream()) {
                copy(input, output, null, -1);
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

    public static void downloadFile(String address, File outputFile) throws IOException {
        ensureParentDirectory(outputFile);
        try (FileOutputStream output = new FileOutputStream(outputFile)) {
            download(address, output);
        }
    }

    public static void downloadFileMonitored(String address, File outputFile, byte[] buffer,
                                             VoidDownloadFeedback feedback) throws IOException {
        if (feedback == null) throw new IllegalArgumentException("Download feedback is required");
        ensureParentDirectory(outputFile);

        HttpURLConnection connection = null;
        try {
            connection = openConnection(new URL(address), CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS);
            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("Server returned HTTP " + responseCode
                        + ": " + connection.getResponseMessage());
            }

            int contentLength = connection.getContentLength();
            byte[] transferBuffer = buffer == null || buffer.length == 0
                    ? new byte[BUFFER_SIZE] : buffer;
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(outputFile)) {
                int count;
                long total = 0;
                while ((count = input.read(transferBuffer)) != -1) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new IOException("Download cancelled");
                    }
                    if (count == 0) continue;

                    output.write(transferBuffer, 0, count);
                    total += count;
                    feedback.updateProgress(
                            (int) Math.min(Integer.MAX_VALUE, total),
                            contentLength < 0 ? -1 : contentLength);
                }
                output.flush();
                output.getFD().sync();
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * Returns the content length in bytes, or -1 when the server does not expose it.
     */
    public static long getContentLength(String address) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = openConnection(new URL(address), 5000, 5000);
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

    private static HttpURLConnection openConnection(URL url, int connectTimeout, int readTimeout)
            throws IOException {
        String protocol = url.getProtocol();
        if (!"http".equalsIgnoreCase(protocol) && !"https".equalsIgnoreCase(protocol)) {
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

    private static void ensureParentDirectory(File file) throws IOException {
        if (file == null) throw new IOException("Download destination is missing");
        File absolute = file.getAbsoluteFile();
        File parent = absolute.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Unable to create download directory " + parent.getAbsolutePath());
        }
    }

    private static void copy(InputStream input, OutputStream output, VoidDownloadFeedback feedback,
                             int contentLength) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        int count;
        long total = 0;
        while ((count = input.read(buffer)) != -1) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("Download cancelled");
            if (count == 0) continue;
            output.write(buffer, 0, count);
            total += count;
            if (feedback != null) {
                feedback.updateProgress((int) Math.min(Integer.MAX_VALUE, total),
                        contentLength < 0 ? -1 : contentLength);
            }
        }
    }
}
