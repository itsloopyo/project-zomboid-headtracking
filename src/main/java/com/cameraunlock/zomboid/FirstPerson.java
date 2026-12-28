package com.cameraunlock.zomboid;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3f;
import se.krka.kahlua.vm.KahluaTable;
import zombie.inventory.types.HandWeapon;
import zombie.GameTime;
import zombie.ai.State;
import zombie.ai.states.ClimbOverFenceState;
import zombie.ai.states.ClimbOverWallState;
import zombie.ai.states.ClimbThroughWindowState;
import zombie.ai.states.PlayerFallDownState;
import zombie.ai.states.PlayerGetUpState;
import zombie.ai.states.PlayerHitReactionPVPState;
import zombie.ai.states.PlayerHitReactionState;
import zombie.ai.states.PlayerKnockedDown;
import zombie.ai.states.PlayerOnGroundState;
import zombie.characters.CharacterJoypadAxis2dBinding;
import zombie.characters.IsoGameCharacter;
import zombie.characters.IsoZombie;
import zombie.characters.IsoPlayer;
import zombie.characters.animals.IsoAnimal;
import zombie.core.Core;
import zombie.core.PerformanceSettings;
import zombie.core.Translator;
import zombie.core.physics.WorldSimulation;
import zombie.core.SpriteRenderer;
import zombie.core.opengl.RenderThread;
import zombie.input.AimingReticle;
import zombie.input.GameKeyboard;
import zombie.input.Mouse;
import zombie.iso.IsoCamera;
import zombie.iso.IsoCell;
import zombie.iso.IsoChunk;
import zombie.iso.IsoChunkMap;
import zombie.iso.IsoMetaGrid;
import zombie.inventory.ItemContainer;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoMovingObject;
import zombie.iso.objects.IsoDeadBody;
import zombie.iso.objects.IsoWorldInventoryObject;
import zombie.iso.IsoObject;
import zombie.iso.IsoUtils;
import zombie.iso.IsoWorld;
import zombie.iso.PlayerCamera;
import zombie.iso.Vector2;
import zombie.iso.objects.IsoTree;
import zombie.scripting.objects.VehicleScript;
import zombie.ui.TextManager;
import zombie.ui.UIFont;
import zombie.vehicles.BaseVehicle;

/**
 * The first-person view: whether it is on, where it looks, and the places
 * it meets the game.
 *
 * Switching between the two views flies the camera from the one to the other:
 * see Flight. The view is played in once the camera has landed at the eye, and
 * until then the game is played as it is in its own view.
 *
 * The game keeps running exactly as it does in its own view. Its world render
 * still runs every frame, so everything that render keeps up to date (what has
 * been seen, what the cursor is over) stays as it was, and the first-person
 * picture is drawn over the result. The mouse turns the view; the game's cursor
 * is held on the ground ahead of the character along the view, so the game's
 * own aim, which runs from the character to the cursor, is the view direction.
 * The movement keys are turned so that forward is where the view faces. Head
 * tracking turns and moves the picture alone, and the game's reticle is drawn
 * where the aim meets the world in that picture.
 *
 * Everything here runs on the game's logic thread, but for coversTheGamesView,
 * which the render thread asks as well.
 */
public final class FirstPerson {
    final View view;

    FirstPerson(View view) {
        this.view = view;
        // Player 1's view is made as the first save is drawn, so it says what went wrong with the file since the game started; a player who joins later hears only of what comes after.
        troublesSaid = view.index == 0 ? 0 : Config.troubles();
        pointersFloor = (x, y) -> pointersLevel * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift(x, y, pointersLevel);
    }

    /** The player's level this frame, and the floor of it the homing pointers stand over, kept so a frame makes no new one. */
    private int pointersLevel;
    private final Homing.FloorUp pointersFloor;

    /** How long the name of a graphics mode, picture style or aim mode just gone to stays on the screen. */
    private static final long SAID_FOR_NANOS = 2_500_000_000L;
    /** How long a line saying why first person is off stays: long enough to read a sentence and the log's name. */
    private static final long REFUSAL_FOR_NANOS = 8_000_000_000L;
    private static final String FAILED = "First person stopped after an error and stays off until the game restarts. " + Log.FILE_NAME + " says why";
    /** How long a save that loads in the game's own view says which key turns first person on. */
    private static final long HINT_FOR_NANOS = 10_000_000_000L;
    private String hint;
    private long hintAt;
    /** The hint said after the first, and when: HINT_GAP_NANOS after the first goes. */
    private String laterHint;
    private long laterHintAt;
    /** Whether the hint said is the later one. */
    private boolean hintIsLater;
    /** A save loaded in first person: its hints are said once the view has landed, not under "getting ready". */
    private boolean hintsOnLanding;
    private static final long HINT_GAP_NANOS = 3_000_000_000L;
    private long saidAt;
    private long saidFor;
    private String said;
    /** The step of VideoMemory's the screen has said. */
    private int memoryStepSaid;
    /** What this frame's world pass left for the text pass to write, or null. */
    private String shown;
    /** How far off the overhead camera stands, in tiles: far enough that the picture has next to no perspective. */
    private static final float OVERHEAD_AWAY = 6000f;
    private static final float OVERHEAD_YAW = (float) (-0.75 * Math.PI), OVERHEAD_PITCH = (float) Math.toRadians(-30);
    /** How far ahead on the ground the torch's beam meets it in the overhead view, in tiles: held level, as the eye looks, it lit walls at chest height and next to none of the ground. */
    private static final float OVERHEAD_BEAM_LANDS = 4f;
    private boolean overhead;
    /** The overhead view is asked to be the mod's and is the game's until what it is drawn with is made. */
    private boolean overheadWaited;
    private int overheadSaid;
    private final ViewCamera.Pose overheadView = new ViewCamera.Pose(), standingView = new ViewCamera.Pose();
    /** What the overhead camera last took in above and below the place it looks at, in tiles. */
    private float overheadHalfHigh;
    /** Where on the player's floor the game's window through trees is (CanopyWindow), and the pointer's while aiming. */
    private float canopyX, canopyY, canopyAimX, canopyAimY;
    private boolean canopyAimed;
    /** The trees the game draws see-through: each one's square and how much of it the game draws, three floats a tree. */
    private final float[] canopyFaded = new float[3 * CanopyWindow.TREES];
    private int canopyFadedCount;
    private final float[] onFloor = new float[2], maskAt = new float[2];
    /** How many faded trees were left out this frame for want of room, and whether that has been logged. */
    private int canopyOver;
    private boolean canopyOverSaid;
    private final ViewCamera.Pose flightView = new ViewCamera.Pose();
    /**
     * How near the eye the camera is when the viewer stops being one of the people in the
     * picture and becomes the one it is seen by: the distance their own head is cut away within.
     */
    private static final float OWN_FROM = 0.3f;
    /** How far from the eye a camera pushed in to it has to get again for the picture to be seen from behind once more. */
    private static final float BEHIND_AGAIN = 0.45f;
    /** How far the third person pivot is kept off a wall between it and the character, in tiles. */
    private static final float PIVOT_MARGIN = 0.05f;
    /** The name the game stores its inventory key under. */
    private static final String INVENTORY_BINDING = "Toggle Inventory";
    private static final int ESCAPE_KEY = 1;
    /**
     * The middle mouse button, a click of which brings the pointer out and the next puts it
     * back. Nothing in the game's default bindings uses it, and every letter key is taken.
     */
    private static final int POINT_BUTTON = 2;
    private boolean pointButtonWasDown, aimButtonWasDown;
    private static final int AIM_BUTTON = 1;
    /** How long after the aim button is let go the game may still be opening what it opens on a right click. */
    private static final long AFTER_AIM_NANOS = 400_000_000L;
    private long aimedAt = Long.MIN_VALUE / 2;

    /** A frame longer than this is a hitch, and taking it whole would snap the zoom to its target. */
    private static final float MAX_FRAME_SECONDS = 0.25f;
    static final float PITCH_LIMIT = (float) Math.toRadians(89);
    private final Vector2 stick = new Vector2();
    /** How far ahead of the character the game's cursor is held, in tiles. */
    private static final float CURSOR_DISTANCE = 3f;
    /** The direction the forward key moves the character in the game's own view: up the screen. */
    private static final float STOCK_FORWARD_YAW = (float) Math.toRadians(-135);
    /** The movement keys ask for a way that is not ahead of the view: sideways or back. */
    private boolean movingAside;

    /** Whether the character is being walked sideways or backwards from the way the view faces. */
    boolean movingAside() {
        return movingAside && lookCaptured();
    }

    /** The cosine of the angle between the way the movement keys ask for and the view: 1 ahead, -1 straight back. */
    private float keysAhead = 1f;
    /** Whether the movement keys ask for a way the view faces: ahead, or ahead and to one side. */
    private boolean walkingAhead;

    float keysAhead() {
        return keysAhead;
    }

    /** The way the movement keys last asked the character to go, in world axes, a unit vector. */
    private float keysWayX = 1f, keysWayY;

    /** The cosine of the angle between a way in world axes, a unit vector, and the way the movement keys ask for. */
    float alongTheKeys(float x, float y) {
        return x * keysWayX + y * keysWayY;
    }

    /** Whether the character is being walked the way the view faces, or ahead and to one side of it. */
    boolean walkingAhead() {
        return walkingAhead && lookCaptured();
    }

    private static final float EYE_HEIGHT_STANDING = 1.6f;
    private static final float EYE_HEIGHT_SNEAKING = 1.1f;
    private static final float EYE_HEIGHT_SITTING = 0.9f;
    /** The eye goes from one of those heights to another over a few of these, where set at once the whole picture cut half a tile in a frame. */
    private static final float EYE_HEIGHT_SECONDS = 0.1f;
    private float eyeHigh;
    private final double[] eye = new double[3];
    private final double[] ledEye = new double[2];
    private final float[] headOffset = new float[3];
    private final float[] headTurn = new float[9], headJoint = new float[3], ledTilt = new float[9];
    /** The clean view as the mouse has it this frame, before the head takes any of it: the aim is made from it. */
    private final ViewCamera.Pose mouseView = new ViewCamera.Pose();
    /** Where the tracked view's eye is from the aim's, and the flying camera's: see ViewCamera.between. */
    private final float[] eyeFromAim = new float[3], flightFromAim = new float[3];
    /** Whether the game's own animation has the body this frame: see BodyLed. */
    private boolean bodyLeads;
    /** Whether the whole view is the head's while the game's animation has the body, and the mouse turns nothing. */
    private boolean bodyWhole;
    /** The character the body led last frame was, so a new one after a death starts with the mouse's view. */
    private IsoPlayer ledPlayer;
    /** The zombie the dead player's corpse rose as, found again each frame in lead: see risenOf. */
    private IsoZombie risen;
    /** That zombie's id on the last frame, or -1 while there was none, for the log. */
    private int risenId = -1;
    static final boolean TRACE = Boolean.getBoolean("cameraunlock.zomboid.trace");
    private static final long TRACE_INTERVAL_NANOS = 1_000_000_000L;

    /** The view the player has asked for. The camera may still be on its way there. */
    private volatile boolean on;
    /**
     * The mod's view asked for is third person, drawn from behind the character: see
     * ThirdPerson. Kept while the camera flies home from there, so it sets off from behind.
     */
    private volatile boolean behind;
    /** While behind: the view asked for is the over the shoulder one, third person with the camera closer in and over the right shoulder. */
    private boolean shoulder;
    /** The next switch to the mod's view from the game's own goes to third person, or over the shoulder: the view a save loads in. */
    private boolean behindOnSwitch, shoulderOnSwitch;
    /**
     * First person was asked for while Project Viewpoint's view was on: it is mixed in at the eye
     * over Viewpoint's picture, and Viewpoint's view is switched off once it covers it.
     */
    private boolean overViewpoint;
    /** The camera is at the eye, and the view is played in. */
    private volatile boolean landed;
    /** The last frame was drawn from the eye or as near it as makes no difference: the viewer's own body was drawn as their own. */
    private boolean fromTheEye;
    private boolean wasRiding;
    /** The way the vehicle the player is in faced on the last frame. */
    private float rideHeading;
    /** The look as the camera behind a vehicle last left it: one that has moved since is the player's, who has looked round. */
    private float chasedYaw = Float.NaN, chasedPitch = Float.NaN;
    private long lookedNanos;
    /** The view is played in, the game is running and the character is alive. */
    private boolean active;
    private boolean lookCaptured;
    /** Whether a frame of the picture has been queued since its targets were last given back. */
    private boolean pictureUp;
    /** Logic frames in a row with no player at this view's number. */
    private int goneFor;
    private final PointerMode pointer = new PointerMode();
    /** The inventory and loot panels kept open with the look (InventoryStaysOpen), and the loot panel following it. */
    private final KeptPanels keptPanels = new KeptPanels();
    private final LootFollow lootFollow = new LootFollow();
    /** Whether the look had the mouse last frame, so the game's panels are let go of it once as it takes it (Panels.letGoOfMouse). */
    private boolean mouseLookedLastFrame;
    /**
     * Leaving for the main menu stops the frames with the look still marked as captured, and
     * the game goes on reading its keys there.
     */
    private static final long CAPTURE_LASTS_NANOS = 500_000_000L;
    private long lastFrameNanos;
    /** How long a frame takes, smoothed over a few dozen. */
    private float frameSeconds = 1f / 60f;
    private float yaw;
    private float pitch;

    /**
     * How the picture is keeping up, said whoever is playing: a report of a slow game is of no
     * use without the frame time, the memory in use and the size of the scene. Once soon after
     * the view comes on and then once a minute, so that an evening's play leaves a log the
     * other lines can still be found in.
     */
    private static final long PACE_FIRST_NANOS = 5_000_000_000L;
    private static final long PACE_EVERY_NANOS = TRACE ? PACE_FIRST_NANOS : 60_000_000_000L;
    private long paceWait = PACE_FIRST_NANOS;
    private long paceSince, paceWorst;
    private int paceFrames;
    /**
     * How the game keeps up from a vehicle's seat, said in whichever view it is driven in, the
     * mod's first person, the isometric view or Project Viewpoint's, so a drive in each can be
     * set side by side. Every ten seconds of play in the seat, in a development build only.
     */
    private static final long RIDE_PACE_NANOS = 10_000_000_000L;
    private long rideSince, rideWorst;
    private int rideFrames;
    private float rideFastest;
    /** With tracing on, the memory the logic thread took for the picture since the last pace line. */
    private long paceBuiltBytes;
    private WorldScene.Frame paceScene;
    /** A frame this long is a hitch the player feels: the log says what the frame before it built and drew. */
    private static final long LONG_FRAME_NANOS = 100_000_000L;
    /** A PC that draws every frame that slowly would write a line a frame, and each line is a write to disk: one a second, with how many went unsaid. */
    private static final long LONG_FRAME_LOG_INTERVAL_NANOS = 1_000_000_000L;
    private long longFrameLoggedNanos = System.nanoTime() - LONG_FRAME_LOG_INTERVAL_NANOS;
    private int longFramesUnsaid;
    private boolean haveRawX, haveRawY;
    private int lastRawX, lastRawY;
    private int cursorX, cursorY;

    /** Where the reticle is drawn when the aim point is not in the picture: off the screen. */
    private static final int RETICLE_HIDDEN = -100_000;

    /** The last picture's place in a VR headset, while one shows the world for both eyes and the view is played in with nothing over it. */
    private final Headset.Frame headset = new Headset.Frame();
    /** Whether this frame is drawn for the headset's eyes. */
    private boolean inHeadset;

    boolean inHeadset() {
        return inHeadset;
    }

    private final HeadsetRoom.Steady steady = new HeadsetRoom.Steady();
    /** The way the headset's room faces: the aim turns freely in it, and takes it along from the edge of the view. */
    private float roomYaw;
    private final float[] headsetTurn = new float[3], leaned = new float[3], aimedPlace = new float[3];
    /** How much further than the head has leaned the walls are looked for: it goes on leaning before the frame is drawn. */
    private static final float LEANS_ON = 0.15f;

    private final ViewCamera.Pose cleanView = new ViewCamera.Pose();
    private final ViewCamera.Pose trackedView = new ViewCamera.Pose();
    /** The view the picture is drawn from, as the last frame had it: the tracked eye in first person, the camera behind the character in third. */
    private final ViewCamera.Pose pictureView = new ViewCamera.Pose();
    /**
     * Third person's cameras: the clean one, which the aim meets the world from and which has
     * nothing of the head in it, the one the picture is drawn from, and the way they both look.
     */
    private final ViewCamera.Pose behindClean = new ViewCamera.Pose(), behindView = new ViewCamera.Pose(), behindLook = new ViewCamera.Pose();
    private final ThirdPerson thirdPerson = new ThirdPerson();
    /** The map third person's camera is held off the walls of, and its middle traced along: kept apart from the aim's, whose line of fire the game's hit list reads. */
    private final WorldQuery behindWorld = new WorldQuery();
    private final ThirdPerson.Walls behindWalls = behindWorld::roomForTheCamera;
    /** Where the aim's eye is from third person's camera, for the build. */
    private final float[] behindFromAim = new float[3];
    /** Whether this frame's picture is drawn from the camera behind the character, who is then one of the people in it. */
    private boolean pictureBehind;
    /** The yaw the game's cursor is held ahead of the character along: the view's in first person, the aim's in third. */
    private float cursorYaw, cursorPitch;
    /**
     * The aim: the clean view from where the shot starts, which is the clean eye moved by
     * whatever of a lean the weapon has. The weapon is drawn in this view and the shot is
     * traced from it.
     */
    private final ViewCamera.Pose aimView = new ViewCamera.Pose();
    private final HitPart onBone = new HitPart();
    private final WorldQuery world = new WorldQuery();
    private final float[] ndc = new float[2];
    private int reticleX, reticleY;
    private float shotDistance;
    /**
     * The line from the eye the picture is drawn from through the reticle, set with it: the
     * Interact key acts on, and the picture outlines, what is drawn under the reticle. Only its
     * eye and its forward are set, and only while reticleOnScreen.
     */
    private final ViewCamera.Pose reticleLine = new ViewCamera.Pose();
    private boolean reticleOnScreen;
    /**
     * Whether the reticle falls inside the picture. An aim near the eye with the head turned far
     * from it projects in front of the eye but far off the edge, and is still reticleOnScreen.
     */
    private boolean reticleInPicture;

    private final Vector2 forward = new Vector2();
    private final Stride stride = new Stride();
    /** A read of the mouse this soon after the look takes it may be of a cursor the window has just moved, not of the hand. */
    private static final long LOOK_SETTLES_NANOS = 150_000_000L;
    private long capturedNanos;
    private boolean wasCaptured;
    /** For the line said a second after a landing: when it was, and what the mouse has turned the view by since, in all and the most in one read. */
    private long landedNanos;
    private boolean landingSaid = true;
    private float mouseTurned;
    private int mouseMost;
    private final Vector2 drawn = new Vector2();
    private final Vector2 traceAim = new Vector2();
    private float traceMoveX, traceMoveY;
    private long lastTrace;


    boolean isOn() {
        return on;
    }

    /** The way the aim goes across the ground: from behind the character it is turned onto what the middle of the picture shows. */
    float aimYaw() {
        return inThirdPerson() ? cursorYaw : yaw;
    }

    /** The same up from level: see aimYaw. */
    float aimPitch() {
        return inThirdPerson() ? cursorPitch : pitch;
    }

    /** Whether the player's character stands free for its head to be turned to what the player looks at: see ModelHead. */
    boolean headLooks(IsoPlayer player) {
        return on && landed && !bodyLeads && player.getVehicle() == null && !player.isAsleep() && !player.isDead();
    }

    /** Whether the character aims a gun as the game animates it, for the gun to be pointed up or down with the aim: see ModelHead. */
    boolean gunIsTheCharacters(IsoPlayer player) {
        return headLooks(player) && player.isAiming() && player.getPrimaryHandItem() instanceof HandWeapon weapon && weapon.isAimedFirearm()
                && (behind || ViewModel.leftToTheCharacter(player));
    }

    /**
     * Whether third person is the view asked for: the character turns to the way it is moved and
     * is seen from behind, and everything else is first person's.
     */
    boolean inThirdPerson() {
        return on && behind;
    }

    /** Whether first person is on or asked for and being made ready. */
    boolean wanted() {
        return on || gettingReady;
    }

    /** Whether the viewer's own body is being drawn as it is seen from their own eye. */
    boolean seenFromTheEye() {
        return fromTheEye;
    }

    /** Whether the picture is drawing the game's own view, with the camera at rest there. */
    boolean overhead() {
        return overhead && !on && view.flight.home();
    }

    /** The clean view direction: where the mouse has turned the view, with nothing else mixed in. */
    float yaw() {
        return yaw;
    }

    float pitch() {
        return pitch;
    }

    /** The clean aim as the last frame drawn had it: where a shot is aimed from and which way, in the picture's units. */
    ViewCamera.Pose aimView() {
        return aimView;
    }

    /** Whether the mouse is turning the view, for what the game asks between frames. */
    boolean lookCaptured() {
        return lookCaptured && System.nanoTime() - lastFrameNanos < CAPTURE_LASTS_NANOS;
    }

    /** Whether the game's animation has the body this frame, as the view last found. */
    boolean ledByBody() {
        return bodyLeads;
    }

    /** Whether the first person view is being played in, with the mouse turning the view or out as a pointer. */
    boolean active() {
        return active && System.nanoTime() - lastFrameNanos < CAPTURE_LASTS_NANOS;
    }

    void setLook(float newYaw, float newPitch) {
        // Turning one way all session would otherwise grow the yaw until a float no longer
        // holds a pixel's worth of turn.
        yaw = (float) Math.IEEEremainder(newYaw, 2 * Math.PI);
        pitch = Math.clamp(newPitch, -PITCH_LIMIT, behind ? ThirdPerson.PITCH_UP : PITCH_LIMIT);
    }

    /**
     * First person has been asked for and what it is drawn with is being made. It is made while
     * the save loads (whileLoading) and in the first frames of play, a piece a frame, and kept
     * until the save is left, so the key finds it made: this is for a key pressed before that
     * is done, or after the graphics mode has asked for more. Made on the frame of the switch
     * it held that frame for seconds.
     */
    private boolean gettingReady;
    private long readySince;
    /** Whether the view holds anything on the graphics card that letting go would give back. */
    private boolean held;
    /** A PC on which the making and the rehearsal take longer than this goes on to first person without the rest of them. */
    private static final long READY_WITHIN_NANOS = 4_000_000_000L;
    /** How long from being asked for first person waits for the far land round the eye, in all: without it the picture ends at the loaded map in fog. */
    private static final long FAR_WITHIN_NANOS = FarLand.waitNanos(20_000L);

