package com.cameraunlock.zomboid;

/** Tests of what players asked for after 0.8.0. */
final class FeedbackTests {
    private FeedbackTests() {}

    static void run() {
        Checks.run("dialsGlowByDayWithTheEngineRunning", FeedbackTests::dialsGlowByDayWithTheEngineRunning);
    }

    private static void dialsGlowByDayWithTheEngineRunning() {
        Checks.check(CabinDraw.dialsLit(true, 0f, true) > 0f, "lit at noon");
        Checks.check(CabinDraw.dialsLit(true, 0f, false) == 0f, "dark at noon with the row off");
        Checks.check(CabinDraw.dialsLit(false, 1f, true) == 0f, "dark with the engine off");
        Checks.check(CabinDraw.dialsLit(true, 1f, true) >= CabinDraw.dialsLit(true, 1f, false), "no dimmer at night");
    }
}
