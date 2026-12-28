package com.cameraunlock.zomboid;

/**
 * Where a headset's eyes are in the game's world, and what each sees of it. Its room stands at the character's eyes,
 * turned with their body about the upright alone, and the head's pose in it is all the head tracking there is.
 *
 * Apart from the drawing, so that it is tested without a graphics card.
 */
final class HeadsetRoom {
    /** A tile is a metre: the game's physics has it so, a storey is 2.45 tiles, and a standing character's eyes are 1.6 tiles up. */
    static final float TILES_PER_METRE = 1f;

    private HeadsetRoom() {}

    /** What one eye's picture is drawn from, and the framebuffer it is drawn into. */
    static final class EyePicture {
        final ViewCamera.Pose pose = new ViewCamera.Pose();
        /** The pose the viewer's own body is seen from: see SmoothMotion.look. */
        final ViewCamera.Pose ownBody = new ViewCamera.Pose();
        float tanHalf, aspect;
        /** Where the middle of the lens' view lies off the picture's, as the projection takes it: see Pipeline.centreX. */
        float centreX, centreY;
        final float[] eyeFromAim = new float[3];
        /** The pose what the viewer holds is seen from, with the aim as the frame had it. */
        final ViewCamera.Pose own = new ViewCamera.Pose();
        /** Where ownBody is from the room's origin, which is where the frame's eye is taken to be. */
        final float[] bodyFromRoom = new float[3];
        int target;

        /**
         * Where in this eye's picture a place is that another eye sees across to its right, up its up and ahead of it, in out:
         * three rows, each taken with (across, up, ahead, 1), and the first two over the third are -1 to 1 within the picture.
         */
        void seenFrom(EyePicture other, float[] out) {
            ViewCamera.Pose to = pose, from = other.pose;
            float awayX = (float) (from.exactX() - to.exactX()), awayY = (float) (from.exactY() - to.exactY()), awayUp = (float) (from.exactUp() - to.exactUp());
            row(out, 0, to.rightX, to.rightY, to.rightUp, from, awayX, awayY, awayUp);
            row(out, 4, to.upX, to.upY, to.upUp, from, awayX, awayY, awayUp);
            row(out, 8, to.forwardX, to.forwardY, to.forwardUp, from, awayX, awayY, awayUp);
            for (int i = 0; i < 4; i++) {
                out[i] = out[i] / (tanHalf * aspect) - centreX * out[8 + i];
                out[4 + i] = out[4 + i] / tanHalf - centreY * out[8 + i];
            }
        }

        private static void row(float[] out, int at, float x, float y, float up, ViewCamera.Pose from, float awayX, float awayY, float awayUp) {
            out[at] = x * from.rightX + y * from.rightY + up * from.rightUp;
            out[at + 1] = x * from.upX + y * from.upY + up * from.upUp;
            out[at + 2] = x * from.forwardX + y * from.forwardY + up * from.forwardUp;
            out[at + 3] = x * awayX + y * awayY + up * awayUp;
        }
    }

    /** What a frame of the game has for a headset: written by the logic thread as the frame is built, read as it is drawn. */
    static final class Stands {
        /** Whether the frame is drawn for a headset's eyes. */
        boolean drawn;
        /** Headset.Frame.frame of the one the frame was made by, and what the HUD marks in the world laid out by. */
        long madeBy;
        /** The room: at the character's eyes, level but for the vehicle sat in, facing bodyYaw. */
        final ViewCamera.Pose room = new ViewCamera.Pose();
        float bodyYaw, aimYaw, aimPitch;
        /** How the vehicle under the viewer tips the room, while riding. */
        boolean riding;
        final float[] tilt = new float[9];
        /** How far the head may lean along the ground, tiles, for the walls the way it leans. */
        float leanMost;
        final Cone cone = new Cone();
        /** How far along the aim what it hits is, in tiles, or below 0 for no mark. */
        volatile float along;
    }

