package com.antonio.thorhalo.ui;

import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.core.Health;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Health dashboard: halo gauge, live graphs and every metric, grouped. */
final class HaloScreen extends Screen {
    private final Views.HaloGauge gauge;
    private final Views.Graph[] graphs;
    private final LinearLayout metrics;
    private final Map<String, TextView> values = new LinkedHashMap<>();
    private String shape = "";
    private int tick;
    /** The picker was asked for before the readings above it had arrived. */
    private boolean focusPending;

    HaloScreen(MainActivity a) {
        super(a);
        boolean wide = a.getResources().getConfiguration().screenWidthDp >= 560;

        LinearLayout top = new LinearLayout(a);
        top.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        LinearLayout side = Ui.column(a);
        side.setGravity(Gravity.CENTER);
        gauge = new Views.HaloGauge(a);
        side.addView(gauge, new LinearLayout.LayoutParams(-1, Ui.dp(a, 200)));
        if (a.secondDisplay() != null) {
            side.addView(Ui.flow(a, Ui.button(a, "Open the HUD on the other screen", "stats", v -> a.openStats()), Ui.button(a, "Rest & cool down", "rest", v -> a.startActivity(new android.content.Intent(a, RestActivity.class)))));
        }
        side.addView(Ui.flow(a, Ui.button(a, "AYN button", "aynbutton", v -> AynButtonDialog.show(a)), Ui.button(a, "Use without Shizuku", "openShizuku", v -> AynAccessDialog.show(a))));
        side.addView(Ui.flow(a, Ui.button(a, "Restore everything", "restoreAll", v -> RestoreAll.show(a)), Ui.button(a, "Check for updates", "updates", v -> Updates.check(a)), Ui.button(a, "Device report", "report", v -> DeviceReport.show(a))));
        top.addView(side, new LinearLayout.LayoutParams(wide ? Ui.dp(a, 204) : -1, wide ? -1 : -2));
        LinearLayout graphColumn = Ui.card(a);
        graphs = new Views.Graph[]{
                new Views.Graph(a, "Battery temperature", "\u00B0C"),
                new Views.Graph(a, "Power (\u2212 is draining)", "W"),
                new Views.Graph(a, "Battery", "%"),
                new Views.Graph(a, "Memory used", "%"),
                new Views.Graph(a, "CPU clock", "MHz")};
        int across = wide ? 2 : 1;
        LinearLayout row = null;
        for (int i = 0; i < graphs.length; i++) {
            if (i % across == 0) {
                row = new LinearLayout(a);
                graphColumn.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(a, 82), 1);
            p.setMargins(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
            row.addView(graphs[i], p);
        }
        graphColumn.setFocusable(true);
        graphColumn.setDefaultFocusHighlightEnabled(false);
        graphColumn.setForeground(Ui.ring(a, 22));
        LinearLayout.LayoutParams graphsAt = wide ? Ui.weight() : new LinearLayout.LayoutParams(-1, -2);
        graphsAt.topMargin = Ui.dp(a, 6);
        top.addView(graphColumn, graphsAt);
        body.addView(top);
        side.addView(Ui.flow(a, Ui.button(a, "Themes", "themes", v -> focusTheme())));

        metrics = Ui.column(a);
        body.addView(metrics);
        metrics.addView(Ui.note(a, "Reading the sensors\u2026"));

        // Last, so the readings stay near the top; the button above jumps here.
        body.addView(Ui.heading(a, "Themes"));
        body.addView(Ui.note(a, "Pick a look for the app and the bottom screen."));
        LinearLayout themes = Ui.column(a);
        List<View> swatches = new ArrayList<>();
        for (Theme t : Themes.all()) {
            ThemeSwatch s = new ThemeSwatch(a, t, t.id.equals(Ui.THEME.id));
            s.setTag("theme:" + t.id);
            s.setOnClickListener(v -> a.chooseTheme(t));
            swatches.add(s);
        }
        int across2 = Math.max(2, Math.min(6, (a.getResources().getConfiguration().screenWidthDp - 80) / 130));
        Ui.grid(themes, across2, swatches);
        body.addView(themes);
    }

    /** Moves focus to the current theme's swatch and scrolls it into view. */
    void focusTheme() {
        focusPending = true;
        root.post(this::applyThemeFocus);
    }

    private void applyThemeFocus() {
        View swatch = body.findViewWithTag("theme:" + Ui.THEME.id);
        if (swatch == null) return;
        swatch.requestFocus();
        swatch.requestRectangleOnScreen(new android.graphics.Rect(0, 0, swatch.getWidth(), swatch.getHeight()), true);
    }

    @Override String title() { return "Vital Signs"; }

    @Override void refresh() {
        a.main.removeCallbacks(loop);
        int gen = generation();
        MainActivity.SAMPLER.execute(() -> {
            List<Health.Sample> past = null;
            try {
                past = a.core.health.history(20);
            } catch (RuntimeException ignored) {
                // Graphs simply start empty; the live loop reports real failures.
            }
            List<Health.Sample> samples = past;
            a.main.post(() -> {
                if (gen != generation()) return;
                for (Views.Graph g : graphs) g.clear();
                if (samples != null) for (Health.Sample s : samples) plot(s);
                a.main.removeCallbacks(loop);
                loop.run();
            });
        });
    }

    @Override void hide() {
        super.hide();
        a.main.removeCallbacks(loop);
    }

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            int gen = generation();
            boolean full = tick++ % 3 == 0 || values.isEmpty();
            Runnable again = this;
            MainActivity.SAMPLER.execute(() -> {
                Health.Sample s = null;
                List<Health.Metric> m = null;
                String error = null;
                try {
                    s = a.core.health.sample();
                    if (full) m = a.core.health.snapshot();
                } catch (RuntimeException e) {
                    error = "Sensor read failed";
                }
                Health.Sample sample = s;
                List<Health.Metric> list = m;
                String problem = error;
                a.main.post(() -> {
                    if (gen != generation()) return;
                    if (sample != null) plot(sample);
                    if (list != null) fill(list);
                    if (problem != null) gauge.set(Float.NaN, problem);
                    a.main.removeCallbacks(again);
                    a.main.postDelayed(again, 2000);
                });
            });
        }
    };

    private void plot(Health.Sample s) {
        graphs[0].add(s.batteryTempC);
        graphs[1].add(s.watts);
        graphs[2].add(s.batteryPct);
        graphs[3].add(s.ramUsedPct);
        graphs[4].add(s.cpuMHz);
        gauge.set(s.batteryPct, thermal(s.thermalStatus));
    }

    static String thermal(int status) {
        String[] names = {"Cool and calm", "Slightly warm", "Warm", "Hot", "Very hot", "Emergency heat", "Shutting down"};
        return status >= 0 && status < names.length ? names[status] : "Heat unknown";
    }

    private void fill(List<Health.Metric> list) {
        StringBuilder key = new StringBuilder();
        for (Health.Metric m : list) key.append(m.group).append('/').append(m.name).append('\n');
        if (!key.toString().equals(shape)) {
            shape = key.toString();
            build(list);
        }
        for (Health.Metric m : list) {
            TextView t = values.get(m.group + "/" + m.name);
            if (t == null) continue;
            String name = String.valueOf(m.name);
            StringBuilder s = new StringBuilder(name).append('\n').append(m.value == null ? "Not available" : m.value);
            if (m.estimated) s.append("  (estimated)");
            if (m.note != null && !m.note.isEmpty()) s.append('\n').append(m.note);
            SpannableString span = new SpannableString(s);
            span.setSpan(new RelativeSizeSpan(0.8f), 0, name.length(), 0);
            span.setSpan(new ForegroundColorSpan(Ui.MUTED), 0, name.length(), 0);
            t.setText(span);
        }
    }

    private void build(List<Health.Metric> list) {
        View focused = metrics.findFocus();
        Object tag = focused == null ? null : focused.getTag();
        metrics.removeAllViews();
        values.clear();
        Map<String, List<Health.Metric>> groups = new LinkedHashMap<>();
        for (Health.Metric m : list) groups.computeIfAbsent(String.valueOf(m.group), g -> new ArrayList<>()).add(m);
        int width = a.getResources().getConfiguration().screenWidthDp - 80;
        int columns = Math.max(1, Math.min(3, width / 210));
        for (Map.Entry<String, List<Health.Metric>> g : groups.entrySet()) {
            metrics.addView(Ui.heading(a, g.getKey()));
            List<TextView> cells = new ArrayList<>();
            for (Health.Metric m : g.getValue()) {
                String key = m.group + "/" + m.name;
                TextView t = Ui.body(a, "");
                t.setTag(key);
                t.setLineSpacing(0, 1.3f);
                Ui.tile(t);
                cells.add(t);
                values.put(key, t);
            }
            Ui.grid(metrics, columns, cells);
        }
        if (list.isEmpty()) metrics.addView(Ui.note(a, "This device reported no metrics."));
        // The readings push the picker down when they first appear: follow it.
        if (focusPending) {
            focusPending = false;
            View now = body.findFocus();
            if (now != null && String.valueOf(now.getTag()).startsWith("theme:")) root.post(this::applyThemeFocus);
        }
        if (tag != null) {
            View again = metrics.findViewWithTag(tag);
            if (again != null) again.requestFocus();
        }
    }
}
