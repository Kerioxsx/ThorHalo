package com.antonio.thorhalo.health;

import android.app.ActivityManager;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.display.DisplayManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Display;
import com.antonio.thorhalo.core.Health;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.net.Inet4Address;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * No-root health readings. All calls do file and binder IO: use a background thread.
 * history() only contains what sample() has recorded, so something must call sample() periodically.
 */
public final class HealthImpl implements Health {
    private static final String NA = "Not available";
    private static final float NaN = Float.NaN;

    private static String gpuName, gpuGl;
    private static float headroom = NaN;
    private static long headroomAt;
    private static List<Integer> coreList;
    private float design = NaN;
    private boolean designRead;

    private final Context context;
    private final SharedPreferences prefs;
    private final Ring ring;

    public HealthImpl(Context c) {
        context = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        prefs = context.getSharedPreferences("health", Context.MODE_PRIVATE);
        ring = Ring.get(context.getFilesDir());
    }

    @Override
    public List<Metric> snapshot() {
        List<Metric> out = new ArrayList<>();
        // One failing section must not blank the whole screen.
        section(out, "Battery", () -> battery(out));
        section(out, "Thermal", () -> thermal(out));
        section(out, "CPU", () -> cpu(out));
        section(out, "GPU", () -> gpu(out));
        section(out, "Memory", () -> memory(out));
        section(out, "Storage", () -> storage(out));
        section(out, "Display", () -> displays(out));
        section(out, "Network", () -> network(out));
        section(out, "System", () -> system(out));
        return out;
    }

    @Override
    public Sample sample() {
        Sample s = new Sample();
        s.time = System.currentTimeMillis();
        s.batteryTempC = s.watts = s.batteryPct = s.ramUsedPct = s.cpuMHz = NaN;
        s.thermalStatus = -1;
        try {
            Battery b = readBattery();
            s.batteryTempC = b.tempC;
            s.watts = b.watts;
            s.batteryPct = b.pct;
        } catch (Exception ignored) {
        }
        try {
            ActivityManager.MemoryInfo m = memoryInfo();
            if (m.totalMem > 0) s.ramUsedPct = 100f * (m.totalMem - m.availMem) / m.totalMem;
        } catch (Exception ignored) {
        }
        float sum = 0;
        int n = 0;
        for (int core : cores()) {
            long khz = readLong(cpuPath(core) + "cpufreq/scaling_cur_freq");
            if (khz > 0) {
                sum += khz / 1000f;
                n++;
            }
        }
        if (n > 0) s.cpuMHz = sum / n;
        try {
            s.thermalStatus = power().getCurrentThermalStatus();
        } catch (Exception ignored) {
        }
        ring.add(s);
        return s;
    }

    @Override
    public List<Sample> history(int minutes) {
        long now = System.currentTimeMillis();
        return ring.since(now - Math.max(0, minutes) * 60_000L, now + 60_000L);
    }

    // ---------------------------------------------------------------- battery

    private static final class Battery {
        Intent intent;
        float pct = NaN, tempC = NaN, volts = NaN, milliAmps = NaN, watts = NaN, chargeMah = NaN;
        int status = BatteryManager.BATTERY_STATUS_UNKNOWN;
        String currentNote;
    }

