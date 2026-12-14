package ru.tochnyischetchik.app;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class GitHubCatalog {
    private static final String RAW_BASE = "https://raw.githubusercontent.com/Syndrome-Dev-Team/energy-utilities/main";
    private static final long MANIFEST_TTL_MS = 5 * 60 * 1000L;
    private static JSONObject cachedManifest;
    private static long manifestFetchedAt;

    private GitHubCatalog() {}

    static synchronized JSONObject manifest() throws Exception {
        long now = System.currentTimeMillis();
        if (cachedManifest != null && now - manifestFetchedAt < MANIFEST_TTL_MS) return cachedManifest;
        JSONObject loaded = getJson(RAW_BASE + "/catalog/manifest.json");
        if (loaded == null) throw new Exception("В GitHub пока нет catalog/manifest.json");
        if (loaded.optInt("schemaVersion") != 1) throw new Exception("Неподдерживаемый формат каталога GitHub");
        cachedManifest = loaded;
        manifestFetchedAt = now;
        return loaded;
    }

    static JSONObject lookup(Context context, String code) throws Exception {
        if (code == null || code.length() < 2) return null;
        JSONObject metadata = manifest();
        int prefixLength = metadata.optInt("shardPrefixLength", 2);
        if (prefixLength < 1 || prefixLength > 4 || code.length() < prefixLength) return null;
        String prefix = code.substring(0, prefixLength);
        JSONObject shards = metadata.optJSONObject("shards");
        if (shards == null) return null;
        String relativePath = shards.optString(prefix, "");
        if (relativePath.isEmpty() || relativePath.startsWith("/") || relativePath.contains("..")) return null;

        File cacheDir = new File(context.getCacheDir(), "github-catalog");
        File cacheFile = new File(cacheDir, prefix + ".json");
        long now = System.currentTimeMillis();
        if (cacheFile.isFile() && now - cacheFile.lastModified() < MANIFEST_TTL_MS) {
            JSONObject cached = readFile(cacheFile);
            if (cached != null) return cached.optJSONObject(code);
        }

        JSONObject remote = null;
        try {
            remote = getJson(RAW_BASE + "/catalog/" + relativePath);
        } catch (Exception networkError) {
            if (cacheFile.isFile()) {
                JSONObject cached = readFile(cacheFile);
                if (cached != null) return cached.optJSONObject(code);
            }
            throw networkError;
        }
        if (remote == null) return null;
        if (!cacheDir.isDirectory() && !cacheDir.mkdirs()) return remote.optJSONObject(code);
        File temp = new File(cacheDir, prefix + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(remote.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (cacheFile.exists()) cacheFile.delete();
        if (!temp.renameTo(cacheFile)) temp.delete();
        return remote.optJSONObject(code);
    }

    static JSONObject getJson(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(6000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "Utilities-Electrician-Android");
        try {
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null;
            if (status != HttpURLConnection.HTTP_OK) throw new Exception("GitHub вернул HTTP " + status);
            try (InputStream input = connection.getInputStream()) {
                return new JSONObject(readUtf8(input));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static JSONObject readFile(File file) {
        try (InputStream input = new FileInputStream(file)) {
            return new JSONObject(readUtf8(input));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String readUtf8(InputStream input) throws Exception {
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            char[] buffer = new char[8192];
            int count;
            while ((count = reader.read(buffer)) != -1) text.append(buffer, 0, count);
        }
        return text.toString();
    }
}
