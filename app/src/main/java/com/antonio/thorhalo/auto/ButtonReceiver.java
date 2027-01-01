package com.antonio.thorhalo.auto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Takes the AYN button when {@link ButtonService} is not running, and brings the service back. */
public final class ButtonReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!ButtonService.KEY_EVENT.equals(intent.getAction()) || ButtonService.listening) return;
        Context app = context.getApplicationContext();
        try {
            if (!ButtonService.enabled(app)) return;
            // Start only on release: starting on the press could lose the release in between.
            if (ButtonService.onKey(app, intent)) ButtonService.start(app);
        } catch (RuntimeException e) {
            Log.w("ThorHaloButton", "Press failed", e);
        }
    }
}
