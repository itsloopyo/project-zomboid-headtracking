package com.cameraunlock.zomboid;

import java.nio.FloatBuffer;

/** Tests of what players asked for after 0.8.0. */
final class FeedbackTests {
    private FeedbackTests() {}

    static void run() {
        Checks.run("dialsGlowByDayWithTheEngineRunning", FeedbackTests::dialsGlowByDayWithTheEngineRunning);
        Checks.run("theHeadGivesUpOnALookBehindIt", FeedbackTests::theHeadGivesUpOnALookBehindIt);
        Checks.run("theLookIsMeasuredFromTheWayTheBodyIsDrawn", FeedbackTests::theLookIsMeasuredFromTheWayTheBodyIsDrawn);
        Checks.run("aLineDownOntoATableMeetsItsTop", FeedbackTests::aLineDownOntoATableMeetsItsTop);
        Checks.run("anItemsCornersArePlacedInTheWorld", FeedbackTests::anItemsCornersArePlacedInTheWorld);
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

    private static void aLineDownOntoATableMeetsItsTop() {
        ViewCamera.Pose line = new ViewCamera.Pose();
        ViewCamera.clean(line, 10.5, 20.5, 1.6, 0f, (float) -Math.PI / 6f);
        // A table 0.8 high over the square two to the east: the line is 0.8 lower 1.386 along the ground, in the square one to the east.
        DragAim.Tops far = (x, y, heights) -> {
            heights[0] = 0.8f;
            return x == 13 && y == 20 ? 1 : 0;
        };
        DragAim.Tops here = (x, y, heights) -> {
            heights[0] = 0.8f;
            return x == 11 && y == 20 ? 1 : 0;
        };
        Checks.check(Math.abs(DragAim.toATop(line, 3.2f, here) - 1.6f) < 1e-3f, "it is met where the line comes down to it: " + DragAim.toATop(line, 3.2f, here));
        Checks.check(DragAim.toATop(line, 3.2f, far) == Float.POSITIVE_INFINITY, "and not where the line is under it");
        Checks.check(DragAim.toATop(line, 1f, here) == Float.POSITIVE_INFINITY, "nor past a wall");
        ViewCamera.clean(line, 10.5, 20.5, 0.5, 0f, 0.3f);
        Checks.check(DragAim.toATop(line, 3.2f, here) == Float.POSITIVE_INFINITY, "nor looking up");
    }

    private static void anItemsCornersArePlacedInTheWorld() {
        ItemModels.Shape shape = new ItemModels.Shape(new float[] {0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f}, new float[] {0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f},
                new float[] {0f, 0f, 1f, 0f, 0f, 1f}, new int[] {0, 1, 2});
        float[] quarterTurn = {0f, -1f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0.5f};
        FloatBuffer corners = FloatBuffer.allocate(3 * ItemGhostDraw.FLOATS);
        ItemGhostDraw.fill(new ItemGhost.Item(shape, 1, 0.25f, 0.5f, 0.5f, 0.25f, 1f, 0.5f, 0.2f, 10f, 20f, 3f, quarterTurn), corners);
        int second = ItemGhostDraw.FLOATS;
        Checks.check(corners.position() == 3 * ItemGhostDraw.FLOATS, "three corners filled");
        Checks.check(corners.get(second) == 10f && corners.get(second + 1) == 21f && corners.get(second + 2) == 3.5f, "turned, then moved to where it lies");
        Checks.check(corners.get(second + 9) == 0.75f && corners.get(second + 10) == 0.5f, "in its own part of its texture");
        Checks.check(ItemGhost.turned(12f) == 10f && ItemGhost.turned(13f) == 15f, "turned in the game's steps of five degrees");
    }
}
