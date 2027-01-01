package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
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

/** Asks GitHub for the newest release, only when tapped. The browser does the download. */
final class Updates {
    private static final String LATEST = "https://api.github.com/repos/Kerioxsx/thorhalo/releases/latest",
            PAGE = "https://github.com/Kerioxsx/thorhalo/releases/latest";
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    static void check(MainActivity a) {
        Toast.makeText(a, "Checking for updates\u2026", Toast.LENGTH_SHORT).show();
        WORK.execute(() -> {
            String latest = null, problem = null, have = "";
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
                        latest = new JSONObject(out.toString("UTF-8")).getString("tag_name");
                    }
                } finally {
                    c.disconnect();
                }
            } catch (Exception e) {
                problem = "Could not reach GitHub. Check your Wi-Fi.";
            }
            String newest = latest, error = problem, installed = have;
            a.runOnUiThread(() -> show(a, installed, newest, error));
        });
    }

    private static void show(MainActivity a, String installed, String newest, String error) {
        if (a.isFinishing()) return;
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle("Updates");
        if (error != null) b.setMessage(error);
        else if (!newer(newest, installed)) b.setMessage("ThorHalo " + installed + " is the latest.");
        else b.setMessage(newest + " is out. You have " + installed
                    + ".\n\nDownload ThorHalo.apk from the release page, then open it to install.")
                .setPositiveButton("Open release page", (d, w) -> {
                    try {
                        a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PAGE)));
                    } catch (RuntimeException e) {
                        Toast.makeText(a, "No browser found", Toast.LENGTH_LONG).show();
                    }
                });
        b.setNegativeButton("Close", null).show();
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
