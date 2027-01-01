package com.antonio.thorhalo.auto;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Process;
import android.provider.Settings;

import com.antonio.thorhalo.core.GameAuto;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * games() lists every user-installed launchable app: assigned ones first, then detected games and
 * emulators, then the rest, so any title can be chosen. presetId/audioProfile are null when unset.
 */
public final class GameAutoImpl implements GameAuto {
    private static final String[] EMULATORS = {
            "org.ppsspp.", "org.dolphinemu.", "com.retroarch", "xyz.aethersx2.", "me.magnum.melonds",
            "org.citra.", "io.github.lime3ds", "org.azahar_emu", "com.github.stenzek.duckstation",
            "com.flycast.", "org.yuzu.", "dev.eden.", "info.cemu.", "org.vita3k.", "com.winlator",
            "org.mupen64plusae.", "com.dsemu.drastic", "gamehub", "com.limelight"};

    private final Context context;
    // The watcher asks every few seconds; assignments only change in assign().
    private static Map<String, Game> autoCache;

    public GameAutoImpl(Context context) { this.context = context.getApplicationContext(); }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("auto_games", Context.MODE_PRIVATE);
    }

    /** The saved assignment for a package, or null. */
    static Game assignment(Context c, String pkg) {
        String json = prefs(c).getString("g:" + pkg, null);
        if (json == null) return null;
        try {
            JSONObject o = new JSONObject(json);
            Game g = new Game();
            g.packageName = pkg;
            g.label = pkg;
            g.presetId = o.has("preset") ? o.getString("preset") : null;
            g.audioProfile = o.has("audio") ? o.getString("audio") : null;
            g.autoStart = o.optBoolean("auto");
            return g;
        } catch (JSONException e) {
            return null;
        }
    }

    static synchronized Map<String, Game> autoGames(Context c) {
        if (autoCache != null) return autoCache;
        Map<String, Game> out = new HashMap<>();
        for (String key : prefs(c).getAll().keySet()) {
            if (!key.startsWith("g:")) continue;
            Game g = assignment(c, key.substring(2));
            if (g != null && g.autoStart) out.put(g.packageName, g);
        }
        autoCache = Collections.unmodifiableMap(out);
        return autoCache;
    }

    static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    @Override public List<Game> games() {
        PackageManager pm = context.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String, Game> found = new HashMap<>();
        Map<String, Integer> rank = new HashMap<>();
        for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            ApplicationInfo a = r.activityInfo.applicationInfo;
            String pkg = a.packageName;
            if (pkg.equals(context.getPackageName()) || found.containsKey(pkg)) continue;
            Game saved = assignment(context, pkg);
            boolean game = isGame(a);
            boolean system = (a.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            if (saved == null && !game && system) continue;
            Game g = saved != null ? saved : new Game();
            g.packageName = pkg;
            g.label = pm.getApplicationLabel(a).toString();
            found.put(pkg, g);
            rank.put(pkg, saved != null ? 0 : game ? 1 : 2);
        }
        List<Game> out = new ArrayList<>(found.values());
        out.sort((x, y) -> {
            int d = rank.get(x.packageName) - rank.get(y.packageName);
            return d != 0 ? d : x.label.compareToIgnoreCase(y.label);
        });
        return out;
    }

    @SuppressWarnings("deprecation")
    private static boolean isGame(ApplicationInfo a) {
        if (a.category == ApplicationInfo.CATEGORY_GAME || (a.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return true;
        for (String e : EMULATORS) if (a.packageName.contains(e)) return true;
        return false;
    }

    /** A null preset, null audio and autoStart=false removes the assignment. */
    @Override public void assign(String packageName, String presetId, String audioProfile, boolean autoStart) {
        if (packageName == null) return;
        SharedPreferences.Editor edit = prefs(context).edit();
        if (presetId == null && audioProfile == null && !autoStart) {
            edit.remove("g:" + packageName);
        } else {
            try {
                JSONObject o = new JSONObject();
                o.putOpt("preset", presetId);
                o.putOpt("audio", audioProfile);
                o.put("auto", autoStart);
                edit.putString("g:" + packageName, o.toString());
            } catch (JSONException e) {
                return;
            }
        }
        edit.apply();
        synchronized (GameAutoImpl.class) { autoCache = null; }
        if (watcherEnabled()) WatcherService.send(context, WatcherService.ACTION_REFRESH, null);
    }

    @Override public boolean hasUsageAccess() { return hasUsageAccess(context); }

    static boolean hasUsageAccess(Context c) {
        AppOpsManager ops = c.getSystemService(AppOpsManager.class);
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(),
                c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    @Override public Intent usageAccessSettings() {
        return new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    @Override public void setWatcherEnabled(boolean on) {
        prefs(context).edit().putBoolean("watcher", on).apply();
        if (on || WatcherService.isRunning()) WatcherService.send(context, WatcherService.ACTION_REFRESH, null);
    }

    @Override public boolean watcherEnabled() { return prefs(context).getBoolean("watcher", false); }

    /** Applies the game's assigned preset and audio (even without autoStart), then opens it. */
    @Override public void launch(String packageName) {
        Intent i = context.getPackageManager().getLaunchIntentForPackage(packageName);
        if (i == null) return;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (assignment(context, packageName) == null) {
            context.startActivity(i);
            return;
        }
        WatcherService.send(context, WatcherService.ACTION_LAUNCH, packageName);
        // Games read render scale as they start, so give the preset a head start.
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            try {
                context.startActivity(i);
            } catch (RuntimeException e) {
                android.util.Log.w("ThorHalo", "Could not launch " + packageName, e);
            }
        }, 1200);
    }
}
