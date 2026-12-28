package com.cameraunlock.zomboid;

import java.util.Locale;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Quaternion;
import org.lwjgl.util.vector.Vector3f;
import zombie.characters.IsoGameCharacter;
import zombie.characters.IsoPlayer;
import zombie.core.skinnedmodel.HelperFunctions;
import zombie.core.skinnedmodel.animation.AnimationPlayer;
import zombie.core.skinnedmodel.model.SkinningBone;
import zombie.core.skinnedmodel.model.SkinningData;

/**
 * The character's own head, turned as the player's is. In the game's own view
 * it is there to be seen. In first person it is what a mirror, a window and
 * the character's shadow show.
 *
 * The game poses a skeleton in steps: every bone from the animations, then the
 * spine twisted towards the aim, then the whole made into the matrices the
 * model is drawn with. The head is turned between the last two. A bone is kept
 * as a place, a turn and a size in its parent, and turned about its own joint
 * only its turn changes. Once the matrices are made the
 * two bones are put back as the animations had them, so nothing but the
 * picture has the turn. The game mixes each new pose with the bones as the
 * last frame left them whenever the animations playing weigh less than one
 * between them, as they do going from one to the next: a turn left in would be
 * turned again on top of itself every frame of that, and the arms hang from
 * the neck.
 *
 * Seen from outside, the neck takes part of the turn and the head the rest.
 * Seen from the eye the head's joint takes all of it: a neck that bends brings
 * the skin of the collar with it, into what the viewer sees of their own chest
 * looking down, while what turns with the head alone stays as near the eye as
 * the head is, and that near nothing of the viewer's own body is drawn.
 * Neither turns further than a neck does.
 */
public final class ModelHead {
    final View view;

    ModelHead(View view) {
        this.view = view;
    }

    static final String NECK = "Bip01_Neck", HEAD = "Bip01_Head";
    /** How much of the turn the neck takes, seen from outside. The head's joint, which rides on it, takes what is left. */
    static final float NECK_SHARE = 0.4f;
    private static final float MOST_YAW = (float) Math.toRadians(80), MOST_UP = (float) Math.toRadians(50),
            MOST_DOWN = (float) Math.toRadians(45), MOST_ROLL = (float) Math.toRadians(35);

    /** How far the character leans from the waist to point a gun up or down. */
    static final float MOST_LEAN_UP = (float) Math.toRadians(50), MOST_LEAN_DOWN = (float) Math.toRadians(45);
    /** The bone the arms, the neck and the head all hang from, over the hips and the legs. */
    private static final String WAIST = "Bip01_Spine1";
    /** The time constant the head turns to the look by and the gun is raised and lowered by, in seconds. */
    private static final float TURNS_IN = 0.09f;
    /** How far off the way the body faces a look is before the head begins to give up on it, and where it has given up, in radians. */
    static final float GIVES_UP_FROM = (float) Math.toRadians(100), GIVEN_UP_AT = (float) Math.toRadians(140);

    private final BoneTurn leanTurn = new BoneTurn();
    private final Vector3f waistPlace = new Vector3f(), waistSize = new Vector3f();
    private final Quaternion waistTurn = new Quaternion();
    private AnimationPlayer leant;
    private int waist;
    /** The look the head is turned to, off the way the body faces and up, how much of it is taken, and how far the gun is raised. */
    private float lookYaw, lookPitch, looks, lean;
    private long posedAt;
    private final float[] ahead = new float[3];
    /** The lean the skeleton is posed with now, the way over the ground it is up along, and where the waist is from the feet in the world, in tiles. */
    private float leaning, leanX, leanY;
    private final float[] waistAt = new float[3], held = new float[3];
    private final HeadTurn headTurn = new HeadTurn();
    private final Matrix4f inModel = new Matrix4f();
    private final Vector3f joint = new Vector3f();
    private final Vector3f tracedPlace = new Vector3f(), tracedScale = new Vector3f();
    private final Quaternion tracedTurn = new Quaternion();
    /**
     * For the trace: the least and the most each bone was turned in its parent as the game
     * left it, since the last line. The animations hold both within a few degrees. A turn
     * of the mod's that the game had mixed back into its pose would show here.
     */
    private float neckLeast = Float.MAX_VALUE, neckMost, topLeast = Float.MAX_VALUE, topMost;
    private static boolean gapSaid, bonesSaid;
    private long said;
    /**
     * How high the joint of the player's head stood above their feet when they were last
     * posed, in the model's own measure, or not a number before the first pose. Written by
     * the thread that poses and read by the one that draws.
     */
    volatile float jointUp = Float.NaN;

