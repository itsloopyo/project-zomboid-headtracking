package com.cameraunlock.zomboid;

import zombie.iso.LosUtil;
import zombie.iso.IsoChunk;
import zombie.core.textures.Texture;
import zombie.iso.objects.IsoDeadBody;
import zombie.iso.objects.IsoWaveSignal;
import zombie.core.skinnedmodel.advancedanimation.AnimatedModel;
import zombie.core.skinnedmodel.DeadBodyAtlas;
import fmod.fmod.FMODSoundEmitter;
import fmod.javafmod;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Stack;
import java.util.function.Supplier;
import zombie.CombatManager;
import zombie.Lua.LuaEventManager;
import zombie.EffectsManager;
import zombie.GameTime;
import zombie.characters.IsoGameCharacter;
import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.characters.component.CharacterInputComponent;
import zombie.chat.ChatElement;
import zombie.combat.CombatConfigKey;
import zombie.core.SpriteRenderer;
import zombie.core.opengl.RenderSettings;
import zombie.core.opengl.RenderThread;
import zombie.core.physics.BallisticsController;
import zombie.core.physics.RagdollBodyPart;
import zombie.core.skinnedmodel.animation.AnimationPlayer;
import zombie.core.skinnedmodel.model.Model;
import zombie.core.skinnedmodel.model.ModelInstanceRenderData;
import zombie.core.skinnedmodel.model.ModelMesh;
import zombie.core.skinnedmodel.shader.Shader;
import zombie.core.skinnedmodel.model.ModelSlotRenderData;
import zombie.input.AimingReticle;
import zombie.inventory.types.HandWeapon;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoLightSource;
import zombie.iso.IsoMetaGrid;
import zombie.iso.IsoMovingObject;
import zombie.iso.IsoObject;
import zombie.iso.IsoObjectPicker;
import zombie.iso.IsoWorld;
import zombie.iso.Vector2;
import zombie.iso.Vector3;
import zombie.iso.weather.ThunderStorm;
import zombie.meta.Meta;
import zombie.ui.TextDrawObject;
import zombie.ui.TextManager;
import zombie.ui.UIElementInterface;
import zombie.ui.UIFont;
import zombie.vehicles.BaseVehicle;

/**
 * Where the game's patched code arrives: see Agent for which call of the game's reaches which
 * of these. Each hands what it was given to the view of the player it is for, and where that
 * player has no view answers as the game would have without the mod.
 *
 * Whose a call is, is told four ways. On the thread that draws, the game says whose part of
 * the screen it is drawing (SpriteRenderer.getRenderingPlayerIndex). On its logic thread there are three. While the game draws its world it goes through its
 * players one by one and names the one it is on (IsoPlayer.getInstance), and the hooks under
 * that drawing go by that. While it moves its players the call is made on something of one
 * player's, the player itself or its input or its ballistics, and that says whose. And the
 * mouse and the keyboard are the first player's.
 */
public final class Hooks {
    private Hooks() {}

    /** The view of the player the game is drawing the world for. Logic thread, under the game's own drawing. */
    private static View drawing() {
        IsoPlayer player = IsoPlayer.getInstance();
        return player == null ? null : View.of(player.getIndex());
    }

    /** The number of the player the game last drew the world for. */
    private static int lastDrawn;

    /** Called from IngameState.renderFrameInternal straight after the game has drawn a player's world. */
    public static void afterWorldRender() {
        HeldMap.settle();
        IsoPlayer player = IsoPlayer.getInstance();
        if (player == null) {
            return;
        }
        int index = player.getIndex();
        // The game draws its players in the order of their numbers, leaving out any that are gone or asleep.
        boolean first = index <= lastDrawn;
        lastDrawn = index;
        int pressed = Tracking.pressedFor(index, first);
        if (first && everyoneSleeps()) {
            // No frame comes while they sleep, and the keys pressed through the night are not all acted on at once as they wake.
            Tracking.dropTheNextPresses();
        }
        if (first) {
            Stall.beat();
            SoundMix.frame();
            for (int i = 0; i < View.COUNT; i++) {
                View other = View.of(i);
                if (other == null) {
                    continue;
                }
                if (other.player() == null) {
                    other.firstPerson.playerGone();
                } else if (other.player().isAsleep()) {
                    // Not drawn while asleep, so its frames are not the picture's: the players awake count them.
                    Quality.rest(i);
                }
            }
        }
        if (index < View.COUNT) {
            if (index > 0) {
                Tracking.listenFor(index);
            }
            View.join(index).firstPerson.afterWorldRender(pressed);
        }
    }

    /** Called from IngameState.renderFrameTextInternal straight after the game has written what people said over a player's picture. */
    public static void afterWorldText() {
        IsoPlayer player = IsoPlayer.getInstance();
        if (player == null) {
            return;
        }
        View view = View.of(player.getIndex());
        if (view != null) {
            view.firstPerson.afterWorldText(player.getIndex());
            if (Part.CAPTIONS_OVER_SETS.on()) {
                try {
                    view.setCaptions.writeKept(player.getIndex());
                } catch (RuntimeException | LinkageError thrown) {
                    if (!setCaptionsOff(thrown)) {
                        throw thrown;
                    }
                }
            }
        }
    }

    /** Whether every player at the screen is asleep: one awake still has their frames, and their keys. */
    private static boolean everyoneSleeps() {
        for (int i = 0; i < IsoPlayer.numPlayers; i++) {
            IsoPlayer each = IsoPlayer.players[i];
            if (each != null && !each.isAsleep()) {
                return false;
            }
        }
        return true;
    }

    /** Called as the game begins loading its Lua: at its start, and each time it loads it again. */
    public static void luaLoading() {
        PadPreset.luaLoading();
    }

    /** Called when the game has loaded its Lua: at its start, and each time it loads it again. */
    public static void luaLoaded() {
        try {
            PadPreset.luaLoaded();
        } catch (RuntimeException failure) {
            // Thrown on, it would stop the game inside its own loading of its Lua.
            Log.error("the Modern FPS controller preset is not in the game's controller options", failure);
        }
        try {
            OptionsPage.register();
        } catch (RuntimeException failure) {
            // Thrown on, it would stop the game inside its own loading of its Lua.
            Log.error("the mod's settings are not on the game's options screen", failure);
        }
        try {
            FishingAim.register();
        } catch (RuntimeException failure) {
            Log.error("a fishing rod is aimed from the first person view at the square under the hidden pointer", failure);
        }
        HeldMap.luaLoaded();
        try {
            QuickPanel.luaLoaded();
        } catch (RuntimeException failure) {
            Log.error("the lists beside the crosshair take no press of a controller's Interact: its prompt could not be wrapped", failure);
        }
    }

    /**
     * In place of UIManager.update zooming the game's view for a turn of the mouse wheel, which
     * the mouse player's quick list takes while it is up (QuickPanel.wheel).
     *
     * @param notch 1 for a notch towards the player, -1 away
     */
    public static void zoomScroll(zombie.core.Core core, int playerIndex, int notch) {
        View view = View.first();
        if (!view.firstPerson.quickWheel(notch)) {
            core.doZoomScroll(playerIndex, notch);
        }
    }

    /** Called with whether the d-pad of a controller is held up, as the game's Lua asks: see QuickPanel.pad. */
    public static boolean padUp(boolean held, int joypad) {
        View view = padsView(joypad);
        return view == null ? held : view.firstPerson.quickPad(held, true);
    }

    /** Called with whether the d-pad of a controller is held down, as the game's Lua asks: see QuickPanel.pad. */
    public static boolean padDown(boolean held, int joypad) {
        View view = padsView(joypad);
        return view == null ? held : view.firstPerson.quickPad(held, false);
    }

    /** The view of the player a controller is bound to, or null. */
    private static View padsView(int joypad) {
        for (int i = 0; i < View.COUNT; i++) {
            IsoPlayer player = IsoPlayer.players[i];
            if (player != null && player.getJoypadBind() == joypad) {
                return View.of(i);
            }
        }
        return null;
    }

    /** Called among the game's UI drawing, before any of it: see HeldMap. */
    public static void beforeUi() {
        HeldMap.beforeUi();
    }

