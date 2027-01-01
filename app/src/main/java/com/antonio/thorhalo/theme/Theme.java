package com.antonio.thorhalo.theme;

import android.graphics.Canvas;
import android.graphics.Paint;

/** One look: a palette and its original background art. All colours are ARGB. */
public class Theme {
    /** Backdrop art drawn over the ink and glow; w and h are pixels. */
    public interface Art {
        void draw(Canvas c, float w, float h, Paint p);
    }

    public final String id, name;
    /** True when the background is pale, so text is dark. */
    public final boolean light;
    /** ink: background. glow: soft light over it. text, muted: writing. accent: highlights and gauges.
     *  cardTop, cardBottom: glass panel gradient (translucent). edge: panel rim. alert: warnings. */
    public final int ink, glow, text, muted, accent, cardTop, cardBottom, edge, alert;
    /** Null only for the original Angel look, whose art lives in the UI. */
    public final Art art;

    public Theme(String id, String name, boolean light, int ink, int glow, int text, int muted, int accent,
            int cardTop, int cardBottom, int edge, int alert, Art art) {
        this.id = id;
        this.name = name;
        this.light = light;
        this.ink = ink;
        this.glow = glow;
        this.text = text;
        this.muted = muted;
        this.accent = accent;
        this.cardTop = cardTop;
        this.cardBottom = cardBottom;
        this.edge = edge;
        this.alert = alert;
        this.art = art;
    }
}
