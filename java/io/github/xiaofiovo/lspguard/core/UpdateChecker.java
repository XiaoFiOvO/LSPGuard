package io.github.xiaofiovo.lspguard.core;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public final class UpdateChecker {

    public static final String OWNER = "XiaoFiOvO";
    public static final String REPO = "LSPGuard";
    public static final String FALLBACK_VERSION = "1.2.1";

    private static final String API = "https://api.github.com/repos/" + OWNER + "/" + REPO + "/releases/latest";

    public interface Callback {
        void onResult(UpdateInfo info, String error);
    }

    public static final class UpdateInfo {
        public String version;
        public String notes;
        public String url;
    }

    private UpdateChecker() {
    }

    public static boolean isConfigured() {
        return OWNER != null && !OWNER.startsWith("TODO");
    }

    public static void check(final Callback callback) {
        final Handler handler = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                UpdateInfo info = null;
                String error = null;
                HttpURLConnection connection = null;
                try {
                    if (!isConfigured()) {
                        throw new IllegalStateException("update source not configured");
                    }
                    connection = (HttpURLConnection) new URL(API).openConnection();
                    connection.setConnectTimeout(8000);
                    connection.setReadTimeout(8000);
                    connection.setRequestProperty("Accept", "application/vnd.github+json");
                    connection.setRequestProperty("User-Agent", "LSPGuard");
                    int code = connection.getResponseCode();
                    if (code != 200) {
                        throw new IllegalStateException("HTTP " + code);
                    }
                    InputStream input = connection.getInputStream();
                    BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"));
                    StringBuilder builder = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        builder.append(line);
                    }
                    reader.close();
                    JSONObject json = new JSONObject(builder.toString());
                    info = new UpdateInfo();
                    info.version = json.optString("tag_name", "");
                    info.notes = json.optString("body", "");
                    info.url = json.optString("html_url", "");
                } catch (Throwable t) {
                    error = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                } finally {
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
                final UpdateInfo result = info;
                final String failure = error;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onResult(result, failure);
                    }
                });
            }
        }, "lspguard-update").start();
    }

    public static boolean isNewer(String latestTag, String currentVersion) {
        int[] latest = parse(latestTag);
        int[] current = parse(currentVersion);
        for (int i = 0; i < 3; i++) {
            if (latest[i] > current[i]) {
                return true;
            }
            if (latest[i] < current[i]) {
                return false;
            }
        }
        return false;
    }

    private static int[] parse(String value) {
        int[] result = new int[3];
        if (value == null) {
            return result;
        }
        String text = value.trim();
        if (text.startsWith("v") || text.startsWith("V")) {
            text = text.substring(1);
        }
        String[] parts = text.split("[^0-9]+");
        int index = 0;
        for (String part : parts) {
            if (part.length() == 0) {
                continue;
            }
            try {
                result[index] = Integer.parseInt(part);
            } catch (Throwable ignored) {
            }
            index++;
            if (index >= 3) {
                break;
            }
        }
        return result;
    }
}
