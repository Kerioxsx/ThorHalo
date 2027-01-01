package com.antonio.thorhalo.theme;

import android.content.Context;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every theme, and which one is chosen. The app and the bottom screen share the choice. */
public final class Themes {
    public static final Theme ANGEL = new Theme("angel", "Angel", false, 0xFF0B0B0D, 0xFFD8D5CE, 0xFFF1EFEA,
            0xFFC4C1BA, 0xFFFFFFFF, 0xB82C2C36, 0xD00E0E13, 0xB3FFFFFF, 0xFFFFB4A8, null);

    private static final List<Theme> ALL;

    static {
        List<Theme> all = new ArrayList<>();
        all.add(ANGEL);
        all.addAll(PackAnime.themes());
        all.addAll(PackMetal.themes());
        all.addAll(PackNature.themes());
        all.addAll(PackRetro.themes());
        ALL = Collections.unmodifiableList(all);
    }

    private Themes() {}

    public static List<Theme> all() { return ALL; }

    public static Theme current(Context c) {
        String id = c.getSharedPreferences("look", Context.MODE_PRIVATE).getString("theme", "angel");
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return ANGEL;
    }

    public static void choose(Context c, Theme t) {
        c.getSharedPreferences("look", Context.MODE_PRIVATE).edit().putString("theme", t.id).apply();
    }
}
