package com.cameraunlock.zomboid;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaCallFrame;
import zombie.Lua.LuaManager;
import java.util.Set;
import java.util.Stack;
import zombie.characters.CharacterTimedActions.BaseAction;
import zombie.characters.CharacterTimedActions.LuaTimedActionNew;
import zombie.characters.IsoPlayer;
import zombie.core.Core;
import zombie.core.SpriteRenderer;
import zombie.core.textures.Texture;
import zombie.core.textures.TextureDraw;
import zombie.ui.UIElement;
import zombie.ui.UIManager;
import zombie.vehicles.BaseVehicle;

/**
 * The world map held up in both hands in first person. A press of the map key lifts it into the
 * hands at once, standing, walking or running, in place of the game's reading of it, a timed
 * action that walking stops, and its panel over the whole screen: the game's own map of the
 * place round the player, drawn by its own renderer with the player's own marks on it and a
 * pointer where they are, onto a sheet before the eye. The next press puts it down. Holding the
 * map key, or anything else that opens the game's map (its side bar, its map menu, a pad), reads
 * it as the game does, for the game's panel, where it is panned, zoomed and marked. Each press of
 * the key is taken on its way down, once. Where the game would not let the map be read for the
 * dark, it is not lifted either.
 * What puts it down is MapHold's, looked at after each frame's world is drawn whatever the view
 * (settle).
 *
 * Each player's map is drawn into a picture of its own, of the sheet's shape, among the game's
 * own UI drawing, by a UI element in the lower left corner of the screen, which the picture
 * covers. The element is the print, inside the paper's margin (TimedActs.SHEET_MARGIN), and is
 * laid round the player when the map is lifted and again at each refold, not every frame: the
 * player's place on it is handed to the sheet's pointer. The renderer
 * sets its viewport from the screen's size. The sheet shows the picture on the next frame. The
 * game leaves its UI drawing out of the frames past its UI frame rate and while its Lua debugger
 * is up, and the picture is drawn again only on the frames it draws it.
 *
 * On a server where players can fight, the game's own panel is shown as it is: a map that
 * leaves the hands and the view free while it is read is more than the game gives anyone.
 */
final class HeldMap {
    private HeldMap() {}

    /** What holding the map up is called where an animation's name would be. */
    static final String HELD = "the map held up";
    /** The most pixels across the map's picture has. It is as tall as the sheet is for its width. */
    static final int MOST_SIDE = 1024;

    private static final int GL_TEXTURE_2D = 0x0DE1, GL_RGBA = 0x1908, GL_RGBA8 = 0x8058, GL_UNSIGNED_BYTE = 0x1401;
    private static final int GL_TEXTURE_MIN_FILTER = 0x2801, GL_TEXTURE_MAG_FILTER = 0x2800, GL_LINEAR = 0x2601, GL_LINEAR_MIPMAP_LINEAR = 0x2703;
    private static final int GL_TEXTURE_WRAP_S = 0x2802, GL_TEXTURE_WRAP_T = 0x2803, GL_CLAMP_TO_EDGE = 0x812F;
    private static final int GL_FRAMEBUFFER = 0x8D40, GL_DRAW_FRAMEBUFFER = 0x8CA9, GL_READ_FRAMEBUFFER = 0x8CA8;
    private static final int GL_COLOR_ATTACHMENT0 = 0x8CE0, GL_FRAMEBUFFER_COMPLETE = 0x8CD5;
    private static final int GL_DRAW_FRAMEBUFFER_BINDING = 0x8CA6, GL_READ_FRAMEBUFFER_BINDING = 0x8CAA;
    private static final int GL_SCISSOR_TEST = 0x0C11, GL_COLOR_BUFFER_BIT = 0x4000, GL_VIEWPORT_BIT = 0x0800, GL_SCISSOR_BIT = 0x00080000;