    /** Where everything is for one picture of a frame. Render thread. */
    static final class Placed {
        /** The room where the picture has it, the head's middle in it, and the aim. */
        final ViewCamera.Pose room = new ViewCamera.Pose(), middle = new ViewCamera.Pose(), aim = new ViewCamera.Pose();
        private final ViewCamera.Pose still = new ViewCamera.Pose(), aimBefore = new ViewCamera.Pose(), aimStill = new ViewCamera.Pose(), head = new ViewCamera.Pose();
        /** Where in the room the head is drawn from: as far out as the walls let it lean. */
        private final float[] at = new float[3];
    }

    /**
     * Places both eyes for a picture.
     *
     * @param turned    how far the mouse has turned the aim to the right since the frame, and raised how far up
     * @param place     how the frame's place moves, and lead how long after it the picture is seen
     * @param stands    how far the way the viewer's own body stands is turned from the frame's aim
     */
    static void place(Stands frame, Headset.Frame headset, float turned, float raised, SmoothMotion.Place place, double lead, float stands, Placed out,
            EyePicture[] eyes) {
        float body = follow(frame.bodyYaw, frame.aimYaw + turned, headset.aimLeft, headset.aimRight);
        faces(frame, body, 0f, out.still);
        faces(frame, frame.aimYaw, frame.aimPitch, out.aimBefore);
        faces(frame, frame.aimYaw + turned, frame.aimPitch + raised, out.aimStill);
        out.room.set(out.still);
        SmoothMotion.carry(out.room, place, lead);
        out.aim.set(out.aimStill);
        SmoothMotion.carry(out.aim, place, lead);
        held(headset.headAt, frame.leanMost, out.at);
        within(out.room, out.at, headset.headTurn, out.middle);
        ViewCamera.Pose head = out.head;
        within(out.still, out.at, headset.headTurn, head);
        for (int i = 0; i < 2; i++) {
            Headset.Eye eye = headset.eyes[i];
            EyePicture to = eyes[i];
            lens(eye, to);
            within(out.middle, eye.at, eye.turn, to.pose);
            ViewCamera.Pose from;
            if (frame.riding) {
                // The cabin and what is held in it go with the vehicle, and the pose is theirs already.
                to.own.set(to.pose);
                from = out.aim;
            } else {
                within(head, eye.at, eye.turn, to.own);
                turnedWith(to.own, out.aimStill, out.aimBefore);
                from = out.aimBefore;
            }
            to.eyeFromAim[0] = (float) (to.own.exactX() - from.exactX());
            to.eyeFromAim[1] = (float) (to.own.exactY() - from.exactY());
            to.eyeFromAim[2] = (float) (to.own.exactUp() - from.exactUp());
            if (frame.riding) {
                to.ownBody.set(to.pose);
            } else {
                within(head, eye.at, eye.turn, to.ownBody);
                turnedAbout(to.ownBody, out.still, stands - turned);
            }
            to.bodyFromRoom[0] = (float) (to.ownBody.exactX() - out.still.exactX());
            to.bodyFromRoom[1] = (float) (to.ownBody.exactY() - out.still.exactY());
            to.bodyFromRoom[2] = (float) (to.ownBody.exactUp() - out.still.exactUp());
        }
    }

    private static void faces(Stands frame, float yaw, float pitch, ViewCamera.Pose out) {
        ViewCamera.clean(out, frame.room.exactX(), frame.room.exactY(), frame.room.exactUp(), yaw, pitch);
        if (frame.riding) {
            ViewCamera.tilt(out, frame.tilt);
        }
    }

    /** A lean no further along the ground than most. */
    static void held(float[] at, float most, float[] out) {
        float reach = (float) Math.hypot(at[0], at[2]) * TILES_PER_METRE, share = reach > most ? most / reach : 1f;
        out[0] = at[0] * share;
        out[1] = at[1];
        out[2] = at[2] * share;
    }

    /**
     * Has a place in the room be where the headset has to be told it is: it takes what it is told to be seen from where
     * the head is, and the picture has it seen from where the walls held the head back to.
     */
    static void asSeen(float[] place, float[] headAt, float[] heldAt) {
        for (int i = 0; i < 3; i++) {
            place[i] += headAt[i] - heldAt[i];
        }
    }

