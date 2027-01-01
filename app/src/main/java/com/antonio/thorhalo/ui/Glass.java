package com.antonio.thorhalo.ui;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

/** A pane of translucent glass with a bright rim and a soft halo drawn just inside its bounds. */
final class Glass extends Ui.Art {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pane = new RectF(), ring = new RectF();
    private final int top, bottom, edge, glowAlpha;
    private final float radius, glow, stroke;

    /** Sizes are in pixels. */
    Glass(int top, int bottom, int edge, float stroke, float radius, float glow, int glowAlpha) {
        this.top = top;
        this.bottom = bottom;
        this.edge = edge;
        this.stroke = stroke;
        this.radius = radius;
        this.glow = glow;
        this.glowAlpha = glowAlpha;
    }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    @Override protected void onBoundsChange(Rect b) {
        pane.set(b);
        pane.inset(glow + stroke / 2, glow + stroke / 2);
        fill.setShader(new LinearGradient(0, pane.top, 0, pane.bottom, top, bottom, Shader.TileMode.CLAMP));
        int faint = (edge & 0x00FFFFFF) | ((edge >>> 24) / 4 << 24);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(stroke);
        rim.setShader(new LinearGradient(pane.left, pane.top, pane.right, pane.bottom,
                new int[]{edge, faint, faint, edge}, new float[]{0, 0.35f, 0.7f, 1}, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas c) {
        float r = Math.min(radius, pane.height() / 2);
        if (glowAlpha > 0 && glow > 0) {
            int layers = 6;
            float step = glow / layers;
            halo.setStyle(Paint.Style.STROKE);
            halo.setStrokeWidth(step + 1);
            for (int i = 0; i < layers; i++) {
                float fade = 1f - i / (float) layers;
                halo.setColor((Math.round(glowAlpha * fade * fade) << 24) | (Ui.HALO & 0x00FFFFFF));
                float out = step * (i + 0.5f);
                ring.set(pane);
                ring.inset(-out, -out);
                c.drawRoundRect(ring, r + out, r + out, halo);
            }
        }
        c.drawRoundRect(pane, r, r, fill);
        c.drawRoundRect(pane, r, r, rim);
    }
}
