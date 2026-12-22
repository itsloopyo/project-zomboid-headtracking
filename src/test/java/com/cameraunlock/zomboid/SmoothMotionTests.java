package com.cameraunlock.zomboid;

/** Drawing the picture from where the eye is as it is drawn: see SmoothMotion. */
final class SmoothMotionTests {
    private static final double SPEED = 22;

    private SmoothMotionTests() {}

    static void run() {
        Checks.run("aCarInWholePhysicsStepsIsDrawnMovingEvenly", SmoothMotionTests::aCarInWholePhysicsStepsIsDrawnMovingEvenly);
        Checks.run("aSlowFrameNeitherStopsTheEyeNorTakesItBack", SmoothMotionTests::aSlowFrameNeitherStopsTheEyeNorTakesItBack);
        Checks.run("belowTheGamesSlowestTheEyeKeepsToTheGamesTime", SmoothMotionTests::belowTheGamesSlowestTheEyeKeepsToTheGamesTime);
        Checks.run("aPauseAJumpAndAStandstillAreDrawnAsTheyAre", SmoothMotionTests::aPauseAJumpAndAStandstillAreDrawnAsTheyAre);
        Checks.run("aFrameDrawnAtOnceIsDrawnAsItWasBuilt", SmoothMotionTests::aFrameDrawnAtOnceIsDrawnAsItWasBuilt);
        Checks.run("aLightCarriedGoesWithTheEye", SmoothMotionTests::aLightCarriedGoesWithTheEye);
        Checks.run("whatIsHitchedKeepsItsPlaceBehindTheEye", SmoothMotionTests::whatIsHitchedKeepsItsPlaceBehindTheEye);
        Checks.run("theViewTurnsOnWithTheMouseAndTheHead", SmoothMotionTests::theViewTurnsOnWithTheMouseAndTheHead);
        Checks.run("onlyWorkAnotherThreadWaitsForHoldsAPictureUp", SmoothMotionTests::onlyWorkAnotherThreadWaitsForHoldsAPictureUp);
    }

    /** A trailer behind a car drawn further on through a bend lies from the eye as it did, by the way the eye faces. */
    private static void whatIsHitchedKeepsItsPlaceBehindTheEye() {
        ViewCamera.Pose from = new ViewCamera.Pose(), to = new ViewCamera.Pose();
        from.eyeAt(12599.5, 1320.5, 1.2);
        from.forwardX = 1f;
        from.forwardY = 0f;
        from.rightX = 0f;
        from.rightY = 1f;
        to.set(from);
        SmoothMotion.Place place = new SmoothMotion.Place();
        place.goesX = SPEED;
        place.goesY = 3;
        place.goesUp = 0.5;
        place.turns = 0.8;
        SmoothMotion.carry(to, place, 0.05);
        SmoothMotion.Carried goes = new SmoothMotion.Carried();
        goes.set(from, to, place.turns * 0.05, place.goesUp * 0.05);
        float x = 12594.25f, y = 1321f;
        double beforeX = x - from.exactX(), beforeY = y - from.exactY(), afterX = goes.x(x, y) - to.exactX(), afterY = goes.y(x, y) - to.exactY();
        double behindBefore = beforeX * from.forwardX + beforeY * from.forwardY, behind = afterX * to.forwardX + afterY * to.forwardY;
        double asideBefore = beforeX * from.rightX + beforeY * from.rightY, aside = afterX * to.rightX + afterY * to.rightY;
        Checks.check(Math.abs(behind - behindBefore) < 2e-3 && Math.abs(aside - asideBefore) < 2e-3,
                "it is " + behind + " ahead and " + aside + " aside, and was " + behindBefore + " and " + asideBefore);
        Checks.check(Math.abs(goes.up - 0.025) < 1e-9, "and goes up as the eye does: " + goes.up);
    }

