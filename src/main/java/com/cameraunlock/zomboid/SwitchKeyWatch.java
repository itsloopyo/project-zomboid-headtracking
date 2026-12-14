package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Says in the log when a player pressed for another view and none came. Core hears the first
 * person key on a thread of its own and answers only a whole tap or a hold, so a press it lost, and
 * one of a key the player's file no longer names, both look like nothing at all. The game's own
 * reading of the keyboard is the second witness. Logic thread.
 */
final class SwitchKeyWatch {
    static final String ROW = "FirstPersonKey";
    /** Counted from the last press, and not while the key is down: past the 400 ms of a hold and the 300 ms core waits for another tap, with room for slow frames. */
    static final long ANSWER_NANOS = 1_500_000_000L;

    private record Key(String name, int code) {}

    private List<Key> heard = List.of(), missing = List.of();
    private String named = "";
    private Key waitingFor;
    private long pressedAt;
    private boolean missingKeyTold;
    private final Set<String> droppedTold = new HashSet<>();

    /**
     * @param heardKeys the row's keys as core listens for them
     * @param namedKeys the row's keys as the player's file names them
     * @param comesWith the keys the row comes with, less any left out for another mod
     */
    void listen(String heardKeys, String namedKeys, String comesWith) {
        heard = keys(heardKeys);
        named = namedKeys;
        Set<String> onTheRow = new HashSet<>();
        for (String entry : namedKeys.split(", ")) {
            onTheRow.add(entry.substring(entry.lastIndexOf('+') + 1));
        }
        List<Key> defaults = keys(comesWith);
        defaults.removeIf(key -> onTheRow.contains(key.name));
        missing = defaults;
        waitingFor = null;
    }

    /**
     * Once a frame in which core was asked for its keys.
     *
     * @param wentDown whether a key of the game's codes went down in this frame, as the game reads the keyboard
     * @param isDown   whether such a key is down now
     * @param answered whether core answered a press of the row in this frame
     * @return what the log is told, or null
     */
    String frame(IntPredicate wentDown, IntPredicate isDown, boolean answered, long now) {
        if (answered) {
            waitingFor = null;
        }
        Key down = first(heard, wentDown);
        if (down != null && !answered) {
            waitingFor = down;
            pressedAt = now;
        }
        if (waitingFor != null && now - pressedAt > ANSWER_NANOS && !isDown.test(waitingFor.code)) {
            String lost = waitingFor.name;
            waitingFor = null;
            return ROW + " " + lost + " went down, as the game reads the keyboard, and core answered no tap and no hold of it, so the view stays."
                    + " Core leaves out a key pressed with Ctrl and Shift both held";
        }
        Key unbound = missingKeyTold ? null : first(missing, wentDown);
        if (unbound == null) {
            return null;
        }
        missingKeyTold = true;
        return unbound.name + " was pressed, which " + ROW + " comes with and " + Config.FILE_NAME + " does not name: the row holds "
                + (named.isEmpty() ? "no key" : named) + " (said once)";
    }

    /**
     * The keys of this frame are dropped, so core owes no answer to a press waited for.
     *
     * @param isDown whether a key of the game's codes is down, whatever the game is doing with the keyboard
     * @return what the log is told, or null
     */
    String dropped(String why, IntPredicate isDown) {
        waitingFor = null;
        if (droppedTold.contains(why)) {
            return null;
        }
        Key down = first(heard, isDown);
        if (down == null) {
            return null;
        }
        droppedTold.add(why);
        return ROW + " " + down.name + " is down and not acted on: " + why + " (said once)";
    }

    /** The keys of a list that stand alone: a chord is left to core, which reads its modifiers. */
    private static List<Key> keys(String list) {
        List<Key> keys = new ArrayList<>();
        for (String entry : list.split(", ")) {
            for (int code : KeyNames.codesOf(entry)) {
                keys.add(new Key(entry, code));
            }
        }
        return keys;
    }

    private static Key first(List<Key> keys, IntPredicate is) {
        for (int i = 0; i < keys.size(); i++) {
            if (is.test(keys.get(i).code)) {
                return keys.get(i);
            }
        }
        return null;
    }
}
