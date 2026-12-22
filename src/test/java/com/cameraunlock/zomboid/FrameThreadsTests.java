package com.cameraunlock.zomboid;

import java.util.concurrent.ExecutorService;

/** Tests of which threads run first, and when. */
final class FrameThreadsTests {
    private FrameThreadsTests() {}

    static void run() {
        Checks.run("theFrameThreadsRunFirstOnlyWhileASaveIsPlayed", FrameThreadsTests::theFrameThreadsRunFirstOnlyWhileASaveIsPlayed);
        Checks.run("theNextFrameIsDueSoonerByWhatTheLastWasLate", FrameThreadsTests::theNextFrameIsDueSoonerByWhatTheLastWasLate);
        Checks.run("aBuildThreadKeepsUpWithTheThreadThatWaitsForIt", FrameThreadsTests::aBuildThreadKeepsUpWithTheThreadThatWaitsForIt);
    }

    private static void theNextFrameIsDueSoonerByWhatTheLastWasLate() {
        long period = 16_000_000L;
        Checks.check(FrameThreads.dueAfter(100_000_000L, 100_000_000L, period) == 116_000_000L, "one on time has the next a period on");
        Checks.check(FrameThreads.dueAfter(100_000_000L, 108_000_000L, period) == 116_000_000L, "one 8 ms late has the next when it would have been");
        Checks.check(FrameThreads.dueAfter(100_000_000L, 150_000_000L, period) == 164_000_000L, "and one some periods late the next of those to come");
        Checks.check(FrameThreads.dueAfter(100_000_000L, 90_000_000L, period) == 106_000_000L, "one sooner than looked for sets the time again");
    }

    private static int afterATurn() {
        FrameThreads.prioritise();
        return Thread.currentThread().getPriority();
    }

    private static void theFrameThreadsRunFirstOnlyWhileASaveIsPlayed() {
        try {
            Checks.check(afterATurn() == Thread.NORM_PRIORITY, "in the menus a frame thread runs with the rest");
            FrameThreads.playing(true);
            Checks.check(afterATurn() == FrameThreads.FIRST, "in a save it runs first");
            Part.FRAME_THREADS_FIRST.set(false);
            Checks.check(afterATurn() == Thread.NORM_PRIORITY, "switched off in a save it runs with the rest again");
            Part.FRAME_THREADS_FIRST.set(true);
            Checks.check(afterATurn() == FrameThreads.FIRST, "and switched on again, first");
            Part.FRAME_THREADS_KEEP_CORES.set(false);
            Checks.check(afterATurn() == Thread.NORM_PRIORITY, "with the yields back it runs with the rest, whom it would let in no more");
            Part.FRAME_THREADS_KEEP_CORES.set(true);
            FrameThreads.playing(false);
            Checks.check(afterATurn() == Thread.NORM_PRIORITY, "back in the menus it runs with the rest");
        } finally {
            Part.FRAME_THREADS_KEEP_CORES.set(true);
            Part.FRAME_THREADS_FIRST.set(true);
            FrameThreads.playing(false);
            FrameThreads.prioritise();
        }
    }

    private static void aBuildThreadKeepsUpWithTheThreadThatWaitsForIt() {
        ExecutorService pool = BuildThreads.one("a build thread under test");
        int[] ran = new int[2];
        try {
            FrameThreads.playing(true);
            BuildThreads.runAndWait(pool, () -> ran[0] = Thread.currentThread().getPriority());
            FrameThreads.playing(false);
            BuildThreads.runAndWait(pool, () -> ran[1] = Thread.currentThread().getPriority());
        } finally {
            FrameThreads.playing(false);
            pool.shutdown();
        }
        Checks.check(ran[0] == FrameThreads.FIRST && ran[1] == Thread.NORM_PRIORITY, "a build thread runs first in a save and not after it: " + ran[0] + ", " + ran[1]);
    }
}