    private final Matrix4f cameraHead = new Matrix4f();
    private final Vector3f cameraJoint = new Vector3f();

    /**
     * Where the eye is from the feet, in the world, into out, as the game's animation has the
     * head's joint, followed through two eases in the body's own axes, so the bob and sway of
     * each step are taken out and a crouch or a sit still moves the eye, and held where it is
     * while the eased joint stays within HELD of it. False where the character is not posed.
     */
    boolean eyeOffset(IsoPlayer player, float yaw, float seconds, float[] out) {
        AnimationPlayer animation = player.getAnimationPlayer();
        if (animation == null || !animation.isReady()) {
            return false;
        }
        SkinningBone head = animation.getSkinningData().getBone(HEAD);
        if (head == null) {
            return false;
        }
        animation.getBoneModelTransform(head.index, cameraHead);
        HelperFunctions.getPosition(cameraHead, cameraJoint);
        boolean follow = steadyFor != player;
        steadyFor = player;
        steady(0, cameraJoint.x, follow, seconds);
        steady(1, cameraJoint.y, follow, seconds);
        steady(2, cameraJoint.z, follow, seconds);
        ViewCamera.eyeOffset(heldJoint[0], heldJoint[1], heldJoint[2], animation.getRenderedAngle(), yaw, out);
        return true;
    }

    /**
     * The time constant of each of the two eases the joint is followed through. A walk bobs the head about twice a second, which two of these leave a seventh of.
     */
    private static final float STEADY_SECONDS = 0.2f;
    /**
     * How far the eased joint moves from where the eye holds it before the eye goes with it, in
     * the model's measure: 0.003 tiles in the world. Standing idle the animation sways the head
     * over about 0.0015 tiles, which is no movement anyone sees and only made the ground at the
     * feet shimmer by a fraction of a dot; a crouch or a sit moves it a hundred times as far and
     * more. A tracker's head moves the eye on its own, and nothing of the animation's sway is put
     * to it.
     */
    static final float HELD = 0.003f / Characters.CHARACTER_SCALE;
    private final float[] steadyNear = new float[3], steadyJoint = new float[3], heldJoint = new float[3];

    private void steady(int axis, float joint, boolean follow, float seconds) {
        if (follow) {
            steadyNear[axis] = joint;
            steadyJoint[axis] = joint;
            heldJoint[axis] = joint;
        } else {
            steadyNear[axis] = ViewModelMath.ease(steadyNear[axis], joint, seconds, STEADY_SECONDS);
            steadyJoint[axis] = ViewModelMath.ease(steadyJoint[axis], steadyNear[axis], seconds, STEADY_SECONDS);
            heldJoint[axis] = held(heldJoint[axis], steadyJoint[axis]);
        }
    }

    /** Where the eye holds the joint once it has eased to steady: still while steady is within HELD of held, and then HELD behind it. */
    static float held(float held, float steady) {
        return Math.clamp(held, steady - HELD, steady + HELD);
    }
    private IsoPlayer steadyFor;

