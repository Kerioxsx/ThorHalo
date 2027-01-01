package com.antonio.thorhalo.auto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.tune.OptimizerImpl;

import java.util.List;

/** After a reboot or app update: restore original settings and resume the watcher / audio. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        Context app = context.getApplicationContext();
        if (ButtonService.enabled(app)) ButtonService.start(app);
        PendingResult result = goAsync();
        new Thread(() -> {
            try {
                new AudioUpgradeImpl(app);
                boolean needed = GameAutoImpl.prefs(app).getBoolean("watcher", false)
                        || AudioUpgradeImpl.wantsEffects()
                        || app.getSharedPreferences("auto_session", Context.MODE_PRIVATE).getString("pkg", null) != null
                        || app.getSharedPreferences("auto_session", Context.MODE_PRIVATE).getBoolean("pending", false);
                if (!needed) {
                    List<Optimizer.Change> active = new OptimizerImpl(app).activeChanges();
                    needed = active != null && !active.isEmpty();
                }
                if (needed) WatcherService.send(app, WatcherService.ACTION_BOOT, null);
            } catch (Throwable t) {
                Log.e("ThorHaloBoot", "Boot restore failed", t);
            } finally {
                result.finish();
            }
        }).start();
    }
}
