package com.antonio.thorhalo.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import java.util.Locale;

final class Views {
    private Views() {}

    /** Script word running up the left edge. */
    static final class VerticalTitle extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String title = "";

        VerticalTitle(Context c) {
            super(c);
            paint.setColor(Ui.PAPER);
            paint.setTypeface(Ui.script(c));
            paint.setTextAlign(Paint.Align.CENTER);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setTitle(String s) { title = s; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            paint.setTextSize(w * 0.82f);
            float room = h - w * 1.4f;
            float measured = paint.measureText(title);
            if (measured > room && measured > 0) paint.setTextSize(paint.getTextSize() * room / measured);
            c.save();
            c.rotate(-90, w / 2, h / 2);
            c.drawText(title, w / 2, h / 2 + paint.getTextSize() * 0.3f, paint);
            c.restore();
            Ui.star(c, paint, w / 2, w * 0.35f, w * 0.2f);
        }
    }

    /** Battery level drawn as a halo. */
    static final class HaloGauge extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float pct = Float.NaN;
        private String caption = "";

        HaloGauge(Context c) { super(c); }

        void set(float pct, String caption) {
            this.pct = pct;
            this.caption = caption;
            setContentDescription("Battery " + (Float.isNaN(pct) ? "unknown" : Math.round(pct) + " percent") + ". " + caption);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = Math.min(w, h) * 0.43f, cx = w / 2, cy = h / 2;
            RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.02f);
            paint.setColor(Ui.LINE);
            c.drawCircle(cx, cy, r, paint);
            c.drawCircle(cx, cy, r * 0.88f, paint);
            if (!Float.isNaN(pct)) {
                paint.setColor(Ui.ACCENT);
                paint.setStrokeWidth(r * 0.08f);
                float sweep = 3.6f * Math.max(0, Math.min(100, pct));
                c.drawArc(oval, -90, sweep, false, paint);
                double a = Math.toRadians(sweep - 90);
                paint.setStyle(Paint.Style.FILL);
                Ui.star(c, paint, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, r * 0.17f);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.PAPER);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Ui.display(getContext()));
            paint.setTextSize(r * 0.55f);
            c.drawText(Float.isNaN(pct) ? "\u2014" : Math.round(pct) + "%", cx, cy + r * 0.1f, paint);
            paint.setTextSize(r * 0.17f);
            c.drawText(caption, cx, cy + r * 0.42f, paint);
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
            paint.setTextSize(13 * getResources().getDisplayMetrics().scaledDensity);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(title, 0, 15 * d, paint);
            paint.setTextAlign(Paint.Align.RIGHT);
            String now = size > 0 ? String.format(Locale.getDefault(), "%.1f %s", data[size - 1], unit) : "Not available";
            c.drawText(now, w, 15 * d, paint);
            setContentDescription(title + " " + now);
            float top = 24 * d, bottom = h - 4 * d;
            paint.setColor(Ui.LINE);
            c.drawLine(0, bottom, w, bottom, paint);
            if (size == 0) return;
            float pad = Math.max(1, (max - min) * 0.1f);
            float lo = min - pad, hi = max + pad;
            Path path = new Path();
            for (int i = 0; i < size; i++) {
                float x = size == 1 ? w : w * i / (size - 1f);
                float y = bottom - (data[i] - lo) / (hi - lo) * (bottom - top);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            paint.setColor(Ui.ACCENT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f * d);
            c.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
            Ui.star(c, paint, w - 6 * d, bottom - (data[size - 1] - lo) / (hi - lo) * (bottom - top), 7 * d);
        }
    }
}