    /**
     * The head as the game's animation last posed it, before the player's own head turn is put
     * in, kept by the thread that poses for the one that builds the frame: the bones themselves
     * hold the turn between pose and posed, and are being written while they are read.
     */
    private final Object posedLock = new Object();
    private final float[] posedHead = new float[12];
    private AnimationPlayer posedFor;
    private float posedAngle;
    private final Matrix4f untouched = new Matrix4f();

    /**
     * The head as the game's animation has it, the player's own head turn not in it: its turn in
     * the model, column after column, into turn, and where its joint is from the feet in the
     * world, in tiles, into joint. The character is the view's player, or the zombie their
     * corpse rose as (FirstPerson.risenOf).
     *
     * @return the angle the body is drawn at, or not a number before this character's skeleton is first posed
     */
    float head(IsoGameCharacter character, float[] turn, float[] joint) {
        float bodyAngle;
        float x, y, z;
        synchronized (posedLock) {
            if (posedFor == null || posedFor != character.getAnimationPlayer()) {
                return Float.NaN;
            }
            System.arraycopy(posedHead, 0, turn, 0, 9);
            x = posedHead[9];
            y = posedHead[10];
            z = posedHead[11];
            bodyAngle = posedAngle;
        }
        float c = (float) Math.cos(bodyAngle + Math.PI) * Characters.CHARACTER_SCALE;
        float s = (float) Math.sin(bodyAngle + Math.PI) * Characters.CHARACTER_SCALE;
        joint[0] = c * x + s * z;
        joint[1] = s * x - c * z;
        joint[2] = y * Characters.CHARACTER_SCALE;
        return bodyAngle;
    }

    /** Whether head has the character's head as posed: false until its skeleton is first posed. */
    boolean posed(IsoGameCharacter character) {
        synchronized (posedLock) {
            return posedFor != null && posedFor == character.getAnimationPlayer();
        }
    }

    /** Keeps the head as posed, for head: see posedHead. */
    private void keepPosed(AnimationPlayer animation, SkinningBone top) {
        animation.getBoneModelTransform(top.index, untouched);
        synchronized (posedLock) {
            // The game's matrices are kept transposed, the place in m03, m13 and m23 (HelperFunctions.getPosition): a bone's own x axis is m00, m10, m20.
            posedHead[0] = untouched.m00;
            posedHead[1] = untouched.m10;
            posedHead[2] = untouched.m20;
            posedHead[3] = untouched.m01;
            posedHead[4] = untouched.m11;
            posedHead[5] = untouched.m21;
            posedHead[6] = untouched.m02;
            posedHead[7] = untouched.m12;
            posedHead[8] = untouched.m22;
            posedHead[9] = untouched.m03;
            posedHead[10] = untouched.m13;
            posedHead[11] = untouched.m23;
            posedFor = animation;
            posedAngle = animation.getRenderedAngle();
        }
    }

