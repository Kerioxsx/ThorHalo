package com.antonio.thorhalo.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import com.antonio.thorhalo.hud.DashActions;
import com.antonio.thorhalo.hud.DashState;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The bottom-screen dashboard. Everything is drawn here, in "units" where the smaller fit of
 * 1240x1080 is one screen; the layout stretches along whichever side has room to spare.
 */
public final class DashView extends View {
    private static final int HOME = 0, MODE = 1, TASKS = 2, PRESETS = 3, STATS = 4, EDIT = 5;
    private static final String[] NAV = {"Mode", "Tasks", "Home", "Presets", "Stats", "Edit"};
    private static final int[] NAV_PAGE = {MODE, TASKS, HOME, PRESETS, STATS, EDIT};
    private static final float M = 32, GAP = 28, NAV_H = 176, TOP = 84;
    private static final long CONFIRM_MS = 3000, SAMPLE_MS = 900;
    private static final int HISTORY = 60;
    /** Quick-toggle order until the user moves one; ids not listed follow in their own order. */
    private static final List<String> DEFAULT_ORDER = java.util.Arrays.asList(
            "focus", "performance", "fan", "clean", "stick_led", "direct_power", "controller");

    /** A tappable area, rebuilt on every draw and matched by key between finger down and up. */
    private static final class Hit {
        final String key;
        final RectF r;
        final Runnable action;
        Hit(String key, RectF r, Runnable action) { this.key = key; this.r = r; this.action = action; }
    }

    private static final class Slide {
        final int which;
        final RectF r;
        Slide(int which, RectF r) { this.which = which; this.r = r; }
    }

