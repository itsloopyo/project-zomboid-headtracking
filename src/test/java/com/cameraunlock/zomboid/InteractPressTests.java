package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.List;

/** Tests of what a press of the Interact key does in first person, and of a controller's press that is a menu's. */
final class InteractPressTests {
    private static final long FRAME = 16_000_000L;

    private InteractPressTests() {}

    static void run() {
        Checks.run("pickingAMenuEntryLeavesTheDoorAlone", InteractPressTests::pickingAMenuEntryLeavesTheDoorAlone);
        Checks.run("pickingAMenuEntryLeavesTheWindowAlone", InteractPressTests::pickingAMenuEntryLeavesTheWindowAlone);
        Checks.run("aPressInsideAMenuUsesNothing", InteractPressTests::aPressInsideAMenuUsesNothing);
        Checks.run("aMenuOpenedUnderAHeldPressTakesIt", InteractPressTests::aMenuOpenedUnderAHeldPressTakesIt);
        Checks.run("aMenuOpenedAfterTheDoorTookThePressUsesNothingMore", InteractPressTests::aMenuOpenedAfterTheDoorTookThePressUsesNothingMore);
        Checks.run("aPressFirstReadAsTheMenuGoesIsTheMenus", InteractPressTests::aPressFirstReadAsTheMenuGoesIsTheMenus);
        Checks.run("aTapUsesTheDoorOnce", InteractPressTests::aTapUsesTheDoorOnce);
        Checks.run("aWindowWaitsForTheHold", InteractPressTests::aWindowWaitsForTheHold);
        Checks.run("aPressOnNothingIsTheGames", InteractPressTests::aPressOnNothingIsTheGames);
        Checks.run("withoutTheLookThePressIsTheGames", InteractPressTests::withoutTheLookThePressIsTheGames);
    }

    private static void check(boolean condition, String what) {
        Checks.check(condition, what);
    }

    /** A reticle on something, which remembers what was done to it, and the key's reads a frame apart. */
    private static final class Rig implements InteractPress.Reticle {
        final List<String> did = new ArrayList<>();
        final InteractPress press = new InteractPress(this);
        boolean looking = true, holdable, takes = true;
        long now;

        @Override
        public boolean looking() {
            return looking;
        }

        @Override
        public boolean holdable() {
            return holdable;
        }

        @Override
        public boolean use(boolean held) {
            did.add(held ? "held" : "tap");
            return takes;
        }

        boolean read(boolean down, boolean active) {
            now += FRAME;
            return press.read(down, active, now);
        }

        boolean did(String... expected) {
            return did.equals(List.of(expected));
        }
    }

    /** A picks an entry: read with the menu up, then down and up again with the menu gone. */
    private static void pick(Rig rig) {
        rig.read(false, false);
        check(rig.read(true, false), "with the menu up the game is told of the button, which it mutes itself");
        check(rig.read(true, true) && rig.read(true, true), "and as the menu goes, for as long as the button is held");
        check(!rig.read(false, true), "until it is let go");
    }

    private static void pickingAMenuEntryLeavesTheDoorAlone() {
        Rig rig = new Rig();
        pick(rig);
        check(rig.did(), "picking an entry with the reticle on a door does not open the door");
        rig.read(true, true);
        check(rig.did("tap"), "the next press does");
    }

    private static void pickingAMenuEntryLeavesTheWindowAlone() {
        Rig rig = new Rig();
        rig.holdable = true;
        pick(rig);
        check(rig.did(), "picking an entry with the reticle on a window neither opens it nor climbs through");
        rig.read(true, false);
        rig.read(true, true);
        rig.now += InteractPress.HOLD_NANOS;
        rig.read(true, true);
        rig.read(false, true);
        check(rig.did(), "however long the button is held past the menu");
    }

    private static void aPressInsideAMenuUsesNothing() {
        Rig rig = new Rig();
        rig.read(true, false);
        rig.read(false, false);
        rig.read(false, true);
        check(rig.did(), "a press that opens a submenu uses nothing, nor does the menu shut on another button");
        rig.read(true, true);
        check(rig.did("tap"), "and the press after it is the character's");
    }

    private static void aMenuOpenedUnderAHeldPressTakesIt() {
        Rig rig = new Rig();
        rig.holdable = true;
        rig.read(true, true);
        rig.read(true, false);
        rig.now += InteractPress.HOLD_NANOS;
        rig.read(true, true);
        rig.read(false, true);
        check(rig.did(), "a menu opened while the key waits for its hold takes the press, and nothing is climbed or opened");
    }

    private static void aMenuOpenedAfterTheDoorTookThePressUsesNothingMore() {
        Rig rig = new Rig();
        rig.read(true, true);
        rig.read(true, false);
        rig.read(true, true);
        rig.read(false, true);
        check(rig.did("tap"), "a menu that comes and goes under a press the door took does not use the door again");
    }

    private static void aPressFirstReadAsTheMenuGoesIsTheMenus() {
        Rig rig = new Rig();
        rig.read(false, false);
        rig.read(true, true);
        rig.read(false, true);
        check(rig.did(), "a press that shut the menu before the key was read is still the menu's");
        rig.read(true, true);
        check(rig.did("tap"), "and the next one is the character's");
    }

    private static void aTapUsesTheDoorOnce() {
        Rig rig = new Rig();
        check(!rig.read(true, true) && !rig.read(true, true), "the game is not told of a key the door took");
        rig.now += InteractPress.HOLD_NANOS;
        check(!rig.read(true, true) && !rig.read(false, true), "however long it is held");
        check(rig.did("tap"), "and the door is used once, as the key goes down");
    }

    private static void aWindowWaitsForTheHold() {
        Rig tapped = new Rig();
        tapped.holdable = true;
        check(!tapped.read(true, true) && tapped.did(), "where holding does something else, nothing happens yet as the key goes down");
        tapped.read(false, true);
        check(tapped.did("tap"), "let go early it was a tap");
        Rig held = new Rig();
        held.holdable = true;
        held.read(true, true);
        held.now += InteractPress.HOLD_NANOS;
        held.read(true, true);
        held.read(true, true);
        held.read(false, true);
        check(held.did("held"), "and held long enough it is the hold, once, with no tap as it comes up");
    }

    private static void aPressOnNothingIsTheGames() {
        Rig rig = new Rig();
        rig.takes = false;
        check(rig.read(true, true) && rig.read(true, true) && rig.did("tap"), "a press nothing under the reticle takes is the game's, and is tried once");
    }

    private static void withoutTheLookThePressIsTheGames() {
        Rig rig = new Rig();
        rig.looking = false;
        check(rig.read(true, true) && !rig.read(false, true) && rig.did(), "with the pointer out or first person off, the key is the game's alone");
        rig.looking = true;
        rig.holdable = true;
        rig.read(true, true);
        rig.looking = false;
        rig.read(false, true);
        check(rig.did(), "and a look let go of under a waiting press leaves it undone");
    }
}
