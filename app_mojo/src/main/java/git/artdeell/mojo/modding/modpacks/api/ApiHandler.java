package git.artdeell.mojo.modding.modpacks.api;

import android.util.ArrayMap;
import android.util.Log;

import com.google.gson.Gson;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.BuildConfig;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@SuppressWarnings("unused")
public class ApiHandler {
    public final String baseUrl;
    public final Map<String, String> additionalHeaders;

    public ApiHandler(String url) {
        baseUrl = url;
        additionalHeaders = null;
    }

    public ApiHandler(String url, String apiKey) {
        baseUrl = url;
        additionalHeaders = new ArrayMap<>();
        additionalHeaders.put("x-api-key", apiKey);
    }

    public <T> T get(String endpoint, Class<T> tClass) {
        return getFullUrl(additionalHeaders, baseUrl + "/" + endpoint, tClass);
    }

    public <T> T get(String endpoint, HashMap<String, Object> query, Class<T> tClass) {
        return getFullUrl(additionalHeaders, baseUrl + "/" + endpoint, query, tClass);
    }

    public <T> T post(String endpoint, T body, Class<T> tClass) {
        return postFullUrl(additionalHeaders, baseUrl + "/" + endpoint, body, tClass);
    }

    public <T> T post(String endpoint, HashMap<String, Object> query, T body, Class<T> tClass) {
        return postFullUrl(additionalHeaders, baseUrl + "/" + endpoint, query, body, tClass);
    }

    //Make a get request and return the response as a raw string;
    public static String getRaw(String url) {
        return getRaw(null, url);
    }

    public static String getRaw(Map<String, String> headers, String url) {
        Log.d("ApiHandler", url);
        // A short bounded retry handles intermittent mobile-network resets and
        // transient gateway errors without changing the caller's API contract.
        final int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "blessedb0/VOIDLauncher/" + BuildConfig.VERSION_NAME + " (https://github.com/blessedb0/VoidLauncher)");
                conn.setRequestProperty("Accept", "application/json");
                addHeaders(conn, headers);
                int status = conn.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? conn.getInputStream() : conn.getErrorStream();
                String data;
                if (stream == null) {
                    data = "";
                } else {
                    try (InputStream responseStream = stream) {
                        data = Tools.read(responseStream);
                    }
                }
                if (status >= 200 && status < 300) {
                    Log.d(ApiHandler.class.toString(), data);
                    return data;
                }
                IOException httpError = new IOException("HTTP " + status + " ao consultar a API: " + data);
                // Client errors are deterministic and should not be retried.
                if (status >= 400 && status < 500 && status != 429) {
                    Log.w("ApiHandler", "GET request rejected: " + url, httpError);
                    return null;
                }
                throw httpError;
            } catch (IOException e) {
                Log.w("ApiHandler", "GET attempt " + attempt + "/" + maxAttempts + " failed: " + url, e);
                if (attempt == maxAttempts) return null;
                try {
                    Thread.sleep(350L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return null;
    }

    public static String postRaw(String url, String body) {
        return postRaw(null, url, body);
    }

    public static String postRaw(Map<String, String> headers, String url, String body) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("User-Agent", "blessedb0/VOIDLauncher/" + BuildConfig.VERSION_NAME + " (https://github.com/blessedb0/VoidLauncher)");
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            addHeaders(conn, headers);
            conn.setDoOutput(true);

            byte[] input = body.getBytes(StandardCharsets.UTF_8);
            try (OutputStream outputStream = conn.getOutputStream()) {
                outputStream.write(input);
                outputStream.flush();
            }

            int status = conn.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? conn.getInputStream() : conn.getErrorStream();
            String data;
            if (stream == null) {
                data = "";
            } else {
                try (InputStream responseStream = stream) {
                    data = Tools.read(responseStream);
                }
            }
            if (status < 200 || status >= 300) {
                throw new IOException("HTTP " + status + " ao consultar a API: " + data);
            }
            return data;
        } catch (IOException e) {
            Log.w("ApiHandler", "POST request failed: " + url, e);
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void addHeaders(HttpURLConnection connection, Map<String, String> headers) {
        if(headers != null) {
            for(String key : headers.keySet())
                connection.addRequestProperty(key, headers.get(key));
        }
    }

    private static String parseQueries(HashMap<String, Object> query) {
        if (query == null || query.isEmpty()) return "";
        StringBuilder params = new StringBuilder("?");
        for (String param : query.keySet()) {
            String value = Objects.toString(query.get(param));
            params.append(urlEncodeUTF8(param))
                    .append("=")
                    .append(urlEncodeUTF8(value))
                    .append("&");
        }
        return params.substring(0, params.length() - 1);
    }

    public static <T> T getFullUrl(String url, Class<T> tClass) {
        return getFullUrl(null, url, tClass);
    }

    public static <T> T getFullUrl(String url, HashMap<String, Object> query, Class<T> tClass) {
        return getFullUrl(null, url, query, tClass);
    }

    public static <T> T postFullUrl(String url, T body, Class<T> tClass) {
        return postFullUrl(null, url, body, tClass);
    }

    public static <T> T postFullUrl(String url, HashMap<String, Object> query, T body, Class<T> tClass) {
        return postFullUrl(null, url, query, body, tClass);
    }

    public static <T> T getFullUrl(Map<String, String> headers, String url, Class<T> tClass) {
        return new Gson().fromJson(getRaw(headers, url), tClass);
    }

    public static <T> T getFullUrl(Map<String, String> headers, String url, HashMap<String, Object> query, Class<T> tClass) {
        return getFullUrl(headers, url + parseQueries(query), tClass);
    }

    public static <T> T postFullUrl(Map<String, String> headers, String url, T body, Class<T> tClass) {
        return new Gson().fromJson(postRaw(headers, url, body.toString()), tClass);
    }

    public static <T> T postFullUrl(Map<String, String> headers, String url, HashMap<String, Object> query, T body, Class<T> tClass) {
        return new Gson().fromJson(postRaw(headers, url + parseQueries(query), body.toString()), tClass);
    }

    private static String urlEncodeUTF8(String input) {
        try {
            return URLEncoder.encode(input, "UTF-8");
        }catch (UnsupportedEncodingException e) {
            throw new RuntimeException("UTF-8 is required");
        }
    }
}
