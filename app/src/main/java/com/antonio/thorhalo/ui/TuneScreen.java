package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.antonio.thorhalo.core.Health;
import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.core.Preset;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Access setup, presets, auto tune and the big way back. */
final class TuneScreen extends Screen {
    private static final String SHIZUKU_URL = "https://github.com/RikkaApps/Shizuku/releases";
    private static final String SHIZUKU_PACKAGE = "moe.shizuku.privileged.api";

    private static final class State {
        Optimizer.Access access;
        List<Preset> presets;
        List<Optimizer.Tweak> tweaks;
        String active;
        Map<String, String> library;
        int changes;
    }

    private State state;
    private boolean showGuide, showTweaks, busy;
    /** Static so it survives the screen being rebuilt while the file picker is open. */
    private static String pendingExport;

    TuneScreen(MainActivity a) {
        super(a);
        body.addView(Ui.note(a, "Looking at what can be tuned\u2026"));
    }

    @Override String title() { return "Ascension"; }

    @Override void refresh() {
        a.run(() -> {
            State s = new State();
            s.access = a.core.tune.access();
            s.presets = new ArrayList<>(a.core.tune.presets());
            s.library = PresetNames.library();
            s.presets.removeIf(p -> s.library.containsKey(p.id));
            s.tweaks = a.core.tune.tweaks();
            s.active = a.core.tune.activePresetId();
            s.changes = a.core.tune.activeChanges().size();
            return s;
        }, s -> {
            state = s;
            rebuild(this::build);
        });
    }

    private void build() {
        accessCard();

        body.addView(Ui.heading(a, "Now"));
        LinearLayout now = Ui.card(a);
        String name = state.active == null ? "No preset active" : "Active: " + presetName(state.active);
        now.addView(Ui.body(a, name + "\n" + state.changes + " temporary change(s) in place."));
        Button revert = Ui.primary(a, "\u21BA  Revert All", "revert", v -> revertAll());
        revert.setTextSize(20);
        now.addView(Ui.flow(a, revert,
                Ui.button(a, "\u2726  Auto tune", "auto", v -> autoTune()),
                Ui.button(a, "See changes", "see", v -> a.select(2))));
        body.addView(now);

        body.addView(Ui.heading(a, "Presets"));
        body.addView(Ui.note(a, "Presets aim for smooth play with less heat. No preset can promise 60 or 120 fps; that depends on each game."));
        List<View> cards = new ArrayList<>();
        for (Preset p : state.presets) cards.add(presetCard(p));
        Ui.grid(body, columns(), cards);
        body.addView(Ui.flow(a, Ui.button(a, "Game presets are in the Library", "library", v -> a.select(4))));
        body.addView(Ui.flow(a,
                Ui.button(a, "+ New preset", "new", v -> edit(new Preset())),
                Ui.button(a, "Import from file", "importFile", v -> pickImport()),
                Ui.button(a, "Import from text", "importText", v -> pasteImport())));

        body.addView(Ui.heading(a, "What each tweak does"));
        body.addView(Ui.flow(a, Ui.button(a, showTweaks ? "Hide list" : "Show list", "tweaks", v -> {
            showTweaks = !showTweaks;
            rebuild(this::build);
        })));
        if (!showTweaks) return;
        List<View> tiles = new ArrayList<>();
        for (Optimizer.Tweak t : state.tweaks) {
            TextView v = Ui.body(a, t.title + "\n" + t.explanation
                    + (t.supported ? "" : "\nNot supported here: " + t.unsupportedReason));
            v.setTag("tweak:" + t.id);
            v.setLineSpacing(0, 1.25f);
            Ui.tile(v);
            tiles.add(v);
        }
        Ui.grid(body, columns(), tiles);
    }

