package com.antonio.thorhalo.theme;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Retro and digital moods. All art is original, seeded, and kept quiet in the middle. */
final class PackRetro {
    static List<Theme> themes() {
        List<Theme> t = new ArrayList<>();
        t.add(new Theme("vaporwave", "Vaporwave", false, 0xFF1B1035, 0xFF7A4FB5, 0xFFFFF4FF, 0xFFD9C8F0,
                0xFF7DF9FF, 0xD02A1A4A, 0xE0160C2C, 0xB3FF9AD5, 0xFFFFB3A1, PackRetro::vaporwave));
        t.add(new Theme("synthwave", "Synthwave", false, 0xFF0D0620, 0xFF6A1B6E, 0xFFFDF0FF, 0xFFD2B8E6,
                0xFFFF6EC7, 0xD01C0C38, 0xE40C0520, 0xB3FF4FB8, 0xFFFFC15E, PackRetro::synthwave));
        t.add(new Theme("cyberpunk", "Cyberpunk", false, 0xFF0A0C12, 0xFF1F4A5C, 0xFFF4F7E8, 0xFFB9C6C9,
                0xFFFCEE3A, 0xD0141A26, 0xE4090C13, 0xB300E5FF, 0xFFFF6B7D, PackRetro::cyberpunk));
        t.add(new Theme("terminal", "Terminal", false, 0xFF020703, 0xFF0F3A1A, 0xFFC8FFD0, 0xFF8FD69B,
                0xFF3CFF6B, 0xD007160A, 0xE4020A04, 0x993CFF6B, 0xFFFFB86B, PackRetro::terminal));
        t.add(new Theme("pixel", "Pixel", false, 0xFF141A3A, 0xFF3B4C8C, 0xFFFFFBEA, 0xFFC9CDE8,
                0xFFFFCD45, 0xD81F2752, 0xE8101532, 0xCCFFFBEA, 0xFFFF9C8F, PackRetro::pixel));
        t.add(new Theme("pocket", "Pocket", false, 0xFF0F2A14, 0xFF4E7A32, 0xFFE3F4B4, 0xFFB8D27A,
                0xFFC6E45A, 0xD81B3D1F, 0xE80C220F, 0xB39BBC3A, 0xFFFFD08A, PackRetro::pocket));
        t.add(new Theme("ambercrt", "Amber CRT", false, 0xFF0E0802, 0xFF4A2A05, 0xFFFFD58A, 0xFFDDAA62,
                0xFFFFB000, 0xD01C1004, 0xE40B0601, 0x99FFB000, 0xFFFF8A65, PackRetro::amber));
        t.add(new Theme("blueprint", "Blueprint", false, 0xFF0E3A6B, 0xFF2C69A8, 0xFFF2F8FF, 0xFFC7DBF2,
                0xFF9FE3FF, 0xD0123F72, 0xE00A2C54, 0xB3DCEBFF, 0xFFFFD0A8, PackRetro::blueprint));
        t.add(new Theme("halftone", "Comic Halftone", false, 0xFF17132B, 0xFF44306B, 0xFFFFFDF5, 0xFFD5CFEA,
                0xFFFFD23F, 0xD8231C40, 0xE8110D24, 0xE6FFFDF5, 0xFFFF9A8B, PackRetro::halftone));
        t.add(new Theme("newsprint", "Newsprint", true, 0xFFE9E4D6, 0xFFFFFCF2, 0xFF181612, 0xFF4A453B,
                0xFF8E1F14, 0xE6FBF8EF, 0xE6EFEADC, 0x99222018, 0xFF9B1C10, PackRetro::newsprint));
        t.add(new Theme("candy", "Candy", true, 0xFFFFE6F1, 0xFFD9F6FF, 0xFF3A1436, 0xFF6B3A63,
                0xFFB0155F, 0xE6FFFFFF, 0xE6FFEAF5, 0xCCE0559A, 0xFFA8141C, PackRetro::candy));
        return t;
    }

    private static void reset(Paint p) {
        p.reset();
        p.setAntiAlias(true);
    }

