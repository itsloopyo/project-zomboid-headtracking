package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

import java.util.HashMap;
import java.util.Map;

/** Which pages a light mark changes anything for: see LightChanges. The chunks are at places of the marks' table no other test marks. */
final class LightChangesTests {
    private LightChangesTests() {}

    private static final int WX = 5030, WY = 7040, LAST = WorldScene.CHUNK_TILES - 1;

    static void run() {
        Checks.run("aMarkThatChangesNothingAPageReadsChangesNoPage", LightChangesTests::aMarkThatChangesNothingAPageReadsChangesNoPage);
        Checks.run("eachSquaresColourChangesThePagesThatReadIt", LightChangesTests::eachSquaresColourChangesThePagesThatReadIt);
        Checks.run("aSquareGoneDarkIsToldFromOneNotRead", LightChangesTests::aSquareGoneDarkIsToldFromOneNotRead);
        Checks.run("aRoomsSquareSeenChangesEveryPageItsRoomIsOn", LightChangesTests::aRoomsSquareSeenChangesEveryPageItsRoomIsOn);
        Checks.run("aRoomIsAskedAgainForItsOwnSquaresAlone", LightChangesTests::aRoomIsAskedAgainForItsOwnSquaresAlone);
        Checks.run("aSquareSeenOutOfDoorsChangesThePagesThatReadIt", LightChangesTests::aSquareSeenOutOfDoorsChangesThePagesThatReadIt);
        Checks.run("aSquareComeIntoSightChangesItsOwnPageAlone", LightChangesTests::aSquareComeIntoSightChangesItsOwnPageAlone);
        Checks.run("aMarkWithNoLevelHasEveryLevelRead", LightChangesTests::aMarkWithNoLevelHasEveryLevelRead);
        Checks.run("onlyTheLevelsMarkedAreRead", LightChangesTests::onlyTheLevelsMarkedAreRead);
        Checks.run("aChunkLetGoOfAndComeBackIsChanged", LightChangesTests::aChunkLetGoOfAndComeBackIsChanged);
        Checks.run("aChunkThatTakesAnothersPlaceIsChanged", LightChangesTests::aChunkThatTakesAnothersPlaceIsChanged);
        Checks.run("aMarkMadeWhileTheSquaresAreReadIsFoundTheNextTime", LightChangesTests::aMarkMadeWhileTheSquaresAreReadIsFoundTheNextTime);
    }

    /** One chunk's squares, dark, seen and out of sight until set, marked on level 0, among eight chunks nothing changes on. */
    private static final class Lit {
        final LightChanges changes = new LightChanges();
        final Map<Integer, Float> reds = new HashMap<>();
        final Map<Integer, Float> days = new HashMap<>();
        final Map<Integer, Byte> states = new HashMap<>();
        int squaresRead;
        Runnable asRead = () -> {};

        static int at(int x, int y) {
            return x * WorldScene.CHUNK_TILES + y;
        }

        final LightChanges.Squares squares = new LightChanges.Squares() {
            @Override
            public byte read(int x, int y, int z, float[] lights, int into) {
                squaresRead++;
                asRead.run();
                lights[into] = z == 0 ? reds.getOrDefault(at(x, y), 0f) : 0f;
                lights[into + 3] = z == 0 ? days.getOrDefault(at(x, y), 0f) : 0f;
                return states.getOrDefault(at(x, y), (byte) (LightChanges.THERE | LightChanges.SEEN));
            }

            /** A hall from this chunk to the one two along. */
            @Override
            public void roomMoved(int x, int y, int z) {
                roomsMoved.append(x).append(',').append(y).append(',').append(z).append(' ');
                for (int along = 0; along <= 2; along++) {
                    changes.stampWhole(WX + along, WY);
                }
            }
        };
        final StringBuilder roomsMoved = new StringBuilder();

