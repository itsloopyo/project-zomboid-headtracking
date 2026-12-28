package com.cameraunlock.zomboid;

/** Tests of what players asked for after 0.8.0. */
final class FeedbackTests {
    private FeedbackTests() {}

    static void run() {
        Checks.run("dialsGlowByDayWithTheEngineRunning", FeedbackTests::dialsGlowByDayWithTheEngineRunning);
        Checks.run("aViewLoadedIntoOverTheShoulderStartsThere", FeedbackTests::aViewLoadedIntoOverTheShoulderStartsThere);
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
}
