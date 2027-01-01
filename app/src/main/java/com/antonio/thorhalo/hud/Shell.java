package com.antonio.thorhalo.hud;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import rikka.shizuku.Shizuku;

/**
 * Privileged commands through Shizuku (preferred, shell user) or, if the user has allowed it,
 * through AYN's built-in root service. Reflection because newProcess is private in API 13.1.5.
 */
public final class Shell {
    public static final class Result {
        public final int exit;
        public final String out;
        Result(int exit, String out) { this.exit = exit; this.out = out; }
    }

    private static final String PREFS = "ayn_access", ALLOWED = "allowed";
    private static volatile Context app;
    /** The service instance that answered "id", so a restarted service is checked again. */
    private static volatile IBinder verified;
    private static volatile long failedAt;
    private static volatile boolean probing;

    public static void init(Context c) {
        app = c.getApplicationContext();
    }

    /** Services and receivers can get here before anything has called init. */
    private static Context context() {
        if (app == null) {
            try {
                Application a = (Application) Class.forName("android.app.ActivityThread")
                        .getMethod("currentApplication").invoke(null);
                if (a != null) app = a;
            } catch (Throwable ignored) {
                // Only the Shizuku route is available until init is called.
            }
        }
        return app;
    }

    public static boolean ready() {
        return shizukuReady() || aynReady();
    }

    private static boolean shizukuReady() {
        try {
            return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** True when commands should go through AYN's service: Shizuku is not usable and that one is. */
    public static boolean usesAyn() {
        return !shizukuReady() && aynReady();
    }

    public static boolean aynPresent() {
        return PServer.binder() != null;
    }

    public static boolean aynAllowed() {
        Context c = context();
        return c != null && prefs(c).getBoolean(ALLOWED, false);
    }

    /** Only the consent screen calls this. */
    public static void setAynAllowed(boolean allowed) {
        Context c = context();
        if (c == null) return;
        prefs(c).edit().putBoolean(ALLOWED, allowed).apply();
        verified = null;
        failedAt = 0;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Allowed by the user, present, and has answered "id". On the main thread this never waits: an
     * unchecked service counts as not ready while the check runs in the background.
     */
    private static boolean aynReady() {
        if (!aynAllowed()) return false;
        IBinder b = PServer.binder();
        if (b == null) return false;
        if (b.equals(verified)) return true;
        if (Looper.myLooper() != Looper.getMainLooper()) return verifyAyn();
        if (!probing) {
            probing = true;
            new Thread(() -> {
                try {
                    verifyAyn();
                } finally {
                    probing = false;
                }
            }, "halo-pserver-check").start();
        }
        return false;
    }

    /** Runs "id" through AYN's service if it is allowed. Blocks: background thread only. */
    public static synchronized boolean verifyAyn() {
        if (!aynAllowed()) return false;
        IBinder b = PServer.binder();
        if (b == null) return false;
        if (b.equals(verified)) return true;
        if (failedAt != 0 && SystemClock.elapsedRealtime() - failedAt < 30_000) return false;
        try {
            Result r = PServer.exec(3, false, "id");
            if (r.exit == 0 && r.out.startsWith("uid=")) {
                verified = b;
                failedAt = 0;
                return true;
            }
        } catch (Exception ignored) {
            // Refused, hung or a different protocol: treated as not available.
        }
        failedAt = SystemClock.elapsedRealtime();
        return false;
    }

    /** Runs argv through AYN's service, errors included in the output. Blocks: background thread only. */
    public static Result ayn(int seconds, String... argv) throws Exception {
        if (!aynAllowed()) throw new Exception("AYN service access is not allowed");
        return PServer.exec(seconds, true, argv);
    }

    /** Output of the command, or "" on any failure. Blocks: use a background thread. */
    public static String run(String... command) {
        if (!shizukuReady()) {
            if (!aynReady()) return "";
            try {
                String out = PServer.exec(3, false, command).out;
                return out.length() > 262144 ? out.substring(0, 262144) : out;
            } catch (Exception e) {
                return "";
            }
        }
        Process process = null;
        try {
            Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            process = (Process) m.invoke(null, command, null, null);
            final Process p = process;
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                try (InputStream in = p.getInputStream()) {
                    byte[] b = new byte[4096];
                    for (int n; (n = in.read(b)) > 0 && out.size() < 262144; ) out.write(b, 0, n);
                } catch (Exception ignored) { }
            });
            reader.setDaemon(true);
            reader.start();
            reader.join(1500);
            return out.toString("UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            if (process != null) try { process.destroy(); } catch (Throwable ignored) { }
        }
    }
}
