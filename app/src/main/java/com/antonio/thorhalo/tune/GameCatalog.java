package com.antonio.thorhalo.tune;

import android.content.Context;
import android.content.SharedPreferences;
import com.antonio.thorhalo.core.Preset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Five untested starting presets per game. Games the user adds are remembered. */
public final class GameCatalog {
    public static final class Entry {
        public String title, platform;
        public List<Preset> presets;
    }

    private static final String[][] GAMES = {
        {"Pokemon Brilliant Diamond", "Switch"},
        {"Pokemon Legends Arceus", "Switch"},
        {"Dragon Ball Sparking Zero", "PC or port"},
        {"Mewgenics", "PC or port"},
        {"Fortnite", "Android"},
        {"LittleBigPlanet", "PSP emulator"},
        {"Pokemon X", "3DS emulator"},
        {"Pokemon Y", "3DS emulator"},
        {"Pokemon Sun", "3DS emulator"},
        {"Pokemon Moon", "3DS emulator"},
        {"Pokemon Ultra Sun", "3DS emulator"},
        {"Pokemon Ultra Moon", "3DS emulator"},
        {"Pokemon Omega Ruby", "3DS emulator"},
        {"Pokemon Alpha Sapphire", "3DS emulator"},
        {"Pokemon Diamond", "DS emulator"},
        {"Pokemon Pearl", "DS emulator"},
        {"Pokemon Platinum", "DS emulator"},
        {"Pokemon HeartGold", "DS emulator"},
        {"Pokemon SoulSilver", "DS emulator"},
        {"Pokemon Black", "DS emulator"},
        {"Pokemon White", "DS emulator"},
        {"Pokemon Black 2", "DS emulator"},
        {"Pokemon White 2", "DS emulator"},
        {"Pokemon Let's Go Eevee", "Switch"},
        {"Pokemon Sword", "Switch"},
        {"Pokemon Violet", "Switch"},
        {"Pokemon Legends Z-A", "Switch"},
        {"Zelda Breath of the Wild", "Switch"},
        {"Cooking Mama Cookstar", "Switch"},
        {"The Escapists 2", "PC or port"},
        {"The Binding of Isaac Rebirth", "PC or port"},
        {"Plants vs Zombies Garden Warfare 2", "PC or port"},
        {"MiSide", "PC or port"},
        {"Cuphead", "PC or port"},
        {"CloverPit", "PC or port"},
        {"Stardew Valley", "PC or port"},
        {"Portal", "PC or port"},
        {"Portal 2", "PC or port"},
        {"Megabonk", "PC or port"},
        {"Road 96", "PC or port"},
        {"Dave the Diver", "PC or port"},
        {"Cult of the Lamb", "PC or port"},
        {"Burglin Gnomes", "PC or port"},
        {"Balatro", "PC or port"},
        {"Hollow Knight Silksong", "PC or port"},
        {"Terraria", "PC or port"},
        {"Dice A Million", "PC or port"},
        {"Raccoin", "PC or port"},
        {"Banana", "PC or port"},
        {"Roblox", "Android"},
        {"Asterwake", "Android"},
        {"Bayonetta", "Switch"},
        {"Slay the Spire 2", "PC or port"},
        {"Shift at Midnight", "PC or port"},
        {"ULTRAKILL", "PC or port"},
        {"Drunken Goddess Reflux", "PC or port"},
        {"Risk of Rain 2", "PC or port"},
        {"ReStory", "PC or port"},
        {"Schedule I", "PC or port"},
        {"PokeMMO", "Android"},
        {"Pokemon Outburst", "PC or port"},
        {"R.E.P.O.", "PC or port"},
        {"PokeRogue", "PC or port"},
        {"Celeste", "PC or port"},
        {"PokeBonk", "PC or port"},
        {"Minecraft", "PC or port"},
        {"Super Mario 3D World", "Switch"},
        {"Undertale", "PC or port"},
        {"Plants vs Zombies Replanted", "PC or port"},
        {"Doki Doki Literature Club", "PC or port"}
    };
    private static SharedPreferences custom;

    public static synchronized void init(Context c) {
        if (custom == null) custom = c.getApplicationContext().getSharedPreferences("custom_games", Context.MODE_PRIVATE);
    }

    public static synchronized void addCustom(String title) {
        String t = title.trim();
        if (custom == null || t.isEmpty()) return;
        for (Entry e : entries()) if (slug(e.title).equals(slug(t))) return;
        custom.edit().putString(slug(t), t).apply();
    }

    public static synchronized List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        for (String[] g : GAMES) out.add(entry(g[0], g[1]));
        if (custom != null) {
            for (Object t : custom.getAll().values()) out.add(entry(t.toString(), "Added by you"));
        }
        return out;
    }

    static Preset find(String id) {
        if (id == null || !id.startsWith("game.")) return null;
        for (Entry e : entries()) for (Preset p : e.presets) if (p.id.equals(id)) return p;
        return null;
    }

    private static String slug(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-");
    }

    private static Entry entry(String title, String platform) {
        Entry e = new Entry();
        e.title = title;
        e.platform = platform;
        e.presets = new ArrayList<>();
        String[] ids = {"saver", "cool", "balanced", "smooth", "max"};
        String[] names = {"Saver", "Cool", "Balanced", "Smooth", "Max"};
        for (int i = 0; i < 5; i++) {
            Preset p = new Preset();
            p.id = "game." + slug(title) + "." + ids[i];
            p.name = names[i];
            p.builtIn = true;
            boolean max = i == 4;
            p.values.put(Catalog.PEAK, i == 2 || max ? "120" : "60");
            p.values.put(Catalog.MIN, max ? "120" : "60");
            if (platform.equals("Android")) {
                p.values.put(Catalog.MODE, i < 2 ? "battery" : i == 2 ? "standard" : "performance");
                if (i < 2) p.values.put(Catalog.DOWNSCALE, i == 0 ? "0.7" : "0.8");
                p.values.put(Catalog.FPS, i == 0 ? "30" : max ? "120" : "60");
            }
            if (i == 1) p.values.put(Catalog.AYN_FAN, "1");
            if (i >= 3) {
                p.values.put(Catalog.AYN_PERF, "2");
                p.values.put(Catalog.AYN_FAN, "4");
            }
            p.description = hint(platform, i) + " Untested starting point.";
            e.presets.add(p);
        }
        return e;
    }

    private static String hint(String platform, int tier) {
        String screen = new String[]{"60 Hz to save power.", "60 Hz with the quiet fan (experimental).",
                "Screen free to use 60 to 120 Hz.", "Steady 60 Hz with AYN High mode (experimental).",
                "120 Hz with AYN High mode (experimental); most heat and drain."}[tier];
        int i = tier;
        if (platform.startsWith("3DS") || platform.startsWith("DS"))
            return screen + " Set in the emulator yourself: internal resolution " + new String[]{"1x", "2x", "3x", "3x", "4x"}[i] + ".";
        if (platform.startsWith("PSP"))
            return screen + " Set in the emulator yourself: rendering resolution " + new String[]{"1x", "2x", "3x", "3x", "4x"}[i] + ".";
        if (platform.equals("Switch"))
            return screen + " Set in the game app yourself: " + (i < 2 ? "Handheld mode, 30 fps limit." : "Docked mode, the game's own frame rate.");
        if (platform.equals("Android")) return screen + " Game Mode settings only work if the app supports them.";
        return screen + " Set the frame limit inside the game or its launcher.";
    }
}
