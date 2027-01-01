package com.antonio.thorhalo.hud;

import java.util.ArrayList;
import java.util.List;

/** Everything the dashboard shows. Controls fills it off the main thread; DashView only draws it.
 *  NaN / -1 / null mean "not available". */
public final class DashState {
    public boolean shizuku;
    public float fps = Float.NaN, low = Float.NaN;
    public int hz = -1;                       // 60 or 120
    public float cpuTemp = Float.NaN, gpuTemp = Float.NaN, batteryTemp = Float.NaN, skinTemp = Float.NaN;
    public float cpuGHz = Float.NaN, gpuMHz = Float.NaN, gpuLoad = Float.NaN, watts = Float.NaN;
    public float ramGB = Float.NaN, ramPct = Float.NaN, batteryPct = Float.NaN, hoursLeft = Float.NaN;
    public float netKBs = Float.NaN;
    public boolean wifiConnected;
    public int sessionMinutes;
    public int performanceMode = -1;          // 0 standard, 1 medium, 2 high
    public int padStyle = -1;                 // 1 Standard, 0 Xbox, 2 off
    public int focusMode = -1;                // 0 auto-lock, 1 top screen, 2 bottom screen
    public int fanMode = -1;                  // 0 off, 1 quiet, 4 smart, 5 sports
    public int screenMode = -1;               // 0 dual, 1 top only, 2 bottom only
    /** Sliders, 0..1: top brightness, bottom brightness, stick LED, top volume, bottom volume,
     *  both brightness, both volume. */
    public float[] sliders = {Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    public List<Tile> tiles = new ArrayList<>();
    public List<Task> tasks = new ArrayList<>();
    public String gameName;                   // running preset session, or null

    public static final class Tile {
        public final String id, label;        // label reflects the current value, e.g. "Smart Mode"
        public final boolean on;
        public Tile(String id, String label, boolean on) { this.id = id; this.label = label; this.on = on; }
    }

    public static final class Task {
        public final int id, display;
        public final String pkg, label;
        public Task(int id, int display, String pkg, String label) {
            this.id = id; this.display = display; this.pkg = pkg; this.label = label;
        }
    }
}
