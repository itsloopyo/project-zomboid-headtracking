package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import zombie.characters.IsoPlayer;
import zombie.core.Translator;
import zombie.inventory.InventoryItem;
import zombie.inventory.ItemContainer;
import zombie.inventory.types.Food;

/**
 * The quick loot list ([FirstPerson] QuickLoot): while the crosshair is on a container or a body
 * within reach, the one a tap of Interact would show in the loot panel, a short list of what is in
 * it stands right of the crosshair (QuickPanel), with the game's own icons and names, how many of
 * each and their weight, and the container's weight against what it holds. A tap of Interact takes
 * the highlighted row, holding it takes all (FirstPerson.holdUse). One for each player's view,
 * drawn in that player's own part of the screen.
 *
 * What the crosshair is on is looked for a few times a second, and what is in it is read again a
 * few times a second, in Java: the list asks nothing of the game's Lua while it is up. Only a take,
 * a look into a container never opened before (Panels.explore) and the controller's prompt call it.
 *
 * Logic thread only.
 */
final class QuickLoot {
    /** How often what is in the container is read again. */
    private static final long READ_EVERY_NANOS = 250_000_000L;
    /**
     * The game's words for a container with nothing in it. It has no word of its own
     * for one (its ContextMenu_Empty is the verb, "Entleeren" in German), and the
     * search mode's "Nothing Here" ("Hier ist nichts", "Nada aquí") says it.
     */
    private static final String EMPTY = "IGUI_SearchMode_Zone_Names_Unknown";

    final QuickPanel<InventoryItem> panel = new QuickPanel<>((canvas, item, x, y, size) -> canvas.DrawItemIcon(item, x, y, 1.0, size, size));
    private final int index;
    private long readAt;
    private int readCount;
    /** The container last looked into for its player (Panels.explore), so it is asked once. */
    private ItemContainer explored;

    QuickLoot(int index) {
        this.index = index;
    }

    /**
     * Shows the list for the container the crosshair is on, or none for null. A container never
     * looked into is looked into first, as the game's loot panel does; on a server what is in it
     * comes some frames later, and the list fills as it does.
     */
    void look(ItemContainer at, IsoPlayer player, long now) {
        if (at == null) {
            panel.list.clear();
            return;
        }
        if (at != explored) {
            explored = at;
            if (!at.isExplored()) {
                Panels.explore(index, at, player);
            }
        }
        if (at != panel.list.of() || at.getItems().size() != readCount || now - readAt >= READ_EVERY_NANOS) {
            read(at, player, now);
        }
    }

    private void read(ItemContainer at, IsoPlayer player, long now) {
        List<InventoryItem> items = at.getItems();
        readCount = items.size();
        readAt = now;
        panel.list.show(at, LootList.rows(items, item -> name(item, player), InventoryItem::getUnequippedWeight, InventoryItem::isHidden));
        List<QuickPanel.Words> words = new ArrayList<>();
        for (LootList.Row<InventoryItem> row : panel.list.rows()) {
            words.add(new QuickPanel.Words(row.count() > 1 ? row.name() + " (" + row.count() + ")" : row.name(), LootList.round(row.weight())));
        }
        String weight = String.format(Locale.ROOT, "%s / %d", LootList.round(at.getCapacityWeight()), at.getEffectiveCapacity(player));
        panel.say(new QuickPanel.Words(InteractLabel.title(at), weight), Translator.getText(EMPTY), words);
    }

    /**
     * An item's name as the game's inventory pane gives it: a berry or a mushroom is named for
     * what the character knows of it (ISInventoryPane.refreshContainer), anything else by the
     * game's name for it for that player.
     */
    private static String name(InventoryItem item, IsoPlayer player) {
        if (item instanceof Food food) {
            String herb = food.getHerbalistType();
            boolean berry = "Berry".equals(herb), mushroom = "Mushroom".equals(herb);
            if (berry || mushroom) {
                String key = !player.isRecipeActuallyKnown("Herbalist") ? (berry ? "IGUI_UnknownBerry" : "IGUI_UnknownMushroom")
                        : food.getPoisonPower() > 0 ? (berry ? "IGUI_PoisonousBerry" : "IGUI_PoisonousMushroom") : (berry ? "IGUI_Berry" : "IGUI_Mushroom");
                return Translator.getText(key);
            }
        }
        return item.getName(player);
    }

    /** Nothing shown: the look is off what is looted, or the list is not drawn this frame. */
    void hide() {
        panel.hide();
        explored = null;
    }

    /** Whether the game had an action of its own on the controller's Interact button when its prompt was last worked out, and when. */
    private boolean gameAction;
    private long promptedAt;

    /** Called each time the game works out the controller prompt, with whether it found an action of its own for Interact. */
    void prompted(boolean gameAction, long now) {
        this.gameAction = gameAction;
        promptedAt = now;
    }

    /**
     * The container whose highlighted row a tap of a controller's Interact takes now, or null: the
     * list takes the input, and the game, which works out its prompt each frame while no menu has
     * the controller, found no action of its own for the button. A prompt not worked out lately
     * leaves the button to the game.
     */
    ItemContainer padTakes(long now) {
        return panel.taking(now) && now - promptedAt < QuickPanel.TAKING_NANOS && !gameAction ? container() : null;
    }

    /** The container the list is up for, or null. */
    ItemContainer container() {
        return (ItemContainer) panel.list.of();
    }

    /** Whether a tap of Interact on at takes the highlighted row: the list is up for it with a row to take. */
    boolean takes(ItemContainer at) {
        return ClickRules.tapTakesRow(panel.taking(System.nanoTime()), at != null && at == panel.list.of(), panel.list.highlighted() != null);
    }

    /** Asks the game to take the highlighted row: those of its items that are still in the container. */
    void take(IsoPlayer player) {
        LootList.Row<InventoryItem> row = panel.list.highlighted();
        ItemContainer from = container();
        List<InventoryItem> still = new ArrayList<>(row.count());
        for (InventoryItem item : row.items()) {
            if (item.getContainer() == from) {
                still.add(item);
            }
        }
        if (still.isEmpty()) {
            return;
        }
        boolean asked = Panels.grab(index, player, still);
        if (FirstPerson.TRACE) {
            Log.info("quick loot of player " + (index + 1) + (asked ? " asked the game to grab " : " could not grab ") + still.size() + " " + row.name() + " from the " + from.getType());
        }
    }
}