    /**
     * The Lua that holds the map: the map key made to lift and lower it with a tap and to open the
     * game's panel when held, everything else that opens the game's map made to put it down first,
     * and a map of the game's own kind,
     * with the same data, style and paper as its panel, made for each player the first time it is
     * drawn. Handed the mod's functions, it answers the one that places a player's map and hands
     * back the map's Java element, the player's place on it in its pixels across and down, and how
     * many tiles its width covers.
     */
    private static final String LUA = """
            local Mod, HOLD_MS = ...
            local maps, key = {}, {}
            local toggle = ISWorldMap.ToggleWorldMap
            local down, keep, up = ISWorldMap.onKeyStartPressed, ISWorldMap.onKeyKeepPressed, ISWorldMap.onKeyReleased

            ISWorldMap.ToggleWorldMap = function(playerNum)
                Mod.lower(playerNum, "the game's map was opened")
                toggle(playerNum)
            end

            local function isMapKey(k)
                return getCore():isKey(KeybindId.MAP, k)
            end

            -- The game's own rule for reading its map in the dark, as ISWorldMap.ToggleWorldMap reads it.
            local function tooDark(player)
                if not ISWorldMap.NeedsLight() or getCore():getDebug() or isAdmin() then return false end
                local vehicle = player:getVehicle()
                if vehicle and (vehicle:hasLiveBattery() or vehicle:getBatteryCharge() > 0 or player:getTorchStrength() > 0) then return false end
                return player:tooDarkToRead()
            end

            -- Lifted at once, with no timed action of reading it: walking stops a timed action, and the map is held walking.
            local function lift(playerNum)
                local player = getSpecificPlayer(playerNum)
                if ISPostDeathUI and ISPostDeathUI.instance and #ISPostDeathUI.instance > 0 then
                    Mod.press(playerNum, "a player is dead on the split screen, and the game shows no map then")
                    return
                end
                if tooDark(player) then
                    HaloTextHelper.addBadText(player, getText("ContextMenu_TooDark"))
                    Mod.press(playerNum, "too dark to read the map, as the game has it")
                    return
                end
                -- A walk under way is kept: the map is held walking. Anything else is let go, as the game does reading its map.
                if Mod.busy(playerNum) then
                    ISTimedActionQueue.clear(player)
                end
                player:playSoundLocal("MapOpen")
                Mod.hold(playerNum)
            end

            Events.OnKeyStartPressed.Remove(down)
            Events.OnKeyKeepPressed.Remove(keep)
            Events.OnKeyPressed.Remove(up)

            -- Named, not passed as anonymous functions: the game's reroute tells registered functions apart by
            -- file and name, and anonymous ones are all named after the Add they were passed to.
            local function heldMapKeyDown(k)
                if not isMapKey(k) then return end
                local usable, open = ISWorldMap.checkKey(k), ISWorldMap_instance and ISWorldMap_instance:isVisible()
                key.mine = usable and not open and (Mod.held(0) or Mod.wanted(0))
                if not key.mine then
                    if usable then Mod.passed(0, open == true) end
                    return down(k)
                end
                key.at, key.held, key.opened = getTimestampMs(), 0, false
                if Mod.held(0) then
                    Mod.lower(0, "the map key was tapped")
                else
                    Mod.press(0, "the map comes up")
                    lift(0)
                end
            end
            Events.OnKeyStartPressed.Add(heldMapKeyDown)

            local function heldMapKeyKept(k)
                if not isMapKey(k) then return end
                if not key.mine then return keep(k) end
                -- A frame is counted for at most a tenth of a second: the first lift makes the map's picture, which can
                -- hold one frame past HOLD_MS, and a tap across it is still a tap.
                local now = getTimestampMs()
                key.held, key.at = key.held + math.min(now - key.at, 100), now
                if not key.opened and key.held >= HOLD_MS then
                    key.opened = true
                    Mod.press(0, "held, for the game's map over the screen")
                    Mod.lower(0, "the map key was held for the game's map")
                    toggle(0)
                end
            end
            Events.OnKeyKeepPressed.Add(heldMapKeyKept)

            local function heldMapKeyUp(k)
                if not isMapKey(k) then return end
                if not key.mine then return up(k) end
                key.mine = false
            end
            Events.OnKeyPressed.Add(heldMapKeyUp)

            local function make(side, tall)
                local map = ISUIElement:new(0, 0, side, tall)
                map.javaObject = UIWorldMap.new(map)
                map.mapAPI = map.javaObject:getAPIv3()
                map.mapAPI:setMapItem(MapItem.getSingleton())
                map.javaObject:setWidth(side)
                map.javaObject:setHeight(tall)
                ISWorldMap.initDataAndStyle(map)
                map.mapAPI:setBoolean("HideUnvisited", map.hideUnvisitedAreas)
                map.mapAPI:setBoolean("Isometric", false)
                map.mapAPI:setBoolean("Players", false)
                map.mapAPI:setBoolean("Symbols", true)
                map.side, map.tall = side, tall
                return map
            end

            -- The print stays where it was laid on the paper: the player's place is found on it, and it is
            -- laid again round them only when asked (refold), as a map is refolded to the next panel.
            return function(playerNum, side, tall, zoom, x, y, refold)
                local map = maps[playerNum]
                if map == nil or map.side ~= side or map.tall ~= tall then
                    map = make(side, tall)
                    maps[playerNum] = map
                end
                map.javaObject:setX(x)
                map.javaObject:setY(y)
                local player = getSpecificPlayer(playerNum)
                local at = player:getVehicle() or player
                if refold or map.laidX == nil then
                    map.laidX, map.laidY = at:getX(), at:getY()
                end
                map.mapAPI:centerOn(map.laidX, map.laidY)
                map.mapAPI:setZoom(zoom)
                local across = map.mapAPI:uiToWorldX(side, 0) - map.mapAPI:uiToWorldX(0, 0)
                return map.javaObject, map.mapAPI:worldToUIX(at:getX(), at:getY()), map.mapAPI:worldToUIY(at:getX(), at:getY()), across
            end
            """;

