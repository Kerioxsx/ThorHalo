package com.antonio.thorhalo.theme;

import java.util.HashMap;
import java.util.Map;

/** The skin that belongs to each theme id. */
public final class Skins {
    private static final Map<String, Skin> ALL = new HashMap<>();
    private static final Skin PLAIN = new Skin();

    static {
        SkinsAnime.add(ALL);
        SkinsMetal.add(ALL);
        SkinsGloss.add(ALL);
        SkinsNature.add(ALL);
        SkinsRetro.add(ALL);
        SkinsDigital.add(ALL);
        SkinsMinecraft.add(ALL);
    }

    private Skins() {}

    public static Skin of(Theme t) {
        Skin s = ALL.get(t.id);
        return s == null ? PLAIN : s;
    }
}
