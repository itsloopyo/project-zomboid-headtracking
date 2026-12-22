package com.cameraunlock.zomboid;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which chunks' light pages the game's light marks change anything for. The game marks a chunk
 * where a square's light has changed in any way its own view shows, the darkness it fades a
 * square through and the light of its corners among them, and every page that may read the
 * chunk, its own and the eight round it, was worked out again for each mark: on a drive 83 in
 * 100 came out as they were. A page reads each square's colour, where the square or its room has
 * been seen, the share of the day its room lets in (RoomDaylight), whether it has been seen and,
 * of the rooms on its own chunk, whether it is in sight, and of a chunk beside its own only the row of
 * squares along it. So a marked chunk's squares are read once, on the levels marked, and set
 * against what they were at the last reading, and what differs is stamped by who reads it.
 *
 * One for each view, on the logic thread. A chunk is known by its place in ChunkMarks' table,
 * and one that takes another's place, or comes back to its own, is stamped as changed.
 */
final class LightChanges {
    private static final int TILES = WorldScene.CHUNK_TILES, SQUARES = TILES * TILES;
    /** What a square reads as beside its colour: whether it has been seen, that it is in a room, that such a one is in sight now, and that there is one. */
    static final byte SEEN = 1, IN_SIGHT = 2, THERE = 4, ROOM = 8;
    /** The stamp of a page whose light has not been set against a reading: older than any. */
    static final long NEVER = 0L;
    /** The place among a chunk's readers of the chunk itself. */
    private static final int ITSELF = 4;

    /** The numbers a square is read as: its colour, UNREAD where no page reads it, its share of the day, and 1 where it is bright enough for a lamp in its room to count as reaching it. */
    static final int LIGHT = 5;
    /** Not black, which a square whose light has just gone out is: its page would be left as it was lit. */
    static final float UNREAD = -1f;

    interface Squares {
        /** The light of the square at (x, y) of the chunk on level z, put into lights from at, LIGHT numbers, and its SEEN, IN_SIGHT, THERE and ROOM: 0 where there is no square. */
        byte read(int x, int y, int z, float[] lights, int at);

        /**
         * The square of a room at (x, y) on level z has been seen that had not been, or the other way round, or may have been.
         * A room is seen or not as a whole, by most of its squares, so every chunk it lies on is to be stamped (stampWhole).
         */
        void roomMoved(int x, int y, int z);
    }

    private static final class Place {
        int wx, wy, marks, loose;
        final int[] levelMarks = new int[ChunkMarks.LEVELS];
        /** By level, once read. */
        final float[][] lights = new float[ChunkMarks.LEVELS][];
        final byte[][] states = new byte[ChunkMarks.LEVELS][];
        /** When what each chunk reads of this one last changed, by where this one lies from the reader: (dx + 1) * 3 + dy + 1. */
        final long[] stamps = new long[9];
    }

    private final Place[] places = new Place[ChunkMarks.SIDE * ChunkMarks.SIDE];
    private final float[] lights = new float[SQUARES * LIGHT];
    private final byte[] states = new byte[SQUARES];
    private long clock = NEVER;
    /** How many times a square has been found seen that had not been, or the other way round: any thread may ask. */
    private volatile int seenMoves;
    /** What seenMoves went to as each room was last told of, by the room's id, and as any room may have moved. Written before seenMoves is. */
    private final Map<Long, Integer> movedAt = new ConcurrentHashMap<>();
    private volatile int allMovedAt;
    /** The most rooms held in movedAt before all are let go of, and taken for moved. */
    private static final int ROOMS_HELD = 4096;
    /** Dev only: chunks first met, marks with no level, and of the levels read those first read, with a room seen otherwise, with light changed, with sight alone and with nothing. */
    private final long[] why = new long[7];

    String why() {
        String told = Arrays.toString(why);
        Arrays.fill(why, 0L);
        return told;
    }

