package com.antonio.thorhalo.auto;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.BassBoost;
import android.media.audiofx.DynamicsProcessing;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.Virtualizer;
import android.os.Handler;
import android.os.Looper;

import com.antonio.thorhalo.core.AudioUpgrade;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Settings persist per profile. Effects are shared by every instance in the process and are kept
 * alive by WatcherService. activeProfile() returns "Off" when no profile is applied.
 *
 * Safety: with DynamicsProcessing, EQ/bass/loudness all run in one effect ahead of its limiter,
 * with input gain lowered by the largest EQ boost. Without it, the EQ is shifted down so that no
 * band is above 0 dB and the loudness boost is capped at +3 dB. On the built-in speakers nothing
 * below 100 Hz is ever boosted.
 */
public final class AudioUpgradeImpl implements AudioUpgrade {
    public static final String OFF = "Off";
    private static final String[] PROFILES = {"Flat", "Speakers", "Headphones", "Games", "Movies"};
    private static final float MAX_BOOST_DB = 6f, MAX_CUT_DB = -10f;
    private static final int PRIORITY = 10, MAX_SESSIONS = 8;

    private static final float[] DEFAULT_HZ = {60, 230, 910, 3600, 14000};
    private static final float[] DP_CUTOFFS = {60, 100, 170, 350, 600, 1300, 2500, 5000, 9000, 20000};

    // All static state below is guarded by AudioUpgradeImpl.class.
    private static Context app;
    private static String override;              // temporary game profile
    private static Chain global;
    private static boolean globalRefused;
    private static boolean deviceWatch;
    private static float[] bandHz;
    private static final LinkedHashMap<Integer, Chain> sessions = new LinkedHashMap<>();

    public AudioUpgradeImpl(Context context) {
        synchronized (AudioUpgradeImpl.class) {
            if (app == null) app = context.getApplicationContext();
        }
    }

    private static SharedPreferences prefs() {
        return app.getSharedPreferences("auto_audio", Context.MODE_PRIVATE);
    }

    @Override public String[] profiles() { return PROFILES.clone(); }

    @Override public String activeProfile() {
        synchronized (AudioUpgradeImpl.class) {
            String p = effective();
            return p == null ? OFF : p;
        }
    }

    @Override public void apply(String profile) {
        if (OFF.equals(profile)) { off(); return; }
        if (!known(profile)) return;
        synchronized (AudioUpgradeImpl.class) {
            override = null;
            prefs().edit().putString("manual", profile).putString("last", profile).apply();
            refresh();
        }
        WatcherService.send(app, WatcherService.ACTION_REFRESH, null);
    }

    @Override public void off() {
        synchronized (AudioUpgradeImpl.class) {
            override = null;
            prefs().edit().remove("manual").apply();
            refresh();
        }
        if (WatcherService.isRunning()) WatcherService.send(app, WatcherService.ACTION_REFRESH, null);
    }

    @Override public short[] bandFrequenciesHz() {
        synchronized (AudioUpgradeImpl.class) {
            float[] hz = bands();
            short[] out = new short[hz.length];
            for (int i = 0; i < hz.length; i++) out[i] = (short) Math.min(Short.MAX_VALUE, Math.round(hz[i]));
            return out;
        }
    }

    @Override public float[] bandGainsDb() {
        synchronized (AudioUpgradeImpl.class) { return gains(editProfile()); }
    }

    @Override public void setBandGainDb(int band, float db) {
        synchronized (AudioUpgradeImpl.class) {
            if (band < 0 || band >= bands().length || Float.isNaN(db)) return;
            prefs().edit().putFloat(editProfile() + ".band" + band, clamp(db, MAX_CUT_DB, MAX_BOOST_DB)).apply();
            refresh();
        }
    }

    @Override public int bass() { return level("bass"); }
    @Override public void setBass(int pct) { setLevel("bass", pct); }
    @Override public int surround() { return level("surround"); }
    @Override public void setSurround(int pct) { setLevel("surround", pct); }
    @Override public int loudness() { return level("loudness"); }
    @Override public void setLoudness(int pct) { setLevel("loudness", pct); }

    @Override public String status() {
        synchronized (AudioUpgradeImpl.class) {
            if (global == null && !globalRefused) probe();
            String caveat = " Low-latency or offloaded game audio can bypass effects, and software cannot confirm what you actually hear.";
            if (globalRefused) {
                return "This device refused system-wide effects, so only apps that announce their audio session are processed ("
                        + sessions.size() + " attached now)." + caveat;
            }
            if (global == null) return "System-wide effects were accepted in a test and are currently off." + caveat;
            return "System-wide processing is on using " + global.describe() + "." + caveat;
        }
    }

