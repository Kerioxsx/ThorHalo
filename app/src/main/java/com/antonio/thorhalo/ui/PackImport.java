package com.antonio.thorhalo.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.SystemClock;
import com.antonio.thorhalo.theme.Kit;
import com.antonio.thorhalo.theme.PackMinecraft;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * Copies the few textures our skins draw out of the user's own Minecraft pack into private storage. File names come
 * only from our list, never from the zip, and every size is capped. Call off the main thread.
 */
final class PackImport {
    static final long MAX_ZIP = 400L << 20;
    static final int MAX_FILE = 4 << 20, MAX_TOTAL = 32 << 20;
    private static final int MAX_WIDTH = 1024, MAX_PIXELS = 12 << 20, KEEP_WIDTH = 200;
    private static final String ROOT = "assets/minecraft/textures/";

    /** What happened; {@code error} is null on success. */
    static final class Result {
        final int found;
        final List<String> missing;
        final String error;

        Result(int found, List<String> missing) {
            this.found = found;
            this.missing = missing;
            error = null;
        }

        Result(Exception e) {
            found = 0;
            missing = new ArrayList<>();
            error = e instanceof ZipException ? "That file is not a zip this app can open."
                    : e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
    }

    private PackImport() {}

    static synchronized Result run(Context c, Uri uri) throws IOException {
        File zip = new File(c.getCacheDir(), "pack.zip");
        try {
            // ZipFile needs a real file, and unlike a stream it never has to unpack what we skip.
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("That file could not be opened.");
                copy(in, zip, MAX_ZIP);
            } catch (SecurityException e) {
                throw new IOException("That file could not be opened.");
            }
            return run(c, zip);
        } finally {
            zip.delete();
        }
    }

    static synchronized Result run(Context c, File zip) throws IOException {
        File target = Kit.packFolder(c);
        File fresh = new File(target.getPath() + ".new"), old = new File(target.getPath() + ".old");
        delete(fresh);
        List<String> missing = new ArrayList<>();
        int found = 0;
        try (ZipFile z = new ZipFile(zip)) {
            Map<String, ZipEntry> entries = pick(z);
            long budget = MAX_TOTAL;
            for (String name : PackMinecraft.TEXTURES) {
                ZipEntry e = entries.get(name);
                byte[] data = e == null ? null : read(z, e, (int) Math.min(MAX_FILE, budget));
                if (data != null) budget -= data.length;
                Bitmap b = data == null ? null : decode(data);
                if (b == null) {
                    missing.add(name);
                    continue;
                }
                File out = new File(fresh, name + ".png");
                if (!out.getParentFile().isDirectory() && !out.getParentFile().mkdirs())
                    throw new IOException("Could not write to storage.");
                try (OutputStream o = new FileOutputStream(out)) {
                    if (!b.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new IOException("Could not write to storage.");
                }
                found++;
            }
            if (found == 0) throw new IOException("No Minecraft textures found. Choose a Java Edition texture pack "
                    + "zip, the kind with an assets/minecraft/textures folder inside.");
            // Swap only once everything is written, and put the old set back if that fails.
            delete(old);
            if (target.exists() && !target.renameTo(old)) throw new IOException("Could not replace the old textures.");
            if (!fresh.renameTo(target)) {
                old.renameTo(target);
                throw new IOException("Could not save the textures.");
            }
            delete(old);
        } finally {
            delete(fresh);
        }
        changed(c);
        return new Result(found, missing);
    }

    static synchronized void remove(Context c) {
        delete(Kit.packFolder(c));
        changed(c);
    }

    private static void changed(Context c) {
        PackMinecraft.reload();
        // Anything listening to the chosen look (the dashboard) hears about this too.
        c.getSharedPreferences("look", Context.MODE_PRIVATE).edit()
                .putLong("textures", SystemClock.elapsedRealtimeNanos()).apply();
    }

    /** The entry for each texture on our list, at any folder depth; the least nested one wins. */
    private static Map<String, ZipEntry> pick(ZipFile z) {
        Map<String, ZipEntry> found = new HashMap<>();
        for (Enumeration<? extends ZipEntry> all = z.entries(); all.hasMoreElements(); ) {
            ZipEntry e = all.nextElement();
            String path = e.getName().replace('\\', '/');
            int at = path.lastIndexOf(ROOT);
            if (e.isDirectory() || at < 0 || at > 0 && path.charAt(at - 1) != '/' || !path.endsWith(".png")) continue;
            String name = path.substring(at + ROOT.length(), path.length() - 4);
            if (!PackMinecraft.TEXTURES.contains(name)) continue;
            ZipEntry other = found.get(name);
            if (other == null || path.length() < other.getName().length()) found.put(name, e);
        }
        return found;
    }

    /** The entry's bytes, or null when it is damaged or unpacks to more than {@code limit}, whatever it claims. */
    private static byte[] read(ZipFile z, ZipEntry e, int limit) {
        if (e.getSize() > limit) return null;
        try (InputStream in = z.getInputStream(e)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) {
                if (out.size() + n > limit) return null;
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } catch (IOException | RuntimeException bad) {
            return null;
        }
    }

    /** The first frame of a sane PNG at a modest size, or null. */
    private static Bitmap decode(byte[] data) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (!"image/png".equals(o.outMimeType) || o.outWidth < 1 || o.outHeight < 1 || o.outWidth > MAX_WIDTH
                || (long) o.outWidth * o.outHeight > MAX_PIXELS) return null;
        o.inJustDecodeBounds = false;
        o.inScaled = false;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) return null;
        b = PackMinecraft.firstFrame(b);
        // Buttons are 200 wide at normal resolution; everything else is far smaller.
        return b.getWidth() <= KEEP_WIDTH ? b : Bitmap.createScaledBitmap(b, KEEP_WIDTH,
                Math.max(1, b.getHeight() * KEEP_WIDTH / b.getWidth()), true);
    }

    private static void copy(InputStream in, File to, long limit) throws IOException {
        try (OutputStream out = new FileOutputStream(to)) {
            byte[] buffer = new byte[65536];
            long total = 0;
            for (int n; (n = in.read(buffer)) > 0; ) {
                if ((total += n) > limit) throw new IOException("That pack is too large.");
                out.write(buffer, 0, n);
            }
        }
    }

    private static void delete(File f) {
        File[] inside = f.listFiles();
        if (inside != null) for (File x : inside) delete(x);
        f.delete();
    }
}
