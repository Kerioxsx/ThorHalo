package com.antonio.thorhalo.auto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.audiofx.AudioEffect;

/** Tracks audio sessions that apps announce; used only when system-wide effects are refused. */
public final class AudioSessionReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        boolean open = AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(action);
        if (!open && !AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(action)) return;
        int session = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0);
        Context app = context.getApplicationContext();
        PendingResult result = goAsync();
        new android.os.Handler(AudioUpgradeImpl.background()).post(() -> {
            try {
                AudioUpgradeImpl.onSession(app, session, open);
            } finally {
                result.finish();
            }
        });
    }
}
