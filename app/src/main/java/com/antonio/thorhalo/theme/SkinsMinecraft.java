package com.antonio.thorhalo.theme;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.HashMap;
import java.util.Map;

final class SkinsMinecraft {
    private static final Map<String, Bitmap> READY = new HashMap<>();

    static void add(Map<String, Skin> skins) {
        skins.put("minecraft", new Overworld());
        skins.put("nether", new Nether());
    }

    static void forget() {
        synchronized (READY) { READY.clear(); }
    }

    /** The imported texture or our own stand-in, prepared once: first frame, tint and the size the layout expects. */
    private static Bitmap tex(Kit k, String name) {
        synchronized (READY) {
            Bitmap b = READY.get(name);
            if (b != null) return b;
            b = k.bitmap("mc:" + name);
            boolean own = b == null;
            if (own) b = k.bitmap("tx_mc_" + name.substring(name.lastIndexOf('/') + 1));
            if (b == null) return null;
            b = PackMinecraft.firstFrame(b);
            if (name.endsWith("/sun")) {
                // The pack's sun sits in the middle quarter of a black glow.
                int q = b.getWidth() / 4;
                if (!own) b = Bitmap.createBitmap(b, (b.getWidth() - q) / 2, (b.getHeight() - q) / 2, q, q);
            } else if (name.endsWith("grass_block_top") || name.endsWith("_overlay") || name.endsWith("short_grass")) {
                b = tint(b, 0xFF7CC656);
            } else if (name.endsWith("_leaves")) {
                b = tint(b, 0xFF5FA83A);
            } else if (name.startsWith("gui/")) {
                // High-resolution packs: bring interface sprites back to the size their borders are measured in.
                int w = name.contains("/widget/button") ? (own ? 32 : 200) : name.contains("experience") ? 182
                        : name.contains("selection") ? 24 : name.endsWith("slot") ? 18 : 9;
                if (b.getWidth() > w)
                    b = Bitmap.createScaledBitmap(b, w, Math.max(1, b.getHeight() * w / b.getWidth()), false);
            }
            READY.put(name, b);
            return b;
        }
    }

