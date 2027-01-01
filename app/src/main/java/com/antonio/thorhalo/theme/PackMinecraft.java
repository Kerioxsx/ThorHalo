package com.antonio.thorhalo.theme;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Two block-world looks. Their textures come from the user's own Minecraft pack once imported; until then, and for
 * anything that pack lacks, the app's own original pixel art (tx_mc_*) stands in.
 */
public final class PackMinecraft {
    /** Every texture the skins draw: the only files an import may write. Names are relative to textures/. */
    public static final List<String> TEXTURES = Collections.unmodifiableList(Arrays.asList(
            "block/grass_block_side_overlay", "block/grass_block_top", "block/dirt", "block/stone",
            "block/coal_ore", "block/iron_ore", "block/gold_ore", "block/diamond_ore", "block/redstone_ore",
            "block/oak_log", "block/oak_leaves", "block/short_grass", "block/poppy", "block/dandelion",
            "block/netherrack", "block/nether_bricks", "block/blackstone", "block/polished_blackstone_bricks",
            "block/gilded_blackstone", "block/lava_still", "block/magma", "block/glowstone",
            "block/nether_gold_ore", "block/nether_quartz_ore", "block/crimson_nylium_side", "block/crimson_fungus",
            "item/diamond_sword", "item/diamond_pickaxe", "item/diamond",
            "item/golden_sword", "item/golden_axe", "item/blaze_powder",
            "gui/sprites/widget/button", "gui/sprites/widget/button_highlighted",
            "gui/sprites/container/slot", "gui/sprites/hud/hotbar_selection",
            "gui/sprites/hud/experience_bar_background", "gui/sprites/hud/experience_bar_progress",
            "gui/sprites/hud/heart/container", "gui/sprites/hud/heart/full", "gui/sprites/hud/heart/half",
            "environment/celestial/sun"));

    private PackMinecraft() {}

    static List<Theme> themes() {
        List<Theme> l = new ArrayList<>();
        l.add(new Theme("minecraft", "Minecraft", false, 0xFF2B559F, 0xFF6FA0E8, 0xFFFFFFFF, 0xFFEDEDED, 0xFF86E04A,
                0xF23D2C1E, 0xF22B1F15, 0xFF120C08, 0xFFFFB0A0, (c, w, h, p) -> plain(c, w, h, p, 0xFF5B9A3C, 0xFF5A3E28)));
        l.add(new Theme("nether", "Nether", false, 0xFF2A0A0A, 0xFFD2481A, 0xFFFFF3E6, 0xFFEBCDB8, 0xFFFFA030,
                0xF22A171B, 0xF21C0E12, 0xFF0E0608, 0xFFFFC07A, (c, w, h, p) -> plain(c, w, h, p, 0xFFE8701C, 0xFF7A2E0C)));
        return l;
    }

    /** True for the themes that draw with Minecraft textures. */
    public static boolean uses(Theme t) { return t.id.equals("minecraft") || t.id.equals("nether"); }

    /** True once the user has imported a pack. */
    public static boolean imported(Context c) { return Kit.packFolder(c).isDirectory(); }

    /** Call after the imported files change. */
    public static void reload() {
        Kit.forget();
        SkinsMinecraft.forget();
    }

    /** Animated textures are tall strips of square frames; this is the first one. */
    public static Bitmap firstFrame(Bitmap b) {
        return b.getHeight() > b.getWidth() && b.getHeight() % b.getWidth() == 0
                ? Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getWidth()) : b;
    }

    /** Ground line only; the skins paint the real scene. */
    private static void plain(Canvas c, float w, float h, Paint p, int top, int below) {
        p.reset();
        p.setColor(below);
        c.drawRect(0, h * 0.6f, w, h, p);
        p.setColor(top);
        c.drawRect(0, h * 0.6f, w, h * 0.62f, p);
    }
}
