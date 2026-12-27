package com.cameraunlock.zomboid;

/**
 * Where the eye is at the moment a picture is drawn, from where the game had it.
 *
 * The game moves the viewer by whole frames of its own: a vehicle in physics steps of 0.01 s, one
 * or two of them to a frame at 60 frames a second, and anyone by the length of the frame before.
 * Drawn just where the game has it, a car at a steady speed goes twice as far in one picture as
 * in the next, and one slow frame shows as a stop and then a leap. Here every place the game
 * gives is kept with the time its movement stands at, and the picture is drawn from where that
 * movement has the eye at the picture's own time, on a clock that runs as evenly as the screen's.
 *
 * It moves only the camera of the picture. Nothing the game reads is changed by it.
 */
final class SmoothMotion {
    /** One frame's place, written by the logic thread as the frame is built and read by the render thread as it is drawn. */
    static final class Place {
        /** The movement's own time at this place, seconds. */
        double at;
        /** How the place moves, tiles a second, and how the vehicle under it turns, radians a second. */
        double goesX, goesY, goesUp, turns;
        /** How much of a second the movement goes by in a second: 1, or less where frames are longer than the game lets anything move in one. */
        double rate = 1;
        /** How long the movement that led here took, seconds: the picture is not drawn from further back than it. */
        double took;
        /** The furthest the picture may be drawn from the place, tiles. */
        double most;
        /** How the view was turned, for it to be turned on from there: see Look. */
        final Look look = new Look();
        /** The headlights near the eye as the frame has them (Headlights.beams): the logic thread gathers the next frame's while this one is drawn. */
        float[] beams;
        /** Which of them go with the viewer (Headlights.along), or null for none. */
        boolean[] beamsAlong;
        /** Whether it moves at all: a pause, a jump or a place with none before it is drawn as it is. */
        boolean moves;

        /** Whether a picture drawn later of the same frame has another view with no hand on the mouse. */
        boolean goesOn() {
            return moves && (goesX != 0 || goesY != 0 || goesUp != 0 || turns != 0)
                    || look.known && (look.headYawRate != 0 || look.headPitchRate != 0 || look.headRollRate != 0
                            || !look.mouse && (look.yawRate != 0 || look.pitchRate != 0));
        }
    }

    /**
     * How a frame's view is turned: the way the mouse or the stick has it, how the vehicle under it
     * tips it, and the head's turn on top. Angles are radians.
     */
    static final class Look {
        /** Whether the view is made of these and nothing else, and may be drawn turned further. */
        boolean known;
        float yaw, pitch;
        /** How the vehicle sat in tips the view, while riding: see Cabins.tilt. */
        boolean riding;
        final float[] tilt = new float[9];
        float headYaw, headPitch, headRoll;
        boolean headAboutUp;
        /** How fast each was turning, radians a second. The yaw's is less the vehicle's own turn. */
        float yawRate, pitchRate, headYawRate, headPitchRate, headRollRate;
        /** Whether the mouse turns the view: then where the cursor was that the yaw and the pitch have, and how far a pixel turns them. */
        boolean mouse;
        int cursorX, cursorY;
        float perPixel;
        /**
         * How much further than TURN_MOST the frame is built to be turned by the mouse or the stick, and by
         * the head: the way each is turning, signed. The world is built wider that way to match (WorldScene.cosDrawnCone).
         */
        float roomYaw, roomPitch, headRoomYaw, headRoomPitch;

        /** Whether the frame is built to be turned further than any frame may be. */
        boolean hasRoom() {
            return roomYaw != 0f || roomPitch != 0f || headRoomYaw != 0f || headRoomPitch != 0f;
        }

        /** The furthest the frame may be drawn turned to the left of its own view, 0 or less, and to the right, 0 or more, less what any frame may be. */
        float yawFrom() {
            return Math.min(roomYaw, 0f) + Math.min(headRoomYaw, 0f);
        }

        float yawTo() {
            return Math.max(roomYaw, 0f) + Math.max(headRoomYaw, 0f);
        }

