package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Quaternion;
import org.lwjgl.util.vector.Vector3f;
import zombie.characters.IsoPlayer;
import zombie.characters.animals.IsoAnimal;
import zombie.core.skinnedmodel.HelperFunctions;
import zombie.core.skinnedmodel.animation.AnimationClip;
import zombie.core.skinnedmodel.animation.AnimationPlayer;
import zombie.core.skinnedmodel.animation.Keyframe;
import zombie.core.skinnedmodel.model.SkinningBone;
import zombie.core.skinnedmodel.model.SkinningData;
import zombie.inventory.types.HandWeapon;

/**
 * The other players in the vehicle a viewer sits in, who in first person are seen in their seats.
 *
 * The game never draws anyone in a vehicle and leaves them standing in its animations, so here they
 * are given the game's own animation of someone sat on a chair while the matrices they are drawn with
 * are made, and then put back as they were: nothing but the picture has them sitting. Whoever is at the
 * wheel has their hands brought to it, and whoever aims a weapon keeps the game's pose from the waist up.
 */
final class Riders {
    private Riders() {}

    /** The game's animation of someone sitting on a chair with nothing in their hands. */
    private static final String SITTING = "Bob_SatChair";
    /** The game's skeleton hangs the thighs on Bip01_Spine, so the lowest joint with nothing of the legs on it is the next one up. */
    private static final String WAIST = "Bip01_Spine1", NECK = "Bip01_Neck";
    private static final String[][] ARMS = {{"Bip01_R_UpperArm", "Bip01_R_Forearm", "Bip01_R_Hand"}, {"Bip01_L_UpperArm", "Bip01_L_Forearm", "Bip01_L_Hand"}};
    /** Of each hand, the joint its middle fingers begin at. */
    private static final String[] KNUCKLES = {"Bip01_R_Finger1", "Bip01_L_Finger1"};
    /**
     * The size a rider is drawn at against someone on foot, and how far the head is raised over the
     * eye of the seat, in tiles. The game's vehicles are small for its people: at their own size, with
     * the head where the eye is, they sat a thigh's thickness inside the cushion.
     */
    private static final float SMALLER = 0.87f, RAISED = 0.05f;
    /** Tiles to a unit of a rider's model. */
    static final float SCALE = Characters.CHARACTER_SCALE * SMALLER;
    /** Where the head's joint is from the eye of the seat, behind it and below it, in tiles. */
    static final float JOINT_BEHIND = ViewCamera.EYES_AHEAD * SMALLER, JOINT_BELOW = ViewCamera.EYES_ABOVE_JOINT * SMALLER - RAISED;
    /**
     * How far round the wheel's rim each hand is from its side of it and how far it goes with the wheel
     * before it slips, in radians, and how far the wrist is outside the rim and short of it, in tiles.
     */
    private static final float HAND_ROUND = 0.35f, GOES_ROUND = 0.7f, WRIST_OUTSIDE = 0.05f, WRIST_SHORT = 0.08f;

    /** The furthest a driver leans forward to reach the wheel, in radians, and the share of the arm's length it is then held out at. */
    private static final float LEANS_MOST = 0.45f, ARM_OUT = 0.98f;

    private static final String[][] LEGS = {{"Bip01_R_Thigh", "Bip01_R_Calf"}, {"Bip01_L_Thigh", "Bip01_L_Calf"}};
    /**
     * How far a rider's knees are raised and their shins stretched out ahead from how the game's animation
     * has them, in radians: a vehicle's seat is lower than a chair and longer, and the legs went through it.
     */
    private static final float KNEES_UP = 0.35f, SHINS_OUT = 0.6f;

    /** Whether a player is seen by a view as riding with its player. */
    static boolean with(View view, IsoPlayer other) {
        return Part.PEOPLE_IN_YOUR_VEHICLE.on() && view.ride.seated && view.firstPerson.active() && other != view.player() && !(other instanceof IsoAnimal)
                && other.getVehicle() != null && other.getVehicle() == view.ride.sat && !other.isInvisible();
    }

