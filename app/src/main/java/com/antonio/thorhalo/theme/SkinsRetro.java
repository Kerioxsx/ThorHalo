package com.antonio.thorhalo.theme;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Six retro looks, each built like a different device: an old desktop among marble columns, a neon dashboard,
 * a 16-bit game menu, a green-screen handheld, a printed newspaper and a tray of sweets.
 * Four title fonts (rt_vapor, rt_synth, rt_pixel, rt_candy) carry their own colours, so Paint.setColor does not change them.
 */
final class SkinsRetro {
    static void add(Map<String, Skin> skins) {
        skins.put("vaporwave", new Vapor());
        skins.put("synthwave", new Synth());
        skins.put("pixel", new Pixel());
        skins.put("pocket", new Pocket());
        skins.put("newsprint", new News());
        skins.put("candy", new Candy());
    }

    /** Emblems come in different proportions; these keep tall ones inside the top bar and crests clear of icons. */
    private static class Retro extends Skin {
        float sideScale = 1, crestScale = 0.8f;

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
            super.side(c, x, y, width * sideScale, right, alpha, k, t);
        }

        @Override public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
            super.crest(c, x, y - width * 0.1f, width * crestScale, alpha, k, t);
        }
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

    private static Shader down(RectF r, int... colors) {
        return new LinearGradient(0, r.top, 0, r.bottom, colors, null, Shader.TileMode.CLAMP);
    }

    private static Shader across(RectF r, int... colors) {
        return new LinearGradient(r.left, 0, r.right, 0, colors, null, Shader.TileMode.CLAMP);
    }

    private static RectF in(RectF r, float d) {
        return new RectF(r.left + d, r.top + d, r.right - d, r.bottom - d);
    }

    /** Lays a repeating picture over a box; the caller clips. */
    private static void tile(Canvas c, RectF r, String name, float size, boolean smooth, int alpha, Kit k) {
        Shader s = k.tiles(name, size, smooth, r.left, r.top);
        if (s == null) return;
        Paint p = k.clean();
        p.setShader(s);
        p.setAlpha(alpha);
        c.drawRect(r, p);
    }

    private static float clamp(float f) { return Float.isNaN(f) ? 0 : Math.max(0, Math.min(1, f)); }

    // ---------------------------------------------------------------- vaporwave

    /** Windows from an old desktop, cut from white marble. */
    private static final class Vapor extends Retro {
        private static final int TEAL = 0xFF0FA9B8, PINK = 0xFFC2187F, LIGHT = 0xFFFFFFFF, SHADE = 0xFF8D78AE;

        Vapor() {
            sideScale = 0.82f;
            crestScale = 0.8f;
            photo = "bg_rt_vapor";
            veil = 0x60F6E6FC;
            titleFont = "rt_vapor_title";
            bodyFont = "rt_vapor_body";
            bodyBoldFont = "rt_vapor_bold";
            titleScale = 0.64f;
            crest = "em_rt_vapor_sun";
            side = "em_rt_vapor_column";
            tintEmblems = false;
            shape = Shape.SQUARE;
            finish = Finish.BEVEL;
            gauge = Gauge.BAR;
            corner = 0;
        }

        private void bevel(Canvas c, RectF r, boolean sunk, float b, Kit k, Theme t) {
            Paint p = fill(k, sunk ? SHADE : LIGHT);
            c.drawRect(r.left, r.top, r.right, r.top + b, p);
            c.drawRect(r.left, r.top, r.left + b, r.bottom, p);
            p.setColor(sunk ? LIGHT : SHADE);
            c.drawRect(r.left + b, r.bottom - b, r.right, r.bottom, p);
            c.drawRect(r.right - b, r.top + b, r.right, r.bottom, p);
        }

        private void strip(Canvas c, RectF r, Kit k, int buttons) {
            float u = k.unit, h = r.height();
            Paint p = k.clean();
            p.setShader(across(r, PINK, 0xFF7A3FB0, TEAL));
            c.drawRect(r, p);
            for (int i = 0; i < buttons; i++) {
                RectF b = new RectF(r.right - (i + 1) * (h - u) , r.top + 2 * u, r.right - (i + 1) * (h - u) + h - 4 * u, r.bottom - 2 * u);
                c.drawRect(b, fill(k, 0xFFEFE6F6));
                bevel(c, b, false, 1.5f * u, k, null);
                Paint q = line(k, 0xFF2A1250, 1.6f * u);
                float m = b.width() * 0.3f;
                if (i == 0) {
                    c.drawLine(b.left + m, b.top + m, b.right - m, b.bottom - m, q);
                    c.drawLine(b.left + m, b.bottom - m, b.right - m, b.top + m, q);
                } else if (i == 1) c.drawRect(b.left + m, b.top + m, b.right - m, b.bottom - m, q);
                else c.drawLine(b.left + m, b.bottom - m, b.right - m, b.bottom - m, q);
            }
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            c.drawRect(r.left + 7 * u, r.top + 7 * u, r.right + 7 * u, r.bottom + 7 * u, fill(k, 0x66301058));
            Paint p = k.clean();
            p.setShader(down(r, t.cardTop, t.cardBottom));
            c.drawRect(r, p);
            tile(c, r, "tx_rt_marble", 620 * u, true, 235, k);
            if (state == PRESSED) c.drawRect(r, fill(k, 0x33C2187F));
            bevel(c, r, state == PRESSED, 4 * u, k, t);
            if (r.height() > 140 * u && r.width() > 110 * u)
                strip(c, new RectF(r.left + 6 * u, r.top + 6 * u, r.right - 6 * u, r.top + 25 * u), k, r.width() > 300 * u ? 3 : 1);
            c.drawRect(in(r, -u), line(k, state == FOCUSED ? PINK : t.edge, (state == FOCUSED ? 6 : 2) * u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            Paint p = k.clean();
            p.setShader(state == ON ? across(r, 0xFFC2187F, 0xFF8A2A9E) : down(r, 0xFFFDF9FF, 0xFFD9CBEA));
            c.drawRect(r, p);
            if (state == PRESSED) c.drawRect(r, fill(k, 0x336A4E93));
            bevel(c, r, state == PRESSED || state == ON, 3.5f * u, k, t);
            c.drawRect(r, line(k, state == FOCUSED ? t.text : t.edge, (state == FOCUSED ? 5 : 1.5f) * u));
            if (state == FOCUSED) {
                Paint q = line(k, PINK, 1.5f * u);
                q.setPathEffect(new android.graphics.DashPathEffect(new float[]{4 * u, 3 * u}, 0));
                c.drawRect(in(r, 8 * u), q);
            }
        }

        @Override public void orb(Canvas c, float x, float y, float q, boolean on, Kit k, Theme t) {
            RectF r = new RectF(x - q * 0.94f, y - q * 0.94f, x + q * 0.94f, y + q * 0.94f);
            c.drawRect(r.left + 4 * k.unit, r.top + 4 * k.unit, r.right + 4 * k.unit, r.bottom + 4 * k.unit, fill(k, 0x44301058));
            button(c, r, on ? ON : NORMAL, k, t);
        }

        /** A little window with a sunken progress bar under the value. */
        @Override public void gauge(Canvas c, float x, float y, float q, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction);
            RectF w = new RectF(x - q, y - q * 0.92f, x + q, y + q * 1.02f);
            c.drawRect(w, fill(k, 0x99FFFFFF));
            bevel(c, w, false, 3 * u, k, t);
            c.drawRect(w, line(k, t.edge, 1.5f * u));
            strip(c, new RectF(w.left + 4 * u, w.top + 4 * u, w.right - 4 * u, w.top + q * 0.23f), k, 0);
            RectF b = new RectF(w.left + 9 * u, w.bottom - q * 0.36f, w.right - 9 * u, w.bottom - 9 * u);
            c.drawRect(b, fill(k, 0xFFD5C8E6));
            bevel(c, b, true, 2 * u, k, t);
            b = in(b, 3.5f * u);
            int n = 11;
            float one = b.width() / n;
            Paint p = k.clean();
            p.setShader(across(b, TEAL, 0xFF7A3FB0, PINK));
            for (int i = 0; i < Math.round(f * n); i++)
                c.drawRect(b.left + i * one + u, b.top, b.left + (i + 1) * one - u, b.bottom, p);
        }
    }

    // ---------------------------------------------------------------- synthwave

    /** A night-drive dashboard: smoked panels with neon tube edges, a rev counter and chrome lettering. */
    private static final class Synth extends Retro {
        private static final int PINK = 0xFFFF4FB8, CYAN = 0xFF35E0FF, SUN = 0xFFFFB347;

        Synth() {
            sideScale = 0.78f;
            crestScale = 0.72f;
            photo = "bg_rt_synth";
            veil = 0x1E0D0620;
            titleFont = "rt_synth_title";
            bodyFont = "rt_synth_body";
            bodyBoldFont = "rt_synth_bold";
            titleScale = 0.98f;
            bodyScale = 0.96f;
            crest = "em_rt_synth_star";
            side = "em_rt_synth_palm";
            tintEmblems = false;
            shape = Shape.CUT;
            finish = Finish.NEON;
            gauge = Gauge.SEGMENTS;
            corner = 0.9f;
        }

        private void tube(Canvas c, Path o, RectF r, float u, int a, int b, Kit k) {
            Paint p = line(k, 0, 15 * u);
            Shader s = new LinearGradient(r.left, r.top, r.right, r.bottom, a, b, Shader.TileMode.CLAMP);
            p.setShader(s);
            p.setAlpha(34);
            c.drawPath(o, p);
            p.setStrokeWidth(8 * u);
            p.setAlpha(80);
            c.drawPath(o, p);
            p.setStrokeWidth(3.4f * u);
            p.setAlpha(255);
            c.drawPath(o, p);
            c.drawPath(o, line(k, 0xC8FFFFFF, 1.1f * u));
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, radius * corner);
            Paint p = k.clean();
            p.setShader(down(r, t.cardTop, t.cardBottom));
            c.drawPath(o, p);
            c.save();
            c.clipPath(o);
            tile(c, r, "tx_rt_brushed", 560 * u, true, 70, k);
            p = k.clean();
            p.setShader(new LinearGradient(0, r.bottom, 0, r.bottom - Math.min(r.height(), 130 * u),
                    0x50FF2E97, 0x00FF2E97, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * 0.5f, r.top + r.width() * 0.3f,
                    new int[]{0x2EFFFFFF, 0x0CFFFFFF, 0}, new float[]{0, 0.45f, 0.46f}, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            if (state == PRESSED) c.drawColor(0x44FF4FB8);
            c.restore();
            tube(c, o, r, state == FOCUSED ? u * 1.8f : u, CYAN, PINK, k);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = outline(r, r.height() * 0.42f);
            Paint p = k.clean();
            p.setShader(state == ON ? down(r, 0xFFFFD27A, 0xFFFF7FA8, 0xFFFF58B8) : down(r, 0xF03A1766, 0xF0190836));
            c.drawPath(o, p);
            if (state == PRESSED) c.drawPath(o, fill(k, 0x55FF4FB8));
            if (state == ON) {
                c.drawPath(o, line(k, 0x55FF6EC7, 9 * u));
                c.drawPath(o, line(k, 0xFFFFF0D8, 2 * u));
            } else if (state == FOCUSED) tube(c, o, r, u * 1.5f, 0xFFFFFFFF, CYAN, k);
            else c.drawPath(o, line(k, 0xCC8F6BFF, 2 * u));
        }

        /** A dial rimmed in chrome; lit ones glow like a dashboard lamp. */
        @Override public void orb(Canvas c, float x, float y, float q, boolean on, Kit k, Theme t) {
            float u = k.unit;
            Paint p;
            if (on) {
                p = k.clean();
                p.setShader(new RadialGradient(x, y, q * 1.5f, new int[]{0xCCFF4FB8, 0x88FF4FB8, 0x00FF4FB8},
                        new float[]{0, 0.62f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, q * 1.5f, p);
            }
            p = k.clean();
            p.setShader(new LinearGradient(0, y - q, 0, y + q,
                    new int[]{0xFF7C9BFF, 0xFFEAF6FF, 0xFFFFFFFF, 0xFF3A1566, 0xFFFF6EC7, 0xFFFFE3EF},
                    new float[]{0, 0.35f, 0.49f, 0.52f, 0.82f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, q, p);
            p = k.clean();
            p.setShader(new LinearGradient(0, y - q, 0, y + q, on ? 0xFFFFD27A : 0xFF32125C, on ? 0xFFFF58B8 : 0xFF12052A, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, q - 6 * u, p);
            c.drawCircle(x, y, q - 6 * u, line(k, 0x66000000, 1.5f * u));
        }

        /** Rev counter: fine ticks from cyan through pink to amber. */
        @Override public void gauge(Canvas c, float x, float y, float q, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction);
            int n = 41, lit = Math.round(f * (n - 1));
            Paint p = k.clean();
            p.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < n; i++) {
                float s = i / (n - 1f);
                double a = Math.toRadians(135 + 270 * s);
                float cos = (float) Math.cos(a), sin = (float) Math.sin(a), deep = i % 5 == 0 ? 0.76f : 0.85f;
                int color = s < 0.5f ? mix(CYAN, PINK, s * 2) : mix(PINK, SUN, s * 2 - 1);
                boolean on = i <= lit && f > 0;
                if (on) {
                    p.setStrokeWidth(9 * u);
                    p.setColor((color & 0xFFFFFF) | 0x44000000);
                    c.drawLine(x + cos * q * deep, y + sin * q * deep, x + cos * q * 1.03f, y + sin * q * 1.03f, p);
                }
                p.setStrokeWidth((on ? 4 : 2.4f) * u);
                p.setColor(on ? color : 0x66B79BE8);
                c.drawLine(x + cos * q * deep, y + sin * q * deep, x + cos * q * 1.03f, y + sin * q * 1.03f, p);
            }
            p.setStrokeWidth(2 * u);
            p.setColor(0x99FF4FB8);
            c.drawArc(x - q * 1.09f, y - q * 1.09f, x + q * 1.09f, y + q * 1.09f, 135, 270, false, p);
        }
    }

    // ---------------------------------------------------------------- pixel

    /** A 16-bit adventure: an original pixel scene and menu windows drawn in whole pixels. */
    private static final class Pixel extends Retro {
        private static final int DARK = 0xFF120C33, CREAM = 0xFFFFF6D8, GOLD = 0xFFFFCD45;
        /** Ring cells on a 21 x 21 grid, in clockwise order from the top. */
        private static final int[][] RING = ring();

        Pixel() {
            sideScale = 0.82f;
            crestScale = 0.62f;
            photo = "bg_rt_pixel";
            titleFont = "rt_pixel_title";
            bodyFont = "rt_pixel_body";
            bodyBoldFont = "rt_pixel_body";
            titleScale = 0.6f;
            bodyScale = 1.22f;
            crest = "em_rt_pixel_heart";
            side = "em_rt_pixel_sword";
            tintEmblems = false;
            shape = Shape.NOTCH;
            finish = Finish.FLAT;
            gauge = Gauge.DOTS;
        }

        private static int[][] ring() {
            List<int[]> cells = new ArrayList<>();
            for (int j = -10; j <= 10; j++)
                for (int i = -10; i <= 10; i++) {
                    double d = Math.hypot(i, j);
                    if (d > 8.45 && d < 10.45) cells.add(new int[]{i, j});
                }
            int[][] out = cells.toArray(new int[0][]);
            Arrays.sort(out, (a, b) -> Double.compare(turn(a), turn(b)));
            return out;
        }

        private static double turn(int[] a) { return (Math.atan2(a[0], -a[1]) + Math.PI * 2) % (Math.PI * 2); }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            Bitmap b = k.bitmap(photo);
            if (b == null) {
                super.backdrop(c, w, h, k, t);
                return;
            }
            // Whole-number scaling keeps every pixel square and sharp.
            float s = (float) Math.ceil(Math.max(w / b.getWidth(), h / b.getHeight()) - 0.01);
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate(Math.round((w - b.getWidth() * s) / 2), Math.round((h - b.getHeight() * s) / 2));
            Paint p = k.clean();
            p.setFilterBitmap(false);
            p.setAntiAlias(false);
            c.drawBitmap(b, m, p);
        }

        /** A box with its corners stepped off, {@code steps} pixels of size {@code s} each. */
        private static Path box(RectF q, float s, int steps) {
            float l = Math.round(q.left), t = Math.round(q.top), r = Math.round(q.right), b = Math.round(q.bottom);
            Path o = new Path();
            o.moveTo(l + steps * s, t);
            o.lineTo(r - steps * s, t);
            for (int i = steps; i > 0; i--) {
                o.lineTo(r - i * s, t + (steps - i + 1) * s);
                o.lineTo(r - (i - 1) * s, t + (steps - i + 1) * s);
            }
            for (int i = 0; i < steps; i++) {
                o.lineTo(r - i * s, b - (steps - i) * s);
                o.lineTo(r - (i + 1) * s, b - (steps - i) * s);
            }
            o.lineTo(r - steps * s, b);
            o.lineTo(l + steps * s, b);
            for (int i = steps; i > 0; i--) {
                o.lineTo(l + i * s, b - (steps - i + 1) * s);
                o.lineTo(l + (i - 1) * s, b - (steps - i + 1) * s);
            }
            for (int i = 0; i < steps; i++) {
                o.lineTo(l + i * s, t + (steps - i) * s);
                o.lineTo(l + (i + 1) * s, t + (steps - i) * s);
            }
            o.close();
            return o;
        }

        private static Paint hard(Kit k, int color) {
            Paint p = fill(k, color);
            p.setAntiAlias(false);
            return p;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float s = Math.max(1, Math.round(4 * k.unit));
            int n = Math.min(r.width(), r.height()) > 30 * s ? 3 : 2;
            c.drawPath(box(new RectF(r.left + s, r.top + 2 * s, r.right + s, r.bottom + 2 * s), s, n), hard(k, 0x66080420));
            c.drawPath(box(r, s, n), hard(k, DARK));
            c.drawPath(box(in(r, s), s, n), hard(k, state == FOCUSED ? GOLD : CREAM));
            if (state != FOCUSED) {   // the lower edge of the frame sits in shade
                c.save();
                c.clipRect(r.left, r.bottom - 3 * s, r.right, r.bottom);
                c.drawPath(box(in(r, s), s, n), hard(k, 0xFFC9A98F));
                c.restore();
            }
            c.drawPath(box(in(r, 2 * s), s, n), hard(k, DARK));
            Path o = box(in(r, 3 * s), s, n);
            Paint p = hard(k, 0xFF000000 | (state == PRESSED ? mix(t.cardBottom, 0, 0.3f) : t.cardBottom));
            c.drawPath(o, p);
            c.save();
            c.clipPath(o);
            // Flat bands joined by dither, as a 16-bit menu would fade.
            RectF q = in(r, 3 * s);
            float band = Math.min(q.height() * 0.5f, 64 * s);
            c.drawRect(q.left, q.top, q.right, q.top + Math.round(band * 0.5f / s) * s, hard(k, 0xFF000000 | t.cardTop));
            Shader d = k.tiles("tx_rt_dither", 8 * s, false, q.left, q.top + Math.round(band * 0.5f / s) * s);
            if (d != null) {
                p = hard(k, 0xFFFFFFFF);
                p.setShader(d);
                p.setColorFilter(new android.graphics.PorterDuffColorFilter(0xFF000000 | t.cardTop, android.graphics.PorterDuff.Mode.SRC_IN));
                c.drawRect(q.left, q.top + Math.round(band * 0.5f / s) * s, q.right, q.top + Math.round(band * 0.5f / s) * s + 8 * s, p);
            }
            c.drawRect(q.left, q.top, q.right, q.top + s, hard(k, 0x4DB9C4FF));
            c.restore();
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float s = Math.max(1, Math.round(4 * k.unit));
            face(c, r, s, 2, state, k);
        }

        private void face(Canvas c, RectF r, float s, int n, int state, Kit k) {
            boolean on = state == ON, down = state == PRESSED;
            c.drawPath(box(r, s, n), hard(k, state == FOCUSED ? CREAM : DARK));
            RectF q = in(r, s);
            c.drawPath(box(q, s, n), hard(k, on ? 0xFFC9722E : 0xFF2E2A78));
            c.drawPath(box(new RectF(q.left, q.top, q.right, q.bottom - s), s, n), hard(k, on ? 0xFFFFF0B8 : down ? 0xFF2E2A78 : 0xFF9AA2F2));
            c.drawPath(box(new RectF(q.left, q.top + s, q.right, q.bottom - s), s, n), hard(k, on ? GOLD : down ? 0xFF3A3A98 : 0xFF4E52B8));
        }

        @Override public void orb(Canvas c, float x, float y, float q, boolean on, Kit k, Theme t) {
            float s = Math.max(1, Math.round(4 * k.unit));
            RectF r = new RectF(x - q, y - q, x + q, y + q);
            if (on) {   // a twinkle at two corners
                Paint p = hard(k, CREAM);
                for (int i = -1; i <= 1; i += 2) {
                    float a = x + i * q * 0.98f, b = y - i * q * 0.86f;
                    c.drawRect(a - s / 2, b - 2.5f * s, a + s / 2, b + 2.5f * s, p);
                    c.drawRect(a - 2.5f * s, b - s / 2, a + 2.5f * s, b + s / 2, p);
                }
            }
            face(c, r, s, 5, on ? ON : NORMAL, k);
        }

        @Override public void gauge(Canvas c, float x, float y, float q, float fraction, Kit k, Theme t) {
            float s = Math.max(1, Math.round(q * 1.04f / 10.5f));
            int lit = Math.round(clamp(fraction) * RING.length);
            float ox = Math.round(x - s / 2), oy = Math.round(y - s / 2);
            Paint p = hard(k, DARK);
            for (int[] a : RING) c.drawRect(ox + a[0] * s - 2, oy + a[1] * s - 2, ox + (a[0] + 1) * s + 2, oy + (a[1] + 1) * s + 2, p);
            for (int i = 0; i < RING.length; i++) {
                int[] a = RING[i];
                boolean outer = Math.hypot(a[0], a[1]) > 9.4;
                float f = i / (float) RING.length;
                int hot = f < 0.5f ? 0xFF6FD66B : f < 0.78f ? GOLD : 0xFFF0506A;
                p.setColor(i < lit ? (outer ? mix(hot, 0xFFFFFF, 0.45f) : hot) : outer ? 0xFF565AA8 : 0xFF3B3E88);
                c.drawRect(ox + a[0] * s, oy + a[1] * s, ox + (a[0] + 1) * s, oy + (a[1] + 1) * s, p);
            }
        }
    }

    // ---------------------------------------------------------------- pocket

    /** A handheld in a grained plastic shell. Every panel is its own green dot-matrix screen behind a bezel. */
    private static final class Pocket extends Retro {
        private static final int INK = 0xFF14301A, MID = 0xFF6F8B2B, PALE = 0xFFD3E07A;

        Pocket() {
            sideScale = 0.6f;
            crestScale = 0.62f;
            photo = "bg_rt_pocket";
            titleFont = "rt_pocket_title";
            bodyFont = "rt_pocket_body";
            bodyBoldFont = "rt_pocket_title";
            titleScale = 1.15f;
            bodyScale = 1.2f;
            crest = "em_rt_pocket_star";
            side = "em_rt_pocket_rocket";
            tintEmblems = false;
            shape = Shape.NOTCH;
            finish = Finish.FLAT;
            gauge = Gauge.BLOCKS;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, rim = Math.min(11 * u, r.height() * 0.1f), q = Math.min(20 * u, r.height() / 3);
            // The bezel, pressed into the shell.
            Paint p = k.clean();
            p.setShader(down(r, 0x66000000, 0xCCFFFFFF));
            c.drawRoundRect(in(r, -2.5f * u), q + 2 * u, q + 2 * u, p);
            p = k.clean();
            p.setShader(down(r, 0xFF3A3D47, 0xFF555965));
            c.drawRoundRect(r, q, q, p);
            RectF g = in(r, rim);
            float e = 6 * u;
            p = k.clean();
            p.setShader(down(g, t.cardTop, t.cardBottom));
            c.drawRoundRect(g, e, e, p);
            c.save();
            Path o = new Path();
            o.addRoundRect(g, e, e, Path.Direction.CW);
            c.clipPath(o);
            tile(c, g, "tx_rt_lcd", Math.max(192, Math.round(5 * u) * 64), false, 130, k);
            // The glass stands above the panel, so its edge throws a shadow.
            p = k.clean();
            p.setShader(new LinearGradient(0, g.top, 0, g.top + 18 * u, 0x70142A12, 0x00142A12, Shader.TileMode.CLAMP));
            c.drawRect(g, p);
            p.setShader(new LinearGradient(g.left, 0, g.left + 14 * u, 0, 0x50142A12, 0x00142A12, Shader.TileMode.CLAMP));
            c.drawRect(g, p);
            p.setShader(new LinearGradient(g.left, g.top, g.left + Math.min(g.width(), 420 * u) * 0.8f, g.top + Math.min(g.width(), 420 * u) * 0.5f,
                    new int[]{0x2EFFFFFF, 0x1AFFFFFF, 0x00FFFFFF}, new float[]{0, 0.6f, 0.61f}, Shader.TileMode.CLAMP));
            c.drawRect(g, p);
            if (state == PRESSED) c.drawColor(0x4414301A);
            c.restore();
            c.drawRoundRect(g, e, e, line(k, 0xFF23252C, 2 * u));
            if (state == FOCUSED) c.drawRoundRect(in(r, 3 * u), q - 3 * u, q - 3 * u, line(k, 0xFFF0704F, 5 * u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float s = Math.max(1, Math.round(4 * k.unit));
            Paint p = Pixel.hard(k, 0x4014301A);     // liquid crystal leaves a ghost beside each lit dot
            c.drawPath(Pixel.box(new RectF(r.left + s, r.top + s, r.right + s, r.bottom + s), s, 2), p);
            c.drawPath(Pixel.box(r, s, 2), Pixel.hard(k, INK));
            if (state == ON) {
                c.drawRect(r.left + 3 * s, r.top + 2 * s, r.right - 3 * s, r.top + 2.5f * s, Pixel.hard(k, MID));
                return;
            }
            c.drawPath(Pixel.box(in(r, state == FOCUSED ? 2 * s : s), s, state == FOCUSED ? 1 : 2), Pixel.hard(k, state == PRESSED ? 0xFF8FA833 : 0xFFB4C64A));
            c.drawRect(r.left + 3 * s, r.bottom - 2 * s, r.right - 3 * s, r.bottom - s, Pixel.hard(k, MID));
        }

        @Override public void orb(Canvas c, float x, float y, float q, boolean on, Kit k, Theme t) {
            q *= 0.92f;
            button(c, new RectF(x - q, y - q, x + q, y + q), on ? ON : NORMAL, k, t);
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? PALE : t.text; }

        /** A battery meter under the value. */
        @Override public void gauge(Canvas c, float x, float y, float q, float fraction, Kit k, Theme t) {
            float s = Math.max(1, Math.round(4 * k.unit)), f = clamp(fraction);
            RectF b = new RectF(Math.round(x - q), Math.round(y + q * 0.66f), Math.round(x + q - 2 * s), Math.round(y + q * 1.06f));
            c.drawPath(Pixel.box(b, s, 1), Pixel.hard(k, INK));
            c.drawRect(b.right, b.centerY() - 2 * s, b.right + 2 * s, b.centerY() + 2 * s, Pixel.hard(k, INK));
            RectF g = in(b, s);
            c.drawRect(g, Pixel.hard(k, 0xFFB4C64A));
            g = in(g, s);
            int n = 10, lit = Math.round(f * n);
            float gap = s / 2, one = (g.width() - gap * (n - 1)) / n;
            for (int i = 0; i < n; i++) {
                float l = g.left + i * (one + gap);
                c.drawRect(Math.round(l), g.top, Math.round(l + one), g.bottom, Pixel.hard(k, i < lit ? INK : 0xFF9FB53C));
            }
            // Dotted rule above, like a menu heading.
            for (float a = b.left; a < b.right + s; a += 2 * s) c.drawRect(a, y - q * 0.86f, a + s, y - q * 0.86f + s, Pixel.hard(k, MID));
        }
    }

    // ---------------------------------------------------------------- newsprint

    /** Ink on aged paper: ruled boxes, hatched dials and a second pass of red that never quite lines up. */
    private static final class News extends Retro {
        private static final int INK = 0xFF1B1813;

        News() {
            sideScale = 0.9f;
            crestScale = 1.6f;
            photo = "bg_rt_news";
            titleFont = "rt_news_title";
            bodyFont = "rt_news_body";
            bodyBoldFont = "rt_news_bold";
            titleScale = 1.12f;
            bodyScale = 0.94f;
            crest = "em_rt_news_rule";
            side = "em_rt_news_hand";
            shape = Shape.SQUARE;
            finish = Finish.PAPER;
            gauge = Gauge.RING;
            corner = 0;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Paint p = k.clean();
            p.setShader(down(r, t.cardTop, t.cardBottom));
            c.drawRect(r, p);
            tile(c, r, "tx_rt_news", 900 * u, true, 225, k);
            if (state == PRESSED) c.drawRect(r, fill(k, 0x22181612));
            int ink = state == FOCUSED ? t.accent : INK;
            c.drawRect(in(r, 2.5f * u), line(k, ink, (state == FOCUSED ? 7 : 5) * u));
            if (r.height() < 90 * u) return;
            // Fine rule with its corners turned in.
            float d = 10 * u, e = 14 * u;
            Path o = new Path();
            RectF q = in(r, d);
            o.moveTo(q.left + e, q.top);
            o.lineTo(q.right - e, q.top);
            o.arcTo(q.right - e, q.top - e, q.right + e, q.top + e, 180, -90, false);
            o.lineTo(q.right, q.bottom - e);
            o.arcTo(q.right - e, q.bottom - e, q.right + e, q.bottom + e, 270, -90, false);
            o.lineTo(q.left + e, q.bottom);
            o.arcTo(q.left - e, q.bottom - e, q.left + e, q.bottom + e, 0, -90, false);
            o.lineTo(q.left, q.top + e);
            o.arcTo(q.left - e, q.top - e, q.left + e, q.top + e, 90, -90, false);
            o.close();
            c.drawPath(o, line(k, ink, 1.5f * u));
            p = fill(k, ink);
            for (int i = 0; i < 4; i++) {
                float x = i % 2 == 0 ? q.left + 3 * u : q.right - 3 * u, y = i < 2 ? q.top + 3 * u : q.bottom - 3 * u, s = 4.5f * u;
                Path m = new Path();
                m.moveTo(x, y - s);
                m.lineTo(x + s, y);
                m.lineTo(x, y + s);
                m.lineTo(x - s, y);
                m.close();
                c.drawPath(m, p);
            }
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            if (state == ON) {
                c.drawRect(r.left + 3 * u, r.top + 2.5f * u, r.right + 3 * u, r.bottom + 2.5f * u, fill(k, t.accent));
                tile(c, r, "tx_rt_worn", 420 * u, true, 120, k);
                c.drawRect(r, line(k, INK, 2 * u));
                return;
            }
            c.drawRect(r, fill(k, state == PRESSED ? 0x44181612 : 0x66FFFBEF));
            c.drawRect(r, line(k, state == FOCUSED ? t.accent : INK, (state == FOCUSED ? 5 : 1.5f) * u));
            Paint p = fill(k, INK);
            c.drawRect(r.left, r.top, r.right, r.top + 4 * u, p);
            c.drawRect(r.left, r.bottom - 4 * u, r.right, r.bottom, p);
        }

        /** A printer's roundel; the chosen one has engraved rays and a red fill. */
        @Override public void orb(Canvas c, float x, float y, float q, boolean on, Kit k, Theme t) {
            float u = k.unit;
            c.drawCircle(x, y, q, fill(k, 0x88FFFBEF));
            if (on) {
                Paint p = line(k, INK, 1.7f * u);
                for (int i = 0; i < 48; i++) {
                    double a = i * Math.PI / 24;
                    float s = (float) Math.sin(a), n = (float) Math.cos(a), far = q * (i % 2 == 0 ? 1.14f : 1.05f);
                    c.drawLine(x + n * q * 0.92f, y + s * q * 0.92f, x + n * far, y + s * far, p);
                }
                c.drawCircle(x + 1.5f * u, y + 1.5f * u, q * 0.84f, fill(k, t.accent));
                c.drawCircle(x, y, q * 0.84f, line(k, INK, 2 * u));
            } else {
                c.drawCircle(x, y, q - 1.5f * u, line(k, INK, 3.4f * u));
                c.drawCircle(x, y, q - 7 * u, line(k, INK, 1.2f * u));
            }
        }

        /** A band between two rules, hatched as far as the reading goes. */
        @Override public void gauge(Canvas c, float x, float y, float q, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction), far = q * 1.0f, near = q * 0.80f;
            c.drawCircle(x, y, far, fill(k, 0x55FFFBEF));
            if (f > 0) {
                Path band = new Path();
                float sweep = Math.min(359.9f, 360 * f);
                band.arcTo(x - far, y - far, x + far, y + far, -90, sweep, true);
                band.arcTo(x - near, y - near, x + near, y + near, -90 + sweep, -sweep, false);
                band.close();
                c.save();
                c.clipPath(band);
                c.drawCircle(x, y, far, fill(k, 0x55000000 | t.accent & 0xFFFFFF));
                Paint p = line(k, INK, 2.3f * u);
                for (float a = -2 * far; a < 2 * far; a += 4.6f * u) c.drawLine(x + a - far, y + far, x + a + far, y - far, p);
                c.restore();
                c.drawPath(band, line(k, INK, 2.4f * u));
            }
            c.drawCircle(x, y, far, line(k, INK, 2.4f * u));
            c.drawCircle(x, y, near, line(k, INK, 1.3f * u));
            Paint p = line(k, INK, 1.3f * u);
            for (int i = 0; i < 40; i++) {
                double a = Math.toRadians(-90 + i * 9);
                float s = (float) Math.sin(a), n = (float) Math.cos(a), end = far + (i % 10 == 0 ? 9 : 5) * u;
                c.drawLine(x + n * far, y + s * far, x + n * end, y + s * end, p);
            }
        }
    }

    // ---------------------------------------------------------------- candy

    /** Iced and sprinkled: sugar panels in a candy-cane rim, with jelly sweets for buttons. */
    private static final class Candy extends Retro {
        private static final int[][] JELLY = {{0xFFFFC3DC, 0xFFFF7FB4}, {0xFFC4F3EA, 0xFF63D3C0}, {0xFFFFEDB0, 0xFFFFC548},
                {0xFFE2D2FF, 0xFFAF8CF5}, {0xFFCBEBFF, 0xFF6EC3F5}};

        Candy() {
            sideScale = 0.72f;
            crestScale = 0.8f;
            photo = "bg_rt_candy";
            veil = 0x30FFD3E4;
            titleFont = "rt_candy_title";
            bodyFont = "rt_candy_body";
            bodyBoldFont = "rt_candy_bold";
            crest = "em_rt_candy_sweet";
            side = "em_rt_candy_lolly";
            tintEmblems = false;
            shape = Shape.ROUND;
            finish = Finish.GLOSS;
            gauge = Gauge.RING;
            corner = 1.2f;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(radius * corner, r.height() / 2), rim = Math.min(11 * u, r.height() * 0.11f);
            Paint p = fill(k, 0xFFFFFFFF);
            p.setShadowLayer(14 * u, 0, 7 * u, 0x80A0285F);
            c.drawRoundRect(r, q, q, p);
            Shader s = k.tiles("tx_rt_cane", 150 * u, true, r.left, r.top);
            if (s != null) {
                p = k.clean();
                p.setShader(s);
                c.drawRoundRect(r, q, q, p);
            }
            // Round the rim: light along the top, shade beneath.
            RectF mid = in(r, rim * 0.5f);
            p = line(k, 0, rim);
            p.setShader(down(r, 0x40FFFFFF, 0x00FFFFFF, 0x38A0104F));
            c.drawRoundRect(mid, q - rim / 2, q - rim / 2, p);
            RectF hi = in(r, rim * 0.34f);
            p = line(k, 0, rim * 0.2f);
            p.setShader(down(r, 0xFFFFFFFF, 0x55FFFFFF, 0x22FFFFFF));
            c.drawRoundRect(hi, q - rim * 0.34f, q - rim * 0.34f, p);
            RectF g = in(r, rim);
            float e = Math.max(0, q - rim);
            p = k.clean();
            p.setShader(down(g, 0xFF000000 | t.cardTop, 0xFF000000 | t.cardBottom));
            c.drawRoundRect(g, e, e, p);
            s = k.tiles("tx_rt_sugar", 420 * u, true, g.left, g.top);
            if (s != null) {
                p = k.clean();
                p.setShader(s);
                p.setAlpha(150);
                c.drawRoundRect(g, e, e, p);
            }
            if (state == PRESSED) c.drawRoundRect(g, e, e, fill(k, 0x33E0559A));
            p = line(k, 0, 3 * u);
            p.setShader(down(g, 0x66A0285F, 0x10A0285F));
            c.drawRoundRect(g, e, e, p);
            if (state == FOCUSED) c.drawRoundRect(r, q, q, line(k, t.accent, 6 * u));
        }

        /** A moulded jelly: deep at the rim, lit from inside below, with a wet highlight on top. */
        private void jelly(Canvas c, RectF r, int pale, int deep, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(r.height(), r.width()) / 2;
            Paint p = fill(k, deep);
            p.setShadowLayer(7 * u, 0, 4 * u, (mix(deep, 0x701040, 0.5f) & 0xFFFFFF) | 0x88000000);
            c.drawRoundRect(r, q, q, p);
            p = k.clean();
            p.setShader(down(r, mix(deep, 0xFFFFFF, 0.12f), deep, mix(deep, pale, 0.6f)));
            c.drawRoundRect(r, q, q, p);
            RectF g = in(r, Math.min(4 * u, q * 0.14f));
            p = k.clean();
            p.setShader(new RadialGradient(r.centerX(), r.bottom - r.height() * 0.12f, Math.max(r.width() * 0.62f, 1),
                    pale, pale & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(g, g.height() / 2, g.height() / 2, p);
            if (state == PRESSED) c.drawRoundRect(r, q, q, fill(k, 0x33700038));
            RectF h = new RectF(r.left + q * 0.42f, r.top + r.height() * 0.07f, r.right - q * 0.42f, r.top + r.height() * 0.40f);
            p = k.clean();
            p.setShader(down(h, 0xE6FFFFFF, 0x1EFFFFFF));
            c.drawRoundRect(h, h.height() / 2, h.height() / 2, p);
            c.drawRoundRect(r, q, q, line(k, state == FOCUSED ? t.text : (mix(deep, 0x8A0F4C, 0.35f) & 0xFFFFFF) | 0xAA000000, (state == FOCUSED ? 5 : 1.5f) * u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            if (state == ON) jelly(c, r, 0xFFD42C7E, t.accent, state, k, t);
            else jelly(c, r, 0xFFFFE3EF, 0xFFFFA9CD, state, k, t);
        }

        @Override public void orb(Canvas c, float x, float y, float q, boolean on, Kit k, Theme t) {
            RectF r = new RectF(x - q, y - q, x + q, y + q);
            if (on) {
                c.drawCircle(x, y, q * 1.13f, fill(k, 0x55FF5CA8));
                button(c, r, ON, k, t);
                return;
            }
            int[] j = JELLY[Math.floorMod(Math.round(x / (150 * k.unit)) + Math.round(y / (190 * k.unit)) * 2, JELLY.length)];
            jelly(c, r, j[0], j[1], NORMAL, k, t);
        }

        /** Syrup rising round a clear tube. */
        @Override public void gauge(Canvas c, float x, float y, float q, float fraction, Kit k, Theme t) {
            float u = k.unit, f = clamp(fraction), w = 17 * u;
            q -= 2 * u;
            RectF b = new RectF(x - q, y - q, x + q, y + q);
            c.drawCircle(x, y, q, line(k, 0x66C45A92, w + 2.5f * u));
            Paint p = line(k, 0, w);
            p.setShader(new LinearGradient(0, b.top, 0, b.bottom, 0xFFF7D3E4, 0xFFFFF7FB, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, q, p);
            if (f > 0) {
                p = line(k, 0xFFA5104F, w - 2 * u);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawArc(b, -90, 360 * f, false, p);
                p = line(k, 0, w - 6 * u);
                p.setStrokeCap(Paint.Cap.ROUND);
                Matrix m = new Matrix();
                m.setRotate(-100, x, y);
                SweepGradient s = new SweepGradient(x, y, new int[]{0xFFFF6BAA, 0xFFE0307F, 0xFFC91B6B}, null);
                s.setLocalMatrix(m);
                p.setShader(s);
                c.drawArc(b, -90, 360 * f, false, p);
            }
            // One wet highlight along the whole tube.
            float h = q + w * 0.2f;
            p = line(k, 0xCCFFFFFF, w * 0.17f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(x - h, y - h, x + h, y + h, 200, 62, false, p);
            c.drawArc(x - h, y - h, x + h, y + h, 272, 9, false, p);
            p.setColor(0x66FFFFFF);
            c.drawArc(x - h, y - h, x + h, y + h, 20, 50, false, p);
        }
    }
}