    /** A car at a steady speed, its frames as long as given and drawn at once: how far the worst step on the screen is from the speed's own, tiles. */
    private static double[] worst(double[] frames, int after) {
        SmoothMotion motion = new SmoothMotion();
        double left = 0, moved = 0, before = 0, shownBefore = 0, drawnWorst = 0, gameWorst = 0, drawnBefore = 0, most = 0;
        double now = 0;
        for (int i = 1; i < frames.length; i++) {
            now += frames[i];
            // The game moves a frame by the length of the one before it, in whole steps of a hundredth of a second.
            left += frames[i - 1];
            int steps = (int) (left / 0.01 + 1e-9);
            left -= steps * 0.01;
            moved += steps * 0.01 * SPEED;
            SmoothMotion.Place place = new SmoothMotion.Place();
            motion.note(moved, 5, 1, 0, steps * 0.01, frames[i], true, place);
            double lead = motion.lead(place, (long) (now * 1e9));
            double drawn = moved + place.goesX * lead;
            if (i > after) {
                double due = SPEED * (now - shownBefore);
                drawnWorst = Math.max(drawnWorst, Math.abs(drawn - drawnBefore - due));
                gameWorst = Math.max(gameWorst, Math.abs(moved - before - due));
                most = Math.max(most, drawnBefore - drawn);
            }
            before = moved;
            drawnBefore = drawn;
            shownBefore = now;
        }
        return new double[] {drawnWorst, gameWorst, most};
    }

    private static void aCarInWholePhysicsStepsIsDrawnMovingEvenly() {
        double[] even = new double[600];
        java.util.Arrays.fill(even, 1 / 60.0);
        double[] worst = worst(even, 100);
        Checks.check(worst[1] > 0.1, "the game's own steps are uneven at 60 frames a second, " + worst[1]);
        Checks.check(worst[0] < 0.02, "and the eye's are not: the worst is " + worst[0] + " tiles from an even one");
    }