        /** The same, down and up. */
        float pitchFrom() {
            return Math.min(roomPitch, 0f) + Math.min(headRoomPitch, 0f);
        }

        float pitchTo() {
            return Math.max(roomPitch, 0f) + Math.max(headRoomPitch, 0f);
        }
        /** When the frame's picture was first drawn. Render thread. */
        long firstDrawn;
        /** Whether the character's head has the view or is handing it back (BodyLed), or the character is dead: yaw is not the way it faces then. */
        boolean byHead;
        /** Whether the head is a headset's, which every picture is drawn from the newest pose of, whatever else is known of the turn. */
        boolean inHeadset;
        /** How far the viewer's figure is drawn turned from the way the game has it, to face the view: see Controls.runsAslant. */
        float aslant;
    }

    /** A turn goes on at its own rate for about this long past the frame that had it, slowing: a head or a stick may have stopped since. */
    private static final double TURNS_ON_SECONDS = 0.05;
    /** The furthest a view is drawn turned from the frame's own with no room asked for. The world is always built for a cone 8 degrees wider than the picture. */
    static final float TURN_MOST = (float) Math.toRadians(6);
    /** A turn faster than this between two frames is the view being put somewhere, radians a second. */
    private static final float TURN_RATE_MOST = (float) Math.toRadians(900);

    /**
     * How many times the last frame's turn a frame is built to be turned further. Its last picture is
     * drawn two frames and more after the mouse was read for it: held to TURN_MOST, a turn of 300
     * degrees a second stood still for a quarter of its pictures and then leapt.
     */
    private static final float TURNS_AHEAD = 3f;
    /** The most room a frame is built with, by the mouse and by the head each. */
    static final float ROOM_MOST = (float) Math.toRadians(40);
    /** How much of the room the last frame had is kept as a turn slows. */
    private static final float ROOM_KEPT = 0.7f;

    /** How far the frame about to be built is to be built to turn, its angles being set and rates not yet called for it. Logic thread. */
    void room(Look look, float vehicleHeading, long nanos) {
        float seconds = (nanos - turnedAt) / 1e9f;
        boolean goesOn = haveTurned && seconds > 0f && seconds < 0.5f;
        roomYaw = look.roomYaw = room(goesOn, look.yaw - vehicleHeading, turned[0], roomYaw);
        roomPitch = look.roomPitch = room(goesOn, look.pitch, turned[1], roomPitch);
        headRoomYaw = look.headRoomYaw = room(goesOn, look.headYaw, turned[2], headRoomYaw);
        headRoomPitch = look.headRoomPitch = room(goesOn, look.headPitch, turned[3], headRoomPitch);
    }

    private static float room(boolean goesOn, float now, float before, float had) {
        if (!goesOn) {
            return 0f;
        }
        float room = Math.clamp((float) Math.IEEEremainder(now - before, 2 * Math.PI) * TURNS_AHEAD, -ROOM_MOST, ROOM_MOST);
        float kept = had * ROOM_KEPT;
        if (Math.abs(room) < Math.abs(kept) && !(room * kept < 0f && Math.abs(room) > TURN_MOST)) {
            room = kept;
        }
        return Math.abs(room) <= TURN_MOST ? 0f : room;
    }

    /** The widest and tallest half of a picture that takes in others, as a tangent: 85 degrees. */
    private static final float WIDEST_TAN = 11.43f;
    /** What a room too wide to be taken in is tried again at, and how often before it is given up. */
    private static final float ROOM_TRIED_AT = 0.7f;
    private static final int ROOM_TRIES = 6;