    /** Where the headset draws the mark on what the aim meets, that far along it in tiles. */
    static void mark(Placed placed, Headset.Frame headset, float along, float[] out) {
        ViewCamera.Pose aim = placed.aim;
        inRoom(placed.room, aim.exactX() + aim.forwardX * (double) along, aim.exactY() + aim.forwardY * (double) along,
                aim.exactUp() + aim.forwardUp * (double) along, out);
        asSeen(out, headset.headAt, placed.at);
    }

    /** Turns a pose about the upright through another's eye. */
    private static void turnedAbout(ViewCamera.Pose pose, ViewCamera.Pose about, float turn) {
        double x = pose.exactX() - about.exactX(), y = pose.exactY() - about.exactY(), cos = Math.cos(turn), sin = Math.sin(turn);
        SmoothMotion.turn(pose, turn);
        pose.eyeAt(about.exactX() + x * cos - y * sin, about.exactY() + x * sin + y * cos, pose.exactUp());
    }

    /**
     * Puts a pose where it is to one aim as it is now to another at the same place: what is drawn as the frame had
     * the one is then seen as if it had turned with it to the other.
     */
    private static void turnedWith(ViewCamera.Pose pose, ViewCamera.Pose now, ViewCamera.Pose before) {
        float[] way = new float[3];
        way(pose.exactX() - now.exactX(), pose.exactY() - now.exactY(), pose.exactUp() - now.exactUp(), now, before, way);
        double x = before.exactX() + way[0], y = before.exactY() + way[1], up = before.exactUp() + way[2];
        way(pose.rightX, pose.rightY, pose.rightUp, now, before, way);
        pose.rightX = way[0];
        pose.rightY = way[1];
        pose.rightUp = way[2];
        way(pose.upX, pose.upY, pose.upUp, now, before, way);
        pose.upX = way[0];
        pose.upY = way[1];
        pose.upUp = way[2];
        way(pose.forwardX, pose.forwardY, pose.forwardUp, now, before, way);
        pose.forwardX = way[0];
        pose.forwardY = way[1];
        pose.forwardUp = way[2];
        pose.eyeAt(x, y, up);
    }

    private static void way(double x, double y, double up, ViewCamera.Pose from, ViewCamera.Pose to, float[] out) {
        double right = x * from.rightX + y * from.rightY + up * from.rightUp, above = x * from.upX + y * from.upY + up * from.upUp,
                ahead = x * from.forwardX + y * from.forwardY + up * from.forwardUp;
        out[0] = (float) (right * to.rightX + above * to.upX + ahead * to.forwardX);
        out[1] = (float) (right * to.rightY + above * to.upY + ahead * to.forwardY);
        out[2] = (float) (right * to.rightUp + above * to.upUp + ahead * to.forwardUp);
    }

    /**
     * Where a place in the room is seen on the HUD's panel from the head: across and up it, -1 to 1 from edge to edge.
     * False with the panel not in the way of it. The picture has the place seen from heldAt, where the walls let the head be.
     */
    static boolean onPanel(Headset.Frame headset, float[] heldAt, float[] seen, float shape, float[] out) {
        float[] place = seen.clone();
        asSeen(place, headset.headAt, heldAt);
        float[] turn = headset.panelTurn, right = new float[3], up = new float[3], back = new float[3];
        axes(turn, right, up, back);
        float far = headset.panelDistance;
        float nearer = 0f, off = 0f;
        for (int i = 0; i < 3; i++) {
            nearer += (place[i] - headset.headAt[i]) * back[i];
            off += (-back[i] * far - headset.headAt[i]) * back[i];
        }
        if (nearer >= -1e-3f || off >= 0f) {
            return false;
        }
        float share = off / nearer, across = 0f, above = 0f;
        for (int i = 0; i < 3; i++) {
            float at = headset.headAt[i] + (place[i] - headset.headAt[i]) * share + back[i] * far;
            across += at * right[i];
            above += at * up[i];
        }
        out[0] = across / (headset.panelWidth / 2f);
        out[1] = above / (headset.panelWidth / 2f / shape);
        return true;
    }