    /** For the tolls: the levels read. */
    long levelsRead;

    /** Another number once a square may have been seen that had not been, or the other way round. */
    int seenMoves() {
        return seenMoves;
    }

    /**
     * Whether a room may be seen that was not, or the other way round, since seenMoves was what is
     * given: read before the room's squares were asked. Any thread.
     */
    boolean roomMovedSince(long room, int moves) {
        // The room first: movedAt is let go of only once allMovedAt has moved. By difference, as the count goes round.
        Integer at = movedAt.get(room);
        return at != null && at - moves > 0 || allMovedAt - moves > 0;
    }

    /** A square of the room has moved: see Squares.roomMoved. Logic thread. */
    void roomMoved(long room) {
        if (movedAt.size() >= ROOMS_HELD) {
            allRoomsMoved();
            movedAt.clear();
        }
        int next = seenMoves + 1;
        movedAt.put(room, next);
        seenMoves = next;
    }

    private void allRoomsMoved() {
        int next = seenMoves + 1;
        allMovedAt = next;
        seenMoves = next;
    }

    /** The most levels of a chunk read as it is first met. A tower's thirty are read as each is marked. */
    private static final int READ_AT_FIRST = 6;

    /**
     * Brings what is known of the chunk at (wx, wy), whose levels are from the one to the other, up
     * to its marks. Logic thread, which alone writes seenMoves. A chunk first met is read there and
     * then: with nothing to set its first mark against, every page round it would be worked out
     * again for it, and on a drive most marks are the first of a chunk just come onto the map.
     */
    void settle(int wx, int wy, int from, int to, Squares squares) {
        int slot = ChunkMarks.slot(wx, wy);
        // Taken before any square is read, and the whole before its levels: a mark made meanwhile is then found the next time.
        int marks = ChunkMarks.lights(slot);
        Place place = places[slot];
        if (place == null || place.wx != wx || place.wy != wy) {
            place = new Place();
            place.wx = wx;
            place.wy = wy;
            place.marks = marks;
            place.loose = ChunkMarks.lightsLoose(slot);
            for (int level = 0; level < ChunkMarks.LEVELS; level++) {
                place.levelMarks[level] = ChunkMarks.lightsOn(slot, level);
            }
            places[slot] = place;
            Arrays.fill(place.stamps, ++clock);
            seenMoves++;
            if (to - from >= READ_AT_FIRST) {
                // Its levels left unread are of rooms nothing is told of.
                allRoomsMoved();
            }
            why[0]++;
            for (int z = from; z <= Math.min(to, from + READ_AT_FIRST - 1); z++) {
                settleLevel(place, z - ChunkMarks.LOWEST_LEVEL, squares);
            }
            return;
        }
        if (marks == place.marks) {
            return;
        }
        place.marks = marks;
        int loose = ChunkMarks.lightsLoose(slot);
        boolean anyLevel = false;
        if (loose != place.loose) {
            place.loose = loose;
            why[1]++;
            anyLevel = true;
        }
        for (int level = 0; level < ChunkMarks.LEVELS; level++) {
            int onLevel = ChunkMarks.lightsOn(slot, level);
            if (onLevel != place.levelMarks[level] || anyLevel && level + ChunkMarks.LOWEST_LEVEL >= from && level + ChunkMarks.LOWEST_LEVEL <= to) {
                place.levelMarks[level] = onLevel;
                settleLevel(place, level, squares);
            }
        }
    }

