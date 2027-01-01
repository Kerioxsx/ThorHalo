package com.antonio.thorhalo.theme;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.Map;
import java.util.Random;

/** Angel and the anime moods. Pictures, textures and emblems are listed in res/raw/credits_anime.txt. */
final class SkinsAnime {
    static void add(Map<String, Skin> skins) {
        skins.put("angel", new Angel());
        skins.put("bleach", new Ink());
        skins.put("toradora", new Cosy());
        skins.put("rezero", new Crystal());
        skins.put("sakura", new Blossom());
        skins.put("mecha", new Armour());
        skins.put("shonen", new Comic());
    }

    // ---------------------------------------------------------------- shared

    private static float clamp(float f) { return Float.isNaN(f) ? 0 : Math.max(0, Math.min(1, f)); }

    private static int alpha(int color, int a) { return color & 0xFFFFFF | a << 24; }

    private static float cos(float deg) { return (float) Math.cos(Math.toRadians(deg)); }

    private static float sin(float deg) { return (float) Math.sin(Math.toRadians(deg)); }

    private static RectF in(RectF r, float by) {
        return new RectF(r.left + by, r.top + by, r.right - by, r.bottom - by);
    }

    private static Path poly(float... xy) {
        Path o = new Path();
        o.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) o.lineTo(xy[i], xy[i + 1]);
        o.close();
        return o;
    }

    private static Paint fill(Kit k, int color) {
        Paint p = k.clean();
        p.setColor(color);
        return p;
    }

    private static Paint line(Kit k, int color, float width) {
        Paint p = fill(k, color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        return p;
    }

    /** Lays a tiled material over a shape. */
    private static void material(Canvas c, Path o, RectF r, String name, float tile, int a, Kit k) {
        Shader s = k.tiles(name, tile * k.unit, true, r.left, r.top);
        if (s == null) return;
        Paint p = k.clean();
        p.setShader(s);
        p.setAlpha(a);
        c.drawPath(o, p);
    }

    private static Shader down(RectF r, int top, int bottom) {
        return new LinearGradient(0, r.top, 0, r.bottom, top, bottom, Shader.TileMode.CLAMP);
    }

    private static void shade(Canvas c, int state) {
        if (state == Skin.PRESSED) c.drawColor(0x2E000000);
    }

    // ---------------------------------------------------------------- Angel

    /** Polished black marble under film grain and soft light, with a real ring of light for a gauge. */
    private static final class Angel extends Skin {
        Angel() {
            photo = "bg_an_angel";
            titleFont = "an_angel";
            bodyFont = "an_garamond";
            bodyBoldFont = "an_garamond_bold";
            bodyScale = 1.1f;
            titleScale = 1.06f;
            crest = "em_an_halo";
            side = "em_an_wing";
            tintEmblems = false;
            texture = "tx_an_marble";
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius);
            Paint p = fill(k, 0xE6101014);
            p.setShadowLayer(18 * u, 0, 6 * u, 0x90000000);
            c.drawPath(o, p);
            material(c, o, r, texture, 820, 112, k);
            c.save();
            c.clipPath(o);
            p = k.clean();   // soft light falling from above
            p.setShader(new RadialGradient(r.centerX(), r.top, Math.max(r.width() * 0.62f, 1),
                    0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            shade(c, state);
            c.restore();
            rim(c, r, radius, state, k);
        }

        private void rim(Canvas c, RectF r, float radius, int state, Kit k) {
            float u = k.unit;
            Paint p = line(k, 0xFFFFFFFF, (state == FOCUSED ? 4.5f : 1.8f) * u);
            if (state != FOCUSED) p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xF2FFFFFF, 0x66FFFFFF, 0x4DFFFFFF, 0xD9FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawPath(outline(r, radius), p);
            float g = 6 * u;
            if (Math.min(r.width(), r.height()) > 120 * u)
                c.drawPath(outline(in(r, g), radius - g), line(k, 0x38FFFFFF, u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, radius = r.height() / 2;
            Path o = outline(r, radius);
            Paint p = k.clean();
            if (state == ON) {          // mother of pearl
                p.setShadowLayer(16 * u, 0, 0, 0x80FFFFFF);
                p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                        new int[]{0xFFFFFFFF, 0xFFD9D7D6, 0xFFFBFAF8, 0xFFC6C4C6}, null, Shader.TileMode.CLAMP));
                c.drawPath(o, p);
                return;
            }
            p.setShader(down(r, 0xE03A3A42, 0xE617171C));
            c.drawPath(o, p);
            if (state == PRESSED) c.drawPath(o, fill(k, 0x50000000));
            rim(c, r, radius, state, k);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction);
            RectF b = new RectF(x - radius, y - radius, x + radius, y + radius);
            c.drawCircle(x, y, radius, line(k, 0x40FFFFFF, 1.5f * u));
            c.drawCircle(x, y, radius - 6 * u, line(k, 0x24FFFFFF, u));
            for (int i = 0; i < 60; i++) {
                boolean major = i % 5 == 0;
                float a = i * 6 - 90, r0 = radius + 4 * u, r1 = radius + (major ? 10 : 7) * u;
                c.drawLine(x + cos(a) * r0, y + sin(a) * r0, x + cos(a) * r1, y + sin(a) * r1,
                        line(k, i <= f * 60 ? 0xE6FFFFFF : 0x40FFFFFF, (major ? 1.8f : 1) * u));
            }
            if (f <= 0) return;
            float[] wide = {15, 9, 4};
            int[] tint = {0x1CFFFFFF, 0x40FFFFFF, 0xFFFFFFFF};
            for (int i = 0; i < 3; i++) {
                Paint p = line(k, tint[i], wide[i] * u);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawArc(b, -90, 360 * f, false, p);
            }
            float a = 360 * f - 90, px = x + cos(a) * radius, py = y + sin(a) * radius;
            Paint p = k.clean();
            p.setShader(new RadialGradient(px - 2 * u, py - 2 * u, 8 * u, 0xFFFFFFFF, 0xFFA9A8AE, Shader.TileMode.CLAMP));
            c.drawCircle(px, py, 7 * u, p);
        }

        /** Small wings have fewer, broader feathers so they stay crisp. */
        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            k.emblem(c, width < 100 * k.unit ? "em_an_wing_small" : side, x, y, width, right, 0, alpha);
        }
    }

    // ---------------------------------------------------------------- Bleach

    /** Ink on crumpled white paper: blade-cut sheets over solid black, and a brushed circle for a gauge. */
    private static final class Ink extends Skin {
        private static final int INK = 0xFF0B0B0E, ORANGE = 0xFFF26A0A;
        private final Path blot = new Path(), ring = new Path();

        Ink() {
            photo = "bg_an_ink";
            titleFont = "an_protest";
            bodyFont = "an_barlow";
            bodyBoldFont = "an_barlow_bold";
            titleScale = 1.1f;
            bodyScale = 1.06f;
            upperTitles = true;
            crest = "em_an_crescent";
            side = "em_an_slash";
            tintEmblems = false;
            shape = Shape.CUT;
            finish = Finish.PAPER;
            Random r = new Random(4);
            round(blot, r, 1, 0, 0);
            round(ring, r, 1, 0, 0);
            Path hole = new Path();
            round(hole, r, 0.90f, 0.045f, -0.035f);     // off centre, so the line swells like a brush's
            ring.op(hole, Path.Op.DIFFERENCE);
        }

        /** A circle with the slow wobble and small nicks of a hand-drawn one. */
        private static void round(Path o, Random r, float radius, float dx, float dy) {
            float p = r.nextFloat() * 360, n = 120;
            for (int i = 0; i < n; i++) {
                float a = 360f * i / n;
                float q = radius * (1 + 0.022f * sin(2 * a + p) + 0.012f * sin(5 * a + p * 2) + 0.010f * (r.nextFloat() - 0.5f));
                if (i == 0) o.moveTo(dx + cos(a) * q, dy + sin(a) * q);
                else o.lineTo(dx + cos(a) * q, dy + sin(a) * q);
            }
            o.close();
        }

        private static Path sheet(RectF r, float big, float small) {
            return poly(r.left + small, r.top, r.right - big, r.top, r.right, r.top + big, r.right, r.bottom - small * 0.4f,
                    r.right - small, r.bottom, r.left + big * 0.7f, r.bottom, r.left, r.bottom - big * 0.7f, r.left, r.top + small * 1.6f);
        }

        @Override public Path outline(RectF r, float radius) {
            float q = Math.min(radius, Math.min(r.width(), r.height()) / 3);
            return sheet(r, q * 0.95f, q * 0.18f);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(radius, Math.min(r.width(), r.height()) / 3) * 0.95f;
            c.save();
            c.translate(6 * u, 7 * u);
            c.drawPath(outline(r, radius), fill(k, INK));
            c.restore();
            c.drawPath(poly(r.right - q + 8 * u, r.top - 2 * u, r.right + 6 * u, r.top - 2 * u, r.right + 6 * u, r.top + q - 8 * u),
                    fill(k, ORANGE));
            Path o = outline(r, radius);
            c.drawPath(o, fill(k, 0xFFFFFEFA));
            material(c, o, r, "tx_an_paper", 760, 120, k);
            if (state == PRESSED) c.drawPath(o, fill(k, 0x22000000));
            c.drawPath(o, line(k, state == FOCUSED ? ORANGE : INK, (state == FOCUSED ? 7 : 3.5f) * u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, s = Math.min(r.height() * 0.28f, r.width() * 0.14f);
            Path o = poly(r.left + s, r.top, r.right, r.top + 2 * u, r.right - s, r.bottom, r.left, r.bottom - 2 * u);
            if (state == ON) {
                c.save();
                c.translate(5 * u, 5 * u);
                c.drawPath(o, fill(k, ORANGE));
                c.restore();
                c.drawPath(o, fill(k, INK));
                return;
            }
            c.drawPath(o, fill(k, state == PRESSED ? 0xFFD8D5CC : 0xFFFFFFFF));
            c.drawPath(o, line(k, state == FOCUSED ? ORANGE : INK, (state == FOCUSED ? 6 : 2.5f) * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            c.save();
            c.translate(x, y);
            c.scale(radius, radius);
            if (on) {
                c.save();
                c.translate(0.10f, 0.09f);
                c.drawPath(blot, fill(k, ORANGE));
                c.restore();
                c.drawPath(blot, fill(k, INK));
            } else {
                c.drawPath(blot, fill(k, 0xFFFFFFFF));
                c.drawPath(ring, fill(k, INK));
            }
            c.restore();
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFFFFFFF : t.text; }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float f = clamp(fraction), u = k.unit;
            c.drawCircle(x, y, radius, line(k, 0x30000000, 2 * u));
            if (f <= 0) return;
            // One loaded stroke whose bristles run dry at different lengths.
            float sweep = 348 * f;
            for (int i = 0; i < 13; i++) {
                float at = (i - 6) / 6f, dry = 0.70f + 0.30f * Math.abs(sin(i * 97 + 20));
                float r = radius + at * 7 * u;
                boolean edge = i == 11 || i == 9;
                Paint p = line(k, edge ? ORANGE : INK, (1.3f + 1.2f * (1 - Math.abs(at))) * u);
                p.setStrokeCap(Paint.Cap.ROUND);
                RectF b = new RectF(x - r, y - r, x + r, y + r);
                c.drawArc(b, -90 - 5 * (1 - at * at), sweep * dry + 5, false, p);
            }
            Paint p = line(k, INK, 6 * u);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(new RectF(x - radius, y - radius, x + radius, y + radius), -92, sweep * 0.66f, false, p);
            float a = -90 + sweep;
            c.drawLine(x + cos(a) * (radius - 11 * u), y + sin(a) * (radius - 11 * u),
                    x + cos(a) * (radius + 11 * u), y + sin(a) * (radius + 11 * u), line(k, ORANGE, 4 * u));
        }
    }

    // ---------------------------------------------------------------- Toradora

    /** A plaid blanket in late sun: linen cards sewn on by hand, corduroy buttons and a stitched gauge. */
    private static final class Cosy extends Skin {
        private static final int THREAD = 0xFFB4503A;

        Cosy() {
            photo = "bg_an_plaid";
            titleFont = "an_gochi";
            bodyFont = "an_nunito";
            bodyBoldFont = "an_nunito_bold";
            titleScale = 1.08f;
            bodyScale = 0.96f;
            crest = "em_an_bow";
            side = "em_an_plane";
            finish = Finish.PAPER;
            gauge = Gauge.DOTS;
            corner = 1.15f;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = radius * corner;
            Path o = outline(r, q);
            Paint p = fill(k, 0xFFFBF1E2);
            p.setShadowLayer(12 * u, 0, 6 * u, 0x664A2010);
            c.drawPath(o, p);
            material(c, o, r, "tx_an_linen", 300, 235, k);
            if (state == PRESSED) c.drawPath(o, fill(k, 0x1E5A2010));
            c.drawPath(o, line(k, state == FOCUSED ? t.accent : 0x59B98A66, (state == FOCUSED ? 6 : 1.5f) * u));
            stitch(c, in(r, 9 * u), q - 9 * u, k, THREAD);
        }

        private void stitch(Canvas c, RectF r, float radius, Kit k, int color) {
            float u = k.unit;
            Path o = outline(r, Math.max(4 * u, radius));
            android.graphics.DashPathEffect dash = new android.graphics.DashPathEffect(new float[]{10 * u, 7 * u}, 0);
            Paint p = line(k, 0x40402010, 2.6f * u);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setPathEffect(dash);
            c.save();
            c.translate(0, 1.6f * u);
            c.drawPath(o, p);
            c.restore();
            p.setColor(color);
            c.drawPath(o, p);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = r.height() / 2;
            Path o = outline(r, q);
            Paint p = fill(k, state == ON ? 0xFF93261F : 0xFFF6DFC6);
            p.setShadowLayer(5 * u, 0, 3 * u, 0x594A2010);
            c.drawPath(o, p);
            if (state == ON) {
                material(c, o, r, "tx_an_cord", 210, 255, k);
                c.drawPath(o, fill(k, 0x30500A08));
            } else material(c, o, r, "tx_an_linen", 200, 90, k);
            if (state == PRESSED) c.drawPath(o, fill(k, 0x265A2010));
            if (state == FOCUSED) c.drawPath(o, line(k, t.accent, 5 * u));
            if (r.height() > 44 * u) stitch(c, in(r, 5 * u), q - 5 * u, k, state == ON ? 0xFFFFD9B0 : 0xFFC9785C);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFFFF6E8 : t.text; }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction);
            c.drawCircle(x, y, radius, line(k, 0x38A06848, 13 * u));
            for (int i = 0; i < 30; i++) {      // satin stitches round an embroidery hoop
                boolean lit = i < Math.round(f * 30);
                float a = i * 12 - 90, r0 = radius - 5.5f * u, r1 = radius + 5.5f * u;
                Paint p = line(k, lit ? (i % 2 == 0 ? 0xFFC4402E : 0xFFA83420) : 0xFFE2C7AC, (lit ? 6.2f : 4) * u);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(x + cos(a) * r0, y + sin(a) * r0, x + cos(a + 6) * r1, y + sin(a + 6) * r1, p);
                if (lit) {
                    p.setColor(0x66FFFFFF);
                    p.setStrokeWidth(1.4f * u);
                    c.drawLine(x + cos(a + 1) * r0, y + sin(a + 1) * r0, x + cos(a + 5) * r1, y + sin(a + 5) * r1, p);
                }
            }
        }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            k.emblem(c, side, x, y, width * 0.95f, right, 0, alpha);
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            k.emblem(c, crest, x, y, width * 0.72f, false, 0, alpha);
        }
    }

    // ---------------------------------------------------------------- Re:Zero

    /** A snowfield at night seen through violet ice: faceted slabs, cut gems and a clockwork gauge. */
    private static final class Crystal extends Skin {
        private static final int[] FACET = {0x70FFFFFF, 0x38FFFFFF, 0x14FFFFFF, 0x30000010, 0x58000010, 0x3C000010, 0x10FFFFFF, 0x48FFFFFF};

        Crystal() {
            photo = "bg_an_snow";
            titleFont = "an_grenze";
            bodyFont = "an_alegreya";
            bodyBoldFont = "an_alegreya_bold";
            titleScale = 1.16f;
            bodyScale = 1.08f;
            crest = "em_an_clock";
            side = "em_an_crystal";
            tintEmblems = false;
            gauge = Gauge.DIAL;
            shape = Shape.NOTCH;
        }

        @Override public Path outline(RectF r, float radius) {
            float q = Math.min(radius * 0.62f, Math.min(r.width(), r.height()) * 0.3f);
            return poly(r.left + q, r.top, r.right - q, r.top, r.right, r.top + q, r.right, r.bottom - q,
                    r.right - q, r.bottom, r.left + q, r.bottom, r.left, r.bottom - q, r.left, r.top + q);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, b = 10 * u;
            Path o = outline(r, radius);
            Paint p = fill(k, 0xEB14113C);
            p.setShadowLayer(20 * u, 0, 0, 0x707B5CE0);
            c.drawPath(o, p);
            material(c, o, r, "tx_an_crystal", 640, 88, k);
            c.save();
            c.clipPath(o);
            p = k.clean();     // one sheet of light through the slab
            float w = r.width() * 0.34f;
            p.setShader(new LinearGradient(r.left + w, 0, r.left + w * 2, 0,
                    new int[]{0x00D9C8FF, 0x22E6DBFF, 0x00D9C8FF}, null, Shader.TileMode.CLAMP));
            c.drawPath(poly(r.left + w, r.top, r.left + w * 2, r.top, r.left + w * 1.6f, r.bottom, r.left + w * 0.6f, r.bottom), p);
            // ground edges: light above and left, dark below and right
            c.drawPath(poly(r.left, r.top, r.right, r.top, r.right - b, r.top + b, r.left + b, r.top + b), fill(k, 0x4DE9DEFF));
            c.drawPath(poly(r.left, r.top, r.left + b, r.top + b, r.left + b, r.bottom - b, r.left, r.bottom), fill(k, 0x2EE9DEFF));
            c.drawPath(poly(r.left, r.bottom, r.left + b, r.bottom - b, r.right - b, r.bottom - b, r.right, r.bottom), fill(k, 0x59060420));
            c.drawPath(poly(r.right, r.top, r.right - b, r.top + b, r.right - b, r.bottom - b, r.right, r.bottom), fill(k, 0x40060420));
            shade(c, state);
            c.restore();
            p = line(k, 0xFFFFFFFF, (state == FOCUSED ? 5 : 2) * u);
            if (state != FOCUSED) p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xFFF5EEFF, 0xFF8E72DC, 0xFFD9CBFF, 0xFF6A4FC0}, null, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, r.height() * 0.5f);
            Paint p = k.clean();
            boolean on = state == ON;
            if (on) p.setShadowLayer(14 * u, 0, 0, 0xB0A885FF);
            p.setShader(down(r, on ? 0xFFE9DDFF : 0xE64A3E8C, on ? 0xFFAF8DF5 : 0xE6221C58));
            c.drawPath(o, p);
            c.save();
            c.clipPath(o);
            c.drawPath(poly(r.left, r.top, r.right, r.top, r.right - r.height() * 0.4f, r.centerY(), r.left + r.height() * 0.4f, r.centerY()),
                    fill(k, on ? 0x40FFFFFF : 0x1CFFFFFF));
            shade(c, state);
            c.restore();
            c.drawPath(o, line(k, state == FOCUSED ? 0xFFFFFFFF : 0xCCD9CBFF, (state == FOCUSED ? 5 : 1.6f) * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit, in = radius * 0.66f;
            if (on) {
                Paint p = k.clean();
                p.setShader(new RadialGradient(x, y, radius * 1.45f, 0xA0A98BFF, 0x00A98BFF, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, radius * 1.45f, p);
            }
            for (int i = 0; i < 8; i++) {       // a brilliant-cut stone from above
                float a = i * 45 - 112.5f - 22.5f, b = a + 45;
                Path o = poly(x + cos(a) * radius, y + sin(a) * radius, x + cos(b) * radius, y + sin(b) * radius,
                        x + cos(b) * in, y + sin(b) * in, x + cos(a) * in, y + sin(a) * in);
                c.drawPath(o, fill(k, on ? 0xFFB596F7 : 0xFF40347E));
                c.drawPath(o, fill(k, FACET[i]));
                c.drawPath(o, line(k, 0x80E9DEFF, u));
            }
            Path table = new Path();
            for (int i = 0; i < 8; i++) {
                float a = i * 45 - 22.5f;
                if (i == 0) table.moveTo(x + cos(a) * in, y + sin(a) * in);
                else table.lineTo(x + cos(a) * in, y + sin(a) * in);
            }
            table.close();
            c.drawPath(table, fill(k, on ? 0xFFDCCBFF : 0xFF2A2262));
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFF160E3C : t.text; }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction), r0 = radius - 2 * u, r1 = radius + 6 * u;
            Path gear = new Path();
            for (int i = 0; i < 24; i++) {
                float a = i * 15 - 90;
                float[] at = {-4.6f, -2.8f, 2.8f, 4.6f}, d = {r0, r1, r1, r0};
                for (int j = 0; j < 4; j++) {
                    float px = x + cos(a + at[j]) * d[j], py = y + sin(a + at[j]) * d[j];
                    if (i == 0 && j == 0) gear.moveTo(px, py);
                    else gear.lineTo(px, py);
                }
            }
            gear.close();
            gear.addCircle(x, y, radius - 9 * u, Path.Direction.CCW);
            gear.setFillType(Path.FillType.EVEN_ODD);
            Paint p = k.clean();
            p.setShader(new LinearGradient(x - radius, y - radius, x + radius, y + radius,
                    0xFF6A5BA8, 0xFF2B2460, Shader.TileMode.CLAMP));
            c.drawPath(gear, p);
            if (f > 0) {
                c.save();
                Path wedge = new Path();
                wedge.moveTo(x, y);
                if (f >= 0.999f) wedge.addCircle(x, y, radius * 1.3f, Path.Direction.CW);
                else {
                    wedge.arcTo(new RectF(x - radius * 1.3f, y - radius * 1.3f, x + radius * 1.3f, y + radius * 1.3f), -90, 360 * f, false);
                    wedge.close();
                }
                c.clipPath(wedge);
                p = k.clean();
                p.setShader(new LinearGradient(x - radius, y - radius, x + radius, y + radius,
                        0xFFF3EAFF, 0xFFA987F7, Shader.TileMode.CLAMP));
                c.drawPath(gear, p);
                c.restore();
            }
            c.drawPath(gear, line(k, 0x8CE9DEFF, u));
            for (int i = 0; i < 12; i++) {
                float a = i * 30;
                c.drawLine(x + cos(a) * (radius - 12 * u), y + sin(a) * (radius - 12 * u), x + cos(a) * (radius - 16 * u),
                        y + sin(a) * (radius - 16 * u), line(k, 0xB3D9CBFF, 1.6f * u));
            }
            float a = 360 * f - 90;             // the hand, kept clear of the value
            c.drawPath(poly(x + cos(a) * (radius + 11 * u), y + sin(a) * (radius + 11 * u),
                    x + cos(a + 5) * (radius - 12 * u), y + sin(a + 5) * (radius - 12 * u),
                    x + cos(a - 5) * (radius - 12 * u), y + sin(a - 5) * (radius - 12 * u)), fill(k, 0xFFFFFFFF));
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            k.emblem(c, crest, x, y, width * 0.66f, false, 0xFFEDE3FF, alpha);
        }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            super.side(c, x, y, width * 0.86f, right, alpha, k, t);
        }
    }

    // ---------------------------------------------------------------- Sakura

    /** Washi with long fibres, petal-cornered, under blossom; gauges open petal by petal. */
    private static final class Blossom extends Skin {
        private final Path petal = new Path(), flower = new Path();

        Blossom() {
            photo = "bg_an_sakura";
            titleFont = "an_kaisei";
            bodyFont = "an_zenmaru";
            bodyBoldFont = "an_zenmaru_bold";
            bodyScale = 0.97f;
            crest = "em_an_blossom";
            side = "em_an_sprig";
            tintEmblems = false;
            shape = Shape.LEAF;
            finish = Finish.PAPER;
            gauge = Gauge.DOTS;
            corner = 1.25f;
            petal.moveTo(0, 0.5f);
            petal.cubicTo(-0.55f, 0.15f, -0.5f, -0.4f, -0.14f, -0.5f);
            petal.lineTo(0, -0.34f);
            petal.lineTo(0.14f, -0.5f);
            petal.cubicTo(0.5f, -0.4f, 0.55f, 0.15f, 0, 0.5f);
            petal.close();
            for (int i = 0; i < 5; i++) {
                float a = i * 72 - 90;
                Path lobe = new Path();
                lobe.addCircle(cos(a) * 0.53f, sin(a) * 0.53f, 0.47f, Path.Direction.CW);
                if (i == 0) flower.set(lobe);
                else flower.op(lobe, Path.Op.UNION);
            }
            Path middle = new Path();
            middle.addCircle(0, 0, 0.5f, Path.Direction.CW);
            flower.op(middle, Path.Op.UNION);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = radius * corner;
            Path o = outline(r, q);
            Paint p = fill(k, 0xF7FFF9FA);
            p.setShadowLayer(16 * u, 0, 6 * u, 0x4D9A3F66);
            c.drawPath(o, p);
            material(c, o, r, "tx_an_washi", 520, 245, k);
            c.save();
            c.clipPath(o);
            p = k.clean();      // dye bleeding up from the lower corner
            float d = Math.min(r.width(), r.height());
            p.setShader(new RadialGradient(r.right, r.bottom, d * 0.9f, 0x66F59AB9, 0x00F59AB9, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            if (d > 200 * u) k.emblem(c, crest, r.right - d * 0.02f, r.bottom - d * 0.02f, Math.min(d * 0.5f, 190 * u), false, 0, 70);
            shade(c, state);
            c.restore();
            c.drawPath(o, line(k, state == FOCUSED ? t.accent : 0xB3DB88A6, (state == FOCUSED ? 6 : 2) * u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, r.height() / 2);
            Paint p = k.clean();
            p.setShadowLayer(6 * u, 0, 3 * u, 0x409A3F66);
            p.setShader(state == ON ? down(r, 0xFFC63F73, 0xFF9C2152) : down(r, 0xFFFFF3F6, 0xFFFAD3DF));
            c.drawPath(o, p);
            if (state == PRESSED) c.drawPath(o, fill(k, 0x269A1F50));
            c.drawPath(o, line(k, state == FOCUSED ? t.accent : state == ON ? 0x80FFD5E2 : 0xB3DB88A6, (state == FOCUSED ? 5 : 1.6f) * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            c.save();
            c.translate(x, y);
            c.scale(radius * 1.08f, radius * 1.08f);
            Paint p = k.clean();
            p.setShader(on ? new RadialGradient(0, 0, 1, 0xFF8F1D4B, 0xFFCB4579, Shader.TileMode.CLAMP)
                    : new RadialGradient(0, 0, 1, 0xFFFFFCFC, 0xFFF9C3D4, Shader.TileMode.CLAMP));
            c.drawPath(flower, p);
            c.drawPath(flower, line(k, on ? 0xFF8F1D4B : 0xFFDB88A6, 1.8f * k.unit / radius));
            c.restore();
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFFFFFFF : t.text; }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction);
            int lit = Math.round(f * 20);
            for (int i = 0; i < 20; i++) {
                c.save();
                c.rotate(i * 18, x, y);
                c.translate(x, y - radius);
                float s = (i < lit ? 20 : 14) * u;
                c.scale(s, s * 1.05f);
                if (i < lit) {
                    Paint p = k.clean();
                    p.setShader(new LinearGradient(0, 0.5f, 0, -0.5f, 0xFFB02A5E, 0xFFF08DB0, Shader.TileMode.CLAMP));
                    c.drawPath(petal, p);
                } else c.drawPath(petal, fill(k, 0x66E3A3B8));
                c.restore();
            }
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            k.emblem(c, crest, x, y, width * 0.66f, false, 0, alpha);
        }
    }

    // ---------------------------------------------------------------- Mecha

    /** Scratched armour plate with bolts and hazard paint, and machined segment gauges. */
    private static final class Armour extends Skin {
        Armour() {
            photo = "bg_an_armour";
            titleFont = "an_saira";
            bodyFont = "an_chakra";
            bodyBoldFont = "an_chakra_bold";
            titleScale = 0.9f;
            bodyScale = 0.92f;
            upperTitles = true;
            crest = "em_an_chevron";
            side = "em_an_fins";
            tintEmblems = false;
            shape = Shape.CUT;
            finish = Finish.METAL;
            gauge = Gauge.SEGMENTS;
        }

        @Override public Path outline(RectF r, float radius) {
            float q = Math.min(radius * 0.8f, Math.min(r.width(), r.height()) * 0.28f);
            return poly(r.left + q, r.top, r.right, r.top, r.right, r.bottom - q, r.right - q, r.bottom, r.left, r.bottom, r.left, r.top + q);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, b = 5 * u;
            Path o = outline(r, radius);
            Paint p = fill(k, 0xFF1B2934);
            p.setShadowLayer(16 * u, 0, 8 * u, 0xB3000000);
            c.drawPath(o, p);
            material(c, o, r, "tx_an_armour", 560, 255, k);
            c.save();
            c.clipPath(o);
            p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0x3DBFE4F5, 0x0ABFE4F5, 0x2E000000, 0x14BFE4F5, 0x4D000000}, null, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            c.drawRect(r.left, r.top, r.right, r.top + b * 0.5f, fill(k, 0x80D8F0FA));
            c.drawRect(r.left, r.bottom - b, r.right, r.bottom, fill(k, 0x8C000000));
            c.drawRect(r.right - b, r.top, r.right, r.bottom, fill(k, 0x59000000));
            boolean big = r.width() > 300 * u;
            if (big || r.height() > 200 * u) {       // painted hazard tab on the top edge
                float w = Math.min(r.width() * 0.30f, 150 * u), x1 = r.right - 34 * u, h = 13 * u;
                Path tab = poly(x1 - w, r.top, x1, r.top, x1 - h, r.top + h, x1 - w + h, r.top + h);
                material(c, tab, r, "tx_an_hazard", 110, 255, k);
                c.drawPath(tab, line(k, 0xB3000000, 1.5f * u));
            }
            shade(c, state);
            c.restore();
            p = line(k, 0xFF9FC0D0, (state == FOCUSED ? 5 : 2) * u);
            if (state == FOCUSED) p.setColor(t.accent);
            else p.setShader(down(r, 0xFFA9C8D6, 0xFF3A5060));
            c.drawPath(o, p);
            if (Math.min(r.width(), r.height()) > 120 * u) {
                float m = 15 * u;
                bolt(c, r.right - m, r.top + m, k);
                bolt(c, r.left + m, r.bottom - m, k);
            }
        }

        private static void bolt(Canvas c, float x, float y, Kit k) {
            float u = k.unit;
            c.drawCircle(x, y + u, 7.5f * u, fill(k, 0x99000000));
            Paint p = k.clean();
            p.setShader(new LinearGradient(x, y - 6 * u, x, y + 6 * u, 0xFFD3E2EA, 0xFF4C5F6C, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 6 * u, p);
            c.drawLine(x - 3.5f * u, y - 2.5f * u, x + 3.5f * u, y + 2.5f * u, line(k, 0xFF1A252D, 1.8f * u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = r.height() * 0.28f;
            Path o = poly(r.left + q, r.top, r.right, r.top, r.right, r.bottom - q, r.right - q, r.bottom, r.left, r.bottom, r.left, r.top + q);
            boolean on = state == ON;
            Paint p = k.clean();
            if (on) p.setShadowLayer(14 * u, 0, 0, 0x994FE3D0);
            p.setShader(down(r, on ? 0xFF8BF5E6 : 0xFF4A6373, on ? 0xFF2DB8A6 : 0xFF22323E));
            c.drawPath(o, p);
            material(c, o, r, "tx_an_armour", 300, on ? 26 : 60, k);
            c.save();
            c.clipPath(o);
            c.drawRect(r.left, r.top, r.right, r.top + 2.5f * u, fill(k, 0x8CFFFFFF));
            c.drawRect(r.left, r.bottom - 4 * u, r.right, r.bottom, fill(k, 0x59000000));
            shade(c, state);
            c.restore();
            c.drawPath(o, line(k, state == FOCUSED ? 0xFFFFFFFF : 0xFF0A1118, (state == FOCUSED ? 5 : 2) * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit;
            Path o = hex(x, y, radius * 1.06f), in = hex(x, y, radius * 0.84f);
            Paint p = k.clean();
            if (on) p.setShadowLayer(16 * u, 0, 0, 0xB34FE3D0);
            p.setShader(new LinearGradient(x, y - radius, x, y + radius, 0xFFC3D8E2, 0xFF3A4D5A, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            c.drawPath(o, line(k, 0xFF0A1118, 2 * u));
            p = k.clean();
            p.setShader(new LinearGradient(x, y - radius, x, y + radius, on ? 0xFF7DF2E1 : 0xFF15212A, on ? 0xFF27AD9C : 0xFF2A3C49, Shader.TileMode.CLAMP));
            c.drawPath(in, p);
            c.drawPath(in, line(k, 0xCC0A1118, 2 * u));
        }

        private static Path hex(float x, float y, float r) {
            float[] v = new float[12];
            for (int i = 0; i < 6; i++) {
                v[i * 2] = x + cos(i * 60) * r;
                v[i * 2 + 1] = y + sin(i * 60) * r;
            }
            return poly(v);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction), o = radius + 7 * u, i0 = radius - 7 * u;
            int n = 21, lit = Math.round(f * n);
            c.drawArc(new RectF(x - radius, y - radius, x + radius, y + radius), 132, 276, false, line(k, 0xA6060B10, 19 * u));
            for (int i = 0; i < n; i++) {
                float a = 135 + i * 270f / n + 1.6f, b = a + 270f / n - 3.2f;
                int on = i >= 17 ? 0xFFFFA32E : t.accent;
                Path s = poly(x + cos(a + 2) * o, y + sin(a + 2) * o, x + cos(b + 2) * o, y + sin(b + 2) * o,
                        x + cos(b) * i0, y + sin(b) * i0, x + cos(a) * i0, y + sin(a) * i0);
                if (i < lit) c.drawPath(s, line(k, alpha(on, 0x40), 5 * u));
                c.drawPath(s, fill(k, i < lit ? on : i >= 17 ? 0x59FFA32E : 0x4D8FB8CC));
            }
            c.drawArc(new RectF(x - radius + 13 * u, y - radius + 13 * u, x + radius - 13 * u, y + radius - 13 * u),
                    135, 270, false, line(k, 0x668FB8CC, 1.4f * u));
        }
    }

    // ---------------------------------------------------------------- Shonen

    /** A printed comic page: heavy ink outlines, hard shadows, halftone and a burst behind whatever is on. */
    private static final class Comic extends Skin {
        private static final int INK = 0xFF120A10, RED = 0xFFD5161F, YELLOW = 0xFFFFD21F;

        Comic() {
            photo = "bg_an_burst";
            titleFont = "an_bangers";
            bodyFont = bodyBoldFont = "an_comicneue";
            titleScale = 1.14f;
            bodyScale = 1.02f;
            upperTitles = true;
            crest = "em_an_impact";
            side = "em_an_bolt";
            tintEmblems = false;
            shape = Shape.SQUARE;
            finish = Finish.FLAT;
            gauge = Gauge.BLOCKS;
        }

        @Override public Path outline(RectF r, float radius) {
            float q = Math.min(7 * Math.max(1, radius / 40), r.height() * 0.05f);
            return poly(r.left + q * 0.6f, r.top + q, r.right - q * 0.3f, r.top, r.right, r.bottom - q * 0.8f, r.left, r.bottom);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius);
            c.save();
            c.translate(8 * u, 8 * u);
            c.drawPath(o, fill(k, INK));
            c.restore();
            c.drawPath(o, fill(k, 0xFFFFFDF4));
            material(c, o, r, "tx_an_comic", 420, 255, k);
            c.save();
            c.clipPath(o);      // halftone fading in from the lower right corner
            float step = 13 * u, reach = Math.min(Math.min(r.width(), r.height()) * 0.55f, 170 * u);
            Paint p = fill(k, 0xB3FFB42E);
            for (int j = 0; j * step < reach; j++) for (int i = 0; (i + j) * step < reach; i++) {
                float d = (i + j) * step / reach;
                c.drawCircle(r.right - (i + (j % 2) * 0.5f) * step, r.bottom - j * step, step * 0.60f * (1 - d), p);
            }
            shade(c, state);
            c.restore();
            p = line(k, state == FOCUSED ? RED : INK, (state == FOCUSED ? 9 : 5.5f) * u);
            p.setStrokeJoin(Paint.Join.MITER);
            c.drawPath(o, p);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, s = Math.min(r.height() * 0.2f, r.width() * 0.1f);
            Path o = poly(r.left + s, r.top, r.right, r.top, r.right - s, r.bottom, r.left, r.bottom);
            if (state != PRESSED) {
                c.save();
                c.translate(4 * u, 5 * u);
                c.drawPath(o, fill(k, INK));
                c.restore();
            }
            c.drawPath(o, fill(k, state == ON ? RED : YELLOW));
            c.drawPath(o, line(k, state == FOCUSED ? RED : INK, (state == FOCUSED ? 7 : 4) * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit;
            if (on) {
                float[] v = new float[72];
                for (int i = 0; i < 36; i++) {
                    float a = i * 10 - 90, q = radius * (i % 2 == 0 ? 1.20f + 0.06f * sin(i * 77) : 0.98f);
                    v[i * 2] = x + cos(a) * q;
                    v[i * 2 + 1] = y + sin(a) * q;
                }
                Path burst = poly(v);
                c.save();
                c.translate(4 * u, 4 * u);
                c.drawPath(burst, fill(k, INK));
                c.restore();
                c.drawPath(burst, fill(k, YELLOW));
                c.drawPath(burst, line(k, INK, 3.5f * u));
                c.drawCircle(x, y, radius * 0.84f, fill(k, RED));
                c.drawCircle(x, y, radius * 0.84f, line(k, INK, 3.5f * u));
            } else {
                c.drawCircle(x + 4 * u, y + 5 * u, radius, fill(k, INK));
                c.drawCircle(x, y, radius, fill(k, 0xFFFFFFFF));
                c.drawCircle(x, y, radius, line(k, INK, 4 * u));
            }
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFFFFFFF : INK; }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction), w = 12 * u;
            RectF b = new RectF(x - radius, y - radius, x + radius, y + radius);
            c.drawCircle(x + 3 * u, y + 4 * u, radius, line(k, INK, w + 6 * u));
            c.drawCircle(x, y, radius, line(k, INK, w + 6 * u));
            c.drawCircle(x, y, radius, line(k, 0xFFFFFFFF, w));
            c.drawArc(b, -90, 360 * f, false, line(k, RED, w));
            Paint p = line(k, 0xFFFF9A1F, w * 0.36f);
            c.drawArc(new RectF(b.left - w * 0.3f, b.top - w * 0.3f, b.right + w * 0.3f, b.bottom + w * 0.3f), -90, 360 * f, false, p);
            p = line(k, INK, 3.5f * u);
            for (int i = 0; i < 10; i++) {
                float a = i * 36 - 90;
                c.drawLine(x + cos(a) * (radius - w / 2), y + sin(a) * (radius - w / 2),
                        x + cos(a) * (radius + w / 2), y + sin(a) * (radius + w / 2), p);
            }
        }
    }
}
