package com.antonio.thorhalo.hud;

import android.app.ActivityManager;
import android.app.NotificationManager;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.display.DisplayManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaScannerConnection;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Display;
import android.widget.Toast;
import com.antonio.thorhalo.ui.Dashboard;
import com.antonio.thorhalo.core.Health;
import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.tune.OptimizerImpl;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The dashboard's data and controls. One thread polls, another performs actions, and states are
 * delivered on the main thread. Settings are only written when the shell is ready and the current
 * value could be read.
 */
public final class Controls implements DashActions {
    private static final String PERF = "performance_mode", FAN = "fan_mode",
            SCREEN = "dual_screen_display_mode", BOTTOM_VOL = "secondary_screen_volume_level",
            PHONES_VOL = "secondary_screen_volume_level_for_headphones",
            LED = "led_light_brightness_percent", VIBRATE = "vibrate_on", DIRECT = "is_charging_separation",
            LANDSCAPE = "force_landscape", FAN_SPEED = "fan_speed",
            FAN_SPEED_ALT = "fan_custom_speed_percentage", MAPPER = "key_adapter_enable",
            DOUBLE_HOME = "prevent_press_home_accidentally", AWAKE = "keep_screen_on", STICKS = "joystick_light_enabled",
            CHARGE80 = "percent_80_charge_limit", PAD = "controller_style_type",
            ABXY = "temp_abxy_layout_mode", FLIP = "flip_button_layout",
            NO_LAYOUT = "no_create_gamepad_button_layout", FOCUS = "screen_focus_lock",
            POWER_LIMIT = "charging_limit_power_limit",
            TRIGGER = "trigger_input_mode", MOUSE = "global_gamepad_to_mouse_mode",
            PEAK = "peak_refresh_rate", MIN = "min_refresh_rate";
    private static final String[] KEYS = {PERF, FAN, SCREEN, BOTTOM_VOL, LED, VIBRATE, DIRECT, LANDSCAPE,
            AWAKE, STICKS, CHARGE80, PAD, TRIGGER, MOUSE, ABXY, FOCUS, PHONES_VOL, FAN_SPEED, MAPPER, DOUBLE_HOME};
    private static final String LIGHT_PROP = "sys.light.curr.is.show",
            LIGHT_ACTION = "com.ro.external.request.light.adj.action";
    private static final String KGSL = "/sys/class/kgsl/kgsl-3d0/";
    private static final int VOLUME_STEPS = 15;
    // The dashboard reads every TICK_MS; values that move slowly only every so many ticks.
    private static final long TICK_MS = 2000;
    private static final int THERMAL_TICKS = 2, TASK_TICKS = 3, SLOW_TICKS = 5, SEARCH_WAIT = 2;

    private final Context context;
    private final Health health;
    private final Optimizer optimizer;
    private final Consumer<DashState> screen;
    private final Runnable closer;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService poll = Executors.newSingleThreadScheduledExecutor();
    private final ScheduledExecutorService work = Executors.newSingleThreadScheduledExecutor();
    private final long started;
    private ScheduledFuture<?> loop;
    private volatile boolean running;

