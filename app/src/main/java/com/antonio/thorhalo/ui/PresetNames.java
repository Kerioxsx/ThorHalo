package com.antonio.thorhalo.ui;

import com.antonio.thorhalo.core.Preset;
import com.antonio.thorhalo.tune.GameCatalog;
import java.util.HashMap;
import java.util.Map;

/** Lets other pages recognise library presets, which live on the Library page. */
final class PresetNames {
    private PresetNames() {}

    /** Preset id to "Game: preset name". */
    static Map<String, String> library() {
        Map<String, String> names = new HashMap<>();
        for (GameCatalog.Entry e : GameCatalog.entries()) {
            for (Preset p : e.presets) names.put(p.id, e.title + ": " + p.name);
        }
        return names;
    }
}
