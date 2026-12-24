package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import zombie.Lua.LuaManager;
import zombie.characters.IsoPlayer;
import zombie.core.Translator;
import zombie.core.textures.Texture;
import zombie.iso.ISWorldObjectContextMenuLogic;
import zombie.iso.IsoObject;
import zombie.iso.areas.SafeHouse;
import zombie.iso.objects.IsoCurtain;
import zombie.iso.objects.IsoWindow;
import zombie.ui.UIElementInterface;
import zombie.ui.UIManager;

/**
 * What the game's own world menu offers for a door, a window or a curtain, read without a menu
 * showing. The game's rules for each action (the key a lock wants, the tools a barricade wants,
 * which side a curtain hangs on) are in the code that builds that menu, so that code is asked.
 *
 * It builds into the player's own context menu and takes its tooltips from a pool only the opening
 * of a menu gives back to. For the length of a read both are swapped for ones of the mod's, which
 * are never on the screen, so a menu of the game's is neither changed nor closed by it.
 *
 * The builder is handed the thing itself and no list of things clicked, which is what it searches
 * the ground round the player for items to grab from, and what it asks its trap, camping and
 * disassembly menus about. The actions are handed that list too, and none of a door's, a window's
 * or a curtain's reads it.
 *
 * Logic thread only: it runs the game's Lua.
 */
final class ObjectMenu {
    /**
     * An action of the menu the game would run now.
     *
     * @param icon   the game's picture for it, or null
     * @param option the menu's own entry, good until the next read
     */
    record Option(String name, Texture icon, KahluaTable option) {}

    /** The menu's name for the thing, and its actions in the menu's order: none where it has none. */
    record Read(String title, List<Option> options) {
        static final Read NOTHING = new Read(null, List.of());
    }

    private static final String MENU = "ISContextMenu", WORLD_MENU = "ISWorldObjectContextMenu", PLAYER_DATA = "getPlayerData";
    /** The entries of the world menu that hold a door's, a window's or a curtain's actions, by the keys of their names. */
    private static final List<String> ENTRIES = List.of("ContextMenu_Door_option", "ContextMenu_Window", "ContextMenu_escape_rope", "ContextMenu_Curtain");
    /** What the builder takes tooltips from and what it lists the ones in use in: those for a thing, then those for an item. */
    private static final String[] TOOLTIPS = {"tooltipPool", "tooltipInvPool"}, TOOLTIPS_USED = {"tooltipsUsed", "tooltipInvUsed"};
    private static final int PARAMETERS = 10;

    private final Double index;
    /** The menu read into, made at the first read in a loaded Lua, and the Lua it was made in, which the game replaces with each load. */
    private KahluaTable menu, madeIn;
    private final KahluaTable[] tooltips = new KahluaTable[TOOLTIPS.length];

    ObjectMenu(int index) {
        this.index = Double.valueOf(index);
    }

    /** What the game offers its player for found now. */
    Read read(IsoObject found, IsoPlayer player) {
        // The menu of a safehouse the player is no member of offers nothing for what is in it.
        if (!SafeHouse.isSafehouseAllowInteract(found.getSquare(), player)) {
            return Read.NOTHING;
        }
        if (madeIn != LuaManager.env) {
            make();
        }
        KahluaTable world = (KahluaTable) LuaManager.env.rawget(WORLD_MENU), data = (KahluaTable) call(LuaManager.env.rawget(PLAYER_DATA), index);
        Object gameMenu = data.rawget("contextMenu"), gameVars = world.rawget("fetchVars");
        Object[] gamePools = new Object[TOOLTIPS.length], gameUsed = new Object[TOOLTIPS.length];
        KahluaTable[] used = new KahluaTable[TOOLTIPS.length];
        KahluaTable submenus = LuaManager.platform.newTable(), vars = vars();
        for (int i = 0; i < TOOLTIPS.length; i++) {
            gamePools[i] = world.rawget(TOOLTIPS[i]);
            gameUsed[i] = world.rawget(TOOLTIPS_USED[i]);
            used[i] = LuaManager.platform.newTable();
        }
        call(method(menu, "clear"), menu);
        menu.rawset("instanceMap", submenus);
        menu.rawset("subOptionNums", Double.valueOf(0));
        try {
            data.rawset("contextMenu", menu);
            world.rawset("fetchVars", vars);
            for (int i = 0; i < TOOLTIPS.length; i++) {
                world.rawset(TOOLTIPS[i], tooltips[i]);
                world.rawset(TOOLTIPS_USED[i], used[i]);
            }
            for (IsoObject each : together(found)) {
                ISWorldObjectContextMenuLogic.fetch(vars, each, index, false);
            }
            vars.rawset("safehouseAllowInteract", Boolean.TRUE);
            // Left out, the builder says over the player's head that they may not loot here.
            vars.rawset("safehouseAllowLoot", Boolean.TRUE);
            // The game reads this off whatever else is on the window's square, which is not fetched.
            if (vars.rawget("window") instanceof IsoWindow pane && pane.isInvincible()) {
                vars.rawset("invincibleWindow", Boolean.TRUE);
            }
            ISWorldObjectContextMenuLogic.createMenuEntries(vars, menu, index, LuaManager.platform.newTable(), 0, 0, false);
            return options(submenus);
        } finally {
            data.rawset("contextMenu", gameMenu);
            world.rawset("fetchVars", gameVars);
            for (int i = 0; i < TOOLTIPS.length; i++) {
                world.rawset(TOOLTIPS[i], gamePools[i]);
                world.rawset(TOOLTIPS_USED[i], gameUsed[i]);
                giveBack(used[i], tooltips[i]);
            }
            putAway(submenus);
        }
    }