    /** How long the map key is held down for the game's map over the screen in place of the held one: under the game's own 500 ms for its map menu. */
    static final double HOLD_MS = 400;

    /** How far in the held map is drawn, as the game counts its map's zoom: a few streets round the player. */
    static final double ZOOM = 17.5;

    private static final boolean[] held = new boolean[View.COUNT], made = new boolean[View.COUNT];
    /** Main thread: whether each player's print is laid round them on its next drawing, when a refold began (nought for none) and whether it has been laid. */
    private static final boolean[] laidAgain = new boolean[View.COUNT], refoldLaid = new boolean[View.COUNT];
    private static final long[] refoldFrom = new long[View.COUNT];
    /** The vehicle seat each player lifted the map in (seatOf). */
    private static final int[] seats = new int[View.COUNT];
    /** When each player last lifted the map, in System.nanoTime, and whether a map not drawn since has been told of. Main thread. */
    private static final long[] liftedAt = new long[View.COUNT];
    private static final boolean[] toldUnshown = new boolean[View.COUNT];
    /** Why each player's held map has not been drawn in the hands since it was lifted, or null once it has. Written by the render thread. */
    private static final AtomicReferenceArray<String> unshown = new AtomicReferenceArray<>(View.COUNT);
    private static final String NOT_DRAWN = "the viewer's hands were not drawn at all";
    private static final Double[] PLAYER_NUMBERS = new Double[View.COUNT];
    private static final Double ZOOM_ASKED = ZOOM;
    /** The side and the height of the corner the maps are placed in, as they were last asked for, and as the Lua is handed them. */
    private static int placedSide, placedHeight;
    private static Double sideAsked, tallAsked, leftAsked, cornerAsked;
    /** Where on the picture the print is drawn, pixels: its left and top margins, its width and height. */
    private static int printLeft, printTop, printWide, printTall;
    private static Object place;
    /** Set as the game loads its Lua: the mod's goes into it on the next frame, among the game's UI drawing. */
    private static boolean pending;