    /**
     * Whether a player is a view's own, sat in a vehicle and seen through a headset, where a look down shows whether there
     * is a body. Not while they aim a weapon out of it: the game may read where the shot starts off the pose.
     */
    static boolean self(View view, IsoPlayer other) {
        return other == view.player() && view.ride.seated && view.firstPerson.inHeadset() && view.viewModel.held == null
                && !(other.isAiming() && other.getPrimaryHandItem() instanceof HandWeapon);
    }

    /** The game's sitting animation laid out by bone. */
    private static final class Sitting {
        final Keyframe[][] frames;
        /** Whether each bone is of the body above the waist. */
        final boolean[] upper;
        float lasts;

        Sitting(AnimationClip clip, SkinningData skeleton) {
            int bones = skeleton.numBones();
            List<List<Keyframe>> byBone = new ArrayList<>();
            for (int i = 0; i < bones; i++) {
                byBone.add(new ArrayList<>());
            }
            for (Keyframe frame : clip.getKeyframes()) {
                if (frame.bone >= 0 && frame.bone < bones) {
                    byBone.get(frame.bone).add(frame);
                    lasts = Math.max(lasts, frame.time);
                }
            }
            frames = new Keyframe[bones][];
            upper = new boolean[bones];
            SkinningBone waist = skeleton.getBone(WAIST);
            for (int i = 0; i < bones; i++) {
                List<Keyframe> of = byBone.get(i);
                of.sort((a, b) -> Float.compare(a.time, b.time));
                frames[i] = of.toArray(new Keyframe[0]);
                for (SkinningBone at = skeleton.getBoneAt(i); at != null && !upper[i]; at = at.parent) {
                    upper[i] = at == waist;
                }
            }
        }
    }

    /** By the clip, which every person of a kind shares. */
    private static final Map<AnimationClip, Sitting> sittings = Collections.synchronizedMap(new IdentityHashMap<>());
    /** Where the head's joint is in the model of each skeleton sat last time it was posed. */
    private static final Map<AnimationPlayer, float[]> heads = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile boolean missingSaid;

    /** What one thread is posing, between pose and posed, and what it works with. */
    private static final class Posing {
        Ride.Rider rider;
        float steering;
        AnimationPlayer of;
        int bones;
        Vector3f[] places = {}, sizes = {};
        Quaternion[] turns = {};
        final Vector3f place = new Vector3f(), size = new Vector3f();
        final Quaternion turn = new Quaternion();
        final Matrix4f inModel = new Matrix4f();
        final BoneTurn boneTurn = new BoneTurn();
        final float[] shoulder = new float[3], elbow = new float[3], wrist = new float[3], to = new float[3], bend = new float[3], way = new float[4];
    }

    private static final ThreadLocal<Posing> posings = ThreadLocal.withInitial(Posing::new);

    /** Whether a skeleton is of someone a viewer rides with, whom pose sits down later in the same update. */
    static boolean riding(AnimationPlayer animation) {
        Posing p = posings.get();
        p.rider = null;
        if (!(animation.getIsoGameCharacter() instanceof IsoPlayer player)) {
            return false;
        }
        for (int i = 0; i < View.COUNT && p.rider == null; i++) {
            View view = View.of(i);
            if (view != null && view.ride.seated) {
                List<Ride.Rider> riders = view.ride.riders;
                for (int at = 0; at < riders.size(); at++) {
                    if (riders.get(at).who() == player) {
                        p.rider = riders.get(at);
                        p.steering = view.ride.steering;
                    }
                }
            }
        }
        if (p.rider == null) {
            heads.remove(animation);
        }
        return p.rider != null;
    }

