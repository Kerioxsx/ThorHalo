package com.antonio.thorhalo.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.R;

/** Small view factory so every screen shares one look. */
final class Ui {
    static final int INK = 0xFF0B0B0D, PAPER = 0xFFF1EFEA, MUTED = 0xFFC4C1BA, LINE = 0x66F1EFEA,
            CARD = 0xD9101013, ALERT = 0xFFFFB4A8;

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static Typeface display(Context c) { return c.getResources().getFont(R.font.italiana); }

    static Typeface script(Context c) { return c.getResources().getFont(R.font.pinyon_script); }

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.SERIF);
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    static TextView body(Context c, CharSequence s) { return text(c, s, 15, PAPER); }

    static TextView note(Context c, CharSequence s) { return text(c, s, 13, MUTED); }

    /** Thin display-serif section heading with a four-point star. */
    static TextView heading(Context c, String s) {
        TextView t = new Heading(c);
        t.setText("\u2726  " + s.toUpperCase(java.util.Locale.ROOT));
        t.setTextSize(20);
        t.setTextColor(PAPER);
        t.setTypeface(display(c));
        t.setLetterSpacing(0.14f);
        t.setShadowLayer(dp(c, 8), 0, 0, 0x99FFFFFF);
        t.setPadding(dp(c, 6), dp(c, 26), dp(c, 6), dp(c, 10));
        t.setAccessibilityHeading(true);
        return t;
    }

    /** Glass in dp units; {@code glow} is the margin the halo occupies inside the view. */
    static Glass glass(Context c, int top, int bottom, int edge, float strokeDp, float radius, float glow, int glowAlpha) {
        return new Glass(top, bottom, edge, dp(c, strokeDp), dp(c, radius), dp(c, glow), glowAlpha);
    }

    private static GradientDrawable shape(Context c, int fill, int stroke, float strokeDp, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(dp(c, strokeDp), stroke);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    /** Glass whose focused state is obvious from arm's length. */
    static Drawable focusable(Context c, float radius, float glow) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},
                glass(c, 0xF0565664, 0xF02E2E38, 0xFFFFFFFF, 2.5f, radius, glow, 150));
        s.addState(new int[]{android.R.attr.state_pressed},
                glass(c, 0xF06A6A78, 0xF0454550, 0xFFFFFFFF, 1.5f, radius, glow, 110));
        s.addState(new int[]{}, glass(c, 0xB82C2C36, 0xD00E0E13, 0xB3FFFFFF, 1, radius, glow, 34));
        return s;
    }

    /** A focusable glass tile around a block of text. */
    static void tile(View v) {
        Context c = v.getContext();
        v.setFocusable(true);
        v.setDefaultFocusHighlightEnabled(false);
        v.setBackground(focusable(c, 16, 4));
        v.setPadding(dp(c, 20), dp(c, 16), dp(c, 20), dp(c, 16));
    }

    /** Rows of equally wide, equally tall cells; a short last row keeps the same cell width. */
    static void grid(LinearLayout into, int columns, java.util.List<? extends View> cells) {
        Context c = into.getContext();
        int gap = dp(c, 3);
        LinearLayout row = null;
        for (int i = 0; i < cells.size(); i++) {
            if (columns == 1) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.setMargins(0, gap, 0, gap);
                into.addView(cells.get(i), p);
                continue;
            }
            if (i % columns == 0) {
                row = new LinearLayout(c);
                row.setBaselineAligned(false);
                into.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.setMargins(gap, gap, gap, gap);
            row.addView(cells.get(i), p);
        }
        if (columns > 1) {
            for (int i = cells.size() % columns; i > 0 && i < columns; i++) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
                p.setMargins(gap, 0, gap, 0);
                row.addView(new View(c), p);
            }
        }
    }

    /** Section heading with a hairline that fades away to the right. */
    private static final class Heading extends TextView {
        private final android.graphics.Paint rule = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        Heading(Context c) { super(c); }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (getLayout() == null || getLineCount() != 1) return;
            float from = getPaddingLeft() + getLayout().getLineWidth(0) + dp(getContext(), 14);
            float to = getWidth() - getPaddingRight();
            if (to <= from) return;
            float y = getPaddingTop() + getLayout().getLineBaseline(0) - getTextSize() * 0.32f;
            rule.setShader(new android.graphics.LinearGradient(from, y, to, y, 0x80FFFFFF, 0x00FFFFFF,
                    android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRect(from, y, to, y + dp(getContext(), 1), rule);
        }
    }

    /** Outline only, for controls that already draw their own content. */
    static Drawable ring(Context c, float radius) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, shape(c, 0, 0xFFFFFFFF, 3, radius));
        s.addState(new int[]{}, shape(c, 0, 0, 0, radius));
        return s;
    }

    static Button button(Context c, String label, String tag, View.OnClickListener onClick) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTag(tag);
        b.setTextSize(15);
        b.setTextColor(PAPER);
        b.setTypeface(Typeface.SERIF);
        b.setStateListAnimator(null);
        b.setBackground(focusable(c, 26, 4));
        b.setMinHeight(dp(c, 52));
        b.setMinimumHeight(dp(c, 52));
        b.setMinWidth(dp(c, 72));
        b.setMinimumWidth(dp(c, 72));
        b.setPadding(dp(c, 18), dp(c, 10), dp(c, 18), dp(c, 10));
        b.setDefaultFocusHighlightEnabled(false);
        b.setOnClickListener(onClick);
        return b;
    }

    /** Solid white button for the one action that matters most in a section. */
    static Button primary(Context c, String label, String tag, View.OnClickListener onClick) {
        Button b = button(c, label, tag, onClick);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},
                glass(c, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF8C8C96, 4, 26, 4, 190));
        s.addState(new int[]{}, glass(c, 0xF2EDEBF2, 0xE6C6C3CE, 0xFFFFFFFF, 1, 26, 4, 70));
        b.setBackground(s);
        b.setTextColor(INK);
        return b;
    }

    /** A button that reads as on/off; easier to drive with a gamepad than a tiny switch. */
    static Button toggle(Context c, String label, boolean on, String tag, View.OnClickListener onClick) {
        Button b = button(c, (on ? "\u25C6 " : "\u25C7 ") + label + (on ? ": On" : ": Off"), tag, onClick);
        b.setSelected(on);
        return b;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(glass(c, 0x99333340, 0xC70C0C11, 0x99FFFFFF, 1, 22, 5, 38));
        l.setPadding(dp(c, 24), dp(c, 20), dp(c, 24), dp(c, 20));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(c, 4), 0, dp(c, 4));
        l.setLayoutParams(p);
        return l;
    }

    /** Lays buttons out in rows that wrap, so nothing is cut off on the small screen. */
    static ViewGroup flow(Context c, View... children) {
        Flow f = new Flow(c, dp(c, 6));
        for (View v : children) if (v != null) f.addView(v);
        f.setPadding(0, dp(c, 8), 0, 0);
        return f;
    }

    static final class Flow extends ViewGroup {
        private final int gap;

        Flow(Context c, int gap) { super(c); this.gap = gap; setClipToPadding(false); }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int max = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, row = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                v.measure(MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                if (x > 0 && x + v.getMeasuredWidth() > max) { x = 0; y += row + gap; row = 0; }
                x += v.getMeasuredWidth() + gap;
                row = Math.max(row, v.getMeasuredHeight());
            }
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), y + row + getPaddingTop() + getPaddingBottom());
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int max = r - l - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, row = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
                if (x > 0 && x + w > max) { x = 0; y += row + gap; row = 0; }
                v.layout(getPaddingLeft() + x, getPaddingTop() + y, getPaddingLeft() + x + w, getPaddingTop() + y + h);
                x += w + gap;
                row = Math.max(row, h);
            }
        }
    }

    static LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.gravity = Gravity.CENTER_VERTICAL;
        return p;
    }

    /** Four-point star with concave sides. */
    static void star(Canvas canvas, Paint paint, float x, float y, float r) {
        Path p = new Path();
        float k = r * 0.12f;
        p.moveTo(x, y - r);
        p.quadTo(x + k, y - k, x + r * 0.75f, y);
        p.quadTo(x + k, y + k, x, y + r);
        p.quadTo(x - k, y + k, x - r * 0.75f, y);
        p.quadTo(x - k, y - k, x, y - r);
        p.close();
        canvas.drawPath(p, paint);
    }

    /** Base for drawables that do not care about alpha or tint. */
    abstract static class Art extends Drawable {
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
