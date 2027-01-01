package com.antonio.thorhalo.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Updates, looks, bottom-screen choices and access, each in its own section. */
final class SettingsScreen extends Screen {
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
                Ui.button(a, "Restore everything", "restoreAll", v -> RestoreAll.show(a))));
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
