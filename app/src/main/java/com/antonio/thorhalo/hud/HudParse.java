package com.antonio.thorhalo.hud;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure parsing of shell output, kept free of Android classes so it can be tested on a PC. */
public final class HudParse {
    private static final String MARK = "@@thorhalo@@";

    /** Several commands for one "sh -c", with the output split back by name. */
    public static final class Script {
        private final List<String> names = new ArrayList<>();
        private final StringBuilder text = new StringBuilder();

        public void add(String name, String command) {
            names.add(name);
            // The bare echo ends output that has no final newline.
            text.append(command).append("\necho\necho ").append(MARK).append('\n');
        }

        public String text() { return text.toString(); }

        /** Output by name; a command that did not finish has no entry. */
        public Map<String, String> sections(String out) {
            Map<String, String> map = new HashMap<>();
            StringBuilder part = new StringBuilder();
            int i = 0;
            for (String line : out.split("\n")) {
                if (!line.equals(MARK)) part.append(line).append('\n');
                else if (i < names.size()) {
                    map.put(names.get(i++), part.toString());
                    part.setLength(0);
                }
            }
            return map;
        }
    }

    /** One shell word holding exactly s; layer names come from other apps. */
    public static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    /** Layers that can carry game frames. pkg is the running game's package, or null. */
    public static List<String> layers(String list, String pkg, String self) {
        List<String> out = new ArrayList<>();
        for (String raw : list.split("\n")) {
            String s = raw.trim();
            if (s.startsWith("RequestedLayerState{")) {
                s = s.substring(20);
                int end = s.indexOf(" parentId=");
                if (end < 0) end = s.lastIndexOf('}');
                if (end > 0) s = s.substring(0, end);
            }
            if (s.isEmpty() || s.contains(self) || s.startsWith("Background for") || s.startsWith("Bounds for")) continue;
            boolean game = s.startsWith("SurfaceView") && (pkg == null || s.contains(pkg));
            boolean window = pkg != null && s.startsWith(pkg + "/");
            if (game || window) out.add(s);
        }
        // BLAST layers hold the real buffers, so try them first.
        out.sort((a, b) -> Boolean.compare(b.contains("(BLAST)"), a.contains("(BLAST)")));
        return out.size() > 6 ? new ArrayList<>(out.subList(0, 6)) : out;
    }

    /** {fps over the last second, 1% low} from "--latency" output, or null if not drawing now. */
    public static float[] fps(String latency, long nowNanos) {
        String[] lines = latency.split("\n");
        long[] t = new long[lines.length];
        int n = 0;
        for (int i = 1; i < lines.length; i++) {
            String[] c = lines[i].trim().split("\\s+");
            if (c.length != 3) continue;
            try {
                long v = Long.parseLong(c[1]);
                if (v > 0 && v != Long.MAX_VALUE) t[n++] = v;
            } catch (NumberFormatException ignored) { }
        }
        if (n < 3) return null;
        t = Arrays.copyOf(t, n);
        Arrays.sort(t);
        long last = t[n - 1];
        if (nowNanos - last > 1_500_000_000L) return null;
        int first = n - 1;
        while (first > 0 && last - t[first - 1] <= 1_000_000_000L) first--;
        if (first == n - 1) first = n - 2;
        float fps = (n - 1 - first) * 1e9f / Math.max(1, last - t[first]);
        long[] gap = new long[n - 1];
        for (int i = 1; i < n; i++) gap[i - 1] = t[i] - t[i - 1];
        Arrays.sort(gap);
        long worst = gap[Math.min(gap.length - 1, (int) Math.ceil(gap.length * 0.99) - 1)];
        return new float[]{fps, 1e9f / Math.max(1, worst)};
    }

    /** One root task from "am stack list"; pkg is its top (preferably visible) app. */
    public static final class Stack {
        public final int id, display;
        public String pkg;
        public boolean visible, home;
        Stack(int id, int display) { this.id = id; this.display = display; }
    }

    private static final Pattern ROOT = Pattern.compile("^RootTask id=(\\d+)\\b.*?\\bdisplayId=(\\d+)");
    private static final Pattern CHILD = Pattern.compile("^\\s+taskId=\\d+: ([A-Za-z0-9_.]+)/.*?(?:\\bvisible=(true|false))?(?: topActivity=.*)?$");

    /** Root tasks in the order listed (front first), without those that name no app. */
    public static List<Stack> stacks(String list) {
        List<Stack> all = new ArrayList<>();
        Stack s = null;
        for (String line : list.split("\n")) {
            Matcher root = ROOT.matcher(line);
            if (root.find()) {
                s = new Stack(Integer.parseInt(root.group(1)), Integer.parseInt(root.group(2)));
                all.add(s);
                continue;
            }
            if (s == null) continue;
            if (line.contains("mActivityType=home") || line.contains("mActivityType=recents")) s.home = true;
            Matcher child = CHILD.matcher(line);
            if (!child.find()) continue;
            boolean visible = "true".equals(child.group(2));
            if (visible || !s.visible) {
                s.pkg = child.group(1);
                s.visible = visible;
            }
        }
        all.removeIf(x -> x.pkg == null);
        return all;
    }

