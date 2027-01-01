package com.antonio.thorhalo.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.antonio.thorhalo.theme.Kit;
import com.antonio.thorhalo.theme.Skin;
import com.antonio.thorhalo.theme.Skins;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Small view factory so every screen shares one look. */
final class Ui {
    /** The loaded theme and its colours. Angel until {@link #load} is called. */
    static Theme THEME = Themes.ANGEL;
    static boolean LIGHT;
    static int INK = 0xFF0B0B0D, PAPER = 0xFFF1EFEA, MUTED = 0xFFC4C1BA, LINE = 0x66F1EFEA,
            CARD = 0xD9101013, ALERT = 0xFFFFB4A8,
            /** Graphs, gauges and highlights. */
            ACCENT = 0xFFF1EFEA,
            /** The ring around whatever the gamepad is on. */
            FOCUS = 0xFFFFFFFF;
    /** The theme's material, shapes, emblems and fonts, and what it draws with. Null until {@link #load}. */
    static Skin SKIN = Skins.of(THEME);
    static Kit KIT;

    private Ui() {}

    /** Reads the chosen theme. Call before building any views. */
    static void load(Context c) {
        Theme t = Themes.current(c);
        THEME = t;
        SKIN = Skins.of(t);
        KIT = new Kit(c, c.getResources().getDisplayMetrics().density / 2);
        LIGHT = t.light;
        INK = 0xFF000000 | t.ink;
        PAPER = t.text;
        MUTED = t.muted;
        LINE = alpha(t.text, 0x66);
        CARD = alpha(over(t.cardBottom, t.ink), 0xD9);
        ALERT = t.alert;
        ACCENT = 0xFF000000 | t.accent;
        // The accent is the theme's own, but only a ring that stands out is any use.
        FOCUS = contrast(ACCENT, INK) >= 4.5f ? ACCENT : 0xFF000000 | t.text;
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

    static float contrast(int a, int b) {
        float x = Color.luminance(0xFF000000 | a), y = Color.luminance(0xFF000000 | b);
        return (Math.max(x, y) + 0.05f) / (Math.min(x, y) + 0.05f);
    }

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

    /** Dialog builder whose panel, writing, lists and buttons follow the theme. */
    static AlertDialog.Builder dialog(Context context) {
        return new AlertDialog.Builder(context) {
            @Override public AlertDialog.Builder setItems(CharSequence[] items, DialogInterface.OnClickListener l) {
                return setAdapter(new ArrayAdapter<CharSequence>(context, 0, items) {
                    @Override public View getView(int i, View old, ViewGroup parent) {
                        TextView t = old instanceof TextView ? (TextView) old : text(context, "", 16, PAPER);
                        t.setText(items[i]);
                        t.setGravity(Gravity.CENTER_VERTICAL);
                        t.setMinHeight(dp(context, 50));
                        t.setPadding(dp(context, 24), dp(context, 10), dp(context, 24), dp(context, 10));
                        return t;
                    }
                }, l);
            }

            @Override public AlertDialog create() {
                AlertDialog d = super.create();
                d.create();
                Window w = d.getWindow();
                if (w == null) return d;
                w.setBackgroundDrawable(new InsetDrawable(new Glass(context, Glass.DIALOG, 20, 6), dp(context, 12)));
                dress(w.getDecorView());
                if (d.getListView() != null) {
                    d.getListView().setDivider(null);
                    d.getListView().setSelector(new Glass(context, Glass.RING, 10, 5));
                    d.getListView().setDrawSelectorOnTop(true);
                }
                return d;
            }
        };
    }

    /** Puts the theme's fonts and colours on the system's own dialog views. */
    private static void dress(View v) {
        Context c = v.getContext();
        if (v instanceof Pill || v instanceof Label) return;
        if (v instanceof Button) {
            pill((Button) v, false);
            ViewGroup.LayoutParams p = v.getLayoutParams();
            if (p instanceof ViewGroup.MarginLayoutParams) ((ViewGroup.MarginLayoutParams) p).setMarginStart(dp(c, 2));
            ((View) v.getParent()).setPadding(dp(c, 10), dp(c, 10), dp(c, 10), dp(c, 10));
        } else if (v instanceof TextView) {
            TextView t = (TextView) v;
            t.setTextColor(PAPER);
            if (t.getId() == c.getResources().getIdentifier("alertTitle", "id", "android")) {
                t.setSingleLine(false);
                t.setMaxLines(3);
                t.setTypeface(SKIN.title(KIT));
                t.setAllCaps(SKIN.upperTitles);
                t.setTextSize(21 * SKIN.titleScale);
            } else {
                t.setTypeface(SKIN.body(KIT));
                t.setTextSize(15 * SKIN.bodyScale);
                t.setText(mark(t.getText(), false));
            }
            if (t instanceof EditText) {
                t.setHintTextColor(MUTED);
                t.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
                t.setHighlightColor(alpha(ACCENT, 0x66));
                t.setTextCursorDrawable(null);
            }
        } else if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) dress(((ViewGroup) v).getChildAt(i));
        }
    }

    /** The pane behind a card. */
    static Glass pane(Context c) { return new Glass(c, Glass.PANEL, 22, Glass.MARGIN); }

    /** The bar that holds the tabs. */
    static Glass barPane(Context c) { return new Glass(c, Glass.PANEL, 26, 2); }

    /** A button's focused look. */
    static Glass focusPane(Context c, float radius, float glow) {
        return new Glass(c, Glass.FOCUS, radius, Glass.MARGIN);
    }

    /** A very quiet cell inside a card. */
    static Glass faint(Context c, float radius) { return new Glass(c, Glass.FAINT, radius, 1); }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static Typeface display(Context c) { return SKIN.title(KIT == null ? new Kit(c, 1) : KIT); }

    static Typeface script(Context c) { return display(c); }

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new Label(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    static TextView body(Context c, CharSequence s) { return text(c, s, 15, PAPER); }

    static TextView note(Context c, CharSequence s) { return text(c, s, 13, MUTED); }

    /** Section heading: the theme's crest, its title font and a rule that fades away to the right. */
    static TextView heading(Context c, String s) {
        TextView t = new Heading(c);
        t.setText("\u2726  " + s);
        t.setTextSize(21);
        t.setTextColor(PAPER);
        t.setTypeface(display(c), Typeface.BOLD);
        t.setPadding(dp(c, 6), dp(c, 24), dp(c, 6), dp(c, 8));
        t.setAccessibilityHeading(true);
        return t;
    }

    /** A button in its active look, or its focused one when the rim is heavy. */
    static Glass glass(Context c, int top, int bottom, int edge, float strokeDp, float radius, float glow, int glowAlpha) {
        return new Glass(c, strokeDp >= 2 ? Glass.FOCUS : Glass.ACTIVE, radius, Glass.MARGIN);
    }

    /** A button background that follows pressed, selected and focused. */
    static Drawable focusable(Context c, float radius, float glow) {
        return new Glass(c, Glass.BUTTON, radius, Glass.MARGIN);
    }

    /** A focusable glass tile around a block of text. */
    static void tile(View v) {
        Context c = v.getContext();
        v.setFocusable(true);
        v.setDefaultFocusHighlightEnabled(false);
        v.setBackground(new Glass(c, Glass.PANEL, 16, Glass.MARGIN));
        v.setPadding(dp(c, 20), dp(c, 16), dp(c, 20), dp(c, 16));
    }

    /** Rows of equally wide, equally tall cells; a short last row keeps the same cell width. */
    static void grid(LinearLayout into, int columns, java.util.List<? extends View> cells) {
        Context c = into.getContext();
        int gap = dp(c, 2);
        into.setClipChildren(false);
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
                row.setClipChildren(false);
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

    /** Text in the theme's body font, or its title font once {@link #display} is set on it. */
    private static class Label extends TextView {
        private boolean title, loose;

        Label(Context c) {
            super(c);
            setTypeface(SKIN.body(KIT));
            slant(this);
        }

        @Override public void setText(CharSequence s, BufferType type) { super.setText(mark(s, false), type); }

        @Override public void setTextSize(float sp) {
            super.setTextSize(sp * (title ? SKIN.titleScale : SKIN.bodyScale));
        }

        /** Title fonts are never thickened by the system; most are drawn heavy already. */
        @Override public void setTypeface(Typeface f, int style) {
            if (f == null || f != display(getContext())) {
                super.setTypeface(f, style);
                return;
            }
            super.setTypeface(f);
            if (title) return;
            title = true;
            // Joined letters such as fi are often missing from decorated fonts.
            setFontFeatureSettings("'liga' 0");
            setTextSize(TypedValue.COMPLEX_UNIT_PX, getTextSize() / SKIN.bodyScale * SKIN.titleScale);
            setAllCaps(SKIN.upperTitles);
        }

        /** Writing straight on the photo gets a plate in the background colour, in the theme's shape. */
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            loose = false;
            for (View v = this; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
                if (v.getBackground() instanceof Glass) return;
                if (v.getBackground() instanceof Backdrop) {
                    loose = true;
                    break;
                }
            }
            if (!loose) return;
            int x = dp(getContext(), 14), y = dp(getContext(), 5);
            setPadding(Math.max(getPaddingLeft(), x), Math.max(getPaddingTop(), y),
                    Math.max(getPaddingRight(), x), Math.max(getPaddingBottom(), y));
        }

        @Override protected void onDraw(Canvas canvas) {
            Layout l = getLayout();
            if (loose && l != null && length() > 0) {
                float left = Float.MAX_VALUE, right = 0, d = getResources().getDisplayMetrics().density;
                for (int i = 0; i < l.getLineCount(); i++) {
                    left = Math.min(left, l.getLineLeft(i));
                    right = Math.max(right, l.getLineRight(i));
                }
                float x = getPaddingLeft(), y = getExtendedPaddingTop();
                RectF r = new RectF(x + left - 9 * d, y - 2 * d, x + right + 9 * d, y + l.getHeight() + 2 * d);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(alpha(INK, 0xD4));
                canvas.drawPath(SKIN.outline(r, 10 * d * SKIN.corner), p);
            }
            super.onDraw(canvas);
        }
    }

    private static final class Heading extends Label {
        private final Paint rule = new Paint(Paint.ANTI_ALIAS_FLAG);

        Heading(Context c) { super(c); }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (getLayout() == null || getLineCount() != 1) return;
            float d = getResources().getDisplayMetrics().density;
            float from = getPaddingLeft() + getLayout().getLineWidth(0) + 18 * d;
            float to = getWidth() - getPaddingRight();
            if (to <= from) return;
            float y = getPaddingTop() + getLayout().getLineBaseline(0) - getTextSize() * 0.32f;
            rule.setShader(new LinearGradient(from, y, to, y, ACCENT, alpha(ACCENT, 0), Shader.TileMode.CLAMP));
            // The rule is made of the same marks as the theme's gauge.
            switch (SKIN.gauge) {
                case DOTS:
                    for (float x = from; x < to; x += 9 * d) canvas.drawCircle(x, y, 1.6f * d, rule);
                    break;
                case BLOCKS:
                    for (float x = from; x < to; x += 10 * d) canvas.drawRect(x, y - 2 * d, x + 6 * d, y + 2 * d, rule);
                    break;
                case SEGMENTS:
                    for (float x = from; x < to; x += 7 * d) canvas.drawRect(x, y - 4 * d, x + 2 * d, y + 4 * d, rule);
                    break;
                case BAR:
                    canvas.drawRect(from, y - 1.5f * d, to, y + 1.5f * d, rule);
                    break;
                case DIAL:
                    canvas.drawRect(from, y - 2 * d, to, y - d, rule);
                    canvas.drawRect(from, y + d, to, y + 2 * d, rule);
                    break;
                default:
                    canvas.drawRect(from, y - d / 2, to, y + d / 2, rule);
            }
        }
    }

    // ---------------------------------------------------------------- emblems in text

    private static final Map<String, Float> RATIOS = new ConcurrentHashMap<>();

    /** Height of an emblem for a width of one. */
    static float ratio(String name) {
        return RATIOS.computeIfAbsent(name, n -> {
            int id = KIT.context.getResources().getIdentifier(n, "drawable", KIT.context.getPackageName());
            Drawable d = id == 0 ? null : KIT.context.getDrawable(id);
            return d == null || d.getIntrinsicWidth() <= 0 ? 1f : d.getIntrinsicHeight() / (float) d.getIntrinsicWidth();
        });
    }

    /** Draws the theme's crest inside a square of the given size; a plain star when it has none. */
    static void crest(Canvas c, float x, float y, float size, int tint) {
        boolean own = draws(SKIN, "crest");
        if (KIT == null || SKIN.crest == null && !own) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(tint);
            star(c, p, x, y, size / 2);
            return;
        }
        // A full-colour emblem that would vanish into an active button becomes a silhouette in the writing's colour.
        boolean lost = (own || !SKIN.tintEmblems) && SKIN.crest != null && tint == SKIN.onButton(Skin.ON, THEME)
                && contrast(tone(SKIN.crest), tone("")) < 2.6f;
        if (lost && KIT.emblem(c, SKIN.crest, x, y, Math.min(size, size / ratio(SKIN.crest)), false, tint, 255)) return;
        float wide = SKIN.crest == null ? size : Math.min(size, size / ratio(SKIN.crest));
        if (own) SKIN.crest(c, x, y, wide, 255, KIT, THEME);
        else if (!KIT.emblem(c, SKIN.crest, x, y, wide, false, SKIN.tintEmblems ? tint : 0, 255)) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(tint);
            star(c, p, x, y, size / 2);
        }
    }

    private static final Map<String, Integer> TONES = new ConcurrentHashMap<>();

    /** An emblem's average colour, or the active button's for an empty name. */
    private static int tone(String name) {
        return TONES.computeIfAbsent(THEME.id + name, key -> {
            Bitmap b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
            if (name.isEmpty()) SKIN.button(new Canvas(b), new RectF(-40, -10, 64, 34), Skin.ON, KIT, THEME);
            else KIT.emblem(new Canvas(b), name, 12, 12, 24, false, 0, 255);
            long red = 0, green = 0, blue = 0, all = 1;
            for (int i = 0; i < 576; i++) {
                int p = b.getPixel(i % 24, i / 24), a = p >>> 24;
                red += a * ((p >> 16) & 255);
                green += a * ((p >> 8) & 255);
                blue += a * (p & 255);
                all += a;
            }
            return Color.rgb((int) (red / all), (int) (green / all), (int) (blue / all));
        });
    }

    private static final Map<String, Boolean> OWN = new ConcurrentHashMap<>();

    /** Whether a skin replaces one of the emblem methods, and so may draw without a picture name. */
    static boolean draws(Skin s, String method) {
        return OWN.computeIfAbsent(s.getClass().getName() + method, k -> {
            for (Class<?> c = s.getClass(); c != Skin.class && c != null; c = c.getSuperclass()) {
                for (java.lang.reflect.Method m : c.getDeclaredMethods()) if (m.getName().equals(method)) return true;
            }
            return false;
        });
    }

    /** Every star in the app's wording is shown as the theme's crest. */
    private static CharSequence mark(CharSequence s, boolean button) {
        if (s == null || KIT == null || s.toString().indexOf('\u2726') < 0) return s;
        SpannableString out = new SpannableString(s);
        for (Object old : out.getSpans(0, out.length(), Crest.class)) out.removeSpan(old);
        for (int i = 0; i < out.length(); i++) {
            if (out.charAt(i) == '\u2726') out.setSpan(new Crest(button), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return out;
    }

    private static final class Crest extends ReplacementSpan {
        private final boolean button;

        Crest(boolean button) { this.button = button; }

        @Override public int getSize(Paint p, CharSequence s, int a, int b, Paint.FontMetricsInt fm) {
            return Math.round(p.getTextSize() * 1.15f);
        }

        /** On a button the crest takes the writing's colour, since the button may be the accent itself. */
        @Override public void draw(Canvas c, CharSequence s, int a, int b, float x, int top, int y, int bottom, Paint p) {
            float e = p.getTextSize();
            crest(c, x + e * 0.575f, y - e * 0.34f, e * 1.1f, button ? p.getColor() : ACCENT);
        }
    }

    // ---------------------------------------------------------------- buttons

    /** Slanted and script letters reach past their own width; a shadow that is never painted widens the clip. */
    private static void slant(TextView t) {
        t.setShadowLayer(dp(t.getContext(), 8), 0, 0, 0);
        t.getPaint().clearShadowLayer();
    }

    /** Outline only, for controls that already draw their own content. */
    static Drawable ring(Context c, float radius) { return new Glass(c, Glass.RING, radius, Glass.MARGIN); }

    private static class Pill extends Button {
        Pill(Context c) {
            super(c);
            slant(this);
        }

        @Override public void setText(CharSequence s, BufferType type) { super.setText(mark(s, true), type); }

        @Override public void setTextSize(float sp) { super.setTextSize(sp * SKIN.bodyScale); }
    }

    /** A page tab: title font, sized to fit, with its own background in every state. */
    private static final class Tab extends Pill {
        private boolean coloured;

        Tab(Context c) { super(c); }

        @Override public void setBackground(Drawable d) {
            if (d instanceof Glass) super.setBackground(d);
        }

        @Override public void setPadding(int l, int t, int r, int b) {
            int p = dp(getContext(), 18);
            super.setPadding(Math.max(l, p), t, Math.max(r, p), b);
        }

        @Override public void setTypeface(Typeface f, int style) {
            super.setTypeface(f);
            setAllCaps(SKIN.upperTitles);
            coloured = coloured(f);
            setFontFeatureSettings("'liga' 0");
        }

        /** One line always. The crest gives way when a wide font needs its room. */
        @Override public void setText(CharSequence s, BufferType type) {
            String label = s == null ? "" : s.toString();
            if (label.startsWith("\u2726 ") && KIT != null) {
                Paint p = new Paint();
                p.setTypeface(SKIN.title(KIT));
                p.setTextSize(9.5f * getResources().getDisplayMetrics().density);
                int wide = getWidth() > 0 ? getWidth() : dp(getContext(), 105);
                String shown = SKIN.upperTitles ? label.toUpperCase(java.util.Locale.ROOT) : label;
                float need = p.measureText(shown, 1, shown.length()) + p.getTextSize() * 1.15f;
                if (need > wide - getPaddingLeft() - getPaddingRight()) label = label.substring(2);
            }
            super.setText(label.replace(' ', '\u00A0'), type);
        }

        /** Letters that carry their own colours can vanish on the active button, so it uses the plain bold. */
        @Override public void setSelected(boolean on) {
            super.setSelected(on);
            if (coloured) super.setTypeface(on ? SKIN.bold(KIT) : SKIN.title(KIT));
        }

        private static boolean coloured(Typeface f) {
            Bitmap b = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
            Paint p = new Paint();
            p.setTypeface(f);
            p.setTextSize(36);
            new Canvas(b).drawText("HM", 2, 34, p);
            for (int i = 0; i < 1600; i++) if ((b.getPixel(i % 40, i / 40) & 0xFFFFFF) != 0) return true;
            return false;
        }

        @Override public void setAutoSizeTextTypeUniformWithConfiguration(int min, int max, int step, int unit) {
            int top = Math.max(min + 1, Math.round(max * SKIN.titleScale));
            super.setAutoSizeTextTypeUniformWithConfiguration(Math.min(7, min), top, step, unit);
        }
    }

    private static void pill(Button b, boolean primary) {
        Context c = b.getContext();
        b.setAllCaps(false);
        b.setTextSize(b instanceof Pill ? 15 : 15 * SKIN.bodyScale);
        b.setTypeface(SKIN.bold(KIT));
        int on = SKIN.onButton(Skin.ON, THEME);
        b.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_pressed},
                {android.R.attr.state_selected}, {android.R.attr.state_focused}, {}},
                new int[]{SKIN.onButton(Skin.PRESSED, THEME), on, primary ? on : SKIN.onButton(Skin.FOCUSED, THEME),
                        primary ? on : SKIN.onButton(Skin.NORMAL, THEME)}));
        b.setStateListAnimator(null);
        b.setBackground(new Glass(c, primary ? Glass.PRIMARY : Glass.BUTTON, 26, Glass.MARGIN));
        b.setMinHeight(dp(c, 54));
        b.setMinimumHeight(dp(c, 54));
        b.setMinWidth(dp(c, 76));
        b.setMinimumWidth(dp(c, 76));
        b.setPadding(dp(c, 22), dp(c, 10), dp(c, 22), dp(c, 10));
        b.setDefaultFocusHighlightEnabled(false);
    }

    static Button button(Context c, String label, String tag, View.OnClickListener onClick) {
        Button b = tag != null && tag.matches("tab\\d") ? new Tab(c) : new Pill(c);
        b.setText(label);
        b.setTag(tag);
        pill(b, false);
        b.setOnClickListener(onClick);
        return b;
    }

    /** Filled button for the one action that matters most in a section. */
    static Button primary(Context c, String label, String tag, View.OnClickListener onClick) {
        Button b = button(c, label, tag, onClick);
        pill(b, true);
        return b;
    }

    // ---------------------------------------------------------------- sliders

    /** Gives a seek bar the theme's groove, fill and knob. */
    static void slider(SeekBar bar) {
        Context c = bar.getContext();
        bar.setBackground(ring(c, 14));
        bar.setProgressTintList(null);
        bar.setThumbTintList(null);
        bar.setProgressDrawable(new Track(dp(c, 12)));
        bar.setMinHeight(dp(c, 12));
        bar.setMaxHeight(dp(c, 12));
        bar.setSplitTrack(false);
        bar.setThumb(new Knob(dp(c, 30)));
        bar.setThumbOffset(dp(c, 15));
        bar.setPadding(dp(c, 24), dp(c, 8), dp(c, 24), dp(c, 8));
    }

    private static final class Track extends Art {
        private final int tall;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Track(int tall) { this.tall = tall; }

        @Override public int getIntrinsicHeight() { return tall; }

        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

        @Override protected boolean onLevelChange(int level) {
            invalidateSelf();
            return true;
        }

        @Override public void draw(Canvas c) {
            RectF r = new RectF(getBounds());
            if (r.width() <= 0) return;
            float f = getLevel() / 10000f;
            boolean round = SKIN.gauge == Skin.Gauge.DOTS;
            if (round || SKIN.gauge == Skin.Gauge.BLOCKS || SKIN.gauge == Skin.Gauge.SEGMENTS) {
                int n = SKIN.gauge == Skin.Gauge.SEGMENTS ? 32 : 20;
                float step = r.width() / n, gap = step * (SKIN.gauge == Skin.Gauge.BLOCKS ? 0.2f : 0.45f);
                for (int i = 0; i < n; i++) {
                    boolean lit = i < Math.round(f * n);
                    paint.setColor(lit ? ACCENT : alpha(PAPER, 0x48));
                    float x = r.left + i * step;
                    if (round) c.drawCircle(x + step / 2, r.centerY(), r.height() * (lit ? 0.36f : 0.24f), paint);
                    else c.drawRect(x + gap / 2, r.top, x + step - gap / 2, r.bottom, paint);
                }
                return;
            }
            SKIN.button(c, r, Skin.NORMAL, KIT, THEME);
            if (f <= 0) return;
            r.right = r.left + Math.max(r.height(), r.width() * f);
            SKIN.button(c, r, Skin.ON, KIT, THEME);
        }
    }

    private static final class Knob extends Art {
        private final int size;

        Knob(int size) { this.size = size; }

        @Override public int getIntrinsicWidth() { return size; }

        @Override public int getIntrinsicHeight() { return size; }

        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

        @Override public void draw(Canvas c) {
            float x = getBounds().exactCenterX(), y = getBounds().exactCenterY(), r = size * 0.44f;
            // Opaque underneath, so the track does not show through a glass knob.
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(over(THEME.cardBottom, INK));
            c.drawCircle(x, y, r * 0.9f, p);
            SKIN.orb(c, x, y, r, false, KIT, THEME);
            crest(c, x, y, r * 1.05f, SKIN.onButton(Skin.NORMAL, THEME));
        }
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
        l.setClipChildren(false);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(pane(c));
        l.setPadding(dp(c, 24), dp(c, 20), dp(c, 24), dp(c, 20));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(c, 2), 0, dp(c, 2));
        l.setLayoutParams(p);
        return l;
    }

    /** Lays buttons out in rows that wrap, so nothing is cut off on the small screen. */
    static ViewGroup flow(Context c, View... children) {
        Flow f = new Flow(c, dp(c, 2));
        for (View v : children) if (v != null) f.addView(v);
        f.setPadding(0, dp(c, 8), 0, 0);
        return f;
    }

    static final class Flow extends ViewGroup {
        private final int gap;

        Flow(Context c, int gap) { super(c); this.gap = gap; setClipToPadding(false); setClipChildren(false); }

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
