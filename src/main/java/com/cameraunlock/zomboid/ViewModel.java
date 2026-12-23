package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Stack;
import org.joml.Vector3f;
import zombie.GameTime;
import zombie.characters.CharacterTimedActions.BaseAction;
import zombie.characters.IsoPlayer;
import zombie.characters.WornItems.WornItems;
import zombie.core.Core;
import zombie.core.skinnedmodel.model.ModelInstance;
import zombie.inventory.InventoryItem;
import zombie.inventory.types.AlarmClock;
import zombie.inventory.types.AlarmClockClothing;
import zombie.inventory.types.HandWeapon;
import zombie.inventory.types.WeaponType;
import zombie.iso.Vector2;
import zombie.network.GameClient;
import zombie.scripting.objects.ItemBodyLocation;
import zombie.scripting.objects.ModelAttachment;
import zombie.scripting.ScriptManager;
import zombie.scripting.objects.ModelScript;

/**
 * The weapon in the viewer's hands as a first person game shows it: low and to the right at
 * the hip, raised to the middle of the picture with the sights up, lagging a turn of the view,
 * swaying with each step, kicking with each shot, and swung across the view when it is
 * something to hit with.
 *
 * Nothing the game simulates is touched. The game goes on posing the character as it does for
 * its own view, and the shot leaves where it always did. Only where the picture draws the
 * weapon and the hands on it changes: they are moved from where the game's animation has
 * them to a place before the eye, and the arms behind the hands are the picture's own, from
 * where a person's shoulders are. Each hand is turned on what it holds to meet its arm.
 *
 * The game's logic thread works out how the weapon is held this frame and the render thread
 * reads the last of it whole.
 */
public final class ViewModel {
    final View view;

    ViewModel(View view) {
        this.view = view;
    }


    /**
     * How the weapon is held this frame.
     *
     * @param item      the game's name for what is held
     * @param itemId    the game's id of the very thing held, which another of the same kind does not share
     * @param firearm   whether it is aimed down its sights, as against swung
     * @param bothHands whether it is held in the left hand too
     * @param attack    how it is being hit with, or was last: one of ViewModelMath's ways
     * @param reached   how far an attack is to landing: 0 with none, 1 as it lands
     * @param past      how far past landing it is: 0 until it lands, up to 1
     * @param struck    whether it landed on something
     * @param aim       0 at the hip, 1 with the sights up
     * @param nearness  one over how far off the aim meets the world, in tiles: 0 with nothing in reach
     * @param lowered   0 held ready, 1 lowered to run
     * @param swayYaw   how far the weapon is behind a turn of the view to the right, radians
     * @param swayPitch the same for a turn upwards
     * @param bobX      where the step has it, to the right, tiles
     * @param bobY      and upwards
     * @param recoil    1 on the frame of a shot, falling to nought: how far the hip crosshair's ticks are thrown apart
     * @param kickPitch how far the last shots have thrown the muzzle up, radians
     * @param kickYaw   and over to the right, radians
     * @param kickRoll  and its top over to the left, radians
     * @param kickUp    how far they have thrown the weapon up, tiles
     * @param kickBack  and back towards the eye, tiles
     * @param dip       1 just after landing or crouching, falling to nought
     * @param skin      which of the game's skins the holder's body wears, 0 the palest
     * @param female    whether the holder is a woman
     * @param action    how the weapon's action is worked and how it is loaded: one of ArmActs' kinds
     * @param cycled    how long ago the shot was that the action is being worked after, in seconds, or less than nought
     * @param doing     what the holder is doing to the weapon besides holding it: one of ArmActs' doings
     * @param done      how long the holder has been doing that, in seconds
     * @param rounds    how many rounds the weapon holds now
     * @param spent     how many of them a revolver has fired and still holds, the game counting them among its rounds until they are thrown out
     * @param round     how far through loading one round the hand is, 0 to 1
     * @param handled   0 held ready, 1 brought up before the eye and tipped over to be loaded
     * @param pace      how long the game is taken to be over what the holder is doing, in seconds
     * @param seated    how long ago the game finished loading a magazine, in seconds, or less than nought
     * @param drawn     1 as a weapon is taken in hand, falling to nought as it comes up into the picture
     * @param worked    1 while the right hand works a bolt or a lever, nought otherwise, eased between
     * @param clip      whether the weapon has a magazine in it
     * @param out       how long ago the magazine left the weapon while it is being loaded or unloaded, in seconds, or less than nought if none has
     * @param fetching  how long a magazine has been on its way to the weapon, in seconds, or less than nought
     * @param fetchTakes how long the game is taken to be over that, in seconds
     * @param leftFree  whether the left hand holds nothing
     * @param swungAs   for something swung, which of MeleeHold's classes the game puts it in
     * @param own       for a firearm, the mod's own model that stands for it, as OwnModel.of said when this was made, or null
     * @param paused    whether the game is paused this frame: what the action threw hangs where it is
     * @param shots     how many shots the holder has taken with what has been held, counted up from when the game began
     * @param chambered whether the weapon has a round in its chamber
     * @param gunModel  for a firearm, the name of the game's model of it as the item has it, which a model it draws while the gun is worked may stand in for
     * @param backAimed for a firearm, how far its shots throw it back toward the eye at the most with the sights up, in tiles (Kick.backMost), and a
     *                  pump's pull
     * @param fished    for a fishing rod the game's fishing has out, how it is held for that, as ViewModelMath.attack gives a hold, or null
     * @param fishing   how far the rod has come from where it is held as a weapon to `fished`, 0 to 1
     * @param crank     how far round the handle of the rod's reel is, in radians, while the left hand is on it, or NaN
     */
    record Held(String item, int itemId, boolean firearm, boolean bothHands, int attack, float reached, float past, boolean struck, float aim, float nearness, float lowered,
            float swayYaw, float swayPitch, float bobX, float bobY, float recoil, float kickPitch, float kickYaw, float kickRoll, float kickUp, float kickBack,
            float dip, int skin, boolean female,
            int action, float cycled, int doing, float done, int rounds, int spent, float round, float handled, float pace, float seated, float drawn, float worked,
            boolean clip, float out, float fetching, float fetchTakes, boolean leftFree, int swungAs, OwnModel own, boolean paused, int shots, boolean chambered,
            String gunModel, float backAimed, float[] fished, float fishing, float crank) {
        /**
         * The mod's own model drawn for it: decided once, as this was made, so that where it is
         * held, the hands on it and what is drawn agree on the frame a model comes onto the
         * graphics card. Null where the game's is drawn, and once the model has been given back.
         */
        OwnModel ownDrawn() {
            return own != null && own.onCard ? own : null;
        }
    }

    /** What is held, or null with no weapon in hand, and while the hands are busy with a timed action. */
    volatile Held held;

    /**
     * A shove or a stamp made with no weapon in hand, which the mod's own arms show. A hand with
     * something else in it, a torch or a bag, keeps it through the shove.
     *
     * @param way       one of BareHands' ways
     * @param reached   as Held's
     * @param past      as Held's
     * @param struck    as Held's
     * @param rightFull whether the right hand has something in it
     * @param leftFull  and the left
     * @param skin      as Held's
     * @param female    as Held's
     */
    record Bare(int way, float reached, float past, boolean struck, boolean rightFull, boolean leftFull, int skin, boolean female) {}

    /** The shove or stamp under way with no weapon in hand, or null. */
    volatile Bare bare;

    /**
     * A timed action the hands are busy with before the eye.
     *
     * @param kind   the way of working it is: one of TimedActs' kinds
     * @param low    whether it is worked at something on the floor
     * @param time   how long it has gone on, in seconds
     * @param done   how much of it the game has done, 0 to 1: its progress bar
     * @param up     0 with the hands below the picture, 1 up at the work
     * @param anim   the game's name for its animation of it
     * @param skin   which of the game's skins the body wears, 0 the palest
     * @param female whether the body is a woman's
     * @param watch  the watch glanced at, for a glance (TimedActs.WATCH), and null for anything else
     * @param pitch  the clean view's pitch, radians: a glance raises the arm in the body's axes
     * @param seated whether the player is in a vehicle seat, where the map is held in one hand
     * @param pointerU with pointerV, where the player is on the held map's sheet, across it and up it from its lower left corner as shares
     * @param tilesAcross how many tiles the held map's sheet covers across its width, for its scale bar
     * @param stir   how much the walk stirs the held map's sheet, 0 standing, 1 at a walk
     */
    record Task(int kind, boolean low, float time, float done, float up, String anim, int skin, boolean female, Watch watch, float pitch, boolean seated,
            float pointerU, float pointerV, float tilesAcross, float stir) {}

    /**
     * A watch on a wrist as it is glanced at.
     *
     * @param left       whether it is on the left wrist
     * @param digital    whether it shows the time in figures, as the game's clock does for it
     * @param type       the game's name for it, which says what it looks like
     * @param timeOfDay  the time of day it shows, hours, as the game's clock shows it (WatchFace.shown)
     * @param twentyFour whether the game's clock is set to show 24 hours
     */
    record Watch(boolean left, boolean digital, String type, float timeOfDay, boolean twentyFour) {}

    private final WatchGlance glance = new WatchGlance();
    /** Whether the last glance was looked for by the head: see glancing. */
    private boolean glanceByHead;
    /** The watch worn on each wrist, the right's then the left's, as last looked for: its name, null with none, and whether it is digital. */
    private final String[] watchTypes = new String[2];
    private final boolean[] watchDigital = new boolean[2];
    private int watchAsked;
    /** Which wrist the glance is at, and the watch on it as last shown, made again only as what it shows changes. */
    private boolean glanceLeft;
    private Watch watch;