    /** Sits down the rider riding has just found, with every other bone posed and the head not yet turned. False for anyone else. */
    static boolean pose(AnimationPlayer animation) {
        Posing p = posings.get();
        Ride.Rider rider = p.rider;
        if (rider == null) {
            return false;
        }
        p.rider = null;
        SkinningData skeleton = animation.getSkinningData();
        AnimationClip clip = skeleton.animationClips.get(SITTING);
        SkinningBone head = skeleton.getBone(ModelHead.HEAD);
        if (clip == null || head == null) {
            if (!missingSaid) {
                missingSaid = true;
                Log.info("the people in your vehicle are not drawn: the game has no " + (clip == null ? SITTING + " animation loaded" : ModelHead.HEAD + " bone") + " for them");
            }
            return true;
        }
        Sitting sitting = sittings.get(clip);
        if (sitting == null) {
            sitting = new Sitting(clip, skeleton);
            sittings.put(clip, sitting);
        }
        keep(p, animation, sitting.frames.length);
        // Seated where the animation starts, so the breathing in it moves the head and not the seat.
        float[] joint = heads.get(animation);
        if (joint == null) {
            sit(p, animation, sitting, 0f, false);
            joint = new float[3];
            joint(p, animation, head, joint);
            heads.put(animation, joint);
        }
        sit(p, animation, sitting, sitting.lasts > 0f ? (float) (System.nanoTime() / 1e9 % sitting.lasts) : 0f, rider.armed());
        for (String[] leg : LEGS) {
            SkinningBone thigh = skeleton.getBone(leg[0]), calf = skeleton.getBone(leg[1]);
            if (thigh != null && calf != null) {
                p.boneTurn.turn(animation, thigh, (float) Math.sin(KNEES_UP / 2), 0f, 0f, (float) Math.cos(KNEES_UP / 2));
                p.boneTurn.turn(animation, calf, (float) Math.sin(SHINS_OUT / 2), 0f, 0f, (float) Math.cos(SHINS_OUT / 2));
            }
        }
        // The viewer's own arms on the wheel are the mod's, from where the shoulders are sat back in the seat (CabinArms).
        if (rider.driving() && !rider.armed() && !(rider.self() && Own.arms())) {
            holdTheWheel(p, animation, skeleton, joint, Cabins.wheelTurn(p.steering));
        }
        return true;
    }

    /** Called once the matrices the model is drawn with are made: puts back what pose changed. */
    static void posed(AnimationPlayer animation) {
        Posing p = posings.get();
        if (p.of != animation) {
            return;
        }
        p.of = null;
        for (int i = 0; i < p.bones; i++) {
            animation.getBoneTransformAt(i).set(p.places[i], p.turns[i], p.sizes[i]);
        }
    }

    /** Where the head's joint of a skeleton pose has sat is in its model, into out. False for one that is not sitting. */
    static boolean head(AnimationPlayer animation, float[] out) {
        float[] joint = animation == null ? null : heads.get(animation);
        if (joint == null) {
            return false;
        }
        System.arraycopy(joint, 0, out, 0, 3);
        return true;
    }

    private static void keep(Posing p, AnimationPlayer animation, int bones) {
        if (p.places.length < bones) {
            p.places = new Vector3f[bones];
            p.sizes = new Vector3f[bones];
            p.turns = new Quaternion[bones];
            for (int i = 0; i < bones; i++) {
                p.places[i] = new Vector3f();
                p.sizes[i] = new Vector3f();
                p.turns[i] = new Quaternion();
            }
        }
        for (int i = 0; i < bones; i++) {
            animation.getBoneTransformAt(i).getPRS(p.places[i], p.turns[i], p.sizes[i]);
        }
        p.bones = bones;
        p.of = animation;
    }

    private static void sit(Posing p, AnimationPlayer animation, Sitting sitting, float time, boolean fromTheWaistDown) {
        for (int bone = 0; bone < sitting.frames.length; bone++) {
            Keyframe[] frames = sitting.frames[bone];
            if (frames.length == 0) {
                continue;
            }
            if (fromTheWaistDown && sitting.upper[bone]) {
                animation.getBoneTransformAt(bone).set(p.places[bone], p.turns[bone], p.sizes[bone]);
                continue;
            }
            int next = 0;
            while (next < frames.length - 1 && frames[next].time < time) {
                next++;
            }
            Keyframe b = frames[next], a = frames[Math.max(next - 1, 0)];
            float share = b.time > a.time ? Math.clamp((time - a.time) / (b.time - a.time), 0f, 1f) : 1f;
            p.place.x = mix(a.position.x, b.position.x, share);
            p.place.y = mix(a.position.y, b.position.y, share);
            p.place.z = mix(a.position.z, b.position.z, share);
            p.size.x = mix(a.scale.x, b.scale.x, share);
            p.size.y = mix(a.scale.y, b.scale.y, share);
            p.size.z = mix(a.scale.z, b.scale.z, share);
            Quaternion q = a.rotation, r = b.rotation;
            float sign = q.x * r.x + q.y * r.y + q.z * r.z + q.w * r.w < 0f ? -1f : 1f;
            float x = mix(q.x, r.x * sign, share), y = mix(q.y, r.y * sign, share), z = mix(q.z, r.z * sign, share), w = mix(q.w, r.w * sign, share);
            float length = (float) Math.sqrt(x * x + y * y + z * z + w * w);
            p.turn.set(x / length, y / length, z / length, w / length);
            animation.getBoneTransformAt(bone).set(p.place, p.turn, p.size);
        }
    }