    private void accessCard() {
        body.addView(Ui.heading(a, "Access"));
        LinearLayout card = Ui.card(a);
        String status;
        switch (state.access) {
            case READY: status = com.antonio.thorhalo.hud.Shell.usesAyn()
                    ? "Ready. ThorHalo is using AYN's built-in service, without Shizuku."
                    : "Ready. Shizuku is running and ThorHalo has permission."; break;
            case SHIZUKU_NEEDS_PERMISSION: status = "Shizuku is running. ThorHalo still needs your permission."; break;
            case SHIZUKU_NOT_RUNNING: status = "Shizuku is not running. Start it, then come back."; break;
            default: status = "No access yet. Most tweaks need the free Shizuku app.";
        }
        card.addView(Ui.body(a, status));
        boolean ready = state.access == Optimizer.Access.READY;
        if (!ready || showGuide) {
            String[] steps = {
                    "Download Shizuku from its official releases page and install it.",
                    "Open Android Settings, About, and tap Build number seven times.",
                    "In Developer options, turn on Wireless debugging (needs Wi-Fi).",
                    "In Shizuku, choose Pairing, then enter the code from Wireless debugging > Pair device with pairing code.",
                    "Tap Start in Shizuku, return here and tap Allow ThorHalo."};
            List<View> cells = new ArrayList<>();
            for (int i = 0; i < steps.length; i++) {
                TextView step = Ui.note(a, "\u2726 " + (i + 1) + "\n" + steps[i]);
                step.setBackground(Ui.glass(a, 0x1FFFFFFF, 0x0AFFFFFF, 0x44FFFFFF, 1, 14, 0, 0));
                int pad = Ui.dp(a, 14);
                step.setPadding(pad, pad, pad, pad);
                cells.add(step);
            }
            LinearLayout guide = Ui.column(a);
            guide.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 4));
            Ui.grid(guide, columns(), cells);
            card.addView(guide);
            TextView after = Ui.note(a, "Menu names can differ slightly. Without root, start Shizuku again after each reboot.\n" + SHIZUKU_URL);
            after.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 4));
            card.addView(after);
        }
        card.addView(Ui.flow(a,
                ready ? null : Ui.primary(a, "Allow ThorHalo", "grant", v -> {
                    a.core.tune.requestAccess();
                    a.main.postDelayed(this::refresh, 1500);
                }),
                Ui.button(a, "Download Shizuku", "download", v -> a.openUrl(SHIZUKU_URL)),
                Ui.button(a, "Open Shizuku", "openShizuku", v -> {
                    Intent i = a.getPackageManager().getLaunchIntentForPackage(SHIZUKU_PACKAGE);
                    if (i == null) a.toast("Shizuku is not installed"); else a.open(i);
                }),
                Ui.button(a, "Check again", "recheck", v -> refresh()),
                ready ? Ui.button(a, showGuide ? "Hide guide" : "Setup guide", "guide", v -> {
                    showGuide = !showGuide;
                    rebuild(this::build);
                }) : null));
        body.addView(card);
    }

    private View presetCard(Preset p) {
        LinearLayout card = Ui.card(a);
        TextView name = Ui.text(a, (p.id.equals(state.active) ? "\u2726 " : "") + p.name, 21, Ui.PAPER);
        name.setTypeface(Ui.display(a), Typeface.BOLD);
        card.addView(name);
        if (p.description != null) card.addView(Ui.note(a, p.description));
        card.addView(new View(a), new LinearLayout.LayoutParams(1, 0, 1));
        card.addView(Ui.flow(a,
                Ui.primary(a, "Apply", "apply:" + p.id, v -> confirmApply(p, null)),
                Ui.button(a, p.builtIn ? "Copy and edit" : "Edit", "edit:" + p.id, v -> edit(p)),
                Ui.button(a, "Export", "export:" + p.id, v -> export(p)),
                p.builtIn ? null : Ui.button(a, "Delete", "delete:" + p.id, v -> new AlertDialog.Builder(a)
                        .setTitle("Delete " + p.name + "?")
                        .setMessage("This removes the saved preset. It cannot be undone.")
                        .setNegativeButton("Keep", null)
                        .setPositiveButton("Delete", (d, w) -> a.run(() -> a.core.tune.deletePreset(p.id), this::refresh))
                        .show())));
        return card;
    }

    private String presetName(String id) {
        for (Preset p : state.presets) if (p.id.equals(id)) return p.name;
        return state.library.getOrDefault(id, id);
    }

    /** Every apply is confirmed with the exact list of what will be touched. */
    private void confirmApply(Preset p, String reason) {
        Map<String, Optimizer.Tweak> byId = new LinkedHashMap<>();
        for (Optimizer.Tweak t : state.tweaks) byId.put(t.id, t);
        StringBuilder m = new StringBuilder();
        if (reason != null) m.append(reason).append("\n\n");
        m.append("Temporary changes:\n");
        StringBuilder skipped = new StringBuilder();
        for (Map.Entry<String, String> e : p.values.entrySet()) {
            Optimizer.Tweak t = byId.get(e.getKey());
            String id = e.getKey();
            // No game is chosen on this page, so per-game settings cannot apply from here.
            String why = t == null ? "unknown setting" : !t.supported ? t.unsupportedReason
                    : id.startsWith("game_") ? "needs a game: apply it from the Library or Chosen Worlds" : null;
            if (why == null) m.append("\u2726 ").append(t.title).append(": ").append(e.getValue()).append('\n');
            else skipped.append("\u2727 ").append(t == null ? id : t.title).append(": ").append(why).append('\n');
        }
        if (skipped.length() > 0) m.append("\nWill be skipped:\n").append(skipped);
        m.append("\nAnything already applied is reverted first. Performance settings can add heat and drain. Revert All puts things back.");
        new AlertDialog.Builder(a).setTitle("Apply " + p.name + "?").setMessage(m)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Apply", (d, w) -> apply(p)).show();
    }

    private void apply(Preset p) {
        if (busy) return;
        busy = true;
        a.toast("Applying " + p.name + "\u2026");
        a.run(() -> {
            try {
                return a.core.tune.apply(p.id, null);
            } finally {
                busy = false;
            }
        }, list -> {
            report(p.name, list, "applied");
            refresh();
        });
    }

    void revertAll() {
        if (busy) return;
        busy = true;
        a.run(() -> {
            try {
                return a.core.tune.revertAll();
            } finally {
                busy = false;
            }
        }, list -> {
            report("Revert", list, "restored");
            a.screen().refresh();
        });
    }

    private void report(String name, List<Optimizer.Change> list, String verb) {
        StringBuilder m = new StringBuilder();
        int done = 0, failed = 0, skipped = 0;
        for (Optimizer.Change c : list) {
            if (c.ok) done++; else if (c.skipped) skipped++; else failed++;
            m.append(ChangesScreen.line(c)).append('\n');
        }
        if (list.isEmpty()) m.append("Nothing needed changing.");
        String title = name + ": " + (done == 0 && !list.isEmpty() ? "nothing " + verb : done + " " + verb)
                + (failed > 0 ? ", " + failed + " failed" : "") + (skipped > 0 ? ", " + skipped + " skipped" : "");
        new AlertDialog.Builder(a).setTitle(title).setMessage(m).setPositiveButton("Close", null).show();
    }

    private void autoTune() {
        a.run(() -> {
            Health.Sample s = a.core.health.sample();
            return a.core.tune.autoTune(null, s.batteryTempC, s.thermalStatus);
        }, pick -> {
            for (Preset p : state.presets) {
                if (p.id.equals(pick[0])) {
                    confirmApply(p, "Why this one: " + pick[1]);
                    return;
                }
            }
            a.toast("Auto tune found no matching preset");
        });
    }

    /** Each supported tweak is a button that opens a plain single-choice list. */
    private void edit(Preset source) {
        Preset p = new Preset();
        boolean update = source.id != null && !source.builtIn;
        p.id = update ? source.id : "user-" + UUID.randomUUID();
        p.values.putAll(source.values);

        LinearLayout form = Ui.column(a);
        int pad = Ui.dp(a, 16);
        form.setPadding(pad, pad, pad, pad);
        EditText name = new EditText(a);
        name.setHint("Preset name");
        name.setSingleLine(true);
        if (source.name != null) name.setText(update ? source.name : source.name + " (mine)");
        form.addView(name);
        EditText about = new EditText(a);
        about.setHint("Short description");
        if (source.description != null) about.setText(source.description);
        form.addView(about);
        for (Optimizer.Tweak t : state.tweaks) {
            if (!t.supported || t.choices == null) continue;
            form.addView(Ui.note(a, t.title + ". " + t.explanation));
            Button b = Ui.button(a, "", "choice:" + t.id, null);
            b.setText(p.values.getOrDefault(t.id, "Leave unchanged"));
            b.setOnClickListener(v -> {
                List<String> options = new ArrayList<>();
                options.add("Leave unchanged");
                for (String c : t.choices) options.add(c);
                new AlertDialog.Builder(a).setTitle(t.title)
                        .setItems(options.toArray(new String[0]), (d, which) -> {
                            if (which == 0) p.values.remove(t.id);
                            else p.values.put(t.id, options.get(which));
                            b.setText(options.get(which));
                        }).show();
            });
            form.addView(b);
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(form);
        new AlertDialog.Builder(a).setTitle(update ? "Edit preset" : "New preset").setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    p.name = name.getText().toString().trim();
                    if (p.name.isEmpty()) p.name = "My preset";
                    p.description = about.getText().toString().trim();
                    a.run(() -> a.core.tune.savePreset(p), this::refresh);
                }).show();
    }

    private void export(Preset p) {
        a.run(() -> a.core.tune.exportPreset(p.id), json -> new AlertDialog.Builder(a)
                .setTitle("Export " + p.name).setMessage(json)
                .setPositiveButton("Save file", (d, w) -> {
                    pendingExport = json;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/json")
                            .putExtra(Intent.EXTRA_TITLE, p.name.replaceAll("[^\\w -]", "_") + ".json");
                    try {
                        a.startActivityForResult(i, MainActivity.REQUEST_EXPORT);
                    } catch (RuntimeException e) {
                        a.toast("No file picker on this device");
                    }
                })
                .setNeutralButton("Copy", (d, w) -> {
                    a.getSystemService(ClipboardManager.class)
                            .setPrimaryClip(ClipData.newPlainText("ThorHalo preset", json));
                    a.toast("Copied");
                })
                .setNegativeButton("Close", null).show());
    }

    void exportTo(Uri uri) {
        String json = pendingExport;
        if (json == null) return;
        a.run(() -> {
            try (OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
                out.write(json.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        }, ok -> a.toast("Preset saved"));
    }

    private void pickImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            a.startActivityForResult(i, MainActivity.REQUEST_IMPORT);
        } catch (RuntimeException e) {
            a.toast("No file picker on this device");
        }
    }

    void importFrom(Uri uri) {
        a.run(() -> {
            try (InputStream in = a.getContentResolver().openInputStream(uri)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, n);
                    if (out.size() > 262144) throw new IllegalArgumentException("That file is too large to be a preset");
                }
                return out.toString("UTF-8");
            }
        }, this::importJson);
    }

    private void pasteImport() {
        EditText text = new EditText(a);
        text.setHint("Paste preset JSON here");
        text.setMinLines(4);
        text.setMaxLines(8);
        new AlertDialog.Builder(a).setTitle("Import preset").setView(text)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Import", (d, w) -> importJson(text.getText().toString())).show();
    }

    /** Importing only saves; nothing is applied until the person confirms it. */
    private void importJson(String json) {
        a.run(() -> a.core.tune.importPreset(json), p -> {
            a.toast(p == null ? "That is not a valid preset" : "Imported " + p.name);
            refresh();
        });
    }
}
