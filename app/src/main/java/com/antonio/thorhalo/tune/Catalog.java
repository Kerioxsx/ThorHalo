package com.antonio.thorhalo.tune;

import com.antonio.thorhalo.core.Optimizer;
import com.antonio.thorhalo.core.Preset;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Tweak definitions, built-in presets, preset JSON and the auto-tune heuristic. */
final class Catalog {
    static final String PEAK = "refresh_peak", MIN = "refresh_min", ANIM = "anim_scale",
            RES = "resolution_scale", MODE = "game_mode", DOWNSCALE = "game_downscale", FPS = "game_fps",
            AYN_PERF = "ayn_performance", AYN_FAN = "ayn_fan", RESTRICT = "bg_restrict",
            STOP = "force_stop", FIXED = "fixed_performance";
    private static final Pattern PACKAGE = Pattern.compile("[A-Za-z]\\w*(\\.[A-Za-z]\\w*)+");

    /** Fresh definitions, all marked supported. choices == null means a comma-separated package list. */
    static List<Optimizer.Tweak> definitions() {
        List<Optimizer.Tweak> t = new ArrayList<>();
        t.add(def(PEAK, "Maximum refresh rate", "Highest rate the screen may use (Hz). 60 saves power.", "60", "120"));
        t.add(def(MIN, "Minimum refresh rate", "Keeps the screen from dropping below this rate. 120 costs battery.", "60", "120"));
        t.add(def(ANIM, "System animation speed", "Makes menus feel quicker (0 turns animations off). Does not change game frame rate.", "0", "0.5", "1"));
        t.add(def(RES, "Screen resolution (main display)", "Percent of native resolution, with density scaled to match. Affects every app.", "75", "85"));
        t.add(def(MODE, "Android Game Mode", "Per game, only for apps that declare themselves games. Restart the game after changing.", "standard", "performance", "battery"));
        t.add(def(DOWNSCALE, "Game render scale", "Android renders the game at this fraction of resolution, lowering GPU load. Restart the game. Games that handle Game Mode themselves ignore it.", "0.5", "0.6", "0.7", "0.8", "0.9"));
        t.add(def(FPS, "Game frame-rate cap", "A limit, not a boost: it cannot make a game faster. Rates that do not divide the screen refresh may pace unevenly.", "30", "45", "60", "90", "120"));
        t.add(def(AYN_PERF, "AYN performance mode (experimental)", "Sets AYN's performance_mode setting; 2 is reported to be High. Not documented by AYN, so check the quick menu to see it took effect.", "2"));
        t.add(def(AYN_FAN, "AYN fan mode (experimental)", "Sets AYN's fan_mode setting; 1 is reported to be Quiet and 4 Smart. Quieter means less airflow. Thermal protection stays on.", "1", "4"));
        t.add(def(RESTRICT, "Block background activity", "Stops the apps you choose from running in the background. Their notifications and sync may stop.", (String[]) null));
        t.add(def(STOP, "Force-stop apps", "Closes the apps you choose once. This cannot be undone; just reopen them.", (String[]) null));
        t.add(def(FIXED, "Fixed-performance mode", "Android's benchmarking mode.", "on"));
        return t;
    }

    private static Optimizer.Tweak def(String id, String title, String explanation, String... choices) {
        Optimizer.Tweak t = new Optimizer.Tweak();
        t.id = id; t.title = title; t.explanation = explanation; t.choices = choices; t.supported = true;
        return t;
    }

    static boolean isPackage(String s) { return PACKAGE.matcher(s).matches(); }

