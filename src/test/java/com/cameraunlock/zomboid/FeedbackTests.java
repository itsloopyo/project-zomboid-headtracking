package com.cameraunlock.zomboid;

/** Tests of what players asked for after 0.8.0. */
final class FeedbackTests {
    private FeedbackTests() {}

    static void run() {
        Checks.run("dialsGlowByDayWithTheEngineRunning", FeedbackTests::dialsGlowByDayWithTheEngineRunning);
        Checks.run("theHeadGivesUpOnALookBehindIt", FeedbackTests::theHeadGivesUpOnALookBehindIt);
        Checks.run("theLookIsMeasuredFromTheWayTheBodyIsDrawn", FeedbackTests::theLookIsMeasuredFromTheWayTheBodyIsDrawn);
        Checks.run("aLeanTakenBackLeavesTheMuzzleWhereItWas", FeedbackTests::aLeanTakenBackLeavesTheMuzzleWhereItWas);
        Checks.run("aViewLoadedIntoOverTheShoulderStartsThere", FeedbackTests::aViewLoadedIntoOverTheShoulderStartsThere);
    }

    private static void aLeanTakenBackLeavesTheMuzzleWhereItWas() {
        float x = (float) Math.cos(0.7), y = (float) Math.sin(0.7);
        float[] way = {0.5f * x + 0.1f * -y, 0.5f * y + 0.1f * x, 0.3f};
        float[] was = way.clone();
        ModelHead.turnUp(way, x, y, 0.6f);
        Checks.check(way[2] > was[2] + 0.2f, "a lean back raises what is held before the waist: " + way[2]);
        ModelHead.turnUp(way, x, y, -0.6f);
        for (int i = 0; i < 3; i++) {
            Checks.check(Math.abs(way[i] - was[i]) < 1e-5f, "and taken back it is where it was: " + way[i] + " for " + was[i]);
        }
    }

    private static void aViewLoadedIntoOverTheShoulderStartsThere() {
        ThirdPerson rig = new ThirdPerson();
        rig.cut(true, true);
        Checks.check(Math.abs(rig.hipRight() - ThirdPerson.SHOULDER_RIGHT) < 1e-6f, "over the shoulder at once: " + rig.hipRight());
        rig.cut(true, false);
        Checks.check(rig.hipRight() < ThirdPerson.SHOULDER_RIGHT, "and behind at once");
    }

    private static void dialsGlowByDayWithTheEngineRunning() {
        Checks.check(CabinDraw.dialsLit(true, 0f, true) > 0f, "lit at noon");
        Checks.check(CabinDraw.dialsLit(true, 0f, false) == 0f, "dark at noon with the row off");
        Checks.check(CabinDraw.dialsLit(false, 1f, true) == 0f, "dark with the engine off");
        Checks.check(CabinDraw.dialsLit(true, 1f, true) >= CabinDraw.dialsLit(true, 1f, false), "no dimmer at night");
    }

    private static void theHeadGivesUpOnALookBehindIt() {
        Checks.check(ModelHead.taken(0f) == 1f && ModelHead.taken((float) Math.toRadians(-90)) == 1f, "ahead and to the side the head turns");
        Checks.check(ModelHead.taken((float) Math.PI) == 0f && ModelHead.taken((float) -Math.PI) == 0f, "behind it does not");
    }

    private static void theLookIsMeasuredFromTheWayTheBodyIsDrawn() {
        float[] model = new float[3];
        for (float facing = -3f; facing < 3f; facing += 0.7f) {
            // The game draws a body that faces an angle turned a quarter further (AnimationPlayer.getRenderedAngle).
            float drawn = facing + (float) Math.PI / 2f;
            for (float off = -1.2f; off <= 1.2f; off += 0.4f) {
                HitFlinch.toModel(drawn, (float) Math.cos(facing + off), (float) Math.sin(facing + off), 0f, 1f, model);
                Checks.check(Math.abs(ModelHead.yawOf(model[0], model[2]) - off) < 1e-4f, "facing " + facing + ", a look " + off + " to the right is read as one");
            }
        }
    }
}
