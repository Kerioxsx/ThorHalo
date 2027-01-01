package com.antonio.thorhalo.theme;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import java.util.Map;

/** Eight places in nature. Every one has its own photo, panel material, outline, buttons, holder and gauge. */
final class SkinsNature {
    static void add(Map<String, Skin> skins) {
        skins.put("rose", new Rose());
        skins.put("sky", new Sky());
        skins.put("gold", new Gold());
        skins.put("night", new Night());
        skins.put("ocean", new Ocean());
        skins.put("forest", new Forest());
        skins.put("sunset", new Sunset());
        skins.put("aurora", new Aurora());
    }

    private SkinsNature() {}

    /** Shared drawing steps; the looks themselves are in the subclasses. */
    private abstract static class Base extends Skin {
        /** Shade behind the top bar, which has no panel of its own. */
        int top = 0x99000000;
        /** Shade over the photo as a whole. */
        int shade;

        void fonts(String title, float titleSize, String body, String bold, float bodySize) {
            titleFont = title;
            titleScale = titleSize;
            bodyFont = body;
            bodyBoldFont = bold;
            bodyScale = bodySize;
        }

        void emblems(String crest, String side) {
            this.crest = crest;
            this.side = side;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            if (shade != 0) c.drawColor(shade);
            Paint p = k.clean();
            float fall = h * 0.17f;
            p.setShader(new LinearGradient(0, 0, 0, fall, new int[]{top, scale(top, 0.8f), top & 0xFFFFFF},
                    new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, fall, p);
        }

        static int scale(int color, float alpha) {
            return (color & 0xFFFFFF) | Math.round((color >>> 24) * alpha) << 24;
        }

        static int clear(int color, int alpha) { return (color & 0xFFFFFF) | alpha << 24; }

        static float unitFraction(float f) { return Float.isNaN(f) ? 0 : Math.max(0, Math.min(1, f)); }

        void shadow(Canvas c, Path o, Kit k, int color, float blur, float drop, int fill) {
            Paint p = k.clean();
            p.setColor(fill);
            p.setShadowLayer(blur * k.unit, 0, drop * k.unit, color);
            c.drawPath(o, p);
        }

        void wash(Canvas c, RectF r, Kit k, int from, int to) {
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, from, to, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
        }

        void tiled(Canvas c, RectF r, Kit k, String name, float tile, int alpha) {
            Shader s = k.tiles(name, tile * k.unit, true, r.left, r.top);
            if (s == null) return;
            Paint p = k.clean();
            p.setShader(s);
            p.setAlpha(alpha);
            c.drawRect(r, p);
        }

        void line(Canvas c, Path o, Kit k, int color, float width) {
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width * k.unit);
            p.setColor(color);
            c.drawPath(o, p);
        }

        void line(Canvas c, Path o, Kit k, Shader s, float width) {
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width * k.unit);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setShader(s);
            c.drawPath(o, p);
        }

        /** Darkens a pressed shape and rings a focused one. */
        void finish(Canvas c, Path o, int state, Kit k, Theme t) {
            if (state == PRESSED) {
                Paint p = k.clean();
                p.setColor(0x40000000);
                c.drawPath(o, p);
            } else if (state == FOCUSED) line(c, o, k, t.text, 5);
        }

        static RectF inset(RectF r, float by) {
            return new RectF(r.left + by, r.top + by, r.right - by, r.bottom - by);
        }

        void halo(Canvas c, float x, float y, float radius, int color, Kit k) {
            Paint p = k.clean();
            p.setShader(new RadialGradient(x, y, radius, color, color & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius, p);
        }
    }

    // ---------------------------------------------------------------- rose: folded silk, a stitched hem, petals

