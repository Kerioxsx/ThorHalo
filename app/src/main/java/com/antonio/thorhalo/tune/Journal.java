package com.antonio.thorhalo.tune;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Change journal. Written atomically (temp file, fsync, rename) before any device change. */
final class Journal {
    static final class Entry {
        String tweakId, label, kind, target, before, after, error;
        long time;
        boolean reverted, ok;
    }

    interface Body<T> { T run() throws IOException; }

    private static final Object LOCK = new Object();
    private static final int MAX_REVERTED = 300;
    final List<Entry> entries = new ArrayList<>();
    String activePreset;
    private final File file;

    private Journal(File file) { this.file = file; }

    /** Exclusive across threads, instances and processes. Not re-entrant. */
    static <T> T locked(File dir, Body<T> body) throws IOException {
        synchronized (LOCK) {
            try (RandomAccessFile f = new RandomAccessFile(new File(dir, "tune.lock"), "rw");
                 FileLock ignored = f.getChannel().lock()) {
                return body.run();
            }
        }
    }

    /** Throws on an unreadable journal so that originals are never silently overwritten. */
    static Journal load(File file) throws IOException {
        Journal j = new Journal(file);
        if (!file.exists()) return j;
        try {
            JSONObject root = new JSONObject(read(file));
            j.activePreset = str(root, "activePreset");
            JSONArray a = root.getJSONArray("entries");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Entry e = new Entry();
                e.tweakId = str(o, "tweakId"); e.label = str(o, "label");
                e.kind = o.getString("kind"); e.target = o.getString("target");
                e.before = str(o, "before"); e.after = str(o, "after"); e.error = str(o, "error");
                e.time = o.optLong("time"); e.reverted = o.optBoolean("reverted"); e.ok = o.optBoolean("ok");
                j.entries.add(e);
            }
        } catch (JSONException ex) {
            throw new IOException("Change journal is damaged: " + ex.getMessage());
        }
        return j;
    }

    void save() throws IOException {
        int reverted = 0;
        for (Entry e : entries) if (e.reverted) reverted++;
        for (int i = 0; i < entries.size() && reverted > MAX_REVERTED; ) {
            if (entries.get(i).reverted) { entries.remove(i); reverted--; } else i++;
        }
        try {
            JSONObject root = new JSONObject();
            root.putOpt("activePreset", activePreset);
            JSONArray a = new JSONArray();
            for (Entry e : entries) {
                JSONObject o = new JSONObject();
                o.putOpt("tweakId", e.tweakId); o.putOpt("label", e.label);
                o.put("kind", e.kind); o.put("target", e.target);
                // An absent "before" means the value did not exist.
                o.putOpt("before", e.before); o.putOpt("after", e.after); o.putOpt("error", e.error);
                o.put("time", e.time); o.put("reverted", e.reverted); o.put("ok", e.ok);
                a.put(o);
            }
            root.put("entries", a);
            writeAtomic(file, root.toString());
        } catch (JSONException ex) {
            throw new IOException(ex.getMessage());
        }
    }

    private static String str(JSONObject o, String k) throws JSONException {
        return o.has(k) && !o.isNull(k) ? o.getString(k) : null;
    }

    static String read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    static void writeAtomic(File f, String text) throws IOException {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!tmp.renameTo(f)) throw new IOException("Could not replace " + f.getName());
    }
}
