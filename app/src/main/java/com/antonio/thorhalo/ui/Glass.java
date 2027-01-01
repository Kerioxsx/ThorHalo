package com.antonio.thorhalo.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import com.antonio.thorhalo.theme.Skin;
import java.util.HashMap;
import java.util.Map;

/**
 * A card, button or focus ring drawn by the current theme's skin. Follows the view's pressed, focused and
 * selected states, and adds its own two-tone ring on focus so a gamepad user can always find it.
 */
final class Glass extends Ui.Art {
    static final int PANEL = 0, BUTTON = 1, PRIMARY = 2, RING = 3, FAINT = 4, DIALOG = 5, ACTIVE = 6, FOCUS = 7;
    /** Room around the shape for the focus ring, in dp. */
    static final float MARGIN = 5;

    private final RectF box = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int kind;
    private final float radius, margin, dp;
    private boolean focused, pressed, selected;

    /** Sizes are in dp. */
    Glass(Context c, int kind, float radius, float margin) {
        this.kind = kind;
        dp = c.getResources().getDisplayMetrics().density;
        this.radius = radius * dp;
        this.margin = margin * dp;
    }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    @Override public boolean isStateful() { return true; }

    @Override public boolean hasFocusStateSpecified() { return true; }

    @Override protected boolean onStateChange(int[] state) {
        boolean f = false, p = false, s = false;
        for (int i : state) {
            f |= i == android.R.attr.state_focused;
            p |= i == android.R.attr.state_pressed;
            s |= i == android.R.attr.state_selected;
        }
        if (f == focused && p == pressed && s == selected) return false;
        focused = f;
        pressed = p;
        selected = s;
        invalidateSelf();
        return true;
    }