    /** The timed action the hands are busy with, or null. While there is one, nothing is held up. */
    volatile Task task;

    /** The hands come up to a timed action, to within a twentieth, in three of these, and go down from it as fast. */
    private static final float TASK_SECONDS = 0.08f;
    /** Nearer than this to below the picture, hands leaving a timed action are gone. */
    private static final float TASK_GONE = 0.02f;
    private String taskAnim;
    private final HashSet<String> animsSaid = new HashSet<>();
    private int taskWearAsked;
    /** How far up the hands are left when one action follows another of another kind. */
    private static final float TASK_BETWEEN = 0.4f;
    /** How much a run stirs the held map's sheet against a walk, and how fast the stir follows the pace, seconds. */
    private static final float MAP_STIR_MOST = 1.6f, MAP_STIR_SECONDS = 0.3f;
    /** Where the player was when the held map was last drawn, and whether it was drawn on the frame before, and how much the walk stirs its sheet. */
    private float mapX, mapY, mapStir;
    private boolean mapWalked;
    private int taskKind;
    private boolean taskLow;
    /** The last animation busy sorted, its kind, and whether it is low with the Loot animation's LootPosition Low, and with none. */
    private String sortedAnim;
    private int sortedKind;
    private boolean sortedLow, sortedLowAlone;
    private float taskTime, taskUp, taskDone;

    /** The muzzle's attachment in the game's model scripts. Its own z axis runs along the barrel. */
    private static final String MUZZLE = "muzzle";

    /** The crosshair's ticks come back together, to within a twentieth, in three of these: 150 ms. */
    static final float RECOIL_SECONDS = 0.05f;
    /** What a shove with nothing in hand is taken to weigh, for how hard it lands and how long it stops: see HitStop. */
    static final float BARE_WEIGHT = 1.5f;
    /** Shots faster than that do not throw them further apart than this. */
    private static final float RECOIL_MOST = 1.5f;
    /** What a shot does to the weapon. */
    final Kick kick = new Kick();
    private static final float LOWER_SECONDS = 0.12f;
    private static final float SWAY_SECONDS = 0.08f;
    /** How far behind the view the weapon is for each radian a second the view turns. */
    private static final float SWAY_LAG = 0.03f;
    private static final float SWAY_MOST = (float) Math.toRadians(4);
    private static final float BOB_SECONDS = 0.15f;
    /** The speed of a walk, in tiles a second: the bob is whole at it. */
    private static final float WALK_SPEED = 1.6f;
    private static final float BOB_MOST = 1.6f;
    /** How far a step carries, in tiles. */
    private static final float STRIDE = 0.75f;
    /** Further than this in a second is not walking: the character was put somewhere else. */
    private static final float FASTEST = 12f;
    private static final float DIP_FALLS = 0.12f, DIP_SHOWS = 0.04f;

    /** The barrel turns to a new aim point over this long: the point jumps from a doorpost to the far wall behind it. */
    private static final float CONVERGE_SECONDS = 0.1f;
    /** Nearer than this the aim point is taken to be this far off: a muzzle against a wall does not point across the view. */
    private static final float NEAREST_AIM = 1.5f;

    private float nearness;
    private float aim, lowered, swayYaw, swayPitch, bobAmount, bobPhase, recoil, dipTo, dip;
    private final AttackClock swing = new AttackClock();
    private int attack;
    private boolean struck, unshown, stamping;
    private final float[] swingNow = new float[2];
    private int kicks, shots;
    private boolean placed, wasSneaking, wasFalling;
    private float lastYaw, lastPitch, lastX, lastY;
    private final float[] bob = new float[2];
    private static boolean gapSaid;
    private int wearAsked;

    /**
     * A pump action is worked whenever the game racks it, after every shot and after loading:
     * the hand on the fore-end draws it back and shoves it forward again, timed by the game's
     * own animation of racking. That animation is made for its distant view and turns the hand
     * about; here the hand keeps its hold and slides.
     */
    private final PumpStroke stroke = new PumpStroke();
    private static final float NOT_PUMPING = -1f;
    private boolean racked;
    private float cycled = NOT_PUMPING, done;
    /** The way of reloading the weapon last held had, as the game hands it over, and the kind of action that is. */
    private Object reloadTypeSeen;
    private int actionSeen = ArmActs.NO_ACTION;
    private int doing, roundsBefore;
    private float round, handled, seated = ArmActs.NOT_SEATING, sinceRound, roundTakes = ArmActs.ROUND_TAKES;
    private int actionBefore, roundsIn;
    private boolean clipBefore;
    private float out = ArmActs.NOT_SEATING, fetching = ArmActs.NOT_SEATING;
    /** For each kind of action, how long the game last took to bring a magazine to the weapon. */
    private final float[] fetchTakes = new float[9];
    {
        Arrays.fill(fetchTakes, ArmActs.FETCH_TAKES);
    }
    /** For each kind of action and each thing done to a weapon, how long the game last took over it. */
    private final float[][] took = new float[9][];
    {
        for (int kind = 0; kind < took.length; kind++) {
            took[kind] = ArmActs.TAKES.clone();
        }
    }
    private static final float HANDLE_SECONDS = 0.09f;
    /** A weapon is up, to within a twentieth, in three of these. */
    private static final float DRAW_SECONDS = 0.07f;
    private float drawn, worked;
    /** How far under the picture a weapon being put away goes before it is gone. */
    private static final float PUT_AWAY = 0.95f;
    private static final float WORK_SECONDS = 0.07f;
    private InventoryItem inHand;

    /** What the game's fishing was doing last frame, how long it has been doing it, and the rod's hold for it, eased. */
    private int fishStage = FishingHold.NOT;
    private float fishSince, fishing, crank;
    private final float[] fishTarget = new float[ViewModelMath.HOLD], fishHold = new float[ViewModelMath.HOLD];
    /**
     * The fishing holds handed to the render thread in a Held, taken in turn: it draws from a Held
     * a frame or two after it is made, by when the hold it carries must not have been written over.
     */
    private final float[][] fishHeld = new float[4][ViewModelMath.HOLD];
    private int fishHeldNext;
    /** The rod comes to be held for fishing, or goes back, to within a twentieth, in three of these; and follows its hold, in a cast. */
    private static final float FISHING_SECONDS = 0.12f, FISH_HOLD_SECONDS = 0.1f, CAST_HOLD_SECONDS = 0.03f;

    private boolean isSet(IsoPlayer player, String variable) {
        return "true".equalsIgnoreCase(player.GetVariable(variable));
    }
    /**
     * Which of MeleeHold's classes something swung is held as: the game's WeaponType, a stone by the animation the game
     * swings it with (the flint nodule and the stone, the only two), and something made for two hands as one-handed
     * things are while it is in one. A spear in one hand is still driven point first. Thrown things and the rest the
     * game names are held as one-handed things are.
     */
    private static int swungAs(HandWeapon weapon, boolean both) {
        if ("Stone".equalsIgnoreCase(weapon.getSwingAnim())) {
            return MeleeHold.STONE;
        }
        return switch (WeaponType.getWeaponType(weapon)) {
            case TWO_HANDED -> both ? MeleeHold.TWO_HANDED : MeleeHold.ONE_HANDED;
            case HEAVY -> both ? MeleeHold.HEAVY : MeleeHold.ONE_HANDED;
            case KNIFE -> MeleeHold.KNIFE;
            case SPEAR -> MeleeHold.SPEAR;
            default -> MeleeHold.ONE_HANDED;
        };
    }

    /** How far back a pump gun's fore-end is, 0 to 1. Written by the logic thread, read once where the weapon is placed. */
    volatile float pumped;
    /**
     * How far back the fore-end was when the weapon was last placed. Render thread. The hand on
     * it, the fore-end and bolt drawn and the shell thrown all go by this, so they agree.
     */
    float pumpedPlaced;

    /** Called by the game straight after it starts its own muzzle flash, which is where a firearm's shot is taken. */
    public void shot() {
        if (FirstPerson.TRACE) {
            view.controls.sayShot();
        }
        if (held != null) {
            kicks++;
            shots++;
            view.muzzleFlash.fire();
            if (racked) {
                cycled = 0f;
            }
        }
    }