    // ---- used by WatcherService and the session receiver ----

    /** Temporarily use a profile (game session); null returns to the user's own choice. */
    static synchronized void setOverride(String profile) {
        override = known(profile) ? profile : null;
        refresh();
    }

    static synchronized boolean wantsEffects() { return app != null && effective() != null; }

    static synchronized void restore() { refresh(); }

    static synchronized void onSession(Context context, int session, boolean open) {
        if (app == null) app = context.getApplicationContext();
        if (session <= 0) return;
        if (!open) {
            Chain c = sessions.remove(session);
            if (c != null) c.release();
            return;
        }
        if (sessions.containsKey(session)) return;
        if (sessions.size() >= MAX_SESSIONS) {
            Integer oldest = sessions.keySet().iterator().next();
            Chain c = sessions.remove(oldest);
            if (c != null) c.release();
        }
        sessions.put(session, null);
        refresh();
    }

    // ---- internals ----

    private static boolean known(String p) { return p != null && Arrays.asList(PROFILES).contains(p); }

    private static String effective() {
        if (override != null) return override;
        String m = prefs().getString("manual", null);
        return known(m) ? m : null;
    }

    private static String editProfile() {
        String p = effective();
        return p != null ? p : prefs().getString("last", "Flat");
    }

    private int level(String key) {
        synchronized (AudioUpgradeImpl.class) {
            String p = editProfile();
            return prefs().getInt(p + "." + key, defaultLevel(p, key));
        }
    }

    private void setLevel(String key, int pct) {
        synchronized (AudioUpgradeImpl.class) {
            prefs().edit().putInt(editProfile() + "." + key, Math.max(0, Math.min(100, pct))).apply();
            refresh();
        }
    }

    private static int defaultLevel(String p, String key) {
        switch (p) {
            case "Speakers": return key.equals("bass") ? 30 : key.equals("loudness") ? 35 : 0;
            case "Headphones": return key.equals("bass") ? 30 : key.equals("surround") ? 25 : 0;
            case "Games": return key.equals("surround") ? 40 : key.equals("loudness") ? 20 : 15;
            case "Movies": return key.equals("surround") ? 45 : key.equals("loudness") ? 30 : 25;
            default: return 0;
        }
    }

    /** Default curves at 60, 230, 910, 3600 and 14000 Hz. */
    private static float[] curve(String p) {
        switch (p) {
            case "Speakers": return new float[]{-6, 2, 0, 2, 1};
            case "Headphones": return new float[]{2, 0, -1, 1, 2};
            case "Games": return new float[]{-1, -2, 0, 4, 2};
            case "Movies": return new float[]{2, 0, 1, 2, 1};
            default: return new float[5];
        }
    }

    private static float[] gains(String p) {
        float[] hz = bands(), c = curve(p), out = new float[hz.length];
        for (int i = 0; i < hz.length; i++) {
            out[i] = prefs().getFloat(p + ".band" + i, clamp(interpolate(DEFAULT_HZ, c, hz[i]), MAX_CUT_DB, MAX_BOOST_DB));
        }
        return out;
    }

    /** The fixed five bands, unless only the legacy Equalizer works, then the device's own bands. */
    private static float[] bands() {
        if (bandHz != null) return bandHz;
        DynamicsProcessing dp = null;
        Equalizer eq = null;
        try {
            dp = newDp(0);
            bandHz = DEFAULT_HZ.clone();
        } catch (Throwable noDp) {
            try {
                eq = new Equalizer(0, 0);
                float[] hz = new float[eq.getNumberOfBands()];
                for (int i = 0; i < hz.length; i++) hz[i] = eq.getCenterFreq((short) i) / 1000f;
                bandHz = hz.length > 0 ? hz : DEFAULT_HZ.clone();
            } catch (Throwable noEq) {
                bandHz = DEFAULT_HZ.clone();
            }
        } finally {
            release(dp);
            release(eq);
        }
        return bandHz;
    }

    private static void probe() {
        Chain c = new Chain(0);
        if (!c.hasEqualizing()) globalRefused = true;
        c.release();
    }