    /**
     * Whether this player's view at load (Tracking.firstPersonRemembered) is still to be put back:
     * from a save's start, or a player's joining, to the first frame first person is allowed or the
     * key is pressed.
     */
    private boolean viewAtLoadOwed = true;
    /**
     * Whether the player was in a vehicle at the last frame first person was allowed, and whether
     * getting in switched the view, for FirstPersonInVehicles. Only a view switched for the vehicle
     * is switched back on getting out: one the key chose stays.
     */
    private boolean wasInVehicle, switchedForVehicle;
    /** How many of Config's troubles with CameraUnlock.ini this view has said. */
    private int troublesSaid;

    void toggle() {
        IsoPlayer player = view.player();
        if (!on && !gettingReady && ViewpointView.on(player)) {
            overViewpoint = true;
            Log.info(who() + "first person asked for over Project Viewpoint's view: mixed in at the eye, and Viewpoint's switched off once it covers it");
        }
        if (!on && !allowed(player)) {
            overViewpoint = false;
            Log.info(who() + "first person stays off: " + whyNot(player));
            if (player != null) {
                sayRefusal(refused());
            }
            return;
        }
        if (gettingReady) {
            gettingReady = false;
            overViewpoint = false;
            behindOnSwitch = false;
            Log.info(who() + "first person no longer asked for");
            return;
        }
        if (!on) {
            // What is made ready is what first person's graphics mode draws.
            Quality.inFirstPerson(view.index, true);
        }
        // With the picture already drawing the game's own view there is nothing left to make and the world is built.
        if (!on && (view.pipeline.unprepared() || view.pipeline.contentWaited() || !rehearsed && !overhead() || !view.worldScene.farLand.ready())) {
            gettingReady = true;
            readySince = System.nanoTime();
            Log.info(who() + "first person asked for: what it is drawn with is being made");
            return;
        }
        switchView(player);
    }

    /**
     * Called once a frame while the save's world is loaded and the game has still to begin it:
     * makes the next piece of what first person is drawn with and the land beyond the loaded
     * map round the player, so that neither waits for the first switch to first person. The
     * game's loading screen is no frame of the sprite renderer's: both go by the render
     * thread's own queue.
     *
     * @return whether shader programs are still to be made, which the save is not begun without
     */
    boolean whileLoading(IsoPlayer player) {
        if (view.pipeline.failure() != null) {
            return false;
        }
        held = true;
        view.worldScene.tendFar(player.getX(), player.getY());
        RenderThread.queueInvokeOnRenderContext(view.pipeline.HAND_FAR::render);
        if (view.pipeline.unprepared() || view.pipeline.contentWaited()) {
            RenderThread.queueInvokeOnRenderContext(view.pipeline.PREPARE::render);
        }
        return view.pipeline.shadersWaited();
    }

    /**
     * One frame of getting ready: the next piece of what the picture is drawn with, then the
     * world built once unseen, then the land beyond the loaded map round the eye, then the
     * switch. The camera sets off with the far land and its trees already there to come into
     * sight on its way down, not arriving after it has landed.
     */
    private void getReady(IsoPlayer player, long now) {
        boolean late = now - readySince > READY_WITHIN_NANOS;
        // Made on a thread of its own, the far land comes while the rest is made.
        view.worldScene.tendFar(player.getX(), player.getY());
        // Drawing the game's own view, the picture hands it to the graphics card itself.
        if (!view.characters.wanted) {
            SpriteRenderer.instance.drawGeneric(view.pipeline.HAND_FAR);
        }
        if (!late && (view.pipeline.unprepared() || view.pipeline.contentWaited())) {
            SpriteRenderer.instance.drawGeneric(view.pipeline.PREPARE);
            return;
        }
        if (!late && !rehearsed && !view.characters.wanted && !GameTime.isGamePaused() && !player.isDead()) {
            rehearse(player);
            return;
        }
        if (!late && !view.worldScene.farLand.ready()) {
            return;
        }
        int round = view.worldScene.farLand.roundTheEye();
        if (round < FarLand.ROUND && now - readySince <= FAR_WITHIN_NANOS) {
            return;
        }
        if (late) {
            Log.info(String.format(Locale.ROOT, "%sfirst person switched on after %.0f ms of getting ready, with the far land %s",
                    who(), (now - readySince) / 1e6, view.worldScene.farLand.ready() ? "all round the eye"
                            : round == FarLand.ROUND ? "round the eye and the rest of it still coming"
                            : "not yet round the eye, so the picture ends at the loaded map until it is"));
        }
        gettingReady = false;
        switchView(player);
    }

    /**
     * Gives back what the view holds that a view switched off has no use for: the world as it
     * was built, the graphics card's copy of it and the mod's own pictures. The next switch to
     * first person gets ready again, as the first of the session did. The caller hands
     * Pipeline.LET_GO to the render thread, which gives back the graphics card's share.
     */
    private void letGo() {
        held = false;
        rehearsed = false;
        view.ride.letGo();
        world.look(null, 0);
        view.worldScene.letGo();
    }

    /**
     * Called as the game leaves a save for its menu. No frame of the save comes after this, so
     * nothing would come to give anything back, and the scenes would go on naming the map the
     * game has let go of. Nor would anything come to let go of the mouse: a save can be left with
     * the look still holding it, by a server that stops or drops the player.
     */
    void leftSave() {
        owedAgain();
        SnowPrints.forget();
        WallTiles.leftSave();
        view.heldLight.forget();
        view.characters.leftSave();
        view.ride.forgetWheels();
        view.modeFade.giveBack("the save was left");
        giveBack("the save was left");
        coveredLastFrame = false;
        // The game's panels go with the save: there is nothing left to show or fold.
        keptPanels.reset();
        pointer.keepPanels(false);
        lootFollow.reset();
        mouseLookedLastFrame = false;
        hideQuickLists();
    }

    /** The view at load is owed again, and nothing is left of the vehicle the player was in or the hints of their landing. */
    private void owedAgain() {
        viewAtLoadOwed = true;
        hintsOnLanding = false;
        wasInVehicle = false;
        switchedForVehicle = false;
    }

    /** What the screen says, from now. */
    private void say(String line) {
        sayFor(line, SAID_FOR_NANOS);
    }

    /** Says why first person is off or the head is not tracked, for long enough to read. */
    private void sayRefusal(String line) {
        sayFor(line, REFUSAL_FOR_NANOS);
    }

    private void sayFor(String line, long nanos) {
        said = line;
        saidAt = System.nanoTime();
        saidFor = nanos;
    }

    /**
     * Called once a frame while there is no player at this view's number: they left the game
     * with the view on, or with what it holds still held. No frame of theirs comes again to
     * give it back, and the other view would wait on it for what the two share.
     */
    void playerGone() {
        // The render thread may have the player's last frames still to draw, from the builds giveBack
        // lets go of: it waits as long as the scene ring does before it fills a frame again.
        if (goneFor < WorldScene.SCENES) {
            goneFor++;
        } else if (on || held || pictureUp || !view.flight.home()) {
            giveBack("player " + (view.index + 1) + " is gone");
        }
        owedAgain();
        risen = null;
        view.modeFade.giveBack("player " + (view.index + 1) + " is gone");
        // After giveBack, whose rest of the head tracking marks the view as one played in.
        Tracking.gone(view.index);
        Quality.gone(view.index);
        spottingFollowsCover();
    }

    /** What the screen says when first person cannot be drawn on this PC; the log has the whole of why. */
    private static String cannotBeDrawn() {
        return GlFloor.missing() != null ? "First person needs OpenGL 3.3, which your graphics card's driver provides: update the driver. " + Log.FILE_NAME + " says what is missing"
                : "Your graphics card or its driver can't draw first person: update the driver. " + Log.FILE_NAME + " says why";
    }

    /** What the screen says when the first person key is refused for a player who is there; the log has the whole of why. */
    private String refused() {
        if (!Part.FIRST_PERSON.on()) {
            return "First person is turned off in the mod's options";
        }
        if (failure != null) {
            return FAILED;
        }
        if (patchGap() != null) {
            return "First person is off: another mod or a game update changed something it needs. " + Log.FILE_NAME + " says what";
        }
        return cannotBeDrawn();
    }

    /** What a line in the log begins with to say whose view it is of, for any player but the first. */
    private String who() {
        return view.index == 0 ? "" : "player " + (view.index + 1) + ": ";
    }

    /** Lets go of the look out of the eye, and of the mouse where the view has it. */
    private void stopLooking() {
        risen = null;
        landed = false;
        active = false;
        lookCaptured = false;
        wasCaptured = false;
        fromTheEye = false;
        view.characters.wanted = false;
        hideQuickLists();
        if (view.hasMouse()) {
            MouseGrab.wanted = false;
            MouseGrab.kept = false;
        }
    }

    /** Switches the view off where it stands and gives back all it holds, from outside any frame of its own. */
    private void giveBack(String why) {
        try {
            on = false;
            gettingReady = false;
            stopLooking();
            // No frame is open here, and the menu's first frame clears whatever the sprite renderer
            // was handed since the last one: these go by the render thread's own queue.
            if (view.hasMouse() && (MouseGrab.applied || MouseGrab.keeping)) {
                RenderThread.queueInvokeOnRenderContext(MouseGrab.DRAWER::render);
            }
            view.headTracking.rest();
            view.viewModel.rest();
            view.viewModel.leftFirstPerson();
            view.crosshair.hide();
            view.crosshair.hideSquare();
            view.crosshair.point(null);
            view.hitDirection.hide();
            view.crosshair.hideBobber();
            view.dragAim.aimed.forget();
            view.dragAim.ghost.clear();
            reticleOnScreen = false;
            view.nameTags.lookAway();
            view.hearing.rest();
            view.flight.cut(false);
            behind = false;
            shoulder = false;
            behindOnSwitch = false;
            thirdPerson.cut(false, false);
            Quality.inFirstPerson(view.index, false);
            if (pictureUp) {
                pictureUp = false;
                RenderThread.queueInvokeOnRenderContext(view.pipeline.RELEASE::render);
            }
            if (held) {
                // A fault thrown by work out on another thread is thrown once the world is let go of: the graphics card's copy goes too.
                try {
                    letGo();
                } finally {
                    RenderThread.queueInvokeOnRenderContext(view.pipeline.LET_GO::render);
                }
                Log.info(why + ": first person has let go of the map, and the render thread is asked for what the graphics card holds of it");
            }
        } catch (RuntimeException | LinkageError thrown) {
            // Thrown on, it would stop the game on its way out of the save.
            Log.error("first person could not give back what it held: " + why, thrown);
        }
    }

    private void switchView(IsoPlayer player) {
        on = !on;
        // Switched back on while the camera is still on its way home from behind, it goes back there.
        if (on && view.flight.home()) {
            behind = behindOnSwitch;
            shoulder = behind && shoulderOnSwitch;
            thirdPerson.cut(behind, shoulder);
        }
        behindOnSwitch = false;
        if (on && player.getVehicle() != null) {
            setLook(view.ride.heading(player.getVehicle()), 0f);
        } else if (on) {
            Vector2 facing = player.getForwardDirection();
            setLook((float) Math.atan2(facing.y, facing.x), 0f);
            stride.begin(traceMoveX, traceMoveY, yaw);
        }
        if (on) {
            say(Quality.said(view.index));
        }
        if (on && overViewpoint) {
            view.flight.atTheEye();
        }
        overViewpoint &= on;
        Log.info(who() + standing().name + " " + (on ? "on, " + facings(player) : "off"));
    }

    /** Which of the mod's views is asked for. */
    private ThirdPerson.Stand standing() {
        return !behind ? ThirdPerson.Stand.EYE : shoulder ? ThirdPerson.Stand.SHOULDER : ThirdPerson.Stand.BEHIND;
    }

    /** The view the first person key goes on to from this one, or null for the game's own. */
    private ThirdPerson.Stand nextStand() {
        return ThirdPerson.after(standing(), Part.THIRD_PERSON.on(), overTheShoulderOn());
    }

    /** Whether the over the shoulder view can be gone to. Its camera is third person's, and a fault in that takes both. */
    private static boolean overTheShoulderOn() {
        return Part.OVER_THE_SHOULDER.on() && !Part.THIRD_PERSON.broken();
    }

    /** Keeps which of the views behind the character a save loads in. */
    private void rememberStand(ThirdPerson.Stand stand) {
        boolean third = stand == ThirdPerson.Stand.BEHIND, over = stand == ThirdPerson.Stand.SHOULDER;
        if (Tracking.thirdPersonRemembered(view.index) != third) {
            Tracking.rememberThirdPerson(view.index, third);
        }
        if (Tracking.overTheShoulderRemembered(view.index) != over) {
            Tracking.rememberOverTheShoulder(view.index, over);
        }
    }

    /** The first patch first person needs that the game's code did not take, as the log says it, or null. */
    private static String patchGap() {
        String gap = Agent.firstPersonGap();
        if (gap == null) {
            gap = Panels.gap();
        }
        if (gap == null) {
            gap = CentreUse.gap();
        }
        return gap != null ? gap : WorldMenu.gap();
    }

    /** The ways the game has of saying which way a character faces, in degrees on the map: a landing that looks wrong is read off these. */
    private String facings(IsoPlayer player) {
        Vector2 facing = player.getForwardDirection();
        player.getAnimForwardDirection(drawn);
        return String.format(Locale.ROOT, "character facing %.0f and drawn facing %.0f",
                Math.toDegrees(Math.atan2(facing.y, facing.x)), Math.toDegrees(Math.atan2(drawn.y, drawn.x)));
    }

    private static final String FIRST_PERSON_OFF = Part.FIRST_PERSON.key + " and every FirstPersonInVehicles row are off in " + Config.FILE_NAME;

    private boolean allowed(IsoPlayer player) {
        return whyNot(player) == null;
    }

    private String whyNot(IsoPlayer player) {
        if (player == null) {
            return "no player";
        }
        if (!Part.FIRST_PERSON.on()) {
            return FIRST_PERSON_OFF;
        }
        if (!overViewpoint && ViewpointView.on(player)) {
            return "Project Viewpoint's view is on";
        }
        String gap = patchGap();
        if (gap == null) {
            gap = failure;
        }
        return gap != null ? gap : view.pipeline.failure();
    }

    /**
     * Called from IngameState.renderFrameTextInternal straight after the game has written what people said
     * over this player's finished picture. The world pass is no place for it: its screen is the zoomed one, the screen's
     * width times the game's zoom, so a middle worked out there is off to one side at any zoom but 1.
     */
    void afterWorldText(int index) {
        if (lookCaptured() && reticleOnScreen) {
            view.interactLabel.draw(reticleX, reticleY, IsoCamera.getScreenHeight(index), inHeadset);
            view.quickLoot.panel.draw(reticleX, reticleY, IsoCamera.getScreenWidth(index), IsoCamera.getScreenHeight(index));
            view.quickActions.panel.draw(reticleX, reticleY, IsoCamera.getScreenWidth(index), IsoCamera.getScreenHeight(index));
        }
        if (shown != null) {
            TextManager.instance.DrawStringCentre(UIFont.Medium, IsoCamera.getScreenWidth(index) / 2.0, IsoCamera.getScreenHeight(index) * 0.12,
                    shown, 1.0, 1.0, 1.0, 1.0);
            shown = null;
        }
    }

    /**
     * Called from IngameState.renderFrameInternal straight after the game has drawn this player's world.
     *
     * @param pressed the actions of Config's bits pressed this frame that are this view's to act on or to say
     */
    void afterWorldRender(int pressed) {
        goneFor = 0;
        long before = TRACE ? Allocation.byThisThread() : 0L;
        view.controls.frame();
        try {
            frame(pressed);
            // After the frame is built, never between the game's draw of the world and the build: the
            // development keys take zombies off the map and move the players, and the frame's figures
            // are the models the game has just drawn, whose light it gathers from the characters the
            // game holds (FigureLights.gather). A zombie taken off in between is drawn and has none.
            if (view.hasMouse()) {
                String told = DevKeys.poll();
                if (told != null) {
                    say(told);
                }
            }
            // Over the world and under what the game draws over it, as the picture before was taken.
            view.modeFade.frame(gettingReady || overheadWaited || on && view.pipeline.contentWaited());
            if (Tracking.graphicsModeOwed(view.index)) {
                view.modeFade.take();
            }
            IsoPlayer player = view.player();
            SharedHeads.send(view, player);
            if (player != null && GameTime.isGamePaused()) {
                view.hearing.whilePaused(player);
            }
            if (player != null) {
                view.hearing.listen(player, view.worldScene, System.nanoTime());
            }
            long now = System.nanoTime();
            if (laterHint != null && now >= laterHintAt) {
                hint = laterHint;
                hintIsLater = true;
                hintAt = now;
                laterHint = null;
                Log.info(who() + "the screen says: " + hint);
            }
        } catch (RuntimeException | LinkageError thrown) {
            if (failure != null || !goesOnWithout(thrown)) {
                goOff(thrown);
            }
        }
        sayWhatFaultsSwitchedOff();
        // After the catch, so a frame that throws still shows what the screen has to say, its own failure first.
        long now = System.nanoTime();
        shown = gettingReady ? "First person: getting ready" : said != null && now - saidAt < saidFor ? said
                : hint != null && now - hintAt < HINT_FOR_NANOS ? hint : null;
        spottingFollowsCover();
        if (TRACE) {
            paceBuiltBytes += Allocation.byThisThread() - before;
        }
    }

    /** Whether the picture covered the game's view at the end of the last frame: see spottingFollowsCover. */
    private boolean coveredLastFrame;

    /**
     * Hands spotting back to the game on the first frame the picture no longer covers its view,
     * however it stopped: stopLooking clears landed outside a frame too, so it is asked here, after
     * each frame and each frame with no player.
     */
    private void spottingFollowsCover() {
        boolean covering = spotsBySight();
        boolean stopped = coveredLastFrame && !covering;
        coveredLastFrame = covering;
        if (stopped) {
            view.spotting.stoppedCovering(IsoWorld.instance.currentCell);
        }
    }

    /** Why the picture can no longer be built this session, or null. */
    private String failure;
    private final Set<String> thrownAt = new HashSet<>();
    /** Where the faults the view went on after threw, each said once: see goesOnWithout. */
    private final Set<String> leftOutAt = new HashSet<>();
    private final Faults.Tally faults = new Faults.Tally();
    /** How many of the parts faults have switched off this view has said: see Faults.switchedOff. */
    private int switchedOffSaid;

    /** Switches the view off for the session after a fault in building its frame that it does not go on without. */
    private void goOff(Throwable thrown) {
        // Thrown on into the game's frame it comes again every frame, and the game's own
        // picture and panels pay for it. The view goes off for the session instead, the
        // next frame lets go of the mouse, and the log has why. The frame is still run
        // for its keys and for what it gives back, and what it throws from then on is
        // written the first time it comes from each place.
        StackTraceElement[] trace = thrown.getStackTrace();
        if (thrownAt.add(thrown.getClass().getName() + (trace.length == 0 ? "" : " at " + trace[0]))) {
            Log.error(failure == null ? "first person off: the frame could not be built"
                    : "first person is off, and its frame has thrown from another place", thrown);
        }
        if (failure == null) {
            failure = "building the picture threw " + thrown;
            sayRefusal(FAILED);
        }
        on = false;
        overhead = false;
        // A frame that throws again before it reaches them never clears these.
        stopLooking();
        if (view.hasMouse() && (MouseGrab.applied || MouseGrab.keeping)) {
            SpriteRenderer.instance.drawGeneric(MouseGrab.DRAWER);
        }
        view.flight.cut(false);
        behind = false;
        shoulder = false;
        thirdPerson.cut(false, false);
        view.hearing.rest();
    }

    /**
     * Whether the view goes on after a fault in building its frame: without the part of the mod
     * that threw, or, where the fault is no part's, without the frame, unless such faults keep
     * coming. See Faults.
     */
    private boolean goesOnWithout(Throwable thrown) {
        String off = Faults.switchOff(thrown);
        if (off != null) {
            Log.error(who() + off + " is off until the game restarts: it threw as the frame was built, and the view goes on without it", thrown);
            return true;
        }
        if (faults.tooMany(System.nanoTime())) {
            return false;
        }
        StackTraceElement[] trace = thrown.getStackTrace();
        if (leftOutAt.add(thrown.getClass().getName() + (trace.length == 0 ? "" : " at " + trace[0]))) {
            Log.error(who() + "building the frame threw, and the view goes on (said once for where it threw)", thrown);
        }
        return true;
    }

    /** Says what faults have switched off, once more of it is. */
    private void sayWhatFaultsSwitchedOff() {
        int now = Faults.switchedOff();
        if (now != switchedOffSaid) {
            switchedOffSaid = now;
            say(Faults.names() + " stopped after an error and " + (now == 1 ? "is" : "are") + " off until the game restarts. " + Log.FILE_NAME + " says why");
        }
    }

    /**
     * Says on screen how to switch to the other view, other, and after it, on a keyboard, how to
     * change the graphics quality. A key list left empty in CameraUnlock.ini has no hint.
     */
    private void sayHints(IsoPlayer player, String other, String why) {
        boolean pad = View.onController(player);
        String switchKeys = Tracking.heardKeys("FirstPersonKey"), qualityKeys = Tracking.heardKeys("CycleQualityKey");
        hintIsLater = false;
        hint = pad ? "Double-tap Back for " + other : switchKeys.isEmpty() ? null : "Press " + OptionsLayout.keys(switchKeys) + " for " + other;
        hintAt = System.nanoTime();
        Log.info(who() + why + (hint == null ? ", and no key switches the view" : ", and the screen says: " + hint));
        if (!pad && !qualityKeys.isEmpty()) {
            laterHint = "Press " + OptionsLayout.keys(qualityKeys) + " to change graphics quality. First person and isometric each have their own settings";
            laterHintAt = hintAt + HINT_FOR_NANOS + HINT_GAP_NANOS;
        }
    }

    /** The view has switched: the hint to switch it is gone, and the graphics key's own comes on soon after. */
    private void switchHintDone() {
        if (hint != null && laterHint != null) {
            laterHintAt = Math.min(laterHintAt, System.nanoTime() + HINT_GAP_NANOS);
        }
        hint = null;
    }

