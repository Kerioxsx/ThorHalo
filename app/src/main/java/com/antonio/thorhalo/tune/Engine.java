package com.antonio.thorhalo.tune;

import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.core.Preset;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Planning, applying, reverting and preset storage. No Android classes, so it runs on the host. */
final class Engine {
    private static final String[] ANIM_KEYS = {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"};

    private static final String PROBE = "Probe failed: ";
    private static final int MODE_TRIES = 6;
    private static final long MODE_WAIT_MS = 300;

    private final Device dev;
    private final Ops ops;
    private final File dir, journalFile, presetFile;

    Engine(Device dev, File dir) {
        this.dev = dev;
        this.dir = dir;
        ops = new Ops(dev);
        journalFile = new File(dir, "tune-journal.json");
        presetFile = new File(dir, "tune-presets.json");
    }

    // ---- tweaks ----

    /** shellProblem is null when shell commands can run. */
    List<Optimizer.Tweak> tweaks(String shellProblem) {
        List<Optimizer.Tweak> list = Catalog.definitions();
        for (Optimizer.Tweak t : list) {
            String why = unsupported(t.id, shellProblem);
            t.supported = why == null;
            t.unsupportedReason = why;
        }
        return list;
    }

    private String unsupported(String id, String shellProblem) {
        if (Catalog.FIXED.equals(id))
            return "Left out on purpose: it limits clocks to a steady level for benchmarking, is not a speed boost, and its previous state cannot be read back.";
        if (shellProblem != null) return shellProblem;
        try {
            switch (id) {
                case Catalog.PEAK:
                case Catalog.MIN:
                    return dev.supportsRefresh(120) ? null : "The main screen does not report a 120 Hz mode.";
                case Catalog.MODE:
                case Catalog.DOWNSCALE:
                    if (dev.sdk() < 31) return "Needs Android 12 or newer.";
                    return dev.run("cmd", "game", "help").out.contains("mode") ? null : "This firmware has no 'cmd game' service.";
                case Catalog.FPS:
                    return dev.sdk() >= 33 ? null : "Needs Android 13 or newer.";
                case Catalog.RES:
                    return Ops.wmPhysical(dev.run("wm", "size").out) != null
                            && Ops.wmPhysical(dev.run("wm", "density").out) != null ? null : "Screen size could not be read.";
                case Catalog.AYN_PERF:
                    return aynKey("performance_mode");
                case Catalog.AYN_FAN:
                    return aynKey("fan_mode");
                default:
                    return null;
            }
        } catch (Exception e) {
            return PROBE + e.getMessage();
        }
    }

    private String aynKey(String key) throws Exception {
        if (!dev.isAyn()) return "Only offered on AYN devices.";
        return ops.read(Ops.SETTING, "system/" + key) != null ? null
                : "This firmware has no '" + key + "' setting. Use AYN's own quick menu.";
    }

    // ---- apply / revert ----

    List<Optimizer.Change> apply(String presetId, String pkg, String shellProblem) {
        List<Optimizer.Change> out = new ArrayList<>();
        Preset preset = find(presetId);
        if (preset == null) return fail(out, null, "No such preset: " + presetId);
        if (shellProblem != null) return fail(out, null, shellProblem);
        try {
            return Journal.locked(dir, () -> {
                applyLocked(preset, pkg, out);
                return out;
            });
        } catch (IOException e) {
            return fail(out, null, "Stopped because the change journal could not be read or written: " + e.getMessage());
        }
    }

    private void applyLocked(Preset preset, String pkg, List<Optimizer.Change> out) throws IOException {
        Journal j = Journal.load(journalFile);
        revert(j);
        // A value that cannot be restored is left alone; it does not block the rest of the preset.
        for (Journal.Entry e : j.entries)
            if (!e.reverted)
                fail(out, e.tweakId, "Restoring the earlier value failed: " + e.error).get(out.size() - 1).label = e.label;

        Map<String, String> v = new LinkedHashMap<>();
        Map<String, String> unsupported = new LinkedHashMap<>();
        for (Optimizer.Tweak t : tweaks(null)) unsupported.put(t.id, t.supported ? null : t.unsupportedReason);
        for (Map.Entry<String, String> e : preset.values.entrySet()) {
            String id = e.getKey();
            if (!Catalog.validValue(id, e.getValue())) fail(out, id, "Invalid value for " + id);
            else if (unsupported.get(id) == null) v.put(id, e.getValue());
            else if (unsupported.get(id).startsWith(PROBE)) fail(out, id, unsupported.get(id));
            else skip(out, id, unsupported.get(id));
        }

        if (v.containsKey(Catalog.PEAK))
            change(j, out, Catalog.PEAK, "Maximum refresh rate", Ops.SETTING, "system/peak_refresh_rate", v.get(Catalog.PEAK) + ".0");
        if (v.containsKey(Catalog.MIN))
            change(j, out, Catalog.MIN, "Minimum refresh rate", Ops.SETTING, "system/min_refresh_rate", v.get(Catalog.MIN) + ".0");
        if (v.containsKey(Catalog.ANIM))
            for (String k : ANIM_KEYS)
                change(j, out, Catalog.ANIM, k.replace('_', ' '), Ops.SETTING, "global/" + k, v.get(Catalog.ANIM));
        if (v.containsKey(Catalog.RES)) resolution(j, out, Integer.parseInt(v.get(Catalog.RES)));
        game(j, out, v, pkg);
        if (v.containsKey(Catalog.AYN_PERF))
            change(j, out, Catalog.AYN_PERF, "AYN performance mode", Ops.SETTING, "system/performance_mode", v.get(Catalog.AYN_PERF));
        if (v.containsKey(Catalog.AYN_FAN))
            change(j, out, Catalog.AYN_FAN, "AYN fan mode", Ops.SETTING, "system/fan_mode", v.get(Catalog.AYN_FAN));
        if (v.containsKey(Catalog.RESTRICT))
            for (String p : Catalog.packages(v.get(Catalog.RESTRICT))) {
                String why = appProblem(p, pkg);
                if (why != null) skip(out, Catalog.RESTRICT, p + ": " + why);
                else change(j, out, Catalog.RESTRICT, "Background activity of " + p, Ops.APPOP, p, "ignore");
            }
        if (v.containsKey(Catalog.STOP))
            for (String p : Catalog.packages(v.get(Catalog.STOP))) {
                String why = appProblem(p, pkg);
                if (why != null) skip(out, Catalog.STOP, p + ": " + why);
                else forceStop(j, out, p);
            }

        for (Optimizer.Change c : out)
            if (c.ok) { j.activePreset = preset.id; j.save(); break; }
    }

    private String appProblem(String p, String game) {
        if (!Catalog.isPackage(p)) return "not a package name";
        if (p.equals(game)) return "that is the game being tuned";
        return dev.protectedReason(p);
    }

    private void resolution(Journal j, List<Optimizer.Change> out, int pct) throws IOException {
        try {
            String size = Ops.wmPhysical(dev.run("wm", "size").out);
            String density = Ops.wmPhysical(dev.run("wm", "density").out);
            String[] wh = size.split("x");
            // Even numbers only: some display pipelines reject odd sizes.
            int w = Integer.parseInt(wh[0]) * pct / 200 * 2;
            int h = Integer.parseInt(wh[1]) * pct / 200 * 2;
            int d = Math.round(Integer.parseInt(density) * pct / 100f);
            change(j, out, Catalog.RES, "Screen resolution", Ops.WM_SIZE, "0", w + "x" + h);
            change(j, out, Catalog.RES, "Screen density", Ops.WM_DENSITY, "0", String.valueOf(d));
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            fail(out, Catalog.RES, "Screen size could not be read: " + e.getMessage());
        }
    }

    private void game(Journal j, List<Optimizer.Change> out, Map<String, String> v, String pkg) throws IOException {
        String mode = v.get(Catalog.MODE), scale = v.get(Catalog.DOWNSCALE), fps = v.get(Catalog.FPS);
        if (mode == null && scale == null && fps == null) return;
        String why = null;
        if (pkg == null) why = "No game chosen. Apply it to a game from the Library or Chosen Worlds.";
        else if (!Catalog.isPackage(pkg)) why = "Not a package name: " + pkg;
        else {
            Boolean isGame = dev.isGame(pkg);
            if (isGame == null) why = pkg + " is not installed or not visible to ThorHalo.";
            else if (!isGame) why = pkg + " does not declare itself a game, so Android ignores Game Mode for it (common with emulators).";
        }
        if (why != null) {
            for (String id : new String[]{Catalog.MODE, Catalog.DOWNSCALE, Catalog.FPS})
                if (v.containsKey(id)) skip(out, id, why);
            return;
        }

        // Android applies render scale and fps only in performance or battery mode.
        if ((scale != null || fps != null) && (mode == null || mode.equals("standard"))) mode = "performance";
        if (!mode.equals("standard")) {
            try {
                // An entry for both modes is also what makes them selectable for this game.
                String merged = Ops.mergeOverlay(ops.read(Ops.OVERLAY, pkg), scale, fps);
                if (!change(j, out, scale != null ? Catalog.DOWNSCALE : fps != null ? Catalog.FPS : Catalog.MODE,
                        "Game overrides for " + pkg, Ops.OVERLAY, pkg, merged)) {
                    skip(out, Catalog.MODE, "Game Mode of " + pkg + " was not switched because its overrides were not written.");
                    return;
                }
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                fail(out, Catalog.MODE, "Could not read current game overrides of " + pkg + ": " + e.getMessage());
                return;
            }
        }
        change(j, out, Catalog.MODE, "Game Mode of " + pkg, Ops.GAME_MODE, pkg, mode);
    }

    /** Snapshot, journal, write, verify. IOException means the journal failed: stop everything. */
    private boolean change(Journal j, List<Optimizer.Change> out, String tweakId, String label,
                           String kind, String target, String after) throws IOException {
        for (Journal.Entry old : j.entries)
            if (!old.reverted && old.kind.equals(kind) && old.target.equals(target)) {
                fail(out, tweakId, label + ": left alone until its earlier value can be restored.");
                return false;
            }
        Journal.Entry e = entry(tweakId, label, kind, target, after);
        try {
            e.before = ops.read(kind, target);
        } catch (Exception ex) {
            fail(out, tweakId, label + ": current value could not be read, so it was left alone. " + ex.getMessage());
            return false;
        }
        j.entries.add(e);
        j.save();
        try {
            String said = ops.write(kind, target, after);
            String got = ops.read(kind, target);
            // Android picks up new game overrides a moment after they are written, and refuses the mode until then.
            for (int i = 1; i < MODE_TRIES && Ops.GAME_MODE.equals(kind) && !Ops.matches(kind, after, got); i++) {
                Thread.sleep(MODE_WAIT_MS);
                said = ops.write(kind, target, after);
                got = ops.read(kind, target);
            }
            if (Ops.matches(kind, after, got)) e.ok = true;
            else e.error = "The system did not keep " + after + " (it reads " + (got == null ? "not set" : got) + ")."
                    + (said.isEmpty() ? "" : " Android said: " + said);
        } catch (Exception ex) {
            e.error = ex.getMessage() != null ? ex.getMessage() : ex.toString();
        }
        if (!e.ok) {
            // If nothing changed there is nothing to restore later.
            try {
                String now = ops.read(kind, target);
                e.reverted = e.before == null ? now == null : Ops.matches(kind, e.before, now);
            }
            catch (Exception ignored) { }
        }
        j.save();
        out.add(toChange(e));
        return e.ok;
    }

    private void forceStop(Journal j, List<Optimizer.Change> out, String p) throws IOException {
        Journal.Entry e = entry(Catalog.STOP, "Force-stopped " + p + " (cannot be undone)", "forcestop", p, "stopped");
        e.before = "running or idle";
        e.reverted = true;
        j.entries.add(e);
        j.save();
        try {
            Device.Result r = dev.run("am", "force-stop", p);
            e.ok = r.exit == 0;
            if (!e.ok) e.error = r.out.trim();
        } catch (Exception ex) {
            e.error = ex.getMessage();
        }
        j.save();
        out.add(toChange(e));
    }

    private static Journal.Entry entry(String tweakId, String label, String kind, String target, String after) {
        Journal.Entry e = new Journal.Entry();
        e.tweakId = tweakId; e.label = label; e.kind = kind; e.target = target; e.after = after;
        e.time = System.currentTimeMillis();
        return e;
    }

    List<Optimizer.Change> revertAll(String shellProblem) {
        List<Optimizer.Change> out = new ArrayList<>();
        try {
            return Journal.locked(dir, () -> {
                Journal j = Journal.load(journalFile);
                if (shellProblem == null) return revert(j);
                for (Journal.Entry e : j.entries) {
                    if (e.reverted) continue;
                    Optimizer.Change c = toChange(e);
                    c.ok = false; c.error = "Not restored yet: " + shellProblem;
                    out.add(c);
                }
                return out;
            });
        } catch (IOException e) {
            return fail(out, null, "Change journal problem: " + e.getMessage());
        }
    }

    /** Newest first. Each returned line says whether that restore worked. */
    private List<Optimizer.Change> revert(Journal j) throws IOException {
        List<Optimizer.Change> out = new ArrayList<>();
        boolean allDone = true;
        for (int i = j.entries.size() - 1; i >= 0; i--) {
            Journal.Entry e = j.entries.get(i);
            if (e.reverted) continue;
            String error = null;
            boolean gone = (Ops.GAME_MODE.equals(e.kind) || Ops.APPOP.equals(e.kind)) && dev.isGame(e.target) == null;
            try {
                ops.write(e.kind, e.target, e.before);
                String got = ops.read(e.kind, e.target);
                // A setting that did not exist before may be recreated with the system's own default after deletion.
                boolean systemDefault = e.before == null && Ops.SETTING.equals(e.kind) && !Ops.matches(e.kind, e.after, got);
                if (!systemDefault && !Ops.matches(e.kind, e.before, got))
                    error = "Restore not confirmed (reads " + got + ", wanted " + (e.before == null ? "not set" : e.before) + ").";
            } catch (Exception ex) {
                error = ex.getMessage();
            }
            // An uninstalled app has no per-app value left to restore.
            if (error != null && gone) error = null;
            e.reverted = error == null;
            e.error = error;
            allDone &= e.reverted;
            j.save();
            Optimizer.Change c = toChange(e);
            c.ok = error == null;
            out.add(c);
        }
        if (allDone) j.activePreset = null;
        j.save();
        return out;
    }

    List<Optimizer.Change> activeChanges() { return changes(true); }
    List<Optimizer.Change> history() { return changes(false); }

    private List<Optimizer.Change> changes(boolean activeOnly) {
        List<Optimizer.Change> out = new ArrayList<>();
        try {
            // The journal is replaced atomically, so reading needs no lock and never waits on an apply.
            for (Journal.Entry e : Journal.load(journalFile).entries)
                if (!activeOnly || !e.reverted) out.add(toChange(e));
        } catch (IOException e) {
            fail(out, null, e.getMessage());
        }
        return out;
    }

    String activePresetId() {
        try { return Journal.load(journalFile).activePreset; }
        catch (IOException e) { return null; }
    }

    private static Optimizer.Change toChange(Journal.Entry e) {
        Optimizer.Change c = new Optimizer.Change();
        c.tweakId = e.tweakId; c.label = e.label; c.time = e.time;
        c.before = e.before == null ? "(not set)" : e.before;
        c.after = e.after; c.reverted = e.reverted; c.ok = e.ok; c.error = e.error;
        return c;
    }

    private static List<Optimizer.Change> fail(List<Optimizer.Change> out, String tweakId, String error) {
        Optimizer.Change c = new Optimizer.Change();
        c.tweakId = tweakId; c.label = title(tweakId); c.error = error; c.time = System.currentTimeMillis();
        out.add(c);
        return out;
    }

    private static void skip(List<Optimizer.Change> out, String tweakId, String why) {
        fail(out, tweakId, why).get(out.size() - 1).skipped = true;
    }

    private static String title(String tweakId) {
        for (Optimizer.Tweak t : Catalog.definitions()) if (t.id.equals(tweakId)) return t.title;
        return "Preset";
    }

    // ---- presets ----

    List<Preset> presets() {
        List<Preset> out = Catalog.builtIns();
        try { out.addAll(userPresets()); }
        catch (IOException ignored) { /* built-ins stay usable; saving will report the damage */ }
        return out;
    }

    private Preset find(String id) {
        for (Preset p : presets()) if (p.id.equals(id)) return p;
        Preset game = GameCatalog.find(id);
        if (game != null) return game;
        return null;
    }

    private List<Preset> userPresets() throws IOException {
        List<Preset> out = new ArrayList<>();
        if (!presetFile.exists()) return out;
        try {
            JSONArray a = new JSONArray(Journal.read(presetFile));
            for (int i = 0; i < a.length(); i++) out.add(Catalog.fromJson(a.getJSONObject(i)));
        } catch (JSONException | IllegalArgumentException e) {
            throw new IOException("Saved presets are damaged: " + e.getMessage());
        }
        return out;
    }

    private void writePresets(List<Preset> list) throws IOException {
        try {
            JSONArray a = new JSONArray();
            for (Preset p : list) a.put(Catalog.toJson(p));
            Journal.writeAtomic(presetFile, a.toString());
        } catch (JSONException e) {
            throw new IOException(e.getMessage());
        }
    }

    /** A blank or built-in id is replaced with a new one (written back into p). */
    void savePreset(Preset p) {
        if (p.name == null || p.name.trim().isEmpty()) throw new IllegalArgumentException("Preset needs a name");
        for (Map.Entry<String, String> e : p.values.entrySet())
            if (!Catalog.validValue(e.getKey(), e.getValue()))
                throw new IllegalArgumentException("Invalid value for " + e.getKey() + ": " + e.getValue());
        if (p.id == null || p.id.isEmpty() || Catalog.isBuiltIn(p.id) || p.id.startsWith("game.")) p.id = newId();
        p.builtIn = false;
        try {
            Journal.locked(dir, () -> {
                List<Preset> list = userPresets();
                list.removeIf(x -> x.id.equals(p.id));
                list.add(p);
                writePresets(list);
                return null;
            });
        } catch (IOException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    void deletePreset(String id) {
        try {
            Journal.locked(dir, () -> {
                List<Preset> list = userPresets();
                if (list.removeIf(x -> x.id.equals(id))) writePresets(list);
                return null;
            });
        } catch (IOException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    String exportPreset(String id) {
        Preset p = find(id);
        if (p == null) throw new IllegalArgumentException("No such preset: " + id);
        try { return Catalog.toJson(p).toString(2); }
        catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** Imported files never carry app lists: a shared preset must not stop or restrict your apps. */
    Preset importPreset(String json) {
        try {
            Preset p = Catalog.fromJson(new JSONObject(json));
            p.values.remove(Catalog.STOP);
            p.values.remove(Catalog.RESTRICT);
            p.id = newId();
            savePreset(p);
            return p;
        } catch (JSONException e) {
            throw new IllegalArgumentException("Not a valid preset file: " + e.getMessage());
        }
    }

    private static String newId() { return "user_" + UUID.randomUUID().toString().substring(0, 8); }
}
