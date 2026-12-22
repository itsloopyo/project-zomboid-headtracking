package com.cameraunlock.zomboid;

import java.util.Random;

/** A picture is of the moment it comes up on the screen: see PicturePace. */
final class PicturePaceTests {
    private static final long BEAT = 8_333_333L;

    private PicturePaceTests() {}

    static void run() {
        Checks.run("everyBeatHasAPictureAtAnyFrameRate", PicturePaceTests::everyBeatHasAPictureAtAnyFrameRate);
        Checks.run("aPictureThatMissesABeatIsOfTheNext", PicturePaceTests::aPictureThatMissesABeatIsOfTheNext);
        Checks.run("aPictureALittleOverABeatDoesNotWaitForAGameThatIsFarOff", PicturePaceTests::aPictureALittleOverABeatDoesNotWaitForAGameThatIsFarOff);
        Checks.run("aPictureOverABeatLeavesTheGamesNextFrameItsPlace", PicturePaceTests::aPictureOverABeatLeavesTheGamesNextFrameItsPlace);
        Checks.run("picturesComeBackAfterASlowStretch", PicturePaceTests::picturesComeBackAfterASlowStretch);
        Checks.run("aSlowCardIsGivenOneAtATime", PicturePaceTests::aSlowCardIsGivenOneAtATime);
        Checks.run("timeNeverGoesBack", PicturePaceTests::timeNeverGoesBack);
        Checks.run("withoutSyncAPictureIsOfWhenItIsDone", PicturePaceTests::withoutSyncAPictureIsOfWhenItIsDone);
    }

    /** The game's frames come unevenly, at each of its rates, and ours are begun for the beats between them. */
    private static void everyBeatHasAPictureAtAnyFrameRate() {
        for (int rate : new int[] {24, 30, 45, 60, 75, 90, 110}) {
            PicturePace pace = drawing(4_000_000L);
            Random random = new Random(rate);
            long now = 1_000_000_000L, draws = 4_000_000L, before = 0;
            long frame = now;
            int uneven = 0, pictures = 0;
            long screenHas = 0;
            for (int i = 0; now < 11_000_000_000L; i++) {
                long due = i == 0 ? now : Math.max(now, pace.due(now, BEAT));
                if (frame <= due) {
                    now = Math.max(now, frame);
                    frame = 1_000_000_000L + (long) ((Math.floor((frame - 1_000_000_000L) * rate / 1e9 + 0.5) + 1) * 1e9 / rate) + (long) ((random.nextDouble() - 0.5) * 4_000_000);
                } else {
                    now = due;
                }
                long at = pace.comesUp(now, BEAT, true);
                if (i > 20) {
                    pictures++;
                    uneven += Math.abs(at - before - BEAT) > 600_000 ? 1 : 0;
                    Checks.check(at - now < 3 * BEAT, "and none is drawn far ahead of the screen, was " + (at - now) / 1e6 + " ms at " + rate);
                }
                before = at;
                now += draws;
                // The screen takes one a beat, and with two waiting for it the thread is held until it has taken one.
                screenHas = Math.max(screenHas + BEAT, now);
                now = Math.max(now, screenHas - 2 * BEAT);
            }
            Checks.check(uneven * 100 < pictures, "at " + rate + " a second each picture is a beat on from the last, but for " + uneven + " of " + pictures);
        }
    }

    private static PicturePace drawing(long draws) {
        PicturePace pace = new PicturePace();
        for (int i = 0; i < 100; i++) {
            pace.drew(draws);
        }
        return pace;
    }

    private static void aPictureThatMissesABeatIsOfTheNext() {
        PicturePace pace = drawing(4_000_000L);
        long now = 1_000_000_000L, first = 0;
        for (int i = 0; i < 100; i++, now += BEAT) {
            first = pace.comesUp(now, BEAT, true);
        }
        long late = pace.comesUp(now + BEAT - 1_000_000, BEAT, true);
        Checks.check(Math.abs(late - first - 2 * BEAT) < 100_000, "begun too late for one beat it is of the one after, was " + (late - first) / 1e6 + " ms on");
        long hitch = now + 400_000_000L;
        long after = pace.comesUp(hitch, BEAT, true);
        Checks.check(after > hitch && after < hitch + 2 * BEAT, "after a long stop the beat is taken up where the clock is");
    }

    /** What a thread that takes so long over every picture shows in a minute: pictures so many beats on from the last, by how many, and how long the game's frames were held up. */
    private record Shown(int[] beats, int pictures, int games, double heldMillis) {}

    private static Shown shown(long draws, double apartMillis, double unevenMillis) {
        PicturePace pace = drawing(draws);
        Random random = new Random(3);
        int[] beats = new int[6];
        int pictures = 0, games = 0;
        double held = 0;
        long now = 1_000_000_000L, before = 0, game = now;
        while (now < 61_000_000_000L) {
            long due = before == 0 ? now : Math.max(now, pace.due(now, BEAT));
            if (game <= due) {
                now = Math.max(now, game);
                held += (now - game) / 1e6;
                games++;
                pace.gameCame(now);
                game += (long) ((apartMillis + random.nextGaussian() * unevenMillis) * 1e6);
            } else {
                now = due;
            }
            long at = pace.comesUp(now, BEAT, true);
            if (before != 0) {
                beats[Math.min(5, (int) Math.round((at - before) / (double) BEAT))]++;
                pictures++;
            }
            before = at;
            now += draws;
        }
        return new Shown(beats, pictures, games, held);
    }