    /**
     * Called on each of the loading screen's frames from the one the save's world is loaded on to
     * the click that begins it, with whether the game is still reading the map round the player.
     * It is returned as still reading while the mod's shader programs are being compiled, so that
     * the click that begins the save waits for them and none is compiled in play, and while the
     * far land round the players or the skins read ahead are still coming (FarLand.holdsLoading,
     * FineSkins.holdsLoading), each for no longer than one wait from when the map was read.
     */
    public static boolean worldLoaded(boolean streaming) {
        if (!Part.FIRST_PERSON.running() || !Part.PREPARE_WHILE_LOADING.running()) {
            loadingHeld = shadersHeld = false;
            return streaming;
        }
        boolean shaders = false, content = false;
        for (int i = 0; i < View.COUNT; i++) {
            IsoPlayer player = IsoPlayer.players[i];
            if (player != null) {
                View view = View.join(i);
                shaders |= view.firstPerson.whileLoading(player);
                content |= view.pipeline.unprepared() || view.pipeline.contentWaited();
            }
        }
        if (!streaming) {
            try {
                FineSkins.rank();
            } catch (RuntimeException failure) {
                // Thrown on, it would stop the game's loading screen.
                Log.error("the skins the characters about the player wear could not be found, and none are read ahead", failure);
            }
            RenderThread.queueInvokeOnRenderContext(SKINS_WHILE_LOADING);
        }
        if (shaders != shadersHeld) {
            shadersHeld = shaders;
            Log.info(shaders ? "the save is not begun until the mod's shaders are compiled" : "the save's loading screen no longer waits for the mod's shaders");
        }
        if (streaming) {
            mapReadAt = 0;
            FarLand.loadingAfresh();
        } else if (mapReadAt == 0) {
            mapReadAt = System.nanoTime();
        }
        loadingHeld = shaders | (!streaming && (FarLand.holdsLoading(mapReadAt, mapReadAt + LOADING_WAIT_NANOS) | FineSkins.holdsLoading(content, mapReadAt + LOADING_WAIT_NANOS)));
        return streaming || loadingHeld;
    }

    private static boolean loadingHeld, shadersHeld;
    /** When the game had read the map round the players on this loading screen, 0 while it reads. */
    private static long mapReadAt;
    /** The longest the save's start waits, once the map is read, for all that the mod readies on the loading screen but its shaders. */
    private static final long LOADING_WAIT_NANOS = FarLand.waitNanos(45_000L);
    private static final Runnable SKINS_WHILE_LOADING = FineSkins::whileLoading;

    /**
     * In place of the loading screen's done where it decides whether to say "Click to Start": not
     * while the shaders are compiling, when the click is not taken. The game's update, which
     * runs worldLoaded, comes before its render in each frame.
     */
    public static boolean clickToStartShown(boolean done) {
        return done && !loadingHeld;
    }

    /**
     * What the save's start waits for, each a line while it goes on, or null once it is done. Only
     * the first still going on is written, so no line is seen to drop into the place of one that ended.
     */
    private static final List<Supplier<String>> LOADING_LINES = List.of(Pipeline::shaderProgress, FarLand::loadingProgress, FineSkins::progress);

    /** Which of LOADING_LINES is on the screen, -1 for none, with its last words and how far it has faded in, 0 to 1. */
    private static int lineShown = -1;
    private static String lineSaid;
    private static float lineFaded;
    private static long lineDrawnAt;
    private static final float LINE_FADE_SECONDS = 0.4f;

    /**
     * Called from GameLoadingState.render after the game's quick tip: says how far what the save's start waits for has come, while it
     * goes on. A line fades in, and fades out when it is done before the next one fades in.
     */
    public static void loadingText() {
        int going = -1;
        String progress = null;
        for (int i = 0; i < LOADING_LINES.size() && going < 0; i++) {
            progress = LOADING_LINES.get(i).get();
            going = progress != null ? i : -1;
        }
        long now = System.nanoTime();
        float step = lineDrawnAt == 0 ? 0f : Math.min((now - lineDrawnAt) / 1e9f, 0.1f) / LINE_FADE_SECONDS;
        lineDrawnAt = now;
        if (going == lineShown && going >= 0) {
            lineSaid = progress;
            lineFaded = Math.min(1f, lineFaded + step);
        } else {
            lineFaded = Math.max(0f, lineFaded - step);
            if (lineFaded == 0f) {
                lineShown = going;
                lineSaid = progress;
            }
        }
        if (lineShown < 0 || lineFaded == 0f) {
            return;
        }
        zombie.core.Core screen = zombie.core.Core.getInstance();
        // Where and as the game writes "Click to Start", which clickToStartShown holds back meanwhile.
        double y = screen.getScreenHeight() - 40 - TextManager.instance.getFontHeight(UIFont.NewSmall) - 5;
        TextManager.instance.DrawStringCentre(UIFont.NewMedium, screen.getScreenWidth() / 2.0, y, lineSaid, 1.0, 1.0, 1.0, lineFaded);
    }

    /** Called as the game begins to leave a save for its menu, or to quit, before it saves. */
    public static void leavingSave() {
        Stall.leaving();
        Rewind.leaving();
    }

    /** Called as the game leaves a save for its menu. */
    public static void leftSave(Object state) {
        try {
            Tracking.leftSave();
            mapReadAt = 0;
            lineShown = -1;
            lineFaded = 0f;
            lineDrawnAt = 0;
            FarLand.loadingAfresh();
            FineSkins.leftSave();
            Impacts.forget();
            Blasts.forget();
            BlastHoles.forget();
            ShotPickets.forget();
            WallRuns.forget();
            InsideWalls.forget();
            Fires.forget();
            Pieces.forget();
            Debris.forget();
            Corpses.forget();
            Dying.forget();
            Bleeding.forget();
            LimbDecals.forget();
            SharedHeads.forget();
            Riders.forget();
            Rewind.forget();
            HiddenWalls.forget();
            Troughs.forget();
            SkyState.forget();
            Soaked.forget();
            CarPhysics.forget();
            VehicleMeshes.forget();
            ViewpointCamera.forget();
        } catch (RuntimeException | Error thrown) {
            // The world build and the card's copy of it are still given back.
            try {
                viewsLeftSave();
            } catch (RuntimeException | Error also) {
                thrown.addSuppressed(also);
            }
            throw thrown;
        }
        viewsLeftSave();
    }