    private static void line(Canvas c, float x1, float y1, float x2, float y2, float width, int color, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static void rect(Canvas c, float x, float y, float rw, float rh, int color, Paint p) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRect(x, y, x + rw, y + rh, p);
    }

    /** Perspective floor from the horizon to the bottom edge. */
    private static void floor(Canvas c, float w, float h, float horizon, int color, Paint p) {
        float s = Math.min(w, h);
        for (int i = -12; i <= 12; i++)
            line(c, w / 2 + i * w * 0.025f, horizon, w / 2 + i * w * 0.16f, h, s * 0.002f, color, p);
        for (int i = 0; i <= 8; i++) {
            float f = i / 8f;
            float y = horizon + (h - horizon) * f * f;
            line(c, 0, y, w, y, s * 0.002f, color, p);
        }
    }

    /** A sun sliced by widening gaps. */
    private static void sun(Canvas c, float cx, float cy, float r, int top, int bottom, Paint p) {
        p.setShader(new LinearGradient(0, cy - r, 0, cy + r, top, bottom, Shader.TileMode.CLAMP));
        float y = cy - r;
        float band = r * 0.16f, gap = r * 0.012f;
        while (y < cy + r) {
            c.save();
            c.clipRect(cx - r, y, cx + r, y + band - gap);
            c.drawCircle(cx, cy, r, p);
            c.restore();
            y += band;
            gap *= 1.25f;
        }
        p.setShader(null);
    }