    /**
     * In a full street a picture takes 9 ms and the game's frames come 30 ms and more apart. Each was
     * begun two and a half beats on from the last, and came up two or three on by turns.
     */
    private static void aPictureALittleOverABeatDoesNotWaitForAGameThatIsFarOff() {
        for (double apart : new double[] {28, 33, 40, 50}) {
            Shown shown = shown(9_000_000L, apart, 3);
            Checks.check(shown.beats[1] * 100 > shown.pictures * 60, "with the game's frames " + apart + " ms apart most pictures are a beat on, was " + shown.beats[1] + " of " + shown.pictures);
            Checks.check((shown.beats[3] + shown.beats[4] + shown.beats[5]) * 100 < shown.pictures * 2, "and next to none is three or more on, was " + (shown.beats[3] + shown.beats[4] + shown.beats[5]) + " of " + shown.pictures);
            Checks.check(shown.heldMillis < shown.games * 2.5, "and the game's frames are held up for a quarter of a picture at most, was " + shown.heldMillis / shown.games + " ms a frame");
        }
        for (double apart : new double[] {25, 40}) {
            Shown shown = shown(12_000_000L, apart, 3);
            Checks.check((shown.beats[4] + shown.beats[5]) * 100 < shown.pictures, "at 12 ms a picture none is four beats on, was " + (shown.beats[4] + shown.beats[5]) + " of " + shown.pictures);
            Checks.check(shown.heldMillis < shown.games * 7, "and the game's frames are held up for about half a picture at most, was " + shown.heldMillis / shown.games + " ms a frame");
        }
    }

    private static void aPictureOverABeatLeavesTheGamesNextFrameItsPlace() {
        for (long draws : new long[] {9_000_000L, 10_000_000L, 12_000_000L}) {
            Shown shown = shown(draws, 16.667, 0.8);
            Checks.check(shown.beats[2] * 100 > shown.pictures * 95, "with the game at 60 and " + draws / 1e6 + " ms to a picture, every one is two beats on, was " + shown.beats[2] + " of " + shown.pictures);
            Checks.check(shown.heldMillis < shown.games * 0.5, "and none of ours holds the game's up, was " + shown.heldMillis / shown.games + " ms a frame");
        }
    }

    /** Drawn slowly for a while, a scene gets its pictures back once it is light: the game's frames alone say so. */
    private static void picturesComeBackAfterASlowStretch() {
        PicturePace pace = drawing(9_000_000L);
        long now = 1_000_000_000L, frame = 16_666_667L;
        long shown = pace.comesUp(now, BEAT, true);
        Checks.check(pace.due(now, BEAT) > now + frame, "over a beat to draw, none is due before the game's next frame");
        int frames = 0;
        while (pace.due(now, BEAT) > now + frame / 2 + 2_000_000 && frames < 60) {
            pace.gameDrew(4_000_000L);
            now += frame;
            shown = pace.comesUp(now, BEAT, true);
            frames++;
        }
        Checks.check(frames < 10, "they are back within a few of the game's frames, was " + frames);
        PicturePace steady = drawing(4_000_000L);
        steady.comesUp(now, BEAT, true);
        long due = steady.due(now, BEAT);
        steady.gameDrew(8_300_000L);
        Checks.check(steady.due(now, BEAT) == due, "a frame of the game's held up at the screen says nothing of how long ours take");
    }

    private static void aSlowCardIsGivenOneAtATime() {
        PicturePace pace = new PicturePace();
        for (int i = 0; i < 40; i++) {
            pace.cardTook(9_132_000L);
        }
        Checks.check(pace.cardKeepsUp(BEAT), "a card that reads as a little over a beat is waiting for the screen, as a 5080 does");
        for (int i = 0; i < 40; i++) {
            pace.cardTook(14_000_000L);
        }
        Checks.check(!pace.cardKeepsUp(BEAT), "14 ms a picture does not");
    }

    /** With sync asked for and not kept, or the screen's rate told wrong, time goes on evenly enough and never back. */
    private static void timeNeverGoesBack() {
        for (long apart : new long[] {2_500_000L, 4_166_667L, 6_944_444L, 8_333_333L, 11_000_000L, 16_666_667L, 40_000_000L}) {
            for (long beat : new long[] {4_166_667L, BEAT, 16_666_667L}) {
                PicturePace pace = drawing(2_000_000L);
                long now = 1_000_000_000L, before = 0;
                for (int i = 0; i < 2000; i++, now += apart) {
                    long at = pace.comesUp(now, beat, true);
                    Checks.check(at >= before, "a picture is never of a time before the last's, " + apart + " apart at a beat of " + beat);
                    Checks.check(i < 200 || at - now < 5 * beat, "nor ever further ahead, was " + (at - now) / 1e6 + " ms, " + apart + " apart at a beat of " + beat);
                    before = at;
                }
            }
        }
    }

    private static void withoutSyncAPictureIsOfWhenItIsDone() {
        PicturePace pace = new PicturePace();
        pace.comesUp(20, 10, false);
        Checks.check(pace.comesUp(50, 10, false) == 55, "it is on the screen as soon as it is drawn");
    }
}