    private static final JavaFunction WANTED = (frame, arguments) -> frame.push(MapHold.wanted(holding(player(frame), false))),
            HOLD = (frame, arguments) -> {
                int player = player(frame);
                seats[player] = seatOf(IsoPlayer.players[player]);
                liftedAt[player] = System.nanoTime();
                laidAgain[player] = true;
                refoldFrom[player] = 0L;
                toldUnshown[player] = false;
                unshown.set(player, NOT_DRAWN);
                held[player] = true;
                Log.info("player " + (player + 1) + " holds the map up in their hands: a tap of the map key puts it down, holding it opens the game's map");
                return 0;
            },
            IS_HELD = (frame, arguments) -> frame.push(held[player(frame)]),
            BUSY = (frame, arguments) -> {
                IsoPlayer player = IsoPlayer.players[player(frame)];
                return frame.push(player != null && actionTaken(player) != null);
            },
            PRESS = (frame, arguments) -> {
                Log.info("player " + (player(frame) + 1) + "'s map key: " + frame.get(1));
                return 0;
            },
            PASSED = (frame, arguments) -> {
                int player = player(frame);
                Log.info("player " + (player + 1) + "'s map key is the game's: "
                        + (Boolean.TRUE.equals(frame.get(1)) ? "its map is open over the screen" : MapHold.down(holding(player, false))));
                return 0;
            },
            LOWER = (frame, arguments) -> {
                lower(player(frame), (String) frame.get(1));
                return 0;
            };

    private static int player(LuaCallFrame frame) {
        return (int) (double) (Double) frame.get(0);
    }

    /** What of MapHold's holds of a player now. With `held`, the map is up already, and any action under way is something else. */
    private static int holding(int index, boolean held) {
        IsoPlayer player = IsoPlayer.players[index];
        View view = View.of(index);
        if (player == null || view == null) {
            return MapHold.GONE;
        }
        int holding = 0;
        if (!Part.FIRST_PERSON.running() || !Part.HELD_MAP.running()) {
            holding |= MapHold.OFF;
        }
        if (refused) {
            holding |= MapHold.NO_PICTURE;
        }
        // Behind the character the sheet would be held where no own arms are drawn.
        if (!view.firstPerson.active() || view.firstPerson.inThirdPerson()) {
            holding |= MapHold.NOT_FIRST_PERSON;
        }
        if (!Own.arms() || !CharacterDraw.cutsSeen()) {
            holding |= MapHold.NO_OWN_ARMS;
        }
        if (view.firstPerson.ledByBody()) {
            holding |= MapHold.BODY_LEADS;
        }
        if (player.isDead()) {
            holding |= MapHold.DEAD;
        }
        if (HeldMap.held[index] && seatOf(player) != seats[index]) {
            holding |= MapHold.SEAT_CHANGED;
        }
        if (Online.contested()) {
            holding |= MapHold.PLAYERS_CAN_FIGHT;
        }
        if (view.controls.playerAims(player)) {
            holding |= MapHold.AIMING;
        }
        if (GameAttack.attacking(player)) {
            holding |= MapHold.ATTACKING;
        }
        if (held && (doing = actionTaken(player)) != null) {
            holding |= MapHold.DOING_SOMETHING_ELSE;
        }
        return holding;
    }

    /** The vehicle and the seat in it a player sits in, as one number, or -1 on foot. */
    private static int seatOf(IsoPlayer player) {
        BaseVehicle vehicle = player.getVehicle();
        return vehicle == null ? -1 : vehicle.getId() * 64 + vehicle.getSeat(player);
    }

    /** The action under way that last put a map down, for its line in the log. */
    private static String doing;

    /** Timed actions that leave the map up: a walk to somewhere, and a door opened or shut, which the game plays no animation of. */
    private static final Set<String> WALKS = Set.of("ISWalkToTimedAction", "ISPathFindAction", "ISOpenCloseDoor");

    /** The name of the timed action the player has under way that puts a held map down, or null for none. */
    private static String actionTaken(IsoPlayer player) {
        Stack<BaseAction> actions = player.getCharacterActions();
        if (actions.isEmpty()) {
            return null;
        }
        BaseAction action = actions.get(0);
        if (action.pathfinding) {
            return null;
        }
        if (action instanceof LuaTimedActionNew lua) {
            String type = lua.getMetaType();
            return WALKS.contains(type) ? null : type;
        }
        return action.getClass().getSimpleName();
    }

