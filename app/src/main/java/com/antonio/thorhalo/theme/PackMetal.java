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

final class PackMetal {
    static List<Theme> themes() {
        List<Theme> l = new ArrayList<>();
        l.add(new Theme("y2k", "Y2K Chrome", false, 0xFF0C1030, 0xFF6F8CFF, 0xFFF4F6FF, 0xFFC3CBEA, 0xFF7CF4FF,
                0xD0242A5A, 0xE00C102E, 0xB39FE8FF, 0xFFFF9AD5, PackMetal::y2k));
        l.add(new Theme("black", "Black", false, 0xFF000000, 0x00000000, 0xFFEDEDED, 0xFFA8A8A8, 0xFFFFFFFF,
                0xFF0A0A0A, 0xFF000000, 0x40FFFFFF, 0xFFFF8A80, PackMetal::black));
        l.add(new Theme("white", "White", true, 0xFFF4F4F2, 0xFFFFFFFF, 0xFF111114, 0xFF4A4A52, 0xFF1D1D22,
                0xE6FFFFFF, 0xD9FAFAFA, 0x33000000, 0xFFB3261E, PackMetal::white));
        l.add(new Theme("chrome", "Chrome", false, 0xFF1A1D21, 0xFFB8C2CC, 0xFFF7F9FB, 0xFFCDD3D9, 0xFFDDEBF7,
                0xD0333941, 0xE6121418, 0xCCE3EAF2, 0xFFFFB199, PackMetal::chrome));
        l.add(new Theme("glass", "Glass", false, 0xFF0F1B2B, 0xFF5C86B8, 0xFFF5F9FF, 0xFFC5D3E6, 0xFFA9E4FF,
                0xB8283A54, 0xC8111C2C, 0x80FFFFFF, 0xFFFFB4A8, PackMetal::glass));
        l.add(new Theme("aero", "Frutiger Aero", true, 0xFFA8DCF8, 0xFFFFFFFF, 0xFF06283D, 0xFF244B63, 0xFF005E9E,
                0xE6FFFFFF, 0xD4EAF8FF, 0xCCFFFFFF, 0xFFA52A1A, PackMetal::aero));
        l.add(new Theme("holo", "Holographic", false, 0xFF141024, 0xFFB9A6FF, 0xFFFAF8FF, 0xFFD0CAE6, 0xFF9CFFE0,
                0xCC2A2444, 0xE0120E22, 0xA6E0D4FF, 0xFFFFA8B8, PackMetal::holo));
        l.add(new Theme("gunmetal", "Gunmetal", false, 0xFF15181A, 0xFF6C7A80, 0xFFECEFF0, 0xFFB5BEC2, 0xFFFFB347,
                0xD82A3034, 0xEC101315, 0x80AAB6BC, 0xFFFF8F80, PackMetal::gunmetal));
        return l;
    }

    private static void reset(Paint p) {
        p.reset();
        p.setAntiAlias(true);
    }