    /**
     * Runs an action read last as the game's menu runs the one picked in it (ISContextMenu.onJoypadDown).
     * An error in it, the game's or a mod's that wraps it, is logged and nothing more is done.
     */
    void run(Option picked) {
        ((KahluaTable) LuaManager.env.rawget(MENU)).rawset("globalPlayerContext", index);
        Object[] arguments = new Object[PARAMETERS + 1];
        arguments[0] = picked.option().rawget("target");
        for (int i = 1; i <= PARAMETERS; i++) {
            arguments[i] = picked.option().rawget("param" + i);
        }
        Object[] result = LuaManager.caller.pcall(UIManager.getDefaultThread(), picked.option().rawget("onSelect"), arguments);
        if (result.length == 0 || !Boolean.TRUE.equals(result[0])) {
            Log.info("the game's " + picked.name() + " failed: " + Arrays.toString(result));
        }
    }

    /** A thing and what goes with it: a window or a frame and the curtain over it are two things on two squares, and one menu. */
    private static List<IsoObject> together(IsoObject found) {
        IsoObject other = found instanceof IsoWindow pane ? pane.HasCurtains() : found instanceof IsoCurtain curtain ? curtain.getObjectAttachedTo() : null;
        return other == null ? List.of(found) : List.of(found, other);
    }

    private void make() {
        KahluaTable type = (KahluaTable) LuaManager.env.rawget(MENU);
        menu = (KahluaTable) call(type.rawget("new"), type, 0.0, 0.0, 1.0, 1.0);
        call(method(menu, "initialise"), menu);
        call(method(menu, "instantiate"), menu);
        menu.rawset("player", index);
        menu.rawset("subMenuPool", LuaManager.platform.newTable());
        for (int i = 0; i < TOOLTIPS.length; i++) {
            tooltips[i] = LuaManager.platform.newTable();
        }
        madeIn = LuaManager.env;
    }

    /** What the builder reads and writes of what was clicked, as the game sets it out before each menu (ISWorldObjectContextMenu.clearFetch). */
    private static KahluaTable vars() {
        KahluaTable vars = LuaManager.platform.newTable();
        vars.rawset("c", Double.valueOf(0));
        for (String no : new String[] {"canClimbThrough", "invincibleWindow", "canFish", "canAddChum", "canTrapFish"}) {
            vars.rawset(no, Boolean.FALSE);
        }
        for (String none : new String[] {"clickedAnimals", "storeWater", "fluidcontainer"}) {
            vars.rawset(none, LuaManager.platform.newTable());
        }
        return vars;
    }

    /**
     * The actions under the menu's entries for the thing, named for the first that has any: a
     * window the player built and the curtain over it are an entry each.
     */
    private Read options(KahluaTable submenus) {
        Set<String> entries = ENTRIES.stream().map(Translator::getText).collect(Collectors.toSet());
        String name = null;
        List<Option> options = new ArrayList<>();
        for (KahluaTable entry : entries(menu)) {
            if (entry.rawget("name") instanceof String title && entries.contains(title) && entry.rawget("subOption") instanceof Double number
                    && submenus.rawget(number) instanceof KahluaTable submenu) {
                for (KahluaTable option : entries(submenu)) {
                    // An entry with nothing to run opens a further menu, which the list has no room for. The other two flags grey one out.
                    if (option.rawget("name") instanceof String action && option.rawget("onSelect") != null
                            && !Boolean.TRUE.equals(option.rawget("notAvailable")) && !Boolean.TRUE.equals(option.rawget("isDisabled"))) {
                        options.add(new Option(action, option.rawget("iconTexture") instanceof Texture icon ? icon : null, option));
                    }
                }
                if (name == null && !options.isEmpty()) {
                    name = title;
                }
            }
        }
        return new Read(name, options);
    }

    private static List<KahluaTable> entries(KahluaTable of) {
        KahluaTable options = (KahluaTable) of.rawget("options");
        return IntStream.iterate(1, i -> i + 1).mapToObj(options::rawget).takeWhile(KahluaTable.class::isInstance).map(KahluaTable.class::cast).toList();
    }

    /** Takes the submenus a read made off the screen, before the game's next frame puts them on it, and keeps them for the next read. */
    private void putAway(KahluaTable submenus) {
        KahluaTable pool = (KahluaTable) menu.rawget("subMenuPool");
        for (KahluaTableIterator each = submenus.iterator(); each.advance();) {
            KahluaTable submenu = (KahluaTable) each.getValue();
            UIManager.RemoveElement((UIElementInterface) submenu.rawget("javaObject"));
            pool.rawset(pool.len() + 1, submenu);
        }
    }

    private static void giveBack(KahluaTable used, KahluaTable pool) {
        for (KahluaTableIterator each = used.iterator(); each.advance();) {
            pool.rawset(pool.len() + 1, each.getValue());
        }
    }

    private static Object method(KahluaTable of, String name) {
        return UIManager.tableget(of, name);
    }

    /** What a function of the game's menu answered. It is the game's own and wants nothing of the player, so an error in it is a fault. */
    private static Object call(Object function, Object... arguments) {
        Object[] result = LuaManager.caller.pcall(UIManager.getDefaultThread(), function, arguments);
        if (result.length == 0 || !Boolean.TRUE.equals(result[0])) {
            throw new IllegalStateException("a call to the game's context menu failed: " + Arrays.toString(result));
        }
        return result.length > 1 ? result[1] : null;
    }
}