    private static void aSlowFrameNeitherStopsTheEyeNorTakesItBack() {
        double[] frames = new double[600];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = i % 50 == 25 ? 0.08 : 1 / 70.0;
        }
        double[] worst = worst(frames, 100);
        hitch(0.3);
        Checks.check(worst[1] > 1, "a slow frame leaves the game's place more than a tile out, " + worst[1]);
        Checks.check(worst[0] < 0.15, "and the eye's " + worst[0]);
        Checks.check(worst[2] <= 0, "and it never goes back, " + worst[2]);
    }

    /** Frames of 0.14 s, of which the game moves by 0.08 and 0.09 s: its world is slower than the clock on the wall. */
    private static void belowTheGamesSlowestTheEyeKeepsToTheGamesTime() {
        SmoothMotion motion = new SmoothMotion();
        double at = 0, now = 0, before = Double.NEGATIVE_INFINITY, back = 0, shownAt = 0, slowest = 1e9, quickest = 0;
        for (int i = 0; i < 300; i++) {
            double moved = i % 3 == 0 ? 0.09 : 0.08, frame = i % 7 == 0 ? 0.21 : 0.13;
            at += moved;
            SmoothMotion.Place place = new SmoothMotion.Place();
            motion.note(at * SPEED, 5, 1, 0, moved, frame, true, place);
            for (double in = 0; in < frame - 0.001; in += 0.01) {
                double drawn = at * SPEED + place.goesX * motion.lead(place, (long) ((now + in) * 1e9));
                back = Math.max(back, before - drawn);
                if (i > 100) {
                    slowest = Math.min(slowest, (drawn - before) / (now + in - shownAt));
                    quickest = Math.max(quickest, (drawn - before) / (now + in - shownAt));
                }
                before = drawn;
                shownAt = now + in;
            }
            now += frame;
        }
        Checks.check(back <= 1e-9, "the eye never goes back, " + back);
        Checks.check(slowest > 0 && quickest < SPEED, "nor stops, nor outruns the car: " + slowest + " to " + quickest + " of " + SPEED + " tiles a second");
    }

    /** One long frame among short ones, of which the game moves by a twelfth of a second at most: the eye is back on its even way at once. */
    private static void hitch(double longest) {
        SmoothMotion motion = new SmoothMotion();
        double at = 0, now = 0, frame = 1 / 60.0, before = 0, shownAt = 0, slowest = 1e9;
        double length = frame;
        for (int i = 0; i < 300; i++) {
            double moved = Math.min(length, 1 / 12.0);
            at += moved;
            length = i == 150 ? longest : frame;
            now += length;
            SmoothMotion.Place place = new SmoothMotion.Place();
            motion.note(at * SPEED, 5, 1, 0, moved, length, true, place);
            Checks.check(place.rate == 1, "a hitch does not slow the clock: " + place.rate + " at frame " + i);
            double lead = motion.lead(place, (long) (now * 1e9)), drawn = at * SPEED + place.goesX * lead;
            if (i > 152) {
                slowest = Math.min(slowest, (drawn - before) / (now - shownAt));
            }
            if (i > 220) {
                Checks.check(Math.abs(lead) < 0.01, "the picture is at the game's own time again: " + lead + " s from it at frame " + i);
            }
            before = drawn;
            shownAt = now;
        }
        Checks.check(slowest > 0.9 * SPEED, "after a hitch the car is seen going at its own speed: " + slowest);
    }

    private static void aPauseAJumpAndAStandstillAreDrawnAsTheyAre() {
        SmoothMotion motion = new SmoothMotion();
        SmoothMotion.Place place = new SmoothMotion.Place();
        motion.note(10, 5, 1, 0, 0.016, 0.016, false, place);
        Checks.check(!place.moves && motion.lead(place, 1_000_000_000L) == 0, "the first place has none before it to have moved from");
        motion.note(10.02, 5, 1, 0, 0.016, 0.016, false, place);
        Checks.check(place.moves && place.goesX > 1, "the next moves");
        motion.note(500, 5, 1, 0, 0.016, 0.016, false, place);
        Checks.check(!place.moves, "a jump across the map does not");
        motion.lose();
        motion.note(500.02, 5, 1, 0, 0.016, 0.016, false, place);
        Checks.check(!place.moves, "nor the first after a pause");
        long now = 2_000_000_000L;
        for (int i = 0; i < 200; i++) {
            now += i % 20 == 0 ? 90_000_000L : 10_000_000L;
            motion.note(500.02 + i * 0.05, 5, 1, 0, 0.016, 0.016, false, place);
            double lead = motion.lead(place, now);
            Checks.check(Math.abs(place.goesX * lead) <= SmoothMotion.MOST_ON_FOOT + 1e-9, "on foot the picture is never from further than a body's breadth off, " + place.goesX * lead);
            Checks.check(lead >= -place.took - 1e-9, "nor from before the movement that led there");
        }
    }

    private static SmoothMotion.Look look() {
        SmoothMotion.Look look = new SmoothMotion.Look();
        look.known = true;
        look.yaw = 1.1f;
        look.pitch = -0.2f;
        look.headYaw = 0.3f;
        look.headPitch = 0.1f;
        look.headRoll = 0.05f;
        look.headAboutUp = true;
        look.yawRate = 2f;
        look.headYawRate = 1f;
        look.perPixel = 0.001f;
        look.cursorX = 700;
        look.cursorY = 300;
        return look;
    }

    private static ViewCamera.Pose built(SmoothMotion.Look look, float yaw, float headYaw) {
        ViewCamera.Pose pose = new ViewCamera.Pose();
        ViewCamera.clean(pose, 10, 20, 1.6, yaw, look.pitch);
        ViewCamera.turn(pose, headYaw, look.headPitch, look.headRoll, look.headAboutUp);
        return pose;
    }

    private static void same(ViewCamera.Pose is, ViewCamera.Pose wanted, String what) {
        double off = Math.abs(is.forwardX - wanted.forwardX) + Math.abs(is.forwardY - wanted.forwardY) + Math.abs(is.forwardUp - wanted.forwardUp)
                + Math.abs(is.rightX - wanted.rightX) + Math.abs(is.rightY - wanted.rightY) + Math.abs(is.rightUp - wanted.rightUp)
                + Math.abs(is.exactX() - wanted.exactX()) + Math.abs(is.exactY() - wanted.exactY());
        Checks.check(off < 1e-5, what + ": off by " + off);
    }

    private static void aFrameDrawnAtOnceIsDrawnAsItWasBuilt() {
        SmoothMotion.Look look = look();
        for (boolean mouse : new boolean[] {false, true}) {
            look.mouse = mouse;
            ViewCamera.Pose frame = built(look, look.yaw, look.headYaw), world = new ViewCamera.Pose(), own = new ViewCamera.Pose(), aim = new ViewCamera.Pose();
            world.set(frame);
            own.set(frame);
            ViewCamera.clean(aim, 10, 20, 1.6, look.yaw, look.pitch);
            SmoothMotion.look(look, 0, look.cursorX, look.cursorY, 1.5f, world, own, aim);
            same(world, frame, "the world is seen as the frame has it");
            same(own, frame, "and so is the viewer's own body");
        }
    }

    private static void aLightCarriedGoesWithTheEye() {
        ViewCamera.Pose from = new ViewCamera.Pose(), to = new ViewCamera.Pose();
        ViewCamera.clean(from, 100, 200, 1.6, 0.4f, -0.1f);
        ViewCamera.clean(to, 100.3, 200.1, 1.6, 0.5f, -0.05f);
        float[] light = {from.eyeX + 2 * from.forwardX - 0.25f * from.upX, from.eyeY + 2 * from.forwardY - 0.25f * from.upY, from.eyeUp + 2 * from.forwardUp - 0.25f * from.upUp,
                from.forwardX, from.forwardY, from.forwardUp, 30f, 1f};
        SmoothMotion.carryLight(light, 0, 3, from, to);
        float[] wanted = {to.eyeX + 2 * to.forwardX - 0.25f * to.upX, to.eyeY + 2 * to.forwardY - 0.25f * to.upY, to.eyeUp + 2 * to.forwardUp - 0.25f * to.upUp,
                to.forwardX, to.forwardY, to.forwardUp, 30f, 1f};
        for (int i = 0; i < light.length; i++) {
            Checks.check(Math.abs(light[i] - wanted[i]) < 1e-3f, "a light ahead of the eye and under it stays there: " + i + " is " + light[i] + ", not " + wanted[i]);
        }
    }

    private static void theViewTurnsOnWithTheMouseAndTheHead() {
        SmoothMotion.Look look = look();
        look.mouse = true;
        ViewCamera.Pose world = built(look, look.yaw, look.headYaw), own = new ViewCamera.Pose(), aim = new ViewCamera.Pose();
        own.set(world);
        ViewCamera.clean(aim, 10, 20, 1.6, look.yaw, look.pitch);
        SmoothMotion.look(look, 0.01, look.cursorX + 40, look.cursorY, 1.5f, world, own, aim);
        float on = (float) (0.05 * (1 - Math.exp(-0.2)));
        same(world, built(look, look.yaw + 0.04f, look.headYaw + on), "the world turns by the mouse's 40 pixels and the head's own rate, and not the mouse's rate");
        same(own, built(look, look.yaw, look.headYaw + on), "the hands turn with the mouse, so only the head turns the view of them");
        look.riding = true;
        look.tilt[0] = look.tilt[4] = look.tilt[8] = 1f;
        look.headAboutUp = false;
        own.set(built(look, look.yaw, look.headYaw));
        SmoothMotion.look(look, 0.01, look.cursorX + 40, look.cursorY, 1.5f, world, own, aim);
        same(own, built(look, look.yaw + 0.04f, look.headYaw + on), "in a seat the cabin stays, and the mouse turns the view of it");
        SmoothMotion.look(look, 0.01, look.cursorX + 4000, look.cursorY, 1.5f, world, own, aim);
        same(world, built(look, look.yaw + SmoothMotion.TURN_MOST, look.headYaw + on), "never past what the world is built for");
    }

    /** Each layer of a skin made in the wait was counted as handed over, and with a crowd's to make no picture was drawn until all were done. */
    private static void onlyWorkAnotherThreadWaitsForHoldsAPictureUp() {
        Thread draws = Thread.currentThread(), logic = new Thread(() -> {});
        Checks.check(BetweenFrames.Handed.holdsUp(true, logic, draws), "work the game waits for goes before a picture");
        Checks.check(!BetweenFrames.Handed.holdsUp(false, logic, draws), "work nobody waits for holds no picture up");
        Checks.check(!BetweenFrames.Handed.holdsUp(true, draws, draws), "nor does what the drawing thread hands itself");
    }
}
