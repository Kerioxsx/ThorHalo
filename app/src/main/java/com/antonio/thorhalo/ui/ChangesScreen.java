package com.antonio.thorhalo.ui;

import android.text.format.DateFormat;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.core.Optimizer;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** What is different right now, what failed, and everything that happened before. */
final class ChangesScreen extends Screen {
    private static final class State {
        List<Optimizer.Change> active, history;
        String sound;
        boolean watcher;
    }

    private int shown = 40;

    ChangesScreen(MainActivity a) { super(a); }

    @Override String title() { return "Traces"; }

    static String line(Optimizer.Change c) {
        String label = c.label != null ? c.label : c.tweakId;
        if (c.skipped) return "\u2727 Skipped: " + label + "\n     " + c.error;
        boolean stuck = c.ok && !c.reverted && c.error != null;
        String s = (stuck ? "\u2715 Restore failed: " : c.ok ? "\u2726 " : "\u2715 Failed: ") + label;
        if (c.before != null || c.after != null)
            s += "\n     " + (c.ok ? value(c.before) + "  \u2192  " + value(c.after)
                    : "wanted " + value(c.after) + ", was " + value(c.before));
        if ((!c.ok || stuck) && c.error != null) s += "\n     " + c.error;
        return s;
    }

    private static String value(String v) { return v == null || v.isEmpty() ? "(not set)" : v; }

    @Override void refresh() {
        a.run(() -> {
            State s = new State();
            s.active = new ArrayList<>(a.core.tune.activeChanges());
            s.history = new ArrayList<>(a.core.tune.history());
            s.history.sort((x, y) -> Long.compare(y.time, x.time));
            s.sound = a.core.audio.activeProfile();
            s.watcher = a.core.games.watcherEnabled();
            return s;
        }, s -> rebuild(() -> build(s)));
    }

    private void build(State s) {
        body.addView(Ui.heading(a, "Temporarily changed now"));
        body.addView(Ui.note(a, "Shown as: original value \u2192 value set for now."));
        if (s.active.isEmpty()) body.addView(Ui.body(a, "Nothing. No optimizer changes are active."));
        List<View> cells = new ArrayList<>();
        for (int i = 0; i < s.active.size(); i++) cells.add(entry("active" + i, s.active.get(i), null));
        Ui.grid(body, columns(), cells);
        body.addView(Ui.flow(a,
                Ui.primary(a, "\u21BA  Revert All", "revert", v -> a.run(() -> a.core.tune.revertAll(), list -> {
                    a.toast(Optimizer.summary("Revert", list, "restored"));
                    refresh();
                })),
                Ui.button(a, "Refresh", "refresh", v -> refresh())));

        body.addView(Ui.heading(a, "Also added for now"));
        LinearLayout extra = Ui.card(a);
        extra.addView(Ui.body(a, "Sound profile: " + (s.sound == null || s.sound.isEmpty() ? "none" : s.sound)
                + "\nGame watcher: " + (s.watcher ? "on" : "off")));
        extra.addView(Ui.flow(a, Ui.button(a, "Sound settings", "sound", v -> a.select(5)),
                Ui.button(a, "Game settings", "games", v -> a.select(3))));
        body.addView(extra);

        List<Optimizer.Change> failed = new ArrayList<>();
        for (Optimizer.Change c : s.history) if (!c.ok) failed.add(c);
        body.addView(Ui.heading(a, "Failures (" + failed.size() + ")"));
        if (failed.isEmpty()) body.addView(Ui.body(a, "No failures recorded."));
        cells = new ArrayList<>();
        for (int i = 0; i < Math.min(10, failed.size()); i++) cells.add(entry("fail" + i, failed.get(i), Ui.ALERT));
        Ui.grid(body, columns(), cells);

        body.addView(Ui.heading(a, "History"));
        if (s.history.isEmpty()) body.addView(Ui.body(a, "No changes yet."));
        cells = new ArrayList<>();
        for (int i = 0; i < Math.min(shown, s.history.size()); i++) cells.add(entry("history" + i, s.history.get(i), null));
        Ui.grid(body, columns(), cells);
        if (s.history.size() > shown) {
            body.addView(Ui.flow(a, Ui.button(a, "Show older", "more", v -> {
                shown += 40;
                refresh();
            })));
        }
    }

    private View entry(String tag, Optimizer.Change c, Integer color) {
        Date date = new Date(c.time);
        String when = DateFormat.getMediumDateFormat(a).format(date) + "  " + DateFormat.getTimeFormat(a).format(date);
        TextView t = Ui.body(a, line(c) + "\n     " + when + (c.reverted ? "  \u00B7  reverted" : ""));
        if (color != null) t.setTextColor(color);
        t.setTag(tag);
        t.setLineSpacing(0, 1.25f);
        Ui.tile(t);
        return t;
    }
}
