package com.antonio.thorhalo.hud;

/** What the dashboard can ask for. Called on the main thread; implementations must not block it. */
public interface DashActions {
    int TOP_BRIGHTNESS = 0, BOTTOM_BRIGHTNESS = 1, STICK_LED = 2, TOP_VOLUME = 3, BOTTOM_VOLUME = 4,
            BOTH_BRIGHTNESS = 5, BOTH_VOLUME = 6,
            FAN_SPEED_SLIDER = 7;   // linked: drives both screens at once

    void tile(String id);                     // tap a quick toggle
    void toggleHz();
    /** Picks from a popup. "performance": 0 standard, 1 medium, 2 high. "controller": raw style,
     *  1 Standard, 0 Xbox, 2 off. "focus": 0 auto-lock, 1 top screen, 2 bottom screen. "fan": raw fan_mode, 0 off, 1 quiet, 4 smart, 5 sport, 6 custom. */
    void choose(String id, int value);
    void slider(int which, float value, boolean done);
    void screenMode(int mode);                // 0 dual, 1 top only, 2 bottom only
    void swapScreens();
    void closeTask(DashState.Task task);
    void moveTask(DashState.Task task);
    void preset(String presetId);             // "cool", "balanced", "max_120"; null means revert
    void close();
}
