package com.cameraunlock.zomboid;

import java.nio.FloatBuffer;

/** The viewer's own body drawn between the game's frames: see PoseHistory. */
final class PoseHistoryTests {
    private static final Object WHO = new Object(), ARM = new Object(), BAT = new Object(), MODEL = new Object();

    private PoseHistoryTests() {}

    static void run() {
        Checks.run("aBodyAfterTheViewCrossesTheScreenEvenly", PoseHistoryTests::aBodyAfterTheViewCrossesTheScreenEvenly);
        Checks.run("aSwingThatStopsIsNotDrawnPastItsEnd", PoseHistoryTests::aSwingThatStopsIsNotDrawnPastItsEnd);
        Checks.run("everyPointGoesStraightBetweenItsPlaces", PoseHistoryTests::everyPointGoesStraightBetweenItsPlaces);
        Checks.run("aTurnPastHalfWayRoundGoesTheShortWay", PoseHistoryTests::aTurnPastHalfWayRoundGoesTheShortWay);
        Checks.run("oneFrameOrAnothersOrOneLongAgoIsDrawnAsItIs", PoseHistoryTests::oneFrameOrAnothersOrOneLongAgoIsDrawnAsItIs);
        Checks.run("aPauseBetweenTwoFramesTakesTheLater", PoseHistoryTests::aPauseBetweenTwoFramesTakesTheLater);
        Checks.run("whatIsPutInTheHandIsDrawnWhereItsFrameHasIt", PoseHistoryTests::whatIsPutInTheHandIsDrawnWhereItsFrameHasIt);
        Checks.run("anInstanceHandedOutAgainIsAnotherPart", PoseHistoryTests::anInstanceHandedOutAgainIsAnotherPart);
        Checks.run("breathingAsksForNoPicture", PoseHistoryTests::breathingAsksForNoPicture);
        Checks.run("aBodyTurningAfterTheViewHasStoppedAsksForPictures", PoseHistoryTests::aBodyTurningAfterTheViewHasStoppedAsksForPictures);
        Checks.run("aBodyThatStandsStaysOnItsSpotAsTheViewTurns", PoseHistoryTests::aBodyThatStandsStaysOnItsSpotAsTheViewTurns);
        Checks.run("slowFramesHoldItBackNoFurther", PoseHistoryTests::slowFramesHoldItBackNoFurther);
        Checks.run("quickFramesAfterSlowOnesHoldItAtTheOldestKept", PoseHistoryTests::quickFramesAfterSlowOnesHoldItAtTheOldestKept);
        Checks.run("theBodyKeepsToItsFrameWhileTheHeadHasTheView", PoseHistoryTests::theBodyKeepsToItsFrameWhileTheHeadHasTheView);
    }

    private static float[] turned(double angle, float along) {
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        return new float[] {c, -s, 0f, along, s, c, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f};
    }

    private static void frame(PoseHistory history, Object who, double at, double angle) {
        PoseHistory.Stood stood = history.frame(who, at);
        stood.angle = (float) angle;
        stood.yaw = (float) angle;
        history.part(ARM, MODEL, turned(angle, 0f));
    }

    /**
     * A view turned at 150 degrees a second with the body after it at the 170 the game holds it to, its frames shown on a
     * screen of 120 pictures a second: one, two or three pictures each, as they come. Drawn as each frame has it, the body
     * stood still in two pictures of three.
     */
    private static void aBodyAfterTheViewCrossesTheScreenEvenly() {
        PoseHistory history = new PoseHistory();
        SmoothMotion motion = new SmoothMotion();
        SmoothMotion.Place place = new SmoothMotion.Place();
        int[] pictures = {2, 2, 1, 3, 2, 2, 2, 1, 2, 3, 2};
        double at = 0, screen = 1 / 120.0, step = 1 / 60.0, last = 0, longest = 0, least = 1, shown = 0;
        for (int i = 0; i < 80; i++) {
            at += step;
            motion.note(0, 0, 0, 0, step, step, false, place);
            frame(history, WHO, place.at, Math.toRadians(150) * at);
            for (int picture = 0; picture < pictures[i % pictures.length]; picture++) {
                shown += screen;
                history.stand(motion.lead(place, Math.round(shown * 1e9)));
                double went = history.angle() - last;
                last = history.angle();
                if (i > 40) {
                    longest = Math.max(longest, went);
                    least = Math.min(least, went);
                }
            }
        }
        double even = Math.toRadians(150) * screen;
        Checks.check(least > even * 0.4 && longest < even * 1.7, "its steps are from " + least / even + " to " + longest / even + " of an even one");
    }

