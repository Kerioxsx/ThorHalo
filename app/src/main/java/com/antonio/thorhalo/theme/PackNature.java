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

/** Nature and sky moods. Art stays near the edges so the middle reads calmly. */
final class PackNature {
    static List<Theme> themes() {
        List<Theme> t = new ArrayList<>();
        t.add(new Theme("rose", "Rose", false, 0xFF1C0C14, 0xFF7A2E4C, 0xFFFFF0F4, 0xFFE6BCCA, 0xFFFF8FB1,
                0x70380C20, 0xA0220814, 0x80FFB8CC, 0xFFFFC46B, PackNature::rose));
        t.add(new Theme("sky", "Sky", true, 0xFFBFE0F8, 0xFFFFFFFF, 0xFF0D2238, 0xFF2C4763, 0xFF0A5FA8,
                0xC8FFFFFF, 0xDCEAF5FF, 0xCCFFFFFF, 0xFFA32B14, PackNature::sky));
        t.add(new Theme("gold", "Gold", false, 0xFF161006, 0xFF6E4E14, 0xFFFFF5DC, 0xFFDCC593, 0xFFFFCC55,
                0xC0302410, 0xD81A1308, 0x80FFD77A, 0xFFFF9A80, PackNature::gold));
        t.add(new Theme("night", "Night", false, 0xFF060A18, 0xFF1D2B5C, 0xFFEAF0FF, 0xFFAEB9DA, 0xFF9DB7FF,
                0xC0141C38, 0xD80A0F22, 0x70B4C6FF, 0xFFFFB4A8, PackNature::night));
        t.add(new Theme("ocean", "Ocean", false, 0xFF03161F, 0xFF0E5A6E, 0xFFE6FAFF, 0xFFBCE0E8, 0xFF4FE0D0,
                0xC00B2E3B, 0xD8051B25, 0x7090F0FF, 0xFFFFB199, PackNature::ocean));
        t.add(new Theme("forest", "Forest", false, 0xFF07130C, 0xFF2C5B38, 0xFFEEF7E8, 0xFFB5CCAE, 0xFFA6E36E,
                0x9C1E150C, 0xB8100D07, 0x70BEE6B0, 0xFFFFB48A, PackNature::forest));
        t.add(new Theme("sunset", "Sunset", false, 0xFF1E0B22, 0xFFB0452E, 0xFFFFF3EA, 0xFFF0C8B8, 0xFFFFB057,
                0xC43A1534, 0xDC220C22, 0x80FFC09A, 0xFFFFE066, PackNature::sunset));
        t.add(new Theme("aurora", "Aurora", false, 0xFF050B14, 0xFF123B44, 0xFFECFFF8, 0xFFACD3CB, 0xFF6DFFB8,
                0x980B2434, 0xC007121C, 0x7096FFD6, 0xFFFFB0C0, PackNature::aurora));
        return t;
    }

    private static int a(int color, int alpha) { return (color & 0x00FFFFFF) | (alpha << 24); }

    private static void fill(Paint p, int color) {
        p.reset();
        p.setAntiAlias(true);
        p.setColor(color);
    }