    /**
     * Puts a player's map down if it is up, for a press that is for nothing else then: Esc or a
     * middle click. Main thread.
     *
     * @return whether a map was up
     */
    static boolean putDown(int player, String why) {
        if (!held[player]) {
            return false;
        }
        lower(player, why);
        return true;
    }

    /** As the game loads its Lua: nobody holds a map, and the mod's Lua goes into the game's on the next frame among its UI drawing. */
    static void luaLoaded() {
        Arrays.fill(held, false);
        pending = true;
    }

    /**
     * Puts the game's reading of its map in the hands, in the game's Lua as it was last loaded. A
     * failure is said, and leaves the map key as the game has it.
     */
    private static void register() {
        if (!(LuaManager.env.rawget("ISWorldMap") instanceof KahluaTable map)) {
            place = null;
            Log.info("the map is not held up in first person: the game's Lua has no ISWorldMap");
            return;
        }
        if (map.rawget("heldInHands") != null) {
            return;
        }
        map.rawset("heldInHands", true);
        KahluaTable mod = LuaManager.platform.newTable();
        mod.rawset("wanted", WANTED);
        mod.rawset("hold", HOLD);
        mod.rawset("held", IS_HELD);
        mod.rawset("busy", BUSY);
        mod.rawset("press", PRESS);
        mod.rawset("passed", PASSED);
        mod.rawset("lower", LOWER);
        Object chunk;
        try {
            chunk = ModLua.compile(LUA, "the mod's held map");
        } catch (IOException refused) {
            Log.error("the map is not held up in first person: the game's Lua would not compile the mod's", refused);
            return;
        }
        Object[] ran = LuaManager.caller.pcall(UIManager.getDefaultThread(), chunk, mod, HOLD_MS);
        if (!Boolean.TRUE.equals(ran[0]) || ran.length < 2 || ran[1] == null) {
            Log.error("the map is not held up in first person: the mod's Lua failed in the game's: " + Arrays.toString(ran));
            return;
        }
        place = ran[1];
        Log.info("the world map read in first person is held up in the hands");
    }

    /** Whether a player holds the map up. */
    static boolean held(int player) {
        return held[player];
    }

    /**
     * Render thread: a player's held map is drawn in the hands this frame.
     *
     * @param leaned how far ahead of the eye the head's lean put the map's middle, before it was kept ahead, as the hands' places are measured
     * @param held   how far ahead of the eye it is held with no lean
     */
    static void shown(int player, float leaned, float held) {
        if (unshown.getAndSet(player, null) != null) {
            Log.info(String.format("player %d's held map is drawn in their hands: the head's lean put its middle %.2f ahead of the eye, of %.2f with no lean",
                    player + 1, leaned, held));
        }
    }

    /** Render thread: a player's held map could not be drawn in the hands this frame, for this reason. */
    static void unshown(int player, String why) {
        if (unshown.get(player) != null) {
            unshown.set(player, why);
        }
    }

    private static void lower(int player, String why) {
        if (held[player]) {
            held[player] = false;
            Log.info("player " + (player + 1) + " has put the map down: " + why);
        }
    }

    /** After each frame's world is drawn, whatever the view: puts down each map MapHold says is down. Main thread. */
    static void settle() {
        for (int player = 0; player < View.COUNT; player++) {
            if (held[player] && !toldUnshown[player] && System.nanoTime() - liftedAt[player] > 1_000_000_000L) {
                String why = unshown.get(player);
                if (why != null) {
                    toldUnshown[player] = true;
                    Log.info("player " + (player + 1) + "'s held map is not in their hands a second after it was lifted: " + why);
                }
            }
            if (held[player]) {
                int holding = holding(player, true);
                String why = MapHold.down(holding);
                if (why != null) {
                    if (Integer.lowestOneBit(holding) == MapHold.DOING_SOMETHING_ELSE) {
                        why += ": " + doing;
                    }
                    lower(player, why);
                }
            }
        }
    }

