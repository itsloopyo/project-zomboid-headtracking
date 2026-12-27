package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

/** Where the people in the viewer's vehicle sit, and the driver's hands: see Riders. */
final class RiderTests {
    private RiderTests() {}

    static void run() {
        Checks.run("aRidersHeadIsAtTheirSeatHoweverTheVehicleLies", RiderTests::aRidersHeadIsAtTheirSeatHoweverTheVehicleLies);
        Checks.run("theViewersShouldersInTheSeatAreWhereTheBodyIsDrawn", RiderTests::theViewersShouldersInTheSeatAreWhereTheBodyIsDrawn);
        Checks.run("aViewersOwnBodyIsNotDrawnOnceTheyLookBehind", RiderTests::aViewersOwnBodyIsNotDrawnOnceTheyLookBehind);
        Checks.run("anElbowBendsWithTheArmAsLongAsItIs", RiderTests::anElbowBendsWithTheArmAsLongAsItIs);
        Checks.run("aTurnTakesOneWayToAnother", RiderTests::aTurnTakesOneWayToAnother);
        Checks.run("aDriversHandsGoRoundWithTheWheel", RiderTests::aDriversHandsGoRoundWithTheWheel);
        Checks.run("aDriverLeansOnlyAsFarAsTheWheelIs", RiderTests::aDriverLeansOnlyAsFarAsTheWheelIs);
    }

    private static void near(double got, double wanted, String what) {
        check(Math.abs(got - wanted) < 1e-4, what + ": " + got + " where " + wanted + " was wanted");
    }

    private static void aRidersHeadIsAtTheirSeatHoweverTheVehicleLies() {
        float[] head = {0.02f, 0.8f, -0.05f}, m = new float[16], axes = new float[9];
        float size = 1f, scale = Riders.SCALE;
        double[][] lies = {{1, 0, 0, 0, 0, 1}, {0, 1, 0, 0, 0, 1}, {0.8, 0, 0.6, -0.6, 0, 0.8}, {1, 0, 0, 0, 0, -1}};
        for (double[] lie : lies) {
            Cabins.axes((float) lie[0], (float) lie[1], (float) lie[2], (float) lie[3], (float) lie[4], (float) lie[5], axes);
            Riders.seat(axes, 0.3f, -0.4f, 1.1f, head, size, m);
            for (int i = 0; i < 3; i++) {
                float joint = m[i] * head[0] + m[4 + i] * head[1] + m[8 + i] * head[2] + m[12 + i];
                near(joint, axes[i] * (0.3 - Riders.JOINT_BEHIND) - axes[3 + i] * 0.4 + axes[6 + i] * (1.1 - Riders.JOINT_BELOW), "the head's joint along " + i);
                near(-m[8 + i] / scale, axes[i], "the way the rider faces along " + i);
                near(m[4 + i] / scale, axes[6 + i], "the rider's up along " + i);
            }
        }
        // Stood level, it is the matrix Characters.place stands anyone facing east by.
        Cabins.axes(1f, 0f, 0f, 0f, 0f, 1f, axes);
        Riders.seat(axes, 0f, 0f, 0f, head, size, m);
        near(m[0], 0, "side x");
        near(m[1], -scale, "side y");
    }

    /** The mod's arms on the wheel start at these, and the body they belong to is stood by seat: a different answer from each leaves a sleeve open beside it. */
    private static void aViewersOwnBodyIsNotDrawnOnceTheyLookBehind() {
        float c = (float) Math.cos(0.7), s = (float) Math.sin(0.7);
        // On its wheels, on its side, on its roof and nose up.
        for (float[] lies : new float[][] {{c, s, 0, 0, 0, 1}, {c, s, 0, -s, c, 0}, {c, s, 0, 0, 0, -1}, {0.6f * c, 0.6f * s, 0.8f, -0.8f * c, -0.8f * s, 0.6f}}) {
            float[] axes = new float[9];
            Cabins.axes(lies[0], lies[1], lies[2], lies[3], lies[4], lies[5], axes);
            looksRound(axes);
        }
    }

    private static void looksRound(float[] axes) {
        for (int pitch : new int[] {-89, -60, 0, 60}) {
            for (int turned = -180; turned <= 180; turned += 5) {
                double yaw = Math.toRadians(turned), p = Math.toRadians(pitch);
                float[] forward = {(float) (Math.cos(yaw) * Math.cos(p)), (float) (Math.sin(yaw) * Math.cos(p)), (float) Math.sin(p)};
                float[] up = {(float) (-Math.cos(yaw) * Math.sin(p)), (float) (-Math.sin(yaw) * Math.sin(p)), (float) Math.cos(p)};
                ViewCamera.Pose pose = new ViewCamera.Pose();
                pose.forwardX = forward[0] * axes[0] + forward[1] * axes[3] + forward[2] * axes[6];
                pose.forwardY = forward[0] * axes[1] + forward[1] * axes[4] + forward[2] * axes[7];
                pose.forwardUp = forward[0] * axes[2] + forward[1] * axes[5] + forward[2] * axes[8];
                pose.upX = up[0] * axes[0] + up[1] * axes[3] + up[2] * axes[6];
                pose.upY = up[0] * axes[1] + up[1] * axes[4] + up[2] * axes[7];
                pose.upUp = up[0] * axes[2] + up[1] * axes[5] + up[2] * axes[8];
                int off = Math.abs(turned);
                if (off != 100) {
                    Checks.check(Riders.looksBehind(pose, axes, false) == off > 100, "looking " + turned + " round and " + pitch + " up, having looked ahead");
                }
                if (off != 90) {
                    Checks.check(Riders.looksBehind(pose, axes, true) == off > 90, "looking " + turned + " round and " + pitch + " up, having looked behind");
                }
            }
        }
    }

