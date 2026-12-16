package com.cameraunlock.zomboid;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;

/**
 * Where the game's map stands its trees in one cell, read from the cell's lotpack as the game
 * reads it when it loads a chunk (IsoLot.load). Nothing here asks the game anything, so it runs
 * on any thread. See FarTrees.
 */
final class FarTreeCells {
    private static final int CHUNK = Terrain.CHUNK_TILES;
    private static final int CHUNKS = FarCells.CELL / CHUNK;

    private FarTreeCells() {}

    /**
     * Whether a tile the map places is a tree the game takes over as one of its own trees when the
     * square is first loaded: NatureTrees.replaceExistingObject takes these and no others.
     */
    static boolean isTree(String tile) {
        return tile.startsWith("vegetation_trees") || tile.startsWith("jumbo_tree_01");
    }

    /** What trees says of a tile that is no tree, and of a tree the game chooses the kind of. A tree the map names is 1 more than its kind (FarTreeKinds). */
    static final int NO_TREE = -1, ANY_KIND = 0;

    /**
     * For each of a header's tiles, what tree it is. Most of the map's trees are left for the game
     * to choose the kind of, and those in gardens and streets are named: e_redmapleJUMBOXL_1_0.
     */
    static int[] trees(List<String> tilesUsed, FarTreeKinds kinds) {
        int[] tree = new int[tilesUsed.size()];
        for (int i = 0; i < tree.length; i++) {
            String tile = tilesUsed.get(i);
            int named = kinds.named(tile);
            tree[i] = named >= 0 ? 1 + named : isTree(tile) ? ANY_KIND : NO_TREE;
        }
        return tree;
    }

    /** The square of one of squares' trees, x + y * CELL within the cell. */
    static int square(int found) {
        return found % (FarCells.CELL * FarCells.CELL);
    }

    /** What trees says of the tile of one of squares' trees. */
    static int tree(int found) {
        return found / (FarCells.CELL * FarCells.CELL);
    }

    /**
     * The squares of a cell with a tree on the ground, each as x + y * CELL within the cell and
     * CELL * CELL times what trees says of its tile on top (square, tree), in the order the
     * lotpack holds them: chunk by chunk, x before y within a chunk.
     *
     * @param pack      the whole lotpack
     * @param tree      for each tile of the cell's header, what trees says of it
     * @param minLevel  the header's lowest level
     * @param maxLevel  the header's highest level
     */
    static int[] squares(ByteBuffer pack, int[] tree, int minLevel, int maxLevel) {
        return squares(pack, tree, minLevel, maxLevel, null);
    }

    /**
     * As squares, with a chunk that cannot be read skipped as the game loads it, empty, and what
     * was wrong with it added to skipped. With skipped null, it is thrown.
     */
    static int[] squares(ByteBuffer pack, int[] tree, int minLevel, int maxLevel, List<Lotpack.Malformed> skipped) {
        Lotpack in = new Lotpack(pack);
        int from = Math.max(minLevel, Lotpack.LOWEST), to = Math.min(maxLevel, Lotpack.HIGHEST);
        if (from > 0 || to < 0) {
            return new int[0];
        }
        int[] found = new int[256];
        int count = 0;
        for (int wx = 0; wx < CHUNKS; wx++) {
            for (int wy = 0; wy < CHUNKS; wy++) {
                if (found.length - count < CHUNK * CHUNK) {
                    found = Arrays.copyOf(found, found.length * 2);
                }
                try {
                    count = chunk(in, wx, wy, from, tree, found, count);
                } catch (Lotpack.Malformed unreadable) {
                    if (skipped == null) {
                        throw unreadable;
                    }
                    // The squares found before the fault stay in found past count, and are written over.
                    skipped.add(unreadable);
                }
            }
        }
        return Arrays.copyOf(found, count);
    }

    /** Adds the treed squares of the chunk (wx, wy) to found from count, which has room for the chunk's, and answers the count after them. */
    private static int chunk(Lotpack in, int wx, int wy, int from, int[] tree, int[] found, int count) {
        in.chunk(wx, wy);
        for (int z = from; z <= 0; z++) {
            for (int x = 0; x < CHUNK; x++) {
                for (int y = 0; y < CHUNK; y++) {
                    int tiles = in.square();
                    // A named tree can have its leaves as a tile of their own beside its trunk, of the same kind.
                    int treed = NO_TREE;
                    for (int i = 0; i < tiles; i++) {
                        treed = Math.max(treed, tree[in.tile(tree.length)]);
                    }
                    if (treed != NO_TREE && z == 0) {
                        found[count++] = wx * CHUNK + x + (wy * CHUNK + y) * FarCells.CELL + treed * FarCells.CELL * FarCells.CELL;
                    }
                }
            }
        }
        return count;
    }
}
