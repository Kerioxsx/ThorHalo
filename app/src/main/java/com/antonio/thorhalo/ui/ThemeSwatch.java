package com.antonio.thorhalo.ui;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.LruCache;
import android.view.View;
import com.antonio.thorhalo.theme.Kit;
import com.antonio.thorhalo.theme.Skin;
import com.antonio.thorhalo.theme.Skins;
import com.antonio.thorhalo.theme.Theme;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A theme in miniature: its photo, emblems, panel, title font and buttons, drawn by its own skin. */
final class ThemeSwatch extends View {
    /** Finished previews. Painted one at a time off the main thread, since a page holds every theme. */
    private static final LruCache<String, Bitmap> DONE = new LruCache<String, Bitmap>(16 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "halo-swatch");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme theme;
    private final Skin skin;
    private final boolean chosen;
    private String wanted;

    ThemeSwatch(Context c, Theme theme, boolean chosen) {
        super(c);
        this.theme = theme;
        this.chosen = chosen;
        skin = Skins.of(theme);
        setFocusable(true);
        setClickable(true);
        setSelected(chosen);
        setDefaultFocusHighlightEnabled(false);
        setBackground(Ui.ring(c, 12));
        int p = Ui.dp(c, 6);
        setPadding(p, p, p, p);
        setContentDescription(theme.name + " theme" + (chosen ? ", selected" : ""));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), resolveSize(Ui.dp(getContext(), 116), heightSpec));
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        int wide = w - getPaddingLeft() - getPaddingRight(), tall = h - getPaddingTop() - getPaddingBottom();
        if (wide <= 0 || tall <= 0) return;
        Context app = getContext().getApplicationContext();
        float unit = getResources().getDisplayMetrics().density / 2;
        String key = theme.id + wide + "x" + tall + "@" + Kit.packFolder(app).lastModified();
        wanted = key;
        if (DONE.get(key) != null) return;
        PAINTER.execute(() -> {
            if (DONE.get(key) != null) {
                postInvalidate();
                return;
            }
            try {
                DONE.put(key, paint(app, theme, skin, wide, tall, unit));
            } catch (RuntimeException | OutOfMemoryError e) {
                return; // The plain card with the theme's name stays.
            }
            postInvalidate();
        });
    }

    private static Bitmap paint(Context c, Theme t, Skin s, int w, int h, float unit) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas into = new Canvas(out);
        // Smaller units than the page, so borders and bevels shrink with everything else.
        Kit k = new Kit(c, unit * 0.5f);
        Bitmap photo = small(c, s.photo, w, h);
        if (photo == null) {
            s.backdrop(into, w, h, k, t);
        } else {
            float f = Math.max(w / (float) photo.getWidth(), h / (float) photo.getHeight());
            Matrix m = new Matrix();
            m.setScale(f, f);
            m.postTranslate((w - photo.getWidth() * f) / 2, (h - photo.getHeight() * f) / 2);
            into.drawBitmap(photo, m, new Paint(Paint.FILTER_BITMAP_FLAG));
            if (s.veil != 0) into.drawColor(s.veil);
        }

        float d = unit * 2, tall = h * 0.25f, y = h * 0.25f;
        float crest = 0;
        if (s.crest != null || Ui.draws(s, "crest")) {
            crest = Math.min(tall * 1.5f, s.crest == null ? tall : tall / Ui.ratio(s.crest));
            s.crest(into, w / 2f, y, crest, 255, k, t);
        }
        if (s.side != null || Ui.draws(s, "side")) {
            float side = Math.min(tall * 1.5f, s.side == null ? tall : tall / Ui.ratio(s.side));
            float off = crest / 2 + side / 2 + 5 * d;
            s.side(into, w / 2f - off, y, side, false, 255, k, t);
            s.side(into, w / 2f + off, y, side, true, 255, k, t);
        }

        RectF card = new RectF(7 * d, h * 0.47f, w - 7 * d, h - 7 * d);
        s.panel(into, card, 9 * d, Skin.NORMAL, k, t);
        String name = s.upperTitles ? t.name.toUpperCase(Locale.ROOT) : t.name;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(s.title(k));
        p.setColor(t.text);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(15 * d * s.titleScale);
        float room = card.width() - 12 * d, wide = p.measureText(name);
        Paint.FontMetrics m = p.getFontMetrics();
        float fit = Math.min(1, Math.min(room / wide, card.height() * 0.62f / (m.descent - m.ascent)));
        p.setTextSize(p.getTextSize() * fit);
        m = p.getFontMetrics();
        into.drawText(name, card.centerX(), card.top + card.height() * 0.36f - (m.ascent + m.descent) / 2, p);

        float by = card.bottom - 14 * d, bh = 8 * d, bw = (card.width() - 26 * d) / 3;
        for (int i = 0; i < 3; i++) {
            float l = card.left + 9 * d + i * (bw + 4 * d);
            s.button(into, new RectF(l, by, l + bw, by + bh), i == 0 ? Skin.ON : Skin.NORMAL, k, t);
        }
        return out;
    }

    /** The photo at roughly the preview's size, or null when the theme has none. */
    private static Bitmap small(Context c, String name, int w, int h) {
        if (name == null || name.startsWith("mc:")) return null;
        Resources r = c.getResources();
        int id = r.getIdentifier(name, "drawable", c.getPackageName());
        if (id == 0) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(r, id, o);
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= w && o.outHeight / (o.inSampleSize * 2) >= h) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeResource(r, id, o);
    }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        RectF pane = new RectF(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
        if (pane.width() <= 0 || pane.height() <= 0) return;
        Path shape = skin.outline(pane, 12 * d * skin.corner);
        Bitmap art = wanted == null ? null : DONE.get(wanted);
        paint.setStyle(Paint.Style.FILL);
        if (art != null) {
            BitmapShader s = new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setTranslate(pane.left, pane.top);
            s.setLocalMatrix(m);
            paint.setShader(s);
            paint.setColor(0xFF000000);
            c.drawPath(shape, paint);
            paint.setShader(null);
        } else {
            paint.setColor(0xFF000000 | theme.ink);
            c.drawPath(shape, paint);
            paint.setColor(theme.text);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(13 * d);
            c.drawText(theme.name, pane.centerX(), pane.centerY(), paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((chosen ? 3.5f : 1) * d);
        paint.setColor(chosen ? 0xFF000000 | theme.accent : theme.edge);
        c.drawPath(shape, paint);
        if (!chosen) return;
        // A tick in the corner marks the theme in use.
        float x = pane.right - 15 * d, y = pane.top + 15 * d;
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, 10 * d, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f * d);
        paint.setColor(Skin.on(theme.accent));
        Path tick = new Path();
        tick.moveTo(x - 4.5f * d, y + 0.5f * d);
        tick.lineTo(x - 1.2f * d, y + 3.8f * d);
        tick.lineTo(x + 4.8f * d, y - 3.6f * d);
        c.drawPath(tick, paint);
    }
}
