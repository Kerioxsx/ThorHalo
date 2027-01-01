package com.antonio.thorhalo.core;
import java.util.List;
/** Implemented by tune.OptimizerImpl(Context). Blocking calls: use off the main thread. */
public interface Optimizer {
    final class Tweak { public String id, title, explanation; public String[] choices; public boolean supported; public String unsupportedReason; }
    /** One journal line: what was changed, from what, to what. */
    final class Change { public String tweakId, label, before, after; public long time; public boolean reverted, ok; public String error;
        /** Deliberately not attempted (error says why). ok is false, but it is not a failure. */
        public boolean skipped; }
    /** One honest line for a toast: counts, plus which item failed or was skipped and why. verb: "applied" or "restored". */
    static String summary(String name, List<Change> list, String verb) {
        int done = 0, failed = 0, skipped = 0;
        Change first = null;
        for (Change c : list) {
            if (c.ok) done++;
            else if (c.skipped) { skipped++; if (first == null) first = c; }
            else { failed++; if (first == null || first.skipped) first = c; }
        }
        if (first == null) return done == 0 ? name + ": nothing needed changing" : name + ": " + done + " change(s) " + verb;
        String s = name + ": " + (done == 0 ? "nothing " + verb : done + " " + verb);
        if (failed > 0) s += ", " + failed + " failed";
        if (skipped > 0) s += ", " + skipped + " skipped";
        return s + ". " + (first.label != null ? first.label : first.tweakId) + ": " + first.error;
    }
    enum Access { NONE, SHIZUKU_NOT_RUNNING, SHIZUKU_NEEDS_PERMISSION, READY }
    Access access(); void requestAccess();
    List<Tweak> tweaks();
    List<Preset> presets();
    void savePreset(Preset p); void deletePreset(String id);
    String exportPreset(String id); Preset importPreset(String json);
    /** Reverts anything active first, snapshots originals, applies, returns the changes. packageName may be null. */
    List<Change> apply(String presetId, String packageName);
    List<Change> revertAll();
    List<Change> activeChanges(); List<Change> history();
    String activePresetId();
    /** Picks a preset from recent temperature/drain; returns id and a plain reason: {id, reason}. */
    String[] autoTune(String packageName, float batteryTempC, int thermalStatus);
}
