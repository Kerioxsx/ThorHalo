package com.antonio.thorhalo.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.antonio.thorhalo.R;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;

/** Small view factory so every screen shares one look. */
final class Ui {
    /** The loaded theme and its colours. Angel until {@link #load} is called. */
    static Theme THEME = Themes.ANGEL;
    static boolean LIGHT;
    static int INK = 0xFF0B0B0D, PAPER = 0xFFF1EFEA, MUTED = 0xFFC4C1BA, LINE = 0x66F1EFEA,
            CARD = 0xD9101013, ALERT = 0xFFFFB4A8,
            /** Graphs, gauges and highlights; the same as PAPER on Angel. */
            ACCENT = 0xFFF1EFEA, HALO = 0xFFF4F2FF;

    private Ui() {}

    /** Reads the chosen theme. Call before building any views. */
    static void load(Context c) {
        Theme t = Themes.current(c);
        boolean angel = t.art == null;
        THEME = t;
        LIGHT = t.light;
        INK = t.ink;
        PAPER = t.text;
        MUTED = t.muted;
        LINE = alpha(t.text, 0x66);
        CARD = alpha(over(t.cardBottom, t.ink), 0xD9);
        ALERT = t.alert;
        ACCENT = angel ? t.text : t.accent;
        HALO = angel ? 0xFFF4F2FF : t.accent;
    }

    /** Window background and system bars, with dark bar icons on light themes. Call after setContentView. */
    static void window(Activity a) {
        Window w = a.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(INK));
        w.setStatusBarColor(INK);
        w.setNavigationBarColor(INK);
        WindowInsetsController c = w.getDecorView().getWindowInsetsController();
        int icons = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (c != null) c.setSystemBarsAppearance(LIGHT ? icons : 0, icons);
    }

    private static boolean angel() { return THEME.art == null; }

    static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    /** {@code b} mixed into {@code a} by {@code f}; the result is opaque. */
    static int mix(int a, int b, float f) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            out |= Math.round(x + (y - x) * f) << shift;
        }
        return out;
    }

    /** A translucent colour as it appears over an opaque one. */
    static int over(int top, int under) { return mix(under, top, (top >>> 24) / 255f); }

    /** Near-black or white, whichever reads on the given fill. */
    static int on(int fill) {
        int l = (((fill >> 16) & 255) * 299 + ((fill >> 8) & 255) * 587 + (fill & 255) * 114) / 1000;
        return l > 140 ? 0xFF101014 : 0xFFFFFFFF;
    }

    /** Dialog builder whose panel follows the theme. */
    static AlertDialog.Builder dialog(Context context) {
        return new AlertDialog.Builder(context) {
            @Override public AlertDialog create() {
                AlertDialog d = super.create();
                if (!angel() && d.getWindow() != null) {
                    GradientDrawable panel = new GradientDrawable();
                    panel.setColor(over(THEME.cardTop, INK));
                    panel.setStroke(dp(context, 1), over(THEME.edge, INK));
                    panel.setCornerRadius(dp(context, 12));
                    d.getWindow().setBackgroundDrawable(new InsetDrawable(panel, dp(context, 16)));
                }
                return d;
            }
        };
    }

    /** The pane behind a card. */
    static Glass pane(Context c) {
        return angel() ? glass(c, 0x99333340, 0xC70C0C11, 0x99FFFFFF, 1, 22, 5, 38)
                : glass(c, THEME.cardTop, THEME.cardBottom, THEME.edge, 1, 22, 5, 38);
    }

    /** The glass bar that holds the tabs. */
    static Glass barPane(Context c) {
        return angel() ? glass(c, 0x80333340, 0xB30C0C11, 0x80FFFFFF, 1, 30, 3, 30)
                : glass(c, THEME.cardTop, THEME.cardBottom, THEME.edge, 1, 30, 3, 30);
    }

    /** Focus: a dark tint and heavy text-coloured rim on light themes, a lifted tint on dark ones. */
    static Glass focusPane(Context c, float radius, float glow) {
        int fill = alpha(mix(over(THEME.cardTop, INK), THEME.accent, LIGHT ? 0.22f : 0.3f), 0xF0);
        return glass(c, fill, fill, PAPER, LIGHT ? 3 : 2.5f, radius, glow, 150);
    }

    /** A very quiet cell inside a card. */
    static Glass faint(Context c, int top, int bottom, int edge, float radius) {
        if (!angel()) {
            top = alpha(PAPER, top >>> 24);
            bottom = alpha(PAPER, bottom >>> 24);
            edge = alpha(PAPER, edge >>> 24);
        }
        return glass(c, top, bottom, edge, 1, radius, 0, 0);
    }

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
        if (!LIGHT) t.setShadowLayer(dp(c, 8), 0, 0, angel() ? 0x99FFFFFF : alpha(ACCENT, 0x99));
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
        if (angel()) {
            s.addState(new int[]{android.R.attr.state_focused},
                    glass(c, 0xF0565664, 0xF02E2E38, 0xFFFFFFFF, 2.5f, radius, glow, 150));
            s.addState(new int[]{android.R.attr.state_pressed},
                    glass(c, 0xF06A6A78, 0xF0454550, 0xFFFFFFFF, 1.5f, radius, glow, 110));
            s.addState(new int[]{}, glass(c, 0xB82C2C36, 0xD00E0E13, 0xB3FFFFFF, 1, radius, glow, 34));
        } else {
            int pressed = alpha(mix(over(THEME.cardTop, INK), THEME.accent, LIGHT ? 0.32f : 0.4f), 0xF0);
            s.addState(new int[]{android.R.attr.state_focused}, focusPane(c, radius, glow));
            s.addState(new int[]{android.R.attr.state_pressed},
                    glass(c, pressed, pressed, PAPER, 1.5f, radius, glow, 110));
            s.addState(new int[]{}, glass(c, THEME.cardTop, THEME.cardBottom, THEME.edge, 1, radius, glow, 34));
        }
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
            rule.setShader(new android.graphics.LinearGradient(from, y, to, y,
                    angel() ? 0x80FFFFFF : alpha(PAPER, 0x80), angel() ? 0x00FFFFFF : alpha(PAPER, 0),
                    android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRect(from, y, to, y + dp(getContext(), 1), rule);
        }
    }

    /** Outline only, for controls that already draw their own content. */
    static Drawable ring(Context c, float radius) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, shape(c, 0, angel() ? 0xFFFFFFFF : PAPER, 3, radius));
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
        if (angel()) {
            s.addState(new int[]{android.R.attr.state_focused},
                    glass(c, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF8C8C96, 4, 26, 4, 190));
            s.addState(new int[]{}, glass(c, 0xF2EDEBF2, 0xE6C6C3CE, 0xFFFFFFFF, 1, 26, 4, 70));
            b.setTextColor(INK);
        } else {
            int fill = alpha(ACCENT, 0xFF);
            s.addState(new int[]{android.R.attr.state_focused}, glass(c, fill, fill, PAPER, 4, 26, 4, 190));
            s.addState(new int[]{}, glass(c, fill, alpha(fill, 0xE6), THEME.edge, 1, 26, 4, 70));
            b.setTextColor(on(fill));
        }
        b.setBackground(s);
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
        l.setBackground(pane(c));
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