    private static void theViewersShouldersInTheSeatAreWhereTheBodyIsDrawn() {
        float[] head = {0.02f, 0.8f, -0.05f}, m = new float[16], axes = new float[9], got = new float[3];
        float size = 1.1f;
        Cabins.axes(0.8f, 0f, 0.6f, -0.6f, 0f, 0.8f, axes);
        Riders.seat(axes, 0f, 0f, 0f, head, size, m);
        for (float x : new float[] {-0.12f, 0.16f}) {
            float[] shoulder = {x * size, 0.7f * size, 0.01f * size};
            float[] drawn = new float[3];
            for (int i = 0; i < 3; i++) {
                float at = m[i] * shoulder[0] + m[4 + i] * shoulder[1] + m[8 + i] * shoulder[2] + m[12 + i];
                for (int axis = 0; axis < 3; axis++) {
                    drawn[axis] += at * axes[axis * 3 + i];
                }
            }
            Riders.shoulderFromEye(head, shoulder, size, drawn[1] > 0, got);
            near(got[0], drawn[0], "ahead");
            near(got[1], drawn[1], "to the side");
            near(got[2], drawn[2], "up");
        }
    }

    private static void anElbowBendsWithTheArmAsLongAsItIs() {
        float[] shoulder = {0.1f, 0.6f, 0f}, elbow = {0.1f, 0.4f, 0f}, wrist = {0.1f, 0.22f, 0f}, bend = {0.5f, -1f, 0f};
        float[] to = {0.08f, 0.5f, -0.3f}, wanted = to.clone();
        float[] at = Riders.bent(shoulder, elbow, wrist, to, bend);
        near(length(shoulder, at), 0.2, "the upper arm");
        near(length(at, to), 0.18, "the forearm");
        check(java.util.Arrays.equals(to, wanted), "a place in reach is where the wrist goes");
        check(at[1] < 0.55f, "the elbow hangs under the line to the hand: " + at[1]);
        float[] far = {0.1f, 0.6f, -2f};
        at = Riders.bent(shoulder, elbow, wrist, far, bend);
        near(length(shoulder, at), 0.2, "the upper arm at full stretch");
        near(length(at, far), 0.18, "the forearm at full stretch");
        check(far[2] > -0.381f && far[2] < -0.36f, "past its reach the hand stops where the arm ends: " + far[2]);
    }

    private static void aTurnTakesOneWayToAnother() {
        float[] none = {0f, 0f, 0f}, a = {0f, -2f, 0f}, b = {0.3f, 0.1f, -0.9f}, q = new float[4];
        Riders.between(none, a, none, b, q);
        // q v q*, for v the way of a.
        double x = q[0], y = q[1], z = q[2], w = q[3], vy = -1;
        double tx = 2 * -z * vy, ty = 0, tz = 2 * x * vy;
        double[] got = {w * tx + y * tz - z * ty, vy + w * ty + z * tx - x * tz, w * tz + x * ty - y * tx};
        for (int i = 0; i < 3; i++) {
            near(got[i], b[i] / length(none, b), "the way turned to along " + i);
        }
    }

    private static void aDriversHandsGoRoundWithTheWheel() {
        float[] head = {0f, 0.8f, 0f}, right = new float[3], left = new float[3], turned = new float[3];
        Riders.onTheRim(head, 1f, 0f, right);
        Riders.onTheRim(head, -1f, 0f, left);
        near(left[0], -right[0], "the two hands are across the wheel from each other");
        near(left[1], right[1], "at one height");
        check(right[2] < -0.2f && right[1] < head[1], "before and below the head: " + right[1] + ", " + right[2]);
        Riders.onTheRim(head, 1f, 0.5f, turned);
        check(turned[1] < right[1], "turned to its side, the hand on that side comes down");
        float[] lock = new float[3], past = new float[3];
        Riders.onTheRim(head, 1f, 1f, lock);
        Riders.onTheRim(head, 1f, 2f, past);
        near(lock[1], past[1], "past where it slips the hand stays");
    }

    private static void aDriverLeansOnlyAsFarAsTheWheelIs() {
        float[] waist = {0f, 0f, 0f}, shoulder = {0.15f, 0.4f, 0f};
        check(Riders.lean(waist, shoulder, new float[] {0.15f, 0.4f, -0.3f}, 0.35) == 0f, "within reach there is no lean");
        float lean = Riders.lean(waist, shoulder, new float[] {0.15f, 0.4f, -0.4f}, 0.35);
        near(0.4 * Math.sin(lean), 0.05, "the shoulder comes forward by what the arm lacks");
        check(Riders.lean(waist, shoulder, new float[] {0.15f, 0.4f, -3f}, 0.35) < 0.5f, "and nobody folds over a wheel out of reach");
    }

    private static double length(float[] a, float[] b) {
        return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
    }
}