    /** Called from AnimationPlayer.updateAnimation_StandardAnimation once the bones are posed and the spine is twisted. */
    public void pose(AnimationPlayer animation) {
        IsoPlayer player = view.player();
        if (player == null) {
            return;
        }
        // Once the dead player's corpse has risen the eye is the zombie's head, which is kept as posed and turned by nothing.
        IsoGameCharacter risen = player.isDead() ? player.getReanimatedCorpse() : null;
        if (risen != null) {
            SkinningBone top = risen.getAnimationPlayer() == animation ? animation.getSkinningData().getBone(HEAD) : null;
            if (top != null) {
                keepPosed(animation, top);
            }
            return;
        }
        if (player.getAnimationPlayer() != animation) {
            return;
        }
        SkinningData skeleton = animation.getSkinningData();
        SkinningBone neck = skeleton.getBone(NECK), top = skeleton.getBone(HEAD);
        if (neck == null || top == null || neck.parent == null) {
            if (!bonesSaid) {
                bonesSaid = true;
                Log.info("the character's head is not turned: its skeleton has no " + NECK + " under a parent and " + HEAD);
            }
            return;
        }
        keepPosed(animation, top);
        long now = System.nanoTime();
        float seconds = Math.min((now - posedAt) / 1e9f, 0.25f);
        posedAt = now;
        lean(animation, skeleton, player, seconds);
        turnTo(animation, top, player, seconds);
        float[] head = player.isDead() ? null : view.headTracking.headTurn();
        if (head != null || looks > 0f) {
            float neckShare = view.firstPerson.seenFromTheEye() ? 0f : NECK_SHARE;
            if (FirstPerson.TRACE) {
                animation.getBoneTransformAt(neck.index).getPRS(tracedPlace, tracedTurn, tracedScale);
                float neckAngle = angle(tracedTurn);
                animation.getBoneTransformAt(top.index).getPRS(tracedPlace, tracedTurn, tracedScale);
                float topAngle = angle(tracedTurn);
                neckLeast = Math.min(neckLeast, neckAngle);
                neckMost = Math.max(neckMost, neckAngle);
                topLeast = Math.min(topLeast, topAngle);
                topMost = Math.max(topMost, topAngle);
            }
            float yaw = head == null ? 0f : head[0], pitch = head == null ? 0f : head[1], roll = head == null ? 0f : head[2];
            // What the head has to be turned from the way the animations have it facing, with the player's own turn on top.
            headTurn.turn(animation, neck, top, yaw + looks * wrapped(lookYaw - aheadYaw), pitch + looks * (lookPitch - aheadPitch), roll,
                    looks * aheadYaw, neckShare);
        }
        animation.getBoneModelTransform(top.index, inModel);
        HelperFunctions.getPosition(inModel, joint);
        jointUp = joint.y;
        if (FirstPerson.TRACE && System.nanoTime() - said > 1_000_000_000L) {
            said = System.nanoTime();
            Log.info(String.format(Locale.ROOT, "head joint in the model at (%.3f, %.3f, %.3f)", joint.x, joint.y, joint.z)
                    + (neckLeast > neckMost ? ", head not turned" : String.format(Locale.ROOT, ", as the game left them the neck"
                            + " turned %.1f to %.1f degrees in its parent and the head %.1f to %.1f", neckLeast, neckMost, topLeast, topMost)));
            neckLeast = Float.MAX_VALUE;
            neckMost = 0f;
            topLeast = Float.MAX_VALUE;
            topMost = 0f;
        }
    }

    private float aheadYaw, aheadPitch;

    /** Leans the body from the waist so a gun the game's animation holds level points up or down with the aim. */
    private void lean(AnimationPlayer animation, SkinningData skeleton, IsoPlayer player, float seconds) {
        leaning = 0f;
        boolean leans = Part.GUN_FOLLOWS_AIM.on() && view.firstPerson.gunIsTheCharacters(player);
        float wanted = leans ? Math.clamp(view.firstPerson.aimPitch(), -MOST_LEAN_DOWN, MOST_LEAN_UP) : 0f;
        // At something on the ground close by the game's own animation points the gun down.
        if (wanted < 0f && "true".equalsIgnoreCase(player.GetVariable("AimFloorAnim"))) {
            wanted = 0f;
        }
        lean = ViewModelMath.ease(lean, wanted, seconds, TURNS_IN);
        SkinningBone bone = Math.abs(lean) < 1e-3f ? null : skeleton.getBone(WAIST);
        if (bone == null || bone.parent == null) {
            return;
        }
        waist = bone.index;
        animation.getBoneTransformAt(waist).getPRS(waistPlace, waistTurn, waistSize);
        leant = animation;
        float aim = view.firstPerson.aimYaw();
        HitFlinch.toModel(animation.getRenderedAngle(), (float) Math.cos(aim), (float) Math.sin(aim), 0f, 1f, ahead);
        leaning = lean;
        leanX = (float) Math.cos(aim);
        leanY = (float) Math.sin(aim);
        animation.getBoneModelTransform(waist, inModel);
        HelperFunctions.getPosition(inModel, joint);
        float c = (float) Math.cos(animation.getRenderedAngle() + Math.PI) * Characters.CHARACTER_SCALE;
        float s = (float) Math.sin(animation.getRenderedAngle() + Math.PI) * Characters.CHARACTER_SCALE;
        waistAt[0] = c * joint.x + s * joint.z;
        waistAt[1] = s * joint.x - c * joint.z;
        waistAt[2] = joint.y * Characters.CHARACTER_SCALE;
        // About the way across the aim, which is the way ahead crossed with straight up.
        float sin = (float) Math.sin(lean / 2f);
        leanTurn.turn(animation, bone, -ahead[2] * sin, 0f, ahead[0] * sin, (float) Math.cos(lean / 2f));
    }

