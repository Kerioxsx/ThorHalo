package com.antonio.thorhalo.tune;

import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * Shizuku user service: runs in a separate process with the shell uid. A hand-written Binder, so no
 * AIDL file is needed. Shizuku creates it with the no-argument constructor. main() is the same
 * work as a one-shot program, for AYN's root service.
 */
public final class ShellService extends Binder {
    static final int RUN = IBinder.FIRST_CALL_TRANSACTION;
    static final int GAME_MODE = IBinder.FIRST_CALL_TRANSACTION + 1;
    static final int SET_BRIGHTNESS = IBinder.FIRST_CALL_TRANSACTION + 2;
    static final int GET_BRIGHTNESS = IBinder.FIRST_CALL_TRANSACTION + 3;
    /** Fixed code Shizuku sends to shut a user service down. */
    private static final int DESTROY = 16777115;

    public ShellService() { }

    @Override
    protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        if (code == DESTROY) { System.exit(0); return true; }
        if (code < RUN || code > GET_BRIGHTNESS) return super.onTransact(code, data, reply, flags);
        int exit;
        String out;
        try {
            if (code == RUN) {
                Process p = new ProcessBuilder(data.createStringArray()).redirectErrorStream(true).start();
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                Thread reader = new Thread(() -> {
                    try (InputStream in = p.getInputStream()) {
                        byte[] b = new byte[4096];
                        for (int n; (n = in.read(b)) > 0 && buf.size() < 65536; ) buf.write(b, 0, n);
                    } catch (IOException ignored) { }
                });
                reader.start();
                if (p.waitFor(15, TimeUnit.SECONDS)) {
                    reader.join(2000);
                    exit = p.exitValue();
                    out = buf.toString("UTF-8");
                } else {
                    p.destroyForcibly();
                    exit = -1;
                    out = "Timed out";
                }
            } else if (code == SET_BRIGHTNESS) {
                int display = data.readInt();
                setBrightness(display, data.readFloat());
                exit = 0;
                out = "";
            } else if (code == GET_BRIGHTNESS) {
                out = getBrightness(data.readInt());
                exit = 0;
            } else {
                String pkg = data.readString();
                out = gameMode(pkg, data.readInt());
                exit = 0;
            }
        } catch (Exception e) {
            exit = -1;
            out = String.valueOf(e.getCause() != null ? e.getCause() : e);
        }
        reply.writeInt(exit);
        reply.writeString(out);
        return true;
    }

    // The same three framework calls serve both routes: Shizuku's service above and main() below.

    private static Object system(String service, String stub) throws Exception {
        IBinder binder = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, service);
        return Class.forName(stub).getMethod("asInterface", IBinder.class).invoke(null, binder);
    }

    private static void setBrightness(int display, float value) throws Exception {
        Class.forName("android.hardware.display.IDisplayManager")
                .getMethod("setBrightness", int.class, float.class)
                .invoke(system("display", "android.hardware.display.IDisplayManager$Stub"), display, value);
    }

    private static String getBrightness(int display) throws Exception {
        return String.valueOf(Class.forName("android.hardware.display.IDisplayManager")
                .getMethod("getBrightness", int.class)
                .invoke(system("display", "android.hardware.display.IDisplayManager$Stub"), display));
    }

    private static String gameMode(String pkg, int userId) throws Exception {
        return String.valueOf(Class.forName("android.app.IGameManagerService")
                .getMethod("getGameMode", String.class, int.class)
                .invoke(system("game", "android.app.IGameManagerService$Stub"), pkg, userId));
    }

    static final String REPLY = "th-reply:";

    /** Entry point for app_process when AYN's service is the route. Prints one reply line. */
    public static void main(String[] args) {
        int exit = 0;
        String out = "";
        try {
            switch (args[0]) {
                case "set-brightness": setBrightness(Integer.parseInt(args[1]), Float.parseFloat(args[2])); break;
                case "get-brightness": out = getBrightness(Integer.parseInt(args[1])); break;
                case "game-mode": out = gameMode(args[1], Integer.parseInt(args[2])); break;
                default: throw new IllegalArgumentException(args[0]);
            }
        } catch (Exception e) {
            exit = 1;
            out = String.valueOf(e.getCause() != null ? e.getCause() : e);
        }
        System.out.println(REPLY + exit + ":" + out);
        System.exit(exit);
    }
}