    /** @param pressed the actions of Config's bits pressed this frame that are this view's to act on or to say */
    private void frame(int pressed) {
        if ((pressed & Config.FIRST_PERSON) != 0) {
            viewAtLoadOwed = false;
            hintsOnLanding = false;
            switchedForVehicle = false;
            switchHintDone();
            boolean asked = on || gettingReady;
            // Tapped, the key goes on from first person to third person, over the shoulder and from there to the
            // game's own view. Held for every player, it puts each of them in or out of the mod's views as they are.
            ThirdPerson.Stand next = on && (pressed & Config.FIRST_PERSON_ALL) == 0 ? nextStand() : null;
            if (next != null) {
                behind = true;
                shoulder = next == ThirdPerson.Stand.SHOULDER;
                rememberStand(next);
                // Within the lower limit the mouse has from behind, before the camera swings out.
                setLook(yaw, pitch);
                say(next.said);
                Log.info(who() + next.name + " on");
            } else {
                if (!asked && !Part.FIRST_PERSON.on()) {
                    Tracking.applyForKey(Map.of(Part.FIRST_PERSON.key, 1.0), "the first person key");
                }
                toggle();
                if ((on || gettingReady) != asked) {
                    Tracking.rememberFirstPerson(view.index, !asked);
                }
                // Pressed again on the way out of third person, the flight turns back to it.
                if (behind) {
                    rememberStand(on ? standing() : ThirdPerson.Stand.EYE);
                }
            }
        }
        int troubles = Config.troubles();
        // Held while first person gets ready, whose line would cover it.
        if (troubles != troublesSaid && !gettingReady) {
            troublesSaid = troubles;
            say(Config.troubleSaid());
        }
        String portTrouble = gettingReady ? null : view.headTracking.takePortTrouble();
        if (portTrouble != null) {
            sayRefusal(portTrouble);
        }
        int memoryStep = VideoMemory.step();
        if (memoryStep > memoryStepSaid) {
            memoryStepSaid = memoryStep;
            say(VideoMemory.shown(memoryStep));
        }
        if ((pressed & Config.AIM_MODE) != 0) {
            say(Tracking.aimModeLabel());
        }
        if ((pressed & Config.CYCLE_QUALITY) != 0) {
            // Once the graphics key is pressed its own hint is not said again after the mode's name has gone. A mode that changes by itself leaves it.
            if (Tracking.graphicsModeOwed(view.index)) {
                if (laterHint != null) {
                    laterHint = null;
                } else if (hint != null && hintIsLater) {
                    hint = null;
                }
            }
            if (view.pipeline.failure() != null) {
                sayRefusal(cannotBeDrawn());
            } else {
                say(Quality.said(view.index));
            }
        }
        if ((pressed & Config.CYCLE_STYLE) != 0) {
            say("Style: " + Style.of(view.index).label);
        }
        if ((pressed & Config.SPLIT_SCREEN) != 0) {
            say(IsoPlayer.numPlayers == 2 ? "Split screen: " + SplitScreen.described() : "Split screen changes only with two players at the screen");
        }
        if ((pressed & Config.CYCLE_TRACKING_MODE) != 0) {
            say("Head tracking: " + Tracking.trackingModeLabel());
        }
        if ((pressed & Config.YAW_MODE) != 0) {
            say(Tracking.yawModeSaid());
        }
        // The picture draws the game's own view once what it is drawn with is made: until then that view is the game's.
        IsoPlayer player = view.player();
        // Asked once: the answer is several looks into the game's Lua, and the frame goes by one answer throughout.
        boolean allowed = allowed(player);
        if (IsoPlayer.numPlayers > 1 && HeadsetView.isUp()) {
            HeadsetView.cannotBe("more than one player is on this PC");
        }
        if (viewAtLoadOwed && allowed) {
            viewAtLoadOwed = false;
            // In a headset a save opens in first person, whatever the view was when last switched.
            boolean headsetUp = HeadsetView.isUp();
            if (!on && !gettingReady && Part.FIRST_PERSON.row() && (headsetUp || Tracking.firstPersonRemembered(view.index))) {
                shoulderOnSwitch = !headsetUp && overTheShoulderOn() && Tracking.overTheShoulderRemembered(view.index);
                behindOnSwitch = shoulderOnSwitch || !headsetUp && Part.THIRD_PERSON.on() && Tracking.thirdPersonRemembered(view.index);
                Log.info(who() + (shoulderOnSwitch ? "over the shoulder" : behindOnSwitch ? "third person" : "first person") + " was on when the view was last switched: asked for again");
                toggle();
                hintsOnLanding = on || gettingReady;
            } else if (!on && !gettingReady) {
                sayHints(player, "first person", "the save loads in the isometric view");
            }
        }
        if (allowed && (player.getVehicle() != null) != wasInVehicle) {
            wasInVehicle = !wasInVehicle;
            if (wasInVehicle && !on && !gettingReady && Tracking.firstPersonInVehicles(view.index)) {
                Log.info(who() + "got into a vehicle: first person asked for, as FirstPersonInVehicles says");
                switchHintDone();
                toggle();
                switchedForVehicle = on || gettingReady;
            } else if (!wasInVehicle && switchedForVehicle) {
                switchedForVehicle = false;
                if (on || gettingReady) {
                    Log.info(who() + "got out of the vehicle: back to the game's own view, as FirstPersonInVehicles says");
                    toggle();
                }
            }
        }
        boolean overheadAsked = !Quality.overheadPlain(view.index) && allowed;
        overhead = overheadAsked && !view.pipeline.unprepared() && !view.pipeline.contentWaited();
        overheadWaited = overheadAsked && !overhead;
        view.worldScene.level(overhead());
        rideAlong(player);
        // Seen from behind the vehicle has no dials in view, and the game's panel shows them.
        Panels.dashboard(view.index, active() && !behind && player != null && player.getVehicle() != null);
        tread(player);
        if (player != null) {
            view.regrip.update(player, view.index);
        }
        if ((on || !view.flight.home()) && !allowed) {
            if (on) {
                Log.info(who() + "first person off: " + whyNot(player));
            }
            on = false;
            overViewpoint = false;
            view.flight.cut(false);
        }
        if (on && behind && Part.THIRD_PERSON.broken()) {
            // At once, and with the file left as it is: the camera's own code threw, and the next start has third person back.
            // Nothing of the camera's is asked again: the picture is the eye's from now (see pictureView).
            Log.info(who() + standing().name + " off: it threw, back to first person");
            behind = false;
            shoulder = false;
        } else if (on && behind && !(shoulder ? Part.OVER_THE_SHOULDER : Part.THIRD_PERSON).on()) {
            Log.info(who() + standing().name + " off: " + (shoulder ? Part.OVER_THE_SHOULDER : Part.THIRD_PERSON).key + " is off in " + Config.FILE_NAME + ", back to first person");
            behind = false;
            shoulder = false;
            rememberStand(ThirdPerson.Stand.EYE);
        }
        long now = System.nanoTime();
        long frameNanos = now - lastFrameNanos;
        float sinceLastFrame = Math.min(frameNanos / 1e9f, MAX_FRAME_SECONDS);
        notePace(now, frameNanos);
        noteRide(player, now, frameNanos);
        lastFrameNanos = now;
        frameSeconds += (Math.min(sinceLastFrame, 0.1f) - frameSeconds) * 0.05f;
        if (HeadsetView.inWorld() && IsoPlayer.numPlayers == 1) {
            // No camera of the game's flies the player's eyes anywhere.
            view.flight.cut(on);
        } else {
            view.flight.advance(on, sinceLastFrame, !overhead || overViewpoint);
        }
        if (!on && view.flight.home() && behind) {
            behind = false;
            shoulder = false;
            thirdPerson.cut(false, false);
        }
        if (overViewpoint && view.flight.shown() == 1f) {
            overViewpoint = false;
            ViewpointView.leave(player);
        }
        boolean wasFirstPerson = Quality.firstPersonInEffect(view.index);
        if (view.pipeline.failure() != null) {
            Quality.undrawable();
        }
        Quality.inFirstPerson(view.index, on || gettingReady || !view.flight.home());
        if (wasFirstPerson && !Quality.firstPersonInEffect(view.index) && failure == null) {
            // Back in the isometric view, with its own graphics mode: said, so a mode not wanted there is not played on unawares.
            say(Quality.said(view.index));
        }
        boolean wasLanded = landed, landing = on && view.flight.landed();
        if (landing && !wasLanded) {
            // Before landed says the picture covers the view: a read of the light on another thread may find it covering from then on.
            view.spotting.covering();
        }
        landed = landing;
        if (landed && !wasLanded) {
            landedNanos = now;
            landingSaid = false;
            mouseTurned = 0f;
            mouseMost = 0;
            Log.info(String.format(Locale.ROOT, "first person landed looking %.0f, %s, movement keys (%.2f, %.2f), %s",
                    Math.toDegrees(yaw), facings(player), traceMoveX, traceMoveY, view.headTracking.describe()));
            stride.landed(now);
            if (hintsOnLanding) {
                hintsOnLanding = false;
                ThirdPerson.Stand next = nextStand();
                sayHints(player, next == null ? "the isometric view" : next.name, "the save loaded in " + standing().name);
            }
        } else if (!on) {
            stride.reset();
        }
        lead(player, sinceLastFrame);
        // The game stops drawing the world of a player who sleeps once their screen has faded, and with it this frame:
        // the look is let go of as the sleep begins, while frames still come to let go of the mouse.
        active = landed && !GameTime.isGamePaused() && !player.isDead() && !player.isAsleep();
        if (!landed || !view.onMouse()) {
            if (keptPanels.kept()) {
                // Out of first person the panels are the game's again, on the screen as it has them.
                keptPanels.reset();
                letGoOfPanels(false);
            }
            pointer.reset();
        } else if (active) {
            point();
        }
        lookCaptured = active && !pointer.on();
        boolean wasInHeadset = inHeadset;
        // Whatever stands over the view, a menu or a panel with the pointer out, is the game's screen, shown flat.
        inHeadset = landed && !behind && !GameTime.isGamePaused() && !pointer.on() && !player.isAsleep() && IsoPlayer.numPlayers == 1 && HeadsetView.latest(headset);
        if (inHeadset && !wasInHeadset) {
            roomYaw = yaw;
            steady.lose();
        }
        if (landed && View.onController(player)) {
            view.controls.readTriggers(player);
        }
        boolean mouseLook = lookCaptured && view.onMouse();
        if (mouseLook && !mouseLookedLastFrame) {
            Panels.letGoOfMouse();
        }
        mouseLookedLastFrame = mouseLook;
        chase(player, now, sinceLastFrame);
        // From behind the character the camera is not the head's, and turns while the game's animation has the body.
        if (lookCaptured && View.onController(player) && (!bodyWhole || behind)) {
            stickLook(player, sinceLastFrame);
        }
        if (lookCaptured && !wasCaptured) {
            capturedNanos = now;
        }
        wasCaptured = lookCaptured;
        if (!landed) {
            landingSaid = true;
        } else if (DevBuild.ON && !landingSaid && now - landedNanos > 1_000_000_000L) {
            landingSaid = true;
            Log.info(String.format(Locale.ROOT, "a second after landing: looking %.0f, %s, the mouse turned the view %.1f degrees in all and %d pixels at most in one read",
                    Math.toDegrees(yaw), facings(player), Math.toDegrees(mouseTurned), mouseMost));
        }
        boolean flown = on || !view.flight.home();
        view.characters.wanted = flown || overhead && allowed && !player.isDead();
        if (view.hasMouse()) {
            MouseGrab.wanted = lookCaptured && view.onMouse();
            MouseGrab.kept = active && pointer.on();
        }
        ModelHead.sayGap();
        NameTags.sayGap();
        Hearing.sayGap();
        Impacts.sayGap();
        fromTheEye = landed;
        if (!flown) {
            lastX = Float.NaN;
            jumpedAt = 0;
            view.fieldOfView.rest();
            boolean inGameplay = player != null && !GameTime.isGamePaused() && !player.isDead() && !HeadsetView.isUp();
            if (player == null || !ViewpointCamera.follow(player, view.headTracking, inGameplay)) {
                view.headTracking.follow(inGameplay);
            }
            view.viewModel.rest();
            view.crosshair.hide();
            view.crosshair.hideBobber();
            view.crosshair.point(null);
            view.hitDirection.hide();
            reticleOnScreen = false;
            view.nameTags.lookAway();
            view.hearing.rest();
            if (view.hasMouse() && (MouseGrab.applied || MouseGrab.keeping)) {
                SpriteRenderer.instance.drawGeneric(MouseGrab.DRAWER);
            }
            if (gettingReady && !allowed) {
                gettingReady = false;
            } else if (gettingReady) {
                getReady(player, now);
            }
            if (view.characters.wanted) {
                drawOverhead(player, sinceLastFrame);
            } else if (pictureUp) {
                pictureUp = false;
                view.worldScene.setDown();
                world.look(null, 0);
                SpriteRenderer.instance.drawGeneric(view.pipeline.RELEASE);
            }
            // Whatever loading left unmade is made in play, one piece a frame, then the world is rehearsed, the far land handed over,
            // and all of it is kept until the save is left. Off, the view is there at once when asked for. A view that cannot be
            // drawn here holds nothing, so a player who leaves has nothing to give back.
            if (view.pipeline.failure() != null) {
                return;
            }
            boolean making = !gettingReady && !view.characters.wanted && Part.FIRST_PERSON.running()
                    && (view.pipeline.unprepared() || view.pipeline.contentWaited() || view.pipeline.contentHalfMade());
            if (making) {
                SpriteRenderer.instance.drawGeneric(view.pipeline.PREPARE);
            } else if (!gettingReady && !rehearsed && !view.characters.wanted && allowed && !GameTime.isGamePaused() && !player.isDead()) {
                rehearse(player);
            }
            if (!gettingReady && allowed && !view.worldScene.farLand.ready()) {
                view.worldScene.tendFar(player.getX(), player.getY());
                if (!view.characters.wanted) {
                    SpriteRenderer.instance.drawGeneric(view.pipeline.HAND_FAR);
                }
            }
            held = true;
            return;
        }

        float zoom = Core.getInstance().getZoom(player.getIndex());
        cursorYaw = yaw;
        cursorPitch = pitch;
        float floorUp = player.getZ() * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift(player.getX(), player.getY(), player.getZ());
        float height = eyeHeight(player, sinceLastFrame);
        world.look(IsoWorld.instance.currentCell, (int) Math.floor((risen != null ? risen : player).getZ()));
        if (inHeadset) {
            height = steadied(height, sinceLastFrame);
        }
        float reach = (float) Math.hypot(headOffset[0], headOffset[1]);
        State state = player.getCurrentState();
        boolean climbing = state == ClimbOverFenceState.instance() || state == ClimbOverWallState.instance()
                || state == ClimbThroughWindowState.instance();
        float share = reach > 0f ? world.roomForTheEye(player.getX(), player.getY(), headOffset[0] / reach,
                headOffset[1] / reach, reach, Tracking.settings().collisionMargin, climbing) / reach : 1f;
        eye[0] = (double) player.getX() + headOffset[0] * share;
        eye[1] = (double) player.getY() + headOffset[1] * share;
        // A climb carries the head over the fence or through the window ahead of the feet: see roomForTheEye.
        if (!climbing) {
            world.holdOffWalls(eye, player.getX(), player.getY(), Tracking.settings().collisionMargin);
        }
        // Eased from where the last frame at the eye had it. The first of them has none before it.
        eyeHigh = landed && wasLanded ? ViewModelMath.ease(eyeHigh, height, sinceLastFrame, EYE_HEIGHT_SECONDS) : height;
        BaseVehicle vehicle = player.getVehicle();
        // Up and down a kerb as legs carry the eye, and the body seen from it with it: see KerbSteps.
        float standsUp = floorUp;
        if (landed && wasLanded && vehicle == null) {
            standsUp = view.kerbSteps.step(view.worldScene.terrain, player, player.getX(), player.getY(), player.getZ(), now);
        } else {
            view.kerbSteps.lose(player);
        }
        eye[2] = (double) standsUp + eyeHigh;
        view.ride.note(player, vehicle, floorUp, view.worldScene.terrain, eye);
        // After the ride is noted: the beam of the vehicle sat in comes from where it lies this frame.
        view.headlights.gather(view.worldScene.terrain, (float) eye[0], (float) eye[1], view.ride);
        // Nothing is aimed while the game's animation has the body: a zoom would close in on the head's view.
        boolean sightsUp = view.controls.sightsUp(player) && !bodyLeads;
        // Behind the character the sights come up over the shoulder, and nothing is zoomed: the camera comes in instead.
        // Nor is anything in a headset, where only a scope magnifies.
        view.fieldOfView.ease(sightsUp && !behind && !inHeadset, sinceLastFrame);
        // Nor do they where the character carries the weapon as the game animates it: the aim still zooms, and nothing is seen down the sights.
        boolean sightsAtTheEye = sightsUp && !behind && !ViewModel.leftToTheCharacter(player);
        // The player's own aim input, with a weapon or without, and not the game's aiming, which a melee swing also sets: a swing
        // would pull the camera onto the shoulder.
        if (!Part.THIRD_PERSON.broken()) {
            thirdPerson.advance(behind, shoulder, view.controls.playerAims(player) && vehicle == null && !bodyLeads, player.isSprinting() && vehicle == null,
                    sinceLastFrame);
        }
        // The arms are the game's own while its animation has the body: they are what fights the zombie off.
        if (bodyLeads) {
            view.viewModel.rest();
        } else {
            // Behind the character no sights come up to the eye: no scope hides the reticle and nothing blurs past the aim.
            view.viewModel.update(player, yaw, pitch, sinceLastFrame, GameTime.isGamePaused(), sightsAtTheEye, shotDistance);
        }
        ViewCamera.clean(cleanView, eye[0], eye[1], eye[2], yaw, pitch);
        // From a seat the view tips and rolls with the vehicle, as the eye does.
        if (view.ride.tilt != null) {
            ViewCamera.tilt(cleanView, view.ride.tilt);
        }
        float[] tilt = led(player, standsUp);
        // The head is in the view the camera flies to and from, so it lands on what is drawn next.
        if (inHeadset) {
            placeHead(player, vehicle);
        } else if (view.bodyLed.holding()) {
            view.headTracking.rest();
            trackedView.set(view.bodyLed.heldTracked);
        } else {
            // Behind the character no lean goes with the weapon, and no aim mode eases the head out with the sights up:
            // nothing is seen down the sights.
            view.headTracking.view(!GameTime.isGamePaused() && (!player.isDead() || bodyLeads) && !HeadsetView.isUp(), cleanView, yaw, tilt, world, sightsAtTheEye,
                    vehicle == null && Online.leanCarriesTheShot() && !bodyLeads && !behind, view.viewModel.forwardStop(), vehicle != null,
                    view.bodyLed.share() > 0f, trackedView);
        }
        // The game's beam has the clean view's heading turned by the head's share for a light, and no height: it is
        // given the height the view has with that same share, so the beam is one pose and not two.
        double beamHeading = Math.atan2(cleanView.forwardY, cleanView.forwardX) + view.headFollowLight.turn();
        float beamUp = view.headFollowLight.up(cleanView);
        float beamFlat = (float) Math.sqrt(Math.max(1f - beamUp * beamUp, 0f));
        view.carriedLight.gather(player, (float) eye[0], (float) eye[1], (float) eye[2], (float) Math.cos(beamHeading) * beamFlat, (float) Math.sin(beamHeading) * beamFlat, beamUp);
        view.heldLight.gather(player, world, (float) eye[0], (float) eye[1], cleanView.forwardX, cleanView.forwardY, vehicle != null);
        float[] carried = view.headTracking.carried();
        aimView.set(mouseView);
        aimView.moveEye(carried[0], carried[1], carried[2]);
        if (view.bodyLed.holding() || inHeadset) {
            ViewCamera.eyeFrom(aimView, trackedView, eyeFromAim);
        } else {
            // From the lean itself, not from the two places: see ViewCamera.between. Apart from
            // while the head leads, the clean view and the mouse's are the same.
            float[] alone = view.headTracking.eyeAlone();
            eyeFromAim[0] = cleanView.eyeX - mouseView.eyeX + alone[0];
            eyeFromAim[1] = cleanView.eyeY - mouseView.eyeY + alone[1];
            eyeFromAim[2] = cleanView.eyeUp - mouseView.eyeUp + alone[2];
        }
        boolean wasBehind = pictureBehind;
        pictureBehind = false;
        if (Part.THIRD_PERSON.broken()) {
            pictureView.set(trackedView);
        } else if (thirdPerson.atTheEye()) {
            thirdPerson.unplaced();
            pictureView.set(trackedView);
        } else {
            placeBehind(player, vehicle, floorUp, sinceLastFrame);
            // Nearer the eye than the viewer's own head reaches, the picture is first person's: a wall at the back has pushed the camera in.
            // Out again only past BEHIND_AGAIN, or a camera at the edge flicked between the two along a wall.
            pictureBehind = distance(behindView, trackedView) > (wasBehind || !thirdPerson.behind() ? OWN_FROM : BEHIND_AGAIN);
            pictureView.set(pictureBehind ? behindView : trackedView);
        }
        held = true;
        rehearsed = true;
        WorldScene.Frame scene = view.worldScene.next();
        scene.stands.drawn = inHeadset && !pictureBehind;
        if (scene.stands.drawn) {
            stand(vehicle, scene.stands);
        }
        SmoothMotion.Look turning = scene.place.look;
        turning.roomYaw = turning.roomPitch = turning.headRoomYaw = turning.headRoomPitch = 0f;
        if (landed) {
            if (pictureBehind) {
                buildBehind(player, scene, behindView, view.fieldOfView.tanHalfVertical(), FieldOfView.behindScale(thirdPerson.share()));
            } else {
                if (Part.PICTURES_BETWEEN_FRAMES.on() || inHeadset) {
                    howTurned(turning);
                    view.smooth.room(turning, headingOf(vehicle), System.nanoTime());
                }
                if (inHeadset) {
                    view.worldScene.shape(scene.stands.cone.aspect);
                }
                float tan = inHeadset ? scene.stands.cone.tanHalf : view.fieldOfView.tanHalfVertical();
                scene.build(player, trackedView, aimView, eyeFromAim, tan, inHeadset ? tan : FieldOfView.setTanHalfVertical(), null, false);
            }
            noteMotion(player, vehicle, scene, sinceLastFrame);
            // A frame built for where the view may turn to has more in it than the eye has seen.
            if (spotsBySight() && !turning.hasRoom()) {
                view.spotting.look(view.worldScene, scene, player, now);
            }
            view.hearing.face(trackedView, 0f, 1f);
            if (behind && !thirdPerson.atTheEye() && (vehicle == null || Ride.armedFromSeat(player)) && !bodyLeads) {
                convergeTheAim(player, scene);
            }
        } else {
            view.smooth.lose();
            view.walking.lose();
            scene.place.moves = false;
            scene.walking.moves = false;
            scene.place.look.known = false;
            scene.place.look.aslant = aslant(player);
            fly(player, scene, floorUp);
        }
        scene.round = worldRound(player, scene, now);
        paceScene = scene;
        SpriteRenderer.instance.drawGeneric(scene);
        pictureUp = true;
        placeReticle(scene);
        holdTheCursorAhead(player, zoom);
        aimDrag(player, scene);
        // Outlined in the next picture: this one was gathered before the reticle was placed.
        if (lookCaptured && vehicle == null && !bodyLeads && reticleOnScreen) {
            IsoObject found = view.centreUse.under(reticleLine, floorUp, player, IsoWorld.instance.currentCell);
            view.centreUse.mark(found);
            lookForLoot(player, found, now);
            lookForActions(player, found, now);
            label(player, found, now);
            if (keptPanels.kept() && lootFollow.looking(now)) {
                followLoot(player, found, now);
            }
        } else {
            view.centreUse.marked = Outlines.NONE;
            view.interactLabel.hide();
            hideQuickLists();
        }
        if (Online.joined()) {
            view.nameTags.look(cleanView, IsoWorld.instance.currentCell, player);
        } else {
            view.nameTags.lookAway();
        }
        // The game draws its own reticle and aim cursor while the aim is held, and nothing while
        // it is not. Seated, a weapon is in view only with its sights up, so there is no hip to mark.
        boolean gameMarks = player.isAiming() && !view.controls.turnedOnly();
        if (inHeadset) {
            view.crosshair.hide();
        } else if (reticleX != RETICLE_HIDDEN && lookCaptured && view.viewModel.held != null && player.getVehicle() == null && !gameMarks) {
            view.crosshair.show(ndc[0], ndc[1], view.viewModel.spread());
        } else if (reticleOnScreen && lookCaptured && !gameMarks) {
            view.crosshair.showDot(ndc[0], ndc[1]);
        } else {
            view.crosshair.hide();
        }
        // The shape of the picture is not known until a frame has been drawn.
        float drawnAspect = view.worldScene.drawnAspect();
        showBobber(player, scene, drawnAspect);
        pointersLevel = (int) Math.floor(player.getZ());
        view.crosshair.point(drawnAspect == 0f ? null : inHeadset
                ? Homing.pointers(player.getIndex(), panelView(), headset.panelWidth / 2f / panelShape(view.index) / headset.panelDistance, panelShape(view.index), pointersFloor)
                : Homing.pointers(player.getIndex(), pictureView, pictureTanHalf, drawnAspect, pointersFloor));
        if (drawnAspect == 0f || !landed) {
            view.hitDirection.hide();
        } else {
            view.hitDirection.look(player, own(player), pictureView, view.bodyLed.whole(),
                    inHeadset ? headset.panelWidth / 2f / headset.panelDistance : pictureTanHalf * drawnAspect, now);
        }

        if (TRACE) {
            trace(player, scene, zoom);
        }
    }

