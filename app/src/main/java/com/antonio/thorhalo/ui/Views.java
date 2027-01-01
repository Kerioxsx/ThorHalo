package com.antonio.thorhalo.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import com.antonio.thorhalo.theme.Kit;
import com.antonio.thorhalo.theme.Skin;
import java.util.Locale;

final class Views {
    private Views() {}

    /** The page's name in the theme's title font, running up a rail on the left edge between two emblems. */
    static final class VerticalTitle extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String title = "";

        VerticalTitle(Context c) {
            super(c);
            paint.setColor(Ui.PAPER);
            paint.setTypeface(Ui.display(c));
            paint.setTextAlign(Paint.Align.CENTER);
            setBackground(new Glass(c, Glass.PANEL, 16, 4));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setTitle(String s) {
            title = Ui.SKIN.upperTitles ? s.toUpperCase(Locale.ROOT) : s;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            paint.setTextSize(w * 0.56f * Ui.SKIN.titleScale);
            Paint.FontMetrics m = paint.getFontMetrics();
            float room = h - w * 2.9f, wide = paint.measureText(title);
            float fit = Math.min(1, Math.min(room / Math.max(1, wide), w * 0.8f / (m.descent - m.ascent)));
            paint.setTextSize(paint.getTextSize() * Math.max(0.1f, fit));
            Rect ink = new Rect();
            paint.getTextBounds(title, 0, title.length(), ink);
            c.save();
            c.rotate(-90, w / 2, h / 2);
            c.drawText(title, w / 2, h / 2 - ink.exactCenterY(), paint);
            c.restore();
            Ui.crest(c, w / 2, w * 0.68f, w * 0.52f, Ui.ACCENT);
            Ui.crest(c, w / 2, h - w * 0.68f, w * 0.52f, Ui.ACCENT);
        }
    }

    /** Battery level on the theme's own gauge, under its emblems. */
    static final class HaloGauge extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Kit kit;
        private float pct = Float.NaN;
        private String caption = "";

        HaloGauge(Context c) {
            super(c);
            setBackground(Ui.pane(c));
        }

        void set(float pct, String caption) {
            this.pct = pct;
            this.caption = caption;
            setContentDescription("Battery " + (Float.isNaN(pct) ? "unknown" : Math.round(pct) + " percent") + ". " + caption);
            invalidate();
        }

