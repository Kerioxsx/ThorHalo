package com.antonio.thorhalo.tune;

/** Everything the engine needs from the device. Faked in host tests. */
interface Device {
    final class Result {
        final int exit; final String out;
        Result(int exit, String out) { this.exit = exit; this.out = out == null ? "" : out; }
    }
    /** Runs argv as the shell user. Never goes through a shell interpreter. */
    Result run(String... argv) throws Exception;
    /** GameManager mode: 0 unsupported, 1 standard, 2 performance, 3 battery. */
    int gameMode(String pkg) throws Exception;
    int sdk();
    boolean isAyn();
    boolean supportsRefresh(int hz);
    /** null if the package is not installed or not visible. */
    Boolean isGame(String pkg);
    /** Why this package must not be stopped or restricted, or null if it may be. */
    String protectedReason(String pkg);
}
