package com.antonio.thorhalo.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import com.antonio.thorhalo.hud.Controls;
import com.antonio.thorhalo.hud.DashState;
import com.antonio.thorhalo.hud.Hud;

/**
 * Fallback for {@link Dashboard} while the overlay permission is missing. It must stay focusable:
 * a focused activity without a focused window makes gamepad input time out as "not responding".
 */
public class StatsActivity extends Activity {
    private static StatsActivity shown;

    private Controls controls;
    private DashView view;
    private boolean opened, visible, leaving;
    private long started;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        opened = getIntent().getBooleanExtra("auto", false);
        // Survives the restart that a dark-mode switch causes.
        started = state == null ? SystemClock.elapsedRealtime()
                : state.getLong("started", SystemClock.elapsedRealtime());
        Core core = Core.get(this);
        controls = new Controls(this, core.health, core.tune, started, this::show, this::finish);
        view = new DashView(this, controls);
        setContentView(view);
        immerse();
    }

    /** Closes a fallback that is on screen. */
    static boolean dismiss() {
        if (shown == null) return false;
        shown.finish();
        return true;
    }

    private void show(DashState s) {
        if (opened && Hud.sessionPackage(this) == null) {
            finish();
            return;
        }
        view.set(s);
    }

    private void immerse() {
        getWindow().setDecorFitsSystemWindows(false);
        WindowInsetsController c = getWindow().getDecorView().getWindowInsetsController();
        if (c == null) return;
        c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(WindowInsets.Type.systemBars());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        // A second press of the AYN button closes the dashboard.
        if (intent.getBooleanExtra("toggle", false) && visible) {
            finish();
            return;
        }
        opened = intent.getBooleanExtra("auto", false);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("started", started);
    }

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        shown = this;
        immerse();
        controls.start();
        leaving = false;
        view.playIntro();
    }

    /** Plays the dashboard out before closing. */
    @Override public void finish() {
        if (leaving) return;
        if (view == null || !visible) {
            super.finish();
            return;
        }
        leaving = true;
        view.playOutro(() -> {
            super.finish();
            overridePendingTransition(0, 0);
        });
    }

    @Override protected void onStop() {
        visible = false;
        if (shown == this) shown = null;
        controls.stop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        controls.destroy();
        super.onDestroy();
    }
}
