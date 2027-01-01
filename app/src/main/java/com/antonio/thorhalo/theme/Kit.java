package com.antonio.thorhalo.theme;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Loads and caches what skins draw with: photos, textures, emblems and fonts, all looked up by name. */
public final class Kit {
    private static final LruCache<String, Bitmap> BITMAPS = new LruCache<String, Bitmap>(40 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final Map<String, Typeface> FONTS = new HashMap<>();

    public final Context context;
    /** Pixels per design unit: 1 on the 1240 px dashboard, density / 2 in the app. */
    public final float unit;
    /** Shared scratch paint. Call {@link #clean} before using it. */
    public final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Map<String, Drawable> drawables = new HashMap<>();

    public Kit(Context c, float unit) {
        context = c.getApplicationContext() == null ? c : c.getApplicationContext();
        this.unit = unit;
    }

    public Paint clean() {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setFilterBitmap(true);
        return paint;
    }

    private int id(String name, String type) {
        return name == null ? 0 : context.getResources().getIdentifier(name, type, context.getPackageName());
    }

    /**
     * A picture from res/drawable-nodpi, or "mc:block/dirt" for a texture the user imported from their own
     * Minecraft pack. Null when it does not exist, so every caller needs a fallback.
     */
    public Bitmap bitmap(String name) {
        if (name == null) return null;
        synchronized (BITMAPS) {
            Bitmap b = BITMAPS.get(name);
            if (b != null) return b;
            if (name.startsWith("mc:")) {
                File f = new File(packFolder(context), name.substring(3) + ".png");
                b = f.isFile() ? BitmapFactory.decodeFile(f.getPath()) : null;
            } else {
                int id = id(name, "drawable");
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inScaled = false;
                b = id == 0 ? null : BitmapFactory.decodeResource(context.getResources(), id, o);
            }
            if (b != null) BITMAPS.put(name, b);
            return b;
        }
    }

    /** Where imported Minecraft textures live, as textures/... without that first folder. */
    public static File packFolder(Context c) { return new File(c.getFilesDir(), "mc"); }

    /** Forget decoded pictures, after an import. */
    public static void forget() {
        synchronized (BITMAPS) { BITMAPS.evictAll(); }
    }

    /** Fills the box with the picture, cropping what does not fit. Returns false when it is missing. */
    public boolean cover(Canvas c, String name, RectF box, int alpha) {
        Bitmap b = bitmap(name);
        if (b == null) return false;
        float s = Math.max(box.width() / b.getWidth(), box.height() / b.getHeight());
        Matrix m = new Matrix();
        m.setScale(s, s);
        m.postTranslate(box.centerX() - b.getWidth() * s / 2, box.centerY() - b.getHeight() * s / 2);
        Paint p = clean();
        p.setAlpha(alpha);
        c.save();
        c.clipRect(box);
        c.drawBitmap(b, m, p);
        c.restore();
        return true;
    }

    /** A repeating shader; each tile is {@code tile} pixels wide. Crisp pixels when {@code smooth} is false. */
    public Shader tiles(String name, float tile, boolean smooth, float x, float y) {
        Bitmap b = bitmap(name);
        if (b == null) return null;
        BitmapShader s = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        s.setFilterMode(smooth ? BitmapShader.FILTER_MODE_LINEAR : BitmapShader.FILTER_MODE_NEAREST);
        Matrix m = new Matrix();
        m.setScale(tile / b.getWidth(), tile / b.getWidth());
        m.postTranslate(x, y);
        s.setLocalMatrix(m);
        return s;
    }

    /** Draws a vector or picture centred on x, y and {@code width} wide. tint 0 keeps its own colours. */
    public boolean emblem(Canvas c, String name, float x, float y, float width, boolean mirror, int tint, int alpha) {
        if (name == null) return false;
        Drawable d = drawables.get(name);
        if (d == null) {
            int id = id(name, "drawable");
            if (id == 0) return false;
            d = context.getDrawable(id).mutate();
            drawables.put(name, d);
        }
        float h = width * d.getIntrinsicHeight() / Math.max(1f, d.getIntrinsicWidth());
        d.setTintList(tint == 0 ? null : android.content.res.ColorStateList.valueOf(tint | 0xFF000000));
        d.setAlpha(alpha);
        d.setBounds(Math.round(-width / 2), Math.round(-h / 2), Math.round(width / 2), Math.round(h / 2));
        c.save();
        c.translate(x, y);
        if (mirror) c.scale(-1, 1);
        d.draw(c);
        c.restore();
        return true;
    }

    /** A font from res/font, or the fallback. */
    public Typeface font(String name, Typeface fallback) {
        if (name == null) return fallback;
        synchronized (FONTS) {
            Typeface t = FONTS.get(name);
            if (t == null) {
                int id = id(name, "font");
                if (id == 0) return fallback;
                t = context.getResources().getFont(id);
                FONTS.put(name, t);
            }
            return t;
        }
    }
}
