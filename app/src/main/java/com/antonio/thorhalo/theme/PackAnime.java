package com.antonio.thorhalo.theme;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Anime-styled moods: palettes and abstract geometry only. */
final class PackAnime {
    static List<Theme> themes() {
        return Arrays.asList(
                new Theme("bleach", "Bleach", false, 0xFF0A0A0A, 0xFF5A3418, 0xFFFFFFFF, 0xFFD0CCC8,
                        0xFFFF8A1F, 0xB8262626, 0xD00C0C0C, 0x99FFFFFF, 0xFFFF7468, PackAnime::slashes),
                new Theme("toradora", "Toradora", true, 0xFFFBEBD5, 0xFFFFB39A, 0xFF3D2216, 0xFF694432,
                        0xFFA83420, 0xC8FFF9EE, 0xD8FCE6D2, 0xB3B8624A, 0xFF9C1420, PackAnime::stripes),
                new Theme("rezero", "Re:Zero", false, 0xFF0C0E2A, 0xFF4B3A8C, 0xFFF2F0FA, 0xFFC5C4DC,
                        0xFFC3A6FF, 0xB82A2856, 0xD0101232, 0x99D5D8EA, 0xFFFFA6BA, PackAnime::clocks),
                new Theme("sakura", "Sakura", true, 0xFFFDEEF2, 0xFFFFC2D4, 0xFF3A1E2C, 0xFF6B4456,
                        0xFFA8275A, 0xC8FFFAFB, 0xD8FBE3EA, 0xB3C9708F, 0xFF9B1030, PackAnime::petals),
                new Theme("mecha", "Mecha", false, 0xFF0D1218, 0xFF2C4A5E, 0xFFEAF2F6, 0xFFB4C3CC,
                        0xFF4FE3D0, 0xB8223040, 0xD00B1219, 0x998FB8CC, 0xFFFFA45C, PackAnime::panels),
                new Theme("shonen", "Shonen", false, 0xFF140B1E, 0xFF8A2A1C, 0xFFFFF8E8, 0xFFE0CFC4,
                        0xFFFFD23A, 0xB8361C34, 0xD0140A18, 0x99FFC860, 0xFFFF8A80, PackAnime::burst));
    }

    private static void reset(Paint p) {
        p.reset();
        p.setAntiAlias(true);
    }

    private static void stroke(Paint p, int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(width);
    }