    private static final class Rose extends Base {
        Rose() {
            photo = "bg_rose";
            top = 0xB0200610;
            fonts("na_great_vibes", 1.12f, "na_lora", "na_lora_bold", 0.95f);
            emblems("em_na_rose", "em_na_rosebud");
            wordmark = "Rose";
            shape = Shape.LEAF;
            finish = Finish.PAPER;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius * 1.35f);
            shadow(c, o, k, 0xA0100006, 16, 6, 0xFF3A0B1C);
            c.save();
            c.clipPath(o);
            k.cover(c, "tx_na_silk", r, 255);
            wash(c, r, k, t.cardTop, t.cardBottom);
            c.restore();
            line(c, o, k, t.edge, 2);
            Path hem = outline(inset(r, 8 * u), radius * 1.35f - 8 * u);
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f * u);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setPathEffect(new DashPathEffect(new float[]{7 * u, 6 * u}, 0));
            p.setColor(0x90FFC4D4);
            c.drawPath(hem, p);
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            Path o = outline(r, r.height() * 0.5f);
            satin(c, r, o, state, k, t);
        }

        private void satin(Canvas c, RectF r, Path o, int state, Kit k, Theme t) {
            boolean on = state == ON;
            shadow(c, o, k, 0x80100006, 6, 3, on ? 0xFFF79AB6 : 0xFF5A1A30);
            c.save();
            c.clipPath(o);
            if (on) {
                Paint p = k.clean();
                p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                        new int[]{0xFFFFD3DF, 0xFFF58FAE, 0xFFFFBACC, 0xFFEE7C9F},
                        new float[]{0, 0.4f, 0.62f, 1}, Shader.TileMode.CLAMP));
                c.drawRect(r, p);
            } else {
                k.cover(c, "tx_na_silk", r, 120);
                wash(c, r, k, 0x40FF9DBB, 0x40000000);
            }
            c.restore();
            line(c, o, k, on ? 0xFFFFE6EC : 0xA0FFB0C6, 1.8f);
            finish(c, o, state, k, t);
        }

        /** Five rounded petals. */
        private static Path bloom(float x, float y, float radius) {
            Path o = new Path();
            for (int i = 0; i <= 60; i++) {
                double a = Math.PI * 2 * i / 60;
                float q = radius * (0.9f + 0.1f * (float) Math.pow(Math.abs(Math.cos(a * 2.5 + Math.PI / 4)), 0.7));
                float px = x + q * (float) Math.sin(a), py = y - q * (float) Math.cos(a);
                if (i == 0) o.moveTo(px, py);
                else o.lineTo(px, py);
            }
            o.close();
            return o;
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            if (on) halo(c, x, y, radius * 1.5f, 0x88FF7FA6, k);
            satin(c, new RectF(x - radius, y - radius, x + radius, y + radius), bloom(x, y, radius * 1.04f),
                    on ? ON : NORMAL, k, t);
        }

        /** Petals fill in one after another around the dial. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            int n = 18;
            float f = unitFraction(fraction) * n, w = radius * 0.165f;
            Path petal = new Path();
            petal.moveTo(-radius * 0.15f, 0);
            petal.cubicTo(-radius * 0.1f, -w * 1.25f, radius * 0.14f, -w * 1.1f, radius * 0.2f, 0);
            petal.cubicTo(radius * 0.14f, w * 0.75f, -radius * 0.08f, w * 0.7f, -radius * 0.15f, 0);
            petal.close();
            for (int i = 0; i < n; i++) {
                float lit = Math.max(0, Math.min(1, f - i));
                c.save();
                c.rotate(i * 360f / n, x, y);
                c.translate(x, y - radius);
                c.rotate(-14);
                Paint p = k.clean();
                p.setColor(0x38FFC9D8);
                c.drawPath(petal, p);
                if (lit > 0) {
                    p.setShader(new LinearGradient(-radius * 0.15f, 0, radius * 0.2f, 0,
                            0xFFE4416F, 0xFFFFB3C8, Shader.TileMode.CLAMP));
                    p.setAlpha(Math.round(255 * lit));
                    c.drawPath(petal, p);
                }
                c.restore();
            }
        }
    }

    // ---------------------------------------------------------------- sky: bright, soft, cloud glass

    private static final class Sky extends Base {
        Sky() {
            photo = "bg_sky";
            top = 0xA8FFFFFF;
            fonts("na_comfortaa", 0.9f, "na_quicksand", "na_quicksand_bold", 0.98f);
            emblems("em_na_dove", "em_na_feather");
            wordmark = "Sky";
            shape = Shape.ROUND;
            finish = Finish.GLOSS;
            gauge = Gauge.DOTS;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius * 1.25f);
            shadow(c, o, k, 0x66224E86, 22, 8, 0xFFE4F0FB);
            c.save();
            c.clipPath(o);
            k.cover(c, "tx_na_cloud", r, 255);
            wash(c, r, k, t.cardTop, t.cardBottom);
            Paint p = k.clean();
            p.setShader(new RadialGradient(r.left + r.width() * 0.2f, r.top, Math.max(r.width(), r.height()) * 0.7f,
                    0xC0FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            c.restore();
            line(c, outline(inset(r, 2 * u), radius * 1.25f - 2 * u), k, 0xFFFFFFFF, 3);
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float q = r.height() / 2, u = k.unit;
            Path o = outline(r, q);
            boolean on = state == ON;
            shadow(c, o, k, on ? 0x80104E90 : 0x502B5B90, 7, 3, 0xFFFFFFFF);
            c.save();
            c.clipPath(o);
            if (on) wash(c, r, k, 0xFF3B8FD8, 0xFF0A5499);
            else wash(c, r, k, 0xFFFFFFFF, 0xFFCFE3F5);
            Paint p = k.clean();
            p.setShader(new LinearGradient(0, r.top, 0, r.centerY(), on ? 0x70FFFFFF : 0xFFFFFFFF,
                    on ? 0x08FFFFFF : 0x30FFFFFF, Shader.TileMode.CLAMP));
            c.drawOval(r.left - q * 0.2f, r.top - r.height() * 0.5f, r.right + q * 0.2f,
                    r.top + r.height() * 0.46f, p);
            c.restore();
            line(c, outline(inset(r, u), q), k, on ? 0xFFBFE0FF : 0xFFFFFFFF, 2);
            finish(c, o, state, k, t);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFFFFFFFF : t.text; }

        /** Soft white puffs; the lit ones turn sky blue. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            int n = 24;
            float f = unitFraction(fraction) * n;
            for (int i = 0; i < n; i++) {
                double a = Math.toRadians(-90 + i * 360f / n);
                float px = x + (float) Math.cos(a) * radius, py = y + (float) Math.sin(a) * radius;
                float q = radius * (i % 2 == 0 ? 0.105f : 0.085f);
                boolean lit = i < Math.round(f);
                Paint p = k.clean();
                p.setShadowLayer(3 * k.unit, 0, 1.5f * k.unit, 0x50225588);
                p.setShader(new RadialGradient(px - q * 0.3f, py - q * 0.4f, q * 1.5f,
                        lit ? 0xFF8CCBFF : 0xFFFFFFFF, lit ? 0xFF0A5FA8 : 0xFFC4D9EC, Shader.TileMode.CLAMP));
                c.drawCircle(px, py, q, p);
            }
        }
    }

    // ---------------------------------------------------------------- gold: leaf on lacquer, scooped corners

    private static final class Gold extends Base {
        Gold() {
            photo = "bg_gold";
            top = 0xF0140D03;
            fonts("na_cinzel_decorative", 0.76f, "na_marcellus", null, 0.95f);
            emblems("em_na_wreath", "em_na_laurel_half");
            wordmark = "Aurum";
            shape = Shape.NOTCH;
            finish = Finish.METAL;
            gauge = Gauge.SEGMENTS;
        }

        /** Corners scooped inwards, like an old ticket or a picture frame. */
        @Override public Path outline(RectF r, float radius) {
            float q = Math.min(radius * 0.6f, Math.min(r.width(), r.height()) * 0.32f);
            Path o = new Path();
            o.moveTo(r.left + q, r.top);
            o.lineTo(r.right - q, r.top);
            o.arcTo(r.right - q, r.top - q, r.right + q, r.top + q, 180, -90, false);
            o.lineTo(r.right, r.bottom - q);
            o.arcTo(r.right - q, r.bottom - q, r.right + q, r.bottom + q, 270, -90, false);
            o.lineTo(r.left + q, r.bottom);
            o.arcTo(r.left - q, r.bottom - q, r.left + q, r.bottom + q, 0, -90, false);
            o.lineTo(r.left, r.top + q);
            o.arcTo(r.left - q, r.top - q, r.left + q, r.top + q, 90, -90, false);
            o.close();
            return o;
        }

        private void foil(Canvas c, Path o, RectF r, Kit k, float width) {
            Shader s = k.tiles("tx_na_foil", 360 * k.unit, true, r.left, r.top);
            line(c, o, k, 0xFF2A1A02, width + 2.5f);
            if (s != null) line(c, o, k, s, width);
            else line(c, o, k, 0xFFE0AC3C, width);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            RectF in = inset(r, 4 * u);
            Path o = outline(in, radius);
            shadow(c, o, k, 0xC0000000, 14, 6, 0xFF120C04);
            c.save();
            c.clipPath(o);
            wash(c, r, k, t.cardTop | 0xFF000000, t.cardBottom | 0xFF000000);
            tiled(c, r, k, "tx_na_foil", 620, 26);
            Paint p = k.clean();
            p.setShader(new RadialGradient(r.centerX(), r.top, Math.max(r.width(), r.height()) * 0.75f,
                    0x38FFC44D, 0x00FFC44D, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            c.restore();
            foil(c, o, r, k, 7);
            line(c, outline(inset(r, 11 * u), radius), k, 0xB0E8BC5A, 1.5f);
            finish(c, o, state, k, t);
        }

        private void plate(Canvas c, RectF r, Path o, int state, Kit k, Theme t) {
            if (state == ON) {
                shadow(c, o, k, 0x90FFC23C, 10, 0, 0xFFE2B048);
                c.save();
                c.clipPath(o);
                tiled(c, r, k, "tx_na_foil", 420, 255);
                wash(c, r, k, 0x90FFE9A8, 0x40FFC850);
                c.restore();
                line(c, o, k, 0xFFFFF1C4, 2);
            } else {
                shadow(c, o, k, 0x90000000, 5, 2, 0xFF1C1306);
                c.save();
                c.clipPath(o);
                wash(c, r, k, 0xFF463311, 0xFF191005);
                c.restore();
                foil(c, o, r, k, 3);
            }
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            plate(c, r, outline(r, r.height() * 0.5f), state, k, t);
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            // a coin with a milled edge
            Path o = new Path();
            for (int i = 0; i < 96; i++) {
                double a = Math.PI * 2 * i / 96;
                float q = radius * (i % 2 == 0 ? 1 : 0.955f), px = x + q * (float) Math.cos(a), py = y + q * (float) Math.sin(a);
                if (i == 0) o.moveTo(px, py);
                else o.lineTo(px, py);
            }
            o.close();
            if (on) halo(c, x, y, radius * 1.5f, 0x80FFC84A, k);
            plate(c, new RectF(x - radius, y - radius, x + radius, y + radius), o, on ? ON : NORMAL, k, t);
            Path ring = new Path();
            ring.addCircle(x, y, radius * 0.84f, Path.Direction.CW);
            line(c, ring, k, on ? 0x905A3A00 : 0x90E8BC5A, 1.5f);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFF1E1202 : t.text; }

        /** A laurel wreath whose leaves turn to gold, left and right from the stem upwards. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            int pairs = 11;
            float f = unitFraction(fraction) * pairs, l = radius * 0.3f, w = radius * 0.085f;
            Shader gold = k.tiles("tx_na_foil", 240 * k.unit, true, 0, 0);
            Path leaf = new Path();
            leaf.moveTo(0, 0);
            leaf.cubicTo(l * 0.25f, -w, l * 0.7f, -w * 0.9f, l, 0);
            leaf.cubicTo(l * 0.7f, w * 0.75f, l * 0.3f, w * 0.75f, 0, 0);
            leaf.close();
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * k.unit);
            p.setColor(0x90C99A3C);
            c.drawArc(x - radius, y - radius, x + radius, y + radius, 100, 152, false, p);
            c.drawArc(x - radius, y - radius, x + radius, y + radius, 80, -152, false, p);
            for (int s = -1; s <= 1; s += 2) {
                for (int i = 0; i < pairs; i++) {
                    float lit = Math.max(0, Math.min(1, f - i));
                    c.save();
                    c.translate(x, y);
                    c.scale(s, 1);
                    c.rotate(81 - i * 14.2f);
                    c.translate(radius, 0);
                    for (int b = -1; b <= 1; b += 2) {
                        c.save();
                        c.rotate(-90 + b * 30);
                        p = k.clean();
                        p.setColor(0x45E9CF93);
                        c.drawPath(leaf, p);
                        if (lit > 0) {
                            p.setColor(0xFFFFC94F);
                            p.setShader(gold);
                            p.setAlpha(Math.round(255 * lit));
                            c.drawPath(leaf, p);
                            p.setShader(null);
                            p.setColor(0x70FFE28A);
                            p.setAlpha(Math.round(0x70 * lit));
                            c.drawPath(leaf, p);
                        }
                        c.restore();
                    }
                    c.restore();
                }
            }
        }
    }

    // ---------------------------------------------------------------- night: navy glass over the Milky Way

    private static final class Night extends Base {
        Night() {
            photo = "bg_night";
            top = 0x8005091A;
            fonts("na_federo", 0.95f, "na_josefin", "na_josefin_bold", 1);
            emblems("em_na_crescent", "em_na_falling_star");
            wordmark = "Luna";
            shape = Shape.ROUND;
            finish = Finish.GLASS;
            gauge = Gauge.DIAL;
        }

        private static void star(Canvas c, float x, float y, float q, Paint p) {
            Path s = new Path();
            s.moveTo(x, y - q);
            s.quadTo(x, y, x + q, y);
            s.quadTo(x, y, x, y + q);
            s.quadTo(x, y, x - q, y);
            s.quadTo(x, y, x, y - q);
            s.close();
            c.drawPath(s, p);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = radius * 0.4f;
            Path o = outline(r, q);
            shadow(c, o, k, 0xB0000210, 18, 6, 0xFF0A1028);
            c.save();
            c.clipPath(o);
            k.cover(c, "tx_na_stars", r, 255);
            wash(c, r, k, t.cardTop, t.cardBottom);
            Paint p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.left + r.height() * 0.8f, r.bottom,
                    new int[]{0x34A9C0FF, 0x14A9C0FF, 0x00A9C0FF}, new float[]{0, 0.42f, 0.43f}, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            c.restore();
            line(c, o, k, new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xE0DCE6FF, 0x405A74C8, 0xA09DB7FF}, null, Shader.TileMode.CLAMP), 1.8f);
            p = k.clean();
            p.setColor(0xFFF2F6FF);
            star(c, r.right - q * 0.35f, r.top + q * 0.35f, 15 * u, p);
            star(c, r.left + q * 0.35f, r.bottom - q * 0.35f, 10 * u, p);
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            Path o = outline(r, r.height() * 0.28f);
            boolean on = state == ON;
            shadow(c, o, k, on ? 0xA07C9CFF : 0x80000000, on ? 12 : 5, on ? 0 : 2, 0xFF101A3C);
            c.save();
            c.clipPath(o);
            wash(c, r, k, on ? 0xFFF1F5FF : 0xFF22305F, on ? 0xFF9FB6F2 : 0xFF0E1634);
            c.restore();
            line(c, o, k, on ? 0xFFFFFFFF : 0x909DB7FF, 1.5f);
            finish(c, o, state, k, t);
        }

        /** A moon: dark with a lit limb, or full when on. */
        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            Paint p;
            if (on) halo(c, x, y, radius * 1.7f, 0x907F9CFF, k);
            p = k.clean();
            p.setShader(on
                    ? new RadialGradient(x - radius * 0.3f, y - radius * 0.3f, radius * 1.5f,
                            new int[]{0xFFFFFFFF, 0xFFDCE5FF, 0xFF8FA5E0}, null, Shader.TileMode.CLAMP)
                    : new RadialGradient(x + radius * 0.5f, y + radius * 0.45f, radius * 1.75f,
                            new int[]{0xFF0B1230, 0xFF16214A, 0xFF7C93DC, 0xFFE2EAFF},
                            new float[]{0, 0.6f, 0.86f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius, p);
            if (on) {
                p = k.clean();
                p.setColor(0x24506AB0);
                c.drawCircle(x + radius * 0.55f, y - radius * 0.42f, radius * 0.17f, p);
                c.drawCircle(x - radius * 0.6f, y + radius * 0.35f, radius * 0.13f, p);
                c.drawCircle(x + radius * 0.3f, y + radius * 0.68f, radius * 0.15f, p);
                c.drawCircle(x - radius * 0.35f, y - radius * 0.66f, radius * 0.1f, p);
            }
        }

        /** A moon travelling round a ring of fine ticks. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float f = unitFraction(fraction), u = k.unit;
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 60; i++) {
                boolean lit = i < f * 60, major = i % 5 == 0;
                double a = Math.toRadians(-90 + i * 6);
                float in = radius * (major ? 0.9f : 0.95f), out = radius * 1.05f;
                p.setStrokeWidth((major ? 3 : 2) * u);
                p.setColor(lit ? 0xFFC4D3FF : 0x459DB7FF);
                c.drawLine(x + in * (float) Math.cos(a), y + in * (float) Math.sin(a),
                        x + out * (float) Math.cos(a), y + out * (float) Math.sin(a), p);
            }
            double a = Math.toRadians(-90 + 360 * f);
            float mx = x + radius * (float) Math.cos(a), my = y + radius * (float) Math.sin(a), q = radius * 0.13f;
            halo(c, mx, my, q * 2.6f, 0xB08FA8FF, k);
            p = k.clean();
            p.setShader(new RadialGradient(mx - q * 0.4f, my - q * 0.4f, q * 1.7f, 0xFFFFFFFF, 0xFF93A8E6,
                    Shader.TileMode.CLAMP));
            c.drawCircle(mx, my, q, p);
        }
    }

    // ---------------------------------------------------------------- ocean: wet glass, bubbles, a tide that rises

    private static final class Ocean extends Base {
        Ocean() {
            photo = "bg_ocean";
            top = 0xB0021A24;
            fonts("na_pacifico", 0.8f, "na_cabin", "na_cabin_bold", 1);
            emblems("em_na_nautilus", "em_na_dolphin");
            wordmark = "Tide";
            shape = Shape.ROUND;
            finish = Finish.GLASS;
            gauge = Gauge.BAR;
        }

        /** Water with a swell on top, filling the box from {@code level} down. */
        private static Path swell(RectF r, float level, float amp, float length, float phase) {
            Path o = new Path();
            o.moveTo(r.left, r.bottom);
            int n = Math.max(12, Math.round(r.width() / length * 14));
            for (int i = 0; i <= n; i++) {
                float px = r.left + r.width() * i / n;
                o.lineTo(px, level + amp * (float) Math.sin((px - r.left) / length * Math.PI * 2 + phase));
            }
            o.lineTo(r.right, r.bottom);
            o.close();
            return o;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius * 0.75f);
            shadow(c, o, k, 0xA0000F16, 16, 7, 0xFF06242E);
            c.save();
            c.clipPath(o);
            k.cover(c, "tx_na_drops", r, 255);
            wash(c, r, k, t.cardTop, t.cardBottom);
            Paint p = k.clean();
            float deep = Math.min(34 * u, r.height() * 0.16f);
            p.setColor(0x382FC7C4);
            c.drawPath(swell(r, r.bottom - deep, 6 * u, 190 * u, 0.6f), p);
            p.setColor(0x700B5664);
            c.drawPath(swell(r, r.bottom - deep * 0.62f, 6 * u, 150 * u, 2.6f), p);
            c.restore();
            line(c, o, k, new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xF0E6FFFF, 0x503AA6B4, 0x903AA6B4, 0xE0BFF6F6}, null, Shader.TileMode.CLAMP), 2.6f);
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float q = r.height() * 0.5f;
            Path o = outline(r, q);
            bubble(c, r, o, state, k, t);
        }

        private void bubble(Canvas c, RectF r, Path o, int state, Kit k, Theme t) {
            boolean on = state == ON;
            shadow(c, o, k, on ? 0x9030D8CC : 0x80001018, on ? 11 : 6, on ? 0 : 3, on ? 0xFF2FC4B8 : 0xFF0B3440);
            c.save();
            c.clipPath(o);
            wash(c, r, k, on ? 0xFF9DF6EA : 0xFF0F4B59, on ? 0xFF22AFA8 : 0xFF072832);
            Paint p = k.clean();
            p.setColor(on ? 0x38007A80 : 0x402FC7C4);
            c.drawPath(swell(r, r.top + r.height() * 0.66f, r.height() * 0.07f, r.height() * 1.7f, 0.4f), p);
            p.setShader(new LinearGradient(0, r.top, 0, r.top + r.height() * 0.4f, on ? 0xB0FFFFFF : 0x70D8FFFF,
                    0x00FFFFFF, Shader.TileMode.CLAMP));
            float in = r.height() * 0.1f;
            c.drawOval(r.left + in * 1.6f, r.top + in * 0.5f, r.right - in * 1.6f, r.top + r.height() * 0.42f, p);
            c.restore();
            line(c, o, k, on ? 0xFFE0FFFB : 0xA090E6EE, 1.8f);
            finish(c, o, state, k, t);
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            if (on) halo(c, x, y, radius * 1.5f, 0x8046E6D6, k);
            RectF r = new RectF(x - radius, y - radius, x + radius, y + radius);
            Path o = new Path();
            o.addCircle(x, y, radius, Path.Direction.CW);
            bubble(c, r, o, on ? ON : NORMAL, k, t);
            Paint p = k.clean();
            p.setColor(0xE0FFFFFF);
            c.drawOval(x - radius * 0.62f, y - radius * 0.66f, x - radius * 0.36f, y - radius * 0.5f, p);
        }

        /** A porthole that fills with water. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float f = unitFraction(fraction), u = k.unit, q = radius * 0.98f;
            RectF r = new RectF(x - q, y - q, x + q, y + q);
            Path o = new Path();
            o.addCircle(x, y, q, Path.Direction.CW);
            c.save();
            c.clipPath(o);
            Paint p = k.clean();
            p.setColor(0xC0031820);
            c.drawRect(r, p);
            float level = r.bottom - r.height() * f;
            p.setColor(0xFF0C5F6C);
            c.drawPath(swell(r, level - 3 * u, radius * 0.06f, radius * 1.5f, 2.2f), p);
            p.setShader(new LinearGradient(0, level, 0, r.bottom, 0xFF08606B, 0xFF043A47, Shader.TileMode.CLAMP));
            Path front = swell(r, level, radius * 0.06f, radius * 1.25f, 0);
            c.drawPath(front, p);
            c.restore();
            c.save();
            c.clipPath(o);
            line(c, front, k, 0x707FF3E6, 2);
            c.restore();
            line(c, o, k, 0x6090F0FF, 5);
            p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(5 * u);
            p.setColor(0xFF000000 | t.accent);
            if (f > 0) c.drawArc(r, 90 - 180 * f, 360 * f, false, p);
        }
    }

    // ---------------------------------------------------------------- forest: bark planks with moss growing over

    private static final class Forest extends Base {
        Forest() {
            photo = "bg_forest";
            top = 0xA0060F08;
            fonts("na_fondamento", 0.98f, "na_vollkorn", "na_vollkorn_bold", 1);
            emblems("em_na_oak_leaf", "em_na_fern");
            wordmark = "Grove";
            shape = Shape.SQUARE;
            finish = Finish.PAPER;
            gauge = Gauge.RING;
        }

        /** A rough-sawn edge; the same box always gets the same one. */
        @Override public Path outline(RectF r, float radius) {
            float q = Math.min(radius * 0.3f, r.height() * 0.2f), rough = q * 0.2f, step = Math.max(q * 1.5f, 8);
            Path o = new Path();
            int seed = Math.round(r.width() * 7 + r.height() * 13);
            float[][] side = {{r.left + q, r.top, r.right - q, r.top}, {r.right, r.top + q, r.right, r.bottom - q},
                    {r.right - q, r.bottom, r.left + q, r.bottom}, {r.left, r.bottom - q, r.left, r.top + q}};
            for (int s = 0; s < 4; s++) {
                float[] e = side[s];
                float dx = e[2] - e[0], dy = e[3] - e[1], length = Math.abs(dx) + Math.abs(dy);
                int n = Math.max(1, Math.min(40, Math.round(length / step)));
                for (int i = 0; i <= n; i++) {
                    float j = ((float) Math.sin(seed + s * 41 + i * 12.9898f) * 43758.547f) % 1 * rough;
                    float px = e[0] + dx * i / n + (dy == 0 ? 0 : j), py = e[1] + dy * i / n + (dx == 0 ? 0 : j);
                    if (s == 0 && i == 0) o.moveTo(px, py);
                    else o.lineTo(px, py);
                }
            }
            o.close();
            return o;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius);
            shadow(c, o, k, 0xC0000000, 14, 7, 0xFF1A120B);
            c.save();
            c.clipPath(o);
            tiled(c, r, k, "tx_na_bark", 420, 255);
            wash(c, r, k, t.cardTop, t.cardBottom);
            line(c, o, k, 0x90000000, 16);
            line(c, o, k, 0x60C9A27A, 4);
            c.restore();
            // moss hangs over the top edge
            float tall = Math.min(46 * u, r.height() * 0.24f), above = 7 * u;
            Shader s = k.tiles("tx_na_moss_edge", tall * 8, true, r.left - (r.width() * 0.37f) % (tall * 8), r.top - above);
            if (s != null) {
                Paint p = k.clean();
                p.setShader(s);
                c.drawRect(r.left - 3 * u, r.top - above, r.right + 3 * u, r.top - above + tall * 0.98f, p);
            }
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            plank(c, r, outline(r, r.height() * 0.6f), state, k, t);
        }

        private void plank(Canvas c, RectF r, Path o, int state, Kit k, Theme t) {
            boolean on = state == ON;
            shadow(c, o, k, 0xA0000000, 6, 3, 0xFF2A1C10);
            c.save();
            c.clipPath(o);
            if (on) {
                tiled(c, r, k, "tx_na_moss", 260, 255);
                wash(c, r, k, 0xB8C4F07E, 0xA07CC24A);
            } else {
                tiled(c, r, k, "tx_na_bark", 260, 255);
                wash(c, r, k, 0x40E0B98A, 0x70000000);
            }
            c.restore();
            line(c, o, k, on ? 0xFFDDF7B0 : 0xB0B58D62, 2);
            finish(c, o, state, k, t);
        }

        /** A slice of a log. */
        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            if (on) halo(c, x, y, radius * 1.5f, 0x80B6F06A, k);
            RectF r = new RectF(x - radius, y - radius, x + radius, y + radius);
            plank(c, r, ring(x, y, radius, 0.03f, 1), on ? ON : NORMAL, k, t);
            int ink = on ? 0x50304A10 : 0x50E6C296;
            line(c, ring(x, y, radius * 0.86f, 0.03f, 2), k, ink, 2);
            line(c, ring(x, y, radius * 0.72f, 0.035f, 3), k, ink, 1.5f);
        }

        private static Path ring(float x, float y, float radius, float rough, int seed) {
            Path o = new Path();
            for (int i = 0; i <= 48; i++) {
                double a = Math.PI * 2 * i / 48;
                float q = radius * (1 + rough * (float) (Math.sin(a * 3 + seed * 1.7) * 0.6 + Math.sin(a * 7 + seed) * 0.4));
                float px = x + q * (float) Math.sin(a), py = y - q * (float) Math.cos(a);
                if (i == 0) o.moveTo(px, py);
                else o.lineTo(px, py);
            }
            o.close();
            return o;
        }

        /** Growth rings of a tree; they green over as the value climbs, with a leaf at the tip. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float f = unitFraction(fraction), u = k.unit;
            float[] at = {1.05f, 0.975f, 0.91f};
            float[] wide = {4, 4.5f, 2.5f};
            Path wedge = new Path();
            float big = radius * 1.3f;
            if (f >= 1) wedge.addCircle(x, y, big, Path.Direction.CW);
            else {
                wedge.moveTo(x, y);
                wedge.arcTo(x - big, y - big, x + big, y + big, -90, 360 * f, false);
                wedge.close();
            }
            for (int i = 0; i < 3; i++) line(c, ring(x, y, radius * at[i], 0.018f, i + 1), k, 0x60D8B58C, wide[i] * 0.7f);
            if (f <= 0) return;
            c.save();
            c.clipPath(wedge);
            int[] green = {0xFFC9F58C, 0xFF8FD255, 0xFF5E9A3A};
            for (int i = 0; i < 3; i++) line(c, ring(x, y, radius * at[i], 0.018f, i + 1), k, green[i], wide[i]);
            c.restore();
            c.save();
            c.rotate(360 * f, x, y);
            c.translate(x, y - radius);
            c.rotate(-8);
            float l = radius * 0.34f, w = radius * 0.13f;
            Path leaf = new Path();
            leaf.moveTo(-l * 0.25f, 0);
            leaf.cubicTo(0, -w * 1.3f, l * 0.5f, -w * 1.1f, l * 0.75f, 0);
            leaf.cubicTo(l * 0.5f, w * 1.1f, 0, w * 1.3f, -l * 0.25f, 0);
            leaf.close();
            Paint p = k.clean();
            p.setColor(0xFFC4F285);
            p.setShadowLayer(4 * u, 0, 2 * u, 0xC0000000);
            c.drawPath(leaf, p);
            p = k.clean();
            p.setColor(0xFF3F6B22);
            p.setStrokeWidth(1.6f * u);
            c.drawLine(-l * 0.25f, 0, l * 0.55f, 0, p);
            c.restore();
        }
    }

    // ---------------------------------------------------------------- sunset: warm haze, no frames, a horizon line

    private static final class Sunset extends Base {
        Sunset() {
            photo = "bg_sunset";
            top = 0xA0240A28;
            fonts("na_righteous", 0.9f, "na_jost", "na_jost_bold", 1);
            emblems("em_na_sun", "em_na_palm");
            wordmark = "Dusk";
            shape = Shape.ROUND;
            finish = Finish.FLAT;
            gauge = Gauge.SEGMENTS;
        }

        /** Tall arches: round above, nearly square below. */
        @Override public Path outline(RectF r, float radius) {
            float a = Math.min(radius, Math.min(r.width(), r.height()) / 2), b = a * 0.22f;
            Path o = new Path();
            o.addRoundRect(r, new float[]{a, a, a, a, b, b, b, b}, Path.Direction.CW);
            return o;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius * 1.6f);
            shadow(c, o, k, 0x80200018, 20, 6, 0xFF3A1534);
            c.save();
            c.clipPath(o);
            k.cover(c, "tx_na_haze", r, 255);
            wash(c, r, k, t.cardTop, t.cardBottom);
            // last light along the horizon
            Paint p = k.clean();
            float glow = Math.min(r.height() * 0.5f, 120 * u);
            p.setShader(new LinearGradient(0, r.bottom - glow, 0, r.bottom, 0x00FF7A3C, 0x66FF7A3C, Shader.TileMode.CLAMP));
            c.drawRect(r.left, r.bottom - glow, r.right, r.bottom, p);
            p.setShader(new LinearGradient(r.left, 0, r.right, 0, new int[]{0x00FFD080, 0xFFFFD98A, 0x00FFD080}, null,
                    Shader.TileMode.CLAMP));
            c.drawRect(r.left, r.bottom - 4 * u, r.right, r.bottom, p);
            c.restore();
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            Path o = new Path();
            o.addRoundRect(r, r.height() / 2, r.height() / 2, Path.Direction.CW);
            disc(c, r, o, state, k, t);
        }

        private void disc(Canvas c, RectF r, Path o, int state, Kit k, Theme t) {
            Paint p = k.clean();
            if (state == ON) {
                p.setShadowLayer(12 * k.unit, 0, 0, 0xB0FF8A3C);
                p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xFFFFE27A, 0xFFFFA64C, 0xFFFF7A5C}, null,
                        Shader.TileMode.CLAMP));
            } else p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0x66FFB48C, 0x40C0407A, Shader.TileMode.CLAMP));
            c.drawPath(o, p);
            finish(c, o, state, k, t);
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            RectF r = new RectF(x - radius, y - radius, x + radius, y + radius);
            Path o = new Path();
            o.addCircle(x, y, radius, Path.Direction.CW);
            if (on) halo(c, x, y, radius * 1.6f, 0x90FF9A4C, k);
            disc(c, r, o, on ? ON : NORMAL, k, t);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFF2A0A1E : t.text; }

        /** Sun rays, long and short, from gold to magenta. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            int n = 36;
            float f = unitFraction(fraction) * n, u = k.unit;
            Path ray = new Path();
            for (int i = 0; i < n; i++) {
                float out = radius * (i % 2 == 0 ? 1.12f : 1.02f), in = radius * 0.86f, w = radius * 0.05f;
                ray.rewind();
                ray.moveTo(x - w, y - in);
                ray.lineTo(x - w * 0.25f, y - out);
                ray.lineTo(x + w * 0.25f, y - out);
                ray.lineTo(x + w, y - in);
                ray.close();
                Paint p = k.clean();
                boolean lit = i < Math.round(f);
                float at = i / (float) n;
                p.setColor(!lit ? 0x40FFD9C4 : at < 0.5f ? mix(0xFFE57A, 0xFF9A4A, at * 2) : mix(0xFF9A4A, 0xFF5F8C, at * 2 - 1));
                c.save();
                c.rotate(i * 360f / n, x, y);
                c.drawPath(ray, p);
                c.restore();
            }
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * u);
            p.setColor(0x60FFC890);
            c.drawCircle(x, y, radius * 0.8f, p);
        }
    }

    // ---------------------------------------------------------------- aurora: cut ice lit by the sky

    private static final class Aurora extends Base {
        Aurora() {
            photo = "bg_aurora";
            top = 0x60020A12;
            fonts("na_michroma", 0.66f, "na_exo2", "na_exo2_bold", 1);
            emblems("em_na_snow_crystal", "em_na_peaks");
            wordmark = "Polar";
            upperTitles = false;
            shape = Shape.CUT;
            finish = Finish.GLASS;
            gauge = Gauge.SEGMENTS;
        }

        /** Every corner cut, each by a different amount. */
        @Override public Path outline(RectF r, float radius) {
            float q = Math.min(radius, Math.min(r.width(), r.height()) * 0.42f);
            Path o = new Path();
            o.moveTo(r.left + q, r.top);
            o.lineTo(r.right - q * 0.45f, r.top);
            o.lineTo(r.right, r.top + q * 0.6f);
            o.lineTo(r.right, r.bottom - q);
            o.lineTo(r.right - q * 0.8f, r.bottom);
            o.lineTo(r.left + q * 0.5f, r.bottom);
            o.lineTo(r.left, r.bottom - q * 0.4f);
            o.lineTo(r.left, r.top + q * 0.75f);
            o.close();
            return o;
        }

        private static Shader lights(RectF r) {
            return new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xFFB8FFE0, 0xFF3FE8A4, 0xFF4FC8F0, 0xFFB58CFF}, null, Shader.TileMode.CLAMP);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, b = 9 * u;
            Path o = outline(r, radius);
            shadow(c, o, k, 0x7020E09A, 16, 0, 0xFF0A1C28);
            c.save();
            c.clipPath(o);
            tiled(c, r, k, "tx_na_ice", 560, 255);
            wash(c, r, k, t.cardTop, t.cardBottom);
            // bevelled rim: bright on the upper left, shaded on the lower right
            RectF in = inset(r, b);
            Path rim = new Path(o);
            rim.op(outline(in, radius * 0.92f), Path.Op.DIFFERENCE);
            Paint p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xB0D8FFF4, 0x307FD8E0, 0x50101C30, 0x80A9C8FF}, null, Shader.TileMode.CLAMP));
            c.drawPath(rim, p);
            c.restore();
            line(c, o, k, lights(r), 2.2f);
            finish(c, o, state, k, t);
        }

        private void shard(Canvas c, RectF r, Path o, int state, Kit k, Theme t) {
            boolean on = state == ON;
            shadow(c, o, k, on ? 0xC03CFFA8 : 0x80000000, on ? 14 : 5, on ? 0 : 2, 0xFF0C2431);
            c.save();
            c.clipPath(o);
            if (on) {
                Paint p = k.clean();
                p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                        new int[]{0xFFD6FFEC, 0xFF6DFFB8, 0xFF62DDF2}, null, Shader.TileMode.CLAMP));
                c.drawRect(r, p);
            } else {
                tiled(c, r, k, "tx_na_ice", 300, 130);
                wash(c, r, k, 0x50306878, 0xA0061420);
            }
            Paint p = k.clean();
            p.setColor(on ? 0x50FFFFFF : 0x20D0FFF0);
            Path facet = new Path();
            facet.moveTo(r.left, r.top);
            facet.lineTo(r.right, r.top);
            facet.lineTo(r.left + r.width() * 0.3f, r.centerY());
            facet.lineTo(r.left, r.bottom);
            facet.close();
            c.drawPath(facet, p);
            c.restore();
            line(c, o, k, on ? 0xFFF0FFF8 : 0xB08CF0D4, 1.8f);
            finish(c, o, state, k, t);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float q = r.height() / 2;
            Path o = new Path();
            o.moveTo(r.left, r.centerY());
            o.lineTo(r.left + q * 0.62f, r.top);
            o.lineTo(r.right - q * 0.62f, r.top);
            o.lineTo(r.right, r.centerY());
            o.lineTo(r.right - q * 0.62f, r.bottom);
            o.lineTo(r.left + q * 0.62f, r.bottom);
            o.close();
            shard(c, r, o, state, k, t);
        }

        private static Path hexagon(float x, float y, float radius) {
            Path o = new Path();
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(-90 + i * 60);
                float px = x + radius * (float) Math.cos(a), py = y + radius * (float) Math.sin(a);
                if (i == 0) o.moveTo(px, py);
                else o.lineTo(px, py);
            }
            o.close();
            return o;
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            if (on) halo(c, x, y, radius * 1.6f, 0x8040FFB0, k);
            shard(c, new RectF(x - radius, y - radius, x + radius, y + radius), hexagon(x, y, radius * 1.06f),
                    on ? ON : NORMAL, k, t);
        }

        /** Light running round an ice crystal. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float f = unitFraction(fraction) * 6, u = k.unit, q = radius * 1.08f;
            Paint p = k.clean();
            p.setColor(0x70041018);
            Path hex = hexagon(x, y, q);
            c.drawPath(hex, p);
            line(c, hex, k, 0x50A8F0E0, 6);
            Path lit = new Path();
            lit.moveTo(x, y - q);
            for (int i = 0; i < 6 && f > i; i++) {
                float part = Math.min(1, f - i);
                double a = Math.toRadians(-90 + i * 60), b = Math.toRadians(-30 + i * 60);
                float ax = (float) Math.cos(a), ay = (float) Math.sin(a), bx = (float) Math.cos(b), by = (float) Math.sin(b);
                lit.lineTo(x + q * (ax + (bx - ax) * part), y + q * (ay + (by - ay) * part));
            }
            if (f > 0) {
                SweepGradient s = new SweepGradient(x, y, new int[]{0xFF4FD8F0, 0xFF8FA0FF, 0xFFC08CFF, 0xFF6DFFB8, 0xFF4FD8F0},
                        new float[]{0, 0.3f, 0.7f, 0.76f, 1});
                line(c, lit, k, 0x503CFFA8, 14);
                line(c, lit, k, s, 6.5f);
            }
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(-90 + i * 60);
                p = k.clean();
                p.setColor(f > i ? 0xFFF0FFF8 : 0x90A8F0E0);
                c.drawCircle(x + q * (float) Math.cos(a), y + q * (float) Math.sin(a), 4.5f * u, p);
            }
        }
    }
}
