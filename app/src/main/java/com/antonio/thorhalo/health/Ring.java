package com.antonio.thorhalo.health;

import android.util.Log;
import com.antonio.thorhalo.core.Health;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Fixed-size ring of samples, mirrored to a binary file. Each new sample rewrites only its own
 * 32-byte record plus the 16-byte header. One instance per process.
 */
final class Ring {
    private static final int MAGIC = 0x54485231, HEADER = 16, RECORD = 32;
    static final int CAPACITY = 8640;          // 24 h at one sample per 10 s
    private static final long MIN_GAP_MS = 5000;
    private static Ring instance;

    private final Health.Sample[] slots = new Health.Sample[CAPACITY];
    private int next, count;
    private long lastTime;
    private RandomAccessFile file;

    static synchronized Ring get(File dir) {
        if (instance == null) instance = new Ring(new File(dir, "health_history.bin"));
        return instance;
    }

    private Ring(File f) {
        try {
            file = new RandomAccessFile(f, "rw");
            if (!load()) {
                file.setLength(0);
                next = count = 0;
                writeHeader();
            }
        } catch (Exception e) {
            Log.w("ThorHalo", "history file unusable, keeping history in memory only", e);
            file = null;
        }
    }

    private boolean load() throws Exception {
        if (file.length() < HEADER) return false;
        byte[] all = new byte[(int) Math.min(file.length(), HEADER + (long) CAPACITY * RECORD)];
        file.seek(0);
        file.readFully(all);
        ByteBuffer b = ByteBuffer.wrap(all);
        if (b.getInt() != MAGIC || b.getInt() != CAPACITY) return false;
        next = b.getInt();
        count = b.getInt();
        if (next < 0 || next >= CAPACITY || count < 0 || count > CAPACITY) return false;
        for (int i = 0; i < count; i++) {
            int slot = (next - count + i + CAPACITY) % CAPACITY;
            int at = HEADER + slot * RECORD;
            if (at + RECORD > all.length) return false;
            b.position(at);
            Health.Sample s = new Health.Sample();
            s.time = b.getLong();
            s.batteryTempC = b.getFloat();
            s.watts = b.getFloat();
            s.batteryPct = b.getFloat();
            s.ramUsedPct = b.getFloat();
            s.cpuMHz = b.getFloat();
            s.thermalStatus = b.getInt();
            slots[slot] = s;
            lastTime = s.time;
        }
        return true;
    }

    private void writeHeader() throws Exception {
        ByteBuffer b = ByteBuffer.allocate(HEADER);
        b.putInt(MAGIC).putInt(CAPACITY).putInt(next).putInt(count);
        file.seek(0);
        file.write(b.array());
    }

    /** Stores the sample unless the previous one is less than 5 s old. */
    synchronized void add(Health.Sample s) {
        // A negative gap means the wall clock was moved back: keep recording.
        long gap = s.time - lastTime;
        if (gap >= 0 && gap < MIN_GAP_MS) return;
        lastTime = s.time;
        int slot = next;
        slots[slot] = copy(s);
        next = (next + 1) % CAPACITY;
        if (count < CAPACITY) count++;
        if (file == null) return;
        try {
            ByteBuffer b = ByteBuffer.allocate(RECORD);
            b.putLong(s.time).putFloat(s.batteryTempC).putFloat(s.watts).putFloat(s.batteryPct)
                    .putFloat(s.ramUsedPct).putFloat(s.cpuMHz).putInt(s.thermalStatus);
            file.seek(HEADER + (long) slot * RECORD);
            file.write(b.array());
            writeHeader();
        } catch (Exception e) {
            Log.w("ThorHalo", "history write failed", e);
        }
    }

    /** Oldest first. */
    synchronized List<Health.Sample> since(long from, long to) {
        List<Health.Sample> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Health.Sample s = slots[(next - count + i + CAPACITY) % CAPACITY];
            if (s != null && s.time >= from && s.time <= to) out.add(copy(s));
        }
        return out;
    }

    private static Health.Sample copy(Health.Sample a) {
        Health.Sample s = new Health.Sample();
        s.time = a.time;
        s.batteryTempC = a.batteryTempC;
        s.watts = a.watts;
        s.batteryPct = a.batteryPct;
        s.ramUsedPct = a.ramUsedPct;
        s.cpuMHz = a.cpuMHz;
        s.thermalStatus = a.thermalStatus;
        return s;
    }
}