    /**
     * One picture that takes in every one the frame may be drawn turned to. A screen of 32 by 9 is most
     * of the way to the widest there is with no turn at all, so the frame's room is made less until one does.
     *
     * @param frame the frame's own view
     * @param tans  the tangents of half its width and half its height, which become those of the one that takes in all
     */
    static void takingIn(ViewCamera.Pose frame, Look look, float[] tans, ViewCamera.Pose out) {
        for (int i = 0; i < ROOM_TRIES && look.hasRoom(); i++) {
            if (takenIn(frame, look, tans, out)) {
                return;
            }
            look.roomYaw *= ROOM_TRIED_AT;
            look.roomPitch *= ROOM_TRIED_AT;
            look.headRoomYaw *= ROOM_TRIED_AT;
            look.headRoomPitch *= ROOM_TRIED_AT;
        }
        look.roomYaw = look.roomPitch = look.headRoomYaw = look.headRoomPitch = 0f;
        out.set(frame);
    }

    private static boolean takenIn(ViewCamera.Pose frame, Look look, float[] tans, ViewCamera.Pose out) {
        float[] yaws = {Math.min(look.yawFrom(), -TURN_MOST), 0f, Math.max(look.yawTo(), TURN_MOST)};
        float[] pitches = {Math.min(look.pitchFrom(), -TURN_MOST), 0f, Math.max(look.pitchTo(), TURN_MOST)};
        out.set(frame);
        ViewCamera.turn(out, (yaws[0] + yaws[2]) / 2f, (pitches[0] + pitches[2]) / 2f, 0f, true);
        ViewCamera.Pose view = new ViewCamera.Pose();
        float across = tans[0], up = tans[1];
        for (float yaw : yaws) {
            for (float pitch : pitches) {
                view.set(frame);
                ViewCamera.turn(view, yaw, pitch, 0f, true);
                for (int corner = 0; corner < 4; corner++) {
                    float a = (corner & 1) == 0 ? -tans[0] : tans[0], u = (corner & 2) == 0 ? -tans[1] : tans[1];
                    float x = view.forwardX + view.rightX * a + view.upX * u, y = view.forwardY + view.rightY * a + view.upY * u,
                            z = view.forwardUp + view.rightUp * a + view.upUp * u;
                    float ahead = x * out.forwardX + y * out.forwardY + z * out.forwardUp;
                    if (ahead <= 0f) {
                        return false;
                    }
                    across = Math.max(across, Math.abs(x * out.rightX + y * out.rightY + z * out.rightUp) / ahead);
                    up = Math.max(up, Math.abs(x * out.upX + y * out.upY + z * out.upUp) / ahead);
                }
            }
        }
        if (across > WIDEST_TAN || up > WIDEST_TAN) {
            return false;
        }
        tans[0] = across;
        tans[1] = up;
        return true;
    }

    /** A turn held to what the frame is built for. */
    static float held(float turn, float room) {
        return Math.clamp(turn, Math.min(-TURN_MOST, room), Math.max(TURN_MOST, room));
    }

    private float roomYaw, roomPitch, headRoomYaw, headRoomPitch;
    private final float[] turned = new float[5];
    private boolean haveTurned;
    private long turnedAt;

    /** Works out how fast a frame's view turns, its angles being set. Logic thread. */
    void rates(Look look, float vehicleHeading, long nanos) {
        float seconds = (nanos - turnedAt) / 1e9f;
        boolean goesOn = haveTurned && (look.known || look.inHeadset) && seconds > 0f && seconds < 0.5f;
        look.yawRate = goesOn ? rate(look.yaw - vehicleHeading, turned[0], seconds) : 0f;
        look.pitchRate = goesOn ? rate(look.pitch, turned[1], seconds) : 0f;
        look.headYawRate = goesOn ? rate(look.headYaw, turned[2], seconds) : 0f;
        look.headPitchRate = goesOn ? rate(look.headPitch, turned[3], seconds) : 0f;
        look.headRollRate = goesOn ? rate(look.headRoll, turned[4], seconds) : 0f;
        turned[0] = look.yaw - vehicleHeading;
        turned[1] = look.pitch;
        turned[2] = look.headYaw;
        turned[3] = look.headPitch;
        turned[4] = look.headRoll;
        haveTurned = look.known || look.inHeadset;
        turnedAt = nanos;
    }