    /**
     * Works out how the weapon is held this frame. Logic thread.
     *
     * @param yaw      the clean view's yaw, radians
     * @param pitch    the clean view's pitch, radians
     * @param frame    the length of the frame
     * @param paused   whether the game is paused: the weapon, the hands and the kick of a shot stand where they are
     * @param sightsUp whether a firearm's sights are up
     * @param aimedAt  how far off the aim meets the world, in tiles, or infinity
     */
    void update(IsoPlayer player, float yaw, float pitch, float frame, boolean paused, boolean sightsUp, float aimedAt) {
        float seconds = paused ? 0f : frame;
        if (busy(player, yaw, pitch, seconds)) {
            return;
        }
        // Seated, a firearm is in view only while its sights are up out of a seat the game lets
        // it be fired from, and is put away under the picture as they come down.
        boolean inSeat = player.getVehicle() != null;
        InventoryItem item = !inSeat || Ride.armedFromSeat(player) && player.isAimingFirearmEquipped() ? player.getPrimaryHandItem() : null;
        boolean away = inSeat && !sightsUp;
        if (inSeat && (!(item instanceof HandWeapon) || away && item != inHand)) {
            rest();
            return;
        }
        if (!(item instanceof HandWeapon weapon)) {
            // An attack under way was made with what was in hand.
            if (inHand != null) {
                unshown = true;
            }
            restHeld();
            bareHands(player, item != null, player.getSecondaryHandItem() != null, seconds);
            return;
        }
        bare = null;
        // A scope the character holds is not looked through, so it does not slow the turn either.
        view.scope.fitted(leftToTheCharacter(player) ? null : weapon);
        // What is worn changes seldom, and asking makes a list for every garment.
        if ((wearAsked++ & 31) == 0) {
            Cabins.noteWear(player, view.ride.dress);
        }
        if (!gapSaid) {
            gapSaid = true;
            String gap = Agent.shotGap();
            if (gap != null) {
                Log.info("the held weapon has no recoil and no muzzle flash: " + gap);
            }
        }
        float x = player.getX(), y = player.getY();
        boolean sneaking = player.isSneaking(), falling = player.isFalling();
        // A weapon just taken in hand comes up from under the picture.
        if (item != inHand) {
            inHand = item;
            drawn = 1f;
            // What was being done to the weapon before is not being done to this one: an attack under way was the other's.
            unshown = true;
            stroke.rest();
            cycled = NOT_PUMPING;
            seated = ArmActs.NOT_SEATING;
            out = ArmActs.NOT_SEATING;
            fetching = ArmActs.NOT_SEATING;
            clipBefore = false;
            roundsBefore = Integer.MAX_VALUE;
        }
        drawn = ViewModelMath.ease(drawn, away ? 1f : 0f, seconds, DRAW_SECONDS);
        if (away && drawn > PUT_AWAY) {
            rest();
            return;
        }
        if (!placed) {
            placed = true;
            lastYaw = yaw;
            lastPitch = pitch;
            lastX = x;
            lastY = y;
            wasSneaking = sneaking;
            wasFalling = falling;
        }
        aim = ViewModelMath.ease(aim, sightsUp ? 1f : 0f, seconds, FieldOfView.ZOOM_SECONDS);
        nearness = ViewModelMath.ease(nearness, 1f / Math.max(aimedAt, NEAREST_AIM), seconds, CONVERGE_SECONDS);
        lowered = ViewModelMath.ease(lowered, player.isSprinting() ? 1f : 0f, seconds, LOWER_SECONDS);
        float speed = 0f;
        if (seconds > 1e-4f) {
            float behindYaw = Math.clamp(-ViewModelMath.turned(lastYaw, yaw) / seconds * SWAY_LAG, -SWAY_MOST, SWAY_MOST);
            float behindPitch = Math.clamp(-(pitch - lastPitch) / seconds * SWAY_LAG, -SWAY_MOST, SWAY_MOST);
            swayYaw = ViewModelMath.ease(swayYaw, behindYaw, seconds, SWAY_SECONDS);
            swayPitch = ViewModelMath.ease(swayPitch, behindPitch, seconds, SWAY_SECONDS);
            speed = ViewModelMath.walked(x - lastX, y - lastY, seconds, FASTEST, inSeat);
        }
        bobAmount = ViewModelMath.ease(bobAmount, Math.min(speed / WALK_SPEED, BOB_MOST), seconds, BOB_SECONDS);
        bobPhase = (float) ((bobPhase + speed * seconds / STRIDE * Math.PI) % (2 * Math.PI));
        ViewModelMath.bob(bobPhase, bobAmount, bob);
        recoil = Math.min(ViewModelMath.ease(recoil, 0f, seconds, RECOIL_SECONDS) + kicks, RECOIL_MOST);
        kick.step(seconds);
        if (kicks > 0) {
            float hard = Kick.fired(weapon.getRecoilDelay(), weapon.getMaxDamage()), braced = Kick.braced(weapon.getFullType(), aim);
            for (; kicks > 0; kicks--) {
                kick.fire(hard, braced);
            }
        }
        if (sneaking != wasSneaking || wasFalling && !falling) {
            dipTo = 1f;
        }
        dip = ViewModelMath.ease(dip, dipTo, seconds, DIP_SHOWS);
        dipTo = ViewModelMath.ease(dipTo, 0f, seconds, DIP_FALLS);
        boolean firearm = weapon.isAimedFirearm();
        swing.step(!firearm && GameAttack.progress(player, swingNow), swingNow[0], swingNow[1], seconds);
        if (swing.began) {
            attack = GameAttack.way(player);
            struck = false;
            // A stamp of the foot is not made with what is held.
            stamping = player.isDoStomp();
            unshown = stamping;
        }
        if (swing.landed) {
            struck = player.getLastHitCount() > 0;
            if (!stamping && struck && !unshown) {
                swing.stop(HitStop.seconds(weapon.getActualWeight()));
            }
        }
        float reached = unshown ? 0f : swing.reached(), past = unshown ? 0f : swing.past();
        lastYaw = yaw;
        lastPitch = pitch;
        lastX = x;
        lastY = y;
        wasSneaking = sneaking;
        wasFalling = falling;
        racked = firearm && weapon.isRackAfterShoot();
        int action = ArmActs.NO_ACTION;
        if (firearm) {
            // Asked every frame, and naming the kind makes a string each time: it is named again only for another way of reloading.
            Object reloadType = weapon.getWeaponReloadType();
            if (reloadType != reloadTypeSeen) {
                reloadTypeSeen = reloadType;
                actionSeen = ArmActs.kind(String.valueOf(reloadType));
            }
            action = actionSeen;
        }
        if (cycled >= 0f) {
            cycled += seconds;
            if (cycled > ArmActs.CYCLE_LASTS) {
                cycled = NOT_PUMPING;
            }
        }
        boolean magazineFed = action == ArmActs.HANDGUN || action == ArmActs.BOLT;
        boolean clip = weapon.isContainsClip();
        // What the game's own animation of the holder is doing to the weapon, as it tells its animations.
        int now = isSet(player, "isRacking") ? ArmActs.RACKING : isSet(player, "isLoading") ? ArmActs.LOADING : isSet(player, "isUnloading") ? ArmActs.UNLOADING : ArmActs.HOLDING;
        if (now != doing) {
            // How long the game took over what has just ended is how long it is taken to take next time.
            if (doing != ArmActs.HOLDING && done > ArmActs.SHORTEST && done < ArmActs.LONGEST) {
                took[actionBefore][doing] = done;
            }
            // Loading over with a magazine in the weapon: it is pushed home. How long the game took to bring it is how long it is taken to take next time.
            seated = doing == ArmActs.LOADING && magazineFed && clip ? 0f : ArmActs.NOT_SEATING;
            if (seated == 0f && fetching > ArmActs.SHORTEST && fetching < ArmActs.LONGEST) {
                fetchTakes[actionBefore] = fetching;
            }
            doing = now;
            done = 0f;
            // Racked by hand, the action is worked as it is after a shot.
            if (now == ArmActs.RACKING && cycled < 0f) {
                cycled = 0f;
            }
        } else {
            done += seconds;
        }
        actionBefore = action;
        boolean pump = action == ArmActs.PUMP;
        stroke.step(pump && doing == ArmActs.RACKING ? GameAttack.rack(player) : PumpStroke.NO_RACK, pump && isSet(player, "RackAiming"), seconds);
        pumped = stroke.back;
        if (magazineFed && (doing == ArmActs.LOADING || doing == ArmActs.UNLOADING)) {
            out = clipBefore && !clip ? 0f : out < 0f ? out : out + seconds;
            if (!clip && doing == ArmActs.LOADING) {
                fetching = fetching < 0f ? 0f : fetching + seconds;
            }
        } else {
            out = ArmActs.NOT_SEATING;
            fetching = ArmActs.NOT_SEATING;
        }
        clipBefore = clip;
        if (seated >= 0f) {
            seated += seconds;
            if (seated > ArmActs.SEATED_FOR) {
                seated = ArmActs.NOT_SEATING;
            }
        }
        // A magazine-fed rifle that is not racked after each shot loads itself, and is charged by a handle drawn straight back.
        boolean selfLoading = action == ArmActs.BOLT && !racked;
        // A bolt or a lever is worked with the rifle off the eye: its hand passes where the eye was. A self-loader is
        // brought up instead, and only while the game racks it.
        boolean working = cycled >= 0f && !selfLoading && (action == ArmActs.BOLT || action == ArmActs.BOLT_SINGLE || action == ArmActs.LEVER);
        worked = ViewModelMath.ease(worked, working ? 1f : 0f, seconds, WORK_SECONDS);
        // Loaded, or a pistol or a rifle with a charging handle racked, the weapon is brought up where both hands can be seen at it.
        boolean charged = action == ArmActs.HANDGUN || selfLoading;
        boolean brought = doing == ArmActs.LOADING || doing == ArmActs.UNLOADING || doing == ArmActs.RACKING && charged || seated >= 0f && seated < ArmActs.SEATED_UP_FOR;
        handled = ViewModelMath.ease(handled, brought ? 1f : 0f, seconds, HANDLE_SECONDS);
        int rounds = weapon.getCurrentAmmoCount();
        // Rounds go in at the game's own pace, which the first two to go in show.
        sinceRound += seconds;
        if (doing != ArmActs.LOADING) {
            sinceRound = 0f;
            roundsIn = 0;
        } else if (rounds > roundsBefore) {
            if (roundsIn++ > 0 && sinceRound > ArmActs.SHORTEST && sinceRound < ArmActs.LONGEST) {
                roundTakes = sinceRound;
            }
            sinceRound = 0f;
        }
        round = ArmActs.round(round, doing == ArmActs.LOADING, rounds > roundsBefore, seconds, roundTakes);
        roundsBefore = rounds;
        int stage = !firearm && Part.FISHING_ROD.running() ? FishingAim.stage(player) : FishingHold.NOT;
        if (stage != FishingHold.NOT) {
            fishSince = stage == fishStage ? fishSince + seconds : 0f;
            FishingHold.pose(stage, fishSince, fishTarget);
            for (int i = 0; i < ViewModelMath.HOLD; i++) {
                fishHold[i] = fishing == 0f ? fishTarget[i] : ViewModelMath.ease(fishHold[i], fishTarget[i], seconds, stage == FishingHold.CAST ? CAST_HOLD_SECONDS : FISH_HOLD_SECONDS);
            }
            crank = FishingHold.crank(crank, stage, seconds);
        }
        fishStage = stage;
        fishing = ViewModelMath.ease(fishing, stage != FishingHold.NOT ? 1f : 0f, seconds, FISHING_SECONDS);
        if (stage == FishingHold.NOT && fishing < 0.01f) {
            fishing = 0f;
        }
        float[] fished = null;
        if (fishing > 0f) {
            fished = fishHeld[fishHeldNext];
            fishHeldNext = (fishHeldNext + 1) % fishHeld.length;
            System.arraycopy(fishHold, 0, fished, 0, ViewModelMath.HOLD);
        }
        // A driver keeps the left hand on the wheel and holds the firearm in the right alone.
        boolean steering = Ride.inDriversSeat(player);
        held = new Held(item.getFullType(), item.getID(), firearm, !steering && item == player.getSecondaryHandItem(),
                attack, reached, past, struck, aim, nearness, lowered, swayYaw, swayPitch, bob[0], bob[1], recoil,
                kick.weaponPitch.at, kick.weaponYaw.at, kick.weaponRoll.at, kick.weaponUp.at, kick.weaponBack.at, dip,
                player.getHumanVisual().getSkinTextureIndex(), player.isFemale(), action, cycled, doing, done, rounds, firearm ? weapon.getSpentRoundCount() : 0, round, handled, took[action][doing], seated, drawn, worked, clip, out, fetching, fetchTakes[action], !steering && player.getSecondaryHandItem() == null, firearm ? MeleeHold.ONE_HANDED : swungAs(weapon, item == player.getSecondaryHandItem()),
                firearm ? OwnModel.of(view.index, item.getFullType()) : null, paused, shots, firearm && weapon.isRoundChambered(),
                firearm ? weapon.getWeaponSprite() : null,
                firearm ? Kick.backMost(weapon.getRecoilDelay(), weapon.getMaxDamage(), Kick.braced(weapon.getFullType(), 1f)) + (pump ? PUMP_PULLS_AIMED : 0f) : 0f,
                fished, fishing, fishing > 0f ? crank : Float.NaN);
    }