    private static float mix(float a, float b, float share) {
        return a + (b - a) * share;
    }

    private static void joint(Posing p, AnimationPlayer animation, SkinningBone bone, float[] out) {
        animation.getBoneModelTransform(bone.index, p.inModel);
        HelperFunctions.getPosition(p.inModel, p.place);
        out[0] = p.place.x;
        out[1] = p.place.y;
        out[2] = p.place.z;
    }

    /** Brings both hands to the rim of the wheel, which stands from the eye of the driver as the mod's interiors have it. */
    private static void holdTheWheel(Posing p, AnimationPlayer animation, SkinningData skeleton, float[] head, float turned) {
        leanToTheWheel(p, animation, skeleton, head);
        for (String[] names : ARMS) {
            SkinningBone upper = skeleton.getBone(names[0]), fore = skeleton.getBone(names[1]), hand = skeleton.getBone(names[2]);
            if (upper == null || fore == null || hand == null) {
                return;
            }
            joint(p, animation, upper, p.shoulder);
            joint(p, animation, fore, p.elbow);
            joint(p, animation, hand, p.wrist);
            boolean right = names == ARMS[0];
            // Which side of the model is its right is read off its own shoulder.
            float side = Math.signum(p.shoulder[0] - head[0]);
            onTheRim(head, side, right ? turned : -turned, p.to);
            p.bend[0] = side * 0.5f;
            p.bend[1] = -1f;
            p.bend[2] = 0f;
            float[] elbow = bent(p.shoulder, p.elbow, p.wrist, p.to, p.bend);
            between(p.shoulder, p.elbow, p.shoulder, elbow, p.way);
            p.boneTurn.turn(animation, upper, p.way[0], p.way[1], p.way[2], p.way[3]);
            joint(p, animation, fore, p.elbow);
            joint(p, animation, hand, p.wrist);
            between(p.elbow, p.wrist, p.elbow, p.to, p.way);
            p.boneTurn.turn(animation, fore, p.way[0], p.way[1], p.way[2], p.way[3]);
            SkinningBone knuckle = skeleton.getBone(KNUCKLES[right ? 0 : 1]);
            if (knuckle != null) {
                // The back of the hand runs on along the column, over the rim.
                joint(p, animation, hand, p.wrist);
                joint(p, animation, knuckle, p.elbow);
                p.to[0] = p.wrist[0] - side * 0.12f;
                p.to[1] = p.wrist[1] + Cabins.COLUMN_UP;
                p.to[2] = p.wrist[2] - Cabins.COLUMN_AHEAD;
                between(p.wrist, p.elbow, p.wrist, p.to, p.way);
                p.boneTurn.turn(animation, hand, p.way[0], p.way[1], p.way[2], p.way[3]);
            }
        }
    }

    /** Leans a driver whose arms are too short for the wheel forward from the waist until they reach it, the face still to the road. */
    private static void leanToTheWheel(Posing p, AnimationPlayer animation, SkinningData skeleton, float[] head) {
        SkinningBone waist = skeleton.getBone(WAIST), neck = skeleton.getBone(NECK);
        SkinningBone upper = skeleton.getBone(ARMS[0][0]), fore = skeleton.getBone(ARMS[0][1]), hand = skeleton.getBone(ARMS[0][2]);
        if (waist == null || neck == null || upper == null || fore == null || hand == null) {
            return;
        }
        joint(p, animation, upper, p.shoulder);
        joint(p, animation, fore, p.elbow);
        joint(p, animation, hand, p.wrist);
        double arm = apart(p.shoulder, p.elbow) + apart(p.elbow, p.wrist);
        onTheRim(head, Math.signum(p.shoulder[0] - head[0]), 0f, p.to);
        joint(p, animation, waist, p.elbow);
        float lean = lean(p.elbow, p.shoulder, p.to, arm * ARM_OUT);
        if (lean == 0f) {
            return;
        }
        // The model's front is towards -z, so a turn of less than nothing about x takes its top forward.
        float sin = (float) Math.sin(lean / 2), cos = (float) Math.cos(lean / 2);
        p.boneTurn.turn(animation, waist, -sin, 0f, 0f, cos);
        p.boneTurn.turn(animation, neck, sin, 0f, 0f, cos);
    }