    private static void axes(float[] turn, float[] right, float[] up, float[] back) {
        float qx = turn[0], qy = turn[1], qz = turn[2], qw = turn[3];
        right[0] = 1f - 2f * (qy * qy + qz * qz);
        right[1] = 2f * (qx * qy + qw * qz);
        right[2] = 2f * (qx * qz - qw * qy);
        up[0] = 2f * (qx * qy - qw * qz);
        up[1] = 1f - 2f * (qx * qx + qz * qz);
        up[2] = 2f * (qy * qz + qw * qx);
        back[0] = 2f * (qx * qz + qw * qy);
        back[1] = 2f * (qy * qz - qw * qx);
        back[2] = 1f - 2f * (qx * qx + qy * qy);
    }

    /** Holds still what a walk has bob: goes to a value slowly while it is near, and quickly once it is well off, as a crouch has it. */
    static final class Steady {
        private static final float NEAR = 0.12f, NEAR_SECONDS = 0.6f, FAR_SECONDS = 0.1f;
        private final float[] had = new float[3];
        private boolean has;

        void lose() {
            has = false;
        }

        /** @param offset right, ahead and up, which become the steadied ones */
        void hold(float[] offset, float seconds) {
            float off = 0f;
            for (int i = 0; i < 3; i++) {
                off = Math.max(off, Math.abs(offset[i] - had[i]));
            }
            float share = has ? 1f - (float) Math.exp(-seconds / (off > NEAR ? FAR_SECONDS : NEAR_SECONDS)) : 1f;
            for (int i = 0; i < 3; i++) {
                offset[i] = had[i] += (offset[i] - had[i]) * share;
            }
            has = true;
        }
    }

    /** One picture, round the way the head faces, that takes in both eyes': what the world is chosen and culled by. */
    static final class Cone {
        float tanHalf, aspect;
    }

    /**
     * A pose within another: the outer one's eye and axes, moved by at metres along them and turned by the quaternion.
     * The game's axes are left-handed and the headset's are not, which the way from one to the other, along the outer
     * pose's own right, up and forward, puts right by itself.
     */
    static void within(ViewCamera.Pose outer, float[] at, float[] turn, ViewCamera.Pose out) {
        float rx = outer.rightX, ry = outer.rightY, ru = outer.rightUp, ux = outer.upX, uy = outer.upY, uu = outer.upUp,
                fx = outer.forwardX, fy = outer.forwardY, fu = outer.forwardUp;
        float x = at[0] * TILES_PER_METRE, y = at[1] * TILES_PER_METRE, ahead = -at[2] * TILES_PER_METRE;
        out.eyeAt(outer.exactX() + rx * x + ux * y + fx * ahead, outer.exactY() + ry * x + uy * y + fy * ahead,
                outer.exactUp() + ru * x + uu * y + fu * ahead);
        float qx = turn[0], qy = turn[1], qz = turn[2], qw = turn[3];
        // Where the turn takes x, y and z.
        float xx = 1f - 2f * (qy * qy + qz * qz), xy = 2f * (qx * qy + qw * qz), xz = 2f * (qx * qz - qw * qy);
        float yx = 2f * (qx * qy - qw * qz), yy = 1f - 2f * (qx * qx + qz * qz), yz = 2f * (qy * qz + qw * qx);
        float zx = 2f * (qx * qz + qw * qy), zy = 2f * (qy * qz - qw * qx), zz = 1f - 2f * (qx * qx + qy * qy);
        out.rightX = rx * xx + ux * xy - fx * xz;
        out.rightY = ry * xx + uy * xy - fy * xz;
        out.rightUp = ru * xx + uu * xy - fu * xz;
        out.upX = rx * yx + ux * yy - fx * yz;
        out.upY = ry * yx + uy * yy - fy * yz;
        out.upUp = ru * yx + uu * yy - fu * yz;
        out.forwardX = -(rx * zx + ux * zy - fx * zz);
        out.forwardY = -(ry * zx + uy * zy - fy * zz);
        out.forwardUp = -(ru * zx + uu * zy - fu * zz);
    }

