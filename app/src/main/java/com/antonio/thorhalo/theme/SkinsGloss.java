package com.antonio.thorhalo.theme;

import static com.antonio.thorhalo.theme.SkinsMetal.alpha;
import static com.antonio.thorhalo.theme.SkinsMetal.arc;
import static com.antonio.thorhalo.theme.SkinsMetal.inset;
import static com.antonio.thorhalo.theme.SkinsMetal.round;
import static com.antonio.thorhalo.theme.SkinsMetal.scrim;
import static com.antonio.thorhalo.theme.SkinsMetal.shadow;
import static com.antonio.thorhalo.theme.SkinsMetal.stroke;
import static com.antonio.thorhalo.theme.SkinsMetal.unit;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import java.util.Map;

/** Black, White, Glass and Frutiger Aero. */
final class SkinsGloss {
    static void add(Map<String, Skin> skins) {
        skins.put("black", new Black());
        skins.put("white", new White());
        skins.put("glass", new Glass());
        skins.put("aero", new Aero());
    }

    // ---------------------------------------------------------------- Black: unlit pixels and hairlines

    private static final class Black extends Skin {
        Black() {
            titleFont = "me_inter_tight_thin";
            bodyFont = "me_inter_tight";
            bodyBoldFont = "me_inter_tight_bold";
            bodyScale = 0.94f;
            crest = "em_black_eclipse";
            side = "em_black_line";
            shape = Shape.SQUARE;
            finish = Finish.FLAT;
            gauge = Gauge.DOTS;
            stroke = 1;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            c.drawColor(0xFF000000);
            // one vast eclipse: a hairline limb that is lit on a single side
            float r = h * 0.62f, x = w * 0.60f, y = h * 0.60f;
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            int[] light = {0x10FFFFFF, 0x08FFFFFF, 0x18FFFFFF, 0xB0FFFFFF, 0x30FFFFFF, 0x10FFFFFF};
            for (int i = 0; i < 4; i++) {
                p.setStrokeWidth((1.2f + i * i * 7) * k.unit);
                p.setShader(new SweepGradient(x, y, light, new float[]{0, 0.35f, 0.52f, 0.66f, 0.80f, 1}));
                p.setAlpha(i == 0 ? 255 : 44 / i);
                c.drawCircle(x, y, r - i * i * 3.5f * k.unit, p);
            }
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, l = 22 * u;
            Paint p = k.clean();
            p.setColor(state == PRESSED ? 0xFF1C1C1C : state == ON ? 0xFF141414 : 0xC0000000);
            c.drawRect(r, p);
            RectF e = inset(r, 0.75f * u);
            p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((state == FOCUSED ? 4 : 1.2f) * u);
            p.setColor(state == FOCUSED ? 0xFFFFFFFF : 0x48FFFFFF);
            c.drawRect(e, p);
            // register marks
            p.setStrokeWidth(2.4f * u);
            p.setColor(0xFFFFFFFF);
            for (int i = 0; i < 4; i++) {
                float x = i % 2 == 0 ? e.left : e.right, y = i < 2 ? e.top : e.bottom;
                float dx = i % 2 == 0 ? l : -l, dy = i < 2 ? l : -l;
                c.drawLine(x, y, x + dx, y, p);
                c.drawLine(x, y, x, y + dy, p);
            }
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            Paint p = k.clean();
            p.setColor(state == ON ? 0xFFFFFFFF : state == PRESSED ? 0xFF2A2A2A : 0xFF000000);
            c.drawRect(r, p);
            if (state != ON) stroke(c, outline(inset(r, u), 0), (state == FOCUSED ? 4 : 1.3f) * u,
                    state == FOCUSED ? 0xFFFFFFFF : 0x80FFFFFF, k);
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit;
            Paint p = k.clean();
            p.setColor(on ? 0xFFFFFFFF : 0xFF000000);
            c.drawCircle(x, y, radius * (on ? 0.86f : 1), p);
            arc(c, x, y, radius, 0, 360, 1.3f * u, on ? 0xFFFFFFFF : 0x60FFFFFF, k);
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            k.emblem(c, crest, x, y - width * 0.1f, width * 0.5f, false, t.accent, alpha);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit;
            int lit = Math.round(unit(fraction) * 60);
            Paint p = k.clean();
            p.setStrokeCap(Paint.Cap.BUTT);
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(-90 + i * 6);
                float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
                float from = radius - (i < lit ? 9 : 2) * u, to = radius + 5 * u;
                p.setStrokeWidth((i < lit ? 2.2f : 1.1f) * u);
                p.setColor(i < lit ? 0xFFFFFFFF : 0x70FFFFFF);
                c.drawLine(x + cos * from, y + sin * from, x + cos * to, y + sin * to, p);
            }
        }
    }

    // ---------------------------------------------------------------- White: marble slabs, brass inlay, Didone type

    private static final class White extends Skin {
        private static final int BRASS = 0xFFA27C3C;

        White() {
            photo = "bg_marble";
            titleFont = "me_bodoni_moda";
            bodyFont = "me_spectral";
            bodyBoldFont = "me_spectral_bold";
            titleScale = 1.04f;
            crest = "em_marble_laurel";
            side = "em_marble_olive";
            finish = Finish.PAPER;
            gauge = Gauge.RING;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            scrim(c, w, h, 0xB0FFFFFF, k);
        }

        private void slab(Canvas c, RectF r, float q, Kit k) {
            float u = k.unit;
            Path o = round(r, q);
            shadow(c, o, 20 * u, 9 * u, 0x50342C22, k);
            Paint p = k.clean();
            p.setColor(0xFFF8F7F5);
            p.setShader(k.tiles("tx_marble_slab", 900 * u, true, r.left - r.width() * 0.3f, r.top * 0.4f));
            c.drawPath(o, p);
            p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0x60FFFFFF, 0x10807464, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            stroke(c, round(inset(r, 1.2f * u), q), 2.4f * u, 0xFFFFFFFF, k);
        }

        private void inlay(Canvas c, RectF r, float q, float width, Kit k) {
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width);
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xFFD9B672, 0xFF8C6728, 0xFFE2C58A, 0xFF8C6728, 0xFFCDA65C}, null, Shader.TileMode.CLAMP));
            c.drawPath(round(r, q), p);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            slab(c, r, 6 * u, k);
            if (state == PRESSED) {
                Paint p = k.clean();
                p.setColor(0x18000000);
                c.drawRect(r, p);
            }
            inlay(c, inset(r, 9 * u), 2 * u, (state == FOCUSED || state == ON ? 5 : 2) * u, k);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = r.height() / 2;
            Path o = round(r, q);
            shadow(c, o, 7 * u, 3 * u, 0x48342C22, k);
            Paint p = k.clean();
            if (state == ON) p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFF33322F, 0xFF121211, Shader.TileMode.CLAMP));
            else p.setColor(state == PRESSED ? 0xFFE4E0D8 : 0xFFFEFDFB);
            c.drawPath(o, p);
            inlay(c, inset(r, 1.5f * u), q, (state == FOCUSED ? 6 : state == ON ? 3 : 1.6f) * u, k);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFF8F1E2 : t.text; }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            k.emblem(c, side, x, y, width * 0.72f, right, BRASS, alpha);
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            k.emblem(c, crest, x, y, width * 0.72f, false, BRASS, alpha);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = unit(fraction);
            arc(c, x, y, radius, 0, 360, 1.4f * u, 0x80302A20, k);
            arc(c, x, y, radius - 7 * u, 0, 360, 0.8f * u, 0x50302A20, k);
            arc(c, x, y, radius, -90, 360 * f, 5 * u, 0xFF8F6A2A, k);
            double a = Math.toRadians(-90 + 360 * f);
            float px = x + (float) Math.cos(a) * radius, py = y + (float) Math.sin(a) * radius;
            Paint p = k.clean();
            p.setColor(0xFF1D1D22);
            c.drawCircle(px, py, 7 * u, p);
            p.setColor(0xFFE2C58A);
            c.drawCircle(px, py, 3 * u, p);
        }
    }

    // ---------------------------------------------------------------- Glass: frosted panes over the city at night

    private static final class Glass extends Skin {
        private float wide, tall;

        Glass() {
            photo = "bg_glass";
            titleFont = "me_urbanist_light";
            bodyFont = "me_urbanist";
            bodyBoldFont = "me_urbanist_bold";
            titleScale = 1.06f;
            bodyScale = 1.03f;
            crest = "em_glass_lens";
            side = "em_glass_side";
            gauge = Gauge.DIAL;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            wide = w;
            tall = h;
            super.backdrop(c, w, h, k, t);
            scrim(c, w, h, 0x900A0A20, k);
        }

        /** The same photo, heavily blurred and lined up with the backdrop, so the pane really seems to frost it. */
        private void pane(Canvas c, RectF r, float q, int tint, float rim, Kit k) {
            float u = k.unit;
            Path o = round(r, q);
            Paint p = k.clean();
            Bitmap b = k.bitmap("tx_glass_blur");
            if (b != null) {
                float w = Math.max(wide, r.right), h = Math.max(tall, r.bottom);
                float s = Math.max(w / b.getWidth(), h / b.getHeight());
                Matrix m = new Matrix();
                m.setScale(s, s);
                m.postTranslate((w - b.getWidth() * s) / 2, (h - b.getHeight() * s) / 2);
                BitmapShader glass = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                glass.setLocalMatrix(m);
                p.setShader(glass);
                c.drawPath(o, p);
            }
            p = k.clean();
            p.setColor(tint);
            c.drawPath(o, p);
            p = k.clean();
            p.setShader(k.tiles("tx_glass_frost", 256, false, r.left, r.top));
            if (p.getShader() != null) c.drawPath(o, p);
            p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * 0.5f, r.bottom,
                    new int[]{0x4CFFFFFF, 0x10FFFFFF, 0x00FFFFFF}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            // thick polished edge: light enters top left and leaves bottom right
            p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(rim * 3);
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0x50FFFFFF, 0x0CFFFFFF, 0x20FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawPath(round(inset(r, rim * 1.5f), q - rim * 1.5f), p);
            p.setStrokeWidth(rim);
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xFFFFFFFF, 0x60FFFFFF, 0x30FFFFFF, 0xB0FFFFFF}, new float[]{0, 0.3f, 0.7f, 1},
                    Shader.TileMode.CLAMP));
            c.drawPath(round(inset(r, rim / 2), q), p);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            // a shadow only outside the pane, or it would darken the glass
            c.save();
            c.clipOutPath(round(r, radius));
            shadow(c, round(r, radius), 26 * u, 10 * u, 0x80050818, k);
            c.restore();
            pane(c, r, radius, state == PRESSED ? 0xB00C1024 : state == ON ? 0x60405080 : 0x780C1030, 2 * u, k);
            if (state == FOCUSED || state == ON) stroke(c, round(inset(r, 3 * u), radius), 4 * u, 0xFFFFFFFF, k);
        }

        private void pill(Canvas c, RectF r, int state, Kit k) {
            float u = k.unit, q = r.height() / 2;
            Path o = round(r, q);
            Paint p = k.clean();
            if (state == ON) {
                shadow(c, o, 16 * u, 0, 0x90FFFFFF, k);
                p = k.clean();
                p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFFFFFFFF, 0xFFD5E6FF, Shader.TileMode.CLAMP));
                c.drawPath(o, p);
                return;
            }
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, state == PRESSED ? 0x18FFFFFF : 0x40FFFFFF, 0x14FFFFFF,
                    Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((state == FOCUSED ? 5 : 1.8f) * u);
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xF0FFFFFF, state == FOCUSED ? 0xF0FFFFFF : 0x30FFFFFF, 0xA0FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawPath(round(inset(r, u), q), p);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) { pill(c, r, state, k); }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFF14183A : t.text; }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            k.emblem(c, side, x, y, width, right, 0, alpha);
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            k.emblem(c, crest, x, y, width * 0.6f, false, 0, alpha);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = unit(fraction), w = 12 * u;
            for (int pass = 0; pass < 3; pass++) {
                Paint p = k.clean();
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(pass == 0 ? w : pass == 1 ? w * 2 : w * 0.62f);
                if (pass == 0) p.setColor(0x38FFFFFF);
                else p.setShader(new LinearGradient(x - radius, y + radius, x + radius, y - radius, 0xFFB48CFF, 0xFFD8FAFF,
                        Shader.TileMode.CLAMP));
                if (pass == 1) p.setAlpha(50);
                float sweep = pass == 0 ? 270 : 270 * f;
                if (sweep > 0) c.drawArc(x - radius, y - radius, x + radius, y + radius, 135, sweep, false, p);
            }
            double a = Math.toRadians(135 + 270 * f);
            Paint p = k.clean();
            p.setColor(0xFFFFFFFF);
            p.setShadowLayer(8 * u, 0, 0, 0xC0D8FAFF);
            c.drawCircle(x + (float) Math.cos(a) * radius, y + (float) Math.sin(a) * radius, 8 * u, p);
        }
    }

    // ---------------------------------------------------------------- Frutiger Aero: sky, grass, water and gel

    private static final class Aero extends Skin {
        private static final int[] ICE = {0xFFE6F5FF, 0xFF9DD2F2, 0xFFE2FBFF, 0xFF4F93BD};
        private static final int[] BLUE = {0xFF2F8FDC, 0xFF00529E, 0xFF1FA9F2, 0xFF013E7C};
        private static final int[] HELD = {0xFFD5ECF8, 0xFF98C9E6, 0xFFC4EBFA, 0xFF4E8DB4};

        Aero() {
            photo = "bg_aero";
            titleFont = "me_varela_round";
            bodyFont = "me_hind";
            bodyBoldFont = "me_hind_bold";
            titleScale = 0.98f;
            bodyScale = 1.04f;
            crest = "em_aero_leaves";
            side = "em_aero_leaf";
            tintEmblems = false;
            finish = Finish.GLOSS;
            gauge = Gauge.RING;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            scrim(c, w, h, 0x38FFFFFF, k);
        }

        /** Candy gel: body colour, light pooling at the bottom, and a curved shine with a crisp lower edge. */
        private void gel(Canvas c, RectF r, float q, int[] hue, Kit k) {
            float u = k.unit, h = r.height();
            Path o = round(r, q);
            shadow(c, o, 7 * u, 4 * u, 0x70043A5E, k);
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{hue[0], hue[1], hue[1], hue[2]},
                    new float[]{0, 0.46f, 0.6f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            c.save();
            c.clipPath(o);
            p = k.clean();
            float pool = Math.max(r.width(), h) * 0.55f;
            c.save();
            c.scale(1, h / (pool * 1.9f), r.centerX(), r.bottom);
            p.setShader(new RadialGradient(r.centerX(), r.bottom, pool, alpha(hue[2], 0xFF), alpha(hue[2], 0),
                    Shader.TileMode.CLAMP));
            c.drawCircle(r.centerX(), r.bottom, pool, p);
            c.restore();
            c.restore();
            stroke(c, round(inset(r, 1.2f * u), q), 2.4f * u, hue[3], k);
            stroke(c, round(inset(r, 3.2f * u), q - 3 * u), 1.6f * u, 0x90FFFFFF, k);
            // the shine
            RectF g = new RectF(r.left + h * 0.10f, r.top + h * 0.055f, r.right - h * 0.10f, r.top + h * 0.46f);
            float gq = Math.min(q * 0.82f, g.height() * 0.95f);
            Path s = new Path();
            s.addRoundRect(g, new float[]{gq, gq, gq, gq, gq * 0.42f, gq * 0.42f, gq * 0.42f, gq * 0.42f}, Path.Direction.CW);
            p = k.clean();
            p.setShader(new LinearGradient(0, g.top, 0, g.bottom, 0xF2FFFFFF, 0x48FFFFFF, Shader.TileMode.CLAMP));
            c.drawPath(s, p);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(radius, 30 * u);
            Path o = round(r, q);
            c.save();
            c.clipOutPath(o);
            shadow(c, o, 18 * u, 7 * u, 0x80063A52, k);
            c.restore();
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xE8FFFFFF, 0xCCDDF3FE, 0xCCB9E6FB, 0xD8D6FBC0},
                    new float[]{0, 0.42f, 0.74f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            c.save();
            c.clipPath(o);
            // swoosh of light with a hard curved edge
            float drop = Math.min(r.height() * 0.46f, 190 * u);
            Path g = new Path();
            g.moveTo(r.left, r.top);
            g.lineTo(r.right, r.top);
            g.lineTo(r.right, r.top + drop * 0.35f);
            g.cubicTo(r.left + r.width() * 0.66f, r.top + drop * 0.55f, r.left + r.width() * 0.4f, r.top + drop * 1.15f,
                    r.left, r.top + drop);
            g.close();
            p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.top + drop, 0xF4FFFFFF, 0x84FFFFFF, Shader.TileMode.CLAMP));
            c.drawPath(g, p);
            Bitmap b = k.bitmap("tx_aero_drops");
            if (b != null && r.width() > 150 * u && r.height() > 110 * u) {
                float w = Math.min(Math.min(r.width() * 0.62f, r.height() * 0.9f), 250 * u), h = w * b.getHeight() / b.getWidth();
                c.drawBitmap(b, null, new RectF(r.right - w, r.top, r.right, r.top + h), k.clean());
            }
            if (state == PRESSED) c.drawColor(0x30005E9E);
            c.restore();
            stroke(c, round(inset(r, 1 * u), q), 2 * u, 0xB0418FB8, k);
            stroke(c, round(inset(r, 3.5f * u), q - 2.5f * u), 3 * u, 0xF0FFFFFF, k);
            if (state == FOCUSED || state == ON) stroke(c, round(inset(r, 3 * u), q - 2 * u), 5 * u, t.accent, k);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float q = Math.min(r.height() / 2, 40 * k.unit);
            gel(c, r, q, state == ON ? BLUE : state == PRESSED ? HELD : ICE, k);
            if (state == FOCUSED) stroke(c, round(inset(r, 2 * k.unit), q), 5 * k.unit, t.accent, k);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFFFFFFF : t.text; }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            if (on) {
                Paint p = k.clean();
                p.setShader(new RadialGradient(x, y, radius * 1.45f, new int[]{0xE0FFFFFF, 0xC07FDBFF, 0x007FDBFF},
                        new float[]{0, 0.7f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, radius * 1.45f, p);
            }
            gel(c, new RectF(x - radius, y - radius, x + radius, y + radius), radius, on ? BLUE : ICE, k);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, w = 15 * u, f = unit(fraction);
            // a glass tube, part filled with green gel
            arc(c, x, y + 1.5f * u, radius, 0, 360, w + 5 * u, 0x50206080, k);
            arc(c, x, y, radius, 0, 360, w + 3 * u, 0xFFFFFFFF, k);
            arc(c, x, y, radius, 0, 360, w, 0xFFBFDDEC, k);
            if (f > 0) {
                Paint p = k.clean();
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(w);
                p.setColor(0xFF2C8A12);
                c.drawArc(x - radius, y - radius, x + radius, y + radius, -90, 360 * f, false, p);
                p.setStrokeWidth(w - 4 * u);
                p.setShader(new LinearGradient(0, y - radius, 0, y + radius, 0xFF6FD122, 0xFFB6F04A, Shader.TileMode.CLAMP));
                c.drawArc(x - radius, y - radius, x + radius, y + radius, -90, 360 * f, false, p);
            }
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(w * 0.3f);
            p.setColor(0xB0FFFFFF);
            float s = radius + w * 0.2f;
            c.drawArc(x - s, y - s, x + s, y + s, 188, 164, false, p);
            p.setStrokeWidth(w * 0.16f);
            p.setColor(0x80FFFFFF);
            s = radius - w * 0.22f;
            c.drawArc(x - s, y - s, x + s, y + s, 30, 90, false, p);
        }
    }
}
