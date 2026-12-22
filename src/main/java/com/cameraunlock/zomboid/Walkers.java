package com.cameraunlock.zomboid;

import java.util.IdentityHashMap;

/**
 * Where the people, zombies and animals of a picture are at the moment it is drawn, from where the
 * game had them: what SmoothMotion does for the eye.
 *
 * The game moves each of them once a frame, and those far off once in several. In a picture drawn
 * between two frames the view had gone on and they had not, so at 30 frames a second a crowd went
 * by in steps under a road that glided. Here each goes on the way it was going, by its last two
 * steps: at the slower of the two, and not at all where they go opposite ways, so that one pushed
 * to and fro in a crowd is not thrown about. The game's own places are not changed.
 *
 * Render thread only.
 */
final class Walkers {
    /** No one is drawn further than this from where the game has them, tiles: a wall is about a body's breadth off. */
    static final float MOST = 0.3f;
    /** A step this much faster than anyone runs is being put somewhere, tiles a second. */
    private static final double JUMP_SPEED = 15;
    /** A turn faster than this is being faced somewhere, radians a second. */
    private static final double SPIN_SPEED = Math.toRadians(720);
    /** The most frames the game leaves between two steps of someone in view. One still for longer had stopped. */
    private static final int MOST_BETWEEN = 8;

    /** Someone in the frame: where the game has them, and how they go on from there. */
    static final class Walker {
        private double x, y, z, angle;
        /** By the last step, tiles and radians a second. */
        private double stepX, stepY, stepZ, stepTurn;
        /** As they are drawn going. */
        private double goesX, goesY, goesZ, turns;
        /** The movement's time at their last step, and how long ago that is at the frame's. */
        private double steppedAt, since;
        /** Frames since their last step, and how many there were between the last two. */
        private int still, between;
        private boolean stepped;

        boolean goesOn() {
            return goesX != 0 || goesY != 0 || goesZ != 0 || turns != 0;
        }

        private void stops() {
            goesX = goesY = goesZ = turns = 0;
            stepX = stepY = stepZ = stepTurn = 0;
            stepped = false;
        }

        private void standsAt(double x, double y, double z, double angle, double at) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.angle = angle;
            steppedAt = at;
            since = 0;
            still = 0;
        }

        private void note(double x, double y, double z, double angle, double at) {
            still++;
            if (x == this.x && y == this.y && z == this.z && angle == this.angle) {
                since = at - steppedAt;
                // Frames between two steps are not always as many: five, then six.
                if (still >= (between > 1 ? between + 1 : 1)) {
                    stops();
                }
                return;
            }
            double seconds = at - steppedAt;
            double dx = x - this.x, dy = y - this.y, dz = z - this.z, turn = Math.IEEEremainder(angle - this.angle, 2 * Math.PI);
            boolean goesOn = seconds > 0 && still <= MOST_BETWEEN && Math.sqrt(dx * dx + dy * dy + dz * dz) <= JUMP_SPEED * seconds;
            between = still;
            standsAt(x, y, z, angle, at);
            if (!goesOn) {
                between = 1;
                stops();
                return;
            }
            double nowX = dx / seconds, nowY = dy / seconds, nowZ = dz / seconds;
            double nowTurn = Math.abs(turn) <= SPIN_SPEED * seconds ? turn / seconds : 0;
            double share = stepped ? agreed(stepX * nowX + stepY * nowY, nowX * nowX + nowY * nowY, stepX * stepX + stepY * stepY) : 0;
            goesX = nowX * share;
            goesY = nowY * share;
            goesZ = nowZ * (stepped ? agreed(stepZ * nowZ, nowZ * nowZ, stepZ * stepZ) : 0);
            turns = nowTurn * (stepped ? agreed(stepTurn * nowTurn, nowTurn * nowTurn, stepTurn * stepTurn) : 0);
            stepX = nowX;
            stepY = nowY;
            stepZ = nowZ;
            stepTurn = nowTurn;
            stepped = true;
        }

        /** How much of the newer of two steps both agree on, by how much one goes along the other and the squares of their lengths. */
        private static double agreed(double along, double now, double before) {
            return along <= 0 ? 0 : Math.min(1, Math.sqrt(before / now));
        }

        /** The share of their going on that is drawn at lead seconds past the frame's time, in seconds of it. */
        private double on(double lead) {
            double on = since + lead, speed = Math.sqrt(goesX * goesX + goesY * goesY + goesZ * goesZ);
            double reach = speed > 0 ? MOST / speed : SmoothMotion.AHEAD_MOST;
            return Math.clamp(on, -reach, reach);
        }

        float x(double lead) {
            return (float) (x + goesX * on(lead));
        }

        float y(double lead) {
            return (float) (y + goesY * on(lead));
        }

        float z(double lead) {
            return (float) (z + goesZ * on(lead));
        }

        float angle(double lead) {
            return (float) (angle + turns * on(lead));
        }
    }

    private IdentityHashMap<Object, Walker> last = new IdentityHashMap<>(), here = new IdentityHashMap<>();
    private double at;
    private boolean going;

    /**
     * As the people of a frame drawn for the first time begin to be noted. Whoever is not noted in
     * it is forgotten by the next.
     *
     * @param at the movement's time at the frame: SmoothMotion.Place.at
     */
    void frame(double at) {
        IdentityHashMap<Object, Walker> gone = last;
        last = here;
        here = gone;
        here.clear();
        this.at = at;
        going = false;
    }

    /** Notes where the frame has someone. */
    void note(Object who, float x, float y, float z, float angle) {
        Walker walker = last.get(who);
        if (walker == null) {
            walker = new Walker();
            walker.between = 1;
            walker.standsAt(x, y, z, angle, at);
        } else {
            walker.note(x, y, z, angle, at);
        }
        going |= walker.goesOn();
        here.put(who, walker);
    }

    /** How someone of the frame goes on, or null where the frame has them as they are. */
    Walker of(Object who) {
        Walker walker = here.get(who);
        return walker == null || !walker.goesOn() ? null : walker;
    }

    /** Whether anyone of the frame is somewhere else a moment later. */
    boolean going() {
        return going;
    }

    void forget() {
        last.clear();
        here.clear();
        going = false;
    }
}
