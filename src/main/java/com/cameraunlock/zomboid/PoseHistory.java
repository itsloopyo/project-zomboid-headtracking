package com.cameraunlock.zomboid;

import java.nio.FloatBuffer;

/**
 * How the viewer's own body stood in the last frames of the game's, and how it stands between them.
 *
 * The game poses the body once a frame. Drawn as its last frame has it in every picture between two of
 * them, the body stood still on the screen while the world went on turning past it, and leapt at the
 * next frame, and a swing went in steps. Here it is drawn from one pose to the next by the time the
 * pictures come up, a frame behind the game: the next pose is known by then, where one guessed from the
 * last two overshot wherever the body stopped or an animation changed.
 *
 * A bone's matrix is mixed number by number, so every point of the body goes straight from where it was
 * to where it is, and none leaves the skin about it.
 */
final class PoseHistory {
    /** A picture may come up a little before the last frame but one, by how unevenly frames come. */
    private static final int KEPT = 3;
    /** Two frames further apart than this are not mixed, seconds. */
    static final double APART_MOST = 0.25;
    /**
     * One step's share in how long a frame is taken to be, and the longest step counted: the body is never drawn further
     * behind the game than that, and below 20 frames a second it stands for the rest of each frame.
     */
    private static final double STEP_SHARE = 0.1, STEP_MOST = 0.05;
    /** A body that turns, and goes, slower than this stands still, radians and tiles a second: breathing is under it. */
    private static final float STIRS = 0.24f;

    /** How a body stood in one frame: the numbers of it that are turns in radians, and places in tiles from the eye. */
    static final class Stood {
        double at;
        double x, y, up;
        float angle, yaw;
        /** Each part with the model it is of: the game hands an instance let go of out again for another. */
        private Object[] parts = new Object[0], models = new Object[0];
        private float[][] bones = new float[0][];
        private int count;

        private float[] room(Object part, Object model, int length) {
            if (count == parts.length) {
                parts = java.util.Arrays.copyOf(parts, count + 8);
                models = java.util.Arrays.copyOf(models, count + 8);
                bones = java.util.Arrays.copyOf(bones, count + 8);
            }
            parts[count] = part;
            models[count] = model;
            if (bones[count] == null || bones[count].length != length) {
                bones[count] = new float[length];
            }
            return bones[count++];
        }

        private void empty() {
            java.util.Arrays.fill(parts, null);
            java.util.Arrays.fill(models, null);
            count = 0;
        }

        private float[] of(Object part, Object model, int length) {
            for (int i = 0; i < count; i++) {
                if (parts[i] == part && models[i] == model) {
                    return bones[i].length == length ? bones[i] : null;
                }
            }
            return null;
        }
    }

    /** The last frame's first. */
    private final Stood[] stood = {new Stood(), new Stood(), new Stood()};
    private int count;
    private Object who;
    private double every;
    private Stood from = stood[0], to = stood[0];
    private float share;

    /** Lets go of every frame kept. */
    void forget() {
        count = 0;
        who = null;
        for (Stood each : stood) {
            each.empty();
        }
    }

    /**
     * Begins a frame's pose.
     *
     * @param who whose it is: another's has nothing to do with it
     * @param at  the time the game's movement stands at in it, seconds
     */
    Stood frame(Object who, double at) {
        double step = at - stood[0].at;
        if (count > 0 && (who != this.who || step < 0 || step > APART_MOST)) {
            forget();
        }
        this.who = who;
        if (count == 0) {
            every = 0;
        } else if (step > 0) {
            step = Math.min(step, STEP_MOST);
            every = every == 0 ? step : every + (step - every) * STEP_SHARE;
        }
        // A frame no time went by in takes the place of the one before it.
        if (count == 0 || step > 0) {
            Stood oldest = stood[KEPT - 1];
            System.arraycopy(stood, 0, stood, 1, KEPT - 1);
            stood[0] = oldest;
            count = Math.min(count + 1, KEPT);
        }
        stood[0].at = at;
        stood[0].empty();
        from = to = stood[0];
        share = 0f;
        return stood[0];
    }

    /** Keeps the matrices of one part of the frame begun: a body's bones, or where something hangs. */
    void part(Object part, Object model, FloatBuffer matrices) {
        matrices.get(0, stood[0].room(part, model, matrices.limit()));
    }

    void part(Object part, Object model, float[] matrix) {
        System.arraycopy(matrix, 0, stood[0].room(part, model, 16), 0, 16);
    }

    /**
     * Has the body stand as it did a frame before a moment.
     *
     * @param lead how far past the last frame's own time the picture is, seconds
     * @return whether it stands as any but the last frame has it
     */
    boolean stand(double lead) {
        from = to = stood[0];
        share = 0f;
        if (count < 2) {
            return false;
        }
        double at = stood[0].at + lead - every;
        for (int i = 1; i < count && at < to.at; i++) {
            to = stood[i - 1];
            from = stood[i];
            share = (float) Math.clamp((at - from.at) / (to.at - from.at), 0.0, 1.0);
            if (at >= from.at) {
                break;
            }
        }
        return from != to;
    }

    double x() {
        return from.x + (to.x - from.x) * share;
    }

    double y() {
        return from.y + (to.y - from.y) * share;
    }

    double up() {
        return from.up + (to.up - from.up) * share;
    }

    float angle() {
        return turned(from.angle, to.angle);
    }

    /** How far the view the body is seen from is turned from one that faces a way: the last frame's own. */
    float turnedFrom(float yaw) {
        return turned(from.yaw, to.yaw) - yaw;
    }

    private float turned(float before, float now) {
        return before + (float) Math.IEEEremainder(now - before, 2 * Math.PI) * share;
    }

    /** The matrices of a part as it stands, length of them, into out from its start. False for a part that was in neither frame. */
    boolean part(Object part, Object model, float[] out, int length) {
        float[] now = to.of(part, model, length), before = from.of(part, model, length);
        if (now == null) {
            return false;
        }
        if (before == null) {
            System.arraycopy(now, 0, out, 0, length);
            return true;
        }
        for (int i = 0; i < length; i++) {
            out[i] = before[i] + (now[i] - before[i]) * share;
        }
        return true;
    }

    /** The matrix of a part as the last frame has it. False for a part it has none of. */
    boolean lastFrames(Object part, Object model, float[] out) {
        float[] now = stood[0].of(part, model, out.length);
        if (now == null) {
            return false;
        }
        System.arraycopy(now, 0, out, 0, out.length);
        return true;
    }

    /** Whether the body moved between the last two frames, as the eye sees it. */
    boolean stirs() {
        if (count < 2) {
            return false;
        }
        Stood now = stood[0], before = stood[1];
        double most = STIRS * (now.at - before.at);
        if (Math.abs(Math.IEEEremainder(now.angle - now.yaw - before.angle + before.yaw, 2 * Math.PI)) > most || Math.abs(now.x - before.x) > most
                || Math.abs(now.y - before.y) > most || Math.abs(now.up - before.up) > most) {
            return true;
        }
        for (int i = 0; i < now.count; i++) {
            float[] is = now.bones[i], was = before.of(now.parts[i], now.models[i], is.length);
            for (int at = 0; was != null && at < is.length; at++) {
                // The turn alone, by rows: the last number of each is a place, and grows with how far the bone is from the model's middle.
                if ((at & 3) != 3 && Math.abs(is[at] - was[at]) > most) {
                    return true;
                }
            }
        }
        return false;
    }
}