    /**
     * Puts the muzzle the game found on the posed skeleton back where the game's own animation has it: the lean is for
     * the picture, and would otherwise move where a shot starts.
     */
    void unlean(IsoPlayer player, zombie.iso.Vector3 muzzle) {
        if (leaning == 0f) {
            return;
        }
        float x = player.getX() + waistAt[0], y = player.getY() + waistAt[1], z = player.getZ() + waistAt[2] / ViewCamera.LEVEL_HEIGHT;
        held[0] = muzzle.x - x;
        held[1] = muzzle.y - y;
        held[2] = (muzzle.z - z) * ViewCamera.LEVEL_HEIGHT;
        turnUp(held, leanX, leanY, -leaning);
        muzzle.x = x + held[0];
        muzzle.y = y + held[1];
        muzzle.z = z + held[2] / ViewCamera.LEVEL_HEIGHT;
    }

    /** Turns a way in the world, in tiles, up by an angle along a way over the ground of length 1. */
    static void turnUp(float[] way, float alongX, float alongY, float angle) {
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        float along = way[0] * alongX + way[1] * alongY, moved = along * c - way[2] * s - along;
        way[0] += moved * alongX;
        way[1] += moved * alongY;
        way[2] = along * s + way[2] * c;
    }

    /** Works out how far the player looks from the way the body faces, and which way the animations have the head facing. */
    private void turnTo(AnimationPlayer animation, SkinningBone top, IsoPlayer player, float seconds) {
        boolean follows = Part.HEAD_FOLLOWS_LOOK.on() && view.firstPerson.headLooks(player);
        float share = 0f;
        if (follows) {
            float yaw = view.firstPerson.aimYaw();
            HitFlinch.toModel(animation.getRenderedAngle(), (float) Math.cos(yaw), (float) Math.sin(yaw), 0f, 1f, ahead);
            float off = yawOf(ahead[0], ahead[2]);
            share = taken(off);
            lookYaw = ViewModelMath.ease(lookYaw, Math.clamp(off, -MOST_YAW, MOST_YAW), seconds, TURNS_IN);
            lookPitch = ViewModelMath.ease(lookPitch, Math.clamp(view.firstPerson.aimPitch(), -MOST_DOWN, MOST_UP), seconds, TURNS_IN);
        }
        looks = ViewModelMath.ease(looks, share, seconds, TURNS_IN);
        if (looks < 1e-3f) {
            looks = 0f;
            return;
        }
        animation.getBoneModelTransform(top.index, inModel);
        float[] in = BodyLed.FORWARD_IN_HEAD;
        float x = inModel.m00 * in[0] + inModel.m01 * in[1] + inModel.m02 * in[2], y = inModel.m10 * in[0] + inModel.m11 * in[1] + inModel.m12 * in[2];
        float z = inModel.m20 * in[0] + inModel.m21 * in[1] + inModel.m22 * in[2];
        aheadYaw = yawOf(x, z);
        aheadPitch = (float) Math.atan2(y, Math.hypot(x, z));
    }

    /** How far to the right of the way the model faces, its own -z, a way in the model is, in radians: its right is its -x. */
    static float yawOf(float x, float z) {
        return (float) Math.atan2(-x, -z);
    }