    /** Each view's, every one of them whatever another throws: the first thrown is thrown on once all have run. */
    private static void viewsLeftSave() {
        Throwable first = null;
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            if (view == null) {
                continue;
            }
            for (Runnable leftSave : new Runnable[] {view.firstPerson::leftSave, view.spotting::leftSave}) {
                try {
                    leftSave.run();
                } catch (RuntimeException | Error thrown) {
                    if (first == null) {
                        first = thrown;
                    } else {
                        first.addSuppressed(thrown);
                    }
                }
            }
        }
        if (first instanceof Error error) {
            throw error;
        }
        if (first != null) {
            throw (RuntimeException) first;
        }
    }

    /** Called with the direction a player's movement input asks for. */
    public static Vector2 moveVector(Vector2 move, IsoPlayer player) {
        View view = View.of(player);
        return view == null ? move : view.firstPerson.moveVector(move);
    }

    /** Called with the way the game takes a player to be looking when it works out what they can see. */
    public static Vector2 sightVector(Vector2 look, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? look : view.firstPerson.sightVector(look);
    }

    /** In place of the game's reading, for its screen shader, of how much to grey a player's view by: see ScreenGrey. */
    public static float screenDesaturation(RenderSettings.PlayerRenderSettings settings) {
        float stock = settings.getDesaturation();
        for (int i = 0; i < View.COUNT; i++) {
            if (RenderSettings.getInstance().getPlayerSettings(i) == settings) {
                View view = View.of(i);
                if (view == null) {
                    return stock;
                }
                return ScreenGrey.under(stock, Quality.plain(i), view.flight.shown(), view.pipeline.styledShown());
            }
        }
        throw new IllegalStateException("render settings of no player");
    }

    /** Whether the first person picture is drawn over the whole of the game's own view of the player it is drawing, and the game leaves that view undrawn. */
    public static boolean coversTheGamesView() {
        View view = drawing();
        return view != null && view.firstPerson.skipsTheGamesView();
    }

    /**
     * In place of the game's spotting of a square's room as it works out the square's light for
     * a player, on whichever thread reads it: left to Spotting while the first person picture
     * covers that player's view.
     */
    public static void roomSeenByLight(IsoGridSquare square, int playerIndex) {
        Spotting.roomSeenByLight(square, playerIndex, spottingUnderThePicture(playerIndex));
    }

    /**
     * In place of the game's marking a square seen this hour as it works out the square's light
     * for a player and finds it has just turned seen: handed to Spotting while the first person
     * picture covers that player's view, to be marked once the view sees it.
     */
    public static void squareSeenByLight(Meta meta, IsoGridSquare square, int playerIndex) {
        Spotting.squareSeenByLight(meta, square, spottingUnderThePicture(playerIndex));
    }

    /** A player's spotting while the first person picture covers their view, and otherwise null. */
    private static Spotting spottingUnderThePicture(int playerIndex) {
        View view = View.of(playerIndex);
        return view != null && view.firstPerson.spotsBySight() ? view.spotting : null;
    }

    /** In place of the game's reading of where a player's reticle or aim cursor is drawn, across the screen. */
    public static int reticleX(int playerIndex) {
        int stock = AimingReticle.getXA(playerIndex);
        View view = View.of(playerIndex);
        return view == null ? stock : view.firstPerson.reticleX(stock);
    }

    /** The same, down the screen. */
    public static int reticleY(int playerIndex) {
        int stock = AimingReticle.getYA(playerIndex);
        View view = View.of(playerIndex);
        return view == null ? stock : view.firstPerson.reticleY(stock);
    }

    /**
     * Called as the game's window is about to show or hide its cursor: the mouse is the first
     * player's. The call goes ahead while Project Viewpoint's look holds the mouse, as that is
     * where Viewpoint lets go of it.
     */
    public static boolean holdsMouse() {
        return View.first().firstPerson.holdsMouse() && !ViewpointView.mouseHeld();
    }

    /** Called at the end of the game's Mouse.update with the cursor column it read. */
    public static int cursorX(int raw) {
        return View.first().firstPerson.cursorX(raw);
    }

    /** Called at the end of the game's Mouse.update with the cursor row it read. */
    public static int cursorY(int raw) {
        return View.first().firstPerson.cursorY(raw);
    }

    /** Called with where the game has a player's aim on their part of the screen, across: the mouse, or for a controller what its stick has pushed it to. */
    public static int heldAcross(int stock, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? stock : view.firstPerson.heldAcross(stock);
    }

    /** The same, down. */
    public static int heldDown(int stock, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? stock : view.firstPerson.heldDown(stock);
    }

    private static View of(CharacterInputComponent input) {
        IsoPlayer player = input.tryGetECSOwnerEntityAs(IsoPlayer.class);
        return player == null ? null : View.of(player);
    }

    /** Called with what a character's aim input reads. */
    public static boolean aimKey(boolean stock, CharacterInputComponent input) {
        View view = of(input);
        return view == null ? stock : view.controls.aimKey(stock);
    }

    /** Called with what a character's attack button reads. */
    public static boolean attackKey(boolean stock, CharacterInputComponent input) {
        View view = of(input);
        return view == null ? stock : view.controls.attackKey(stock);
    }

    /** Called with what a character's shove input reads. */
    public static boolean meleeKey(boolean stock, CharacterInputComponent input) {
        View view = of(input);
        return view == null ? stock : view.controls.meleeKey(stock);
    }

    /** Called with what a character's precision aim input reads. */
    public static boolean precisionAimKey(boolean stock, CharacterInputComponent input) {
        View view = of(input);
        return view == null ? stock : view.controls.precisionAimKey(stock);
    }

    /** Called with what a character's sprint button reads. */
    public static boolean sprintKey(boolean stock, CharacterInputComponent input) {
        View view = of(input);
        return view == null ? stock : view.controls.sprintKey(stock, input);
    }

    /** Called with whether a character's Interact button is down. */
    public static boolean interactKey(boolean stock, CharacterInputComponent input) {
        View view = of(input);
        return view == null ? stock : view.controls.interactKey(stock, input.isInteractButtonActive());
    }

    /** Called with whether the game's own view has an object under the mouse pointer for a click to act on. */
    public static boolean picked(boolean stock) {
        return View.first().controls.picked(stock);
    }

    /** Called with the tile the game's own view has under the mouse, where the game puts a player's drag cursor: see DragAim. */
    public static Vector2 dragTile(Vector2 stock, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? stock : view.dragAim.tile(stock, view.dragsInFirstPerson());
    }

    /** Called with the place across the map that the game's own view has at a point on a player's screen. */
    public static float screenToIsoX(float stock, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? stock : view.dragAim.isoX(stock, view.dragsInFirstPerson());
    }

    /** The same, down the map. */
    public static float screenToIsoY(float stock, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? stock : view.dragAim.isoY(stock, view.dragsInFirstPerson());
    }

    /**
     * Called in place of the game's telling its Lua that a mouse button went down or up where none
     * of its panels took it. The Lua is told first.
     */
    public static void mouseButton(String event, Object x, Object y) {
        LuaEventManager.triggerEvent(event, x, y);
        View.first().worldMenu.mouse(event, (Double) x, (Double) y);
    }

    /**
     * Whether the game's panels are told nothing of the mouse: while the look has it, the cursor
     * the game reads is held at a point ahead in the view (FirstPerson), which can lie over a panel
     * the player cannot see it over. A click or a move there would reach that panel, and the game
     * would fold an unpinned one on a click or a move outside it.
     */
    private static boolean uiBlind() {
        View view = View.first();
        return view.onMouse() && view.firstPerson.lookCaptured();
    }

    /** In place of UIManager telling a panel a mouse button went down outside it. */
    public static void uiButtonDownOutside(UIElementInterface element, int button, double x, double y) {
        if (!uiBlind()) {
            element.onMouseButtonDownOutside(button, x, y);
        }
    }

    /** In place of UIManager offering a panel a mouse button that went down. */
    public static boolean uiConsumeButtonDown(UIElementInterface element, int button, double x, double y) {
        return !uiBlind() && element.onConsumeMouseButtonDown(button, x, y);
    }

    /** In place of UIManager telling a panel a mouse button went up outside it. */
    public static void uiButtonUpOutside(UIElementInterface element, int button, double x, double y) {
        if (!uiBlind()) {
            element.onMouseButtonUpOutside(button, x, y);
        }
    }

    /** In place of UIManager offering a panel a mouse button that went up. */
    public static boolean uiConsumeButtonUp(UIElementInterface element, int button, double x, double y) {
        return !uiBlind() && element.onConsumeMouseButtonUp(button, x, y);
    }

    /** In place of UIManager asking whether the mouse is over a panel, for a move and for a tooltip. */
    public static boolean uiOverElement(UIElementInterface element, double x, double y) {
        return !uiBlind() && element.isOverElement(x, y);
    }

    /** In place of UIManager offering a panel a move of the mouse. */
    public static Boolean uiConsumeMove(UIElementInterface element, double dx, double dy, double x, double y) {
        return uiBlind() ? Boolean.FALSE : element.onConsumeMouseMove(dx, dy, x, y);
    }

    /** In place of UIManager telling a panel the mouse moved outside it. */
    public static void uiMoveOutside(UIElementInterface element, double dx, double dy, double x, double y) {
        if (!uiBlind()) {
            element.onExtendMouseMoveOutside(dx, dy, x, y);
        }
    }

    /**
     * Called with what a panel answers when its Lua asks whether the mouse is over it
     * (UIElement.isMouseOver, AtomUI.isMouseOver), which reads the cursor itself: the inventory's
     * hover row and item tooltips follow it.
     */
    public static Boolean uiMouseOver(Boolean stock) {
        return uiBlind() ? Boolean.FALSE : stock;
    }

    /** In place of UIManager asking whether the mouse is over a panel, for the wheel. */
    public static Boolean uiPointOver(UIElementInterface element, double x, double y) {
        return uiBlind() ? Boolean.FALSE : element.isPointOver(x, y);
    }

    /** Called where the game asks whether the player with the mouse is aiming before it hands a click to the object under the pointer. */
    public static boolean aimingForWorldClicks(boolean stock) {
        return View.first().controls.aimingForWorldClicks(stock);
    }

    /** Called with the direction the game aims a player in. */
    public static Vector2 aimVector(Vector2 stock, IsoPlayer player) {
        View view = View.of(player);
        return view == null ? stock : view.controls.aimVector(stock);
    }

    /** In place of the game's ballistics reading the screen column of a player's reticle. */
    public static int aimPointX(int playerIndex) {
        int stock = AimingReticle.getX(playerIndex);
        View view = View.of(playerIndex);
        return view == null ? stock : view.controls.aimPointX(stock);
    }

    /** The same for the screen row. */
    public static int aimPointY(int playerIndex) {
        int stock = AimingReticle.getY(playerIndex);
        View view = View.of(playerIndex);
        return view == null ? stock : view.controls.aimPointY(stock);
    }

    /** The part {@link #shotAt} found the hit being worked out is on, or none, and whether it is a hand or a foot of that part. */
    private static int aimedPart = HitPart.NONE;
    private static boolean aimedEnd;

    /**
     * How many of a blast's pellets each character the game let into its hit list has taken so
     * far, by the character's id. The game puts a character in the list once for each of its
     * pellets that found them, and works each out as a hit of its own: see Controls.aimedPart.
     */
    private static final HashMap<Integer, Integer> pelletsTaken = new HashMap<>();

    /**
     * Called as the game starts working out where a shot one character dealt another lands. The
     * weapon is null for damage a server sent and for an animal's bite, which no aim placed.
     */
    public static void shotAt(HandWeapon weapon, IsoGameCharacter wielder, IsoGameCharacter target) {
        View view = wielder instanceof IsoPlayer player ? View.of(player) : null;
        aimedPart = view == null || weapon == null ? HitPart.NONE : view.controls.aimedPart(target, weapon, pelletsTaken.getOrDefault(target.getID(), 0));
        aimedEnd = aimedPart != HitPart.NONE && view.controls.aimedEnd();
    }

    /** Called as a character throws what it holds (IsoGameCharacter.Throw), before the game reads the square it is thrown at. */
    public static void throwing(IsoGameCharacter thrower, HandWeapon weapon) {
        View view = thrower instanceof IsoPlayer player ? View.of(player) : null;
        if (view != null) {
            view.controls.throwing((IsoPlayer) thrower, weapon);
        }
    }

    /** Called as the game starts working out which targets an attack can reach (CombatManager.calculateHitInfoList). */
    public static void hitListStarts() {
        Penetration.listStarts();
        pelletsTaken.clear();
    }

    /** Called with the game's line of sight test from a shooter to a target, as its firearm keeps or drops the target: see Penetration. */
    public static LosUtil.TestResults lineOfFire(LosUtil.TestResults seen, IsoGameCharacter shooter, HandWeapon weapon, IsoMovingObject target) {
        return Penetration.lineOfFire(seen, shooter, weapon, target);
    }

    /**
     * Called with the game's answer to whether its ballistics found a ranged target, where it drops the
     * target if not. A character behind a wall a round goes through is out of the ballistics' sight and
     * is kept all the same.
     */
    public static boolean validTarget(boolean found, IsoMovingObject target) {
        return found || Penetration.kept(target);
    }

    /** Called where the game deals a hit its damage: a target reached through a wall gets the share of it the round has left. */
    public static float hitThrough(IsoMovingObject target, HandWeapon weapon, IsoGameCharacter wielder, float damageSplit, boolean ignoreDamage, float modDelta) {
        float share = Penetration.shareOf(target.getID());
        if (FirstPerson.TRACE && share < Penetration.WHOLE) {
            Log.info(String.format(Locale.ROOT, "penetration: %d hit through what is in the way, share %.3f of %.4f", target.getID(), share, damageSplit));
        }
        float dealt = target.Hit(weapon, wielder, damageSplit * share, ignoreDamage, modDelta);
        // The game works the hit's part out once before the hit and again inside it: both are this pellet's.
        pelletsTaken.merge(target.getID(), 1, Integer::sum);
        return dealt;
    }

    /** Called where the game asks whether its overhead ray found the target, which decides whether it takes a part from that ray. */
    public static boolean cameraTarget(BallisticsController ballistics, int id) {
        return aimedPart != HitPart.NONE || ballistics.isCameraTarget(id);
    }

    /** Called where the game takes the part its overhead ray found. */
    public static int targetedBodyPart(BallisticsController ballistics, int id) {
        return aimedPart != HitPart.NONE ? aimedPart : ballistics.getCachedTargetedBodyPart(id);
    }

    /** Called as IsoPlayer.hitConsequences begins: a player has been hit by another character, a player or an animal. A hit the game deals with its damage left out (bIgnoreDamage) is not marked. */
    public static void playerHit(IsoPlayer victim, IsoGameCharacter attacker, boolean ignoreDamage) {
        if (ignoreDamage || attacker == null || attacker == victim || !Part.HIT_DIRECTION.on()) {
            return;
        }
        View view = View.of(victim);
        if (view != null && view.firstPerson.isOn()) {
            view.hitDirection.hitBy(attacker, System.nanoTime(), "hit by");
        }
    }

    /** Called as BodyDamage.AddRandomDamageFromZombie begins: a zombie's bite or scratch has reached a character. */
    public static void zombieDamage(zombie.characters.BodyDamage.BodyDamage body, IsoZombie zombie) {
        if (!(body.getParentChar() instanceof IsoPlayer victim) || !Part.HIT_DIRECTION.on()) {
            return;
        }
        View view = View.of(victim);
        if (view != null && view.firstPerson.isOn()) {
            view.hitDirection.hitBy(zombie, System.nanoTime(), "bitten or scratched by");
        }
    }

    /** What first person shots have done to zombies' limbs. */
    static final Wounds wounds = new Wounds();

    /**
     * Called as IsoZombie.hitConsequences returns: the hit has been taken off the zombie's health,
     * the game has said whether it falls, and nothing of the hit has been sent to a server yet.
     * {@link #shotAt} has just been called for this hit again from inside it, unless it came from
     * the network.
     */
    public static void zombieHit(IsoZombie zombie, HandWeapon weapon, IsoGameCharacter shooter, float damage, boolean fromNetwork) {
        if (fromNetwork || !Rules.wounds() || aimedPart == HitPart.NONE || !weapon.isRanged()) {
            return;
        }
        if (aimedPart == RagdollBodyPart.BODYPART_HEAD.ordinal()) {
            headShot(zombie, weapon, shooter, damage);
            return;
        }
        int limb = limbOf(aimedPart);
        if (limb < 0) {
            return;
        }
        float whole = damage / CombatManager.getInstance().getCombatConfig().get(CombatConfigKey.LEG_HIT_DAMAGE_SPLIT_MODIFIER);
        boolean upper = aimedPart == RagdollBodyPart.BODYPART_LEFT_UPPER_ARM.ordinal() || aimedPart == RagdollBodyPart.BODYPART_RIGHT_UPPER_ARM.ordinal()
                || aimedPart == RagdollBodyPart.BODYPART_LEFT_UPPER_LEG.ordinal() || aimedPart == RagdollBodyPart.BODYPART_RIGHT_UPPER_LEG.ordinal();
        int at = upper ? Wounds.UPPER : aimedEnd ? Wounds.END : Wounds.LOWER;
        int stage = wounds.shot(zombie, limb, whole, zombie.getHealth(), at, chance.nextFloat() < DEATH_CUTS);
        if (stage == Wounds.SOUND) {
            return;
        }
        String said;
        boolean leg = limb == Wounds.LEFT_LEG || limb == Wounds.RIGHT_LEG;
        int where = wounds.cut(zombie, limb);
        String joint = where == Wounds.UPPER ? leg ? "hip" : "shoulder" : where == Wounds.LOWER ? leg ? "knee" : "elbow" : leg ? "ankle" : "wrist";
        boolean bursts = stage == Wounds.SEVERED && chance.nextFloat() < LIMB_BURSTS;
        String cut = stage != Wounds.SEVERED ? "" : (bursts ? "burst at the " : "cut off at the ") + joint + ", ";
        if (stage == Wounds.SEVERED) {
            float high = zombie.isOnFloor() ? 0.2f : leg ? 0.45f : 1f;
            Stumps.bloody(zombie, limb, where);
            if (bursts) {
                Bleeding.mist(zombie, high, 7, 3f, shooter.getX(), shooter.getY());
                Bleeding.spray(zombie, Bleeding.SPRAY * 3, Bleeding.SPRAY_REACH * 1.8f);
                Pieces.burst(zombie, limb, where, shooter.getX(), shooter.getY());
            } else {
                Bleeding.spray(zombie);
                Bleeding.mist(zombie, high, 2, 1.5f, shooter.getX(), shooter.getY());
                Pieces.cut(zombie, limb, where, shooter.getX(), shooter.getY());
            }
        }
        if (zombie.isDead() || zombie.isCrawling()) {
            said = cut + (zombie.isDead() ? "as it dies" : "as it crawls");
        } else if (leg && stage >= Wounds.RUINED) {
            // Up as a crawler: ZombieOnGroundState makes a zombie marked to become one crawl as it
            // gets up. The game's own roll may have marked it already, which does nothing until it falls.
            // A leg ruined and still on gets up again on it as often as GETS_UP says, and shambles on.
            boolean crawls = stage == Wounds.SEVERED || chance.nextFloat() >= GETS_UP;
            if (crawls) {
                zombie.setBecomeCrawler(true);
            } else if (zombie.getWalkType() == null || !zombie.getWalkType().startsWith("slow")) {
                zombie.doShambler();
            }
            boolean standing = !zombie.isOnFloor();
            if (standing) {
                // Setting knockedDown alone is cleared by the shot's own hit reaction and the zombie
                // stays up (measured); knockDown also drops that reaction and reports the hit again,
                // as the game's own falls do.
                zombie.knockDown(false);
            }
            said = cut + (standing ? "ruined: it goes down" : "ruined: it is down") + (crawls ? " and gets up to crawl" : " and gets up again to shamble");
        } else if (leg) {
            // A walk type starting "slow" is a shambler's, as IsoZombie.getSpeedTypeFromWalkType reads it.
            boolean faster = zombie.getWalkType() == null || !zombie.getWalkType().startsWith("slow");
            if (faster) {
                zombie.doShambler();
            }
            said = faster ? "wounded: it shambles" : "wounded: it shambled already";
        } else {
            said = cut + (stage >= Wounds.RUINED ? "ruined: it hangs dead" : "wounded: it hangs");
        }
        if (DevBuild.ON) {
            Log.info(String.format(Locale.ROOT, "zombie %d's %s is %s (health %.2f)", zombie.getID(), LIMB_NAMES[limb], said, zombie.getHealth()));
        }
    }

    /** The key a body's mod data keeps where its limbs are cut under, as {@link Wounds#cuts} makes it: saved with the body. */
    static final String BODY_CUTS = "cameraunlockLimbCuts";

    /** Called as a body is made of a character that has died, once it is made. */
    public static void bodyMade(IsoDeadBody body, IsoGameCharacter died) {
        int cuts = died instanceof IsoZombie ? wounds.cuts(died) : 0;
        if (cuts != 0) {
            body.getModData().rawset(BODY_CUTS, (double) cuts);
        }
    }

    /** Called as the game has read what to draw a picture of a body from, from the body. */
    public static void bodyParams(DeadBodyAtlas.BodyParams params, IsoDeadBody body) {
        params.variables.remove(BODY_CUTS);
        if (body.hasModData() && body.getModData().rawget(BODY_CUTS) instanceof Double saved) {
            int cuts;
            try {
                cuts = Wounds.savedCuts(saved);
            } catch (IllegalArgumentException malformed) {
                if (!malformedCutsSaid) {
                    malformedCutsSaid = true;
                    Log.error(String.format(Locale.ROOT, "the body at (%.1f, %.1f, %.1f) is drawn whole, and so is any other whose limb cuts are saved the same way",
                            body.getX(), body.getY(), body.getZ()), malformed);
                }
                return;
            }
            params.variables.put(BODY_CUTS, Integer.toString(cuts));
        }
    }

    /** Whether a body's limb cuts that could not be read have been said this session. */
    private static boolean malformedCutsSaid;

    /** Called with the name the game files a body's picture under: a body with a limb cut is not the picture of one without. */
    public static String bodyKey(String key, DeadBodyAtlas.BodyParams params) {
        String cuts = params.variables.get(BODY_CUTS);
        return cuts == null ? key : key + " cut " + cuts;
    }

    /** Called as the game has set up the model a body's picture is drawn from, before it is posed. */
    public static void bodyBaking(DeadBodyAtlas.BodyParams params, AnimatedModel model) {
        String cuts = params.variables.get(BODY_CUTS);
        Stumps.baking(model, cuts == null ? 0 : Integer.parseInt(cuts));
    }

    /** Called as the game lets go of every body's picture and every job drawing one, finished or not. */
    public static void bodyAtlasReset() {
        Stumps.bakesDropped();
    }

    /** Called as the game puts a skeleton back in its pool, to be handed to any model next. */
    public static void skeletonReleased(AnimationPlayer animation) {
        Stumps.released(animation);
    }

    /**
     * Called as the game has made the picture of a body from the model it posed for it, with
     * the game's entry for the picture and the way the model was turned: see Corpses.baked.
     */
    public static void bodyBaked(AnimatedModel model, Object entry, float angle) {
        Stumps.baked(model);
        if (Quality.corpseModelsAnywhere()) {
            Corpses.baked(model, entry, angle);
        }
    }

    /**
     * Called as the game is about to destroy a texture it combined from others, a character's
     * skin among them: true puts it off, see Pieces.keeps, Corpses.keeps and Dying.keeps.
     */
    public static boolean keepsTexture(Texture texture) {
        return Pieces.keeps(texture) || Corpses.keeps(texture) || Dying.keeps(texture);
    }

    /** Called as the game starts writing a chunk to its save, and once it has: see Bleeding.saving. */
    public static void chunkSaving(IsoChunk chunk) {
        Bleeding.saving(chunk);
    }

    public static void chunkSaved(IsoChunk chunk) {
        Bleeding.saved(chunk);
    }

    /** Called as the game has loaded a chunk's squares and put its things in the world, on its logic thread: see HiddenWalls.loaded, DoorGlass.loaded and BlastHoles.loaded. */
    public static void chunkLoaded(IsoChunk chunk) {
        HiddenWalls.loaded(chunk);
        DoorGlass.loaded(chunk);
        BlastHoles.loaded(chunk);
    }

    /**
     * Called as the game has every zone of the map it is loading, on the thread that loads it,
     * before the chunk streamer that adds zones of its own is made: see Country.read.
     */
    public static void zonesProcessed(IsoMetaGrid grid) {
        Country.read(grid);
    }

    /** Called as the game starts a tick of the world. */
    public static void worldUpdate() {
        Bleeding.tick(wounds);
        Pieces.tick();
        Rewind.tick();
        HiddenWalls.tick();
        Blasts.tick();
    }

    /** How often a limb a shot takes off bursts in blood and shards rather than coming off whole. */
    static final float LIMB_BURSTS = 0.8f;
    /** How often a zombie's death by a shot to a limb takes that limb off, once the shot's damage would take it off a whole zombie. */
    static final float DEATH_CUTS = 0.3f;
    /** How often a zombie whose leg is ruined, and not cut off, gets up on it again rather than crawling. */
    static final float GETS_UP = 0.3f;
    /**
     * The least a killing head shot does for the head to come off or burst, and how often each.
     * The game leaves a dead zombie's health at nothing, so it is the shot's damage that is read:
     * a pistol's head shot did 1.4 and a critical one 7.5, and each pellet of a shotgun's 50 to 105.
     * A bullet seldom takes a head off whole; a heavy one bursts it now and then. A shotgun's
     * blast from within CLOSE_BLAST tiles bursts it most times and never takes it off whole.
     */
    static final float BURSTS_FROM = 20f, POPS = 0.04f, BURSTS = 0.12f;
    static final float CLOSE_BLAST = 5f, CLOSE_BLAST_BURSTS = 0.8f;
    /** How high a standing zombie's head is over its feet, in tiles, just under a standing eye (FirstPerson.EYE_HEIGHT_STANDING). */
    static final float HEAD_HIGH = 1.55f;
    private static final java.util.Random chance = new java.util.Random();

    /** A head shot that killed: one that left the zombie far enough below no health may burst its head. */
    private static void headShot(IsoZombie zombie, HandWeapon weapon, IsoGameCharacter from, float damage) {
        if (!zombie.isDead()) {
            return;
        }
        if (damage < BURSTS_FROM || !wounds.firstHeadShot(zombie)) {
            return;
        }
        // A blast's pellets each come here: the head is rolled for once, by the first hard enough.
        float roll = chance.nextFloat();
        boolean closeBlast = ImpactFinder.size(weapon) == ImpactFinder.PELLET
                && Math.hypot(zombie.getX() - from.getX(), zombie.getY() - from.getY()) <= CLOSE_BLAST;
        float pops = closeBlast ? 0f : POPS, bursts = closeBlast ? CLOSE_BLAST_BURSTS : BURSTS;
        String said;
        if (roll < pops) {
            wounds.burst(zombie);
            Bleeding.spray(zombie, Bleeding.SPRAY, Bleeding.SPRAY_REACH);
            Stumps.bloody(zombie, Wounds.HEAD, Wounds.UPPER);
            Pieces.cut(zombie, Wounds.HEAD, Wounds.UPPER, from.getX(), from.getY());
            Bleeding.mist(zombie, zombie.isOnFloor() ? 0.3f : HEAD_HIGH, 3, 1.5f, from.getX(), from.getY());
            said = "its head comes off";
        } else if (roll < pops + bursts) {
            wounds.burst(zombie);
            Bleeding.mist(zombie, zombie.isOnFloor() ? 0.3f : HEAD_HIGH, 7, 3f, from.getX(), from.getY());
            Pieces.burst(zombie, Wounds.HEAD, Wounds.UPPER, from.getX(), from.getY());
            Bleeding.spray(zombie, Bleeding.SPRAY * 3, Bleeding.SPRAY_REACH * 1.8f);
            Stumps.bloody(zombie, Wounds.HEAD, Wounds.UPPER);
            said = "its head bursts";
        } else {
            said = "its head holds";
        }
        if (DevBuild.ON) {
            Log.info(String.format(Locale.ROOT, "zombie %d killed by a head shot of %.2f: %s", zombie.getID(), damage, said));
        }
    }

    private static final String[] LIMB_NAMES = {"left arm", "right arm", "left leg", "right leg"};

    /** Called as the game notes an object it highlights. */
    public static void highlightRegistered(IsoObject object) {
        Outlines.highlighted(object);
    }

    /** Called as the game lets go of an object it highlighted, or that left the world. */
    public static void highlightUnregistered(IsoObject object) {
        Outlines.unhighlighted(object);
    }

    /**
     * Called as the game resets a plain object or tree to hand it out again for any square: as its world reuser thread,
     * a save or the chunk loader pools the things of a chunk, or as a square deletes one. Any of those threads.
     */
    public static void objectReset(IsoObject object) {
        WallRuns.forget(object);
        BlastHoles.reused(object);
        ShotPickets.reused(object);
    }

    /** Called as the game starts making a new zombie of an object it kept from one that left the world. */
    public static void zombieReused(IsoZombie zombie) {
        wounds.forget(zombie);
        Bleeding.reused(zombie);
        Pieces.reused(zombie);
        SnowCarried.reused(zombie);
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            if (view != null) {
                view.hitDirection.forget(zombie);
                view.characters.movers.reused(zombie);
            }
        }
    }

    /** Which of {@link Wounds}' limbs a part of the game's is on, or -1. */
    private static int limbOf(int part) {
        if (part == RagdollBodyPart.BODYPART_LEFT_UPPER_ARM.ordinal() || part == RagdollBodyPart.BODYPART_LEFT_LOWER_ARM.ordinal()) {
            return Wounds.LEFT_ARM;
        }
        if (part == RagdollBodyPart.BODYPART_RIGHT_UPPER_ARM.ordinal() || part == RagdollBodyPart.BODYPART_RIGHT_LOWER_ARM.ordinal()) {
            return Wounds.RIGHT_ARM;
        }
        if (part == RagdollBodyPart.BODYPART_LEFT_UPPER_LEG.ordinal() || part == RagdollBodyPart.BODYPART_LEFT_LOWER_LEG.ordinal()) {
            return Wounds.LEFT_LEG;
        }
        if (part == RagdollBodyPart.BODYPART_RIGHT_UPPER_LEG.ordinal() || part == RagdollBodyPart.BODYPART_RIGHT_LOWER_LEG.ordinal()) {
            return Wounds.RIGHT_LEG;
        }
        return -1;
    }

    /** Called in place of the game working out where a character's muzzle is and which way it points. */
    public static float muzzle(BallisticsController ballistics, Vector3 position, Vector3 direction) {
        float stock = ballistics.calculateMuzzlePosition(position, direction);
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            IsoPlayer player = view == null ? null : view.player();
            if (player != null && player.getBallisticsController() == ballistics) {
                view.controls.muzzle(ballistics, position, direction);
                break;
            }
        }
        return stock;
    }

    /** Called with the binding the game holds under a name: the keyboard is the first player's. */
    public static zombie.core.Core.KeyBinding binding(zombie.core.Core.KeyBinding stock, String name) {
        return View.first().controls.binding(stock, name);
    }

    /** The view of the player whose part of the screen is being drawn. The thread that draws. */
    private static View drawn() {
        return View.of(SpriteRenderer.instance.getRenderingPlayerIndex());
    }

    /**
     * Called with whether the game draws someone seated in a vehicle, which no vehicle of the
     * game's own asks for. A player of this machine in first person with a weapon raised out of
     * their seat is drawn, so that the picture has the weapon in their hand to hold before the eye,
     * and so is everyone who rides with the player whose view is being drawn: see Riders.
     */
    public static boolean showPassenger(boolean stock, IsoGameCharacter character) {
        if (stock || !(character instanceof IsoPlayer player)) {
            return stock;
        }
        View view = drawing();
        return view != null && (Riders.with(view, player) || Riders.self(view, player) || view.player() == player && view.firstPerson.active() && view.viewModel.held != null);
    }

    /**
     * Called with whether the window of a seated player's door is whole, as the game asks to
     * decide whether they may attack from the seat. A player of this machine who shoots through
     * the glass (Ride.shootsThroughGlass) is let fire, and the shot breaks it.
     */
    public static boolean seatGlassInTheWay(boolean stock, IsoPlayer player) {
        return stock && !Ride.shootsThroughGlass(player);
    }

    /**
     * Called with whether a driver aims, as the game asks to decide whether to take the
     * vehicle's controls from a driver raising a firearm. A player of this machine who drives
     * while aiming (Ride.drivesWhileAiming) keeps them.
     */
    public static boolean aimingLetsGoOfTheWheel(boolean aiming, IsoPlayer player) {
        return aiming && !Ride.drivesWhileAiming(player);
    }

    /**
     * Called with the ground a character's animation has moved it this frame, before the game
     * moves it. For a player of this machine walking, jogging or sprinting ahead in first person it
     * is the game's pace for that gait, and held in the aiming stance while moved sideways or
     * backwards (Controls.turnedOnly) it is raised to that pace: see Sidestep. Where players can
     * fight the stance keeps its own pace (Rules.facing).
     */
    public static Vector2 moved(Vector2 ground, IsoGameCharacter character) {
        if (!(character instanceof IsoPlayer player)) {
            return ground;
        }
        View view = View.of(player);
        float multiplier = GameTime.getInstance().getMultiplier();
        if (view == null || multiplier <= 0f) {
            return ground;
        }
        float moved = (float) Math.hypot(ground.x, ground.y);
        if (view.controls.turnedOnly() && player.isAiming()) {
            if (!view.controls.pacedAhead()) {
                return ground;
            }
            float along = moved > 0f ? view.firstPerson.alongTheKeys(ground.x / moved, ground.y / moved) : 1f;
            float raised = view.sidestep.raised(moved, multiplier, view.firstPerson.keysAhead(), along, view.controls.stanceGait(), System.nanoTime());
            return ground.set(ground.x * raised, ground.y * raised);
        }
        if (moved > 0f && view.firstPerson.walkingAhead() && !player.isAiming() && player.getVehicle() == null && !player.isDraggingCorpse()) {
            int gait = player.isSprinting() ? Sidestep.SPRINTING : player.isRunning() ? Sidestep.JOGGING
                    : player.isSneaking() ? Sidestep.CREEPING : Sidestep.WALKING;
            view.sidestep.walkedAhead(moved, multiplier, gait, System.nanoTime());
        }
        return ground;
    }

    /**
     * Called with whether a player is jogging, where the game takes endurance for it. A jog held
     * in the aiming stance to face the view (Controls.turnedOnly) is a walk to the game, and
     * costs what the jog it stands in for does.
     */
    public static boolean tiresJogging(boolean running, IsoPlayer player) {
        return running || inStanceAt(player, Sidestep.JOGGING);
    }

    /** Called with whether a player is sprinting, where the game takes endurance for it: as tiresJogging, for a sprint. */
    public static boolean tiresSprinting(boolean sprinting, IsoPlayer player) {
        return sprinting || inStanceAt(player, Sidestep.SPRINTING);
    }

    private static boolean inStanceAt(IsoPlayer player, int gait) {
        View view = View.of(player);
        return view != null && view.controls.turnedOnly() && player.isAiming() && view.controls.stanceGait() == gait;
    }

    /** Called as the game has drawn a person or a vehicle into a player's part of the screen. */
    public static void drawn(ModelSlotRenderData slot) {
        View view = drawn();
        if (view != null) {
            view.characters.drawn(slot);
        }
    }

    /** Whether the game's own draw of each part of each person is left out, the picture covering the player's part of the screen it would go to. */
    public static boolean gamesOwnDrawIsCovered() {
        View view = drawn();
        return view != null && view.characters.gamesOwnDrawIsCovered();
    }

    /** In place of UI3DModel.render's update of the model it shows, which poses it: see CustomiseCharacter. */
    public static void previewPosed(AnimatedModel model) {
        CustomiseCharacter.update(model);
    }

    /** In place of AnimatedModel.DrawCharSingular's draw of a part's mesh: see CustomiseCharacter. */
    public static void previewMeshDrawn(ModelMesh mesh, Shader shader, AnimatedModel model, AnimatedModel.AnimatedModelInstanceRenderData part) {
        CustomiseCharacter.draw(mesh, shader, model, part);
    }

    /** In place of the game's draw of one part of a model, once it has taken the part's skin from the model: GameMouths draws it, a talking person's mouth open. */
    public static void partDrawn(Model model, ModelSlotRenderData slot, ModelInstanceRenderData part) {
        View view = drawn();
        if (view != null) {
            view.characters.wear(part);
        }
        GameMouths.draw(model, slot, part);
    }

    /** Called with the game's answer to whether the square a thing that moves stands on is drawn, which its cutaway says no to above the player's level. */
    public static boolean aboveTheCut(boolean byTheGame, IsoMovingObject moving) {
        View view = drawing();
        return byTheGame || view != null && view.farModels.aboveTheCut(moving);
    }

    /** In place of the game's asking whether a thing that moves is on the screen of the player it is drawing. */
    public static boolean onScreen(IsoMovingObject moving) {
        View view = drawing();
        return view == null ? moving.isOnScreen() : view.farModels.onScreen(moving);
    }

    /** The same for a player, whom the game draws apart from everything else that moves. */
    public static boolean playerOnScreen(IsoPlayer player) {
        View view = drawing();
        return view == null ? player.isOnScreen() : view.farModels.playerOnScreen(player);
    }

    /** After the game's IsoPlayer.updateLOS for a player of this machine: see LiveSight. */
    public static void lineOfSightDone(IsoPlayer player) {
        LiveSight.afterLineOfSight(player);
    }

    /** IsoGameCharacter.TestIfSeen's read of whether a player of this machine could see a character's square: see LiveSight. */
    public static boolean couldSee(boolean marked, IsoGameCharacter character, int index, IsoPlayer player) {
        return LiveSight.couldSee(marked, character, index, player);
    }

    /** The same test's read of whether the player sees the square: see LiveSight. */
    public static boolean canSee(boolean marked, IsoGameCharacter character) {
        return LiveSight.canSee(marked, character);
    }

    /** The cone of sight the game has worked out for a character, as LightingJNI.calculateVisionCone returns it: see LiveSight. */
    public static float visionCone(float cone, IsoGameCharacter character) {
        return LiveSight.coneWorkedOut(cone, character);
    }

    /** In place of the game's asking, as it draws another player on a server, whether the viewer sees them: see FarModels.playerDrawnWhole. */
    public static boolean seesPlayer(IsoPlayer viewer, IsoPlayer other) {
        View view = drawing();
        return view != null && view.farModels.playerDrawnWhole(other) || viewer.checkCanSeeClient(other);
    }

    /** Whether a vehicle knocked down the thing it met, so the game's own handling of the meeting is passed over. */
    public static boolean knockedDown(IsoObject thing, IsoObject by) {
        return by instanceof BaseVehicle vehicle && (CarSmash.struck(thing, vehicle) || CarSmash.brushedThrough(thing));
    }

    /** Called with what a thing a vehicle touches slows it by, where BaseVehicle.breakingObjects takes the most of them. */
    public static float slowFactor(float slows) {
        return Knockdown.slowFactor(Rules.vehiclesStock(), slows);
    }

    /** Asked as BaseVehicle.applyImpulseFromHitPlant begins: true where the plant gives way and the push is passed over. */
    public static boolean plantGivesWay() {
        return Knockdown.plantPushPassedOver(Rules.vehiclesStock(), CarSmash.slowing);
    }

    /** Called with what the game's off-road check reads where CarController.update sets the engine's force. */
    public static boolean offRoadEngine(boolean offRoad) {
        return Knockdown.engineHeldOffRoad(Rules.vehiclesStock(), offRoad);
    }

    /** Called as the game begins each update of a vehicle: see CarPhysics. */
    public static void vehicleUpdate(BaseVehicle vehicle) {
        CarPhysics.update(vehicle);
    }

    /** Called before each physics step for each vehicle: see CarPhysics.step. */
    public static void vehicleStepped(BaseVehicle vehicle) {
        CarPhysics.step(vehicle);
    }

    /** In place of CarController.update handing a vehicle's engine, brakes and steering to the physics. */
    public static void controlVehicle(int id, float engine, float brake, float steering) {
        CarPhysics.control(id, engine, brake, steering);
    }

    /** Knocks down what a vehicle is about to meet. */
    public static void meeting(BaseVehicle vehicle) {
        CarSmash.sweep(vehicle);
    }

    /** Called with what the game goes by as it draws a vehicle for a player. */
    public static boolean seen(boolean byTheGame, BaseVehicle vehicle) {
        View view = drawing();
        return view == null ? byTheGame : view.farModels.seen(byTheGame, vehicle);
    }

    /** In place of the game's asking how far a character shows to a player, as it chooses whether to pose it this tick. */
    public static float animationAlpha(IsoGameCharacter character, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? character.getAlpha(playerIndex) : view.farModels.animationAlpha(character, playerIndex);
    }

    /** In place of the game's asking where on a player's screen a zombie is, across. */
    public static int screenAcross(IsoZombie zombie, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? zombie.getScreenProperX(playerIndex) : view.farModels.screenAcross(zombie, playerIndex);
    }

    /** The same, down. */
    public static int screenDown(IsoZombie zombie, int playerIndex) {
        View view = View.of(playerIndex);
        return view == null ? zombie.getScreenProperY(playerIndex) : view.farModels.screenDown(zombie, playerIndex);
    }

    /** Called as the game ends its choice of which animals have a model. */
    public static void animalsCulled() {
        for (int playerIndex = 0; playerIndex < IsoPlayer.numPlayers; playerIndex++) {
            View view = View.of(playerIndex);
            if (view != null) {
                view.farModels.keepAnimalModels();
            }
        }
    }

    /**
     * In place of the game's own call where it sets a player's listener. The game numbers its
     * listeners by the players there are: with the first player gone, the second's is listener 0.
     */
    public static void listener(int listener, float x, float y, float z, float goingX, float goingY, float goingZ,
            float forwardX, float forwardY, float forwardZ, float upX, float upY, float upZ) {
        View view = null;
        for (int i = 0, there = 0; i < IsoPlayer.players.length && view == null; i++) {
            if (IsoPlayer.players[i] != null && there++ == listener) {
                view = View.of(i);
            }
        }
        if (view == null) {
            javafmod.FMOD_Studio_Listener3D(listener, x, y, z, goingX, goingY, goingZ, forwardX, forwardY, forwardZ, upX, upY, upZ);
        } else {
            view.hearing.listener(listener, x, y, z, goingX, goingY, goingZ, forwardX, forwardY, forwardZ, upX, upY, upZ);
        }
    }

    /**
     * Called with how far out the game takes its camera to be, as it hands that to its sounds.
     * It is one number for all that is heard, and the game takes it from its first player
     * alive, as this does.
     */
    public static float zoomedOut(float games) {
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            IsoPlayer player = view == null ? null : view.player();
            if (player != null && !player.isDead()) {
                return view.hearing.zoomedOut(games);
            }
        }
        return games;
    }

    /** Called as a sound emitter of the game's starts one of its events. */
    public static void eventStarted(FMODSoundEmitter emitter, long event) {
        SoundMix.started(emitter, event);
    }

    /** Called as the game has FMOD call it back on an event instance's events. */
    public static void gameCallsBack(long event) {
        SoundMix.gameCallsBack(event);
    }

    /**
     * Called with how hidden the game takes a sound to be from its players, 1 for any square
     * outside what the game's own view of a player could see, as it hands that to the sound.
     * From the eye that is not hidden at all: what is behind the head is not muffled, and the
     * walls are put in by SoundMix. Where SoundMix puts nothing on the emitter's sounds, the game's
     * own stands.
     */
    public static float occluded(float games, FMODSoundEmitter emitter) {
        if (!SoundMix.wallsIn(emitter)) {
            return games;
        }
        float in = 0f;
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            if (view != null && view.hearing.hearsRound()) {
                in = Math.max(in, view.hearing.share());
            }
        }
        return games * (1f - in);
    }

    /** Called where the game reads the look direction a torch shines along, with the player who carries it. */
    public static Vector2 lightDirection(Vector2 look, IsoPlayer carrier) {
        View view = View.of(carrier);
        return view == null ? look : view.headFollowLight.direction(view.firstPerson.sightVector(look));
    }

    /**
     * At the start of ThunderStorm.enqueueThunderEvent: the game has a strike at square (x, y), or
     * thunder with none, alone and from a server alike. Lit is false for a strike the player has
     * asked the game not to show lightning for.
     */
    public static void thunder(int x, int y, boolean strike, boolean lit, boolean rumble) {
        boolean hidden = !strike && rumble && !zombie.core.Core.getInstance().getOptionDisableLightningDuringStorms();
        Lightning.struck(x, y, strike && lit, hidden, System.nanoTime());
    }

    /** Before ThunderStorm.enqueueThunderEvent returns, once it has started its own flash for each player near enough. */
    public static void thunderTold(ThunderStorm storm) {
        Lightning.leaveTheGamesFlash(storm);
    }

    /** As Project Viewpoint's Main.main starts: see Tracking.viewpointStarted and ViewpointView. */
    public static void viewpointStarted(Class<?> main) {
        Tracking.viewpointStarted();
        ViewpointView.found(main);
    }

    /** Before Project Viewpoint's ThirdPerson.capture returns, once it has filled the frame's camera shot: see ViewpointCamera. */
    public static void viewpointShot(Object frame, IsoGameCharacter character) {
        ViewpointCamera.addHead(frame, character);
    }

    /** Before Project Viewpoint's Camera.eye returns the eye it draws from at the character's eye: see ViewpointCamera. */
    public static void viewpointEye(float[] eye) {
        ViewpointCamera.leanTheEye(eye);
    }

    /** Before ShaderUnit.loadShaderFile returns: the source of one of the game's shaders as it was read from fileName. See VehicleLamps and GameMouths. */
    public static String shaderSource(String code, String fileName) {
        String lamps = Part.FIRST_PERSON.atStart() ? VehicleLamps.source(code, fileName) : code;
        // Whether or not TalkingMouths is on: the game reads its shaders as it starts, and the player can turn it on later.
        return GameMouths.source(lamps, fileName);
    }

    /** In place of the game's starting of a muzzle flash, which it does at the one place a firearm's shot is taken. */
    public static void muzzleFlash(EffectsManager effects, IsoGameCharacter shooter, int light) {
        Stack<IsoLightSource> lamps = IsoWorld.instance.currentCell.getLamppostPositions();
        int before = lamps.size();
        effects.startMuzzleFlash(shooter, light);
        View view = shooter instanceof IsoPlayer player ? View.of(player) : null;
        if (view != null) {
            if (lamps.size() > before) {
                view.torchLess.shot(lamps.peek());
            }
            view.viewModel.shot();
        }
    }

    /** Called as the game starts drawing a shot's tracer to where the shot ended: see ImpactFinder. */
    public static void tracer(IsoGameCharacter shooter, float range, float x, float y, float z, IsoGridSquare stopped) {
        if (shooter != null) {
            ImpactFinder.ended(shooter, range, x, y, z, stopped, true);
        }
    }

    /** Called as the game starts drawing a shot's tracer along the aim to the weapon's range. */
    public static void tracerToRange(IsoGameCharacter shooter, float range) {
        if (shooter != null) {
            ImpactFinder.ended(shooter, range, 0f, 0f, 0f, null, false);
        }
    }

    /** Called from AnimationPlayer.updateAnimation_StandardAnimation once the bones are posed and the spine is twisted. */
    public static void pose(AnimationPlayer animation) {
        CustomiseCharacter.pose(animation);
        HitFlinch.pose(animation);
        WoundPose.pose(animation, wounds);
        if (!Riders.riding(animation)) {
            poseHead(animation);
        }
    }

    /**
     * Called from AnimationPlayer.updateAnimation_StandardAnimation once the bones the game hangs on another
     * parent are posed. The game poses those, a person's collarbones among them, from its own animation over
     * whatever they were given before, so a rider is sat down here, and their head turned after.
     */
    public static void reparented(AnimationPlayer animation) {
        if (Riders.pose(animation)) {
            poseHead(animation);
        }
    }

    private static void poseHead(AnimationPlayer animation) {
        SharedHeads.pose(animation);
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            if (view != null) {
                view.modelHead.pose(animation);
            }
        }
    }

    /** Called from AnimationPlayer.updateAnimation_StandardAnimation once the matrices the model is drawn with are made. */
    public static void posed(AnimationPlayer animation) {
        // Put back in the opposite order to turning: what HitFlinch keeps is the game's own pose.
        SharedHeads.posed(animation);
        WoundPose.posed(animation);
        HitFlinch.posed(animation);
        CustomiseCharacter.posed(animation);
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            if (view != null) {
                view.modelHead.posed(animation);
            }
        }
        // Last: it puts back every bone, the head the others turned with them.
        Riders.posed(animation);
    }

    /**
     * Called from AnimationPlayer once the matrices of the bones in the model are made and the
     * ones the model is drawn with are marked to be made again from them, whether the bones were
     * posed by the character's own animations or copied from a skeleton shared by many.
     */
    public static void skinned(AnimationPlayer animation) {
        Stumps.cut(animation, wounds);
    }

    /** Called where the game has worked out where on the screen of the player it is drawing to write over a person. */
    public static void place(IsoGameCharacter character, Vector2 at) {
        View view = drawing();
        if (view != null) {
            view.nameTags.place(character, at);
        }
    }

    /** In place of the game's writing of a person's name. */
    public static void writeName(TextDrawObject name, double x, double y, boolean outlined) {
        View view = drawing();
        if (view == null) {
            name.AddBatchedDraw(x, y, outlined);
        } else {
            view.nameTags.writeName(name, x, y, outlined);
        }
    }

    /**
     * In place of the game's writing of what a person has said. The viewer's own, in first person,
     * is left out under NameTagsAtHeads, and a radio they carry is written by SetCaptions under
     * CaptionsOverSets, whichever of the two is on: see Agent.speechPatches.
     */
    public static void writeSpeech(ChatElement speech, int playerIndex, int x, int y, boolean ignoreRadioLines, IsoGameCharacter speaker) {
        View view = View.of(playerIndex);
        if (view == null || speaker != view.player() || !view.firstPerson.coversTheGamesView()) {
            speech.renderBatched(playerIndex, x, y, ignoreRadioLines);
            return;
        }
        boolean carried = !ignoreRadioLines && Part.CAPTIONS_OVER_SETS.running();
        if (carried) {
            try {
                view.setCaptions.writeCarriedRadio(speech, playerIndex);
            } catch (RuntimeException | LinkageError thrown) {
                if (!setCaptionsOff(thrown)) {
                    throw thrown;
                }
                // This frame's speech is written as with CaptionsOverSets off: by the game, the radio's lines with it, or not at all under NameTagsAtHeads.
                carried = false;
            }
        }
        if (!Part.NAME_TAGS_AT_HEADS.running()) {
            speech.renderBatched(playerIndex, x, y, ignoreRadioLines || carried);
        }
    }

    /** In place of the game's writing of what a television or a radio is playing. */
    public static void writeOverSet(ChatElement lines, int playerIndex, int x, int y, IsoWaveSignal set) {
        View view = View.of(playerIndex);
        if (view == null || !Part.CAPTIONS_OVER_SETS.on()) {
            lines.renderBatched(playerIndex, x, y);
            return;
        }
        try {
            view.setCaptions.writeOverSet(lines, playerIndex, x, y, set);
        } catch (RuntimeException | LinkageError thrown) {
            if (!setCaptionsOff(thrown)) {
                throw thrown;
            }
            lines.renderBatched(playerIndex, x, y);
        }
    }

    /** In place of the game's writing of what a car radio is playing. */
    public static void writeOverCar(ChatElement lines, int playerIndex, int x, int y, BaseVehicle car) {
        View view = View.of(playerIndex);
        if (view == null || !Part.CAPTIONS_OVER_SETS.on()) {
            lines.renderBatched(playerIndex, x, y);
            return;
        }
        try {
            view.setCaptions.writeOverCar(lines, playerIndex, x, y, car);
        } catch (RuntimeException | LinkageError thrown) {
            if (!setCaptionsOff(thrown)) {
                throw thrown;
            }
            lines.renderBatched(playerIndex, x, y);
        }
    }

    /**
     * Whether a fault in writing a set's lines has switched CaptionsOverSets off until the game
     * restarts (Faults), and the game is to write them as it does without the mod. False for a
     * fault that is not SetCaptions', which is thrown on.
     */
    private static boolean setCaptionsOff(Throwable thrown) {
        String off = Faults.switchOff(thrown);
        if (off != null) {
            Log.error(off + " is off until the game restarts: it threw as it wrote what a set is playing, and the game writes it as it does without the mod", thrown);
        }
        return off != null;
    }

    /** In place of the game's asking what its own view has under the pointer, to find whose name to write. */
    public static IsoObjectPicker.ClickObject underPointer(IsoObjectPicker picker, int x, int y) {
        View view = drawing();
        return view == null ? picker.ContextPick(x, y) : view.nameTags.underPointer(picker, x, y);
    }
}