        private void write(Canvas c, String s, Typeface f, float size, float room, int color, float x, float y) {
            paint.setTypeface(f);
            paint.setColor(color);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size);
            float wide = paint.measureText(s);
            if (wide > room) paint.setTextSize(size * room / wide);
            c.drawText(s, x, y, paint);
        }

        @Override protected void onDraw(Canvas c) {
            Skin skin = Ui.SKIN;
            float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight();
            float r = Math.min(w * 0.33f, h * 0.27f), x = w / 2, y = h * 0.52f;
            if (r <= 0) return;
            // Skins draw gauges for a radius of 80 units.
            if (kit == null || Math.abs(kit.unit - r / 80) > 0.01f) kit = new Kit(getContext(), r / 80);

            float top = h * 0.14f, tall = h * 0.13f;
            float wide = Math.min(w * 0.24f, skin.crest == null ? tall : tall / Ui.ratio(skin.crest));
            if (skin.crest != null || Ui.draws(skin, "crest")) skin.crest(c, x, top, wide, 255, kit, Ui.THEME);
            else Ui.crest(c, x, top, tall, Ui.ACCENT);
            if (skin.side != null || Ui.draws(skin, "side")) {
                float span = Math.min(w * 0.25f, skin.side == null ? tall : tall / Ui.ratio(skin.side));
                float off = wide / 2 + span / 2 + 7 * d;
                skin.side(c, x - off, top, span, false, 255, kit, Ui.THEME);
                skin.side(c, x + off, top, span, true, 255, kit, Ui.THEME);
            }
            skin.gauge(c, x, y, r, pct / 100, kit, Ui.THEME);
            write(c, Float.isNaN(pct) ? "\u2014" : Math.round(pct) + "%", skin.title(kit), r * 0.56f * skin.titleScale,
                    r * 1.35f, Ui.PAPER, x, y + r * 0.13f);
            write(c, "Battery", skin.body(kit), 12 * d * skin.bodyScale, r * 1.1f, Ui.MUTED, x, y + r * 0.47f);
            write(c, caption, skin.bold(kit), 15 * d * skin.bodyScale, w - 34 * d, Ui.PAPER, x, h * 0.9f);
        }
    }

    /** Line graph of a rolling series; readings the device does not report are skipped. */
    static final class Graph extends View {
        private static final int CAP = 600;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] data = new float[CAP];
        private int size;
        private final String title, unit;

        Graph(Context c, String title, String unit) {
            super(c);
            this.title = title;
            this.unit = unit;
        }

        void add(float v) {
            if (!Float.isFinite(v)) return;
            if (size == CAP) { System.arraycopy(data, 1, data, 0, CAP - 1); size--; }
            data[size++] = v;
            invalidate();
        }

        void clear() { size = 0; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
            for (int i = 0; i < size; i++) {
                min = Math.min(min, data[i]);
                max = Math.max(max, data[i]);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.PAPER);
            paint.setTypeface(Ui.SKIN.body(Ui.KIT));
            paint.setTextSize(13 * d * Ui.SKIN.bodyScale);
            String now = size > 0 ? String.format(Locale.getDefault(), "%.1f %s", data[size - 1], unit) : "Not available";
            float both = paint.measureText(title + now) + 10 * d;
            if (both > w) paint.setTextSize(paint.getTextSize() * w / both);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(title, 0, 15 * d, paint);
            paint.setTextAlign(Paint.Align.RIGHT);
            c.drawText(now, w, 15 * d, paint);
            setContentDescription(title + " " + now);
            float top = 24 * d, bottom = h - 4 * d;
            paint.setColor(Ui.LINE);
            c.drawLine(0, bottom, w, bottom, paint);
            if (size == 0) return;
            float pad = Math.max(1, (max - min) * 0.1f);
            float lo = min - pad, hi = max + pad;
            Skin.Gauge look = Ui.SKIN.gauge;
            if (look == Skin.Gauge.BLOCKS || look == Skin.Gauge.SEGMENTS || look == Skin.Gauge.DOTS) {
                columns(c, look, lo, hi, w, top, bottom, d);
                return;
            }
            Path path = new Path();
            float x = 0, y = 0;
            for (int i = 0; i < size; i++) {
                x = size == 1 ? w - 5 * d : (w - 5 * d) * i / (size - 1f);
                y = bottom - (data[i] - lo) / (hi - lo) * (bottom - top);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            paint.setColor(Ui.ACCENT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(2 * d);
            c.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, 4 * d, paint);
            path.lineTo(x, bottom);
            path.lineTo(size == 1 ? x : 0, bottom);
            paint.setShader(new LinearGradient(0, top, 0, bottom, Ui.alpha(Ui.ACCENT, 0x66), Ui.alpha(Ui.ACCENT, 0x08),
                    Shader.TileMode.CLAMP));
            c.drawPath(path, paint);
            paint.setShader(null);
        }

        /** The same readings as bars, stacked blocks or dots, for themes whose gauge is made of pieces. */
        private void columns(Canvas c, Skin.Gauge look, float lo, float hi, float w, float top, float bottom, float d) {
            int n = Math.max(1, Math.round(w / (7 * d)));
            float step = w / n, unit = 6 * d;
            paint.setColor(Ui.ACCENT);
            for (int i = 0; i < n; i++) {
                int at = size - 1 - Math.round((n - 1 - i) * Math.max(1, size / (float) n));
                if (at < 0) continue;
                float y = bottom - (data[at] - lo) / (hi - lo) * (bottom - top), l = i * step;
                if (look == Skin.Gauge.DOTS) c.drawCircle(l + step / 2, y, 2.2f * d, paint);
                else if (look == Skin.Gauge.SEGMENTS) c.drawRect(l + d, y, l + step - d, bottom, paint);
                else for (float b = bottom - d; b > y; b -= unit) c.drawRect(l + d / 2, b - unit + d, l + step - d / 2, b, paint);
            }
        }
    }
}
