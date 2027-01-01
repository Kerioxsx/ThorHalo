package com.antonio.thorhalo.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.fonts.Font;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import android.os.SystemClock;
import android.util.LruCache;
import android.util.SparseBooleanArray;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import com.antonio.thorhalo.hud.DashActions;
import com.antonio.thorhalo.hud.DashState;
import com.antonio.thorhalo.theme.Kit;
import com.antonio.thorhalo.theme.Skin;
import com.antonio.thorhalo.theme.Skins;
import com.antonio.thorhalo.theme.Theme;
import com.antonio.thorhalo.theme.Themes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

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
    /** Which of the skin's fonts to write in. PLAIN is the system font, for what the others cannot write. */
    private enum Face { TITLE, BODY, BOLD, PLAIN }
    private static final Face TITLE = Face.TITLE, BODY = Face.BODY, BOLD = Face.BOLD, PLAIN = Face.PLAIN;

    private final Kit kit;
    private Skin skin;
    private final Typeface[] faces = new Typeface[4];
    /** Half the height of a capital at text size 1, to centre writing on a line. */
    private final float[] halfCap = new float[4];
    /** The font for big numbers and the height of its digits at text size 1. */
    private Face digits = BODY;
    private float digitHeight = 0.7f;
    /** Whether the title font can write the very big FPS figure, and the font for short words in small cards. */
    private boolean bigTitle;
    private Face small = TITLE;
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
     * controls. ink, plain: writing on a button that is on or not. lively: gauges and glows. line: a tint,
     * used with its own alpha.
     */
    private int onOrb;
    private int hi, paper, soft, dim, solid, ink, plain, lively, line, alert, onAlert;
    /** Kept in a field: SharedPreferences only holds its listeners weakly. */
    private final SharedPreferences.OnSharedPreferenceChangeListener lookChanged = (sp, key) -> {
        if ("textures".equals(key)) {
            // Minecraft pictures came or went, so everything drawn from them is out of date.
            dropBackground();
            SWATCHES.evictAll();
        }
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
        kit = new Kit(c, 1);
        migrateTheme(c);
        applyTheme();
        page = Math.max(HOME, Math.min(EDIT, prefs.getInt("page", HOME)));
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
        skin = Skins.of(theme);
        hi = paper = theme.text;
        soft = dim = theme.muted;
        solid = lively = 0xFF000000 | theme.accent;
        ink = skin.onButton(Skin.ON, theme);
        plain = skin.onButton(Skin.NORMAL, theme);
        line = theme.text & 0xFFFFFF;
        alert = 0xFF000000 | theme.alert;
        onAlert = Skin.on(alert);
        faces[TITLE.ordinal()] = skin.title(kit);
        faces[BODY.ordinal()] = skin.body(kit);
        faces[BOLD.ordinal()] = skin.bold(kit);
        faces[PLAIN.ordinal()] = Typeface.DEFAULT;
        for (int i = 0; i < faces.length; i++) halfCap[i] = heightOf(faces[i], "H") / 2;
        onOrb = holderInk();
        bigTitle = lining(faces[TITLE.ordinal()]);
        small = strokes(faces[TITLE.ordinal()], "1") > 1 || strokes(faces[TITLE.ordinal()], "l") > 1 ? BOLD : TITLE;
        digits = !"rose".equals(theme.id) && figures(faces[TITLE.ordinal()]) ? TITLE // Rose is script: too fine when small
                : !point(faces[TITLE.ordinal()]) && figures(faces[BODY.ordinal()]) ? BODY // stays light
                : figures(faces[BOLD.ordinal()]) ? BOLD : PLAIN;
        digitHeight = heightOf(faces[digits.ordinal()], "8");
    }

    /** The icon colour for an idle holder: the skin's own, unless its material is too close to that in tone. */
    private int holderInk() {
        Bitmap b = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFF000000 | theme.ink);
        skin.panel(c, new RectF(-200, -200, 320, 320), 0, Skin.NORMAL, kit, theme);
        skin.orb(c, 60, 60, 46, false, kit, theme);
        float sum = 0;
        int n = 0;
        for (int y = 38; y <= 82; y += 4) for (int x = 38; x <= 82; x += 4, n++) sum += Color.luminance(b.getPixel(x, y));
        float ground = sum / n + 0.05f, own = Color.luminance(plain) + 0.05f;
        if (Math.max(ground, own) / Math.min(ground, own) >= 3) return plain;
        return ground > 0.23f ? 0xFF0B0B0D : 0xFFFFFFFF;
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
        dropBackground();
        synchronized (WANTED) { WANTED.clear(); }
        super.onDetachedFromWindow();
    }

    /** The backdrop, drawn once and kept while a dashboard is open. */
    private static Bitmap background;
    private static Theme backgroundTheme;

    private static synchronized Bitmap background(Kit kit, Theme t, int vw, int vh, float unit) {
        if (background == null || backgroundTheme != t || background.getWidth() != vw
                || background.getHeight() != vh) {
            Bitmap made = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888);
            Canvas b = new Canvas(made);
            b.scale(unit, unit);
            Skins.of(t).backdrop(b, vw / unit, vh / unit, kit, t);
            background = made;
            backgroundTheme = t;
        }
        return background;
    }

    private static synchronized void dropBackground() { background = null; }

    /**
     * Loads what the current theme draws with, so the first frame of the slide is not late. For a background
     * thread; the pictures and fonts end up in Kit's shared cache.
     */
    static void warm(Context c, int vw, int vh) {
        Theme t = Themes.current(c);
        Skin k = Skins.of(t);
        Kit kit = new Kit(c, 1);
        if (vw > 0 && vh > 0) background(kit, t, vw, vh, Math.min(vw / 1240f, vh / 1080f));
        Canvas to = new Canvas(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888));
        RectF box = new RectF(0, 0, 200, 80);
        k.panel(to, box, 36, Skin.NORMAL, kit, t);
        k.button(to, box, Skin.NORMAL, kit, t);
        k.button(to, box, Skin.ON, kit, t);
        k.orb(to, 0, 0, 40, true, kit, t);
        k.gauge(to, 0, 0, 40, 0.5f, kit, t);
        k.title(kit);
        k.body(kit);
        k.bold(kit);
    }

    // ---------------------------------------------------------------- theme picker

    private void openThemes() {
        int i = Math.max(0, Themes.all().indexOf(theme));
        themeCursor = i;
        themePage = i / PER_PAGE;
        themeKeys = false;
        requestFocus();
        // A newly imported Minecraft pack changes how its themes look.
        long pack = Kit.packFolder(getContext()).lastModified();
        if (pack != swatchStamp) SWATCHES.evictAll();
        swatchStamp = pack;
        openPopup("themes");
    }

    private void turnThemes(int by) {
        int pages = (Themes.all().size() + PER_PAGE - 1) / PER_PAGE;
        themePage = (themePage + by + pages) % pages;
        themeCursor = themePage * PER_PAGE;
        synchronized (WANTED) { WANTED.clear(); } // the page now on screen goes first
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
        popupTitle(c, card, spanish ? "Temas" : "Themes");

        float gap = 18, cw = (card.width() - 56 - gap * 3) / 4, ch = 240;
        for (int i = themePage * PER_PAGE; i < Math.min(all.size(), (themePage + 1) * PER_PAGE); i++) {
            final Theme t = all.get(i);
            int k = i - themePage * PER_PAGE;
            float x = card.left + 28 + (k % 4) * (cw + gap), y = card.top + 120 + (k / 4) * (ch + gap);
            RectF r = new RectF(x, y, x + cw, y + ch);
            swatch(c, r, t);
            Skin own = Skins.of(t);
            stroke(t == theme ? lively : alpha(0x70, line), t == theme ? 7 : 1.5f);
            c.drawPath(own.outline(r, 30 * own.corner), p);
            if (t == theme) {
                circle(c, r.right - 26, r.top + 26, 20, lively);
                tick(c, r.right - 26, r.top + 26, Skin.on(lively));
            }
            if (themeKeys && i == themeCursor) {
                stroke(hi, 4);
                c.drawPath(own.outline(new RectF(r.left - 9, r.top - 9, r.right + 9, r.bottom + 9),
                        38 * own.corner), p);
            }
            hit("theme:" + t.id, r, () -> pick(t));
        }

        // The next page is made ahead of time.
        for (int i = 0; i < PER_PAGE; i++) {
            int n = (themePage + 1) % pages * PER_PAGE + i;
            if (n < all.size() && all.get(n) != theme && SWATCHES.get(all.get(n).id) == null)
                want(all.get(n), Math.round(cw), Math.round(ch));
        }

        float y = card.bottom - 112;
        RectF prev = new RectF(card.left + 28, y, card.left + 268, y + 90);
        RectF next = new RectF(card.right - 268, y, card.right - 28, y + 90);
        skin.button(c, prev, state("themePrev"), kit, theme);
        skin.button(c, next, state("themeNext"), kit, theme);
        arrow(c, prev.centerX(), prev.centerY(), 17, 180, plain);
        arrow(c, next.centerX(), next.centerY(), 17, 0, plain);
        hit("themePrev", prev, () -> turnThemes(-1));
        hit("themeNext", next, () -> turnThemes(1));
        text(c, (themePage + 1) + " / " + pages, w / 2, middle(y + 45, 32, BODY), 32, soft, BODY, Paint.Align.CENTER);
        c.restoreToCount(layer);
    }

    /** Finished previews by theme id, shared so that opening the picker again is instant. */
    private static final LruCache<String, Bitmap> SWATCHES = new LruCache<String, Bitmap>(12 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static long swatchStamp;
    /** Previews still to make, the next one first. */
    private static final ArrayDeque<Theme> WANTED = new ArrayDeque<>();
    private static boolean making;

    /** A theme's preview, or its plain colours until the picture is ready. */
    private void swatch(Canvas c, RectF r, Theme t) {
        Bitmap made = SWATCHES.get(t.id);
        if (made != null) {
            fill(0xFFFFFFFF);
            p.setFilterBitmap(true);
            c.drawBitmap(made, null, r, p);
            return;
        }
        int pw = Math.round(r.width()), ph = Math.round(r.height());
        if (t == theme) {
            // Everything it needs is loaded already, and its skin is busy on this thread.
            SWATCHES.put(t.id, preview(t, kit, pw, ph));
            invalidate();
        }
        Skin own = Skins.of(t);
        fill(0xFF000000 | t.ink);
        c.drawPath(own.outline(r, 30 * own.corner), p);
        text(c, t.name, r.centerX(), middle(r.centerY(), 28, BOLD), 28, t.text, BOLD, Paint.Align.CENTER,
                r.width() - 30);
        if (t != theme) want(t, pw, ph);
    }

    /** Makes previews one at a time on a quiet thread. */
    private void want(Theme t, int pw, int ph) {
        synchronized (WANTED) {
            if (!WANTED.contains(t)) WANTED.addLast(t);
            if (making) return;
            making = true;
        }
        Context app = getContext().getApplicationContext();
        Thread work = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            Kit own = new Kit(app, 1);
            while (true) {
                Theme next;
                synchronized (WANTED) {
                    next = WANTED.peekFirst();
                    if (next == null) {
                        making = false;
                        return;
                    }
                }
                try {
                    SWATCHES.put(next.id, preview(next, own, pw, ph));
                } catch (RuntimeException | OutOfMemoryError e) {
                    android.util.Log.w("ThorHaloDash", "No preview for " + next.id, e);
                    // An empty picture, so it is not tried again on every frame.
                    SWATCHES.put(next.id, Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888));
                }
                synchronized (WANTED) { WANTED.remove(next); }
                postInvalidate();
            }
        }, "swatches");
        work.start();
    }

    /** The theme in miniature: its own photo, emblems, panel, title font, gauge and buttons. */
    private static Bitmap preview(Theme t, Kit kit, int pw, int ph) {
        Skin k = Skins.of(t);
        Bitmap out = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float scale = 0.5f, w = pw / scale, h = ph / scale;
        c.scale(scale, scale);
        RectF all = new RectF(0, 0, w, h);
        c.save();
        c.clipPath(k.outline(all, 60 * k.corner));
        smallBackdrop(c, k, t, kit, w, h);

        float cx = w / 2, crest = Math.min(150, 96 * aspect(kit.context, k, "crest"));
        float flank = Math.min(130, 84 * aspect(kit.context, k, "side"));
        k.crest(c, cx, 76, crest, 255, kit, t);
        float out1 = crest > 0 ? crest / 2 + 22 : 12;
        k.side(c, cx - out1 - flank / 2, 76, flank, false, 255, kit, t);
        k.side(c, cx + out1 + flank / 2, 76, flank, true, 255, kit, t);

        RectF card = new RectF(26, 150, w - 26, h - 26);
        k.panel(c, card, 44, Skin.NORMAL, kit, t);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(k.title(kit));
        String name = k.upperTitles ? t.name.toUpperCase(Locale.ROOT) : t.name;
        for (int i = 0; i < name.length(); i++) {
            if (name.charAt(i) != ' ' && !owns(p.getTypeface(), name.codePointAt(i))) {
                p.setTypeface(k.bold(kit));
                break;
            }
        }
        float size = 68 * k.titleScale;
        p.setTextSize(size);
        float wide = p.measureText(name), room = card.width() - 50;
        if (wide > room) p.setTextSize(size *= room / wide);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(t.text);
        c.drawText(name, cx, card.top + 74 + heightOf(p.getTypeface(), "H") * size / 2, p);

        float y = card.bottom - 78;
        boolean under = k.gauge == Skin.Gauge.BAR || k.gauge == Skin.Gauge.BLOCKS;
        k.orb(c, card.left + 76, y, 42, true, kit, t);
        k.button(c, new RectF(card.left + 142, y - 32, card.right - 148, y + 32), Skin.NORMAL, kit, t);
        k.button(c, new RectF(card.left + 142, y - 32, cx + 20, y + 32), Skin.ON, kit, t);
        k.gauge(c, card.right - 78, under ? y - 32 : y, 42, 0.68f, kit, t);
        c.restore();
        return out;
    }

    /** The backdrop for a preview. Plain photo backdrops are decoded at a quarter of their size. */
    private static void smallBackdrop(Canvas c, Skin k, Theme t, Kit kit, float w, float h) {
        Bitmap photo = null;
        if (!overrides(k, "backdrop") && k.photo != null && !k.photo.startsWith("mc:")) {
            int id = kit.context.getResources().getIdentifier(k.photo, "drawable", kit.context.getPackageName());
            if (id != 0) {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inScaled = false;
                o.inSampleSize = 4;
                photo = android.graphics.BitmapFactory.decodeResource(kit.context.getResources(), id, o);
            }
        }
        if (photo == null) {
            // Laid out as on the real screen, then made smaller, so that drawn scenes keep their shape.
            float s = Math.max(w / 1240, h / 1080);
            c.save();
            c.translate((w - 1240 * s) / 2, (h - 1080 * s) / 2);
            c.scale(s, s);
            k.backdrop(c, 1240, 1080, kit, t);
            c.restore();
            return;
        }
        float s = Math.max(w / photo.getWidth(), h / photo.getHeight());
        float pw = photo.getWidth() * s, ph = photo.getHeight() * s;
        c.drawBitmap(photo, null, new RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        if (k.veil != 0) c.drawColor(k.veil);
        photo.recycle();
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

    /** An outline in the theme's own shape opens from the middle while its emblems sweep outwards. */
    private void burst(Canvas c) {
        float left = clamp(1 - arrive), out = arrive;
        int a = Math.round(200 * left);
        c.save();
        c.scale(unit, unit);
        float cx = w / 2, cy = h / 2, half = 90 + out * 620;
        float round = skin.shape == Skin.Shape.ROUND ? half : 90 * skin.corner;
        stroke(alpha(Math.round(0x99 * left), lively), 10 * (1 - out) + 2);
        c.drawPath(skin.outline(new RectF(cx - half, cy - half, cx + half, cy + half), round), p);
        crest(c, cx, cy, 160 + out * 160, 160 + out * 160, a);
        side(c, cx - 150 - out * 300, cy, 260, 260, false, a);
        side(c, cx + 150 + out * 300, cy, 260, 260, true, a);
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
        c.drawBitmap(background(kit, theme, vw, vh, unit), 0, 0, null);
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
            fill(alpha(0xE0, theme.ink));
            c.drawRect(-bars.left / unit, -bars.top / unit, vw / unit, vh / unit, p);
            crest(c, w / 2, h / 2 - 170, 180, 130, 255);
            text(c, "Panel locked", w / 2, h / 2 - 20, 64, hi, TITLE, Paint.Align.CENTER, w - 120);
            text(c, "Press and hold to unlock", w / 2, h / 2 + 50, 32, soft, BODY, Paint.Align.CENTER, w - 120);
        }
        c.restore();
        if (arrive < 1) burst(c);
        c.restoreToCount(whole);
    }

    private void status(Canvas c) {
        // This sits straight on the photo, so the writing carries a soft edge in the backdrop's own colour.
        halo = true;
        float mid = 41;
        String time = android.text.format.DateFormat.getTimeFormat(getContext()).format(new Date());
        float size = fit(time, 34, 190, BODY), left = M + 12 + measure(time, size, BODY);
        text(c, time, M + 12, middle(mid, size, BODY), size, paper, BODY, Paint.Align.LEFT);
        if (!s.shizuku) {
            text(c, "No access", left + 24, middle(mid, 24, BODY), 24, dim, BODY, Paint.Align.LEFT, 130);
            left += 24 + Math.min(130, measure("No access", 24, BODY));
        }

        // close button, far right
        float x = w - M - 24, y = 40;
        halo = false;
        skin.orb(c, x, y, 26, false, kit, theme);
        line(c, x - 9, y - 9, x + 9, y + 9, 3, onOrb);
        line(c, x + 9, y - 9, x - 9, y + 9, 3, onOrb);
        hit("close", new RectF(x - 38, 0, x + 38, 80), actions::close);
        halo = true;

        float right = x - 46;
        String pct = Float.isNaN(s.batteryPct) ? "\u2014" : Math.round(s.batteryPct) + "%";
        size = fit(pct, 30, 80, BODY);
        text(c, pct, right, middle(mid, size, BODY), size, paper, BODY, Paint.Align.RIGHT);
        right -= measure(pct, size, BODY) + 12;
        RectF cell = new RectF(right - 46, 30, right - 6, 52);
        stroke(paper, 2.5f);
        c.drawPath(skin.outline(cell, 5), p);
        fill(paper);
        c.drawRect(cell.right + 2, 36, cell.right + 6, 46, p);
        if (!Float.isNaN(s.batteryPct)) {
            c.drawRect(cell.left + 4, cell.top + 4,
                    cell.left + 4 + (cell.width() - 8) * clamp(s.batteryPct / 100f), cell.bottom - 4, p);
        }
        right = cell.left - 32;
        int wifi = s.wifiConnected ? paper : soft;
        for (int i = 1; i <= 3; i++) arc(c, right, 51, i * 8f, 225, 90, 3, wifi);
        circle(c, right, 51, 2.5f, wifi);
        if (!s.wifiConnected) line(c, right - 17, 30, right + 17, 54, 2.5f, soft);
        right -= 30;
        String net = Float.isNaN(s.netKBs) ? "\u2014 KB/s" : String.format(Locale.US, "%.1f KB/s", s.netKBs);
        size = fit(net, 28, 158, BODY);
        text(c, net, right, middle(mid, size, BODY), size, paper, BODY, Paint.Align.RIGHT);
        right -= measure(net, size, BODY);

        // The wordmark in the middle, between the theme's emblems, in whatever room is left.
        float cx = w / 2, room = Math.min(cx - left, right - cx) - 14;
        boolean flanked = aspect(getContext(), skin, "side") > 0;
        float flank = flanked ? Math.min(Math.min(74, 54 * aspect(getContext(), skin, "side")), room * 0.36f) : 0;
        float most = 2 * (room - (flanked ? flank + 12 : 0));
        size = fit(skin.wordmark, 46, most, TITLE);
        float half = measure(skin.wordmark, size, TITLE) / 2;
        text(c, skin.wordmark, cx, middle(mid, size, TITLE), size, hi, TITLE, Paint.Align.CENTER);
        halo = false;
        side(c, cx - half - 12 - flank / 2, mid, flank, 54, false, 255);
        side(c, cx + half + 12 + flank / 2, mid, flank, 54, true, 255);
    }

    private void nav(Canvas c, RectF r) {
        glass(c, r, 44);
        float cell = (r.width() - 24) / NAV.length;
        for (int i = 0; i < NAV.length; i++) {
            final int target = NAV_PAGE[i];
            float cx = r.left + 12 + cell * (i + 0.5f), cy = r.top + 72;
            boolean on = page == target;
            orb(c, cx, cy, 42, on, "nav" + i);
            navIcon(c, i, cx, cy, on ? ink : onOrb);
            if (on) {
                side(c, cx - 70, cy, 46, 70, false, 255);
                side(c, cx + 70, cy, 46, 70, true, 255);
                crest(c, cx, r.top + 9, 62, 40, 255);
            }
            text(c, NAV[i], cx, r.top + 147, 27, on ? hi : soft, on ? BOLD : BODY, Paint.Align.CENTER, cell - 12);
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
        smallCard(c, temp, "TEMP", degrees(s.cpuTemp), false, "unit");
        hit("unit", temp, () -> {
            fahrenheit = !fahrenheit;
            prefs.edit().putBoolean("f", fahrenheit).apply();
        });
        smallCard(c, fan, "FAN", fanName(), true, "fan");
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
        RectF pill = new RectF(cx - 140, r.top + 28, cx + 140, r.top + 94);
        // The flourish goes under everything else on the card.
        float mid = r.top + 160 + (r.height() - 276) / 2;
        side(c, cx - 112, mid, 150, 170, false, 0x3C);
        side(c, cx + 112, mid, 150, 170, true, 0x3C);
        skin.button(c, pill, pressed("hz") ? Skin.PRESSED : Skin.ON, kit, theme);
        text(c, mode, cx, middle(pill.centerY(), 29, BOLD), 29, pressed("hz") ? skin.onButton(Skin.PRESSED, theme) : ink,
                BOLD, Paint.Align.CENTER, pill.width() - 44);
        hit("hz", new RectF(pill.left - 10, pill.top - 12, pill.right + 10, pill.bottom + 12), actions::toggleHz);

        // Frame gen multiplier is remembered per game. Generated frames can't be told apart on screen,
        // so the real rate is the shown rate divided by it.
        final String genKey = "gen_" + (s.gameName == null ? "" : s.gameName);
        final int gen = prefs.getInt(genKey, 1);
        final boolean real = gen > 1 && !prefs.getBoolean("with_gen", false);
        float divide = real ? gen : 1;
        RectF genPill = new RectF(cx - 140, r.top + 108, cx + 140, r.top + 160);
        skin.button(c, genPill, state("gen"), kit, theme);
        text(c, gen > 1 ? "FRAME GEN \u00D7" + gen : "FRAME GEN OFF", cx, middle(genPill.centerY(), 22, BOLD), 22,
                plain, BOLD, Paint.Align.CENTER, genPill.width() - 40);
        hit("gen", genPill, () -> prefs.edit().putInt(genKey, gen >= 4 ? 1 : gen + 1).apply());
        if (gen > 1) hit("view", new RectF(r.left, genPill.bottom + 8, r.right, r.bottom),
                () -> prefs.edit().putBoolean("with_gen", real).apply());
        String value = number(s.fps / divide, 0);
        float tall = Math.min(190, r.height() - 290);
        if (glowing()) p.setShadowLayer(28, 0, 0, alpha(0xAA, lively));
        heavy(c, value, cx, mid, tall, r.width() - 90, hi);
        p.clearShadowLayer();
        text(c, gen <= 1 ? "CURRENT FPS" : real ? "REAL FPS (EST.)" : "WITH FRAME GEN", cx, r.bottom - 80, 27, paper,
                BODY, Paint.Align.CENTER, r.width() - 50);
        String under = "1% LOW  " + number(s.low / divide, 0);
        if (gen > 1) under += real ? "  \u00B7  SHOWN " + number(s.fps, 0)
                : "  \u00B7  REAL " + number(s.fps / gen, 0);
        text(c, under, cx, r.bottom - 38, gen > 1 ? 22 : 25, dim, BODY, Paint.Align.CENTER, r.width() - 50);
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
                    r.centerX(), r.centerY(), 28, soft, BODY, Paint.Align.CENTER, r.width() - 60);
            return;
        }
        float cellW = (r.width() - 24) / 4, rowH = (r.height() - 56) / 2;
        float radius = Math.min(46, rowH / 2 - 44);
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
                float d = i == tilePage ? 11 : 7;
                fill(i == tilePage ? lively : alpha(0x70, line));
                c.drawPath(skin.outline(new RectF(x - d, r.bottom - 24 - d, x + d, r.bottom - 24 + d), d), p);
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
            orb(c, cx, cy, radius, t.on, "tile:" + t.id);
            tileIcon(c, t.id, cx, cy, radius * 0.48f, t.on ? ink : onOrb);
            label(c, t.label, cx, cy + radius + 35, cellW - 14, 24, t.on ? hi : soft, Paint.Align.CENTER);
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

    private void smallCard(Canvas c, RectF r, String title, String value, boolean fan, String key) {
        skin.panel(c, r, 36, state(key), kit, theme);
        float cx = r.centerX(), iy = r.top + r.height() * 0.24f;
        float size = fit(title, 26, r.width() - 80, BODY), x = cx - (measure(title, size, BODY) + 46) / 2;
        if (fan) fanIcon(c, x + 18, iy, 20, hi);
        else thermometer(c, x + 18, iy, 20, hi);
        text(c, title, x + 46, middle(iy, size, BODY), size, soft, BODY, Paint.Align.LEFT);
        heavy(c, value, cx, r.top + r.height() * 0.58f, 62, r.width() - 46, hi);
        text(c, fan ? "tap to change" : "CPU", cx, r.bottom - 38, 21, dim, BODY, Paint.Align.CENTER, r.width() - 44);
    }

    private void gauge(Canvas c, float cx, float cy, float r, String name, String value, String unitName,
            float fraction) {
        skin.gauge(c, cx, cy, r, Float.isNaN(fraction) ? 0 : clamp(fraction), kit, theme);
        // Bars lie under the value instead of around it, which leaves the value more room.
        boolean under = skin.gauge == Skin.Gauge.BAR || skin.gauge == Skin.Gauge.BLOCKS;
        float room = under ? r * 1.95f : r * 1.45f;
        text(c, name, cx, middle(cy - (under ? 39 : 35), 22, BOLD), 22, soft, BOLD, Paint.Align.CENTER, r * 1.25f);
        heavy(c, value, cx, cy, under ? 52 : 50, room, hi);
        text(c, unitName, cx, middle(cy + 35, 20, BODY), 20, dim, BODY, Paint.Align.CENTER, r * 1.2f);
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
        synchronized (WANTED) { WANTED.clear(); }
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
        popupTitle(c, card, popupTitle(id));

        for (int i = 0; i < names.length; i++) {
            final int value = values[i];
            final boolean on = current == value;
            // Banning the gamepad or stopping the fan needs a second tap.
            final boolean risky = !on && (id.equals("controller") && value == 2 || id.equals("fan") && value == 0);
            boolean asking = risky && confirming("popup:" + id);
            float y = card.top + 128 + i * (row + gap);
            RectF r = new RectF(card.left + 28, y, card.right - 28, y + row);
            skin.panel(c, r, 34, state("choose:" + id + ":" + value), kit, theme);
            if (asking) {
                stroke(alert, 4);
                c.drawPath(skin.outline(r, 34 * skin.corner), p);
            }
            float ix = r.left + 78, iy = r.centerY();
            orb(c, ix, iy, 44, on, null);
            popupIcon(c, id, value, ix, iy, on ? ink : onOrb);
            float x = r.left + 148, room = r.right - 96 - x;
            if (asking) {
                text(c, "Tap again to confirm", x, iy - 2, 34, alert, BOLD, Paint.Align.LEFT, room);
                text(c, id.equals("fan") ? "No cooling \u2014 the device can overheat" : "Turns off the built-in gamepad", x, iy + 34, 23, soft,
                        BODY, Paint.Align.LEFT, room);
            } else {
                text(c, names[i], x, middle(iy, 36, on ? BOLD : BODY), 36, hi, on ? BOLD : BODY, Paint.Align.LEFT, room);
            }
            float dx = r.right - 56;
            skin.button(c, new RectF(dx - 21, iy - 21, dx + 21, iy + 21), on ? Skin.ON : Skin.NORMAL, kit, theme);
            if (on) tick(c, dx, iy, ink);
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

    /** The card behind a popup: the theme's own panel, laid over itself until nothing shows through. */
    private void popupBase(Canvas c, RectF card) {
        int thin = Math.min(theme.cardTop >>> 24, theme.cardBottom >>> 24);
        float through = 1 - Math.max(thin, 0x40) / 255f, seen = 1;
        for (int i = 0; i < 4 && seen > 0.04f; i++, seen *= through) glass(c, card, 48);
    }

    private void popupTitle(Canvas c, RectF card, String title) {
        float size = fit(title, 48, card.width() - 320, TITLE), half = measure(title, size, TITLE) / 2;
        text(c, title, w / 2, middle(card.top + 64, size, TITLE), size, hi, TITLE, Paint.Align.CENTER);
        side(c, w / 2 - half - 56, card.top + 64, 70, 60, false, 255);
        side(c, w / 2 + half + 56, card.top + 64, 70, 60, true, 255);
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
                text(c, "XB", x, middle(y, 22, BOLD), 22, color, BOLD, Paint.Align.CENTER, 34);
            } else {
                ring(c, x, y, 23, 3.5f, color);
                line(c, x - 16, y - 16, x + 16, y + 16, 3.5f, color);
            }
        } else if (id.equals("fan")) {
            fanIcon(c, x, y, value == 5 ? 27 : value == 0 ? 22 : 20, color);
            if (value == 6) line(c, x - 18, y + 24, x + 18, y + 24, 4, color);
            if (value == 0) line(c, x - 22, y - 22, x + 22, y + 22, 4, color);
            if (value == 4) text(c, "A", x + 21, y - 12, 20, color, BOLD, Paint.Align.CENTER);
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
            orb(c, cx, cy, 62, on, "screen" + i);
            screensIcon(c, i, cx, cy, on ? ink : onOrb);
            if (on) {
                side(c, cx - 100, cy, 62, 90, false, 255);
                side(c, cx + 100, cy, 62, 90, true, 255);
            }
            if (asking) ring(c, cx, cy, 72, 4, alert);
            text(c, asking ? "Tap to confirm" : names[i], cx, top.top + 214, 28,
                    asking ? alert : on ? hi : soft, on || asking ? BOLD : BODY, Paint.Align.CENTER, cell - 20);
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
        boolean marked = crest(c, r.left + 54, r.top + 53, 48, 38, 255);
        float tx = r.left + (marked ? 88 : 32);
        text(c, title, tx, middle(r.top + 53, 36, TITLE), 36, hi, TITLE, Paint.Align.LEFT, r.right - 30 - tx);
        // Four rows in both cards, so Both, Top and Bottom line up side by side.
        float row = (r.height() - 104) / 4;
        for (int i = 0; i < which.length; i++) {
            final int id = which[i];
            float cy = r.top + 86 + row * (i + 0.5f);
            float value = sliderValue(id);
            boolean off = Float.isNaN(value);
            RectF track = new RectF(r.left + 172, cy - 36, r.right - 30, cy + 36);
            boolean both = id == DashActions.BOTH_BRIGHTNESS || id == DashActions.BOTH_VOLUME;
            String name = both ? "Both" : names[i];
            float base = cy + (off ? 0 : both ? -2 : 9);
            float names0 = track.left - 12 - (r.left + 28);
            text(c, name, r.left + 28, base, 27, off ? dim : paper, both ? BOLD : BODY, Paint.Align.LEFT, names0);
            if (off) text(c, "unavailable", r.left + 28, cy + 27, 20, dim, BODY, Paint.Align.LEFT, names0);
            else if (both) text(c, "screens", r.left + 28, cy + 25, 22, soft, BODY, Paint.Align.LEFT, names0);
            int dull = off ? c.saveLayerAlpha(track.left - 20, track.top - 20, track.right + 20, track.bottom + 20, 0x80)
                    : 0;
            skin.button(c, track, Skin.NORMAL, kit, theme);
            float fillX = track.left;
            if (!off) {
                fillX = track.left + 76 + (track.width() - 76) * clamp(value);
                skin.button(c, new RectF(track.left, track.top, fillX, track.bottom), Skin.ON, kit, theme);
                slides.add(new Slide(id, track));
            }
            int mark = off ? plain : ink;
            float ix = track.left + 38;
            if (id == DashActions.STICK_LED) stickIcon(c, ix, cy, 17, mark);
            else if (id == DashActions.FAN_SPEED_SLIDER) fanIcon(c, ix, cy, 17, mark);
            else if (id == DashActions.TOP_VOLUME || id == DashActions.BOTTOM_VOLUME
                    || id == DashActions.BOTH_VOLUME) speakerIcon(c, ix, cy, 17, mark);
            else sunIcon(c, ix, cy, 17, mark);
            if (off) c.restoreToCount(dull);
            else {
                // At the right end, or just inside the filled part when that reaches it.
                String pct = Math.round(clamp(value) * 100) + "%";
                float size = fit(pct, 26, 92, BOLD);
                boolean inside = fillX > track.right - 36 - measure(pct, size, BOLD);
                text(c, pct, inside ? fillX - 24 : track.right - 26, middle(cy, size, BOLD), size,
                        inside ? ink : plain, BOLD, Paint.Align.RIGHT);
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
        heading(c, a, "Tasks", s.tasks.size() + " open", a.width() - 400);
        if (!s.tasks.isEmpty()) {
            boolean sure = confirming("clearAll");
            RectF all = new RectF(a.right - 370, a.top + 26, a.right - 150, a.top + 90);
            button(c, all, sure ? "Confirm?" : "Clear all", sure, "clearAll");
            hit("clearAll", all, () -> {
                if (!confirming("clearAll")) { ask("clearAll"); return; }
                confirmKey = null;
                for (DashState.Task task : new ArrayList<>(s.tasks)) actions.closeTask(task);
            });
        }
        RectF view = new RectF(a.left + 24, a.top + 100, a.right - 24, a.bottom - 20);
        if (s.tasks.isEmpty()) {
            text(c, s.shizuku ? "Nothing else is running" : "Tasks need access", a.centerX(), a.centerY(),
                    34, soft, TITLE, Paint.Align.CENTER, a.width() - 100);
            return;
        }
        float row = 128;
        beginScroll(c, view, s.tasks.size() * row - 16);
        for (int i = 0; i < s.tasks.size(); i++) {
            final DashState.Task t = s.tasks.get(i);
            float y = view.top - scroll + i * row;
            RectF item = new RectF(view.left, y, view.right, y + row - 16);
            if (item.bottom < view.top || item.top > view.bottom) continue;
            skin.panel(c, item, 30, Skin.NORMAL, kit, theme);
            String name = t.label == null ? t.pkg : t.label;
            String initial = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
            orb(c, item.left + 62, item.centerY(), 36, false, null);
            text(c, initial, item.left + 62, middle(item.centerY(), 38, TITLE), 38, onOrb, TITLE, Paint.Align.CENTER, 46);
            float room = item.width() - 122 - 420;
            text(c, ellipsize(name, 33, BODY, room), item.left + 122, item.centerY() - 5, 33, hi, BODY,
                    Paint.Align.LEFT);
            text(c, t.display == 0 ? "Top screen" : "Bottom screen", item.left + 122, item.centerY() + 28, 22,
                    dim, BODY, Paint.Align.LEFT, room);
            boolean asking = confirming("task" + t.id);
            RectF close = new RectF(item.right - 204, item.top + 22, item.right - 24, item.bottom - 22);
            RectF move = new RectF(close.left - 190, close.top, close.left - 24, close.bottom);
            button(c, move, "Move", false, "move" + t.id);
            button(c, close, asking ? "Confirm?" : "Close", asking, "kill" + t.id);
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
        float flank = Math.min(150, 110 * Math.max(0, aspect(getContext(), skin, "side")));
        float edge = 44 + flank / 2, room = head.width() - 2 * (flank > 0 ? 64 + flank : 50);
        side(c, head.left + edge, head.centerY(), 150, 110, false, 255);
        side(c, head.right - edge, head.centerY(), 150, 110, true, 255);
        text(c, running ? "PRESET SESSION FOR" : "PRESETS", head.centerX(), head.top + 62, 26, soft, BODY,
                Paint.Align.CENTER, room);
        String name = running ? s.gameName : "No preset session running";
        text(c, name, head.centerX(), middle(head.top + 116, 56, TITLE), 56, hi, TITLE, Paint.Align.CENTER, room);

        String[] titles = {"Cool", "Balanced", "Max", "Revert"};
        String[] notes = {"60 Hz, 70% render, quiet fan", "60\u2013120 Hz, 80% render", "Holds 120 Hz, High mode", "Put settings back"};
        String[] ids = {"cool", "balanced", "max_120", null};
        float bw = (a.width() - GAP) / 2, bh = (a.bottom - head.bottom - GAP * 3 - 130) / 2;
        for (int i = 0; i < 4; i++) {
            float x = a.left + (i % 2) * (bw + GAP), y = head.bottom + GAP + (i / 2) * (bh + GAP);
            RectF r = new RectF(x, y, x + bw, y + bh);
            skin.panel(c, r, 44, state("preset" + i), kit, theme);
            float ix = r.left + 100, iy = r.centerY();
            crest(c, r.right - 46, r.top + 42, 46, 40, 0xB0);
            orb(c, ix, iy, 58, false, "preset" + i);
            presetIcon(c, i, ix, iy, 28, onOrb);
            text(c, titles[i], r.left + 190, iy + 6, 58, hi, TITLE, Paint.Align.LEFT, bw - 220);
            text(c, notes[i], r.left + 192, iy + 50, 25, soft, BODY, Paint.Align.LEFT, bw - 218);
            final String id = ids[i];
            hit("preset" + i, r, () -> actions.preset(id));
        }
        RectF rest = new RectF(a.left, a.bottom - 130, a.right, a.bottom);
        skin.panel(c, rest, 44, state("rest"), kit, theme);
        text(c, "Rest & cool down", rest.centerX(), middle(rest.top + 47, 46, TITLE), 46, hi, TITLE, Paint.Align.CENTER,
                rest.width() - 80);
        text(c, "10 minute break, fan on Sport, screen dimmed, or sleep", rest.centerX(), rest.top + 100, 24, soft,
                BODY, Paint.Align.CENTER, rest.width() - 80);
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
            text(c, names[i], r.centerX(), r.top + 54, 24, soft, BODY, Paint.Align.CENTER, cw - 28);
            heavy(c, values[i], r.centerX(), r.top + 103, 56, cw - 56, hi);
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
        text(c, title, r.left + 34, r.top + 56, 27, soft, BODY, Paint.Align.LEFT, r.width() - 60);
        heavy(c, value, r.centerX(), r.top + 107, 70, r.width() - 50, hi);
        RectF plot = new RectF(r.left + 36, r.top + 158, r.right - 36, r.bottom - 72);
        fill(alpha(0x12, line));
        c.drawPath(skin.outline(new RectF(plot.left - 8, plot.top - 8, plot.right + 8, plot.bottom + 8),
                18 * skin.corner), p);
        for (int i = 0; i <= 2; i++) {
            float y = plot.top + plot.height() * i / 2;
            line(c, plot.left, y, plot.right, y, 1, alpha(0x30, line));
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
            text(c, "Collecting\u2026", plot.centerX(), plot.centerY() + 8, 24, dim, BODY, Paint.Align.CENTER, plot.width());
            return;
        }
        float pad = Math.max(1, (max - min) * 0.15f), lo = min - pad, span = max + pad - lo;
        switch (skin.gauge) {
            case BAR:
            case BLOCKS:
            case SEGMENTS: columns(c, plot, data, lo, span); break;
            case DOTS: dots(c, plot, data, lo, span); break;
            default: curve(c, plot, data, lo, span);
        }
        text(c, "low " + number(min, 0), plot.left, r.bottom - 34, 22, dim, BODY, Paint.Align.LEFT, plot.width() / 2 - 8);
        text(c, "high " + number(max, 0), plot.right, r.bottom - 34, 22, dim, BODY, Paint.Align.RIGHT, plot.width() / 2 - 8);
    }

    /** Graph styles follow the theme's gauge: a line for dials, columns for bars and blocks, or dots. */
    private void curve(Canvas c, RectF plot, float[] data, float lo, float span) {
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
        stroke(lively, 3.5f);
        if (glowing()) p.setShadowLayer(10, 0, 0, alpha(0xCC, lively));
        c.drawPath(path, p);
        p.clearShadowLayer();
        circle(c, lastX, lastPy, 7, lively);
    }

    private void columns(Canvas c, RectF plot, float[] data, float lo, float span) {
        float step = plot.width() / (HISTORY / 2f);
        boolean blocks = skin.gauge != Skin.Gauge.BAR;
        float block = 9, gap = 3;
        fill(lively);
        for (int i = 0; i < HISTORY; i += 2) {
            float value = Float.isNaN(data[i + 1]) ? data[i] : data[i + 1];
            if (i + 1 < HISTORY - samples || Float.isNaN(value)) continue;
            float left = plot.left + i / 2 * step, tall = Math.max(4, (value - lo) / span * plot.height());
            if (!blocks) c.drawRect(left, plot.bottom - tall, left + step - gap, plot.bottom, p);
            else for (float y = 0; y < tall; y += block + gap)
                c.drawRect(left, Math.max(plot.top, plot.bottom - y - block), left + step - gap, plot.bottom - y, p);
        }
    }

    private void dots(Canvas c, RectF plot, float[] data, float lo, float span) {
        float step = plot.width() / (HISTORY - 1);
        boolean open = false;
        path.reset();
        for (int i = HISTORY - samples; i < HISTORY; i++) {
            if (Float.isNaN(data[i])) { open = false; continue; }
            float x = plot.left + i * step, y = plot.bottom - (data[i] - lo) / span * plot.height();
            if (open) path.lineTo(x, y);
            else path.moveTo(x, y);
            open = true;
        }
        stroke(alpha(0x70, lively), 2);
        c.drawPath(path, p);
        fill(lively);
        for (int i = HISTORY - 1; i >= HISTORY - samples && i >= 0; i -= 2) {
            if (Float.isNaN(data[i])) continue;
            c.drawCircle(plot.left + i * step, plot.bottom - (data[i] - lo) / span * plot.height(),
                    i == HISTORY - 1 ? 9 : 5, p);
        }
    }

    // ---------------------------------------------------------------- edit

    private void edit(Canvas c, RectF a) {
        glass(c, a, 44);
        heading(c, a, "Edit", "", a.width() - 670);
        RectF look = new RectF(a.right - 640, a.top + 26, a.right - 250, a.top + 90);
        RectF words = new RectF(a.right - 230, a.top + 26, a.right - 30, a.top + 90);
        button(c, look, (spanish ? "Tema: " : "Theme: ") + theme.name, false, "theme");
        button(c, words, spanish ? "Espa\u00F1ol" : "English", false, "lang");
        hit("theme", look, this::openThemes);
        hit("lang", words, () -> {
            spanish = !spanish;
            prefs.edit().putBoolean("es", spanish).apply();
        });
        RectF view = new RectF(a.left + 24, a.top + 100, a.right - 24, a.bottom - 20);
        if (s.tiles.isEmpty()) {
            text(c, "No quick toggles available", a.centerX(), a.centerY(), 34, soft, TITLE, Paint.Align.CENTER,
                    a.width() - 100);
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
            skin.panel(c, item, 30, state("edit" + t.id), kit, theme);
            orb(c, item.left + 58, item.centerY(), 31, false, null);
            tileIcon(c, t.id, item.left + 58, item.centerY(), 16, onOrb);
            float room = cw - 104 - 228;
            int tone = shown ? hi : dim;
            if (measure(t.label, 28, BODY) * 0.85f <= room) text(c, t.label, item.left + 104,
                    middle(item.centerY(), 28, BODY), 28, tone, BODY, Paint.Align.LEFT, room);
            else label(c, t.label, item.left + 104, measure(t.label, 23, BODY) > room ? item.centerY() - 5
                    : middle(item.centerY(), 23, BODY), room, 23, tone, Paint.Align.LEFT);
            RectF sw = new RectF(item.right - 146, item.centerY() - 26, item.right - 20, item.centerY() + 26);
            skin.button(c, sw, shown ? Skin.ON : Skin.NORMAL, kit, theme);
            text(c, shown ? "Shown" : "Hidden", sw.centerX(), middle(sw.centerY(), 24, BOLD), 24, shown ? ink : plain,
                    BOLD, Paint.Align.CENTER, sw.width() - 30);
            scrolledHit("edit" + t.id, item, view, () -> {
                if (!hidden.remove(t.id)) hidden.add(t.id);
                prefs.edit().putStringSet("hidden", new HashSet<>(hidden)).apply();
            });
            RectF up = new RectF(sw.left - 70, sw.top, sw.left - 14, sw.bottom);
            skin.button(c, up, state("up" + t.id), kit, theme);
            arrow(c, up.centerX(), up.centerY(), 11, -90, i == 0 ? alpha(0x66, plain) : plain);
            // Added after the row so it wins where they overlap.
            scrolledHit("up" + t.id, up, view, () -> moveEarlier(t.id));
        }
        endScroll(c, view);
    }

    // ---------------------------------------------------------------- shared pieces

    private void heading(Canvas c, RectF a, String title, String note, float room) {
        boolean marked = crest(c, a.left + 58, a.top + 56, 54, 50, 255);
        float x = a.left + (marked ? 98 : 36);
        text(c, title, x, middle(a.top + 56, 48, TITLE), 48, hi, TITLE, Paint.Align.LEFT, a.left + room - x);
        text(c, note, a.right - 36, middle(a.top + 58, 26, BODY), 26, soft, BODY, Paint.Align.RIGHT, 106);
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
        c.drawPath(skin.outline(new RectF(view.right + 7, y, view.right + 15, y + size), 4), p);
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

    /** A card in the theme's own material. */
    private void glass(Canvas c, RectF r, float radius) {
        skin.panel(c, r, radius, Skin.NORMAL, kit, theme);
    }

    private boolean pressed(String key) {
        return key != null && pressed != null && key.equals(pressed.key);
    }

    private int state(String key) { return pressed(key) ? Skin.PRESSED : Skin.NORMAL; }

    private boolean glowing() {
        return skin.finish == Skin.Finish.NEON || skin.finish == Skin.Finish.GLASS && !theme.light;
    }

    /** The flanking emblem, kept inside a box of its own. Nothing is drawn for a theme without one. */
    private void side(Canvas c, float x, float y, float maxW, float maxH, boolean right, int alpha) {
        float shape = aspect(getContext(), skin, "side");
        if (shape > 0) skin.side(c, x, y, Math.min(maxW, maxH * shape), right, alpha, kit, theme);
    }

    private boolean crest(Canvas c, float x, float y, float maxW, float maxH, int alpha) {
        float shape = aspect(getContext(), skin, "crest");
        if (shape > 0) skin.crest(c, x, y, Math.min(maxW, maxH * shape), alpha, kit, theme);
        return shape > 0;
    }

    private static final Map<String, Float> ASPECTS = new ConcurrentHashMap<>();

    /**
     * Width over height of a skin's "side" or "crest" emblem, or 0 when there is none. A skin that draws its own,
     * from something other than a drawable, counts as square.
     */
    private static float aspect(Context c, Skin k, String which) {
        String name = which.equals("side") ? k.side : k.crest, key = k.getClass().getName() + which + name;
        Float known = ASPECTS.get(key);
        if (known != null) return known;
        int id = name == null ? 0 : c.getResources().getIdentifier(name, "drawable", c.getPackageName());
        Drawable d = id == 0 ? null : c.getDrawable(id);
        float shape = d != null ? Math.max(1, d.getIntrinsicWidth()) / (float) Math.max(1, d.getIntrinsicHeight())
                : overrides(k, which) ? 1 : 0;
        ASPECTS.put(key, shape);
        return shape;
    }

    /** Whether a skin has its own version of one of Skin's drawing methods. */
    private static boolean overrides(Skin k, String method) {
        for (Class<?> c = k.getClass(); c != null && c != Skin.class; c = c.getSuperclass())
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    private void orb(Canvas c, float x, float y, float r, boolean on, String key) {
        skin.orb(c, x, y, pressed(key) ? r * 0.93f : r, on, kit, theme);
    }

    private void button(Canvas c, RectF r, String label, boolean alert, String key) {
        if (alert) {
            // The theme's own button, dyed in the warning colour.
            Paint dye = new Paint();
            dye.setColorFilter(new PorterDuffColorFilter(alpha(0xE8, this.alert), PorterDuff.Mode.SRC_ATOP));
            int layer = c.saveLayer(r.left - 4, r.top - 4, r.right + 4, r.bottom + 4, dye);
            skin.button(c, r, Skin.NORMAL, kit, theme);
            c.restoreToCount(layer);
        } else skin.button(c, r, state(key), kit, theme);
        text(c, label, r.centerX(), middle(r.centerY(), 28, BOLD), 28, alert ? onAlert : plain, BOLD,
                Paint.Align.CENTER, r.width() - 36);
    }

    private void tick(Canvas c, float x, float y, int color) {
        line(c, x - 9, y + 1, x - 2, y + 8, 4, color);
        line(c, x - 2, y + 8, x + 10, y - 7, 4, color);
    }

    /** A solid arrowhead; 0 degrees points right. */
    private void arrow(Canvas c, float x, float y, float r, float degrees, int color) {
        fill(color);
        c.save();
        c.rotate(degrees, x, y);
        path.reset();
        path.moveTo(x - r * 0.6f, y - r * 0.9f);
        path.lineTo(x + r, y);
        path.lineTo(x - r * 0.6f, y + r * 0.9f);
        path.close();
        c.drawPath(path, p);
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
                c.drawRect(x - 5, y + 5, x + 5, y + 20, p);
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
            // Anything without a picture of its own: four squares.
            fill(color);
            for (int i = 0; i < 4; i++) {
                float l = x + (i % 2 == 0 ? -r * 0.8f : r * 0.15f), t = y + (i < 2 ? -r * 0.8f : r * 0.15f);
                c.drawRoundRect(l, t, l + r * 0.65f, t + r * 0.65f, 3, 3, p);
            }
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
            // Scales.
            line(c, x, y - r, x, y + r * 0.9f, 4, color);
            line(c, x - r * 0.45f, y + r * 0.9f, x + r * 0.45f, y + r * 0.9f, 4, color);
            line(c, x - r * 0.85f, y - r * 0.65f, x + r * 0.85f, y - r * 0.65f, 4, color);
            for (int d = -1; d <= 1; d += 2) {
                float px = x + d * r * 0.85f;
                line(c, px, y - r * 0.65f, px - r * 0.35f, y + r * 0.15f, 3, color);
                line(c, px, y - r * 0.65f, px + r * 0.35f, y + r * 0.15f, 3, color);
                fill(color);
                c.drawArc(px - r * 0.45f, y - r * 0.25f, px + r * 0.45f, y + r * 0.5f, 0, 180, true, p);
            }
        } else if (i == 2) {
            fill(color);
            path.reset();
            path.moveTo(x + r * 0.25f, y - r * 1.1f);
            path.lineTo(x - r * 0.7f, y + r * 0.2f);
            path.lineTo(x - r * 0.05f, y + r * 0.2f);
            path.lineTo(x - r * 0.25f, y + r * 1.1f);
            path.lineTo(x + r * 0.7f, y - r * 0.25f);
            path.lineTo(x + r * 0.05f, y - r * 0.25f);
            path.close();
            c.drawPath(path, p);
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
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    private void stroke(int color, float width) {
        fill(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        boolean sharp = skin.shape == Skin.Shape.SQUARE || skin.shape == Skin.Shape.CUT
                || skin.shape == Skin.Shape.NOTCH;
        p.setStrokeCap(sharp ? Paint.Cap.SQUARE : Paint.Cap.ROUND);
        p.setStrokeJoin(sharp ? Paint.Join.MITER : Paint.Join.ROUND);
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

    /** True while writing straight on the backdrop. */
    private boolean halo;

    private void text(Canvas c, String t, float x, float y, float size, int color, Face face, Paint.Align align) {
        float width = measure(t, size, face); // also sets the font and size
        fill(color);
        p.setTextAlign(Paint.Align.LEFT);
        if (halo) p.setShadowLayer(7, 0, 1, alpha(0xD0, theme.ink));
        c.drawText(words(t, face), align == Paint.Align.LEFT ? x : align == Paint.Align.RIGHT ? x - width
                : x - width / 2, y, p);
        if (halo) p.clearShadowLayer();
    }

    /** As above, but never wider than {@code room}: a little smaller first, then cut short. */
    private void text(Canvas c, String t, float x, float y, float size, int color, Face face, Paint.Align align,
            float room) {
        if (t == null) return;
        float width = measure(t, size, face);
        if (width > room) {
            size *= Math.max(0.72f, room / width);
            t = ellipsize(t, size, face, room * 1.03f);
        }
        text(c, t, x, y, size, color, face, align);
    }

    /** The baseline that puts writing in the middle of a line at y. */
    private float middle(float y, float size, Face face) {
        return y + halfCap[face.ordinal()] * size * scale(face);
    }

    /**
     * A big centred value around cy. Numbers are sized by the height of the digits, so every font fills the same
     * space, and use the title font only when its digits are easy to tell apart.
     */
    private void heavy(Canvas c, String t, float x, float cy, float size, float room, int color) {
        t = tr(t);
        boolean numeric = hasDigit(t);
        Face face = able(t, !numeric ? small : size > 100 && bigTitle ? TITLE : digits);
        Typeface font = faces[face.ordinal()];
        // Script capitals tower over their small letters, so words go by the small ones where those are tiny.
        float cap = numeric ? face == digits ? digitHeight : heightOf(font, "8")
                : face == TITLE && skin.upperTitles ? halfCap[face.ordinal()] * 2
                : Math.min(halfCap[face.ordinal()] * 2, heightOf(font, "x") * 1.5f);
        // size is the nominal text size; 0.62 of it is the height to fill.
        float real = size * 0.62f / Math.max(0.3f, cap) / scale(face);
        float width = measure(t, real, face);
        if (width > room) real *= room / width;
        p.setStyle(Paint.Style.FILL);
        text(c, t, x, cy + cap * real * scale(face) / 2, real, color, face, Paint.Align.CENTER);
    }

    private static boolean hasDigit(String t) {
        for (int i = 0; i < t.length(); i++) if (Character.isDigit(t.charAt(i))) return true;
        return false;
    }

    private float scale(Face face) {
        return face == TITLE ? skin.titleScale : face == PLAIN ? 1 : skin.bodyScale;
    }

    /** What is really written: translated, and in capitals where the theme's titles are. */
    private String words(String t, Face face) {
        t = tr(t);
        return face == TITLE && skin.upperTitles ? t.toUpperCase(Locale.ROOT) : t;
    }

    /** The width of some writing. Leaves the paint ready to draw it. */
    private float measure(String t, float size, Face face) {
        t = words(t, face);
        Face use = able(t, face);
        p.setTypeface(faces[use.ordinal()]);
        p.setTextSize(size * scale(use));
        return p.measureText(t);
    }

    /** The font to write with: the one asked for, or a plainer one when that lacks a character. */
    private Face able(String t, Face face) {
        while (face != PLAIN && !covers(faces[face.ordinal()], t)) face = face == TITLE ? BOLD : PLAIN;
        return face;
    }

    private static final Map<Typeface, SparseBooleanArray> OWNED = new ConcurrentHashMap<>();

    private static boolean covers(Typeface font, String t) {
        for (int i = 0; i < t.length(); ) {
            int ch = t.codePointAt(i);
            if (!Character.isWhitespace(ch) && !owns(font, ch)) return false;
            i += Character.charCount(ch);
        }
        return true;
    }

    /** Whether the font itself has the character, rather than the system filling in for it. */
    private static boolean owns(Typeface font, int ch) {
        SparseBooleanArray known = OWNED.computeIfAbsent(font, f -> new SparseBooleanArray());
        synchronized (known) {
            int at = known.indexOfKey(ch);
            if (at >= 0) return known.valueAt(at);
            Paint probe = new Paint();
            probe.setTypeface(font);
            String t = new String(Character.toChars(ch));
            boolean has = probe.hasGlyph(t);
            if (has && ch > 0x7F) {
                try {
                    Font used = shape(t, probe), usual = shape("a", probe);
                    has = used == null || usual == null || used.equals(usual);
                } catch (RuntimeException | LinkageError e) {
                    // Only hasGlyph to go by.
                }
            }
            known.put(ch, has);
            return has;
        }
    }

    private static Font shape(String t, Paint paint) {
        PositionedGlyphs g = TextRunShaper.shapeTextRun(t, 0, t.length(), 0, t.length(), 0, 0, false, paint);
        return g.glyphCount() == 0 ? null : g.getFont(0);
    }

    /** Height of some writing at text size 1. */
    private static float heightOf(Typeface font, String t) {
        android.graphics.Rect box = bounds(font, t);
        return Math.max(20, box.height()) / 100f;
    }

    private static android.graphics.Rect bounds(Typeface font, String t) {
        Paint probe = new Paint();
        probe.setTypeface(font);
        probe.setTextSize(100);
        android.graphics.Rect box = new android.graphics.Rect();
        probe.getTextBounds(t, 0, t.length(), box);
        return box;
    }

    /** Whether a font's digits are all there and of one height: old-style figures sink and shrink. */
    private static boolean lining(Typeface font) {
        int low = Integer.MAX_VALUE, high = 0;
        for (char d = '0'; d <= '9'; d++) {
            if (!owns(font, d)) return false;
            android.graphics.Rect box = bounds(font, String.valueOf(d));
            if (box.bottom > 9) return false;
            low = Math.min(low, box.height());
            high = Math.max(high, box.height());
        }
        return low > high * 0.8f;
    }

    /**
     * Whether the digits also stay clear when small: not hollow, striped, shadowed, or so finely drawn
     * that a 4 reads as a 1 or 1.84 as 184.
     */
    private static boolean figures(Typeface font) {
        return lining(font) && strokes(font, "1") == 1 && point(font) && !hairlines(font);
    }

    private static boolean point(Typeface font) {
        return bounds(font, ".").height() > 0.115f * bounds(font, "8").height();
    }

    /** Whether the bar of the 4 is a thread next to the stem of the 1. */
    private static boolean hairlines(Typeface font) {
        Bitmap four = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888), one = four.copy(Bitmap.Config.ARGB_8888, true);
        Paint probe = new Paint();
        probe.setTypeface(font);
        probe.setTextSize(100);
        new Canvas(four).drawText("4", 30, 120, probe);
        new Canvas(one).drawText("1", 30, 120, probe);
        android.graphics.Rect a = bounds(font, "4"), b = bounds(font, "1");
        int[] bars = new int[3];
        for (int i = 0; i < 3; i++) {
            int x = 30 + a.left + Math.round(a.width() * (0.2f + i * 0.1f)), y = Math.min(159, 120 + a.bottom);
            x = Math.max(0, Math.min(159, x));
            while (y > 0 && four.getPixel(x, y) >>> 24 < 128) y--;
            while (y > 0 && four.getPixel(x, y) >>> 24 >= 128) { y--; bars[i]++; }
        }
        java.util.Arrays.sort(bars);
        int stem = 0, mid = Math.max(0, Math.min(159, 120 + b.centerY()));
        for (int x = 0; x < 160; x++) if (one.getPixel(x, mid) >>> 24 >= 128) stem++;
        return bars[1] < stem * 0.3f;
    }

    /** How many separate outlines a character is made of. */
    private static int strokes(Typeface font, String t) {
        Paint probe = new Paint();
        probe.setTypeface(font);
        probe.setTextSize(100);
        Path shape = new Path();
        probe.getTextPath(t, 0, t.length(), 0, 0, shape);
        // Pixel and brush fonts are often built from overlapping or touching pieces.
        shape.op(shape, new Path(), Path.Op.UNION);
        android.graphics.PathMeasure m = new android.graphics.PathMeasure(shape, false);
        int n = 0;
        do if (m.getLength() > 20) n++; while (m.nextContour());
        return n;
    }

    /** The size at which some writing is no wider than {@code room}. */
    private float fit(String t, float size, float room, Face face) {
        float width = measure(t, size, face);
        return width <= room ? size : size * room / width;
    }

    private String ellipsize(String t, float size, Face face, float room) {
        if (t == null) return "";
        if (measure(t, size, face) <= room) return t;
        t = words(t, face);
        int n = p.breakText(t, true, room - p.measureText("\u2026"), null);
        return t.substring(0, Math.max(0, n)).trim() + "\u2026";
    }

    /** Up to two lines, broken at the space that balances them best. */
    private void label(Canvas c, String t, float x, float y, float room, float size, int color, Paint.Align align) {
        if (t == null) return;
        t = tr(t);
        int best = -1;
        if (measure(t, size, BODY) > room) {
            float width = Float.MAX_VALUE;
            for (int i = t.indexOf(' '); i >= 0; i = t.indexOf(' ', i + 1)) {
                float longest = Math.max(measure(t.substring(0, i), size, BODY),
                        measure(t.substring(i + 1), size, BODY));
                if (longest < width) { width = longest; best = i; }
            }
        }
        if (best < 0) {
            text(c, t, x, y, size, color, BODY, align, room);
            return;
        }
        text(c, t.substring(0, best), x, y, size, color, BODY, align, room);
        text(c, t.substring(best + 1), x, y + size * 1.15f, size, color, BODY, align, room);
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
                invalidate();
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
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (swiped) endSwipe();
                if (dragging != null) release(dragValue);
                pressed = null;
                invalidate();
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