    private static void line(Paint p, int color, float width) {
        fill(p, color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
    }

    private static void halo(Canvas c, Paint p, float x, float y, float r, int color) {
        fill(p, 0xFF000000);
        p.setShader(new RadialGradient(x, y, r, color, a(color, 0), Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    /** A point near the left or right edge. */
    private static float side(Random r, float w) {
        float x = r.nextFloat() * w * .22f;
        return r.nextBoolean() ? x : w - x;
    }

    /** A rolling ridge filling down to the bottom. */
    private static void ridge(Canvas c, Paint p, Random r, float w, float h, float base, float amp, int color) {
        Path path = new Path();
        path.moveTo(0, h);
        float y = base, step = w / 6;
        path.lineTo(0, y);
        for (int i = 0; i < 6; i++) {
            float next = base + (r.nextFloat() - .5f) * amp;
            path.quadTo(step * (i + .5f), y - r.nextFloat() * amp, step * (i + 1), next);
            y = next;
        }
        path.lineTo(w, h);
        path.close();
        fill(p, color);
        c.drawPath(path, p);
    }

    private static void rose(Canvas c, float w, float h, Paint p) {
        Random r = new Random(11);
        float u = Math.min(w, h);
        float[][] blooms = {{0, 0, .26f}, {w, h, .32f}, {w, h * .08f, .14f}};
        for (float[] b : blooms) {
            halo(c, p, b[0], b[1], u * b[2] * 1.5f, 0x40FF6F9C);
            for (int ring = 7; ring > 0; ring--) {
                float rad = u * b[2] * ring / 7f;
                line(p, a(0xFF8FB1, 40 + (7 - ring) * 8), u * .004f);
                for (int i = 0; i < 5; i++) {
                    c.drawArc(b[0] - rad, b[1] - rad, b[0] + rad, b[1] + rad,
                            i * 72 + ring * 31, 58, false, p);
                }
            }
        }
        for (int i = 0; i < 28; i++) {
            float x = side(r, w), y = r.nextFloat() * h, s = u * (.008f + r.nextFloat() * .016f);
            c.save();
            c.rotate(r.nextFloat() * 360, x, y);
            fill(p, a(0xFF9DBB, 45 + r.nextInt(55)));
            c.drawOval(x - s, y - s * .55f, x + s, y + s * .55f, p);
            c.restore();
        }
    }

    private static void sky(Canvas c, float w, float h, Paint p) {
        Random r = new Random(22);
        float u = Math.min(w, h);
        halo(c, p, w * .9f, h * .06f, u * .4f, 0xCCFFF3C4);
        float[][] clouds = {{.08f, .16f}, {.92f, .34f}, {.04f, .68f}, {.25f, .95f}, {.68f, .98f}, {.97f, .84f}};
        for (float[] cl : clouds) {
            for (int i = 0; i < 9; i++) {
                float x = cl[0] * w + (r.nextFloat() - .5f) * u * .28f;
                float y = cl[1] * h + (r.nextFloat() - .5f) * u * .06f;
                halo(c, p, x, y, u * (.06f + r.nextFloat() * .07f), 0xB0FFFFFF);
            }
        }
        line(p, 0x70305070, u * .003f);
        for (int i = 0; i < 5; i++) {
            float x = w * (.62f + r.nextFloat() * .22f), y = h * (.04f + r.nextFloat() * .1f);
            float s = u * (.008f + r.nextFloat() * .008f);
            c.drawArc(x - s * 2, y, x, y + s * 2, 215, 100, false, p);
            c.drawArc(x, y, x + s * 2, y + s * 2, 225, 100, false, p);
        }
    }

    private static void gold(Canvas c, float w, float h, Paint p) {
        Random r = new Random(33);
        float u = Math.min(w, h);
        halo(c, p, w / 2, -h * .1f, u * .6f, 0x50FFC850);
        line(p, 0x18FFD77A, u * .012f);
        for (int i = 0; i <= 12; i++) {
            double ang = Math.PI * i / 12;
            c.drawLine(w / 2 + (float) Math.cos(ang) * u * .16f, (float) Math.sin(ang) * u * .16f,
                    w / 2 + (float) Math.cos(ang) * w, (float) Math.sin(ang) * w, p);
        }
        // wheat along both sides
        for (int i = 0; i < 26; i++) {
            float x = side(r, w) , top = h * (.68f + r.nextFloat() * .24f), lean = (r.nextFloat() - .5f) * u * .06f;
            line(p, a(0xE0B04A, 60 + r.nextInt(60)), u * .003f);
            c.drawLine(x, h, x + lean, top, p);
            p.setStrokeWidth(u * .007f);
            for (int k = 0; k < 6; k++) {
                float y = top + k * u * .016f, sx = x + lean * (h - y) / (h - top);
                c.drawLine(sx, y, sx - u * .011f, y - u * .017f, p);
                c.drawLine(sx, y, sx + u * .011f, y - u * .017f, p);
            }
        }
        for (int i = 0; i < 70; i++) {
            fill(p, a(0xFFE39A, 30 + r.nextInt(80)));
            c.drawCircle(side(r, w), r.nextFloat() * h, u * (.001f + r.nextFloat() * .003f), p);
        }
    }

    private static void night(Canvas c, float w, float h, Paint p) {
        Random r = new Random(44);
        float u = Math.min(w, h);
        for (int i = 0; i < 220; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            boolean middle = x > w * .2f && x < w * .8f && y > h * .15f && y < h * .85f;
            fill(p, a(0xDCE6FF, middle ? 25 + r.nextInt(40) : 60 + r.nextInt(150)));
            c.drawCircle(x, y, u * (.0008f + r.nextFloat() * .0022f), p);
        }
        float mx = w * .91f, my = h * .11f, m = u * .055f;
        halo(c, p, mx, my, m * 4, 0x50AFC2FF);
        Path moon = new Path(), bite = new Path();
        moon.addCircle(mx, my, m, Path.Direction.CW);
        bite.addCircle(mx - m * .5f, my - m * .3f, m * .9f, Path.Direction.CW);
        moon.op(bite, Path.Op.DIFFERENCE);
        fill(p, 0xFFE8EEFF);
        c.drawPath(moon, p);
        ridge(c, p, r, w, h, h * .91f, h * .06f, 0xB0101838);
        ridge(c, p, r, w, h, h * .96f, h * .04f, 0xF003060F);
    }

    private static void ocean(Canvas c, float w, float h, Paint p) {
        Random r = new Random(55);
        float u = Math.min(w, h);
        for (int i = 0; i < 6; i++) {
            float x = w * (i + r.nextFloat()) / 6;
            Path ray = new Path();
            ray.moveTo(x, 0);
            ray.lineTo(x + u * .04f, 0);
            ray.lineTo(x - u * .1f, h * .7f);
            ray.lineTo(x - u * .24f, h * .7f);
            ray.close();
            fill(p, 0xFF000000);
            p.setShader(new LinearGradient(0, 0, 0, h * .7f, 0x2080E8FF, 0x0080E8FF, Shader.TileMode.CLAMP));
            c.drawPath(ray, p);
        }
        for (int i = 0; i < 40; i++) {
            float x = side(r, w), y = r.nextFloat() * h, s = u * (.003f + r.nextFloat() * .012f);
            line(p, a(0xB0F4FF, 40 + r.nextInt(70)), u * .0022f);
            c.drawCircle(x, y, s, p);
        }
        for (int i = 0; i < 3; i++) {
            ridge(c, p, r, w, h, h * (.86f + i * .045f), h * .04f, a(0x1A8A9E - i * 0x052020, 110 + i * 40));
        }
    }

    private static void pine(Canvas c, Paint p, float x, float base, float height, int color) {
        Path t = new Path();
        t.moveTo(x, base - height);
        for (int i = 1; i <= 4; i++) {
            float y = base - height + height * i / 4.4f, half = height * .06f * (i + 1);
            t.lineTo(x + half, y);
            t.lineTo(x + half * .45f, y);
        }
        t.lineTo(x + height * .04f, base);
        t.lineTo(x - height * .04f, base);
        for (int i = 4; i >= 1; i--) {
            float y = base - height + height * i / 4.4f, half = height * .06f * (i + 1);
            t.lineTo(x - half * .45f, y);
            t.lineTo(x - half, y);
        }
        t.close();
        fill(p, color);
        c.drawPath(t, p);
    }

    private static void forest(Canvas c, float w, float h, Paint p) {
        Random r = new Random(66);
        float u = Math.min(w, h);
        halo(c, p, w * .5f, h, u * .7f, 0x305FAF6A);
        for (int i = 0; i < 34; i++) {
            float x = r.nextFloat() * w;
            pine(c, p, x, h, u * (.07f + r.nextFloat() * .08f), 0x8A1F4A2E);
        }
        for (int i = 0; i < 20; i++) {
            pine(c, p, side(r, w), h + u * .02f, u * (.14f + r.nextFloat() * .2f), 0xC0040B07);
        }
        for (int i = 0; i < 30; i++) {
            float x = side(r, w), y = h * (.2f + r.nextFloat() * .75f);
            halo(c, p, x, y, u * .014f, 0x70D8FF7A);
            fill(p, 0xB0F0FFB0);
            c.drawCircle(x, y, u * .002f, p);
        }
    }

    private static void sunset(Canvas c, float w, float h, Paint p) {
        Random r = new Random(77);
        float u = Math.min(w, h);
        fill(p, 0xFF000000);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[] {0x00000000, 0x30C0306A, 0x80FF7A3C}, new float[] {0, .55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        float sx = w * .5f, sy = h * .93f, s = u * .17f;
        halo(c, p, sx, sy, s * 2.4f, 0x60FFB060);
        fill(p, 0xFF000000);
        p.setShader(new LinearGradient(0, sy - s, 0, sy, 0xE0FFE08A, 0xE0FF6A4A, Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, s, p);
        for (int i = 0; i < 12; i++) {
            float x = side(r, w), y = h * (.05f + r.nextFloat() * .5f), len = u * (.08f + r.nextFloat() * .16f);
            line(p, a(0xFF9A80, 30 + r.nextInt(45)), u * (.006f + r.nextFloat() * .01f));
            c.drawLine(x - len / 2, y, x + len / 2, y, p);
        }
        ridge(c, p, r, w, h, h * .92f, h * .05f, 0xC03A1230);
        ridge(c, p, r, w, h, h * .965f, h * .03f, 0xF0140612);
    }

    private static void aurora(Canvas c, float w, float h, Paint p) {
        Random r = new Random(88);
        float u = Math.min(w, h);
        int[] colors = {0x3CFFA8, 0x38D8FF, 0xA070FF};
        for (int band = 0; band < 3; band++) {
            float phase = r.nextFloat() * 6, base = h * (.05f + band * .045f);
            for (int i = 0; i <= 90; i++) {
                float x = w * i / 90;
                float y = base + (float) Math.sin(i * .09f + phase) * h * .04f;
                float len = h * (.1f + r.nextFloat() * .14f);
                line(p, 0xFF000000, w / 70);
                p.setShader(new LinearGradient(x, y, x, y + len,
                        new int[] {a(colors[band], 0), a(colors[band], 38), a(colors[band], 0)},
                        new float[] {0, .25f, 1}, Shader.TileMode.CLAMP));
                c.drawLine(x, y, x, y + len, p);
            }
        }
        for (int i = 0; i < 110; i++) {
            fill(p, a(0xFFFFFF, 30 + r.nextInt(110)));
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, u * (.0008f + r.nextFloat() * .0016f), p);
        }
        ridge(c, p, r, w, h, h * .9f, h * .1f, 0xC00A2028);
        ridge(c, p, r, w, h, h * .96f, h * .04f, 0xF002070C);
    }
}
