package com.antonio.thorhalo.ui;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;
import android.widget.Toast;
import com.antonio.thorhalo.hud.HudParse;
import com.antonio.thorhalo.hud.Shell;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Screen, sensor and AYN setting facts, copied to the clipboard only when asked. Nothing personal. */
final class DeviceReport {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    static void show(MainActivity a) {
        Toast.makeText(a, "Collecting\u2026", Toast.LENGTH_SHORT).show();
        Context c = a.getApplicationContext();
        WORK.execute(() -> {
            String report = build(c);
            a.runOnUiThread(() -> {
                c.getSystemService(ClipboardManager.class)
                        .setPrimaryClip(ClipData.newPlainText("ThorHalo report", report));
                if (!a.isFinishing()) new AlertDialog.Builder(a).setTitle("Copied. Paste it in the chat")
                        .setMessage(report).setPositiveButton("Close", null).show();
            });
        });
    }

    private static String build(Context c) {
        StringBuilder b = new StringBuilder("ThorHalo report\n" + Build.MODEL + ", Android " + Build.VERSION.RELEASE
                + "\nAccess: " + (!Shell.ready() ? "none" : Shell.usesAyn() ? "AYN service" : "Shizuku") + "\n");
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays()) {
            b.append("Display ").append(d.getDisplayId()).append(" now ").append(mode(d.getMode())).append("; has");
            for (Display.Mode m : d.getSupportedModes()) b.append(' ').append(mode(m));
            b.append('\n');
        }
        b.append("Last Hz tap: ").append(c.getSharedPreferences("display", Context.MODE_PRIVATE)
                .getString("log", "none")).append('\n');
        if (!Shell.ready()) return b.toString();
        section(b, "Settings", "settings list system | grep -iE 'refresh|fps|hz|abxy|controller|flip_button|fan|performance'");
        section(b, "Display votes", "dumpsys display | grep -iE 'PRIORITY_|mBaseModeId|mAppRequest|primaryRange|"
                + "appRequest|mUserPreferred' | head -n 30");
        section(b, "Thermal service", "dumpsys thermalservice | grep -E 'Temperature\\{' | head -n 8");
        section(b, "Zones", "for z in /sys/class/thermal/thermal_zone*; do t=; v=; read t < $z/type; "
                + "read v < $z/temp; case $t in cpu*|gpu*|skin*|batt*) echo \"$t=$v\";; esac; done 2>&1 | head -n 40");
        return b.length() > 12000 ? b.substring(0, 12000) : b.toString();
    }

    private static void section(StringBuilder b, String title, String script) {
        String out = Shell.run("sh", "-c", script).trim();
        b.append("\n[").append(title).append("]\n").append(out.isEmpty() ? "(nothing)" : out).append('\n');
    }

    private static String mode(Display.Mode m) {
        return String.format(Locale.US, "#%d %dx%d@%.2f", m.getModeId(), m.getPhysicalWidth(),
                m.getPhysicalHeight(), m.getRefreshRate());
    }
}