    private static void aSwingThatStopsIsNotDrawnPastItsEnd() {
        PoseHistory history = new PoseHistory();
        double before = -1;
        for (int i = 0; i < 12; i++) {
            frame(history, WHO, i / 60.0, Math.min(i, 6) * 0.3);
            for (double lead = 0; lead < 0.03; lead += 0.004) {
                history.stand(lead);
                Checks.check(history.angle() <= 1.8f + 1e-6f, "never past where it stops: " + history.angle());
                Checks.check(lead == 0 || history.angle() >= before - 1e-6f, "nor back on itself");
                before = history.angle();
            }
        }
        Checks.check(Math.abs(before - 1.8) < 1e-5, "and it gets there: " + before);
    }

    /** Mixed as turns and places apart, a joint's two bones would part company between frames. */
    private static void everyPointGoesStraightBetweenItsPlaces() {
        PoseHistory history = new PoseHistory();
        frame(history, WHO, 1, 0);
        history.part(BAT, MODEL, FloatBuffer.wrap(turned(0.2, 1f)));
        frame(history, WHO, 1.02, 0);
        history.part(BAT, MODEL, FloatBuffer.wrap(turned(0.5, 3f)));
        Checks.check(history.stand(0.005), "it stands between the two");
        float[] out = new float[20], before = turned(0.2, 1f), after = turned(0.5, 3f);
        Checks.check(history.part(BAT, MODEL, out, 16), "with the part's bones");
        for (int i = 0; i < 16; i++) {
            Checks.check(Math.abs(out[i] - (before[i] * 0.75f + after[i] * 0.25f)) < 1e-5f, "a quarter of the way: " + i + " is " + out[i]);
        }
        Checks.check(history.lastFrames(BAT, MODEL, before) && java.util.Arrays.equals(before, after), "and the frame's own are kept to be put back");
    }

    private static void aTurnPastHalfWayRoundGoesTheShortWay() {
        PoseHistory history = new PoseHistory();
        frame(history, WHO, 1, 3.1);
        frame(history, WHO, 1.02, -3.1);
        history.stand(0.01);
        Checks.check(Math.abs(Math.IEEEremainder(history.angle() - Math.PI, 2 * Math.PI)) < 1e-3, "through half way round, not through nought: " + history.angle());
    }

    private static void oneFrameOrAnothersOrOneLongAgoIsDrawnAsItIs() {
        PoseHistory history = new PoseHistory();
        Checks.check(!history.stand(0.01) && !history.stirs(), "nothing is known yet");
        frame(history, WHO, 1, 0);
        Checks.check(!history.stand(0.01), "one frame has none before it");
        frame(history, WHO, 1.02, 1);
        Checks.check(history.stand(0.01) && history.stirs(), "two do");
        frame(history, new Object(), 1.04, 2);
        Checks.check(!history.stand(0.01) && history.angle() == 2f, "another's body is not mixed with it");
        frame(history, WHO, 1.06, 1);
        frame(history, WHO, 1.06 + PoseHistory.APART_MOST + 0.01, 0);
        Checks.check(!history.stand(0) && history.angle() == 0f, "nor a frame long ago");
        frame(history, WHO, 0.5, 1);
        Checks.check(!history.stand(0) && history.angle() == 1f, "nor one of a later time");
    }

