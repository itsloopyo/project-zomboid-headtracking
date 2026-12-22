package com.cameraunlock.zomboid;

import zombie.GameWindow;
import zombie.core.PerformanceSettings;
import zombie.core.opengl.RenderThread;
import zombie.gameStates.IngameState;

/**
 * Keeps the two threads a picture waits for on their cores while a save is played.
 *
 * Each goes round a loop that ends in Thread.yield. With a core idle that returns at once. With every
 * core busy, Windows gives the core to another program's thread for a whole slice of its time, which
 * is longer than a frame, in the middle of the frame. The yield stays in the menus and while a save
 * loads, as the game has it.
 *
 * With a frame rate limit the logic thread goes round its loop doing nothing until the next frame is
 * due, and there it must let the others in: it sleeps while that is well off, and yields after.
 */
public final class FrameThreads {
    /** Above normal to Windows, and no more than that: 9 and 10 would come before the sound. */
    static final int FIRST = 7;
    /** A sleep asked to be half a millisecond is up to about two, and now and then five, on Windows. */
    private static final int SLEEP_NANOS = 500_000;
    private static final long SLEPT_BEFORE = 4_000_000L;

    private static volatile boolean playing;
    /** Logic thread: when the next frame is due at the limit there is, and whether one began in this turn of the loop. */
    private static long due;
    private static boolean ran;

    private FrameThreads() {
    }

    /** Called as GameWindow.frameStep starts: this turn of the logic thread's loop does a frame. */
    public static void frameBegins() {
        due = dueAfter(due, System.nanoTime(), 1_000_000_000L / PerformanceSettings.getLockFPS());
        ran = true;
    }

    /** Called in place of the yield that ends each turn of MainThread.mainLoop. */
    public static void logicTurnOver() {
        IngameState save = IngameState.instance;
        playing(save != null && GameWindow.states.current == save);
        prioritise();
        boolean worked = ran;
        ran = false;
        if (!keepsCores()) {
            Thread.yield();
        } else if (!worked) {
            if (due - System.nanoTime() > SLEPT_BEFORE) {
                try {
                    Thread.sleep(0, SLEEP_NANOS);
                } catch (InterruptedException asked) {
                    Thread.currentThread().interrupt();
                }
            } else {
                Thread.yield();
            }
        }
    }

    /** When the frame after one begun now is due. The game carries over what a frame was late by, so that the next comes that much sooner. */
    static long dueAfter(long due, long now, long period) {
        return now < due ? now + period : now + period - (now - due) % period;
    }

    /** Called in place of the yield that ends each turn of RenderThread.renderLoop, which waits inside its turn for something to draw, but as a save is left goes round without waiting. */
    public static void renderTurnOver() {
        prioritise();
        if (!keepsCores() || !RenderThread.isWaitForRenderState()) {
            Thread.yield();
        }
    }

    /** Logic thread: whether a save is being played, rather than loaded or left. */
    static void playing(boolean now) {
        playing = now;
    }

    private static boolean keepsCores() {
        return playing && Part.FRAME_THREADS_KEEP_CORES.on();
    }

    /**
     * Gives the thread that calls it the priority a thread a picture waits for has now: the two loops'
     * once a turn, and a build thread's as it starts on what the logic thread will wait for. A thread
     * started by either is born with its priority, so every other thread of the mod's sets its own. The
     * game's pools of workers do not: one first made in play keeps this priority.
     */
    static void prioritise() {
        int wanted = keepsCores() && Part.FRAME_THREADS_FIRST.on() ? FIRST : Thread.NORM_PRIORITY;
        Thread thread = Thread.currentThread();
        if (thread.getPriority() != wanted) {
            thread.setPriority(wanted);
        }
    }
}