    /** A number such as "45 %", "1" or "0.5"; NaN for "", "null" or anything else. */
    public static float number(String s) {
        if (s == null) return Float.NaN;
        try {
            float v = Float.parseFloat(s.replace("%", "").trim());
            return Float.isFinite(v) ? v : Float.NaN;
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    /** A whole-number setting, or -1. */
    public static int whole(String s) {
        float v = number(s);
        return v >= 0 && v == (int) v ? (int) v : -1;
    }

    /** One value per key from consecutive "settings get" calls; null where unset or missing. */
    public static String[] values(String out, int count) {
        String[] v = new String[count];
        String[] lines = out.split("\n");
        for (int i = 0; i < count && i < lines.length; i++) {
            String s = lines[i].trim();
            if (!s.isEmpty() && !s.equals("null")) v[i] = s;
        }
        return v;
    }

    /** "1,1" style stick light switch: true if any is on, null if unreadable. */
    public static Boolean lightsOn(String s) {
        if (s == null || !s.trim().matches("[01](,[01])*")) return null;
        return s.contains("1");
    }

    /** The same shape with every entry flipped to the opposite of lightsOn. */
    public static String toggleLights(String s) {
        return s.trim().replaceAll("[01]", s.contains("1") ? "0" : "1");
    }

    /** The same shape with every entry on or off; s must be readable by lightsOn. */
    public static String setLights(String s, boolean on) {
        return s.trim().replaceAll("[01]", on ? "1" : "0");
    }

    /** A boolean system property such as "true" or "0"; null if anything else. */
    public static Boolean property(String s) {
        if (s == null) return null;
        String v = s.trim();
        if (v.equals("1") || v.equals("true")) return true;
        if (v.equals("0") || v.equals("false")) return false;
        return null;
    }

    public static boolean isFanMode(int mode) { return mode == 0 || mode == 1 || mode == 4 || mode == 5 || mode == 6; }

    /** Panels report rates such as 120.00001 or 118.4; name them 120 and 60. */
    public static int nominalHz(float rate) {
        return Math.abs(rate - 120) < 3 ? 120 : Math.abs(rate - 60) < 3 ? 60 : Math.round(rate);
    }

    /** What a slider linking two levels shows: their average, or the one that is known. */
    public static float linked(float top, float bottom) {
        return Float.isNaN(top) ? bottom : Float.isNaN(bottom) ? top : (top + bottom) / 2;
    }

    public static int nextPerformance(int mode) { return mode == 0 ? 1 : mode == 1 ? 2 : 0; }

    /** Quiet, smart, sports; never off. */
    public static int nextFan(int mode) { return mode == 1 ? 4 : mode == 4 ? 5 : 1; }

    /** 1 raise the fan, -1 restore it, 0 leave it. saved is the mode held while raised, or -1. */
    public static int heatStep(float cpu, int fan, int saved) {
        if (Float.isNaN(cpu)) return 0;
        if (saved < 0) return cpu >= 78 && fan >= 0 && fan != 5 ? 1 : 0;
        return cpu <= 68 ? -1 : 0;
    }

    private static final Pattern TEMP = Pattern.compile("Temperature\\{mValue=([-\\d.]+), mType=(\\d+),");

    /** Hottest {CPU, GPU} from "type value" lines of the kernel's thermal zones, in millidegrees or degrees. */
    public static float[] zoneTemps(String lines) {
        float[] out = {Float.NaN, Float.NaN};
        for (String line : lines.split("\n")) {
            String[] part = line.trim().split("\\s+");
            if (part.length != 2) continue;
            int type = part[0].startsWith("cpu") ? 0 : part[0].startsWith("gpu") ? 1 : -1;
            float v = number(part[1]);
            if (Math.abs(v) >= 1000) v /= 1000f;
            if (type >= 0 && v > 0 && v < 130 && !(out[type] >= v)) out[type] = v;
        }
        return out;
    }

    /** Hottest {CPU, GPU, battery, skin} reading from "dumpsys thermalservice"; NaN if absent. */
    public static float[] temps(String dump) {
        int hal = dump.indexOf("Current temperatures from HAL");
        String part = hal < 0 ? dump : dump.substring(hal);
        float[] out = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
        Matcher m = TEMP.matcher(part);
        while (m.find()) {
            int type = Integer.parseInt(m.group(2));
            float v;
            try { v = Float.parseFloat(m.group(1)); } catch (NumberFormatException e) { continue; }
            if (type < 4 && v > 0 && v < 150 && !(out[type] >= v)) out[type] = v;
        }
        return out;
    }
}