    private static void aPauseBetweenTwoFramesTakesTheLater() {
        PoseHistory history = new PoseHistory();
        frame(history, WHO, 1, 0);
        frame(history, WHO, 1.02, 0.4);
        frame(history, WHO, 1.02, 0.6);
        history.stand(0.01);
        Checks.check(Math.abs(history.angle() - 0.3f) < 1e-5f, "between the first and the last of them: " + history.angle());
        history.stand(0.02);
        Checks.check(Math.abs(history.angle() - 0.6f) < 1e-5f, "and to the last: " + history.angle());
    }

    private static void whatIsPutInTheHandIsDrawnWhereItsFrameHasIt() {
        PoseHistory history = new PoseHistory();
        frame(history, WHO, 1, 0);
        frame(history, WHO, 1.02, 0.1);
        history.part(BAT, MODEL, turned(0.7, 2f));
        history.stand(0.01);
        float[] out = new float[16];
        Checks.check(history.part(BAT, MODEL, out, 16) && java.util.Arrays.equals(out, turned(0.7, 2f)), "new in the hand, it has no place to come from");
        Checks.check(!history.part(new Object(), MODEL, out, 16), "and what is in neither frame has none");
        Checks.check(!history.part(ARM, MODEL, new float[32], 32), "nor has a part of another shape");
    }

    private static void anInstanceHandedOutAgainIsAnotherPart() {
        PoseHistory history = new PoseHistory();
        frame(history, WHO, 1, 0);
        history.part(BAT, MODEL, turned(0, 1f));
        frame(history, WHO, 1.02, 0);
        Object other = new Object();
        history.part(BAT, other, turned(0, 5f));
        history.stand(0.01);
        float[] out = new float[16];
        Checks.check(history.part(BAT, other, out, 16) && out[3] == 5f, "it does not slide over from what the game had it be before: " + out[3]);
        Checks.check(!history.part(BAT, MODEL, out, 16), "and that is gone");
    }

    private static void breathingAsksForNoPicture() {
        for (double step : new double[] {1 / 144.0, 1 / 60.0, 1 / 25.0}) {
            PoseHistory history = new PoseHistory();
            frame(history, WHO, 1, 0);
            frame(history, WHO, 1 + step, 0.06 * step);
            Checks.check(!history.stirs(), "a body that only breathes is drawn as often as the game does, with a frame of " + step);
            history.part(BAT, MODEL, turned(0, 1f));
            frame(history, WHO, 1 + 2 * step, 0.12 * step);
            history.part(BAT, MODEL, turned(0, 1f + (float) step));
            Checks.check(!history.stirs(), "however far its bones are from its middle");
            frame(history, WHO, 1 + 3 * step, 1.2 * step);
            Checks.check(history.stirs(), "and one that swings, between the frames too");
        }
    }

    /** Bones and all it stands as it did, and only the way it faces changes. */
    private static void aBodyTurningAfterTheViewHasStoppedAsksForPictures() {
        PoseHistory history = new PoseHistory();
        for (int i = 0; i < 2; i++) {
            PoseHistory.Stood stood = history.frame(WHO, 1 + i / 60.0);
            stood.yaw = 2f;
            stood.angle = 1f + i * 0.04f;
            history.part(ARM, MODEL, turned(0, 0f));
        }
        Checks.check(history.stirs(), "it turns on the screen");
        PoseHistory.Stood stood = history.frame(WHO, 1 + 2 / 60.0);
        stood.yaw = 2f;
        stood.angle = 1.04f;
        history.part(ARM, MODEL, turned(0, 0f));
        Checks.check(!history.stirs(), "until it has turned all the way");
        stood = history.frame(WHO, 1 + 3 / 60.0);
        stood.yaw = 2f;
        stood.angle = 1.04f;
        stood.up = -0.02;
        Checks.check(history.stirs(), "and goes on it as it crouches");
    }