    /** What an eye's projection is made of: the size of its view, and how far the middle of it lies off the picture's. */
    static void lens(Headset.Eye eye, EyePicture out) {
        float wide = eye.right - eye.left, high = eye.up - eye.down;
        out.tanHalf = high / 2f;
        out.aspect = wide / high;
        out.centreX = (eye.right + eye.left) / wide;
        out.centreY = (eye.up + eye.down) / high;
    }

    /** How much further round than the eyes see the one picture for both reaches, as a share: the eyes stand beside the head's middle, and see past its edge what is near. */
    private static final float ROUND = 1.04f;

    /** The one picture, looked at from the head's middle, that has what either eye sees in it, out to the corners of eyes turned outwards. */
    static void holdBoth(Headset.Frame frame, Cone out) {
        float across = 0f, upward = 0f;
        for (Headset.Eye eye : frame.eyes) {
            for (int corner = 0; corner < 4; corner++) {
                float x = (corner & 1) == 0 ? eye.left : eye.right, y = (corner & 2) == 0 ? eye.down : eye.up;
                float qx = eye.turn[0], qy = eye.turn[1], qz = eye.turn[2], qw = eye.turn[3];
                // The line to the corner, (x, y, -1), turned by the quaternion.
                float tx = 2f * (qy * -1f - qz * y), ty = 2f * (qz * x - qx * -1f), tz = 2f * (qx * y - qy * x);
                float ax = x + qw * tx + qy * tz - qz * ty, ay = y + qw * ty + qz * tx - qx * tz, az = -1f + qw * tz + qx * ty - qy * tx;
                float ahead = Math.max(-az, 0.05f);
                across = Math.max(across, Math.abs(ax) / ahead);
                upward = Math.max(upward, Math.abs(ay) / ahead);
            }
        }
        out.tanHalf = upward * ROUND;
        out.aspect = across / upward;
    }

    /** Which way the body faces once the aim has turned: as it did, or just far enough round that the aim is within its reach of it. */
    static float follow(float body, float aim, float left, float right) {
        float off = (float) Math.IEEEremainder(aim - body, 2 * Math.PI);
        return off < left ? body + off - left : off > right ? body + off - right : body;
    }

    /** The way a level pose faces, as its yaw. Told from its right, which no pitch turns. */
    static float yaw(ViewCamera.Pose pose) {
        return (float) Math.atan2(-pose.rightX, pose.rightY);
    }

    /** How a quaternion turns a head, as the yaw to the right, the pitch up and the roll to the left the rest of the mod has a head turned by. */
    static void angles(float[] turn, float[] out) {
        float qx = turn[0], qy = turn[1], qz = turn[2], qw = turn[3];
        float zx = 2f * (qx * qz + qw * qy), zy = 2f * (qy * qz - qw * qx), zz = 1f - 2f * (qx * qx + qy * qy);
        float xy = 2f * (qx * qy + qw * qz), yy = 1f - 2f * (qx * qx + qz * qz);
        out[0] = (float) Math.atan2(-zx, zz);
        out[1] = (float) Math.asin(Math.clamp(-zy, -1f, 1f));
        out[2] = (float) Math.atan2(xy, yy);
    }

    /** Where a way in the world lies in the room, times how far along it, into out: what the headset is told the aim hits. */
    static void inRoom(ViewCamera.Pose room, double x, double y, double up, float[] out) {
        double dx = x - room.exactX(), dy = y - room.exactY(), du = up - room.exactUp();
        out[0] = (float) (dx * room.rightX + dy * room.rightY + du * room.rightUp) / TILES_PER_METRE;
        out[1] = (float) (dx * room.upX + dy * room.upY + du * room.upUp) / TILES_PER_METRE;
        out[2] = (float) -(dx * room.forwardX + dy * room.forwardY + du * room.forwardUp) / TILES_PER_METRE;
    }
}
