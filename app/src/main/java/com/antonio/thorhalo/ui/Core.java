package com.antonio.thorhalo.ui;

import android.content.Context;
import com.antonio.thorhalo.auto.AudioUpgradeImpl;
import com.antonio.thorhalo.auto.GameAutoImpl;
import com.antonio.thorhalo.core.AudioUpgrade;
import com.antonio.thorhalo.core.GameAuto;
import com.antonio.thorhalo.core.Health;
import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.health.HealthImpl;
import com.antonio.thorhalo.tune.OptimizerImpl;

/** One shared instance of each implementation for every UI surface. */
final class Core {
    final Optimizer tune;
    final Health health;
    final AudioUpgrade audio;
    final GameAuto games;

    private static Core instance;

    private Core(Context c) {
        tune = new OptimizerImpl(c);
        health = new HealthImpl(c);
        audio = new AudioUpgradeImpl(c);
        games = new GameAutoImpl(c);
    }

    static synchronized Core get(Context c) {
        if (instance == null) instance = new Core(c.getApplicationContext());
        return instance;
    }
}