        void settle() {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    changes.settle(WX + dx, WY + dy, 0, 0, squares);
                }
            }
        }

        /** Marks the chunk on the level and settles it, and which of the nine pages round it, x first, are then changed. */
        String changedBy(int level) {
            long[] before = new long[9];
            for (int i = 0; i < 9; i++) {
                before[i] = changes.changedRound(WX + i / 3 - 1, WY + i % 3 - 1);
            }
            ChunkMarks.markLight(WX, WY, level);
            settle();
            StringBuilder changed = new StringBuilder();
            for (int i = 0; i < 9; i++) {
                changed.append(changes.changedRound(WX + i / 3 - 1, WY + i % 3 - 1) > before[i] ? 'x' : '.');
            }
            return changed.toString();
        }

        /** With level 0 read once already. */
        static Lit read() {
            Lit lit = new Lit();
            lit.settle();
            lit.changedBy(0);
            return lit;
        }
    }

    private static void aMarkThatChangesNothingAPageReadsChangesNoPage() {
        Lit lit = new Lit();
        lit.settle();
        check(lit.changes.changedRound(WX, WY) > LightChanges.NEVER, "a chunk first met is changed since never");
        String first = lit.changedBy(0), above = lit.changedBy(1), again = lit.changedBy(1);
        check(first.equals("........."), "its level was read as it was met, so its first mark changes no page either: " + first);
        check(above.equals("xxxxxxxxx"), "a level that was not there then may be anything it was not: " + above);
        check(again.equals("........."), "and one marked again with every square as it was changes no page: " + again);
    }

    private static void eachSquaresColourChangesThePagesThatReadIt() {
        Lit lit = Lit.read();
        for (int x = 0; x <= LAST; x++) {
            for (int y = 0; y <= LAST; y++) {
                lit.reds.merge(Lit.at(x, y), 0.25f, Float::sum);
                StringBuilder reads = new StringBuilder();
                for (int page = 0; page < 9; page++) {
                    // Where the square is from the page's own chunk, which reads one square beyond its edges.
                    int fromX = x - (page / 3 - 1) * WorldScene.CHUNK_TILES, fromY = y - (page % 3 - 1) * WorldScene.CHUNK_TILES;
                    reads.append(fromX >= -1 && fromX <= LAST + 1 && fromY >= -1 && fromY <= LAST + 1 ? 'x' : '.');
                }
                String changed = lit.changedBy(0);
                check(changed.equals(reads.toString()), "the square at " + x + ", " + y + " is read by the pages " + reads + ", and changed " + changed);
            }
        }
    }

    private static void aSquareGoneDarkIsToldFromOneNotRead() {
        Lit lit = new Lit();
        lit.reds.put(Lit.at(3, 4), LightChanges.UNREAD);
        lit.settle();
        lit.reds.put(Lit.at(3, 4), 0f);
        String changed = lit.changedBy(0);
        check(changed.equals("....x...."), "a square read for the first time may have been lit on its page, black as it is now: " + changed);
    }

    private static void aRoomsSquareSeenChangesEveryPageItsRoomIsOn() {
        Lit lit = new Lit();
        lit.states.put(Lit.at(3, 4), (byte) (LightChanges.THERE | LightChanges.ROOM));
        lit.settle();
        check(lit.roomsMoved.toString().equals("3,4,0 ".repeat(25)), "each chunk met with a square of a room may have one seen since: " + lit.roomsMoved);
        lit.changedBy(0);
        check(lit.roomsMoved.toString().equals("3,4,0 ".repeat(25)), "and one read again as it was does not: " + lit.roomsMoved);
        lit.states.put(Lit.at(3, 4), (byte) (LightChanges.THERE | LightChanges.ROOM | LightChanges.SEEN));
        long far = lit.changes.changedRound(WX + 3, WY), beyond = lit.changes.changedRound(WX + 4, WY);
        int moves = lit.changes.seenMoves();
        String changed = lit.changedBy(0);
        check(lit.changes.seenMoves() - moves > 3, "the count goes on for the telling itself and not for the stamps alone, or the room is taken for one told of: "
                + (lit.changes.seenMoves() - moves));
        check(changed.equals("xxxxxxxxx"), "a square seen may have its whole room seen: " + changed);
        check(lit.changes.changedRound(WX + 3, WY) > far, "on the page beside the room's far end, three chunks off, too");
        check(lit.changes.changedRound(WX + 4, WY) == beyond, "and on none further");
    }

    /** A room's answer was let go of for a square moved in any room, and on a drive every room was counted again many times a frame. */
    private static void aRoomIsAskedAgainForItsOwnSquaresAlone() {
        LightChanges changes = new LightChanges();
        int before = changes.seenMoves();
        changes.roomMoved(7L);
        check(changes.roomMovedSince(7L, before), "a room told of has moved since before it was");
        check(!changes.roomMovedSince(8L, before), "and another has not");
        check(!changes.roomMovedSince(7L, changes.seenMoves()), "nor has it since it was told of");
        int then = changes.seenMoves();
        changes.stampWhole(WX, WY);
        check(changes.seenMoves() != then && !changes.roomMovedSince(7L, then), "a chunk stamped is no room moved");
        LightChanges.Squares none = new LightChanges.Squares() {
            @Override
            public byte read(int x, int y, int z, float[] lights, int at) {
                return 0;
            }

            @Override
            public void roomMoved(int x, int y, int z) {}
        };
        changes.settle(WX, WY, 0, 5, none);
        check(!changes.roomMovedSince(8L, then), "a chunk first met with every level of it read moves no room but those it tells of");
        changes.settle(WX + 1, WY, 0, 6, none);
        check(changes.roomMovedSince(8L, then), "one with a level left unread may have moved any");
        then = changes.seenMoves();
        for (long room = 0; room < 5000; room++) {
            changes.roomMoved(room);
        }
        check(changes.roomMovedSince(1L, then) && changes.roomMovedSince(4999L, then), "a room let go of with the rest is taken for moved");
        then = changes.seenMoves();
        changes.forget();
        check(changes.roomMovedSince(8L, then), "with the map gone every room is");
    }

    private static void aSquareSeenOutOfDoorsChangesThePagesThatReadIt() {
        Lit lit = Lit.read();
        lit.states.put(Lit.at(3, 4), LightChanges.THERE);
        String changed = lit.changedBy(0);
        check(changed.equals("....x...."), "one in the middle of a chunk is read by its own page alone: " + changed);
        lit.states.put(Lit.at(0, 4), LightChanges.THERE);
        changed = lit.changedBy(0);
        check(changed.equals(".x..x...."), "one along its edge by the chunk beside it too: " + changed);
        check(lit.roomsMoved.isEmpty(), "and neither is of a room: " + lit.roomsMoved);
    }

    private static void aSquareComeIntoSightChangesItsOwnPageAlone() {
        Lit lit = Lit.read();
        lit.states.put(Lit.at(0, 0), (byte) (LightChanges.THERE | LightChanges.SEEN | LightChanges.IN_SIGHT));
        String changed = lit.changedBy(0);
        check(changed.equals("....x...."), "only a chunk's own squares in sight are tallied: " + changed);
    }

    /** A room's share of the day changes with no light of the game's. */
    private static void aMarkWithNoLevelHasEveryLevelRead() {
        Lit lit = Lit.read();
        int none = ChunkMarks.LOWEST_LEVEL - 1;
        String changed = lit.changedBy(none);
        check(changed.equals("........."), "with every share as it was no page is changed: " + changed);
        lit.days.put(Lit.at(LAST, 2), 0.3f);
        changed = lit.changedBy(none);
        check(changed.equals("....x..x."), "one share along the far edge changes its own page and the one past it: " + changed);
        long before = lit.changes.changedRound(WX + 1, WY + 1);
        ChunkMarks.markLight(WX, WY, WX, WY);
        lit.changes.settle(WX, WY, 0, 1, lit.squares);
        check(lit.changes.changedRound(WX + 1, WY + 1) > before, "a level not read until now may have had any share");
    }

    private static void onlyTheLevelsMarkedAreRead() {
        Lit lit = Lit.read();
        int read = lit.squaresRead;
        lit.settle();
        check(lit.squaresRead == read, "nothing marked, nothing read");
        lit.changedBy(3);
        check(lit.squaresRead == read + WorldScene.CHUNK_TILES * WorldScene.CHUNK_TILES, "one level marked, one level of one chunk read: " + (lit.squaresRead - read));
    }

    private static void aChunkLetGoOfAndComeBackIsChanged() {
        Lit lit = Lit.read();
        long before = lit.changes.changedRound(WX, WY);
        lit.changes.forgetOutside(WX + 1, WY - 5, 11);
        lit.settle();
        check(lit.changes.changedRound(WX, WY) > before, "what a chunk let go of was lit as is not known when it is back");
        before = lit.changes.changedRound(WX, WY);
        lit.changes.forget();
        lit.settle();
        check(lit.changes.changedRound(WX, WY) > before, "nor with everything let go of");
    }

    private static void aChunkThatTakesAnothersPlaceIsChanged() {
        Lit lit = Lit.read();
        long before = lit.changes.changedRound(WX, WY);
        int away = WX + ChunkMarks.SIDE;
        check(lit.changes.changedRound(away, WY) == LightChanges.NEVER, "a chunk is not taken for the one in its place");
        lit.changes.settle(away, WY, 0, 0, lit.squares);
        lit.settle();
        check(lit.changes.changedRound(WX, WY) > before, "and the one whose place was taken is changed when it is back");
    }

    private static void aMarkMadeWhileTheSquaresAreReadIsFoundTheNextTime() {
        Lit lit = Lit.read();
        boolean[] marked = new boolean[1];
        lit.asRead = () -> {
            if (!marked[0]) {
                marked[0] = true;
                ChunkMarks.markLight(WX, WY, 0);
            }
        };
        lit.changedBy(0);
        lit.reds.put(Lit.at(3, 3), 0.5f);
        long before = lit.changes.changedRound(WX, WY);
        lit.settle();
        check(lit.changes.changedRound(WX, WY) > before, "a mark made as the level was read has it read again");
    }
}