    static List<String> packages(String csv) {
        List<String> out = new ArrayList<>();
        for (String s : csv.split(",")) {
            s = s.trim();
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        return out;
    }

    static boolean validValue(String id, String value) {
        for (Optimizer.Tweak t : definitions()) {
            if (!t.id.equals(id)) continue;
            if (FIXED.equals(id)) return false;
            if (t.choices != null) return Arrays.asList(t.choices).contains(value);
            for (String p : packages(value)) if (!isPackage(p)) return false;
            return true;
        }
        return false;
    }

    static List<Preset> builtIns() {
        List<Preset> p = new ArrayList<>();
        p.add(preset("battery_saver", "Battery saver",
                "60 Hz screen; the chosen game is rendered at 70% and capped at 30 fps.",
                PEAK, "60", MIN, "60", MODE, "battery", DOWNSCALE, "0.7", FPS, "30"));
        p.add(preset("cool", "Cool & quiet",
                "Lighter load to make less heat: 60 Hz, game at 70% and capped at 60 fps. Also asks for the Smart fan (experimental), which speeds up as the device heats.",
                PEAK, "60", MIN, "60", MODE, "battery", DOWNSCALE, "0.7", FPS, "60", AYN_FAN, "4"));
        p.add(preset("balanced", "Balanced",
                "Screen free to move between 60 and 120 Hz; the game is rendered at 80%.",
                PEAK, "120", MIN, "60", MODE, "performance", DOWNSCALE, "0.8"));
        p.add(preset("smooth_60", "Smooth 60",
                "Aims for steadiness: 60 Hz, game at 80% and capped at 60 fps. A game that cannot reach 60 still will not.",
                PEAK, "60", MIN, "60", MODE, "performance", DOWNSCALE, "0.8", FPS, "60"));
        p.add(preset("max_120", "Max 120",
                "Holds the screen at 120 Hz, allows up to 120 fps at full resolution and asks for AYN High mode (experimental). Uses the most battery and makes the most heat. It does not guarantee 120 fps.",
                PEAK, "120", MIN, "120", MODE, "performance", FPS, "120", AYN_PERF, "2", AYN_FAN, "4"));
        return p;
    }

    private static Preset preset(String id, String name, String description, String... kv) {
        Preset p = new Preset();
        p.id = id; p.name = name; p.description = description; p.builtIn = true;
        for (int i = 0; i < kv.length; i += 2) p.values.put(kv[i], kv[i + 1]);
        return p;
    }

    static boolean isBuiltIn(String id) {
        for (Preset p : builtIns()) if (p.id.equals(id)) return true;
        return false;
    }

    static JSONObject toJson(Preset p) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("format", "thorhalo-preset");
        o.put("version", 1);
        o.put("id", p.id);
        o.put("name", p.name);
        o.putOpt("description", p.description);
        JSONObject v = new JSONObject();
        for (Map.Entry<String, String> e : p.values.entrySet()) v.put(e.getKey(), e.getValue());
        o.put("values", v);
        return o;
    }

    /** Keeps only known tweaks with valid values. */
    static Preset fromJson(JSONObject o) throws JSONException {
        if (!"thorhalo-preset".equals(o.optString("format")))
            throw new IllegalArgumentException("Not a ThorHalo preset");
        Preset p = new Preset();
        p.id = o.optString("id");
        p.name = o.optString("name").trim();
        p.description = o.optString("description");
        if (p.name.isEmpty()) throw new IllegalArgumentException("Preset has no name");
        JSONObject v = o.getJSONObject("values");
        Map<String, String> found = new LinkedHashMap<>();
        for (Iterator<String> it = v.keys(); it.hasNext(); ) {
            String k = it.next();
            String value = v.optString(k);
            if (validValue(k, value)) found.put(k, value);
        }
        // Apply in catalog order whatever order the file used.
        for (Optimizer.Tweak t : definitions()) if (found.containsKey(t.id)) p.values.put(t.id, found.get(t.id));
        return p;
    }

    /** thermalStatus follows PowerManager.THERMAL_STATUS_*; batteryPct < 0 means unknown. */
    static String[] autoTune(float tempC, int thermalStatus, int batteryPct, boolean charging) {
        boolean known = !Float.isNaN(tempC) && tempC > 0;
        String temp = known ? Math.round(tempC) + " °C battery" : "battery temperature unknown";
        if (thermalStatus >= 2 || (known && tempC >= 42))
            return new String[]{"cool", "Running hot (" + temp + ", thermal level " + thermalStatus + "), so reduce the load."};
        if (batteryPct >= 0 && batteryPct <= 20 && !charging)
            return new String[]{"battery_saver", "Battery is at " + batteryPct + "% and not charging."};
        if (thermalStatus == 1 || (known && tempC >= 38))
            return new String[]{"smooth_60", "Getting warm (" + temp + "), so hold 60 rather than push higher."};
        if (known && tempC < 34 && (charging || batteryPct >= 50))
            return new String[]{"max_120", "Cool (" + temp + ") with power to spare."};
        return new String[]{"balanced", "Nothing calls for a change either way (" + temp + ")."};
    }
}
