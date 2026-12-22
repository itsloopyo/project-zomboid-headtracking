package com.cameraunlock.zomboid;

import java.util.concurrent.ExecutorService;

/** Tests of which threads run first, and when. */
final class FrameThreadsTests {
    private FrameThreadsTests() {}

    static void run() {
        Checks.run("theFrameThreadsRunFirstOnlyWhileASaveIsPlayed", FrameThreadsTests::theFrameThreadsRunFirstOnlyWhileASaveIsPlayed);
        Checks.run("aLimitedLogicThreadSleepsOnlyWhileTheNextFrameIsWellOff", FrameThreadsTests::aLimitedLogicThreadSleepsOnlyWhileTheNextFrameIsWellOff);
        Checks.run("aBuildThreadKeepsUpWithTheThreadThatWaitsForIt", FrameThreadsTests::aBuildThreadKeepsUpWithTheThreadThatWaitsForIt);
    }

    private static void aLimitedLogicThreadSleepsOnlyWhileTheNextFrameIsWellOff() {
        Checks.check(FrameThreads.sleeps(6_000_000L, 60), "6 ms into a frame of 16.7 there is time to sleep");
        Checks.check(!FrameThreads.sleeps(13_000_000L, 60), "13 ms into it there is not: a sleep can run over");
        Checks.check(!FrameThreads.sleeps(20_000_000L, 60), "nor once the next is late");
        Checks.check(!FrameThreads.sleeps(500_000L, 244), "nor ever at 244 a second");
    }

    private static int afterATurn() {
        FrameThreads.renderTurnOver();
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
