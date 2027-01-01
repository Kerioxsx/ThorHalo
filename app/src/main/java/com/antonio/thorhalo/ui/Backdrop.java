package com.antonio.thorhalo.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import com.antonio.thorhalo.theme.Theme;
import java.util.Random;

/**
 * A theme's ink, glow and art. Angel's is the original monochrome art: a soft light, halftone dots,
 * a tilted halo, stars and film grain.
 */
final class Backdrop extends Ui.Art {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grain = new Paint();
    private final Theme theme;
    private Bitmap cache;

    /** The theme last loaded by {@link Ui#load}. */
    Backdrop() { this(Ui.THEME); }

    Backdrop(Theme theme) {
        this.theme = theme;
        Random r = new Random(7);
        int n = 192;
        int[] px = new int[n * n];
        for (int i = 0; i < px.length; i++) {
            int v = r.nextInt(256);
            px[i] = (r.nextInt(34) << 24) | (v << 16) | (v << 8) | v;
        }
        grain.setShader(new BitmapShader(Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888),
                Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }

    @Override public void draw(Canvas canvas) {
        int w = getBounds().width(), h = getBounds().height();
        if (w <= 0 || h <= 0) return;
        if (cache == null || cache.getWidth() != w || cache.getHeight() != h) cache = render(w, h);
        canvas.drawBitmap(cache, 0, 0, null);
    }

    private Bitmap render(int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(theme.ink);
        if (theme.art != null) {
            paint.setShader(new RadialGradient(w * 0.82f, h * 0.2f, Math.max(w, h) * 0.6f,
                    Ui.alpha(theme.glow, 0x66), Ui.alpha(theme.glow, 0), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            c.save();
            theme.art.draw(c, w, h, new Paint(Paint.ANTI_ALIAS_FLAG));
            c.restore();
            return b;
        }
        float cx = w * 0.82f, cy = h * 0.2f, reach = Math.max(w, h) * 0.6f;
        paint.setShader(new RadialGradient(cx, cy, reach, 0x66D8D5CE, 0x000B0B0D, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float step = Math.max(8, Math.min(w, h) / 90f);
        paint.setColor(0x38F1EFEA);
        int row = 0;
        for (float y = 0; y < h; y += step, row++) {
            for (float x = (row & 1) * step / 2; x < w; x += step) {
                float d = (float) Math.hypot(x - w * 0.1f, y - h * 1.05f) / reach;
                if (d < 1) c.drawCircle(x, y, step * 0.36f * (1 - d), paint);
            }
        }

        float u = Math.min(w, h);
        paint.setStyle(Paint.Style.STROKE);
        c.save();
        c.rotate(-14, cx, cy);
        for (int i = 0; i < 3; i++) {
            paint.setColor(i == 1 ? 0x80F1EFEA : 0x30F1EFEA);
            paint.setStrokeWidth(i == 1 ? u * 0.006f : u * 0.002f);
            float rx = u * (0.30f + i * 0.035f), ry = rx * 0.34f;
            c.drawOval(new RectF(cx - rx, cy - ry, cx + rx, cy + ry), paint);
        }
        c.restore();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x99F1EFEA);
        Ui.star(c, paint, cx - u * 0.25f, cy + u * 0.17f, u * 0.085f);
        Ui.star(c, paint, cx + u * 0.12f, cy - u * 0.11f, u * 0.035f);
        Ui.star(c, paint, w * 0.3f, h * 0.88f, u * 0.025f);
        c.drawRect(0, 0, w, h, grain);
        return b;
    }
}