    private Battery readBattery() {
        Battery b = new Battery();
        Intent i = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        b.intent = i;
        BatteryManager bm = context.getSystemService(BatteryManager.class);
        if (i != null) {
            int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level >= 0 && scale > 0) b.pct = 100f * level / scale;
            int t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            if (t != Integer.MIN_VALUE && t != 0) b.tempC = t / 10f;
            int v = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            if (v > 0) b.volts = v > 100 ? v / 1000f : v;   // some ROMs report volts, not mV
            b.status = i.getIntExtra(BatteryManager.EXTRA_STATUS, b.status);
        }
        float raw = currentMa(bm, BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        if (!Float.isNaN(raw)) {
            b.milliAmps = signed(raw, b.status, true);
            b.currentNote = "Positive = into battery. Unit (µA/mA) and sign are inferred; vendors differ.";
        }
        if (!Float.isNaN(b.volts) && !Float.isNaN(b.milliAmps)) b.watts = b.volts * b.milliAmps / 1000f;
        long charge = property(bm, BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
        if (charge > 0) b.chargeMah = charge < 30_000 ? charge : charge / 1000f;
        return b;
    }

    private static long property(BatteryManager bm, int id) {
        if (bm == null) return Long.MIN_VALUE;
        long v = bm.getLongProperty(id);
        return v == Integer.MIN_VALUE ? Long.MIN_VALUE : v;
    }

    /** Raw current in mA with the vendor's sign. A magnitude under 20000 is taken to be mA already. */
    private static float currentMa(BatteryManager bm, int id) {
        long v = property(bm, id);
        if (v == Long.MIN_VALUE || v == 0) return NaN;
        // AYN firmware reports microamps, so a small idle current there must not be read as milliamps.
        boolean micro = android.os.Build.MODEL != null && android.os.Build.MODEL.contains("Thor");
        return !micro && Math.abs(v) < 20_000 ? v : v / 1000f;
    }

    /**
     * Normalises to positive = charging. The vendor's convention is learned while discharging,
     * when the true direction is certain; until then the charge status decides the sign.
     */
    private float signed(float raw, int status, boolean learn) {
        boolean discharging = status == BatteryManager.BATTERY_STATUS_DISCHARGING;
        if (learn && discharging && Math.abs(raw) > 50) {
            boolean inverted = raw > 0;
            if (!prefs.contains("currentInverted") || prefs.getBoolean("currentInverted", false) != inverted) {
                prefs.edit().putBoolean("currentInverted", inverted).apply();
            }
        }
        if (discharging) return -Math.abs(raw);
        if (prefs.contains("currentInverted")) {
            return prefs.getBoolean("currentInverted", false) ? -raw : raw;
        }
        if (status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL) return Math.abs(raw);
        return raw;
    }

    private void battery(List<Metric> out) {
        Battery b = readBattery();
        Intent i = b.intent;
        BatteryManager bm = context.getSystemService(BatteryManager.class);
        add(out, "Battery", "Level", b.pct, "%.0f %%");
        add(out, "Battery", "Status", statusName(b.status));
        add(out, "Battery", "Power source", i == null ? NA
                : plugName(i.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)));
        add(out, "Battery", "Temperature", b.tempC, "%.1f °C");
        add(out, "Battery", "Voltage", b.volts, "%.3f V");
        add(out, "Battery", "Current", b.milliAmps, "%+.0f mA").note = b.currentNote;
        float avg = currentMa(bm, BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE);
        if (!Float.isNaN(avg)) avg = signed(avg, b.status, false);
        add(out, "Battery", "Average current", avg, "%+.0f mA");
        add(out, "Battery", "Power", b.watts, "%+.2f W").note = "Voltage × current; positive = charging.";
        add(out, "Battery", "Charge counter", b.chargeMah, "%.0f mAh").note = "Charge now held, per fuel gauge.";
        long nwh = property(bm, BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER);
        add(out, "Battery", "Energy counter", nwh > 0 ? nwh / 1e9f : NaN, "%.2f Wh");

        float design = designMah();
        add(out, "Battery", "Design capacity", design, "%.0f mAh").note =
                "As declared by the firmware; may not match the printed rating.";

        float full = NaN;
        String how = null;
        long gauge = powerSupply("charge_full");
        if (gauge > 0) {
            full = gauge > 100_000 ? gauge / 1000f : gauge;
            how = "Fuel gauge's own full-charge estimate.";
        } else {
            full = estimateFull(b);
            if (!Float.isNaN(full)) {
                how = "Median of charge counter ÷ level (readings at 20 % or more). Rough, a few % either way.";
            }
        }
        Metric m = add(out, "Battery", "Full capacity (estimated)", full, "%.0f mAh");
        m.estimated = true;
        m.note = how != null ? how : "Needs a charge counter reading at 20 % battery or more.";
        float health = !Float.isNaN(full) && design > 0 ? 100f * full / design : NaN;
        m = add(out, "Battery", "Capacity health (estimated)", health, "%.0f %%");
        m.estimated = true;
        m.note = "Estimated full capacity ÷ design capacity. Not a lab measurement; can exceed 100 %.";

        add(out, "Battery", "Condition (system flag)", i == null ? NA
                : healthName(i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)));

