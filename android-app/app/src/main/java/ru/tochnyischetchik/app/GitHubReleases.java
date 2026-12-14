package ru.tochnyischetchik.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GitHubReleases {
    private static final String LATEST_RELEASE = "https://api.github.com/repos/Syndrome-Dev-Team/energy-utilities/releases/latest";
    private static final long CACHE_TTL_MS = 6 * 60 * 60 * 1000L;
    private static final Pattern VERSION_CODE = Pattern.compile("(?im)^\\s*versionCode\\s*:\\s*(\\d+)\\s*$");

    private GitHubReleases() {}

    static JSONObject latest(Context context) throws Exception {
        SharedPreferences prefs = AppPreferences.get(context);
        long now = System.currentTimeMillis();
        String cached = prefs.getString("github_latest_release", null);
        if (cached != null && now - prefs.getLong("github_latest_release_at", 0) < CACHE_TTL_MS) {
            return new JSONObject(cached);
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(LATEST_RELEASE).openConnection();
        connection.setConnectTimeout(6000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        connection.setRequestProperty("User-Agent", "Utilities-Electrician-Android");
        int status = connection.getResponseCode();
        if (status == HttpURLConnection.HTTP_NOT_FOUND) return new JSONObject().put("available", false);
        if (status != HttpURLConnection.HTTP_OK) throw new Exception("GitHub вернул HTTP " + status);
        JSONObject release;
        try (InputStream input = connection.getInputStream()) {
            release = new JSONObject(readUtf8(input));
        } finally {
            connection.disconnect();
        }

        Matcher matcher = VERSION_CODE.matcher(release.optString("body", ""));
        int versionCode = matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
        String apkUrl = "";
        JSONArray assets = release.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) continue;
                String name = asset.optString("name", "").toLowerCase(java.util.Locale.ROOT);
                if (name.endsWith(".apk") && (name.contains("android") || name.equals("utilities-electrician.apk"))) {
                    apkUrl = asset.optString("browser_download_url", "");
                    if (!apkUrl.isEmpty()) break;
                }
            }
        }
        JSONObject result = new JSONObject()
                .put("versionCode", versionCode)
                .put("versionName", release.optString("tag_name", release.optString("name", "")))
                .put("apkUrl", apkUrl)
                .put("available", versionCode > 0 && !apkUrl.isEmpty());
        prefs.edit().putString("github_latest_release", result.toString())
                .putLong("github_latest_release_at", now).apply();
        return result;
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