    /**
     * A frame with nothing in hand that is a weapon. A shove or a stamp still shakes the view and
     * is shown by the mod's own arms, with whatever else is in either hand kept in it.
     */
    private void bareHands(IsoPlayer player, boolean rightFull, boolean leftFull, float seconds) {
        kick.step(seconds);
        swing.step(GameAttack.progress(player, swingNow), swingNow[0], swingNow[1], seconds);
        if (swing.began) {
            stamping = player.isDoStomp();
            attack = stamping ? BareHands.STAMPED : BareHands.SHOVED;
            struck = false;
            unshown = false;
            // What the arms wear is asked once a shove: with no weapon in hand nothing else asks.
            Cabins.noteWear(player, view.ride.dress);
        }
        if (swing.landed && !unshown) {
            struck = player.getLastHitCount() > 0;
            if (struck) {
                swing.stop(HitStop.seconds(BARE_WEIGHT));
            }
        }
        bare = !unshown && swing.under()
                ? new Bare(attack, swing.reached(), swing.past(), struck, rightFull, leftFull, player.getHumanVisual().getSkinTextureIndex(), player.isFemale()) : null;
    }

    /**
     * Follows the timed action the game's animation of the holder says is under way, as it
     * sets PerformingAction for it, and returns whether the hands are busy with one. Reloading a
     * firearm is not one: the weapon's own working shows that. The hands come up as an action
     * starts and go down after it ends; while they are up the weapon is put away, and it comes
     * up again from under the picture once they are down.
     */
    private boolean busy(IsoPlayer player, float yaw, float pitch, float seconds) {
        String anim = player.getVehicle() == null && isSet(player, "IsPerformingAnAction") && !isSet(player, "isLoading")
                && !isSet(player, "isUnloading") && !isSet(player, "isRacking") ? player.GetVariable("PerformingAction") : null;
        // Sorted only as the animation changes: the names are lowered to sort them, which makes a string.
        if (anim != null && !anim.equals(sortedAnim)) {
            sortedAnim = anim;
            sortedKind = TimedActs.kind(anim);
            sortedLow = TimedActs.low(anim, "Low");
            sortedLowAlone = TimedActs.low(anim, null);
        }
        int kind = anim == null ? TimedActs.NONE : sortedKind;
        // While anything else is under way the map is put down, as HeldMap says, from the next frame.
        if (kind == TimedActs.NONE && HeldMap.held(view.index)) {
            kind = TimedActs.MAP;
            anim = HeldMap.HELD;
        }
        // An action begun with the watch up waits for the arm to go down.
        if (kind != TimedActs.NONE && glance.up() > 0f && glancing(player, yaw, pitch, seconds, false)) {
            return true;
        }
        if (kind != TimedActs.NONE) {
            boolean low = kind != TimedActs.MAP && (sortedLowAlone || sortedLow && "low".equalsIgnoreCase(player.GetVariable("LootPosition")));
            if (!anim.equals(taskAnim) || low != taskLow) {
                // One action straight after another: the hands drop part of the way and come up to the next.
                if (taskAnim != null && kind != taskKind) {
                    taskUp = Math.min(taskUp, TASK_BETWEEN);
                }
                if (animsSaid.add(anim)) {
                    if (DevBuild.ON) {
                        Log.info("hands at a timed action, first time this session: " + anim + " (way of working " + kind + (low ? ", on the floor" : "") + ")");
                    }
                }
                taskAnim = anim;
                taskKind = kind;
                taskLow = low;
                taskTime = 0f;
            } else {
                taskTime += seconds;
            }
            taskUp = ViewModelMath.ease(taskUp, 1f, seconds, TASK_SECONDS);
            Stack<BaseAction> actions = player.getCharacterActions();
            taskDone = actions.isEmpty() ? 0f : actions.get(0).getJobDelta();
        } else if (taskUp > 0f) {
            taskTime += seconds;
            taskUp = ViewModelMath.ease(taskUp, 0f, seconds, TASK_SECONDS);
            if (taskUp < TASK_GONE) {
                taskUp = 0f;
                taskAnim = null;
            }
        }
        if (taskUp == 0f) {
            task = null;
            return glancing(player, yaw, pitch, seconds, true);
        }
        glance.rest();
        putAway();
        // What the arms wear changes seldom, and asking makes a list for every garment.
        if ((taskWearAsked++ & 31) == 0) {
            Cabins.noteWear(player, view.ride.dress);
        }
        boolean map = taskKind == TimedActs.MAP;
        float walked = 0f, x = player.getX(), y = player.getY();
        if (map && mapWalked && seconds > 1e-4f) {
            walked = ViewModelMath.walked(x - mapX, y - mapY, seconds, FASTEST, player.getVehicle() != null);
        }
        mapWalked = map;
        mapX = x;
        mapY = y;
        mapStir = ViewModelMath.ease(mapStir, map ? Math.min(walked / WALK_SPEED, MAP_STIR_MOST) : 0f, seconds, MAP_STIR_SECONDS);
        task = new Task(taskKind, taskLow, taskTime, taskDone, map ? taskUp * (1f - HeldMap.lowered(view.index)) : taskUp, taskAnim,
                player.getHumanVisual().getSkinTextureIndex(), player.isFemale(), null, pitch, player.getVehicle() != null,
                map ? HeldMap.pointerU(view.index) : 0.5f, map ? HeldMap.pointerV(view.index) : 0.5f, map ? HeldMap.tilesAcross(view.index) : 0f, mapStir);
        return true;
    }

    /**
     * Follows a glance at the watch on a wrist (WatchGlance), and returns whether the arm is up
     * for one. It comes up only with the hand of that wrist empty, not while aiming or attacking, and with the mod's own arms to raise: a weapon in the other hand goes
     * down under the picture with it and comes up again after, as it does for a timed action.
     * With a watch on each wrist the glance is at the one the look turns towards.
     *
     * @param may whether the arm may come up: else one up goes down
     */
    private boolean glancing(IsoPlayer player, float yaw, float pitch, float seconds, boolean may) {
        // What is worn changes seldom, and the list is gone through to find it.
        if ((watchAsked++ & 15) == 0) {
            findWatches(player);
        }
        // While the tracker's poses arrive, a glance is the head's alone, measured from the view the mouse has: the mouse looking
        // down and round is looking at the floor, not at a wrist. A look begun one way is not carried on the other, whose turn is
        // measured from another place.
        float[] head = view.headTracking.headLook();
        if (head != null != glanceByHead) {
            glanceByHead = head != null;
            glance.rest();
        }
        Vector2 facing = player.getForwardDirection();
        float lookPitch = head != null ? head[1] : pitch;
        float right = head != null ? glance.aside(lookPitch, head[0], 0f, false) : glance.aside(lookPitch, yaw, (float) Math.atan2(facing.y, facing.x), false);
        if (glance.up() == 0f) {
            glanceLeft = WatchGlance.atLeft(watchTypes[0] != null, watchTypes[1] != null, right);
        }
        int wrist = glanceLeft ? 1 : 0;
        InventoryItem hand = glanceLeft ? player.getSecondaryHandItem() : player.getPrimaryHandItem();
        boolean aiming = view.controls.playerAims(player);
        boolean allowed = may && Part.WATCH_GLANCE.on() && Own.arms() && CharacterDraw.cutsSeen() && watchTypes[wrist] != null && hand == null
                && player.getVehicle() == null && !aiming && !GameAttack.attacking(player);
        float toWrist = glanceLeft ? -right : right;
        float up = glance.step(lookPitch, toWrist, allowed, seconds);
        if (DevBuild.ON) {
            sayGlance(player, lookPitch, toWrist, wrist, hand, aiming, may, allowed, up, head != null);
        }
        if (up == 0f) {
            return false;
        }
        // Going down after the watch is taken off, it is drawn as it was last.
        if (watchTypes[wrist] != null) {
            GameTime time = GameTime.getInstance();
            float shown = WatchFace.shown(GameClient.client && GameClient.fastForward ? time.serverTimeOfDay : time.getTimeOfDay());
            boolean twentyFour = Core.getInstance().getOptionClock24Hour();
            if (watch == null || watch.left() != glanceLeft || watch.digital() != watchDigital[wrist] || !watch.type().equals(watchTypes[wrist])
                    || watch.timeOfDay() != shown || watch.twentyFour() != twentyFour) {
                watch = new Watch(glanceLeft, watchDigital[wrist], watchTypes[wrist], shown, twentyFour);
            }
        }
        putAway();
        if ((taskWearAsked++ & 31) == 0) {
            Cabins.noteWear(player, view.ride.dress);
        }
        task = new Task(TimedActs.WATCH, false, 0f, 0f, up, GLANCE, player.getHumanVisual().getSkinTextureIndex(), player.isFemale(), watch, pitch, false, 0.5f, 0.5f, 0f, 0f);
        return true;
    }

