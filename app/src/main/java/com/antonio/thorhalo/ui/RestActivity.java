package com.antonio.thorhalo.ui;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.core.Health;
import com.antonio.thorhalo.hud.Shell;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A break for a hot Thor: standard performance, fan on Sports, dim screen and a countdown.
 * The previous performance and fan modes are saved first and put back when rest ends.
 */
public class RestActivity extends Activity {
    private static final long LENGTH_MS = 10 * 60_000L;
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView timer, temp, note;
    private long endsAt;

    @Override protected void onCreate(Bundle state) {
        Ui.load(this);
        setTheme(Ui.LIGHT ? com.antonio.thorhalo.R.style.Halo_Light : com.antonio.thorhalo.R.style.Halo);
        super.onCreate(state);
        WindowManager.LayoutParams w = getWindow().getAttributes();
        w.screenBrightness = 0.02f;
        getWindow().setAttributes(w);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = Ui.column(this);
        root.setBackground(new Backdrop());
        root.setGravity(Gravity.CENTER);
        int p = Ui.dp(this, 16);
        root.setPadding(p, p, p, p);
        LinearLayout card = Ui.card(this);
        card.setGravity(Gravity.CENTER);
        TextView title = Ui.text(this, "\u2726  Rest, little angel", 28, Ui.PAPER);
        title.setTypeface(Ui.display(this), android.graphics.Typeface.BOLD);
        timer = Ui.text(this, "", 52, Ui.PAPER);
        timer.setTypeface(Ui.display(this), android.graphics.Typeface.BOLD);
        temp = Ui.body(this, "");
        note = Ui.note(this, "");
        for (TextView t : new TextView[]{title, timer, temp, note}) {
            t.setGravity(Gravity.CENTER);
            card.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        LinearLayout buttons = new LinearLayout(this);
        buttons.setPadding(0, Ui.dp(this, 10), 0, 0);
        buttons.setClipChildren(false);
        buttons.addView(Ui.button(this, "Wake up", "wake", v -> finish()), new LinearLayout.LayoutParams(0, -1, 1));
        buttons.addView(Ui.button(this, "Sleep now (screens off)", "sleep", v -> sleep()),
                new LinearLayout.LayoutParams(0, -1, 1));
        card.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
        int wide = getResources().getConfiguration().screenWidthDp - 32;
        root.addView(card, new LinearLayout.LayoutParams(Ui.dp(this, Math.min(520, wide)), -2));
        setContentView(root);
        Ui.window(this);

        endsAt = System.currentTimeMillis() + LENGTH_MS;
    }

    private SharedPreferences saved() { return getSharedPreferences("rest", MODE_PRIVATE); }

    private static String get(String key) {
        return Shell.run("settings", "get", "system", key).trim();
    }

    private static void put(String key, String value) {
        Shell.run("settings", "put", "system", key, value);
    }

    private void begin() {
        WORK.execute(() -> {
            if (!Shell.ready()) {
                main.post(() -> note.setText("Without Shizuku only the screen is dimmed. "
                        + "Close your game to let the Thor cool."));
                return;
            }
            // Keep the first saved values if an earlier rest was interrupted.
            if (!saved().contains("performance_mode")) {
                SharedPreferences.Editor e = saved().edit();
                e.putString("performance_mode", get("performance_mode"));
                e.putString("fan_mode", get("fan_mode"));
                e.commit();
            }
            put("performance_mode", "0");
            put("fan_mode", "5");
            Shell.run("am", "kill-all");
            main.post(() -> note.setText("Standard performance, fan on Sports, background apps cleared. "
                    + "Save and close your game for the fastest cooling."));
        });
    }

    private void restore() {
        SharedPreferences s = saved();
        WORK.execute(() -> restoreSaved(s));
    }

    /** Also used at app start, in case an earlier run ended in the middle of a rest. */
    private static void restoreSaved(SharedPreferences s) {
            if (!Shell.ready() || !s.contains("performance_mode")) return;
            for (String key : new String[]{"performance_mode", "fan_mode"}) {
                String old = s.getString(key, "");
                if (old.matches("\\d+")) put(key, old);
            }
            s.edit().clear().commit();
    }

    public static void recover(android.content.Context c) {
        SharedPreferences s = c.getApplicationContext().getSharedPreferences("rest", MODE_PRIVATE);
        WORK.execute(() -> restoreSaved(s));
    }

    /** Blocks until saved modes are back. Background thread only. */
    static void restoreNow(android.content.Context c) {
        restoreSaved(c.getApplicationContext().getSharedPreferences("rest", MODE_PRIVATE));
    }

    private void sleep() {
        finish();
        // 223 is the sleep key. Restore is queued first by finish(), on the same single thread.
        main.postDelayed(() -> WORK.execute(() -> Shell.run("input", "keyevent", "223")), 400);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long left = Math.max(0, endsAt - System.currentTimeMillis()) / 1000;
            timer.setText(String.format(Locale.getDefault(), "%d:%02d", left / 60, left % 60));
            if (left == 0) {
                sleep();
                return;
            }
            WORK.execute(() -> {
                Health.Sample s = Core.get(RestActivity.this).health.sample();
                main.post(() -> temp.setText(Float.isFinite(s.batteryTempC)
                        ? String.format(Locale.getDefault(), "Battery %.1f\u00B0C", s.batteryTempC)
                        : "Temperature not available"));
            });
            main.postDelayed(this, 1000);
        }
    };

    @Override protected void onStart() {
        super.onStart();
        begin();
        tick.run();
    }

    @Override protected void onStop() {
        main.removeCallbacks(tick);
        // Leaving by Home or closing the lid ends the rest settings too.
        if (!isChangingConfigurations()) restore();
        super.onStop();
    }

    @Override public void finish() {
        restore();
        super.finish();
    }
}