    // Slider drags: only the newest value per slider is written.
    private final float[] pending = {Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private final boolean[] released = new boolean[8]; // the finger lifted; guarded by pending
    private final float[] held = new float[8];
    private final long[] heldUntil = new long[8];

    // Keys Android refused to let the app read itself; these need "settings get".
    private final Set<String> hiddenKeys = ConcurrentHashMap.newKeySet();
    private volatile boolean restarted;

    // Poll thread only.
    private Boolean lightShowing;
    private String layer, lastPkg;
    private int ticks, searchWait;
    private long netBytes = -1, netAt, brightnessRetryAt;
    private boolean recordingNow;
    private float[] temps;
    private final float[] brightness = {Float.NaN, Float.NaN};
    private final Map<String, String> hiddenValues = new HashMap<>();
    private Set<String> skipApps;
    private List<DashState.Task> tasks = new ArrayList<>();
    private final Map<String, String> labels = new HashMap<>();

    public Controls(Context context, Health health, Optimizer optimizer, long startedElapsed,
                    Consumer<DashState> screen, Runnable closer) {
        this.context = context;
        this.health = health;
        this.optimizer = optimizer;
        this.started = startedElapsed;
        this.screen = screen;
        this.closer = closer;
    }

    public void start() {
        running = true;
        restarted = true; // anything cached before the dashboard was hidden is old
        if (loop != null) loop.cancel(false);
        loop = poll.scheduleWithFixedDelay(this::tick, 0, TICK_MS, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        running = false;
        if (loop != null) loop.cancel(false);
        loop = null;
        // Nothing watches the temperature after this, so hand the fan back now.
        if (!work.isShutdown()) work.execute(this::coolDownDone);
    }

    /** Queued writes still finish. */
    public void destroy() {
        stop();
        poll.shutdown();
        work.shutdown();
    }

    // ---------------------------------------------------------------- reading

    private void tick() {
        if (!running) return;
        try {
            if (!context.getSystemService(PowerManager.class).isInteractive()) return;
            DashState state = read();
            main.post(() -> { if (running) screen.accept(state); });
        } catch (Throwable t) {
            android.util.Log.w("ThorHalo", "dashboard read failed", t);
        }
    }

    private DashState read() {
        if (restarted) {
            restarted = false;
            ticks = 0;
            searchWait = 0;
            skipApps = null;
        }
        DashState d = new DashState();
        d.shizuku = Shell.ready();
        String pkg = Hud.sessionPackage(context);
        d.gameName = pkg == null ? null : label(pkg);
        d.sessionMinutes = (int) ((SystemClock.elapsedRealtime() - started) / 60_000);

        Map<String, String> s = new HashMap<>();
        List<String> hidden = direct(s, KEYS);
        readSensors(d);
        readNetwork(d);
        boolean brightnessDue = ticks % TASK_TICKS == 0;
        if (d.shizuku) {
            readShell(d, pkg, hidden);
            for (String key : hidden) s.put(key, hiddenValues.get(key));
        } else {
            forget();
        }
        ticks++;

        d.performanceMode = HudParse.whole(s.get(PERF));
        d.padStyle = padStyle(s);
        d.focusMode = HudParse.whole(s.get(FOCUS));
        d.fanMode = HudParse.whole(s.get(FAN));
        d.screenMode = Screens.mode() != 0 ? Screens.mode() : HudParse.whole(s.get(SCREEN));
        d.hz = topHz();

        AudioManager audio = context.getSystemService(AudioManager.class);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (max > 0) d.sliders[TOP_VOLUME] = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max;
        d.sliders[BOTTOM_VOLUME] = unit(HudParse.number(s.get(bottomVolumeKey(s.get(PHONES_VOL)))) / VOLUME_STEPS);
        d.sliders[STICK_LED] = unit(HudParse.number(s.get(LED)));
        if (d.shizuku) {
            if (brightnessDue) readBrightness();
            d.sliders[TOP_BRIGHTNESS] = brightness[0];
            d.sliders[BOTTOM_BRIGHTNESS] = brightness[1];
        }
        synchronized (pending) {
            long now = SystemClock.elapsedRealtime();
            float speed = HudParse.number(s.get(FAN_SPEED));
            if (d.fanMode >= 0) d.sliders[FAN_SPEED_SLIDER] = unit(speed / 100f);
            for (int i = 0; i < BOTH_BRIGHTNESS; i++)
                if (now < heldUntil[i]) d.sliders[i] = held[i];
            if (now < heldUntil[FAN_SPEED_SLIDER]) d.sliders[FAN_SPEED_SLIDER] = held[FAN_SPEED_SLIDER];
            d.sliders[BOTH_BRIGHTNESS] = HudParse.linked(d.sliders[TOP_BRIGHTNESS], d.sliders[BOTTOM_BRIGHTNESS]);
            d.sliders[BOTH_VOLUME] = HudParse.linked(d.sliders[TOP_VOLUME], d.sliders[BOTTOM_VOLUME]);
            for (int i = BOTH_BRIGHTNESS; i <= BOTH_VOLUME; i++)
                if (now < heldUntil[i]) d.sliders[i] = held[i];
        }

        guardHeat(d);
        tiles(d, s, pkg);
        d.tasks = new ArrayList<>(tasks);
        return d;
    }

    /** Without Shizuku nothing read through it stays valid. */
    private void forget() {
        layer = null;
        temps = null;
        lightShowing = null;
        recordingNow = false;
        brightness[0] = brightness[1] = Float.NaN;
        hiddenValues.clear();
        tasks = new ArrayList<>();
        ticks = 0;
    }

    private void readBrightness() {
        if (SystemClock.elapsedRealtime() < brightnessRetryAt) return;
        brightness[0] = brightness[1] = Float.NaN;
        try {
            brightness[0] = OptimizerImpl.displayBrightness(context, Display.DEFAULT_DISPLAY);
            int bottom = secondDisplay();
            if (bottom >= 0) brightness[1] = OptimizerImpl.displayBrightness(context, bottom);
        } catch (Exception e) {
            brightnessRetryAt = SystemClock.elapsedRealtime() + 30_000;
        }
    }

    /** Everything this tick needs from the shell, gathered by a single "sh". */
    private void readShell(DashState d, String pkg, List<String> hidden) {
        if (pkg == null ? lastPkg != null : !pkg.equals(lastPkg)) searchWait = 0;
        lastPkg = pkg;
        if (layer != null && pkg != null && !layer.contains(pkg)) layer = null;
        boolean thermalDue = ticks % THERMAL_TICKS == 0, tasksDue = ticks % TASK_TICKS == 0,
                slowDue = ticks % SLOW_TICKS == 0;
        int pid = context.getSharedPreferences("rec", Context.MODE_PRIVATE).getInt("pid", 0);

        HudParse.Script script = new HudParse.Script();
        if (layer != null) script.add("fps", latency(layer));
        script.add("load", "v=; read v 2>/dev/null < " + KGSL + "gpu_busy_percentage; echo \"$v\"");
        script.add("clock", "v=; read v 2>/dev/null < " + KGSL + "devfreq/cur_freq || read v 2>/dev/null < "
                + KGSL + "gpuclk; echo \"$v\"");
        if (thermalDue) {
            script.add("thermal", "dumpsys thermalservice");
            // Some firmware reports no CPU reading through the service, so read the kernel zones too.
            script.add("zones", "for z in /sys/class/thermal/thermal_zone*; do t=; v=; read t 2>/dev/null < $z/type; "
                    + "case $t in cpu*|gpu*) read v 2>/dev/null < $z/temp; echo \"$t $v\";; esac; done");
        }
        if (slowDue) {
            script.add("light", "getprop " + LIGHT_PROP);
            if (!hidden.isEmpty()) script.add("settings", getCommands(hidden));
        }
        if (tasksDue) script.add("tasks", "am stack list");
        if (pid > 0) script.add("record", "cat /proc/" + pid + "/cmdline 2>/dev/null");

        // Taken before the call, so time the other commands take does not make a layer look idle.
        long now = System.nanoTime();
        Map<String, String> out = script.sections(Shell.run("sh", "-c", script.text()));

        float[] f = out.containsKey("fps") ? HudParse.fps(out.get("fps"), now) : null;
        if (f == null) {
            layer = null;
            // With nothing drawing, searching every layer each tick would only cost battery.
            if (searchWait > 0) searchWait--;
            else {
                f = findLayer(pkg);
                if (f == null) searchWait = SEARCH_WAIT;
            }
        }
        if (f != null) { d.fps = f[0]; d.low = f[1]; }

        d.gpuLoad = HudParse.number(out.get("load"));
        d.gpuMHz = HudParse.number(out.get("clock")) / 1_000_000f;
        if (thermalDue) {
            temps = HudParse.temps(out.getOrDefault("thermal", ""));
            float[] zones = HudParse.zoneTemps(out.getOrDefault("zones", ""));
            for (int i = 0; i < 2; i++) if (!Float.isFinite(temps[i])) temps[i] = zones[i];
        }
        if (temps != null) {
            d.cpuTemp = temps[0];
            d.gpuTemp = temps[1];
            if (!Float.isFinite(d.batteryTemp)) d.batteryTemp = temps[2];
            d.skinTemp = temps[3];
        }
        if (slowDue && out.containsKey("light")) {
            lightShowing = HudParse.property(out.get("light"));
        }
        if (out.containsKey("settings")) {
            String[] v = HudParse.values(out.get("settings"), hidden.size());
            for (int i = 0; i < v.length; i++) hiddenValues.put(hidden.get(i), v[i]);
        }
        if (out.containsKey("tasks")) tasks = readTasks(out.get("tasks"));
        if (pid <= 0) recordingNow = false;
        else if (out.containsKey("record")) {
            recordingNow = out.get("record").contains("screenrecord");
            // A recording that ended by itself is not asked about again.
            android.content.SharedPreferences prefs = context.getSharedPreferences("rec", Context.MODE_PRIVATE);
            if (!recordingNow && prefs.getInt("pid", 0) == pid) prefs.edit().clear().commit();
        }
    }

    private static String latency(String layer) {
        return "dumpsys SurfaceFlinger --latency " + HudParse.quote(layer);
    }

    private static String getCommands(List<String> keys) {
        StringBuilder command = new StringBuilder();
        for (String key : keys) command.append("settings get system ").append(key).append("; ");
        return command.toString();
    }

    private static float unit(float v) {
        return v >= 0 && v <= 1 ? v : Float.NaN;
    }

    private void readSensors(DashState d) {
        Health.Sample s = health.sample();
        d.batteryTemp = s.batteryTempC;
        d.watts = s.watts;
        d.batteryPct = s.batteryPct;
        d.ramPct = s.ramUsedPct;
        d.cpuGHz = s.cpuMHz / 1000f;

        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        context.getSystemService(ActivityManager.class).getMemoryInfo(m);
        if (m.totalMem > 0) d.ramGB = (m.totalMem - m.availMem) / (float) (1L << 30);

        BatteryManager bm = context.getSystemService(BatteryManager.class);
        long uAh = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
        long now = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        if (s.watts < -0.2f && uAh > 0 && now != Long.MIN_VALUE && Math.abs(now) > 20_000)
            d.hoursLeft = uAh / (float) Math.abs(now);
    }

    private void readNetwork(DashState d) {
        long rx = TrafficStats.getTotalRxBytes(), tx = TrafficStats.getTotalTxBytes();
        long now = SystemClock.elapsedRealtime();
        long total = rx < 0 || tx < 0 ? -1 : rx + tx;
        // A long gap (HUD was hidden) would give a meaningless average.
        if (total >= 0 && netBytes >= 0 && total >= netBytes && now > netAt && now - netAt < 10_000)
            d.netKBs = (total - netBytes) / 1.024f / (now - netAt);
        netBytes = total;
        netAt = now;
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        NetworkCapabilities c = cm.getNetworkCapabilities(cm.getActiveNetwork());
        d.wifiConnected = c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
    }

    /** Frames of the busiest layer that is drawing right now; remembered for the next tick. */
    private float[] findLayer(String pkg) {
        String list = Shell.run("dumpsys", "SurfaceFlinger", "--list");
        List<String> names = HudParse.layers(list, pkg, context.getPackageName());
        if (names.isEmpty()) return null;
        HudParse.Script script = new HudParse.Script();
        for (String name : names) script.add(name, latency(name));
        long now = System.nanoTime();
        Map<String, String> out = script.sections(Shell.run("sh", "-c", script.text()));
        float[] best = null;
        for (String name : names) {
            float[] f = HudParse.fps(out.getOrDefault(name, ""), now);
            if (f != null && (best == null || f[0] > best[0])) {
                best = f;
                layer = name;
            }
        }
        return best;
    }

    /** Reads what Android allows into out and returns the keys it does not. */
    private List<String> direct(Map<String, String> out, String... keys) {
        List<String> hidden = new ArrayList<>();
        for (String key : keys) {
            if (!hiddenKeys.contains(key)) {
                try {
                    out.put(key, Settings.System.getString(context.getContentResolver(), key));
                    continue;
                } catch (RuntimeException e) {
                    hiddenKeys.add(key);
                }
            }
            hidden.add(key);
        }
        return hidden;
    }

    /** System settings read in-process; the ones Android hides from apps share one shell call. */
    private Map<String, String> settings(String... keys) {
        Map<String, String> out = new HashMap<>();
        List<String> hidden = direct(out, keys);
        if (!hidden.isEmpty() && Shell.ready()) {
            String[] v = HudParse.values(Shell.run("sh", "-c", getCommands(hidden)), hidden.size());
            for (int i = 0; i < v.length; i++) out.put(hidden.get(i), v[i]);
        }
        return out;
    }

    private String setting(String key) {
        return settings(key).get(key);
    }

    private Display topDisplay() {
        return context.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
    }

    /** The mode the top screen is really in, whatever the settings ask for. */
    private int topHz() {
        Display top = topDisplay();
        return top == null ? -1 : HudParse.nominalHz(top.getMode().getRefreshRate());
    }

    /** The mode near hz at the current resolution, or null. */
    private static Display.Mode modeFor(Display display, int hz) {
        Display.Mode now = display.getMode();
        for (Display.Mode m : display.getSupportedModes())
            if (m.getPhysicalWidth() == now.getPhysicalWidth() && m.getPhysicalHeight() == now.getPhysicalHeight()
                    && HudParse.nominalHz(m.getRefreshRate()) == hz) return m;
        return null;
    }

    private boolean headphones() {
        for (AudioDeviceInfo o : context.getSystemService(AudioManager.class)
                .getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int t = o.getType();
            if (t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                    || t == AudioDeviceInfo.TYPE_USB_HEADSET || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || t == AudioDeviceInfo.TYPE_BLE_HEADSET) return true;
        }
        return false;
    }

    /** The firmware keeps a second bottom-screen level for headphones. phones is its current value. */
    private String bottomVolumeKey(String phones) {
        return HudParse.whole(phones) >= 0 && headphones() ? PHONES_VOL : BOTTOM_VOL;
    }

    private int secondDisplay() {
        for (Display d : context.getSystemService(DisplayManager.class).getDisplays()) {
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY && (d.getFlags() & Display.FLAG_PRIVATE) == 0)
                return d.getDisplayId();
        }
        return -1;
    }

    private String label(String pkg) {
        return labels.computeIfAbsent(pkg, p -> {
            try {
                PackageManager pm = context.getPackageManager();
                return pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString();
            } catch (PackageManager.NameNotFoundException e) {
                return p.substring(p.lastIndexOf('.') + 1);
            }
        });
    }

    /** ThorHalo, Shizuku, launchers and system UI. */
    private Set<String> skippedApps() {
        Set<String> skip = new HashSet<>();
        skip.add(context.getPackageName());
        skip.add("com.android.systemui");
        skip.add("moe.shizuku.privileged.api");
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo r : context.getPackageManager().queryIntentActivities(home, 0)) {
            // Settings registers a fallback home activity; it is not a launcher.
            if (!"com.android.settings".equals(r.activityInfo.packageName)) skip.add(r.activityInfo.packageName);
        }
        return skip;
    }

