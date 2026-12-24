package com.cameraunlock.zomboid;

import java.util.Set;

/**
 * One of a controller's triggers as the character has it. The game goes on reading the attack and
 * the shove while one of its menus has the controller, and in first person a trigger needs no aim
 * to act. So while a menu that takes the triggers is up (QuickPanel.padTriggersTaken) neither is
 * the character's, and one down in the menu is the menu's until it is let go: still held as the
 * menu closes, it is no pull. Sights are the exception: held up since before the menu, they come
 * back after it.
 */
final class PadTrigger {
    /**
     * The game's names for what takes the triggers: the context menu, the world map and a map read
     * from an item, which zoom with them, and the boxes a map puts up for a note and a symbol, which
     * are no part of the map to the game. With the loot pane or anything else up a player can fight,
     * as in the game's own view.
     */
    static final Set<String> TAKEN_BY = Set.of("ISContextMenu", "ISWorldMap", "ISMap", "ISTextBoxMap", "ISMapSymbolDialog");

    private boolean wasDown, menus;

    /**
     * Whether the trigger is down for the character. Asked any number of times between changes.
     *
     * @param down   whether it is down
     * @param menu   whether a menu that takes the triggers has the controller
     * @param sights whether it is what holds a firearm's sights up
     */
    boolean read(boolean down, boolean menu, boolean sights) {
        menus = down && (menus || menu && !(sights && wasDown));
        wasDown = down;
        return down && !menu && !menus;
    }
}
