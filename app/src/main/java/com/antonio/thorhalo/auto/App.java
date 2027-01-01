package com.antonio.thorhalo.auto;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** Brings the AYN button listener back whenever ThorHalo is opened, for example after a force stop. */
public final class App extends Application implements Application.ActivityLifecycleCallbacks {
    @Override public void onCreate() {
        super.onCreate();
        // Not started here: a process woken by the button must let ButtonReceiver see the release.
        registerActivityLifecycleCallbacks(this);
        com.antonio.thorhalo.hud.Shell.init(this);
        // Only when opened normally: RestActivity saves its own values again when it starts.
        com.antonio.thorhalo.ui.RestActivity.recover(this);
    }

    @Override public void onActivityResumed(Activity a) {
        com.antonio.thorhalo.hud.Screens.recover(this);
        if (!ButtonService.listening && ButtonService.enabled(this)) ButtonService.start(this);
    }

    @Override public void onActivityCreated(Activity a, Bundle b) { }
    @Override public void onActivityStarted(Activity a) { }
    @Override public void onActivityPaused(Activity a) { }
    @Override public void onActivityStopped(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { }
}
