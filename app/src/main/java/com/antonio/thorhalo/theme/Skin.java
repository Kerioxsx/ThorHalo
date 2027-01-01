package com.antonio.thorhalo.theme;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Everything about a theme that is not a colour: photo, panel material, shapes, gauges, emblems and fonts.
 * The fields cover most themes; override a draw method when a theme needs something of its own.
 * All sizes are pixels; multiply design units by kit.unit. Always leave the canvas as it was.
 */
public class Skin {
    public enum Shape { ROUND, SQUARE, CUT, NOTCH, LEAF }
    public enum Finish { GLASS, GLOSS, METAL, PAPER, FLAT, NEON, BEVEL }
    public enum Gauge { RING, SEGMENTS, DIAL, BAR, DOTS, BLOCKS }

    public static final int NORMAL = 0, PRESSED = 1, FOCUSED = 2, ON = 3;

    /** Background photo (res/drawable-nodpi), and a colour laid over it so writing stays readable. */
    public String photo;
    public int veil;
    /** Material inside panels: a picture name, tile width in design units (0 = stretch to cover), strength 0-255. */
    public String texture;
    public float textureTile;
    public int textureAlpha = 90;
    /** res/font names. Body text must stay easy to read at 20 px. */
    public String titleFont, bodyFont, bodyBoldFont;
    /** Multiplies title and body sizes, since fonts differ in apparent size. */
    public float titleScale = 1, bodyScale = 1;
    public boolean upperTitles;
    /** The word in the dashboard's top bar. */
    public String wordmark = "Halo";
    /** crest sits above the active tab; side flanks the logo and active tab (drawn for the left, mirrored right). */
    public String crest, side;
    /** False keeps an emblem's own colours. */
    public boolean tintEmblems = true;
    public Shape shape = Shape.ROUND;
    public Finish finish = Finish.GLASS;
    public Gauge gauge = Gauge.RING;
    /** 1 keeps the layout's own corner radius. */
    public float corner = 1, stroke = 2;

    // ---------------------------------------------------------------- drawing