    /** What the player wore and carried as last said in the log, as a sum of the game's ids; 0 for nothing said since first person was entered. */
    private long wornSaid;
    private boolean glanceDownSaid, glanceUpSaid;
    private long glanceSaidAt;

    /**
     * Says in the log, in a development build, when the look goes down past where a glance
     * begins, how far it is turned to the wrist and what keeps the arm down, and when a glance
     * begins and ends.
     */
    private void sayGlance(IsoPlayer player, float lookPitch, float toWrist, int wrist, InventoryItem hand, boolean aiming, boolean may, boolean allowed, float up, boolean byHead) {
        boolean down = lookPitch < WatchGlance.DOWN_FROM;
        long now = System.nanoTime();
        if (down && !glanceDownSaid && now - glanceSaidAt > 250_000_000L) {
            glanceSaidAt = now;
            StringBuilder why = new StringBuilder();
            if (!may) {
                why.append(", the hands are at an action");
            }
            if (!Part.WATCH_GLANCE.on()) {
                why.append(", WatchGlance is off");
            }
            if (!Own.arms() || !CharacterDraw.cutsSeen()) {
                why.append(", the mod's own arms are not drawn");
            }
            if (watchTypes[wrist] == null) {
                why.append(", no watch on that wrist");
            }
            if (hand != null) {
                why.append(", that hand holds ").append(hand.getFullType());
            }
            if (player.getVehicle() != null) {
                why.append(", in a vehicle");
            }
            if (aiming) {
                why.append(", aiming");
            }
            if (GameAttack.attacking(player)) {
                why.append(", attacking");
            }
            if (toWrist <= WatchGlance.ASIDE_FROM) {
                why.append(String.format(Locale.ROOT, ", not turned %.0f degrees to the wrist", Math.toDegrees(WatchGlance.ASIDE_FROM)));
            }
            Log.info(String.format(Locale.ROOT, "watch: the %s's look goes down to %.0f degrees, turned %.0f degrees to the %s wrist%s", byHead ? "head" : "mouse",
                    Math.toDegrees(lookPitch), Math.toDegrees(toWrist), wrist == 1 ? "left" : "right", allowed && why.length() == 0 ? ": the arm comes up" : ": the arm stays down" + why));
        }
        glanceDownSaid = down;
        if (up > 0f != glanceUpSaid) {
            glanceUpSaid = up > 0f;
            Log.info("watch: a glance at the " + (wrist == 1 ? "left" : "right") + " wrist " + (glanceUpSaid ? "begins" : "ends"));
        }
    }

    /** What a glance at the watch is called where an animation's name would be. */
    static final String GLANCE = "a glance at the watch";

    /**
     * Looks for the watch the player wears on each wrist: the first found on each. The game shows
     * its clock for any watch or clock worn (zombie.ui.Clock), and each of its watches is worn at
     * LeftWrist or RightWrist; the wrist is read from where the game has it worn (WatchGlance.wristOf).
     * What is worn and carried is said in the log as it changes.
     */
    private void findWatches(IsoPlayer player) {
        watchTypes[0] = watchTypes[1] = null;
        WornItems worn = player.getWornItems();
        long seen = 1;
        for (int i = 0; i < worn.size(); i++) {
            InventoryItem item = worn.getItemByIndex(i);
            seen = seen * 31 + item.getID();
            if (item instanceof AlarmClockClothing clock) {
                ItemBodyLocation on = worn.getLocation(item);
                int wrist = WatchGlance.wristOf(on == null ? null : on.toString());
                if (watchTypes[wrist] == null) {
                    watchTypes[wrist] = clock.getFullType();
                    watchDigital[wrist] = clock.isDigital();
                }
            }
        }
        ArrayList<InventoryItem> carried = player.getInventory().getItems();
        for (int i = 0; i < carried.size(); i++) {
            InventoryItem item = carried.get(i);
            if (item instanceof AlarmClock || item instanceof AlarmClockClothing) {
                seen = seen * 31 + item.getID() * 2L + (item.isEquipped() ? 1 : 0);
            }
        }
        if (seen != wornSaid) {
            wornSaid = seen;
            sayWorn(player);
        }
    }

    /**
     * Says in the log each thing worn and where, the watch found on each wrist, and whether the
     * game shows its clock and for what, by the game's own test: anything worn that is a watch or a
     * clock, or else one carried that is worn or held in a hand.
     */
    private void sayWorn(IsoPlayer player) {
        StringBuilder said = new StringBuilder("watch: ").append(watchTypes[1] == null ? "none" : watchTypes[1]).append(" on the left wrist, ")
                .append(watchTypes[0] == null ? "none" : watchTypes[0]).append(" on the right; worn:");
        String clockFor = null;
        WornItems worn = player.getWornItems();
        for (int i = 0; i < worn.size(); i++) {
            InventoryItem item = worn.getItemByIndex(i);
            said.append(' ').append(item.getFullType()).append(" at ").append(worn.getLocation(item)).append(',');
            if (clockFor == null && (item instanceof AlarmClock || item instanceof AlarmClockClothing)) {
                clockFor = "worn " + item.getFullType();
            }
        }
        if (worn.size() == 0) {
            said.append(" nothing,");
        }
        ArrayList<InventoryItem> carried = player.getInventory().getItems();
        StringBuilder unworn = new StringBuilder();
        for (int i = 0; i < carried.size(); i++) {
            InventoryItem item = carried.get(i);
            if (item instanceof AlarmClock || item instanceof AlarmClockClothing) {
                if (clockFor == null && (item.isWorn() || item.isEquipped())) {
                    clockFor = item.getFullType() + (item.isEquipped() ? " held in a hand" : " worn");
                }
                if (!item.isWorn()) {
                    unworn.append(unworn.length() == 0 ? "" : ", ").append(item.getFullType());
                }
            }
        }
        said.append(clockFor == null ? " the game shows no clock" : " the game shows its clock for " + clockFor);
        if (unworn.length() > 0) {
            said.append("; a watch in the inventory, not worn: ").append(unworn).append(" (wear it on a wrist to glance at it)");
        }
        Log.info(said.toString());
    }

    /** First person was left: what is worn is said again when it is next entered. */
    void leftFirstPerson() {
        wornSaid = 0;
    }

    /** Nothing is held up, no attack is under way and the hands are at nothing: the next weapon starts from the hip, still. */
    void rest() {
        putAway();
        glance.rest();
        task = null;
        taskAnim = null;
        taskUp = 0f;
    }

    /** Nothing is held up and no attack is under way. */
    private void putAway() {
        restHeld();
        kick.rest();
        swing.reset();
        bare = null;
    }

    /** Nothing is held up: the next weapon starts from the hip, still. */
    private void restHeld() {
        view.scope.fitted(null);
        wearAsked = 0;
        stroke.rest();
        cycled = NOT_PUMPING;
        doing = ArmActs.HOLDING;
        done = 0f;
        round = 0f;
        handled = 0f;
        seated = ArmActs.NOT_SEATING;
        out = ArmActs.NOT_SEATING;
        fetching = ArmActs.NOT_SEATING;
        clipBefore = false;
        inHand = null;
        drawn = 0f;
        worked = 0f;
        roundsBefore = Integer.MAX_VALUE;
        pumped = 0f;
        held = null;
        placed = false;
        aim = 0f;
        nearness = 0f;
        lowered = 0f;
        swayYaw = 0f;
        swayPitch = 0f;
        bobAmount = 0f;
        recoil = 0f;
        dipTo = 0f;
        dip = 0f;
        kicks = 0;
        fishStage = FishingHold.NOT;
        fishing = 0f;
    }

