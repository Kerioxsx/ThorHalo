package com.antonio.thorhalo.ui;

import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.WindowManager;
import com.antonio.thorhalo.hud.Controls;
import com.antonio.thorhalo.hud.DashActions;
import com.antonio.thorhalo.hud.DashState;
import com.antonio.thorhalo.hud.Hud;
import com.antonio.thorhalo.hud.Shell;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The second-screen dashboard. It is an overlay window that never takes focus, so the gamepad stays
 * with the game. StatsActivity is only used while the overlay permission cannot be had.
 */
public final class Dashboard {
    private static final String TAG = "ThorHaloDash";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** One thread, so presses are handled in the order they arrive. */
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    /** The overlay on screen, including while it slides out. Changed on the main thread only. */
    private static volatile Window window;

    /** The AYN button: opens on the second screen, or closes. */
    public static void toggle(Context c) {
        try {
            Display d = second(c);
            if (d != null) request(c, d.getDisplayId(), true, false);
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not toggle", e);
        }
    }

    /** Auto-open for a game; it closes again when that game's session ends. */
    public static void openForGame(Context c) {
        Display d = second(c);
        if (d != null) request(c, d.getDisplayId(), false, true);
    }

    /** Opened from inside the app, on the screen the app is not using. */
    static void open(Context c, int display) {
        request(c, display, false, false);
    }

    /** Grants "display over other apps" through Shizuku if needed. Blocks: background thread only. */
    public static boolean allowOverlay(Context c) {
        if (Settings.canDrawOverlays(c)) return true;
        if (!Shell.ready()) return false;
        Shell.run("appops", "set", c.getPackageName(), "SYSTEM_ALERT_WINDOW", "allow");
        // The grant can take a moment to be visible to this process.
        for (int i = 0; i < 10 && !Settings.canDrawOverlays(c); i++) SystemClock.sleep(50);
        return Settings.canDrawOverlays(c);
    }

