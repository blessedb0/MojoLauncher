package git.artdeell.voidlauncher.runtime;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Minimal HTTPS client dedicated to the runtime distribution pipeline. */
public final class VoidRuntimeDownloader {
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final String USER_AGENT = "Void Laucher";

    private VoidRuntimeDownloader() { }

    public static String downloadString(String address) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = openHttpsConnection(address);
            requireSuccessfulResponse(connection);
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                int total = 0;
                while ((count = input.read(buffer)) != -1) {
                    if (count == 0) continue;
                    total += count;
                    if (total > 1024 * 1024) {
                        throw new IOException("Runtime metadata response exceeded the size limit");
                    }
                    output.write(buffer, 0, count);
                }
                return new String(output.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new IOException("Unable to download runtime metadata from " + address, e);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public static void downloadFileMonitored(String address, File outputFile, byte[] buffer,
                                             ProgressListener listener) throws IOException {
        File parent = outputFile.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Unable to create runtime download directory");
        }

        HttpURLConnection connection = null;
        try {
            connection = openHttpsConnection(address);
            requireSuccessfulResponse(connection);

            long contentLength = -1L;
            String contentLengthHeader = connection.getHeaderField("Content-Length");
            if (contentLengthHeader != null) {
                try {
                    contentLength = Long.parseLong(contentLengthHeader.trim());
                } catch (NumberFormatException ignored) {
                    contentLength = -1L;
                }
            }
            byte[] transferBuffer = buffer == null || buffer.length == 0
                    ? new byte[65535] : buffer;
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(outputFile)) {
                int count;
                long total = 0;
                while ((count = input.read(transferBuffer)) != -1) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new IOException("Runtime download was cancelled");
                    }
                    if (count == 0) continue;
                    output.write(transferBuffer, 0, count);
                    total += count;
                    if (listener != null) {
                        int current = (int) Math.min(Integer.MAX_VALUE, total);
                        int maximum = contentLength < 0 ? -1
                                : (int) Math.min(Integer.MAX_VALUE, contentLength);
                        listener.updateProgress(current, maximum);
                    }
                }
                output.flush();
                output.getFD().sync();
            }
        } catch (IOException e) {
            throw new IOException("Unable to download runtime archive from " + address, e);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static HttpURLConnection openHttpsConnection(String address) throws IOException {
        URL url = new URL(address);
        if (!"https".equalsIgnoreCase(url.getProtocol())) {
            throw new IOException("Runtime downloads must use HTTPS");
        }

        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setDoInput(true);
        return connection;
    }

    private static void requireSuccessfulResponse(HttpURLConnection connection) throws IOException {
        int responseCode = connection.getResponseCode();
        URL resolvedUrl = connection.getURL();
        if (!"https".equalsIgnoreCase(resolvedUrl.getProtocol())) {
            throw new IOException("Runtime server redirected to a non-HTTPS address");
        }
        if (responseCode < 200 || responseCode >= 300) {
            throw new IOException("Runtime server returned HTTP " + responseCode
                    + ": " + connection.getResponseMessage());
        }
    }

    public interface ProgressListener {
        void updateProgress(int currentBytes, int maximumBytes);
    }
}