    /** For the trace. */
    String describe() {
        Held now = held;
        Task doing = task;
        if (doing != null) {
            return String.format(Locale.ROOT, "hands at %s (kind %d%s) for %.2f s, %.2f done, up %.2f, %s", doing.anim(), doing.kind(), doing.low() ? ", low" : "",
                    doing.time(), doing.done(), doing.up(), view.characters.describeArms());
        }
        Bare empty = bare;
        if (now == null && empty != null) {
            return String.format(Locale.ROOT, "held nothing, bare way %d reached %.2f past %.2f struck %b, %s", empty.way, empty.reached, empty.past, empty.struck, view.characters.describeArms());
        }
        return now == null ? "held nothing" : String.format(Locale.ROOT, "held %s%s%s aim %.2f recoil %.2f bob phase %.2f at (%.3f, %.3f) lowered %.2f attack %d reached %.2f past %.2f struck %b, action %d cycled %.2f doing %d for %.2f of %.2f rounds %d round %.2f seated %.2f handled %.2f worked %.2f drawn %.2f clip %b out %.2f fetching %.2f of %.2f, %s",
                now.item, now.firearm ? " (firearm)" : "", now.bothHands ? " in both hands" : "", now.aim, now.recoil, bobPhase, now.bobX, now.bobY,
                now.lowered, now.attack, now.reached, now.past, now.struck, now.action, now.cycled, now.doing, now.done, now.pace, now.rounds, now.round, now.seated, now.handled, now.worked, now.drawn, now.clip, now.out, now.fetching, now.fetchTakes, view.characters.describeArms());
    }

    /** How far apart the hip crosshair's ticks stand: 0 standing still, more moving and just after a shot. */
    float spread() {
        Held now = held;
        return now == null ? 0f : Math.min(bobAmount, 1f) * 0.6f + Math.min(now.recoil, 1f);
    }

    // What follows is the render thread's.

    /**
     * Where a person's shoulders are from the eye, in the view's axes, which are
     * ViewModelMath's: x to the right, y up, z towards the viewer, in tiles. Below the eye, to
     * either side of it and a little behind it.
     */
    static final float[] RIGHT_SHOULDER = {0.34f, -0.62f, 0.16f}, LEFT_SHOULDER = {-0.34f, -0.62f, 0.16f};
    /**
     * The way each elbow drops. The right: down, and half as far out from the body, so the
     * forearm comes up to the grip from below and behind it. The left hand is out on the
     * fore-end, across the body: an elbow dropped straight down from there sits under the
     * hand, and the forearm is seen end on, a dome in the middle of the picture. It goes
     * out to the side.
     */
    static final float[] RIGHT_ELBOW = {0.5f, -1f, 0f}, LEFT_ELBOW = {-1f, -0.6f, 0f};

    /**
     * Where a firearm is held, in tiles from the eye: the line of its barrel to the right and
     * up, and its grip ahead. At the hip, and with the sights up, where the barrel is under the
     * middle of the picture by about the height of the sights above it.
     */
    static final float HIP_X = 0.13f, HIP_Y = -0.14f;
    static final float HIP_AHEAD = 0.27f;
    /**
     * The same for a long gun in the mod's own hands, whose arms are the length arms are. The
     * hand under its fore-end is its arm's length from a shoulder beside the eye, and no
     * further, so the gun is held nearer: its butt stays by the shoulder it is fired from, and
     * its grip is as far ahead as it is with the sights up, and never nearer than HIP_NEAREST
     * nor further than HIP_AHEAD.
     */
    static final float HIP_LONG_X = 0.09f, HIP_LONG_Y = -0.12f, HIP_NEAREST = 0.19f;
    private static final float AIMED_X = 0f, AIMED_Y = -0.06f;
    static final float AIMED_AHEAD = 0.36f;
    /** At the hip a firearm is tipped over towards the middle. */
    private static final float HIP_CANT = (float) Math.toRadians(8);
    /**
     * How far a lean along the aim may take the eye towards the weapon while the sights are
     * up: to the rear sight, which is over the grip, less the near plane the weapon is drawn
     * with and a margin.
     */
    static final float FORWARD_STOP = AIMED_AHEAD - 0.08f - 0.02f;
    /** The size the mod's own guns are drawn at, in tiles to a metre of them: the long guns', which its handguns are drawn at too. */
    static final float OWN_TILES_PER_METRE = Characters.PER_METRE * Characters.CHARACTER_SCALE;

    /**
     * The forward stop for the mod's own gun, in tiles: as far as the eye may lean in with the
     * sights up before the nearest of the gun in its line of sight, thrown as far back as shots
     * throw it with the sights up, would cross the near plane the mod draws its own guns with
     * (Scope.NEAREST). It holds for the sights up: core's lean handover blends it in as they come
     * up, while the gun is still off the line of sight and its harder throw at the hip is not
     * toward the eye.
     *
     * @param clear     how far the eye is from that nearest part with no lean, in tiles
     * @param aimedBack how far shots throw the gun back with the sights up, in tiles
     */
    static float sightStop(float clear, float aimedBack) {
        return clear - Scope.NEAREST - aimedBack;
    }

    /**
     * How much the mod's own handgun is scaled from the game's model it stands for, held in the
     * mod's own hands: to the size the long guns are drawn at, a metre of it PER_METRE of the
     * game's units.
     *
     * @param muzzleFar  how far its muzzle is from its grip, in its metres
     * @param gameMuzzle how far the game's model's muzzle is from its grip, in that model's units
     */
    static float ownHandgunFits(float muzzleFar, float gameMuzzle) {
        return Characters.PER_METRE * muzzleFar / gameMuzzle;
    }



    /** Whether a weapon in hand on foot is held up before the eye by the mod, and not left to the character as the game animates it. */
    static boolean heldUp(boolean firearm) {
        return (firearm ? Part.GUNS_HELD_UP : Part.MELEE_HELD_UP).on();
    }

    /** Whether the weapon the player has in hand on foot is left to the character: see heldUp. */
    static boolean leftToTheCharacter(IsoPlayer player) {
        return player.getVehicle() == null && player.getPrimaryHandItem() instanceof HandWeapon weapon && !heldUp(weapon.isAimedFirearm());
    }

    /**
     * The same for what is held now. Behind a scope the eye is stopped short of the eyepiece's
     * glass, and on the mod's own gun short of the nearest of it in the line of sight
     * (OwnModel.rearSight): a handgun's rear sight, a long gun's rear sight or, where the eye looks
     * along a rib or a rail, its front one, and on a long gun with nothing in the line, not at all.
     */
    float forwardStop() {
        Held now = held;
        if (now != null && now.firearm && view.scope.fitted() != null) {
            return view.scope.forwardStop();
        }
        OwnModel own = now == null ? null : now.ownDrawn();
        if (own == null) {
            return FORWARD_STOP;
        }
        // Along the red dot sight's tube with one fitted, else along the iron sights; at the size the gun was last held up at,
        // and before it has been, at the size the mod's own guns are made to be drawn at.
        float clear = view.scope.redDot() && !Float.isNaN(own.clearDot) ? own.clearDot : own.clearIrons, drawnAt = own.tilesPerMetre;
        if (Float.isNaN(clear)) {
            return Float.POSITIVE_INFINITY;
        }
        float stop = sightStop(clear * (Float.isNaN(drawnAt) ? OWN_TILES_PER_METRE : drawnAt), now.backAimed());
        if (!(stop >= 0f)) {
            throw new IllegalStateException(own.what + " held up at " + drawnAt + " tiles a metre stops a lean in at " + stop + ", " + clear + " m from its sight");
        }
        return stop;
    }

    /**
     * Where a handgun and a long gun are held to be loaded: the line of the barrel to the right
     * and up and the grip ahead, in tiles from the eye, then how far the muzzle is raised and
     * swung to the right and the top tipped to the left, in radians.
     */
    static final float[] HANDLED_PISTOL = {0.06f, -0.06f, 0.34f, (float) Math.toRadians(24), (float) Math.toRadians(-14), (float) Math.toRadians(-34)};
    static final float[] HANDLED_LONG = {0.10f, -0.04f, 0.30f, (float) Math.toRadians(24), (float) Math.toRadians(-16), (float) Math.toRadians(-42)};
    /** Between the hip and the sights the weapon goes by way of a dip and a reach forward, at the most this far off the straight line. */
    static final float RAISE_DIPS = 0.025f, RAISE_REACHES = 0.03f;
    /** Lowered to run: the muzzle down and across the body. */
    private static final float LOWERED_PITCH = (float) Math.toRadians(-35), LOWERED_YAW = (float) Math.toRadians(-25), LOWERED_DOWN = 0.07f;
    private static final float DIP_DOWN = 0.04f;
    /** How much of the way from the sights back to the hip a rifle comes while its bolt is worked. */
    private static final float WORKED_LOWERS = 0.7f;
    /** Where a weapon just taken in hand comes up from: this far under where it is held, in tiles, its muzzle this far down, in radians. */
    private static final float DRAWN_DOWN = 0.3f, DRAWN_PITCH = (float) Math.toRadians(-38);
    /** With the sights up the step moves the weapon this much of what it does at the hip. */
    private static final float BOB_AIMED = 0.3f;
    /** Along a firearm's mesh the barrel is y and its top is z; what is swung is taken to be made the same way. */
    private static final float[] MESH_ALONG = {0f, 1f, 0f}, MESH_TOP = {0f, 0f, 1f};

