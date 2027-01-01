package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.Context;
import com.antonio.thorhalo.auto.ButtonService;
import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.hud.Screens;
import com.antonio.thorhalo.hud.Shell;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Undoes what ThorHalo changed, for use before uninstalling. Android gives no hook on uninstall. */
final class RestoreAll {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    static void show(MainActivity a) {
        new AlertDialog.Builder(a).setTitle("Restore everything?")
                .setMessage("Reverts presets, puts back rest and Heat Guard settings, turns both screens on, "
                        + "turns off the watcher and ThorHalo's AYN button, and re-enables AYN's assistant. "
                        + "Do this before uninstalling.\n\nQuick toggles you flipped yourself stay as they are.")
                .setPositiveButton("Restore", (d, w) -> WORK.execute(() -> run(a)))
                .setNegativeButton("Cancel", null).show();
    }

    private static SharedPreferences prefs(Context c, String name) {
        return c.getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    private static void run(MainActivity a) {
        Context c = a.getApplicationContext();
        List<String> left = new ArrayList<>();
        Core core = Core.get(c);
        try {
            core.games.setWatcherEnabled(false);
        } catch (RuntimeException e) {
            left.add("The game watcher could not be stopped");
        }
        Screens.set(c, 0);
        if (!Shell.ready()) {
            left.add("No system access, so settings were not reverted. Start Shizuku and try again.");
        } else {
            for (Optimizer.Change change : core.tune.revertAll())
                if (!change.ok && !change.skipped) left.add(change.label + ": " + change.error);
            RestActivity.restoreNow(c);
            int fan = prefs(c, "heat").getInt("fan", -1);
            if (fan >= 0) Shell.run("settings", "put", "system", "fan_mode", String.valueOf(fan));
            prefs(c, "heat").edit().clear().commit();
            if (prefs(c, "power").getBoolean("restore5v", false)) {
                Shell.run("settings", "put", "system", "charging_limit_power_limit", "1");
                prefs(c, "power").edit().clear().commit();
            }
            if (prefs(c, "display").getBoolean("forced", false)) {
                Shell.run("cmd", "display", "clear-user-preferred-display-mode", "0");
                prefs(c, "display").edit().clear().commit();
            }
            if (ButtonService.stockDisabled(c)) Shell.run("pm", "enable", ButtonService.STOCK);
        }
        boolean stockOff = ButtonService.stockDisabled(c);
        // Ours stays on while AYN's is off, so the button is never left dead.
        if (stockOff) left.add("AYN's assistant is still off. Use the AYN button screen to restore it.");
        a.runOnUiThread(() -> {
            if (!stockOff) ButtonService.setEnabled(c, false);
            if (a.isFinishing()) return;
            new AlertDialog.Builder(a).setTitle(left.isEmpty() ? "Everything is restored" : "Not everything was restored")
                    .setMessage(left.isEmpty() ? "You can uninstall ThorHalo now. Restart your Thor first."
                            : String.join("\n", left))
                    .setPositiveButton("OK", null).show();
        });
    }
}