    private static Bitmap tint(Bitmap from, int color) {
        Bitmap to = Bitmap.createBitmap(from.getWidth(), from.getHeight(), Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setColorFilter(new LightingColorFilter(color, 0));
        new Canvas(to).drawBitmap(from, 0, 0, p);
        return to;
    }

    /** Pixel drawing shared by both worlds. Everything snaps to whole pixels at whole-number scales. */
    private abstract static class Blocks extends Skin {
        private static final ColorFilter[] DIM = new ColorFilter[256];
        private final Rect src = new Rect();
        private final RectF dst = new RectF();

        Blocks() {
            shape = Shape.NOTCH;
            finish = Finish.BEVEL;
            gauge = Gauge.BLOCKS;
            tintEmblems = false;
            stroke = 4;
        }

        /** Screen pixels per texture pixel for a design size. */
        static int scale(Kit k, float size) { return Math.max(1, Math.round(size * k.unit)); }

        static ColorFilter dim(int v) {
            if (DIM[v] == null) DIM[v] = new LightingColorFilter(v << 16 | v << 8 | v, 0);
            return DIM[v];
        }

        /** Scratch paint for crisp pixels, darkened to {@code light} out of 255. */
        static Paint crisp(Kit k, int light) {
            Paint p = k.clean();
            p.setAntiAlias(false);
            p.setFilterBitmap(false);
            if (light < 255) p.setColorFilter(dim(light));
            return p;
        }

        static RectF snap(RectF r, int s) {
            float l = Math.round(r.left), t = Math.round(r.top);
            return new RectF(l, t, l + Math.max(6, Math.round(r.width() / s)) * s,
                    t + Math.max(6, Math.round(r.height() / s)) * s);
        }

        static void rect(Canvas c, Kit k, float l, float t, float r, float b, int color) {
            Paint p = k.clean();
            p.setAntiAlias(false);
            p.setColor(color);
            c.drawRect(l, t, r, b, p);
        }

        /** Repeats a 16-pixel block, {@code s} screen pixels per texture pixel, with its corner at x, y. */
        static void tile(Canvas c, Kit k, String name, float l, float t, float r, float b, int s, float x, float y,
                int light) {
            Bitmap m = tex(k, name);
            if (m == null || r <= l || b <= t) return;
            BitmapShader sh = new BitmapShader(m, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            sh.setFilterMode(m.getWidth() > 16 * s ? BitmapShader.FILTER_MODE_LINEAR : BitmapShader.FILTER_MODE_NEAREST);
            Matrix at = new Matrix();
            at.setScale(16f * s / m.getWidth(), 16f * s / m.getWidth());
            at.postTranslate(x, y);
            sh.setLocalMatrix(at);
            Paint p = crisp(k, light);
            p.setShader(sh);
            c.drawRect(l, t, r, b, p);
        }

        /** One whole sprite with its top left corner at x, y, {@code w} screen pixels wide. */
        void sprite(Canvas c, Kit k, String name, float x, float y, float w, int light, int alpha) {
            Bitmap m = tex(k, name);
            if (m == null) return;
            Paint p = crisp(k, light);
            p.setAlpha(alpha);
            if (m.getWidth() > w) p.setFilterBitmap(true);
            dst.set(x, y, x + w, y + w * m.getHeight() / m.getWidth());
            c.drawBitmap(m, null, dst, p);
        }

        /** Stretches an interface sprite by repeating its middle; the border keeps its size. */
        void nine(Canvas c, Kit k, String name, RectF r, int s, int edge, int light) {
            Bitmap m = tex(k, name);
            if (m == null) return;
            Paint p = crisp(k, light);
            for (float y = r.top; y < r.bottom; ) {
                float yEnd = r.bottom - edge * s;
                int sy = y == r.top ? 0 : y < yEnd ? edge : m.getHeight() - edge;
                int sh = y == r.top || y >= yEnd ? edge : Math.min(m.getHeight() - 2 * edge, Math.round((yEnd - y) / s));
                if (sh <= 0) break;
                for (float x = r.left; x < r.right; ) {
                    float xEnd = r.right - edge * s;
                    int sx = x == r.left ? 0 : x < xEnd ? edge : m.getWidth() - edge;
                    int sw = x == r.left || x >= xEnd ? edge : Math.min(m.getWidth() - 2 * edge, Math.round((xEnd - x) / s));
                    if (sw <= 0) break;
                    src.set(sx, sy, sx + sw, sy + sh);
                    dst.set(x, y, x + sw * s, y + sh * s);
                    c.drawBitmap(m, src, dst, p);
                    x += sw * s;
                }
                y += sh * s;
            }
        }

        /** Dark outline with its corner pixels missing, then a lit and a shaded edge inside it. */
        static void frame(Canvas c, Kit k, RectF r, int s, int outline, int lit, int shade) {
            rect(c, k, r.left + 2 * s, r.top + s, r.right - 2 * s, r.top + 2 * s, lit);
            rect(c, k, r.left + s, r.top + s, r.left + 2 * s, r.bottom - s, lit);
            rect(c, k, r.left + 2 * s, r.bottom - 2 * s, r.right - s, r.bottom - s, shade);
            rect(c, k, r.right - 2 * s, r.top + s, r.right - s, r.bottom - 2 * s, shade);
            outline(c, k, r, s, outline);
        }

        static void outline(Canvas c, Kit k, RectF r, int s, int color) {
            rect(c, k, r.left + s, r.top, r.right - s, r.top + s, color);
            rect(c, k, r.left + s, r.bottom - s, r.right - s, r.bottom, color);
            rect(c, k, r.left, r.top + s, r.left + s, r.bottom - s, color);
            rect(c, k, r.right - s, r.top + s, r.right, r.bottom - s, color);
        }

        /** A hard pixel shadow. */
        static void shadow(Canvas c, Kit k, RectF r, int s) {
            rect(c, k, r.left + s, r.bottom, r.right + s, r.bottom + 2 * s, 0x66000000);
            rect(c, k, r.right, r.top + 2 * s, r.right + s, r.bottom, 0x66000000);
        }

        /** Long low cards (the navigation bar, the tab bar) are made of another block. */
        static boolean strip(RectF r) { return r.width() > r.height() * 4; }

        void focus(Canvas c, Kit k, RectF r, int s, int state) {
            if (state == PRESSED) rect(c, k, r.left + s, r.top + s, r.right - s, r.bottom - s, 0x55000000);
            if (state != FOCUSED) return;
            outline(c, k, new RectF(r.left - s, r.top - s, r.right + s, r.bottom + s), s, 0xFFFFFFFF);
            outline(c, k, r, s, 0xFFFFFFFF);
        }

        abstract String lit();

        @Override public void button(Canvas c, RectF box, int state, Kit k, Theme t) {
            int s = scale(k, 3);
            RectF r = snap(box, s);
            if (state == ON) {
                tile(c, k, lit(), r.left + s, r.top + s, r.right - s, r.bottom - s, s, r.left, r.top, 120);
                frame(c, k, r, s, 0xFF000000, 0xFF000000 | t.accent, 0x70000000);
            } else {
                face(c, k, r, s, state);
                if (state == PRESSED) rect(c, k, r.left + s, r.top + s, r.right - s, r.bottom - s, 0x55000000);
                if (state == FOCUSED) outline(c, k, new RectF(r.left - s, r.top - s, r.right + s, r.bottom + s), s,
                        0xFFFFFFFF);
            }
        }

        abstract void face(Canvas c, Kit k, RectF r, int s, int state);

        /** An inventory slot; the active one wears the hotbar's selection frame. */
        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            int s = Math.max(1, Math.round(radius * 2 / 18));
            float l = Math.round(x - 9 * s), top = Math.round(y - 9 * s), w = 18 * s;
            sprite(c, k, "gui/sprites/container/slot", l, top, w, slotLight(), 255);
            if (!on) return;
            tile(c, k, lit(), l + s, top + s, l + w - s, top + w - s, s, l + s, top + s, 130);
            Bitmap m = tex(k, "gui/sprites/hud/hotbar_selection");
            if (m == null) return;
            Paint p = crisp(k, 255);
            p.setColorFilter(selection());
            // Some packs leave off the last row, so mirror the top edge down.
            src.set(0, 0, 24, 12);
            dst.set(l - 3 * s, top - 3 * s, l + 21 * s, top + 9 * s);
            c.drawBitmap(m, src, dst, p);
            c.save();
            c.scale(1, -1, 0, top + 9 * s);
            c.drawBitmap(m, src, dst, p);
            c.restore();
        }

        int slotLight() { return 170; }

        /** Colour laid over the selection frame, or null. */
        ColorFilter selection() { return null; }

        @Override public int onButton(int state, Theme t) { return 0xFFFFFFFF; }

        /** Draws an item at the nearest whole-number scale. */
        void item(Canvas c, Kit k, String name, float x, float y, float width, boolean mirror, int alpha) {
            int w = Math.max(1, Math.round(width / 16)) * 16;
            c.save();
            if (mirror) c.scale(-1, 1, Math.round(x), 0);
            sprite(c, k, name, Math.round(x) - w / 2, Math.round(y) - w / 2, w, 255, alpha);
            c.restore();
        }

        /** Repeatable noise for placing things, 0..99. */
        static int roll(int x, int y) {
            int n = x * 374761393 + y * 668265263;
            n = (n ^ (n >>> 13)) * 1274126177;
            return ((n ^ (n >>> 16)) & 0x7FFFFFFF) % 100;
        }

        static void gradient(Canvas c, Kit k, float l, float t, float r, float b, int from, int to) {
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, t, 0, b, from, to, Shader.TileMode.CLAMP));
            c.drawRect(l, t, r, b, p);
        }
    }

    /** Daytime: turf slabs for cards, stone buttons, slots, hearts and the experience bar. */
    private static final class Overworld extends Blocks {
        Overworld() {
            titleFont = "mc_press_start";
            bodyFont = bodyBoldFont = "mc_jersey10";
            titleScale = 0.62f;
            bodyScale = 1.16f;
            crest = "item/diamond";
            side = "item/diamond_sword";
        }

        @Override String lit() { return "block/grass_block_top"; }

        @Override void face(Canvas c, Kit k, RectF r, int s, int state) {
            nine(c, k, state == FOCUSED ? "gui/sprites/widget/button_highlighted" : "gui/sprites/widget/button",
                    r, s, 3, 215);
        }

        @Override public void panel(Canvas c, RectF box, float radius, int state, Kit k, Theme t) {
            int s = scale(k, 4);
            RectF r = snap(box, s);
            shadow(c, k, r, s);
            float l = r.left + s, top = r.top + s, right = r.right - s, bottom = r.bottom - s;
            if (strip(r)) {
                tile(c, k, "block/stone", l, top, right, bottom, s, l, top, 105);
                frame(c, k, r, s, 0xFF0D0D0F, 0x50FFFFFF, 0x60000000);
            } else {
                tile(c, k, "block/dirt", l, top, right, bottom, s, l, top, 92);
                frame(c, k, r, s, 0xFF120C08, 0x22FFFFFF, 0x50000000);
                // Turf hangs over the top edge.
                tile(c, k, "block/grass_block_side_overlay", l, r.top, right, Math.min(bottom, r.top + 16 * s), s,
                        l, r.top, 255);
            }
            focus(c, k, r, s, state);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float f = Float.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction));
            int s = Math.max(1, Math.round(radius * 2 / 50));
            float l = Math.round(x) - 25 * s, bar = Math.round(y + radius * 1.1f);
            // Five hearts, in halves, over an experience bar that shows the exact value.
            int halves = Math.round(f * 10);
            float hearts = bar - 11 * s;
            for (int i = 0; i < 5; i++) {
                float at = l + (i * 10 + 0.5f) * s;
                at = Math.round(at);
                sprite(c, k, "gui/sprites/hud/heart/container", at, hearts, 9 * s, 255, 255);
                if (halves > i * 2) sprite(c, k, halves == i * 2 + 1 ? "gui/sprites/hud/heart/half"
                        : "gui/sprites/hud/heart/full", at, hearts, 9 * s, 255, 255);
            }
            bar(c, k, "gui/sprites/hud/experience_bar_background", l, bar, s, 50);
            bar(c, k, "gui/sprites/hud/experience_bar_progress", l, bar, s, Math.round(f * 50));
        }

        private final Rect from = new Rect();
        private final RectF to = new RectF();

        /** The first {@code n} of 50 pixels of a bar sprite; the last is its closing end. */
        private void bar(Canvas c, Kit k, String name, float l, float top, int s, int n) {
            Bitmap m = tex(k, name);
            if (m == null || n <= 0) return;
            Paint p = crisp(k, 255);
            int main = Math.min(n, 49);
            from.set(0, 0, main, m.getHeight());
            to.set(l, top, l + main * s, top + 5 * s);
            c.drawBitmap(m, from, to, p);
            if (n < 50) return;
            from.set(m.getWidth() - 1, 0, m.getWidth(), m.getHeight());
            to.set(l + 49 * s, top, l + 50 * s, top + 5 * s);
            c.drawBitmap(m, from, to, p);
        }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            item(c, k, right ? "item/diamond_pickaxe" : side, x, y, width, !right, alpha);
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            item(c, k, crest, x, y, width * 0.7f, false, alpha);
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            int s = Math.max(1, Math.round(h / 270)), b = 16 * s;
            int ground = Math.round(h * 0.5f);
            // Kept deep enough at the top for white writing.
            gradient(c, k, 0, 0, w, ground, 0xFF27529E, 0xFF3A6CB8);
            sprite(c, k, "environment/celestial/sun", Math.round(w * 0.78f), Math.round(h * 0.2f), 20 * s, 255, 255);
            clouds(c, k, w, h, s);
            // Far hills, in haze.
            for (int i = 0; i * b < w; i++) {
                double n = Math.sin(i * 0.55) + Math.sin(i * 0.23 + 2) * 1.6;
                int up = (int) Math.round(2.4 + n);
                if (up > 0) rect(c, k, i * b, ground - up * b, (i + 1) * b, ground, 0xFF386A94);
                n = Math.sin(i * 0.8 + 1) + Math.sin(i * 0.31) * 0.8;
                up = (int) Math.round(1 + n);
                if (up > 0) rect(c, k, i * b, ground - up * b, (i + 1) * b, ground, 0xFF2F6248);
            }
            int columns = (int) Math.ceil(w / b);
            for (int i = 0; i < columns; i++) {
                int r = roll(i, 7);
                String plant = r < 30 ? "block/short_grass" : r < 38 ? "block/poppy" : r < 46 ? "block/dandelion" : null;
                if (plant != null) sprite(c, k, plant, i * b, ground - b, b, 255, 255);
            }
            tree(c, k, Math.round(columns * 0.13f) * b, ground, b, 4);
            tree(c, k, Math.round(columns * 0.86f) * b, ground, b, 5);
            // Earth, then stone with ores, darker with depth.
            tile(c, k, "block/dirt", 0, ground, w, h, s, 0, ground, 190);
            for (int i = 0; i < columns; i++) {
                int from = 3 + (roll(i / 2, 3) > 55 ? 1 : 0);
                float top = ground + from * b;
                tile(c, k, "block/stone", i * b, top, (i + 1) * b, h, s, 0, ground, 190);
                for (int row = from; ground + row * b < h; row++) {
                    int r = roll(i, row + 20);
                    String ore = r < 7 ? "block/coal_ore" : r < 12 ? "block/iron_ore" : r < 15 ? "block/gold_ore"
                            : r < 18 ? "block/redstone_ore" : r < 21 ? "block/diamond_ore" : null;
                    if (ore != null) sprite(c, k, ore, i * b, ground + row * b, b, 215, 255);
                }
            }
            gradient(c, k, 0, ground + b, w, h, 0x30000000, 0x80000000);
            tile(c, k, "block/grass_block_side_overlay", 0, ground, w, ground + b, s, 0, ground, 255);
        }

        /** Flat cloud slabs on a coarse grid, clear of the top bar. */
        private static void clouds(Canvas c, Kit k, float w, float h, int s) {
            int cell = 12 * s, top = Math.round(h * 0.17f);
            String[][] shapes = {{"..####...", "#########", ".#######."}, {"...###", "######"}, {".#####..", "########"}};
            float[][] at = {{0.1f, 0.02f}, {0.42f, 0.1f}, {0.66f, -0.02f}, {0.9f, 0.12f}, {0.25f, 0.17f}};
            for (int i = 0; i < at.length; i++) {
                String[] shape = shapes[i % shapes.length];
                int x = Math.round(at[i][0] * w / cell) * cell, y = top + Math.round(at[i][1] * h / cell) * cell;
                for (int row = 0; row < shape.length; row++)
                    for (int n = 0; n < shape[row].length(); n++)
                        if (shape[row].charAt(n) == '#') rect(c, k, x + n * cell, y + row * cell, x + (n + 1) * cell,
                                y + (row + 1) * cell, row == shape.length - 1 ? 0x2CFFFFFF : 0x48FFFFFF);
            }
        }

        private void tree(Canvas c, Kit k, float x, float ground, int b, int tall) {
            for (int i = 1; i <= tall; i++) sprite(c, k, "block/oak_log", x, ground - i * b, b, 220, 255);
            for (int row = 0; row < 4; row++) {
                int reach = row < 2 ? 1 : 2;
                for (int i = -reach; i <= reach; i++) {
                    if (row == 0 && i != 0 && roll(i + tall, 2) > 50) continue;
                    float l = x + i * b, top = ground - (tall + 2 - row) * b;
                    rect(c, k, l, top, l + b, top + b, 0xFF2F5A20);
                    sprite(c, k, "block/oak_leaves", l, top, b, 235, 255);
                }
            }
        }
    }

    /** Below: brick slabs lit by lava, blackstone keys and lava-filled tanks. */
    private static final class Nether extends Blocks {
        private static final String[] CEILING_ORES = {"block/nether_quartz_ore", "block/nether_gold_ore"};

        Nether() {
            titleFont = "mc_jacquard12";
            bodyFont = bodyBoldFont = "mc_jersey15";
            titleScale = 1.18f;
            bodyScale = 1.14f;
            shape = Shape.SQUARE;
            crest = "item/blaze_powder";
            side = "item/golden_sword";
        }

        @Override String lit() { return "block/magma"; }

        private final ColorFilter ember = new LightingColorFilter(0xFFFFB060, 0);

        @Override int slotLight() { return 105; }

        @Override ColorFilter selection() { return ember; }

        @Override void face(Canvas c, Kit k, RectF r, int s, int state) {
            tile(c, k, "block/polished_blackstone_bricks", r.left + s, r.top + s, r.right - s, r.bottom - s, s,
                    r.left + s, r.top + s, 255);
            frame(c, k, r, s, 0xFF0A0507, 0x66B9A7C8, 0x80000000);
        }

        @Override public void panel(Canvas c, RectF box, float radius, int state, Kit k, Theme t) {
            int s = scale(k, 4);
            RectF r = snap(box, s);
            shadow(c, k, r, s);
            float l = r.left + s, top = r.top + s, right = r.right - s, bottom = r.bottom - s;
            boolean strip = strip(r);
            tile(c, k, strip ? "block/blackstone" : "block/nether_bricks", l, top, right, bottom, s, l, top,
                    strip ? 190 : 175);
            // Lava runs under the slab and lights it from below.
            gradient(c, k, l, bottom - Math.min(r.height() * 0.5f, 40 * s), right, bottom, 0x00FF5A10, 0x48FF5A10);
            frame(c, k, r, s, 0xFF0E0608, strip ? 0x44D8C8E8 : 0x40FF9A70, 0x00000000);
            tile(c, k, "block/lava_still", l, bottom - 2 * s, right, bottom, s, l, bottom - 2 * s, 255);
            if (!strip) for (int i = 0; i < 4; i++) {
                // Gilded studs in the corners.
                float x = i % 2 == 0 ? l : right - 4 * s, y = i < 2 ? top : bottom - 4 * s;
                rect(c, k, x, y, x + 4 * s, y + 4 * s, 0xFF3A1E10);
                rect(c, k, x, y, x + 3 * s, y + 3 * s, 0xFFF0A42C);
                rect(c, k, x, y, x + s, y + s, 0xFFFFE08A);
            }
            focus(c, k, r, s, state);
        }

        /** A tank that fills with lava. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float f = Float.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction));
            int s = Math.max(1, Math.round(radius * 2 / 54));
            RectF r = new RectF(Math.round(x) - 27 * s, Math.round(y) - 27 * s, Math.round(x) + 27 * s,
                    Math.round(y) + 27 * s);
            float l = r.left + 2 * s, right = r.right - 2 * s, bottom = r.bottom - 2 * s;
            rect(c, k, r.left + s, r.top + s, r.right - s, r.bottom - s, 0xFF0D0709);
            int full = Math.round(f * 50);
            float top = bottom - full * s;
            tile(c, k, "block/lava_still", l, top, right, bottom, s, l, bottom, 115);
            tile(c, k, "block/lava_still", l, top, right, Math.min(bottom, top + s), s, l, bottom, 255);
            frame(c, k, r, s, 0xFF000000, 0xFF4A4455, 0xFF2A2630);
            for (int i = 1; i < 4; i++)
                rect(c, k, right - 5 * s, bottom - Math.round(12.5f * i) * s, right, bottom - Math.round(12.5f * i) * s + s,
                        0x88FFFFFF);
        }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            item(c, k, right ? "item/golden_axe" : side, x, y, width, !right, alpha);
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            item(c, k, crest, x, y, width * 0.7f, false, alpha);
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            int s = Math.max(1, Math.round(h / 270)), b = 16 * s, columns = (int) Math.ceil(w / b);
            int sea = Math.round(h * 0.78f), deck = Math.round(h * 0.5f);
            gradient(c, k, 0, 0, w, sea, 0xFF2A0909, 0xFF7A2410);
            Paint p = k.clean();
            p.setShader(new RadialGradient(w / 2, sea, w * 0.6f, 0x80FF6A1E, 0x00FF6A1E, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, sea, p);
            // Distant spires.
            for (int i = 0; i < columns; i++) {
                int up = (int) Math.round(2.5 + 2 * Math.sin(i * 0.7) + 1.5 * Math.sin(i * 1.9 + 1));
                if (up > 0) rect(c, k, i * b, sea - up * b, (i + 1) * b, sea, 0xFF4A1512);
            }
            // A brick bridge on pillars.
            tile(c, k, "block/nether_bricks", 0, deck, w, deck + b, s, 0, deck, 255);
            for (int i = 1; i < columns; i += 6) {
                tile(c, k, "block/nether_bricks", i * b, deck, (i + 2) * b, sea, s, 0, deck, 215);
                tile(c, k, "block/nether_bricks", i * b, deck - b / 2f, (i + 1) * b, deck, s, 0, deck, 255);
            }
            // Lava falls from the roof.
            for (float at : new float[]{0.342f, 0.955f}) {
                float x = Math.round(w * at);
                tile(c, k, "block/lava_still", x, b, x + b, sea, s, x, 0, 195);
            }
            // The sea: bright at the surface, dim below so writing stays clear.
            tile(c, k, "block/lava_still", 0, sea, w, h, s, 0, sea, 255);
            gradient(c, k, 0, sea + 4 * s, w, sea + 3 * b, 0x60200000, 0x99200000);
            rect(c, k, 0, sea + 3 * b, w, h, 0x99200000);
            // Roof of netherrack with ores and glowstone.
            for (int i = 0; i < columns; i++) {
                int down = 2 + (roll(i / 2, 5) > 60 ? 1 : 0) + (roll(i, 6) > 85 ? 1 : 0);
                tile(c, k, "block/netherrack", i * b, 0, (i + 1) * b, down * b, s, 0, 0, 150);
                int r = roll(i, 11);
                if (r < 24) sprite(c, k, CEILING_ORES[r % 2], i * b, (down - 1) * b, b, 190, 255);
                else if (r > 86) sprite(c, k, "block/glowstone", i * b, down * b, b, 255, 255);
            }
            // Shore at both ends.
            for (int i = 0; i < columns; i++) {
                int edge = Math.min(i, columns - 1 - i);
                if (edge > 2) continue;
                float top = sea - (edge < 2 ? b : 0);
                tile(c, k, "block/netherrack", i * b, top, (i + 1) * b, h, s, 0, top, 150);
                sprite(c, k, "block/crimson_nylium_side", i * b, top, b, 200, 255);
                if (edge == 1) sprite(c, k, "block/crimson_fungus", i * b, top - b, b, 255, 255);
            }
        }
    }
}
