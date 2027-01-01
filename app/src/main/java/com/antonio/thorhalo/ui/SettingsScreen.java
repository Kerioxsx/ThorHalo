package com.antonio.thorhalo.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.theme.PackMinecraft;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Updates, looks, bottom-screen choices and access, each in its own section. */
final class SettingsScreen extends Screen {
    private final Button importButton;

    SettingsScreen(MainActivity a) {
        super(a);
        String version = "";
        try {
            version = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            // Our own package is always there.
        }

        List<View> sections = new ArrayList<>();
        sections.add(section("Updates", "Installed version " + version,
                Ui.button(a, "Check for updates", "updates", v -> Updates.check(a))));
        SharedPreferences dash = a.getSharedPreferences("dash", Context.MODE_PRIVATE);
        sections.add(section("Bottom screen", "Language and temperature unit",
                toggle(dash, "es", "Language: English", "Idioma: Espa\u00F1ol"),
                toggle(dash, "f", "Temperature: \u00B0C", "Temperature: \u00B0F")));
        sections.add(section("Buttons & access", "What opens the dashboard and how it controls the Thor",
                Ui.button(a, "AYN button", "aynbutton", v -> AynButtonDialog.show(a)),
                Ui.button(a, "Use without Shizuku", "openShizuku", v -> AynAccessDialog.show(a))));
        sections.add(section("Help & reset", "For when something goes wrong",
                Ui.button(a, "Device report", "report", v -> DeviceReport.show(a)),
                Ui.button(a, "Restore everything", "restoreAll", v -> RestoreAll.show(a)),
                Ui.button(a, "Credits", "credits", v -> showCredits())));
        boolean imported = PackMinecraft.imported(a);
        importButton = Ui.button(a, imported ? "Import another pack" : "Import pack (.zip)", "importPack",
                v -> pickPack());
        sections.add(section("Minecraft textures", imported
                        ? "Your pack is used by the Minecraft and Nether themes"
                        : "Use your own Java Edition texture pack in the Minecraft and Nether themes",
                importButton,
                imported ? Ui.button(a, "Remove textures", "removePack", v -> removePack()) : null));
        Ui.grid(body, columns(), sections);

        body.addView(Ui.heading(a, "Themes"));
        body.addView(Ui.note(a, "Pick a look for the app and the bottom screen."));
        int across = Math.max(2, Math.min(6, (a.getResources().getConfiguration().screenWidthDp - 80) / 130));
        for (Map.Entry<String, List<Theme>> group : Themes.groups().entrySet()) {
            TextView label = Ui.text(a, group.getKey(), 16, Ui.PAPER);
            label.setPadding(Ui.dp(a, 6), Ui.dp(a, 14), 0, Ui.dp(a, 6));
            body.addView(label);
            List<View> swatches = new ArrayList<>();
            for (Theme t : group.getValue()) {
                ThemeSwatch swatch = new ThemeSwatch(a, t, t.id.equals(Ui.THEME.id));
                swatch.setTag("theme:" + t.id);
                swatch.setOnClickListener(v -> a.chooseTheme(t));
                swatches.add(swatch);
            }
            LinearLayout themes = Ui.column(a);
            Ui.grid(themes, across, swatches);
            body.addView(themes);
        }
    }

    /** Who made the pictures, icons and fonts: every res/raw/credits_*.txt there is. */
    private void showCredits() {
        StringBuilder all = new StringBuilder("The fonts are under the SIL Open Font License unless noted below.");
        for (String pack : new String[]{"anime", "metal", "gloss", "nature", "retro", "digital", "minecraft"}) {
            int id = a.getResources().getIdentifier("credits_" + pack, "raw", a.getPackageName());
            if (id == 0) continue;
            try (InputStream in = a.getResources().openRawResource(id)) {
                all.append("\n\n").append(new String(in.readAllBytes(), StandardCharsets.UTF_8).trim());
            } catch (IOException ignored) {
                // Packed inside the app, so this does not happen.
            }
        }
        // A dialog's message scrolls by itself.
        Ui.dialog(a).setTitle("Credits").setMessage(all).setPositiveButton("Close", null).show();
    }

    private void pickPack() {
        // Any type: file managers disagree about what a zip is called.
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            a.startActivityForResult(i, MainActivity.REQUEST_PACK);
        } catch (RuntimeException e) {
            a.toast("No file picker on this device");
        }
    }

    void importPack(Uri uri) {
        importButton.setEnabled(false);
        importButton.setText("Importing\u2026");
        // The application context, so a rotation meanwhile does not matter.
        Context app = a.getApplicationContext();
        a.run(() -> {
            try {
                return PackImport.run(app, uri);
            } catch (Exception e) {
                return new PackImport.Result(e);
            }
        }, result -> {
            importButton.setEnabled(true);
            importButton.setText(PackMinecraft.imported(a) ? "Import another pack" : "Import pack (.zip)");
            if (result.error != null) {
                Ui.dialog(a).setTitle("Pack not imported").setMessage(result.error)
                        .setPositiveButton("Close", null).show();
            } else if (result.missing.isEmpty()) {
                a.toast("Imported all " + result.found + " textures");
                wear();
            } else {
                Ui.dialog(a).setTitle("Pack imported").setMessage(result.found + " of "
                                + PackMinecraft.TEXTURES.size() + " textures found. Built-in art stands in for:\n\n"
                                + String.join("\n", result.missing))
                        .setPositiveButton("OK", null).setOnDismissListener(d -> wear()).show();
            }
        });
    }

    /** Shows the new textures: the block theme in use, or the daytime one. */
    private void wear() {
        if (a.isFinishing() || a.isDestroyed()) return;
        Theme wanted = Ui.THEME;
        if (!PackMinecraft.uses(wanted))
            for (Theme t : Themes.all()) if (t.id.equals("minecraft")) wanted = t;
        a.applyTheme(wanted);
    }

    private void removePack() {
        Context app = a.getApplicationContext();
        a.run(() -> PackImport.remove(app), () -> {
            a.toast("Textures removed");
            a.applyTheme(Ui.THEME);
        });
    }

    private View toggle(SharedPreferences prefs, String key, String off, String on) {
        Button b = Ui.button(a, prefs.getBoolean(key, false) ? on : off, "set:" + key, null);
        b.setOnClickListener(v -> {
            boolean now = !prefs.getBoolean(key, false);
            prefs.edit().putBoolean(key, now).apply();
            b.setText(now ? on : off);
        });
        return b;
    }

    /** A titled card of related buttons. */
    private View section(String title, String about, View... buttons) {
        LinearLayout card = Ui.card(a);
        TextView label = Ui.text(a, title, 18, Ui.PAPER);
        label.setTypeface(Ui.display(a), android.graphics.Typeface.BOLD);
        label.setPadding(Ui.dp(a, 4), 0, 0, Ui.dp(a, 2));
        card.addView(label);
        TextView note = Ui.note(a, about);
        note.setPadding(Ui.dp(a, 4), 0, 0, Ui.dp(a, 6));
        card.addView(note);
        card.addView(Ui.flow(a, buttons));
        return card;
    }

    /** Moves focus to the current theme's swatch and scrolls it into view. */
    void focusTheme() {
        root.post(() -> {
            View swatch = body.findViewWithTag("theme:" + Ui.THEME.id);
            if (swatch == null) return;
            swatch.requestFocus();
            swatch.requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, swatch.getWidth(), swatch.getHeight()), true);
        });
    }

    @Override String title() { return "Settings"; }

    @Override void refresh() {}
}
