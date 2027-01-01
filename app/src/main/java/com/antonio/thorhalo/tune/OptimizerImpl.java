package com.antonio.thorhalo.tune;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.display.DisplayManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.SparseArray;
import android.view.Display;

import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.core.Preset;
import com.antonio.thorhalo.hud.Shell;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/**
 * Optimizer backed by a Shizuku shell service, or by AYN's built-in root service when the user has
 * allowed it and Shizuku is not usable. Any number of instances may be used from any thread. apply, revertAll and tweaks block and must not run on the main thread.
 */
public final class OptimizerImpl implements Optimizer {
    private final Context context;
    private final Engine engine;

    public OptimizerImpl(Context context) {
        this.context = context.getApplicationContext();
        Shell.init(this.context);
        GameCatalog.init(this.context);
        engine = new Engine(new AndroidDevice(this.context), this.context.getFilesDir());
    }

    @Override
    public Access access() {
        if (Shell.ready()) return Access.READY;
        try {
            if (!Shizuku.pingBinder()) {
                context.getPackageManager().getPackageInfo("moe.shizuku.privileged.api", 0);
                return Access.SHIZUKU_NOT_RUNNING;
            }
            if (Shizuku.isPreV11()) return Access.NONE;
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                    ? Access.READY : Access.SHIZUKU_NEEDS_PERMISSION;
        } catch (PackageManager.NameNotFoundException e) {
            return Access.NONE;
        } catch (RuntimeException e) {
            return Access.SHIZUKU_NOT_RUNNING;
        }
    }

    @Override
    public void requestAccess() {
        if (access() == Access.SHIZUKU_NEEDS_PERMISSION) Shizuku.requestPermission(7001);
    }

    private String shellProblem() {
        switch (access()) {
            case READY: return null;
            case NONE: return "Shizuku (version 11 or newer) is not installed. You can also allow AYN service access on Vital Signs.";
            case SHIZUKU_NOT_RUNNING: return "Shizuku is not running. Start it (needed again after each reboot).";
            default: return "ThorHalo has not been allowed in Shizuku yet.";
        }
    }

    @Override public List<Tweak> tweaks() { return engine.tweaks(shellProblem()); }
    @Override public List<Preset> presets() { return engine.presets(); }
    @Override public void savePreset(Preset p) { engine.savePreset(p); }
    @Override public void deletePreset(String id) { engine.deletePreset(id); }
    @Override public String exportPreset(String id) { return engine.exportPreset(id); }
    @Override public Preset importPreset(String json) { return engine.importPreset(json); }
    @Override public List<Change> apply(String presetId, String packageName) { return engine.apply(presetId, packageName, shellProblem()); }
    @Override public List<Change> revertAll() { return engine.revertAll(shellProblem()); }
    @Override public List<Change> activeChanges() { return engine.activeChanges(); }
    @Override public List<Change> history() { return engine.history(); }
    @Override public String activePresetId() { return engine.activePresetId(); }

    /** Suggests a preset only; it changes nothing. */
    @Override
    public String[] autoTune(String packageName, float batteryTempC, int thermalStatus) {
        BatteryManager b = context.getSystemService(BatteryManager.class);
        int pct = b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        String[] pick = Catalog.autoTune(batteryTempC, thermalStatus, pct >= 0 && pct <= 100 ? pct : -1, b.isCharging());
        if (packageName != null && Boolean.FALSE.equals(new AndroidDevice(context).isGame(packageName)))
            pick[1] += " This app is not declared as a game, so only the system-wide parts will apply.";
        return pick;
    }

    // Extras for the dashboard, over the same shell service. All block: never call on the main thread.

    /** Exit code of a command run with the shell uid (15 s limit). */
    public static int shell(Context c, String... argv) throws Exception {
        return new AndroidDevice(c.getApplicationContext()).run(argv).exit;
    }

    public static void setDisplayBrightness(Context c, int displayId, float value) throws Exception {
        Shell.init(c);
        if (Shell.usesAyn()) {
            Device.Result r = program(c, "set-brightness", String.valueOf(displayId), String.valueOf(value));
            if (r.exit != 0) throw new Exception(r.out);
            synchronized (READINGS) { READINGS.remove(displayId); }
            return;
        }
        Parcel data = Parcel.obtain();
        try {
            data.writeInt(displayId);
            data.writeFloat(value);
            Device.Result r = new AndroidDevice(c.getApplicationContext()).send(ShellService.SET_BRIGHTNESS, data);
            if (r.exit != 0) throw new Exception(r.out);
        } finally {
            data.recycle();
        }
    }

    /** 0..1, or NaN if this firmware does not report it. */
    public static float displayBrightness(Context c, int displayId) throws Exception {
        Shell.init(c);
        if (Shell.usesAyn()) {
            // Each read starts a small process, so a recent one is reused to save battery.
            synchronized (READINGS) {
                float[] last = READINGS.get(displayId);
                if (last != null && SystemClock.elapsedRealtime() - (long) last[1] < 10_000) return last[0];
            }
            float v = brightness(program(c, "get-brightness", String.valueOf(displayId)));
            synchronized (READINGS) {
                READINGS.put(displayId, new float[]{v, SystemClock.elapsedRealtime()});
            }
            return v;
        }
        Parcel data = Parcel.obtain();
        try {
            data.writeInt(displayId);
            return brightness(new AndroidDevice(c.getApplicationContext()).send(ShellService.GET_BRIGHTNESS, data));
        } finally {
            data.recycle();
        }
    }