    public void backdrop(Canvas c, float w, float h, Kit k, Theme t) {
        c.drawColor(t.ink);
        boolean pictured = k.cover(c, photo, new RectF(0, 0, w, h), 255);
        if (pictured && veil != 0) c.drawColor(veil);
        if (!pictured) {
            Paint p = k.clean();
            p.setShader(new RadialGradient(w * 0.82f, h * 0.2f, Math.max(w, h) * 0.6f,
                    (t.glow & 0xFFFFFF) | 0x50000000, t.glow & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            if (t.art != null) t.art.draw(c, w, h, k.clean());
        }
    }

    /** A card. {@code radius} is the layout's preferred corner radius in pixels. */
    public void panel(Canvas c, RectF r, float radius, int state, Kit k, Theme t) {
        body(c, r, radius * corner, state, k, t, t.cardTop, t.cardBottom, true);
    }

    /** A labelled button, tab or chip. The caller writes the label in {@link #onButton}. */
    public void button(Canvas c, RectF r, int state, Kit k, Theme t) {
        float radius = r.height() / 2 * corner;
        if (state == ON) body(c, r, radius, state, k, t, 0xFF000000 | t.accent, mix(t.accent, 0, 0.18f), false);
        else body(c, r, radius, state, k, t, over(t.cardTop, 0x26000000 | t.text & 0xFFFFFF), t.cardBottom, false);
    }

    /** The round holder behind an icon; {@code on} means active. */
    public void orb(Canvas c, float x, float y, float radius, boolean on, Kit k, Theme t) {
        RectF r = new RectF(x - radius, y - radius, x + radius, y + radius);
        if (on) {
            Paint p = k.clean();
            p.setShader(new RadialGradient(x, y, radius * 1.45f, (t.accent & 0xFFFFFF) | 0x99000000,
                    t.accent & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius * 1.45f, p);
        }
        button(c, r, on ? ON : NORMAL, k, t);
    }

    /** A dial around the centre; the caller writes the value inside. fraction is 0..1. */
    public void gauge(Canvas c, float x, float y, float radius, float fraction, Kit k, Theme t) {
        float f = Float.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction)), w = 7 * k.unit;
        int off = (t.text & 0xFFFFFF) | 0x30000000, on = 0xFF000000 | t.accent;
        Paint p = k.clean();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        RectF box = new RectF(x - radius, y - radius, x + radius, y + radius);
        switch (gauge) {
            case SEGMENTS:
                p.setStrokeWidth(w * 1.5f);
                for (int i = 0; i < 24; i++) {
                    p.setColor(i < Math.round(f * 24) ? on : off);
                    c.drawArc(box, -90 + i * 15 + 2, 11, false, p);
                }
                break;
            case DIAL:
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(off);
                c.drawArc(box, 135, 270, false, p);
                p.setColor(on);
                if (f > 0) c.drawArc(box, 135, 270 * f, false, p);
                double a = Math.toRadians(135 + 270 * f);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x + (float) Math.cos(a) * radius, y + (float) Math.sin(a) * radius, w * 1.1f, p);
                break;
            case DOTS:
                p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 20; i++) {
                    double d = Math.toRadians(-90 + i * 18);
                    boolean lit = i < Math.round(f * 20);
                    p.setColor(lit ? on : off);
                    c.drawCircle(x + (float) Math.cos(d) * radius, y + (float) Math.sin(d) * radius,
                            w * (lit ? 0.85f : 0.55f), p);
                }
                break;
            case BAR:
            case BLOCKS: {
                float top = y + radius * 0.72f, tall = w * 2, left = x - radius, wide = radius * 2;
                p.setStyle(Paint.Style.FILL);
                int parts = gauge == Gauge.BAR ? 1 : 10;
                float gap = parts == 1 ? 0 : 3 * k.unit, one = (wide - gap * (parts - 1)) / parts;
                for (int i = 0; i < parts; i++) {
                    float l = left + i * (one + gap);
                    p.setColor(off);
                    c.drawRect(l, top, l + one, top + tall, p);
                    p.setColor(on);
                    float lit = parts == 1 ? f : i < Math.round(f * parts) ? 1 : 0;
                    c.drawRect(l, top, l + one * lit, top + tall, p);
                }
                break;
            }
            default:
                p.setColor(off);
                c.drawCircle(x, y, radius, p);
                p.setColor(on);
                p.setStrokeCap(Paint.Cap.ROUND);
                if (f > 0) c.drawArc(box, -90, 360 * f, false, p);
        }
    }

    /** One flanking emblem, {@code width} wide and centred on x, y. right mirrors it. */
    public void side(Canvas c, float x, float y, float width, boolean right, int alpha, Kit k, Theme t) {
        k.emblem(c, side, x, y, width, right, tintEmblems ? t.accent : 0, alpha);
    }

    public void crest(Canvas c, float x, float y, float width, int alpha, Kit k, Theme t) {
        k.emblem(c, crest, x, y, width, false, tintEmblems ? t.accent : 0, alpha);
    }

    /** Writing colour on a button in the given state. */
    public int onButton(int state, Theme t) { return state == ON ? on(t.accent) : t.text; }

    public Typeface title(Kit k) { return k.font(titleFont, Typeface.SERIF); }

    public Typeface body(Kit k) { return k.font(bodyFont, Typeface.SERIF); }

    public Typeface bold(Kit k) {
        return bodyBoldFont != null ? k.font(bodyBoldFont, Typeface.DEFAULT_BOLD)
                : Typeface.create(body(k), Typeface.BOLD);
    }

    // ---------------------------------------------------------------- helpers for skins

    /** The outline of a box in this skin's shape. */
    public Path outline(RectF r, float radius) {
        Path o = new Path();
        float q = Math.min(radius, Math.min(r.width(), r.height()) / 2);
        switch (shape) {
            case SQUARE:
                o.addRect(r, Path.Direction.CW);
                break;
            case CUT:
                q *= 0.7f;
                o.moveTo(r.left + q, r.top);
                o.lineTo(r.right, r.top);
                o.lineTo(r.right, r.bottom - q);
                o.lineTo(r.right - q, r.bottom);
                o.lineTo(r.left, r.bottom);
                o.lineTo(r.left, r.top + q);
                o.close();
                break;
            case NOTCH:
                q *= 0.35f;
                o.moveTo(r.left + q, r.top);
                o.lineTo(r.right - q, r.top);
                o.lineTo(r.right - q, r.top + q);
                o.lineTo(r.right, r.top + q);
                o.lineTo(r.right, r.bottom - q);
                o.lineTo(r.right - q, r.bottom - q);
                o.lineTo(r.right - q, r.bottom);
                o.lineTo(r.left + q, r.bottom);
                o.lineTo(r.left + q, r.bottom - q);
                o.lineTo(r.left, r.bottom - q);
                o.lineTo(r.left, r.top + q);
                o.lineTo(r.left + q, r.top + q);
                o.close();
                break;
            case LEAF:
                o.addRoundRect(r, new float[]{q, q, q / 5, q / 5, q, q, q / 5, q / 5}, Path.Direction.CW);
                break;
            default:
                o.addRoundRect(r, q, q, Path.Direction.CW);
        }
        return o;
    }

    private void body(Canvas c, RectF r, float radius, int state, Kit k, Theme t, int top, int bottom, boolean card) {
        Path o = outline(r, radius);
        float u = k.unit;
        Paint p = k.clean();
        int glow = finish == Finish.NEON ? (t.accent & 0xFFFFFF) | 0xAA000000 : 0x55000000;
        if (finish != Finish.FLAT && card) p.setShadowLayer((finish == Finish.NEON ? 18 : 14) * u, 0,
                finish == Finish.NEON ? 0 : 5 * u, glow);
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, top, bottom, Shader.TileMode.CLAMP));
        c.drawPath(o, p);
        c.save();
        c.clipPath(o);
        if (texture != null && state != ON) {
            if (textureTile > 0) {
                Shader s = k.tiles(texture, textureTile * u, true, r.left, r.top);
                if (s != null) {
                    p = k.clean();
                    p.setShader(s);
                    p.setAlpha(textureAlpha);
                    c.drawRect(r, p);
                }
            } else k.cover(c, texture, r, textureAlpha);
        }
        p = k.clean();
        if (finish == Finish.GLOSS) {
            p.setShader(new LinearGradient(0, r.top, 0, r.centerY(), 0xB0FFFFFF, 0x22FFFFFF, Shader.TileMode.CLAMP));
            float q = Math.min(radius, r.height() / 2);
            c.drawRoundRect(r.left + 4 * u, r.top + 3 * u, r.right - 4 * u,
                    r.top + Math.min(r.height() * 0.48f, 70 * u), q, q, p);
        } else if (finish == Finish.METAL) {
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0x66FFFFFF, 0x00FFFFFF, 0x30000000, 0x40FFFFFF, 0x00FFFFFF},
                    new float[]{0, 0.25f, 0.5f, 0.7f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
        } else if (finish == Finish.GLASS) {
            p.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * 0.4f, r.bottom,
                    0x30FFFFFF, 0x04FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
        }
        if (finish == Finish.BEVEL) {
            float b = 5 * u;
            p.setColor(state == PRESSED ? 0x70000000 : 0x70FFFFFF);
            c.drawRect(r.left, r.top, r.right, r.top + b, p);
            c.drawRect(r.left, r.top, r.left + b, r.bottom, p);
            p.setColor(state == PRESSED ? 0x70FFFFFF : 0x70000000);
            c.drawRect(r.left, r.bottom - b, r.right, r.bottom, p);
            c.drawRect(r.right - b, r.top, r.right, r.bottom, p);
        }
        if (state == PRESSED) c.drawColor(0x33000000);
        c.restore();
        p = k.clean();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth((state == FOCUSED ? stroke + 3 : stroke) * u);
        if (state == FOCUSED) p.setColor(t.text);
        else if (finish == Finish.METAL) p.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                new int[]{0xFFFFFFFF, 0xFF6A6F78, 0xFFE8ECF2}, null, Shader.TileMode.CLAMP));
        else p.setColor(t.edge);
        if (stroke > 0 || state == FOCUSED) c.drawPath(o, p);
    }

    /** Near-black or white, whichever reads on the fill. */
    public static int on(int fill) {
        return android.graphics.Color.luminance(0xFF000000 | fill) > 0.18f ? 0xFF0B0B0D : 0xFFFFFFFF;
    }

    public static int mix(int a, int b, float f) {
        int out = 0xFF000000;
        for (int s = 0; s <= 16; s += 8) {
            int x = (a >> s) & 255, y = (b >> s) & 255;
            out |= Math.round(x + (y - x) * f) << s;
        }
        return out;
    }

    private static int over(int base, int tint) {
        return (mix(base, tint, (tint >>> 24) / 255f) & 0xFFFFFF) | Math.max(base >>> 24, 0x50) << 24;
    }
}
