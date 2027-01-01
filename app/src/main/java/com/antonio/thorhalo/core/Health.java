package com.antonio.thorhalo.core;
import java.util.List;
/** Implemented by health.HealthImpl(Context). */
public interface Health {
    /** value is display text; "Not available" when the device doesn't expose it. number may be NaN. */
    final class Metric { public String group, name, value; public float number; public boolean estimated; public String note; }
    final class Sample { public long time; public float batteryTempC, watts, batteryPct, ramUsedPct, cpuMHz; public int thermalStatus; }
    List<Metric> snapshot();
    Sample sample();
    List<Sample> history(int minutes);
}