    /**
     * Among the game's UI drawing, before any of it, on the frames the game draws its UI: draws
     * each map still up into its player's picture, and gives back the picture of a map once the
     * hands that held it are down.
     */
    static void beforeUi() {
        if (pending) {
            pending = false;
            register();
        }
        int side = Math.min(MOST_SIDE, Math.min(Core.width, Math.round(Core.height * TimedActs.SHEET_WIDE / TimedActs.SHEET_TALL)));
        int tall = Math.round(side * TimedActs.SHEET_TALL / TimedActs.SHEET_WIDE);
        if (side != placedSide || Core.height != placedHeight) {
            placedSide = side;
            placedHeight = Core.height;
            printLeft = Math.round(side * TimedActs.SHEET_MARGIN / TimedActs.SHEET_WIDE);
            printTop = Math.round(tall * TimedActs.SHEET_MARGIN / TimedActs.SHEET_TALL);
            printWide = side - 2 * printLeft;
            printTall = tall - printTop - Math.round(tall * TimedActs.SHEET_FOOT / TimedActs.SHEET_TALL);
            sideAsked = (double) printWide;
            tallAsked = (double) printTall;
            leftAsked = (double) printLeft;
            cornerAsked = (double) (Core.height - tall + printTop);
        }
        for (int player = 0; player < View.COUNT; player++) {
            if (!held[player]) {
                if (made[player] && handsDown(player)) {
                    made[player] = false;
                    SpriteRenderer.instance.drawGeneric(FREE[player]);
                }
                continue;
            }
            if (PLAYER_NUMBERS[player] == null) {
                PLAYER_NUMBERS[player] = (double) player;
            }
            boolean laid = laidAgain[player];
            // Laid at the refold's lowest, or on the first UI frame after it where the game draws none then.
            if (refoldFrom[player] != 0L && !laid && !refoldLaid[player] && System.nanoTime() - refoldFrom[player] >= REFOLD_NANOS / 2) {
                laid = true;
                refoldLaid[player] = true;
            }
            if (refoldFrom[player] != 0L && refoldLaid[player] && System.nanoTime() - refoldFrom[player] >= REFOLD_NANOS) {
                refoldFrom[player] = 0L;
            }
            Object[] ran = LuaManager.caller.pcall(UIManager.getDefaultThread(), place, PLAYER_NUMBERS[player], sideAsked, tallAsked, ZOOM_ASKED, leftAsked, cornerAsked, laid);
            if (!Boolean.TRUE.equals(ran[0]) || ran.length < 5 || !(ran[1] instanceof UIElement map) || !(ran[2] instanceof Double x)
                    || !(ran[3] instanceof Double y) || !(ran[4] instanceof Double across)) {
                Log.error("player " + (player + 1) + "'s map is put down: the game's Lua would not place it: " + Arrays.toString(ran));
                lower(player, "it could not be drawn");
                continue;
            }
            laidAgain[player] = false;
            float acrossPrint = (float) (x / printWide), downPrint = (float) (y / printTall);
            pointerU[player] = (printLeft + x.floatValue()) / side;
            pointerV[player] = 1f - (printTop + y.floatValue()) / tall;
            tilesAcross[player] = across.floatValue() * side / printWide;
            if (refoldFrom[player] == 0L && (Math.min(acrossPrint, downPrint) < REFOLD_WITHIN || Math.max(acrossPrint, downPrint) > 1f - REFOLD_WITHIN)) {
                refoldFrom[player] = System.nanoTime();
                refoldLaid[player] = false;
                Log.info(String.format("player %d's map is refolded round them: they came to %.2f across and %.2f down the print", player + 1, acrossPrint, downPrint));
            }
            made[player] = true;
            drawnSide = side;
            drawnTall = tall;
            drawnLeft = printLeft;
            drawnFoot = tall - printTop - printTall;
            drawnWide = printWide;
            drawnPrintTall = printTall;
            drawnWidth = Core.width;
            drawnHeight = Core.height;
            SpriteRenderer.instance.drawGeneric(BIND[player]);
            try {
                map.render();
            } finally {
                SpriteRenderer.instance.drawGeneric(UNBIND[player]);
            }
        }
    }