    private static float rate(float now, float before, float seconds) {
        float rate = (float) Math.IEEEremainder(now - before, 2 * Math.PI) / seconds;
        return Math.abs(rate) > TURN_RATE_MOST ? 0f : rate;
    }

    /**
     * Whether the viewer's own body may be drawn between the last two frames. In a vehicle it goes with the seat, and
     * with the view the head's own the body is seen from as its frame has it.
     */
    static boolean bodyGoesBetween(boolean seated, Look look, Place walking) {
        return !seated && walking.moves && !look.byHead;
    }

    /**
     * Turns a frame's view on to the moment it is drawn at: by the mouse as it is now, or on at the
     * rate it was turning, and the head on at its own.
     *
     * @param since   how long ago the frame was first drawn, seconds
     * @param cursorX where the mouse is now, with cursorY
     * @param world   the frame's pose, turned to see the world from
     * @param own     the frame's pose, turned to see what the mod holds up before the eye from, and the viewer's vehicle
     * @param body    the frame's pose, turned to see the viewer's own body from on foot, as the game has it: it never
     *                pitches with the view, and which way it faces is by the frames it is drawn between (PoseHistory)
     * @param aim     the frame's aim, turned as the world is
     */
    static void look(Look look, double since, int cursorX, int cursorY, float pitchMost, ViewCamera.Pose world, ViewCamera.Pose own, ViewCamera.Pose body,
            ViewCamera.Pose aim) {
        float on = (float) (TURNS_ON_SECONDS * (1 - Math.exp(-since / TURNS_ON_SECONDS)));
        float yaw = look.mouse ? (cursorX - look.cursorX) * look.perPixel : look.yawRate * on;
        float pitch = look.mouse ? -(cursorY - look.cursorY) * look.perPixel : look.pitchRate * on;
        yaw = held(yaw, look.roomYaw);
        pitch = Math.clamp(look.pitch + held(pitch, look.roomPitch), -pitchMost, pitchMost) - look.pitch;
        face(look, yaw, pitch, on, world);
        // The hands and the weapon on foot turn with the mouse, and the vehicle's cabin stays as it is.
        face(look, look.riding ? yaw : 0f, look.riding ? pitch : 0f, on, own);
        face(look, look.riding ? yaw : 0f, pitch, on, body);
        if (yaw != 0f || pitch != 0f) {
            ViewCamera.clean(aim, aim.exactX(), aim.exactY(), aim.exactUp(), look.yaw + yaw, look.pitch + pitch);
        }
    }

    private static void face(Look look, float yaw, float pitch, float on, ViewCamera.Pose pose) {
        ViewCamera.clean(pose, pose.exactX(), pose.exactY(), pose.exactUp(), look.yaw + yaw, look.pitch + pitch);
        if (look.riding) {
            ViewCamera.tilt(pose, look.tilt);
        }
        ViewCamera.turn(pose, look.headYaw + held(look.headYawRate * on, look.headRoomYaw), look.headPitch + held(look.headPitchRate * on, look.headRoomPitch),
                look.headRoll + held(look.headRollRate * on, 0f), look.headAboutUp);
    }

    /** No picture is drawn further ahead of the game's own place than this, seconds. */
    static final double AHEAD_MOST = 0.12;
    /** How far a picture may be drawn from the game's place, tiles: on foot walls are a body's breadth off, and a vehicle's nose is about this far ahead of its seats. */
    static final double MOST_ON_FOOT = 0.15, MOST_RIDING = 2.7;
    /** A place this much faster than anything goes is another place, not a movement, tiles a second. */
    private static final double JUMP_SPEED = 90;
    /** The clock leans towards the game's by at most this share of the time that goes by. */
    private static final double LEAN_MOST = 0.05, LEAN_SECONDS = 0.3;
    /** The rate is told over about the last second, once it has this much to go by, and one nearer to 1 than RATE_WHOLE is 1. */
    private static final double RATE_SECONDS = 1, RATE_KNOWN = 0.2, RATE_WHOLE = 0.95;

