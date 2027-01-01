package com.antonio.thorhalo.health;

import android.content.pm.PackageManager;
import android.os.SystemClock;
import com.antonio.thorhalo.hud.Shell;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * "dumpsys battery" through Shizuku, only when this app already holds the Shizuku permission, or
 * through AYN's service when the user has allowed that. Never requests either. Reflection is used because newProcess is private in API 13.1.5.
 */
final class ShizukuDump {
    private static Map<String, String> cache;
    private static long cachedAt;

    private static void parse(String line, Map<String, String> into) {
        int colon = line.indexOf(':');
        String key = (colon < 0 ? line : line.substring(0, colon)).trim();
        String value = colon < 0 ? "" : line.substring(colon + 1).trim();
        if (!key.isEmpty()) into.put(key, value);
    }

    /** Returns null when Shizuku is not running, not permitted, or the command failed. */
    static synchronized Map<String, String> battery() {
        long now = SystemClock.elapsedRealtime();
        if (cache != null && now - cachedAt < 60_000) return cache;
        cache = null;
        if (Shell.usesAyn()) {
            Map<String, String> parsed = new LinkedHashMap<>();
            for (String line : Shell.run("dumpsys", "battery").split("\n")) parse(line, parsed);
            if (parsed.isEmpty()) return null;
            cachedAt = now;
            return cache = parsed;
        }
        Process process = null;
        try {
            Class<?> shizuku = Class.forName("rikka.shizuku.Shizuku");
            if (!(Boolean) shizuku.getMethod("pingBinder").invoke(null)) return null;
            if ((Integer) shizuku.getMethod("checkSelfPermission").invoke(null)
                    != PackageManager.PERMISSION_GRANTED) return null;
            Method m = shizuku.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            process = (Process) m.invoke(null, new String[]{"dumpsys", "battery"}, null, null);
            final Process p = process;
            final Map<String, String> out = new LinkedHashMap<>();
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        synchronized (out) {
                            parse(line, out);
                        }
                    }
                } catch (Exception ignored) {
                    // destroyed or binder died: whatever was read is still valid
                }
            }, "halo-dumpsys");
            reader.setDaemon(true);
            reader.start();
            reader.join(2000);
            if (reader.isAlive()) return null;
            synchronized (out) {
                if (out.isEmpty()) return null;
                cache = out;
            }
            cachedAt = now;
            return cache;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (process != null) {
                try {
                    process.destroy();
                } catch (Throwable ignored) {
                    // binder already gone
                }
            }
        }
    }
}