    /** The view turns about an eye that swings round the head, and the body stands in the world as it did. */
    private static void aBodyThatStandsStaysOnItsSpotAsTheViewTurns() {
        PoseHistory history = new PoseHistory();
        double[] eyeX = {10.2, 10.1}, eyeY = {20.0, 20.18}, eyeUp = {1.6, 1.58};
        float[] yaws = {0.4f, 0.7f};
        for (int i = 0; i < 2; i++) {
            PoseHistory.Stood stood = history.frame(WHO, 1 + i * 0.02);
            stood.x = 10 - eyeX[i];
            stood.y = 20 - eyeY[i];
            stood.up = -eyeUp[i];
            stood.angle = 0.3f;
            stood.yaw = yaws[i];
        }
        history.stand(0.005);
        ViewCamera.Pose shown = new ViewCamera.Pose(), wanted = new ViewCamera.Pose();
        ViewCamera.clean(shown, eyeX[1], eyeY[1], eyeUp[1], yaws[1], 0f);
        SmoothMotion.turn(shown, history.turnedFrom(yaws[1]));
        shown.eyeAt(10 - history.x(), 20 - history.y(), 0 - history.up());
        ViewCamera.clean(wanted, 10.175, 20.045, 1.595, 0.475f, 0f);
        Checks.check(Math.abs(shown.exactX() - wanted.exactX()) < 1e-5 && Math.abs(shown.exactY() - wanted.exactY()) < 1e-5 && Math.abs(shown.exactUp() - wanted.exactUp()) < 1e-5,
                "it is seen from where the eye was then: " + shown.exactX() + ", " + shown.exactY() + ", " + shown.exactUp());
        Checks.check(Math.abs(shown.forwardX - wanted.forwardX) < 1e-5 && Math.abs(shown.forwardY - wanted.forwardY) < 1e-5,
                "looking the way the eye did then: " + shown.forwardX + ", " + shown.forwardY);
        Checks.check(Math.abs(history.angle() - 0.3f) < 1e-6f, "and has not turned: " + history.angle());
    }

    private static void slowFramesHoldItBackNoFurther() {
        PoseHistory history = new PoseHistory();
        for (int i = 0; i < 30; i++) {
            frame(history, WHO, i * 0.1, i);
        }
        history.stand(0);
        Checks.check(Math.abs(history.angle() - 28.5f) < 1e-3f, "half a frame of a tenth of a second, and no more: " + history.angle());
        history.stand(0.05);
        Checks.check(Math.abs(history.angle() - 29f) < 1e-3f, "and it is where the game has it after that: " + history.angle());
    }

    private static void quickFramesAfterSlowOnesHoldItAtTheOldestKept() {
        PoseHistory history = new PoseHistory();
        double at = 0;
        for (int i = 0; i < 20; i++) {
            at += i < 17 ? 0.04 : 0.004;
            frame(history, WHO, at, i * 0.1);
        }
        history.stand(0);
        Checks.check(Math.abs(history.angle() - 1.7f) < 1e-5f, "a frame before it is further back than any kept, and it stands as the oldest has it: " + history.angle());
    }

    private static void theBodyKeepsToItsFrameWhileTheHeadHasTheView() {
        SmoothMotion.Look look = new SmoothMotion.Look();
        SmoothMotion.Place walking = new SmoothMotion.Place();
        walking.moves = true;
        Checks.check(SmoothMotion.bodyGoesBetween(false, look, walking), "on foot it goes between the frames");
        look.byHead = true;
        Checks.check(!SmoothMotion.bodyGoesBetween(false, look, walking), "knocked over, the view is the head's, and turns as the frames' heads do");
        look.byHead = false;
        Checks.check(!SmoothMotion.bodyGoesBetween(true, look, walking), "in a seat it goes with the vehicle");
        walking.moves = false;
        Checks.check(!SmoothMotion.bodyGoesBetween(false, look, walking), "and in a pause nothing goes on");
    }
}
