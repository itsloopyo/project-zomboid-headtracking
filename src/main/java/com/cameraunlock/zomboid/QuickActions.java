package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import zombie.characters.IsoPlayer;
import zombie.core.textures.Texture;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;

/**
 * The list of a door's, a window's or a curtain's actions ([FirstPerson] QuickActions): while the
 * crosshair is on one within the key's reach and there is more to do with it than what a tap of
 * Interact does, what the game's own menu offers for it stands right of the crosshair
 * (QuickPanel), such as its curtains, its lock and boarding it up. The first row is what a tap
 * does without the list, so a tap does that until the highlight is moved. Where a tap does
 * nothing, as on a window that is boarded up, no row is highlighted until the player moves to one.
 * One for each player's view.
 *
 * Logic thread only.
 */
final class QuickActions {
    /** How often the actions are read again for the same thing from the same square: a tool can come or go. */
    static final long READ_EVERY_NANOS = 1_000_000_000L;

    /** A row's picture: the game's for that action, or null where it has none or its menu does not list what a tap does. */
    record Action(Texture icon) {}

    final QuickPanel<Action> panel = new QuickPanel<>((canvas, action, x, y, size) -> {
        if (action.icon() != null) {
            canvas.DrawTextureScaledAspect(action.icon(), x, y, size, size, 1.0, 1.0, 1.0, 1.0);
        }
    });
    private final int index;
    private final ObjectMenu menu;
    /** What the actions were last read for, where from, with which words for a tap, and when. */
    private IsoObject readOf;
    private IsoGridSquare readFrom;
    private String readTap;
    private long readAt;
    /** The words the game's controller prompt was last given for the highlighted row, null for none, and when. */
    private String prompted;
    private long promptedAt;

    QuickActions(int index) {
        this.index = index;
        menu = new ObjectMenu(index);
    }

    /**
     * Shows the list for the door, window or curtain the crosshair is on, or none for null.
     *
     * @param tap the words for what a tap of Interact does to it, or null where it does nothing
     */
    void look(IsoObject found, String tap, IsoPlayer player, long now) {
        if (found == null) {
            hide();
            return;
        }
        IsoGridSquare from = player.getCurrentSquare();
        if (found == readOf && from == readFrom && Objects.equals(tap, readTap) && now - readAt < READ_EVERY_NANOS) {
            return;
        }
        readOf = found;
        readFrom = from;
        readTap = tap;
        readAt = now;
        ObjectMenu.Read read = menu.read(found, player);
        List<String> names = names(tap, read.options().stream().map(ObjectMenu.Option::name).toList());
        if (names.size() == (tap == null ? 0 : 1)) {
            panel.list.clear();
            return;
        }
        List<LootList.Row<Action>> rows = new ArrayList<>();
        List<QuickPanel.Words> words = new ArrayList<>();
        for (String name : names) {
            ObjectMenu.Option option = named(name, read.options());
            rows.add(new LootList.Row<>(name, 0.0, List.of(new Action(option == null ? null : option.icon()))));
            words.add(new QuickPanel.Words(name, ""));
        }
        panel.list.show(found, rows, tap == null ? -1 : 0);
        panel.say(new QuickPanel.Words(read.title(), ""), "", words);
    }

    /**
     * The rows' names: what a tap does first, where it does anything, then the menu's actions in
     * its own order, each name once.
     */
    static List<String> names(String tap, List<String> offered) {
        Set<String> names = new LinkedHashSet<>();
        if (tap != null) {
            names.add(tap);
        }
        names.addAll(offered);
        return List.copyOf(names);
    }

    private static ObjectMenu.Option named(String name, List<ObjectMenu.Option> options) {
        for (ObjectMenu.Option option : options) {
            if (option.name().equals(name)) {
                return option;
            }
        }
        return null;
    }

    /** Nothing shown, and the next look reads afresh and starts on the first row. */
    void hide() {
        panel.hide();
        readOf = null;
    }

    /** The words of the highlighted row of the list for found, or null: none is up for it, or what is highlighted is what a tap does anyway. */
    String row(IsoObject found, long now) {
        LootList.Row<Action> row = panel.list.highlighted();
        return found == null || found != panel.list.of() || row == null || !panel.taking(now) || readTap != null && panel.list.highlight() == 0 ? null : row.name();
    }

    /** What the list is up for, or null. */
    IsoObject of() {
        return (IsoObject) panel.list.of();
    }

    /**
     * Called each time the game works out the controller prompt, with the words it is given for the
     * highlighted row, which take the game's own action off the button, or null for none.
     */
    void prompted(String row, long now) {
        prompted = row;
        promptedAt = now;
    }

    /**
     * Whether a tap of a controller's Interact is the highlighted row's now, and not still the
     * game's as well: the prompt has been given the row's words, which takes the game's own action
     * off the button.
     */
    boolean padTakes(String row, long now) {
        return row.equals(prompted) && now - promptedAt < QuickPanel.TAKING_NANOS;
    }

    /**
     * Has the game do the highlighted row, from its menu as it stands now: a thing can have been
     * shut, boarded up or broken since it was listed, and an action that is gone is not done.
     */
    void pick(IsoObject found, IsoPlayer player) {
        String name = panel.list.highlighted().name();
        ObjectMenu.Option option = named(name, menu.read(found, player).options());
        hide();
        if (option != null) {
            menu.run(option);
        }
        if (FirstPerson.TRACE) {
            Log.info("quick actions of player " + (index + 1) + (option == null ? " no longer had " : " asked the game for ") + name);
        }
    }
}
