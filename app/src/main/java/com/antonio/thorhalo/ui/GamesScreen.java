package com.antonio.thorhalo.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.core.GameAuto;
import com.antonio.thorhalo.core.Preset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

/** Preset and sound profile per game, plus automatic start. */
final class GamesScreen extends Screen {
    private static final class State {
        List<GameAuto.Game> games;
        List<Preset> presets;
        String[] profiles;
        Map<String, String> library;
        boolean usage, watcher;
        final Map<String, Drawable> icons = new HashMap<>();
    }

    private static final int PAGE = 12; // even, so two columns fill

    private State state;
    private String filter = "";
    private int shown = PAGE;

    GamesScreen(MainActivity a) {
        super(a);
        body.addView(Ui.note(a, "Gathering your games\u2026"));
    }

    @Override String title() { return "Chosen Worlds"; }

    @Override void refresh() {
        a.run(() -> {
            State s = new State();
            s.games = new ArrayList<>(a.core.games.games());
            s.presets = new ArrayList<>(a.core.tune.presets());
            s.library = PresetNames.library();
            s.presets.removeIf(p -> s.library.containsKey(p.id));
            s.profiles = a.core.audio.profiles();
            s.usage = a.core.games.hasUsageAccess();
            s.watcher = a.core.games.watcherEnabled();
            return s;
        }, s -> {
            state = s;
            rebuild(this::build);
        });
    }

    private void build() {
        body.addView(Ui.heading(a, "Automatic start"));
        LinearLayout card = Ui.card(a);
        card.addView(Ui.body(a, state.usage
                ? "Usage access is granted, so ThorHalo can tell which game is open."
                : "To start presets by itself, ThorHalo needs Usage access. Pick ThorHalo in the list and allow it."));
        card.addView(Ui.flow(a,
                Ui.toggle(a, "Watch for games", state.watcher, "watcher", v -> setWatcher(!state.watcher)),
                state.usage ? null : Ui.primary(a, "Grant usage access", "usage",
                        v -> a.open(a.core.games.usageAccessSettings()))));
        body.addView(card);

        body.addView(Ui.heading(a, "Games and apps"));
        body.addView(Ui.note(a, "Your configured titles come first, then detected games and emulators."));
        body.addView(Ui.flow(a,
                Ui.button(a, filter.isEmpty() ? "Search" : "Search: " + filter, "search", v -> search()),
                filter.isEmpty() ? null : Ui.button(a, "Clear search", "clear", v -> {
                    filter = "";
                    shown = PAGE;
                    rebuild(this::build);
                })));
        List<GameAuto.Game> matches = new ArrayList<>();
        String wanted = filter.toLowerCase(Locale.ROOT);
        for (GameAuto.Game g : state.games) {
            if (String.valueOf(g.label).toLowerCase(Locale.ROOT).contains(wanted)) matches.add(g);
        }
        if (matches.isEmpty()) body.addView(Ui.body(a, "Nothing found."));
        List<View> cards = new ArrayList<>();
        for (int i = 0; i < Math.min(shown, matches.size()); i++) cards.add(gameCard(matches.get(i)));
        Ui.grid(body, columns(), cards);
        if (matches.size() > shown) {
            body.addView(Ui.flow(a, Ui.button(a, "Show more (" + (matches.size() - shown) + ")", "more", v -> {
                shown += PAGE;
                rebuild(this::build);
            })));
        }
    }