    private static void orb(Canvas c, Paint p, float x, float y, float r, int in, int out) {
        p.setShader(new RadialGradient(x, y, Math.max(1, r), in, out, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    private static void sparkle(Canvas c, Paint p, float x, float y, float r) {
        Path s = new Path();
        s.moveTo(x, y - r);
        s.quadTo(x, y, x + r, y);
        s.quadTo(x, y, x, y + r);
        s.quadTo(x, y, x - r, y);
        s.quadTo(x, y, x, y - r);
        c.drawPath(s, p);
    }

    private static void y2k(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h);
        // perspective floor grid
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(u * .002f);
        p.setColor(0x407CF4FF);
        float top = h * .72f;
        for (int i = -10; i <= 10; i++) c.drawLine(w / 2 + i * w * .03f, top, w / 2 + i * w * .16f, h, p);
        for (int i = 0; i < 8; i++) {
            float y = top + (h - top) * i * i / 49f;
            c.drawLine(0, y, w, y, p);
        }
        // orbit rings
        for (int i = 0; i < 3; i++) {
            c.save();
            c.rotate(-18 + i * 7, w * .84f, h * .18f);
            p.setColor(i == 1 ? 0x55FF9AD5 : 0x55BFD4FF);
            c.drawOval(w * .84f - u * (.24f + i * .05f), h * .18f - u * (.06f + i * .02f),
                    w * .84f + u * (.24f + i * .05f), h * .18f + u * (.06f + i * .02f), p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        orb(c, p, w * .84f, h * .18f, u * .08f, 0xB0FFFFFF, 0x304A5CC0);
        Random r = new Random(2000);
        for (int i = 0; i < 26; i++) {
            p.setColor(i % 3 == 0 ? 0x80FF9AD5 : 0x80D8F6FF);
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            sparkle(c, p, x, y, u * (.006f + r.nextFloat() * .022f));
        }
    }

    private static void black(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, u * .0015f));
        p.setColor(0x24FFFFFF);
        c.drawCircle(w * 1.02f, h * -.02f, u * .32f, p);
        p.setColor(0x14FFFFFF);
        c.drawCircle(w * 1.02f, h * -.02f, u * .46f, p);
        p.setStyle(Paint.Style.FILL);
        Random r = new Random(1);
        for (int i = 0; i < 24; i++) {
            p.setColor(0x38FFFFFF);
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, u * .0016f, p);
        }
    }

    private static void white(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h);
        orb(c, p, w * .92f, h * .06f, u * .42f, 0x18000000, 0x00000000);
        orb(c, p, w * .05f, h * .96f, u * .5f, 0x14000000, 0x00000000);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, u * .0015f));
        for (int i = 0; i < 9; i++) {
            p.setColor(0x16000000);
            Path a = new Path();
            float o = i * u * .022f;
            a.moveTo(0, h * .70f + o);
            a.cubicTo(w * .3f, h * .58f + o, w * .65f, h * .98f + o * .4f, w, h * .76f + o);
            c.drawPath(a, p);
        }
    }

    private static void chrome(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h);
        Random r = new Random(7);
        // liquid metal ribbons, top and bottom
        for (int i = 0; i < 4; i++) {
            float y = h * (i < 2 ? .03f + i * .09f : .80f + (i - 2) * .10f);
            float a = (r.nextFloat() - .5f) * h * .2f, th = u * (.04f + r.nextFloat() * .04f);
            Path s = new Path();
            s.moveTo(0, y);
            s.cubicTo(w * .3f, y + a, w * .6f, y - a, w, y + a * .4f);
            s.lineTo(w, y + a * .4f + th);
            s.cubicTo(w * .6f, y - a + th * 2, w * .3f, y + a + th * .4f, 0, y + th);
            s.close();
            p.setShader(new LinearGradient(0, y - th, 0, y + th * 2,
                    new int[] {0x00FFFFFF, 0x66FFFFFF, 0x50101418, 0x559FB4C8, 0x00FFFFFF},
                    null, Shader.TileMode.CLAMP));
            c.drawPath(s, p);
        }
        p.setShader(null);
        // brushing
        p.setStrokeWidth(Math.max(1, h * .0012f));
        for (int i = 0; i < 420; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h, len = w * (.04f + r.nextFloat() * .22f);
            p.setColor(r.nextBoolean() ? 0x12FFFFFF : 0x1E000000);
            c.drawLine(x - len / 2, y, x + len / 2, y, p);
        }
    }

    private static void glass(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h);
        Random r = new Random(33);
        int[] hues = {0x7FD6FF, 0xB9A0FF, 0xFFFFFF, 0x6FE8D0, 0xFFC4A0};
        for (int i = 0; i < 34; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h, rad = u * (.025f + r.nextFloat() * .095f);
            int col = hues[r.nextInt(hues.length)];
            p.setShader(new RadialGradient(x, y, rad, new int[] {0x22000000 | col, 0x30000000 | col, col},
                    new float[] {0f, .82f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
        }
        p.setShader(null);
        // frosted panes of light
        c.save();
        c.rotate(24, w / 2, h / 2);
        p.setColor(0x0CFFFFFF);
        c.drawRect(w * .12f, -h, w * .22f, h * 2, p);
        c.drawRect(w * .68f, -h, w * .72f, h * 2, p);
        c.restore();
    }

    private static void aero(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF4FB4EE, 0xFFE4F8FF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        orb(c, p, w * .15f, h * .08f, u * .4f, 0xCCFFFFFF, 0x00FFFFFF);
        // grass swooshes
        Path g = new Path();
        g.moveTo(0, h * .78f);
        g.cubicTo(w * .28f, h * .68f, w * .6f, h * .98f, w, h * .74f);
        g.lineTo(w, h);
        g.lineTo(0, h);
        g.close();
        p.setShader(new LinearGradient(0, h * .74f, 0, h, 0xFFA6E34A, 0xFF2E9E3A, Shader.TileMode.CLAMP));
        c.drawPath(g, p);
        g.reset();
        g.moveTo(0, h * .93f);
        g.cubicTo(w * .35f, h * .99f, w * .7f, h * .80f, w, h * .86f);
        g.lineTo(w, h);
        g.lineTo(0, h);
        g.close();
        p.setShader(new LinearGradient(0, h * .82f, 0, h, 0xFF72CC3C, 0xFF1D7C34, Shader.TileMode.CLAMP));
        c.drawPath(g, p);
        p.setShader(null);
        // glossy bubbles
        Random r = new Random(2007);
        for (int i = 0; i < 18; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h * .85f, rad = u * (.018f + r.nextFloat() * .055f);
            p.setShader(new RadialGradient(x, y, rad, new int[] {0x10FFFFFF, 0x30BDEBFF, 0xC0FFFFFF},
                    new float[] {0f, .72f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
            p.setShader(null);
            p.setColor(0xD9FFFFFF);
            c.drawOval(x - rad * .58f, y - rad * .68f, x - rad * .05f, y - rad * .36f, p);
        }
    }

    private static void holo(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h);
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[] {0x50FF7AD9, 0x187AF0FF, 0x389CFFB0, 0x18FFE98A, 0x50A58CFF},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        Random r = new Random(88);
        int[] hues = {0xFF7AD9, 0x7AF0FF, 0x9CFFB0, 0xFFE98A, 0xA58CFF};
        // foil facets around the rim
        for (int i = 0; i < 46; i++) {
            float x = r.nextFloat() * w;
            float y = r.nextBoolean() ? r.nextFloat() * h * .24f : h - r.nextFloat() * h * .24f;
            Path t = new Path();
            t.moveTo(x, y);
            t.lineTo(x + (r.nextFloat() - .5f) * u * .3f, y + (r.nextFloat() - .5f) * u * .22f);
            t.lineTo(x + (r.nextFloat() - .5f) * u * .3f, y + (r.nextFloat() - .5f) * u * .22f);
            t.close();
            p.setShader(null);
            p.setColor(0x20000000 | hues[r.nextInt(hues.length)]);
            c.drawPath(t, p);
        }
        p.setColor(0x90FFFFFF);
        for (int i = 0; i < 14; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            sparkle(c, p, x, y, u * (.006f + r.nextFloat() * .014f));
        }
    }

    private static void gunmetal(Canvas c, float w, float h, Paint p) {
        reset(p);
        float u = Math.min(w, h), step = u * .06f;
        // knurled plate
        p.setStrokeWidth(Math.max(1, u * .0014f));
        for (float x = -h; x < w + h; x += step) {
            p.setColor(0x12FFFFFF);
            c.drawLine(x, 0, x + h, h, p);
            p.setColor(0x30000000);
            c.drawLine(x, h, x + h, 0, p);
        }
        // hazard ticks
        p.setColor(0x50FFB347);
        for (int i = 0; i < 9; i++) {
            float x = w - u * .04f * i - u * .03f;
            Path s = new Path();
            s.moveTo(x, h - u * .045f);
            s.lineTo(x + u * .018f, h - u * .045f);
            s.lineTo(x - u * .007f, h - u * .012f);
            s.lineTo(x - u * .025f, h - u * .012f);
            s.close();
            c.drawPath(s, p);
        }
        // bolts
        float in = u * .035f;
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? in : w - in, y = i < 2 ? in : h - in;
            orb(c, p, x, y, u * .016f, 0xFF8D989E, 0xFF2A3034);
            p.setColor(0xC0101315);
            p.setStrokeWidth(u * .004f);
            c.drawLine(x - u * .009f, y - u * .006f, x + u * .009f, y + u * .006f, p);
        }
    }
}
