package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.widget.Toast;
import com.antonio.thorhalo.auto.ButtonService;
import com.antonio.thorhalo.hud.Shell;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Setup for the AYN button. AYN's assistant stays on unless the user turns it off through a separate,
 * confirmed step, and ThorHalo's button is never switched off while AYN's is still off.
 */
final class AynButtonDialog {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    static void show(MainActivity a) {
        boolean on = ButtonService.enabled(a);
        boolean stockOff = ButtonService.stockDisabled(a);
        long seen = ButtonService.lastPress(a);
        String status = "ThorHalo on the AYN button: " + (on ? "on" : "off")
                + "\nAYN's assistant: " + (stockOff ? "TURNED OFF" : "on")
                + "\nLast press ThorHalo received: "
                + (seen == 0 ? "none yet" : DateFormat.getTimeFormat(a).format(seen));
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle("AYN button")
                .setMessage(status + "\n\n\"Keep both\" is the safe choice: AYN's assistant stays on.\n\n"
                        + "To get AYN's back: tap \"Restore AYN's\", then restart your Thor. Or open "
                        + "Settings > Apps > show system apps > AYN's dual screen assistant > Enable, then "
                        + "restart. Do this before uninstalling ThorHalo.");
        b.setPositiveButton("Restore AYN's", (d, w) -> restore(a));
        if (!stockOff) b.setNeutralButton("Experimental\u2026", (d, w) -> confirm(a));
        b.setNegativeButton(on ? "Close" : "Keep both", (d, w) -> {
            if (on) return;
            ButtonService.setEnabled(a, true);
            WORK.execute(() -> Dashboard.allowOverlay(a));
        });
        b.show();
    }

    /** Offered only after a press has arrived: otherwise nothing shows that ours would work. */
    private static void confirm(MainActivity a) {
        if (a.isFinishing()) return;
        if (!ButtonService.enabled(a) || ButtonService.lastPress(a) == 0) {
            new AlertDialog.Builder(a).setTitle("Press the AYN button first")
                    .setMessage("Choose \"Keep both\" and press the AYN button. AYN's assistant can only be "
                            + "turned off once ThorHalo has received a press.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        new AlertDialog.Builder(a).setTitle("Experimental: turn off AYN's assistant?")
                .setMessage("You LOSE these, and ThorHalo does not replace them:\n"
                        + "\u2022 Long press to turn the bottom screen off\n"
                        + "\u2022 AYN's screen mode effects\n"
                        + "\u2022 Waking a blanked screen\n"
                        + "\u2022 Other features of AYN's assistant\n\n"
                        + "Uninstalling ThorHalo does NOT turn AYN's back on: tap \"Restore AYN's\" first. "
                        + "If ThorHalo is force-stopped, the button does nothing until you open it again.\n\n"
                        + "From a computer: adb shell pm enable " + ButtonService.STOCK)
                .setPositiveButton("Turn it off", (d, w) -> replace(a))
                .setNegativeButton("Cancel", null).show();
    }

    private static void replace(MainActivity a) {
        WORK.execute(() -> {
            if (!Shell.ready()) {
                say(a, "Start Shizuku and allow ThorHalo first");
                return;
            }
            ButtonService.harden(a);
            if (!Dashboard.allowOverlay(a)) {
                say(a, "ThorHalo cannot draw on the second screen yet, so AYN's was left on");
                return;
            }
            Shell.run("pm", "disable-user", "--user", "0", ButtonService.STOCK);
            if (!ButtonService.stockDisabled(a)) {
                say(a, "Your Thor did not turn off AYN's assistant");
                return;
            }
            a.runOnUiThread(() -> {
                ButtonService.start(a);
                if (!a.isFinishing()) new AlertDialog.Builder(a).setTitle("Restart your Thor")
                        .setMessage("AYN's assistant is off. A copy that is already running stays until you "
                                + "restart. After the restart, press the AYN button.")
                        .setPositiveButton("OK", null).show();
            });
        });
    }

    /** ThorHalo's button is only switched off once AYN's assistant is confirmed on. */
    private static void restore(MainActivity a) {
        WORK.execute(() -> {
            if (ButtonService.stockDisabled(a) && Shell.ready()) {
                Shell.run("pm", "enable", ButtonService.STOCK);
            }
            boolean off = ButtonService.stockDisabled(a);
            a.runOnUiThread(() -> {
                if (off) {
                    openStockSettings(a);
                    return;
                }
                ButtonService.setEnabled(a, false);
                say(a, "AYN's assistant is on. Restart your Thor if the button does nothing.");
            });
        });
    }

    /** Without Shizuku, the system's own app page can turn AYN's assistant back on. */
    private static void openStockSettings(MainActivity a) {
        try {
            a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + ButtonService.STOCK)));
            say(a, "Tap Enable on this page, then restart your Thor");
        } catch (RuntimeException e) {
            say(a, "Start Shizuku, then tap Restore AYN's again");
        }
    }

    private static void say(MainActivity a, String s) {
        a.runOnUiThread(() -> Toast.makeText(a, s, Toast.LENGTH_LONG).show());
    }
}
