package com.antonio.thorhalo.hud;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Turns one screen off. AYN's setting alone changes nothing without its assistant, so the screen is
 * also covered in black at minimum brightness. A double tap on the cover always wakes it, and the
 * cover goes with the process, so a screen cannot stay dark for good.
 */
public final class Screens {
    private static final String TAG = "ThorHaloScreens", KEY = "dual_screen_display_mode",
            TOUCH = "sys.temp.disabled.touch", PREFS = "screens";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static View cover;
    private static WindowManager manager;
    private static int mode;

    /** 0 both on, 1 top only, 2 bottom only: the mode ThorHalo itself applied. */
    public static int mode() { return mode; }

    /** Any thread. Returns false if the screen cannot be covered, and then nothing is changed. */
    public static boolean set(Context c, int next) {
        Context app = c.getApplicationContext();
        if (next != 0 && !Settings.canDrawOverlays(app)) return false;
        if (next != 0 && second(app) == null) return false;
        MAIN.post(() -> apply(app, next));
        return true;
    }

    /** Puts both screens back if an earlier run of the app ended with one off. */
    public static void recover(Context c) {
        Context app = c.getApplicationContext();
        if (cover == null && app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("off", false))
            set(app, 0);
    }

    private static Display second(Context c) {
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays()) {
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY && (d.getFlags() & Display.FLAG_PRIVATE) == 0)
                return d;
        }
        return null;
    }

    private static void apply(Context app, int next) {
        remove();
        mode = 0;
        if (next != 0) {
            Display target = next == 1 ? second(app)
                    : app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            try {
                Context window = app.createDisplayContext(target)
                        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
                WindowManager m = window.getSystemService(WindowManager.class);
                Cover v = new Cover(window, () -> set(app, 0));
                WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.OPAQUE);
                p.setTitle("ThorHalo screen off");
                p.setFitInsetsTypes(0);
                p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                p.screenBrightness = 0f;
                m.addView(v, p);
                cover = v;
                manager = m;
                mode = next;
            } catch (RuntimeException e) {
                Log.w(TAG, "Could not cover the screen", e);
            }
        }
        int applied = mode;
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("off", applied != 0).apply();
        new Thread(() -> {
            if (!Shell.ready()) return;
            // Written only where the firmware already has the key.
            if (HudParse.whole(Shell.run("settings", "get", "system", KEY).trim()) >= 0)
                Shell.run("settings", "put", "system", KEY, String.valueOf(applied));
            // Refused for Shizuku on some firmware; the cover takes the touches either way.
            Shell.run("setprop", TOUCH, applied == 1 ? "0,1" : applied == 2 ? "1,0" : "0,0");
        }, "halo-screens").start();
    }

    private static void remove() {
        if (cover == null) return;
        try {
            manager.removeViewImmediate(cover);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cover already gone", e);
        }
        cover = null;
        manager = null;
    }

    /** Black, with a hint that fades so nothing burns in. */
    static final class Cover extends View {
        private final Runnable wake;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean hint = true;
        private long lastTap;

        Cover(Context c, Runnable wake) {
            super(c);
            this.wake = wake;
            setContentDescription("Screen off. Double tap to turn it on.");
            postDelayed(() -> { hint = false; invalidate(); }, 2500);
        }

        @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK);
            if (!hint) return;
            paint.setColor(0xFF77757A);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(getHeight() / 24f);
            c.drawText("Double tap to wake", getWidth() / 2f, getHeight() / 2f, paint);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
            long now = SystemClock.uptimeMillis();
            if (now - lastTap < 400) wake.run();
            lastTap = now;
            return true;
        }
    }
}