    private static boolean onBuiltInSpeaker() {
        try {
            AudioManager am = app.getSystemService(AudioManager.class);
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                switch (d.getType()) {
                    case AudioDeviceInfo.TYPE_WIRED_HEADSET:
                    case AudioDeviceInfo.TYPE_WIRED_HEADPHONES:
                    case AudioDeviceInfo.TYPE_USB_HEADSET:
                    case AudioDeviceInfo.TYPE_USB_DEVICE:
                    case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
                    case AudioDeviceInfo.TYPE_BLE_HEADSET:
                    case AudioDeviceInfo.TYPE_HDMI:
                        return false;
                    default:
                }
            }
        } catch (RuntimeException ignored) { }
        return true;
    }

    private static void watchDevices() {
        if (deviceWatch) return;
        AudioManager am = app.getSystemService(AudioManager.class);
        if (am == null) return;
        am.registerAudioDeviceCallback(new AudioDeviceCallback() {
            @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d) { restore(); }
            @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d) { restore(); }
        }, new Handler(background()));
        deviceWatch = true;
    }

    private static android.os.HandlerThread thread;

    /** Effects are built off the main thread: the calls can block while audio is busy. */
    static synchronized Looper background() {
        if (thread == null) {
            thread = new android.os.HandlerThread("audio-effects");
            thread.start();
        }
        return thread.getLooper();
    }

    private static void refresh() {
        if (app == null) return;
        String p = effective();
        if (p == null) {
            if (global != null) { global.release(); global = null; }
            for (Map.Entry<Integer, Chain> e : sessions.entrySet()) {
                if (e.getValue() != null) { e.getValue().release(); e.setValue(null); }
            }
            return;
        }
        watchDevices();
        Settings s = new Settings(p);
        if (global == null) {
            Chain c = new Chain(0);
            if (c.hasEqualizing()) global = c; else c.release();
        }
        if (global != null && !global.set(s)) { global.release(); global = null; }
        globalRefused = global == null;
        // Per-app chains only when global is unavailable, so audio is never processed twice.
        for (Integer id : new ArrayList<>(sessions.keySet())) {
            Chain c = sessions.get(id);
            if (!globalRefused) {
                if (c != null) { c.release(); sessions.put(id, null); }
                continue;
            }
            if (c == null) { c = new Chain(id); sessions.put(id, c); }
            c.set(s);
        }
    }

    private static final class Settings {
        final float[] hz, db;
        final boolean speaker;
        final int bass, surround, loudness;
        Settings(String p) {
            hz = bands();
            db = gains(p);
            speaker = onBuiltInSpeaker();
            bass = prefs().getInt(p + ".bass", defaultLevel(p, "bass"));
            surround = prefs().getInt(p + ".surround", defaultLevel(p, "surround"));
            loudness = prefs().getInt(p + ".loudness", defaultLevel(p, "loudness"));
        }
    }

    private static DynamicsProcessing newDp(int session) {
        DynamicsProcessing.Config config = new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                true, DP_CUTOFFS.length, false, 0, false, 0, true).build();
        return new DynamicsProcessing(PRIORITY, session, config);
    }

    private static final class Chain {
        private DynamicsProcessing dp;
        private Equalizer eq;
        private BassBoost bassBoost;
        private LoudnessEnhancer loud;
        private Virtualizer virt;

        Chain(int session) {
            try { dp = newDp(session); } catch (Throwable t) { dp = null; }
            if (dp == null) {
                try { eq = new Equalizer(PRIORITY, session); } catch (Throwable t) { eq = null; }
                try { bassBoost = new BassBoost(PRIORITY, session); } catch (Throwable t) { bassBoost = null; }
                try { loud = new LoudnessEnhancer(session); } catch (Throwable t) { loud = null; }
            }
            try { virt = new Virtualizer(PRIORITY, session); } catch (Throwable t) { virt = null; }
        }

        boolean hasEqualizing() { return dp != null || eq != null; }

        /** False if the main equalizing effect failed. */
        boolean set(Settings s) {
            boolean ok = false;
            if (dp != null) {
                try { setDp(s); ok = dp.setEnabled(true) == AudioEffect.SUCCESS; } catch (Throwable t) { ok = false; }
            } else if (eq != null) {
                try { setLegacy(s); ok = eq.setEnabled(true) == AudioEffect.SUCCESS; } catch (Throwable t) { ok = false; }
            }
            if (virt != null) {
                try {
                    boolean on = !s.speaker && s.surround > 0 && virt.getStrengthSupported();
                    if (on) virt.setStrength((short) (s.surround * 6)); // max 600 of 1000
                    virt.setEnabled(on);
                } catch (Throwable ignored) { }
            }
            return ok;
        }

        private void setDp(Settings s) {
            float[] out = new float[DP_CUTOFFS.length];
            float maxEq = 0;
            for (int i = 0; i < out.length; i++) {
                float lower = i == 0 ? 20 : DP_CUTOFFS[i - 1];
                float center = (float) Math.sqrt(lower * DP_CUTOFFS[i]);
                float g = interpolate(s.hz, s.db, center);
                float bassDb = s.bass / 100f * (s.speaker ? 4f : 6f);
                if (DP_CUTOFFS[i] <= 170) g += bassDb;
                else if (DP_CUTOFFS[i] <= 350) g += bassDb / 2;
                g = clamp(g, MAX_CUT_DB, MAX_BOOST_DB);
                if (s.speaker && DP_CUTOFFS[i] <= 100) g = Math.min(g, 0);
                out[i] = g;
                maxEq = Math.max(maxEq, g);
            }
            // Limiter first, so gain is never raised while it is missing.
            dp.setLimiterAllChannelsTo(new DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 20f, -2f, 0f));
            dp.setInputGainAllChannelsTo(s.loudness / 100f * (s.speaker ? 4f : 6f) - maxEq);
            for (int i = 0; i < out.length; i++) {
                dp.setPreEqBandAllChannelsTo(i, new DynamicsProcessing.EqBand(true, DP_CUTOFFS[i], out[i]));
            }
        }

        private void setLegacy(Settings s) {
            short[] range = eq.getBandLevelRange();
            int n = eq.getNumberOfBands();
            float[] g = new float[n];
            float max = 0;
            float bassDb = bassBoost != null ? s.bass / 100f * 4f : 0;
            for (int i = 0; i < n; i++) {
                float hz = eq.getCenterFreq((short) i) / 1000f;
                g[i] = clamp(interpolate(s.hz, s.db, hz), MAX_CUT_DB, MAX_BOOST_DB);
                if (s.speaker && hz <= 100) g[i] = Math.min(g[i], 0);
                max = Math.max(max, g[i]);
            }
            if (!s.speaker) max = Math.max(max, bassDb);
            for (int i = 0; i < n; i++) {
                int mb = Math.round((g[i] - max) * 100);
                eq.setBandLevel((short) i, (short) Math.max(range[0], Math.min(range[1], mb)));
            }
            if (bassBoost != null) {
                try {
                    boolean on = !s.speaker && s.bass > 0; // its frequency is not controllable enough for small speakers
                    if (on) bassBoost.setStrength((short) (s.bass * 5));
                    bassBoost.setEnabled(on);
                } catch (Throwable ignored) { }
            }
            if (loud != null) {
                try {
                    loud.setTargetGain(s.loudness * 3); // millibels, max +3 dB
                    loud.setEnabled(s.loudness > 0);
                } catch (Throwable ignored) { }
            }
        }

        String describe() {
            StringBuilder b = new StringBuilder(dp != null ? "a limited equalizer" : "the basic equalizer");
            if (virt != null) b.append(", with surround on headphones only");
            else b.append(", without surround");
            return b.toString();
        }

        void release() {
            AudioUpgradeImpl.release(dp);
            AudioUpgradeImpl.release(eq);
            AudioUpgradeImpl.release(bassBoost);
            AudioUpgradeImpl.release(loud);
            AudioUpgradeImpl.release(virt);
            dp = null; eq = null; bassBoost = null; loud = null; virt = null;
        }
    }

    private static void release(AudioEffect e) {
        if (e == null) return;
        try { e.setEnabled(false); } catch (Throwable ignored) { }
        try { e.release(); } catch (Throwable ignored) { }
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    /** Linear interpolation on a log-frequency axis, flat beyond the ends. */
    private static float interpolate(float[] hz, float[] db, float f) {
        if (f <= hz[0]) return db[0];
        for (int i = 1; i < hz.length; i++) {
            if (f <= hz[i]) {
                double t = Math.log(f / hz[i - 1]) / Math.log(hz[i] / hz[i - 1]);
                return (float) (db[i - 1] + t * (db[i] - db[i - 1]));
            }
        }
        return db[hz.length - 1];
    }
}