    private static Display second(Context c) {
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays()) {
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY && (d.getFlags() & Display.FLAG_PRIVATE) == 0)
                return d;
        }
        return null;
    }

    private static void request(Context c, int display, boolean toggle, boolean auto) {
        WORK.execute(() -> {
            boolean overlay;
            try {
                overlay = allowOverlay(c);
            } catch (RuntimeException e) {
                Log.w(TAG, "Overlay permission check failed", e);
                overlay = false;
            }
            boolean allowed = overlay;
            if (allowed && window == null) warm(c, display);
            MAIN.post(() -> {
                try {
                    if (toggle && window != null && !window.leaving) {
                        window.close();
                    } else if (allowed && toggle && StatsActivity.dismiss()) {
                        // The fallback was open from before the permission existed.
                        return;
                    } else if (!allowed || !show(c.getApplicationContext(), display, auto)) {
                        fallback(c, display, toggle, auto);
                    }
                } catch (RuntimeException e) {
                    Log.w(TAG, "Dashboard failed", e);
                }
            });
        });
    }

    /** Loads the theme's pictures and fonts here, off the main thread, so the slide in starts smoothly. */
    private static void warm(Context c, int display) {
        Display d = c.getSystemService(DisplayManager.class).getDisplay(display);
        if (d == null) return;
        android.graphics.Point size = new android.graphics.Point();
        d.getRealSize(size);
        try {
            DashView.warm(c, size.x, size.y);
        } catch (RuntimeException | OutOfMemoryError e) {
            Log.w(TAG, "Could not prepare the theme", e);
        }
    }

    /** Main thread. False if the system would not take the window. */
    private static boolean show(Context app, int display, boolean auto) {
        if (window != null && window.display == display) {
            window.auto = auto;
            if (window.leaving) window.enter();
            return true;
        }
        if (window != null) window.remove();
        Display d = app.getSystemService(DisplayManager.class).getDisplay(display);
        if (d == null) return false;
        try {
            window = new Window(app, d, auto);
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Overlay refused", e);
            return false;
        }
    }

    private static void fallback(Context c, int display, boolean toggle, boolean auto) {
        if (c instanceof MainActivity) {
            try {
                c.startActivity(new Intent(c, StatsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle());
            } catch (RuntimeException e) {
                Log.w(TAG, "The second screen refused the window", e);
            }
            return;
        }
        String extra = auto ? "auto" : "toggle";
        String component = c.getPackageName() + "/.ui.StatsActivity";
        WORK.execute(() -> Shell.run("am", "start", "--display", String.valueOf(display), "-f", "0x10000000",
                "--ez", extra, String.valueOf(auto || toggle), "-n", component));
    }

    private static final class Window {
        final int display;
        boolean auto, leaving;
        private boolean removed, polling;
        private final Context context;
        private final WindowManager manager;
        private final Controls controls;
        private final DashView view;
        private final Runnable remove = this::remove;

        private final BroadcastReceiver screen = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                poll(!Intent.ACTION_SCREEN_OFF.equals(i.getAction()) && lit());
            }
        };

        private final DisplayManager.DisplayListener displays = new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int id) { }
            @Override public void onDisplayRemoved(int id) { if (id == display) remove(); }
            @Override public void onDisplayChanged(int id) { if (id == display) poll(lit()); }
        };

        /** Kept in a field: SharedPreferences only holds its listeners weakly. */
        private final SharedPreferences.OnSharedPreferenceChangeListener session = (p, key) -> endIfOver();

        Window(Context app, Display d, boolean auto) {
            this.display = d.getDisplayId();
            this.auto = auto;
            context = app.createDisplayContext(d)
                    .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
            manager = context.getSystemService(WindowManager.class);
            Core core = Core.get(app);
            controls = new Controls(context, core.health, core.tune, SystemClock.elapsedRealtime(),
                    this::set, this::close);
            view = new DashView(context, actions());

            WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT);
            p.setTitle("ThorHalo dashboard");
            p.windowAnimations = 0; // DashView does the slide itself.
            p.setFitInsetsTypes(0);
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            view.prepareIntro();
            manager.addView(view, p);

            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            app.registerReceiver(screen, filter);
            app.getSystemService(DisplayManager.class).registerDisplayListener(displays, MAIN);
            app.getSharedPreferences("auto_session", Context.MODE_PRIVATE)
                    .registerOnSharedPreferenceChangeListener(session);
            poll(lit());
            view.postOnAnimation(() -> { if (!leaving && !removed) view.playIntro(); });
        }

        private boolean lit() {
            Display d = context.getSystemService(DisplayManager.class).getDisplay(display);
            return d != null && d.getState() != Display.STATE_OFF
                    && context.getSystemService(PowerManager.class).isInteractive();
        }

        private void poll(boolean on) {
            if (removed || on == polling) return;
            polling = on;
            if (on) controls.start();
            else controls.stop();
        }

        private void set(DashState state) {
            if (removed) return;
            endIfOver();
            view.set(state);
        }

        private void endIfOver() {
            if (auto && !removed && Hud.sessionPackage(context) == null) close();
        }

        void enter() {
            leaving = false;
            MAIN.removeCallbacks(remove);
            view.playIntro();
        }

        void close() {
            if (removed || leaving) return;
            leaving = true;
            view.playOutro(remove);
            // Frames may not run with the screen off, so do not rely on the animation alone.
            MAIN.postDelayed(remove, 600);
        }

        void remove() {
            if (removed) return;
            removed = true;
            MAIN.removeCallbacks(remove);
            Context app = context.getApplicationContext();
            app.unregisterReceiver(screen);
            app.getSystemService(DisplayManager.class).unregisterDisplayListener(displays);
            app.getSharedPreferences("auto_session", Context.MODE_PRIVATE)
                    .unregisterOnSharedPreferenceChangeListener(session);
            try {
                manager.removeViewImmediate(view);
            } catch (RuntimeException e) {
                Log.w(TAG, "Window already gone", e);
            }
            controls.destroy();
            if (window == this) window = null;
        }

        /** The controls, plus getting out of the way of anything that opens on this screen. */
        private DashActions actions() {
            return new DashActions() {
                @Override public void tile(String id) { controls.tile(id); }
                @Override public void toggleHz() { controls.toggleHz(); }
                @Override public void choose(String id, int value) { controls.choose(id, value); }
                @Override public void slider(int which, float value, boolean done) {
                    controls.slider(which, value, done);
                }
                @Override public void screenMode(int mode) { controls.screenMode(mode); }
                @Override public void swapScreens() {
                    controls.swapScreens();
                    if (Shell.ready()) Window.this.close();
                }
                @Override public void closeTask(DashState.Task task) { controls.closeTask(task); }
                @Override public void moveTask(DashState.Task task) {
                    controls.moveTask(task);
                    if (Shell.ready() && task.display != display) Window.this.close();
                }
                @Override public void preset(String id) {
                    if (!"rest".equals(id)) {
                        controls.preset(id);
                        return;
                    }
                    context.startActivity(new Intent(context, RestActivity.class)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle());
                    Window.this.close();
                }
                @Override public void close() { Window.this.close(); }
            };
        }
    }
}
