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
        all.addAll(PackMinecraft.themes());
        ALL = Collections.unmodifiableList(all);
    }

    private Themes() {}

    public static List<Theme> all() { return ALL; }

    /** The same themes, under the headings the picker shows. */
    public static java.util.Map<String, List<Theme>> groups() {
        java.util.Map<String, List<Theme>> groups = new java.util.LinkedHashMap<>();
        List<Theme> anime = new ArrayList<>();
        anime.add(ANGEL);
        anime.addAll(PackAnime.themes());
        String[] names = {"Angel & anime", "Chrome & glass", "Nature & sky", "Retro & digital", "Minecraft"};
        List<List<Theme>> packs = new ArrayList<>();
        packs.add(anime);
        packs.add(PackMetal.themes());
        packs.add(PackNature.themes());
        packs.add(PackRetro.themes());
        packs.add(PackMinecraft.themes());
        // Looked up by id, so these are the very objects all() hands out.
        for (int i = 0; i < names.length; i++) {
            List<Theme> group = new ArrayList<>();
            for (Theme wanted : packs.get(i))
                for (Theme t : ALL) if (t.id.equals(wanted.id)) group.add(t);
            groups.put(names[i], group);
        }
        return groups;
    }

    public static Theme current(Context c) {
        String id = c.getSharedPreferences("look", Context.MODE_PRIVATE).getString("theme", "angel");
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return ANGEL;
    }

    public static void choose(Context c, Theme t) {
        c.getSharedPreferences("look", Context.MODE_PRIVATE).edit().putString("theme", t.id).apply();
    }
}