    /** Running apps in "am stack list" output, without the skipped ones. */
    private static List<HudParse.Stack> appStacks(String list, Set<String> skip) {
        List<HudParse.Stack> out = HudParse.stacks(list);
        out.removeIf(s -> s.home || skip.contains(s.pkg) || s.pkg.contains("launcher"));
        return out;
    }

    private List<DashState.Task> readTasks(String list) {
        if (skipApps == null) skipApps = skippedApps();
        List<DashState.Task> out = new ArrayList<>();
        for (HudParse.Stack s : appStacks(list, skipApps))
            out.add(new DashState.Task(s.id, s.display, s.pkg, label(s.pkg)));
        return out;
    }

    // ---------------------------------------------------------------- tiles

    private void tiles(DashState d, Map<String, String> s, String pkg) {
        int p = d.performanceMode, f = d.fanMode;
        tile(d, "performance", p == 0 ? "Standard Performance" : p == 1 ? "Medium Performance"
                : p == 2 ? "High Performance" : "Performance n/a", p > 0);
        int focus = d.focusMode;
        tile(d, "focus", focus == 0 ? "Auto-lock" : focus == 1 ? "Top screen" : focus == 2 ? "Bottom screen"
                : "Focus n/a", focus == 1 || focus == 2);
        tile(d, "fan", f == 0 ? "Fan Off" : f == 1 ? "Quiet Mode" : f == 4 ? "Smart Mode"
                : f == 5 ? "Sport Mode" : f == 6 ? "Custom Fan" : "Fan n/a", f > 0);
        tile(d, "clean", "Clean Memory", false);
        flag(d, "direct_power", "Direct Power", HudParse.whole(s.get(DIRECT)));
        flag(d, "vibration", "Vibration", HudParse.whole(s.get(VIBRATE)));
        Boolean lights = lightShowing != null ? lightShowing : HudParse.lightsOn(s.get(STICKS));
        flag(d, "stick_led", "Ambient LED", lights == null ? -1 : lights ? 1 : 0);
        flag(d, "landscape", "Force Landscape", HudParse.whole(s.get(LANDSCAPE)));
        flag(d, "dark", "Dark", dark());
        flag(d, "stay_awake", "Stay Awake", HudParse.whole(s.get(AWAKE)));
        flag(d, "wifi", "Wi-Fi", wifi());
        flag(d, "bluetooth", "Bluetooth", bluetooth());
        flag(d, "dnd", "Do Not Disturb", dnd());
        tile(d, "screenshot", "Screenshot", false);
        flag(d, "charge80", "80% Charge Limit", HudParse.whole(s.get(CHARGE80)));
        int pad = d.padStyle;
        tile(d, "controller", pad == 1 ? "Standard Style" : pad == 0 ? "Xbox Style" : pad == 2 ? "Ban On Use"
                : "Controller n/a", pad == 1);
        int trig = HudParse.whole(s.get(TRIGGER));
        tile(d, "trigger", trig == 0 ? "Analog Triggers" : trig == 1 ? "Digital Triggers"
                : trig == 2 ? "Both Triggers" : "Triggers n/a", trig >= 0 && trig != 2);
        flag(d, "mouse", "Mouse Mode", HudParse.whole(s.get(MOUSE)));
        flag(d, "airplane", "Airplane Mode", airplane());
        tile(d, "record", recordingNow ? "Stop recording" : "Record top screen", recordingNow);
        tile(d, "heat", "Heat Guard", heat().getBoolean("on", false));
        tile(d, "lock", "Bottom Touch Lock", false);
        boolean muted = context.getSystemService(AudioManager.class).isMicrophoneMute();
        tile(d, "mic", muted ? "Mic Muted" : "Mic On", !muted);
        tile(d, "cast", "Screen Cast", false);
        flag(d, "keymapper", "Key Mapper", HudParse.whole(s.get(MAPPER)));
        flag(d, "double_home", "Double-tap Home", HudParse.whole(s.get(DOUBLE_HOME)));
        boolean auto = Hud.auto(context, pkg);
        tile(d, "auto", pkg == null ? "Auto-open: no game" : "Auto-open for this game", auto);
    }

