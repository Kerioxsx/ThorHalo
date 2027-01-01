package com.antonio.thorhalo.auto;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.audiofx.AudioEffect;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import com.antonio.thorhalo.core.GameAuto;
import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.tune.OptimizerImpl;

import java.util.List;
import java.util.Map;

/**
 * Foreground service: watches for assigned games, applies/reverts preset and audio, guards
 * temperature, and keeps audio effects alive. All state is confined to the worker thread.
 */
public final class WatcherService extends Service {
    static final String ACTION_REFRESH = "com.antonio.thorhalo.auto.REFRESH";
    static final String ACTION_LAUNCH = "com.antonio.thorhalo.auto.LAUNCH";
    static final String ACTION_REVERT = "com.antonio.thorhalo.auto.REVERT";
    static final String ACTION_BOOT = "com.antonio.thorhalo.auto.BOOT";
    private static final String EXTRA_PACKAGE = "package";

    private static final String TAG = "ThorHaloWatcher", CHANNEL = "watcher", COOL = "cool";
    private static final int NOTE_ID = 7001;
    private static final long POLL_MS = 5_000, NO_ACCESS_MS = 30_000, LEAVE_GRACE_MS = 6_000,
            LAUNCH_GRACE_MS = 45_000, RETRY_MIN_MS = 15_000, RETRY_MAX_MS = 10 * 60_000;

    private static volatile boolean running;

    private HandlerThread thread;
    private Handler worker;
    private PowerManager power;
    private Optimizer optimizer;
    private VisibleApps visible;
    private BroadcastReceiver screenReceiver, sessionReceiver;
    private PowerManager.OnThermalStatusChangedListener thermalListener;

    // Worker-thread state. The session is mirrored to prefs so a restart can still revert it.
    private String sessionPkg;
    private boolean manualSession, seen, appliedPreset, thermalTripped;
    private long lastVisibleAt, sessionStartedAt, retryDelay = RETRY_MIN_MS, nextRetryAt;
    private String suppressedPkg, title = "ThorHalo", detail = "Starting", posted;
    private int processedStartId;

    static boolean isRunning() { return running; }