    private void settleLevel(Place place, int level, Squares squares) {
        levelsRead++;
        Arrays.fill(lights, 0f);
        for (int x = 0; x < TILES; x++) {
            for (int y = 0; y < TILES; y++) {
                int at = x * TILES + y;
                states[at] = squares.read(x, y, level + ChunkMarks.LOWEST_LEVEL, lights, at * LIGHT);
            }
        }
        float[] before = place.lights[level];
        byte[] was = place.states[level];
        if (before == null) {
            place.lights[level] = lights.clone();
            place.states[level] = states.clone();
            Arrays.fill(place.stamps, ++clock);
            why[2]++;
            tellRooms(place.states[level], level, squares);
            return;
        }
        long now = clock + 1;
        boolean roomMoved = false, lit = false;
        for (int x = 0; x < TILES; x++) {
            for (int y = 0; y < TILES; y++) {
                int at = x * TILES + y, moved = states[at] ^ was[at];
                if ((moved & ~IN_SIGHT) != 0 && ((states[at] | was[at]) & ROOM) != 0) {
                    was[at] = ROOM;
                    roomMoved = true;
                } else {
                    was[at] = 0;
                }
                if ((moved & ~IN_SIGHT) != 0 || !Arrays.equals(lights, at * LIGHT, (at + 1) * LIGHT, before, at * LIGHT, (at + 1) * LIGHT)) {
                    stamp(place.stamps, x, y, now);
                    lit = true;
                } else if (moved != 0) {
                    place.stamps[ITSELF] = now;
                }
            }
        }
        why[roomMoved ? 3 : lit ? 4 : place.stamps[ITSELF] == now ? 5 : 6]++;
        clock = now;
        System.arraycopy(lights, 0, before, 0, lights.length);
        if (roomMoved) {
            tellRooms(was, level, squares);
        }
        System.arraycopy(states, 0, was, 0, states.length);
    }

    /** Tells of each square of a room in states. */
    private void tellRooms(byte[] rooms, int level, Squares squares) {
        // The one told passes over a room it was told of at the same count: it is to be another for each telling.
        seenMoves++;
        for (int at = 0; at < SQUARES; at++) {
            if ((rooms[at] & ROOM) != 0) {
                squares.roomMoved(at / TILES, at % TILES, level + ChunkMarks.LOWEST_LEVEL);
            }
        }
    }

    /** Stamps every reader of the chunk at (wx, wy), which a room lies on that may be seen now or not: see Squares.roomMoved. */
    void stampWhole(int wx, int wy) {
        seenMoves++;
        Place place = places[ChunkMarks.slot(wx, wy)];
        if (place != null && place.wx == wx && place.wy == wy) {
            Arrays.fill(place.stamps, ++clock);
        }
    }

    /** Stamps the readers of the square at (x, y): its own chunk, and each chunk it lies along the edge of. */
    private static void stamp(long[] stamps, int x, int y, long now) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if ((dx == 0 || x == (dx < 0 ? TILES - 1 : 0)) && (dy == 0 || y == (dy < 0 ? TILES - 1 : 0))) {
                    stamps[(dx + 1) * 3 + dy + 1] = now;
                }
            }
        }
    }

    /** When what the page of the chunk at (wx, wy) reads last changed, of it and those round it settled: later than NEVER once it is. */
    long changedRound(int wx, int wy) {
        long latest = NEVER;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                Place place = places[ChunkMarks.slot(wx + dx, wy + dy)];
                if (place != null && place.wx == wx + dx && place.wy == wy + dy) {
                    latest = Math.max(latest, place.stamps[(dx + 1) * 3 + dy + 1]);
                }
            }
        }
        return latest;
    }

    /** Lets go of what is kept for every chunk outside the loaded map, whose west and north chunk and width in chunks are given. */
    void forgetOutside(int mapWx, int mapWy, int mapSide) {
        for (int slot = 0; slot < places.length; slot++) {
            Place place = places[slot];
            if (place != null && (place.wx < mapWx || place.wx >= mapWx + mapSide || place.wy < mapWy || place.wy >= mapWy + mapSide)) {
                places[slot] = null;
            }
        }
    }

    /** Lets go of everything: the map it is of is gone. */
    void forget() {
        Arrays.fill(places, null);
        allRoomsMoved();
        movedAt.clear();
    }
}