    private final float[] origin = new float[3], forward = new float[3], top = new float[3], end = new float[3];
    private final float[] along = new float[3], grip = new float[3], swung = new float[ViewModelMath.HOLD], sighted = new float[2];
    /** How far the body is turned to the right behind the weapon last placed, in radians. */
    float turned;
    /**
     * Where the left palm is held on a firearm: this far from the grip to the muzzle, and this
     * far under that line, in tiles. The game's animation moves the left hand about against
     * the weapon as the character turns, steps and settles, and an arm drawn to it there goes
     * wherever it goes.
     */
    private static final float FORE_END = 0.42f, FORE_END_BELOW = 0.035f;
    /**
     * How far working the action tips the muzzle down, and draws the weapon back, in tiles, with the fore-end right back,
     * at the hip and with the sights up: in the shoulder the gun is held into it and hardly moves off the sight line.
     */
    private static final float PUMP_DIPS = (float) Math.toRadians(3), PUMP_PULLS = 0.012f;
    static final float PUMP_DIPS_AIMED = (float) Math.toRadians(1), PUMP_PULLS_AIMED = 0.006f;
    /** How much of the way from grip to muzzle the fore-end travels. */
    static final float PUMP_TRAVEL = 0.12f;
    /**
     * Where the game's left hand is held on the weapon last placed, in the view: only with a muzzle. The mod's own hands are
     * placed by the weapon's own shape (ArmHolds).
     */
    final float[] foreEnd = new float[3];
    /** The matrix `place` last made with the weapon held still: without the kick of a shot, the sway and the step, the dip of a landing and a pump's stroke. */
    final float[] still = new float[16];
    /** The way the top of the weapon last placed faces in the view and the way it points, each of length one, and where its grip is. */
    final float[] over = new float[3], pointing = new float[3], gripSeen = new float[3];
    /** Where the tip of the fishing rod last placed for fishing is in the view. Render thread. */
    private final float[] rodTip = new float[3];
    /** Whether the weapon placed in this drawing of the viewer is a fishing rod held for fishing. Render thread. */
    boolean rodPlaced;

    /** Where the tip of a fishing rod out over water is in the view, placed this frame, or null. Render thread. */
    float[] rodTip() {
        return rodPlaced ? rodTip : null;
    }

    /** Where the muzzle of the weapon last placed is in the view, and whether it has one. */
    final float[] muzzle = new float[3];
    boolean hasMuzzle;
    /** The game's model of the gun held that the muzzle was last read from. Render thread. */
    ModelScript muzzleScript;
    /** Whether the weapon last placed is a firearm held by one hand's grip with its muzzle just ahead of it. */
    boolean handgun;
    private final HashSet<String> noMuzzleSaid = new HashSet<>();
    private final float[] meshTop = new float[3], meshAcross = new float[3];
    /** How what is swung is held, worked out once for each weapon taken in hand, and the one placed last, or null. */
    private MeleeHold.Fit fit, swungFit;
    /** Where the left fist is on what is swung, placed last, in both hands: ArmHolds.Weapon's `second`. */
    float secondFist = -ArmHolds.LOWER_FIST;
    /** Whether what was placed last is a spear: ArmHolds.Weapon's `spear`. */
    boolean spearHeld;
    /** A firearm whose muzzle is nearer its grip than this, in the game's units, is a handgun. */
    private static final float HANDGUN_WITHIN = 0.25f;
    /**
     * How large a handgun is drawn in the mod's own hands against how the game makes it. The
     * game's pistol has its muzzle 0.147 of its units from its grip and its pump gun 0.446,
     * which on guns the size guns are is about 0.16 m and 0.9 m.
     */
    static final float HANDGUN_FITS = 0.6f;

