package com.antonio.thorhalo.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import com.antonio.thorhalo.theme.Theme;

/** A theme in miniature: its background art, its name in its own colours and its palette. */
final class ThemeSwatch extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme theme;
    private final boolean chosen;
    private Bitmap art;

    ThemeSwatch(Context c, Theme theme, boolean chosen) {
        super(c);
        this.theme = theme;
        this.chosen = chosen;
        setFocusable(true);
        setClickable(true);
        setSelected(chosen);
        setDefaultFocusHighlightEnabled(false);
        setBackground(Ui.focusable(c, 16, 3));
        int p = Ui.dp(c, 9);
        setPadding(p, p, p, p);
        setContentDescription(theme.name + " theme" + (chosen ? ", selected" : ""));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), resolveSize(Ui.dp(getContext(), 108), heightSpec));
    }

    @Override protected void onDraw(Canvas c) {
        Context x = getContext();
        int left = getPaddingLeft(), top = getPaddingTop();
        int w = getWidth() - left - getPaddingRight(), h = getHeight() - top - getPaddingBottom();
        if (w <= 0 || h <= 0) return;
        if (art == null || art.getWidth() != w || art.getHeight() != h) {
            // Drawn at twice the size and scaled down, so it looks like the full backdrop.
            art = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas into = new Canvas(art);
            into.scale(0.5f, 0.5f);
            Backdrop full = new Backdrop(theme);
            full.setBounds(0, 0, w * 2, h * 2);
            full.draw(into);
        }
        RectF pane = new RectF(left, top, left + w, top + h);
        float radius = Ui.dp(x, 10);
        Path clip = new Path();
        clip.addRoundRect(pane, radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        c.drawBitmap(art, left, top, null);

        // A card strip in the theme's own glass, over its ink so the name always reads.
        float strip = top + h - Ui.dp(x, 40);
        paint.setColor(Ui.alpha(theme.ink, 0xC0));
        c.drawRect(left, strip, left + w, top + h, paint);
        paint.setColor(theme.cardBottom);
        c.drawRect(left, strip, left + w, top + h, paint);

        paint.setColor(theme.text);
        paint.setTypeface(Ui.display(x));
        paint.setFakeBoldText(true);
        paint.setTextSize(Ui.dp(x, 14));
        String name = (chosen ? "\u2726 " : "") + theme.name;
        float room = w - Ui.dp(x, 12), measured = paint.measureText(name);
        if (measured > room) paint.setTextSize(paint.getTextSize() * room / measured);
        c.drawText(name, left + Ui.dp(x, 6), strip + Ui.dp(x, 18), paint);

        int[] palette = {theme.text, theme.muted, theme.accent, theme.alert};
        float dot = Ui.dp(x, 5);
        for (int i = 0; i < palette.length; i++) {
            float cx = left + Ui.dp(x, 11) + i * Ui.dp(x, 14), cy = strip + Ui.dp(x, 30);
            paint.setColor(palette[i]);
            c.drawCircle(cx, cy, dot, paint);
        }
        c.restore();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(x, chosen ? 2 : 1));
        paint.setColor(chosen ? theme.accent : theme.edge);
        c.drawRoundRect(pane, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
