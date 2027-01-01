package com.antonio.thorhalo.auto;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/**
 * Which packages have an activity that is resumed, or paused but not yet stopped (still visible).
 * Focus is deliberately ignored, so using the other screen does not count as leaving a game.
 */
final class VisibleApps {
    private static final long FIRST_LOOKBACK_MS = 6 * 60 * 60 * 1000L, OVERLAP_MS = 10_000L;

    private static final class State {
        boolean resumed;
        long resumedAt;
    }

    private final UsageStatsManager usage;
    private final Map<String, Map<String, State>> apps = new HashMap<>();
    private long queriedTo;

    VisibleApps(Context c) { usage = c.getSystemService(UsageStatsManager.class); }

    void update() {
        long now = System.currentTimeMillis();
        long from = queriedTo == 0 || queriedTo > now ? now - FIRST_LOOKBACK_MS : queriedTo - OVERLAP_MS;
        UsageEvents events = usage.queryEvents(from, now);
        if (events == null) return;
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.getNextEvent(e)) {
            int type = e.getEventType();
            if (type == UsageEvents.Event.DEVICE_SHUTDOWN || type == UsageEvents.Event.DEVICE_STARTUP) {
                apps.clear();
                continue;
            }
            String pkg = e.getPackageName(), cls = String.valueOf(e.getClassName());
            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                State s = apps.computeIfAbsent(pkg, k -> new HashMap<>()).computeIfAbsent(cls, k -> new State());
                s.resumed = true;
                s.resumedAt = e.getTimeStamp();
            } else if (type == UsageEvents.Event.ACTIVITY_PAUSED) {
                State s = apps.computeIfAbsent(pkg, k -> new HashMap<>()).computeIfAbsent(cls, k -> new State());
                s.resumed = false;
            } else if (type == UsageEvents.Event.ACTIVITY_STOPPED) {
                Map<String, State> m = apps.get(pkg);
                if (m == null) continue;
                State s = m.get(cls);
                // A stop after a newer resume of the same class belongs to an older instance.
                if (s != null && !s.resumed) m.remove(cls);
                if (m.isEmpty()) apps.remove(pkg);
            }
        }
        queriedTo = now;
    }

    boolean isVisible(String pkg) { return apps.containsKey(pkg); }

    /** Latest resume time among the package's visible activities, 0 if not visible. */
    long resumedAt(String pkg) {
        Map<String, State> m = apps.get(pkg);
        long t = 0;
        if (m != null) for (State s : m.values()) t = Math.max(t, s.resumedAt);
        return t;
    }
}