    /** How far forward a body turns about its waist for a shoulder to come within reach of a place before it, in radians, 0 where it already is. */
    static float lean(float[] waist, float[] shoulder, float[] to, double reach) {
        double aside = to[0] - shoulder[0], up = to[1] - shoulder[1];
        double ahead = Math.sqrt(Math.max(reach * reach - aside * aside - up * up, 0));
        double lacks = shoulder[2] - to[2] - ahead, tall = shoulder[1] - waist[1];
        return lacks <= 0 ? 0f : (float) Math.min(Math.asin(Math.min(lacks / tall, 1)), LEANS_MOST);
    }

    /**
     * Where a wrist is with its hand on the rim, in the model, whose up is y and whose front is
     * towards -z.
     *
     * @param head how the head's joint stands in the model
     * @param side which way along x the hand's own side is, 1 or -1
     * @param down how far round the wheel is turned that takes this hand down, in radians
     */
    static void onTheRim(float[] head, float side, float down, float[] out) {
        float round = HAND_ROUND - Math.clamp(down, -GOES_ROUND, GOES_ROUND), scale = SCALE;
        float aside = Cabins.WHEEL_RADIUS * (float) Math.cos(round) + WRIST_OUTSIDE, up = Cabins.WHEEL_RADIUS * (float) Math.sin(round);
        // The rim's own up is square to the column.
        float ahead = JOINT_BEHIND + Cabins.EYE_BEHIND - Cabins.COLUMN_UP * up - Cabins.COLUMN_AHEAD * WRIST_SHORT;
        float high = JOINT_BELOW - Cabins.EYE_ABOVE + Cabins.COLUMN_AHEAD * up - Cabins.COLUMN_UP * WRIST_SHORT;
        out[0] = head[0] + side * aside / scale;
        out[1] = head[1] + high / scale;
        out[2] = head[2] - ahead / scale;
    }

    /**
     * Where the elbow goes for the wrist to be at to, bent towards bend, the arm as long as it is. Where
     * the arm does not reach, to is brought in along the line from the shoulder to where it does.
     */
    static float[] bent(float[] shoulder, float[] elbow, float[] wrist, float[] to, float[] bend) {
        double upper = apart(shoulder, elbow), fore = apart(elbow, wrist), far = apart(shoulder, to);
        double reach = Math.clamp(far, Math.abs(upper - fore) * 1.01, (upper + fore) * 0.995);
        double[] along = new double[3];
        double dot = 0;
        for (int i = 0; i < 3; i++) {
            along[i] = (to[i] - shoulder[i]) / far;
            to[i] = (float) (shoulder[i] + along[i] * reach);
            dot += along[i] * bend[i];
        }
        double[] off = new double[3];
        double size = 0;
        for (int i = 0; i < 3; i++) {
            off[i] = bend[i] - along[i] * dot;
            size += off[i] * off[i];
        }
        size = Math.sqrt(size);
        double down = (upper * upper - fore * fore + reach * reach) / (2 * reach), out = Math.sqrt(Math.max(upper * upper - down * down, 0));
        float[] at = new float[3];
        for (int i = 0; i < 3; i++) {
            at[i] = (float) (shoulder[i] + along[i] * down + off[i] / size * out);
        }
        return at;
    }

