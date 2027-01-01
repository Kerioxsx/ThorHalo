package com.antonio.thorhalo.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.antonio.thorhalo.R;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    static final int REQUEST_IMPORT = 1, REQUEST_EXPORT = 2, REQUEST_NOTIFY = 3;
    private static final String[] TABS = {"Halo", "Tune", "Changes", "Games", "Library", "Sound", "Settings"};

    /** Static so a rotation cannot run two optimizer calls at once. */
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    static final ExecutorService SAMPLER = Executors.newSingleThreadExecutor();

    Core core;
    final Handler main = new Handler(Looper.getMainLooper());
    private final Screen[] screens = new Screen[TABS.length];
    private final Button[] tabButtons = new Button[TABS.length];
    private FrameLayout content;
    private Views.VerticalTitle sideTitle;
    private int current = -1;
    private boolean started;
    private Theme theme;
    private boolean picked;

    /** Keeps history filling while other pages are open; the Halo page samples faster itself. */
    private final Runnable background = new Runnable() {
        @Override public void run() {
            if (current != 0) {
                SAMPLER.execute(() -> {
                    try {
                        core.health.sample();
                    } catch (RuntimeException ignored) {
                        // The Halo page reports sensor failures when it is opened.
                    }
                });
            }
            main.postDelayed(this, 10_000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        Ui.load(this);
        theme = Themes.current(this);
        setTheme(Ui.LIGHT ? R.style.Halo_Light : R.style.Halo);
        super.onCreate(state);
        core = Core.get(this);

        LinearLayout root = new LinearLayout(this);
        root.setBackground(new Backdrop());
        root.setFitsSystemWindows(true);

        sideTitle = new Views.VerticalTitle(this);
        root.addView(sideTitle, new LinearLayout.LayoutParams(Ui.dp(this, 46), -1));

        LinearLayout column = Ui.column(this);
        root.addView(column, new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.barPane(this));
        bar.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
        for (int i = 0; i < TABS.length; i++) {
            final int tab = i;
            Button b = Ui.button(this, TABS[i], "tab" + i, v -> select(tab));
            b.setTypeface(Ui.display(this), Typeface.BOLD);
            b.setBackground(tabBackground());
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setMinHeight(Ui.dp(this, 46));
            b.setMinimumHeight(Ui.dp(this, 46));
            b.setPadding(0, 0, 0, 0);
            b.setMaxLines(1);
            b.setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, TypedValue.COMPLEX_UNIT_SP);
            bar.addView(b, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1));
            tabButtons[i] = b;
        }
        LinearLayout.LayoutParams barAt = new LinearLayout.LayoutParams(-1, -2);
        barAt.setMargins(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
        column.addView(bar, barAt);
        TextView hint = Ui.note(this, "L1 / R1 change page  \u2726  L2 / R2 scroll  \u2726  B back");
        hint.setTextSize(10);
        hint.setLetterSpacing(0.06f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        column.addView(hint);
        content = new FrameLayout(this);
        column.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        Ui.window(this);

        screens[0] = new HaloScreen(this);
        screens[1] = new TuneScreen(this);
        screens[2] = new ChangesScreen(this);
        screens[3] = new GamesScreen(this);
        screens[4] = new LibraryScreen(this);
        screens[5] = new SoundScreen(this);
        screens[6] = new SettingsScreen(this);
        select(state == null ? 0 : state.getInt("tab", 0));
        tabButtons[current].requestFocus();
        // Just picked a theme: stay where the picker was.
        if (state != null && state.getBoolean("picked")) {
            int y = state.getInt("scroll");
            screens[current].root.post(() -> screens[current].root.scrollTo(0, y));
            if (current == 6) ((SettingsScreen) screens[6]).focusTheme();
        }
    }

    /** Saves the choice and rebuilds every view in the new colours. */
    void chooseTheme(Theme t) {
        if (t.id.equals(theme.id)) return;
        Themes.choose(this, t);
        picked = true;
        recreate();
    }

    /** Only the focused or current tab gets its own pane inside the glass bar. */
    private StateListDrawable tabBackground() {
        StateListDrawable s = new StateListDrawable();
        boolean angel = theme.art == null;
        s.addState(new int[]{android.R.attr.state_focused}, angel
                ? Ui.glass(this, 0xF0686878, 0xF0393944, 0xFFFFFFFF, 2.5f, 24, 4, 160)
                : Ui.focusPane(this, 24, 4));
        s.addState(new int[]{android.R.attr.state_selected}, angel
                ? Ui.glass(this, 0x66FFFFFF, 0x1FFFFFFF, 0xCCFFFFFF, 1, 24, 4, 80)
                : Ui.glass(this, Ui.alpha(theme.accent, 0x66), Ui.alpha(theme.accent, 0x22), theme.edge, 1, 24, 4, 80));
        s.addState(new int[]{}, new ColorDrawable(0));
        return s;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", current);
        if (picked) {
            out.putBoolean("picked", true);
            out.putInt("scroll", screens[current].root.getScrollY());
        }
    }

    @Override protected void onStart() {
        super.onStart();
        // The other screen can change the theme too.
        if (Themes.current(this) != theme) {
            recreate();
        }
        // Coming back from a permission or settings page: reload what is on screen.
        if (started) screens[current].show();
        started = true;
        main.postDelayed(background, 10_000);
    }

    @Override protected void onStop() {
        main.removeCallbacks(background);
        screens[current].hide();
        super.onStop();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        screens[current].refresh();
    }

    void select(int tab) {
        if (tab == current) { screens[tab].refresh(); return; }
        if (current >= 0) screens[current].hide();
        int direction = current < 0 ? 0 : tab > current ? 1 : -1;
        current = tab;
        content.removeAllViews();
        content.addView(screens[tab].root);
        android.view.View page = screens[tab].root;
        page.animate().cancel();
        page.setTranslationX(direction * Ui.dp(this, 90));
        page.setAlpha(direction == 0 ? 1 : 0);
        page.animate().translationX(0).alpha(1).setDuration(260)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
        sideTitle.setTitle(screens[tab].title());
        for (int i = 0; i < tabButtons.length; i++) {
            boolean on = i == tab;
            tabButtons[i].setSelected(on);
            tabButtons[i].setText(on ? "\u2726 " + TABS[i] : TABS[i]);
        }
        screens[tab].show();
    }

    Screen screen() { return screens[current]; }

    /** Run a blocking core call off the main thread and hand the result back if we are still alive. */
    <T> void run(Callable<T> work, Consumer<T> done) {
        WORK.execute(() -> {
            try {
                T result = work.call();
                main.post(() -> { if (!isFinishing() && !isDestroyed()) done.accept(result); });
            } catch (Exception e) {
                main.post(() -> fail(e));
            }
        });
    }

    void run(Runnable work, Runnable done) {
        run(() -> { work.run(); return Boolean.TRUE; }, x -> done.run());
    }

    void fail(Exception e) {
        if (isFinishing() || isDestroyed()) return;
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        Ui.dialog(this).setTitle("That did not work").setMessage(m)
                .setPositiveButton("Close", null).show();
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void open(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            toast("No app can open this");
        }
    }

    void openUrl(String url) { open(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }

    /** The other built-in screen, or null on single-screen devices. */
    Display secondDisplay() {
        DisplayManager dm = getSystemService(DisplayManager.class);
        int mine = getDisplay() == null ? Display.DEFAULT_DISPLAY : getDisplay().getDisplayId();
        for (Display d : dm.getDisplays()) {
            if (d.getDisplayId() != mine && (d.getFlags() & Display.FLAG_PRIVATE) == 0) return d;
        }
        return null;
    }

    void openStats() {
        Display d = secondDisplay();
        if (d == null) { toast("No second screen found"); return; }
        Dashboard.open(this, d.getDisplayId());
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean tabKey = k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_BUTTON_R1;
        boolean scrollKey = k == KeyEvent.KEYCODE_BUTTON_L2 || k == KeyEvent.KEYCODE_BUTTON_R2;
        if (tabKey || scrollKey) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (tabKey && e.getRepeatCount() == 0) {
                    int step = k == KeyEvent.KEYCODE_BUTTON_L1 ? TABS.length - 1 : 1;
                    select((current + step) % TABS.length);
                    tabButtons[current].requestFocus();
                } else if (scrollKey) {
                    int dy = screens[current].root.getHeight() / 2;
                    screens[current].root.smoothScrollBy(0, k == KeyEvent.KEYCODE_BUTTON_L2 ? -dy : dy);
                }
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public void onBackPressed() {
        if (current != 0) {
            select(0);
            tabButtons[0].requestFocus();
        } else {
            super.onBackPressed();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        TuneScreen tune = (TuneScreen) screens[1];
        if (request == REQUEST_IMPORT) tune.importFrom(data.getData());
        else if (request == REQUEST_EXPORT) tune.exportTo(data.getData());
    }
}