    private void search() {
        EditText text = new EditText(a);
        text.setSingleLine(true);
        text.setText(filter);
        text.setHint("Name");
        new AlertDialog.Builder(a).setTitle("Find a game").setView(text)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Search", (d, w) -> {
                    filter = text.getText().toString().trim();
                    shown = PAGE;
                    rebuild(this::build);
                }).show();
    }

    private Drawable icon(String packageName) {
        return state.icons.computeIfAbsent(packageName, k -> {
            try {
                return a.getPackageManager().getApplicationIcon(k);
            } catch (PackageManager.NameNotFoundException e) {
                return null; // Uninstalled since it was listed.
            }
        });
    }

    private void setWatcher(boolean on) {
        if (on && !state.usage) {
            a.toast("Grant usage access first");
            a.open(a.core.games.usageAccessSettings());
            return;
        }
        if (on && Build.VERSION.SDK_INT >= 33
                && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, MainActivity.REQUEST_NOTIFY);
        }
        try {
            // Services must be started from the foreground, so this stays on the main thread.
            a.core.games.setWatcherEnabled(on);
        } catch (RuntimeException e) {
            a.fail(e);
        }
        refresh();
    }

    private View gameCard(GameAuto.Game g) {
        LinearLayout card = Ui.card(a);
        TextView name = Ui.text(a, g.label, 18, Ui.PAPER);
        Drawable icon = icon(g.packageName);
        if (icon != null) {
            int s = Ui.dp(a, 36);
            icon.setBounds(0, 0, s, s);
            name.setCompoundDrawablesRelative(icon, null, null, null);
            name.setCompoundDrawablePadding(Ui.dp(a, 10));
            name.setGravity(Gravity.CENTER_VERTICAL);
        }
        card.addView(name);
        card.addView(new View(a), new LinearLayout.LayoutParams(1, 0, 1));
        String k = g.packageName;
        card.addView(Ui.flow(a,
                Ui.button(a, "Preset: " + presetName(g.presetId), "preset:" + k, v -> pickPreset(g)),
                Ui.button(a, "Sound: " + (g.audioProfile == null ? "unchanged" : g.audioProfile), "sound:" + k,
                        v -> pickSound(g)),
                Ui.toggle(a, "Auto start", g.autoStart, "auto:" + k, v -> {
                    g.autoStart = !g.autoStart;
                    save(g);
                    if (g.autoStart && !state.watcher) a.toast("Turn on Watch for games so this can run");
                }),
                Ui.primary(a, "\u25B6 Launch", "launch:" + k, v -> launch(g)),
                g.presetId == null && g.audioProfile == null && !g.autoStart ? null
                        : Ui.button(a, "Clear settings", "remove:" + k, v -> {
                            g.presetId = null;
                            g.audioProfile = null;
                            g.autoStart = false;
                            save(g);
                        })));
        return card;
    }

    private String presetName(String id) {
        if (id == null) return "none";
        for (Preset p : state.presets) if (p.id.equals(id)) return p.name;
        return state.library.getOrDefault(id, "missing");
    }

    private void pickPreset(GameAuto.Game g) {
        List<String> ids = new ArrayList<>(), names = new ArrayList<>();
        ids.add(null);
        names.add("none");
        for (Preset p : state.presets) {
            ids.add(p.id);
            names.add(p.name);
        }
        pick("Preset for " + g.label, names, i -> {
            g.presetId = ids.get(i);
            save(g);
        });
    }

    private void pickSound(GameAuto.Game g) {
        List<String> names = new ArrayList<>();
        names.add("unchanged");
        for (String s : state.profiles) names.add(s);
        pick("Sound for " + g.label, names, i -> {
            g.audioProfile = i == 0 ? null : names.get(i);
            save(g);
        });
    }

    private void pick(String title, List<String> names, IntConsumer chosen) {
        new AlertDialog.Builder(a).setTitle(title)
                .setItems(names.toArray(new String[0]), (d, which) -> chosen.accept(which)).show();
    }

    private void save(GameAuto.Game g) {
        a.run(() -> a.core.games.assign(g.packageName, g.presetId, g.audioProfile, g.autoStart), this::refresh);
    }

    private void launch(GameAuto.Game g) {
        Runnable go = () -> {
            try {
                a.core.games.launch(g.packageName);
            } catch (RuntimeException e) {
                a.fail(e);
            }
        };
        if (g.presetId == null) {
            go.run();
            return;
        }
        new AlertDialog.Builder(a).setTitle("Launch " + g.label + "?")
                .setMessage("The preset \"" + presetName(g.presetId)
                        + "\" will be applied temporarily. Revert All on the Tune page undoes it.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Launch", (d, w) -> go.run()).show();
    }
}