    static void send(Context c, String action, String pkg) {
        Intent i = new Intent(c, WatcherService.class).setAction(action);
        if (pkg != null) i.putExtra(EXTRA_PACKAGE, pkg);
        try {
            c.startForegroundService(i);
        } catch (RuntimeException e) { // background start not allowed
            Log.w(TAG, "Could not start watcher", e);
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        power = getSystemService(PowerManager.class);
        visible = new VisibleApps(this);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Game automation", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        startForeground(NOTE_ID, notification());

        thread = new HandlerThread("thorhalo-watcher");
        thread.start();
        worker = new Handler(thread.getLooper());
        worker.post(() -> {
            SharedPreferences p = state();
            sessionPkg = p.getString("pkg", null);
            manualSession = p.getBoolean("manual", false);
            appliedPreset = p.getBoolean("applied", false);
            thermalTripped = p.getBoolean("thermal", false);
            if (sessionPkg != null) {
                seen = true;
                lastVisibleAt = sessionStartedAt = SystemClock.elapsedRealtime();
                GameAuto.Game g = GameAutoImpl.assignment(this, sessionPkg);
                if (g != null) AudioUpgradeImpl.setOverride(g.audioProfile);
            }
        });

        screenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                // Screen off: one more check after the grace period, then tick() stops polling.
                schedule(Intent.ACTION_SCREEN_OFF.equals(i.getAction()) ? LEAVE_GRACE_MS + 500 : 500);
            }
        };
        IntentFilter screen = new IntentFilter(Intent.ACTION_SCREEN_ON);
        screen.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenReceiver, screen);

        sessionReceiver = new AudioSessionReceiver();
        IntentFilter audio = new IntentFilter(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);
        audio.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(sessionReceiver, audio, Context.RECEIVER_EXPORTED);
        else registerReceiver(sessionReceiver, audio);

        thermalListener = status -> onThermal(status);
        power.addThermalStatusListener(worker::post, thermalListener);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTE_ID, notification());
        String action = intent == null || intent.getAction() == null ? ACTION_REFRESH : intent.getAction();
        String pkg = intent == null ? null : intent.getStringExtra(EXTRA_PACKAGE);
        worker.post(() -> {
            processedStartId = startId;
            try {
                handle(action, pkg);
            } catch (Throwable t) {
                Log.e(TAG, "Command failed: " + action, t);
            }
            schedule(0);
        });
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        running = false;
        unregisterReceiver(screenReceiver);
        unregisterReceiver(sessionReceiver);
        power.removeThermalStatusListener(thermalListener);
        worker.removeCallbacksAndMessages(null);
        thread.quitSafely();
        super.onDestroy();
    }

    private final Runnable tick = () -> {
        try {
            tick();
        } catch (Throwable t) {
            Log.e(TAG, "Watch failed", t);
            schedule(NO_ACCESS_MS);
        }
    };

    private void schedule(long delayMs) {
        worker.removeCallbacks(tick);
        worker.postDelayed(tick, delayMs);
    }

    private SharedPreferences state() { return getSharedPreferences("auto_session", MODE_PRIVATE); }

    private void saveSession() {
        state().edit().putString("pkg", sessionPkg).putBoolean("manual", manualSession)
                .putBoolean("applied", appliedPreset).putBoolean("thermal", thermalTripped).apply();
    }

    private Optimizer optimizer() {
        if (optimizer == null) optimizer = new OptimizerImpl(getApplicationContext());
        return optimizer;
    }

    private void handle(String action, String pkg) {
        AudioUpgradeImpl audio = new AudioUpgradeImpl(this); // initialises shared audio state
        switch (action) {
            case ACTION_LAUNCH: {
                GameAuto.Game g = pkg == null ? null : GameAutoImpl.assignment(this, pkg);
                if (g == null) break;
                suppressedPkg = null;
                if (!pkg.equals(sessionPkg)) start(g, true);
                else { manualSession = true; sessionStartedAt = SystemClock.elapsedRealtime(); saveSession(); }
                break;
            }
            case ACTION_REVERT: {
                suppressedPkg = sessionPkg; // don't re-apply until this game has been left
                if (sessionPkg == null) {
                    audio.off();
                    appliedPreset = true;
                }
                end("Reverted");
                break;
            }
            case ACTION_BOOT:
                sessionPkg = null;
                appliedPreset = false;
                thermalTripped = false;
                manualSession = false;
                AudioUpgradeImpl.setOverride(null);
                saveSession();
                state().edit().putBoolean("pending", true).apply();
                restoreOriginals();
                break;
            default:
                AudioUpgradeImpl.restore();
        }
    }

    private void tick() {
        long now = SystemClock.elapsedRealtime();
        boolean watching = GameAutoImpl.prefs(this).getBoolean("watcher", false);
        boolean access = GameAutoImpl.hasUsageAccess(this);
        Map<String, GameAuto.Game> auto = watching ? GameAutoImpl.autoGames(this) : null;
        boolean pending = state().getBoolean("pending", false);
        if (pending && now >= nextRetryAt) pending = !restoreOriginals();

        if (sessionPkg != null && !manualSession && (auto == null || !auto.containsKey(sessionPkg))) {
            end("Automation turned off for this game");
        }

        boolean needUsage = sessionPkg != null || suppressedPkg != null || (auto != null && !auto.isEmpty());
        if (access && needUsage) {
            visible.update();
            if (suppressedPkg != null && !visible.isVisible(suppressedPkg)) suppressedPkg = null;
            if (sessionPkg != null) {
                if (visible.isVisible(sessionPkg)) {
                    seen = true;
                    lastVisibleAt = now;
                } else if (seen ? now - lastVisibleAt >= LEAVE_GRACE_MS : now - sessionStartedAt >= LAUNCH_GRACE_MS) {
                    end("Game closed, settings reverted");
                }
            }
            // Keep the current game while it stays visible; otherwise take the latest resumed one.
            if (auto != null && (sessionPkg == null || (seen && !visible.isVisible(sessionPkg)))) {
                GameAuto.Game best = null;
                for (GameAuto.Game g : auto.values()) {
                    if (g.packageName.equals(suppressedPkg) || !visible.isVisible(g.packageName)) continue;
                    if (best == null || visible.resumedAt(g.packageName) > visible.resumedAt(best.packageName)) best = g;
                }
                if (best != null) start(best, false);
            }
        }

        if (sessionPkg == null) {
            if (watching) {
                title = "ThorHalo is watching for games";
                detail = !access ? "Usage access is needed before games can be detected"
                        : pending ? "Waiting for Shizuku to restore your original settings"
                        : auto.isEmpty() ? "No games are set to start automatically" : "Presets start when a chosen game opens";
            } else if (pending) {
                title = "Original settings not restored yet";
                detail = "Start Shizuku; ThorHalo will retry, or tap Revert";
            } else if (AudioUpgradeImpl.wantsEffects()) {
                title = "ThorHalo audio upgrade is on";
                detail = new AudioUpgradeImpl(this).activeProfile() + " profile";
            } else {
                stopSelfResult(processedStartId);
                return;
            }
        }
        // Re-posting an unchanged notification every poll would keep waking System UI.
        if (!(title + '\n' + detail).equals(posted)) post();

        // Poll only while there is something to detect and a screen is on.
        if (!power.isInteractive()) return;
        if (access && needsPolling(watching, auto)) schedule(POLL_MS);
        else if (pending) schedule(Math.max(1000, nextRetryAt - SystemClock.elapsedRealtime()));
        else if (!access && (watching || sessionPkg != null)) schedule(NO_ACCESS_MS);
    }

    private boolean needsPolling(boolean watching, Map<String, GameAuto.Game> auto) {
        return sessionPkg != null || suppressedPkg != null || (watching && auto != null && !auto.isEmpty());
    }

    private void start(GameAuto.Game g, boolean manual) {
        if (sessionPkg != null && g.presetId == null) end("Switched game");
        sessionPkg = g.packageName;
        manualSession = manual;
        seen = !manual;
        lastVisibleAt = sessionStartedAt = SystemClock.elapsedRealtime();
        boolean hot = power.getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_SEVERE;
        String preset = hot ? COOL : g.presetId;
        thermalTripped = hot;
        title = GameAutoImpl.label(this, sessionPkg);
        AudioUpgradeImpl.setOverride(g.audioProfile);
        if (preset != null) {
            appliedPreset = true;
            saveSession(); // before applying, so a crash mid-apply is still reverted
            detail = applyPreset(preset, sessionPkg);
            state().edit().putBoolean("pending", false).apply();
        } else {
            detail = "Audio profile only";
        }
        if (g.audioProfile != null) detail += "\nAudio: " + g.audioProfile;
        if (hot) detail = "Device is very hot, using the cool preset\n" + detail;
        saveSession();
        com.antonio.thorhalo.hud.Hud.openIfWanted(this, sessionPkg);
    }

    /** Applies a preset and describes exactly what changed or failed. */
    private String applyPreset(String id, String pkg) {
        try {
            List<Optimizer.Change> changes = optimizer().apply(id, pkg);
            if (changes == null || changes.isEmpty()) return "Preset " + id + ": nothing was changed";
            StringBuilder b = new StringBuilder("Preset " + id);
            for (Optimizer.Change c : changes) {
                b.append('\n').append(c.label).append(": ");
                if (c.ok) b.append(c.before).append(" → ").append(c.after);
                else b.append(c.skipped ? "skipped" : "failed").append(c.error == null ? "" : " (" + c.error + ")");
            }
            return b.toString();
        } catch (Throwable t) {
            Log.e(TAG, "Apply failed", t);
            return "Preset " + id + " could not be applied";
        }
    }

    private void end(String why) {
        boolean revert = appliedPreset;
        sessionPkg = null;
        manualSession = false;
        appliedPreset = false;
        thermalTripped = false;
        AudioUpgradeImpl.setOverride(null);
        saveSession();
        title = "ThorHalo";
        detail = why;
        if (revert) {
            state().edit().putBoolean("pending", true).apply();
            retryDelay = RETRY_MIN_MS;
            restoreOriginals();
        }
    }

    /** True once nothing is left applied; otherwise stays pending and backs off. */
    private boolean restoreOriginals() {
        boolean done = false;
        try {
            List<Optimizer.Change> active = optimizer().activeChanges();
            if (active != null && !active.isEmpty()) {
                optimizer().revertAll();
                active = optimizer().activeChanges();
            }
            done = active == null || active.isEmpty();
        } catch (Throwable t) {
            Log.e(TAG, "Revert failed", t);
        }
        if (done) {
            state().edit().putBoolean("pending", false).apply();
            retryDelay = RETRY_MIN_MS;
            nextRetryAt = 0;
        } else {
            nextRetryAt = SystemClock.elapsedRealtime() + retryDelay;
            retryDelay = Math.min(RETRY_MAX_MS, retryDelay * 2);
        }
        return done;
    }

    private void onThermal(int status) {
        if (status < PowerManager.THERMAL_STATUS_SEVERE || thermalTripped) return;
        try {
            String active = optimizer().activePresetId();
            if (sessionPkg == null && (active == null || COOL.equals(active))) return;
            if (sessionPkg != null) {
                thermalTripped = true;
                appliedPreset = true;
                saveSession();
            }
            detail = "Device is very hot, switched to the cool preset\n" + applyPreset(COOL, sessionPkg);
            post();
        } catch (Throwable t) {
            Log.e(TAG, "Thermal guard failed", t);
        }
    }

    private void post() {
        posted = title + '\n' + detail;
        getSystemService(NotificationManager.class).notify(NOTE_ID, notification());
    }

    private Notification notification() {
        PendingIntent revert = PendingIntent.getForegroundService(this, 1,
                new Intent(this, WatcherService.class).setAction(ACTION_REVERT),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        int newline = detail.indexOf('\n');
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle(title)
                .setContentText(newline < 0 ? detail : detail.substring(0, newline))
                .setStyle(new Notification.BigTextStyle().bigText(detail))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, "Revert", revert).build());
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (open != null) b.setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE));
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }
}
