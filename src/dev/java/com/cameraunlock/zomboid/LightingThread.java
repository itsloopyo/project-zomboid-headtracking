package com.cameraunlock.zomboid;

/**
 * Dev only: the game brings a square's light and sight up to date from its lighting engine each
 * time either is read (LightingJNI.JNILighting.update), through one scratch array it keeps for
 * every square, so the mod reads them on the logic thread alone (FigureLights), or on one of its
 * build threads holding the builds' lock, which the logic thread then holds for its own reads
 * while builds are being made (BuildThreads.SHARED, BuildThreads.handing). A read made from any
 * other thread, or without the lock while it is wanted, with the mod's code under it throws here,
 * where it is made, and not frames later where the two threads meet in the game's own code.
 *
 * Whether the lock is held is asked at one read in so many: asked at each of the tens of thousands
 * a frame, it took 2 ms of a frame in a full street, which only a development build paid.
 */
public final class LightingThread {
    private LightingThread() {}

    private static final String MOD = "com.cameraunlock.zomboid.", SELF = LightingThread.class.getName();
    private static final StackWalker WALKER = StackWalker.getInstance();
    /** The game's logic thread, taken the first time it reads a square's light. */
    private static volatile Thread logic;
    private static volatile boolean gameSaid;
    private static final int LOCK_ASKED_EVERY = 64;
    /** Counted by several threads without a lock: one lost now and then is no matter. */
    private static int reads;

    /** At the start of every update of a square's light. */
    public static void update() {
        Thread now = Thread.currentThread();
        boolean lockAsked = ++reads % LOCK_ASKED_EVERY == 0;
        if (now == logic && lockAsked && BuildThreads.handing() && !Thread.holdsLock(BuildThreads.SHARED)
                && WALKER.walk(frames -> frames.anyMatch(frame -> frame.getClassName().startsWith(MOD) && !frame.getClassName().equals(SELF)))) {
            throw new IllegalStateException("the game's light of a square is read on the logic thread outside the builds' lock while builds are being made, by the mod");
        }
        if (now == logic || BuildThreads.here() && (!lockAsked || Thread.holdsLock(BuildThreads.SHARED))) {
            return;
        }
        if (logic == null && "MainThread".equals(now.getName())) {
            logic = now;
            Log.info("lighting thread check: the logic thread is " + now.getName());
            return;
        }
        if (WALKER.walk(frames -> frames.anyMatch(frame -> frame.getClassName().startsWith(MOD) && !frame.getClassName().equals(SELF)))) {
            throw new IllegalStateException("the game's light of a square is read on " + now.getName() + ", off the logic thread and outside the builds' lock, by the mod");
        }
        if (!gameSaid) {
            gameSaid = true;
            Log.info("lighting thread check: the game itself reads a square's light on " + now.getName());
        }
    }
}
