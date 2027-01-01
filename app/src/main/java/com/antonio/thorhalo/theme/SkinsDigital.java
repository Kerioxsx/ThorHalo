package com.antonio.thorhalo.theme;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.Map;

/** Five screens that should not be mistaken for each other: a wet neon street, a green tube, a bakelite instrument, a drafting sheet and a printed comic. */
final class SkinsDigital {
    static void add(Map<String, Skin> skins) {
        skins.put("cyberpunk", new Cyber());
        skins.put("terminal", new Terminal());
        skins.put("ambercrt", new Instrument());
        skins.put("blueprint", new Draft());
        skins.put("halftone", new Comic());
    }

    private static float part(float f) { return Float.isNaN(f) ? 0 : Math.max(0, Math.min(1, f)); }

    private static int alpha(int color, int a) { return (color & 0xFFFFFF) | a << 24; }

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

    private static Paint down(Kit k, RectF r, int top, int bottom) {
        Paint p = k.clean();
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, top, bottom, Shader.TileMode.CLAMP));
        return p;
    }

    private static RectF grow(RectF r, float by) {
        return new RectF(r.left - by, r.top - by, r.right + by, r.bottom + by);
    }

    /** Lays the skin's tile over whatever the canvas is clipped to. */
    private static void tile(Canvas c, Skin s, RectF r, int strength, Kit k) {
        Shader shader = k.tiles(s.texture, s.textureTile * k.unit, true, r.left, r.top);
        if (shader == null) return;
        Paint p = k.clean();
        p.setShader(shader);
        p.setAlpha(strength);
        c.drawRect(r, p);
    }

    private static void scanlines(Canvas c, RectF r, float pitch, int strength, Kit k) {
        Paint p = k.clean();
        p.setShader(new LinearGradient(0, 0, 0, pitch, new int[]{0, strength << 24, 0}, null, Shader.TileMode.REPEAT));
        c.drawRect(r, p);
    }

    private static Path ring(float x, float y, float radius, int corners, float turn) {
        Path o = new Path();
        for (int i = 0; i < corners; i++) {
            double a = Math.toRadians(turn + 360f * i / corners);
            float px = x + (float) Math.cos(a) * radius, py = y + (float) Math.sin(a) * radius;
            if (i == 0) o.moveTo(px, py); else o.lineTo(px, py);
        }
        o.close();
        return o;
    }

    // ---------------------------------------------------------------- cyberpunk

    private static final class Cyber extends Skin {
        private static final int PINK = 0xFFFF2A7A, CYAN = 0xFF00E5FF;

        Cyber() {
            photo = "bg_cyberpunk";
            texture = "tx_cyber_metal";
            textureTile = 420;
            titleFont = "tektur_extrabold";
            bodyFont = "rajdhani_semibold";
            bodyBoldFont = "rajdhani_bold";
            bodyScale = 1.14f;
            upperTitles = true;
            wordmark = "HALO";
            crest = "em_cyber_visor";
            side = "em_cyber_katana";
            shape = Shape.CUT;
            finish = Finish.NEON;
            gauge = Gauge.SEGMENTS;
        }

        private Path plate(RectF r, float q) {
            Path o = new Path();
            o.moveTo(r.left, r.top);
            o.lineTo(r.right - q, r.top);
            o.lineTo(r.right, r.top + q);
            o.lineTo(r.right, r.bottom);
            o.lineTo(r.left + q, r.bottom);
            o.lineTo(r.left, r.bottom - q);
            o.close();
            return o;
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(radius * 0.9f, Math.min(r.width(), r.height()) * 0.25f);
            Path o = plate(r, q);
            // Colour-split ghosts: pink slips left, cyan slips right.
            c.save();
            c.translate(-5 * u, 2 * u);
            c.drawPath(o, line(k, alpha(PINK, 0xC0), 3 * u));
            c.translate(10 * u, -4 * u);
            c.drawPath(o, line(k, alpha(CYAN, 0x80), 3 * u));
            c.restore();
            c.drawPath(o, down(k, r, t.cardTop, t.cardBottom));
            c.save();
            c.clipPath(o);
            tile(c, this, r, 120, k);
            Paint p = k.clean();
            p.setShader(new LinearGradient(r.left, r.top, r.left + r.height() * 0.7f, r.bottom,
                    alpha(CYAN, 0x26), alpha(CYAN, 0), Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            if (state == PRESSED) c.drawColor(0x40000000);
            c.restore();
            c.drawPath(o, line(k, state == FOCUSED ? t.accent : t.edge, (state == FOCUSED ? 5 : 2) * u));
            // Yellow bracket on the leading corner and a barcode of ticks at the far one.
            p = line(k, t.accent, 5 * u);
            float arm = Math.min(46 * u, r.width() * 0.2f);
            c.drawLine(r.left, r.top, r.left + arm, r.top, p);
            c.drawLine(r.left, r.top - 2.5f * u, r.left, r.top + arm * 0.6f, p);
            p = fill(k, alpha(t.accent, 0xD0));
            float x = r.right - 16 * u;
            float[] bars = {3, 1, 2, 5, 1, 3, 2};
            for (float b : bars) {
                c.drawRect(x - b * u, r.bottom - 5 * u, x, r.bottom + 3 * u, p);
                x -= (b + 3) * u;
            }
            // Torn rows where the edge jumps sideways.
            float y = r.top + r.height() * 0.62f;
            c.drawRect(r.left - 9 * u, y, r.left + 5 * u, y + 5 * u, fill(k, PINK));
            c.drawRect(r.left - 5 * u, y + 7 * u, r.left + 12 * u, y + 10 * u, fill(k, CYAN));
            y = r.top + r.height() * 0.34f;
            c.drawRect(r.right - 5 * u, y, r.right + 9 * u, y + 4 * u, fill(k, CYAN));
            c.drawRect(r.right - 12 * u, y + 6 * u, r.right + 5 * u, y + 11 * u, fill(k, PINK));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = r.height() * 0.32f;
            Path o = plate(r, q);
            if (state == ON) {
                c.save();
                c.translate(5 * u, 4 * u);
                c.drawPath(o, fill(k, PINK));
                c.restore();
                c.drawPath(o, fill(k, 0xFF000000 | t.accent));
                return;
            }
            c.drawPath(o, down(k, r, 0xF0182838, 0xF00B111B));
            c.drawPath(o, line(k, state == FOCUSED ? t.accent : alpha(CYAN, state == PRESSED ? 0xFF : 0xA0),
                    (state == FOCUSED ? 5 : 2) * u));
            c.drawRect(r.left, r.top + q * 0.5f, r.left + 5 * u, r.bottom - q * 1.4f, fill(k, PINK));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit;
            Path o = ring(x, y, radius, 6, 0);
            if (on) {
                Paint p = k.clean();
                p.setShader(new RadialGradient(x, y, radius * 1.5f, alpha(t.accent, 0x88), alpha(t.accent, 0),
                        Shader.TileMode.CLAMP));
                c.drawCircle(x, y, radius * 1.5f, p);
                c.drawPath(ring(x - 5 * u, y + 2 * u, radius, 6, 0), fill(k, PINK));
                c.drawPath(ring(x + 5 * u, y - 2 * u, radius, 6, 0), fill(k, CYAN));
                c.drawPath(o, fill(k, 0xFF000000 | t.accent));
                return;
            }
            c.drawPath(o, down(k, new RectF(x, y - radius, x, y + radius), 0xFF1B2C3D, 0xFF0A0F18));
            c.drawPath(o, line(k, alpha(CYAN, 0xB0), 2 * u));
            c.drawPath(ring(x, y, radius * 0.84f, 6, 0), line(k, alpha(CYAN, 0x38), 1.5f * u));
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = part(fraction);
            PathMeasure m = new PathMeasure(ring(x, y, radius * 1.06f, 6, -90), false);
            float all = m.getLength(), one = all / 30;
            Paint p = line(k, 0, 12 * u);
            for (int i = 0; i < 30; i++) {
                boolean lit = i < Math.round(f * 30);
                Path bit = new Path();
                m.getSegment(i * one + 1.6f * u, (i + 1) * one - 1.6f * u, bit, true);
                p.setColor(lit ? 0xFF000000 | (i * 1f / 30 > 0.8f ? PINK : t.accent) : alpha(CYAN, 0x3A));
                c.drawPath(bit, p);
            }
            c.drawPath(ring(x, y, radius * 0.9f, 6, -90), line(k, alpha(CYAN, 0x70), 1.5f * u));
        }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int a, Kit k, Theme t) {
            float d = 3 * k.unit;
            k.emblem(c, side, x - d, y, width, right, PINK, a * 3 / 4);
            k.emblem(c, side, x + d, y, width, right, CYAN, a * 3 / 4);
            k.emblem(c, side, x, y, width, right, t.text, a);
        }
    }

    // ---------------------------------------------------------------- terminal

    private static final class Terminal extends Skin {
        Terminal() {
            photo = "bg_terminal";
            titleFont = "vt323";
            titleScale = 1.25f;
            bodyFont = "share_tech_mono";
            bodyScale = 0.96f;
            wordmark = "halo_";
            crest = "em_term_prompt";
            side = "em_term_chevrons";
            shape = Shape.SQUARE;
            finish = Finish.FLAT;
            gauge = Gauge.BLOCKS;
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            float u = k.unit, in = 5 * u, bow = 9 * u, q = 40 * u;
            scanlines(c, new RectF(0, 0, w, h), 4 * u, 0x70, k);
            // The moulded surround: everything outside the bowed face of the tube.
            Path face = new Path();
            face.moveTo(in + q, in + bow);
            face.quadTo(w / 2, in - bow, w - in - q, in + bow);
            face.quadTo(w - in - bow, in + bow, w - in - bow, in + q);
            face.quadTo(w - in + bow, h / 2, w - in - bow, h - in - q);
            face.quadTo(w - in - bow, h - in - bow, w - in - q, h - in - bow);
            face.quadTo(w / 2, h - in + bow, in + q, h - in - bow);
            face.quadTo(in + bow, h - in - bow, in + bow, h - in - q);
            face.quadTo(in - bow, h / 2, in + bow, in + q);
            face.quadTo(in + bow, in + bow, in + q, in + bow);
            face.close();
            Path surround = new Path(face);
            surround.addRect(-1, -1, w + 1, h + 1, Path.Direction.CW);
            surround.setFillType(Path.FillType.EVEN_ODD);
            c.drawPath(surround, down(k, new RectF(0, 0, w, h), 0xFF23282A, 0xFF0C0F10));
            c.drawPath(face, line(k, 0xC0000000, 7 * u));
            c.drawPath(face, line(k, alpha(t.accent, 0x55), 1.5f * u));
        }

        private void frame(Canvas c, RectF r, int color, float thick, Kit k) {
            c.drawRect(r, line(k, color, thick));
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            c.drawRect(r, down(k, r, t.cardTop, t.cardBottom));
            Paint p = k.clean();
            p.setShader(new RadialGradient(r.centerX(), r.centerY(), Math.max(r.width(), r.height()) * 0.62f,
                    alpha(t.accent, 0x1E), alpha(t.accent, 0), Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            scanlines(c, r, 4 * u, 0x50, k);
            int color = state == FOCUSED ? t.text : t.accent;
            // Phosphor bloom, then a double rule like box-drawing characters.
            frame(c, r, alpha(color, 0x22), 12 * u, k);
            frame(c, r, alpha(color, 0x38), 6 * u, k);
            frame(c, r, color, (state == FOCUSED ? 4 : 2) * u, k);
            frame(c, grow(r, -7 * u), alpha(color, 0x70), 1.5f * u, k);
            p = fill(k, color);
            float b = 5 * u;
            for (int i = 0; i < 4; i++) {
                float x = i % 2 == 0 ? r.left : r.right, y = i < 2 ? r.top : r.bottom;
                c.drawRect(x - b, y - b, x + b, y + b, p);
            }
            if (state == PRESSED) c.drawRect(r, fill(k, alpha(t.accent, 0x30)));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            if (state == ON) {
                c.drawRect(grow(r, 5 * u), fill(k, alpha(t.accent, 0x30)));
                c.drawRect(r, fill(k, 0xFF000000 | t.accent));
                scanlines(c, r, 4 * u, 0x38, k);
                return;
            }
            c.drawRect(r, fill(k, state == PRESSED ? 0xF0124A20 : 0xE0041007));
            int color = state == FOCUSED ? t.text : t.accent;
            // Open brackets instead of a box.
            float arm = Math.min(16 * u, r.width() / 4);
            Path o = new Path();
            o.moveTo(r.left + arm, r.top);
            o.lineTo(r.left, r.top);
            o.lineTo(r.left, r.bottom);
            o.lineTo(r.left + arm, r.bottom);
            o.moveTo(r.right - arm, r.top);
            o.lineTo(r.right, r.top);
            o.lineTo(r.right, r.bottom);
            o.lineTo(r.right - arm, r.bottom);
            c.drawPath(o, line(k, alpha(color, 0x30), 8 * u));
            c.drawPath(o, line(k, color, (state == FOCUSED ? 5 : 2.5f) * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float q = radius * 0.9f;
            button(c, new RectF(x - q, y - q, x + q, y + q), on ? ON : NORMAL, k, t);
        }

        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = part(fraction), left = x - radius, top = y + radius * 0.74f, tall = 20 * u;
            RectF well = new RectF(left, top, x + radius, top + tall);
            c.drawRect(well, line(k, alpha(t.accent, 0xA0), 1.5f * u));
            float one = (radius * 2 - 6 * u) / 14;
            for (int i = 0; i < 14; i++) {
                boolean lit = i < Math.round(f * 14);
                float l = left + 3 * u + i * one;
                c.drawRect(l + u, top + 4 * u, l + one - u, top + tall - 4 * u, fill(k, lit ? t.accent : alpha(t.accent, 0x26)));
            }
            // A column trace above the numbers.
            Paint p = fill(k, alpha(t.accent, 0x66));
            for (int i = 0; i < 20; i++) {
                float v = 0.3f + 0.7f * (float) Math.abs(Math.sin(i * 1.7 + f * 9) * Math.cos(i * 0.6 + f * 4));
                float l = left + i * radius / 10;
                c.drawRect(l + u, y - radius * 0.62f - v * 24 * u * (0.4f + f), l + radius / 10 - u, y - radius * 0.62f, p);
            }
            c.drawRect(left, y - radius * 0.6f, x + radius, y - radius * 0.6f + 1.5f * u, p);
        }
    }

    // ---------------------------------------------------------------- amber instrument

    private static final class Instrument extends Skin {
        Instrument() {
            photo = "bg_ambercrt";
            texture = "tx_amber_bezel";
            textureTile = 300;
            titleFont = "turret_road_bold";
            bodyFont = "kode_mono_medium";
            bodyBoldFont = "kode_mono_bold";
            bodyScale = 0.98f;
            wordmark = "HALO";
            crest = "em_amber_meter";
            side = "em_amber_mast";
            shape = Shape.ROUND;
            finish = Finish.METAL;
            gauge = Gauge.DIAL;
        }

        private void screw(Canvas c, float x, float y, float radius, float turn, Kit k) {
            c.drawCircle(x, y + radius * 0.2f, radius * 1.25f, fill(k, 0x90000000));
            Paint p = k.clean();
            p.setShader(new LinearGradient(x - radius, y - radius, x + radius, y + radius,
                    new int[]{0xFFE9D9B8, 0xFF8C7650, 0xFF4B3C25}, null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius, p);
            c.save();
            c.rotate(turn, x, y);
            c.drawRect(x - radius * 0.82f, y - radius * 0.14f, x + radius * 0.82f, y + radius * 0.16f, fill(k, 0xFF21170B));
            c.restore();
        }

        @Override public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
            super.backdrop(c, w, h, k, t);
            float u = k.unit;
            c.drawRoundRect(new RectF(3 * u, 3 * u, w - 3 * u, h - 3 * u), 26 * u, 26 * u, line(k, 0x55FFC890, 2 * u));
            c.drawRoundRect(new RectF(7 * u, 7 * u, w - 7 * u, h - 7 * u), 23 * u, 23 * u, line(k, 0x80000000, 4 * u));
            screw(c, 21 * u, 21 * u, 9 * u, 35, k);
            screw(c, w - 21 * u, 21 * u, 9 * u, -20, k);
            screw(c, 21 * u, h - 17 * u, 9 * u, 80, k);
            screw(c, w - 21 * u, h - 17 * u, 9 * u, 10, k);
        }

        /** A window cut in the case: painted metal surround, then curved glass over an amber tube. */
        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(radius * 0.7f, 30 * u), rim = 11 * u;
            Paint p = fill(k, 0xFF2A2117);
            p.setShadowLayer(9 * u, 0, 4 * u, 0xB0000000);
            c.drawRoundRect(r, q, q, p);
            Path plate = new Path();
            plate.addRoundRect(r, q, q, Path.Direction.CW);
            c.save();
            c.clipPath(plate);
            tile(c, this, r, 255, k);
            c.restore();
            c.drawRoundRect(grow(r, -u), q, q, line2(k, r, 0xB0FFE9C4, 0x10000000, 2 * u));
            RectF g = grow(r, -rim);
            float gq = Math.max(6 * u, q - rim * 0.4f);
            c.drawRoundRect(grow(g, 2.5f * u), gq, gq, line2(k, g, 0xF0000000, 0x90FFD9A0, 4 * u));
            c.drawRoundRect(g, gq, gq, fill(k, 0xFF120900));
            p = k.clean();
            p.setShader(new RadialGradient(g.centerX(), g.centerY(), Math.max(g.width(), g.height()) * 0.7f,
                    new int[]{0xFF4A2A05, 0xFF271502, 0xFF0B0500}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(g, gq, gq, p);
            // Engraved graticule.
            p = line(k, alpha(t.accent, 0x1C), u);
            float step = 46 * u;
            for (float x = g.centerX() % step + g.left - g.left % step; x < g.right - 4 * u; x += step)
                if (x > g.left + 4 * u) c.drawLine(x, g.top + 3 * u, x, g.bottom - 3 * u, p);
            for (float y = g.top + step * 0.7f; y < g.bottom - 4 * u; y += step) c.drawLine(g.left + 3 * u, y, g.right - 3 * u, y, p);
            // Lamp glare along the top of the glass.
            RectF shine = new RectF(g.left + 7 * u, g.top + 4 * u, g.right - 7 * u, g.top + Math.min(34 * u, g.height() * 0.3f));
            c.drawRoundRect(shine, gq, gq, down(k, shine, 0x2EFFE6BC, 0x00FFE6BC));
            if (state == PRESSED) c.drawRoundRect(g, gq, gq, fill(k, 0x50000000));
            if (state == FOCUSED) c.drawRoundRect(g, gq, gq, line(k, t.text, 4 * u));
        }

        private static Paint line2(Kit k, RectF r, int top, int bottom, float width) {
            Paint p = down(k, r, top, bottom);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width);
            return p;
        }

        /** A moulded key that lights up. */
        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = Math.min(9 * u, r.height() * 0.25f);
            c.drawRoundRect(grow(r, 3 * u), q + 2 * u, q + 2 * u, fill(k, 0xFF050200));
            boolean on = state == ON;
            if (on) {
                Paint p = fill(k, 0xFF000000 | t.accent);
                p.setShadowLayer(16 * u, 0, 0, alpha(t.accent, 0xB0));
                c.drawRoundRect(r, q, q, p);
            }
            c.drawRoundRect(r, q, q, on ? down(k, r, 0xFFFFD873, 0xFFF29A00)
                    : state == PRESSED ? down(k, r, 0xFF2A1509, 0xFF3E2110) : down(k, r, 0xFF6A3B20, 0xFF35190A));
            RectF top = new RectF(r.left + 4 * u, r.top + 3 * u, r.right - 4 * u, r.top + r.height() * 0.38f);
            c.drawRoundRect(top, q, q, down(k, top, on ? 0x80FFFFFF : 0x38FFE0C0, 0x00FFE0C0));
            c.drawRoundRect(grow(r, -u), q, q, state == FOCUSED ? line(k, t.text, 4 * u) : line2(k, r, 0x80FFD9A8, 0x50000000, 2 * u));
        }

        /** A knurled knob; the lamp behind it comes on. */
        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit;
            Paint p;
            if (on) {
                p = k.clean();
                p.setShader(new RadialGradient(x, y, radius * 1.5f, alpha(t.accent, 0xB0), alpha(t.accent, 0), Shader.TileMode.CLAMP));
                c.drawCircle(x, y, radius * 1.5f, p);
            }
            c.drawCircle(x, y + 4 * u, radius, fill(k, 0xC0000000));
            c.drawPath(teeth(x, y, radius, 28), down(k, new RectF(x, y - radius, x, y + radius), 0xFF7A4729, 0xFF1F0E05));
            float in = radius * 0.80f;
            c.drawCircle(x, y, in + 2 * u, fill(k, 0xFF0A0401));
            RectF cap = new RectF(x - in, y - in, x + in, y + in);
            c.drawCircle(x, y, in, on ? down(k, cap, 0xFFFFD873, 0xFFF29A00) : down(k, cap, 0xFF2C1508, 0xFF57301A));
            c.drawCircle(x, y, in - u, line2(k, cap, on ? 0x90FFFFFF : 0x20000000, on ? 0x20000000 : 0x70FFCFA0, 1.5f * u));
            c.drawRect(x - 2 * u, y - radius * 0.99f, x + 2 * u, y - in * 0.98f, fill(k, 0xFFFFE9C0));
        }

        private static Path teeth(float x, float y, float radius, int n) {
            Path o = new Path();
            for (int i = 0; i < n * 4; i++) {
                double a = Math.PI * 2 * i / (n * 4);
                float d = radius * (i % 4 < 2 ? 1 : 0.94f);
                float px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
                if (i == 0) o.moveTo(px, py); else o.lineTo(px, py);
            }
            o.close();
            return o;
        }

        @Override public void side(Canvas c, float x, float y, float width, boolean right, int a, Kit k, Theme t) {
            super.side(c, x, y, width * 0.68f, right, a, k, t);
        }

        /** A moving-needle meter with a cream scale; the numbers sit on its hub plate. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = part(fraction), out = radius * 1.09f;
            RectF box = new RectF(x - out, y - out, x + out, y + out);
            c.drawCircle(x, y + 3 * u, out, fill(k, 0xB0000000));
            c.drawCircle(x, y, out, down(k, box, 0xFFF1DDB0, 0xFF6B5430));
            c.drawCircle(x, y, out - 4 * u, down(k, box, 0xFF4A3719, 0xFFC9AE78));
            float face = out - 7 * u;
            Paint p = k.clean();
            p.setShader(new RadialGradient(x, y - face * 0.3f, face * 1.4f, 0xFFF9E8BC, 0xFFD0A961, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, face, p);
            RectF band = new RectF(x - face * 0.9f, y - face * 0.9f, x + face * 0.9f, y + face * 0.9f);
            c.drawArc(band, 135 + 270 * 0.8f, 270 * 0.2f, false, line(k, 0xFFB3261A, 6 * u));
            p = line(k, 0xFF23160A, 1.6f * u);
            for (int i = 0; i <= 30; i++) {
                double a = Math.toRadians(135 + 9 * i);
                float from = face * (i % 5 == 0 ? 0.76f : 0.85f), cos = (float) Math.cos(a), sin = (float) Math.sin(a);
                p.setStrokeWidth((i % 5 == 0 ? 3 : 1.6f) * u);
                c.drawLine(x + cos * from, y + sin * from, x + cos * face * 0.95f, y + sin * face * 0.95f, p);
            }
            c.save();
            c.rotate(135 + 270 * f, x, y);
            Path needle = new Path();
            needle.moveTo(x + face * 0.97f, y);
            needle.lineTo(x + face * 0.5f, y - 7 * u);
            needle.lineTo(x + face * 0.5f, y + 7 * u);
            needle.close();
            c.translate(2 * u, 2 * u);
            c.drawPath(needle, fill(k, 0x60000000));
            c.translate(-2 * u, -2 * u);
            c.drawPath(needle, fill(k, 0xFFC4200F));
            c.restore();
            float hub = face * 0.64f;
            c.drawCircle(x, y + 2 * u, hub + 2 * u, fill(k, 0x80000000));
            RectF cap = new RectF(x - hub, y - hub, x + hub, y + hub);
            c.drawCircle(x, y, hub, down(k, cap, 0xFF2E1809, 0xFF140800));
            c.drawCircle(x, y, hub - u, line2(k, cap, 0x90FFD9A0, 0x20FFD9A0, 2 * u));
        }
    }

    // ---------------------------------------------------------------- blueprint

    private static final class Draft extends Skin {
        private static final int CHALK = 0xFFDCEBFF;

        Draft() {
            photo = "bg_blueprint";
            texture = "tx_blueprint_paper";
            textureTile = 620;
            titleFont = "architects_daughter";
            titleScale = 0.92f;
            bodyFont = "patrick_hand";
            bodyScale = 1.1f;
            wordmark = "Halo";
            crest = "em_draft_compass";
            side = "em_draft_square";
            shape = Shape.SQUARE;
            finish = Finish.PAPER;
            gauge = Gauge.RING;
        }

        private static void arrow(Canvas c, float x, float y, float dx, float dy, Paint p) {
            Path o = new Path();
            o.moveTo(x, y);
            o.lineTo(x + dx * 3 + dy, y + dy * 3 + dx);
            o.lineTo(x + dx * 3 - dy, y + dy * 3 - dx);
            o.close();
            c.drawPath(o, p);
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit, over = 9 * u;
            c.drawRect(r, down(k, r, t.cardTop, t.cardBottom));
            tile(c, this, r, 26, k);
            if (state == PRESSED) c.drawRect(r, fill(k, 0x40000000));
            // Ruled lines that run past the corners, as a draughtsman leaves them.
            Paint p = line(k, state == FOCUSED ? 0xFFFFFFFF : CHALK, (state == FOCUSED ? 5 : 2.2f) * u);
            c.drawLine(r.left - over, r.top, r.right + over, r.top, p);
            c.drawLine(r.left - over, r.bottom, r.right + over, r.bottom, p);
            c.drawLine(r.left, r.top - over, r.left, r.bottom + over, p);
            c.drawLine(r.right, r.top - over, r.right, r.bottom + over, p);
            // Dimension line with arrowheads and a scale of ticks, just inside two edges.
            float y = r.bottom - 11 * u, x = r.left + 11 * u, a = 4.2f * u;
            p = line(k, alpha(CHALK, 0x88), 1.3f * u);
            c.drawLine(r.left, y, r.right, y, p);
            c.drawLine(x, r.top, x, r.bottom, p);
            int i = 1;
            for (float tx = r.left + 20 * u; tx < r.right - 16 * u; tx += 10 * u, i++)
                c.drawLine(tx, r.bottom, tx, r.bottom - (i % 5 == 4 ? 9 : 5) * u, p);
            i = 1;
            for (float ty = r.top + 20 * u; ty < r.bottom - 16 * u; ty += 10 * u, i++)
                c.drawLine(r.left, ty, r.left + (i % 5 == 4 ? 9 : 5) * u, ty, p);
            p = fill(k, CHALK);
            arrow(c, r.left, y, a, 0, p);
            arrow(c, r.right, y, -a, 0, p);
            arrow(c, x, r.top, 0, a, p);
            arrow(c, x, r.bottom, 0, -a, p);
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit, q = 5 * u;
            if (state == ON) {
                c.drawRoundRect(r, q, q, fill(k, 0xFFE9F3FF));
                c.save();
                c.clipRect(r);
                tile(c, this, r, 60, k);
                c.restore();
                c.drawRoundRect(grow(r, -5 * u), q, q, line(k, 0xFF12457D, 1.6f * u));
                return;
            }
            c.drawRoundRect(r, q, q, fill(k, state == PRESSED ? 0xE0082548 : 0xC00D3666));
            c.save();
            c.clipRect(r);
            Paint p = line(k, 0x42DCEBFF, 1.3f * u);
            float edge = Math.min(24 * u, r.width() * 0.12f);
            for (float x = r.left - r.height(); x < r.right; x += 7 * u)
                if (x < r.left + edge - r.height() * 0.5f || x > r.right - edge - r.height() * 0.5f)
                    c.drawLine(x, r.bottom, x + r.height(), r.top, p);
            c.restore();
            c.drawRoundRect(r, q, q, line(k, state == FOCUSED ? 0xFFFFFFFF : CHALK, (state == FOCUSED ? 5 : 2) * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit, in = radius * 0.9f, reach = radius * 1.16f;
            Paint p = line(k, alpha(CHALK, 0xA0), 1.4f * u);
            c.drawLine(x - reach, y, x + reach, y, p);
            c.drawLine(x, y - reach, x, y + reach, p);
            c.drawCircle(x, y, in, fill(k, on ? 0xFFE9F3FF : 0xFF0F3A6C));
            c.drawCircle(x, y, in, line(k, CHALK, 2.4f * u));
            if (on) c.drawCircle(x, y, in - 5 * u, line(k, 0xFF12457D, 1.6f * u));
            else {
                p = line(k, alpha(CHALK, 0x80), 1.3f * u);
                for (int i = 0; i < 16; i++) c.drawArc(x - in + 6 * u, y - in + 6 * u, x + in - 6 * u, y + in - 6 * u,
                        i * 22.5f, 13, false, p);
            }
        }

        @Override public int onButton(int state, Theme t) { return state == ON ? 0xFF0B3463 : t.text; }

        /** A full-circle protractor with a drawn sweep. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = part(fraction), out = radius * 1.06f;
            Paint p = line(k, alpha(CHALK, 0x90), 1.3f * u);
            c.drawCircle(x, y, out, p);
            c.drawCircle(x, y, out - 17 * u, p);
            p = line(k, t.accent, 11 * u);
            p.setAlpha(0x66);
            float mid = out - 8.5f * u;
            RectF box = new RectF(x - mid, y - mid, x + mid, y + mid);
            if (f > 0) c.drawArc(box, -90, 360 * f, false, p);
            for (int i = 0; i < 72; i++) {
                double a = Math.toRadians(-90 + i * 5);
                boolean lit = i <= f * 72;
                float in = out - (i % 6 == 0 ? 17 : 9) * u, cos = (float) Math.cos(a), sin = (float) Math.sin(a);
                p = line(k, lit ? 0xFFFFFFFF : alpha(CHALK, 0x90), (lit ? 2.4f : 1.2f) * u);
                c.drawLine(x + cos * in, y + sin * in, x + cos * out, y + sin * out, p);
            }
            double a = Math.toRadians(-90 + 360 * f);
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            p = line(k, 0xFFFFE08A, 3 * u);
            c.drawLine(x + cos * (out - 22 * u), y + sin * (out - 22 * u), x + cos * (out + 8 * u), y + sin * (out + 8 * u), p);
            c.drawCircle(x + cos * (out + 8 * u), y + sin * (out + 8 * u), 4 * u, fill(k, 0xFFFFE08A));
        }
    }

    // ---------------------------------------------------------------- printed comic

    private static final class Comic extends Skin {
        private static final int INK = 0xFF191320, CYAN = 0xFF12A5DD, RED = 0xFFEE2B6C, YELLOW = 0xFFFFD629;

        Comic() {
            photo = "bg_halftone";
            texture = "tx_comic_paper";
            textureTile = 460;
            titleFont = "bangers";
            titleScale = 1.06f;
            bodyFont = "comic_neue_bold";
            bodyBoldFont = "bangers";
            wordmark = "HALO!";
            upperTitles = true;
            crest = "em_comic_star";
            side = "em_comic_burst";
            tintEmblems = false;
            shape = Shape.LEAF;
            finish = Finish.PAPER;
            gauge = Gauge.DOTS;
        }

        /** A hand-inked box: no side is quite straight. */
        private static Path box(RectF r, float lean) {
            Path o = new Path();
            o.moveTo(r.left, r.top + lean);
            o.lineTo(r.right - lean * 0.4f, r.top - lean * 0.3f);
            o.lineTo(r.right + lean * 0.3f, r.bottom - lean * 0.6f);
            o.lineTo(r.left + lean * 0.7f, r.bottom + lean * 0.3f);
            o.close();
            return o;
        }

        private static Path burst(float x, float y, float radius, int points, float deep, float turn) {
            Path o = new Path();
            for (int i = 0; i < points * 2; i++) {
                double a = Math.toRadians(turn + 180f * i / points);
                float d = radius * (i % 2 == 0 ? 1 + 0.10f * (float) Math.sin(i * 2.3) : deep);
                float px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
                if (i == 0) o.moveTo(px, py); else o.lineTo(px, py);
            }
            o.close();
            return o;
        }

        private static Paint ink(Kit k, float width) {
            Paint p = line(k, INK, width);
            p.setStrokeJoin(Paint.Join.ROUND);
            return p;
        }

        /** Dots that swell toward the lower right corner. */
        private static void dots(Canvas c, RectF r, float reach, float pitch, int color, Kit k) {
            Paint p = fill(k, color);
            int row = 0;
            for (float y = r.bottom; y > r.bottom - reach; y -= pitch * 0.5f, row++)
                for (float x = r.right - (row % 2) * pitch * 0.5f; x > r.right - reach * 1.5f; x -= pitch) {
                    float f = 1 - (r.right - x) / (reach * 1.5f) - (r.bottom - y) / reach;
                    if (f > 0.04f) c.drawCircle(x, y, pitch * 0.48f * (float) Math.sqrt(f), p);
                }
        }

        @Override public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = box(r, 4 * u);
            c.save();
            c.translate(8 * u, 8 * u);
            c.drawPath(o, fill(k, INK));
            c.restore();
            c.drawPath(o, down(k, r, t.cardTop, t.cardBottom));
            c.save();
            c.clipPath(o);
            tile(c, this, r, 255, k);
            float reach = Math.min(r.height() * 0.5f, 150 * u);
            dots(c, r, reach, 13 * u, 0x6612A5DD, k);
            // The colour plates slipped a little against the ink.
            c.save();
            c.translate(5 * u, 4 * u);
            c.drawPath(o, line(k, CYAN, 7 * u));
            c.translate(-10 * u, -8 * u);
            c.drawPath(o, line(k, RED, 7 * u));
            c.restore();
            if (state == PRESSED) c.drawColor(0x26191320);
            c.restore();
            c.drawPath(o, ink(k, (state == FOCUSED ? 9 : 5) * u));
            if (state == FOCUSED) c.drawPath(o, line(k, YELLOW, 3.5f * u));
        }

        @Override public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
            float u = k.unit;
            Path o = box(r, 3 * u);
            float d = state == PRESSED ? 1 * u : 5 * u;
            c.save();
            c.translate(d, d);
            c.drawPath(o, fill(k, INK));
            c.restore();
            c.drawPath(o, fill(k, state == ON ? 0xFF000000 | t.accent : state == PRESSED ? 0xFFF2BE10 : YELLOW));
            c.save();
            c.clipPath(o);
            dots(c, r, r.height() * 0.8f, 8 * u, state == ON ? 0x55191320 : 0x70FF8A1F, k);
            c.restore();
            c.drawPath(o, ink(k, (state == FOCUSED ? 7 : 4) * u));
            if (state == FOCUSED) c.drawPath(o, line(k, 0xFFFFFFFF, 2.5f * u));
        }

        @Override public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
            float u = k.unit;
            if (on) {
                c.drawPath(burst(x + 5 * u, y + 5 * u, radius * 1.10f, 14, 0.82f, 8), fill(k, INK));
                Path o = burst(x, y, radius * 1.10f, 14, 0.82f, 8);
                c.drawPath(o, fill(k, YELLOW));
                c.drawPath(o, ink(k, 4 * u));
                c.drawCircle(x, y, radius * 0.76f, fill(k, 0xFF000000 | t.accent));
                c.drawCircle(x, y, radius * 0.76f, ink(k, 3 * u));
                return;
            }
            float q = radius * 0.94f;
            c.drawCircle(x + 4 * u, y + 5 * u, q, fill(k, INK));
            c.drawCircle(x, y, q, fill(k, 0xFFFFFDF6));
            c.save();
            Path o = new Path();
            o.addCircle(x, y, q, Path.Direction.CW);
            c.clipPath(o);
            dots(c, new RectF(x - q, y - q, x + q, y + q), q * 1.5f, 10 * u, 0xB012A5DD, k);
            c.restore();
            c.drawCircle(x, y, q, ink(k, 4 * u));
        }

        /** A fat inked ring; the colour inside it is printed a touch off. */
        @Override public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
            float u = k.unit, f = part(fraction), wide = 17 * u, mid = radius * 0.93f;
            RectF box = new RectF(x - mid, y - mid, x + mid, y + mid);
            c.drawCircle(x + 4 * u, y + 5 * u, mid, line(k, INK, wide + 6 * u));
            c.drawCircle(x, y, mid, line(k, INK, wide + 7 * u));
            c.drawCircle(x, y, mid, line(k, 0xFFFFFDF6, wide));
            Paint p = fill(k, CYAN);
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48;
                float d = mid + (i % 2 == 0 ? 4 : -4) * u;
                c.drawCircle(x + (float) Math.cos(a) * d, y + (float) Math.sin(a) * d, 2.6f * u, p);
            }
            if (f > 0) {
                c.save();
                c.translate(1.5f * u, 2 * u);
                c.drawArc(box, -90, 360 * f, false, line(k, YELLOW, wide));
                c.restore();
                c.drawArc(box, -90, 360 * f, false, line(k, 0xFF000000 | t.accent, wide - 4 * u));
                p = ink(k, 4 * u);
                for (int i = 0; i < 2; i++) {
                    double a = Math.toRadians(-90 + 360 * f * i);
                    float cos = (float) Math.cos(a), sin = (float) Math.sin(a), h = wide / 2 + 2 * u;
                    c.drawLine(x + cos * (mid - h), y + sin * (mid - h), x + cos * (mid + h), y + sin * (mid + h), p);
                }
            }
        }
    }
}