    /** How much of a look that far off the way the body faces the head takes: all of one ahead or to the side, and none of one behind. */
    static float taken(float off) {
        float t = Math.clamp((GIVEN_UP_AT - Math.abs(off)) / (GIVEN_UP_AT - GIVES_UP_FROM), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float wrapped(float angle) {
        return (float) Math.IEEEremainder(angle, 2 * Math.PI);
    }

    private float angle(Quaternion turn) {
        return (float) Math.toDegrees(2.0 * Math.acos(Math.min(1f, Math.abs(turn.w))));
    }

    /** Called from AnimationPlayer.updateAnimation_StandardAnimation once the matrices the model is drawn with are made. */
    public void posed(AnimationPlayer animation) {
        headTurn.putBack(animation);
        if (leant == animation) {
            leant = null;
            animation.getBoneTransformAt(waist).set(waistPlace, waistTurn, waistSize);
        }
    }

    /** Says once why the head is not turned on this build of the game, if it is not. */
    static void sayGap() {
        if (!gapSaid) {
            gapSaid = true;
            String gap = Agent.modelHeadGap();
            if (gap != null) {
                Log.info("the character's head is not turned with the player's: " + gap);
            }
        }
    }

    /**
     * Turns a posed head by the tracker's yaw, pitch and roll in radians, held to what a neck does,
     * the neck taking neckShare of it and the head's joint the rest.
     */
    static void turnHead(BoneTurn boneTurn, AnimationPlayer animation, SkinningBone neck, SkinningBone top, float yaw, float pitch, float roll,
            float neckShare) {
        turnHead(boneTurn, animation, neck, top, yaw, pitch, roll, 0f, neckShare);
    }

    /** The same, pitch and roll being about the way {@code facing} to the right of the model's own, in radians. */
    static void turnHead(BoneTurn boneTurn, AnimationPlayer animation, SkinningBone neck, SkinningBone top, float yaw, float pitch, float roll,
            float facing, float neckShare) {
        yaw = Math.clamp(yaw, -MOST_YAW, MOST_YAW);
        pitch = Math.clamp(pitch, -MOST_DOWN, MOST_UP);
        roll = Math.clamp(roll, -MOST_ROLL, MOST_ROLL);
        if (neckShare > 0f) {
            turn(boneTurn, animation, neck, yaw * neckShare, pitch * neckShare, roll * neckShare, facing);
        }
        turn(boneTurn, animation, top, yaw * (1f - neckShare), pitch * (1f - neckShare), roll * (1f - neckShare), facing);
    }

    /** Turns one bone about its own joint, in the model's axes: yaw about straight up, then pitch about the turned side, then roll about the way the head then faces. */
    private static void turn(BoneTurn boneTurn, AnimationPlayer animation, SkinningBone bone, float yaw, float pitch, float roll, float facing) {
        float sy = (float) Math.sin((yaw + facing) / 2f), cy = (float) Math.cos((yaw + facing) / 2f);
        float sx = (float) Math.sin(pitch / 2f), cx = (float) Math.cos(pitch / 2f);
        // The tracker's roll is positive tilting to the left, which about the model's forward axis is a negative turn.
        float sz = (float) Math.sin(-roll / 2f), cz = (float) Math.cos(roll / 2f);
        float w = cy * cx, x = cy * sx, y = sy * cx, z = -sy * sx;
        float rx = cz * x + y * sz, ry = cz * y - x * sz, rz = w * sz + cz * z, rw = w * cz - z * sz;
        // First of all the way it faces is turned to straight ahead, which the yaw then turns back.
        float sf = (float) Math.sin(-facing / 2f), cf = (float) Math.cos(facing / 2f);
        boneTurn.turn(animation, bone, rx * cf - rz * sf, ry * cf + rw * sf, rz * cf + rx * sf, rw * cf - ry * sf);
    }
}