    /** How wide a bobber is drawn, in tiles, and how far over the water its middle floats. */
    private static final float BOBBER_RADIUS = 0.035f, BOBBER_FLOATS = 0.02f;
    private final float[] bobberAt = new float[2], bobberNdc = new float[2];

    /**
     * The game draws a fishing line's bobber only in its own view, where the player cannot see
     * it under this picture. It is drawn over the picture where it floats, nearer looking bigger,
     * with the line from the rod's tip to it.
     */
    private void showBobber(IsoPlayer player, WorldScene.Frame scene, float aspect) {
        if (aspect == 0f || inHeadset || !Part.FISHING_ROD.running() || !FishingAim.bobber(player, bobberAt)) {
            view.crosshair.hideBobber();
            return;
        }
        float x = bobberAt[0], y = bobberAt[1], up = view.worldScene.terrain.lift(x, y, 0f) + BOBBER_FLOATS;
        float tanHalf = scene.tanHalfFieldOfView();
        if (!ViewCamera.project(pictureView, tanHalf, aspect, x, y, up, bobberNdc)) {
            view.crosshair.hideBobber();
            return;
        }
        float dx = (float) (x - pictureView.exactX()), dy = (float) (y - pictureView.exactY()), du = (float) (up - pictureView.exactUp());
        float ahead = dx * pictureView.forwardX + dy * pictureView.forwardY + du * pictureView.forwardUp;
        float right = dx * pictureView.rightX + dy * pictureView.rightY + du * pictureView.rightUp, over = dx * pictureView.upX + dy * pictureView.upY + du * pictureView.upUp;
        view.crosshair.showBobber(bobberNdc[0], bobberNdc[1], BOBBER_RADIUS / (ahead * tanHalf) * 540f, right, over, -ahead,
                -pictureView.rightUp, -pictureView.upUp, pictureView.forwardUp, tanHalf, aspect);
    }

    /** Tiles the player can move in one frame before it is a jump across the map, after which the game loads its map round them afresh: more than a car at 250 km/h covers in a second-long frame. */
    private static final float JUMP_TILES = 100f;
    /** Where the player was on the last frame built at the eye or on the way to it, x NaN when there was none. */
    private float lastX = Float.NaN, lastY;
    /** When the player last jumped, 0 once the world round them has come since or been waited for long enough. */
    private long jumpedAt;
    /** The longest the picture stays cut to black after a jump (Pipeline.cut). */
    private static final long JUMP_WAIT_NANOS = FarLand.waitNanos(3_000L);

    /**
     * Whether the world round the eye is there to be drawn, once the frame is built: after a
     * jump, not until every chunk of the game's map within sight is loaded, the build has left
     * none in view waiting, and the far land round the eye is on the graphics card. Until then
     * the picture has holes the fog shows through and ends at the loaded map.
     */
    private boolean worldRound(IsoPlayer player, WorldScene.Frame scene, long now) {
        float x = player.getX(), y = player.getY();
        if (!Float.isNaN(lastX) && Math.hypot(x - lastX, y - lastY) > JUMP_TILES) {
            jumpedAt = now;
        }
        lastX = x;
        lastY = y;
        if (jumpedAt == 0) {
            return true;
        }
        boolean loaded = loadedInSight(player, x, y), built = scene.waiting() == 0, far = view.worldScene.farLand.roundTheEye() == FarLand.ROUND;
        if (loaded && built && far) {
            jumpedAt = 0;
            return true;
        }
        if (now - jumpedAt > JUMP_WAIT_NANOS) {
            String missing = (loaded ? "" : ", the map within sight still loading") + (built ? "" : ", chunks in view still to build")
                    + (far ? "" : ", the far land round the eye still coming");
            Log.info(String.format(Locale.ROOT, "%sthe picture comes back from black %.0f ms after a jump with %s", who(), (now - jumpedAt) / 1e6, missing.substring(2)));
            jumpedAt = 0;
            return true;
        }
        return false;
    }