    private final DashActions actions;
    private final SharedPreferences prefs;
    private final Set<String> hidden;
    private final Typeface display, serif = Typeface.SERIF;
    private final Typeface serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD);
    private final Typeface scriptFace;
    private final Backdrop backdrop = new Backdrop();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final List<Hit> hits = new ArrayList<>();
    private final List<Slide> slides = new ArrayList<>();
    private final float[][] history = new float[3][HISTORY];
    private int samples;
    private long lastSample;

    private DashState s = new DashState();
    private float unit = 1, w = 1240, h = 1080;
    private int page = HOME, tilePage;

    private Hit pressed;
    /** 0..1 progress of the page slide; 1 means settled. */
    private float enter = 1, enterFrom = 1;
    private android.animation.ValueAnimator pageAnim, tileAnim;
    /** Horizontal offset of the tile page while a finger drags it or it settles. */
    private float tileShift;
    private float downX, downY, lastY;
    private boolean scrolling, swiped;
    private Slide dragging;
    private float dragValue;
    private final float[] held = new float[DashActions.FAN_SPEED_SLIDER + 1];
    private final long[] heldUntil = new long[DashActions.FAN_SPEED_SLIDER + 1];
    private final RectF scrollArea = new RectF(), tileArea = new RectF();
    private float scroll, maxScroll;
    private String confirmKey;
    private boolean locked, fahrenheit, spanish;
    private Theme theme;
    /**
     * Colour roles. hi: strong writing. paper: plain writing. soft, dim: quieter writing. solid: filled
     * controls, with ink on top. lively: gauges and glows. line, deco: tints, used with their own alpha.
     */
    private int hi, paper, soft, dim, solid, ink, lively, line, deco, alert, onAlert;
    private Bitmap background;
    private Theme backgroundTheme;
    /** Kept in a field: SharedPreferences only holds its listeners weakly. */
    private final SharedPreferences.OnSharedPreferenceChangeListener lookChanged = (sp, key) -> {
        applyTheme();
        invalidate();
    };
    /** Language and temperature unit can be changed in the app's Settings while this is up. */
    private final SharedPreferences.OnSharedPreferenceChangeListener choicesChanged = (sp, key) -> {
        if (!"es".equals(key) && !"f".equals(key)) return;
        spanish = sp.getBoolean("es", false);
        fahrenheit = sp.getBoolean("f", false);
        invalidate();
    };
    private static final int PER_PAGE = 12;
    private int themePage, themeCursor;
    /** True once a gamepad or keyboard has moved the cursor in the theme picker. */
    private boolean themeKeys;
    private long lockDown;
    /** 0..1 as the whole dashboard comes in or leaves; 1 is settled. */
    private float arrive = 1;
    private static final long SLIDE_MS = 300;
    private android.graphics.Insets bars = android.graphics.Insets.NONE;
    private android.animation.ValueAnimator arriveAnim;
    private long confirmUntil;
    /** Tile id of the open popup menu, or null. */
    private String popup;
    private float popupIn;
    private android.animation.ValueAnimator popupAnim;

    public DashView(Context c, DashActions actions) {
        super(c);
        this.actions = actions;
        prefs = c.getSharedPreferences("dash", Context.MODE_PRIVATE);
        hidden = new HashSet<>(prefs.getStringSet("hidden", new HashSet<>()));
        fahrenheit = prefs.getBoolean("f", false);
        spanish = prefs.getBoolean("es", false);
        migrateTheme(c);
        applyTheme();
        page = Math.max(HOME, Math.min(EDIT, prefs.getInt("page", HOME)));
        display = Ui.display(c);
        scriptFace = Ui.script(c);
        setClickable(true);
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
        describe();
    }

    // ---------------------------------------------------------------- theme

    /** The old colour-filter tints (1..4) become the themes that took their place. */
    private void migrateTheme(Context c) {
        if (!prefs.contains("theme")) return;
        int old = prefs.getInt("theme", 0);
        prefs.edit().remove("theme").apply();
        String[] ids = {"rose", "sky", "gold", "night"};
        // A choice already made in the app wins.
        if (old < 1 || old > ids.length || c.getSharedPreferences("look", Context.MODE_PRIVATE).contains("theme"))
            return;
        for (Theme t : Themes.all()) if (t.id.equals(ids[old - 1])) Themes.choose(c, t);
    }

    private void applyTheme() {
        theme = Themes.current(getContext());
        if (theme.art == null) {
            // The original Angel look, exactly.
            hi = lively = 0xFFFFFFFF;
            paper = solid = 0xFFF1EFEA;
            soft = 0xFFD6D3CC;
            dim = 0xFFBDBAB3;
            ink = 0xFF0B0B0D;
            line = 0xFFFFFF;
            deco = 0xF1EFEA;
            alert = 0xFFFFB4A8;
            onAlert = ink;
        } else {
            hi = paper = theme.text;
            soft = dim = theme.muted;
            solid = lively = 0xFF000000 | theme.accent;
            ink = on(solid);
            line = theme.text & 0xFFFFFF;
            deco = theme.accent & 0xFFFFFF;
            alert = 0xFF000000 | theme.alert;
            onAlert = on(alert);
        }
    }

    /** Dark or white writing, whichever stands out more on the colour. */
    private static int on(int color) {
        return Color.luminance(color) > 0.18f ? 0xFF0B0B0D : 0xFFFFFFFF;
    }

    private static int alpha(int a, int color) {
        return (a << 24) | (color & 0xFFFFFF);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().getSharedPreferences("look", Context.MODE_PRIVATE)
                .registerOnSharedPreferenceChangeListener(lookChanged);
        prefs.registerOnSharedPreferenceChangeListener(choicesChanged);
        choicesChanged.onSharedPreferenceChanged(prefs, "es");
        applyTheme();
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        getContext().getSharedPreferences("look", Context.MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(lookChanged);
        prefs.unregisterOnSharedPreferenceChangeListener(choicesChanged);
        background = null;
        super.onDetachedFromWindow();
    }

    private void drawBackground(Canvas c, int vw, int vh) {
        if (theme.art == null) {
            background = null;
            backdrop.setBounds(0, 0, vw, vh);
            backdrop.draw(c);
            c.drawColor(0x66060608);
            return;
        }
        if (background == null || backgroundTheme != theme || background.getWidth() != vw
                || background.getHeight() != vh) {
            background = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888);
            backgroundTheme = theme;
            Canvas b = new Canvas(background);
            b.drawColor(0xFF000000 | theme.ink);
            Paint art = new Paint(Paint.ANTI_ALIAS_FLAG);
            art.setShader(new RadialGradient(vw * 0.82f, vh * 0.2f, Math.max(vw, vh) * 0.6f,
                    alpha(0x66, theme.glow), alpha(0, theme.glow), Shader.TileMode.CLAMP));
            b.drawRect(0, 0, vw, vh, art);
            theme.art.draw(b, vw, vh, new Paint(Paint.ANTI_ALIAS_FLAG));
        }
        c.drawBitmap(background, 0, 0, null);
    }

    // ---------------------------------------------------------------- theme picker

    private void openThemes() {
        int i = Math.max(0, Themes.all().indexOf(theme));
        themeCursor = i;
        themePage = i / PER_PAGE;
        themeKeys = false;
        requestFocus();
        openPopup("themes");
    }

    private void turnThemes(int by) {
        int pages = (Themes.all().size() + PER_PAGE - 1) / PER_PAGE;
        themePage = (themePage + by + pages) % pages;
        themeCursor = themePage * PER_PAGE;
        forgetTargets();
        invalidate();
    }

    private void pick(Theme t) {
        closePopup();
        Themes.choose(getContext(), t);
        applyTheme();
        invalidate();
    }

    private void themePicker(Canvas c) {
        List<Theme> all = Themes.all();
        int pages = (all.size() + PER_PAGE - 1) / PER_PAGE;
        themePage = Math.max(0, Math.min(themePage, pages - 1));

        fill(Math.round(0xB0 * clamp(popupIn)) << 24);
        c.drawRect(0, 0, w, h, p);
        hit("popupOut", new RectF(0, 0, w, h), this::closePopup);
        RectF card = new RectF((w - 1176) / 2, (h - 1016) / 2, (w + 1176) / 2, (h + 1016) / 2);
        hit("popupCard", card, () -> { });

        int layer = c.saveLayerAlpha(0, 0, w, h, Math.round(255 * clamp(popupIn)));
        popupBase(c, card);
        text(c, spanish ? "Temas" : "Themes", w / 2, card.top + 82, 48, hi, display, Paint.Align.CENTER);

        float gap = 18, cw = (card.width() - 56 - gap * 3) / 4, ch = 226;
        for (int i = themePage * PER_PAGE; i < Math.min(all.size(), (themePage + 1) * PER_PAGE); i++) {
            final Theme t = all.get(i);
            int k = i - themePage * PER_PAGE;
            float x = card.left + 28 + (k % 4) * (cw + gap), y = card.top + 120 + (k / 4) * (ch + gap);
            RectF r = new RectF(x, y, x + cw, y + ch);
            swatch(c, r, t);
            if (t == theme) {
                stroke(lively, 7);
                c.drawRoundRect(r, 30, 30, p);
            }
            if (themeKeys && i == themeCursor) {
                stroke(hi, 4);
                c.drawRoundRect(r.left - 9, r.top - 9, r.right + 9, r.bottom + 9, 38, 38, p);
            }
            hit("theme:" + t.id, r, () -> pick(t));
        }

        float y = card.bottom - 118;
        RectF prev = new RectF(card.left + 28, y, card.left + 268, y + 90);
        RectF next = new RectF(card.right - 268, y, card.right - 28, y + 90);
        button(c, prev, "◀", false);
        button(c, next, "▶", false);
        hit("themePrev", prev, () -> turnThemes(-1));
        hit("themeNext", next, () -> turnThemes(1));
        text(c, (themePage + 1) + " / " + pages, w / 2, y + 56, 32, soft, serif, Paint.Align.CENTER);
        c.restoreToCount(layer);
    }

    /** A small picture of a theme in its own colours: background, glow, a card and its name. */
    private void swatch(Canvas c, RectF r, Theme t) {
        fill(0xFF000000 | t.ink);
        c.drawRoundRect(r, 30, 30, p);
        fill(0xFFFFFFFF);
        p.setShader(new RadialGradient(r.right - 40, r.top + 30, r.width() * 0.75f,
                alpha(0x88, t.glow), alpha(0, t.glow), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 30, 30, p);
        RectF card = new RectF(r.left + 20, r.top + 22, r.right - 20, r.top + 128);
        fill(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, card.top, 0, card.bottom, t.cardTop, t.cardBottom,
                Shader.TileMode.CLAMP));
        c.drawRoundRect(card, 22, 22, p);
        p.setShader(null);
        stroke(t.edge, 2);
        c.drawRoundRect(card, 22, 22, p);
        circle(c, card.left + 46, card.centerY(), 27, 0xFF000000 | t.accent);
        line(c, card.left + 90, card.centerY() - 14, card.right - 24, card.centerY() - 14, 10, t.text);
        line(c, card.left + 90, card.centerY() + 16, card.right - 64, card.centerY() + 16, 10, t.muted);
        text(c, ellipsize(t.name, 30, serifBold, r.width() - 24), r.centerX(), r.bottom - 38, 30, t.text,
                serifBold, Paint.Align.CENTER);
        stroke(alpha(0x70, line), 1.5f);
        c.drawRoundRect(r, 30, 30, p);
    }

    /** Gamepad and keyboard control of the picker, where the window can take keys. */
    @Override public boolean onKeyDown(int key, KeyEvent e) {
        if (!"themes".equals(popup) || locked) return super.onKeyDown(key, e);
        int count = Themes.all().size(), move = 0;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: move = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: move = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: move = -4; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: move = 4; break;
            case KeyEvent.KEYCODE_BUTTON_L1: turnThemes(-1); themeKeys = true; return true;
            case KeyEvent.KEYCODE_BUTTON_R1: turnThemes(1); themeKeys = true; return true;
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                pick(Themes.all().get(Math.max(0, Math.min(count - 1, themeCursor))));
                return true;
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BACK:
                closePopup();
                return true;
            default:
                return super.onKeyDown(key, e);
        }
        themeKeys = true;
        themeCursor = Math.max(0, Math.min(count - 1, themeCursor + move));
        themePage = themeCursor / PER_PAGE;
        invalidate();
        return true;
    }

    private String tr(String t) {
        return spanish && t != null ? Lang.es(t) : t;
    }

    public void set(DashState state) {
        if (state == null) return;
        s = state;
        long now = SystemClock.uptimeMillis();
        if (samples == 0 || now - lastSample >= SAMPLE_MS) {
            lastSample = now;
            for (float[] row : history) System.arraycopy(row, 1, row, 0, HISTORY - 1);
            history[0][HISTORY - 1] = s.fps;
            history[1][HISTORY - 1] = s.cpuTemp;
            history[2][HISTORY - 1] = s.watts;
            if (samples < HISTORY) samples++;
        }
        invalidate();
    }

    private void describe() {
        setContentDescription("ThorHalo dashboard, " + (page == HOME ? "Home" : page == MODE ? "Mode"
                : page == TASKS ? "Tasks" : page == PRESETS ? "Presets" : page == STATS ? "Stats" : "Edit")
                + " page");
    }

    private static int navIndex(int target) {
        for (int i = 0; i < NAV_PAGE.length; i++) if (NAV_PAGE[i] == target) return i;
        return 0;
    }

    private android.animation.ValueAnimator animate(float from, float to, java.util.function.Consumer<Float> step) {
        android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(from, to);
        v.setDuration(260);
        v.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        v.addUpdateListener(a -> {
            step.accept((Float) a.getAnimatedValue());
            invalidate();
        });
        v.start();
        return v;
    }

    private void show(int next) {
        if (next != page) {
            enterFrom = navIndex(next) > navIndex(page) ? 1 : -1;
            if (pageAnim != null) pageAnim.cancel();
            enter = 0;
            pageAnim = animate(0, 1, t -> enter = t);
        }
        page = next;
        prefs.edit().putInt("page", next).apply();
        popup = null;
        scroll = 0;
        maxScroll = 0;
        confirmKey = null;
        describe();
    }

    // ---------------------------------------------------------------- arrival

    /** Keeps the dashboard below the screen until playIntro. */
    void prepareIntro() {
        arrive = 0;
    }

    /** Slides up from the bottom edge, or turns back if it was on its way out. */
    public void playIntro() {
        arrival(arrive < 1 ? arrive : 0, 1, SLIDE_MS, null);
    }

    public void playOutro(Runnable then) {
        arrival(arrive, 0, SLIDE_MS, then);
    }

    /** The window covers the system bars; the controls stay clear of any that are showing. */
    @Override public android.view.WindowInsets onApplyWindowInsets(android.view.WindowInsets in) {
        bars = in.getInsets(android.view.WindowInsets.Type.systemBars());
        invalidate();
        return in;
    }

    private void arrival(float from, float to, long millis, Runnable then) {
        if (arriveAnim != null) {
            arriveAnim.removeAllListeners();
            arriveAnim.cancel();
        }
        arrive = from;
        arriveAnim = android.animation.ValueAnimator.ofFloat(from, to);
        arriveAnim.setDuration(millis);
        arriveAnim.setInterpolator(to > from ? new android.view.animation.DecelerateInterpolator(1.4f)
                : new android.view.animation.AccelerateInterpolator(1.4f));
        arriveAnim.addUpdateListener(v -> {
            arrive = (Float) v.getAnimatedValue();
            invalidate();
        });
        if (then != null) arriveAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { then.run(); }
        });
        arriveAnim.start();
        invalidate();
    }

    /** A halo ring opens from the middle while two wings sweep outwards. */
    private void burst(Canvas c) {
        int alpha = Math.round(90 * clamp(1 - arrive));
        int color = (alpha << 24) | deco;
        c.save();
        c.scale(unit, unit);
        float cx = w / 2, cy = h / 2, reach = arrive;
        ring(c, cx, cy, 60 + reach * 620, 10 * (1 - reach) + 2, color);
        wing(c, cx - 40 - reach * 380, cy + 60, 340, -1, color);
        wing(c, cx + 40 + reach * 380, cy + 60, 340, 1, color);
        c.restore();
    }

    // ---------------------------------------------------------------- frame

    @Override protected void onDraw(Canvas c) {
        int vw = getWidth(), vh = getHeight();
        if (vw <= 0 || vh <= 0) return;
        int cw = vw - bars.left - bars.right, ch = vh - bars.top - bars.bottom;
        unit = Math.min(cw / 1240f, ch / 1080f);
        w = cw / unit;
        h = ch / unit;
        int whole = c.save();
        c.translate(0, (1 - arrive) * vh);
        c.clipRect(0, 0, vw, vh);
        drawBackground(c, vw, vh);
        c.translate(bars.left, bars.top);
        hits.clear();
        slides.clear();
        scrollArea.setEmpty();
        tileArea.setEmpty();
        c.save();
        c.scale(unit, unit);
        status(c);
        float bottom = h - M - NAV_H - GAP;
        RectF area = new RectF(M, TOP, w - M, bottom);
        int layer = c.save();
        if (enter < 1) {
            c.saveLayerAlpha(0, 0, w, bottom + GAP / 2, Math.round(255 * Math.min(1, 0.15f + enter)));
            c.translate(enterFrom * (1 - enter) * w * 0.22f, 0);
        }
        switch (page) {
            case MODE: mode(c, area); break;
            case TASKS: tasks(c, area); break;
            case PRESETS: presets(c, area); break;
            case STATS: stats(c, area); break;
            case EDIT: edit(c, area); break;
            default: home(c, area);
        }
        c.restoreToCount(layer);
        nav(c, new RectF(M, h - M - NAV_H, w - M, h - M));
        if (popup != null) popupMenu(c);
        if (locked) {
            hits.clear();
            fill(theme.art == null ? 0xB0000000 : alpha(0xE0, theme.ink));
            c.drawRect(0, 0, w, h, p);
            text(c, "Panel locked", w / 2, h / 2 - 20, 64, hi, display, Paint.Align.CENTER);
            text(c, "Press and hold to unlock", w / 2, h / 2 + 50, 32, soft, serif, Paint.Align.CENTER);
        }
        c.restore();
        if (arrive < 1) burst(c);
        c.restoreToCount(whole);
    }

    private void status(Canvas c) {
        String time = android.text.format.DateFormat.getTimeFormat(getContext()).format(new Date());
        text(c, time, M + 12, 52, 34, paper, serif, Paint.Align.LEFT);

        // close button, far right
        float x = w - M - 24, y = 40;
        circle(c, x, y, 26, alpha(0x22, line));
        ring(c, x, y, 26, 1.5f, alpha(0x77, line));
        line(c, x - 9, y - 9, x + 9, y + 9, 3, paper);
        line(c, x + 9, y - 9, x - 9, y + 9, 3, paper);
        hit("close", new RectF(x - 38, 0, x + 38, 80), actions::close);

        float right = x - 56;
        String pct = Float.isNaN(s.batteryPct) ? "\u2014" : Math.round(s.batteryPct) + "%";
        text(c, pct, right, 52, 30, paper, serif, Paint.Align.RIGHT);
        right -= measure(pct, 30, serif) + 14;
        RectF cell = new RectF(right - 48, 29, right - 6, 51);
        stroke(paper, 2.5f);
        c.drawRoundRect(cell, 5, 5, p);
        fill(paper);
        c.drawRect(cell.right + 2, 35, cell.right + 6, 45, p);
        if (!Float.isNaN(s.batteryPct)) {
            c.drawRect(cell.left + 4, cell.top + 4,
                    cell.left + 4 + (cell.width() - 8) * clamp(s.batteryPct / 100f), cell.bottom - 4, p);
        }
        right = cell.left - 34;
        int wifi = s.wifiConnected ? paper : alpha(0x55, deco);
        for (int i = 1; i <= 3; i++) {
            arc(c, right, 50, i * 8f, 225, 90, 3, wifi);
        }
        circle(c, right, 50, 2.5f, wifi);
        if (!s.wifiConnected) line(c, right - 17, 29, right + 17, 53, 2.5f, soft);
        right -= 42;
        String net = Float.isNaN(s.netKBs) ? "\u2014 KB/s" : String.format(Locale.US, "%.1f KB/s", s.netKBs);
        text(c, net, right, 52, 30, paper, serif, Paint.Align.RIGHT);

        // winged halo in the middle
        float cx = w / 2;
        wing(c, cx - 62, 46, 70, -1, alpha(0x66, deco));
        wing(c, cx + 62, 46, 70, 1, alpha(0x66, deco));
        stroke(alpha(0xCC, deco), 2);
        c.drawOval(cx - 30, 8, cx + 30, 20, p);
        text(c, "Halo", cx, 58, 46, hi, scriptFace, Paint.Align.CENTER);
        if (!s.shizuku) {
            text(c, "No access", M + 200, 50, 24, dim, serif, Paint.Align.LEFT);
        }
    }

    private void nav(Canvas c, RectF r) {
        glass(c, r, 44);
        float cell = (r.width() - 24) / NAV.length;
        for (int i = 0; i < NAV.length; i++) {
            final int target = NAV_PAGE[i];
            float cx = r.left + 12 + cell * (i + 0.5f), cy = r.top + 74;
            boolean on = page == target;
            if (on) {
                wing(c, cx - 48, cy + 6, 52, -1, alpha(0xCC, deco));
                wing(c, cx + 48, cy + 6, 52, 1, alpha(0xCC, deco));
            }
            orb(c, cx, cy, 46, on);
            navIcon(c, i, cx, cy, on ? ink : hi);
            if (on) {
                stroke(lively, 3);
                c.drawOval(cx - 34, r.top + 9, cx + 34, r.top + 23, p);
                fill(lively);
                Ui.star(c, p, cx + 50, r.top + 24, 10);
            }
            text(c, NAV[i], cx, r.top + 155, 27, on ? hi : soft, on ? serifBold : serif, Paint.Align.CENTER);
            hit("nav" + i, new RectF(cx - cell / 2, r.top, cx + cell / 2, r.bottom), () -> show(target));
        }
    }

    // ---------------------------------------------------------------- home

    private void home(Canvas c, RectF a) {
        float rowOne = Math.round((a.height() - GAP) * 0.625f);
        RectF fps = new RectF(a.left, a.top, a.left + 396, a.top + rowOne);
        RectF quick = new RectF(fps.right + GAP, a.top, a.right, fps.bottom);
        fpsCard(c, fps);
        tileCard(c, quick);

        float y = fps.bottom + GAP;
        RectF temp = new RectF(a.left, y, a.left + 184, a.bottom);
        RectF fan = new RectF(temp.right + GAP, y, temp.right + GAP + 184, a.bottom);
        RectF gauges = new RectF(fan.right + GAP, y, a.right, a.bottom);
        smallCard(c, temp, "TEMP", degrees(s.cpuTemp), false);
        hit("unit", temp, () -> {
            fahrenheit = !fahrenheit;
            prefs.edit().putBoolean("f", fahrenheit).apply();
        });
        smallCard(c, fan, "FAN", fanName(), true);
        hit("fan", fan, () -> openPopup("fan"));

        glass(c, gauges, 36);
        float cell = (gauges.width() - 16) / 4;
        float radius = Math.min(cell / 2 - 14, gauges.height() / 2 - 36);
        float cy = gauges.centerY();
        float ramFraction = !Float.isNaN(s.ramPct) ? s.ramPct / 100f : s.ramGB / 16f;
        gauge(c, gauges.left + 8 + cell * 0.5f, cy, radius, "CPU", number(s.cpuGHz, 2), "GHz", s.cpuGHz / 3.3f);
        gauge(c, gauges.left + 8 + cell * 1.5f, cy, radius, "GPU", number(s.gpuMHz, 0), "MHz", s.gpuMHz / 1100f);
        gauge(c, gauges.left + 8 + cell * 2.5f, cy, radius, "PWR", number(s.watts, 1), "W", Math.abs(s.watts) / 15f);
        gauge(c, gauges.left + 8 + cell * 3.5f, cy, radius, "RAM", number(s.ramGB, 1), "GB", ramFraction);
    }

    private void fpsCard(Canvas c, RectF r) {
        glass(c, r, 40);
        float cx = r.centerX();
        String mode = s.hz > 0 ? s.hz + " HZ MODE" : "HZ MODE";
        RectF pill = new RectF(cx - 130, r.top + 30, cx + 130, r.top + 96);
        p.setShadowLayer(18, 0, 0, alpha(0x99, lively));
        fill(solid);
        c.drawRoundRect(pill, 33, 33, p);
        p.clearShadowLayer();
        text(c, mode, cx, pill.centerY() + 10, 29, ink, serifBold, Paint.Align.CENTER);
        hit("hz", new RectF(pill.left - 10, pill.top - 12, pill.right + 10, pill.bottom + 12), actions::toggleHz);

        float mid = r.top + 96 + (r.height() - 96) * 0.42f;
        wing(c, cx - 62, mid + 30, 122, -1, alpha(0x30, deco));
        wing(c, cx + 62, mid + 30, 122, 1, alpha(0x30, deco));
        // Frame gen multiplier is remembered per game. Generated frames can't be told apart on screen,
        // so the real rate is the shown rate divided by it.
        final String genKey = "gen_" + (s.gameName == null ? "" : s.gameName);
        final int gen = prefs.getInt(genKey, 1);
        final boolean real = gen > 1 && !prefs.getBoolean("with_gen", false);
        float divide = real ? gen : 1;
        RectF genPill = new RectF(cx - 130, r.top + 108, cx + 130, r.top + 160);
        stroke(alpha(0x99, line), 2);
        c.drawRoundRect(genPill, 26, 26, p);
        text(c, gen > 1 ? "FRAME GEN \u00D7" + gen : "FRAME GEN OFF", cx, genPill.centerY() + 8, 22,
                gen > 1 ? hi : soft, serifBold, Paint.Align.CENTER);
        hit("gen", genPill, () -> prefs.edit().putInt(genKey, gen >= 4 ? 1 : gen + 1).apply());
        if (gen > 1) hit("view", new RectF(r.left, genPill.bottom + 8, r.right, r.bottom),
                () -> prefs.edit().putBoolean("with_gen", real).apply());
        mid += 24;
        String value = number(s.fps / divide, 0);
        p.setShadowLayer(28, 0, 0, alpha(0xAA, lively));
        heavy(c, value, cx, mid + 66, fit(value, 196, 250, serif), hi, 4);
        p.clearShadowLayer();
        text(c, gen <= 1 ? "CURRENT FPS" : real ? "REAL FPS (EST.)" : "WITH FRAME GEN", cx, r.bottom - 86, 28, paper, serif, Paint.Align.CENTER);
        String under = "1% LOW  " + number(s.low / divide, 0);
        if (gen > 1) under += real ? "  \u00B7  SHOWN " + number(s.fps, 0)
                : "  \u00B7  REAL " + number(s.fps / gen, 0);
        text(c, under, cx, r.bottom - 40, gen > 1 ? 22 : 25, dim, serif, Paint.Align.CENTER);
        fill(alpha(0x99, deco));
        Ui.star(c, p, r.right - 38, r.top + 140, 14);
        Ui.star(c, p, r.left + 36, r.bottom - 130, 9);
    }

    private List<DashState.Tile> orderedTiles() {
        List<String> order = java.util.Arrays.asList(prefs.getString("order", "").split(","));
        List<DashState.Tile> out = new ArrayList<>(s.tiles);
        // Stable sort: moved toggles first, then the default sequence, then the rest in their own order.
        out.sort(java.util.Comparator.comparingInt((DashState.Tile t) -> rank(order, t.id))
                .thenComparingInt(t -> rank(DEFAULT_ORDER, t.id)));
        return out;
    }

    private static int rank(List<String> list, String id) {
        int i = list.indexOf(id);
        return i < 0 ? Integer.MAX_VALUE : i;
    }

    private void moveEarlier(String id) {
        List<String> ids = new ArrayList<>();
        for (DashState.Tile t : orderedTiles()) ids.add(t.id);
        int i = ids.indexOf(id);
        if (i <= 0) return;
        java.util.Collections.swap(ids, i, i - 1);
        prefs.edit().putString("order", String.join(",", ids)).apply();
    }

    private List<DashState.Tile> shownTiles() {
        List<DashState.Tile> out = new ArrayList<>();
        for (DashState.Tile t : orderedTiles()) if (!hidden.contains(t.id)) out.add(t);
        return out;
    }

    private void tileCard(Canvas c, RectF r) {
        glass(c, r, 40);
        tileArea.set(r);
        List<DashState.Tile> tiles = shownTiles();
        int pages = Math.max(1, (tiles.size() + 7) / 8);
        tilePage = Math.max(0, Math.min(tilePage, pages - 1));
        if (tiles.isEmpty()) {
            text(c, s.tiles.isEmpty() ? "No quick toggles available" : "All toggles hidden \u2014 see Edit",
                    r.centerX(), r.centerY(), 28, soft, serif, Paint.Align.CENTER);
            return;
        }
        float cellW = (r.width() - 24) / 4, rowH = (r.height() - 56) / 2;
        float radius = Math.min(48, rowH / 2 - 42);
        c.save();
        c.clipRect(r.left + 4, r.top + 4, r.right - 4, r.bottom - 48);
        int neighbour = tileShift < 0 ? tilePage + 1 : tileShift > 0 ? tilePage - 1 : -1;
        if (neighbour >= 0 && neighbour < pages) {
            c.save();
            c.translate(tileShift + (tileShift < 0 ? r.width() : -r.width()), 0);
            int registered = hits.size();
            tileGrid(c, r, tiles, neighbour, cellW, rowH, radius);
            while (hits.size() > registered) hits.remove(hits.size() - 1);
            c.restore();
        }
        c.translate(tileShift, 0);
        tileGrid(c, r, tiles, tilePage, cellW, rowH, radius);
        c.restore();
        if (pages > 1) {
            float x = r.centerX() - (pages - 1) * 22;
            for (int i = 0; i < pages; i++, x += 44) {
                final int n = i;
                if (i == tilePage) {
                    circle(c, x, r.bottom - 24, 13, alpha(0x44, line));
                }
                circle(c, x, r.bottom - 24, 7, i == tilePage ? hi : alpha(0x66, line));
                hit("dot" + i, new RectF(x - 22, r.bottom - 46, x + 22, r.bottom), () -> turnTo(n, r.width()));
            }
        }
    }

    private void turnTo(int next, float width) {
        if (next == tilePage) return;
        float from = next > tilePage ? width : -width;
        tilePage = next;
        settle(from);
    }

    private void settle(float from) {
        if (tileAnim != null) tileAnim.cancel();
        tileShift = from;
        tileAnim = animate(from, 0, v -> tileShift = v);
    }

    private void tileGrid(Canvas c, RectF r, List<DashState.Tile> tiles, int which, float cellW, float rowH,
            float radius) {
        for (int i = which * 8; i < Math.min(tiles.size(), which * 8 + 8); i++) {
            DashState.Tile t = tiles.get(i);
            int k = i - which * 8;
            float cx = r.left + 12 + cellW * (k % 4 + 0.5f);
            float top = r.top + 14 + rowH * (k / 4);
            float cy = top + radius + 12;
            orb(c, cx, cy, radius, t.on);
            tileIcon(c, t.id, cx, cy, radius * 0.48f, t.on ? ink : hi);
            label(c, t.label, cx, cy + radius + 32, cellW - 14, 24, t.on ? hi : soft);
            final String id = t.id;
            hit("tile:" + id, new RectF(cx - cellW / 2 + 4, top, cx + cellW / 2 - 4, top + rowH),
                    () -> {
                        if (id.equals("lock")) {
                            closePopup();
                            locked = true;
                        } else if (popupTitle(id) != null) openPopup(id);
                        else actions.tile(id);
                    });
        }
    }

    private void smallCard(Canvas c, RectF r, String title, String value, boolean fan) {
        glass(c, r, 36);
        float cx = r.centerX();
        float iy = r.top + r.height() * 0.27f;
        if (fan) fanIcon(c, cx - 38, iy, 20, hi);
        else thermometer(c, cx - 42, iy, 20, hi);
        text(c, title, cx - 8, iy + 9, 26, soft, serif, Paint.Align.LEFT);
        heavy(c, value, cx, r.top + r.height() * 0.72f, fit(value, 58, r.width() - 26, serif), hi, 1.6f);
        String foot = fan ? "tap to change" : "CPU";
        text(c, foot, cx, r.bottom - 26, 21, dim, serif, Paint.Align.CENTER);
    }

    private void gauge(Canvas c, float cx, float cy, float r, String name, String value, String unitName,
            float fraction) {
        ring(c, cx, cy, r, 6, alpha(0x33, line));
        float f = Float.isNaN(fraction) ? 0 : clamp(fraction);
        if (f > 0) {
            p.setShadowLayer(12, 0, 0, alpha(0xCC, lively));
            arc(c, cx, cy, r, -90, 360 * f, 7, lively);
            p.clearShadowLayer();
        }
        fill(lively);
        Ui.star(c, p, cx, cy - r, 11);
        text(c, name, cx, cy - 27, 22, soft, serif, Paint.Align.CENTER);
        heavy(c, value, cx, cy + 15, fit(value, 44, r * 1.6f, serif), hi, 1.3f);
        text(c, unitName, cx, cy + 43, 20, dim, serif, Paint.Align.CENTER);
    }

    // ---------------------------------------------------------------- popup menus

    private static String popupTitle(String id) {
        switch (id) {
            case "performance": return "Performance Mode";
            case "controller": return "Handle Style";
            case "focus": return "Focus Mode";
            case "fan": return "Fan Mode";
            case "themes": return "Themes";
            default: return null;
        }
    }

    private void openPopup(String id) {
        popup = id;
        confirmKey = null;
        forgetTargets();
        if (popupAnim != null) popupAnim.cancel();
        popupIn = 0;
        popupAnim = animate(0, 1, t -> popupIn = t);
        announceForAccessibility(popupTitle(id));
    }

    private void closePopup() {
        if (popup == null) return;
        popup = null;
        confirmKey = null;
        forgetTargets();
        invalidate();
    }

    /** Drops every touch target until the next draw, so nothing stale can be hit in between. */
    private void forgetTargets() {
        hits.clear();
        slides.clear();
        scrollArea.setEmpty();
        tileArea.setEmpty();
    }

    private void popupMenu(Canvas c) {
        forgetTargets();
        final String id = popup;
        if (id.equals("themes")) {
            themePicker(c);
            return;
        }
        String[] names;
        int[] values;
        int current;
        if (id.equals("performance")) {
            names = new String[]{"Standard", "Medium", "High Performance"};
            values = new int[]{0, 1, 2};
            current = s.performanceMode;
        } else if (id.equals("controller")) {
            names = new String[]{"Standard Style", "Xbox Style", "Ban On Use"};
            values = new int[]{1, 0, 2};
            current = s.padStyle;
        } else if (id.equals("fan")) {
            names = new String[]{"Off", "Quiet", "Smart", "Sport", "Custom"};
            values = new int[]{0, 1, 4, 5, 6};
            current = s.fanMode;
        } else {
            names = new String[]{"Auto-lock", "Top screen", "Bottom screen"};
            values = new int[]{0, 1, 2};
            current = s.focusMode;
        }

        int alpha = Math.round(255 * clamp(popupIn));
        fill(Math.round(0xB0 * clamp(popupIn)) << 24);
        c.drawRect(0, 0, w, h, p);
        hit("popupOut", new RectF(0, 0, w, h), this::closePopup);

        float row = 128, gap = 16, width = 760;
        float height = 128 + names.length * (row + gap) + 16;
        RectF card = new RectF((w - width) / 2, (h - height) / 2, (w + width) / 2, (h + height) / 2);
        // Taps on the card between rows do nothing.
        hit("popupCard", card, () -> { });

        int layer = c.saveLayerAlpha(0, 0, w, h, alpha);
        float scale = 0.9f + 0.1f * popupIn;
        c.scale(scale, scale, w / 2, h / 2);
        popupBase(c, card);
        text(c, popupTitle(id), w / 2, card.top + 82, 48, hi, display, Paint.Align.CENTER);

        for (int i = 0; i < names.length; i++) {
            final int value = values[i];
            final boolean on = current == value;
            // Banning the gamepad or stopping the fan needs a second tap.
            final boolean risky = !on && (id.equals("controller") && value == 2 || id.equals("fan") && value == 0);
            boolean asking = risky && confirming("popup:" + id);
            float y = card.top + 128 + i * (row + gap);
            RectF r = new RectF(card.left + 28, y, card.right - 28, y + row);
            panel(c, r, 34);
            if (asking) {
                stroke(alert, 4);
                c.drawRoundRect(r, 34, 34, p);
            }
            float ix = r.left + 70, iy = r.centerY();
            orb(c, ix, iy, 44, on);
            popupIcon(c, id, value, ix, iy, on ? ink : hi);
            float x = r.left + 140;
            if (asking) {
                text(c, "Tap again to confirm", x, iy - 2, 34, alert, serifBold, Paint.Align.LEFT);
                text(c, id.equals("fan") ? "No cooling \u2014 the device can overheat" : "Turns off the built-in gamepad", x, iy + 34, 23, soft, serif, Paint.Align.LEFT);
            } else {
                text(c, names[i], x, iy + 12, 36, on ? hi : soft, on ? serifBold : serif, Paint.Align.LEFT);
            }
            float dx = r.right - 56;
            ring(c, dx, iy, 20, 2, alpha(0x88, line));
            if (on) {
                circle(c, dx, iy, 20, solid);
                line(c, dx - 9, iy + 1, dx - 2, iy + 8, 4, ink);
                line(c, dx - 2, iy + 8, dx + 10, iy - 7, 4, ink);
            }
            hit("choose:" + id + ":" + value, r, () -> {
                if (risky && !confirming("popup:" + id)) {
                    ask("popup:" + id);
                    return;
                }
                closePopup();
                actions.choose(id, value);
            });
        }
        c.restoreToCount(layer);
    }

    /** The solid card behind a popup, with its two corner stars. */
    private void popupBase(Canvas c, RectF card) {
        fill(theme.art == null ? 0xFA0E0E12 : alpha(0xFA, theme.ink));
        c.drawRoundRect(card, 48, 48, p);
        glass(c, card, 48);
        fill(solid);
        Ui.star(c, p, card.left + 52, card.top + 66, 14);
        Ui.star(c, p, card.right - 52, card.top + 66, 14);
    }

    private void popupIcon(Canvas c, String id, int value, float x, float y, int color) {
        if (id.equals("performance")) {
            // A speedometer whose needle climbs with the level.
            arc(c, x, y + 4, 24, 150, 240, 4, color);
            double angle = Math.toRadians(195 + value * 75);
            line(c, x, y + 4, x + (float) Math.cos(angle) * 17, y + 4 + (float) Math.sin(angle) * 17, 4, color);
            circle(c, x, y + 4, 4.5f, color);
        } else if (id.equals("controller")) {
            if (value == 1) {
                tileIcon(c, "controller", x, y, 25, color);
            } else if (value == 0) {
                ring(c, x, y, 23, 3.5f, color);
                text(c, "XB", x, y + 9, 24, color, serifBold, Paint.Align.CENTER);
            } else {
                ring(c, x, y, 23, 3.5f, color);
                line(c, x - 16, y - 16, x + 16, y + 16, 3.5f, color);
            }
        } else if (id.equals("fan")) {
            fanIcon(c, x, y, value == 5 ? 27 : value == 0 ? 22 : 20, color);
            if (value == 6) line(c, x - 18, y + 24, x + 18, y + 24, 4, color);
            if (value == 0) line(c, x - 22, y - 22, x + 22, y + 22, 4, color);
            if (value == 4) {
                fill(color);
                Ui.star(c, p, x + 20, y - 20, 9);
            }
        } else if (value == 0) {
            stroke(color, 4);
            c.drawRoundRect(x - 17, y - 4, x + 17, y + 22, 5, 5, p);
            c.drawArc(x - 11, y - 23, x + 11, y + 3, 180, 180, false, p);
            c.drawLine(x - 11, y - 10, x - 11, y - 4, p);
            c.drawLine(x + 11, y - 10, x + 11, y - 4, p);
        } else {
            c.save();
            c.scale(0.72f, 0.72f, x, y);
            screensIcon(c, value, x, y, color);
            c.restore();
        }
    }

    // ---------------------------------------------------------------- mode

    private void mode(Canvas c, RectF a) {
        RectF top = new RectF(a.left, a.top, a.right, a.top + 248);
        glass(c, top, 44);
        String[] names = {"Dual Screen", "Top only", "Bottom only", "Swap Screens"};
        float cell = (top.width() - 24) / 4;
        for (int i = 0; i < 4; i++) {
            float cx = top.left + 12 + cell * (i + 0.5f), cy = top.top + 104;
            boolean on = i < 3 && s.screenMode == i;
            boolean asking = i == 1 && confirming("top");
            orb(c, cx, cy, 62, on);
            screensIcon(c, i, cx, cy, on ? ink : hi);
            if (on) {
                stroke(lively, 3);
                c.drawOval(cx - 46, top.top + 18, cx + 46, top.top + 36, p);
            }
            if (asking) ring(c, cx, cy, 72, 4, alert);
            text(c, asking ? "Tap to confirm" : names[i], cx, top.top + 214, 28,
                    asking ? alert : on ? hi : soft, on || asking ? serifBold : serif, Paint.Align.CENTER);
            final int n = i;
            hit("screen" + i, new RectF(cx - cell / 2, top.top, cx + cell / 2, top.bottom), () -> {
                if (n == 3) actions.swapScreens();
                else if (n == 1 && s.screenMode != 1) {
                    if (confirming("top")) { confirmKey = null; actions.screenMode(1); }
                    else ask("top");
                } else { confirmKey = null; actions.screenMode(n); }
            });
        }

        float half = (a.width() - GAP) / 2;
        RectF light = new RectF(a.left, top.bottom + GAP, a.left + half, a.bottom);
        RectF sound = new RectF(light.right + GAP, light.top, a.right, a.bottom);
        sliderCard(c, light, "Brightness",
                new int[]{DashActions.BOTH_BRIGHTNESS, DashActions.TOP_BRIGHTNESS, DashActions.BOTTOM_BRIGHTNESS,
                        DashActions.STICK_LED},
                new String[]{"Both screens", "Top", "Bottom", "Stick LED"});
        sliderCard(c, sound, "Volume & fan",
                new int[]{DashActions.BOTH_VOLUME, DashActions.TOP_VOLUME, DashActions.BOTTOM_VOLUME,
                        DashActions.FAN_SPEED_SLIDER},
                new String[]{"Both screens", "Top", "Bottom", "Fan speed"});
    }

    private void sliderCard(Canvas c, RectF r, String title, int[] which, String[] names) {
        glass(c, r, 44);
        fill(paper);
        Ui.star(c, p, r.left + 40, r.top + 46, 14);
        text(c, title, r.left + 66, r.top + 58, 36, hi, display, Paint.Align.LEFT);
        // Four rows in both cards, so Both, Top and Bottom line up side by side.
        float row = (r.height() - 92) / 4;
        for (int i = 0; i < which.length; i++) {
            final int id = which[i];
            float cy = r.top + 80 + row * (i + 0.5f);
            float value = sliderValue(id);
            boolean off = Float.isNaN(value);
            RectF track = new RectF(r.left + 172, cy - 36, r.right - 30, cy + 36);
            boolean both = id == DashActions.BOTH_BRIGHTNESS || id == DashActions.BOTH_VOLUME;
            String name = both ? "Both" : names[i];
            float base = cy + (off ? 0 : both ? -2 : 9);
            text(c, name, r.left + 28, base, 27, off ? dim : paper, both ? serifBold : serif, Paint.Align.LEFT);
            if (off) text(c, "unavailable", r.left + 28, cy + 27, 20, dim, serif, Paint.Align.LEFT);
            else if (both) text(c, "screens", r.left + 28, cy + 25, 22, soft, serif, Paint.Align.LEFT);
            fill(off ? alpha(0x14, line) : alpha(0x30, line));
            c.drawRoundRect(track, 36, 36, p);
            float fillX = track.left;
            if (!off) {
                fillX = track.left + 76 + (track.width() - 76) * clamp(value);
                p.setShadowLayer(16, 0, 0, alpha(0x88, lively));
                fill(theme.art == null ? 0xFFE9E6DF : solid);
                c.drawRoundRect(track.left, track.top, fillX, track.bottom, 36, 36, p);
                p.clearShadowLayer();
                slides.add(new Slide(id, track));
            }
            stroke(off ? alpha(0x33, line) : alpha(0x88, line), 1.5f);
            c.drawRoundRect(track, 36, 36, p);
            int mark = off ? dim : ink;
            float ix = track.left + 38;
            if (id == DashActions.STICK_LED) stickIcon(c, ix, cy, 17, mark);
            else if (id == DashActions.FAN_SPEED_SLIDER) fanIcon(c, ix, cy, 17, mark);
            else if (id == DashActions.TOP_VOLUME || id == DashActions.BOTTOM_VOLUME
                    || id == DashActions.BOTH_VOLUME) speakerIcon(c, ix, cy, 17, mark);
            else sunIcon(c, ix, cy, 17, mark);
            if (!off) {
                boolean inside = fillX > track.right - 110;
                text(c, Math.round(clamp(value) * 100) + "%", track.right - 24, cy + 9, 26,
                        inside ? ink : paper, serifBold, Paint.Align.RIGHT);
            }
        }
    }

    private float sliderValue(int which) {
        float real = s.sliders != null && which < s.sliders.length ? s.sliders[which] : Float.NaN;
        if (Float.isNaN(real)) return real;
        if (dragging != null && (dragging.which == which || linked(dragging.which, which))) return dragValue;
        // hold the released value briefly so it does not jump back before the next reading
        return SystemClock.uptimeMillis() < heldUntil[which] ? held[which] : real;
    }

    /** Whether the "Both screens" slider {@code from} drives the single-screen slider {@code to}. */
    private static boolean linked(int from, int to) {
        return from == DashActions.BOTH_BRIGHTNESS
                ? to == DashActions.TOP_BRIGHTNESS || to == DashActions.BOTTOM_BRIGHTNESS
                : from == DashActions.BOTH_VOLUME
                && (to == DashActions.TOP_VOLUME || to == DashActions.BOTTOM_VOLUME);
    }

    // ---------------------------------------------------------------- tasks

    private void tasks(Canvas c, RectF a) {
        glass(c, a, 44);
        heading(c, a, "Tasks", s.tasks.size() + " open");
        if (!s.tasks.isEmpty()) {
            boolean sure = confirming("clearAll");
            RectF all = new RectF(a.right - 370, a.top + 26, a.right - 150, a.top + 90);
            button(c, all, sure ? "Confirm?" : "Clear all", sure);
            hit("clearAll", all, () -> {
                if (!confirming("clearAll")) { ask("clearAll"); return; }
                confirmKey = null;
                for (DashState.Task task : new ArrayList<>(s.tasks)) actions.closeTask(task);
            });
        }
        RectF view = new RectF(a.left + 24, a.top + 100, a.right - 24, a.bottom - 20);
        if (s.tasks.isEmpty()) {
            text(c, s.shizuku ? "Nothing else is running" : "Tasks need access", a.centerX(), a.centerY(),
                    34, soft, display, Paint.Align.CENTER);
            return;
        }
        float row = 128;
        beginScroll(c, view, s.tasks.size() * row - 16);
        for (int i = 0; i < s.tasks.size(); i++) {
            final DashState.Task t = s.tasks.get(i);
            float y = view.top - scroll + i * row;
            RectF item = new RectF(view.left, y, view.right, y + row - 16);
            if (item.bottom < view.top || item.top > view.bottom) continue;
            panel(c, item, 30);
            String name = t.label == null ? t.pkg : t.label;
            String initial = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
            orb(c, item.left + 62, item.centerY(), 36, false);
            text(c, initial, item.left + 62, item.centerY() + 14, 42, hi, display, Paint.Align.CENTER);
            float room = item.width() - 122 - 420;
            text(c, ellipsize(name, 34, serif, room), item.left + 122, item.centerY() - 4, 34, hi, serif,
                    Paint.Align.LEFT);
            text(c, t.display == 0 ? "Top screen" : "Bottom screen", item.left + 122, item.centerY() + 34, 23,
                    dim, serif, Paint.Align.LEFT);
            boolean asking = confirming("task" + t.id);
            RectF close = new RectF(item.right - 204, item.top + 22, item.right - 24, item.bottom - 22);
            RectF move = new RectF(close.left - 190, close.top, close.left - 24, close.bottom);
            button(c, move, "Move", false);
            button(c, close, asking ? "Confirm?" : "Close", asking);
            scrolledHit("move" + t.id, move, view, () -> actions.moveTask(t));
            scrolledHit("kill" + t.id, close, view, () -> {
                if (confirming("task" + t.id)) { confirmKey = null; actions.closeTask(t); }
                else ask("task" + t.id);
            });
        }
        endScroll(c, view);
    }

    // ---------------------------------------------------------------- presets

    private void presets(Canvas c, RectF a) {
        RectF head = new RectF(a.left, a.top, a.right, a.top + 188);
        glass(c, head, 44);
        boolean running = s.gameName != null;
        text(c, running ? "PRESET SESSION FOR" : "PRESETS", head.centerX(), head.top + 56, 26, soft, serif,
                Paint.Align.CENTER);
        String name = running ? s.gameName : "No preset session running";
        text(c, ellipsize(name, 58, display, head.width() - 320), head.centerX(), head.top + 134, 58, hi,
                display, Paint.Align.CENTER);
        wing(c, head.left + 130, head.centerY() + 26, 100, -1, alpha(0x55, deco));
        wing(c, head.right - 130, head.centerY() + 26, 100, 1, alpha(0x55, deco));

        String[] titles = {"Cool", "Balanced", "Max", "Revert"};
        String[] notes = {"60 Hz, 70% render, quiet fan", "60\u2013120 Hz, 80% render", "Holds 120 Hz, High mode", "Put settings back"};
        String[] ids = {"cool", "balanced", "max_120", null};
        float bw = (a.width() - GAP) / 2, bh = (a.bottom - head.bottom - GAP * 3 - 130) / 2;
        for (int i = 0; i < 4; i++) {
            float x = a.left + (i % 2) * (bw + GAP), y = head.bottom + GAP + (i / 2) * (bh + GAP);
            RectF r = new RectF(x, y, x + bw, y + bh);
            glass(c, r, 44);
            float ix = r.left + 100, iy = r.centerY();
            orb(c, ix, iy, 58, false);
            presetIcon(c, i, ix, iy, 28, hi);
            text(c, titles[i], r.left + 190, iy + 4, 60, hi, display, Paint.Align.LEFT);
            text(c, notes[i], r.left + 192, iy + 50, 25, soft, serif, Paint.Align.LEFT);
            fill(alpha(0x99, deco));
            Ui.star(c, p, r.right - 40, r.top + 42, 14);
            final String id = ids[i];
            hit("preset" + i, r, () -> actions.preset(id));
        }
        RectF rest = new RectF(a.left, a.bottom - 130, a.right, a.bottom);
        glass(c, rest, 44);
        text(c, "Rest & cool down", rest.centerX(), rest.top + 66, 52, hi, display, Paint.Align.CENTER);
        text(c, "10 minute break, fan on Sport, screen dimmed, or sleep", rest.centerX(), rest.top + 108, 25, soft,
                serif, Paint.Align.CENTER);
        hit("rest", rest, () -> actions.preset("rest"));
    }

    // ---------------------------------------------------------------- stats

    private void stats(Canvas c, RectF a) {
        String[] names = {"CPU temp", "GPU temp", "Battery temp", "Skin temp", "GPU load",
                "RAM used", "Battery", "Time left", "Session", "1% low"};
        String[] values = {degrees(s.cpuTemp), degrees(s.gpuTemp), degrees(s.batteryTemp), degrees(s.skinTemp),
                percent(s.gpuLoad), percent(s.ramPct), percent(s.batteryPct),
                Float.isNaN(s.hoursLeft) || s.hoursLeft < 0 ? "\u2014" : duration(Math.round(s.hoursLeft * 60)),
                duration(s.sessionMinutes), number(s.low, 0) + " fps"};
        float gap = 22, cw = (a.width() - gap * 4) / 5, ch = 156;
        for (int i = 0; i < names.length; i++) {
            float x = a.left + (i % 5) * (cw + gap), y = a.top + (i / 5) * (ch + gap);
            RectF r = new RectF(x, y, x + cw, y + ch);
            glass(c, r, 32);
            text(c, names[i], r.centerX(), r.top + 46, 24, soft, serif, Paint.Align.CENTER);
            heavy(c, values[i], r.centerX(), r.top + 116, fit(values[i], 56, cw - 32, serif), hi, 1.5f);
        }
        float top = a.top + ch * 2 + gap + GAP;
        float gw = (a.width() - gap * 2) / 3;
        String[] titles = {"FPS", "CPU temp", "Watts"};
        String[] now = {number(s.fps, 0), degrees(s.cpuTemp), number(s.watts, 1) + " W"};
        for (int i = 0; i < 3; i++) {
            float x = a.left + i * (gw + gap);
            graph(c, new RectF(x, top, x + gw, a.bottom), titles[i], now[i], history[i]);
        }
    }

    private void graph(Canvas c, RectF r, String title, String value, float[] data) {
        glass(c, r, 36);
        text(c, title, r.left + 28, r.top + 50, 27, soft, serif, Paint.Align.LEFT);
        heavy(c, value, r.centerX(), r.top + 128, fit(value, 72, r.width() - 40, serif), hi, 1.8f);
        RectF plot = new RectF(r.left + 28, r.top + 158, r.right - 28, r.bottom - 62);
        for (int i = 0; i <= 2; i++) {
            float y = plot.top + plot.height() * i / 2;
            line(c, plot.left, y, plot.right, y, 1, alpha(0x22, line));
        }
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        int count = 0;
        for (int i = HISTORY - samples; i < HISTORY; i++) {
            if (Float.isNaN(data[i])) continue;
            min = Math.min(min, data[i]);
            max = Math.max(max, data[i]);
            count++;
        }
        if (count < 2) {
            text(c, "Collecting\u2026", plot.centerX(), plot.centerY() + 8, 24, dim, serif, Paint.Align.CENTER);
            return;
        }
        float pad = Math.max(1, (max - min) * 0.15f), lo = min - pad, span = max + pad - lo;
        float step = plot.width() / (HISTORY - 1);
        boolean open = false;
        float lastX = 0, lastPy = 0;
        path.reset();
        for (int i = HISTORY - samples; i < HISTORY; i++) {
            if (Float.isNaN(data[i])) { open = false; continue; }
            float x = plot.left + i * step, y = plot.bottom - (data[i] - lo) / span * plot.height();
            if (open) path.lineTo(x, y);
            else path.moveTo(x, y);
            open = true;
            lastX = x;
            lastPy = y;
        }
        p.setShadowLayer(10, 0, 0, alpha(0xCC, lively));
        stroke(lively, 3.5f);
        c.drawPath(path, p);
        p.clearShadowLayer();
        circle(c, lastX, lastPy, 7, lively);
        text(c, "low " + number(min, 0), plot.left, r.bottom - 24, 22, dim, serif, Paint.Align.LEFT);
        text(c, "high " + number(max, 0), plot.right, r.bottom - 24, 22, dim, serif, Paint.Align.RIGHT);
    }

    // ---------------------------------------------------------------- edit

    private void edit(Canvas c, RectF a) {
        glass(c, a, 44);
        heading(c, a, "Edit", "");
        RectF look = new RectF(a.right - 640, a.top + 26, a.right - 250, a.top + 90);
        RectF words = new RectF(a.right - 230, a.top + 26, a.right - 30, a.top + 90);
        button(c, look, ellipsize((spanish ? "Tema: " : "Theme: ") + theme.name, 28, serifBold, look.width() - 30),
                false);
        button(c, words, spanish ? "Espa\u00F1ol" : "English", false);
        hit("theme", look, this::openThemes);
        hit("lang", words, () -> {
            spanish = !spanish;
            prefs.edit().putBoolean("es", spanish).apply();
        });
        RectF view = new RectF(a.left + 24, a.top + 100, a.right - 24, a.bottom - 20);
        if (s.tiles.isEmpty()) {
            text(c, "No quick toggles available", a.centerX(), a.centerY(), 34, soft, display, Paint.Align.CENTER);
            return;
        }
        float row = 92, gap = 20, cw = (view.width() - gap) / 2;
        int rows = (s.tiles.size() + 1) / 2;
        beginScroll(c, view, rows * row - 14);
        List<DashState.Tile> all = orderedTiles();
        for (int i = 0; i < s.tiles.size(); i++) {
            final DashState.Tile t = all.get(i);
            float x = view.left + (i % 2) * (cw + gap), y = view.top - scroll + (i / 2) * row;
            RectF item = new RectF(x, y, x + cw, y + row - 14);
            if (item.bottom < view.top || item.top > view.bottom) continue;
            boolean shown = !hidden.contains(t.id);
            panel(c, item, 30);
            orb(c, item.left + 58, item.centerY(), 31, false);
            tileIcon(c, t.id, item.left + 58, item.centerY(), 16, hi);
            float size = Math.max(20, fit(t.label, 28, cw - 114 - 232, serif));
            text(c, ellipsize(t.label, size, serif, cw - 114 - 232), item.left + 112, item.centerY() + 10, size,
                    shown ? hi : dim, serif, Paint.Align.LEFT);
            RectF sw = new RectF(item.right - 146, item.centerY() - 26, item.right - 20, item.centerY() + 26);
            fill(shown ? solid : alpha(0x22, line));
            c.drawRoundRect(sw, 28, 28, p);
            stroke(alpha(0x88, line), 1.5f);
            c.drawRoundRect(sw, 28, 28, p);
            text(c, shown ? "Shown" : "Hidden", sw.centerX(), sw.centerY() + 8, 24, shown ? ink : soft,
                    serifBold, Paint.Align.CENTER);
            scrolledHit("edit" + t.id, item, view, () -> {
                if (!hidden.remove(t.id)) hidden.add(t.id);
                prefs.edit().putStringSet("hidden", new HashSet<>(hidden)).apply();
            });
            RectF up = new RectF(sw.left - 70, sw.top, sw.left - 14, sw.bottom);
            stroke(alpha(0x88, line), 1.5f);
            c.drawRoundRect(up, 26, 26, p);
            text(c, "\u25B2", up.centerX(), up.centerY() + 8, 24, i == 0 ? dim : hi, serif, Paint.Align.CENTER);
            // Added after the row so it wins where they overlap.
            scrolledHit("up" + t.id, up, view, () -> moveEarlier(t.id));
        }
        endScroll(c, view);
    }

    // ---------------------------------------------------------------- shared pieces

    private void heading(Canvas c, RectF a, String title, String note) {
        fill(paper);
        Ui.star(c, p, a.left + 48, a.top + 52, 17);
        text(c, title, a.left + 80, a.top + 68, 48, hi, display, Paint.Align.LEFT);
        text(c, note, a.right - 36, a.top + 62, 26, soft, serif, Paint.Align.RIGHT);
    }

    private void beginScroll(Canvas c, RectF view, float content) {
        scrollArea.set(view);
        maxScroll = Math.max(0, content - view.height());
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        c.save();
        c.clipRect(view);
    }

    private void endScroll(Canvas c, RectF view) {
        c.restore();
        if (maxScroll <= 0) return;
        float size = view.height() * view.height() / (view.height() + maxScroll);
        float y = view.top + (view.height() - size) * scroll / maxScroll;
        fill(alpha(0x88, line));
        c.drawRoundRect(view.right + 8, y, view.right + 14, y + size, 3, 3, p);
    }

    private void scrolledHit(String key, RectF r, RectF view, Runnable action) {
        RectF visible = new RectF(r);
        if (visible.intersect(view)) hit(key, visible, action);
    }

    private void hit(String key, RectF r, Runnable action) {
        hits.add(new Hit(key, new RectF(r), action));
    }

    private boolean confirming(String key) {
        return key.equals(confirmKey) && SystemClock.uptimeMillis() < confirmUntil;
    }

    private void ask(String key) {
        confirmKey = key;
        confirmUntil = SystemClock.uptimeMillis() + CONFIRM_MS;
        postInvalidateDelayed(CONFIRM_MS + 50);
        announceForAccessibility("Tap again to confirm");
    }

    /** Frosted card: soft halo of light, translucent fill and a bright top edge. */
    private void glass(Canvas c, RectF r, float radius) {
        if (theme.art == null) {
            p.setShadowLayer(22, 0, 6, 0x55FFFFFF);
            fill(0xA60E0E12);
            c.drawRoundRect(r, radius, radius, p);
            p.clearShadowLayer();
        } else {
            p.setShadowLayer(22, 0, 6, theme.light ? 0x33000000 : alpha(0x44, theme.accent));
            fill(theme.cardBottom);
            c.drawRoundRect(r, radius, radius, p);
            p.clearShadowLayer();
            fill(0xFFFFFFFF);
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, theme.cardTop, theme.cardTop & 0xFFFFFF,
                    Shader.TileMode.CLAMP));
            c.drawRoundRect(r, radius, radius, p);
            p.setShader(null);
        }
        panel(c, r, radius);
    }

    private void panel(Canvas c, RectF r, float radius) {
        boolean angel = theme.art == null;
        fill(0xFFFFFFFF);
        p.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * 0.4f, r.bottom,
                angel ? new int[]{0x2CFFFFFF, 0x0CFFFFFF, 0x16FFFFFF}
                        : new int[]{alpha(0x1C, line), alpha(0x0A, line), alpha(0x12, line)},
                null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, p);
        stroke(0xFFFFFFFF, 2);
        int edge = theme.edge, strength = edge >>> 24;
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                angel ? new int[]{0xD0FFFFFF, 0x2AFFFFFF, 0x55FFFFFF}
                        : new int[]{edge, alpha(strength / 3, edge), alpha(strength / 2, edge)},
                new float[]{0, 0.35f, 1}, Shader.TileMode.CLAMP));
        c.drawRoundRect(r.left + 1, r.top + 1, r.right - 1, r.bottom - 1, radius, radius, p);
        p.setShader(null);
    }

    private void orb(Canvas c, float x, float y, float r, boolean on) {
        if (on) {
            fill(0xFFFFFFFF);
            p.setShader(new RadialGradient(x, y, r * 1.5f, new int[]{alpha(0xAA, lively), alpha(0, lively)},
                    new float[]{0.6f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 1.5f, p);
            p.setShader(null);
            circle(c, x, y, r, solid);
            ring(c, x, y, r - 6, 1.5f, theme.art == null ? 0x66101013 : alpha(0x66, ink));
        } else {
            circle(c, x, y, r, alpha(0x30, line));
            ring(c, x, y, r, 1.5f, alpha(0x70, line));
        }
    }

    private void button(Canvas c, RectF r, String label, boolean alert) {
        fill(alert ? this.alert : alpha(0x2C, line));
        c.drawRoundRect(r, r.height() / 2, r.height() / 2, p);
        stroke(alpha(0x99, line), 1.5f);
        c.drawRoundRect(r, r.height() / 2, r.height() / 2, p);
        text(c, label, r.centerX(), r.centerY() + 10, 28, alert ? onAlert : hi, serifBold, Paint.Align.CENTER);
    }

    /** A feathered wing sweeping outward (dir -1 left, 1 right) from its root. */
    private void wing(Canvas c, float x, float y, float size, int dir, int color) {
        c.save();
        c.translate(x, y);
        c.scale(dir, 1);
        fill(color);
        for (int i = 0; i < 6; i++) {
            float len = size * (1f - i * 0.11f), thick = size * 0.085f;
            c.save();
            c.rotate(-38 + i * 15);
            path.reset();
            path.moveTo(0, 0);
            path.quadTo(len * 0.55f, -thick * 1.5f, len, -thick * 0.4f);
            path.quadTo(len * 0.6f, thick, 0, thick * 0.3f);
            path.close();
            c.drawPath(path, p);
            c.restore();
        }
        c.restore();
    }

    // ---------------------------------------------------------------- icons

    private void navIcon(Canvas c, int i, float x, float y, int color) {
        stroke(color, 4);
        switch (i) {
            case 0:
                c.drawRoundRect(x - 20, y - 22, x + 20, y - 3, 4, 4, p);
                c.drawRoundRect(x - 20, y + 4, x + 20, y + 23, 4, 4, p);
                break;
            case 1:
                for (int k = 0; k < 4; k++) {
                    float l = x - 21 + (k % 2) * 25, t = y - 21 + (k / 2) * 25;
                    c.drawRoundRect(l, t, l + 17, t + 17, 4, 4, p);
                }
                break;
            case 2:
                path.reset();
                path.moveTo(x - 22, y - 1);
                path.lineTo(x, y - 21);
                path.lineTo(x + 22, y - 1);
                path.moveTo(x - 15, y - 5);
                path.lineTo(x - 15, y + 20);
                path.lineTo(x + 15, y + 20);
                path.lineTo(x + 15, y - 5);
                c.drawPath(path, p);
                fill(color);
                Ui.star(c, p, x, y + 6, 10);
                break;
            case 3:
                for (int k = -1; k <= 1; k++) {
                    line(c, x - 22, y + k * 15, x + 22, y + k * 15, 4, color);
                    circle(c, x + (k == 0 ? 10 : -9), y + k * 15, 7, color);
                }
                break;
            case 4:
                line(c, x - 22, y + 21, x + 22, y + 21, 4, color);
                line(c, x - 14, y + 11, x - 14, y + 1, 7, color);
                line(c, x, y + 11, x, y - 20, 7, color);
                line(c, x + 14, y + 11, x + 14, y - 9, 7, color);
                break;
            default:
                path.reset();
                path.moveTo(x - 18, y + 20);
                path.lineTo(x - 15, y + 6);
                path.lineTo(x + 11, y - 20);
                path.lineTo(x + 22, y - 9);
                path.lineTo(x - 4, y + 17);
                path.close();
                c.drawPath(path, p);
        }
    }

    private void tileIcon(Canvas c, String id, float x, float y, float r, int color) {
        String k = id == null ? "" : id.toLowerCase(Locale.ROOT);
        stroke(color, Math.max(2.5f, r * 0.16f));
        if (k.equals("landscape")) {
            c.drawRoundRect(x - r, y - r * 0.6f, x + r, y + r * 0.6f, 6, 6, p);
            c.drawLine(x + r * 0.65f, y - r * 0.2f, x + r * 0.65f, y + r * 0.2f, p);
        } else if (k.equals("dark")) {
            path.reset();
            path.moveTo(x + r * 0.25f, y - r * 0.9f);
            path.cubicTo(x - r * 1.3f, y - r * 0.9f, x - r * 1.2f, y + r, x + r * 0.15f, y + r * 0.9f);
            path.quadTo(x + r * 0.7f, y + r * 0.85f, x + r * 0.9f, y + r * 0.35f);
            path.cubicTo(x - r * 0.2f, y + r * 0.6f, x - r * 0.5f, y - r * 0.4f, x + r * 0.25f, y - r * 0.9f);
            c.drawPath(path, p);
        } else if (k.equals("stay_awake")) {
            path.reset();
            path.moveTo(x - r, y);
            path.quadTo(x, y - r, x + r, y);
            path.quadTo(x, y + r, x - r, y);
            c.drawPath(path, p);
            circle(c, x, y, r * 0.26f, color);
        } else if (k.equals("dnd")) {
            c.drawCircle(x, y, r * 0.85f, p);
            c.drawLine(x - r * 0.45f, y, x + r * 0.45f, y, p);
        } else if (k.equals("focus")) {
            for (int dx = -1; dx <= 1; dx += 2) {
                for (int dy = -1; dy <= 1; dy += 2) {
                    float ex = x + dx * r * 0.9f, ey = y + dy * r * 0.9f;
                    c.drawLine(ex, ey, ex - dx * r * 0.5f, ey, p);
                    c.drawLine(ex, ey, ex, ey - dy * r * 0.5f, p);
                }
            }
            circle(c, x, y, r * 0.28f, color);
        } else if (k.equals("auto")) {
            c.drawCircle(x, y, r * 0.9f, p);
            fill(color);
            path.reset();
            path.moveTo(x - r * 0.25f, y - r * 0.4f);
            path.lineTo(x + r * 0.45f, y);
            path.lineTo(x - r * 0.25f, y + r * 0.4f);
            path.close();
            c.drawPath(path, p);
        } else if (k.contains("fan")) {
            fanIcon(c, x, y, r, color);
        } else if (k.contains("perf") || k.contains("cpu")) {
            c.drawRoundRect(x - r * 0.65f, y - r * 0.65f, x + r * 0.65f, y + r * 0.65f, 4, 4, p);
            for (int i = -1; i <= 1; i++) {
                float o = i * r * 0.35f;
                c.drawLine(x + o, y - r, x + o, y - r * 0.65f, p);
                c.drawLine(x + o, y + r * 0.65f, x + o, y + r, p);
                c.drawLine(x - r, y + o, x - r * 0.65f, y + o, p);
                c.drawLine(x + r * 0.65f, y + o, x + r, y + o, p);
            }
        } else if (k.contains("lock") || k.contains("sleep")) {
            c.drawRoundRect(x - r * 0.75f, y - r * 0.15f, x + r * 0.75f, y + r, 5, 5, p);
            c.drawArc(x - r * 0.45f, y - r, x + r * 0.45f, y + r * 0.2f, 180, 180, false, p);
        } else if (k.contains("clean") || k.contains("mem") || k.contains("ram")) {
            line(c, x + r * 0.8f, y - r, x - r * 0.05f, y - r * 0.05f, r * 0.16f, color);
            stroke(color, Math.max(2.5f, r * 0.16f));
            path.reset();
            path.moveTo(x - r * 0.35f, y - r * 0.35f);
            path.lineTo(x + r * 0.35f, y + r * 0.35f);
            path.lineTo(x - r * 0.35f, y + r);
            path.lineTo(x - r, y + r * 0.35f);
            path.close();
            c.drawPath(path, p);
        } else if (k.contains("led") || k.contains("light") || k.contains("stick")) {
            stickIcon(c, x, y, r, color);
        } else if (k.contains("vib") || k.contains("rumble") || k.contains("haptic")) {
            c.drawRoundRect(x - r * 0.45f, y - r * 0.85f, x + r * 0.45f, y + r * 0.85f, 5, 5, p);
            for (int d = -1; d <= 1; d += 2) {
                c.drawLine(x + d * r * 0.85f, y - r * 0.4f, x + d * r * 0.85f, y + r * 0.4f, p);
            }
        } else if (k.contains("power") || k.contains("bypass") || k.contains("charg") || k.contains("supply")) {
            path.reset();
            path.moveTo(x + r * 0.2f, y - r);
            path.lineTo(x - r * 0.55f, y + r * 0.15f);
            path.lineTo(x, y + r * 0.15f);
            path.lineTo(x - r * 0.2f, y + r);
            path.lineTo(x + r * 0.55f, y - r * 0.15f);
            path.lineTo(x, y - r * 0.15f);
            path.close();
            c.drawPath(path, p);
        } else if (k.equals("controller") || k.contains("style") || k.contains("pad") || k.contains("button") || k.contains("abxy")) {
            c.drawRoundRect(x - r, y - r * 0.6f, x + r, y + r * 0.6f, r * 0.5f, r * 0.5f, p);
            c.drawLine(x - r * 0.65f, y, x - r * 0.2f, y, p);
            c.drawLine(x - r * 0.42f, y - r * 0.23f, x - r * 0.42f, y + r * 0.23f, p);
            circle(c, x + r * 0.55f, y - r * 0.15f, r * 0.11f, color);
            circle(c, x + r * 0.3f, y + r * 0.18f, r * 0.11f, color);
        } else if (k.contains("wifi")) {
            for (int i = 1; i <= 3; i++) {
                arc(c, x, y + r * 0.6f, r * 0.45f * i, 225, 90, r * 0.16f, color);
            }
            circle(c, x, y + r * 0.6f, r * 0.13f, color);
        } else if (k.contains("blue") || k.equals("bt")) {
            path.reset();
            path.moveTo(x - r * 0.55f, y - r * 0.5f);
            path.lineTo(x + r * 0.5f, y + r * 0.5f);
            path.lineTo(x, y + r);
            path.lineTo(x, y - r);
            path.lineTo(x + r * 0.5f, y - r * 0.5f);
            path.lineTo(x - r * 0.55f, y + r * 0.5f);
            c.drawPath(path, p);
        } else if (k.contains("hz") || k.contains("refresh") || k.contains("rotat")) {
            c.drawArc(x - r * 0.8f, y - r * 0.8f, x + r * 0.8f, y + r * 0.8f, -30, 300, false, p);
            c.drawLine(x + r * 0.7f, y - r * 0.4f, x + r * 0.9f, y - r, p);
            c.drawLine(x + r * 0.7f, y - r * 0.4f, x + r * 0.15f, y - r * 0.55f, p);
        } else if (k.contains("bright") || k.contains("night")) {
            sunIcon(c, x, y, r, color);
        } else if (k.contains("vol") || k.contains("sound") || k.contains("mute")) {
            speakerIcon(c, x, y, r, color);
        } else if (k.contains("screen") || k.contains("shot") || k.contains("record")) {
            c.drawRoundRect(x - r, y - r * 0.7f, x + r, y + r * 0.7f, 6, 6, p);
            circle(c, x, y, r * 0.28f, color);
        } else {
            fill(color);
            Ui.star(c, p, x, y, r * 1.1f);
        }
    }

    private void screensIcon(Canvas c, int mode, float x, float y, int color) {
        float t = y - 34, b = y + 5;
        stroke(color, 4.5f);
        c.drawRoundRect(x - 28, t, x + 28, t + 29, 6, 6, p);
        c.drawRoundRect(x - 28, b, x + 28, b + 29, 6, 6, p);
        if (mode == 1 || mode == 2) {
            fill(color);
            float ft = mode == 1 ? t : b;
            c.drawRoundRect(x - 19, ft + 9, x + 19, ft + 20, 3, 3, p);
        } else if (mode == 3) {
            line(c, x, y - 21, x, y + 21, 4.5f, color);
            for (int d = -1; d <= 1; d += 2) {
                line(c, x, y + d * 21, x - 9, y + d * 11, 4.5f, color);
                line(c, x, y + d * 21, x + 9, y + d * 11, 4.5f, color);
            }
        }
    }

    private void presetIcon(Canvas c, int i, float x, float y, float r, int color) {
        if (i == 0) {
            for (int k = 0; k < 3; k++) {
                double a = Math.PI * k / 3;
                float dx = (float) Math.sin(a) * r, dy = (float) Math.cos(a) * r;
                line(c, x - dx, y - dy, x + dx, y + dy, 4, color);
            }
        } else if (i == 1) {
            stroke(color, 4);
            c.drawOval(x - r, y - r * 1.05f, x + r, y - r * 0.5f, p);
            fill(color);
            Ui.star(c, p, x, y + r * 0.3f, r * 0.85f);
        } else if (i == 2) {
            fill(color);
            Ui.star(c, p, x - r * 0.15f, y + r * 0.05f, r * 1.2f);
            Ui.star(c, p, x + r * 0.75f, y - r * 0.7f, r * 0.5f);
        } else {
            arc(c, x, y, r * 0.85f, -60, 290, 4, color);
            line(c, x - r * 0.75f, y - r * 0.4f, x - r * 0.95f, y - r, 4, color);
            line(c, x - r * 0.75f, y - r * 0.4f, x - r * 0.15f, y - r * 0.5f, 4, color);
        }
    }

    private void fanIcon(Canvas c, float x, float y, float r, int color) {
        fill(color);
        for (int i = 0; i < 4; i++) {
            c.save();
            c.rotate(i * 90, x, y);
            path.reset();
            path.moveTo(x, y);
            path.cubicTo(x - r * 0.2f, y - r * 1.2f, x + r, y - r * 1.1f, x + r * 0.6f, y - r * 0.35f);
            path.close();
            c.drawPath(path, p);
            c.restore();
        }
        circle(c, x, y, r * 0.2f, color);
    }

    private void thermometer(Canvas c, float x, float y, float r, int color) {
        stroke(color, 3);
        c.drawRoundRect(x - r * 0.28f, y - r, x + r * 0.28f, y + r * 0.4f, r * 0.28f, r * 0.28f, p);
        circle(c, x, y + r * 0.6f, r * 0.45f, color);
        line(c, x, y - r * 0.3f, x, y + r * 0.5f, 4, color);
    }

    private void sunIcon(Canvas c, float x, float y, float r, int color) {
        circle(c, x, y, r * 0.45f, color);
        for (int i = 0; i < 8; i++) {
            float dx = (float) Math.cos(Math.PI * i / 4), dy = (float) Math.sin(Math.PI * i / 4);
            line(c, x + dx * r * 0.72f, y + dy * r * 0.72f, x + dx * r, y + dy * r, 3, color);
        }
    }

    private void speakerIcon(Canvas c, float x, float y, float r, int color) {
        fill(color);
        path.reset();
        path.moveTo(x - r, y - r * 0.35f);
        path.lineTo(x - r * 0.5f, y - r * 0.35f);
        path.lineTo(x, y - r * 0.85f);
        path.lineTo(x, y + r * 0.85f);
        path.lineTo(x - r * 0.5f, y + r * 0.35f);
        path.lineTo(x - r, y + r * 0.35f);
        path.close();
        c.drawPath(path, p);
        arc(c, x, y, r * 0.45f, -50, 100, 3, color);
        arc(c, x, y, r * 0.9f, -50, 100, 3, color);
    }

    private void stickIcon(Canvas c, float x, float y, float r, int color) {
        circle(c, x, y - r * 0.6f, r * 0.38f, color);
        line(c, x, y - r * 0.4f, x, y + r * 0.45f, Math.max(3, r * 0.18f), color);
        stroke(color, Math.max(2.5f, r * 0.16f));
        c.drawRoundRect(x - r * 0.8f, y + r * 0.45f, x + r * 0.8f, y + r * 0.95f, 4, 4, p);
    }

    // ---------------------------------------------------------------- primitives

    private void fill(int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    private void stroke(int color, float width) {
        fill(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    private void circle(Canvas c, float x, float y, float r, int color) {
        fill(color);
        c.drawCircle(x, y, r, p);
    }

    private void ring(Canvas c, float x, float y, float r, float width, int color) {
        stroke(color, width);
        c.drawCircle(x, y, r, p);
    }

    private void arc(Canvas c, float x, float y, float r, float start, float sweep, float width, int color) {
        stroke(color, width);
        c.drawArc(x - r, y - r, x + r, y + r, start, sweep, false, p);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, float width, int color) {
        stroke(color, width);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private void text(Canvas c, String t, float x, float y, float size, int color, Typeface face,
            Paint.Align align) {
        t = tr(t);
        fill(color);
        p.setTypeface(face);
        p.setTextSize(size);
        p.setTextAlign(align);
        c.drawText(t, x, y, p);
    }

    /**
     * Centred big text. Words use the display face, thickened because Italiana is hair thin; anything
     * with digits uses the serif, since Italiana's old-style figures make 1 read as I.
     */
    private void heavy(Canvas c, String t, float x, float y, float size, int color, float weight) {
        t = tr(t);
        fill(color);
        boolean numeric = hasDigit(t);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeWidth(numeric ? 0 : weight);
        p.setTypeface(numeric ? serif : display);
        p.setTextSize(numeric ? size * 0.86f : size);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(t, x, y, p);
    }

    private static boolean hasDigit(String t) {
        for (int i = 0; i < t.length(); i++) if (Character.isDigit(t.charAt(i))) return true;
        return false;
    }

    private float measure(String t, float size, Typeface face) {
        t = tr(t);
        p.setTypeface(face);
        p.setTextSize(size);
        return p.measureText(t);
    }

    private float fit(String t, float size, float room, Typeface face) {
        float width = measure(t, size, face);
        return width <= room ? size : size * room / width;
    }

    private String ellipsize(String t, float size, Typeface face, float room) {
        if (t == null) return "";
        t = tr(t);
        if (measure(t, size, face) <= room) return t;
        int n = p.breakText(t, true, room - p.measureText("\u2026"), null);
        return t.substring(0, Math.max(0, n)).trim() + "\u2026";
    }

    /** Up to two centred lines, broken at the space that balances them best. */
    private void label(Canvas c, String t, float x, float y, float room, float size, int color) {
        if (t == null) return;
        t = tr(t);
        if (measure(t, size, serif) <= room) {
            text(c, t, x, y, size, color, serif, Paint.Align.CENTER);
            return;
        }
        int best = -1;
        float width = Float.MAX_VALUE;
        for (int i = t.indexOf(' '); i >= 0; i = t.indexOf(' ', i + 1)) {
            float longest = Math.max(measure(t.substring(0, i), size, serif),
                    measure(t.substring(i + 1), size, serif));
            if (longest < width) { width = longest; best = i; }
        }
        if (best < 0) {
            text(c, ellipsize(t, size, serif, room), x, y, size, color, serif, Paint.Align.CENTER);
            return;
        }
        text(c, ellipsize(t.substring(0, best), size, serif, room), x, y, size, color, serif, Paint.Align.CENTER);
        text(c, ellipsize(t.substring(best + 1), size, serif, room), x, y + size * 1.15f, size, color, serif,
                Paint.Align.CENTER);
    }

    // ---------------------------------------------------------------- values

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    private static String number(float v, int places) {
        return Float.isNaN(v) ? "\u2014" : String.format(Locale.US, "%." + places + "f", v);
    }

    private String degrees(float v) {
        if (Float.isNaN(v)) return "\u2014";
        return fahrenheit ? Math.round(v * 9 / 5 + 32) + "\u00B0F" : Math.round(v) + "\u00B0C";
    }

    private static String percent(float v) { return Float.isNaN(v) || v < 0 ? "\u2014" : Math.round(v) + "%"; }

    private static String duration(int minutes) {
        if (minutes < 0) return "\u2014";
        return minutes < 60 ? minutes + "m" : (minutes / 60) + "h " + (minutes % 60) + "m";
    }

    private String fanName() {
        switch (s.fanMode) {
            case 0: return "Off";
            case 1: return "Quiet";
            case 4: return "Smart";
            case 5: return "Sport";
            case 6: return "Custom";
            default: return "\u2014";
        }
    }

    // ---------------------------------------------------------------- touch

    private Hit find(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).r.contains(x, y)) return hits.get(i);
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - bars.left) / unit, y = (e.getY() - bars.top) / unit;
        float slop = ViewConfiguration.get(getContext()).getScaledTouchSlop() / unit;
        if (locked) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) lockDown = e.getDownTime();
            if (e.getActionMasked() == MotionEvent.ACTION_UP && e.getEventTime() - lockDown >= 800) {
                locked = false;
                invalidate();
            }
            return true;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = lastY = y;
                scrolling = swiped = false;
                pressed = null;
                dragging = null;
                for (Slide slide : slides) {
                    if (slide.r.contains(x, y)) {
                        dragging = slide;
                        drag(x, false);
                        return true;
                    }
                }
                pressed = find(x, y);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging != null) {
                    drag(x, false);
                    return true;
                }
                if (!scrolling && maxScroll > 0 && scrollArea.contains(downX, downY) && Math.abs(y - downY) > slop) {
                    scrolling = true;
                    pressed = null;
                }
                if (scrolling) {
                    scroll = Math.max(0, Math.min(maxScroll, scroll + lastY - y));
                    lastY = y;
                    invalidate();
                } else if (tileArea.contains(downX, downY) && (swiped || (Math.abs(x - downX) > slop
                        && Math.abs(x - downX) > Math.abs(y - downY) * 1.5f))) {
                    if (tileAnim != null) tileAnim.cancel();
                    swiped = true;
                    pressed = null;
                    int last = Math.max(0, (shownTiles().size() + 7) / 8 - 1);
                    float dx = x - downX;
                    boolean edge = (dx > 0 && tilePage == 0) || (dx < 0 && tilePage == last);
                    tileShift = edge ? dx * 0.25f : dx;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if ("themes".equals(popup) && Math.abs(x - downX) > 120
                        && Math.abs(x - downX) > Math.abs(y - downY)) {
                    turnThemes(x < downX ? 1 : -1);
                } else if (swiped) {
                    endSwipe();
                } else if (dragging != null) {
                    drag(x, true);
                } else if (pressed != null) {
                    Hit now = find(x, y);
                    if (now != null && now.key.equals(pressed.key)) {
                        playSoundEffect(android.view.SoundEffectConstants.CLICK);
                        now.action.run();
                        performClick();
                        invalidate();
                    }
                }
                pressed = null;
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (swiped) endSwipe();
                if (dragging != null) release(dragValue);
                pressed = null;
                return true;
            default:
                return true;
        }
    }

    private void endSwipe() {
        swiped = false;
        float width = tileArea.width(), shift = tileShift;
        int last = Math.max(0, (shownTiles().size() + 7) / 8 - 1);
        int next = shift < -width * 0.18f && tilePage < last ? tilePage + 1
                : shift > width * 0.18f && tilePage > 0 ? tilePage - 1 : tilePage;
        if (next != tilePage) shift += next > tilePage ? width : -width;
        tilePage = next;
        settle(shift);
    }

    @Override public boolean performClick() { return super.performClick(); }

    private void drag(float x, boolean done) {
        RectF r = dragging.r;
        dragValue = clamp((x - r.left - 76) / (r.width() - 76));
        if (done) release(dragValue);
        else actions.slider(dragging.which, dragValue, false);
        invalidate();
    }

    private void release(float value) {
        int which = dragging.which;
        long until = SystemClock.uptimeMillis() + 1500;
        for (int i = 0; i < held.length; i++) {
            if (i == which || linked(which, i)) {
                held[i] = value;
                heldUntil[i] = until;
            }
        }
        dragging = null;
        actions.slider(which, value, true);
    }
}