    /** How long a refold takes, the sheet dipping and coming up again with the print laid round the player at its lowest. */
    private static final long REFOLD_NANOS = 700_000_000L;
    /** How near an edge of the print, as a share of its width or height, the player's place comes before it is refolded round them. */
    private static final float REFOLD_WITHIN = 0.14f;
    /** How far a refold dips the sheet at its lowest, as a share of how far it is held up. */
    private static final float REFOLD_DIP = 0.45f;
    /** Main thread: where the player is on each sheet, across it and up it from its lower left corner as shares, and how many tiles the sheet's width covers. */
    private static final float[] pointerU = new float[View.COUNT], pointerV = new float[View.COUNT], tilesAcross = new float[View.COUNT];

    /** Main thread: how much a player's held map is let down for a refold now, nought for none, and how far down it is then. */
    static float lowered(int player) {
        long from = refoldFrom[player];
        if (from == 0L) {
            return 0f;
        }
        long past = System.nanoTime() - from;
        if (past >= REFOLD_NANOS) {
            return 0f;
        }
        return REFOLD_DIP * (float) Math.sin(Math.PI * past / REFOLD_NANOS);
    }

    /** Main thread: where the player is on their held map's sheet, across it as a share of its width. */
    static float pointerU(int player) {
        return pointerU[player];
    }

    /** Main thread: where the player is on their held map's sheet, up it from its foot as a share of its height. */
    static float pointerV(int player) {
        return pointerV[player];
    }

    /** Main thread: how many tiles the width of a player's held map covers. */
    static float tilesAcross(int player) {
        return tilesAcross[player];
    }

    /** Whether the hands that held a player's map are down: until then the sheet in them still shows its picture. */
    private static boolean handsDown(int player) {
        View view = View.of(player);
        ViewModel.Task task = view == null ? null : view.viewModel.task;
        return task == null || task.kind() != TimedActs.MAP;
    }

    /** The width and height of the maps drawn and the screen's size they are drawn at, for the render thread. */
    private static volatile int drawnSide, drawnTall, drawnWidth, drawnHeight;
    /** Where the print is in the picture, pixels from its lower left corner: its left, its foot, its width and its height. */
    private static volatile int drawnLeft, drawnFoot, drawnWide, drawnPrintTall;

    private static final int[] texture = new int[View.COUNT], target = new int[View.COUNT], sides = new int[View.COUNT], talls = new int[View.COUNT];
    private static int savedDraw, savedRead;
    /** Set once the driver refuses a picture: from then on the map is read as the game reads it (MapHold.NO_PICTURE). */
    private static volatile boolean refused;
    /** Whether the map being drawn goes into its picture: else, with pictures refused, it goes nowhere. */
    private static boolean bound;
    /** The player whose map's drawing is begun and not yet ended, or -1: see bind. */
    private static int drawing = -1;

    private static final TextureDraw.GenericDrawer[] BIND = new TextureDraw.GenericDrawer[View.COUNT], UNBIND = new TextureDraw.GenericDrawer[View.COUNT],
            FREE = new TextureDraw.GenericDrawer[View.COUNT];

    static {
        for (int player = 0; player < View.COUNT; player++) {
            int index = player;
            BIND[player] = new TextureDraw.GenericDrawer() {
                @Override
                public void render() {
                    bind(index, drawnSide, drawnTall, drawnWidth, drawnHeight);
                }
            };
            UNBIND[player] = new TextureDraw.GenericDrawer() {
                @Override
                public void render() {
                    unbind(index);
                }
            };
            FREE[player] = new TextureDraw.GenericDrawer() {
                @Override
                public void render() {
                    free(index);
                }
            };
        }
    }