    /**
     * Whether the game has loaded the chunk the player stands in and every chunk of its map round
     * them within sight, short of the map's last two rings. A chunk off the world's map is never
     * loaded (IsoChunkMap.LoadChunkForLater), and is not waited for.
     */
    private boolean loadedInSight(IsoPlayer player, float x, float y) {
        IsoChunkMap map = IsoWorld.instance.currentCell.getChunkMap(player.getIndex());
        IsoMetaGrid world = IsoWorld.instance.getMetaGrid();
        int side = IsoChunkMap.chunkGridWidth, minX = map.getWorldXMinTiles(), minY = map.getWorldYMinTiles();
        int ownX = Math.floorDiv((int) Math.floor(x) - minX, WorldScene.CHUNK_TILES), ownY = Math.floorDiv((int) Math.floor(y) - minY, WorldScene.CHUNK_TILES);
        if (ownX < 0 || ownY < 0 || ownX >= side || ownY >= side) {
            return false;
        }
        IsoChunk own = map.getChunk(ownX, ownY);
        if (own == null || !own.loaded) {
            return false;
        }
        float reach = Math.min(Quality.sight(view.index), (side / 2 - 2) * WorldScene.CHUNK_TILES);
        for (int gridY = 0; gridY < side; gridY++) {
            for (int gridX = 0; gridX < side; gridX++) {
                float awayX = minX + (gridX + 0.5f) * WorldScene.CHUNK_TILES - x, awayY = minY + (gridY + 0.5f) * WorldScene.CHUNK_TILES - y;
                if (awayX * awayX + awayY * awayY > reach * reach) {
                    continue;
                }
                IsoChunk chunk = map.getChunk(gridX, gridY);
                if ((chunk == null || !chunk.loaded) && world.isValidChunk(minX / WorldScene.CHUNK_TILES + gridX, minY / WorldScene.CHUNK_TILES + gridY)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Builds the frame for a camera on its way between the game's own view and the eye. Until
     * it is as near as the viewer's own head it sees them as it sees anyone, in a scene built
     * round where they stand. From there in it is the first-person view from a little behind
     * the eye.
     */
    private void fly(IsoPlayer player, WorldScene.Frame scene, float floorUp) {
        aimOverhead(player, floorUp);
        // To or from third person the camera's end of the way is its place behind the character.
        view.flight.camera(overheadView, overheadHalfHigh / OVERHEAD_AWAY, OVERHEAD_AWAY, OVERHEAD_YAW, OVERHEAD_PITCH,
                pictureBehind ? behindClean : cleanView, pictureBehind ? behindView : trackedView, yaw, pitch,
                view.fieldOfView.tanHalfVertical() * (pictureBehind ? FieldOfView.behindScale(thirdPerson.share()) : 1f), flightView);
        view.hearing.face(flightView, -OVERHEAD_PITCH * (1f - view.flight.share()), view.flight.share());
        if (view.flight.away() > OWN_FROM) {
            standingView.set(flightView);
            standingView.eyeAt(eye[0], eye[1], eye[2]);
            view.ride.seated = false;
            scene.build(player, standingView, standingView, ViewCamera.SAME_EYE, view.fieldOfView.tanHalfVertical(), FieldOfView.setTanHalfVertical(), flightView, false);
            scene.seenFrom(flightView, view.flight.tanHalfFieldOfView(), view.flight.away(), view.flight.share());
            scene.canopyWindow(canopyX, canopyY, floorUp, canopyAimed, canopyAimX, canopyAimY, canopyFaded, canopyFadedCount);
        } else if (pictureBehind) {
            buildBehind(player, scene, flightView, view.flight.tanHalfFieldOfView(), 1f);
        } else {
            fromTheEye = true;
            ViewCamera.eyeFrom(aimView, flightView, flightFromAim);
            scene.build(player, flightView, aimView, flightFromAim, view.flight.tanHalfFieldOfView(), FieldOfView.setTanHalfVertical(), null, false);
        }
        scene.mixed(view.flight.shown());
    }

    /**
     * Places third person's two cameras for this frame: on a boom from over the character's
     * head, or from over the roof of the vehicle sat in, out along the way the mouse looks.
     */
    private void placeBehind(IsoPlayer player, BaseVehicle vehicle, float floorUp, float seconds) {
        int level = (int) Math.floor(player.getZ());
        behindWorld.look(IsoWorld.instance.currentCell, level);
        ViewCamera.clean(behindLook, 0.0, 0.0, 0.0, yaw, pitch);
        // Over the character the eye is in, which is the zombie a dead player's corpse rose as, or over the vehicle sat in.
        IsoGameCharacter body = own(player);
        double fromX = vehicle != null ? vehicle.getX() : body.getX(), fromY = vehicle != null ? vehicle.getY() : body.getY();
        thirdPerson.seat(vehicle != null);
        Vector3f extents = vehicle != null ? vehicle.getScript().getExtents() : null;
        // On foot, over where the character stands at the clean eye's height, and not on the head the animation sways with every stride.
        thirdPerson.follow(fromX, fromY, vehicle != null ? view.ride.groundUp + extents.y + ThirdPerson.VEHICLE_ABOVE : mouseView.exactUp(), seconds);
        // The pivot trails the character on the straight line to them, which round a corner goes through the wall: kept on their side of it.
        float trailX = (float) (thirdPerson.followX() - fromX), trailY = (float) (thirdPerson.followY() - fromY);
        float trail = (float) Math.hypot(trailX, trailY);
        double pivotUp = thirdPerson.followUp();
        // The doorways and walls asked about are on the level the character is on, and are measured from its floor: on a stair it is under the character's.
        float levelFloor = level * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift((float) fromX, (float) fromY, level);
        float trailRoom = trail > 1e-4f
                ? behindWorld.roomForTheCamera((float) fromX, (float) fromY, trailX / trail, trailY / trail, trail, PIVOT_MARGIN, (float) pivotUp - levelFloor, 0f) / trail
                : 1f;
        double pivotX = fromX + trailX * trailRoom, pivotY = fromY + trailY * trailRoom;
        float ceiling = ceilingOver(pivotX, pivotY, level, floorUp);
        float back, above, right;
        if (vehicle != null) {
            back = extents.z / 2f + ThirdPerson.VEHICLE_BEHIND;
            above = 0f;
            right = 0f;
        } else {
            // In a cramped place the camera is over the shoulder as it is for the sights.
            thirdPerson.cramp(behindLook, pivotX, pivotY, pivotUp, behindWalls, levelFloor, ceiling, seconds);
            float aimed = Math.max(thirdPerson.aimShare(), thirdPerson.crampShare());
            float hipBack = thirdPerson.hipBehind(), hipUp = thirdPerson.hipAbove(), hipRight = thirdPerson.hipRight();
            back = hipBack + (ThirdPerson.AIM_BEHIND - hipBack) * aimed + ThirdPerson.SPRINT_BEHIND * thirdPerson.sprintShare() * (1f - aimed);
            above = hipUp + (ThirdPerson.AIM_ABOVE - hipUp) * aimed;
            right = hipRight + (ThirdPerson.AIM_RIGHT - hipRight) * aimed;
        }
        back = thirdPerson.seatedBehind(back);
        above = thirdPerson.seatedAbove(above);
        right = thirdPerson.seatedRight(right);
        thirdPerson.camera(behindLook, cleanView, trackedView, pivotX, pivotY, pivotUp, back, above, right, behindWalls,
                levelFloor, floorUp, ceiling, seconds, behindClean, behindView);
        keepInside(behindClean, level, pivotX, pivotY, pivotUp, levelFloor);
        keepInside(behindView, level, pivotX, pivotY, pivotUp, levelFloor);
    }

    /**
     * The height a camera at (x, y) on a level is kept under: the ceiling of a room, or of a
     * square with a floor over it, and none in the open.
     */
    private static float ceilingOver(double x, double y, int level, float floorUp) {
        IsoCell cell = IsoWorld.instance.currentCell;
        int squareX = (int) Math.floor(x), squareY = (int) Math.floor(y);
        IsoGridSquare square = cell.getGridSquare(squareX, squareY, level), over = cell.getGridSquare(squareX, squareY, level + 1);
        boolean roofed = square != null && !square.isOutside() || over != null && over.getFloor() != null;
        return roofed ? floorUp + ViewCamera.LEVEL_HEIGHT : Float.POSITIVE_INFINITY;
    }

    /**
     * Keeps a camera over the land and under the ceiling of the square it ended up over, which may
     * not be the character's, and off the walls round it: further off them about the height their
     * tops are at, where a roof runs out past them.
     */
    private void keepInside(ViewCamera.Pose camera, int level, double pivotX, double pivotY, double pivotUp, float levelFloor) {
        heldOff[0] = camera.exactX();
        heldOff[1] = camera.exactY();
        double along = Math.hypot(camera.exactX() - pivotX, camera.exactY() - pivotY);
        float rise = along > 1e-4 ? (float) ((camera.exactUp() - pivotUp) / along) : 0f;
        float overFloor = (float) camera.exactUp() - levelFloor;
        // The boom only keeps the camera off walls across its way: one along it, the camera would have inside its near plane.
        behindWorld.holdCameraOffWalls(heldOff, pivotX, pivotY, ThirdPerson.STANDOFF + ThirdPerson.offTheEave(overFloor), overFloor, (float) pivotUp - levelFloor, rise);
        double x = heldOff[0], y = heldOff[1];
        float lift = view.worldScene.terrain.lift((float) x, (float) y, level);
        // The ceiling of the level the camera is up in: on a stair near the top it is in the air of the level above the character's,
        // and over the landing there it stands on that level's floor.
        int over = Math.max(level, (int) Math.floor((camera.exactUp() - lift) / ViewCamera.LEVEL_HEIGHT));
        float ground = (over > level && behindWorld.floorAbove(x, y) ? level + 1 : level) * ViewCamera.LEVEL_HEIGHT + lift;
        double up = Math.min(camera.exactUp(), ceilingOver(x, y, over, over * ViewCamera.LEVEL_HEIGHT + lift) - ThirdPerson.STANDOFF);
        camera.eyeAt(x, y, Math.max(up, ground + ThirdPerson.STANDOFF));
    }

    private final double[] heldOff = new double[2];

    private static float distance(ViewCamera.Pose a, ViewCamera.Pose b) {
        double x = a.exactX() - b.exactX(), y = a.exactY() - b.exactY(), up = a.exactUp() - b.exactUp();
        return (float) Math.sqrt(x * x + y * y + up * up);
    }

    /**
     * Builds the frame from a camera behind the character, who is one of the people in it. The
     * picture is the vehicle sat in seen from outside, and not its cabin from the seat.
     */
    private void buildBehind(IsoPlayer player, WorldScene.Frame scene, ViewCamera.Pose camera, float tanHalf, float scale) {
        fromTheEye = false;
        view.ride.seated = false;
        ViewCamera.eyeFrom(aimView, camera, behindFromAim);
        scene.build(player, camera, aimView, behindFromAim, tanHalf * scale, FieldOfView.setTanHalfVertical(), null, false);
        scene.showsTheViewer();
    }

    /** At the least, how far past the place nearest the character along the camera's middle the aim may meet the world, in tiles. */
    private static final float CONVERGES_PAST = 1f;
    private final ViewCamera.Pose convergedAim = new ViewCamera.Pose();

    /**
     * Turns the aim, which leaves from the character's eye, onto what the middle of third
     * person's clean camera is on: the camera stands behind and to one side, and an aim along
     * the way it looks would land beside what the middle of the picture shows. What the middle
     * meets is never nearer the camera than just past the character.
     */
    private void convergeTheAim(IsoPlayer player, WorldScene.Frame scene) {
        ViewCamera.Pose from = behindClean;
        float ahead = (float) ((aimView.exactX() - from.exactX()) * from.forwardX + (aimView.exactY() - from.exactY()) * from.forwardY
                + (aimView.exactUp() - from.exactUp()) * from.forwardUp);
        float far = Math.max(ahead, 0f) + Controls.aimReach(player);
        // A tree stops the middle of the picture as it stops the shot the reticle is then put on.
        behindWorld.boles = Penetration.pastTrees(player, player.getPrimaryHandItem() instanceof HandWeapon held ? held : null);
        float met = behindWorld.shotDistance(from, view.worldScene.terrain, player.getZ() * ViewCamera.LEVEL_HEIGHT, far,
                scene.characterX, scene.characterY, scene.characterBase, scene.characters, null, player.getX(), player.getY());
        float along = met == Float.POSITIVE_INFINITY ? far : Math.max(met, ahead + CONVERGES_PAST);
        double toX = from.exactX() + from.forwardX * along - aimView.exactX(), toY = from.exactY() + from.forwardY * along - aimView.exactY();
        double toUp = from.exactUp() + from.forwardUp * along - aimView.exactUp();
        double length = Math.sqrt(toX * toX + toY * toY + toUp * toUp);
        float aimYaw = (float) Math.atan2(toY, toX), aimPitch = (float) Math.asin(Math.clamp(toUp / length, -1.0, 1.0));
        ViewCamera.clean(convergedAim, aimView.exactX(), aimView.exactY(), aimView.exactUp(), aimYaw, aimPitch);
        aimView.set(convergedAim);
        scene.reaim(aimView);
        cursorYaw = aimYaw;
        cursorPitch = aimPitch;
    }

    private int treadSaid;
    private float treadUp;
    /** Where each wheel of the vehicle being driven touches the ground, x and y of each: see tread. */
    private final float[] wheelsAt = new float[SnowPrints.WHEELS * 2];
    private final Vector3f wheelAt = new Vector3f();

    /**
     * Says where the player walks or drives, for lying snow to show the marks of it: see
     * SnowPrints. Only while snow lies, or the next fall would come down already trodden, and
     * only out of doors, or pacing a room would use up the marks kept from the street.
     */
    private void tread(IsoPlayer player) {
        if (SkyState.snowDrawn() <= 0f) {
            SnowPrints.forget();
            return;
        }
        if (player == null) {
            SnowPrints.lifted(view.index);
            return;
        }
        // The square is asked of the map by where the walker or the vehicle is: someone seated in a vehicle is on no square of their own.
        BaseVehicle vehicle = player.getVehicle();
        float x = vehicle == null ? player.getX() : vehicle.getX(), y = vehicle == null ? player.getY() : vehicle.getY();
        IsoGridSquare square = IsoWorld.instance.currentCell.getGridSquare((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(player.getZ()));
        if (player.isDead() || square == null || !square.isOutside()) {
            SnowPrints.lifted(view.index);
        } else {
            treadUp = player.getZ() * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift(x, y, player.getZ());
            float floorUp = player.getZ() * ViewCamera.LEVEL_HEIGHT;
            if (vehicle == null) {
                // In first person the body faces the way the mouse turned the view, the head's turn
                // not counted. The game turns its character round to walk backwards, which the
                // view does not show: a step back left a print pointing back.
                Vector2 facing = player.getForwardDirection();
                float way = on ? yaw : (float) Math.atan2(facing.y, facing.x);
                SnowPrints.walked(view.index, x, y, (float) Math.cos(way), (float) Math.sin(way), floorUp);
                if (TRACE && (treadSaid & 255) == 0) {
                    Log.info(String.format(Locale.ROOT, "snow marks: a foot points %.0f degrees, the character faces %.0f, the view %.0f",
                            Math.toDegrees(way), Math.toDegrees(Math.atan2(facing.y, facing.x)), Math.toDegrees(yaw)));
                }
            } else {
                // A wheel's offset is in the vehicle's own frame, as its physics body has it: getWorldPos puts it on the map.
                VehicleScript script = vehicle.getScript();
                int wheels = Math.min(script.getWheelCount(), SnowPrints.WHEELS);
                for (int wheel = 0; wheel < wheels; wheel++) {
                    vehicle.getWorldPos(script.getWheel(wheel).getOffset(), wheelAt);
                    wheelsAt[wheel * 2] = wheelAt.x;
                    wheelsAt[wheel * 2 + 1] = wheelAt.y;
                }
                SnowPrints.drove(view.index, wheelsAt, wheels, floorUp);
                if (TRACE && (treadSaid & 255) == 0) {
                    StringBuilder said = new StringBuilder("snow marks: wheels of ").append(vehicle.getScriptName()).append(" at (")
                            .append(String.format(Locale.ROOT, "%.2f, %.2f)", x, y));
                    for (int wheel = 0; wheel < wheels; wheel++) {
                        said.append(String.format(Locale.ROOT, ", %s%s (%.2f, %.2f)", script.getWheel(wheel).getId(), script.getWheel(wheel).front ? " front" : "",
                                wheelsAt[wheel * 2], wheelsAt[wheel * 2 + 1]));
                    }
                    Log.info(said.toString());
                }
            }
        }
        if (TRACE && (treadSaid++ & 255) == 0) {
            Log.info("snow marks: " + SnowPrints.said() + (square == null ? ", on no square" : square.isOutside() ? ", out of doors" : ", indoors")
                    + (vehicle == null ? ", on foot" : ", in a vehicle") + String.format(Locale.ROOT, " at (%.2f, %.2f) on ground %.3f up, level %.3f", x, y, treadUp, player.getZ()));
        }
    }

    /**
     * Getting into a vehicle in first person is sitting down facing the way the seat does: left
     * alone the view keeps the way the character faced on foot. From then on the view turns with
     * the vehicle, as a head does with the seat under it, and the mouse turns it from there. In
     * the game's own view nothing changes.
     */
    private void rideAlong(IsoPlayer player) {
        BaseVehicle vehicle = player == null ? null : player.getVehicle();
        if (vehicle != null) {
            float heading = view.ride.heading(vehicle);
            // Behind a vehicle the camera does not turn with it, nor face its way as the character sits down: it is left where the
            // player looks, and swings round behind it once they stop looking round (chase).
            if (on && !behind) {
                setLook(wasRiding ? yaw + heading - rideHeading : heading, wasRiding ? pitch : 0f);
                roomYaw = (float) Math.IEEEremainder(wasRiding ? roomYaw + heading - rideHeading : heading, 2 * Math.PI);
            }
            rideHeading = heading;
        }
        wasRiding = vehicle != null;
    }

    /**
     * Swings the camera behind a moving vehicle back round behind it, and tips it to look down
     * on it, once the player has not looked round for RECENTRE_AFTER_SECONDS.
     */
    private void chase(IsoPlayer player, long now, float seconds) {
        BaseVehicle vehicle = player == null ? null : player.getVehicle();
        if (!on || !behind || vehicle == null) {
            chasedYaw = Float.NaN;
            return;
        }
        // Paused, or with the pointer out, the player is not looking round with the mouse, and is not to have the view turned under them.
        if (GameTime.isGamePaused() || !lookCaptured) {
            lookedNanos = now;
            chasedYaw = yaw;
            chasedPitch = pitch;
            return;
        }
        if (yaw != chasedYaw || pitch != chasedPitch) {
            lookedNanos = now;
        }
        // Not while a weapon is up out of the window: the look is the aim then.
        if (now - lookedNanos > (long) (ThirdPerson.RECENTRE_AFTER_SECONDS * 1e9f) && Math.abs(vehicle.getCurrentSpeedKmHour()) > ThirdPerson.RECENTRE_KMH
                && !player.isAiming()) {
            setLook(ThirdPerson.swungBehind(yaw, view.ride.heading(vehicle), seconds), ThirdPerson.tippedBehind(pitch, seconds));
        }
        chasedYaw = yaw;
        chasedPitch = pitch;
    }

    private void notePace(long now, long frameNanos) {
        if (!on) {
            Quality.rest(view.index);
            paceWait = PACE_FIRST_NANOS;
            paceSince = now;
            paceFrames = 0;
            paceWorst = 0;
            return;
        }
        paceFrames++;
        paceWorst = Math.max(paceWorst, frameNanos);
        // Frames that make the mod's pictures, as a level that needs them is first drawn, are slower for that and not for the level.
        if (landed && !GameTime.isGamePaused() && !view.pipeline.contentHalfMade()) {
            PerformanceSettings performance = PerformanceSettings.instance;
            Quality.frame(view.index, now, performance.isFramerateUncapped() ? 0f : performance.getFramerate());
        } else {
            Quality.rest(view.index);
        }
        if (TRACE && frameNanos > LONG_FRAME_NANOS && paceScene != null) {
            if (now - longFrameLoggedNanos < LONG_FRAME_LOG_INTERVAL_NANOS) {
                longFramesUnsaid++;
            } else {
                Log.info(String.format(Locale.ROOT, "first person long frame: %.0f ms, %s%s", frameNanos / 1e6, paceScene.timing(),
                        longFramesUnsaid == 0 ? "" : ", and " + longFramesUnsaid + " more long frames since the last of these lines"));
                longFrameLoggedNanos = now;
                longFramesUnsaid = 0;
            }
        }
        if (now - paceSince > paceWait) {
            Runtime memory = Runtime.getRuntime();
            Log.info(String.format(Locale.ROOT, "first person pace: %.1f ms a frame, worst %.1f, heap %d of %d MB%s",
                    (now - paceSince) / 1e6 / paceFrames, paceWorst / 1e6, (memory.totalMemory() - memory.freeMemory()) >> 20,
                    memory.maxMemory() >> 20, !DevBuild.ON ? "" : paceScene == null ? ", no scene yet" : ", " + paceScene.describe()));
            if (TRACE) {
                Log.info(String.format(Locale.ROOT, "first person memory taken a frame: %.1f KB building, %.1f KB drawing",
                        paceBuiltBytes / 1024.0 / paceFrames, view.worldScene.takeDrawnBytes() / 1024.0 / paceFrames));
                paceBuiltBytes = 0;
            }
            paceWait = PACE_EVERY_NANOS;
            paceSince = now;
            paceFrames = 0;
            paceWorst = 0;
        }
    }

    private void noteRide(IsoPlayer player, long now, long frameNanos) {
        if (!DevBuild.ON) {
            return;
        }
        BaseVehicle vehicle = player == null ? null : player.getVehicle();
        if (vehicle == null || GameTime.isGamePaused()) {
            rideSince = now;
            rideFrames = 0;
            rideWorst = 0;
            rideFastest = 0f;
            return;
        }
        rideFrames++;
        rideWorst = Math.max(rideWorst, frameNanos);
        rideFastest = Math.max(rideFastest, Math.abs(vehicle.getCurrentSpeedKmHour()));
        if (now - rideSince > RIDE_PACE_NANOS) {
            double frameMs = (now - rideSince) / 1e6 / rideFrames;
            PerformanceSettings performance = PerformanceSettings.instance;
            Log.info(String.format(Locale.ROOT, "%sin a vehicle's seat: %.1f ms a frame (%.0f fps), worst %.1f, up to %.0f km/h, %s, frame rate %s",
                    who(), frameMs, 1000.0 / frameMs, rideWorst / 1e6, rideFastest,
                    ViewpointView.on(player) ? "in Project Viewpoint's view" : "in " + Quality.said(view.index),
                    performance.isFramerateUncapped() ? "uncapped" : "capped at " + performance.getFramerate()));
            rideSince = now;
            rideFrames = 0;
            rideWorst = 0;
            rideFastest = 0f;
        }
    }

    /**
     * The game aims from its aim origin to the point under the cursor at the origin's own
     * height, so that is the height the cursor's point is taken at.
     */
    private void holdTheCursorAhead(IsoPlayer player, float zoom) {
        float cursorAtX = player.getAimOriginPosX() + (float) Math.cos(cursorYaw) * CURSOR_DISTANCE;
        float cursorAtY = player.getAimOriginPosY() + (float) Math.sin(cursorYaw) * CURSOR_DISTANCE;
        float aimHeight = player.getAimOriginPosZ();
        cursorX = Math.round(IsoUtils.XToScreenExact(cursorAtX, cursorAtY, aimHeight, 0) / zoom);
        cursorY = Math.round(IsoUtils.YToScreenExact(cursorAtX, cursorAtY, aimHeight, 0) / zoom);
    }

    /** Whether the world round the player has been built, seen or unseen, since the view last gave back what it held. */
    private boolean rehearsed;
    private int rehearsals;

    /**
     * Builds the world as first person would see it from where the player stands, a few
     * milliseconds a frame, draws none of it and lets it go. The first build of a session reads
     * the mod's models out of its jar, reads every sprite's shape for the first time and runs
     * code Java has not yet made fast: left to the frame that switches to first person, the
     * chunks round the player alone held that frame for a fifth of a second.
     */
    private void rehearse(IsoPlayer player) {
        float x = player.getX(), y = player.getY(), level = player.getZ();
        Vector2 facing = player.getForwardDirection();
        ViewCamera.clean(standingView, x, y, level * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift(x, y, level) + eyeHeight(player, 0f),
                (float) Math.atan2(facing.y, facing.x), 0f);
        view.headlights.gather(view.worldScene.terrain, x, y, view.ride);
        float facingLength = Math.max((float) Math.hypot(facing.x, facing.y), 1e-3f);
        view.carriedLight.gather(player, standingView.eyeX, standingView.eyeY, standingView.eyeUp, facing.x / facingLength, facing.y / facingLength, 0f);
        WorldScene.Frame scene = view.worldScene.next();
        view.worldScene.rehearsing = true;
        try {
            scene.build(player, standingView, standingView, ViewCamera.SAME_EYE, view.fieldOfView.tanHalfVertical(), FieldOfView.setTanHalfVertical(), null, false);
        } finally {
            view.worldScene.rehearsing = false;
        }
        rehearsals++;
        if (scene.waiting() == 0) {
            rehearsed = true;
            Log.info(who() + "first person world rehearsed over " + rehearsals + " frames");
        }
    }

    /**
     * Draws the game's own view with the picture: the same world from the same place, at the
     * game's own angle and zoom, so that everything is where the game has it on the screen and
     * the pointer still points at what it is on. The game's view has no perspective. A camera
     * a long way off with a very narrow field of view has next to none, and everything the
     * picture does works with it as it stands.
     */
    private void drawOverhead(IsoPlayer player, float seconds) {
        float x = player.getX(), y = player.getY(), level = player.getZ();
        float floorUp = level * ViewCamera.LEVEL_HEIGHT;
        // Asked once a frame with the frame's time: the joint is eased (ModelHead.eyeOffset), and eased by no time it keeps whatever it
        // first read, which before the skeleton is posed is the feet, with the torch held under the ground.
        float eyeHeight = eyeHeight(player, seconds);
        aimOverhead(player, floorUp);
        ViewCamera.clean(standingView, x, y, floorUp + view.worldScene.terrain.lift(x, y, level) + eyeHeight, OVERHEAD_YAW, OVERHEAD_PITCH);
        if (TRACE && (overheadSaid & 127) == 1) {
            int index = player.getIndex();
            ViewCamera.project(overheadView, overheadHalfHigh / OVERHEAD_AWAY, (float) IsoCamera.getScreenWidth(index) / IsoCamera.getScreenHeight(index),
                    x, y, floorUp + view.worldScene.terrain.lift(x, y, level), ndc);
            Log.info(String.format(Locale.ROOT, "overhead: the picture has the player's feet at (%.1f, %.1f), lift %.3f",
                    (ndc[0] * 0.5f + 0.5f) * IsoCamera.getScreenWidth(index), (0.5f - ndc[1] * 0.5f) * IsoCamera.getScreenHeight(index),
                    view.worldScene.terrain.lift(x, y, level)));
        }
        view.headlights.gather(view.worldScene.terrain, x, y, view.ride);
        Vector2 facing = player.getForwardDirection();
        float facingLength = Math.max((float) Math.hypot(facing.x, facing.y), 1e-3f);
        float beamDown = (float) Math.atan2(CarriedLight.BELOW_EYE - eyeHeight, OVERHEAD_BEAM_LANDS);
        float beamFlat = (float) Math.cos(beamDown);
        view.carriedLight.gather(player, standingView.eyeX, standingView.eyeY, standingView.eyeUp, facing.x / facingLength * beamFlat,
                facing.y / facingLength * beamFlat, (float) Math.sin(beamDown));
        view.ride.seated = false;
        world.look(IsoWorld.instance.currentCell, (int) Math.floor(level));
        WorldScene.Frame scene = view.worldScene.next();
        // The game's own view shows the ground out to twice the picture's half height along the way it looks, which is
        // 30 degrees down, and to its half width across, and each floor up a little further along.
        int screen = player.getIndex();
        float halfWide = overheadHalfHigh * IsoCamera.getScreenWidth(screen) / IsoCamera.getScreenHeight(screen);
        float flat = (float) Math.hypot(overheadView.forwardX, overheadView.forwardY);
        scene.seenOnly(overheadView.eyeX + overheadView.forwardX * OVERHEAD_AWAY, overheadView.eyeY + overheadView.forwardY * OVERHEAD_AWAY,
                overheadView.forwardX / flat, overheadView.forwardY / flat, halfWide, (float) (overheadHalfHigh / Math.sin(-OVERHEAD_PITCH)),
                (float) (ViewCamera.LEVEL_HEIGHT / Math.tan(-OVERHEAD_PITCH)));
        scene.build(player, standingView, standingView, ViewCamera.SAME_EYE, view.fieldOfView.tanHalfVertical(), FieldOfView.setTanHalfVertical(), overheadView, true);
        scene.seenFrom(overheadView, overheadHalfHigh / OVERHEAD_AWAY, OVERHEAD_AWAY, 0f);
        scene.canopyWindow(canopyX, canopyY, floorUp, canopyAimed, canopyAimX, canopyAimY, canopyFaded, canopyFadedCount);
        scene.round = true;
        paceScene = scene;
        SpriteRenderer.instance.drawGeneric(scene);
        pictureUp = true;
    }

    /**
     * Puts the overhead camera where the game's own view is drawn from: looking at the place
     * that is at the middle of the screen, at the height the player's floor is drawn at.
     */
    private void aimOverhead(IsoPlayer player, float floorUp) {
        int index = player.getIndex();
        float zoom = Core.getInstance().getZoom(index);
        float x = player.getX(), y = player.getY(), level = player.getZ();
        float atX = IsoUtils.XToScreenExact(x, y, level, 0) / zoom, atY = IsoUtils.YToScreenExact(x, y, level, 0) / zoom;
        float eastX = IsoUtils.XToScreenExact(x + 1f, y, level, 0) / zoom - atX, eastY = IsoUtils.YToScreenExact(x + 1f, y, level, 0) / zoom - atY;
        float southX = IsoUtils.XToScreenExact(x, y + 1f, level, 0) / zoom - atX, southY = IsoUtils.YToScreenExact(x, y + 1f, level, 0) / zoom - atY;
        float wide = IsoCamera.getScreenWidth(index), high = IsoCamera.getScreenHeight(index);
        // The place on the player's floor that is at the middle of the screen.
        ViewCamera.underScreen(x, y, atX, atY, eastX, eastY, southX, southY, wide / 2f, high / 2f, onFloor);
        float middleX = onFloor[0], middleY = onFloor[1];
        // A tile's diagonal lies along the screen: its length there over its length on the map.
        float pixelsToTile = (float) (Math.hypot(eastX - southX, eastY - southY) / Math.sqrt(2.0));
        overheadHalfHigh = high / 2f / pixelsToTile;
        // The game opens its window through trees about the middle of its screen less the
        // camera's lead towards the pointer, so about the player, and while a firearm is aimed
        // about the pointer as well. Either is a place on the screen, put on the player's floor.
        PlayerCamera lead = IsoCamera.cameras[index];
        CanopyWindow.playerMaskAt(wide, high, lead.rightClickX, lead.rightClickY, zoom, maskAt);
        ViewCamera.underScreen(x, y, atX, atY, eastX, eastY, southX, southY, maskAt[0], maskAt[1], onFloor);
        canopyX = onFloor[0];
        canopyY = onFloor[1];
        canopyAimed = player.isAnyAimKeyDown();
        if (canopyAimed) {
            ViewCamera.underScreen(x, y, atX, atY, eastX, eastY, southX, southY, AimingReticle.getX(index) / zoom, AimingReticle.getY(index) / zoom, onFloor);
            canopyAimX = onFloor[0];
            canopyAimY = onFloor[1];
        }
        // The trees the game is fading or has faded: those it looks at for either mask, at any
        // distance from the player, nearest each mask's middle first.
        canopyFadedCount = 0;
        canopyOver = 0;
        gatherFaded(canopyX, canopyY, CanopyWindow.PLAYER_HALF);
        if (canopyAimed) {
            gatherFaded(canopyAimX, canopyAimY, CanopyWindow.POINTER_HALF);
        }
        if (DevBuild.ON && (canopyOver > 0) != canopyOverSaid) {
            canopyOverSaid = canopyOver > 0;
            Log.info(canopyOverSaid ? "overhead: " + canopyOver + " more trees the game draws see-through than the " + CanopyWindow.TREES
                    + " the picture is told of: those further from the window are drawn whole" : "overhead: the picture is told of every tree the game draws see-through again");
        }
        if (TRACE && (overheadSaid++ & 127) == 0) {
            Log.info(String.format(Locale.ROOT, "overhead: player on screen at (%.1f, %.1f) of %.0fx%.0f, zoom %.2f, east (%.2f, %.2f) south (%.2f, %.2f), camera offset (%.1f, %.1f), middle of screen at tile (%.2f, %.2f), player (%.2f, %.2f, %.2f)",
                    atX, atY, wide, high, zoom, eastX, eastY, southX, southY, IsoCamera.getOffX(), IsoCamera.getOffY(), middleX, middleY, x, y, level));
        }
        ViewCamera.clean(overheadView, 0f, 0f, 0f, OVERHEAD_YAW, OVERHEAD_PITCH);
        overheadView.eyeAt((double) middleX - overheadView.forwardX * OVERHEAD_AWAY, (double) middleY - overheadView.forwardY * OVERHEAD_AWAY,
                (double) floorUp - overheadView.forwardUp * OVERHEAD_AWAY);
    }

    /** Adds the trees the game is fading under a mask about that place on the floor, ring by ring out from it, each tree once. */
    private void gatherFaded(float middleX, float middleY, int halfTexels) {
        IsoCell cell = IsoWorld.instance.currentCell;
        int fromX = (int) Math.floor(middleX), fromY = (int) Math.floor(middleY), reach = CanopyWindow.reach(halfTexels);
        for (int ring = 0; ring <= reach; ring++) {
            for (int dy = -ring; dy <= ring; dy++) {
                int step = dy == -ring || dy == ring ? 1 : Math.max(2 * ring, 1);
                for (int dx = -ring; dx <= ring; dx += step) {
                    int squareX = fromX + dx, squareY = fromY + dy;
                    if (!CanopyWindow.underMask(squareX, squareY, middleX, middleY, halfTexels)) {
                        continue;
                    }
                    IsoGridSquare square = cell.getGridSquare(squareX, squareY, 0);
                    IsoTree tree = square == null ? null : square.getTree();
                    if (tree == null || tree.fadeAlpha >= 1f || gathered(squareX, squareY)) {
                        continue;
                    }
                    if (canopyFadedCount == CanopyWindow.TREES) {
                        canopyOver++;
                        continue;
                    }
                    canopyFaded[3 * canopyFadedCount] = squareX;
                    canopyFaded[3 * canopyFadedCount + 1] = squareY;
                    canopyFaded[3 * canopyFadedCount + 2] = CanopyWindow.shown(tree.fadeAlpha);
                    canopyFadedCount++;
                }
            }
        }
    }

    private boolean gathered(int x, int y) {
        for (int i = 0; i < canopyFadedCount; i++) {
            if (canopyFaded[3 * i] == x && canopyFaded[3 * i + 1] == y) {
                return true;
            }
        }
        return false;
    }

    /**
     * The reticle marks a point, not a direction: where the clean aim, from where the shot
     * starts, first meets the world this frame. With the head leaned the picture is drawn from
     * another eye, and that point is no longer straight ahead of it. With nothing in reach the
     * aim is at infinity and only its direction is left to project.
     */
    private void placeReticle(WorldScene.Frame scene) {
        pictureTanHalf = scene.tanHalfFieldOfView();
        IsoPlayer player = view.player();
        float reach = Controls.aimReach(player);
        HandWeapon weapon = player.getPrimaryHandItem() instanceof HandWeapon held ? held : null;
        boolean penetrates = Penetration.applies(player, weapon);
        Penetration.Cartridge through = penetrates ? Penetration.cartridgeOf(weapon) : null;
        world.boles = Penetration.pastTrees(player, weapon);
        world.lights = penetrates;
        shotDistance = world.shotDistance(aimView, view.worldScene.terrain, player.getZ() * ViewCamera.LEVEL_HEIGHT, reach,
                scene.characterX, scene.characterY, scene.characterBase, scene.characters, through, player.getX(), player.getY());
        IsoGameCharacter aimedAt = characterAimedAt(scene);
        if (aimedAt == null && through != null && shotDistance != Float.POSITIVE_INFINITY && world.met == WorldQuery.WALL) {
            aimedAt = behindTheWall(player, through, reach);
        }
        // The game looks for a shot's target along a line through this point. With nothing
        // in reach it is a point as far along the view as anything could have been. The
        // picture raises the land and the game's map is flat, so the point's height is
        // taken above the flat map, in floor levels.
        float aimed = shotDistance == Float.POSITIVE_INFINITY ? reach : shotDistance;
        float aimedX = aimView.eyeX + aimView.forwardX * aimed, aimedY = aimView.eyeY + aimView.forwardY * aimed;
        float aimedUp = aimView.eyeUp + aimView.forwardUp * aimed;
        // The game finds the target down a ray from its overhead camera through this point. Where
        // the aim meets a character's outline the point is in front of the body, and at the height
        // of the head that ray passes over the shoulder: the game had no target for most shots
        // aimed at a head (measured: none of five at four tiles with the hunting rifle). On the bone
        // the aim is on, the ray goes through that part of the body.
        if (aimedAt != null && !(aimedAt instanceof IsoAnimal) && onBone.part(aimView, view.kerbSteps.up(view.worldScene.terrain, aimedAt, aimedAt.getX(), aimedAt.getY(), aimedAt.getZ()), aimedAt) != HitPart.NONE) {
            aimedX = onBone.boneX;
            aimedY = onBone.boneY;
            aimedUp = onBone.boneUp;
        }
        float level = player.getZ();
        float aimedLevel = (aimedUp - view.worldScene.terrain.lift(aimedX, aimedY, level)) / ViewCamera.LEVEL_HEIGHT;
        view.controls.aimAt(aimedX, aimedY, aimedLevel, shotDistance != Float.POSITIVE_INFINITY);
        // The game takes the square an attack is made at from what its own view has under the
        // pointer, and under this picture that is nothing. A shot that hits nobody is told
        // to the server by that square, and one with no square is thrown away there: nobody
        // else would see or hear it. So the square is the one the aim is on, or failing one
        // there the shooter's own, which is what the game gives a player with a controller.
        if (lookCaptured) {
            IsoGridSquare under = IsoWorld.instance.currentCell.getGridSquare((int) Math.floor(aimedX), (int) Math.floor(aimedY),
                    (int) Math.floor(aimedLevel + 0.25f));
            player.setAttackTargetSquare(under != null ? under : player.getCurrentSquare());
        }

        float aspect = view.worldScene.drawnAspect();
        if (aspect == 0f) {
            // No frame has been drawn yet, so the shape of the picture is not known.
            hideReticle();
            return;
        }
        float along = shotDistance;
        ViewCamera.Pose from = aimView;
        if (along == Float.POSITIVE_INFINITY) {
            along = scene.stands.drawn ? FAR_MARK : 1f;
            from = scene.stands.drawn ? aimView : pictureView;
        }
        float shownX = from.eyeX + aimView.forwardX * along, shownY = from.eyeY + aimView.forwardY * along;
        float shownUp = from.eyeUp + aimView.forwardUp * along;
        boolean inFront = scene.stands.drawn ? markOnPanel(scene, player.getIndex(), shownX, shownY, shownUp)
                : ViewCamera.project(pictureView, scene.tanHalfFieldOfView(), aspect, shownX, shownY, shownUp, ndc);
        if (!inFront) {
            hideReticle();
            return;
        }
        if (scene.stands.drawn) {
            // The mark is on what the aim meets, for either eye, and the head has no part in it.
            reticleLine.set(aimView);
        } else {
            float lineX = shownX - pictureView.eyeX, lineY = shownY - pictureView.eyeY, lineUp = shownUp - pictureView.eyeUp;
            float lineLength = (float) Math.sqrt(lineX * lineX + lineY * lineY + lineUp * lineUp);
            reticleLine.set(pictureView);
            reticleLine.forwardX = lineX / lineLength;
            reticleLine.forwardY = lineY / lineLength;
            reticleLine.forwardUp = lineUp / lineLength;
        }
        fromTheCharacter(reticleLine);
        reticleOnScreen = true;
        int index = player.getIndex();
        reticleX = Math.round((ndc[0] * 0.5f + 0.5f) * IsoCamera.getScreenWidth(index));
        reticleY = Math.round((0.5f - ndc[1] * 0.5f) * IsoCamera.getScreenHeight(index));
        reticleInPicture = Math.abs(ndc[0]) <= 1f && Math.abs(ndc[1]) <= 1f;
    }

    /** Where a drag cursor's line meets the world: kept apart from the aim's, whose line of fire the game's hit list reads. */
    private final WorldQuery dragWorld = new WorldQuery();
    /** How many pieces each side of a drag cursor's square is drawn in, so a side partly behind the eye is drawn where it is in front. */
    static final int SQUARE_PIECES = 8;
    /** How far over its floor a drag cursor's square is drawn, in tiles, so the floor does not cover it. */
    private static final float SQUARE_OVER_FLOOR = 0.02f;
    private final float[] squareFrom = new float[2], squareTo = new float[2];
    private final float[] facingLines = new float[6 * DragAim.MOST_FACING_LINES];
    private int dragSaidX = Integer.MIN_VALUE, dragSaidY;
    private DragAim.Facing dragSaidFacing;
    private boolean dragButtonDown;
    private final WorldQuery.Ground dragGround = this::groundHeight;

    private float groundHeight(float x, float y) {
        return view.worldScene.terrain.height(x, y);
    }

    /**
     * Puts the drag cursor the game has up where the line through the reticle meets the world,
     * or with the pointer out the line through the pointer, and outlines in the picture the
     * square the game has it on, green where what is dragged can be put there and red where it
     * cannot, with the frame of what stands on an edge of it or an arrow the way what is put on
     * it faces (DragAim.facingLines), and stands the piece it would put down there, outlined
     * the same (DragAim.Ghost): the game draws its ghost into its own view, which is under the
     * picture.
     */
    private void aimDrag(IsoPlayer player, WorldScene.Frame scene) {
        // With a controller the game moves the drag by the stick and the buttons, and it is only shown where the game has it.
        boolean placedByStick = View.onController(player);
        KahluaTable drag = DragAim.of(view.index);
        if (drag == null) {
            view.dragAim.aimed.forget();
            view.dragAim.ghost.clear();
            view.crosshair.hideSquare();
            dragSaidX = Integer.MIN_VALUE;
            dragSaidFacing = null;
            dragButtonDown = false;
            return;
        }
        IsoGridSquare square = DragAim.squareOf(drag);
        boolean fits = DragAim.fitsOf(drag);
        // The game puts down what is dragged as the build button is let go, where canBeBuild says it fits.
        boolean buttonDown = player.getCharacterInputComponent().isBuildButtonDown();
        if (dragButtonDown && !buttonDown && !placedByStick) {
            boolean nowhere = view.dragAim.aimed.put(view.dragsInFirstPerson()) == DragAim.Put.NOWHERE;
            Log.info(String.format(Locale.ROOT, "drag %s let go on square %s, fits %b%s", drag.rawget("Type"),
                    square == null ? "none" : "(" + square.getX() + ", " + square.getY() + ", " + square.getZ() + ")", fits,
                    nowhere ? ", with no line for it: the game is handed no square" : ""));
        }
        dragButtonDown = buttonDown;
        if (placedByStick) {
            view.dragAim.aimed.forget();
        } else if (!aimDragAlongTheLine(player, drag)) {
            return;
        }
        view.dragAim.ghost.show(drag, square, fits);
        if (TRACE && square != null && (square.getX() != dragSaidX || square.getY() != dragSaidY)) {
            dragSaidX = square.getX();
            dragSaidY = square.getY();
            Log.info(String.format(Locale.ROOT, "drag %s on square (%d, %d, %d) fits %b", drag.rawget("Type"), square.getX(), square.getY(), square.getZ(), fits));
        }
        outlineDrag(scene, drag, square, fits);
    }

    /** Puts the drag where the line through the reticle or the pointer meets the world. False where there is no such line, and the drag is put nowhere. */
    private boolean aimDragAlongTheLine(IsoPlayer player, KahluaTable drag) {
        ViewCamera.Pose line = pointer.on() ? lineThrough(Mouse.getXA(), Mouse.getYA()) : reticleOnScreen && reticleInPicture ? reticleLine : null;
        if (line == null) {
            view.dragAim.aimed.lose();
            view.dragAim.ghost.clear();
            view.crosshair.hideSquare();
            dragSaidX = Integer.MIN_VALUE;
            return false;
        }
        dragWorld.look(IsoWorld.instance.currentCell, (int) Math.floor(player.getZ()));
        dragWorld.boles = DragAim.onBoles(drag);
        dragWorld.windows = DragAim.onWindows(drag);
        float met = dragWorld.toSurface(line, dragGround, player.getZ() * ViewCamera.LEVEL_HEIGHT, DragAim.REACH);
        float along = DragAim.along(met);
        // Place Item puts things on tables and shelves, so pointing at a table top is that table's square and not the floor behind it.
        float top = ItemGhost.places(drag) ? DragAim.toATop(line, along, (atX, atY, heights) -> topsOf(player, atX, atY, heights)) : Float.POSITIVE_INFINITY;
        if (top < along) {
            view.dragAim.aim(line.eyeX + line.forwardX * top, line.eyeY + line.forwardY * top);
            return true;
        }
        float x = line.eyeX + line.forwardX * along, y = line.eyeY + line.forwardY * along;
        if (met <= DragAim.REACH && dragWorld.met == WorldQuery.WALL && !dragWorld.metBole) {
            if (dragWorld.metFacesX) {
                x = DragAim.offWall(x, line.forwardX);
            } else {
                y = DragAim.offWall(y, line.forwardY);
            }
        }
        view.dragAim.aim(x, y);
        return true;
    }

    /** The tops things can be put on that stand on a square of the player's level: see DragAim.Tops. Their heights are as Place Item reads them, in 96ths of a level. */
    private int topsOf(IsoPlayer player, int x, int y, float[] heights) {
        int level = (int) Math.floor(player.getZ()), count = 0;
        IsoGridSquare square = IsoWorld.instance.currentCell.getGridSquare(x, y, level);
        if (square == null) {
            return 0;
        }
        java.util.List<IsoObject> objects = SquareObjects.of(square);
        for (int i = 0; i < objects.size() && count < DragAim.MOST_TOPS; i++) {
            float offset = objects.get(i).getSurfaceOffsetNoTable();
            if (offset > 0f) {
                heights[count++] = (level + offset / 96f) * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift(x + 0.5f, y + 0.5f, level);
            }
        }
        return count;
    }

    /** Outlines the square the game has a drag on, with the way what is dragged faces: see aimDrag. */
    private void outlineDrag(WorldScene.Frame scene, KahluaTable drag, IsoGridSquare square, boolean fits) {
        float aspect = view.worldScene.drawnAspect();
        if (square == null || aspect == 0f) {
            view.crosshair.hideSquare();
            return;
        }
        Crosshair.Square outline = view.crosshair.squareToFill();
        int pieces = 0;
        float tanHalf = scene.tanHalfFieldOfView();
        int squareX = square.getX(), squareY = square.getY(), level = square.getZ();
        // A piece over several squares is outlined round all of them on the drag's level: each side of each that has none of them beyond it.
        DragAim.Ghost ghost = view.dragAim.ghost;
        int parts = Math.max(ghost.count(), 1);
        for (int part = 0; part < parts; part++) {
            int partX = ghost.count() == 0 ? squareX : ghost.x(part), partY = ghost.count() == 0 ? squareY : ghost.y(part);
            if (ghost.count() > 0 && ghost.z(part) != level) {
                continue;
            }
            for (int side = 0; side < 4; side++) {
                // The sides in turn: north, east, south and west.
                if (ghost.count() > 0 && ghost.covers(partX + (side == 1 ? 1 : side == 3 ? -1 : 0), partY + (side == 2 ? 1 : side == 0 ? -1 : 0), level)) {
                    continue;
                }
                // The corners in turn: north-west, north-east, south-east, south-west.
                float fromX = partX + (side == 1 || side == 2 ? 1f : 0f), fromY = partY + (side >= 2 ? 1f : 0f);
                float toX = partX + (side == 0 || side == 1 ? 1f : 0f), toY = partY + (side == 1 || side == 2 ? 1f : 0f);
                pieces = outlineLine(outline.pieces, pieces, fromX, fromY, 0f, toX, toY, 0f, level, tanHalf, aspect);
            }
        }
        DragAim.Facing facing = DragAim.facingOf(drag);
        if (TRACE && facing != dragSaidFacing) {
            dragSaidFacing = facing;
            Log.info(String.format(Locale.ROOT, "drag %s on square (%d, %d, %d) is put %s", drag.rawget("Type"), squareX, squareY, level, facing));
        }
        int lines = DragAim.facingLines(facing, squareX, squareY, facingLines);
        for (int i = 0; i < lines * 6; i += 6) {
            pieces = outlineLine(outline.pieces, pieces, facingLines[i], facingLines[i + 1], facingLines[i + 2],
                    facingLines[i + 3], facingLines[i + 4], facingLines[i + 5], level, tanHalf, aspect);
        }
        outline.floats = pieces * 4;
        outline.fits = fits;
        view.crosshair.showSquare(outline);
    }

    /**
     * Adds a line over a drag cursor's floor to its outline, as pieces from where it is in the
     * picture to where it is, each one where both its ends are in front of the eye, and gives how
     * many pieces the outline has.
     */
    private int outlineLine(float[] outline, int pieces, float fromX, float fromY, float fromHigh, float toX, float toY, float toHigh,
            int level, float tanHalf, float aspect) {
        // Each piece's end is the next one's start, so each point is projected once.
        boolean fromShown = onSquareFloor(fromX, fromY, fromHigh, level, tanHalf, aspect, squareFrom);
        for (int piece = 0; piece < SQUARE_PIECES; piece++) {
            float b = (float) (piece + 1) / SQUARE_PIECES;
            boolean toShown = onSquareFloor(fromX + (toX - fromX) * b, fromY + (toY - fromY) * b, fromHigh + (toHigh - fromHigh) * b,
                    level, tanHalf, aspect, squareTo);
            if (fromShown && toShown) {
                outline[pieces * 4] = squareFrom[0];
                outline[pieces * 4 + 1] = squareFrom[1];
                outline[pieces * 4 + 2] = squareTo[0];
                outline[pieces * 4 + 3] = squareTo[1];
                pieces++;
            }
            fromShown = toShown;
            squareFrom[0] = squareTo[0];
            squareFrom[1] = squareTo[1];
        }
        return pieces;
    }

    /** Where a place this high over a floor falls in the picture as this frame draws it, into ndc, or false where it is not in front of the eye. */
    private boolean onSquareFloor(float x, float y, float high, int level, float tanHalf, float aspect, float[] ndc) {
        float up = level * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift(x, y, level) + SQUARE_OVER_FLOOR + high;
        return inHeadset ? onPanel(view.index, x, y, up, ndc) : ViewCamera.project(pictureView, tanHalf, aspect, x, y, up, ndc);
    }

    /** Half the height of the picture's field of view, as a tangent, as it was last drawn. */
    private float pictureTanHalf;

    /**
     * Where a place in the world falls in the picture as it was last drawn, the head's turn
     * and lean included. False if it is behind the eye or no picture has been drawn.
     */
    boolean inPicture(float x, float y, float up, float[] ndc) {
        if (inHeadset) {
            return onPanel(view.index, x, y, up, ndc);
        }
        float aspect = view.worldScene.drawnAspect();
        return aspect != 0f && pictureTanHalf != 0f && ViewCamera.project(pictureView, pictureTanHalf, aspect, x, y, up, ndc);
    }

    /**
     * The zombie nearest along the aim past the wall it stops on that a round of the cartridge reaches
     * through that wall (see Penetration), or null; the aim is then on it. A zombie out of the player's
     * sight is not among the characters the picture keeps, so the cell's own list is looked through.
     */
    private IsoZombie behindTheWall(IsoPlayer player, Penetration.Cartridge cartridge, float reach) {
        IsoCell cell = IsoWorld.instance.currentCell;
        java.util.ArrayList<IsoZombie> zombies = cell.getZombieList();
        int floor = (int) Math.floor(player.getZ());
        IsoZombie nearest = null;
        float best = reach;
        for (int i = 0; i < zombies.size(); i++) {
            IsoZombie zombie = zombies.get(i);
            if (zombie.isDead() || zombie.isKnockedDown() || zombie.isCrawling() || (int) Math.floor(zombie.getZ()) != floor) {
                continue;
            }
            float x = zombie.getX(), y = zombie.getY();
            float distance = WorldQuery.cylinderDistance(aimView, x, y, view.kerbSteps.up(view.worldScene.terrain, zombie, x, y, zombie.getZ()));
            if (distance <= shotDistance || distance >= best
                    || Penetration.share(cell, floor, cartridge, world.boles, player.getX(), player.getY(), x, y, aimView, view.worldScene.terrain) <= 0f) {
                continue;
            }
            best = distance;
            nearest = zombie;
        }
        if (nearest != null) {
            shotDistance = best;
        }
        return nearest;
    }

    /** The character the clean aim meets before anything else this frame, or null. */
    private IsoGameCharacter characterAimedAt(WorldScene.Frame scene) {
        for (int i = 0; i < scene.characters; i++) {
            if (WorldQuery.cylinderDistance(aimView, scene.characterX[i], scene.characterY[i], scene.characterBase[i]) == shotDistance) {
                return scene.characterOf[i];
            }
        }
        return null;
    }

    private void hideReticle() {
        reticleX = RETICLE_HIDDEN;
        reticleY = RETICLE_HIDDEN;
        reticleOnScreen = false;
    }

    /**
     * Lets go of the mouse or takes it back. The inventory key is handled here and kept from
     * the game's own handler, which only flips the panels between shown and hidden: they are
     * shown folded from the start, so its first press would hide them.
     */
    private void point() {
        Core.KeyBinding inventory = Core.getInstance().getKeyBinding(INVENTORY_BINDING);
        boolean inventoryKey = pressed(inventory.keyValue()) | pressed(inventory.altKey());
        boolean escapeKey = GameKeyboard.isKeyPressed(ESCAPE_KEY);
        boolean aimButton = Mouse.isButtonDown(AIM_BUTTON), aimClick = aimButton && !aimButtonWasDown;
        aimButtonWasDown = aimButton;
        boolean pointButton = Mouse.isButtonDown(POINT_BUTTON);
        boolean pointClick = pointButton && !pointButtonWasDown;
        pointButtonWasDown = pointButton;
        // Escape, a right click or a middle click takes a context menu down and is for nothing else: not the game's menu, the aim or the pointer.
        boolean menuShut = (escapeKey || aimClick || pointClick) && view.worldMenu.shut();
        if (menuShut) {
            if (escapeKey) {
                GameKeyboard.eatKeyPress(ESCAPE_KEY);
            }
            if (aimClick) {
                view.controls.spendRightPress();
            }
            pointer.menuShut();
            pointClick = false;
        }
        // A map held up is put down by Esc or a middle click, and the press is for nothing else.
        if ((escapeKey || pointClick) && !menuShut && HeldMap.putDown(view.index, escapeKey ? "Esc was pressed" : "the middle mouse button was clicked")) {
            if (escapeKey) {
                GameKeyboard.eatKeyPress(ESCAPE_KEY);
            }
            escapeKey = false;
            pointClick = false;
        }
        // With a drag cursor up the game's own Esc puts it away, and the pointer stays as it is.
        boolean escape = escapeKey && !menuShut && DragAim.of(view.index) == null;
        if (escape && pointer.escapeTakes()) {
            // Or the same press would go on to open the game's menu.
            GameKeyboard.eatKeyPress(ESCAPE_KEY);
        }
        String was = TRACE ? pointer.describe() : null;
        int panels = Panels.open(view.index);
        long now = System.nanoTime();
        if (aimButton) {
            aimedAt = now;
        }
        if (now - aimedAt < AFTER_AIM_NANOS && !pointer.byKey()) {
            pointer.passOver(panels);
        }
        PointerMode.Inventory inventoryPanels = pointer.update(inventoryKey, escape, pointClick, panels);
        if (inventoryPanels != PointerMode.Inventory.LEAVE) {
            Panels.showInventory(view.index, inventoryPanels == PointerMode.Inventory.OPEN);
        }
        // The inventory key over the quick loot list opens the panels on what the list is of.
        ItemContainer listed = view.quickLoot.container();
        if (inventoryPanels == PointerMode.Inventory.OPEN && listed != null && !Panels.showOpened(view.index, listed)) {
            Log.info("the loot panel of player " + (view.index + 1) + " did not take the " + listed.getType() + " the quick loot list was of");
        }
        keepPanels(view.player());
        if (TRACE && !was.equals(pointer.describe())) {
            Log.info("pointer " + pointer.describe());
        }
    }

    /**
     * Keeps the inventory and loot panels open with the look (InventoryStaysOpen), as KeptPanels
     * says for this frame. Where the game has not made both panels yet, they are shown on the next.
     */
    private void keepPanels(IsoPlayer player) {
        boolean was = keptPanels.kept();
        switch (keptPanels.frame(Part.INVENTORY_STAYS_OPEN.on(), !pointer.on(), player.isAiming())) {
            case SHOW -> {
                if (!Panels.showUnfolded(view.index)) {
                    keptPanels.notShown();
                }
            }
            case FOLD -> Panels.fold(view.index);
            case LET_GO -> letGoOfPanels(!pointer.byKey());
            case NONE -> { }
        }
        if (keptPanels.kept() && !was) {
            pointer.keepPanels(true);
            lootFollow.reset();
            Log.info("the inventory and loot panels of player " + (view.index + 1) + " are kept open in first person");
        }
    }

    /**
     * The panels are the game's again, and hidden where hide says: in first person with the
     * pointer not out for the inventory, where they would be closed without the option.
     */
    private void letGoOfPanels(boolean hide) {
        // PointerMode keeps the panels exactly as long as KeptPanels does: with it off, I and Esc close them again.
        pointer.keepPanels(false);
        lootFollow.reset();
        if (hide) {
            Panels.showInventory(view.index, false);
        }
        Log.info("the inventory and loot panels of player " + (view.index + 1) + " are no longer kept open");
    }

    /**
     * Has the loot panel show what the crosshair is on within reach, as Interact would open it: a
     * container, the half of a fridge the view is on, or a body; the floor for something lying on
     * it; and with the crosshair on none of those, a body the character stands over. The panel
     * shows only what the game has put among its containers round the character.
     */
    private void followLoot(IsoPlayer player, IsoObject found, long now) {
        ItemContainer target = null;
        if (!player.isAiming()) {
            if (found instanceof IsoWorldInventoryObject lying) {
                IsoGridSquare from = player.getCurrentSquare(), at = lying.getSquare();
                if (from != null && at != null && at.getZ() == from.getZ() && Math.abs(at.getX() - from.getX()) <= 1 && Math.abs(at.getY() - from.getY()) <= 1) {
                    target = Panels.floor(view.index);
                }
            } else if (found != null) {
                CentreUse.Use use = keyUse(player, found);
                if (use != null && use.route() == CentreUse.Route.CONTAINER) {
                    target = use.container();
                }
            }
            if (target == null) {
                target = bodyUnderfoot(player);
            }
        }
        if (lootFollow.asks(target, now)) {
            lootFollow.taken(Panels.showInLoot(view.index, target));
        }
    }

    /**
     * The container of a person's body on the character's square, or null, found as the game's
     * loot panel finds it (ISInventoryPage.refreshBackpacks): it lists what lies there with a
     * container in order, and stops at the first animal's body.
     */
    private static ItemContainer bodyUnderfoot(IsoPlayer player) {
        IsoGridSquare square = player.getCurrentSquare();
        if (square == null) {
            return null;
        }
        java.util.ArrayList<IsoMovingObject> lying = square.getStaticMovingObjects();
        for (int i = 0; i < lying.size(); i++) {
            if (lying.get(i) instanceof IsoDeadBody body && body.getContainer() != null) {
                if (body.isAnimal()) {
                    return null;
                }
                return body.getContainer();
            }
        }
        return null;
    }

    /**
     * Whether holding the key on what the reticle is on does something a tap does not (holdUse),
     * so the key waits to see if it is held: climbs through a window or a hole, or takes all that
     * is in a container.
     */
    boolean holdableAtCentre() {
        IsoPlayer player = view.player();
        if (keyRefused(player) || player.getVehicle() != null || !reticleOnScreen) {
            return false;
        }
        IsoObject found = centre(player);
        CentreUse.Use tap = keyUse(player, found);
        CentreUse.Use hold = holdUse(player, found, tap, lootFor(player, found, tap, true), true);
        return hold != null && hold != tap;
    }

    /** What the key would act on at the reticle, or null (CentreUse.under). */
    private IsoObject centre(IsoPlayer player) {
        return view.centreUse.under(reticleLine, floorUp(player), player, IsoWorld.instance.currentCell);
    }

    /** The climb through a hole the reticle is on, or null: see HoleHop, which says why not where say. */
    private HoleHop.Hop hopAtCentre(boolean say) {
        IsoPlayer player = view.player();
        if (!Rules.climbThroughHoles() || player.getVehicle() != null || !reticleOnScreen || player.isAiming()
                || player.getCurrentState() == ClimbOverFenceState.instance()) {
            return null;
        }
        return HoleHop.find(reticleLine, view.worldScene.terrain, player, say);
    }

    /**
     * What a tap of the Interact key would do with the reticle on found (centre), before the world
     * menu: the one decision both the key and the label under the reticle (InteractLabel) take.
     * Null where the key is left to the game.
     */
    private CentreUse.Use keyUse(IsoPlayer player, IsoObject found) {
        return view.centreUse.decide(found, reticleLine, floorUp(player), player, view.onMouse());
    }

    /**
     * What holding the Interact key would do with the reticle on found, by ClickRules.held, where
     * tap is what a tap would (keyUse): the one decision the key, the wait for its hold and the
     * label take. tap itself where holding does nothing more. say: HoleHop says why there is no
     * hole to climb through.
     *
     * A container never looked in is empty until the game looks in it, so it is looked in first, as
     * the game's loot panel looks in each one it lists round the character (Panels.explore): alone
     * that fills it at once, and on a server its items come some frames later, until when holding
     * the key does what a tap does.
     */
    private CentreUse.Use holdUse(IsoPlayer player, IsoObject found, CentreUse.Use tap, ItemContainer container, boolean say) {
        boolean loot = container != null;
        if (loot && !container.isExplored()) {
            Panels.explore(view.index, container, player);
        }
        boolean climbable = CentreUse.climbable(found, player), empty = loot && container.getItems().isEmpty();
        HoleHop.Hop hop = ClickRules.holeMatters(climbable, loot, empty) ? hopAtCentre(say) : null;
        return switch (ClickRules.held(climbable, loot, empty, hop != null)) {
            case CLIMB -> CentreUse.Use.of(CentreUse.Route.CLIMB, found, InteractWords.Does.CLIMB_THROUGH);
            case TAKE_ALL -> new CentreUse.Use(CentreUse.Route.TAKE_ALL, found, InteractWords.Does.TAKE_ALL, container, null);
            case HOLE -> new CentreUse.Use(CentreUse.Route.HOLE, null, InteractWords.Does.CLIMB_THROUGH, null, hop);
            case AS_TAP -> tap;
        };
    }

    /**
     * The container the quick loot list is for with the reticle on found, where tap is what a tap
     * would do (keyUse), or null: the one a tap shows in the loot panel, and for a controller
     * player, whose key the game keeps there, the one it would show with a pointer (CentreUse.lootable).
     */
    private ItemContainer lootAt(IsoPlayer player, IsoObject found, CentreUse.Use tap) {
        if (tap != null && tap.route() == CentreUse.Route.CONTAINER) {
            return tap.container();
        }
        if (tap != null || found == null || view.onMouse()) {
            return null;
        }
        return view.centreUse.lootable(found, reticleLine, floorUp(player), player);
    }

    /**
     * The container a tap of the key would loot with the reticle on found, where tap is what a
     * tap would do (keyUse), or null: the one a tap shows in the loot panel, and for a controller
     * player the one the quick loot list is up for, only while the list takes the controller's
     * Interact (QuickLoot.padTakes), so every other press stays the game's. fresh: the reticle is
     * looked under now, and a list for something else than it is on takes nothing; otherwise the
     * list's, as the label takes it each frame.
     */
    private ItemContainer lootFor(IsoPlayer player, IsoObject found, CentreUse.Use tap, boolean fresh) {
        if (tap != null && tap.route() == CentreUse.Route.CONTAINER) {
            return tap.container();
        }
        if (tap != null || found == null || view.onMouse() || !quickLootUsable(player)) {
            return null;
        }
        ItemContainer listed = view.quickLoot.padTakes(System.nanoTime());
        if (listed == null || !fresh) {
            return listed;
        }
        return view.centreUse.lootable(found, reticleLine, floorUp(player), player) == listed ? listed : null;
    }

    /** Whether the gap that keeps the quick lists off has been logged, so it is once. */
    private boolean quickGapSaid;

    private void hideQuickLists() {
        view.quickLoot.hide();
        view.quickActions.hide();
    }

    /**
     * Keeps the quick loot list up for the container the reticle is on (lootAt), looked for a few
     * times a second, and gone at once wherever it may not take input (quickLootUsable).
     */
    private void lookForLoot(IsoPlayer player, IsoObject found, long now) {
        if (!quickLootUsable(player)) {
            view.quickLoot.hide();
            return;
        }
        if (!view.onMouse()) {
            QuickPanel.wrapPrompt();
        }
        if (view.quickLoot.panel.looking(now)) {
            view.quickLoot.look(lootAt(player, found, keyUse(player, found)), player, now);
        }
        view.quickLoot.panel.taking(true, now);
    }

    /**
     * Keeps the actions list up for the door, window or curtain the reticle is on (QuickActions),
     * looked for a few times a second, and gone at once wherever it may not take input
     * (quickActionsUsable).
     */
    private void lookForActions(IsoPlayer player, IsoObject found, long now) {
        if (!quickActionsUsable(player)) {
            view.quickActions.hide();
            return;
        }
        if (!view.onMouse()) {
            QuickPanel.wrapPrompt();
        }
        if (view.quickActions.panel.looking(now)) {
            boolean of = found != null && CentreUse.hasActions(found);
            view.quickActions.look(of ? found : null, of ? InteractLabel.words(keyUse(player, found)) : null, player, now);
        }
        view.quickActions.panel.taking(true, now);
    }

    private boolean quickLootUsable(IsoPlayer player) {
        return Part.QUICK_LOOT.running() && quickListUsable(player);
    }

    /**
     * As a list may be up, and while the character is not busy with a timed action, such as the
     * one last picked, or placing something, or dragging a body, when the game's menu for one thing
     * has the window behind the character in it as well.
     */
    private boolean quickActionsUsable(IsoPlayer player) {
        return Part.QUICK_ACTIONS.running() && player.getCharacterActions().isEmpty() && DragAim.of(view.index) == null
                && !player.isDraggingCorpse() && quickListUsable(player);
    }

    /**
     * Whether a list beside the crosshair may be up and take input: its patches are in, the game
     * takes the Interact key from the player, the character does not aim, and for a controller
     * player no menu or panel of the game has the controller (its joypad focus).
     */
    private boolean quickListUsable(IsoPlayer player) {
        if (keyRefused(player) || player.isAiming() || !view.onMouse() && QuickPanel.padFocused(view.index)) {
            return false;
        }
        String gap = Agent.quickListsGap();
        if (gap != null && !quickGapSaid) {
            quickGapSaid = true;
            Log.info("the lists beside the crosshair of player " + (view.index + 1) + " are not shown: " + gap);
        }
        return gap == null;
    }

    /** Called with a turn of the mouse wheel: whether one of the mouse player's quick lists took it. */
    boolean quickWheel(int notch) {
        if (!lookCaptured || !view.onMouse()) {
            return false;
        }
        IsoPlayer player = view.player();
        return quickLootUsable(player) && view.quickLoot.panel.wheel(notch) || quickActionsUsable(player) && view.quickActions.panel.wheel(notch);
    }

    /** Called with the d-pad up or down of this player's controller as the game's Lua reads it: what it is to read (QuickPanel.pad). */
    boolean quickPad(boolean held, boolean upward) {
        long now = System.nanoTime();
        boolean focused = QuickPanel.padFocused(view.index);
        return view.quickActions.panel.pad(view.quickLoot.panel.pad(held, upward, focused, now), upward, focused, now);
    }

    /**
     * Called by the controller prompt with whether the game has an action of its own on the
     * Interact button: the words for what a tap of it does with the list that is up, in place of
     * the game's, or null where the button is the game's. The loot list leaves the button to an
     * action of the game's. A row the player has moved to in the actions list does not: the game's
     * own on a door or a window is what the first row does.
     */
    String quickPrompt(boolean gameAction) {
        long now = System.nanoTime();
        IsoPlayer player = view.player();
        view.quickLoot.prompted(gameAction, now);
        if (quickLootUsable(player) && view.quickLoot.padTakes(now) != null) {
            return Translator.getText(InteractWords.Does.TAKE_ROW.key);
        }
        String row = quickActionsUsable(player) ? view.quickActions.row(view.quickActions.of(), now) : null;
        view.quickActions.prompted(row, now);
        return row;
    }

    /**
     * The words of the row of the actions list a tap of the key does with the reticle on found, or
     * null where it does what it does without the list.
     */
    private String actionRow(IsoPlayer player, IsoObject found) {
        if (!quickActionsUsable(player)) {
            return null;
        }
        long now = System.nanoTime();
        String row = view.quickActions.row(found, now);
        return row != null && (view.onMouse() || view.quickActions.padTakes(row, now)) ? row : null;
    }

    /** The world menu the key opens where it acts on nothing else, or null. */
    private CentreUse.Use menuUse(IsoPlayer player) {
        if (!view.onMouse()) {
            return null;
        }
        // A sink or a table: the game's own key does nothing for it in this view, and its menu is what a player wants of it.
        IsoObject standing = view.centreUse.standingFor(reticleLine, floorUp(player), player, IsoWorld.instance.currentCell);
        return standing == null ? null : CentreUse.Use.of(CentreUse.Route.MENU, standing, InteractWords.Does.MENU);
    }

    /**
     * Called as the Interact key goes down with the mouse turning the view: acts on what the
     * last picture drew under the reticle, and says whether anything was there for it. Held
     * (climb), it climbs through the window or the hole the reticle is on, or takes all that is in
     * the container it is on. In a vehicle the key
     * is the game's, which gets out with it.
     */
    boolean useAtCentre(boolean climb) {
        IsoPlayer player = view.player();
        if (keyRefused(player) || player.getVehicle() != null || !reticleOnScreen) {
            return false;
        }
        IsoObject found = centre(player);
        CentreUse.Use use = keyUse(player, found);
        ItemContainer loot = lootFor(player, found, use, true);
        if (!climb && view.quickLoot.takes(loot)) {
            view.quickLoot.take(player);
            return true;
        }
        if (!climb && actionRow(player, found) != null) {
            view.quickActions.pick(found, player);
            return true;
        }
        if (climb) {
            use = holdUse(player, found, use, loot, true);
        }
        if (use != null && use.route() == CentreUse.Route.HOLE) {
            HoleHop.go(player, use.hop());
            return true;
        }
        if (use != null && use.route() == CentreUse.Route.TAKE_ALL) {
            // Done or not, the hold was for Take All: where the game would not have it, that is logged and nothing else opens.
            view.centreUse.act(use, player);
            return true;
        }
        CentreUse.Outcome outcome = use == null ? CentreUse.Outcome.NOTHING : view.centreUse.act(use, player);
        if (outcome == CentreUse.Outcome.CONTAINER) {
            pointer.open();
        }
        if (outcome == CentreUse.Outcome.NOTHING) {
            CentreUse.Use menu = menuUse(player);
            if (menu != null && view.worldMenu.openFor(menu.object(), IsoCamera.getScreenLeft(view.index) + reticleX, IsoCamera.getScreenTop(view.index) + reticleY)) {
                if (TRACE) {
                    Log.info("interact at the reticle: the world menu for " + menu.object());
                }
                return true;
            }
        }
        if (TRACE) {
            Log.info("interact at the reticle: " + outcome + " on " + Thread.currentThread().getName());
        }
        return outcome != CentreUse.Outcome.NOTHING;
    }

    /**
     * Gives the label under the reticle what a tap and a hold of the key would do now, with the
     * reticle on found, the same decision useAtCentre takes. Nothing while the character aims or
     * is busy with a timed action, and none at all while the game is paused or takes no
     * Interact key from the player.
     */
    private void label(IsoPlayer player, IsoObject found, long now) {
        if (keyRefused(player)) {
            view.interactLabel.hide();
            return;
        }
        if (!Part.INTERACT_LABEL.on() || player.isAiming() || !player.getCharacterActions().isEmpty()) {
            view.interactLabel.update(null, null, null, player, now);
            return;
        }
        CentreUse.Use tap = keyUse(player, found);
        ItemContainer loot = lootFor(player, found, tap, false);
        CentreUse.Use hold = holdUse(player, found, tap, loot, false);
        if (view.quickLoot.takes(loot)) {
            tap = new CentreUse.Use(CentreUse.Route.CONTAINER, found, InteractWords.Does.TAKE_ROW, loot, null);
        } else if (tap == null) {
            tap = menuUse(player);
        }
        view.interactLabel.update(tap, hold == tap || hold == null ? null : hold, actionRow(player, found), player, now);
    }

    /**
     * Whether the game takes no Interact key from the player now: paused, busy with what sets its
     * ignore-context-key flag, or with a controller that a menu has or that is placing something.
     * The key path asks too: a window press held into a pause still reaches the climb when its hold
     * runs out, and the flag does not stop the key reaching the mod.
     */
    private static boolean keyRefused(IsoPlayer player) {
        return GameTime.isGamePaused() || player.isIgnoreContextKey() || !player.getCharacterInputComponent().isInteractButtonActive();
    }

    /** The height of the floor a player stands on, in tiles above level 0. */
    private float floorUp(IsoPlayer player) {
        return player.getZ() * ViewCamera.LEVEL_HEIGHT + view.worldScene.terrain.lift(player.getX(), player.getY(), player.getZ());
    }

    /** Whether the mouse is out as a pointer over the first person picture. */
    boolean pointerOut() {
        return active() && pointer.on();
    }

    /**
     * What the game's world menu is for at a place on the screen: what the line from the eye
     * through it meets, in the picture as it was last drawn, the head's turn and lean included.
     * Null where it meets nothing, or no picture has been drawn.
     *
     * @param x across the game's window, in pixels
     * @param y down it
     */
    IsoObject underPointer(float x, float y) {
        ViewCamera.Pose line = lineThrough(x, y);
        if (line == null) {
            return null;
        }
        IsoPlayer player = view.player();
        return view.centreUse.forMenu(line, floorUp(player), player, IsoWorld.instance.currentCell);
    }

    /**
     * Acts on what is under the pointer at a place on the screen, as the Interact key does on
     * what is under the reticle, and as the game's own left click does in its own view.
     *
     * @param x across the game's window, in pixels
     * @param y down it
     */
    void useAtPointer(float x, float y) {
        IsoPlayer player = view.player();
        ViewCamera.Pose line = lineThrough(x, y);
        if (player.getVehicle() != null || line == null) {
            return;
        }
        CentreUse.Outcome outcome = view.centreUse.press(line, floorUp(player), player, IsoWorld.instance.currentCell, true);
        if (outcome == CentreUse.Outcome.CONTAINER) {
            // Opened as the Interact key opens one, it is put away as that one is: the pointer button or Escape shuts it.
            pointer.open();
        }
        if (TRACE) {
            Log.info("use at the pointer (" + x + ", " + y + "): " + outcome);
        }
    }

    /** The line from the eye through a place on the screen in the picture as it was last drawn, or null before one is drawn. */
    private ViewCamera.Pose lineThrough(float x, float y) {
        float aspect = view.worldScene.drawnAspect();
        if (aspect == 0f || pictureTanHalf == 0f) {
            return null;
        }
        float across = ((x - IsoCamera.getScreenLeft(view.index)) / IsoCamera.getScreenWidth(view.index) * 2f - 1f) * pictureTanHalf * aspect;
        float up = (1f - (y - IsoCamera.getScreenTop(view.index)) / IsoCamera.getScreenHeight(view.index) * 2f) * pictureTanHalf;
        pointerLine.set(pictureView);
        float forwardX = pictureView.forwardX + pictureView.rightX * across + pictureView.upX * up;
        float forwardY = pictureView.forwardY + pictureView.rightY * across + pictureView.upY * up;
        float forwardUp = pictureView.forwardUp + pictureView.rightUp * across + pictureView.upUp * up;
        float length = (float) Math.sqrt(forwardX * forwardX + forwardY * forwardY + forwardUp * forwardUp);
        pointerLine.forwardX = forwardX / length;
        pointerLine.forwardY = forwardY / length;
        pointerLine.forwardUp = forwardUp / length;
        fromTheCharacter(pointerLine);
        return pointerLine;
    }

    /**
     * Moves the start of a line from the picture's camera on along it to where it passes the
     * eye: from behind the character, what the line reaches is measured from them, and nothing
     * between the camera and them is in its way. From the eye it stays where it is.
     */
    private void fromTheCharacter(ViewCamera.Pose line) {
        float passes = Math.max((float) ((trackedView.exactX() - line.exactX()) * line.forwardX + (trackedView.exactY() - line.exactY()) * line.forwardY
                + (trackedView.exactUp() - line.exactUp()) * line.forwardUp), 0f);
        line.moveEye(line.forwardX * passes, line.forwardY * passes, line.forwardUp * passes);
    }

    /** The line from the eye through the pointer. Only its eye and its forward are set. */
    private final ViewCamera.Pose pointerLine = new ViewCamera.Pose();

    /**
     * Keeps the pointer out for a menu just opened over the picture until the menu closes. The
     * right click that opened it is not the aim, whose panels the pointer passes over.
     */
    void holdPointerForMenu() {
        aimedAt = System.nanoTime() - AFTER_AIM_NANOS;
        pointer.forNewest(Panels.open(view.index));
    }

    /** Whether a key of a binding went down this frame. The game eats the press, so its own handlers never see the key come up. */
    private boolean pressed(int key) {
        if (key == 0 || !GameKeyboard.isKeyPressed(key)) {
            return false;
        }
        GameKeyboard.eatKeyPress(key);
        return true;
    }

    /**
     * A controller's aiming stick turns the view, as the mouse does for the player who has
     * one. The game hands the stick over with its own dead zone taken off, and says whether
     * it is the character's at all: while the controller is working one of the game's panels
     * it is not. The turn goes by the square of how far the stick is pushed, so a small push
     * is a fine aim and a full one a quick turn, and by the zoom, as the mouse's does.
     */
    private void stickLook(IsoPlayer player, float seconds) {
        if (!player.getCharacterInputComponent().isJoypadAimingAxisApplied()) {
            return;
        }
        CharacterJoypadAxis2dBinding.Aiming.getValue(player.getJoypadBind(), stick);
        float pushed = Math.min((float) Math.hypot(stick.x, stick.y), 1f);
        float turn = pushed * seconds * view.fieldOfView.zoom() * view.scope.turn();
        setLook(yaw + stick.x * turn * LookSpeed.stickAcross(), pitch - stick.y * turn * LookSpeed.stickUp());
    }

    /**
     * Called with where the game has this player's aim across their part of the screen. For a
     * player with the mouse that is the mouse, which is held ahead of the character along the
     * view already (cursorX). A controller's is a place the game works out from the stick, and
     * the same point ahead is answered in its place, so the game's own aim, which runs from
     * the character to it, is the view direction for a controller too.
     */
    int heldAcross(int stock) {
        IsoPlayer player = view.player();
        return lookCaptured() && player != null && View.onController(player) ? cursorX : stock;
    }

    /** The same, down their part of the screen. */
    int heldDown(int stock) {
        IsoPlayer player = view.player();
        return lookCaptured() && player != null && View.onController(player) ? cursorY : stock;
    }

    /** Called where the game's reticle and aim cursor read the screen column to draw at. */
    public int reticleX(int stock) {
        return landed ? hidesReticle() ? RETICLE_HIDDEN : reticleX : stock;
    }

    /** Called where the game's reticle and aim cursor read the screen row to draw at, counted from the top. */
    public int reticleY(int stock) {
        return landed ? hidesReticle() ? RETICLE_HIDDEN : reticleY : stock;
    }

    /** In a headset the mark is drawn in the world, at the depth of what it is on. */
    private boolean hidesReticle() {
        return view.scope.hidesReticle() || view.controls.turnedOnly() || inHeadset;
    }

    /**
     * Whether the game's own animation has the body, and not the player: a hit or a bite and the
     * struggle with it, being dragged down, knocked or falling over, lying on the ground, getting
     * up from any of those, dying.
     */
    private boolean bodyLeads(IsoPlayer player) {
        // In a seat the eye goes with the vehicle; the game takes a dead player out of it.
        if (player.getVehicle() != null) {
            return false;
        }
        if (player.isDead()) {
            return true;
        }
        State state = player.getCurrentState();
        // Getting up from sitting is the player's own doing; from the ground after a fall it is the end of the fall.
        if (state == PlayerGetUpState.instance()) {
            return bodyLeads;
        }
        return hitReaction(state) || state == PlayerFallDownState.instance() || state == PlayerKnockedDown.instance()
                || state == PlayerOnGroundState.instance();
    }

    /**
     * Whether the game's animation has the view as well as the body: not for a hit or a bite and the struggle with
     * it, which the character stays on its feet through and the view is the mouse's through.
     */
    private boolean bodyWhole(IsoPlayer player) {
        State state = player.getCurrentState();
        if (player.isDead() || state != PlayerGetUpState.instance()) {
            return player.isDead() || !hitReaction(state);
        }
        return bodyWhole;
    }

    private static boolean hitReaction(State state) {
        return state == PlayerHitReactionState.instance() || state == PlayerHitReactionPVPState.instance();
    }

    /** Hands the eye to the head and back as the game's animation takes the body and lets it go: see BodyLed. */
    private void lead(IsoPlayer player, float seconds) {
        if (player != ledPlayer) {
            ledPlayer = player;
            view.bodyLed.reset();
            bodyLeads = false;
            bodyWhole = false;
            risenId = -1;
        }
        boolean wasLed = bodyLeads, wasWhole = bodyWhole, wasHolding = view.bodyLed.holding();
        risen = risenOf(player);
        if (landed) {
            // The game makes a dead character a body on the ground and takes it off the map: it is posed no more, until it rises.
            // Once the zombie it rose as has been posed the player's head is not kept (ModelHead.pose), so the eye stays put
            // while that zombie is not yet on the map, and where its head last was once the game makes it a body in turn.
            boolean posedNoMore = player.isDead() && (player.getCurrentSquare() == null || !view.modelHead.posed(player));
            view.bodyLed.frame(bodyLeads(player), bodyWhole(player), posedNoMore && risen == null, seconds);
        } else {
            view.bodyLed.reset();
        }
        int risenNow = risen == null ? -1 : risen.getID();
        if (risenNow != risenId) {
            Log.info(risen != null
                    ? String.format(Locale.ROOT, "%sthe corpse has risen: the eye is the head of zombie %d, at (%.2f, %.2f, %.2f)", who(), risenNow, risen.getX(), risen.getY(), risen.getZ())
                    : String.format(Locale.ROOT, "%sthe zombie the corpse rose as, %d, is gone from the world, dead again or not posed this frame: the eye is no longer its head", who(), risenId));
            risenId = risenNow;
        }
        bodyLeads = view.bodyLed.leads();
        bodyWhole = view.bodyLed.whole();
        if (DevBuild.ON && (bodyLeads != wasLed || bodyWhole != wasWhole)) {
            State state = player.getCurrentState();
            Log.info(String.format(Locale.ROOT, "%sthe eye is %s (%s, hit reaction '%s'%s)", who(),
                    bodyWhole ? "the head's: the game's animation has the body"
                            : bodyLeads ? "the mouse's: the game's animation has the body, the view stays" : "the mouse's again",
                    state == null ? "no state" : state.getClass().getSimpleName(), player.getHitReaction(), player.isDead() ? ", dead" : ""));
        }
        // From behind the character the camera was the mouse's all along.
        if (wasWhole && !bodyWhole && !player.isDead() && !behind) {
            // The mouse takes the view back facing where the head last did, so nothing turns as it does.
            ViewCamera.Pose head = view.bodyLed.head;
            setLook((float) Math.atan2(head.forwardY, head.forwardX), (float) Math.asin(Math.clamp(head.forwardUp, -1f, 1f)));
        }
        if (view.bodyLed.holding() && !wasHolding) {
            view.bodyLed.heldClean.set(cleanView);
            view.bodyLed.heldTracked.set(trackedView);
            Log.info(String.format(Locale.ROOT, "%sthe game has made the body: the eye stays where the head last was, at (%.2f, %.2f, %.2f) looking (%.2f, %.2f, %.2f)",
                    who(), cleanView.eyeX, cleanView.eyeY, cleanView.eyeUp, cleanView.forwardX, cleanView.forwardY, cleanView.forwardUp));
        }
    }

    /**
     * The zombie a dead player's corpse rose as, once the game has posed its head and while it is
     * in the world: the eye is that head's, as it was the dying body's, through standing up and
     * walking off, and through dying again until the game makes it a body. The game takes the
     * zombie off the map as it does, or as its chunk is let go, so it is found again every frame
     * and never kept. A client does not clear the link when the server takes the zombie away, and
     * the game hands that zombie out again as another: one handed out again is no longer a
     * reanimated player.
     */
    private IsoZombie risenOf(IsoPlayer player) {
        return player.isDead() && player.getReanimatedCorpse() instanceof IsoZombie zombie && zombie.isReanimatedPlayer() && zombie.getCurrentSquare() != null
                && view.modelHead.posed(zombie) ? zombie : null;
    }

    /** The character whose head the eye is in this frame: the player, or the zombie their corpse rose as (risenOf). Logic thread. */
    IsoGameCharacter own(IsoPlayer player) {
        return risen != null ? risen : player;
    }

    /**
     * Makes the clean view the head's, or the share of the way to it the hand-over has reached,
     * while the game's animation has the body.
     *
     * @return how the clean view is turned from the level one at the mouse's yaw, for the lean to go with it: the vehicle's tilt while the head does not lead
     */
    private float[] led(IsoPlayer player, float standsUp) {
        // The aim is the mouse's whatever the eye is: aimView is made from this.
        mouseView.set(cleanView);
        if (view.bodyLed.holding()) {
            cleanView.set(view.bodyLed.heldClean);
            BodyLed.tipped(yaw, cleanView, ledTilt);
            return ledTilt;
        }
        float share = view.bodyLed.share();
        if (share <= 0f) {
            return view.ride.tilt;
        }
        IsoGameCharacter body = risen != null ? risen : player;
        float bodyAngle = view.modelHead.head(body, headTurn, headJoint);
        if (Float.isNaN(bodyAngle)) {
            throw new IllegalStateException("the head leads the eye but the character's skeleton is not posed");
        }
        ViewCamera.Pose head = view.bodyLed.head;
        float x = body.getX(), y = body.getY();
        // The risen zombie's feet are where the picture stands its model: it is stepped as it is drawn (KerbSteps).
        float footUp = risen != null ? view.kerbSteps.up(view.worldScene.terrain, risen, x, y, risen.getZ()) : standsUp;
        BodyLed.look(headTurn, bodyAngle, x, y, footUp, headJoint[0], headJoint[1], headJoint[2], head);
        view.bodyLed.upright(head);
        // Held off walls along the map as the standing eye is, a head thrown back against one stopping short of it, and
        // off the floor as far: face down, the eye ahead of the head's joint is under it.
        float margin = Tracking.settings().collisionMargin;
        float awayX = head.eyeX - x, awayY = head.eyeY - y, reach = (float) Math.hypot(awayX, awayY);
        if (reach > 0f) {
            float room = world.roomForTheEye(x, y, awayX / reach, awayY / reach, reach, margin) / reach;
            head.eyeAt((double) x + awayX * room, (double) y + awayY * room, head.exactUp());
        }
        ledEye[0] = head.exactX();
        ledEye[1] = head.exactY();
        world.holdOffWalls(ledEye, x, y, margin);
        head.eyeAt(ledEye[0], ledEye[1], Math.max(head.exactUp(), (double) footUp + margin));
        if (share < 1f) {
            view.bodyLed.between(mouseView, head, share, cleanView);
        } else {
            cleanView.set(head);
        }
        BodyLed.tipped(yaw, cleanView, ledTilt);
        return ledTilt;
    }

    /** The eye's height with the walk's bob out of it, and out of headOffset. */
    private float steadied(float height, float seconds) {
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw), x = headOffset[0], y = headOffset[1];
        headOffset[0] = y * cos - x * sin;
        headOffset[1] = x * cos + y * sin;
        headOffset[2] = height;
        steady.hold(headOffset, seconds);
        float right = headOffset[0], ahead = headOffset[1];
        headOffset[0] = ahead * cos - right * sin;
        headOffset[1] = ahead * sin + right * cos;
        return headOffset[2];
    }

    private final ViewCamera.Pose room = new ViewCamera.Pose();
    private float leanMost;

    /** Has the view be the headset's: its room at the character's eyes, turned as far as the aim takes it, and the head in it held off the walls. */
    private void placeHead(IsoPlayer player, BaseVehicle vehicle) {
        roomYaw = (float) Math.IEEEremainder(HeadsetRoom.follow(roomYaw, yaw, headset.aimLeft, headset.aimRight), 2 * Math.PI);
        ViewCamera.clean(room, cleanView.exactX(), cleanView.exactY(), cleanView.exactUp(), roomYaw, 0f);
        if (view.ride.tilt != null) {
            ViewCamera.tilt(room, view.ride.tilt);
        }
        float reach = (float) Math.hypot(headset.headAt[0], headset.headAt[2]);
        leanMost = Float.MAX_VALUE;
        if (reach > 0f && world.mapped()) {
            HeadsetRoom.within(room, headset.headAt, headset.headTurn, trackedView);
            float awayX = (float) (trackedView.exactX() - room.exactX()), awayY = (float) (trackedView.exactY() - room.exactY()), away = (float) Math.hypot(awayX, awayY);
            if (away > 1e-4f) {
                float asked = away + LEANS_ON;
                float free = world.roomForTheEye(room.eyeX, room.eyeY, awayX / away, awayY / away, asked, Tracking.settings().collisionMargin);
                leanMost = free < asked ? Math.max(free, 0f) : Float.MAX_VALUE;
            }
        }
        HeadsetRoom.held(headset.headAt, leanMost, leaned);
        HeadsetRoom.within(room, leaned, headset.headTurn, trackedView);
        HeadsetRoom.angles(headset.headTurn, headsetTurn);
        headsetTurn[0] = (float) Math.IEEEremainder(headsetTurn[0] + roomYaw - yaw, 2 * Math.PI);
        view.headTracking.inHeadset(cleanView, trackedView, headsetTurn, vehicle != null);
    }

    /** Hands the frame what its pictures are placed by. */
    private void stand(BaseVehicle vehicle, HeadsetRoom.Stands stands) {
        stands.madeBy = headset.frame;
        stands.room.set(room);
        stands.bodyYaw = roomYaw;
        stands.aimYaw = yaw;
        stands.aimPitch = pitch;
        stands.riding = view.ride.tilt != null;
        if (stands.riding) {
            System.arraycopy(view.ride.tilt, 0, stands.tilt, 0, 9);
        }
        stands.leanMost = leanMost;
        stands.along = -1f;
        HeadsetRoom.holdBoth(headset, stands.cone);
    }

    /** Writes how the frame's view is turned: by the mouse and the head tracking, or in a headset by its room and the head in it. */
    private void howTurned(SmoothMotion.Look look) {
        if (!inHeadset) {
            look.yaw = yaw;
            look.pitch = pitch;
            view.headTracking.turned(look);
            return;
        }
        HeadsetRoom.angles(headset.headTurn, headsetTurn);
        look.yaw = roomYaw;
        look.pitch = 0f;
        look.headYaw = headsetTurn[0];
        look.headPitch = headsetTurn[1];
        look.headRoll = headsetTurn[2];
        look.headAboutUp = true;
    }

    /**
     * Where on the HUD's panel the place aimed at is seen, for what is said of it to stand beside the mark, or at the
     * panel's edge with the mark past it. Tells the frame how far off the mark is.
     */
    private boolean markOnPanel(WorldScene.Frame scene, int index, float x, float y, float up) {
        boolean hidden = view.scope.hidesReticle() || view.controls.turnedOnly();
        scene.stands.along = hidden ? -1f : shotDistance == Float.POSITIVE_INFINITY ? FAR_MARK : shotDistance;
        if (!onPanel(index, x, y, up, ndc)) {
            ndc[0] = 0f;
            ndc[1] = -PANEL_EDGE;
        }
        ndc[0] = Math.clamp(ndc[0], -PANEL_EDGE, PANEL_EDGE);
        ndc[1] = Math.clamp(ndc[1], -PANEL_EDGE, PANEL_EDGE);
        return true;
    }

    private static final float PANEL_EDGE = 0.8f;

    /** Where on the HUD's panel a place in the world is seen from the head, or false where the panel is not in the way of it. */
    private boolean onPanel(int index, float x, float y, float up, float[] ndc) {
        HeadsetRoom.inRoom(room, x, y, up, aimedPlace);
        return HeadsetRoom.onPanel(headset, leaned, aimedPlace, panelShape(index), ndc);
    }

    /** The HUD's panel as a picture: seen from the room's middle, where it faces. */
    private ViewCamera.Pose panelView() {
        HeadsetRoom.within(room, NO_LEAN, headset.panelTurn, panelView);
        return panelView;
    }

    private final ViewCamera.Pose panelView = new ViewCamera.Pose();
    private static final float[] NO_LEAN = new float[3];

    private static float panelShape(int index) {
        return (float) IsoCamera.getScreenWidth(index) / IsoCamera.getScreenHeight(index);
    }

    /** How far off the mark stands with nothing in reach under it, in tiles. */
    static final float FAR_MARK = 30f;

    private float eyeHeight(IsoPlayer player, float seconds) {
        if (view.modelHead.eyeOffset(player, yaw, seconds, headOffset)) {
            return headOffset[2];
        }
        headOffset[0] = 0f;
        headOffset[1] = 0f;
        if (player.isSitOnGround() || player.isSittingOnFurniture()) {
            return EYE_HEIGHT_SITTING;
        }
        return player.isSneaking() ? EYE_HEIGHT_SNEAKING : EYE_HEIGHT_STANDING;
    }

    float frameSeconds() {
        return frameSeconds;
    }

    /**
     * Whether the first person picture is drawn over the whole of the game's own view, so that
     * what the game draws of the weather there is never seen: the eye has landed, and is not on
     * its way between the two views, when the game's own shows through. Called from the game's
     * code on its logic thread, and for Characters on its render thread, which draws the frame
     * the logic thread built a moment before: on the one frame where the two differ the picture
     * is as good as whole.
     */
    public boolean coversTheGamesView() {
        return landed;
    }

    /**
     * Whether the game leaves out drawing the view the picture covers (Agent.coveredPatches), and so
     * works out only the light the mod asks for and spots no room by it: SkipCoveredGameDrawing.
     * Asked on the same threads as coversTheGamesView.
     */
    public boolean skipsTheGamesView() {
        return landed && Part.SKIP_COVERED_GAME_DRAWING.running();
    }

    /** How long the frame before was by the game's reckoning: the step a walk takes in a frame is the length of the frame before, a vehicle's the frame's own. */
    private float realBefore;
    /** The physics' own count of the frames it has moved vehicles in, at the last frame built. */
    private int steppedBefore;

    /** The way the vehicle under the viewer faces, radians, or 0 on foot. */
    private float headingOf(BaseVehicle vehicle) {
        return vehicle == null ? 0f : (float) Math.atan2(view.ride.aheadY, view.ride.aheadX);
    }

    /** Notes where the frame has the eye and how long the movement there took, for the picture to be drawn from where it is by then. */
    private void noteMotion(IsoPlayer player, BaseVehicle vehicle, WorldScene.Frame scene, float sinceLastFrame) {
        if (pictureBehind || GameTime.isGamePaused() || player.isDead() || vehicle != null && !view.ride.driving && Online.joined()) {
            // A car driven on another machine goes by what that one sends, not by the physics' steps here.
            view.smooth.lose();
        }
        GameTime time = GameTime.getInstance();
        float real = time.getRealworldSecondsSinceLastUpdate(), seconds = realBefore;
        realBefore = real;
        if (pictureBehind || GameTime.isGamePaused()) {
            view.walking.lose();
        }
        view.walking.note(0, 0, 0, 0, seconds, sinceLastFrame, false, scene.walking);
        if (vehicle != null && WorldSimulation.instance != null) {
            float physics = time.getPhysicsSecondsSinceLastUpdate();
            // A frame shorter than a step may run none, and the period is then still that of the last that did.
            int stepped = WorldSimulation.instance.getBulletFrameNo();
            seconds = physics > 0f && stepped != steppedBefore ? WorldSimulation.instance.periodSec * real / physics : 0f;
            steppedBefore = stepped;
        }
        // The eye of the picture, less the lean and the head's own turn, which are the player's and not the movement's.
        float heading = headingOf(vehicle);
        view.smooth.note(eye[0], eye[1], eye[2], heading, seconds, sinceLastFrame, vehicle != null, scene.place);
        scene.place.beams = view.headlights.beams;
        scene.place.beamsAlong = vehicle != null ? view.headlights.along : null;
        if (view.crosshair.marksTheWorld() && !inHeadset) {
            // What is marked is marked where this frame has it on the screen.
            scene.place.moves = false;
            scene.walking.moves = false;
        } else if (vehicle == null && scene.place.moves) {
            float goes = (float) Math.hypot(scene.place.goesX, scene.place.goesY);
            if (goes > 0f) {
                scene.place.most = world.roomForTheEye((float) trackedView.exactX(), (float) trackedView.exactY(), (float) scene.place.goesX / goes,
                        (float) scene.place.goesY / goes, (float) SmoothMotion.MOST_ON_FOOT, WorldScene.NEAR_CORNER_DISTANCE);
            }
        }
        SmoothMotion.Look look = scene.place.look;
        look.inHeadset = inHeadset;
        look.byHead = player.isDead() || view.bodyLed.share() > 0f || view.bodyLed.holding();
        look.known = !pictureBehind && !GameTime.isGamePaused() && !bodyLeads && !look.byHead
                && (!view.crosshair.marksTheWorld() || inHeadset) && !Online.joined();
        howTurned(look);
        look.riding = view.ride.tilt != null;
        if (look.riding) {
            System.arraycopy(view.ride.tilt, 0, look.tilt, 0, 9);
        }
        look.mouse = mouseLooks() && haveRawX && haveRawY && !MouseGrab.ISOLATED && !bodyWhole;
        look.cursorX = lastRawX;
        look.cursorY = lastRawY;
        look.perPixel = LookSpeed.radiansPerPixel() * view.fieldOfView.zoom() * view.scope.turn();
        look.aslant = aslant(player);
        view.smooth.rates(look, heading, System.nanoTime());
        if (player.isAiming() && !view.controls.turnedOnly() && !inHeadset) {
            // The game's own reticle is on the screen where this frame put it.
            look.headYawRate = look.headPitchRate = look.headRollRate = 0f;
        }
    }

    /**
     * How far the player's figure is drawn turned from the way the game has it. Run on a forward diagonal, the
     * game turns the player to the way they go; drawn, they face the view, as a mirror should show.
     */
    private float aslant(IsoPlayer player) {
        if (!view.controls.runsAslant()) {
            return 0f;
        }
        Vector2 ahead = player.getForwardDirection();
        return yaw - (float) Math.atan2(ahead.y, ahead.x);
    }

    /** Whether rooms are spotted and squares marked seen by what the view sees (Spotting), the game's view being left undrawn: SpotBySight. */
    public boolean spotsBySight() {
        return skipsTheGamesView() && Part.SPOT_BY_SIGHT.running();
    }

    /**
     * Called as the game's window is about to show or hide its cursor to suit the game. The
     * game shows and hides its pointer as the player aims and fires, and each change puts the
     * window's cursor back where it was before: the look, which goes by how far the cursor
     * has moved, took that for a turn and jumped. While the look has the mouse the window's
     * cursor is the look's alone.
     */
    public boolean holdsMouse() {
        return !MouseGrab.ISOLATED && (MouseGrab.applied || MouseGrab.keeping);
    }

    /** Whether the mouse turns the view: a player on a controller turns it with the stick, and the mouse is the game's. */
    private boolean mouseLooks() {
        return lookCaptured && view.onMouse();
    }

    /** Called at the end of the game's Mouse.update with the cursor column it read. */
    public int cursorX(int raw) {
        if (!mouseLooks()) {
            haveRawX = false;
            return raw;
        }
        if (MouseGrab.moved.get() > 0 || System.nanoTime() - capturedNanos < LOOK_SETTLES_NANOS) {
            haveRawX = false;
        }
        if (haveRawX && !MouseGrab.ISOLATED && (!bodyWhole || behind)) {
            float turn = (raw - lastRawX) * LookSpeed.radiansPerPixel() * view.fieldOfView.zoom() * view.scope.turn();
            mouseTurned += turn;
            mouseMost = Math.max(mouseMost, Math.abs(raw - lastRawX));
            setLook(yaw + turn, pitch);
        }
        lastRawX = raw;
        haveRawX = true;
        return cursorX;
    }

    /** Called at the end of the game's Mouse.update with the cursor row it read, counted from the top. */
    public int cursorY(int raw) {
        if (!mouseLooks()) {
            haveRawY = false;
            return raw;
        }
        if (MouseGrab.moved.get() > 0) {
            haveRawY = false;
            MouseGrab.moved.decrementAndGet();
        }
        if (System.nanoTime() - capturedNanos < LOOK_SETTLES_NANOS) {
            haveRawY = false;
        }
        if (haveRawY && !MouseGrab.ISOLATED && (!bodyWhole || behind)) {
            setLook(yaw, pitch - (raw - lastRawY) * LookSpeed.radiansPerPixel() * view.fieldOfView.zoom() * view.scope.turn());
        }
        lastRawY = raw;
        haveRawY = true;
        return cursorY;
    }

    /**
     * The way the view faces along the map, the head's turn in it, as it was last made: not of
     * length one, and next to nothing while the view is straight up or down. Logic thread.
     */
    void facing(float[] out) {
        out[0] = pictureView.forwardX;
        out[1] = pictureView.forwardY;
    }

    /**
     * Called with the way the game takes the player to be looking when it works out what
     * they can see. The game hides whoever is outside that cone, and its cone is the body's:
     * walking sideways the body faces the way it walks, and a zombie straight ahead of the
     * view, an arm's length off, was gone and back again as the body turned. In first person
     * what the player can see is what the view faces.
     */
    public Vector2 sightVector(Vector2 look) {
        if (!landed) {
            return look;
        }
        return look.set((float) Math.cos(yaw), (float) Math.sin(yaw));
    }

    /** Whether the game has the player sitting on something or on the ground, or turning to sit down on something. */
    private static boolean sitting(IsoPlayer player) {
        return player.isSitOnGround() || player.isSittingOnFurniture() || player.getSitOnFurnitureObject() != null && !player.getCharacterActions().isEmpty();
    }

    /**
     * Called with the direction the movement keys ask for, in world axes. In
     * the game's own view forward is up the screen; here it is where the view
     * faces. With no key down and no aim held the character is turned to face
     * the view, since nothing else in the game does that without the cursor.
     */
    public Vector2 moveVector(Vector2 move) {
        traceMoveX = move.x;
        traceMoveY = move.y;
        // The keys are the view's from the moment first person is asked for, not from the landing: see Stride.
        if (!on) {
            return move;
        }
        IsoPlayer player = view.player();
        if (player == null || player.getVehicle() != null) {
            return move;
        }
        if (move.x == 0f && move.y == 0f) {
            stride.reset();
            movingAside = false;
            walkingAhead = false;
            // While the game's animation has the body it faces where that left it: turned, the struggle would be played to one side.
            // Seen from behind it stands as it stopped, facing the way it went.
            // Sat down, or going to the seat, it faces the way the game sits it: turned, it would sit beside the seat.
            if (!player.isAiming() && !bodyLeads && !behind && !sitting(player)) {
                player.setForwardDirection(forward.set((float) Math.cos(yaw), (float) Math.sin(yaw)));
            }
            return move;
        }
        // Seen from behind the character turns to the way it goes, as in the game's own view: none of the walks that keep it facing the view apply.
        movingAside = !behind && Stride.aside(move.x, move.y);
        keysAhead = behind ? 1f : -move.y / (float) Math.hypot(move.x, move.y);
        walkingAhead = !behind && !movingAside;
        float turn = stride.turn(move.x, move.y, yaw, STOCK_FORWARD_YAW, System.nanoTime());
        float cos = (float) Math.cos(turn);
        float sin = (float) Math.sin(turn);
        move.set(move.x * cos - move.y * sin, move.x * sin + move.y * cos);
        // The game reads the vector with up the screen, its -y, as STOCK_FORWARD_YAW on the ground.
        double way = Math.atan2(move.y, move.x) + STOCK_FORWARD_YAW + Math.PI / 2;
        keysWayX = (float) Math.cos(way);
        keysWayY = (float) Math.sin(way);
        return move;
    }

    private void trace(IsoPlayer player, WorldScene.Frame scene, float zoom) {
        long now = System.nanoTime();
        if (now - lastTrace < TRACE_INTERVAL_NANOS) {
            return;
        }
        lastTrace = now;
        Vector2 facing = player.getForwardDirection();
        player.getAimVector(traceAim);
        Log.info(String.format(Locale.ROOT,
                "trace yaw %.1f pitch %.1f at (%.2f, %.2f, %.2f) facing (%.2f, %.2f) aim (%.2f, %.2f) aiming %b keys (%.2f, %.2f)"
                        + " cursor (%d, %d) zoom %.2f offset (%.0f, %.0f) captured %b pointer %s | %s | reticle (%d, %d) ndc (%.4f, %.4f)"
                        + " shot distance %.3f render eye (%.3f, %.3f, %.3f) looking (%.2f, %.2f, %.2f)%s%s | %s | %s | %s",
                Math.toDegrees(yaw), Math.toDegrees(pitch), player.getX(), player.getY(), player.getZ(),
                facing.x, facing.y, traceAim.x, traceAim.y, player.isAiming(), traceMoveX, traceMoveY,
                cursorX, cursorY, zoom, IsoCamera.getOffX(), IsoCamera.getOffY(), lookCaptured, pointer.describe(), view.headTracking.describe(),
                reticleX, reticleY, ndc[0], ndc[1], shotDistance, trackedView.eyeX, trackedView.eyeY, trackedView.eyeUp,
                trackedView.forwardX, trackedView.forwardY, trackedView.forwardUp,
                risen == null ? "" : String.format(Locale.ROOT, " the head of risen zombie %d at (%.2f, %.2f, %.2f)", risen.getID(), risen.getX(), risen.getY(), risen.getZ()),
                !pictureBehind ? "" : String.format(Locale.ROOT, " seen from behind at (%.3f, %.3f, %.3f) looking (%.2f, %.2f, %.2f), %.2f tiles from the eye, aimed %.2f, cramped %.2f, sprint %.2f",
                        pictureView.exactX(), pictureView.exactY(), pictureView.exactUp(), pictureView.forwardX, pictureView.forwardY, pictureView.forwardUp,
                        distance(pictureView, trackedView), thirdPerson.aimShare(), thirdPerson.crampShare(), thirdPerson.sprintShare()),
                scene.describe(), view.controls.describe(), view.viewModel.describe()));
    }
}
