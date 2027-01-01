package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.core.GameAuto;
import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.core.Preset;
import com.antonio.thorhalo.tune.GameCatalog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Ready-made presets per game, applied with one tap or linked to an installed app. */
final class LibraryScreen extends Screen {
    private static final int PAGE = 16;

    private static final class State {
        List<GameCatalog.Entry> entries;
        List<GameAuto.Game> apps;
        Map<String, Optimizer.Tweak> tweaks = new HashMap<>();
        String active;
        boolean watcher;
    }

    private final SharedPreferences links;
    private final Set<String> open = new HashSet<>();
    private State state;
    private String filter = "";
    private int shown = PAGE;
    private boolean busy, showHelp;

    LibraryScreen(MainActivity a) {
        super(a);
        links = a.getSharedPreferences("library_links", Context.MODE_PRIVATE);
        body.addView(Ui.note(a, "Opening the library\u2026"));
    }

    @Override String title() { return "Library"; }

    @Override void refresh() {
        a.run(() -> {
            State s = new State();
            s.entries = GameCatalog.entries();
            s.apps = a.core.games.games();
            for (Optimizer.Tweak t : a.core.tune.tweaks()) s.tweaks.put(t.id, t);
            s.active = a.core.tune.activePresetId();
            s.watcher = a.core.games.watcherEnabled();
            return s;
        }, s -> {
            state = s;
            rebuild(this::build);
        });
    }

    private void build() {
        body.addView(Ui.heading(a, "Game presets"));
        body.addView(Ui.note(a, "Tap a preset to apply it now. Link a game to its app for auto start."));
        body.addView(Ui.flow(a,
                Ui.button(a, filter.isEmpty() ? "Search" : "Search: " + filter, "search", v -> search()),
                filter.isEmpty() ? null : Ui.button(a, "Clear search", "clear", v -> {
                    filter = "";
                    shown = PAGE;
                    rebuild(this::build);
                }),
                Ui.button(a, "Add games", "add", v -> add()),
                Ui.button(a, "\u21BA  Revert All", "revert", v -> revert()),
                Ui.button(a, showHelp ? "Hide help" : "How it works", "help", v -> {
                    showHelp = !showHelp;
                    rebuild(this::build);
                })));
        if (showHelp) {
            LinearLayout help = Ui.card(a);
            help.addView(Ui.note(a, "Linking a game to its installed app includes per-game settings and lets a preset start automatically."));
            help.addView(spaced("Emulated games all share their emulator's package, so auto start cannot tell them apart. Use one-tap apply for those, then open the game."));
            help.addView(spaced("Presets are starting points, not promises of a frame rate."));
            body.addView(help);
        }

        String wanted = filter.toLowerCase(Locale.ROOT);
        List<GameCatalog.Entry> matches = new ArrayList<>();
        for (GameCatalog.Entry e : state.entries) {
            if ((e.title + " " + e.platform).toLowerCase(Locale.ROOT).contains(wanted)) matches.add(e);
        }
        if (matches.isEmpty()) body.addView(Ui.body(a, "No game matches."));
        // Closed games pair up in columns; an opened game takes a full row of its own.
        int columns = columns();
        List<View> row = new ArrayList<>(), wide = new ArrayList<>();
        for (int i = 0; i < Math.min(shown, matches.size()); i++) {
            GameCatalog.Entry e = matches.get(i);
            (open.contains(key(e)) ? wide : row).add(entry(e));
            if (row.size() == columns || row.isEmpty()) {
                Ui.grid(body, columns, row);
                row.clear();
                Ui.grid(body, 1, wide);
                wide.clear();
            }
        }
        Ui.grid(body, columns, row);
        Ui.grid(body, 1, wide);
        if (matches.size() > shown) {
            body.addView(Ui.flow(a, Ui.button(a, "Show more (" + (matches.size() - shown) + ")", "more", v -> {
                shown += PAGE;
                rebuild(this::build);
            })));
        }
    }

