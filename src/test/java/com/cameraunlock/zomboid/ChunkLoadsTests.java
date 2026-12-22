package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

/** Tests of how many chunks the game takes into its map in a frame: see ChunkLoads. */
final class ChunkLoadsTests {
    private ChunkLoadsTests() {}

    static void run() {
        Checks.run("aRowThatArrivesTogetherIsTakenOneAFrame", ChunkLoadsTests::aRowThatArrivesTogetherIsTakenOneAFrame);
        Checks.run("eachRowWaitingAddsOneAFrame", ChunkLoadsTests::eachRowWaitingAddsOneAFrame);
        Checks.run("noCountTakesMoreThanTheGameNorStopsShort", ChunkLoadsTests::noCountTakesMoreThanTheGameNorStopsShort);
        Checks.run("noDriveTakesMoreInAFrameThanTheGameWould", ChunkLoadsTests::noDriveTakesMoreInAFrameThanTheGameWould);
    }

    /** What IsoChunkMap.updateInternal works out from the count it reads. */
    private static int taken(int told, int row) {
        return told == 0 ? 0 : 1 + told * 3 / row;
    }

    private static void aRowThatArrivesTogetherIsTakenOneAFrame() {
        for (int row : new int[] {5, 13, 19, 31}) {
            for (int waiting = row; waiting > 0; waiting--) {
                check(taken(ChunkLoads.told(waiting, row), row) == 1, waiting + " waiting in a map " + row + " across: one is taken");
            }
            check(taken(ChunkLoads.told(0, row), row) == 0, "none waiting, none is taken");
        }
    }

    private static void eachRowWaitingAddsOneAFrame() {
        for (int row : new int[] {5, 13, 19, 31}) {
            for (int waiting = row + 1; waiting <= 4 * row; waiting++) {
                int rows = (waiting + row - 1) / row;
                check(taken(ChunkLoads.told(waiting, row), row) == rows, waiting + " waiting in a map " + row + " across: " + rows + " are taken");
            }
        }
    }

    private static void noCountTakesMoreThanTheGameNorStopsShort() {
        for (int row = 5; row <= 31; row++) {
            for (int waiting = 1, before = 0; waiting <= row * row; waiting++) {
                int now = taken(ChunkLoads.told(waiting, row), row);
                check(now >= 1 && now <= taken(waiting, row) && now >= before && now <= before + 2,
                        waiting + " waiting in a map " + row + " across: " + now + " taken, after " + before + " for one fewer");
                before = now;
            }
        }
    }

    /** The most taken in a frame, by the game's own count or by ChunkLoads', with so many chunks arriving every so many frames. */
    private static int mostTaken(int arriving, int every, boolean evenly) {
        int waiting = 0, most = 0;
        for (int frame = 0; frame < 6000; frame++) {
            if (frame % every == 0) {
                waiting += arriving;
            }
            int now = Math.min(waiting, taken(evenly ? ChunkLoads.told(waiting, 19) : waiting, 19));
            most = Math.max(most, now);
            waiting -= now;
        }
        return most;
    }

    /** At 120 km/h a row of 8 tiles arrives every 14 frames at 60 frames a second, every 7 at 30 and every 4 at 17. Slantwise a row and a column can come together. */
    private static void noDriveTakesMoreInAFrameThanTheGameWould() {
        for (int every = 4; every <= 60; every++) {
            for (int arriving : new int[] {19, 37}) {
                int evenly = mostTaken(arriving, every, true), game = mostTaken(arriving, every, false);
                check(evenly <= game, arriving + " chunks every " + every + " frames: " + evenly + " taken at most, where the game takes " + game);
            }
        }
        check(mostTaken(19, 14, true) == 2 && mostTaken(19, 19, true) == 1, "120 km/h at 60 frames a second takes two at most, and 90 takes one");
    }
}