    private static double apart(float[] a, float[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** The shortest turn, as a unit quaternion x, y, z, w, that takes the way from a to b to the way from c to d. */
    static void between(float[] a, float[] b, float[] c, float[] d, float[] out) {
        double first = apart(a, b), second = apart(c, d);
        double ax = (b[0] - a[0]) / first, ay = (b[1] - a[1]) / first, az = (b[2] - a[2]) / first;
        double bx = (d[0] - c[0]) / second, by = (d[1] - c[1]) / second, bz = (d[2] - c[2]) / second;
        double x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx, w = 1 + ax * bx + ay * by + az * bz;
        double size = Math.sqrt(x * x + y * y + z * z + w * w);
        out[0] = (float) (x / size);
        out[1] = (float) (y / size);
        out[2] = (float) (z / size);
        out[3] = (float) (w / size);
    }

    /**
     * The matrix, by columns, that stands a model sat by pose in a seat, from the place the seat is
     * counted from.
     *
     * @param axes  the vehicle's ahead, its side and its up in the world
     * @param ahead where the eye of someone in the seat is along each of the three, in tiles
     * @param head  where the head's joint is in the model
     * @param size  the size the model itself is drawn at, over SCALE
     */
    static void seat(float[] axes, float ahead, float aside, float above, float[] head, float size, float[] out) {
        float fromJoint = ahead - JOINT_BEHIND, joint = above - JOINT_BELOW;
        for (int i = 0; i < 3; i++) {
            int next = (i + 1) % 3, last = (i + 2) % 3;
            // The model's up is the vehicle's and its back is against the way the vehicle faces; its side is square to both.
            out[i] = (axes[next] * axes[6 + last] - axes[last] * axes[6 + next]) * SCALE;
            out[4 + i] = axes[6 + i] * SCALE;
            out[8 + i] = -axes[i] * SCALE;
            out[12 + i] = axes[i] * fromJoint + axes[3 + i] * aside + axes[6 + i] * joint
                    - (out[i] * head[0] + out[4 + i] * head[1] + out[8 + i] * head[2]) * size;
        }
        out[3] = out[7] = out[11] = 0f;
        out[15] = 1f;
    }

    /**
     * Where a shoulder of a model stood by seat is from the eye of its seat: ahead, left and up, in tiles.
     *
     * @param head     where the head's joint is in the model
     * @param shoulder where the shoulder is in the model, times size
     */
    static void shoulderFromEye(float[] head, float[] shoulder, float size, boolean left, float[] out) {
        out[0] = -JOINT_BEHIND - (shoulder[2] - head[2] * size) * SCALE;
        out[1] = Math.abs(shoulder[0] - head[0] * size) * (left ? SCALE : -SCALE);
        out[2] = -JOINT_BELOW + (shoulder[1] - head[1] * size) * SCALE;
    }

    /**
     * Whether a view out of a seat faces so far behind that the viewer's own body is not drawn: the eye is at a face
     * that is not there, and past the shoulder it looks into the open neck.
     *
     * @param axes the vehicle's ahead, aside and above in the world, three numbers each: it may lie on its roof
     * @param was  what this said of the frame before: it takes a few degrees more to change
     */
    static boolean looksBehind(ViewCamera.Pose camera, float[] axes, boolean was) {
        float forwardAbove = along(camera.forwardX, camera.forwardY, camera.forwardUp, axes, 6), upAbove = along(camera.upX, camera.upY, camera.upUp, axes, 6);
        // The heading within the vehicle, which straight up and straight down only the view's up still tells.
        float ahead = along(camera.forwardX, camera.forwardY, camera.forwardUp, axes, 0) * upAbove - along(camera.upX, camera.upY, camera.upUp, axes, 0) * forwardAbove;
        float aside = along(camera.forwardX, camera.forwardY, camera.forwardUp, axes, 3) * upAbove - along(camera.upX, camera.upY, camera.upUp, axes, 3) * forwardAbove;
        return ahead < (was ? BEHIND_UNTIL : BEHIND_FROM) * Math.hypot(ahead, aside);
    }

    private static float along(float x, float y, float up, float[] axes, int axis) {
        return x * axes[axis] + y * axes[axis + 1] + up * axes[axis + 2];
    }

    /** The cosines of 100 degrees and of 90. */
    private static final float BEHIND_FROM = -0.174f, BEHIND_UNTIL = 0f;

    /** Called as a save or a server is left. */
    static void forget() {
        heads.clear();
    }
}
