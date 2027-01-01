package com.antonio.thorhalo.hud;

import android.content.Context;
import android.content.SharedPreferences;
import com.antonio.thorhalo.ui.Dashboard;
import java.util.HashSet;
import java.util.Set;

/** Which games open the HUD by themselves. Off by default: some games use both screens. */
public final class Hud {
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("hud", Context.MODE_PRIVATE);
    }

    public static boolean auto(Context c, String pkg) {
        return pkg != null && prefs(c).getStringSet("auto", new HashSet<>()).contains(pkg);
    }

    public static void setAuto(Context c, String pkg, boolean on) {
        Set<String> s = new HashSet<>(prefs(c).getStringSet("auto", new HashSet<>()));
        if (on) s.add(pkg); else s.remove(pkg);
        prefs(c).edit().putStringSet("auto", s).apply();
    }

    public static String sessionPackage(Context c) {
        return c.getSharedPreferences("auto_session", Context.MODE_PRIVATE).getString("pkg", null);
    }

    /** Called by the watcher when a game starts. */
    public static void openIfWanted(Context c, String pkg) {
        if (auto(c, pkg)) Dashboard.openForGame(c);
    }
}
