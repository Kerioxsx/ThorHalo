package com.antonio.thorhalo.ui;

import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.antonio.thorhalo.core.AudioUpgrade;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Profiles, equalizer, bass, surround and loudness. */
final class SoundScreen extends Screen {
    private static final int MIN_DB = -10, MAX_DB = 6;

    private static final class State {
        String[] profiles;
        String active, status;
        short[] hz;
        float[] db;
        int bass, surround, loudness;
    }

    private State state;

    SoundScreen(MainActivity a) {
        super(a);
        body.addView(Ui.note(a, "Listening\u2026"));
    }

    @Override String title() { return "Choir"; }

    @Override void refresh() {
        AudioUpgrade audio = a.core.audio;
        a.run(() -> {
            State s = new State();
            s.profiles = audio.profiles();
            s.active = audio.activeProfile();
            s.status = audio.status();
            s.hz = audio.bandFrequenciesHz();
            s.db = audio.bandGainsDb();
            s.bass = audio.bass();
            s.surround = audio.surround();
            s.loudness = audio.loudness();
            return s;
        }, s -> {
            state = s;
            rebuild(this::build);
        });
    }

    private void build() {
        AudioUpgrade audio = a.core.audio;
        body.addView(Ui.heading(a, "Profiles"));
        LinearLayout profiles = Ui.card(a);
        profiles.addView(Ui.note(a, state.status));
        boolean off = true;
        for (String p : state.profiles) off &= !p.equals(state.active);
        if (off) profiles.addView(Ui.note(a, "Effects are off. The sliders below edit your last used profile."));
        Button[] buttons = new Button[state.profiles.length + 1];
        for (int i = 0; i < state.profiles.length; i++) {
            String p = state.profiles[i];
            buttons[i] = p.equals(state.active)
                    ? Ui.primary(a, "\u2726 " + p, "profile:" + p, v -> a.run(() -> audio.apply(p), this::refresh))
                    : Ui.button(a, p, "profile:" + p, v -> a.run(() -> audio.apply(p), this::refresh));
        }
        buttons[state.profiles.length] = Ui.button(a, "Turn effects off", "off",
                v -> a.run(audio::off, this::refresh));
        profiles.addView(Ui.flow(a, buttons));
        body.addView(profiles);

        LinearLayout left = Ui.column(a), right = Ui.column(a);
        left.addView(Ui.heading(a, "Equalizer"));
        LinearLayout eq = Ui.card(a);
        int bands = Math.min(state.hz.length, state.db.length);
        if (bands == 0) eq.addView(Ui.body(a, "No equalizer is available on this device."));
        SeekBar lastBand = null;
        for (int i = 0; i < bands; i++) {
            int band = i;
            int hz = state.hz[i] & 0xFFFF;
            String label = hz >= 1000 ? (hz / 100) / 10f + " kHz" : hz + " Hz";
            lastBand = slider(eq, label, "eq" + i, MAX_DB - MIN_DB, Math.round(state.db[i]) - MIN_DB,
                    v -> (v + MIN_DB > 0 ? "+" : "") + (v + MIN_DB) + " dB",
                    v -> a.run(() -> audio.setBandGainDb(band, v + MIN_DB), () -> {}));
        }
        left.addView(eq);

        right.addView(Ui.heading(a, "Space and weight"));
        LinearLayout fx = Ui.card(a);
        SeekBar bass = slider(fx, "Bass", "bass", 100, state.bass, v -> v + "%",
                v -> a.run(() -> audio.setBass(v), () -> {}));
        slider(fx, "Surround", "surround", 100, state.surround, v -> v + "%",
                v -> a.run(() -> audio.setSurround(v), () -> {}));
        slider(fx, "Loudness", "loudness", 100, state.loudness, v -> v + "%",
                v -> a.run(() -> audio.setLoudness(v), () -> {}));
        fx.addView(Ui.note(a, "High loudness can distort and is hard on ears, especially with headphones."));
        right.addView(fx);

        // Left and right move a slider, so up and down must still walk from one column into the other.
        if (lastBand != null) {
            lastBand.setNextFocusDownId(bass.getId());
            bass.setNextFocusUpId(lastBand.getId());
        }

        if (columns() == 1) {
            body.addView(left);
            body.addView(right);
            return;
        }
        LinearLayout both = new LinearLayout(a);
        both.setBaselineAligned(false);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1);
        half.rightMargin = Ui.dp(a, 6);
        both.addView(left, half);
        both.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(both);
    }

    private SeekBar slider(LinearLayout into, String label, String tag, int max, int value,
                        IntFunction<String> format, IntConsumer apply) {
        TextView t = Ui.body(a, label + ":  " + format.apply(value));
        into.addView(t);
        SeekBar bar = new SeekBar(a);
        bar.setMax(max);
        bar.setProgress(value);
        bar.setKeyProgressIncrement(Math.max(1, max / 20));
        bar.setTag(tag);
        bar.setId(View.generateViewId());
        bar.setContentDescription(label);
        bar.setBackground(Ui.ring(a, 12));
        if (Ui.THEME.art != null) {
            android.content.res.ColorStateList accent = android.content.res.ColorStateList.valueOf(Ui.ACCENT);
            bar.setThumbTintList(accent);
            bar.setProgressTintList(accent);
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.PAPER));
        }
        int p = Ui.dp(a, 16);
        bar.setPadding(p, p / 2, p, p / 2);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean dragging;

            @Override public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                t.setText(label + ":  " + format.apply(v));
                if (fromUser && !dragging) apply.accept(v);
            }

            @Override public void onStartTrackingTouch(SeekBar s) { dragging = true; }

            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                apply.accept(s.getProgress());
            }
        });
        into.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(a, 48)));
        return bar;
    }
}
