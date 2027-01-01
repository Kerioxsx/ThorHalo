package com.antonio.thorhalo.tune;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Read/write one reversible value. A null value means "not set". */
final class Ops {
    static final String SETTING = "setting", OVERLAY = "overlay", GAME_MODE = "gamemode",
            WM_SIZE = "wmsize", WM_DENSITY = "wmdensity", APPOP = "appop";
    private static final String BG_OP = "RUN_ANY_IN_BACKGROUND";
    private static final String[] MODES = {null, "standard", "performance", "battery"};

    private final Device dev;
    Ops(Device dev) { this.dev = dev; }

    private String exec(String... argv) throws Exception {
        Device.Result r = dev.run(argv);
        if (r.exit != 0) throw new Exception(String.join(" ", argv) + " failed (" + r.exit + "): " + r.out.trim());
        return r.out;
    }

    static String chomp(String s) {
        int n = s.length();
        while (n > 0 && (s.charAt(n - 1) == '\n' || s.charAt(n - 1) == '\r')) n--;
        return s.substring(0, n);
    }

    static String nullWord(String out) {
        String s = chomp(out);
        return s.equals("null") ? null : s;
    }

    /** Value of "Override size: WxH" / "Override density: N", or null when there is no override. */
    static String wmOverride(String out) { return field(out, "Override (?:size|density)"); }

    static String wmPhysical(String out) { return field(out, "Physical (?:size|density)"); }

    private static String field(String out, String label) {
        Matcher m = Pattern.compile(label + ":\\s*(\\S+)").matcher(out);
        return m.find() ? m.group(1) : null;
    }

    /** Package-level mode from "cmd appops get"; null if never set. "Uid mode:" lines are ignored. */
    static String appOpMode(String out) {
        Matcher m = Pattern.compile("(?m)^\\s*" + BG_OP + ":\\s*(\\w+)").matcher(out);
        if (!m.find()) return null;
        return m.group(1).equals("default") ? null : m.group(1);
    }

    String read(String kind, String target) throws Exception {
        switch (kind) {
            case SETTING: {
                String[] p = target.split("/", 2);
                return nullWord(exec("settings", "get", p[0], p[1]));
            }
            case OVERLAY: return nullWord(exec("device_config", "get", "game_overlay", target));
            case GAME_MODE: {
                int m = dev.gameMode(target);
                return m > 0 && m < MODES.length ? MODES[m] : null;
            }
            case WM_SIZE: return wmOverride(exec("wm", "size"));
            case WM_DENSITY: return wmOverride(exec("wm", "density"));
            case APPOP: return appOpMode(exec("cmd", "appops", "get", target, BG_OP));
            default: throw new Exception("Unknown change kind " + kind);
        }
    }

    /** Returns what the command printed: "cmd game" exits 0 even when it refuses a mode. */
    String write(String kind, String target, String value) throws Exception {
        String said = "";
        switch (kind) {
            case SETTING: {
                String[] p = target.split("/", 2);
                if (value == null) exec("settings", "delete", p[0], p[1]);
                else exec("settings", "put", p[0], p[1], value);
                break;
            }
            case OVERLAY:
                if (value == null) exec("device_config", "delete", "game_overlay", target);
                else exec("device_config", "put", "game_overlay", target, value);
                break;
            case GAME_MODE: said = exec("cmd", "game", "mode", value == null ? "standard" : value, target); break;
            case WM_SIZE: exec("wm", "size", value == null ? "reset" : value); break;
            case WM_DENSITY: exec("wm", "density", value == null ? "reset" : value); break;
            case APPOP: exec("cmd", "appops", "set", target, BG_OP, value == null ? "default" : value); break;
            default: throw new Exception("Unknown change kind " + kind);
        }
        return said.trim();
    }

    /** True if reading back gives what was asked for. */
    static boolean matches(String kind, String wanted, String got) {
        if (wanted == null) {
            // Android has no way to "unset" a game mode; standard is its default.
            return got == null || (GAME_MODE.equals(kind) && got.equals("standard"));
        }
        if (got == null) return false;
        wanted = wanted.trim();
        got = got.trim();
        if (wanted.equals(got)) return true;
        try { return Float.parseFloat(wanted) == Float.parseFloat(got); }
        catch (NumberFormatException e) { return false; }
    }

    /** Sets downscaleFactor/fps for performance (2) and battery (3), keeping other existing keys. */
    static String mergeOverlay(String existing, String downscale, String fps) {
        Map<String, Map<String, String>> modes = new LinkedHashMap<>();
        if (existing != null) {
            for (String group : existing.split(":")) {
                Map<String, String> kv = new LinkedHashMap<>();
                for (String pair : group.split(",")) {
                    int i = pair.indexOf('=');
                    if (i > 0) kv.put(pair.substring(0, i).trim(), pair.substring(i + 1).trim());
                }
                if (kv.containsKey("mode")) modes.put(kv.get("mode"), kv);
            }
        }
        for (String mode : new String[]{"2", "3"}) {
            Map<String, String> kv = modes.get(mode);
            if (kv == null) {
                kv = new LinkedHashMap<>();
                kv.put("mode", mode);
                modes.put(mode, kv);
            }
            if (downscale != null) kv.put("downscaleFactor", downscale);
            if (fps != null) kv.put("fps", fps);
        }
        StringBuilder out = new StringBuilder();
        for (Map<String, String> kv : modes.values()) {
            if (out.length() > 0) out.append(':');
            boolean first = true;
            for (Map.Entry<String, String> e : kv.entrySet()) {
                if (!first) out.append(',');
                out.append(e.getKey()).append('=').append(e.getValue());
                first = false;
            }
        }
        return out.toString();
    }
}
