package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
import android.widget.Toast;
import com.antonio.thorhalo.hud.Shell;

/** Consent for using AYN's built-in root service instead of Shizuku. Off until the user allows it. */
final class AynAccessDialog {
    static void show(MainActivity a) {
        Shell.init(a);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle("Use without Shizuku");
        if (Shell.aynAllowed()) {
            b.setMessage("ThorHalo is allowed to use AYN's built-in service. When Shizuku is running and "
                    + "allowed, Shizuku is used instead.");
            b.setPositiveButton("Turn off", (d, w) -> {
                Shell.setAynAllowed(false);
                a.toast("AYN service access is off");
            });
            b.setNegativeButton("Close", null);
        } else if (!Shell.aynPresent()) {
            b.setMessage("This firmware does not offer AYN's built-in service, so Shizuku is needed.");
            b.setPositiveButton("OK", null);
        } else {
            b.setMessage("Your Thor's firmware includes a service that runs commands as root, the highest "
                    + "level of access on the device.\n\nIf you allow it, ThorHalo can work without Shizuku, "
                    + "also after a restart. This gives ThorHalo root-level command access. ThorHalo uses it "
                    + "only for its own features, such as tuning, brightness and dashboard controls.\n\n"
                    + "Allow this only if you trust this copy of ThorHalo. You can turn it off here at any "
                    + "time. Shizuku remains an alternative with less access.");
            b.setPositiveButton("Allow root access", (d, w) -> allow(a));
            b.setNegativeButton("Cancel", null);
        }
        b.show();
    }

    private static void allow(MainActivity a) {
        Shell.setAynAllowed(true);
        new Thread(() -> {
            boolean works = Shell.verifyAyn();
            if (!works) Shell.setAynAllowed(false);
            a.runOnUiThread(() -> Toast.makeText(a, works ? "Done. ThorHalo now works without Shizuku."
                    : "AYN's service did not answer, so it was left off. Use Shizuku.", Toast.LENGTH_LONG).show());
        }, "halo-ayn-allow").start();
    }
}