    /**
     * The matrix that draws the viewer's model with the weapon held before the eye. The weapon
     * is held by its pose of this frame, so nothing of the game's own animation of it against
     * the body shows: its swing is the picture's.
     *
     * @param weapon     where the game has the weapon, in its character's own axes: the sixteen
     *                   floats of the part's transform, read by rows
     * @param finalScale the scale the game draws the character's parts at
     * @param instance   the weapon's model
     * @param scale      the model's units to tiles
     * @param trueHands  whether the hands on the weapon are the mod's own, which are the size hands are
     * @param hand       the middle of the game's right hand, as `weapon` is given, for what is swung, or null: what is swung in
     *                   the game's own hands, or whose mesh says nothing, is held where that hand has it along the handle
     * @param swungShape what the mesh of something swung says of it, or null for a firearm and while there is nothing to say
     * @param fromAim    the matrix from the aim's axes to those of the view the frame is drawn
     *                   from: the weapon is held before the aim's eye, not the picture's
     * @param out        the matrix, from the model's axes to the view's
     * @return false while the game has no pose for the weapon
     */
    boolean place(float[] weapon, float finalScale, ModelInstance instance, Held how, float scale, boolean trueHands, float[] hand, MeleeHold.Shape swungShape,
            float[] fromAim, float[] out) {
        // Read once: the logic thread may write it again while the weapon is placed.
        float pumped = this.pumped;
        pumpedPlaced = pumped;
        origin[0] = weapon[3] * finalScale;
        origin[1] = weapon[7] * finalScale;
        origin[2] = weapon[11] * finalScale;
        ModelScript script = instance.modelScript;
        ModelAttachment barrel = how.firearm && script != null ? script.getAttachmentById(MUZZLE) : null;
        // The game draws its double barrelled guns broken open with a model that has no muzzle, placed as
        // the gun's own model is. Where the mod draws its own model of the gun, which breaks open itself,
        // it is held by the gun's own model's muzzle.
        ModelScript closed = barrel == null && how.firearm && how.gunModel != null ? ScriptManager.instance.getModelScript(how.gunModel) : null;
        ModelAttachment closedMuzzle = closed == null ? null : closed.getAttachmentById(MUZZLE);
        if (closedMuzzle != null && how.ownDrawn() != null) {
            script = closed;
            barrel = closedMuzzle;
        }
        if (barrel != null) {
            muzzleScript = script;
        }
        hasMuzzle = barrel != null;
        if (how.firearm && !hasMuzzle && closedMuzzle == null && noMuzzleSaid.add(how.item)) {
            Log.info("the model of " + how.item + " has no attachment called " + MUZZLE + ": the game's own arms hold it and its shots have no flash");
        }
        float muzzleOut = hasMuzzle ? (float) Math.hypot(barrel.getOffset().x, Math.hypot(barrel.getOffset().y, barrel.getOffset().z)) : 0f;
        handgun = hasMuzzle && muzzleOut < HANDGUN_WITHIN;
        if (hasMuzzle) {
            Vector3f offset = barrel.getOffset(), rotate = barrel.getRotate();
            // The attachment is turned about x, then y, then z, and its own z is the barrel:
            // only the first two move that axis.
            double aboutX = Math.toRadians(rotate.x), aboutY = Math.toRadians(rotate.y);
            along[0] = (float) Math.sin(aboutY);
            along[1] = (float) (-Math.sin(aboutX) * Math.cos(aboutY));
            along[2] = (float) (Math.cos(aboutX) * Math.cos(aboutY));
            turned(weapon, along, forward);
            end[0] = (weapon[0] * offset.x + weapon[1] * offset.y + weapon[2] * offset.z + weapon[3]) * finalScale;
            end[1] = (weapon[4] * offset.x + weapon[5] * offset.y + weapon[6] * offset.z + weapon[7]) * finalScale;
            end[2] = (weapon[8] * offset.x + weapon[9] * offset.y + weapon[10] * offset.z + weapon[11]) * finalScale;
        } else {
            // Something swung runs along its mesh's long axis, which is y but for a mesh made along another.
            turned(weapon, how.firearm || swungShape == null ? MESH_ALONG : swungShape.along(), forward);
        }
        turned(weapon, MESH_TOP, top);
        int way = MeleeHold.way(how.swungAs, how.attack);
        float share = MeleeHold.share(how.reached, how.past, how.struck);
        swungFit = null;
        if (!how.firearm && swungShape != null) {
            // Its mesh's units in metres and in tiles, as the game draws the model: its script's scale is in the matrix.
            float unit = (float) Math.sqrt(forward[0] * forward[0] + forward[1] * forward[1] + forward[2] * forward[2]);
            float perUnit = unit / Characters.PER_METRE, tilesPerUnit = unit * finalScale * scale;
            // The picture's height as the player set it: what is held at rest is fitted inside it.
            float tan = (float) Math.tan(Math.toRadians(FieldOfView.degrees()) / 2);
            if (fit == null || !fit.fits(how.swungAs, swungShape, perUnit, tilesPerUnit, trueHands, tan)) {
                fit = MeleeHold.fit(how.swungAs, swungShape, perUnit, tilesPerUnit, trueHands, tan);
            }
            swungFit = fit;
            // It is turned about its handle so that its striking side leads the blow.
            MeleeHold.top(swungShape, way, share, meshTop);
            swungShape.across(meshTop[0], meshTop[2], meshAcross);
            turned(weapon, meshAcross, top);
        }
        if (swungFit != null && trueHands) {
            // In the mod's own hands it is held where its mesh says the hand goes on its handle.
            for (int axis = 0; axis < 3; axis++) {
                origin[axis] += forward[axis] * swungFit.hand() * finalScale;
            }
        } else if (hand != null) {
            // In the game's hands, or with a mesh that says nothing, it is held where the game's hand has it, which those hands are on.
            float long2 = forward[0] * forward[0] + forward[1] * forward[1] + forward[2] * forward[2];
            float up = ((hand[0] - origin[0]) * forward[0] + (hand[1] - origin[1]) * forward[1] + (hand[2] - origin[2]) * forward[2]) / long2;
            for (int axis = 0; axis < 3; axis++) {
                origin[axis] += forward[axis] * up;
            }
        }
        // The bore is over the hand that holds it. The long guns' meshes have it on the side of their z and the
        // handguns' on the other, where their sights are fixed too: held by z a pistol is upside down.
        if (hasMuzzle && barrel.getOffset().z < 0f) {
            for (int axis = 0; axis < 3; axis++) {
                top[axis] = -top[axis];
            }
        }

        // The mod's own model has its sights where it was made with them: the eye is brought to
        // their line, which is that far over the bore at the size the model is drawn.
        OwnModel own = hasMuzzle ? how.ownDrawn() : null;
        float measured = Float.NaN;
        // The game's handguns are made for its own broad hands, nearly twice the size a handgun
        // is beside its long guns. In hands the size hands are they are drawn the size they would be:
        // the mod's own handgun, which is made the size it is, at the size the long guns are drawn.
        float fits = trueHands && handgun ? own != null ? ownHandgunFits(own.muzzleFar, muzzleOut) : HANDGUN_FITS : 1f;
        scale *= fits;
        float aimedY = AIMED_Y * fits, aimedAhead = AIMED_AHEAD;
        if (own != null) {
            float long3 = (float) Math.sqrt((end[0] - origin[0]) * (end[0] - origin[0]) + (end[1] - origin[1]) * (end[1] - origin[1])
                    + (end[2] - origin[2]) * (end[2] - origin[2]));
            float tilesPerMetre = long3 * scale / own.muzzleFar;
            // A red dot sight on it is looked through along its tube's axis.
            aimedY = -(view.scope.redDot() && !Float.isNaN(own.dotSightLine) ? own.dotSightLine : own.sightLine) * tilesPerMetre;
            aimedAhead = own.eyeBehind * tilesPerMetre;
            measured = tilesPerMetre;
        }
        // Behind a scope the eye is on the scope's axis, the eye relief behind its eyepiece.
        if (hasMuzzle && view.scope.sighted(weapon, finalScale, origin, forward, top, end, scale, sighted)) {
            aimedY = sighted[0];
            aimedAhead = sighted[1];
        }
        float atX, atY, ahead;
        float coming = trueHands ? how.drawn : 0f;
        // What shakes the weapon, apart from where it is held: the hand under its fore-end is placed on it as it is without these.
        float shakenPitch = how.swayPitch + how.kickPitch;
        float pitch = shakenPitch + how.lowered * LOWERED_PITCH + coming * DRAWN_PITCH;
        float yaw = how.swayYaw + how.lowered * LOWERED_YAW;
        float roll;
        float moveX = 0f, moveY = 0f, moveBack = 0f;
        turned = 0f;
        if (how.firearm) {
            // With the sights up the rifle comes most of the way down while its bolt is worked, and back up after.
            float raised = ViewModelMath.smooth(how.aim) * (1f - (trueHands ? how.worked * WORKED_LOWERS : 0f)), off = ViewModelMath.arc(raised);
            boolean nearer = trueHands && hasMuzzle && !handgun;
            float hipX = nearer ? HIP_LONG_X : HIP_X, hipY = nearer ? HIP_LONG_Y : HIP_Y;
            float hipAhead = nearer ? hipAhead(aimedAhead) : HIP_AHEAD;
            atX = hipX + (AIMED_X - hipX) * raised;
            atY = hipY + (aimedY - hipY) * raised - RAISE_DIPS * off;
            // Arms the length arms are do not reach a fore-end pushed further out on its way up.
            ahead = hipAhead + (aimedAhead - hipAhead) * raised + (nearer ? 0f : RAISE_REACHES) * off;
            // With the sights up the line of the sights runs along the aim. Off that place the
            // barrel is turned to point at where the aim meets the world, so a weapon at the
            // hip points at the reticle and not past it.
            yaw -= (float) Math.atan((atX - AIMED_X) * how.nearness);
            pitch -= (float) Math.atan((atY - aimedY) * how.nearness);
            roll = HIP_CANT * (1f - raised);
            // Brought up to be loaded: before the eye, its muzzle up and across and its top tipped
            // over to the right, which turns the well and the port towards the hand that fills them.
            float brought = trueHands ? ViewModelMath.smooth(how.handled) : 0f;
            float[] to = handgun ? HANDLED_PISTOL : HANDLED_LONG;
            atX += (to[0] - atX) * brought;
            atY += (to[1] - atY) * brought;
            ahead += (to[2] - ahead) * brought;
            pitch += to[3] * brought;
            yaw += to[4] * brought;
            roll += (to[5] - roll) * brought;
            // Working the action drags the muzzle down and the whole gun back a little, and lets it go again.
            float dips = pumped * (PUMP_DIPS + (PUMP_DIPS_AIMED - PUMP_DIPS) * raised);
            pitch -= dips;
            shakenPitch -= dips;
            moveBack = pumped * (PUMP_PULLS + (PUMP_PULLS_AIMED - PUMP_PULLS) * raised);
        } else {
            spearHeld = how.swungAs == MeleeHold.SPEAR;
            if (swungFit != null) {
                secondFist = swungFit.second();
                ViewModelMath.attack(way, how.reached, how.past, how.struck, swungFit.rest(), swung);
                // Something longer than a bat is swung so that its head lands on what it hits.
                swung[1] += swungFit.aimed()[way] * share;
            } else {
                secondFist = -ArmHolds.LOWER_FIST;
                ViewModelMath.attack(way, how.reached, how.past, how.struck, trueHands ? MeleeHold.UPRIGHT_HELD_IN_HAND : MeleeHold.UPRIGHT_HELD, swung);
            }
            if (how.fished != null) {
                float toRod = ViewModelMath.smooth(how.fishing);
                for (int i = 0; i < ViewModelMath.HOLD; i++) {
                    swung[i] += (how.fished[i] - swung[i]) * toRod;
                }
            }
            pitch += swung[0];
            yaw += swung[1];
            roll = swung[2];
            atX = swung[3];
            atY = swung[4];
            ahead = swung[5];
            turned = swung[6];
        }
        if (!ViewModelMath.hold(origin, forward, top, hasMuzzle ? end : null, scale, atX, atY, ahead, out)) {
            return false;
        }
        // Only from a pose the game has given: before it has one the weapon's matrix is all nought, and so would the size be.
        if (own != null) {
            if (DevBuild.ON && Float.isNaN(own.tilesPerMetre)) {
                Log.info(own.what + " is held up at " + measured + " tiles a metre, where it is made to be drawn at " + OWN_TILES_PER_METRE
                        + ": its eye is " + own.clearIrons * measured + " tiles behind its sights, " + own.clearDot * measured + " behind a red dot sight");
            }
            own.tilesPerMetre = measured;
        }
        float steady = 1f - (1f - BOB_AIMED) * how.aim;
        // The grip is where the weapon turns about: it is the hand.
        float gripX = atX, gripY = atY;
        if (hasMuzzle) {
            ViewModelMath.place(out, origin[0], origin[1], origin[2], grip);
            gripX = grip[0];
            gripY = grip[1];
            System.arraycopy(out, 0, still, 0, 16);
            ViewModelMath.turn(still, pitch - shakenPitch, yaw - how.swayYaw, roll, gripX, gripY, -ahead, 0f, -how.lowered * LOWERED_DOWN - coming * DRAWN_DOWN, 0f);
            ViewModelMath.onto(fromAim, still);
        }
        ViewModelMath.turn(out, pitch, yaw + how.kickYaw, roll + how.kickRoll, gripX, gripY, -ahead,
                moveX + how.bobX * steady, moveY + how.bobY * steady + how.kickUp - how.lowered * LOWERED_DOWN - how.dip * DIP_DOWN - coming * DRAWN_DOWN,
                moveBack + how.kickBack);
        ViewModelMath.onto(fromAim, out);
        ViewModelMath.turned(out, top, over);
        ViewModelMath.turned(out, forward, pointing);
        float tall = (float) Math.sqrt(over[0] * over[0] + over[1] * over[1] + over[2] * over[2]);
        float far = (float) Math.sqrt(pointing[0] * pointing[0] + pointing[1] * pointing[1] + pointing[2] * pointing[2]);
        for (int axis = 0; axis < 3; axis++) {
            over[axis] /= tall;
            pointing[axis] /= far;
        }
        ViewModelMath.place(out, origin[0], origin[1], origin[2], gripSeen);
        rodPlaced = how.fished != null && swungShape != null;
        if (rodPlaced) {
            float tip = swungShape.tip() * finalScale;
            ViewModelMath.place(out, weapon[3] * finalScale + forward[0] * tip, weapon[7] * finalScale + forward[1] * tip, weapon[11] * finalScale + forward[2] * tip, rodTip);
        }
        if (hasMuzzle) {
            ViewModelMath.place(out, end[0], end[1], end[2], muzzle);
            // The mod's own pump gun says where its fore-end is and how far it slides.
            boolean pump = own != null && own.pump;
            float rests = pump ? own.foreEnd : FORE_END, along = rests - (pump ? own.foreEndTravel : PUMP_TRAVEL) * pumped;
            ViewModelMath.place(out, origin[0] + (end[0] - origin[0]) * along, origin[1] + (end[1] - origin[1]) * along,
                    origin[2] + (end[2] - origin[2]) * along, foreEnd);
            for (int axis = 0; axis < 3; axis++) {
                // The hand on the mod's own model is laid round the fore-end, by its middle.
                if (!pump) {
                    foreEnd[axis] -= over[axis] * FORE_END_BELOW;
                }
            }
        }
        return true;
    }

    /** How far ahead of the eye the grip of a long gun in the mod's own hands is at the hip, whose grip is `aimedAhead` ahead with the sights up, in tiles. */
    static float hipAhead(float aimedAhead) {
        return Math.clamp(aimedAhead, HIP_NEAREST, HIP_AHEAD);
    }

    /** A direction of the weapon's own, in its character's axes. */
    private void turned(float[] weapon, float[] direction, float[] out) {
        out[0] = weapon[0] * direction[0] + weapon[1] * direction[1] + weapon[2] * direction[2];
        out[1] = weapon[4] * direction[0] + weapon[5] * direction[1] + weapon[6] * direction[2];
        out[2] = weapon[8] * direction[0] + weapon[9] * direction[1] + weapon[10] * direction[2];
    }
}