    /**
     * Turns what the game's UI draws next into a player's picture, or, where the driver refused
     * pictures, into nothing, until unbind: the viewport, the scissor and the colour mask are kept
     * to be put back then. The picture covers the screen's lower left corner, and the scissor keeps
     * what is drawn inside its print.
     */
    private static void bind(int player, int side, int tall, int width, int height) {
        // Between this and unbind the game's own renderer draws the map, and a throw in it leaves unbind undone.
        if (drawing >= 0) {
            Log.error("player " + (drawing + 1) + "'s held map was not finished drawing: what it was drawn on is put back now");
            unbind(drawing);
        }
        GL11.glPushAttrib(GL_COLOR_BUFFER_BIT | GL_VIEWPORT_BIT | GL_SCISSOR_BIT);
        drawing = player;
        bound = !refused;
        if (bound && (texture[player] == 0 || sides[player] != side || talls[player] != tall)) {
            free(player);
            String why = make(player, side, tall);
            if (why != null) {
                refused = true;
                bound = false;
                free(player);
                Log.error("the map is read as the game reads it from now on, not held up: " + why);
            }
        }
        if (!bound) {
            GL11.glColorMask(false, false, false, false);
            return;
        }
        savedDraw = GL11.glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        savedRead = GL11.glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL_FRAMEBUFFER, target[player]);
        GL11.glViewport(0, 0, width, height);
        GL11.glColorMask(true, true, true, true);
        GL11.glDisable(GL_SCISSOR_TEST);
        GL11.glClearColor(TimedActs.PAPER[0], TimedActs.PAPER[1], TimedActs.PAPER[2], 1f);
        GL11.glClear(GL_COLOR_BUFFER_BIT);
        GL11.glEnable(GL_SCISSOR_TEST);
        // The game's map clips itself with the stencil, which the picture has none of: the scissor keeps it to the print.
        GL11.glScissor(drawnLeft, drawnFoot, drawnWide, drawnPrintTall);
    }

    private static void unbind(int player) {
        drawing = -1;
        if (!bound) {
            GL11.glPopAttrib();
            return;
        }
        bound = false;
        // What was pushed holds the draw buffers of the framebuffer bound then: popped onto the picture's, they are GL_INVALID_OPERATION.
        GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, savedDraw);
        GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, savedRead);
        GL11.glPopAttrib();
        int remembered = Texture.lastTextureID;
        GL11.glBindTexture(GL_TEXTURE_2D, texture[player]);
        GL30.glGenerateMipmap(GL_TEXTURE_2D);
        GL11.glBindTexture(GL_TEXTURE_2D, remembered);
    }

    private static String make(int player, int side, int tall) {
        texture[player] = GL11.glGenTextures();
        GL11.glBindTexture(GL_TEXTURE_2D, texture[player]);
        GL11.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, side, tall, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL30.glGenerateMipmap(GL_TEXTURE_2D);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL_TEXTURE_2D, Texture.lastTextureID);
        int drawTo = GL11.glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), readFrom = GL11.glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        target[player] = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL_FRAMEBUFFER, target[player]);
        GL30.glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture[player], 0);
        int status = GL30.glCheckFramebufferStatus(GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, drawTo);
        GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, readFrom);
        sides[player] = side;
        talls[player] = tall;
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            return "the driver would not make the picture it is drawn into (status 0x" + Integer.toHexString(status) + ")";
        }
        Log.info("player " + (player + 1) + "'s held map picture is made, " + side + "x" + tall);
        return null;
    }

    private static void free(int player) {
        if (texture[player] == 0) {
            return;
        }
        GL30.glDeleteFramebuffers(target[player]);
        GL11.glDeleteTextures(texture[player]);
        texture[player] = target[player] = sides[player] = talls[player] = 0;
        Log.info("player " + (player + 1) + "'s held map picture is given back to the graphics card");
    }

    /** Gives every player's map picture back to the graphics card. Render thread. */
    static void letGo() {
        for (int player = 0; player < View.COUNT; player++) {
            free(player);
        }
    }

    /** The texture a player's map is drawn in, or nought for none. Render thread. */
    static int picture(int player) {
        return texture[player];
    }
}