    @Override public void draw(Canvas c) {
        box.set(getBounds());
        box.inset(margin, margin);
        if (box.width() <= 0 || box.height() <= 0) return;
        Skin skin = Ui.SKIN;
        boolean ring = focused, button = false;
        int color = Ui.FOCUS;
        switch (kind) {
            case RING:
                break;
            case FAINT:
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Ui.alpha(Ui.PAPER, Ui.LIGHT ? 0x0C : 0x16));
                Path cell = skin.outline(box, radius * skin.corner);
                c.drawPath(cell, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp);
                paint.setColor(Ui.alpha(Ui.PAPER, 0x48));
                c.drawPath(cell, paint);
                break;
            case DIALOG:
                // The page shows through a card's glass, so a dialog brings its own piece of backdrop.
                c.save();
                box.inset(dp, dp);
                c.clipPath(skin.outline(box, radius * skin.corner));
                box.inset(-dp, -dp);
                Backdrop.under(c, box);
                c.restore();
                skin.panel(c, box, radius, Skin.NORMAL, Ui.KIT, Ui.THEME);
                break;
            case PANEL:
                skin.panel(c, box, radius, pressed ? Skin.PRESSED : focused ? Skin.FOCUSED : Skin.NORMAL,
                        Ui.KIT, Ui.THEME);
                break;
            default: {
                boolean on = selected || kind == PRIMARY || kind == ACTIVE;
                ring |= kind == FOCUS;
                // An active button is the accent already.
                if (on) color = 0xFF000000 | Ui.PAPER;
                button = true;
                skin.button(c, box, pressed ? Skin.PRESSED : on ? Skin.ON : ring ? Skin.FOCUSED : Skin.NORMAL,
                        Ui.KIT, Ui.THEME);
            }
        }
        if (ring) ring(c, skin, (button ? box.height() / 2 : radius) * skin.corner, color);
    }

    /** Room between a dialog's rim and its contents. */
    @Override public boolean getPadding(Rect p) {
        int q = kind == DIALOG ? Math.round(margin + 5 * dp) : 0;
        p.set(q, q, q, q);
        return q > 0;
    }

    private static final Map<String, float[]> SHAPES = new HashMap<>();
    private static final float[] OUTLINE = {}, BOX = {0, 0, 0, 0};

    /**
     * The corners a skin really draws: OUTLINE when they are those of its outline, otherwise a radius each (as a
     * share of the button's height or the panel's radius), or BOX for slanted and other odd shapes.
     */
    private static float[] corners(Skin skin, boolean panel) {
        if (!Ui.draws(skin, panel ? "panel" : "button")) return OUTLINE;
        return SHAPES.computeIfAbsent(Ui.THEME.id + panel, k -> {
            float u = Ui.KIT.unit, w = 200 * u, h = 92 * u, asked = 32 * u;
            Bitmap b = Bitmap.createBitmap(Math.round(w + 40 * u), Math.round(h + 40 * u), Bitmap.Config.ARGB_8888);
            RectF r = new RectF(20 * u, 20 * u, 20 * u + w, 20 * u + h);
            if (panel) skin.panel(new Canvas(b), r, asked, Skin.NORMAL, Ui.KIT, Ui.THEME);
            else skin.button(new Canvas(b), r, Skin.NORMAL, Ui.KIT, Ui.THEME);
            Region all = new Region(0, 0, b.getWidth(), b.getHeight()), inside = new Region();
            inside.setPath(skin.outline(r, (panel ? asked : h / 2) * skin.corner), all);
            float[] radii = new float[4];
            // Glassy themes are see-through in the middle too.
            int solid = Math.max(40, b.getPixel(b.getWidth() / 2, b.getHeight() / 2) >>> 24);
            boolean same = true;
            for (int i = 0; i < 4; i++) {
                // Clockwise from the top left: how far in along the diagonal does the shape begin?
                boolean right = i == 1 || i == 2, low = i > 1;
                int drawn = -1, expected = -1, far = Math.round(24 * u);
                for (int q = 0; q < far; q++) {
                    int x = Math.round(right ? r.right - 1 - q : r.left + q), y = Math.round(low ? r.bottom - 1 - q : r.top + q);
                    if (drawn < 0 && b.getPixel(x, y) >>> 24 > solid * 0.5f) drawn = q;
                    if (expected < 0 && inside.contains(x, y)) expected = q;
                }
                same &= Math.abs(drawn - expected) <= 2.5f * u;
                radii[i] = Math.min(0.5f * h, Math.max(0, drawn) / 0.293f) / (panel ? asked : h);
            }
            if (same) return OUTLINE;
            Path p = new Path();
            RectF wide = new RectF(r);
            wide.inset(-2.5f * u, -2.5f * u);
            p.addRoundRect(wide, eight(radii, panel ? asked : h, 2.5f * u), Path.Direction.CW);
            inside.setPath(p, all);
            for (int y = 0; y < b.getHeight(); y += 2) {
                for (int x = 0; x < b.getWidth(); x += 2) {
                    if (b.getPixel(x, y) >>> 24 > solid * 0.85f && !inside.contains(x, y)) return BOX;
                }
            }
            return radii;
        });
    }

    private static float[] eight(float[] share, float size, float more) {
        float[] out = new float[8];
        for (int i = 0; i < 8; i++) out[i] = share[i / 2] * size + more;
        return out;
    }

    private void ring(Canvas c, Skin skin, float r, int color) {
        float out = 1.75f * dp;
        box.inset(-out, -out);
        Path o;
        float[] shape = kind == RING ? OUTLINE : corners(skin, kind == PANEL);
        if (shape == OUTLINE) {
            o = skin.outline(box, r == 0 ? 0 : r + out);
        } else {
            o = new Path();
            o.addRoundRect(box, eight(shape, kind == PANEL ? radius : box.height() - 2 * out, out), Path.Direction.CW);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6.4f * dp);
        paint.setColor(Ui.INK);
        c.drawPath(o, paint);
        paint.setStrokeWidth(3.4f * dp);
        paint.setColor(color);
        c.drawPath(o, paint);
        box.inset(out, out);
    }
}
