package com.antonio.thorhalo.theme;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import java.util.Map;

/** Y2K Chrome, Chrome, Holographic and Gunmetal. */
final class SkinsMetal {
    static void add(Map<String, Skin> skins) {
        skins.put("y2k", new Y2k());
        skins.put("chrome", new Steel());
        skins.put("holo", new Holo());
        skins.put("gunmetal", new Gunmetal());
    }

    // ---------------------------------------------------------------- shared drawing

    static RectF inset(RectF r, float by) {
        return new RectF(r.left + by, r.top + by, r.right - by, r.bottom - by);
    }

    static int alpha(int colour, int a) { return (colour & 0xFFFFFF) | a << 24; }

    static float unit(float fraction) {
        return Float.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction));
    }

    static Path round(RectF r, float q) {
        Path p = new Path();
        q = Math.min(q, Math.min(r.width(), r.height()) / 2);
        p.addRoundRect(r, q, q, Path.Direction.CW);
        return p;
    }

    static void shadow(Canvas c, Path o, float blur, float down, int colour, Kit k) {
        Paint p = k.clean();
        p.setColor(0xFF000000 | colour);
        p.setShadowLayer(blur, 0, down, colour);
        c.drawPath(o, p);
    }

    static void stroke(Canvas c, Path o, float width, int colour, Kit k) {
        Paint p = k.clean();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(colour);
        c.drawPath(o, p);
    }

    /** A rendered picture centred on x, y; half is half its drawn width. */
    static void sprite(Canvas c, String name, float x, float y, float half, Kit k) {
        Bitmap b = k.bitmap(name);
        if (b == null) return;
        c.drawBitmap(b, null, new RectF(x - half, y - half, x + half, y + half), k.clean());
    }

    /** Stretches the middle of a rendered frame and keeps its corners: from is in picture pixels, to on screen. */
    static void nine(Canvas c, String name, RectF r, int from, float to, Kit k) {
        Bitmap b = k.bitmap(name);
        if (b == null) return;
        to = Math.min(to, Math.min(r.width(), r.height()) / 2);
        int w = b.getWidth(), h = b.getHeight();
        int[] sx = {0, from, w - from, w}, sy = {0, from, h - from, h};
        float[] dx = {r.left, r.left + to, r.right - to, r.right}, dy = {r.top, r.top + to, r.bottom - to, r.bottom};
        Paint p = k.clean();
        // Without this the joins between the nine parts show as hairlines.
        p.setAntiAlias(false);
        Rect s = new Rect();
        RectF d = new RectF();
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (i == 1 && j == 1 && from * 2 < Math.min(w, h) - 40) continue;
                s.set(sx[i], sy[j], sx[i + 1], sy[j + 1]);
                d.set(Math.round(dx[i]), Math.round(dy[j]), Math.round(dx[i + 1]), Math.round(dy[j + 1]));
                if (d.width() > 0 && d.height() > 0) c.drawBitmap(b, s, d, p);
            }
        }
    }

    /** Dark behind the top bar, so its writing reads on a busy picture. */
    static void scrim(Canvas c, float w, float h, int colour, Kit k) {
        Paint p = k.clean();
        p.setShader(new LinearGradient(0, 0, 0, h * 0.13f, colour, colour & 0xFFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h * 0.13f, p);
    }

    static void arc(Canvas c, float x, float y, float r, float from, float sweep, float width, int colour, Kit k) {
        Paint p = k.clean();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(colour);
        c.drawArc(x - r, y - r, x + r, y + r, from, sweep, false, p);
    }

    // ---------------------------------------------------------------- Y2K Chrome: liquid mirror chrome

    private static final class Y2k extends Skin {
        Y2k() {
            photo = "bg_y2k";
            titleFont = "me_audiowide";
            bodyFont = "me_oxanium";
            bodyBoldFont = "me_oxanium_bold";
            titleScale = 0.78f;
            crest = "em_y2k_star";
            side = "em_y2k_side";
            tintEmblems = false;
            finish = Finish.GLOSS;
            gauge = Gauge.SEGMENTS;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            scrim(c, w, h, 0xA8070B2C, k);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, to = Math.min(58 * u, Math.min(r.width(), r.height()) / 2);
            shadow(c, round(r, to * 0.8f), 16 * u, 6 * u, 0x90040620, k);
            RectF in = inset(r, to * 0.16f);
            Path o = round(in, to * 0.62f);
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, t.cardTop | 0xFF000000, t.cardBottom | 0xFF000000,
                    Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            c.save();
            c.clipPath(o);
            k.cover(c, "tx_y2k_liquid", in, state == ON ? 190 : 120);
            // the long curved shine of a moulded plastic window
            float drop = Math.min(r.height() * 0.3f, 90 * u);
            Path g = new Path();
            g.moveTo(r.left, r.top);
            g.lineTo(r.right, r.top);
            g.lineTo(r.right, r.top + drop * 0.45f);
            g.quadTo(r.centerX(), r.top + drop * 1.25f, r.left, r.top + drop);
            g.close();
            p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.top + drop, 0x46DCE8FF, 0x0CDCE8FF, Shader.TileMode.CLAMP));
            c.drawPath(g, p);
            if (state == PRESSED) c.drawColor(0x50000010);
            c.restore();
            nine(c, "tx_y2k_rim", r, 84, to, k);
            if (state == FOCUSED || state == ON) stroke(c, round(in, to * 0.62f), 4 * u, t.accent, k);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, to = Math.min(r.height() / 2, 46 * u);
            shadow(c, round(inset(r, 2 * u), to), 8 * u, 3 * u, state == ON ? 0x807CF4FF : 0x80040620, k);
            nine(c, state == ON ? "tx_y2k_pill_on" : "tx_y2k_pill", r, 95, to, k);
            if (state == PRESSED) {
                Paint p = k.clean();
                p.setColor(0x50000010);
                c.drawPath(round(r, to), p);
            }
            if (state == FOCUSED) stroke(c, round(inset(r, 5 * u), to), 4 * u, t.accent, k);
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            Paint p = k.clean();
            int glow = on ? t.accent : 0x040620;
            p.setShader(new RadialGradient(x, y + (on ? 0 : radius * 0.12f), radius * 1.4f,
                    new int[]{alpha(glow, 0xCC), alpha(glow, 0x99), alpha(glow, 0)}, new float[]{0, 0.68f, 1},
                    Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius * 1.45f, p);
            sprite(c, on ? "tx_y2k_orb_on" : "tx_y2k_orb", x, y, radius * 1.06f, k);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float half = radius * 1.14f, mid = half * 0.80f, wide = half * 0.13f;
            int lit = Math.round(unit(fraction) * 24);
            Paint p = k.clean();
            p.setColor(0xE0060A28);
            c.drawCircle(x, y, half * 0.92f, p);
            for (int i = 0; i < 24; i++) {
                boolean on = i < lit;
                int hue = mix(t.accent, t.alert, Math.max(0, (i - 9) / 15f));
                if (on) arc(c, x, y, mid, -90 + i * 15, 15, wide * 1.7f, alpha(hue, 0x38), k);
                arc(c, x, y, mid, -90 + i * 15 + 2, 11, wide, on ? hue : 0xFF26315F, k);
                if (on) arc(c, x, y, mid + wide * 0.2f, -90 + i * 15 + 3, 9, wide * 0.25f, 0xB0FFFFFF, k);
            }
            sprite(c, "tx_y2k_bezel", x, y, half, k);
        }
    }

    // ---------------------------------------------------------------- Chrome: a bright machine-shop fascia

    private static final class Steel extends Skin {
        Steel() {
            photo = "bg_steel";
            titleFont = "me_bigshoulders";
            bodyFont = "me_barlowsc";
            bodyBoldFont = "me_barlowsc_bold";
            titleScale = 1.12f;
            bodyScale = 1.04f;
            upperTitles = true;
            crest = "em_steel_bearing";
            side = "em_steel_spanner";
            tintEmblems = false;
            shape = Shape.SQUARE;
            finish = Finish.METAL;
            gauge = Gauge.DIAL;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            scrim(c, w, h, 0xC8F2F5F8, k);
        }

        private void plate(Canvas c, RectF r, float q, int state, boolean groove, Kit k, Theme t) {
            float u = k.unit;
            Path o = round(r, q);
            shadow(c, o, 9 * u, 4 * u, 0x8010161C, k);
            Paint p = k.clean();
            boolean on = state == ON;
            p.setColor(0xFFC9CED3);
            p.setShader(k.tiles("tx_steel_brushed", 420 * u, true, r.left, r.top));
            c.drawPath(o, p);
            // broad soft reflections across the brushing
            p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.top + r.width() * 0.35f,
                    on ? new int[]{0xE60C3F86, 0xE61A5FB8, 0xE60B3876, 0xE61A5FB8, 0xE60C3F86}
                            : new int[]{0x18404A54, 0x60FFFFFF, 0x10404A54, 0x50FFFFFF, 0x20404A54},
                    new float[]{0, 0.28f, 0.5f, 0.74f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            if (state == PRESSED) {
                p = k.clean();
                p.setColor(0x38101820);
                c.drawPath(o, p);
            }
            // chamfer: polished along the top edge, dark beneath
            RectF e = inset(r, 1.5f * u);
            p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * u);
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xFFFFFFFF, 0xFFB4BBC2, 0xFF59626B},
                    new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(round(e, q), p);
            stroke(c, o, u, 0xFF4B545D, k);
            if (groove) {
                stroke(c, round(inset(r, 11 * u), q * 0.6f), 2 * u, 0x80454E58, k);
                stroke(c, round(inset(r, 12.8f * u), q * 0.6f), 1.5f * u, 0xD0FFFFFF, k);
            }
            if (state == FOCUSED) stroke(c, round(inset(r, 3 * u), q), 5 * u, t.accent, k);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            plate(c, r, 12 * u, state == ON ? FOCUSED : state, true, k, t);
            if (r.width() < 150 * u || r.height() < 150 * u) return;
            int screws = r.width() < 260 * u ? 2 : 4;
            float in = 26 * u;
            for (int i = 0; i < screws; i++) sprite(c, "tx_steel_screw", i % 2 == 0 ? r.left + in : r.right - in,
                    i < 2 ? r.top + in : r.bottom - in, 11 * u, k);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            plate(c, r, 7 * k.unit, state, false, k, t);
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            Paint p = k.clean();
            p.setShader(new RadialGradient(x, y + radius * 0.14f, radius * 1.2f, new int[]{0xA010161C, 0xA010161C, 0},
                    new float[]{0, 0.78f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y + radius * 0.14f, radius * 1.2f, p);
            sprite(c, on ? "tx_steel_knob_on" : "tx_steel_knob", x, y, radius * 1.05f, k);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFFFFFFF : t.text; }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, half = radius * 1.14f, rim = half * 0.84f;
            Paint p = k.clean();
            p.setShader(new RadialGradient(x, y - half * 0.3f, half * 1.3f, 0xFFFFFFFF, 0xFFDDE0E0, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, half * 0.9f, p);
            arc(c, x, y, rim - 3 * u, 365, 40, 6 * u, 0xFFC62F22, k);
            p = k.clean();
            p.setColor(0xFF1B2127);
            for (int i = 0; i <= 30; i++) {
                double a = Math.toRadians(135 + i * 9);
                boolean major = i % 5 == 0;
                float cos = (float) Math.cos(a), sin = (float) Math.sin(a), from = rim - (major ? 11 : 6) * u;
                p.setStrokeWidth((major ? 2.6f : 1.2f) * u);
                c.drawLine(x + cos * from, y + sin * from, x + cos * rim, y + sin * rim, p);
            }
            // a pointer riding the scale, clear of the value in the middle
            c.save();
            c.rotate(135 + 270 * unit(fraction), x, y);
            Path n = new Path();
            n.moveTo(x + rim - 1 * u, y);
            n.lineTo(x + half * 0.5f, y - 6 * u);
            n.lineTo(x + half * 0.5f, y + 6 * u);
            n.close();
            p = k.clean();
            p.setColor(0xFFD0281A);
            p.setShadowLayer(3 * u, 0, 2 * u, 0x80000000);
            c.drawPath(n, p);
            c.restore();
            sprite(c, "tx_steel_bezel", x, y, half, k);
        }
    }

    // ---------------------------------------------------------------- Holographic: iridescent foil card

    private static final class Holo extends Skin {
        private static final int[] RAINBOW = {0xFF7DF3FF, 0xFF8F9BFF, 0xFFE58BFF, 0xFFFF8FC0, 0xFFFFD98A, 0xFFA4FFA0, 0xFF7DF3FF};

        Holo() {
            photo = "bg_holo";
            titleFont = "me_unbounded";
            bodyFont = "me_outfit";
            bodyBoldFont = "me_outfit_bold";
            titleScale = 0.75f;
            crest = "em_holo_gem";
            side = "em_holo_stars";
            tintEmblems = false;
            gauge = Gauge.RING;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            scrim(c, w, h, 0xF0140F28, k);
        }

        private void foil(Canvas c, Path o, float width, RectF r, Kit k) {
            Paint p = k.clean();
            p.setColor(0xFFE0D4FF);
            p.setShader(k.tiles("tx_holo_foil", 300 * k.unit, true, r.left, r.top));
            if (width > 0) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(width);
            }
            c.drawPath(o, p);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(radius, 34 * u);
            shadow(c, round(r, q), 16 * u, 6 * u, 0xA00A0618, k);
            Path o = round(inset(r, 6 * u), q - 6 * u);
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, t.cardTop | 0xFF000000, t.cardBottom | 0xFF000000,
                    Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            // the card's own faint rainbow, as if tilted to the light
            p = k.clean();
            p.setShader(new LinearGradient(r.left, r.bottom, r.right, r.top,
                    new int[]{0x387DF3FF, 0x208F9BFF, 0x38E58BFF, 0x18FF8FC0, 0x2CFFD98A, 0x24A4FFA0}, null,
                    Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            if (state == PRESSED) {
                p = k.clean();
                p.setColor(0x40000000);
                c.drawPath(o, p);
            }
            foil(c, o, (state == FOCUSED || state == ON ? 18 : 13) * u, r, k);
            stroke(c, round(inset(r, 1 * u), q), 1.5f * u, 0xE0FFFFFF, k);
            stroke(c, round(inset(r, 11.5f * u), q - 11 * u), 1.2f * u, 0x90FFFFFF, k);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(r.height() / 2, 36 * u);
            RectF in = inset(r, 2 * u);
            Path o = round(in, q);
            if (state == ON) {
                shadow(c, o, 12 * u, 0, 0x90C9A8FF, k);
                foil(c, o, 0, r, k);
                Paint p = k.clean();
                p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0x90FFFFFF, 0x30FFFFFF, Shader.TileMode.CLAMP));
                c.drawPath(o, p);
                stroke(c, o, 2 * u, 0xFFFFFFFF, k);
                return;
            }
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFF473C72, 0xFF1D1638, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            if (state == PRESSED) c.drawPath(o, dim(k));
            foil(c, o, (state == FOCUSED ? 8 : 4) * u, r, k);
        }

        private Paint dim(Kit k) {
            Paint p = k.clean();
            p.setColor(0x50000000);
            return p;
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFF171028 : t.text; }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = unit(fraction), w = 10 * u;
            arc(c, x, y, radius, 0, 360, w, 0x38D9CCFF, k);
            for (int pass = 0; pass < 2 && f > 0; pass++) {
                Paint p = k.clean();
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(pass == 0 ? w * 2.1f : w);
                p.setShader(new SweepGradient(x, y, RAINBOW, null));
                p.setAlpha(pass == 0 ? 60 : 255);
                c.drawArc(x - radius, y - radius, x + radius, y + radius, -90, 360 * f, false, p);
            }
            if (f > 0) arc(c, x, y, radius + w * 0.22f, -90, 360 * f, w * 0.18f, 0xC0FFFFFF, k);
        }
    }

    // ---------------------------------------------------------------- Gunmetal: bolted, scratched armour plate

    private static final class Gunmetal extends Skin {
        Gunmetal() {
            photo = "bg_gunmetal";
            titleFont = "me_saira_stencil";
            bodyFont = "me_share_tech";
            upperTitles = true;
            crest = "em_gun_gear";
            side = "em_gun_hazard";
            shape = Shape.CUT;
            finish = Finish.BEVEL;
            gauge = Gauge.BLOCKS;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            scrim(c, w, h, 0xC80C0F11, k);
        }

        /** A plate with all four corners cut away. */
        private Path cut(RectF r, float q) {
            q = Math.min(q, Math.min(r.width(), r.height()) * 0.4f);
            Path o = new Path();
            o.moveTo(r.left + q, r.top);
            o.lineTo(r.right - q, r.top);
            o.lineTo(r.right, r.top + q);
            o.lineTo(r.right, r.bottom - q);
            o.lineTo(r.right - q, r.bottom);
            o.lineTo(r.left + q, r.bottom);
            o.lineTo(r.left, r.bottom - q);
            o.lineTo(r.left, r.top + q);
            o.close();
            return o;
        }

        private void plate(Canvas c, RectF r, float q, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = cut(r, q);
            shadow(c, o, 10 * u, 5 * u, 0xC0000000, k);
            Paint p = k.clean();
            p.setColor(0xFF24282B);
            p.setShader(k.tiles("tx_gun_plate", 512 * u, true, r.left, r.top));
            c.drawPath(o, p);
            p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0x1CFFFFFF, 0x5A000000, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            if (state == PRESSED) {
                p = k.clean();
                p.setColor(0x60000000);
                c.drawPath(o, p);
            }
            p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.MITER);
            p.setStrokeWidth(4 * u);
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xFF97A2A8, 0xFF434B50, 0xFF15191B},
                    new float[]{0, 0.35f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(cut(inset(r, 2 * u), q), p);
            if (state == FOCUSED) stroke(c, cut(inset(r, 4 * u), q), 5 * u, t.accent, k);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            plate(c, r, 24 * u, state == ON ? FOCUSED : state, k, t);
            if (r.width() < 150 * u || r.height() < 150 * u) return;
            int bolts = r.width() < 260 * u ? 2 : 4;
            float a = 34 * u, b = 20 * u;
            for (int i = 0; i < bolts; i++) sprite(c, "tx_gun_bolt", i % 2 == 0 ? r.left + a : r.right - a,
                    i < 2 ? r.top + b : r.bottom - b, 12 * u, k);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = 12 * u;
            plate(c, r, q, state, k, t);
            if (state != ON) return;
            Path o = cut(inset(r, 3 * u), q);
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, mix(t.accent, 0xFFFFFF, 0.25f), mix(t.accent, 0, 0.14f),
                    Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            // hazard tape at both ends
            float band = Math.min(24 * u, r.width() * 0.12f), s = 9 * u;
            c.save();
            c.clipPath(o);
            p = k.clean();
            p.setColor(0xFF15181A);
            p.setStrokeWidth(s * 0.8f);
            for (int end = 0; end < 2; end++) {
                c.save();
                float l = end == 0 ? r.left : r.right - band;
                c.clipRect(l, r.top, l + band, r.bottom);
                for (float y = r.top - band; y < r.bottom + band; y += s * 1.8f) c.drawLine(l - s, y + band + s, l + band + s, y - s, p);
                c.restore();
            }
            c.restore();
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            Paint p = k.clean();
            int glow = on ? t.accent : 0;
            p.setShader(new RadialGradient(x, y + (on ? 0 : radius * 0.1f), radius * 1.35f,
                    new int[]{alpha(glow, 0xB0), alpha(glow, 0x90), alpha(glow, 0)}, new float[]{0, 0.66f, 1},
                    Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius * 1.4f, p);
            sprite(c, on ? "tx_gun_hex_on" : "tx_gun_hex", x, y, radius * 1.16f, k);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, w = 15 * u;
            int lit = Math.round(unit(fraction) * 18);
            arc(c, x, y, radius, 0, 360, w + 8 * u, 0xFF0B0D0E, k);
            arc(c, x, y, radius + w / 2 + 4 * u, 20, 140, 2 * u, 0xFF6F7A80, k);
            for (int i = 0; i < 18; i++) {
                int hue = i > 14 ? t.alert : t.accent;
                if (i < lit) arc(c, x, y, radius, -90 + i * 20, 20, w + 6 * u, alpha(hue, 0x40), k);
                arc(c, x, y, radius, -90 + i * 20 + 2.5f, 15, w, i < lit ? hue : 0xFF2C3236, k);
            }
        }
    }
}