    /** {value, time read} per display. */
    private static final SparseArray<float[]> READINGS = new SparseArray<>();

    private static float brightness(Device.Result r) {
        if (r.exit != 0) return Float.NaN;
        float v = Float.parseFloat(r.out);
        return v >= 0 && v <= 1 ? v : Float.NaN;
    }

    /** Runs ShellService.main from this APK as root, through AYN's service. */
    private static Device.Result program(Context c, String... args) throws Exception {
        String[] head = {"env", "CLASSPATH=" + c.getPackageCodePath(), "app_process", "/system/bin",
                ShellService.class.getName()};
        String[] argv = Arrays.copyOf(head, head.length + args.length);
        System.arraycopy(args, 0, argv, head.length, args.length);
        String out = Shell.ayn(8, argv).out;
        int at = out.lastIndexOf(ShellService.REPLY);
        if (at < 0) throw new Exception("AYN's service could not run the helper: " + out.trim());
        String[] reply = out.substring(at + ShellService.REPLY.length()).trim().split(":", 2);
        return new Device.Result(Integer.parseInt(reply[0]), reply.length > 1 ? reply[1] : "");
    }

    private static final class AndroidDevice implements Device {
        private final Context context;
        private static IBinder service;

        AndroidDevice(Context context) { this.context = context; }

        private static synchronized IBinder service(Context context) throws Exception {
            if (service != null && service.pingBinder()) return service;
            if (Looper.myLooper() == Looper.getMainLooper())
                throw new IllegalStateException("Optimizer calls must not run on the main thread");
            CountDownLatch latch = new CountDownLatch(1);
            IBinder[] found = new IBinder[1];
            Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                    new ComponentName(context.getPackageName(), ShellService.class.getName()))
                    .daemon(false).processNameSuffix("shell").version(2);
            Shizuku.bindUserService(args, new ServiceConnection() {
                @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                    found[0] = binder;
                    latch.countDown();
                }
                @Override public void onServiceDisconnected(ComponentName name) { }
            });
            if (!latch.await(10, TimeUnit.SECONDS) || found[0] == null)
                throw new Exception("Shizuku shell service did not start");
            return service = found[0];
        }

        private Result transact(int code, String[] argv, String pkg) throws Exception {
            Parcel data = Parcel.obtain();
            try {
                if (argv != null) data.writeStringArray(argv);
                else {
                    data.writeString(pkg);
                    data.writeInt(Process.myUid() / 100000);
                }
                return send(code, data);
            } finally {
                data.recycle();
            }
        }

        Result send(int code, Parcel data) throws Exception {
            Parcel reply = Parcel.obtain();
            try {
                if (!service(context).transact(code, data, reply, 0)) throw new Exception("Shell service refused the call");
                int exit = reply.readInt();
                return new Result(exit, reply.readString());
            } finally {
                reply.recycle();
            }
        }

        @Override
        public Result run(String... argv) throws Exception {
            if (!Shell.usesAyn()) return transact(ShellService.RUN, argv, null);
            Shell.Result r = Shell.ayn(15, argv);
            return new Result(r.exit, r.exit == 137 && r.out.isEmpty() ? "Timed out" : r.out);
        }

        @Override
        public int gameMode(String pkg) throws Exception {
            Result r = Shell.usesAyn()
                    ? program(context, "game-mode", pkg, String.valueOf(Process.myUid() / 100000))
                    : transact(ShellService.GAME_MODE, null, pkg);
            if (r.exit != 0) throw new Exception("Game Mode could not be read: " + r.out);
            return Integer.parseInt(r.out);
        }

        @Override public int sdk() { return Build.VERSION.SDK_INT; }

        @Override
        public boolean isAyn() {
            return (Build.MANUFACTURER + " " + Build.BRAND + " " + Build.MODEL).toLowerCase(java.util.Locale.ROOT)
                    .matches(".*\\b(ayn|thor)\\b.*");
        }

        @Override
        public boolean supportsRefresh(int hz) {
            Display d = context.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            if (d == null) return false;
            for (Display.Mode m : d.getSupportedModes())
                if (Math.abs(m.getRefreshRate() - hz) < 1) return true;
            return false;
        }

        @Override
        public Boolean isGame(String pkg) {
            try {
                ApplicationInfo a = context.getPackageManager().getApplicationInfo(pkg, 0);
                return a.category == ApplicationInfo.CATEGORY_GAME;
            } catch (PackageManager.NameNotFoundException e) {
                return null;
            }
        }

        @Override
        public String protectedReason(String pkg) {
            if (pkg.equals(context.getPackageName())) return "that is ThorHalo itself";
            if (pkg.equals("moe.shizuku.privileged.api")) return "Shizuku is needed to undo changes";
            PackageManager pm = context.getPackageManager();
            try {
                if ((pm.getApplicationInfo(pkg, 0).flags & ApplicationInfo.FLAG_SYSTEM) != 0) return "system app";
            } catch (PackageManager.NameNotFoundException e) {
                return "not installed or not visible";
            }
            ResolveInfo home = pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    PackageManager.MATCH_DEFAULT_ONLY);
            if (home != null && home.activityInfo != null && pkg.equals(home.activityInfo.packageName))
                return "your home screen";
            String keyboard = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (keyboard != null && keyboard.startsWith(pkg + "/")) return "your keyboard";
            return null;
        }
    }
}
