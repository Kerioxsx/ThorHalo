package com.antonio.thorhalo.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import com.antonio.thorhalo.theme.Kit;
import com.antonio.thorhalo.theme.Skins;
import com.antonio.thorhalo.theme.Theme;

/** A theme's photo or scene, painted once by its skin and kept as a bitmap. */
final class Backdrop extends Ui.Art {
    private static final Paint SMOOTH = new Paint(Paint.FILTER_BITMAP_FLAG);
    /** The page's picture, shared with dialogs and kept when the activity is rebuilt. */
    private static Bitmap last;
    private static String lastKey;
    private final Theme theme;

    /** The theme last loaded by {@link Ui#load}. */
    Backdrop() { this(Ui.THEME); }

    Backdrop(Theme theme) { this.theme = theme; }

    @Override public void draw(Canvas canvas) {
        int w = getBounds().width(), h = getBounds().height();
        if (w <= 0 || h <= 0) return;
        if (Ui.KIT == null) {
            canvas.drawColor(theme.ink);
            return;
        }
        // An import replaces the pictures in the pack folder.
        String key = theme.id + w + "x" + h + "@" + Kit.packFolder(Ui.KIT.context).lastModified();
        if (!key.equals(lastKey)) {
            last = null;
            last = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            lastKey = key;
            Skins.of(theme).backdrop(new Canvas(last), w, h, Ui.KIT, theme);
        }
        canvas.drawBitmap(last, 0, 0, null);
    }

    /** Fills a box with the middle of the current page's picture. */
    static void under(Canvas c, RectF box) {
        c.drawColor(Ui.INK);
        if (last == null || !lastKey.startsWith(Ui.THEME.id + last.getWidth() + "x")) return;
        float s = Math.max(1, Math.max(box.width() / last.getWidth(), box.height() / last.getHeight()));
        int w = Math.round(box.width() / s), h = Math.round(box.height() / s);
        int x = (last.getWidth() - w) / 2, y = (last.getHeight() - h) / 2;
        c.drawBitmap(last, new Rect(x, y, x + w, y + h), box, SMOOTH);
    }
}