    private static void fill(Paint p, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    /** Tapered ink strokes sweeping in from two corners, with flecks. */
    private static void slashes(Canvas c, float w, float h, Paint p) {
        reset(p);
        Random r = new Random(11);
        Path path = new Path();
        for (int i = 0; i < 6; i++) {
            boolean top = i < 3;
            float x0 = top ? w * (0.55f + 0.08f * i) : w * (-0.08f + 0.06f * i);
            float y0 = top ? -h * 0.04f : h * (0.80f + 0.07f * (i - 3));
            float x1 = x0 + w * (0.38f + 0.12f * r.nextFloat());
            float y1 = y0 + (top ? h * 0.30f : -h * 0.12f);
            float thick = h * (0.012f + 0.022f * r.nextFloat());
            path.reset();
            path.moveTo(x0, y0);
            path.quadTo((x0 + x1) / 2, (y0 + y1) / 2 - thick, x1, y1);
            path.quadTo((x0 + x1) / 2, (y0 + y1) / 2 + thick, x0, y0);
            fill(p, i % 3 == 1 ? 0x66FF7A10 : 0x30FFFFFF);
            c.drawPath(path, p);
            // dry-brush hairs
            for (int j = 0; j < 7; j++) {
                float off = (r.nextFloat() - 0.5f) * thick * 2.4f;
                float end = 0.6f + 0.4f * r.nextFloat();
                stroke(p, 0x26FFFFFF, Math.max(1f, h * 0.0015f));
                c.drawLine(x0 + (x1 - x0) * 0.15f, y0 + (y1 - y0) * 0.15f + off,
                        x0 + (x1 - x0) * end, y0 + (y1 - y0) * end + off, p);
            }
        }
        for (int i = 0; i < 70; i++) {
            float x = w * r.nextFloat();
            float y = r.nextBoolean() ? h * 0.18f * r.nextFloat() : h * (1 - 0.18f * r.nextFloat());
            fill(p, i % 4 == 0 ? 0x80FF8A1F : 0x40FFFFFF);
            c.drawCircle(x, y, h * (0.001f + 0.004f * r.nextFloat()), p);
        }
        reset(p);
    }

    /** Soft woven stripes, stronger along the left and bottom. */
    private static void stripes(Canvas c, float w, float h, Paint p) {
        reset(p);
        float step = w / 16f;
        for (int i = 0; i < 16; i++) {
            fill(p, i % 2 == 0 ? 0x16E0644A : 0x0C7A4A30);
            c.drawRect(i * step, 0, i * step + step * (i % 2 == 0 ? 0.45f : 0.18f), h, p);
        }
        float[] at = {0.04f, 0.10f, 0.86f, 0.91f, 0.96f};
        for (int i = 0; i < at.length; i++) {
            fill(p, i % 2 == 0 ? 0x38E0644A : 0x246B3F28);
            c.drawRect(0, h * at[i], w, h * (at[i] + (i % 2 == 0 ? 0.028f : 0.008f)), p);
        }
        stroke(p, 0x507A4A30, Math.max(1f, h * 0.002f));
        for (float x = 0; x < w; x += h * 0.028f) {
            c.drawLine(x, h * 0.965f, x + h * 0.012f, h * 0.965f, p);
        }
        reset(p);
    }

    /** Falling snow and concentric dial rings in opposite corners. */
    private static void clocks(Canvas c, float w, float h, Paint p) {
        reset(p);
        dial(c, p, w * 0.90f, h * 0.14f, h * 0.34f);
        dial(c, p, w * 0.06f, h * 0.94f, h * 0.24f);
        Random r = new Random(23);
        for (int i = 0; i < 150; i++) {
            float x = w * r.nextFloat(), y = h * r.nextFloat();
            fill(p, ((0x20 + r.nextInt(0x40)) << 24) | 0xE4E8FF);
            c.drawCircle(x, y, h * (0.001f + 0.0035f * r.nextFloat()), p);
        }
        for (int i = 0; i < 14; i++) {
            float x = w * r.nextFloat();
            float y = i % 2 == 0 ? h * 0.2f * r.nextFloat() : h * (1 - 0.2f * r.nextFloat());
            float s = h * (0.006f + 0.01f * r.nextFloat());
            stroke(p, 0x55E4E8FF, Math.max(1f, h * 0.0015f));
            for (int k = 0; k < 3; k++) {
                double a = Math.PI * k / 3;
                float dx = (float) Math.cos(a) * s, dy = (float) Math.sin(a) * s;
                c.drawLine(x - dx, y - dy, x + dx, y + dy, p);
            }
        }
        reset(p);
    }

    private static void dial(Canvas c, Paint p, float x, float y, float rad) {
        stroke(p, 0x40C9CDE8, Math.max(1f, rad * 0.006f));
        c.drawCircle(x, y, rad, p);
        c.drawCircle(x, y, rad * 0.93f, p);
        c.drawCircle(x, y, rad * 0.60f, p);
        stroke(p, 0x30B69CFF, Math.max(1f, rad * 0.02f));
        c.drawArc(new RectF(x - rad * 0.76f, y - rad * 0.76f, x + rad * 0.76f, y + rad * 0.76f),
                20, 250, false, p);
        stroke(p, 0x55DDE0F2, Math.max(1f, rad * 0.008f));
        for (int i = 0; i < 60; i++) {
            double a = Math.PI * 2 * i / 60;
            float in = i % 5 == 0 ? 0.84f : 0.89f;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            c.drawLine(x + cos * rad * in, y + sin * rad * in, x + cos * rad * 0.93f, y + sin * rad * 0.93f, p);
        }
    }

    /** Drifting petals, densest toward the edges. */
    private static void petals(Canvas c, float w, float h, Paint p) {
        reset(p);
        Random r = new Random(37);
        Path petal = new Path();
        for (int i = 0; i < 80; i++) {
            float x = w * r.nextFloat(), y = h * r.nextFloat();
            boolean middle = Math.abs(x / w - 0.5f) < 0.3f && Math.abs(y / h - 0.5f) < 0.3f;
            float s = h * (0.010f + 0.022f * r.nextFloat());
            petal.reset();
            petal.moveTo(0, s);
            petal.cubicTo(-s, s * 0.3f, -s * 0.8f, -s, -s * 0.2f, -s * 0.8f);
            petal.lineTo(0, -s * 0.55f);
            petal.lineTo(s * 0.2f, -s * 0.8f);
            petal.cubicTo(s * 0.8f, -s, s, s * 0.3f, 0, s);
            petal.close();
            c.save();
            c.translate(x, y);
            c.rotate(r.nextFloat() * 360);
            fill(p, middle ? 0x24E0608C : 0x60E0608C);
            c.drawPath(petal, p);
            c.restore();
        }
        reset(p);
    }

    /** Armour plating seams, rivets and hazard ticks. */
    private static void panels(Canvas c, float w, float h, Paint p) {
        reset(p);
        float line = Math.max(1f, h * 0.002f);
        Path seam = new Path();
        float[][] seams = {
                {0, .16f, .22f, .16f, .28f, .04f, .62f, .04f},
                {1, .24f, .84f, .24f, .76f, .09f, .68f, .09f},
                {0, .78f, .12f, .78f, .20f, .92f, .48f, .92f},
                {1, .70f, .90f, .70f, .80f, .94f, .56f, .94f}};
        for (float[] s : seams) {
            seam.reset();
            seam.moveTo(s[0] * w, s[1] * h);
            for (int i = 2; i < s.length; i += 2) seam.lineTo(s[i] * w, s[i + 1] * h);
            stroke(p, 0x558FB8CC, line * 1.5f);
            c.drawPath(seam, p);
            for (int i = 2; i < s.length; i += 2) {
                fill(p, 0x80A8CCDD);
                c.drawCircle(s[i] * w, s[i + 1] * h, h * 0.005f, p);
            }
        }
        stroke(p, 0x0D8FB8CC, line);
        for (float x = w / 12; x < w; x += w / 12) c.drawLine(x, 0, x, h, p);
        for (float y = h / 10; y < h; y += h / 10) c.drawLine(0, y, w, y, p);
        stroke(p, 0x504FE3D0, h * 0.007f);
        for (int i = 0; i < 9; i++) {
            float x = w * 0.74f + i * h * 0.022f;
            c.drawLine(x, h * 0.035f, x + h * 0.018f, h * 0.015f, p);
            c.drawLine(w - x, h * 0.985f, w - x + h * 0.018f, h * 0.965f, p);
        }
        reset(p);
    }

    /** Speed lines rushing out from the centre, leaving the middle clear. */
    private static void burst(Canvas c, float w, float h, Paint p) {
        reset(p);
        Random r = new Random(53);
        Path ray = new Path();
        float cx = w / 2, cy = h / 2, far = (float) Math.hypot(cx, cy) * 1.05f;
        for (int i = 0; i < 90; i++) {
            double a = Math.PI * 2 * (i + r.nextFloat()) / 90;
            double half = 0.003 + 0.009 * r.nextFloat();
            float in = far * (0.58f + 0.25f * r.nextFloat());
            ray.reset();
            ray.moveTo(cx + (float) Math.cos(a) * in, cy + (float) Math.sin(a) * in);
            ray.lineTo(cx + (float) Math.cos(a - half) * far, cy + (float) Math.sin(a - half) * far);
            ray.lineTo(cx + (float) Math.cos(a + half) * far, cy + (float) Math.sin(a + half) * far);
            ray.close();
            fill(p, i % 3 == 0 ? 0x55FFC83C : 0x30FF7A50);
            c.drawPath(ray, p);
        }
        reset(p);
    }
}