    private boolean have;
    private boolean rode;
    private double at, x, y, up, heading;
    private double goesX, goesY, goesUp, turns;
    private double took;
    private double elapsedBefore, movedLately, goneLately;
    private boolean wasLong;
    /** The most time the game moves anything by in one frame, seconds, however long the frame. */
    private static final double LONGEST_MOVED = 1 / 12.0;

    /** Has the next place begin with none before it. Logic thread. */
    void lose() {
        have = false;
    }

    /**
     * Notes the place of a frame. Logic thread.
     *
     * @param seconds how much time the movement since the last place took by the game's reckoning, 0 for a frame that moved nothing
     * @param elapsed how long the frame was, seconds
     * @param heading the way the vehicle under the viewer faces, radians, or 0 on foot
     */
    void note(double x, double y, double up, double heading, double seconds, double elapsed, boolean riding, Place into) {
        double dx = x - this.x, dy = y - this.y, du = up - this.up;
        boolean goesOn = have && riding == rode && Math.sqrt(dx * dx + dy * dy) <= JUMP_SPEED * Math.max(seconds, 0.01);
        if (!goesOn) {
            goesX = goesY = goesUp = turns = took = 0;
            elapsedBefore = movedLately = goneLately = 0;
            wasLong = false;
        } else {
            // A movement is by the length of the frame before the one it is made in.
            if (elapsedBefore > 0) {
                double kept = Math.exp(-elapsedBefore / RATE_SECONDS);
                movedLately = movedLately * kept + seconds;
                // One long frame among short ones is a hitch, and the game is as quick as ever after it.
                goneLately = goneLately * kept + (wasLong && elapsedBefore > LONGEST_MOVED ? elapsedBefore : Math.min(elapsedBefore, LONGEST_MOVED));
                wasLong = elapsedBefore > LONGEST_MOVED;
            }
            elapsedBefore = elapsed;
            at += seconds;
            if (seconds > 0) {
                goesX = dx / seconds;
                goesY = dy / seconds;
                turns = Math.IEEEremainder(heading - this.heading, 2 * Math.PI) / seconds;
                took = seconds;
            } else if (dx != 0 || dy != 0) {
                // Moved with no time gone by: put somewhere, and not on its way.
                goesX = goesY = turns = 0;
            }
            if (elapsed > 0) {
                goesUp += (du / elapsed - goesUp) * 0.5;
            }
        }
        this.x = x;
        this.y = y;
        this.up = up;
        this.heading = heading;
        rode = riding;
        into.moves = goesOn;
        into.at = at;
        into.goesX = goesX;
        into.goesY = goesY;
        into.goesUp = goesUp;
        into.turns = turns;
        into.took = took;
        double rate = goneLately > RATE_KNOWN ? movedLately / goneLately : 1;
        into.rate = rate > RATE_WHOLE ? 1 : rate;
        into.most = riding ? MOST_RIDING : MOST_ON_FOOT;
        have = true;
    }

    private boolean running;
    private long ranAt;
    private double clock;
    private Place last;
    private double lastAt;

    /**
     * How far past a place's own time the picture drawn now is, seconds: below 0 it is drawn from
     * short of the place, on the way there. Render thread.
     */
    double lead(Place place, long nanos) {
        if (!place.moves) {
            running = false;
            last = null;
            return 0;
        }
        double gone = (nanos - ranAt) / 1e9;
        ranAt = nanos;
        if (running) {
            gone *= place.rate;
            clock += gone;
        }
        boolean fresh = place != last || place.at != lastAt;
        last = place;
        lastAt = place.at;
        if (!running) {
            running = true;
            clock = place.at;
            return 0;
        }
        if (fresh) {
            owed = place.at - clock;
        }
        double lean = Math.clamp(owed / LEAN_SECONDS, -LEAN_MOST, LEAN_MOST) * gone;
        clock += lean;
        owed -= lean;
        double lead = Math.clamp(clock - place.at, -place.took, AHEAD_MOST);
        // A clock past either end waits there: started again at the place, it would take the eye back.
        clock = place.at + lead;
        double speed = Math.sqrt(place.goesX * place.goesX + place.goesY * place.goesY + place.goesUp * place.goesUp);
        double reach = speed > 0 ? place.most / speed : AHEAD_MOST;
        return Math.clamp(lead, -reach, reach);
    }

