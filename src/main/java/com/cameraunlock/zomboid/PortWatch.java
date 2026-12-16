package com.cameraunlock.zomboid;

/**
 * Tells when head tracking is wanted and its port has stayed unopened, once for each time it is
 * lost, so the player reads on the screen what core says only in the log. Core tries a port
 * another program holds again twice a second, so one let go as the save loads is never said.
 * Logic thread.
 */
final class PortWatch {
    static final long UNHEARD_NANOS = 3_000_000_000L;

    private boolean waiting, told;
    private long since;

    /** Whether to say now that the port is not open. */
    boolean unheard(boolean wanted, boolean listening, long now) {
        if (listening) {
            waiting = told = false;
            return false;
        }
        if (!wanted) {
            waiting = false;
            return false;
        }
        if (told) {
            return false;
        }
        if (!waiting) {
            waiting = true;
            since = now;
        }
        told = now - since >= UNHEARD_NANOS;
        return told;
    }
}
