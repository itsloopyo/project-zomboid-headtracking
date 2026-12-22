package com.cameraunlock.zomboid;

/** Drawing everyone on foot from where they are as the picture comes up: see Walkers. */
final class WalkersTests {
    private static final double FRAME = 1 / 30.0, SPEED = 1.5;
    private static final float X = 12594.25f, Y = 1321f;
    /** What a place that far out on the map is rounded to, and some over. */
    private static final double CLOSE = 3e-3;

    private WalkersTests() {}

    static void run() {
        Checks.run("aZombieWalkingIsDrawnMovingEvenly", WalkersTests::aZombieWalkingIsDrawnMovingEvenly);
        Checks.run("oneMovedEverySecondFrameIsDrawnMovingEvenly", WalkersTests::oneMovedEverySecondFrameIsDrawnMovingEvenly);
        Checks.run("oneThatStopsIsDrawnWhereTheGameHasIt", WalkersTests::oneThatStopsIsDrawnWhereTheGameHasIt);
        Checks.run("onePushedToAndFroIsNotThrownAbout", WalkersTests::onePushedToAndFroIsNotThrownAbout);
        Checks.run("onePutElsewhereIsDrawnThereAtOnce", WalkersTests::onePutElsewhereIsDrawnThereAtOnce);
        Checks.run("nobodyIsDrawnFurtherOffThanAWall", WalkersTests::nobodyIsDrawnFurtherOffThanAWall);
        Checks.run("oneTurningThroughNorthTurnsTheShortWay", WalkersTests::oneTurningThroughNorthTurnsTheShortWay);
        Checks.run("someoneNotInAFrameIsForgotten", WalkersTests::someoneNotInAFrameIsForgotten);
    }

    private static void aZombieWalkingIsDrawnMovingEvenly() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        for (int i = 0; i < 6; i++) {
            walkers.frame(i * FRAME);
            walkers.note(who, (float) (X + i * FRAME * SPEED), Y, 0f, 1f);
            if (i < 2) {
                Checks.check(walkers.of(who) == null, "with nothing to go by it is drawn as it is: frame " + i);
                continue;
            }
            Checks.check(walkers.going(), "it goes on from its second step: frame " + i);
            for (double lead = -FRAME; lead <= FRAME; lead += FRAME / 4) {
                double off = walkers.of(who).x(lead) - (X + (i * FRAME + lead) * SPEED);
                Checks.check(Math.abs(off) < CLOSE, "frame " + i + ", " + lead + " s on: " + off + " tiles off");
                Checks.check(walkers.of(who).y(lead) == Y && walkers.of(who).angle(lead) == 1f, "and nowhere else");
            }
        }
    }

    /** The game steps those far off once in several frames, by as many frames' time. */
    private static void oneMovedEverySecondFrameIsDrawnMovingEvenly() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        for (int i = 0; i < 14; i++) {
            walkers.frame(i * FRAME);
            walkers.note(who, (float) (X + i / 2 * 2 * FRAME * SPEED), Y, 0f, 0f);
            if (i >= 6) {
                double off = walkers.of(who).x(FRAME / 2) - (X + (i + 0.5) * FRAME * SPEED);
                Checks.check(Math.abs(off) < CLOSE, "frame " + i + ": " + off + " tiles off");
            }
        }
    }

    private static void oneThatStopsIsDrawnWhereTheGameHasIt() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        for (int i = 0; i < 8; i++) {
            walkers.frame(i * FRAME);
            walkers.note(who, (float) (X + Math.min(i, 5) * FRAME * SPEED), Y, 0f, 0f);
        }
        Checks.check(walkers.of(who) == null && !walkers.going(), "still for a frame, it goes nowhere");
        walkers.frame(8 * FRAME);
        walkers.note(who, (float) (X + 6 * FRAME * SPEED), Y, 0f, 0f);
        Checks.check(walkers.of(who) == null, "and its first step after says nothing of the next");
    }

    private static void onePushedToAndFroIsNotThrownAbout() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        for (int i = 0; i < 9; i++) {
            walkers.frame(i * FRAME);
            walkers.note(who, X + (i & 1) * 0.1f, Y, 0f, 0f);
            Checks.check(walkers.of(who) == null, "frame " + i + ": it is drawn where it is");
        }
        float[] steps = {0.02f, 0.04f, 0.14f};
        for (int i = 0; i < steps.length; i++) {
            walkers.frame((9 + i) * FRAME);
            walkers.note(who, X + steps[i], Y, 0f, 0f);
        }
        double off = walkers.of(who).x(FRAME) - (X + 0.16);
        Checks.check(Math.abs(off) < CLOSE, "after a shove it goes on at the slower of its steps: " + off);
    }

    private static void onePutElsewhereIsDrawnThereAtOnce() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        for (int i = 0; i < 5; i++) {
            walkers.frame(i * FRAME);
            walkers.note(who, (float) (X + i * FRAME * SPEED), Y, 0f, 0f);
        }
        walkers.frame(5 * FRAME);
        walkers.note(who, X + 40f, Y - 12f, 1f, 2f);
        Checks.check(walkers.of(who) == null, "a zombie made into another stands where that one does");
    }

    private static void nobodyIsDrawnFurtherOffThanAWall() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        for (int i = 0; i < 4; i++) {
            walkers.frame(i * 0.1);
            walkers.note(who, X + i * 0.6f, Y + i * 0.6f, 0f, 0f);
        }
        double gone = Math.hypot(walkers.of(who).x(0.12) - (X + 1.8f), walkers.of(who).y(0.12) - (Y + 1.8f));
        Checks.check(Math.abs(gone - Walkers.MOST) < CLOSE, "a sprinter over a slow frame: " + gone);
    }

    private static void oneTurningThroughNorthTurnsTheShortWay() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        double[] angles = {3.10, 3.14, 3.18 - 2 * Math.PI, 3.22 - 2 * Math.PI};
        for (int i = 0; i < 4; i++) {
            walkers.frame(i * FRAME);
            walkers.note(who, X, Y, 0f, (float) angles[i]);
        }
        double off = walkers.of(who).angle(FRAME / 2) - (3.24 - 2 * Math.PI);
        Checks.check(Math.abs(off) < 1e-3 && walkers.of(who).x(FRAME) == X, "it is " + off + " off");
    }

    private static void someoneNotInAFrameIsForgotten() {
        Walkers walkers = new Walkers();
        Object who = new Object();
        for (int i = 0; i < 4; i++) {
            walkers.frame(i * FRAME);
            walkers.note(who, (float) (X + i * FRAME * SPEED), Y, 0f, 0f);
        }
        walkers.frame(4 * FRAME);
        Checks.check(walkers.of(who) == null && !walkers.going(), "nobody of the frame before is in this one");
        walkers.frame(5 * FRAME);
        walkers.note(who, (float) (X + 5 * FRAME * SPEED), Y, 0f, 0f);
        Checks.check(walkers.of(who) == null, "and one that comes back begins again");
    }
}