    private double owed;

    /** Moves and turns a pose as the place under it has moved and turned in the lead. */
    static void carry(ViewCamera.Pose pose, Place place, double lead) {
        pose.moveEye(place.goesX * lead, place.goesY * lead, place.goesUp * lead);
        double turn = place.turns * lead;
        if (turn != 0) {
            turn(pose, turn);
        }
    }

    /**
     * How what goes with the viewer goes from the frame's place to the picture's: moved as the eye
     * is, and turned about the upright through it.
     */
    static final class Carried {
        private double fromX, fromY, toX, toY, cos, sin;
        double turn, up;

        void set(ViewCamera.Pose from, ViewCamera.Pose to, double turn, double up) {
            fromX = from.exactX();
            fromY = from.exactY();
            toX = to.exactX();
            toY = to.exactY();
            cos = Math.cos(turn);
            sin = Math.sin(turn);
            this.turn = turn;
            this.up = up;
        }

        float x(float x, float y) {
            return (float) (toX + (x - fromX) * cos - (y - fromY) * sin);
        }

        float y(float x, float y) {
            return (float) (toY + (x - fromX) * sin + (y - fromY) * cos);
        }
    }

    /** Turns a pose about the upright through its eye. */
    static void turn(ViewCamera.Pose pose, double turn) {
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
        float x = pose.rightX, y = pose.rightY;
        pose.rightX = x * cos - y * sin;
        pose.rightY = x * sin + y * cos;
        x = pose.upX;
        y = pose.upY;
        pose.upX = x * cos - y * sin;
        pose.upY = x * sin + y * cos;
        x = pose.forwardX;
        y = pose.forwardY;
        pose.forwardX = x * cos - y * sin;
        pose.forwardY = x * sin + y * cos;
    }

    /** Turns three axes, each three numbers, about the upright. */
    static void turn(float[] axes, double turn) {
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
        for (int i = 0; i < 9; i += 3) {
            float x = axes[i], y = axes[i + 1];
            axes[i] = x * cos - y * sin;
            axes[i + 1] = x * sin + y * cos;
        }
    }

    /**
     * Moves and turns a light that goes with the viewer as the picture's eye has gone from the
     * frame's: where it is and the way it shines, each three numbers of the light's from at on.
     *
     * @param from the frame's eye, and the way it faces
     * @param to   the same as the picture has them
     */
    static void carryLight(float[] light, int at, int way, ViewCamera.Pose from, ViewCamera.Pose to) {
        double x = light[at] - from.exactX(), y = light[at + 1] - from.exactY(), up = light[at + 2] - from.exactUp();
        light[at] = (float) (to.exactX() + turned(x, y, up, from, to.rightX, to.upX, to.forwardX));
        light[at + 1] = (float) (to.exactY() + turned(x, y, up, from, to.rightY, to.upY, to.forwardY));
        light[at + 2] = (float) (to.exactUp() + turned(x, y, up, from, to.rightUp, to.upUp, to.forwardUp));
        x = light[way];
        y = light[way + 1];
        up = light[way + 2];
        light[way] = (float) turned(x, y, up, from, to.rightX, to.upX, to.forwardX);
        light[way + 1] = (float) turned(x, y, up, from, to.rightY, to.upY, to.forwardY);
        light[way + 2] = (float) turned(x, y, up, from, to.rightUp, to.upUp, to.forwardUp);
    }

    private static double turned(double x, double y, double up, ViewCamera.Pose from, double right, double above, double ahead) {
        return (x * from.rightX + y * from.rightY + up * from.rightUp) * right + (x * from.upX + y * from.upY + up * from.upUp) * above
                + (x * from.forwardX + y * from.forwardY + up * from.forwardUp) * ahead;
    }
}
