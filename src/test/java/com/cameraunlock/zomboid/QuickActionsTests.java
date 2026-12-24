package com.cameraunlock.zomboid;

import java.util.List;

/** Tests of the rows of the list of a door's or a window's actions (QuickActions.names). */
final class QuickActionsTests {
    private QuickActionsTests() {}

    static void run() {
        Checks.run("aTapIsTheFirstRowAndIsListedOnce", QuickActionsTests::aTapIsTheFirstRowAndIsListedOnce);
        Checks.run("withNothingToTapTheMenusOwnRowsAreAll", QuickActionsTests::withNothingToTapTheMenusOwnRowsAreAll);
    }

    private static void check(boolean condition, String what) {
        Checks.check(condition, what);
    }

    private static void aTapIsTheFirstRowAndIsListedOnce() {
        check(QuickActions.names("Open door", List.of("Close curtains", "Open door", "Lock Door")).equals(List.of("Open door", "Close curtains", "Lock Door")),
                "what a tap does comes first, once, then the rest as the menu has them");
        check(QuickActions.names("Close window", List.of()).equals(List.of("Close window")), "a tap the menu does not list is a row all the same");
    }

    private static void withNothingToTapTheMenusOwnRowsAreAll() {
        check(QuickActions.names(null, List.of("Unbarricade", "Add sheet")).equals(List.of("Unbarricade", "Add sheet")),
                "a window a tap does nothing to lists what the menu has");
        check(QuickActions.names(null, List.of("Barricade", "Barricade")).equals(List.of("Barricade")), "two entries of one name are one row");
        check(QuickActions.names(null, List.of()).isEmpty(), "and there is nothing where the menu has nothing");
    }
}