    private void add() {
        EditText box = new EditText(a);
        box.setMinLines(4);
        box.setHint("One game title per line");
        new AlertDialog.Builder(a).setTitle("Add games").setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", (d, w) -> {
                    for (String line : box.getText().toString().split("\\n")) GameCatalog.addCustom(line);
                    refresh();
                }).show();
    }

    private void search() {
        EditText box = new EditText(a);
        box.setSingleLine();
        box.setText(filter);
        new AlertDialog.Builder(a).setTitle("Search games").setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Search", (d, w) -> {
                    filter = box.getText().toString().trim();
                    shown = PAGE;
                    rebuild(this::build);
                }).show();
    }

    private static String key(GameCatalog.Entry e) { return e.platform + "/" + e.title; }

    private GameAuto.Game linked(GameCatalog.Entry e) {
        String pkg = links.getString(key(e), null);
        for (GameAuto.Game g : state.apps) if (g.packageName.equals(pkg)) return g;
        return null;
    }

    private TextView spaced(String s) {
        TextView t = Ui.note(a, s);
        t.setPadding(0, Ui.dp(a, 10), 0, 0);
        return t;
    }

    private View entry(GameCatalog.Entry e) {
        String key = key(e);
        boolean expanded = open.contains(key);
        GameAuto.Game app = linked(e);
        LinearLayout card = Ui.card(a);
        TextView name = Ui.text(a, e.title, 20, Ui.PAPER);
        name.setTypeface(Ui.display(a), Typeface.BOLD);
        card.addView(name);
        TextView platform = Ui.note(a, e.platform + (app == null ? "" : "  \u2726  linked to " + app.label));
        platform.setLetterSpacing(0.06f);
        platform.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 4));
        card.addView(platform);
        // Pushes the buttons to the bottom so they line up across a row of cards.
        card.addView(new View(a), new LinearLayout.LayoutParams(1, 0, 1));
        card.addView(Ui.flow(a,
                Ui.button(a, (expanded ? "Hide " : "Show ") + e.presets.size() + " presets", "open:" + key, v -> {
                    if (!open.remove(key)) open.add(key);
                    rebuild(this::build);
                }),
                Ui.button(a, app == null ? "Link app" : "Change app", "link:" + key, v -> link(e))));
        if (expanded) {
            List<View> cells = new ArrayList<>();
            for (Preset p : e.presets) {
                boolean auto = app != null && app.autoStart && p.id.equals(app.presetId);
                LinearLayout cell = Ui.column(a);
                cell.setBackground(Ui.glass(a, 0x26FFFFFF, 0x0DFFFFFF, 0x55FFFFFF, 1, 16, 0, 0));
                int pad = Ui.dp(a, 16);
                cell.setPadding(pad, pad, pad, Ui.dp(a, 10));
                TextView title = Ui.body(a, (p.id.equals(state.active) ? "\u2726 Active now. " : "") + p.name);
                cell.addView(title);
                if (p.description != null) cell.addView(spaced(p.description));
                cell.addView(new View(a), new LinearLayout.LayoutParams(1, 0, 1));
                cell.addView(Ui.flow(a,
                        Ui.primary(a, "Apply " + p.name, "apply:" + p.id, v -> tap(p, app)),
                        app == null ? null : Ui.toggle(a, "Auto start", auto, "auto:" + p.id,
                                v -> setAuto(app, p, !auto))));
                cells.add(cell);
            }
            LinearLayout presets = Ui.column(a);
            presets.setPadding(0, Ui.dp(a, 12), 0, 0);
            Ui.grid(presets, columns(), cells);
            card.addView(presets);
        }
        return card;
    }

    private void link(GameCatalog.Entry e) {
        List<String> names = new ArrayList<>();
        names.add("Not linked");
        for (GameAuto.Game g : state.apps) names.add(g.label);
        new AlertDialog.Builder(a).setTitle("Which app runs " + e.title + "?")
                .setItems(names.toArray(new String[0]), (d, which) -> {
                    if (which == 0) links.edit().remove(key(e)).apply();
                    else links.edit().putString(key(e), state.apps.get(which - 1).packageName).apply();
                    open.add(key(e));
                    rebuild(this::build);
                }).show();
    }

    /** One tap, except when the preset touches something worth pausing over. */
    private void tap(Preset p, GameAuto.Game app) {
        StringBuilder risks = new StringBuilder();
        for (Map.Entry<String, String> v : p.values.entrySet()) {
            String id = v.getKey();
            boolean risky = id.startsWith("ayn_") || id.equals("force_stop") || id.equals("bg_restrict")
                    || id.equals("resolution_scale") || (id.equals("refresh_min") && "120".equals(v.getValue()));
            Optimizer.Tweak t = state.tweaks.get(id);
            if (risky && (t == null || t.supported)) {
                risks.append("\u2726 ").append(t == null ? id : t.title).append(": ").append(v.getValue()).append('\n');
            }
        }
        if (risks.length() == 0) {
            apply(p, app);
            return;
        }
        new AlertDialog.Builder(a).setTitle("Apply " + p.name + "?")
                .setMessage("This preset includes:\n" + risks + "\nIt can change heat, battery drain or other apps. Revert All puts settings back.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Apply", (d, w) -> apply(p, app)).show();
    }

    private void apply(Preset p, GameAuto.Game app) {
        if (busy) return;
        busy = true;
        a.run(() -> {
            try {
                return a.core.tune.apply(p.id, app == null ? null : app.packageName);
            } finally {
                busy = false;
            }
        }, list -> {
            StringBuilder failures = new StringBuilder();
            int done = 0;
            for (Optimizer.Change c : list) {
                if (c.ok) done++; else failures.append(ChangesScreen.line(c)).append('\n');
            }
            if (failures.length() == 0) {
                a.toast(p.name + " applied: " + done + " change(s)");
            } else {
                new AlertDialog.Builder(a).setTitle(Optimizer.summary(p.name, list, "applied"))
                        .setMessage(failures).setPositiveButton("Close", null).show();
            }
            refresh();
        });
    }

    private void revert() {
        a.run(() -> a.core.tune.revertAll(), list -> {
            a.toast(Optimizer.summary("Revert", list, "restored"));
            refresh();
        });
    }

    private void setAuto(GameAuto.Game app, Preset p, boolean on) {
        if (on && !state.watcher) a.toast("Turn on Watch for games on the Games page");
        a.run(() -> a.core.games.assign(app.packageName, on ? p.id : app.presetId, app.audioProfile, on), this::refresh);
    }
}
