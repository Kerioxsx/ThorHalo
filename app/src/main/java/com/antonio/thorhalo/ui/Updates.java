package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
import org.json.JSONArray;
import java.util.Locale;
import java.io.OutputStream;
import java.io.IOException;
import android.content.pm.PackageInstaller;
import android.content.Context;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Asks GitHub for the newest release, only when tapped. Installing goes through Android, which asks first
 * and refuses an APK signed with a different key. */
final class Updates {
    private static final String LATEST = "https://api.github.com/repos/Kerioxsx/thorhalo/releases/latest",
            PAGE = "https://github.com/Kerioxsx/thorhalo/releases/latest";
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    static void check(MainActivity a) {
        Toast.makeText(a, "Checking for updates\u2026", Toast.LENGTH_SHORT).show();
        WORK.execute(() -> {
            String latest = null, problem = null, have = "", apk = null;
            try {
                have = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
                HttpURLConnection c = (HttpURLConnection) new URL(LATEST).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                try {
                    int code = c.getResponseCode();
                    if (code == 404) problem = "No release has been published yet.";
                    else if (code != 200) problem = "GitHub answered " + code + ". Try again later.";
                    else try (InputStream in = c.getInputStream()) {
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        byte[] b = new byte[4096];
                        for (int n; (n = in.read(b)) > 0 && out.size() < 1 << 20; ) out.write(b, 0, n);
                        JSONObject release = new JSONObject(out.toString("UTF-8"));
                        latest = release.getString("tag_name");
                        apk = apkUrl(release);
                    }
                } finally {
                    c.disconnect();
                }
            } catch (Exception e) {
                problem = "Could not reach GitHub. Check your Wi-Fi.";
            }
            String newest = latest, error = problem, installed = have, url = apk;
            a.runOnUiThread(() -> show(a, installed, newest, error, url));
        });
    }

    private static void show(MainActivity a, String installed, String newest, String error, String apk) {
        if (a.isFinishing()) return;
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle("Updates");
        if (error != null) b.setMessage(error);
        else if (!newer(newest, installed)) b.setMessage("ThorHalo " + installed + " is the latest.");
        else if (apk != null) b.setMessage(newest + " is out. You have " + installed
                    + ".\n\nAndroid will ask you to confirm the install. The first time, it may also ask you to "
                    + "allow ThorHalo to install apps.")
                .setPositiveButton("Update", (d, w) -> download(a, apk));
        else b.setMessage(newest + " is out, but its APK is not attached yet.")
                .setPositiveButton("Open release page", (d, w) -> {
                    try {
                        a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PAGE)));
                    } catch (RuntimeException e) {
                        Toast.makeText(a, "No browser found", Toast.LENGTH_LONG).show();
                    }
                });
        b.setNegativeButton("Close", null).show();
    }

    /** The ThorHalo.apk download of a release, only if it is on this project's GitHub page; else null. */
    static String apkUrl(JSONObject release) {
        JSONArray assets = release.optJSONArray("assets");
        for (int i = 0; assets != null && i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null || !"ThorHalo.apk".equals(asset.optString("name"))) continue;
            String url = asset.optString("browser_download_url");
            if (url.toLowerCase(Locale.ROOT).startsWith("https://github.com/kerioxsx/thorhalo/releases/download/"))
                return url;
        }
        return null;
    }

    private static void download(MainActivity a, String url) {
        Toast.makeText(a, "Downloading the update\u2026", Toast.LENGTH_SHORT).show();
        Context c = a.getApplicationContext();
        WORK.execute(() -> {
            PackageInstaller installer = c.getPackageManager().getPackageInstaller();
            int id = -1;
            try {
                PackageInstaller.SessionParams params =
                        new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(c.getPackageName());
                id = installer.createSession(params);
                HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
                h.setConnectTimeout(15000);
                h.setReadTimeout(30000);
                try (PackageInstaller.Session session = installer.openSession(id)) {
                    if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
                    long total = 0;
                    try (InputStream in = h.getInputStream();
                         OutputStream out = session.openWrite("ThorHalo.apk", 0, -1)) {
                        byte[] b = new byte[65536];
                        for (int n; (n = in.read(b)) > 0; ) {
                            if ((total += n) > 100 << 20) throw new IOException("File too large");
                            out.write(b, 0, n);
                        }
                        session.fsync(out);
                    }
                    if (h.getContentLengthLong() > 0 && total != h.getContentLengthLong())
                        throw new IOException("Download cut off");
                    // Mutable, because Android adds the result to this intent.
                    session.commit(PendingIntent.getBroadcast(c, id, new Intent(c, InstallReceiver.class),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
                } finally {
                    h.disconnect();
                }
            } catch (Exception e) {
                if (id >= 0) try { installer.abandonSession(id); } catch (RuntimeException ignored) { }
                a.runOnUiThread(() -> Toast.makeText(a, "Update failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    /** Compares dotted numbers such as "v1.10" and "1.9". Anything unreadable counts as not newer. */
    static boolean newer(String latest, String installed) {
        try {
            String[] x = latest.replaceFirst("^v", "").split("\\."), y = installed.replaceFirst("^v", "").split("\\.");
            for (int i = 0; i < Math.max(x.length, y.length); i++) {
                int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0;
                if (p != q) return p > q;
            }
        } catch (RuntimeException e) {
            return false;
        }
        return false;
    }
}
