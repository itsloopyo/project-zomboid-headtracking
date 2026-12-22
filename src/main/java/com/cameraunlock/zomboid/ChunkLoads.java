package com.cameraunlock.zomboid;

import zombie.iso.IsoChunkMap;

/**
 * How many of the chunks read from the disk the game takes into its map in one frame. The game takes
 * one, and three more for each row waiting (IsoChunkMap.updateInternal), at 7 to 14 ms each on its
 * logic thread: a row that arrives together on a drive held single frames for 20 to 78 ms. Alone, one
 * is taken a frame for each row waiting or part of one, and two for each past ROWS_EVENLY of them, as
 * after a teleport. That is never more than the game would take, and has no step a backlog could
 * jump. The game asks once a frame for each player, so split screen takes that many times more.
 */
public final class ChunkLoads {
    private static final int ROWS_EVENLY = 4;

    private ChunkLoads() {}

    /** The count of chunks waiting the game is told of, out of which it works how many to take. */
    static int told(int waiting, int row) {
        int rows = (waiting + row - 1) / row;
        int take = rows + Math.max(0, rows - ROWS_EVENLY);
        // The smallest count that 1 + 3 * count / row makes that many of.
        return take > 1 ? ((take - 1) * row + 2) / 3 : take;
    }

    /** The same, for the game's own count. Called from the game's code. */
    public static int waiting(int waiting) {
        return Part.CHUNKS_TAKEN_EVENLY.running() && !Online.joined() ? told(waiting, IsoChunkMap.chunkGridWidth) : waiting;
    }
}