        long cycles = i == null ? -1 : i.getIntExtra("android.os.extra.CYCLE_COUNT", -1);
        if (cycles <= 0) cycles = powerSupply("cycle_count");
        m = add(out, "Battery", "Cycle count", cycles > 0 ? cycles : NaN, "%.0f");
        if (cycles <= 0) m.note = "This device does not expose it to apps.";

        String tech = i == null ? null : i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
        add(out, "Battery", "Technology", tech == null || tech.isEmpty() ? NA : tech);

        long ms = bm == null ? -1 : bm.computeChargeTimeRemaining();
        add(out, "Battery", "Time to full", ms > 0 ? duration(ms) : NA);
        float hours = b.milliAmps < -10 && b.chargeMah > 0 ? b.chargeMah / -b.milliAmps : NaN;
        m = add(out, "Battery", "Time remaining (estimated)",
                Float.isNaN(hours) ? NA : duration((long) (hours * 3_600_000L)));
        m.number = hours;
        m.estimated = true;
        m.note = "Charge held ÷ present draw; changes with load.";

        dumpsys(out);
    }

    private void dumpsys(List<Metric> out) {
        Map<String, String> d = ShizukuDump.battery();
        if (d == null) return;
        for (Map.Entry<String, String> e : d.entrySet()) {
            String k = e.getKey(), v = e.getValue(), low = k.toLowerCase(Locale.US);
            if (low.startsWith("max charging")) {
                long micro = parse(v);
                boolean amps = low.endsWith("current");
                add(out, "Battery", amps ? "Max charging current" : "Max charging voltage",
                        micro > 0 ? micro / 1e6f : NaN, amps ? "%.2f A" : "%.1f V").note = "dumpsys via Shizuku";
            } else if (low.contains("updates stopped")) {
                add(out, "Battery", "Warning", "Battery readings are frozen by a dumpsys override")
                        .note = "Fix with: dumpsys battery reset";
            } else if (!v.isEmpty() && !Arrays.asList("ac powered", "usb powered", "wireless powered",
                    "dock powered", "charge counter", "status", "health", "present", "level", "scale",
                    "voltage", "temperature", "technology").contains(low)) {
                add(out, "Battery", "Vendor: " + k, v).note = "Raw dumpsys line via Shizuku";
            }
        }
    }

    /** Fixed for the device, so it is looked up once. */
    private synchronized float designMah() {
        if (!designRead) {
            design = readDesignMah();
            designRead = true;
        }
        return design;
    }

    private float readDesignMah() {
        long sys = powerSupply("charge_full_design");
        if (sys > 0) return sys > 100_000 ? sys / 1000f : sys;
        try {
            // Hidden API: may be blocked, or return the AOSP placeholder of 1000.
            Class<?> c = Class.forName("com.android.internal.os.PowerProfile");
            Object profile = c.getConstructor(Context.class).newInstance(context);
            double mah = (Double) c.getMethod("getBatteryCapacity").invoke(profile);
            if (mah > 1000) return (float) mah;
        } catch (Throwable ignored) {
        }
        return NaN;
    }

    private synchronized float estimateFull(Battery b) {
        String stored = prefs.getString("fullEstimates", "");
        List<Float> list = new ArrayList<>();
        for (String s : stored.split(",")) {
            try {
                list.add(Float.parseFloat(s));
            } catch (NumberFormatException ignored) {
            }
        }
        int level = Math.round(b.pct);
        if (b.chargeMah > 0 && b.pct >= 20 && level != prefs.getInt("estimateLevel", -1)) {
            list.add(b.chargeMah * 100f / b.pct);
            while (list.size() > 30) list.remove(0);
            StringBuilder sb = new StringBuilder();
            for (float f : list) sb.append(f).append(',');
            prefs.edit().putString("fullEstimates", sb.toString()).putInt("estimateLevel", level).apply();
        }
        if (list.isEmpty()) return NaN;
        List<Float> sorted = new ArrayList<>(list);
        sorted.sort(null);
        int n = sorted.size();
        return (sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2;
    }

    private static long powerSupply(String file) {
        for (String supply : new String[]{"battery", "bms"}) {
            long v = readLong("/sys/class/power_supply/" + supply + "/" + file);
            if (v > 0) return v;
        }
        return -1;
    }

    // ---------------------------------------------------------------- thermal

    private void thermal(List<Metric> out) {
        PowerManager pm = power();
        int status = pm.getCurrentThermalStatus();
        add(out, "Thermal", "Thermal status", thermalName(status)).number = status;
        float h = headroom(pm);
        Metric m = add(out, "Thermal", "Thermal headroom (10 s forecast)", h, "%.2f");
        m.note = "1.00 = severe throttling threshold; lower is cooler.";

        File[] zones = new File("/sys/class/thermal").listFiles((d, n) -> n.startsWith("thermal_zone"));
        int shown = 0;
        if (zones != null) {
            Arrays.sort(zones, (a, b) -> Integer.compare(suffix(a.getName()), suffix(b.getName())));
            for (File z : zones) {
                long raw = readLong(z.getPath() + "/temp");
                if (raw == Long.MIN_VALUE) continue;
                float c = celsius(raw);
                if (c <= -40 || c >= 150 || c == 0) continue;   // disabled or placeholder sensors
                String type = read(z.getPath() + "/type");
                add(out, "Thermal", (type == null ? "zone" : type) + " (zone " + suffix(z.getName()) + ")",
                        c, "%.1f °C");
                shown++;
            }
        }
        if (shown == 0) {
            add(out, "Thermal", "Sensor zones", NA).note = "Android blocks apps from reading them here.";
        }
    }

    /** The platform returns NaN if asked more than about once a second, so the value is cached. */
    private static synchronized float headroom(PowerManager pm) {
        long now = SystemClock.elapsedRealtime();
        if (headroomAt == 0 || now - headroomAt >= 2000) {
            headroomAt = now;
            float h = pm.getThermalHeadroom(10);
            if (!Float.isNaN(h)) headroom = h;
        }
        return headroom;
    }

    private static float celsius(long raw) {
        long a = Math.abs(raw);
        return a > 1000 ? raw / 1000f : a > 200 ? raw / 10f : raw;
    }

    private PowerManager power() {
        return context.getSystemService(PowerManager.class);
    }

    // ---------------------------------------------------------------- CPU / GPU

    private static String cpuPath(int core) {
        return "/sys/devices/system/cpu/cpu" + core + "/";
    }

    /** Includes offline cores, which availableProcessors() may leave out. */
    private static synchronized List<Integer> cores() {
        if (coreList != null) return coreList;
        List<Integer> out = new ArrayList<>();
        String possible = read("/sys/devices/system/cpu/possible");
        if (possible != null && possible.matches("\\d+-\\d+")) {
            String[] p = possible.split("-");
            for (int i = Integer.parseInt(p[0]); i <= Integer.parseInt(p[1]) && i < 64; i++) out.add(i);
        } else {
            for (int i = 0; i < Runtime.getRuntime().availableProcessors(); i++) out.add(i);
        }
        coreList = out;
        return out;
    }

    private void cpu(List<Metric> out) {
        add(out, "CPU", "SoC", (known(Build.SOC_MANUFACTURER) + " " + known(Build.SOC_MODEL)).trim());
        List<Integer> cores = cores();
        add(out, "CPU", "Cores", cores.size(), "%.0f");
        for (int core : cores) {
            String p = cpuPath(core) + "cpufreq/";
            long cur = readLong(p + "scaling_cur_freq");
            long min = readLong(p + "cpuinfo_min_freq");
            long max = readLong(p + "cpuinfo_max_freq");
            String online = read(cpuPath(core) + "online");
            Metric m = add(out, "CPU", "Core " + core + " frequency", cur > 0 ? cur / 1000f : NaN, "%.0f MHz");
            if ("0".equals(online)) m.value = "Offline";
            String gov = read(p + "scaling_governor");
            StringBuilder note = new StringBuilder();
            if (min > 0 && max > 0) note.append("Range ").append(min / 1000).append('–').append(max / 1000).append(" MHz");
            if (gov != null) note.append(note.length() > 0 ? ", " : "").append("governor ").append(gov);
            if (note.length() > 0) m.note = note.toString();
        }
        add(out, "CPU", "Total CPU usage", NA).note = "Android does not let apps read system-wide CPU load.";
    }

    private void gpu(List<Metric> out) {
        queryGl();
        add(out, "GPU", "Renderer", gpuName == null ? NA : gpuName);
        add(out, "GPU", "OpenGL ES", gpuGl == null ? NA : gpuGl);
        String k = "/sys/class/kgsl/kgsl-3d0/";
        long hz = readLong(k + "gpuclk");
        if (hz <= 0) hz = readLong(k + "devfreq/cur_freq");
        add(out, "GPU", "Frequency", hz > 0 ? hz / 1e6f : NaN, "%.0f MHz");
        long max = readLong(k + "max_gpuclk");
        if (max <= 0) max = readLong(k + "devfreq/max_freq");
        add(out, "GPU", "Max frequency", max > 0 ? max / 1e6f : NaN, "%.0f MHz");
        String busy = read(k + "gpu_busy_percentage");
        float pct = NaN;
        if (busy != null) pct = parseFloat(busy.replace("%", "").trim());
        add(out, "GPU", "Busy", pct, "%.0f %%");
        long t = readLong(k + "temp");
        add(out, "GPU", "Temperature", t > 0 ? celsius(t) : NaN, "%.1f °C");
    }

    /** Reads the renderer name from a throwaway 1x1 context on this thread. */
    private static synchronized void queryGl() {
        if (gpuName != null) return;
        if (!EGL14.eglGetCurrentContext().equals(EGL14.EGL_NO_CONTEXT)) {
            gpuName = GLES20.glGetString(GLES20.GL_RENDERER);
            gpuGl = GLES20.glGetString(GLES20.GL_VERSION);
            return;
        }
        EGLDisplay display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        EGLContext ctx = EGL14.EGL_NO_CONTEXT;
        EGLSurface surface = EGL14.EGL_NO_SURFACE;
        try {
            int[] v = new int[2];
            if (!EGL14.eglInitialize(display, v, 0, v, 1)) return;
            EGLConfig[] config = new EGLConfig[1];
            int[] n = new int[1];
            int[] attrs = {EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE};
            if (!EGL14.eglChooseConfig(display, attrs, 0, config, 0, 1, n, 0) || n[0] == 0) return;
            ctx = EGL14.eglCreateContext(display, config[0], EGL14.EGL_NO_CONTEXT,
                    new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
            surface = EGL14.eglCreatePbufferSurface(display, config[0],
                    new int[]{EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
            if (!EGL14.eglMakeCurrent(display, surface, surface, ctx)) return;
            gpuName = GLES20.glGetString(GLES20.GL_RENDERER);
            gpuGl = GLES20.glGetString(GLES20.GL_VERSION);
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        } finally {
            // No eglTerminate: the UI renderer shares the default display.
            if (!surface.equals(EGL14.EGL_NO_SURFACE)) EGL14.eglDestroySurface(display, surface);
            if (!ctx.equals(EGL14.EGL_NO_CONTEXT)) EGL14.eglDestroyContext(display, ctx);
        }
    }

    // ---------------------------------------------------------------- memory / storage

    private ActivityManager.MemoryInfo memoryInfo() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        context.getSystemService(ActivityManager.class).getMemoryInfo(m);
        return m;
    }

    private void memory(List<Metric> out) {
        ActivityManager.MemoryInfo m = memoryInfo();
        add(out, "Memory", "RAM total", gib(m.totalMem), "%.2f GB").note =
                "Usable by Android; less than the advertised size.";
        add(out, "Memory", "RAM used", gib(m.totalMem - m.availMem), "%.2f GB");
        add(out, "Memory", "RAM available", gib(m.availMem), "%.2f GB");
        add(out, "Memory", "RAM used percent",
                m.totalMem > 0 ? 100f * (m.totalMem - m.availMem) / m.totalMem : NaN, "%.0f %%");
        add(out, "Memory", "Low memory", m.lowMemory ? "Yes" : "No");
        long total = -1, free = -1;
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/meminfo"))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split("\\s+");
                if (p[0].equals("SwapTotal:")) total = parse(p[1]) * 1024;
                if (p[0].equals("SwapFree:")) free = parse(p[1]) * 1024;
            }
        } catch (Exception ignored) {
        }
        add(out, "Memory", "Swap total", total >= 0 ? gib(total) : NaN, "%.2f GB").note = "Usually compressed RAM (zram).";
        add(out, "Memory", "Swap used", total >= 0 && free >= 0 ? gib(total - free) : NaN, "%.2f GB");
    }

    private void storage(List<Metric> out) {
        try {
            long size = context.getSystemService(StorageStatsManager.class)
                    .getTotalBytes(StorageManager.UUID_DEFAULT);
            add(out, "Storage", "Internal size", size / 1e9f, "%.0f GB");
        } catch (Exception e) {
            add(out, "Storage", "Internal size", NA);
        }
        volume(out, "Internal", Environment.getDataDirectory());
        boolean removable = false;
        for (StorageVolume v : context.getSystemService(StorageManager.class).getStorageVolumes()) {
            File dir = v.getDirectory();
            if (v.isPrimary() || dir == null) continue;
            removable = true;
            volume(out, v.getDescription(context), dir);
        }
        if (!removable) add(out, "Storage", "SD card / USB", "None mounted");
    }

    private void volume(List<Metric> out, String label, File dir) {
        try {
            StatFs s = new StatFs(dir.getPath());
            long total = s.getTotalBytes(), free = s.getAvailableBytes();
            add(out, "Storage", label + " total", total / 1e9f, "%.1f GB");
            add(out, "Storage", label + " used", (total - free) / 1e9f, "%.1f GB");
            add(out, "Storage", label + " free", free / 1e9f, "%.1f GB");
        } catch (Exception e) {
            add(out, "Storage", label, NA);
        }
    }

    // ---------------------------------------------------------------- display / network / system

    @SuppressWarnings("deprecation")
    private void displays(List<Metric> out) {
        DisplayManager dm = context.getSystemService(DisplayManager.class);
        Display[] all = dm.getDisplays();
        add(out, "Display", "Screens visible to apps", all.length, "%.0f");
        for (Display d : all) {
            String p = "Screen " + d.getDisplayId() + " ";
            add(out, "Display", p + "name", d.getName());
            Display.Mode mode = d.getMode();
            add(out, "Display", p + "resolution", mode.getPhysicalWidth() + " × " + mode.getPhysicalHeight());
            add(out, "Display", p + "refresh rate", d.getRefreshRate(), "%.0f Hz");
            TreeSet<Integer> rates = new TreeSet<>();
            for (Display.Mode x : d.getSupportedModes()) rates.add(Math.round(x.getRefreshRate()));
            StringBuilder sb = new StringBuilder();
            for (int r : rates) sb.append(sb.length() > 0 ? " / " : "").append(r);
            add(out, "Display", p + "supported rates", sb + " Hz");
            DisplayMetrics metrics = new DisplayMetrics();
            d.getRealMetrics(metrics);
            add(out, "Display", p + "density", metrics.densityDpi, "%.0f dpi");
            add(out, "Display", p + "HDR", d.isHdr() ? "Yes" : "No");
            add(out, "Display", p + "state", d.getState() == Display.STATE_ON ? "On"
                    : d.getState() == Display.STATE_OFF ? "Off" : "Other");
        }
        int brightness = Settings.System.getInt(context.getContentResolver(),
                Settings.System.SCREEN_BRIGHTNESS, -1);
        add(out, "Display", "Brightness setting (raw)", brightness >= 0 ? brightness : NaN, "%.0f").note =
                "System setting; range is device-specific. A second screen may have its own.";
    }

    private void network(List<Metric> out) {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        Network n = cm.getActiveNetwork();
        NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
        String type = caps == null ? "Offline"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? "VPN"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "Cellular" : "Other";
        add(out, "Network", "Connection", type);
        if (caps != null) {
            add(out, "Network", "Internet verified",
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? "Yes" : "No");
        }
        WifiManager wifi = context.getSystemService(WifiManager.class);
        add(out, "Network", "Wi-Fi radio", wifi == null ? NA : wifi.isWifiEnabled() ? "On" : "Off");
        WifiInfo w = caps != null && caps.getTransportInfo() instanceof WifiInfo
                ? (WifiInfo) caps.getTransportInfo() : null;
        int rssi = w == null ? -127 : w.getRssi();
        add(out, "Network", "Signal", rssi > -127 ? rssi : NaN, "%.0f dBm");
        add(out, "Network", "Link speed", w != null && w.getLinkSpeed() > 0 ? w.getLinkSpeed() : NaN, "%.0f Mbps");
        add(out, "Network", "Download link speed",
                w != null && w.getRxLinkSpeedMbps() > 0 ? w.getRxLinkSpeedMbps() : NaN, "%.0f Mbps");
        int f = w == null ? -1 : w.getFrequency();
        add(out, "Network", "Frequency", f > 0 ? f : NaN, "%.0f MHz");
        add(out, "Network", "Wi-Fi standard", w == null ? NA : wifiStandard(w.getWifiStandard()));
        LinkProperties lp = n == null ? null : cm.getLinkProperties(n);
        String ip = NA;
        if (lp != null) {
            for (LinkAddress a : lp.getLinkAddresses()) {
                if (a.getAddress() instanceof Inet4Address) ip = a.getAddress().getHostAddress();
            }
        }
        add(out, "Network", "Local IPv4", ip);
        long rx = TrafficStats.getTotalRxBytes(), tx = TrafficStats.getTotalTxBytes();
        add(out, "Network", "Received since boot", rx >= 0 ? rx / 1e6f : NaN, "%.0f MB");
        add(out, "Network", "Sent since boot", tx >= 0 ? tx / 1e6f : NaN, "%.0f MB");
    }

    private void system(List<Metric> out) {
        long up = SystemClock.elapsedRealtime(), awake = SystemClock.uptimeMillis();
        add(out, "System", "Uptime", duration(up)).number = up / 3_600_000f;
        add(out, "System", "Awake time", duration(awake)).number = awake / 3_600_000f;
        add(out, "System", "Deep sleep", duration(up - awake)).number = (up - awake) / 3_600_000f;
        add(out, "System", "Manufacturer", known(Build.MANUFACTURER));
        add(out, "System", "Model", known(Build.MODEL));
        add(out, "System", "Device", known(Build.DEVICE));
        add(out, "System", "Board", known(Build.BOARD));
        add(out, "System", "Hardware", known(Build.HARDWARE));
        add(out, "System", "Android version", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        add(out, "System", "Security patch", Build.VERSION.SECURITY_PATCH);
        add(out, "System", "Build", known(Build.DISPLAY));
        add(out, "System", "Build type", Build.TYPE + " / " + Build.TAGS);
        add(out, "System", "Bootloader", known(Build.BOOTLOADER));
        String kernel = System.getProperty("os.version");
        add(out, "System", "Kernel", kernel == null ? NA : kernel);
        add(out, "System", "ABIs", String.join(", ", Build.SUPPORTED_ABIS));
        add(out, "System", "Power save mode", power().isPowerSaveMode() ? "On" : "Off");
    }

    // ---------------------------------------------------------------- helpers

    private static void section(List<Metric> out, String group, Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            add(out, group, "Section error", NA).note = t.getClass().getSimpleName();
        }
    }

    private static Metric add(List<Metric> out, String group, String name, String value) {
        Metric m = new Metric();
        m.group = group;
        m.name = name;
        m.value = value == null || value.isEmpty() ? NA : value;
        m.number = NaN;
        out.add(m);
        return m;
    }

    private static Metric add(List<Metric> out, String group, String name, float number, String format) {
        Metric m = add(out, group, name, Float.isNaN(number) ? NA : String.format(Locale.US, format, number));
        m.number = number;
        return m;
    }

    private static String read(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path), 128)) {
            String s = r.readLine();
            return s == null ? null : s.trim();
        } catch (Exception e) {
            return null;
        }
    }

    /** Long.MIN_VALUE when unreadable or not a number. */
    private static long readLong(String path) {
        String s = read(path);
        return s == null ? Long.MIN_VALUE : parse(s);
    }

    private static long parse(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return Long.MIN_VALUE;
        }
    }

    private static float parseFloat(String s) {
        try {
            return Float.parseFloat(s);
        } catch (NumberFormatException e) {
            return NaN;
        }
    }

    private static int suffix(String zone) {
        long n = parse(zone.substring("thermal_zone".length()));
        return n < 0 ? 0 : (int) n;
    }

    private static float gib(long bytes) {
        return bytes / 1_073_741_824f;
    }

    private static String known(String s) {
        return s == null || s.isEmpty() || Build.UNKNOWN.equals(s) ? "" : s;
    }

    private static String duration(long ms) {
        long min = ms / 60_000, d = min / 1440, h = min / 60 % 24, m = min % 60;
        return d > 0 ? d + " d " + h + " h " + m + " min" : h > 0 ? h + " h " + m + " min" : m + " min";
    }

    private static String statusName(int s) {
        switch (s) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "Charging";
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return "Discharging";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "Not charging";
            case BatteryManager.BATTERY_STATUS_FULL: return "Full";
            default: return NA;
        }
    }

    private static String plugName(int p) {
        switch (p) {
            case 0: return "Battery";
            case BatteryManager.BATTERY_PLUGGED_AC: return "AC charger";
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "Wireless";
            case 8: return "Dock";
            default: return NA;
        }
    }

    private static String healthName(int h) {
        switch (h) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "Good";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Overheating";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "Dead";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Over voltage";
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "Failure";
            case BatteryManager.BATTERY_HEALTH_COLD: return "Cold";
            default: return NA;
        }
    }

    private static String thermalName(int s) {
        String[] names = {"None", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown"};
        return s >= 0 && s < names.length ? names[s] : NA;
    }

    private static String wifiStandard(int s) {
        switch (s) {
            case 1: return "802.11a/b/g";
            case 4: return "Wi-Fi 4 (802.11n)";
            case 5: return "Wi-Fi 5 (802.11ac)";
            case 6: return "Wi-Fi 6 (802.11ax)";
            case 7: return "802.11ad";
            case 8: return "Wi-Fi 7 (802.11be)";
            default: return NA;
        }
    }
}