    private static void vaporwave(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(11);
        sun(c, w * 0.82f, h * 0.2f, s * 0.15f, 0x80FFD1A8, 0x80FF6FC4, p);
        floor(c, w, h, h * 0.76f, 0x457DF9FF, p);
        // Floating wireframe solids around the edges.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.003f);
        for (int i = 0; i < 7; i++) {
            float x = (i % 2 == 0 ? r.nextFloat() * 0.18f : 0.82f + r.nextFloat() * 0.18f) * w;
            float y = (0.08f + r.nextFloat() * 0.62f) * h;
            float a = s * (0.025f + r.nextFloat() * 0.035f);
            p.setColor(i % 2 == 0 ? 0x66FF9AD5 : 0x667DF9FF);
            Path tri = new Path();
            tri.moveTo(x, y - a);
            tri.lineTo(x + a, y + a * 0.7f);
            tri.lineTo(x - a, y + a * 0.7f);
            tri.close();
            c.drawPath(tri, p);
            c.drawLine(x, y - a, x + a * 0.15f, y + a * 0.2f, p);
            c.drawLine(x + a, y + a * 0.7f, x + a * 0.15f, y + a * 0.2f, p);
            c.drawLine(x - a, y + a * 0.7f, x + a * 0.15f, y + a * 0.2f, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private static void synthwave(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(22);
        float horizon = h * 0.72f;
        for (int i = 0; i < 120; i++) {
            p.setColor((40 + r.nextInt(110)) << 24 | 0xFFE6FF);
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.5f, s * (0.001f + r.nextFloat() * 0.0015f), p);
        }
        sun(c, w / 2, horizon - s * 0.06f, s * 0.2f, 0x55FFD35E, 0x55FF2E97, p);
        // Mountain ridges on both sides, leaving the sun clear.
        for (int side = 0; side < 2; side++) {
            Path m = new Path();
            float start = side == 0 ? 0 : w;
            float dir = side == 0 ? 1 : -1;
            m.moveTo(start, horizon);
            for (int i = 0; i <= 6; i++) {
                float peak = (i % 2 == 0 ? 0.13f : 0.05f) * (1 - i / 8f) + r.nextFloat() * 0.03f;
                m.lineTo(start + dir * w * 0.055f * i, horizon - h * peak);
            }
            m.lineTo(start + dir * w * 0.38f, horizon);
            m.close();
            p.setColor(0xFF1A0A35);
            c.drawPath(m, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.003f);
            p.setColor(0x88FF4FB8);
            c.drawPath(m, p);
            p.setStyle(Paint.Style.FILL);
        }
        rect(c, 0, horizon, w, h - horizon, 0xFF0D0620, p);
        floor(c, w, h, horizon, 0x66C04BFF, p);
    }

    private static void cyberpunk(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(33);
        // Skyline with lit windows.
        float x = 0;
        while (x < w) {
            float bw = w * (0.04f + r.nextFloat() * 0.06f);
            float edge = Math.abs((x + bw / 2) / w - 0.5f) * 2;
            float bh = h * (0.08f + r.nextFloat() * 0.1f + edge * edge * 0.18f);
            rect(c, x, h - bh, bw - s * 0.004f, bh, 0xFF121826, p);
            rect(c, x, h - bh, bw - s * 0.004f, s * 0.003f, 0x7700E5FF, p);
            for (float wy = h - bh + s * 0.02f; wy < h - s * 0.01f; wy += s * 0.022f)
                for (float wx = x + s * 0.01f; wx < x + bw - s * 0.018f; wx += s * 0.018f)
                    if (r.nextFloat() < 0.16f)
                        rect(c, wx, wy, s * 0.007f, s * 0.009f, r.nextBoolean() ? 0x88FCEE3A : 0x8800E5FF, p);
            x += bw;
        }
        // Rain.
        for (int i = 0; i < 110; i++) {
            float rx = r.nextFloat() * w, ry = r.nextFloat() * h, len = s * (0.015f + r.nextFloat() * 0.03f);
            line(c, rx, ry, rx - len * 0.25f, ry + len, s * 0.0014f, 0x3390DFFF, p);
        }
        // Circuit traces in the upper corners.
        for (int i = 0; i < 10; i++) {
            boolean left = i < 5;
            float y = h * (0.03f + (i % 5) * 0.045f);
            float a = left ? 0 : w, d = left ? 1 : -1;
            float k = w * (0.06f + r.nextFloat() * 0.12f);
            int col = i % 2 == 0 ? 0x66FCEE3A : 0x66FF2A6D;
            line(c, a, y, a + d * k, y, s * 0.003f, col, p);
            line(c, a + d * k, y, a + d * (k + s * 0.03f), y + s * 0.03f, s * 0.003f, col, p);
            p.setColor(col);
            c.drawCircle(a + d * (k + s * 0.03f), y + s * 0.03f, s * 0.006f, p);
        }
    }

    private static void terminal(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(44);
        float cell = s * 0.022f;
        // Falling columns of invented glyphs, built from a 3x5 bit pattern.
        int cols = (int) (w / (cell * 1.4f));
        for (int i = 0; i < cols; i++) {
            float x = i * cell * 1.4f + cell * 0.3f;
            boolean middle = Math.abs((i + 0.5f) / cols - 0.5f) < 0.3f;
            if (r.nextFloat() < (middle ? 0.75f : 0.25f)) continue;
            int len = 5 + r.nextInt(14);
            float y = r.nextFloat() * h - cell * 5;
            for (int j = 0; j < len; j++) {
                int alpha = (int) ((middle ? 45 : 120) * (j + 1f) / len);
                int bits = r.nextInt(1 << 15);
                for (int b = 0; b < 15; b++)
                    if ((bits >> b & 1) != 0)
                        rect(c, x + (b % 3) * cell * 0.22f, y + j * cell * 1.3f + (b / 3) * cell * 0.2f,
                                cell * 0.18f, cell * 0.16f, alpha << 24 | 0x3CFF6B, p);
            }
        }
        for (float y = 0; y < h; y += s * 0.008f) rect(c, 0, y, w, s * 0.002f, 0x22000000, p);
    }

    private static void pixel(Canvas c, float w, float h, Paint p) {
        reset(p);
        p.setAntiAlias(false);
        float u = Math.min(w, h) / 90f;
        Random r = new Random(55);
        for (int i = 0; i < 80; i++) {
            float x = (float) Math.floor(r.nextFloat() * w / u) * u;
            float y = (float) Math.floor(r.nextFloat() * h * 0.7f / u) * u;
            int col = r.nextInt(5) == 0 ? 0x99FFCD45 : 0x66FFFBEA;
            rect(c, x, y, u * 0.6f, u * 0.6f, col, p);
            if (i % 11 == 0) {
                rect(c, x - u * 0.6f, y, u * 1.8f, u * 0.6f, col, p);
                rect(c, x, y - u * 0.6f, u * 0.6f, u * 1.8f, col, p);
            }
        }
        // Blocky clouds at the sides.
        float[][] clouds = {{0.04f, 0.12f}, {0.82f, 0.07f}, {0.88f, 0.46f}, {0.01f, 0.55f}};
        for (float[] k : clouds) {
            float x = k[0] * w, y = k[1] * h;
            rect(c, x + u * 4, y, u * 6, u * 2, 0x338FA4E8, p);
            rect(c, x + u * 2, y + u * 2, u * 11, u * 2, 0x338FA4E8, p);
            rect(c, x, y + u * 4, u * 15, u * 2, 0x338FA4E8, p);
        }
        // Stepped hills and brick ground.
        for (float x = 0; x < w; x += u * 2) {
            double a = x / w * Math.PI * 5;
            float top = h - h * 0.09f - (float) Math.abs(Math.sin(a)) * h * 0.07f;
            top = (float) Math.floor(top / u) * u;
            rect(c, x, top, u * 2, h - top, 0x992E8B57, p);
            rect(c, x, top, u * 2, u, 0xAA7FD06A, p);
        }
        int row = 0;
        for (float y = h - u * 7; y < h; y += u * 3.5f, row++)
            for (float x = -(row % 2) * u * 3; x < w; x += u * 6)
                rect(c, x, y, u * 5.5f, u * 3, 0xFF6B3B33, p);
    }

    private static void pocket(Canvas c, float w, float h, Paint p) {
        reset(p);
        p.setAntiAlias(false);
        float u = Math.min(w, h) / 72f;
        Random r = new Random(66);
        // Checkered dither fading in from the top and bottom.
        for (int j = 0; j * u < h; j++) {
            float f = Math.abs(j * u / h - 0.5f) * 2;
            if (f < 0.55f) continue;
            for (int i = j % 2; i * u < w; i += 2)
                if (r.nextFloat() < (f - 0.55f) * 1.6f) rect(c, i * u, j * u, u, u, 0x559BBC3A, p);
        }
        // Tufts of grass and tile trees along the edges.
        for (int i = 0; i < 26; i++) {
            float x = r.nextFloat() * w, y = h * (0.9f + r.nextFloat() * 0.08f);
            rect(c, x, y, u, u * 2, 0x99C6E45A, p);
            rect(c, x - u, y + u, u, u, 0x99C6E45A, p);
            rect(c, x + u, y - u, u, u * 2, 0x99C6E45A, p);
        }
        for (int i = 0; i < 8; i++) {
            float x = i < 4 ? u * 2 : w - u * 10;
            float y = h * (0.12f + (i % 4) * 0.2f) + r.nextFloat() * u * 4;
            rect(c, x + u * 2, y, u * 4, u * 2, 0x668BAC0F, p);
            rect(c, x + u, y + u * 2, u * 6, u * 2, 0x668BAC0F, p);
            rect(c, x, y + u * 4, u * 8, u * 2, 0x668BAC0F, p);
            rect(c, x + u * 3, y + u * 6, u * 2, u * 3, 0x66C6E45A, p);
        }
        for (float y = 0; y < h; y += u) rect(c, 0, y, w, 1, 0x22000000, p);
        for (float x = 0; x < w; x += u) rect(c, x, 0, 1, h, 0x22000000, p);
    }

    private static void amber(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(77);
        // Oscilloscope graticule.
        for (int i = 1; i < 10; i++) line(c, w * i / 10f, 0, w * i / 10f, h, s * 0.001f, 0x22FFB000, p);
        for (int i = 1; i < 8; i++) line(c, 0, h * i / 8f, w, h * i / 8f, s * 0.001f, 0x22FFB000, p);
        // Two traces, near the top and the bottom.
        for (int k = 0; k < 2; k++) {
            float base = h * (k == 0 ? 0.1f : 0.9f), phase = r.nextFloat() * 6;
            Path path = new Path();
            for (int i = 0; i <= 240; i++) {
                float t = i / 240f;
                float y = base + (float) (Math.sin(t * 22 + phase) * Math.sin(t * 5 + k)) * h * 0.055f;
                if (i == 0) path.moveTo(0, y); else path.lineTo(t * w, y);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.012f);
            p.setColor(0x22FFB000);
            c.drawPath(path, p);
            p.setStrokeWidth(s * 0.003f);
            p.setColor(0x99FFB000);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        }
        for (float y = 0; y < h; y += s * 0.007f) rect(c, 0, y, w, s * 0.0025f, 0x33000000, p);
        // Tube vignette.
        p.setShader(new RadialGradient(w / 2, h / 2, Math.max(w, h) * 0.72f,
                new int[] {0x00000000, 0x00000000, 0xCC000000}, new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private static void blueprint(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(88);
        float g = s / 36f;
        int i = 0;
        for (float x = 0; x < w; x += g, i++)
            line(c, x, 0, x, h, 1, i % 5 == 0 ? 0x33DCEBFF : 0x15DCEBFF, p);
        i = 0;
        for (float y = 0; y < h; y += g, i++)
            line(c, 0, y, w, y, 1, i % 5 == 0 ? 0x33DCEBFF : 0x15DCEBFF, p);
        // Drafted gears in opposite corners.
        float[][] gears = {{0.08f, 0.13f, 0.13f}, {0.93f, 0.86f, 0.18f}, {0.79f, 0.96f, 0.08f}};
        for (float[] k : gears) {
            float cx = k[0] * w, cy = k[1] * h, rad = k[2] * s;
            int teeth = 12 + r.nextInt(8);
            Path path = new Path();
            for (int t = 0; t < teeth * 4; t++) {
                double a = t * Math.PI * 2 / (teeth * 4);
                float d = rad * (t % 4 < 2 ? 1f : 0.86f);
                float x = cx + (float) Math.cos(a) * d, y = cy + (float) Math.sin(a) * d;
                if (t == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.0025f);
            p.setColor(0x77DCEBFF);
            c.drawPath(path, p);
            c.drawCircle(cx, cy, rad * 0.55f, p);
            c.drawCircle(cx, cy, rad * 0.15f, p);
            line(c, cx - rad * 1.25f, cy, cx + rad * 1.25f, cy, 1, 0x77DCEBFF, p);
            line(c, cx, cy - rad * 1.25f, cx, cy + rad * 1.25f, 1, 0x77DCEBFF, p);
        }
        // Dimension lines with end ticks.
        float y = h * 0.035f;
        line(c, w * 0.3f, y, w * 0.7f, y, s * 0.002f, 0x77DCEBFF, p);
        float x = w * 0.025f;
        line(c, x, h * 0.4f, x, h * 0.85f, s * 0.002f, 0x77DCEBFF, p);
        for (int t = 0; t <= 8; t++) {
            line(c, w * (0.3f + t * 0.05f), y - s * 0.01f, w * (0.3f + t * 0.05f), y + s * 0.01f,
                    s * 0.002f, 0x77DCEBFF, p);
            line(c, x - s * 0.01f, h * (0.4f + t * 0.05625f), x + s * 0.01f, h * (0.4f + t * 0.05625f),
                    s * 0.002f, 0x77DCEBFF, p);
        }
    }

    private static void halftone(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(99);
        // Speed lines radiating from outside the middle.
        for (int i = 0; i < 70; i++) {
            double a = r.nextFloat() * Math.PI * 2, spread = 0.006 + r.nextFloat() * 0.012;
            float reach = (float) Math.hypot(w, h);
            float in = 0.72f + r.nextFloat() * 0.18f;
            Path ray = new Path();
            ray.moveTo(w / 2 + (float) Math.cos(a) * w * 0.5f * in * 1.1f,
                    h / 2 + (float) Math.sin(a) * h * 0.5f * in * 1.1f);
            ray.lineTo(w / 2 + (float) Math.cos(a - spread) * reach, h / 2 + (float) Math.sin(a - spread) * reach);
            ray.lineTo(w / 2 + (float) Math.cos(a + spread) * reach, h / 2 + (float) Math.sin(a + spread) * reach);
            ray.close();
            p.setColor(0x22FFFDF5);
            c.drawPath(ray, p);
        }
        // Dots that grow toward two opposite corners.
        float g = s / 38f;
        int j = 0;
        for (float y = 0; y < h + g; y += g * 0.866f, j++)
            for (float x = (j % 2) * g / 2; x < w + g; x += g) {
                float a = 1 - (float) Math.hypot(x / w, y / h) / 0.75f;
                float b = 1 - (float) Math.hypot(1 - x / w, 1 - y / h) / 0.75f;
                if (a > 0) {
                    p.setColor(0x88FF3D7F);
                    c.drawCircle(x, y, g * 0.55f * a, p);
                }
                if (b > 0) {
                    p.setColor(0x8822C7E8);
                    c.drawCircle(x, y, g * 0.55f * b, p);
                }
            }
    }

    private static void newsprint(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(110);
        for (int i = 0; i < 1800; i++) {
            p.setColor((12 + r.nextInt(30)) << 24 | 0x3A3428);
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, s * (0.0006f + r.nextFloat() * 0.0012f), p);
        }
        // Masthead rules.
        rect(c, w * 0.03f, h * 0.965f, w * 0.94f, s * 0.002f, 0x66181612, p);
        // Columns of greeked type.
        float cw = w / 6f, lh = s * 0.017f;
        for (int col = 0; col < 6; col++) {
            int alpha = (col == 0 || col == 5) ? 0x38 : 0x14;
            float x = cw * col + cw * 0.1f;
            for (float y = h * 0.09f; y < h * 0.94f; y += lh) {
                if (r.nextInt(14) == 0) continue;
                float len = cw * 0.8f * (r.nextInt(8) == 0 ? 0.5f : 1f);
                for (float wx = x; wx < x + len; ) {
                    float word = Math.min(s * (0.01f + r.nextFloat() * 0.03f), x + len - wx);
                    rect(c, wx, y, word, lh * 0.4f, alpha << 24 | 0x181612, p);
                    wx += word + s * 0.007f;
                }
            }
            if (col > 0) rect(c, cw * col, h * 0.08f, 1, h * 0.86f, 0x33181612, p);
        }
    }

    private static void candy(Canvas c, float w, float h, Paint p) {
        reset(p);
        float s = Math.min(w, h);
        Random r = new Random(121);
        // Soft diagonal stripes.
        float g = s * 0.11f;
        for (float x = -h; x < w; x += g)
            line(c, x, h, x + h, 0, g * 0.38f, 0x22FF7BB5, p);
        int[] colors = {0xFFFF6FAE, 0xFF5ECFF0, 0xFFFFC542, 0xFF9C7BFF, 0xFF5FD6A0};
        // Sprinkles.
        for (int i = 0; i < 140; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            boolean middle = Math.abs(x / w - 0.5f) < 0.32f && Math.abs(y / h - 0.5f) < 0.32f;
            double a = r.nextFloat() * Math.PI;
            float len = s * 0.012f;
            p.setStrokeCap(Paint.Cap.ROUND);
            int col = colors[r.nextInt(colors.length)] & 0xFFFFFF | (middle ? 0x44 : 0xAA) << 24;
            line(c, x, y, x + (float) Math.cos(a) * len, y + (float) Math.sin(a) * len, s * 0.006f, col, p);
        }
        // Swirled sweets around the edges.
        for (int i = 0; i < 10; i++) {
            float x = (i % 2 == 0 ? r.nextFloat() * 0.12f : 0.88f + r.nextFloat() * 0.12f) * w;
            float y = (i / 2 * 0.2f + 0.05f + r.nextFloat() * 0.1f) * h;
            float rad = s * (0.03f + r.nextFloat() * 0.035f);
            p.setColor(colors[i % colors.length] & 0xFFFFFF | 0x99000000);
            c.drawCircle(x, y, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(rad * 0.16f);
            p.setColor(0xAAFFFFFF);
            for (int k = 0; k < 3; k++) {
                float q = rad * (0.75f - k * 0.22f);
                c.drawArc(x - q, y - q, x + q, y + q, k * 130, 250, false, p);
            }
            p.setStyle(Paint.Style.FILL);
        }
    }
}
