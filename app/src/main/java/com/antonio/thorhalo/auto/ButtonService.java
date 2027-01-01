package com.antonio.thorhalo.auto;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import com.antonio.thorhalo.hud.Screens;
import com.antonio.thorhalo.hud.Shell;
import com.antonio.thorhalo.ui.Dashboard;

/**
 * Listens for the Thor firmware's AYN button broadcast and toggles the dashboard. While this service
 * is not running, {@link ButtonReceiver} takes the press instead.
 */
public final class ButtonService extends Service {
    static final String KEY_EVENT = "action.tcc.button.key.event";
    public static final String STOCK = "com.odin.dualscreen.assistant";
    private static final String TAG = "ThorHaloButton";
    /** True while the dynamic receiver is registered. Main thread only. */
    static boolean listening;
    private static boolean longPress;
    private static long lastRelease;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            onKey(ButtonService.this, i);
        }
    };

    /** Both receivers end up here. Main thread. Returns true when the event was a release. */
    static boolean onKey(Context c, Intent i) {
        if (i.getBooleanExtra("key_isLongPress", false) || i.getBooleanExtra("isLongPress", false)) {
            // Long press turns the bottom screen off or on. While AYN's assistant is on it does this itself.
            if (!longPress && i.getBooleanExtra("key_action_down", false) && stockDisabled(c))
                Screens.set(c, Screens.mode() == 0 ? 1 : 0);
            longPress = true;
        }
        if (i.getBooleanExtra("key_action_down", false)) return false;
        // Act on release; a long press is left to the system.
        boolean act = !longPress;
        longPress = false;
        long now = SystemClock.uptimeMillis();
        // One release must not toggle twice if it reaches both receivers.
        if (now - lastRelease < 200) return true;
        lastRelease = now;
        if (act) {
            c.getSharedPreferences("ayn_button", MODE_PRIVATE).edit()
                    .putLong("seen", System.currentTimeMillis()).apply();
            if (Screens.mode() != 0) Screens.set(c, 0);
            else Dashboard.toggle(c);
        }
        return true;
    }

    public static boolean enabled(Context c) {
        return c.getSharedPreferences("ayn_button", MODE_PRIVATE).getBoolean("on", false);
    }

    /** When the last AYN button press reached us, or 0. */
    public static long lastPress(Context c) {
        return c.getSharedPreferences("ayn_button", MODE_PRIVATE).getLong("seen", 0);
    }

    /** Whether AYN's assistant is turned off. Needs no Shizuku; false if this device has none. */
    public static boolean stockDisabled(Context c) {
        try {
            int state = c.getPackageManager().getApplicationEnabledSetting(STOCK);
            return state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences("ayn_button", MODE_PRIVATE).edit().putBoolean("on", on).apply();
        if (on) start(c);
        else c.stopService(new Intent(c, ButtonService.class));
    }

    public static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, ButtonService.class));
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not start", e);
        }
    }

    /**
     * Keeps Android from shutting the button listener out: battery exemption and overlay permission,
     * both of which also allow starting the service from the background. Blocks: background thread.
     */
    public static void harden(Context c) {
        if (!Shell.ready()) return;
        Shell.run("cmd", "deviceidle", "whitelist", "+" + c.getPackageName());
        Shell.run("appops", "set", c.getPackageName(), "SYSTEM_ALERT_WINDOW", "allow");
    }

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("button", "AYN button", NotificationManager.IMPORTANCE_MIN));
        foreground();
        IntentFilter filter = new IntentFilter(KEY_EVENT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        else registerReceiver(receiver, filter);
        listening = true;
        Context app = getApplicationContext();
        new Thread(() -> harden(app)).start();
    }

    private void foreground() {
        startForeground(7002, new Notification.Builder(this, "button")
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle("AYN button opens ThorHalo").build());
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        foreground();
        return START_STICKY;
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        if (enabled(this)) start(this);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onDestroy() {
        listening = false;
        unregisterReceiver(receiver);
        super.onDestroy();
    }
}
