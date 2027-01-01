package com.antonio.thorhalo.hud;

import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Future;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The root command service built into AYN's firmware ("PServerBinder"). Transaction 0 takes
 * {command, "1" to wait} and answers with the bytes of stdout. Used only through {@link Shell},
 * after the user has allowed it. Callers pass argv; every argument is quoted here.
 */
final class PServer {
    private static final String MARK = "#th-exit=";
    /** Bounded, so a service that stops answering cannot pile up threads. */
    private static final ThreadPoolExecutor CALLS = new ThreadPoolExecutor(0, 6, 30, TimeUnit.SECONDS,
            new SynchronousQueue<>(), r -> {
        Thread t = new Thread(r, "halo-pserver");
        t.setDaemon(true);
        return t;
    });

    static IBinder binder() {
        try {
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager")
                    .getMethod("getService", String.class).invoke(null, "PServerBinder");
            return b != null && b.isBinderAlive() ? b : null;
        } catch (Throwable t) {
            return null;
        }
    }

    static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    /** Blocks for at most a little over {@code seconds}. Never call on the main thread. */
    static Shell.Result exec(int seconds, boolean errors, String... argv) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper())
            throw new IllegalStateException("Commands must not run on the main thread");
        IBinder service = binder();
        if (service == null) throw new Exception("AYN's service is not available");
        StringBuilder command = new StringBuilder("timeout -s 9 ").append(seconds);
        for (String a : argv) command.append(' ').append(quote(a));
        command.append(errors ? " 2>&1" : " 2>/dev/null").append("; printf '\\n").append(MARK).append("%d' $?");
        Future<String> call = CALLS.submit(() -> {
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                data.writeStringArray(new String[]{command.toString(), "1"});
                service.transact(0, data, reply, 0);
                byte[] bytes = reply.createByteArray();
                return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
            } finally {
                data.recycle();
                reply.recycle();
            }
        });
        String out;
        try {
            out = call.get(seconds + 2, TimeUnit.SECONDS);
        } finally {
            call.cancel(true);
        }
        int at = out.lastIndexOf(MARK);
        if (at < 0) throw new Exception("AYN's service gave no usable answer");
        int exit = Integer.parseInt(out.substring(at + MARK.length()).trim());
        return new Shell.Result(exit, out.substring(0, at > 0 && out.charAt(at - 1) == '\n' ? at - 1 : at));
    }
}
