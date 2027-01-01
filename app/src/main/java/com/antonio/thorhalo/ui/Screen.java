package com.antonio.thorhalo.ui;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** One tab. Content lives in a scrolling column that can be rebuilt without losing focus. */
abstract class Screen {
    final MainActivity a;
    final ScrollView root;
    final LinearLayout body;
    private int generation;

    Screen(MainActivity a) {
        this.a = a;
        root = new ScrollView(a);
        root.setFocusable(false);
        root.setVerticalScrollbarThumbDrawable(new android.graphics.drawable.ColorDrawable(Ui.alpha(Ui.ACCENT, 0xB0)));
        body = Ui.column(a);
        int p = Ui.dp(a, 16);
        body.setPadding(p, 0, p, Ui.dp(a, 56));
        root.addView(body);
    }

    /** Cards sit side by side when the window is wide enough for two. */
    int columns() { return a.getResources().getConfiguration().screenWidthDp >= 600 ? 2 : 1; }

    abstract String title();

    /** Called when the tab becomes visible and whenever its data may have changed. */
    abstract void refresh();

    void show() { refresh(); }

    void hide() { generation++; }

    int generation() { return generation; }

    /** Swap in freshly built content and put focus back on the control with the same tag. */
    void rebuild(Runnable build) {
        View focused = body.findFocus();
        Object tag = focused == null ? null : focused.getTag();
        int y = root.getScrollY();
        body.removeAllViews();
        build.run();
        root.post(() -> {
            root.scrollTo(0, y);
            if (tag != null) {
                View again = body.findViewWithTag(tag);
                if (again != null) again.requestFocus();
            }
        });
    }
}
