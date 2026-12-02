package com.freshmart.app.data.mysql;

import androidx.annotation.NonNull;

import com.freshmart.app.data.repository.DataCallback;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;

/**
 * Pure Java HTTPS client for connecting FreshMart to the self-hosted MySQL REST API
 * (`mysql/server/server.js`) using Firebase Auth Bearer ID tokens.
 * Never embeds MySQL credentials in the Android APK.
 */
public final class MySqlApiClient {

    private MySqlApiClient() {}

    public static void testHealth(
            @NonNull String baseUrl,
            @NonNull FirebaseAuth auth,
            @NonNull ExecutorService executor,
            @NonNull DataCallback<String> callback
    ) {
        String normalized = normalizeAndValidateBaseUrl(baseUrl);
        if (normalized == null) {
            callback.onError("Enter a valid MySQL API URL starting with https:// or http://");
            return;
        }

        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            runHealthRequest(normalized, null, executor, callback);
            return;
        }
        user.getIdToken(false)
                .addOnSuccessListener(res -> runHealthRequest(normalized, res.getToken(), executor, callback))
                .addOnFailureListener(err -> runHealthRequest(normalized, null, executor, callback));
    }

    private static void runHealthRequest(
            @NonNull String normalizedBaseUrl,
            String bearerToken,
            @NonNull ExecutorService executor,
            @NonNull DataCallback<String> callback
    ) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(normalizedBaseUrl + "/api/health");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setRequestProperty("Accept", "application/json");
                if (bearerToken != null && !bearerToken.isBlank()) {
                    conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
                }

                int code = conn.getResponseCode();
                InputStream stream = code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream();
                String body = readStream(stream);

                if (code >= 200 && code < 300) {
                    JSONObject json = new JSONObject(body);
                    String dbName = json.optString("database", "freshmart_db");
                    String version = json.optString("mysqlVersion", "MySQL");
                    int tables = json.optInt("tableCount", 0);
                    int latency = json.optInt("latencyMs", 0);
                    callback.onSuccess("Connected to MySQL (" + dbName + " • v" + version
                            + " • " + tables + " tables • " + latency + " ms)");
                } else {
                    callback.onError("MySQL API HTTP " + code + (body.isEmpty() ? "" : ": " + body));
                }
            } catch (Exception e) {
                callback.onError("Could not reach MySQL API: "
                        + (e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Connection failed"));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static String normalizeAndValidateBaseUrl(@NonNull String raw) {
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))) {
                return null;
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) return null;
            return trimmed;
        } catch (Exception e) {
            return null;
        }
    }

    private static String readStream(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