    private static void tile(DashState d, String id, String label, boolean on) {
        d.tiles.add(new DashState.Tile(id, label, on));
    }

    private static void flag(DashState d, String id, String label, int value) {
        tile(d, id, value < 0 ? label + " n/a" : label, value > 0);
    }

    // Each is 1 on, 0 off, -1 unknown.

    private int dark() {
        int mode = context.getSystemService(UiModeManager.class).getNightMode();
        return mode == UiModeManager.MODE_NIGHT_YES ? 1 : mode == UiModeManager.MODE_NIGHT_NO ? 0 : -1;
    }

    private int wifi() {
        WifiManager w = context.getSystemService(WifiManager.class);
        return w == null ? -1 : w.isWifiEnabled() ? 1 : 0;
    }

    private int bluetooth() {
        try {
            int v = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BLUETOOTH_ON, -1);
            return v < 0 ? -1 : v > 0 ? 1 : 0;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private int dnd() {
        int filter = context.getSystemService(NotificationManager.class).getCurrentInterruptionFilter();
        return filter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN ? -1
                : filter == NotificationManager.INTERRUPTION_FILTER_ALL ? 0 : 1;
    }

    // ---------------------------------------------------------------- actions

    private void toast(String text) {
        main.post(() -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show());
    }

    private boolean needShell() {
        if (Shell.ready()) return true;
        toast("Finish ThorHalo's setup to allow system control first");
        return false;
    }

    /** Runs an action off the main thread, then refreshes the dashboard. */
    private void act(Runnable action) {
        if (work.isShutdown()) return;
        work.execute(() -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                android.util.Log.w("ThorHalo", "dashboard action failed", e);
                toast("That did not work");
            }
            refresh();
        });
    }

    private void refresh() {
        // The system needs a moment to take a write; a second full read after that.
        if (!poll.isShutdown()) poll.schedule(() -> { ticks = 0; tick(); }, 400, TimeUnit.MILLISECONDS);
    }

    private static void put(String key, String value) {
        Shell.run("settings", "put", "system", key, value);
    }

    /** Writes a setting only if it currently has a readable value, so no unknown key is invented. */
    private boolean change(boolean readable, String key, String value, String name) {
        if (!readable) {
            toast(name + " could not be read on this firmware, so it was left alone");
            return false;
        }
        put(key, value);
        return true;
    }

    private void flip(String key, String name) {
        int v = HudParse.whole(setting(key));
        change(v == 0 || v == 1, key, v == 1 ? "0" : "1", name);
    }

    private void command(String failure, String... argv) {
        try {
            if (OptimizerImpl.shell(context, argv) != 0) toast(failure);
        } catch (Exception e) {
            toast(failure);
        }
    }

    private void switchCommand(int now, String name, String... argv) {
        if (now < 0) toast(name + " state is unknown, so it was left alone");
        else command(name + " could not be changed", argv);
    }

    @Override public void tile(String id) {
        act(() -> {
            if (id.equals("auto")) {
                String pkg = Hud.sessionPackage(context);
                if (pkg == null) toast("Start a game that has a preset in ThorHalo, then tap this");
                else Hud.setAuto(context, pkg, !Hud.auto(context, pkg));
                return;
            }
            if (id.equals("mic")) {
                AudioManager audio = context.getSystemService(AudioManager.class);
                boolean mute = !audio.isMicrophoneMute();
                audio.setMicrophoneMute(mute);
                toast(audio.isMicrophoneMute() == mute ? mute ? "Microphone muted" : "Microphone on"
                        : "The system did not change the microphone");
                return;
            }
            if (id.equals("cast")) {
                try {
                    context.startActivity(new android.content.Intent(Settings.ACTION_CAST_SETTINGS)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            android.app.ActivityOptions.makeBasic()
                                    .setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle());
                } catch (RuntimeException e) {
                    toast("This firmware has no cast screen");
                }
                return;
            }
            if (!needShell()) return;
            switch (id) {
                case "keymapper": flip(MAPPER, "Key Mapper"); break;
                case "double_home": flip(DOUBLE_HOME, "Double-tap Home"); break;
                case "performance":
                    setPerformance(HudParse.nextPerformance(HudParse.whole(setting(PERF))));
                    break;
                case "focus": {
                    int v = HudParse.whole(setting(FOCUS));
                    setFocus(v == 0 ? 1 : v == 1 ? 2 : 0);
                    break;
                }
                case "fan": {
                    int v = HudParse.whole(setting(FAN));
                    change(v >= 0, FAN, String.valueOf(HudParse.nextFan(v)), "Fan mode");
                    break;
                }
                case "clean":
                    try {
                        boolean ok = OptimizerImpl.shell(context, "am", "kill-all") == 0;
                        toast(ok ? "Background apps cleared" : "Could not clear background apps");
                    } catch (Exception e) {
                        toast("Could not clear background apps");
                    }
                    break;
                case "direct_power": directPower(); break;
                case "vibration": flip(VIBRATE, "Vibration"); break;
                case "landscape": flip(LANDSCAPE, "Force Landscape"); break;
                case "stay_awake": flip(AWAKE, "Stay Awake"); break;
                case "stick_led": ambientLed(); break;
                case "dark":
                    switchCommand(dark(), "Dark mode", "cmd", "uimode", "night", dark() == 1 ? "no" : "yes");
                    break;
                case "wifi":
                    switchCommand(wifi(), "Wi-Fi", "cmd", "wifi", "set-wifi-enabled",
                            wifi() == 1 ? "disabled" : "enabled");
                    break;
                case "bluetooth":
                    switchCommand(bluetooth(), "Bluetooth", "cmd", "bluetooth_manager",
                            bluetooth() == 1 ? "disable" : "enable");
                    break;
                case "dnd":
                    switchCommand(dnd(), "Do Not Disturb", "cmd", "notification", "set_dnd",
                            dnd() == 1 ? "off" : "priority");
                    break;
                case "screenshot": screenshot(); break;
                case "charge80": flip(CHARGE80, "80% charge limit"); break;
                case "mouse": flip(MOUSE, "Mouse mode"); break;
                case "controller":
                    // A tap never selects 2, which switches the built-in gamepad off.
                    setPadStyle(padStyle(settings(ABXY, PAD)) == 0 ? 1 : 0);
                    break;
                case "trigger": {
                    int v = HudParse.whole(setting(TRIGGER));
                    change(v >= 0, TRIGGER, String.valueOf((v + 1) % 3), "Trigger mode");
                    break;
                }
                case "airplane":
                    switchCommand(airplane(), "Airplane mode", "cmd", "connectivity", "airplane-mode",
                            airplane() == 1 ? "disable" : "enable");
                    break;
                case "record": record(); break;
                case "heat": {
                    boolean on = !heat().getBoolean("on", false);
                    heat().edit().putBoolean("on", on).commit();
                    if (!on) coolDownDone();
                    toast(on ? "Heat Guard on while this dashboard is open" : "Heat Guard off");
                    break;
                }
                default: break;
            }
        });
    }

    private int airplane() {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, -1);
    }

    private android.content.SharedPreferences heat() {
        return context.getSharedPreferences("heat", Context.MODE_PRIVATE);
    }

    /** Sports fan while the CPU is hot; the earlier fan mode comes back once it has cooled. */
    private void guardHeat(DashState d) {
        if (!running || !d.shizuku || !heat().getBoolean("on", false)) return;
        int saved = heat().getInt("fan", -1);
        int step = HudParse.heatStep(d.cpuTemp, d.fanMode, saved);
        if (step == 1) {
            heat().edit().putInt("fan", d.fanMode).commit();
            put(FAN, "5");
            d.fanMode = 5;
            ticks = 0; // read everything again next time
        } else if (step == -1) {
            coolDownDone();
            d.fanMode = saved;
            ticks = 0;
        }
    }

    private void coolDownDone() {
        int saved = heat().getInt("fan", -1);
        if (saved < 0 || !Shell.ready()) return;
        put(FAN, String.valueOf(saved));
        heat().edit().remove("fan").commit();
    }

    private boolean recording() {
        int pid = context.getSharedPreferences("rec", Context.MODE_PRIVATE).getInt("pid", 0);
        return pid > 0 && Shell.ready()
                && Shell.run("sh", "-c", "cat /proc/" + pid + "/cmdline 2>/dev/null").contains("screenrecord");
    }

    private void record() {
        android.content.SharedPreferences prefs = context.getSharedPreferences("rec", Context.MODE_PRIVATE);
        if (recording()) {
            Shell.run("kill", "-2", String.valueOf(prefs.getInt("pid", 0)));
            prefs.edit().clear().commit();
            toast("Recording saved to Movies");
            return;
        }
        String path = "/sdcard/Movies/ThorHalo_"
                + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        String out = Shell.run("sh", "-c", "mkdir -p /sdcard/Movies; screenrecord --bit-rate 12000000 "
                + "--time-limit 180 " + path + " >/dev/null 2>&1 & echo $!").trim();
        if (!out.matches("\\d+")) {
            toast("Recording could not start");
            return;
        }
        prefs.edit().putInt("pid", Integer.parseInt(out)).commit();
        toast("Recording, no sound, stops by itself after 3 minutes");
    }

    private void screenshot() {
        String dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).getPath();
        String path = dir + "/ThorHalo_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".png";
        try {
            if (OptimizerImpl.shell(context, "screencap", "-p", path) != 0) {
                toast("Screenshot failed");
                return;
            }
        } catch (Exception e) {
            toast("Screenshot failed");
            return;
        }
        MediaScannerConnection.scanFile(context, new String[]{path}, null, null);
        toast("Screenshot saved to Pictures");
    }

    @Override public void choose(String id, int value) {
        if (id.equals("fan") ? !HudParse.isFanMode(value) : value < 0 || value > 2) return;
        act(() -> {
            if (!needShell()) return;
            switch (id) {
                case "performance": setPerformance(value); break;
                case "controller": setPadStyle(value); break;
                case "focus": setFocus(value); break;
                case "fan": setFan(value); break;
                default: break;
            }
        });
    }

    private void setPerformance(int mode) {
        if (!change(HudParse.whole(setting(PERF)) >= 0, PERF, String.valueOf(mode), "Performance mode")) return;
        // High performance should not run with the fan off; 4 is smart mode.
        if (mode == 2 && HudParse.whole(setting(FAN)) == 0) put(FAN, "4");
    }

    private void setFan(int mode) {
        if (mode == 0 && HudParse.whole(setting(PERF)) == 2) {
            toast("High performance needs the fan. Lower the performance mode first");
            return;
        }
        // A fan picked by hand replaces whatever Heat Guard meant to restore.
        if (change(HudParse.whole(setting(FAN)) >= 0, FAN, String.valueOf(mode), "Fan mode"))
            heat().edit().remove("fan").commit();
    }

    private void setFocus(int mode) {
        // With one screen off the system holds focus on the other one.
        int screens = HudParse.whole(setting(SCREEN));
        if (screens == 1 || screens == 2) {
            toast("Turn both screens on to change the focus lock");
            return;
        }
        change(HudParse.whole(setting(FOCUS)) >= 0, FOCUS, String.valueOf(mode), "Focus lock");
    }

    /** The key the Thor's firmware acts on, else the older style key. */
    private static int padStyle(Map<String, String> s) {
        int v = HudParse.whole(s.get(ABXY));
        return v >= 0 ? v : HudParse.whole(s.get(PAD));
    }

    /** 0 Xbox, 1 Standard, 2 off. Only the keys that can be read are written. */
    private void setPadStyle(int style) {
        Map<String, String> s = settings(ABXY, PAD, FLIP, NO_LAYOUT);
        if (padStyle(s) < 0) {
            toast("Handle style could not be read on this firmware, so it was left alone");
            return;
        }
        putReadable(s, NO_LAYOUT, style == 2 ? "1" : "0");
        putReadable(s, FLIP, style == 0 ? "1" : "0");
        putReadable(s, ABXY, String.valueOf(style));
        putReadable(s, PAD, String.valueOf(style));
    }

    private static void putReadable(Map<String, String> s, String key, String value) {
        if (HudParse.whole(s.get(key)) >= 0) put(key, value);
    }

    /** Bypass charging. While it is on, a 5 V charging limit is raised to 9 V, then put back. */
    private void directPower() {
        int v = HudParse.whole(setting(DIRECT));
        if (!change(v == 0 || v == 1, DIRECT, v == 1 ? "0" : "1", "Direct Power")) return;
        android.content.SharedPreferences prefs = context.getSharedPreferences("power", Context.MODE_PRIVATE);
        int limit = HudParse.whole(setting(POWER_LIMIT));
        if (v == 0) {
            if (limit == 1) {
                prefs.edit().putBoolean("restore5v", true).commit();
                put(POWER_LIMIT, "0");
            }
        } else if (prefs.getBoolean("restore5v", false)) {
            // A limit changed by hand in the meantime is kept.
            if (limit == 0) put(POWER_LIMIT, "1");
            prefs.edit().remove("restore5v").commit();
        }
    }

    /** The light service listens for a broadcast; the setting keeps the choice. */
    private void ambientLed() {
        String saved = setting(STICKS);
        Boolean showing = HudParse.property(Shell.run("getprop", LIGHT_PROP));
        if (showing == null) showing = HudParse.lightsOn(saved);
        if (showing == null) {
            toast("Ambient LED could not be read on this firmware, so it was left alone");
            return;
        }
        boolean next = !showing;
        if (HudParse.lightsOn(saved) != null) put(STICKS, HudParse.setLights(saved, next));
        command("Ambient LED could not be changed",
                "am", "broadcast", "-a", LIGHT_ACTION, "--ez", "isShow", String.valueOf(next));
    }

    @Override public void toggleHz() {
        act(() -> {
            if (!needShell()) return;
            Display top = topDisplay();
            int next = topHz() >= 90 ? 60 : 120;
            Display.Mode target = top == null ? null : modeFor(top, next);
            if (target == null) {
                toast(next + " Hz is not available");
                return;
            }
            // Thor firmware can deadlock if these are written in the middle of the tap's window changes.
            SystemClock.sleep(220);
            android.content.SharedPreferences prefs = context.getSharedPreferences("display", Context.MODE_PRIVATE);
            if (prefs.getBoolean("forced", false)) {
                command("The earlier display mode could not be cleared",
                        "cmd", "display", "clear-user-preferred-display-mode", "0");
                prefs.edit().remove("forced").commit();
            }
            String log = "asked " + next + ", was " + topHz();
            // Order keeps min <= peak at every step.
            String rate = next + ".0";
            if (next == 60) put(MIN, rate);
            put(PEAK, rate);
            if (next == 120) put(MIN, rate);
            boolean bySettings = reaches(next);
            log += ", settings read " + setting(MIN) + "/" + setting(PEAK) + (bySettings ? ", settings worked" : ", settings did nothing");
            prefs.edit().putString("log", log).commit();
            if (!bySettings) {
                // The settings alone did not move the panel, so ask the display service for the mode.
                try {
                    if (OptimizerImpl.shell(context, "cmd", "display", "set-user-preferred-display-mode",
                            String.valueOf(target.getPhysicalWidth()), String.valueOf(target.getPhysicalHeight()),
                            String.valueOf(target.getRefreshRate()), "0") == 0)
                        prefs.edit().putBoolean("forced", true).commit();
                } catch (Exception e) {
                    android.util.Log.w("ThorHalo", "display mode command failed", e);
                }
                boolean byCommand = reaches(next);
                prefs.edit().putString("log", log + (byCommand ? ", command worked" : ", command did nothing")).commit();
                if (!byCommand) {
                    toast("Top screen is still at " + topHz() + " Hz. The game or firmware is holding it");
                    return;
                }
            }
            toast("Top screen is now at " + next + " Hz");
        });
    }

    /** Waits up to 1.5 s for the top screen's active mode to become hz. */
    private boolean reaches(int hz) {
        for (int i = 0; i < 15; i++) {
            if (topHz() == hz) return true;
            SystemClock.sleep(100);
        }
        return topHz() == hz;
    }

    @Override public void slider(int which, float value, boolean done) {
        if (which < 0 || which >= pending.length || !Float.isFinite(value) || work.isShutdown()) return;
        float v = Math.max(0, Math.min(1, value));
        // These two start a shell process per write, so they wait for the finger to lift.
        if (!done && (which == STICK_LED || which == BOTTOM_VOLUME || which == FAN_SPEED_SLIDER)) return;
        synchronized (pending) {
            released[which] = done;
            boolean queued = Float.isFinite(pending[which]);
            pending[which] = v;
            if (queued && !done) return;
        }
        work.execute(() -> {
            float latest;
            boolean last;
            synchronized (pending) {
                last = released[which]; // an earlier queued write may be the one that picks up the release
                latest = pending[which];
                pending[which] = Float.NaN;
            }
            if (!Float.isFinite(latest)) return;
            try {
                if (write(which, latest, last)) synchronized (pending) {
                    hold(which, latest);
                    if (which == BOTH_BRIGHTNESS) {
                        hold(TOP_BRIGHTNESS, latest);
                        hold(BOTTOM_BRIGHTNESS, latest);
                    } else if (which == BOTH_VOLUME) {
                        hold(TOP_VOLUME, latest);
                        if (last) hold(BOTTOM_VOLUME, latest);
                    } else if (which == TOP_BRIGHTNESS || which == BOTTOM_BRIGHTNESS) {
                        heldUntil[BOTH_BRIGHTNESS] = 0;
                    } else if (which == TOP_VOLUME || which == BOTTOM_VOLUME) {
                        heldUntil[BOTH_VOLUME] = 0;
                    }
                }
            } catch (Exception e) {
                if (last) toast("That slider did not work on this firmware");
            }
            if (last) refresh();
        });
    }

    /** Shows the dragged value while the system catches up. Call with pending locked. */
    private void hold(int which, float value) {
        held[which] = value;
        heldUntil[which] = SystemClock.elapsedRealtime() + 1500;
    }

    private boolean write(int which, float v, boolean done) throws Exception {
        if (which == TOP_VOLUME || which == BOTH_VOLUME) {
            AudioManager audio = context.getSystemService(AudioManager.class);
            audio.setStreamVolume(AudioManager.STREAM_MUSIC,
                    Math.round(v * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), 0);
            // The bottom level starts a shell process, so it waits for the finger to lift.
            if (which == BOTH_VOLUME && done && needShell()) setBottomVolume(v);
            return true;
        }
        if (!Shell.ready()) {
            if (done) needShell();
            return false;
        }
        switch (which) {
            case TOP_BRIGHTNESS:
                setTopBrightness(v);
                return true;
            case BOTTOM_BRIGHTNESS:
                return setBottomBrightness(v);
            case BOTH_BRIGHTNESS:
                setTopBrightness(v);
                setBottomBrightness(v);
                return true;
            case STICK_LED:
                return change(Float.isFinite(HudParse.number(setting(LED))), LED, String.valueOf(v), "Stick LED level");
            case FAN_SPEED_SLIDER:
                return setFanSpeed(v);
            default:
                return setBottomVolume(v);
        }
    }

    /** Custom fan: mode 6 plus a duty of 35 to 100 percent. */
    private boolean setFanSpeed(float v) {
        int speed = Math.max(35, Math.min(100, Math.round(v * 100)));
        if (HudParse.whole(setting(FAN)) < 0) {
            toast("Fan mode could not be read on this firmware, so it was left alone");
            return false;
        }
        put(FAN_SPEED, String.valueOf(speed));
        if (HudParse.whole(setting(FAN_SPEED_ALT)) >= 0) put(FAN_SPEED_ALT, String.valueOf(speed));
        heat().edit().remove("fan").commit();
        put(FAN, "6");
        return true;
    }

    private static void setTopBrightness(float v) {
        Shell.run("cmd", "display", "set-brightness", String.valueOf(v));
    }

    private boolean setBottomBrightness(float v) throws Exception {
        int bottom = secondDisplay();
        if (bottom < 0) return false;
        OptimizerImpl.setDisplayBrightness(context, bottom, v);
        return true;
    }

    private boolean setBottomVolume(float v) {
        String key = bottomVolumeKey(setting(PHONES_VOL));
        return change(HudParse.whole(setting(key)) >= 0, key, String.valueOf(Math.round(v * VOLUME_STEPS)),
                "Bottom volume");
    }

    @Override public void screenMode(int mode) {
        if (mode < 0 || mode > 2) return;
        act(() -> {
            if (mode != 0) Dashboard.allowOverlay(context);
            if (!Screens.set(context, mode))
                toast("Allow ThorHalo to draw over other apps, then try again");
        });
    }

    @Override public void swapScreens() {
        act(() -> {
            int bottom = secondDisplay();
            if (!needShell() || bottom < 0) return;
            HudParse.Stack up = null, down = null;
            for (HudParse.Stack s : appStacks(Shell.run("am", "stack", "list"), skippedApps())) {
                if (!s.visible) continue;
                if (s.display == Display.DEFAULT_DISPLAY && up == null) up = s;
                if (s.display == bottom && down == null) down = s;
            }
            if (up == null && down == null) toast("No app to swap");
            if (up != null) move(up.id, bottom);
            if (down != null) move(down.id, Display.DEFAULT_DISPLAY);
        });
    }

    private void move(int rootTask, int display) {
        command("Could not move that app", "am", "display", "move-stack",
                String.valueOf(rootTask), String.valueOf(display));
    }

    @Override public void closeTask(DashState.Task task) {
        act(() -> {
            if (needShell()) command("Could not close " + task.label, "am", "force-stop", task.pkg);
        });
    }

    @Override public void moveTask(DashState.Task task) {
        act(() -> {
            if (!needShell()) return;
            int target = task.display == Display.DEFAULT_DISPLAY ? secondDisplay() : Display.DEFAULT_DISPLAY;
            if (target < 0) toast("No second screen found");
            else move(task.id, target);
        });
    }

    @Override public void preset(String presetId) {
        if ("rest".equals(presetId)) {
            context.startActivity(new android.content.Intent(context, com.antonio.thorhalo.ui.RestActivity.class)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        act(() -> {
            if (optimizer.access() != Optimizer.Access.READY) {
                if (needShell()) toast("Presets are not ready yet, try again");
                return;
            }
            List<Optimizer.Change> changes = presetId == null ? optimizer.revertAll()
                    : optimizer.apply(presetId, Hud.sessionPackage(context));
            String name = presetId == null ? "Original settings" : presetId.equals("cool") ? "Cool"
                    : presetId.equals("balanced") ? "Balanced" : presetId.equals("max_120") ? "Max" : presetId;
            toast(Optimizer.summary(name, changes, presetId == null ? "restored" : "applied"));
        });
    }

    @Override public void close() {
        main.post(closer);
    }
}
